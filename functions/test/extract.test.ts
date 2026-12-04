import assert from 'node:assert/strict';
import { test } from 'node:test';
import { ExtractionError } from '../src/errors.js';
import { extractListing } from '../src/extract.js';
import type { ExtractionOutcome } from '../src/extract.js';
import { DAILY_QUOTA, canClaim, outcomeUpdate, quotaDecision, shouldExtract } from '../src/listing-store.js';
import { fixture } from './helpers.js';

const page = (name: string) => async (url: string) => ({
  finalUrl: new URL(url),
  status: 200,
  contentType: 'text/html',
  body: fixture(name),
});

test('a complete page is done; a partial one is partial', async () => {
  const done = await extractListing('https://portal.example/1', { fetchPage: page('jsonld-listing.html') });
  assert.equal(done.status, 'done');
  const partial = await extractListing('https://portal.example/2', {
    fetchPage: async (url) => ({ finalUrl: new URL(url), status: 200, contentType: 'text/html', body: '<title>Apartamento</title>' }),
  });
  assert.equal(partial.status, 'partial');
  assert.deepEqual(partial.facts, { title: 'Apartamento' });
});

test('fetch failures and empty pages fail with a reason and no facts', async () => {
  const blocked = await extractListing('http://10.0.0.1/', {
    fetchPage: async () => {
      throw new ExtractionError('blocked_url');
    },
  });
  assert.deepEqual(blocked, { status: 'failed', error: 'blocked_url', facts: {}, provenance: {} });
  const empty = await extractListing('https://portal.example/3', { fetchPage: page('empty.html') });
  assert.equal(empty.error, 'nothing_found');
  const crash = await extractListing('https://portal.example/4', {
    fetchPage: async () => {
      throw new TypeError('boom');
    },
  });
  assert.equal(crash.error, 'internal');
});

test('a failing AI step keeps the deterministic results', async () => {
  const outcome = await extractListing('https://portal.example/5', {
    fetchPage: page('text-only-listing.html'),
    ai: { complete: async () => Promise.reject(new Error('quota')) },
  });
  assert.equal(outcome.status, 'done');
});

test('only a new pending attempt triggers extraction', () => {
  const pending = (attempt: number) => ({ extraction: { status: 'pending', attempt } });
  assert.ok(shouldExtract(undefined, pending(0)));
  assert.ok(shouldExtract({ extraction: { status: 'failed', attempt: 0 } }, pending(1)));
  assert.ok(!shouldExtract(pending(0), pending(0)), 'edit while pending');
  assert.ok(!shouldExtract(pending(0), { extraction: { status: 'processing', attempt: 0 } }));
  assert.ok(!shouldExtract(pending(0), undefined), 'deleted');
});

test('an attempt is claimed once (duplicate deliveries are no-ops)', () => {
  assert.ok(canClaim({ extraction: { status: 'pending', attempt: 1 } }, 1));
  assert.ok(!canClaim({ extraction: { status: 'processing', attempt: 1 } }, 1));
  assert.ok(!canClaim({ extraction: { status: 'pending', attempt: 2 } }, 1));
});

const outcome: ExtractionOutcome = {
  status: 'partial',
  error: null,
  facts: { title: 'Do anúncio', price: { amountMinor: 100, currency: 'BRL' }, bedrooms: 2, imageUrls: [] },
  provenance: { title: 'metadata', price: 'structured', bedrooms: 'text' },
};

test('results fill only empty, unedited facts', () => {
  const update = outcomeUpdate(
    {
      extraction: { status: 'processing', attempt: 0 },
      facts: { title: 'Digitado por alguém', bedrooms: null },
      edited: ['price'],
    },
    0,
    outcome,
  );
  assert.deepEqual(update, {
    'extraction.status': 'partial',
    'extraction.error': null,
    'facts.bedrooms': 2,
    'provenance.bedrooms': 'text',
  });
});

test('stale results (superseded attempt or already finished) are discarded', () => {
  assert.equal(outcomeUpdate({ extraction: { status: 'processing', attempt: 1 } }, 0, outcome), null);
  assert.equal(outcomeUpdate({ extraction: { status: 'partial', attempt: 0 } }, 0, outcome), null);
});

test('daily quota bounds cost per person and resets each day', () => {
  assert.deepEqual(quotaDecision(undefined, '2026-12-04'), { allowed: true, next: { day: '2026-12-04', count: 1 } });
  assert.equal(quotaDecision({ day: '2026-12-04', count: DAILY_QUOTA }, '2026-12-04').allowed, false);
  assert.deepEqual(quotaDecision({ day: '2026-12-03', count: DAILY_QUOTA }, '2026-12-04').next.count, 1);
});
