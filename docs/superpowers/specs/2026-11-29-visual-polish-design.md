# Visual polish — Design (small change)

Date: 2026-11-29
Status: approved by the owner from browser mockups ("las primeras 5 me parecen excelentes, hagamos para ver cómo queda"); built locally for review before any deploy.

## Intent

The owner finds the interface too plain. Keep the editorial style, don't oversaturate, add visual detail. Owner picked mockups 1–5 (6, "stat figures", was not chosen).

## Changes (public site only)

1. **Hero depth:** very faint dot grid fading out, soft accent glow behind the name, an accent full stop after the name (decorative, `aria-hidden`), and a status pill "Open to internships · <location>" (i18n; `Disponible para pasantías`) with a slowly pulsing accent dot, replacing the plain location line.
2. **Numbered sections (home):** `01`, `02`… in the accent before each section title (CSS counter, home page only); on wide screens the title sticks while its section scrolls.
3. **Project hover:** accent bar on the left, faint accent background and a 4 px nudge on hover/focus; a "View project →" link whose arrow moves on hover. No cards or shadows.
4. **Scroll reveal:** sections that start below the fold fade/slide in once when they enter the viewport. Content stays visible without JavaScript and in the prerendered HTML; disabled with `prefers-reduced-motion`; transform/opacity only (CLS 0).
5. **Navigation and details:** the header marks the section currently in view (`aria-current`); nav links and "View project" get an accent underline that grows on hover; brand-coloured text selection. (The header already blurs its background.)

## Constraints

Same palette, font and layout; light and dark modes; no new dependencies; no external requests; Lighthouse mobile performance and CLS 0 kept; works without JS (everything visible); accessibility (decorative elements hidden, focus states, reduced motion).

## Approaches

Chosen in the browser companion: individual, independent improvements on top of the current design (A/B per mockup) rather than a redesign. Stat figures (mockup 6) left out by the owner.
