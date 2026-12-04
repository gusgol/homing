// Security Rules tests for searches/{searchId} and its members (issue #4). Uses its own demo project id
// so it can run in parallel with the other rules test files against the same emulator.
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
  query,
  serverTimestamp,
  setDoc,
  updateDoc,
  where,
  writeBatch,
} from 'firebase/firestore';

let env;

before(async () => {
  env = await initializeTestEnvironment({
    projectId: 'demo-homing-searches',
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

const newSearch = (uid, overrides = {}) => ({
  name: 'Next apartment',
  description: null,
  ownerId: uid,
  memberIds: [uid],
  createdAt: serverTimestamp(),
  updatedAt: serverTimestamp(),
  ...overrides,
});

const ownerMember = (uid, overrides = {}) => ({
  uid,
  role: 'owner',
  displayName: 'Ana',
  joinedAt: serverTimestamp(),
  ...overrides,
});

/** The client's create: Search plus the owner's membership in one batch. */
function createSearch(firestore, id, uid, searchOverrides = {}, memberOverrides = {}) {
  const batch = writeBatch(firestore);
  batch.set(doc(firestore, 'searches', id), newSearch(uid, searchOverrides));
  batch.set(doc(firestore, 'searches', id, 'members', uid), ownerMember(uid, memberOverrides));
  return batch.commit();
}

const past = Timestamp.fromMillis(1_700_000_000_000);

/** Alice owns s1; Bob is a second member (as #5 will add); Carol is not a member. */
async function seed() {
  await env.withSecurityRulesDisabled(async (ctx) => {
    const fs = ctx.firestore();
    await setDoc(doc(fs, 'searches', 's1'), {
      name: 'Next apartment',
      description: 'Porto Alegre',
      ownerId: 'alice',
      memberIds: ['alice', 'bob'],
      createdAt: past,
      updatedAt: past,
    });
    await setDoc(doc(fs, 'searches', 's1', 'members', 'alice'), {
      uid: 'alice', role: 'owner', displayName: 'Alice', joinedAt: past,
    });
    await setDoc(doc(fs, 'searches', 's1', 'members', 'bob'), {
      uid: 'bob', role: 'editor', displayName: 'Bob', joinedAt: past,
    });
    await setDoc(doc(fs, 'searches', 's2'), {
      name: 'Beach house',
      description: null,
      ownerId: 'carol',
      memberIds: ['carol'],
      createdAt: past,
      updatedAt: past,
    });
  });
}

describe('creating a Search', () => {
  test('owner creates the Search and their membership atomically', async () => {
    await assertSucceeds(createSearch(db('alice'), 'new', 'alice'));
  });

  test('a Search without the owner membership is rejected', async () => {
    await assertFails(setDoc(doc(db('alice'), 'searches', 'new'), newSearch('alice')));
  });

  test('cannot create a Search owned by, or shared with, someone else', async () => {
    await assertFails(createSearch(db('alice'), 'a', 'alice', { ownerId: 'bob' }));
    await assertFails(createSearch(db('alice'), 'b', 'alice', { memberIds: ['alice', 'bob'] }));
  });

  test('name and description are validated', async () => {
    const alice = db('alice');
    await assertFails(createSearch(alice, 'a', 'alice', { name: '' }));
    await assertFails(createSearch(alice, 'b', 'alice', { name: 'x'.repeat(81) }));
    await assertFails(createSearch(alice, 'c', 'alice', { description: 'x'.repeat(501) }));
    await assertFails(createSearch(alice, 'd', 'alice', { extra: true }));
    await assertSucceeds(createSearch(alice, 'e', 'alice', { name: 'x'.repeat(80), description: 'x'.repeat(500) }));
  });

  test('timestamps must be server timestamps', async () => {
    await assertFails(createSearch(db('alice'), 'a', 'alice', { createdAt: past }));
  });

  test('unauthenticated callers cannot create', async () => {
    await assertFails(createSearch(db(null), 'a', 'alice'));
  });
});

describe('membership', () => {
  test('cannot join an existing Search by writing a membership', async () => {
    await seed();
    const alice = db('alice');
    // Even pairing it with a write that claims ownership of the existing Search is rejected.
    const batch = writeBatch(alice);
    batch.set(doc(alice, 'searches', 's2', 'members', 'alice'), ownerMember('alice'));
    batch.update(doc(alice, 'searches', 's2'), { ownerId: 'alice', memberIds: ['alice'], updatedAt: serverTimestamp() });
    await assertFails(batch.commit());
    await assertFails(setDoc(doc(alice, 'searches', 's2', 'members', 'alice'), ownerMember('alice')));
  });

  test('members can read the member list; others cannot', async () => {
    await seed();
    await assertSucceeds(getDocs(collection(db('bob'), 'searches', 's1', 'members')));
    await assertFails(getDocs(collection(db('carol'), 'searches', 's1', 'members')));
  });

  test('memberships cannot be changed or removed from the client yet', async () => {
    await seed();
    await assertFails(updateDoc(doc(db('alice'), 'searches', 's1', 'members', 'bob'), { role: 'owner' }));
    await assertFails(deleteDoc(doc(db('alice'), 'searches', 's1', 'members', 'bob')));
  });
});

describe('reading Searches', () => {
  test('members read a Search; non-members and signed-out callers cannot', async () => {
    await seed();
    await assertSucceeds(getDoc(doc(db('bob'), 'searches', 's1')));
    await assertFails(getDoc(doc(db('carol'), 'searches', 's1')));
    await assertFails(getDoc(doc(db(null), 'searches', 's1')));
  });

  test('a member lists only Searches they belong to', async () => {
    await seed();
    const mine = await assertSucceeds(
      getDocs(query(collection(db('alice'), 'searches'), where('memberIds', 'array-contains', 'alice'))),
    );
    assert(mine.docs.map((d) => d.id).join() === 's1');
  });

  test('querying someone else\'s Searches, or all Searches, is rejected', async () => {
    await seed();
    await assertFails(
      getDocs(query(collection(db('alice'), 'searches'), where('memberIds', 'array-contains', 'carol'))),
    );
    await assertFails(getDocs(collection(db('alice'), 'searches')));
  });
});

describe('editing a Search', () => {
  test('any member renames it and edits the description', async () => {
    await seed();
    await assertSucceeds(
      updateDoc(doc(db('bob'), 'searches', 's1'), {
        name: 'Our next home',
        description: null,
        updatedAt: serverTimestamp(),
      }),
    );
  });

  test('non-members cannot edit', async () => {
    await seed();
    await assertFails(updateDoc(doc(db('carol'), 'searches', 's1'), { name: 'Mine', updatedAt: serverTimestamp() }));
  });

  test('owner, members, and createdAt cannot be changed by an edit', async () => {
    await seed();
    const bob = db('bob');
    await assertFails(updateDoc(doc(bob, 'searches', 's1'), { ownerId: 'bob', updatedAt: serverTimestamp() }));
    await assertFails(
      updateDoc(doc(bob, 'searches', 's1'), { memberIds: ['alice', 'bob', 'carol'], updatedAt: serverTimestamp() }),
    );
    await assertFails(updateDoc(doc(bob, 'searches', 's1'), { createdAt: serverTimestamp(), updatedAt: serverTimestamp() }));
  });

  test('edits are validated and need a server timestamp', async () => {
    await seed();
    const alice = db('alice');
    await assertFails(updateDoc(doc(alice, 'searches', 's1'), { name: '', updatedAt: serverTimestamp() }));
    await assertFails(updateDoc(doc(alice, 'searches', 's1'), { name: 'Ok' }));
  });

  test('Searches cannot be deleted from the client', async () => {
    await seed();
    await assertFails(deleteDoc(doc(db('alice'), 'searches', 's1')));
  });
});

function assert(condition) {
  if (!condition) throw new Error('assertion failed');
}
