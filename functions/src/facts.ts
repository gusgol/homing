/** Listing facts as stored in Firestore (see the client's ListingFacts and ADR 0005). */
export interface Money {
  amountMinor: number;
  currency: 'BRL';
}

export interface Facts {
  title?: string;
  description?: string;
  listingType?: 'sale' | 'rent';
  price?: Money;
  condoFee?: Money;
  iptu?: Money;
  iptuPeriod?: 'monthly' | 'yearly';
  areaM2?: number;
  bedrooms?: number;
  suites?: number;
  bathrooms?: number;
  parkingSpaces?: number;
  address?: string;
  neighborhood?: string;
  city?: string;
  state?: string;
  imageUrls?: string[];
  location?: { latitude: number; longitude: number };
}

export type FactKey = keyof Facts;
export type FactSource = 'structured' | 'metadata' | 'text' | 'ai';

export const FACT_KEYS: FactKey[] = [
  'title', 'description', 'listingType', 'price', 'condoFee', 'iptu', 'iptuPeriod', 'areaM2', 'bedrooms',
  'suites', 'bathrooms', 'parkingSpaces', 'address', 'neighborhood', 'city', 'state', 'imageUrls', 'location',
];

/** Facts plus where each came from. Later sources never overwrite earlier (more reliable) ones. */
export class FactSheet {
  readonly facts: Facts = {};
  readonly provenance: Partial<Record<FactKey, FactSource>> = {};

  set<K extends FactKey>(key: K, value: Facts[K] | undefined | null, source: FactSource): void {
    if (value === undefined || value === null) return;
    if (Array.isArray(value) && value.length === 0) return;
    if (this.facts[key] !== undefined) return;
    this.facts[key] = value;
    this.provenance[key] = source;
  }

  has(key: FactKey): boolean {
    return this.facts[key] !== undefined;
  }

  missing(): FactKey[] {
    return FACT_KEYS.filter((key) => !this.has(key));
  }
}

export const LIMITS = {
  title: 200,
  description: 5000,
  address: 300,
  neighborhood: 120,
  city: 120,
  state: 60,
  images: 20,
  maxCount: 99,
  maxAreaM2: 1_000_000,
  maxAmountMinor: 10_000_000_000_000,
};

export function cleanText(value: unknown, max: number): string | undefined {
  if (typeof value !== 'string') return undefined;
  const text = value.replace(/\s+/g, ' ').trim();
  if (!text) return undefined;
  return text.length > max ? `${text.slice(0, max - 1).trimEnd()}…` : text;
}

/**
 * Parses a Brazilian money amount to centavos. "1.250.000", "1.250.000,00", "R$ 850", "850.00" (dot
 * decimal, as in structured data) and plain numbers. Returns undefined when ambiguous or out of range.
 */
export function parseBrl(value: unknown): Money | undefined {
  let minor: number | undefined;
  if (typeof value === 'number') {
    minor = Number.isFinite(value) ? Math.round(value * 100) : undefined;
  } else if (typeof value === 'string') {
    const text = value.replace(/R\$|\s| /g, '');
    if (/^\d{1,3}(\.\d{3})+(,\d{1,2})?$/.test(text) || /^\d+(,\d{1,2})?$/.test(text)) {
      const [whole, fraction = ''] = text.split(',');
      minor = Number(whole.replace(/\./g, '')) * 100 + Number(fraction.padEnd(2, '0') || '0');
    } else if (/^\d+\.\d{1,2}$/.test(text)) {
      minor = Math.round(Number(text) * 100);
    }
  }
  if (minor === undefined || !Number.isSafeInteger(minor) || minor <= 0 || minor > LIMITS.maxAmountMinor) {
    return undefined;
  }
  return { amountMinor: minor, currency: 'BRL' };
}

export function parseArea(value: unknown): number | undefined {
  let area: number | undefined;
  if (typeof value === 'number') area = value;
  else if (typeof value === 'string') {
    const text = value.replace(/m²|m2|\s/gi, '');
    if (/^\d{1,3}(\.\d{3})+(,\d{1,2})?$/.test(text)) area = Number(text.replace(/\./g, '').replace(',', '.'));
    else if (/^\d+([.,]\d{1,2})?$/.test(text)) area = Number(text.replace(',', '.'));
  }
  if (area === undefined || !Number.isFinite(area) || area <= 0 || area > LIMITS.maxAreaM2) return undefined;
  return Math.round(area * 100) / 100;
}

export function parseCount(value: unknown): number | undefined {
  const count = typeof value === 'number' ? value : typeof value === 'string' ? Number(value.trim()) : NaN;
  return Number.isInteger(count) && count >= 0 && count <= LIMITS.maxCount ? count : undefined;
}

export function parseCoordinate(value: unknown, limit: number): number | undefined {
  const n = typeof value === 'number' ? value : typeof value === 'string' ? Number(value) : NaN;
  return Number.isFinite(n) && Math.abs(n) <= limit ? n : undefined;
}

export function parseLocation(lat: unknown, lng: unknown): Facts['location'] {
  const latitude = parseCoordinate(lat, 90);
  const longitude = parseCoordinate(lng, 180);
  if (latitude === undefined || longitude === undefined) return undefined;
  if (latitude === 0 && longitude === 0) return undefined;
  return { latitude, longitude };
}

export function imageUrls(values: unknown[], base: URL): string[] {
  const urls = new Set<string>();
  for (const value of values) {
    const raw = typeof value === 'string' ? value : (value as { url?: unknown; contentUrl?: unknown })?.url ?? (value as { contentUrl?: unknown })?.contentUrl;
    if (typeof raw !== 'string' || raw.length > 2048) continue;
    try {
      const url = new URL(raw, base);
      if (url.protocol === 'https:' || url.protocol === 'http:') urls.add(url.toString());
    } catch {
      // Not a URL: ignore.
    }
    if (urls.size >= LIMITS.images) break;
  }
  return [...urls];
}
