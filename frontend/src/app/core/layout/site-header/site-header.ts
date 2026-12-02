import { Component, DestroyRef, LOCALE_ID, afterNextRender, computed, inject, signal } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { NavigationEnd, Router } from '@angular/router';
import { filter, map } from 'rxjs';
import { currentTheme, setTheme } from '../../theme';

@Component({
  selector: 'app-site-header',
  templateUrl: './site-header.html',
  styleUrl: './site-header.scss',
})
export class SiteHeader {
  private readonly router = inject(Router);

  /** Id of the home section currently in view, for the nav indicator (browser only). */
  protected readonly active = signal<string | null>(null);

  /** Whether the dark theme is in effect; null until the browser renders (unknown when prerendering). */
  protected readonly dark = signal<boolean | null>(null);

  protected readonly isSpanish = inject(LOCALE_ID).startsWith('es');

  private readonly url = toSignal(
    this.router.events.pipe(
      filter((event) => event instanceof NavigationEnd),
      map(() => this.router.url),
    ),
    { initialValue: this.router.url },
  );

  /** Same page in the other language: each locale is served under its own prefix (`/es/`, `/en/`). */
  protected readonly otherLanguageHref = computed(() => {
    const path = this.url().split(/[?#]/)[0];
    // Prerendered pages live in folders (projects/<slug>/index.html): link with a trailing
    // slash so static hosts serve them directly instead of redirecting.
    const folderPath = path.endsWith('/') ? path : `${path}/`;
    return `/${this.isSpanish ? 'en' : 'es'}${folderPath}`;
  });

  constructor() {
    const destroyRef = inject(DestroyRef);
    afterNextRender(() => {
      let frame = 0;
      const update = () => {
        frame = 0;
        this.active.set(sectionInView(document, window.innerHeight));
      };
      const onScroll = () => (frame ||= requestAnimationFrame(update));
      window.addEventListener('scroll', onScroll, { passive: true });
      update();

      // Keep the toggle state in step with the device theme while the visitor has not chosen.
      const deviceDark = window.matchMedia('(prefers-color-scheme: dark)');
      const syncTheme = () => this.dark.set(currentTheme(window) === 'dark');
      deviceDark.addEventListener('change', syncTheme);
      syncTheme();

      destroyRef.onDestroy(() => {
        deviceDark.removeEventListener('change', syncTheme);
        window.removeEventListener('scroll', onScroll);
        cancelAnimationFrame(frame);
      });
    });
  }

  protected toggleTheme(): void {
    const dark = !this.dark();
    setTheme(window, dark ? 'dark' : 'light');
    this.dark.set(dark);
  }
}

const NAV_SECTIONS = ['about', 'experience', 'projects', 'skills', 'contact'];

/** The last nav section whose top has passed 40% of the viewport, or null above the first one. */
export function sectionInView(doc: Document, viewportHeight: number): string | null {
  let current: string | null = null;
  for (const id of NAV_SECTIONS) {
    const top = doc.getElementById(id)?.getBoundingClientRect().top;
    if (top !== undefined && top <= viewportHeight * 0.4) {
      current = id;
    }
  }
  return current;
}
