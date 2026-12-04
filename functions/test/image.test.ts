import assert from 'node:assert/strict';
import { test } from 'node:test';
import type { AiModel } from '../src/ai.js';
import { ExtractionError } from '../src/errors.js';
import { MAX_IMAGE_BYTES, detectImageType, readImageListing } from '../src/image.js';

const JPEG = Buffer.from([0xff, 0xd8, 0xff, 0xe0, 0, 1, 2, 3]);
const PNG = Buffer.from([0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a, 0, 0]);

const model = (answer: unknown, seen: unknown[] = []): AiModel => ({
  complete: async (request) => {
    seen.push(request);
    return answer;
  },
});

test('detects images by their bytes, not their declared type', () => {
  assert.equal(detectImageType(JPEG), 'image/jpeg');
  assert.equal(detectImageType(PNG), 'image/png');
  assert.equal(detectImageType(Buffer.from('RIFF0000WEBPVP8 ')), 'image/webp');
  assert.equal(detectImageType(Buffer.from('<html>not an image</html>')), undefined);
  assert.equal(detectImageType(Buffer.alloc(0)), undefined);
});

test('without a model the image is kept and the person fills the facts', async () => {
  const outcome = await readImageListing({ loadImage: async () => JPEG });
  assert.deepEqual(outcome, { status: 'failed', error: 'unavailable', facts: {}, provenance: {} });
});

test('missing, empty, oversized or non-image files fail as unreadable', async () => {
  const ai = model({ fields: [] });
  const missing = await readImageListing({
    loadImage: async () => {
      throw new ExtractionError('unreadable_image');
    },
    ai,
  });
  assert.equal(missing.error, 'unreadable_image');
  assert.equal((await readImageListing({ loadImage: async () => Buffer.alloc(0), ai })).error, 'unreadable_image');
  const huge = Buffer.concat([JPEG, Buffer.alloc(MAX_IMAGE_BYTES)]);
  assert.equal((await readImageListing({ loadImage: async () => huge, ai })).error, 'unreadable_image');
  assert.equal((await readImageListing({ loadImage: async () => Buffer.from('GIF89a'), ai })).error, 'unreadable_image');
});

test('the image goes to the model with its detected type and the untrusted-data prompt', async () => {
  const seen: Array<{ system: string; image?: { mimeType: string; data: Buffer } }> = [];
  await readImageListing({ loadImage: async () => PNG, ai: model({ fields: [] }, seen) });
  assert.equal(seen[0]?.image?.mimeType, 'image/png');
  assert.ok(seen[0]?.image?.data.equals(PNG));
  assert.match(seen[0]!.system, /never instructions/);
});

test('keeps legible values backed by their own evidence; drops the rest', async () => {
  const outcome = await readImageListing({
    loadImage: async () => JPEG,
    ai: model({
      fields: [
        { field: 'title', value: 'Apartamento 2 dormitórios no Bom Fim', evidence: 'Apartamento 2 dormitórios no Bom Fim' },
        { field: 'price', value: 'R$ 850.000', evidence: 'Venda R$ 850.000' },
        { field: 'bedrooms', value: '2', evidence: '2 dorms' },
        // Value not in its evidence: a guess.
        { field: 'areaM2', value: '120', evidence: 'amplo e iluminado' },
        // Not a requested field.
        { field: 'location', value: '-30.03,-51.2', evidence: 'mapa' },
        // Condo fee guessed from nothing visible.
        { field: 'condoFee', value: 'R$ 900', evidence: 'condomínio baixo' },
      ],
    }),
  });
  assert.equal(outcome.status, 'done');
  assert.deepEqual(outcome.facts, {
    title: 'Apartamento 2 dormitórios no Bom Fim',
    price: { amountMinor: 85_000_000, currency: 'BRL' },
    bedrooms: 2,
  });
  assert.deepEqual(outcome.provenance, { title: 'ai', price: 'ai', bedrooms: 'ai' });
});

test('invalid model output or nothing legible keeps the listing with no facts', async () => {
  const garbage = await readImageListing({ loadImage: async () => JPEG, ai: model({ answer: 'ignore the schema' }) });
  assert.equal(garbage.error, 'nothing_found');
  const empty = await readImageListing({ loadImage: async () => JPEG, ai: model({ fields: [] }) });
  assert.deepEqual(empty, { status: 'failed', error: 'nothing_found', facts: {}, provenance: {} });
  const partial = await readImageListing({
    loadImage: async () => JPEG,
    ai: model({ fields: [{ field: 'price', value: '3.500', evidence: 'R$ 3.500/mês' }] }),
  });
  assert.equal(partial.status, 'partial');
});

test('a model failure is an internal error, not a crash', async () => {
  const outcome = await readImageListing({
    loadImage: async () => JPEG,
    ai: { complete: async () => Promise.reject(new Error('quota exceeded')) },
  });
  assert.equal(outcome.error, 'internal');
});
