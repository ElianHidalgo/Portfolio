import { RevealWindow, revealSectionsOnScroll } from './reveal-on-scroll';

class FakeObserver {
  static last: FakeObserver;
  observed: Element[] = [];
  constructor(readonly callback: IntersectionObserverCallback) {
    FakeObserver.last = this;
  }
  observe(el: Element) { this.observed.push(el); }
  unobserve(el: Element) { this.observed = this.observed.filter((o) => o !== el); }
  disconnect() { this.observed = []; }
  fire(el: Element) {
    this.callback([{ target: el, isIntersecting: true } as unknown as IntersectionObserverEntry], this as never);
  }
}

function page(tops: number[]) {
  const root = document.createElement('main');
  for (const top of tops) {
    const section = document.createElement('section');
    section.className = 'section';
    section.getBoundingClientRect = () => ({ top }) as DOMRect;
    root.append(section);
  }
  return root;
}

function fakeWindow(reducedMotion = false) {
  return {
    innerHeight: 800,
    IntersectionObserver: FakeObserver,
    matchMedia: () => ({ matches: reducedMotion }),
  } as unknown as RevealWindow;
}

describe('revealSectionsOnScroll', () => {
  it('hides only sections below the fold and shows them once they scroll in', () => {
    const root = page([100, 900, 1600]);
    revealSectionsOnScroll(root, fakeWindow());
    const [first, second, third] = Array.from(root.children);
    expect(first.classList.contains('reveal')).toBe(false);
    expect(second.classList.contains('reveal')).toBe(true);
    expect(third.classList.contains('reveal')).toBe(true);

    FakeObserver.last.fire(second);
    expect(second.classList.contains('is-visible')).toBe(true);
    expect(FakeObserver.last.observed).toEqual([third]);
  });

  it('does nothing when the visitor prefers reduced motion', () => {
    const root = page([100, 900]);
    revealSectionsOnScroll(root, fakeWindow(true));
    expect(root.querySelectorAll('.reveal')).toHaveLength(0);
  });

  it('does nothing without IntersectionObserver', () => {
    const root = page([900]);
    revealSectionsOnScroll(root, { innerHeight: 800 });
    expect(root.querySelectorAll('.reveal')).toHaveLength(0);
  });
});
