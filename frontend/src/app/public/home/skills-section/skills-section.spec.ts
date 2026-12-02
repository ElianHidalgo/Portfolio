import { TestBed } from '@angular/core/testing';
import { Profile } from '../../../core/models/profile';
import { SkillsSection } from './skills-section';

const profile = {
  experience: [],
  certifications: [],
  skills: [
    { id: 1, name: 'Python', category: 'BACKEND' },
    { id: 3, name: 'Java', category: 'BACKEND' },
    { id: 2, name: 'Banner Ellucian', category: 'TOOLS' },
  ],
} as unknown as Profile;

describe('SkillsSection', () => {
  function render() {
    const fixture = TestBed.createComponent(SkillsSection);
    fixture.componentRef.setInput('profile', profile);
    fixture.detectChanges();
    return fixture.nativeElement as HTMLElement;
  }

  it('renders a decorative icon before each skill name', () => {
    const items = Array.from(render().querySelectorAll('.skills__list li'));
    expect(items.map((li) => li.textContent?.trim())).toEqual(['Python', 'Java', 'Banner Ellucian']);
    for (const li of items) {
      const icons = li.querySelectorAll('svg');
      expect(icons).toHaveLength(1);
      expect(icons[0].getAttribute('aria-hidden')).toBe('true');
      expect(icons[0].querySelector('path')?.getAttribute('d')).toBeTruthy();
    }
  });

  it('passes only the brand hover colours that stand out from each theme paper', () => {
    const [python, java, banner] = Array.from(render().querySelectorAll<HTMLElement>('.skills__list li'));
    expect(python.style.getPropertyValue('--brand-light')).toBe('#3776AB');
    expect(python.style.getPropertyValue('--brand-dark')).toBe('#3776AB');
    // Java's orange is too light on the light paper: CSS falls back to the accent there.
    expect(java.style.getPropertyValue('--brand-light')).toBe('');
    expect(java.style.getPropertyValue('--brand-dark')).toBe('#E76F00');
    expect(banner.getAttribute('style')).toBeFalsy();
  });
});
