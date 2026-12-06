import assert from 'node:assert/strict';
import { test } from 'node:test';
import { waitForApi } from './wait-for-api.mjs';

/** A fake clock: sleeping advances it, so deadlines are tested without waiting. */
function fakeClock() {
  let t = 0;
  return { now: () => t, sleep: async (ms) => void (t += ms) };
}

const silent = () => {};

test('returns on the first healthy answer and calls /api/health once', async () => {
  const urls = [];
  const attempts = await waitForApi('https://api.example/', {
    ...fakeClock(),
    log: silent,
    fetchFn: async (url) => (urls.push(url), { ok: true, status: 200 }),
  });
  assert.equal(attempts, 1);
  assert.deepEqual(urls, ['https://api.example/api/health']);
});

test('retries failures and timeouts until the API wakes up', async () => {
  const answers = [
    () => Promise.reject(Object.assign(new Error('aborted'), { name: 'TimeoutError' })),
    () => Promise.reject(new Error('ECONNRESET')),
    () => Promise.resolve({ ok: false, status: 503 }),
    () => Promise.resolve({ ok: true, status: 200 }),
  ];
  const attempts = await waitForApi('https://api.example', {
    ...fakeClock(),
    log: silent,
    fetchFn: () => answers.shift()(),
  });
  assert.equal(attempts, 4);
});

test('gives up after the deadline with the last reason', async () => {
  const clock = fakeClock();
  await assert.rejects(
    waitForApi('https://api.example', {
      ...clock,
      log: silent,
      deadlineMs: 60_000,
      intervalMs: 10_000,
      fetchFn: async () => ({ ok: false, status: 502 }),
    }),
    /API not healthy after 7 attempts .*HTTP 502/,
  );
  assert.ok(clock.now() <= 60_000);
});
