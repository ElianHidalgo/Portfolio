# Skill Icons Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** A small monochrome technology icon before each skill, taking its brand colour on hover.

**Architecture:** A pure TS module maps skill names to inline SVG path data plus brand colours, with category fallbacks; the skills section renders the icon; CSS handles size and hover colour via custom properties.

**Tech Stack:** Angular (signals, standalone components), SCSS, Vitest.

**Spec:** `docs/superpowers/specs/2026-11-29-skill-icons-design.md`

## Global Constraints

- Skills section only; no backend/admin/DB change; no new npm dependency; no external requests (CSP unchanged).
- Icons `aria-hidden="true"`, `fill: currentColor`, ≈1em; layout, weight and wrapping of the list unchanged; CLS stays 0.
- Brand hover colour only where it has ≥ 3:1 contrast with the theme paper (`#f4f6f3` light, `#0f1612` dark); otherwise the theme accent.
- Licences credited in the icon file header (Simple Icons CC0, Devicon MIT).
- Run locally for the owner to review before any push/deploy.

## Review Focus

1. A skill name with different case/spaces (`" postgresql "`) still finds its icon (test `matchesIgnoringCaseAndSpaces`).
2. A brand-new skill name gets its category's generic icon (test `unknownNameFallsBackToCategoryIcon`).
3. Near-black brand colours never used on dark paper (test `brandColoursRespectContrastPerTheme`).
4. Reduced motion: no transition (CSS `@media (prefers-reduced-motion: reduce)`).
5. Prerendered HTML contains the SVG (no client-only rendering) — check in the local prerender build.

---

### Task 1: Icon map and lookup

**Files:**
- Create: `frontend/src/app/public/home/skills-section/skill-icons.ts`
- Test: `frontend/src/app/public/home/skills-section/skill-icons.spec.ts`

**Interfaces:**
- Produces: `interface SkillIcon { path: string; viewBox: string; brandLight: string | null; brandDark: string | null }` and `skillIcon(name: string, category: SkillCategory): SkillIcon`. `brandLight`/`brandDark` are the brand hex when it passes 3:1 against that theme's paper, else `null` (CSS then uses the accent). Contrast computed once at module load with a small WCAG relative-luminance helper `contrastRatio(a: string, b: string): number` (exported for the test).
- Brand entries: java, spring (aliases `spring boot`), csharp (`c#`), dotnet (`.net`, `.net maui`), python, angular, typescript, sqlserver (`sql server`), postgresql (`postgres`), sqlite, docker, git, github, linux, bash. Category fallbacks: BACKEND code brackets, FRONTEND window, DATABASE cylinder, DEVOPS terminal, TOOLS wrench (simple 24×24 strokes-as-paths, Claude-drawn).

- [ ] **Step 1: Tests** — `matchesIgnoringCaseAndSpaces`, `aliasesResolve` (`Spring Boot`, `.NET MAUI`, `C#`), `unknownNameFallsBackToCategoryIcon` (`Banner Ellucian`/TOOLS → wrench, `PL/SQL`/DATABASE → cylinder), `everyCurrentSkillHasAnIcon` (the 20 names from production), `brandColoursRespectContrastPerTheme` (for every entry: non-null brand colour has `contrastRatio ≥ 3` with its paper), `contrastRatioKnownValues` (black/white = 21).
- [ ] **Step 2:** `npm test -- --watch=false` → FAIL.
- [ ] **Step 3:** Implement.
- [ ] **Step 4:** Tests PASS.
- [ ] **Step 5:** Commit `feat(skills): technology icon map with category fallbacks`.

### Task 2: Render and style

**Files:**
- Modify: `skills-section.ts`, `skills-section.html`, `skills-section.scss` (same folder); spec `skills-section.spec.ts` if present, else add one.

- [ ] **Step 1: Test** `rendersADecorativeIconPerSkill`: each `li` has one `svg[aria-hidden="true"]` and still contains the skill name text.
- [ ] **Step 2:** FAIL, implement: template `<li [style.--brand-light]="icon.brandLight" [style.--brand-dark]="icon.brandDark"><svg …><path [attr.d]="icon.path"/></svg>{{ skill.name }}</li>` (compute icons in a `computed`); SCSS: `li { display:inline-flex; align-items:center; gap: .4em }`, `svg { width:.9em; height:.9em; flex:none; fill: currentColor; transition: color .2s }`, hover/focus-within `color: var(--brand-light, var(--color-accent))` on the svg, dark theme uses `--brand-dark` (both the media query and `[data-theme]` patterns the stylesheet already uses), reduced motion removes the transition.
- [ ] **Step 3:** Tests PASS; `PRERENDER=false npm run build` OK.
- [ ] **Step 4:** Local review: `docker compose up -d --build` (APP_PORT per visual-design memory), headless screenshots light/dark × desktop/narrow, then give the owner the URL. Commit `feat(skills): show a technology icon before each skill`. Push only after the owner says so.
