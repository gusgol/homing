import { randomUUID } from 'node:crypto';
import { getAuth } from 'firebase-admin/auth';
import { FieldValue, getFirestore, Timestamp } from 'firebase-admin/firestore';
import { getStorage } from 'firebase-admin/storage';
import { logger } from 'firebase-functions';
import { region } from 'firebase-functions/v1';
import { type DocumentSnapshot, onDocumentWritten } from 'firebase-functions/v2/firestore';
import { HttpsError, onCall } from 'firebase-functions/v2/https';

const REGION = 'southamerica-east1';
const callable = { region: REGION, enforceAppCheck: process.env.FUNCTIONS_EMULATOR !== 'true', maxInstances: 5 };
const worker = { region: REGION, retry: true, timeoutSeconds: 540, maxInstances: 5 } as const;
const retentionMs = 30 * 24 * 60 * 60 * 1000;

function caller(uid: string | undefined): string {
  if (!uid) throw new HttpsError('unauthenticated', 'Sign in to continue.');
  return uid;
}

async function queueSearchDeletion(searchId: string, uid: string) {
  const db = getFirestore();
  const search = db.collection('searches').doc(searchId);
  const job = db.collection('searchDeletions').doc(searchId);
  await db.runTransaction(async (tx) => {
    const [snapshot, existing] = await tx.getAll(search, job);
    if (existing.exists && existing.get('ownerId') === uid) return;
    if (snapshot.get('ownerId') !== uid) throw new HttpsError('permission-denied', 'Search owner required.');
    tx.create(job, { ownerId: uid, requestedAt: FieldValue.serverTimestamp() });
    tx.delete(search);
  });
}

export const deleteSearch = onCall(callable, async (request) => {
  const uid = caller(request.auth?.uid);
  const searchId: unknown = request.data?.searchId;
  if (typeof searchId !== 'string' || !/^[A-Za-z0-9_-]{1,128}$/.test(searchId)) {
    throw new HttpsError('invalid-argument', 'Invalid Search ID.');
  }
  return acceptDeletion('search', () => queueSearchDeletion(searchId, uid));
});

async function queueAccountDeletion(uid: string) {
  const db = getFirestore();
  const job = db.collection('accountDeletions').doc(uid);
  await db.runTransaction(async (tx) => {
    if (!(await tx.get(job)).exists) tx.create(job, { requestedAt: FieldValue.serverTimestamp() });
  });
}

export const deleteAccount = onCall(callable, async (request) => {
  const uid = caller(request.auth?.uid);
  const authTime = request.auth?.token.auth_time;
  if (typeof authTime !== 'number' || Date.now() / 1000 - authTime > 300) {
    throw new HttpsError('failed-precondition', 'Sign in again before deleting your account.');
  }
  return acceptDeletion('account', () => queueAccountDeletion(uid));
});

// Also handle individual Firebase Auth deletions performed outside the callable.
export const queueDeletedAccount = region(REGION).runWith({ failurePolicy: true }).auth.user().onDelete(
  (user, context) => processDeletion(context.eventId, 'account', () => queueAccountDeletion(user.uid)),
);

async function acceptDeletion(kind: 'search' | 'account', enqueue: () => Promise<void>) {
  try {
    await enqueue();
  } catch (error) {
    if (error instanceof HttpsError) throw error;
    logger.error('Deletion request failed', { correlationId: randomUUID(), kind, category: 'enqueue_failed' });
    throw new HttpsError('internal', 'Could not queue deletion.');
  }
  return { accepted: true };
}

async function finishJob(path: string) {
  await getFirestore().doc(path).update({ expiresAt: Timestamp.fromMillis(Date.now() + retentionMs) });
}

async function processDeletion(correlationId: string, kind: 'search' | 'account', work: () => Promise<void>) {
  try {
    await work();
    logger.info('Deletion completed', { correlationId, kind });
  } catch {
    logger.error('Deletion failed', { correlationId, kind, category: 'cleanup_failed' });
    throw new Error('Deletion cleanup failed');
  }
}

export const purgeSearch = onDocumentWritten({ ...worker, document: 'searchDeletions/{searchId}' }, async (event) => {
  const { searchId } = event.params;
  const job = pendingJob(event.data?.before, event.data?.after);
  if (!job) return;
  await processDeletion(event.id, 'search', async () => {
    const current = await job.ref.get();
    if (!current.exists || current.get('expiresAt')) return;
    await getStorage().bucket().deleteFiles({ prefix: `searches/${searchId}/` });
    await getFirestore().recursiveDelete(getFirestore().collection('searches').doc(searchId));
    await finishJob(job.ref.path);
  });
});

export const purgeAccount = onDocumentWritten({ ...worker, document: 'accountDeletions/{uid}' }, async (event) => {
  const { uid } = event.params;
  const job = pendingJob(event.data?.before, event.data?.after);
  if (!job) return;
  await processDeletion(event.id, 'account', async () => {
    const current = await job.ref.get();
    if (!current.exists || current.get('expiresAt')) return;
    const db = getFirestore();
    const searches = db.collection('searches');
    await drain(searches.where('ownerId', '==', uid), (search) => queueSearchDeletion(search.id, uid));
    await drain(searches.where('memberIds', 'array-contains', uid), async (search) => {
      await db.runTransaction(async (tx) => {
        const current = await tx.get(search.ref);
        if (!current.exists) return;
        tx.update(search.ref, { memberIds: FieldValue.arrayRemove(uid) });
        tx.delete(search.ref.collection('members').doc(uid));
      });
    });
    // Also remove legacy member documents whose ID had already been removed from memberIds.
    for (const [collection, field] of [['members', 'uid'], ['ratings', 'uid'], ['comments', 'authorId']]) {
      await drain(db.collectionGroup(collection).where(field, '==', uid), async (document) => {
        await document.ref.delete();
      });
    }
    for (const collection of ['users', '_health', 'extractionQuotas']) {
      await db.recursiveDelete(db.collection(collection).doc(uid));
    }
    try {
      await getAuth().deleteUser(uid);
    } catch (error) {
      if ((error as { code?: string }).code !== 'auth/user-not-found') throw error;
    }
    await finishJob(job.ref.path);
  });
});

/** Process bounded pages. Every successful action removes the document from its query. */
async function drain(
  query: FirebaseFirestore.Query,
  remove: (document: FirebaseFirestore.QueryDocumentSnapshot) => Promise<void>,
) {
  while (true) {
    const page = await query.limit(100).get();
    if (page.empty) return;
    for (const document of page.docs) await remove(document);
  }
}

function pendingJob(before: DocumentSnapshot | undefined, after: DocumentSnapshot | undefined) {
  if (!after?.exists || after.get('expiresAt')) return;
  const retry = after.get('retryRequestedAt') as Timestamp | undefined;
  const previous = before?.get('retryRequestedAt') as Timestamp | undefined;
  return !before?.exists || (retry && (!previous || !retry.isEqual(previous))) ? after : undefined;
}
