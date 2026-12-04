// Firestore Security Rules tests. Requires the Firestore emulator (FIRESTORE_EMULATOR_HOST is set by
// `firebase emulators:exec`). Uses a demo- project id, so nothing can reach a real project.
import { after, before, beforeEach, describe, test } from 'node:test';
import { readFileSync } from 'node:fs';
import {
  assertFails,
  assertSucceeds,
  initializeTestEnvironment,
} from '@firebase/rules-unit-testing';
import {
  Timestamp,
  collection,
  deleteDoc,
  doc,
  getDoc,
  getDocs,
  serverTimestamp,
  setDoc,
  updateDoc,
} from 'firebase/firestore';

let env;

before(async () => {
  env = await initializeTestEnvironment({
    projectId: 'demo-homing',
    firestore: { rules: readFileSync(new URL('../firestore.rules', import.meta.url), 'utf8') },
  });
});

after(async () => {
  await env?.cleanup();
});

beforeEach(async () => {
  await env.clearFirestore();
});

const db = (uid) => (uid ? env.authenticatedContext(uid) : env.unauthenticatedContext()).firestore();

const newProfile = (uid, overrides = {}) => ({
  uid,
  displayName: 'Ana',
  email: 'ana@example.test',
  avatarUrl: null,
  createdAt: serverTimestamp(),
  updatedAt: serverTimestamp(),
  ...overrides,
});

async function seedProfile(uid) {
  await env.withSecurityRulesDisabled(async (ctx) => {
    await setDoc(doc(ctx.firestore(), 'users', uid), {
      uid,
      displayName: 'Ana',
      email: 'ana@example.test',
      avatarUrl: null,
      createdAt: Timestamp.fromMillis(1_700_000_000_000),
      updatedAt: Timestamp.fromMillis(1_700_000_000_000),
    });
  });
}

describe('users/{uid}', () => {
  test('unauthenticated callers can neither read nor create', async () => {
    await seedProfile('alice');
    await assertFails(getDoc(doc(db(null), 'users', 'alice')));
    await assertFails(setDoc(doc(db(null), 'users', 'bob'), newProfile('bob')));
  });

  test('owner creates a profile with server timestamps', async () => {
    await assertSucceeds(setDoc(doc(db('alice'), 'users', 'alice'), newProfile('alice')));
  });

  test('nullable fields may be null but must be present', async () => {
    const alice = db('alice');
    await assertSucceeds(
      setDoc(doc(alice, 'users', 'alice'), newProfile('alice', { displayName: null, email: null })),
    );
    await env.clearFirestore();
    const { avatarUrl, ...missingAvatar } = newProfile('alice');
    await assertFails(setDoc(doc(alice, 'users', 'alice'), missingAvatar));
  });

  test('create is denied for another uid, mismatched uid field, extra keys, or client timestamps', async () => {
    const alice = db('alice');
    await assertFails(setDoc(doc(alice, 'users', 'bob'), newProfile('bob')));
    await assertFails(setDoc(doc(alice, 'users', 'alice'), newProfile('bob')));
    await assertFails(setDoc(doc(alice, 'users', 'alice'), newProfile('alice', { role: 'admin' })));
    await assertFails(
      setDoc(doc(alice, 'users', 'alice'), newProfile('alice', { createdAt: Timestamp.fromMillis(0) })),
    );
    await assertFails(
      setDoc(doc(alice, 'users', 'alice'), newProfile('alice', { updatedAt: Timestamp.fromMillis(0) })),
    );
  });

  test('create is denied for wrong types or oversized values', async () => {
    const alice = db('alice');
    await assertFails(setDoc(doc(alice, 'users', 'alice'), newProfile('alice', { displayName: 42 })));
    await assertFails(setDoc(doc(alice, 'users', 'alice'), newProfile('alice', { displayName: 'a'.repeat(101) })));
    await assertFails(setDoc(doc(alice, 'users', 'alice'), newProfile('alice', { avatarUrl: 'a'.repeat(2049) })));
  });

  test('only the owner can read a profile, and nobody can list profiles', async () => {
    await seedProfile('alice');
    await assertSucceeds(getDoc(doc(db('alice'), 'users', 'alice')));
    await assertFails(getDoc(doc(db('bob'), 'users', 'alice')));
    await assertFails(getDocs(collection(db('alice'), 'users')));
  });

  test('owner updates profile fields with a server updatedAt', async () => {
    await seedProfile('alice');
    await assertSucceeds(
      updateDoc(doc(db('alice'), 'users', 'alice'), {
        displayName: 'Ana Souza',
        email: 'ana@example.test',
        avatarUrl: null,
        updatedAt: serverTimestamp(),
      }),
    );
  });

  test('update is denied for other users, immutable fields, extra keys, or a client updatedAt', async () => {
    await seedProfile('alice');
    const ref = (uid) => doc(db(uid), 'users', 'alice');
    await assertFails(updateDoc(ref('bob'), { displayName: 'Mallory', updatedAt: serverTimestamp() }));
    await assertFails(updateDoc(ref('alice'), { uid: 'bob', updatedAt: serverTimestamp() }));
    await assertFails(updateDoc(ref('alice'), { createdAt: serverTimestamp(), updatedAt: serverTimestamp() }));
    await assertFails(updateDoc(ref('alice'), { role: 'admin', updatedAt: serverTimestamp() }));
    await assertFails(updateDoc(ref('alice'), { displayName: 'Ana' }));
    await assertFails(updateDoc(ref('alice'), { displayName: 'Ana', updatedAt: Timestamp.fromMillis(0) }));
  });

  test('clients cannot delete profiles', async () => {
    await seedProfile('alice');
    await assertFails(deleteDoc(doc(db('alice'), 'users', 'alice')));
  });
});

describe('_health/{uid}', () => {
  test('owner may write and read a nonce', async () => {
    const ref = doc(db('alice'), '_health', 'alice');
    await assertSucceeds(setDoc(ref, { nonce: '123' }));
    await assertSucceeds(getDoc(ref));
  });

  test('other users and extra keys are denied', async () => {
    await assertFails(setDoc(doc(db('bob'), '_health', 'alice'), { nonce: '123' }));
    await assertFails(setDoc(doc(db('alice'), '_health', 'alice'), { nonce: '123', extra: true }));
    await assertFails(getDoc(doc(db(null), '_health', 'alice')));
  });
});

describe('everything else', () => {
  test('is denied by default', async () => {
    await assertFails(getDoc(doc(db('alice'), 'searches', 'any')));
    await assertFails(setDoc(doc(db('alice'), 'searches', 'any'), { name: 'x' }));
  });
});
