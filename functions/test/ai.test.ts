import assert from 'node:assert/strict';
import { test } from 'node:test';
import { type AiModel, MAX_AI_INPUT_CHARS, fillWithAi } from '../src/ai.js';
import { FactSheet } from '../src/facts.js';

const page =
  'Lindo apartamento. Valor de venda R$ 780.000. Condomínio de R$ 920 por mês. Localizado no bairro Jardim Exemplo, Porto Alegre. 2 vagas cobertas.';

const model = (answer: unknown, seen: { user?: string } = {}): AiModel => ({
  async complete(request) {
    seen.user = request.user;
    return answer;
  },
});

test('accepts values whose evidence is quoted from the page and contains the value', async () => {
  const sheet = new FactSheet();
  const accepted = await fillWithAi(
    model({
      fields: [
        { field: 'price', value: '780.000', evidence: 'Valor de venda R$ 780.000' },
        { field: 'condoFee', value: 920, evidence: 'Condomínio de R$ 920 por mês' },
        { field: 'neighborhood', value: 'Jardim Exemplo', evidence: 'no bairro Jardim Exemplo' },
        { field: 'parkingSpaces', value: '2', evidence: '2 vagas cobertas' },
      ],
    }),
    sheet,
    page,
  );
  assert.equal(accepted, 4);
  assert.deepEqual(sheet.facts.price, { amountMinor: 78_000_000, currency: 'BRL' });
  assert.equal(sheet.provenance.neighborhood, 'ai');
});

test('drops hallucinations: invented evidence, values missing from the quote, unrequested fields', async () => {
  const sheet = new FactSheet();
  sheet.set('title', 'Já tenho', 'metadata');
  const accepted = await fillWithAi(
    model({
      fields: [
        { field: 'bedrooms', value: 3, evidence: '3 dormitórios amplos' },
        { field: 'price', value: '650.000', evidence: 'Valor de venda R$ 780.000' },
        { field: 'title', value: 'Outro título', evidence: 'Lindo apartamento' },
        { field: 'location', value: '-30,-51', evidence: 'Porto Alegre' },
        { field: 'areaM2', value: 'cem', evidence: 'Lindo apartamento' },
      ],
    }),
    sheet,
    page,
  );
  assert.equal(accepted, 0);
  assert.deepEqual(Object.keys(sheet.facts), ['title']);
});

test('ignores answers that break the schema', async () => {
  for (const answer of [undefined, 'text', { fields: 'x' }, { fields: [{ field: 'price' }] }]) {
    const sheet = new FactSheet();
    assert.equal(await fillWithAi(model(answer), sheet, page), 0);
  }
});

test('bounds the input and frames page text as data', async () => {
  const seen: { user?: string } = {};
  await fillWithAi(model({ fields: [] }, seen), new FactSheet(), 'x'.repeat(MAX_AI_INPUT_CHARS * 2));
  assert.ok(seen.user!.length < MAX_AI_INPUT_CHARS + 500);
  assert.match(seen.user!, /<page_text>/);
});

test('does not call the model when nothing is missing', async () => {
  const sheet = new FactSheet();
  for (const field of ['title', 'price', 'condoFee', 'iptu', 'areaM2', 'bedrooms', 'suites', 'bathrooms', 'parkingSpaces', 'address', 'neighborhood', 'city', 'state'] as const) {
    sheet.set(field, field === 'price' || field === 'condoFee' || field === 'iptu' ? { amountMinor: 1, currency: 'BRL' } : field.length as never, 'text');
  }
  let called = false;
  await fillWithAi({ complete: async () => ((called = true), { fields: [] }) }, sheet, page);
  assert.equal(called, false);
});
