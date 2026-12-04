import assert from 'node:assert/strict';
import { test } from 'node:test';
import { parseArea, parseBrl } from '../src/facts.js';
import { parsePage } from '../src/parse.js';
import { fixture } from './helpers.js';

const url = new URL('https://www.portal.example/imovel/1');

test('normalizes Brazilian money to integer centavos', () => {
  assert.deepEqual(parseBrl('R$ 1.250.000'), { amountMinor: 125_000_000, currency: 'BRL' });
  assert.deepEqual(parseBrl('1.250.000,50'), { amountMinor: 125_000_050, currency: 'BRL' });
  assert.deepEqual(parseBrl('850'), { amountMinor: 85_000, currency: 'BRL' });
  assert.deepEqual(parseBrl('1250000.00'), { amountMinor: 125_000_000, currency: 'BRL' });
  assert.deepEqual(parseBrl(3500), { amountMinor: 350_000, currency: 'BRL' });
  for (const bad of ['', 'abc', '1.25.0', '12,345', '-5', 0, 'R$ 0']) assert.equal(parseBrl(bad), undefined, String(bad));
});

test('normalizes areas in square metres', () => {
  assert.equal(parseArea('98,5 m²'), 98.5);
  assert.equal(parseArea('1.200'), 1200);
  assert.equal(parseArea(112), 112);
  assert.equal(parseArea('0'), undefined);
});

test('structured data wins, with provenance; text fills what it lacks', () => {
  const { sheet } = parsePage(fixture('jsonld-listing.html'), url);
  assert.deepEqual(sheet.facts, {
    title: 'Apartamento 3 dormitórios com sacada',
    description: 'Apartamento ensolarado, sacada com churrasqueira.',
    imageUrls: ['https://www.portal.example/fotos/1.jpg', 'https://img.portal.example/fotos/2.jpg'],
    price: { amountMinor: 125_000_000, currency: 'BRL' },
    listingType: 'sale',
    areaM2: 98.5,
    bedrooms: 3,
    bathrooms: 2,
    address: 'Rua Fictícia, 123',
    city: 'Porto Alegre',
    state: 'RS',
    location: { latitude: -30.0277, longitude: -51.2287 },
    condoFee: { amountMinor: 85_000, currency: 'BRL' },
    iptu: { amountMinor: 320_000, currency: 'BRL' },
    iptuPeriod: 'yearly',
    suites: 1,
    parkingSpaces: 2,
  });
  assert.equal(sheet.provenance.price, 'structured');
  assert.equal(sheet.provenance.condoFee, 'text');
});

test('labelled text values; scripts are ignored; labelled area beats other areas', () => {
  const { sheet, text } = parsePage(fixture('text-only-listing.html'), url);
  assert.equal(text.includes('tracking'), false);
  assert.equal(sheet.facts.title, 'Casa para alugar - Imobiliária Exemplo');
  assert.equal(sheet.facts.listingType, 'rent');
  assert.deepEqual(sheet.facts.price, { amountMinor: 350_000, currency: 'BRL' });
  assert.equal(sheet.facts.condoFee, undefined, 'R$ 0 is not a fee');
  assert.deepEqual(sheet.facts.iptu, { amountMinor: 15_000, currency: 'BRL' });
  assert.equal(sheet.facts.iptuPeriod, 'monthly');
  assert.equal(sheet.facts.areaM2, 140);
  assert.equal(sheet.facts.bedrooms, 3);
  assert.equal(sheet.facts.bathrooms, 2);
  assert.equal(sheet.facts.location, undefined, 'never inferred from text');
});

test('conflicting values stay missing instead of being guessed', () => {
  const { sheet } = parsePage(fixture('ambiguous-and-injection.html'), url);
  assert.equal(sheet.facts.price, undefined);
  assert.equal(sheet.facts.bedrooms, undefined);
  assert.equal(sheet.facts.areaM2, undefined);
  assert.equal(sheet.facts.location, undefined);
});

test('a page with no content yields nothing', () => {
  assert.deepEqual(parsePage(fixture('empty.html'), url).sheet.facts, {});
});

test('non-BRL prices are dropped, never converted', () => {
  const html = `<script type="application/ld+json">{"@type":"Offer","price":"500000","priceCurrency":"USD"}</script>`;
  assert.equal(parsePage(html, url).sheet.facts.price, undefined);
});
