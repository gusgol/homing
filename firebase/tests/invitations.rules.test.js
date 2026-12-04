// Security Rules tests for invitations, joining, removing, and leaving (issue #5). Own demo project id so
// it can run in parallel with the other rules test files against the same emulator.
import { after, before, beforeEach, describe, test } from 'node:test';
import { readFileSync } from 'node:fs';
import { createHash } from 'node:crypto';
import {
  assertFails,
  assertSucceeds,
  initializeTestEnvironment,
} from '@firebase/rules-unit-testing';
import {
  Timestamp,
  arrayRemove,
  arrayUnion,
  collection,
  deleteDoc,
  doc,
  getDoc,
  getDocs,
  serverTimestamp,
  setDoc,
  updateDoc,
  writeBatch,
} from 'firebase/firestore';

let env;

before(async () => {
  env = await initializeTestEnvironment({
    projectId: 'demo-homing-invitations',
    firestore: { rules: readFileSync(new URL('../firestore.rules', import.meta.url), 'utf8') },
  });
});

after(async () => {
  await env?.cleanup();
});

beforeEach(async () => {
  await env.clearFirestore();
  await seed();
});

const EMAILS = {
  alice: 'alice@example.com',
  bob: 'bob@example.com',
  carol: 'carol@example.com',
  dave: 'dave@example.com',
};

const db = (uid) =>
  (uid ? env.authenticatedContext(uid, { email: EMAILS[uid] }) : env.unauthenticatedContext()).firestore();

const hash = (token) => createHash('sha256').update(token).digest('hex');
const TOKEN = 'a'.repeat(64);
const INVITE = hash(TOKEN);
const OTHER_INVITE = hash('b'.repeat(64));

const now = () => Timestamp.now();
const daysAgo = (days) => Timestamp.fromMillis(Date.now() - days * 24 * 60 * 60 * 1000);

const invitation = (overrides = {}) => ({
  email: EMAILS.carol,
  role: 'member',
  searchName: 'Next apartment',
  invitedBy: 'alice',
  invitedByName: 'Alice',
  createdAt: serverTimestamp(),
  acceptedBy: null,
  acceptedAt: null,
  revokedAt: null,
  ...overrides,
});

/**
 * Alice owns s1 (Bob is a member); Dave owns s2. Carol has a pending invitation to s1 (INVITE). Seeded
 * with rules disabled so each test starts from a known state.
 */
async function seed(invitationOverrides = {}) {
  await env.withSecurityRulesDisabled(async (ctx) => {
    const fs = ctx.firestore();
    const search = (ownerId, memberIds) => ({
      name: 'Next apartment',
      description: null,
      ownerId,
      memberIds,
      createdAt: now(),
      updatedAt: now(),
    });
    const member = (uid, role) => ({ uid, role, displayName: uid, joinedAt: now() });
    await setDoc(doc(fs, 'searches', 's1'), search('alice', ['alice', 'bob']));
    await setDoc(doc(fs, 'searches', 's1', 'members', 'alice'), member('alice', 'owner'));
    await setDoc(doc(fs, 'searches', 's1', 'members', 'bob'), { ...member('bob', 'member'), invitationId: OTHER_INVITE });
    await setDoc(doc(fs, 'searches', 's2'), search('dave', ['dave']));
    await setDoc(doc(fs, 'searches', 's2', 'members', 'dave'), member('dave', 'owner'));
    await setDoc(
      doc(fs, 'searches', 's1', 'invitations', INVITE),
      invitation({ createdAt: now(), ...invitationOverrides }),
    );
  });
}

async function reseedInvitation(overrides) {
  await env.withSecurityRulesDisabled(async (ctx) => {
    await setDoc(doc(ctx.firestore(), 'searches', 's1', 'invitations', INVITE), invitation({ createdAt: now(), ...overrides }));
  });
}

/** The client's accept: invitation, memberIds, and the new member document in one batch. */
function accept(fs, uid, { searchId = 's1', invitationId = INVITE, memberOverrides = {}, skip = [] } = {}) {
  const batch = writeBatch(fs);
  if (!skip.includes('invitation')) {
    batch.update(doc(fs, 'searches', searchId, 'invitations', invitationId), {
      acceptedBy: uid,
      acceptedAt: serverTimestamp(),
    });
  }
  if (!skip.includes('search')) {
    batch.update(doc(fs, 'searches', searchId), { memberIds: arrayUnion(uid) });
  }
  if (!skip.includes('member')) {
    batch.set(doc(fs, 'searches', searchId, 'members', uid), {
      uid,
      role: 'member',
      displayName: 'Carol',
      joinedAt: serverTimestamp(),
      invitationId,
      ...memberOverrides,
    });
  }
  return batch.commit();
}

function remove(fs, uid, searchId = 's1') {
  const batch = writeBatch(fs);
  batch.update(doc(fs, 'searches', searchId), { memberIds: arrayRemove(uid) });
  batch.delete(doc(fs, 'searches', searchId, 'members', uid));
  return batch.commit();
}

describe('creating invitations', () => {
  const create = (uid, id = hash('c'.repeat(64)), overrides = {}) =>
    setDoc(doc(db(uid), 'searches', 's1', 'invitations', id), invitation({ invitedBy: uid, ...overrides }));

  test('the owner invites by email', async () => {
    await assertSucceeds(create('alice'));
  });

  test('a member who is not the owner cannot invite', async () => {
    await assertFails(create('bob'));
  });

  test('a non-member cannot invite', async () => {
    await assertFails(create('dave'));
  });

  test('the id must be a SHA-256 hex digest', async () => {
    await assertFails(create('alice', 'not-a-hash'));
    await assertFails(create('alice', TOKEN.toUpperCase()));
  });

  test('the invitation must be pending, for a member role, and well formed', async () => {
    await assertFails(create('alice', undefined, { role: 'owner' }));
    await assertFails(create('alice', undefined, { acceptedBy: 'carol' }));
    await assertFails(create('alice', undefined, { revokedAt: serverTimestamp() }));
    await assertFails(create('alice', undefined, { email: 'Carol@Example.com' }));
    await assertFails(create('alice', undefined, { email: 'not an email' }));
    await assertFails(create('alice', undefined, { email: EMAILS.alice }));
    await assertFails(create('alice', undefined, { searchName: 'Something else' }));
    await assertFails(create('alice', undefined, { invitedBy: 'bob' }));
    await assertFails(create('alice', undefined, { createdAt: daysAgo(1) }));
    await assertFails(create('alice', undefined, { extra: true }));
  });
});

describe('reading invitations', () => {
  test('the invited account reads its invitation by id', async () => {
    await assertSucceeds(getDoc(doc(db('carol'), 'searches', 's1', 'invitations', INVITE)));
  });

  test('another account cannot read it, even with the id', async () => {
    await assertFails(getDoc(doc(db('dave'), 'searches', 's1', 'invitations', INVITE)));
    await assertFails(getDoc(doc(db('bob'), 'searches', 's1', 'invitations', INVITE)));
    await assertFails(getDoc(doc(db(null), 'searches', 's1', 'invitations', INVITE)));
  });

  test('only the owner lists invitations', async () => {
    await assertSucceeds(getDocs(collection(db('alice'), 'searches', 's1', 'invitations')));
    await assertFails(getDocs(collection(db('bob'), 'searches', 's1', 'invitations')));
    await assertFails(getDocs(collection(db('carol'), 'searches', 's1', 'invitations')));
  });
});

describe('accepting', () => {
  test('the invitee joins and can then read only the invited Search', async () => {
    const carol = db('carol');
    await assertFails(getDoc(doc(carol, 'searches', 's1')));
    await assertSucceeds(accept(carol, 'carol'));
    await assertSucceeds(getDoc(doc(carol, 'searches', 's1')));
    await assertSucceeds(getDocs(collection(carol, 'searches', 's1', 'members')));
    await assertFails(getDoc(doc(carol, 'searches', 's2')));
  });

  test('an account with another email cannot accept', async () => {
    await assertFails(accept(db('dave'), 'dave'));
  });

  test('expired invitations are rejected', async () => {
    await reseedInvitation({ createdAt: daysAgo(8) });
    await assertFails(accept(db('carol'), 'carol'));
  });

  test('revoked invitations are rejected', async () => {
    await reseedInvitation({ revokedAt: now() });
    await assertFails(accept(db('carol'), 'carol'));
  });

  test('an invitation works once', async () => {
    const carol = db('carol');
    await assertSucceeds(accept(carol, 'carol'));
    await assertSucceeds(remove(db('alice'), 'carol'));
    await assertFails(accept(carol, 'carol'));
  });

  test('a tampered or unknown invitation id is rejected', async () => {
    await assertFails(accept(db('carol'), 'carol', { invitationId: hash('tampered') }));
  });

  test('an invitation of one Search cannot open another', async () => {
    await assertFails(accept(db('carol'), 'carol', { searchId: 's2' }));
  });

  test('every part of the batch is required', async () => {
    const carol = db('carol');
    await assertFails(accept(carol, 'carol', { skip: ['invitation'] }));
    await assertFails(accept(carol, 'carol', { skip: ['member'] }));
    await assertFails(accept(carol, 'carol', { skip: ['search'] }));
  });

  test('the joiner cannot become owner or add someone else', async () => {
    const carol = db('carol');
    await assertFails(accept(carol, 'carol', { memberOverrides: { role: 'owner' } }));
    const batch = writeBatch(carol);
    batch.update(doc(carol, 'searches', 's1', 'invitations', INVITE), { acceptedBy: 'carol', acceptedAt: serverTimestamp() });
    batch.update(doc(carol, 'searches', 's1'), { memberIds: arrayUnion('carol', 'dave') });
    batch.set(doc(carol, 'searches', 's1', 'members', 'carol'), {
      uid: 'carol', role: 'member', displayName: 'Carol', joinedAt: serverTimestamp(), invitationId: INVITE,
    });
    await assertFails(batch.commit());
  });

  test('nobody joins by writing memberIds alone', async () => {
    await assertFails(updateDoc(doc(db('carol'), 'searches', 's1'), { memberIds: arrayUnion('carol') }));
    await assertFails(updateDoc(doc(db('bob'), 'searches', 's1'), { memberIds: arrayUnion('dave') }));
  });
});

describe('revoking', () => {
  const revoke = (uid) =>
    updateDoc(doc(db(uid), 'searches', 's1', 'invitations', INVITE), { revokedAt: serverTimestamp() });

  test('the owner revokes a pending invitation', async () => {
    await assertSucceeds(revoke('alice'));
    await assertFails(accept(db('carol'), 'carol'));
  });

  test('members and the invitee cannot revoke', async () => {
    await assertFails(revoke('bob'));
    await assertFails(revoke('carol'));
  });

  test('invitations are never deleted from clients', async () => {
    await assertFails(deleteDoc(doc(db('alice'), 'searches', 's1', 'invitations', INVITE)));
  });
});

describe('removing and leaving', () => {
  test('the owner removes a member, whose access ends immediately', async () => {
    const bob = db('bob');
    await assertSucceeds(getDoc(doc(bob, 'searches', 's1')));
    await assertSucceeds(remove(db('alice'), 'bob'));
    await assertFails(getDoc(doc(bob, 'searches', 's1')));
    await assertFails(getDocs(collection(bob, 'searches', 's1', 'members')));
  });

  test('a member cannot remove someone else', async () => {
    await assertFails(remove(db('bob'), 'alice'));
    await env.withSecurityRulesDisabled(async (ctx) => {
      await updateDoc(doc(ctx.firestore(), 'searches', 's1'), { memberIds: ['alice', 'bob', 'carol'] });
    });
    await assertFails(remove(db('bob'), 'carol'));
  });

  test('the owner cannot be removed and cannot leave', async () => {
    await assertFails(remove(db('alice'), 'alice'));
  });

  test('the owner removes one member at a time', async () => {
    await env.withSecurityRulesDisabled(async (ctx) => {
      await updateDoc(doc(ctx.firestore(), 'searches', 's1'), { memberIds: ['alice', 'bob', 'carol'] });
    });
    await assertFails(updateDoc(doc(db('alice'), 'searches', 's1'), { memberIds: ['alice'] }));
  });

  test('membership removal requires deleting the member document in the same batch', async () => {
    for (const caller of ['alice', 'bob']) {
      const fs = db(caller);
      await assertFails(updateDoc(doc(fs, 'searches', 's1'), { memberIds: arrayRemove('bob') }));
      const batch = writeBatch(fs);
      batch.delete(doc(fs, 'searches', 's1', 'members', 'bob'));
      await assertFails(batch.commit());
    }
  });

  test('a member leaves', async () => {
    await assertSucceeds(remove(db('bob'), 'bob'));
    await assertFails(getDoc(doc(db('bob'), 'searches', 's1')));
  });

  test('outsiders cannot remove anyone', async () => {
    await assertFails(remove(db('dave'), 'bob'));
  });
});
