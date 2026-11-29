# Part 9b-2 Code Quality Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Close the deferred code-quality items (spec items 1–35) so the repo reads as spotless, without changing what visitors see.

**Architecture:** Focused changes inside the existing Modulith modules, the Angular app, the build scripts in `frontend/scripts/`, the local nginx config and the docs. No new migrations are needed (item 10 uses V8's existing `default now()`).

**Tech Stack:** Java 17, Spring Boot 4.1.2 (Hibernate 7, Jackson 3 `tools.jackson`), Spring Modulith, PostgreSQL 17 via Testcontainers, Angular (Vitest/Karma per `frontend/package.json`), Node build scripts with `node --test`.

**Spec:** `docs/superpowers/specs/2026-11-29-part-9b2-code-quality-design.md` (item numbers below refer to it).

## Global Constraints

- English in code, comments, commits, README; the main spec `2026-11-14-portafolio-design.md` stays in Spanish.
- No change to what visitors see or what the API accepts/returns, except: item 1 (non-duplicate integrity errors → 500), item 3 (error field `technologies`), item 9 (problem `type` on the unconfigured-publishing 503), item 11 (503 on lock timeout).
- Never weaken 9b-1 behavior; never edit applied migrations V1–V13; $0 cost.
- `ModularityTests` stays green. Docker Desktop must be running for backend tests.
- Backend: from `backend/`, `./mvnw -q test -Dtest=<Classes>`; full `./mvnw -q verify`. Frontend: from `frontend/`, `npm test -- --watch=false`; scripts: `node --test scripts/`.
- Commit messages end with `Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>`.

## Review Focus

1. A non-duplicate integrity failure on skill/project save must surface as 500 problem JSON, never as a misleading 409 (Task 1 test `otherIntegrityViolationIsNotADuplicate`).
2. Swagger disabled (default) → no OpenAPI beans and paths still 404 (Task 5 test `openApiBeansAbsentByDefault` + existing 404 tests).
3. Contact message stored without an app timestamp still counts toward the 24 h cap immediately (Task 6 test `storedMessageCountsTowardTheCapRightAway`).
4. Prerender request to an absolute non-site URL whose path starts with `/api/` is not rewritten (Task 8 test `absoluteForeignApiUrlIsNotRewritten`).
5. Production build with `API_URL` set but an admin shell lacking `api-origin` fails verify (Task 9 test `failsWhenAnAdminShellLacksApiOrigin`).

---

### Task 1: Only a real duplicate maps to 409 (items 1, 14)

**Files:**
- Create: `backend/src/main/java/dev/elianhidalgo/portfolio/shared/UniqueConstraints.java`
- Modify: `backend/src/main/java/dev/elianhidalgo/portfolio/profile/application/SkillEditor.java`, `backend/src/main/java/dev/elianhidalgo/portfolio/projects/application/ProjectEditor.java`
- Test: new `backend/src/test/java/dev/elianhidalgo/portfolio/shared/UniqueConstraintsTests.java`, `AdminSkillsApiTests.java` (item 14)

**Interfaces:**
- Produces: `UniqueConstraints.isViolationOf(DataIntegrityViolationException e, String... constraintNames): boolean` — walks the cause chain for Hibernate `org.hibernate.exception.ConstraintViolationException` and compares `getConstraintName()` case-insensitively (Postgres may report it schema-qualified or bare; compare the part after the last `.`).
- Constraint names: skills `skill_name_key`, `skill_name_lower_key`; projects `project_slug_key` (V5 inline `unique` on `projects.project.slug`; implementer confirms with `select conname from pg_constraint` in a test or psql).

- [ ] **Step 1: Failing tests** — `UniqueConstraintsTests`: `matchesTheNamedConstraint` (wrapped `ConstraintViolationException` with name `skill_name_key` → true for `"skill_name_key"`), `matchesSchemaQualifiedName` (`profile.skill_name_lower_key`), `otherConstraintIsNotAMatch` (`project_slug_key` vs `"skill_name_key"` → false), `noConstraintInfoIsNotAMatch` (plain DIVE → false). `AdminSkillsApiTests.otherIntegrityViolationIsNotADuplicate`: make `SkillEditor` hit a non-unique violation (e.g. a `@MockitoSpyBean SkillRepository` whose `saveAndFlush` throws a DIVE with constraint `skill_category_check`) → POST answers 500 problem JSON, not 409. Item 14: change the V12 test's assertion to `DuplicateKeyException`.
- [ ] **Step 2: Run** `./mvnw -q test -Dtest='UniqueConstraintsTests,AdminSkillsApiTests'` → FAIL.
- [ ] **Step 3: Implement** the helper; editors rethrow the original exception when it isn't their unique constraint. Add the project equivalent test in `AdminProjectsApiTests` (`otherIntegrityViolationIsNotADuplicateSlug`).
- [ ] **Step 4: Run** same + `AdminProjectsApiTests` → PASS.
- [ ] **Step 5: Commit** `fix: map only unique-constraint violations to 409`.

### Task 2: Application layer free of Spring Web; single profile read (items 2, 5)

**Files:**
- Modify: `profile/application/ProfileNotFoundException.java`, `projects/application/ProjectNotFoundException.java`, `profile/web/ProfileWebAdvice.java`, `projects/web/ProjectsWebAdvice.java`, `profile/domain/ProfileRepository.java`, `profile/application/ProfileService.java`, `profile/application/ProfileEditor.java`
- Test: existing `ProfileApiTests`, `ProjectsApiTests`, `AdminProfileApiTests`, `AdminProjectsApiTests`; `ModularityTests`

**Interfaces:**
- Both exceptions `extends RuntimeException`, keep their current detail messages (read them before changing).
- Advices add `@ExceptionHandler` → `ProblemDetail` 404 with the same detail text.
- `ProfileRepository.findFirstByOrderByIdAsc(): Optional<Profile>` (or equivalent derived query) used by `ProfileService` and `ProfileEditor`.

- [ ] **Step 1: Add a guard test** `ModularityTests.applicationLayerDoesNotUseSpringWeb` (ArchUnit via Modulith's `ApplicationModules` or plain ArchUnit if on classpath: no class in `..application..` depends on `org.springframework.web..`) → FAIL today.
- [ ] **Step 2: Run** `./mvnw -q test -Dtest=ModularityTests` → FAIL.
- [ ] **Step 3: Implement** the exception/advice change and the repository method.
- [ ] **Step 4: Run** the five test classes above → PASS with unchanged 404 bodies.
- [ ] **Step 5: Commit** `refactor: keep application exceptions independent of Spring Web`.

If ArchUnit is not on the test classpath, skip Step 1's new test (don't add a dependency) and rely on the existing 404 tests; note it in the report.

### Task 3: One definition for the project form (items 3, 4)

**Files:**
- Modify: `projects/web/ProjectRequest.java`, `projects/web/AdminProjectsController.java` (only if the `Create` shape changes its call)
- Test: `AdminProjectsApiTests.java`

**Interfaces:**
- JSON for create stays flat: `{slug, title, summary, description, technologies, repoUrl, demoUrl, featured, published}`. Use Jackson `@JsonUnwrapped` on a nested `ProjectRequest form` inside `Create(slug, form)` if it validates cleanly with `@Valid`; otherwise extract the shared normalization + `validTechnologies` into one static helper used by both records. Either way: one place for strip/blank-to-null/technologies rules.
- Technologies validation error is reported under field `technologies` (e.g. a class-level/custom constraint with `addPropertyNode("technologies")`, or move the check into a `@ValidTechnologies` annotation on the field).
- `Create` strips `slug` before validation.

- [ ] **Step 1: Failing tests** — `createAcceptsASlugWithSurroundingSpaces` (`"  my-game  "` → 201, stored slug `my-game`); `invalidTechnologiesAreReportedUnderTechnologies` (create and update with a 41-char technology → 400, problem lists field `technologies`, not `technologiesValid`).
- [ ] **Step 2: Run** `./mvnw -q test -Dtest=AdminProjectsApiTests` → FAIL.
- [ ] **Step 3: Implement.**
- [ ] **Step 4: Run** `AdminProjectsApiTests,ProjectsApiTests` → PASS (all existing create/update tests unchanged).
- [ ] **Step 5: Commit** `refactor(projects): one definition for the project form`.

### Task 4: Problem bodies built one way (items 6, 7, 9)

**Files:**
- Modify: `shared/web/RateLimitFilter.java`, `shared/web/ProblemJsonErrorReportValve.java`, `publishing/web/PublishController.java` (the 503 handler), `frontend/src/app/admin/home/admin-home-page.ts`
- Test: `RateLimitTests.java`, `ErrorAndHeadersTests.java` (or a valve unit test), `PublishApiTests.java`, `frontend/src/app/admin/home/admin-home-page.spec.ts`

**Interfaces:**
- 429 body: `ProblemDetail.forStatusAndDetail(429, "Too many requests")` with `instance` = request URI, serialized with the context's `tools.jackson.databind.json.JsonMapper` (inject it). Same JSON fields/values as today.
- Valve: return early when `!response.isErrorReportRequired()`; after writing, call `response.setErrorReported()` if the API requires it (check Tomcat 11 `Response` API).
- Unconfigured publishing 503 sets `type = URI.create("urn:portfolio:problem:publishing-not-configured")`; frontend checks `error.type === 'urn:portfolio:problem:publishing-not-configured'`.

- [ ] **Step 1: Failing tests** — `RateLimitTests.rejectionIsAStandardProblem` (parse body: `type` `about:blank`, `title` `Too Many Requests`, `status` 429, `detail` `Too many requests`, `instance` the path — keep if it already passes, then refactor under it); `PublishApiTests.unconfiguredPublishingHasAStableType` (`$.type` equals the URN); valve unit test `skipsWhenTheErrorWasAlreadyReported`; frontend spec: 503 with the URN `type` and an arbitrary detail → "unconfigured"; 503 with detail "Publishing is not configured" but no type → generic error.
- [ ] **Step 2: Run** the three backend classes and `npm test -- --watch=false` → new ones FAIL.
- [ ] **Step 3: Implement.**
- [ ] **Step 4: Run** same → PASS.
- [ ] **Step 5: Commit** `refactor(api): build every problem body the same way; stable type for unconfigured publishing`.

### Task 5: OpenAPI beans only when springdoc is on (item 8)

**Files:**
- Modify: `shared/web/OpenApiConfig.java`
- Test: `OpenApiDocsTests.java`, new `backend/src/test/java/dev/elianhidalgo/portfolio/shared/OpenApiDisabledTests.java`

- [ ] **Step 1: Failing test** `OpenApiDisabledTests.openApiBeansAbsentByDefault`: default properties → `context.getBeansOfType(OpenAPI.class)` and `OpenApiCustomizer.class` are empty; `GET /v3/api-docs` → 404.
- [ ] **Step 2: Run** → FAIL.
- [ ] **Step 3: Implement** `@ConditionalOnProperty(name = "springdoc.api-docs.enabled", havingValue = "true")` on the config class.
- [ ] **Step 4: Run** `OpenApiDisabledTests,OpenApiDocsTests` → PASS.
- [ ] **Step 5: Commit** `refactor(api): create OpenAPI beans only when springdoc is enabled`.

### Task 6: Contact — one clock, bounded lock, extra tests (items 10, 11, 15, 18)

**Files:**
- Modify: `contact/domain/ContactMessage.java`, `contact/application/ContactService.java`, `contact/domain/ContactMessageRepository.java`, `contact/web/ContactController.java` (503 mapping, if the advice lives there)
- Test: `ContactApiTests.java`, `ContactServiceConcurrencyTests.java`, `AdminMessagesApiTests.java`

**Interfaces:**
- `createdAt` generated by the database on insert (Hibernate 7 `@CurrentTimestamp(source = SourceType.DB)` or `@Generated` + `insertable = false, updatable = false`); constructor no longer sets it.
- Before the advisory lock: native `set local lock_timeout = '5s'` in the same transaction (repository method `setLockTimeout()` or `EntityManager` native query).
- Lock timeout (`PessimisticLockingFailureException` / `CannotAcquireLockException`) → 503 problem JSON, detail `"Please try again in a moment"`, `Cache-Control: no-store`.

- [ ] **Step 1: Failing tests** — `storedMessageCountsTowardTheCapRightAway` (cap reached exactly by stored rows, next submit → `InboxFullException`; also inbox shows a non-null `createdAt` for a new message); `rejectsNulInEmail` (`"a\u0000@b.co"` → 400); concurrency test asserts `start.await(...)` returned true; lock-timeout test: hold the advisory lock on an owner connection inside an open transaction, submit → 503 within ~6 s, then release.
- [ ] **Step 2: Run** `./mvnw -q test -Dtest='ContactApiTests,ContactServiceConcurrencyTests,AdminMessagesApiTests'` → new ones FAIL (NUL test may already pass — keep it).
- [ ] **Step 3: Implement.**
- [ ] **Step 4: Run** same → PASS.
- [ ] **Step 5: Commit** `fix(contact): database clock for timestamps and a bounded cap lock`.

### Task 7: Cleanups and missing backend tests (items 12, 13, 16, 17, 19, 20, 21)

**Files:**
- Modify: `shared/ClientAddress.java` (static `Pattern`), `auth/web/ProblemAuthenticationHandlers.java` (named `writeUnavailable(...)` helper; `write` back to private), `auth/web/AdminTokenFreshnessFilter.java` (use the helper), `shared/web/ProblemErrorController.java` (split chain), `publishing/infrastructure/CloudflareDeployHook.java` (import order), `shared/web/ApiHeadersFilter.java` (`ErrorsAreNotCached` also forces `no-store` and drops `Expires` on `setDateHeader`/`addDateHeader("Expires", …)` while status ≥ 400)
- Test: `AdminTokenFreshnessFilterTests`, `CloudflareDeployHookTests`, `ProfileApiTests`, `PublishingConfigTests` (timeouts), the admin API test classes, `ErrorAndHeadersTests`

- [ ] **Step 1: Tests** — `notCurrentTokenClearsTheContextAndAnswers401` (item 13); `emptyBodyCountsAsTriggered`, `nullBodyCountsAsTriggered`, `malformedJsonCountsAsTriggered` (item 16); `ProfileApiTests` uses `ProfileSnapshot` for restore, imports `nCopies`, typed container (item 17); `hookClientUsesTheConfiguredTimeouts` asserting 5 s / 15 s (item 19; expose the request factory settings via a package-private accessor or assert the constants are what `siteRebuildTrigger` passes); one `Cache-Control: no-store` assertion per admin module (profile, skills, projects, messages, publish) (item 20); one 401-without-token assertion per admin module where missing (item 21); `expiresHeaderCannotReEnableCachingOnErrors` (item 12).
- [ ] **Step 2: Run** the touched classes → new behavior tests FAIL where behavior changes (Expires guard); pure test additions may pass immediately — say so.
- [ ] **Step 3: Implement** the cleanups.
- [ ] **Step 4: Run** `./mvnw -q verify` → PASS.
- [ ] **Step 5: Commit** (two commits allowed: `refactor: small cleanups from the 9b-1 reviews`, `test: cover admin no-store, auth and hook edge cases`).

### Task 8: Frontend fixes (items 22, 24, 25, 26)

**Files:**
- Modify: `frontend/src/app/public/project/project-page.ts`, `frontend/src/app/core/http/server-api-url.backend.ts`, `frontend/src/app/admin/admin-layout/admin-layout.scss`, global styles file where custom properties live (`frontend/src/styles.scss` or equivalent)
- Test: `project-page.spec.ts`, `server-api-url.backend.spec.ts`, the contact form spec

**Interfaces:**
- API call: `` `/api/projects/${encodeURIComponent(this.slug())}` ``.
- `ServerApiUrlBackend`: rewrite only when the request URL is relative (`/api/...`) or its origin is the server platform's own origin (`http://localhost` per the existing comment); any other absolute URL passes through untouched.
- `--tap-target: 44px` defined once; the 5 literals use `var(--tap-target)`.

- [ ] **Step 1: Failing tests** — `encodesTheSlugInTheApiCall` (slug `a b` → request `/api/projects/a%20b`); `absoluteForeignApiUrlIsNotRewritten` (`https://example.com/api/x` passes through); contact form: `focusesFirstInvalidFieldAfterRender` asserts `document.activeElement` is the first invalid control after change detection/`afterNextRender`; `validFormDoesNotMoveFocus`.
- [ ] **Step 2: Run** `npm test -- --watch=false` → FAIL.
- [ ] **Step 3: Implement.**
- [ ] **Step 4: Run** same → PASS; `npm run build` succeeds (needs `SITE_URL`/`API_URL` as in CI — check `package.json`/CI workflow for the env the build expects).
- [ ] **Step 5: Commit** `fix(frontend): encode slugs, narrow the prerender API rewrite, one tap-target size`. Take a 375 px screenshot of `/es/admin/` nav before/after (visual design rule) and confirm no change.

### Task 9: Build scripts (items 23, 27, 28, 29)

**Files:**
- Modify: `frontend/scripts/preload-font.mjs`, `frontend/scripts/verify-prerender.mjs`, `frontend/scripts/copy-root.mjs` (only if needed)
- Test: `preload-font.test.mjs`, `verify-prerender.test.mjs`, `copy-root.test.mjs`

**Interfaces:**
- `preload-font.mjs` processes every HTML page of the build including `404.html` per locale and admin shells; a page without `</head>` throws `Error("No </head> in <path>")` (exit code 1).
- `verify-prerender.mjs`: when `API_URL` is set, every admin page/shell must contain `<meta name="api-origin"`; otherwise fail with the offending path.

- [ ] **Step 1: Failing tests** — `addsPreloadTo404AndAdminShells`; `failsWhenHeadIsMissing`; `failsWhenAnAdminShellLacksApiOrigin` (and passes when `API_URL` is unset); `copy-root` `csrShellsUnchangedApartFromInjections` (compare fixture before/after minus the documented meta/script injections).
- [ ] **Step 2: Run** `node --test scripts/` → FAIL.
- [ ] **Step 3: Implement.**
- [ ] **Step 4: Run** `node --test scripts/` → PASS; full `npm run build` with CI env → PASS.
- [ ] **Step 5: Commit** `fix(build): preload on every page, fail loudly on missing head or api-origin`.

### Task 10: Infrastructure and docs (items 30–35)

**Files:**
- Modify: `frontend/nginx.conf`, `README.md`, `docs/superpowers/specs/2026-11-14-portafolio-design.md`, `.github/dependabot.yml`

- [ ] **Step 1: nginx** — one shared proxy definition for `/api/`, `/v3/api-docs`, `/swagger-ui` (regex location `~ ^/(api/|v3/api-docs|swagger-ui)` or an included snippet); `resolver 127.0.0.11 valid=10s;` + `set $backend http://backend:8080;` + `proxy_pass $backend;` (keep request URI semantics — with a variable, `proxy_pass` must not append a URI part); verify the `index.csr.html` comment. Check: `docker compose up -d --build` then `curl -s localhost:8080/api/health/liveness` → 200, `/es/` → 200, `docker compose restart backend` then liveness again → 200. `docker compose down` after.
- [ ] **Step 2: README** — deploy-order sentence; admin section lists Inicio, Mensajes, Perfil, Skills, Proyectos (list + edit); Maven stated once as the bundled wrapper (3.10.0); known limitations paragraph: `CF-Connecting-IP` fallback, zero published projects fails the build, rate limits (60/min API, 5/h contact + 50/24 h cap, 5 login attempts/15 min), body limits (16 KiB, 64 KiB admin).
- [ ] **Step 3: Main spec (Spanish)** — fix body mentions that contradict the current setup (Pages → Workers, GCP budget, CORS domain); add module schemas + rate limits where the architecture is described; mark 9b-2 done in section 6.
- [ ] **Step 4: Dependabot** — docker entry `ignore: [{dependency-name: node, update-types: ["version-update:semver-major"]}]`.
- [ ] **Step 5: Commit** `docs: README, spec and local stack brought up to date` (nginx may be its own commit `chore(nginx): one proxy definition, re-resolve the backend`).

### Task 11: Verify, deploy, check

- [ ] **Step 1:** `./mvnw -q verify`, `npm test -- --watch=false`, `node --test scripts/` → all PASS.
- [ ] **Step 2:** Push branch, wait for both CI checks, fast-forward `main`, push.
- [ ] **Step 3:** After Render + Cloudflare deploy: `/es/`, `/en/`, one project page 200 and visually unchanged (screenshot); `/api/projects` 200 `max-age=60`; `/api/admin/session` 401; `/v3/api-docs` 404; Lighthouse mobile `/es/` perf ≥ 90, CLS 0.
- [ ] **Step 4:** Update memory (9b-2 done).
