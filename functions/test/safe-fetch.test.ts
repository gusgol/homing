import assert from 'node:assert/strict';
import { createServer, type Server } from 'node:http';
import type { AddressInfo } from 'node:net';
import { after, before, test } from 'node:test';
import { type FetchPolicy, safeFetch } from '../src/safe-fetch.js';
import { parsePublicUrl } from '../src/url-safety.js';

let server: Server;
let base: string;

before(async () => {
  server = createServer((req, res) => {
    const path = req.url ?? '/';
    if (path === '/page') {
      res.writeHead(200, { 'content-type': 'text/html; charset=utf-8' });
      res.end('<html><body>Olá, imóvel</body></html>');
    } else if (path === '/latin1') {
      res.writeHead(200, { 'content-type': 'text/html; charset=iso-8859-1' });
      res.end(Buffer.from('<p>Condomínio</p>', 'latin1'));
    } else if (path === '/big') {
      res.writeHead(200, { 'content-type': 'text/html' });
      res.end('x'.repeat(5000));
    } else if (path === '/json') {
      res.writeHead(200, { 'content-type': 'application/json' });
      res.end('{}');
    } else if (path === '/login') {
      res.writeHead(403, { 'content-type': 'text/html' });
      res.end('login');
    } else if (path === '/gone') {
      res.writeHead(404);
      res.end();
    } else if (path === '/to-page') {
      res.writeHead(302, { location: '/page' });
      res.end();
    } else if (path === '/to-metadata') {
      res.writeHead(302, { location: 'http://169.254.169.254/latest/meta-data/' });
      res.end();
    } else if (path === '/loop') {
      res.writeHead(302, { location: '/loop' });
      res.end();
    } else if (path === '/slow') {
      setTimeout(() => {
        res.writeHead(200, { 'content-type': 'text/html' });
        res.end('late');
      }, 2000);
    } else {
      res.writeHead(500);
      res.end();
    }
  });
  await new Promise<void>((resolve) => server.listen(0, '127.0.0.1', resolve));
  base = `http://127.0.0.1:${(server.address() as AddressInfo).port}`;
});

after(() => {
  server.closeAllConnections();
  server.close();
});

/** The test server is local, so this policy allows exactly 127.0.0.1 and its own URLs, nothing else. */
const policy = (overrides: Partial<FetchPolicy> = {}): FetchPolicy => ({
  isAllowedAddress: (address) => address === '127.0.0.1',
  maxBytes: 1024,
  timeoutMs: 500,
  maxRedirects: 3,
  userAgent: 'test',
  accept: ['text/html'],
  validateUrl: (raw) => (raw.startsWith(base) ? new URL(raw) : parsePublicUrl(raw)),
  ...overrides,
});

const failure = async (promise: Promise<unknown>) => {
  try {
    await promise;
    return 'ok';
  } catch (error) {
    return (error as { code?: string }).code;
  }
};

test('fetches HTML and decodes the declared charset', async () => {
  assert.match((await safeFetch(`${base}/page`, policy())).body, /Olá, imóvel/);
  assert.match((await safeFetch(`${base}/latin1`, policy())).body, /Condomínio/);
});

test('follows redirects, re-validating each hop', async () => {
  const page = await safeFetch(`${base}/to-page`, policy());
  assert.equal(page.finalUrl.pathname, '/page');
  assert.equal(await failure(safeFetch(`${base}/to-metadata`, policy())), 'blocked_url');
  assert.equal(await failure(safeFetch(`${base}/loop`, policy())), 'http_error');
});

test('refuses to connect when DNS resolves to a disallowed address', async () => {
  // localhost resolves to a loopback address, which this policy does not allow.
  const port = new URL(base).port;
  const viaName = policy({ validateUrl: (raw) => new URL(raw), isAllowedAddress: () => false });
  assert.equal(await failure(safeFetch(`http://localhost:${port}/page`, viaName)), 'blocked_url');
});

test('enforces size, content type, status, and time limits', async () => {
  assert.equal(await failure(safeFetch(`${base}/big`, policy())), 'too_large');
  assert.equal(await failure(safeFetch(`${base}/json`, policy())), 'unsupported_content');
  assert.equal(await failure(safeFetch(`${base}/login`, policy())), 'login_required');
  assert.equal(await failure(safeFetch(`${base}/gone`, policy())), 'page_not_found');
  assert.equal(await failure(safeFetch(`${base}/error`, policy())), 'http_error');
  assert.equal(await failure(safeFetch(`${base}/slow`, policy())), 'timeout');
});
