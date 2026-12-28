import { SkillCategory } from '../../../core/models/profile';
import { BRAND_ICON_DATA } from './skill-icon-data';

/**
 * A decorative icon for a skill. `brandLight` / `brandDark` are the hover colours for each
 * theme, or null where the brand colour would not stand out from that theme's paper
 * (the site accent is used instead).
 */
export interface SkillIcon {
  viewBox: string;
  path: string;
  fillRule: 'nonzero' | 'evenodd';
  brandLight: string | null;
  brandDark: string | null;
}

/** Theme paper colours (keep in sync with --color-paper in styles.scss). */
export const PAPER_LIGHT = '#f4f6f3';
export const PAPER_DARK = '#0f1612';

/** WCAG 2 contrast ratio between two #rrggbb colours. */
export function contrastRatio(a: string, b: string): number {
  const [la, lb] = [luminance(a), luminance(b)];
  return (Math.max(la, lb) + 0.05) / (Math.min(la, lb) + 0.05);
}

function luminance(hex: string): number {
  const [r, g, b] = [1, 3, 5].map((i) => {
    const c = parseInt(hex.slice(i, i + 2), 16) / 255;
    return c <= 0.03928 ? c / 12.92 : ((c + 0.055) / 1.055) ** 2.4;
  });
  return 0.2126 * r + 0.7152 * g + 0.0722 * b;
}

/** Non-text contrast (WCAG 1.4.11): a hover colour must reach 3:1 against the paper. */
const MIN_CONTRAST = 3;

function brandIcon({ viewBox, path, brand }: { viewBox: string; path: string; brand: string }): SkillIcon {
  return {
    viewBox,
    path,
    fillRule: 'nonzero',
    brandLight: contrastRatio(brand, PAPER_LIGHT) >= MIN_CONTRAST ? brand : null,
    brandDark: contrastRatio(brand, PAPER_DARK) >= MIN_CONTRAST ? brand : null,
  };
}

const brands = Object.fromEntries(
  Object.entries(BRAND_ICON_DATA).map(([key, data]) => [key, brandIcon(data)]),
) as Record<keyof typeof BRAND_ICON_DATA, SkillIcon>;

/** Skill names (lower-case, trimmed) and their aliases, mapped to a brand logo. */
export const SKILL_ICONS: Readonly<Record<string, SkillIcon>> = {
  java: brands.java,
  'spring boot': brands.spring,
  spring: brands.spring,
  'c#': brands.csharp,
  '.net': brands.dotnet,
  '.net maui': brands.dotnet,
  python: brands.python,
  angular: brands.angular,
  typescript: brands.typescript,
  'sql server': brands.sqlserver,
  postgresql: brands.postgresql,
  postgres: brands.postgresql,
  sqlite: brands.sqlite,
  docker: brands.docker,
  kubernetes: brands.kubernetes,
  k8s: brands.kubernetes,
  git: brands.git,
  github: brands.github,
  linux: brands.linux,
  bash: brands.bash,
};

/** Generic icons (Material Symbols shapes, Apache 2.0) for skills without a known logo. */
function genericIcon(path: string, fillRule: SkillIcon['fillRule'] = 'nonzero'): SkillIcon {
  return { viewBox: '0 0 24 24', path, fillRule, brandLight: null, brandDark: null };
}

export const CATEGORY_ICONS: Readonly<Record<SkillCategory, SkillIcon>> = {
  // Code brackets </>
  BACKEND: genericIcon('M8.7 6.3 3 12l5.7 5.7 1.4-1.4L5.8 12l4.3-4.3zm6.6 0-1.4 1.4 4.3 4.3-4.3 4.3 1.4 1.4L21 12z'),
  // Browser window
  FRONTEND: genericIcon(
    'M4 4h16a2 2 0 0 1 2 2v12a2 2 0 0 1-2 2H4a2 2 0 0 1-2-2V6a2 2 0 0 1 2-2zm0 5v9h16V9zm1-3.5v2h2v-2zm3 0v2h2v-2z',
    'evenodd',
  ),
  // Database cylinder
  DATABASE: genericIcon(
    'M12 2c4.4 0 8 1.3 8 3v14c0 1.7-3.6 3-8 3s-8-1.3-8-3V5c0-1.7 3.6-3 8-3zm6 5.3C16.5 8 14.4 8.4 12 8.4S7.5 8 6 7.3V11c.8.6 3 1.4 6 1.4s5.2-.8 6-1.4zm0 6.1c-1.5.7-3.6 1.1-6 1.1s-4.5-.4-6-1.1V19c.8.6 3 1 6 1s5.2-.4 6-1z',
    'evenodd',
  ),
  // Terminal >_
  DEVOPS: genericIcon(
    'M4 4h16a2 2 0 0 1 2 2v12a2 2 0 0 1-2 2H4a2 2 0 0 1-2-2V6a2 2 0 0 1 2-2zm0 2v12h16V6zm2.4 2.3L10.1 12l-3.7 3.7-1.1-1.1L7.9 12 5.3 9.4zM11 15h6v1.6h-6z',
    'evenodd',
  ),
  // Wrench
  TOOLS: genericIcon(
    'M22.7 19 13.6 9.9c.9-2.3.4-5-1.5-6.9-2-2-5-2.4-7.4-1.3L9 6 6 9 1.6 4.7C.4 7.1.9 10.1 2.9 12.1c1.9 1.9 4.6 2.4 6.9 1.5l9.1 9.1c.4.4 1 .4 1.4 0l2.3-2.3c.5-.4.5-1.1.1-1.4z',
  ),
};

/** The icon for a skill: its logo when the name is known, otherwise its category's generic icon. */
export function skillIcon(name: string, category: SkillCategory): SkillIcon {
  return SKILL_ICONS[name.trim().toLowerCase()] ?? CATEGORY_ICONS[category];
}
