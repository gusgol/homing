import { initializeApp } from 'firebase-admin/app';
import { FieldValue, getFirestore } from 'firebase-admin/firestore';
import { onDocumentDeleted, onDocumentWritten } from 'firebase-functions/v2/firestore';
import { defineString } from 'firebase-functions/params';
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
const aiModel = defineString('AI_MODEL', { default: 'gemini-2.5-flash' });
const aiLocation = defineString('AI_LOCATION', { default: 'us-central1' });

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
    const ids = { searchId: event.params.searchId, listingId: event.params.listingId, attempt };

    const claim = await db.runTransaction(async (tx) => {
      const current = (await tx.get(ref)).data() as StoredListing | undefined;
      if (!canClaim(current, attempt)) return 'skip' as const;
      const uid = current?.source?.capturedBy ?? 'unknown';
      const quotaRef = db.collection('extractionQuotas').doc(uid);
      const quota = quotaDecision((await tx.get(quotaRef)).data(), new Date().toISOString().slice(0, 10));
      tx.set(quotaRef, quota.next);
      tx.update(ref, {
        'extraction.status': quota.allowed ? 'processing' : 'failed',
        'extraction.error': quota.allowed ? null : 'rate_limited',
        'extraction.updatedAt': FieldValue.serverTimestamp(),
      });
      return quota.allowed ? ('run' as const) : ('limited' as const);
    });
    if (claim !== 'run') {
      logger.info('Extraction not run', { ...ids, reason: claim });
      return;
    }

    const ai =
      aiExtraction.value() === 'vertex'
        ? vertexModel({ project: process.env.GCLOUD_PROJECT ?? '', location: aiLocation.value(), model: aiModel.value() })
        : undefined;
    const log = (message: string, data?: Record<string, unknown>) => logger.warn(message, { ...ids, ...data });
    const outcome: ExtractionOutcome =
      after!.source?.type === 'image'
        ? await readImageListing({
            // The path is derived from the ids, never read from the document.
            loadImage: () => downloadImage(imagePath(ids.searchId, ids.listingId)),
            ai,
            log,
          })
        : await extractUrl(after!.source?.url ?? '', ai, log);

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
    // Never log the URL, page content or image (they may carry personal data).
    logger.info('Extraction finished', {
      ...ids,
      status: outcome.status,
      error: outcome.error,
      fields: Object.keys(outcome.facts).length,
    });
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
    await cleanUpListing(
      {
        deleteFiles: (prefix) => getStorage().bucket().deleteFiles({ prefix }),
        deleteChildren: (path) => db.recursiveDelete(db.doc(path)),
      },
      searchId,
      listingId,
    );
    logger.info('Deleted listing cleaned up', { searchId, listingId });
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

/** Downloads a source image, refusing anything over the size limit before reading it. */
async function downloadImage(path: string): Promise<Buffer> {
  const file = getStorage().bucket().file(path);
  const [exists] = await file.exists();
  if (!exists) throw new ExtractionError('unreadable_image', 'Source image missing');
  const [metadata] = await file.getMetadata();
  if (Number(metadata.size ?? 0) > MAX_IMAGE_BYTES) throw new ExtractionError('unreadable_image', 'Too large');
  const [bytes] = await file.download();
  return bytes;
}
