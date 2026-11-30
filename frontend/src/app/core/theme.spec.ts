import { THEME_KEY, currentTheme, setTheme } from './theme';

function fakeWindow(prefersDark: boolean, stored: string | null = null) {
  document.documentElement.removeAttribute('data-theme');
  document.head.innerHTML = '<meta name="theme-color" content="#f4f6f3"><meta name="theme-color" content="#0f1612">';
  const store = new Map<string, string>(stored ? [[THEME_KEY, stored]] : []);
  return {
    document,
    localStorage: {
      getItem: (k: string) => store.get(k) ?? null,
      setItem: (k: string, v: string) => void store.set(k, v),
    },
    matchMedia: () => ({ matches: prefersDark }),
    store,
  };
}

describe('theme', () => {
  it('follows the device preference until the visitor chooses', () => {
    expect(currentTheme(fakeWindow(true))).toBe('dark');
    expect(currentTheme(fakeWindow(false))).toBe('light');
  });

  it('prefers the choice already applied to the page', () => {
    const win = fakeWindow(true);
    document.documentElement.dataset['theme'] = 'light';
    expect(currentTheme(win)).toBe('light');
  });

  it('applies, remembers and colours the browser UI with the chosen theme', () => {
    const win = fakeWindow(false);
    setTheme(win, 'dark');
    expect(document.documentElement.dataset['theme']).toBe('dark');
    expect(win.store.get(THEME_KEY)).toBe('dark');
    const metas = Array.from(document.querySelectorAll('meta[name="theme-color"]'));
    expect(metas.map((m) => m.getAttribute('content'))).toEqual(['#0f1612', '#0f1612']);
  });

  it('still switches the page when storage is unavailable', () => {
    const win = fakeWindow(false);
    win.localStorage.setItem = () => {
      throw new Error('blocked');
    };
    setTheme(win, 'dark');
    expect(document.documentElement.dataset['theme']).toBe('dark');
  });
});
