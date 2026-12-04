import robotsParser from 'robots-parser';
import { ExtractionError } from './errors.js';
import { type FetchPolicy, safeFetch } from './safe-fetch.js';

/**
 * Honours robots.txt for our user agent. A missing robots.txt (4xx) allows everything; a failing one
 * (5xx) is treated as "disallow", to stay on the polite side. When the site itself can't be reached the
 * page is never fetched either, and the person sees that real reason (unreachable, timeout).
 */
export async function assertRobotsAllow(url: URL, policy: FetchPolicy, agentToken: string): Promise<void> {
  const robotsUrl = new URL('/robots.txt', url);
  let body = '';
  try {
    const page = await safeFetch(robotsUrl.toString(), {
      ...policy,
      maxBytes: 256 * 1024,
      accept: ['text/plain'],
    });
    body = page.body;
  } catch (error) {
    const code = (error as ExtractionError).code;
    if (code === 'page_not_found' || code === 'login_required' || code === 'unsupported_content') return;
    if (['blocked_url', 'invalid_url', 'unreachable', 'timeout'].includes(code)) throw error;
    throw new ExtractionError('robots_disallowed', `robots.txt unavailable: ${code}`);
  }
  const robots = robotsParser(robotsUrl.toString(), body);
  if (robots.isAllowed(url.toString(), agentToken) === false) throw new ExtractionError('robots_disallowed');
}
