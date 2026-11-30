export type Theme = 'light' | 'dark';

/** localStorage key; the inline script in index.html reads it before first paint. */
export const THEME_KEY = 'theme';

/** Paper colours per theme (keep in sync with --color-paper in styles.scss). */
const PAPER: Record<Theme, string> = { light: '#f4f6f3', dark: '#0f1612' };

export interface ThemeWindow {
  document: Document;
  localStorage: Pick<Storage, 'setItem'>;
  matchMedia(query: string): { matches: boolean };
}

/** The theme in effect: the visitor's choice if any, otherwise the device preference. */
export function currentTheme(win: ThemeWindow): Theme {
  const chosen = win.document.documentElement.dataset['theme'];
  if (chosen === 'light' || chosen === 'dark') {
    return chosen;
  }
  return win.matchMedia('(prefers-color-scheme: dark)').matches ? 'dark' : 'light';
}

/** Applies a theme to the page and remembers it for the next visit (when storage allows). */
export function setTheme(win: ThemeWindow, theme: Theme): void {
  const doc = win.document;
  doc.documentElement.dataset['theme'] = theme;
  doc.querySelectorAll('meta[name="theme-color"]').forEach((meta) => meta.setAttribute('content', PAPER[theme]));
  try {
    win.localStorage.setItem(THEME_KEY, theme);
  } catch {
    // Private mode or blocked storage: the choice lasts for this page only.
  }
}
