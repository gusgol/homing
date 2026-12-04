import { type AiModel, fillWithAi } from './ai.js';
import { ExtractionError, type ExtractionErrorCode } from './errors.js';
import type { Facts, FactKey, FactSource } from './facts.js';
import { parsePage } from './parse.js';
import type { FetchedPage } from './safe-fetch.js';

export interface ExtractionOutcome {
  status: 'done' | 'partial' | 'failed';
  error: ExtractionErrorCode | null;
  facts: Facts;
  provenance: Partial<Record<FactKey, FactSource>>;
}

export interface ExtractDeps {
  /** Fetches the page, enforcing URL safety and robots.txt. */
  fetchPage: (url: string) => Promise<FetchedPage>;
  ai?: AiModel;
  log?: (message: string, data?: Record<string, unknown>) => void;
}

/** The facts that make a listing useful at a glance; with all of them, extraction counts as done. */
const CORE: FactKey[] = ['title', 'price'];

export async function extractListing(url: string, deps: ExtractDeps): Promise<ExtractionOutcome> {
  let page: FetchedPage;
  try {
    page = await deps.fetchPage(url);
  } catch (error) {
    const code = error instanceof ExtractionError ? error.code : 'internal';
    return { status: 'failed', error: code, facts: {}, provenance: {} };
  }
  const { sheet, text } = parsePage(page.body, page.finalUrl);
  if (deps.ai) {
    try {
      await fillWithAi(deps.ai, sheet, text);
    } catch (error) {
      // AI is optional: deterministic results stand on their own.
      deps.log?.('AI extraction failed', { error: String((error as Error)?.message ?? error) });
    }
  }
  const found = Object.keys(sheet.facts).length;
  if (found === 0) return { status: 'failed', error: 'nothing_found', facts: {}, provenance: {} };
  const complete = CORE.every((key) => sheet.has(key)) && (sheet.has('areaM2') || sheet.has('bedrooms'));
  return {
    status: complete ? 'done' : 'partial',
    error: null,
    facts: sheet.facts,
    provenance: sheet.provenance,
  };
}
