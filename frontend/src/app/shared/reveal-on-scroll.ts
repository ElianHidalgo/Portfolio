/**
 * Fades sections in as they scroll into view. Only sections that start below the fold are
 * hidden (so nothing visible at load flickers), only in the browser and only when the visitor
 * hasn't asked for reduced motion. Prerendered and no-JS pages keep everything visible.
 * Uses opacity/transform only, so it never shifts the layout.
 */
/** The parts of `window` this needs (an interface so tests can pass a stand-in). */
export interface RevealWindow {
  innerHeight: number;
  IntersectionObserver?: typeof IntersectionObserver;
  matchMedia?: (query: string) => { matches: boolean };
}

export function revealSectionsOnScroll(root: ParentNode, win: RevealWindow = window): () => void {
  const Observer = win.IntersectionObserver;
  if (typeof Observer !== 'function' || win.matchMedia?.('(prefers-reduced-motion: reduce)').matches) {
    return () => undefined;
  }
  const below = Array.from(root.querySelectorAll<HTMLElement>('.section')).filter(
    (section) => section.getBoundingClientRect().top > win.innerHeight,
  );
  const observer = new Observer(
    (entries: IntersectionObserverEntry[]) => {
      for (const entry of entries) {
        if (entry.isIntersecting) {
          entry.target.classList.add('is-visible');
          observer.unobserve(entry.target);
        }
      }
    },
    { rootMargin: '0px 0px -10% 0px' },
  );
  for (const section of below) {
    section.classList.add('reveal');
    observer.observe(section);
  }
  return () => observer.disconnect();
}
