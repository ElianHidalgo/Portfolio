import { TestBed } from '@angular/core/testing';
import { Experience, Profile } from '../../../core/models/profile';
import { ExperienceSection } from './experience-section';

const JOB: Experience = {
  id: 1,
  role: { es: 'Pasante', en: 'Intern' },
  organization: 'Tecnik.ec',
  startedOn: '2026-02-01',
  endedOn: '2026-03-31',
  metric: { value: { es: '+70', en: '70+' }, label: { es: 'equipos', en: 'workstations' } },
  highlights: { es: ['Uno.'], en: ['First.', 'Second.'] },
};

describe('ExperienceSection', () => {
  async function render(profile: Pick<Profile, 'experience' | 'certifications'>): Promise<HTMLElement> {
    const fixture = TestBed.createComponent(ExperienceSection);
    fixture.componentRef.setInput('profile', profile);
    await fixture.whenStable();
    return fixture.nativeElement as HTMLElement;
  }

  it('shows the role, organization, dates, figure and highlights', async () => {
    const el = await render({ experience: [JOB], certifications: [] });

    expect(el.querySelector('h3')?.textContent).toBe('Intern');
    const meta = el.querySelector('.job__meta')?.textContent?.replace(/\s+/g, ' ');
    expect(meta).toContain('Tecnik.ec');
    expect(meta).toContain('Feb 2026 – Mar 2026');
    expect(el.querySelector('.job__figure')?.textContent).toBe('70+');
    expect(el.querySelectorAll('.job__highlights li').length).toBe(2);
    expect(el.textContent).not.toContain('Certifications');
  });

  it('leaves out the figure when missing, and marks a current job', async () => {
    const el = await render({ experience: [{ ...JOB, metric: null, endedOn: null }], certifications: [] });

    expect(el.querySelector('.job__metric')).toBeNull();
    expect(el.textContent).toContain('present');
  });

  it('lists the certifications', async () => {
    const el = await render({
      experience: [JOB],
      certifications: [{ id: 1, name: 'CCST IT Support', issuer: 'Cisco', year: 2026 }],
    });

    expect(el.querySelector('.certifications li')?.textContent).toContain('CCST IT Support');
    expect(el.querySelector('.certifications__meta')?.textContent).toBe('Cisco, 2026');
  });

  it('renders nothing without experience', async () => {
    const el = await render({ experience: [], certifications: [] });
    expect(el.querySelector('#experience')).toBeNull();
  });
});
