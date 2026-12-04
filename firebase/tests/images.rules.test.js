// Security Rules tests for listings captured from images (issue #7): the Firestore source shape and the
// Storage rules for the original image, which check Search membership through Firestore.
import { after, before, beforeEach, describe, test } from 'node:test';
import { readFileSync } from 'node:fs';
import {
  assertFails,
  assertSucceeds,
  initializeTestEnvironment,
} from '@firebase/rules-unit-testing';
import { Timestamp, doc, serverTimestamp, setDoc } from 'firebase/firestore';
import { getBytes, ref, uploadBytes } from 'firebase/storage';

let env;

before(async () => {
  env = await initializeTestEnvironment({
    // The Storage emulator resolves firestore.get() in the emulator's own project (package.json --project).
    projectId: 'demo-homing',
    firestore: { rules: readFileSync(new URL('../firestore.rules', import.meta.url), 'utf8') },
    storage: { rules: readFileSync(new URL('../storage.rules', import.meta.url), 'utf8') },
  });
});

after(async () => {
  await env?.cleanup();
});

const PATH = 'searches/s1/listings/l9/source/original.jpg';
const JPEG = new Uint8Array([0xff, 0xd8, 0xff, 0xe0, 1, 2, 3, 4]);

beforeEach(async () => {
  await env.clearFirestore();
  await env.clearStorage();
  await env.withSecurityRulesDisabled(async (ctx) => {
    const fs = ctx.firestore();
    await setDoc(doc(fs, 'searches/s1'), search('alice', ['alice', 'bob']));
    await setDoc(doc(fs, 'searches/s2'), search('dave', ['dave']));
    await uploadBytes(ref(ctx.storage(), 'searches/s1/listings/l1/source/original.jpg'), JPEG, {
      contentType: 'image/jpeg',
    });
  });
});

const ctx = (uid) => (uid ? env.authenticatedContext(uid) : env.unauthenticatedContext());

const search = (ownerId, memberIds) => ({
  name: 'Next apartment',
  description: null,
  ownerId,
  memberIds,
  createdAt: Timestamp.now(),
  updatedAt: Timestamp.now(),
});

const imageCapture = (uid, source = {}) => ({
  source: {
    type: 'image',
    imagePath: PATH,
    capturedBy: uid,
    capturedAt: serverTimestamp(),
    ...source,
  },
  extraction: { status: 'pending', attempt: 0, error: null, updatedAt: serverTimestamp() },
  facts: {},
  provenance: {},
  edited: [],
  reviewed: false,
  createdBy: uid,
  createdAt: serverTimestamp(),
  updatedAt: serverTimestamp(),
});

const upload = (uid, path = PATH, bytes = JPEG, contentType = 'image/jpeg') =>
  uploadBytes(ref(ctx(uid).storage(), path), bytes, { contentType });

describe('image listings in Firestore', () => {
  test('a member creates an image listing pointing at its own image path', async () => {
    await assertSucceeds(setDoc(doc(ctx('bob').firestore(), 'searches/s1/listings/l9'), imageCapture('bob')));
  });

  test('the image path must be the listing\'s own', async () => {
    const fs = ctx('bob').firestore();
    await assertFails(
      setDoc(
        doc(fs, 'searches/s1/listings/l9'),
        imageCapture('bob', { imagePath: 'searches/s1/listings/l1/source/original.jpg' }),
      ),
    );
    await assertFails(
      setDoc(
        doc(fs, 'searches/s1/listings/l9'),
        imageCapture('bob', { imagePath: 'searches/s2/listings/l9/source/original.jpg' }),
      ),
    );
  });

  test('image sources cannot carry extra keys or spoof the author', async () => {
    const fs = ctx('bob').firestore();
    await assertFails(setDoc(doc(fs, 'searches/s1/listings/l9'), imageCapture('bob', { url: 'https://x.example' })));
    await assertFails(setDoc(doc(fs, 'searches/s1/listings/l9'), imageCapture('bob', { capturedBy: 'alice' })));
  });

  test('a non-member cannot create an image listing', async () => {
    await assertFails(setDoc(doc(ctx('dave').firestore(), 'searches/s1/listings/l9'), imageCapture('dave')));
  });
});

describe('source images in Storage', () => {
  test('a member uploads a JPEG to a new listing path and members read it', async () => {
    await assertSucceeds(upload('bob'));
    await assertSucceeds(getBytes(ref(ctx('alice').storage(), PATH)));
  });

  test('non-members and signed-out users can neither upload nor read', async () => {
    await assertFails(upload('dave'));
    await assertFails(upload(null));
    await assertFails(getBytes(ref(ctx('dave').storage(), 'searches/s1/listings/l1/source/original.jpg')));
    await assertFails(getBytes(ref(ctx(null).storage(), 'searches/s1/listings/l1/source/original.jpg')));
  });

  test('only JPEG within 5 MB', async () => {
    await assertFails(upload('bob', PATH, JPEG, 'image/png'));
    await assertFails(upload('bob', PATH, new Uint8Array(5 * 1024 * 1024 + 1), 'image/jpeg'));
    await assertFails(upload('bob', PATH, new Uint8Array(0), 'image/jpeg'));
  });

  test('an existing image is never overwritten or deleted by clients', async () => {
    await assertFails(upload('alice', 'searches/s1/listings/l1/source/original.jpg'));
  });

  test('a pending account deletion blocks both media reads and uploads', async () => {
    await assertSucceeds(getBytes(ref(ctx('bob').storage(), 'searches/s1/listings/l1/source/original.jpg')));
    await env.withSecurityRulesDisabled(async (admin) => {
      await setDoc(doc(admin.firestore(), 'accountDeletions/bob'), { requestedAt: Timestamp.now() });
    });
    await assertFails(getBytes(ref(ctx('bob').storage(), 'searches/s1/listings/l1/source/original.jpg')));
    await assertFails(upload('bob'));
    await assertSucceeds(upload('alice', 'searches/s1/listings/l10/source/original.jpg'));
  });

  test('other paths stay closed', async () => {
    await assertFails(upload('bob', 'searches/s1/listings/l9/source/other.jpg'));
    await assertFails(upload('bob', 'users/bob/avatar.jpg'));
  });
});
