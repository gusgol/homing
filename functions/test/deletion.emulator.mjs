// Run via firebase emulators:exec with Auth, Functions, Firestore and Storage enabled.
import assert from 'node:assert/strict';
import { randomUUID } from 'node:crypto';
import { setTimeout } from 'node:timers/promises';
import { initializeApp } from 'firebase-admin/app';
import { getFirestore } from 'firebase-admin/firestore';
import { getAuth } from 'firebase-admin/auth';
import { getStorage } from 'firebase-admin/storage';

const projectId = 'demo-homing';
assert.ok(process.env.FIRESTORE_EMULATOR_HOST && process.env.FIREBASE_AUTH_EMULATOR_HOST && process.env.FIREBASE_STORAGE_EMULATOR_HOST);
initializeApp({ projectId, storageBucket: `${projectId}.appspot.com` });
const db = getFirestore();
const bucket = getStorage().bucket();

async function user() {
  const result = await fetch(`http://${process.env.FIREBASE_AUTH_EMULATOR_HOST}/identitytoolkit.googleapis.com/v1/accounts:signUp?key=fake`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ email: `${randomUUID()}@example.test`, password: randomUUID(), returnSecureToken: true }),
  });
  assert.equal(result.status, 200);
  return result.json();
}

async function call(name, data, token) {
  const headers = { 'Content-Type': 'application/json' };
  if (token) headers.Authorization = `Bearer ${token}`;
  return fetch(`http://127.0.0.1:5001/${projectId}/southamerica-east1/${name}`, {
    headers, method: 'POST', body: JSON.stringify({ data }),
  });
}

async function waitFor(check) {
  const deadline = Date.now() + 45_000;
  while (Date.now() < deadline) {
    if (await check()) return;
    await setTimeout(250);
  }
  assert.fail('Timed out waiting for deletion');
}

async function seedSearch(id, ownerId, memberId) {
  const search = db.doc(`searches/${id}`);
  const listing = search.collection('listings').doc('listing');
  const rating = listing.collection('ratings').doc(memberId);
  const comment = listing.collection('comments').doc('comment');
  const media = bucket.file(`${listing.path}/source/original.jpg`);
  await Promise.all([
    search.set({ ownerId, memberIds: [ownerId, memberId] }),
    search.collection('members').doc(ownerId).set({ uid: ownerId }),
    search.collection('members').doc(memberId).set({ uid: memberId }),
    search.collection('invitations').doc('invite').set({ email: 'test@example.test' }),
    listing.set({ createdBy: memberId }),
    rating.set({ uid: memberId, stars: 4 }),
    comment.set({ authorId: memberId, text: 'Synthetic comment' }),
    media.save(Buffer.from([255, 216, 255]), { contentType: 'image/jpeg' }),
  ]);
  return { search, listing, rating, comment, media };
}

async function assertSearchPurged(id, { search, listing, rating, comment, media }) {
  await waitFor(async () => !!(await db.doc(`searchDeletions/${id}`).get()).get('expiresAt'));
  for (const ref of [search, listing, rating, comment]) assert.equal((await ref.get()).exists, false);
  for (const name of ['members', 'invitations']) assert.equal((await search.collection(name).get()).empty, true);
  assert.equal((await media.exists())[0], false);
}

const owner = await user();
const member = await user();
const first = await seedSearch('first', owner.localId, member.localId);
const neighbor = await seedSearch('first-neighbor', owner.localId, member.localId);
assert.equal((await call('deleteSearch', { searchId: 'first' })).status, 401);
assert.equal((await call('deleteSearch', { searchId: 'first' }, member.idToken)).status, 403);
assert.equal((await first.search.get()).exists, true);
assert.equal((await call('deleteSearch', { searchId: 'first' }, owner.idToken)).status, 200);
assert.equal((await call('deleteSearch', { searchId: 'first' }, owner.idToken)).status, 200);
await assertSearchPurged('first', first);
assert.equal((await neighbor.media.exists())[0], true);

const memberOwned = await seedSearch('member-owned', member.localId, owner.localId);
const profile = db.doc(`users/${member.localId}`);
const quota = db.doc(`extractionQuotas/${member.localId}`);
await Promise.all([profile.set({ uid: member.localId }), quota.set({ count: 1 })]);
assert.equal((await call('deleteAccount', { uid: owner.localId })).status, 401);
assert.equal((await call('deleteAccount', { uid: owner.localId }, member.idToken)).status, 200);
await waitFor(async () => !!(await db.doc(`accountDeletions/${member.localId}`).get()).get('expiresAt'));
await assertSearchPurged('member-owned', memberOwned);
assert.equal((await profile.get()).exists, false);
assert.equal((await quota.get()).exists, false);
await assert.rejects(getAuth().getUser(member.localId), { code: 'auth/user-not-found' });
assert.equal((await neighbor.search.get()).get('memberIds').includes(member.localId), false);
assert.equal((await neighbor.search.collection('members').doc(member.localId).get()).exists, false);
assert.equal((await neighbor.rating.get()).exists, false);
assert.equal((await neighbor.comment.get()).exists, false);
assert.equal((await neighbor.listing.get()).exists, true);
assert.equal((await neighbor.media.exists())[0], true);
assert.equal((await getAuth().getUser(owner.localId)).uid, owner.localId);
console.log('Search and account deletion, authorization, and data isolation passed');

const directlyDeleted = await user();
const directProfile = db.doc(`users/${directlyDeleted.localId}`);
await directProfile.set({ uid: directlyDeleted.localId });
await getAuth().deleteUser(directlyDeleted.localId);
await waitFor(async () => !!(await db.doc(`accountDeletions/${directlyDeleted.localId}`).get()).get('expiresAt'));
assert.equal((await directProfile.get()).exists, false);

const day = new Date().toISOString().slice(0, 10);
const globalLimit = db.doc('extractionLimits/global');
await globalLimit.set({ day, count: 500 });
const limited = neighbor.search.collection('listings').doc('limited');
await limited.set({
  source: { type: 'image', capturedBy: owner.localId },
  extraction: { status: 'pending', attempt: 0 },
});
await waitFor(async () => (await limited.get()).get('extraction.status') === 'failed');
assert.equal((await limited.get()).get('extraction.error'), 'rate_limited');
assert.equal((await globalLimit.get()).get('count'), 500);
assert.equal((await db.doc(`extractionQuotas/${owner.localId}`).get()).exists, false);
console.log('Direct Auth deletion and project extraction ceiling passed');

const sibling = bucket.file(`${neighbor.search.path}/listings/listing-sibling/source/original.jpg`);
await sibling.save(Buffer.from([255, 216, 255]), { contentType: 'image/jpeg' });
await Promise.all([
  neighbor.rating.set({ uid: owner.localId, stars: 5 }),
  neighbor.comment.set({ authorId: owner.localId, text: 'Synthetic comment' }),
]);
await neighbor.listing.delete();
await waitFor(async () => !(await neighbor.rating.get()).exists && !(await neighbor.comment.get()).exists && !(await neighbor.media.exists())[0]);
assert.equal((await sibling.exists())[0], true);
console.log('Listing deletion cleared nested evaluations and only its own media');
