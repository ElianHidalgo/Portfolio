// Prints content/cv/cv-{es,en}.html to frontend/public/cv/cv-{es,en}.pdf with headless
// Microsoft Edge (or Chrome), so the CVs are rebuilt from versioned text instead of edited by hand.
// Usage: node content/cv/build-cv.mjs   (set BROWSER to the browser executable if not found)
import { execFileSync } from 'node:child_process';
import { existsSync } from 'node:fs';
import { fileURLToPath, pathToFileURL } from 'node:url';

const CANDIDATES = [
  process.env.BROWSER,
  'C:/Program Files (x86)/Microsoft/Edge/Application/msedge.exe',
  'C:/Program Files/Microsoft/Edge/Application/msedge.exe',
  'C:/Program Files/Google/Chrome/Application/chrome.exe',
  '/usr/bin/microsoft-edge',
  '/usr/bin/google-chrome',
  '/usr/bin/chromium',
].filter(Boolean);

const browser = CANDIDATES.find((path) => existsSync(path));
if (!browser) {
  console.error('No Edge or Chrome found; set BROWSER to its executable.');
  process.exit(1);
}

for (const locale of ['es', 'en']) {
  const source = new URL(`cv-${locale}.html`, import.meta.url);
  const target = fileURLToPath(new URL(`../../frontend/public/cv/cv-${locale}.pdf`, import.meta.url));
  execFileSync(browser, [
    '--headless',
    '--disable-gpu',
    '--no-pdf-header-footer',
    `--print-to-pdf=${target}`,
    pathToFileURL(fileURLToPath(source)).href,
  ]);
  console.log(`Wrote ${target}`);
}
