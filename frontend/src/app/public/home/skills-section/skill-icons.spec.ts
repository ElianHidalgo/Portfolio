import { SkillCategory } from '../../../core/models/profile';
import { CATEGORY_ICONS, contrastRatio, PAPER_DARK, PAPER_LIGHT, skillIcon, SKILL_ICONS } from './skill-icons';

describe('skillIcon', () => {
  it('matches ignoring case and surrounding spaces', () => {
    expect(skillIcon('  postgresql ', 'DATABASE')).toBe(SKILL_ICONS['postgresql']);
    expect(skillIcon('DOCKER', 'DEVOPS')).toBe(SKILL_ICONS['docker']);
  });

  it('resolves aliases', () => {
    expect(skillIcon('Spring Boot', 'BACKEND')).toBe(SKILL_ICONS['spring boot']);
    expect(skillIcon('.NET MAUI', 'FRONTEND')).toBe(SKILL_ICONS['.net']);
    expect(skillIcon('C#', 'BACKEND')).toBe(SKILL_ICONS['c#']);
    expect(skillIcon('Postgres', 'DATABASE')).toBe(SKILL_ICONS['postgresql']);
  });

  it('falls back to the category icon for an unknown name', () => {
    expect(skillIcon('Banner Ellucian', 'TOOLS')).toBe(CATEGORY_ICONS.TOOLS);
    expect(skillIcon('PL/SQL', 'DATABASE')).toBe(CATEGORY_ICONS.DATABASE);
    expect(skillIcon('Something new', 'FRONTEND')).toBe(CATEGORY_ICONS.FRONTEND);
  });

  it('gives every current skill an icon, with a brand logo for the 17 known ones', () => {
    const current: Array<[string, SkillCategory]> = [
      ['Java', 'BACKEND'], ['Spring Boot', 'BACKEND'], ['C#', 'BACKEND'], ['.NET', 'BACKEND'],
      ['Python', 'BACKEND'], ['Angular', 'FRONTEND'], ['TypeScript', 'FRONTEND'], ['.NET MAUI', 'FRONTEND'],
      ['SQL Server', 'DATABASE'], ['PL/SQL', 'DATABASE'], ['PostgreSQL', 'DATABASE'], ['SQLite', 'DATABASE'],
      ['Docker', 'DEVOPS'], ['Kubernetes', 'DEVOPS'], ['Git', 'DEVOPS'], ['GitHub', 'DEVOPS'],
      ['Linux', 'DEVOPS'], ['Bash', 'DEVOPS'],
      ['Automation Anywhere (RPA)', 'TOOLS'], ['Banner Ellucian', 'TOOLS'], ['Active Directory', 'TOOLS'],
    ];
    const fallbacks = new Set(Object.values(CATEGORY_ICONS));
    const icons = current.map(([name, category]) => skillIcon(name, category));
    icons.forEach((icon) => expect(icon.path.length).toBeGreaterThan(0));
    expect(icons.filter((icon) => !fallbacks.has(icon))).toHaveLength(17);
  });

  it('only keeps brand colours with at least 3:1 contrast against each theme paper', () => {
    for (const icon of [...Object.values(SKILL_ICONS), ...Object.values(CATEGORY_ICONS)]) {
      if (icon.brandLight) expect(contrastRatio(icon.brandLight, PAPER_LIGHT)).toBeGreaterThanOrEqual(3);
      if (icon.brandDark) expect(contrastRatio(icon.brandDark, PAPER_DARK)).toBeGreaterThanOrEqual(3);
    }
    // Near-black logos fall back to the accent on dark paper.
    expect(SKILL_ICONS['github'].brandDark).toBeNull();
  });
});

describe('contrastRatio', () => {
  it('matches known WCAG values', () => {
    expect(contrastRatio('#000000', '#ffffff')).toBeCloseTo(21, 5);
    expect(contrastRatio('#777777', '#777777')).toBeCloseTo(1, 5);
  });
});
