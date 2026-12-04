// Security Rules tests for listings captured from URLs (issue #6). Own demo project id so it can run in
// parallel with the other rules test files against the same emulator.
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
    projectId: 'demo-homing-listings',
    firestore: { rules: readFileSync(new URL('../firestore.rules', import.meta.url), 'utf8') },
  });
});

after(async () => {
  await env?.cleanup();
});

beforeEach(async () => {
  await env.clearFirestore();
  await env.withSecurityRulesDisabled(async (ctx) => {
    const fs = ctx.firestore();
    await setDoc(doc(fs, 'searches/s1'), search('alice', ['alice', 'bob', 'carol']));
    await setDoc(doc(fs, 'searches/s2'), search('dave', ['dave']));
    await setDoc(doc(fs, 'searches/s1/listings/l1'), stored());
  });
});

const db = (uid) => (uid ? env.authenticatedContext(uid) : env.unauthenticatedContext()).firestore();
const minutesAgo = (m) => Timestamp.fromMillis(Date.now() - m * 60 * 1000);

const search = (ownerId, memberIds) => ({
  name: 'Next apartment',
  description: null,
  ownerId,
  memberIds,
  createdAt: Timestamp.now(),
  updatedAt: Timestamp.now(),
});

const capture = (uid, overrides = {}) => ({
  source: {
    type: 'url',
    url: 'https://portal.example/imovel/123',
    host: 'portal.example',
    capturedBy: uid,
    capturedAt: serverTimestamp(),
  },
  extraction: { status: 'pending', attempt: 0, error: null, updatedAt: serverTimestamp() },
  facts: {},
  provenance: {},
  edited: [],
  reviewed: false,
  createdBy: uid,
  createdAt: serverTimestamp(),
  updatedAt: serverTimestamp(),
  ...overrides,
});

/** As the backend leaves it after a partial extraction. */
const stored = (extraction = {}) => ({
  ...capture('alice'),
  source: { ...capture('alice').source, capturedAt: Timestamp.now() },
  extraction: { status: 'partial', attempt: 0, error: null, updatedAt: Timestamp.now(), ...extraction },
  facts: { title: 'Apartamento 2 dormitórios', price: { amountMinor: 85000000, currency: 'BRL' } },
  provenance: { title: 'metadata', price: 'structured' },
  createdAt: Timestamp.now(),
  updatedAt: Timestamp.now(),
});

const facts = {
  title: 'Apartamento no Moinhos',
  description: null,
  listingType: 'sale',
  price: { amountMinor: 125000000, currency: 'BRL' },
  condoFee: { amountMinor: 85000, currency: 'BRL' },
  iptu: null,
  iptuPeriod: 'yearly',
  areaM2: 112.5,
  bedrooms: 2,
  suites: 1,
  bathrooms: 2,
  parkingSpaces: 1,
  address: 'Rua Exemplo, 100',
  neighborhood: 'Moinhos de Vento',
  city: 'Porto Alegre',
  state: 'RS',
  imageUrls: ['https://img.portal.example/1.jpg'],
  location: null,
};

const edit = (uid, overrides = {}) => ({
  facts,
  edited: ['title', 'price'],
  reviewed: true,
  updatedAt: serverTimestamp(),
  updatedBy: uid,
  ...overrides,
});

const retry = (attempt) => ({
  extraction: { status: 'pending', attempt, error: null, updatedAt: serverTimestamp() },
  updatedAt: serverTimestamp(),
});

describe('reading', () => {
  test('members read and list listings of their Search', async () => {
    await assertSucceeds(getDoc(doc(db('bob'), 'searches/s1/listings/l1')));
    await assertSucceeds(getDocs(collection(db('alice'), 'searches/s1/listings')));
  });

  test('non-members and anonymous users cannot', async () => {
    await assertFails(getDoc(doc(db('dave'), 'searches/s1/listings/l1')));
    await assertFails(getDocs(collection(db('dave'), 'searches/s1/listings')));
    await assertFails(getDoc(doc(db(null), 'searches/s1/listings/l1')));
  });
});

describe('capturing', () => {
  test('a member captures a URL with pending extraction', async () => {
    await assertSucceeds(setDoc(doc(db('bob'), 'searches/s1/listings/new'), capture('bob')));
  });

  test('a capture may carry facts the person typed', async () => {
    await assertSucceeds(
      setDoc(doc(db('bob'), 'searches/s1/listings/new'), capture('bob', { facts, edited: ['title'] })),
    );
  });

  test('non-members cannot capture into a Search (cross-Search isolation)', async () => {
    await assertFails(setDoc(doc(db('dave'), 'searches/s1/listings/new'), capture('dave')));
    await assertFails(setDoc(doc(db('alice'), 'searches/s2/listings/new'), capture('alice')));
  });

  test('authorship and timestamps cannot be spoofed', async () => {
    const other = capture('bob');
    await assertFails(
      setDoc(doc(db('bob'), 'searches/s1/listings/a'), { ...other, createdBy: 'alice' }),
    );
    await assertFails(
      setDoc(doc(db('bob'), 'searches/s1/listings/b'), {
        ...other,
        source: { ...other.source, capturedBy: 'alice' },
      }),
    );
    await assertFails(
      setDoc(doc(db('bob'), 'searches/s1/listings/c'), { ...other, createdAt: Timestamp.now() }),
    );
  });

  test('clients cannot fake extraction results or provenance', async () => {
    const base = capture('bob');
    await assertFails(
      setDoc(doc(db('bob'), 'searches/s1/listings/a'), {
        ...base,
        extraction: { ...base.extraction, status: 'done' },
      }),
    );
    await assertFails(
      setDoc(doc(db('bob'), 'searches/s1/listings/b'), { ...base, provenance: { title: 'structured' } }),
    );
  });

  test('only http(s) URLs of bounded size', async () => {
    const base = capture('bob');
    for (const url of ['javascript:alert(1)', 'file:///etc/passwd', 'ftp://x.example/a', `https://x.example/${'a'.repeat(2100)}`]) {
      await assertFails(
        setDoc(doc(db('bob'), `searches/s1/listings/x${url.length}`), { ...base, source: { ...base.source, url } }),
        url.slice(0, 30),
      );
    }
  });

  test('facts are type checked: money in integer minor units of BRL', async () => {
    for (const [key, value] of [
      ['price', { amountMinor: 1250.5, currency: 'BRL' }],
      ['price', { amountMinor: 100, currency: 'USD' }],
      ['price', 1250000],
      ['bedrooms', -1],
      ['bedrooms', 1.5],
      ['areaM2', 0],
      ['listingType', 'auction'],
      ['location', { latitude: 200, longitude: 0 }],
      ['unknown', 'x'],
      ['title', 'x'.repeat(201)],
    ]) {
      await assertFails(
        setDoc(doc(db('bob'), `searches/s1/listings/f-${key}`), capture('bob', { facts: { [key]: value } })),
        key,
      );
    }
  });
});

describe('reviewing and correcting', () => {
  test('any member saves reviewed facts', async () => {
    await assertSucceeds(updateDoc(doc(db('bob'), 'searches/s1/listings/l1'), edit('bob')));
  });

  test('an edit is signed by its author (updatedBy cannot be spoofed or left out)', async () => {
    await assertFails(updateDoc(doc(db('bob'), 'searches/s1/listings/l1'), edit('alice')));
    await assertFails(updateDoc(doc(db('bob'), 'searches/s1/listings/l1'), edit('bob', { updatedBy: null })));
    const { updatedBy, ...unsigned } = edit('bob');
    await assertFails(updateDoc(doc(db('bob'), 'searches/s1/listings/l1'), unsigned));
  });

  test('a non-member cannot edit', async () => {
    await assertFails(updateDoc(doc(db('dave'), 'searches/s1/listings/l1'), edit('dave')));
  });

  test('the source, author, provenance, and extraction are immutable for clients', async () => {
    for (const change of [
      { 'source.url': 'https://other.example/1' },
      { createdBy: 'bob' },
      { provenance: {} },
      { 'extraction.status': 'done' },
    ]) {
      await assertFails(
        updateDoc(doc(db('alice'), 'searches/s1/listings/l1'), { ...change, updatedAt: serverTimestamp() }),
        Object.keys(change)[0],
      );
    }
  });

  test('edited lists only fact fields', async () => {
    await assertFails(updateDoc(doc(db('bob'), 'searches/s1/listings/l1'), edit('bob', { edited: ['createdBy'] })));
  });

});

describe('deleting', () => {
  beforeEach(async () => {
    await env.withSecurityRulesDisabled((ctx) =>
      setDoc(doc(ctx.firestore(), 'searches/s1/listings/byBob'), { ...stored(), createdBy: 'bob' }),
    );
  });

  test('whoever added a listing deletes it', async () => {
    await assertSucceeds(deleteDoc(doc(db('bob'), 'searches/s1/listings/byBob')));
  });

  test('the Search owner deletes any listing in it', async () => {
    await assertSucceeds(deleteDoc(doc(db('alice'), 'searches/s1/listings/byBob')));
  });

  test("other members cannot delete someone else's listing", async () => {
    await assertFails(deleteDoc(doc(db('carol'), 'searches/s1/listings/byBob')));
    await assertFails(deleteDoc(doc(db('bob'), 'searches/s1/listings/l1')));
  });

  test('non-members cannot delete, even a listing they once added', async () => {
    await env.withSecurityRulesDisabled((ctx) =>
      setDoc(doc(ctx.firestore(), 'searches/s1/listings/byDave'), { ...stored(), createdBy: 'dave' }),
    );
    await assertFails(deleteDoc(doc(db('dave'), 'searches/s1/listings/byDave')));
    await assertFails(deleteDoc(doc(db(null), 'searches/s1/listings/byBob')));
  });
});

describe('retrying extraction', () => {
  const setExtraction = (extraction) =>
    env.withSecurityRulesDisabled((ctx) => setDoc(doc(ctx.firestore(), 'searches/s1/listings/l1'), stored(extraction)));

  test('a member retries a failed or partial extraction with the next attempt', async () => {
    await setExtraction({ status: 'failed', error: 'timeout' });
    await assertSucceeds(updateDoc(doc(db('bob'), 'searches/s1/listings/l1'), retry(1)));
  });

  test('the attempt must be exactly the next one, and at most 3', async () => {
    await assertFails(updateDoc(doc(db('bob'), 'searches/s1/listings/l1'), retry(0)));
    await assertFails(updateDoc(doc(db('bob'), 'searches/s1/listings/l1'), retry(2)));
    await setExtraction({ status: 'failed', attempt: 3 });
    await assertFails(updateDoc(doc(db('bob'), 'searches/s1/listings/l1'), retry(4)));
  });

  test('a running extraction can be retried only once it looks stuck', async () => {
    await setExtraction({ status: 'processing', updatedAt: minutesAgo(1) });
    await assertFails(updateDoc(doc(db('bob'), 'searches/s1/listings/l1'), retry(1)));
    await setExtraction({ status: 'processing', updatedAt: minutesAgo(3) });
    await assertSucceeds(updateDoc(doc(db('bob'), 'searches/s1/listings/l1'), retry(1)));
  });

  test('a finished extraction is not retried', async () => {
    await setExtraction({ status: 'done' });
    await assertFails(updateDoc(doc(db('bob'), 'searches/s1/listings/l1'), retry(1)));
  });

  test('non-members cannot retry', async () => {
    await setExtraction({ status: 'failed' });
    await assertFails(updateDoc(doc(db('dave'), 'searches/s1/listings/l1'), retry(1)));
  });
});

describe('backend-only collections', () => {
  test('extraction quotas are invisible to clients', async () => {
    await assertFails(getDoc(doc(db('alice'), 'extractionQuotas/alice')));
    await assertFails(setDoc(doc(db('alice'), 'extractionQuotas/alice'), { count: 0 }));
  });
});
