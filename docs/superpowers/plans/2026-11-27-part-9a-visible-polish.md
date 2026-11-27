# Part 9a — Visible Polish Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Remove the mobile font layout shift, finish contact-form and admin-nav accessibility, add local-only Swagger, generate Modulith docs in tests, and refresh the README for recruiters.

**Architecture:** Frontend-only changes for font loading and a11y; a springdoc dependency gated by `SPRINGDOC_ENABLED` (default off) plus compose/nginx wiring for the local demo; a Modulith `Documenter` call inside the existing `ModularityTests`; documentation last.

**Tech Stack:** Angular (SSR/prerender, Vitest), Spring Boot 4.1.2 + Spring Modulith 2.1.2, springdoc-openapi (Boot 4 line), nginx (local only), Lighthouse 12.8.2 via npx, headless Edge.

**Spec:** `docs/superpowers/specs/2026-11-27-part-9a-visible-polish-design.md`

## Global Constraints

- Zero cost; no new hosted services.
- Code, commits, docs in English; admin UI text in Spanish; public UI text goes through Angular i18n (`@@ids`, es + en translations).
- Hard gate: Lighthouse mobile CLS < 0.1; accessibility, best-practices, SEO = 100 (mobile + desktop); desktop performance = 100. Mobile performance ≥ 90 is reported, not chased.
- Swagger never reachable in production: default `SPRINGDOC_ENABLED=false`.
- No loosening of CSP / security headers; prerender hydration stays 28/28; build guard untouched.
- No visual redesign; never edit applied Flyway migrations (none needed).
- UI changes verified with headless Edge screenshots (light + dark, desktop 1440 + 500 px) on a local prod build served by `.superpowers/tools/serve-dist.cjs`.
- Branch: `feat/part-9a-polish` (already created from `main` = 906af77).

## Review Focus

1. Fallback metrics wrong for bold/oversized hero name (weight 800-ish, huge size) — shift must stay small for the hero, not just body text. Task 1 measures CLS on `/es/` and `/en/` mobile.
2. Hashed font filename changes per build — a hard-coded preload path would 404 silently and waste bandwidth. Task 1 asserts the built HTML preload href matches an existing file in `dist`.
3. Focusing the first invalid field must not fire when the form is valid or on the server-error path; a success message must not persist after the user starts a new message. Task 2 tests both.
4. Docs paths when disabled must give the same problem-JSON 404 as any unknown path (no springdoc HTML, no 401/500). Task 4 tests this with default properties.
5. Swagger "Try it out" against admin endpoints needs `Authorization` bearer; the OpenAPI doc must declare the scheme on `/api/admin/**` only. Task 4 asserts the scheme exists in `/v3/api-docs` when enabled.

---

### Task 1: Font loading without layout shift

**Files:**
- Modify: `frontend/src/styles.scss` (the `--font-sans` stack, line ~17; add fallback `@font-face`)
- Modify: build so the prerendered HTML preloads the latin `wght-normal` woff2 (either `frontend/src/index.html` or a small step in `frontend/scripts/`; must resolve the hashed `media/schibsted-grotesk-latin-wght-normal-*.woff2` path)
- Test: `frontend/scripts/*.test.*` (follow the existing `npm run test:scripts` pattern) if a script is added

**Interfaces:**
- Produces: font family name `'Schibsted Grotesk Fallback'` placed directly after `'Schibsted Grotesk Variable'` in `--font-sans`.

- [ ] **Step 1: Baseline.** Build (`npm run build` with local `API_URL`/`SITE_URL` as in README "Production build"), serve with `node .superpowers/tools/serve-dist.cjs`, run Lighthouse mobile on `/es/` (`CHROME_PATH` = Edge). Expected: CLS ≈ 0.3.
- [ ] **Step 2: Add the fallback `@font-face`** over `local('Arial')` (Windows/Android `local('Roboto')`/`local('Helvetica')` as extra `src` entries) with `size-adjust`, `ascent-override`, `descent-override`, `line-gap-override` measured from the real font (read its metrics with a script, e.g. `fontkit`/`opentype.js` via `npx`, outside the repo; record the computed values in a CSS comment).
- [ ] **Step 3: Preload** with `<link rel="preload" as="font" type="font/woff2" crossorigin href="…">` pointing at the hashed latin file. If a script rewrites built HTML, its test asserts: given a dist dir with one matching woff2, every `index.html` gets exactly one preload with that href; with zero matches the script fails the build.
- [ ] **Step 4: Verify.** Rebuild, serve, Lighthouse mobile + desktop on `/es/` and `/en/`. Expected: CLS < 0.1; a11y/best-practices/SEO 100; desktop perf 100. Built HTML preload href exists in `dist`. Screenshot `/es/` light + dark at 1440 and 500: hero looks as before.
- [ ] **Step 5: Run** `npm run test:scripts`, `npx ng test --watch=false`. Expected: all pass.
- [ ] **Step 6: Commit** `perf(frontend): metric-matched fallback font and preload remove the mobile layout shift`

### Task 2: Contact form accessibility

**Files:**
- Modify: `frontend/src/app/public/home/contact-section/contact-section.ts`, `contact-section.html`
- Test: `frontend/src/app/public/home/contact-section/contact-section.spec.ts`

- [ ] **Step 1: Write failing tests**
  - `focuses the first invalid field on submit`: empty form → submit → `document.activeElement.id === 'contact-name'`; with valid name + bad email → `'contact-email'`.
  - `marks required fields`: `#contact-name`, `#contact-email`, `#contact-message` have `aria-required="true"`; honeypot does not.
  - `clears the success message when the user types again`: after a successful send (`state() === 'sent'`), typing into the name field → `.contact__feedback--ok` gone.
  - `does not move focus when the form is valid` (send path): focus stays on the submit button / is not moved to a field.
- [ ] **Step 2: Run** `npx ng test --watch=false --include='**/contact-section.spec.ts'`. Expected: the new tests fail.
- [ ] **Step 3: Implement.** `aria-required="true"` on the three fields (keep `novalidate`, custom errors); in `submit()` on invalid, focus the first invalid control in DOM order (name, email, message) after render (`afterNextRender` or equivalent, SSR-safe); subscribe to `form.valueChanges` so `'sent'` returns to idle on edit.
- [ ] **Step 4: Run** full `npx ng test --watch=false`. Expected: all pass.
- [ ] **Step 5: Commit** `feat(contact): focus the first invalid field, mark required fields, clear success on edit`

### Task 3: Admin nav tap targets

**Files:**
- Modify: `frontend/src/app/admin/admin-layout/admin-layout.scss` (nav `a` rule, ~line 42)

- [ ] **Step 1: Implement.** Nav links get `min-height: 44px` and inline padding giving ≥ 44 px width, aligned center; the nav keeps wrapping at 375 px.
- [ ] **Step 2: Verify.** Local build, sign in on the compose stack (`APP_PORT=8081 docker compose up -d --build`, admin `admin` / `local-admin-password`), screenshot `/es/admin/` at 500 px and 1440 px light + dark; measure link boxes in the browser (`getBoundingClientRect`) at 375 via an iframe harness. Expected: every link ≥ 44×44, no horizontal scroll.
- [ ] **Step 3: Run** `npx ng test --watch=false`. Expected: pass.
- [ ] **Step 4: Commit** `fix(admin): 44 px tap targets in the admin navigation`

### Task 4: Swagger / OpenAPI, local only

**Files:**
- Modify: `backend/pom.xml` (springdoc-openapi-starter-webmvc-ui, newest release supporting Spring Boot 4.1 — check Maven Central)
- Modify: `backend/src/main/resources/application.yml` (`springdoc.api-docs.enabled` and `springdoc.swagger-ui.enabled` = `${SPRINGDOC_ENABLED:false}`)
- Create: `backend/src/main/java/dev/elianhidalgo/portfolio/shared/web/OpenApiConfig.java` — `@Bean OpenAPI portfolioOpenApi()`: title "Portfolio API", bearer JWT security scheme named `bearer-jwt`, applied to operations under `/api/admin/**` only (an `OpenApiCustomizer`/`GlobalOperationCustomizer`).
- Modify: `backend/src/main/java/dev/elianhidalgo/portfolio/auth/web/SecurityConfig.java` only if needed (current chain permits all non-admin paths).
- Modify: `docker-compose.yml` (backend env `SPRINGDOC_ENABLED: "true"`), `frontend/nginx.conf` (locations `/v3/api-docs` and `/swagger-ui` proxied to `http://backend:8080` like `/api/`).
- Test: `backend/src/test/java/dev/elianhidalgo/portfolio/shared/OpenApiDocsTests.java`

- [ ] **Step 1: Write failing tests** (MockMvc, same setup style as `ErrorAndHeadersTests`):
  - `docsAreHiddenByDefault`: GET `/v3/api-docs` and `/swagger-ui.html` → 404, content type `application/problem+json`.
  - nested `@TestPropertySource(properties = "springdoc.api-docs.enabled=true", "springdoc.swagger-ui.enabled=true")` class: `docsListPublicAndAdminEndpoints` → 200 JSON containing paths `/api/profile`, `/api/projects`, `/api/contact`, `/api/auth/login`, `/api/admin/projects`; `components.securitySchemes.bearer-jwt.scheme == "bearer"`; `/api/admin/projects` GET has `security`, `/api/profile` GET does not.
- [ ] **Step 2: Run** `./mvnw -B test -Dtest=OpenApiDocsTests` (Docker running). Expected: fail.
- [ ] **Step 3: Implement** the dependency, properties, `OpenApiConfig`, compose/nginx wiring.
- [ ] **Step 4: Run** `./mvnw -B test`. Expected: all pass, including `ModularityTests` (springdoc config in `shared.web` must not break module verification).
- [ ] **Step 5: Smoke test** `docker compose up -d --build`, open `http://localhost:8080/swagger-ui.html` (or `APP_PORT`), log in through `/api/auth/login` "Try it out", authorize, call `GET /api/admin/projects` → 200. Then `docker compose down`.
- [ ] **Step 6: Commit** `feat(api): OpenAPI docs and Swagger UI, enabled only for local development`

### Task 5: Complete Modulith test

**Files:**
- Modify: `backend/src/test/java/dev/elianhidalgo/portfolio/ModularityTests.java`

- [ ] **Step 1: Add test** `writesModuleDocumentation`: `new Documenter(ApplicationModules.of(PortfolioApplication.class)).writeDocumentation()` (module canvases + C4 component diagrams; default output `target/spring-modulith-docs`), then assert that directory contains `components.puml` and one `module-*.puml` per module (`auth`, `contact`, `profile`, `projects`, `publishing`, `shared`).
- [ ] **Step 2: Run** `./mvnw -B test -Dtest=ModularityTests`. Expected: pass; files exist under `backend/target/spring-modulith-docs` (ignored by git).
- [ ] **Step 3: Commit** `test(modulith): generate module documentation alongside the boundary check`

### Task 6: README for recruiters

**Files:**
- Modify: `README.md`
- Create: `docs/images/portfolio-home.png` (light theme, 1440 wide, cropped to the first screen, < 300 KB)
- Modify: `docs/superpowers/specs/2026-11-14-portafolio-design.md` section 6 item 9 (note the 9a/9b split and what 9a delivered; bump revision line)

- [ ] **Step 1: Rewrite the top**: name, one-paragraph pitch, live link `https://victor-hidalgo.victorelianhe.workers.dev`, screenshot, stack line.
- [ ] **Step 2: Architecture**: Mermaid `flowchart` of modules `profile`, `projects`, `contact`, `auth`, `publishing`, `shared` with dependency arrows taken from the Task 5 `components.puml`; hosting line (Cloudflare Workers static assets, Render, Neon). Fix stale "Pages" wording.
- [ ] **Step 3: API**: table of public and admin endpoints (method, path, auth) from the OpenAPI doc of Task 4; "API docs" subsection: compose demo → `/swagger-ui.html`; hot reload → `SPRINGDOC_ENABLED=true ./mvnw spring-boot:run`, open `http://localhost:8080/swagger-ui.html`; never enabled in production.
- [ ] **Step 4: Admin panel**: list Inicio, Mensajes, Perfil, Skills, Proyectos (list + edit), Publicar.
- [ ] **Step 5: Verify** Mermaid renders (paste into a local Mermaid preview or check syntax with `npx -y @mermaid-js/mermaid-cli@11.4.2 -i` on an extracted block), all links resolve, commands match `package.json`/compose.
- [ ] **Step 6: Commit** `docs: README for visitors, module diagram, API docs; spec notes part 9a`
