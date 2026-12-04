import { after, before, beforeEach, test } from 'node:test';
import { readFileSync } from 'node:fs';
import { assertFails, assertSucceeds, initializeTestEnvironment } from '@firebase/rules-unit-testing';
import { doc, getDoc, setDoc, updateDoc, deleteDoc, serverTimestamp } from 'firebase/firestore';

let env;
before(async () => { env = await initializeTestEnvironment({ projectId: 'demo-homing-evaluation', firestore: { rules: readFileSync(new URL('../firestore.rules', import.meta.url), 'utf8') } }); });
after(async () => { await env.cleanup(); });
beforeEach(async () => {
  await env.clearFirestore();
  await env.withSecurityRulesDisabled(async ctx => {
    await setDoc(doc(ctx.firestore(), 'searches/s'), { memberIds: ['alice', 'bob'], ownerId: 'alice' });
    await setDoc(doc(ctx.firestore(), 'searches/s/listings/l'), { createdBy: 'alice' });
  });
});
const db = uid => env.authenticatedContext(uid).firestore();
const path = 'searches/s/listings/l';
test('ratings remain independent and cannot be spoofed', async () => {
  const rating = (uid, stars) => ({ uid, stars, updatedAt: serverTimestamp() });
  await Promise.all(['alice', 'bob'].map((uid, i) => assertSucceeds(setDoc(doc(db(uid), `${path}/ratings/${uid}`), rating(uid, i + 3)))));
  await assertFails(setDoc(doc(db('bob'), `${path}/ratings/alice`), rating('alice', 1)));
  await assertFails(setDoc(doc(db('bob'), `${path}/ratings/bob`), rating('bob', 6)));
  await assertFails(getDoc(doc(db('eve'), `${path}/ratings/alice`)));
});
test('comments enforce author, immutable content and member access', async () => {
  const comment = { authorId: 'alice', text: 'Hello', createdAt: serverTimestamp() };
  await assertSucceeds(setDoc(doc(db('alice'), `${path}/comments/c`), comment));
  await assertFails(setDoc(doc(db('bob'), `${path}/comments/d`), comment));
  await assertFails(updateDoc(doc(db('alice'), `${path}/comments/c`), { text: 'changed' }));
  await assertFails(deleteDoc(doc(db('bob'), `${path}/comments/c`)));
  await assertFails(getDoc(doc(db('eve'), `${path}/comments/c`)));
  await assertSucceeds(deleteDoc(doc(db('alice'), `${path}/comments/c`)));
});
test('shared status is signed and restricted to members', async () => {
  await assertSucceeds(updateDoc(doc(db('bob'), path), { status: 'visited', statusUpdatedBy: 'bob', statusUpdatedAt: serverTimestamp() }));
  await assertFails(updateDoc(doc(db('alice'), path), { status: 'new', statusUpdatedBy: 'bob', statusUpdatedAt: serverTimestamp() }));
  await assertFails(updateDoc(doc(db('eve'), path), { status: 'new', statusUpdatedBy: 'eve', statusUpdatedAt: serverTimestamp() }));
});
