import type { ExtractionOutcome } from './extract.js';
import { FACT_KEYS, type FactKey } from './facts.js';

/** The listing fields the backend reads and writes (see ADR 0005). */
export interface StoredListing {
  source?: { type?: string; url?: string; capturedBy?: string };
  extraction?: { status?: string; attempt?: number; error?: string | null };
  facts?: Record<string, unknown>;
  provenance?: Record<string, string>;
  edited?: string[];
}

/** Whether a write should start an extraction: a pending attempt not seen before. */
export function shouldExtract(before: StoredListing | undefined, after: StoredListing | undefined): boolean {
  const next = after?.extraction;
  if (!next || next.status !== 'pending' || typeof next.attempt !== 'number') return false;
  const previous = before?.extraction;
  // Same pending attempt as before: an unrelated edit while waiting. The first trigger owns it.
  return !(previous?.status === 'pending' && previous.attempt === next.attempt);
}

/** Claims attempt [attempt] if it is still pending; returns false when another run got there first. */
export function canClaim(current: StoredListing | undefined, attempt: number): boolean {
  return current?.extraction?.status === 'pending' && current.extraction.attempt === attempt;
}

const isEmpty = (value: unknown) =>
  value === undefined || value === null || (Array.isArray(value) && value.length === 0);

/**
 * The update that records an outcome. Idempotent and safe against concurrent edits: it applies only while
 * the listing is still processing the same attempt, and fills only facts that are empty and were never
 * edited by a person. Returns null when the outcome is stale.
 */
export function outcomeUpdate(
  current: StoredListing | undefined,
  attempt: number,
  outcome: ExtractionOutcome,
): Record<string, unknown> | null {
  if (current?.extraction?.status !== 'processing' || current.extraction.attempt !== attempt) return null;
  const edited = new Set(current.edited ?? []);
  const update: Record<string, unknown> = {
    'extraction.status': outcome.status,
    'extraction.error': outcome.error,
  };
  for (const key of FACT_KEYS) {
    const value = outcome.facts[key as FactKey];
    if (isEmpty(value) || edited.has(key) || !isEmpty(current.facts?.[key])) continue;
    update[`facts.${key}`] = value;
    update[`provenance.${key}`] = outcome.provenance[key as FactKey];
  }
  return update;
}

/** Daily extraction quota per person, to bound network and model cost. */
export const DAILY_QUOTA = 50;

export function quotaDecision(
  quota: { day?: string; count?: number } | undefined,
  today: string,
  limit = DAILY_QUOTA,
): { allowed: boolean; next: { day: string; count: number } } {
  const count = quota?.day === today ? (quota.count ?? 0) : 0;
  return count >= limit
    ? { allowed: false, next: { day: today, count } }
    : { allowed: true, next: { day: today, count: count + 1 } };
}
