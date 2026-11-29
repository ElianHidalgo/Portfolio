// Preloads the latin web font in every prerendered page, so the browser fetches it while it
// parses the HTML instead of after it has downloaded and parsed the stylesheet. The file name
// carries a content hash, so the link is written after the build, from what is on disk.
// Same-origin, hence allowed by the CSP (font-src 'self'); `crossorigin` is required for fonts.
// Fails when a language has no latin font file: publishing without the preload would
// silently bring back the late font swap.
import { existsSync, readFileSync, readdirSync, writeFileSync } from 'node:fs';
import { join } from 'node:path';
import { fileURLToPath } from 'node:url';

const LOCALES = ['es', 'en'];
const FONT = /^schibsted-grotesk-latin-wght-normal-[\w-]+\.woff2$/;

export function preloadFont(outDir) {
  for (const locale of LOCALES) {
    const mediaDir = join(outDir, locale, 'media');
    const fonts = existsSync(mediaDir) ? readdirSync(mediaDir).filter((file) => FONT.test(file)) : [];
    if (fonts.length !== 1) {
      throw new Error(`${locale}: expected one latin font file in media/, found ${fonts.length}`);
    }
    // Relative to <base href="/<locale>/">, like every other asset link of the page.
    const link = `<link rel="preload" as="font" type="font/woff2" crossorigin href="media/${fonts[0]}">`;
    for (const file of readdirSync(join(outDir, locale), { recursive: true })) {
      // Every page, including the client-only shell (index.csr.html): copy-root.mjs copies it
      // afterwards to the 404 pages and the admin shells, which then inherit the preload.
      if (!String(file).endsWith('.html')) continue;
      const path = join(outDir, locale, String(file));
      const html = readFileSync(path, 'utf8');
      if (html.includes(link)) continue;
      if (!html.includes('</head>')) throw new Error(`No </head> in ${path}`);
      writeFileSync(path, html.replace('</head>', `${link}</head>`));
    }
  }
}

// CLI: node scripts/preload-font.mjs
if (process.argv[1] === fileURLToPath(import.meta.url)) {
  preloadFont(fileURLToPath(new URL('../dist/frontend/browser', import.meta.url)));
  console.log('Font preload added to the prerendered pages.');
}
