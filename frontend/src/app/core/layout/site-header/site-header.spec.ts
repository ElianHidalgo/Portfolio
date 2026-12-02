import { ApplicationRef, Component, LOCALE_ID } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { SiteHeader } from './site-header';

@Component({ template: '' })
class Blank {}

describe('SiteHeader', () => {
  async function headerAt(url: string): Promise<HTMLElement> {
    TestBed.configureTestingModule({
      providers: [
        provideRouter([
          { path: '', component: Blank },
          { path: 'projects/:slug', component: Blank },
        ]),
        { provide: LOCALE_ID, useValue: 'es' },
      ],
    });
    const harness = await RouterTestingHarness.create();
    await harness.navigateByUrl(url);
    const fixture = TestBed.createComponent(SiteHeader);
    await fixture.whenStable();
    return fixture.nativeElement as HTMLElement;
  }

  it('keeps the current page when switching language', async () => {
    const header = await headerAt('/projects/gamevault');
    const lang = header.querySelector('a.lang-switch');
    expect(lang?.getAttribute('href')).toBe('/en/projects/gamevault/');
  });

  it('switches between the light and dark themes', async () => {
    // jsdom has no matchMedia; the device prefers light here.
    window.matchMedia ??= ((query: string) =>
      ({ matches: false, media: query, addEventListener() {}, removeEventListener() {} }) as unknown as MediaQueryList);
    document.documentElement.dataset['theme'] = 'light';
    const header = await headerAt('/');
    const toggle = header.querySelector<HTMLButtonElement>('button.theme-toggle')!;
    expect(toggle.getAttribute('aria-pressed')).toBe('false');

    toggle.click();
    TestBed.inject(ApplicationRef).tick();
    expect(document.documentElement.dataset['theme']).toBe('dark');
    expect(toggle.getAttribute('aria-pressed')).toBe('true');

    toggle.click();
    TestBed.inject(ApplicationRef).tick();
    expect(document.documentElement.dataset['theme']).toBe('light');
    expect(toggle.getAttribute('aria-pressed')).toBe('false');
    document.documentElement.removeAttribute('data-theme');
  });

  it('links its sections to the home page', async () => {
    const header = await headerAt('/projects/gamevault');
    const links = Array.from(header.querySelectorAll('nav ul a'));
    expect(links.map((a) => a.textContent?.trim())).toEqual(['About', 'Experience', 'Projects', 'Skills', 'Contact']);
    expect(links[2].getAttribute('href')).toBe('./#projects');
    expect(links[4].getAttribute('href')).toBe('./#contact');
  });
});
