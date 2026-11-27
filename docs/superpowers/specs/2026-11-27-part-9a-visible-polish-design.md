# Part 9a — Visible polish (design)

Date: 2026-11-27. Parent spec: `2026-11-14-portafolio-design.md`, section 6, item 9.

## Intent

Part 9 ("Pulido") is split in two by the owner (2026-11-27):

- **9a (this document):** what a recruiter or client sees: the public site, the GitHub README, the API docs and the module structure shown in the repo.
- **9b (later):** internal robustness items deferred from parts 5–8c (race conditions, extra tests, edge-case error mapping, admin UX details).

The owner is preparing to share the portfolio, so 9a goes first. The owner asked for automatic execution: decisions below not marked "owner" are Claude's calls.

## Goals

1. **Remove the mobile layout shift.** Lighthouse (mobile, 2026-11-27, live `/es/`) reports CLS 0.304 caused by the web font `schibsted-grotesk-latin-wght-normal.woff2` swapping in; mobile performance is 78. Target: CLS < 0.1 on mobile, mobile performance ≥ 90, desktop stays 100, accessibility / best practices / SEO stay 100.
2. **Contact form accessibility** (part 6 deferred minors): on a failed submit, focus the first invalid field; mark required fields with `aria-required="true"` (or the native `required` attribute if validation stays custom-rendered — the builder picks one consistently); clear the success message as soon as the user types again.
3. **Admin nav tap targets** (part 8c deferred minor): each admin nav link has a hit area of at least 44×44 px at 375 px width, still wrapping without horizontal scroll.
4. **Swagger / OpenAPI for local development only.** springdoc-openapi (the release line compatible with Spring Boot 4.1 — verify on Maven Central) exposing `/v3/api-docs` and `/swagger-ui.html`. Disabled by default; enabled only by the local profile / `docker compose` environment. Production (Render) must return the normal problem-JSON 404/401 for those paths. Document the bearer JWT scheme so admin endpoints can be tried after `POST /api/auth/login`.
5. **Complete Modulith test.** Keep `verify()`; add Spring Modulith `Documenter` output (module canvases + C4/PlantUML component diagrams) written under `target/` during tests. Nothing generated is committed.
6. **README refresh** for a recruiter landing on GitHub: one-paragraph pitch with the live link at the top, a screenshot (committed under `docs/images/`, light theme desktop), stack summary, a Mermaid diagram of the backend modules (`profile`, `projects`, `contact`, `auth`, `publishing`, `shared`) and their dependencies, the admin panel pages (Inicio, Mensajes, Perfil, Skills, Proyectos), an API table covering public and admin endpoints, and how to open Swagger locally. Keep existing run/deploy sections, fixing stale lines (e.g. "Pages", list-page-only admin mention).

## Non-goals

- New features, new pages, image editing, file uploads (owner decisions in 8b/8c stand).
- Visual redesign: the design direction (editorial layout, palette, one load animation) stays. Only the font-loading fix changes rendering.
- Any 9b item.
- Editing owner content. The about text has a typo ("informacion" → "información"); the owner fixes it in the admin Perfil editor and presses Publicar.

## Anti-goals

- Anything that costs money or adds a hosted service.
- Exposing Swagger or API docs in production (the repo is public; prod surface must not grow).
- Loosening CSP or security headers to make Swagger or fonts work.
- Breaking prerendering, hydration (28/28), or the build guard.

## Constraints

- Zero cost; free tiers only.
- Code, commits and docs in English; admin UI text in Spanish.
- Every UI change verified with headless Edge screenshots (light + dark, desktop + narrow) and Lighthouse mobile/desktop on a local production build served with real `_headers` (`.superpowers/tools/serve-dist.cjs`).
- Flyway migrations already applied are never edited (none expected in 9a).
- CI (backend tests, frontend tests, build, CodeQL) stays green.

## Approaches considered (font shift)

1. **Metric-matched fallback + preload (chosen).** Declare a fallback `@font-face` over a local system font with `size-adjust` / `ascent-override` / `descent-override` / `line-gap-override` tuned to Schibsted Grotesk, put it right after the web font in `--font-sans`, and preload the latin woff2 from the prerendered HTML. The page looks the same; the swap no longer moves layout. Keeps `font-display: swap`.
2. **`font-display: optional`.** Simplest, no shift, but first-time visitors on slow mobile often never see the brand font — the oversized name is the one bold element of the design, so this hurts the look.
3. **Self-hosted subset only / inline base64.** Smaller font but still swaps; inlining bloats every page and fights CSP/caching.

## Settled after the builder check (Claude's calls)

- **Reaching Swagger locally.** Springdoc keeps its default paths (`/v3/api-docs`, `/swagger-ui.html`, `/swagger-ui/**`). It is off unless env `SPRINGDOC_ENABLED=true` (mapped to `springdoc.api-docs.enabled` and `springdoc.swagger-ui.enabled`; default `false`). `docker-compose.yml` sets it to `true` for the backend, and `frontend/nginx.conf` (used only by the local compose demo — production serves the frontend from Cloudflare Workers static assets and never runs nginx) proxies `/v3/api-docs` and `/swagger-ui` to the backend, so "Try it out" is same-origin and CORS is not involved. With hot-reload development (`./mvnw spring-boot:run`), the developer sets the env var and opens the backend port directly. Security needs no special rule: the docs paths fall under the existing permitAll, and when disabled the springdoc handlers (and static resource mappings, `spring.web.resources.add-mappings: false`) are absent, so nothing serves them; tests assert they 404 (problem JSON) when disabled — the production default.
- **Performance target.** The hard gate is mobile CLS < 0.1 with the other three Lighthouse categories at 100 and desktop performance 100. "Mobile performance ≥ 90" is a hope: after the font fix, report the measured score and stop — no code splitting, hydration or image work in 9a.

## Left to the builder

- Exact override percentages (measure against the real font) and how the preload is emitted (Angular index.html link with the hashed asset path, or a build step) — it must survive the hashed filename.
- Whether the local profile enabling Swagger is a Spring profile or an env var in `docker-compose.yml`; security config must permit the docs paths only when enabled.
- Screenshot tooling and README wording.
