import { addAbortSignal } from 'node:stream';
import { initializeApp } from 'firebase-admin/app';
import { FieldValue, getFirestore, Timestamp } from 'firebase-admin/firestore';
import { onDocumentDeleted, onDocumentWritten } from 'firebase-functions/v2/firestore';
import { defineString, projectID } from 'firebase-functions/params';
import { logger } from 'firebase-functions';
import { getStorage } from 'firebase-admin/storage';
import { cleanUpListing } from './cleanup.js';
import { ExtractionError } from './errors.js';
import { type ExtractionOutcome, extractListing } from './extract.js';
import { MAX_IMAGE_BYTES, imagePath, readImageListing } from './image.js';
import { canClaim, outcomeUpdate, quotaDecision, shouldExtract, type StoredListing } from './listing-store.js';
import { assertRobotsAllow } from './robots.js';
import { type FetchPolicy, safeFetch } from './safe-fetch.js';
import { isPublicAddress, parsePublicUrl } from './url-safety.js';
import { vertexModel } from './vertex.js';

initializeApp();

/** "vertex" turns on Gemini extraction; anything else keeps extraction deterministic only. */
const aiExtraction = defineString('AI_EXTRACTION', { default: 'off' });
const aiModel = defineString('AI_MODEL', { default: 'gemini-3.5-flash-lite' });
const aiLocation = defineString('AI_LOCATION', { default: 'us' });

const AGENT_TOKEN = 'HomingBot';
const POLICY: FetchPolicy = {
  isAllowedAddress: isPublicAddress,
  maxBytes: 3 * 1024 * 1024,
  timeoutMs: 12_000,
  maxRedirects: 5,
  userAgent: `Mozilla/5.0 (compatible; ${AGENT_TOKEN}/0.1)`,
  accept: ['text/html', 'application/xhtml+xml'],
};

/**
 * Extracts facts for a listing whenever a capture (or a retry) leaves its extraction pending. Each
 * attempt is claimed in a transaction, so duplicate trigger deliveries never run it twice.
 */
export const extractListingFacts = onDocumentWritten(
  {
    document: 'searches/{searchId}/listings/{listingId}',
    region: 'southamerica-east1',
    timeoutSeconds: 90,
    memory: '512MiB',
    concurrency: 4,
    maxInstances: 10,
    retry: false,
  },
  async (event) => {
    const before = event.data?.before?.data() as StoredListing | undefined;
    const after = event.data?.after?.data() as StoredListing | undefined;
    if (!shouldExtract(before, after) || !event.data?.after) return;
    const ref = event.data.after.ref;
    const attempt = after!.extraction!.attempt!;
    const db = getFirestore();
    const { searchId, listingId } = event.params;

    const started = Date.now();
    const metrics = { correlationId: event.id, attempt, sourceType: after?.source?.type === 'image' ? 'image' : 'url' };
    let modelCalls = 0;
    let inputTokens = 0;
    let outputTokens = 0;
    let claimed = false;
    try {
      const claim = await db.runTransaction(async (tx) => {
        const current = (await tx.get(ref)).data() as StoredListing | undefined;
        if (!canClaim(current, attempt)) return 'skip';
        const uid = current?.source?.capturedBy;
        const search = await tx.get(ref.parent.parent!);
        if (!uid || !search.exists) return 'skip';
        const now = new Date();
        const quotaRef = db.collection('extractionQuotas').doc(uid);
        const globalRef = db.collection('extractionLimits').doc('global');
        const [user, global, deleting] = await tx.getAll(quotaRef, globalRef, db.collection('accountDeletions').doc(uid));
        const quota = quotaDecision(user.data(), now.toISOString().slice(0, 10));
        const project = quotaDecision(global.data(), now.toISOString().slice(0, 10), 500);
        const allowed = !deleting.exists && quota.allowed && project.allowed;
        if (allowed) {
          tx.set(quotaRef, { ...quota.next, expiresAt: Timestamp.fromMillis(now.getTime() + 48 * 60 * 60 * 1000) });
          tx.set(globalRef, project.next);
        }
        tx.update(ref, {
          'extraction.status': allowed ? 'processing' : 'failed',
          'extraction.error': allowed ? null : 'rate_limited',
          'extraction.updatedAt': FieldValue.serverTimestamp(),
        });
        return allowed ? 'run' : 'limited';
      });
      if (claim === 'skip') return;
      if (claim === 'limited') {
        logger.info('Extraction finished', { ...metrics, status: 'failed', category: 'rate_limited', latencyMs: Date.now() - started, modelCalls });
        return;
      }
      claimed = true;
      const ai = aiExtraction.value() === 'vertex'
        ? vertexModel({
            project: projectID.value() || process.env.GOOGLE_CLOUD_PROJECT || process.env.GCLOUD_PROJECT || '',
            location: aiLocation.value(),
            model: aiModel.value(),
            onCall: () => { modelCalls++; },
            onUsage: (input, output) => { inputTokens += input; outputTokens += output; },
          })
        : undefined;
      const log = () => logger.warn('Extraction model failed', { ...metrics, category: 'model_failed' });
      const outcome = metrics.sourceType === 'image'
        ? await readImageListing({
            loadImage: () => downloadImage(imagePath(searchId, listingId)),
            ai,
            log,
          })
        : await extractUrl(after?.source?.url ?? '', ai, log);
      await recordOutcome(outcome);
      logger.info('Extraction finished', {
        ...metrics, status: outcome.status, category: outcome.error,
        latencyMs: Date.now() - started, modelCalls, inputTokens, outputTokens,
      });
    } catch {
      logger.error('Extraction finished', {
        ...metrics, status: 'failed', category: 'internal',
        latencyMs: Date.now() - started, modelCalls, inputTokens, outputTokens,
      });
      if (claimed) {
        try {
          await recordOutcome({ status: 'failed', error: 'internal', facts: {}, provenance: {} });
        } catch {
          logger.error('Extraction outcome write failed', { ...metrics, category: 'write_failed' });
        }
      }
    }

    async function recordOutcome(outcome: ExtractionOutcome) {
      await db.runTransaction(async (tx) => {
        const current = (await tx.get(ref)).data() as StoredListing | undefined;
        const update = outcomeUpdate(current, attempt, outcome);
        if (!update) return;
        tx.update(ref, {
          ...update,
          'extraction.updatedAt': FieldValue.serverTimestamp(),
          updatedAt: FieldValue.serverTimestamp(),
        });
      });
    }
  },
);

/**
 * When a member deletes a listing, deletes what it owned: the original image and its ratings and
 * comments (ADR 0007). Retried on failure; every step is idempotent.
 */
export const cleanUpDeletedListing = onDocumentDeleted(
  {
    document: 'searches/{searchId}/listings/{listingId}',
    region: 'southamerica-east1',
    timeoutSeconds: 120,
    maxInstances: 10,
    retry: true,
  },
  async (event) => {
    const { searchId, listingId } = event.params;
    const db = getFirestore();
    try {
      const listing = db.doc(`searches/${searchId}/listings/${listingId}`);
      const [current, searchDeletion] = await db.getAll(listing, db.collection('searchDeletions').doc(searchId));
      if (current.exists || searchDeletion.exists) return;
      await cleanUpListing(
        {
          deleteFiles: (prefix) => getStorage().bucket().deleteFiles({ prefix }),
          deleteChildren: async (path) => {
            for (const child of await db.doc(path).listCollections()) await db.recursiveDelete(child);
          },
        },
        searchId,
        listingId,
      );
      logger.info('Deleted listing cleaned up', { correlationId: event.id });
    } catch {
      logger.error('Listing cleanup failed', { correlationId: event.id, category: 'cleanup_failed' });
      throw new Error('Listing cleanup failed');
    }
  },
);

function extractUrl(
  url: string,
  ai: ReturnType<typeof vertexModel> | undefined,
  log: (message: string, data?: Record<string, unknown>) => void,
) {
  return extractListing(url, {
    fetchPage: async (target) => {
      // Ask robots.txt before fetching; a redirect to another site is checked against that site too
      // (and its page discarded if disallowed).
      const requested = parsePublicUrl(target);
      await assertRobotsAllow(requested, POLICY, AGENT_TOKEN);
      const page = await safeFetch(requested.toString(), POLICY);
      if (page.finalUrl.origin !== requested.origin) await assertRobotsAllow(page.finalUrl, POLICY, AGENT_TOKEN);
      return page;
    },
    ai,
    log,
  });
}

/** Downloads only the fixed source object, with independent byte and time limits. */
async function downloadImage(path: string): Promise<Buffer> {
  const stream = getStorage().bucket().file(path).createReadStream();
  const signal = AbortSignal.timeout(15_000);
  addAbortSignal(signal, stream);
  const chunks: Buffer[] = [];
  let size = 0;
  try {
    for await (const chunk of stream) {
      size += chunk.length;
      if (size > MAX_IMAGE_BYTES) throw new ExtractionError('unreadable_image');
      chunks.push(chunk as Buffer);
    }
    return Buffer.concat(chunks, size);
  } catch (error) {
    if (signal.aborted) throw new ExtractionError('timeout');
    if ((error as { code?: number }).code === 404) throw new ExtractionError('unreadable_image');
    throw error;
  } finally {
    stream.destroy();
  }
}

export { deleteAccount, deleteSearch, purgeAccount, purgeSearch, queueDeletedAccount } from './deletion.js';
