# Skill icons — Design (small change)

Date: 2026-11-29
Status: draft for owner approval

## Intent

The owner wants the Skills section to look more pleasant ("una visualización agradable") with a small technology icon next to each skill. Keep it simple; Skills only.

## Decisions

- **Owner:** monochrome icons in the text colour; on hover a skill's icon takes its brand colour (option A).
- **Owner:** Skills section only — not the project technology tags.
- **Owner (approach 1):** icons bundled in the frontend as inline SVG and matched by skill name. No backend, database or admin change.

## Design

- A frontend map `skill-icons.ts` (next to the skills section) from a normalized skill name (lower-case, trimmed) to `{ path: string /* 24×24 SVG path data */, brand: string /* hex */ }`, with aliases (e.g. `spring boot` → Spring, `.net maui` → .NET, `postgres` → PostgreSQL).
- Icons for the current skills with a free logo: Java, Spring Boot, C#, .NET, Python, Angular, TypeScript, .NET MAUI (.NET), SQL Server, PostgreSQL, SQLite, Docker, Git, GitHub, Linux, Bash. Sources: Simple Icons (CC0) first, Devicon (MIT) for logos Simple Icons dropped (e.g. Java, C#); the file header credits both and their licences.
- Skills without a logo (PL/SQL, Automation Anywhere (RPA), Banner Ellucian, Active Directory, and any skill the owner adds later) get a generic icon for their category: Backend → code brackets, Frontend → window, Database → cylinder, DevOps → terminal, Tools → wrench. So every skill has an icon and new skills never look broken.
- Markup: `<li><svg aria-hidden="true" …>…</svg>{{ skill.name }}</li>`. Icons are decorative (`aria-hidden`), sized to the text (≈1em, `currentColor` fill), with a small gap; the list keeps its current layout, weight and wrapping.
- Hover/focus-within: the icon fill transitions to the brand colour. If a brand colour has poor contrast with the page background in the current theme (near-black logos like GitHub/Linux/Bash in dark mode, near-white ones in light), it uses the site accent instead (Claude's call: precompute per icon which brand colours are allowed in light/dark using a WCAG 3:1 non-text contrast check in a unit test). Respects `prefers-reduced-motion` (no transition).
- No external requests (CSP unchanged), no new npm dependency, prerender unaffected (static SVG in the HTML).

## Non-goals

Project tags, admin icon picker, coloured-by-default icons, animations beyond the hover colour.

## Anti-goals

Breaking the editorial look (no pills/cards/badges), layout shift (CLS must stay 0), a broken-looking skill when a name has no icon.

## Approaches considered

1. **Bundled icon map matched by name (chosen):** simplest, no backend, works for new skills via category fallback.
2. Admin icon picker stored in the DB: more control, but migration + API + UI for what the name already decides.
3. `simple-icons` npm package: easy updates, but large dependency and still missing trademark-removed logos.

## Done when

Icons render for all 20 current skills (16 brand + 4 category fallbacks) in light and dark mode, hover shows brand or accent colour, unit tests cover name matching/aliases/fallback/contrast rule, screenshots (light + dark, desktop + narrow) reviewed, CLS 0 on mobile Lighthouse, deployed.
