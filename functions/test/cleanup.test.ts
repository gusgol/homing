import { strict as assert } from 'node:assert';
import { test } from 'node:test';
import { cleanUpListing, listingStoragePrefix } from '../src/cleanup.js';
import { imagePath } from '../src/image.js';

test('the Storage prefix covers the original image and never a sibling listing', () => {
  const prefix = listingStoragePrefix('s1', 'l1');
  assert.ok(imagePath('s1', 'l1').startsWith(prefix));
  assert.ok(!imagePath('s1', 'l10').startsWith(prefix));
  assert.ok(!imagePath('s2', 'l1').startsWith(prefix));
});

test('clean-up deletes the files and the child documents of exactly that listing', async () => {
  const calls: string[] = [];
  await cleanUpListing(
    {
      deleteFiles: async (prefix) => void calls.push(`files:${prefix}`),
      deleteChildren: async (path) => void calls.push(`docs:${path}`),
    },
    's1',
    'l1',
  );
  assert.deepEqual(calls, ['files:searches/s1/listings/l1/', 'docs:searches/s1/listings/l1']);
});

test('a failed step fails the run, so the trigger retries it', async () => {
  await assert.rejects(
    cleanUpListing(
      {
        deleteFiles: async () => {
          throw new Error('storage unavailable');
        },
        deleteChildren: async () => {},
      },
      's1',
      'l1',
    ),
    /storage unavailable/,
  );
});
