// Waits until the API answers its health check before the prerender starts.
// The API runs on Render's free plan, which sleeps after 15 minutes idle and needs about a
// minute to wake up; without this wait the prerender times out on a sleeping API and the
// Cloudflare build fails. /api/health also checks the database, which the prerender reads.
// Client-only builds (PRERENDER=false) read no API, so they skip the wait.
import { fileURLToPath } from 'node:url';

const withoutTrailingSlash = (url) => url.replace(/\/+$/, '');

/**
 * Polls `${apiUrl}/api/health` until it answers 2xx, or throws once `deadlineMs` has passed.
 * `fetchFn`, `sleep` and `now` are injectable for tests.
 */
export async function waitForApi(
  apiUrl,
  {
    deadlineMs = 5 * 60_000,
    intervalMs = 10_000,
    requestTimeoutMs = 30_000,
    fetchFn = fetch,
    sleep = (ms) => new Promise((resolve) => setTimeout(resolve, ms)),
    now = Date.now,
    log = console.log,
  } = {},
) {
  const url = `${withoutTrailingSlash(apiUrl)}/api/health`;
  const start = now();
  for (let attempt = 1; ; attempt++) {
    let reason;
    try {
      const response = await fetchFn(url, { signal: AbortSignal.timeout(requestTimeoutMs) });
      if (response.ok) {
        log(`API is up (${url}, attempt ${attempt}).`);
        return attempt;
      }
      reason = `HTTP ${response.status}`;
    } catch (error) {
      reason = error?.name === 'TimeoutError' ? 'timed out' : String(error?.message ?? error);
    }
    if (now() - start + intervalMs > deadlineMs) {
      throw new Error(`API not healthy after ${attempt} attempts (${url}): ${reason}`);
    }
    log(`API not ready (attempt ${attempt}: ${reason}); retrying in ${intervalMs / 1000} s.`);
    await sleep(intervalMs);
  }
}

// CLI: node scripts/wait-for-api.mjs (reads API_URL and PRERENDER like the build does).
if (process.argv[1] === fileURLToPath(import.meta.url)) {
  if (process.env.PRERENDER === 'false') {
    console.log('Client-only build: not waiting for the API.');
  } else {
    try {
      await waitForApi(process.env.API_URL || 'http://localhost:8080');
    } catch (error) {
      console.error(error.message);
      process.exit(1);
    }
  }
}
