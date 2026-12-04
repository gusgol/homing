import assert from 'node:assert/strict';
import { test } from 'node:test';
import { isPublicAddress, parsePublicUrl } from '../src/url-safety.js';

const code = (fn: () => unknown) => {
  try {
    fn();
    return 'ok';
  } catch (error) {
    return (error as { code?: string }).code;
  }
};

test('accepts public http(s) listing URLs and drops the fragment', () => {
  assert.equal(parsePublicUrl('https://www.portal.example/imovel/1?ref=x#fotos').toString(), 'https://www.portal.example/imovel/1?ref=x');
  assert.equal(code(() => parsePublicUrl('http://portal.example:80/a')), 'ok');
});

test('rejects other schemes and malformed input', () => {
  for (const url of ['ftp://portal.example/a', 'file:///etc/passwd', 'javascript:alert(1)', 'not a url', '', `https://a.example/${'x'.repeat(2100)}`]) {
    assert.equal(code(() => parsePublicUrl(url)), 'invalid_url', url.slice(0, 40));
  }
});

test('rejects local, private, metadata and credentialed destinations', () => {
  for (const url of [
    'http://localhost/a',
    'http://127.0.0.1/',
    'http://10.0.0.5/',
    'http://169.254.169.254/latest/meta-data/',
    'http://[::1]/',
    'http://[fd00::1]/',
    'http://metadata.google.internal/computeMetadata/v1/',
    'http://router.lan/',
    'http://printer.local/',
    'http://intranet/',
    'https://user:pass@portal.example/',
    'https://portal.example:8080/',
    'http://8.8.8.8/',
    'http://0x7f000001/',
  ]) {
    assert.equal(code(() => parsePublicUrl(url)), 'blocked_url', url);
  }
});

test('only globally routable unicast addresses are public', () => {
  for (const ip of ['8.8.8.8', '2001:4860:4860::8888', '200.147.67.142']) assert.ok(isPublicAddress(ip), ip);
  for (const ip of ['127.0.0.1', '10.1.2.3', '172.16.0.1', '192.168.1.1', '169.254.169.254', '100.64.0.1', '0.0.0.0', '::1', 'fe80::1', 'fd12::1', '::ffff:127.0.0.1', '::ffff:10.0.0.1', '224.0.0.1', 'nonsense']) {
    assert.ok(!isPublicAddress(ip), ip);
  }
});
