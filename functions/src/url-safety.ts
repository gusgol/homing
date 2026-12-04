import ipaddr from 'ipaddr.js';
import { ExtractionError } from './errors.js';

export const MAX_URL_LENGTH = 2048;

const BLOCKED_HOSTS = new Set(['localhost', 'metadata', 'metadata.google.internal', 'instance-data']);
const BLOCKED_SUFFIXES = ['.localhost', '.local', '.internal', '.lan', '.home.arpa', '.intranet', '.corp'];

/**
 * Validates a URL before any network access (AGENTS.md §6): http(s) only, no credentials, default ports,
 * and no hostnames or IP literals that point at local, private, or metadata destinations. Hostnames are
 * checked again after DNS resolution, at connect time (see safe-fetch.ts).
 */
export function parsePublicUrl(raw: string): URL {
  if (typeof raw !== 'string' || raw.length === 0 || raw.length > MAX_URL_LENGTH) {
    throw new ExtractionError('invalid_url');
  }
  let url: URL;
  try {
    url = new URL(raw);
  } catch {
    throw new ExtractionError('invalid_url');
  }
  if (url.protocol !== 'http:' && url.protocol !== 'https:') throw new ExtractionError('invalid_url');
  if (url.username || url.password) throw new ExtractionError('blocked_url');
  if (url.port && url.port !== '80' && url.port !== '443') throw new ExtractionError('blocked_url');

  const host = url.hostname.toLowerCase().replace(/\.$/, '');
  if (!host) throw new ExtractionError('invalid_url');
  if (BLOCKED_HOSTS.has(host) || BLOCKED_SUFFIXES.some((suffix) => host.endsWith(suffix))) {
    throw new ExtractionError('blocked_url');
  }
  const literal = host.startsWith('[') ? host.slice(1, -1) : host;
  if (ipaddr.isValid(literal)) {
    // Public IP literals are rare for listings and a common SSRF vector; block them all.
    throw new ExtractionError('blocked_url');
  }
  if (!host.includes('.')) throw new ExtractionError('blocked_url');
  url.hash = '';
  return url;
}

/** True only for globally routable unicast addresses (no private, loopback, link-local, CGNAT, …). */
export function isPublicAddress(address: string): boolean {
  if (!ipaddr.isValid(address)) return false;
  let parsed = ipaddr.parse(address);
  if (parsed.kind() === 'ipv6') {
    const v6 = parsed as ipaddr.IPv6;
    if (v6.isIPv4MappedAddress()) parsed = v6.toIPv4Address();
  }
  return parsed.range() === 'unicast';
}
