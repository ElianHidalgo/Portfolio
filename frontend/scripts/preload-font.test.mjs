import assert from 'node:assert/strict';
import { mkdirSync, mkdtempSync, readFileSync, writeFileSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { join } from 'node:path';
import { test } from 'node:test';
import { preloadFont } from './preload-font.mjs';

const PAGE = '<html><head><base href="/es/"><title>x</title></head><body></body></html>';

function site({ media = ['schibsted-grotesk-latin-wght-normal-ABC123.woff2', 'schibsted-grotesk-latin-ext-wght-normal-DEF456.woff2'] } = {}) {
  const out = mkdtempSync(join(tmpdir(), 'font-'));
  for (const locale of ['es', 'en']) {
    mkdirSync(join(out, locale, 'media'), { recursive: true });
    mkdirSync(join(out, locale, 'projects', 'demo'), { recursive: true });
    for (const file of media) writeFileSync(join(out, locale, 'media', file), 'font');
    writeFileSync(join(out, locale, 'index.html'), PAGE);
    writeFileSync(join(out, locale, 'projects', 'demo', 'index.html'), PAGE);
    writeFileSync(join(out, locale, 'index.csr.html'), PAGE);
  }
  return out;
}

const preloads = (html) => html.match(/<link rel="preload"[^>]*>/g) ?? [];

test('every prerendered page gets exactly one preload of the latin font of its language', () => {
  const out = site();
  preloadFont(out);
  for (const locale of ['es', 'en']) {
    for (const page of [['index.html'], ['projects', 'demo', 'index.html']]) {
      const links = preloads(readFileSync(join(out, locale, ...page), 'utf8'));
      assert.deepEqual(links, [
        '<link rel="preload" as="font" type="font/woff2" crossorigin href="media/schibsted-grotesk-latin-wght-normal-ABC123.woff2">',
      ]);
    }
  }
});

test('running twice does not duplicate the preload', () => {
  const out = site();
  preloadFont(out);
  preloadFont(out);
  assert.equal(preloads(readFileSync(join(out, 'es', 'index.html'), 'utf8')).length, 1);
});

test('fails when a language has no latin font file', () => {
  const out = site({ media: ['schibsted-grotesk-latin-ext-wght-normal-DEF456.woff2'] });
  assert.throws(() => preloadFont(out), /latin/);
});

test('addsPreloadTo404AndAdminShells: client-only shells carry the preload, so their copies do too', () => {
  const out = site();
  for (const locale of ['es', 'en']) writeFileSync(join(out, locale, '404.html'), PAGE);
  mkdirSync(join(out, 'es', 'admin'), { recursive: true });
  writeFileSync(join(out, 'es', 'admin', 'index.html'), PAGE);
  preloadFont(out);
  for (const page of [['es', 'index.csr.html'], ['en', 'index.csr.html'], ['es', '404.html'], ['en', '404.html'], ['es', 'admin', 'index.html']]) {
    assert.equal(preloads(readFileSync(join(out, ...page), 'utf8')).length, 1, page.join('/'));
  }
});

test('failsWhenHeadIsMissing', () => {
  const out = site();
  const path = join(out, 'es', 'projects', 'demo', 'index.html');
  writeFileSync(path, '<html><body></body></html>');
  assert.throws(() => preloadFont(out), (error) => error.message === `No </head> in ${path}`);
});
