import assert from 'node:assert/strict';
import { createServer, type Server } from 'node:http';
import type { AddressInfo } from 'node:net';
import { after, before, test } from 'node:test';
import { assertRobotsAllow } from '../src/robots.js';
import type { FetchPolicy } from '../src/safe-fetch.js';

const servers: Server[] = [];
const start = async (robots: { status: number; body?: string }) => {
  const server = createServer((_, res) => {
    res.writeHead(robots.status, { 'content-type': 'text/plain' });
    res.end(robots.body ?? '');
  });
  await new Promise<void>((resolve) => server.listen(0, '127.0.0.1', resolve));
  servers.push(server);
  return `http://127.0.0.1:${(server.address() as AddressInfo).port}`;
};

let disallowing: string;
let allowing: string;
let missing: string;
let failing: string;

before(async () => {
  disallowing = await start({ status: 200, body: 'User-agent: HomingBot\nDisallow: /imovel/\n' });
  allowing = await start({ status: 200, body: 'User-agent: *\nDisallow: /admin\n' });
  missing = await start({ status: 404 });
  failing = await start({ status: 503 });
});

after(() => servers.forEach((s) => (s.closeAllConnections(), s.close())));

const policy: FetchPolicy = {
  isAllowedAddress: (address) => address === '127.0.0.1',
  maxBytes: 10_000,
  timeoutMs: 1000,
  maxRedirects: 2,
  userAgent: 'HomingBot/test',
  accept: ['text/html'],
  validateUrl: (raw) => new URL(raw),
};

const result = async (base: string) => {
  try {
    await assertRobotsAllow(new URL(`${base}/imovel/1`), policy, 'HomingBot');
    return 'allowed';
  } catch (error) {
    return (error as { code?: string }).code;
  }
};

test('honours robots.txt for our agent', async () => {
  assert.equal(await result(disallowing), 'robots_disallowed');
  assert.equal(await result(allowing), 'allowed');
});

test('a missing robots.txt allows; a failing one disallows', async () => {
  assert.equal(await result(missing), 'allowed');
  assert.equal(await result(failing), 'robots_disallowed');
});

test('an unreachable site reports the real reason, not robots', async () => {
  // Nothing listens on port 1; the page would be unreachable too.
  assert.equal(await result('http://127.0.0.1:1'), 'unreachable');
});
