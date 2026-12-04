import dns from 'node:dns';
import type { LookupAddress } from 'node:dns';
import { Agent, errors as undiciErrors, request } from 'undici';
import { ExtractionError } from './errors.js';
import { parsePublicUrl } from './url-safety.js';

export interface FetchPolicy {
  /** Whether a resolved address may be contacted. Production: isPublicAddress. */
  isAllowedAddress: (address: string) => boolean;
  maxBytes: number;
  timeoutMs: number;
  maxRedirects: number;
  userAgent: string;
  /** Accepted media types, e.g. text/html. */
  accept: string[];
  /** Validates every URL, including redirect targets. Tests may relax the host checks. */
  validateUrl?: (raw: string) => URL;
}

export interface FetchedPage {
  finalUrl: URL;
  status: number;
  contentType: string;
  body: string;
}

type LookupCallback = (err: NodeJS.ErrnoException | null, address: string | LookupAddress[], family?: number) => void;

/**
 * DNS lookup that refuses hosts resolving to any non-allowed address. Undici connects to exactly the
 * address returned here, so a rebinding DNS answer can't swap in a private address after validation.
 */
function guardedLookup(isAllowed: (address: string) => boolean) {
  return (hostname: string, options: dns.LookupOptions, callback: LookupCallback) => {
    dns.lookup(hostname, { all: true, verbatim: true }, (err, addresses) => {
      if (err) return callback(err, '', 0);
      const list = addresses as LookupAddress[];
      if (list.length === 0 || list.some((entry) => !isAllowed(entry.address))) {
        const blocked = new Error(`Blocked address for ${hostname}`) as NodeJS.ErrnoException;
        blocked.code = 'EBLOCKED';
        return callback(blocked, '', 0);
      }
      if (options.all) return callback(null, list);
      return callback(null, list[0].address, list[0].family);
    });
  };
}

const REDIRECTS = new Set([301, 302, 303, 307, 308]);

/** Fetches a public page with SSRF defenses, size and time limits, and content-type checks. */
export async function safeFetch(rawUrl: string, policy: FetchPolicy): Promise<FetchedPage> {
  const validate = policy.validateUrl ?? parsePublicUrl;
  const agent = new Agent({
    connect: { lookup: guardedLookup(policy.isAllowedAddress) as never, timeout: policy.timeoutMs },
    headersTimeout: policy.timeoutMs,
    bodyTimeout: policy.timeoutMs,
  });
  const signal = AbortSignal.timeout(policy.timeoutMs);
  try {
    let url = validate(rawUrl);
    for (let hop = 0; ; hop++) {
      const response = await send(url, policy, agent, signal);
      if (REDIRECTS.has(response.statusCode)) {
        await response.body.dump();
        const location = header(response.headers, 'location');
        if (!location || hop >= policy.maxRedirects) throw new ExtractionError('http_error', 'Too many redirects');
        // Re-validate every hop: a public page may redirect to an internal address.
        url = validate(new URL(location, url).toString());
        continue;
      }
      return await readPage(url, response, policy);
    }
  } catch (error) {
    throw toExtractionError(error, signal);
  } finally {
    await agent.close().catch(() => undefined);
  }
}

async function send(url: URL, policy: FetchPolicy, agent: Agent, signal: AbortSignal) {
  return request(url, {
    method: 'GET',
    dispatcher: agent,
    signal,
    headers: {
      'user-agent': policy.userAgent,
      accept: policy.accept.join(', '),
      'accept-language': 'pt-BR,pt;q=0.9,en;q=0.5',
    },
  });
}

async function readPage(
  url: URL,
  response: Awaited<ReturnType<typeof request>>,
  policy: FetchPolicy,
): Promise<FetchedPage> {
  const status = response.statusCode;
  if (status === 401 || status === 403) {
    await response.body.dump();
    throw new ExtractionError('login_required');
  }
  if (status === 404 || status === 410) {
    await response.body.dump();
    throw new ExtractionError('page_not_found');
  }
  if (status === 429) {
    await response.body.dump();
    throw new ExtractionError('rate_limited', 'The site is rate limiting us');
  }
  if (status < 200 || status >= 300) {
    await response.body.dump();
    throw new ExtractionError('http_error', `HTTP ${status}`);
  }
  const contentType = (header(response.headers, 'content-type') ?? '').toLowerCase();
  const mediaType = contentType.split(';')[0].trim();
  if (!policy.accept.includes(mediaType)) {
    await response.body.dump();
    throw new ExtractionError('unsupported_content', mediaType || 'missing content-type');
  }
  const declared = Number(header(response.headers, 'content-length') ?? NaN);
  if (Number.isFinite(declared) && declared > policy.maxBytes) {
    await response.body.dump();
    throw new ExtractionError('too_large');
  }
  const chunks: Buffer[] = [];
  let size = 0;
  for await (const chunk of response.body) {
    size += chunk.length;
    if (size > policy.maxBytes) {
      response.body.destroy();
      throw new ExtractionError('too_large');
    }
    chunks.push(chunk as Buffer);
  }
  return { finalUrl: url, status, contentType, body: decode(Buffer.concat(chunks), contentType) };
}

function decode(bytes: Buffer, contentType: string): string {
  const charset = /charset=([^;]+)/i.exec(contentType)?.[1]?.trim().replace(/"/g, '') ?? 'utf-8';
  try {
    return new TextDecoder(charset).decode(bytes);
  } catch {
    return new TextDecoder('utf-8').decode(bytes);
  }
}

function header(headers: Record<string, string | string[] | undefined>, name: string): string | undefined {
  const value = headers[name];
  return Array.isArray(value) ? value[0] : value;
}

function toExtractionError(error: unknown, signal: AbortSignal): ExtractionError {
  if (error instanceof ExtractionError) return error;
  if (signal.aborted) return new ExtractionError('timeout');
  if (
    error instanceof undiciErrors.HeadersTimeoutError ||
    error instanceof undiciErrors.BodyTimeoutError ||
    error instanceof undiciErrors.ConnectTimeoutError
  ) {
    return new ExtractionError('timeout');
  }
  const code = (error as NodeJS.ErrnoException)?.code ?? (error as { cause?: NodeJS.ErrnoException })?.cause?.code;
  if (code === 'EBLOCKED') return new ExtractionError('blocked_url');
  return new ExtractionError('unreachable', String((error as Error)?.message ?? error));
}
