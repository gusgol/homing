import * as cheerio from 'cheerio';
import {
  FactSheet,
  LIMITS,
  cleanText,
  imageUrls,
  parseArea,
  parseBrl,
  parseCount,
  parseLocation,
} from './facts.js';

const LISTING_TYPES = [
  'residence', 'apartment', 'house', 'singlefamilyresidence', 'accommodation', 'product', 'offer',
  'realestatelisting', 'place', 'apartmentcomplex', 'landmarksorhistoricalbuildings', 'room', 'suite',
];

export interface ParsedPage {
  sheet: FactSheet;
  /** Visible text, whitespace-collapsed, for the AI step and its evidence checks. */
  text: string;
}

/**
 * Deterministic extraction, most reliable first: schema.org JSON-LD, then OpenGraph/meta tags, then
 * labelled patterns in the visible pt-BR text. Nothing is guessed: ambiguous values stay missing.
 */
export function parsePage(html: string, pageUrl: URL): ParsedPage {
  const $ = cheerio.load(html);
  const sheet = new FactSheet();
  parseJsonLd($, sheet, pageUrl);
  parseMeta($, sheet, pageUrl);
  $('script, style, noscript, template, svg').remove();
  const text = $('body').text().replace(/\s+/g, ' ').trim();
  parseText(text, sheet);
  return { sheet, text };
}

type Node = Record<string, unknown>;

function jsonLdNodes($: cheerio.CheerioAPI): Node[] {
  const nodes: Node[] = [];
  const visit = (value: unknown, depth: number) => {
    if (depth > 6 || value === null || typeof value !== 'object') return;
    if (Array.isArray(value)) {
      value.forEach((item) => visit(item, depth + 1));
      return;
    }
    const node = value as Node;
    nodes.push(node);
    if (node['@graph']) visit(node['@graph'], depth + 1);
  };
  $('script[type="application/ld+json"]').each((_, element) => {
    try {
      visit(JSON.parse($(element).text()), 0);
    } catch {
      // Malformed JSON-LD is common; skip it.
    }
  });
  return nodes;
}

function types(node: Node): string[] {
  const value = node['@type'];
  return (Array.isArray(value) ? value : [value]).filter((t): t is string => typeof t === 'string').map((t) => t.toLowerCase());
}

function first(value: unknown): unknown {
  return Array.isArray(value) ? value[0] : value;
}

function parseJsonLd($: cheerio.CheerioAPI, sheet: FactSheet, pageUrl: URL) {
  const nodes = jsonLdNodes($).filter((node) => types(node).some((t) => LISTING_TYPES.includes(t)));
  for (const node of nodes) {
    sheet.set('title', cleanText(node.name, LIMITS.title), 'structured');
    sheet.set('description', cleanText(node.description, LIMITS.description), 'structured');
    const images = node.image ?? node.photo;
    sheet.set('imageUrls', imageUrls(Array.isArray(images) ? images : [images], pageUrl), 'structured');

    const offers = [node.offers, node.offer].flatMap((o) => (Array.isArray(o) ? o : [o])).filter(Boolean) as Node[];
    if (types(node).includes('offer')) offers.unshift(node);
    for (const offer of offers) {
      const spec = first(offer.priceSpecification) as Node | undefined;
      const currency = offer.priceCurrency ?? spec?.priceCurrency;
      // Only BRL is supported; another currency is never converted.
      if (currency !== undefined && currency !== 'BRL') continue;
      sheet.set('price', parseBrl(offer.price ?? spec?.price), 'structured');
      const business = String(offer.businessFunction ?? '').toLowerCase();
      if (business.includes('lease') || business.includes('rent')) sheet.set('listingType', 'rent', 'structured');
      else if (business.includes('sell')) sheet.set('listingType', 'sale', 'structured');
      // An offer may describe the property itself (itemOffered).
      const item = first(offer.itemOffered) as Node | undefined;
      if (item && typeof item === 'object') parseProperty(item, sheet);
    }
    parseProperty(node, sheet);
  }
}

function parseProperty(node: Node, sheet: FactSheet) {
  const floor = first(node.floorSize) as Node | number | string | undefined;
  if (floor && typeof floor === 'object') {
    const unit = String(floor.unitCode ?? floor.unitText ?? 'MTK').toUpperCase();
    if (unit === 'MTK' || unit === 'M2' || unit === 'M²') sheet.set('areaM2', parseArea(floor.value), 'structured');
  } else {
    sheet.set('areaM2', parseArea(floor), 'structured');
  }
  sheet.set('bedrooms', parseCount(node.numberOfBedrooms ?? node.numberOfRooms), 'structured');
  sheet.set('bathrooms', parseCount(node.numberOfBathroomsTotal ?? node.numberOfFullBathrooms), 'structured');

  const address = first(node.address) as Node | string | undefined;
  if (address && typeof address === 'object') {
    sheet.set('address', cleanText(address.streetAddress, LIMITS.address), 'structured');
    sheet.set('city', cleanText(address.addressLocality, LIMITS.city), 'structured');
    sheet.set('state', cleanText(address.addressRegion, LIMITS.state), 'structured');
    sheet.set('neighborhood', cleanText(address.addressNeighborhood ?? address.neighborhood, LIMITS.neighborhood), 'structured');
  } else {
    sheet.set('address', cleanText(address, LIMITS.address), 'structured');
  }
  const geo = first(node.geo) as Node | undefined;
  if (geo && typeof geo === 'object') sheet.set('location', parseLocation(geo.latitude, geo.longitude), 'structured');
}

function parseMeta($: cheerio.CheerioAPI, sheet: FactSheet, pageUrl: URL) {
  const meta = (name: string) =>
    $(`meta[property="${name}"], meta[name="${name}"]`).first().attr('content') ?? undefined;
  const all = (name: string) =>
    $(`meta[property="${name}"], meta[name="${name}"]`).map((_, el) => $(el).attr('content')).get();

  const title = meta('og:title') ?? meta('twitter:title') ?? $('title').first().text();
  sheet.set('title', cleanText(title, LIMITS.title), 'metadata');
  sheet.set('description', cleanText(meta('og:description') ?? meta('description'), LIMITS.description), 'metadata');
  sheet.set('imageUrls', imageUrls([...all('og:image'), ...all('og:image:url'), ...all('twitter:image')], pageUrl), 'metadata');
  const currency = meta('product:price:currency') ?? meta('og:price:currency');
  if (currency === undefined || currency === 'BRL') {
    sheet.set('price', parseBrl(meta('product:price:amount') ?? meta('og:price:amount')), 'metadata');
  }
  sheet.set(
    'location',
    parseLocation(
      meta('place:location:latitude') ?? meta('og:latitude'),
      meta('place:location:longitude') ?? meta('og:longitude'),
    ),
    'metadata',
  );
  const heading = `${title ?? ''}`.toLowerCase();
  if (/\b(para alugar|aluguel|locação|locacao)\b/.test(heading)) sheet.set('listingType', 'rent', 'metadata');
  else if (/\b(à venda|a venda|para comprar|venda)\b/.test(heading)) sheet.set('listingType', 'sale', 'metadata');
}

const MONEY = String.raw`R\$\s?(\d{1,3}(?:\.\d{3})*(?:,\d{2})?|\d+(?:,\d{2})?)`;

/** Labelled values in the visible text. A label with two different values is ambiguous: skipped. */
function parseText(text: string, sheet: FactSheet) {
  const unique = <T>(values: T[]): T | undefined => {
    const distinct = [...new Set(values.map((v) => JSON.stringify(v)))];
    return distinct.length === 1 ? (JSON.parse(distinct[0]) as T) : undefined;
  };
  const matches = (pattern: RegExp) => [...text.matchAll(pattern)];

  const condo = matches(new RegExp(String.raw`condom[íi]nio\s*:?\s*(?:de\s*)?${MONEY}`, 'gi')).map((m) => parseBrl(m[1]));
  sheet.set('condoFee', unique(condo.filter(Boolean)), 'text');

  const iptu = matches(new RegExp(String.raw`IPTU\s*:?\s*(?:de\s*)?${MONEY}\s*(\/\s*(?:m[êe]s|ano)|anual|mensal)?`, 'gi'));
  sheet.set('iptu', unique(iptu.map((m) => parseBrl(m[1])).filter(Boolean)), 'text');
  const periods = iptu.map((m) => m[2]?.toLowerCase()).filter(Boolean) as string[];
  const period = unique(periods.map((p) => (p.includes('ano') || p.includes('anual') ? 'yearly' : 'monthly')));
  if (sheet.has('iptu')) sheet.set('iptuPeriod', period, 'text');

  const price = matches(new RegExp(String.raw`(?:pre[çc]o|valor|venda|aluguel)\s*:?\s*(?:de\s*)?${MONEY}`, 'gi'));
  sheet.set('price', unique(price.map((m) => parseBrl(m[1])).filter(Boolean)), 'text');

  const labelledArea = matches(/[áa]rea\s+(?:privativa|[úu]til)\s*:?\s*(\d{1,3}(?:\.\d{3})*(?:,\d{1,2})?|\d+(?:[.,]\d{1,2})?)\s*m(?:²|2)/gi);
  const anyArea = matches(/(\d{1,3}(?:\.\d{3})*(?:,\d{1,2})?|\d+(?:[.,]\d{1,2})?)\s*m(?:²|2)(?![\w²])/gi);
  sheet.set('areaM2', unique((labelledArea.length ? labelledArea : anyArea).map((m) => parseArea(m[1])).filter(Boolean)), 'text');

  const count = (pattern: RegExp) => unique(matches(pattern).map((m) => parseCount(m[1])).filter((v) => v !== undefined));
  sheet.set('bedrooms', count(/\b(\d{1,2})\s*(?:quartos?|dormit[óo]rios?|dorms?\b)/gi), 'text');
  sheet.set('suites', count(/\b(\d{1,2})\s*su[íi]tes?\b/gi), 'text');
  sheet.set('bathrooms', count(/\b(\d{1,2})\s*banheiros?\b/gi), 'text');
  sheet.set('parkingSpaces', count(/\b(\d{1,2})\s*vagas?\b/gi), 'text');
}
