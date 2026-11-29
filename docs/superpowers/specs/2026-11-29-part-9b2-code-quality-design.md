# Part 9b-2 — Code quality — Design

Date: 2026-11-29
Status: draft for owner approval

## Intent and why

The owner wants the code "impecable" before sharing the portfolio: a recruiter or engineer reading the GitHub repo should find no loose ends — precise error handling, no duplication, honest tests, current docs. This part closes the code-quality items deferred from parts 1–9b-1.

Order agreed by the owner (2026-11-29): 9b-1 security (done, live) → **9b-2 code quality (this document)** → improvements later (admin day-to-day UX, project images for the owner's videogame, technology icons on skills).

## Goals

Grouped in four blocks. Every behavior change ships with a test that fails first. Items marked *(test only)* add or strengthen tests without changing behavior.

### Block 1 — Backend: errors and layering

1. **Precise integrity-error mapping.** `SkillEditor.flush` and `ProjectEditor` map *every* `DataIntegrityViolationException` to "duplicate name"/"duplicate slug" (409). Only a violation of the matching unique constraint (`skill_name_key` / `skill_name_lower_key` for skills, the project slug unique constraint for projects — read the real names from the migrations) maps to 409; any other integrity error propagates (500 problem JSON, logged). Tests: duplicate still 409; a different violation (e.g. a forced not-null/check failure) is not reported as a duplicate.
2. **Application exceptions don't depend on Spring Web.** `ProfileNotFoundException` and `ProjectNotFoundException` extend `ErrorResponseException`. They become plain `RuntimeException`s; their 404 problem JSON comes from the existing web advices (`ProfileWebAdvice`, `ProjectsWebAdvice`), with the same detail text as today. Existing 404 tests stay green unchanged.
3. **`ProjectRequest.Create` stops duplicating `ProjectRequest`.** The two records repeat components, normalization and the technologies validation. Restructure so the shared part is defined once (Claude's call on the exact shape, e.g. `Create` holding the slug plus a nested `ProjectRequest`, or a shared normalizer). The JSON accepted by the API does not change (frontend untouched); the validation error field for technologies is reported as `technologies` instead of `technologiesValid` (the frontend does its own validation and doesn't read this field — checked).
4. **Slug normalized server-side.** The create slug is stripped before validation like every other text field.
5. **The single profile is read directly** instead of `findAll().stream().findFirst()` — in `ProfileService` and `ProfileEditor` (repository method returning `Optional`).
6. **429 body built like every other problem.** `RateLimitFilter` writes its 429 from a `ProblemDetail` serialized by the app's JSON mapper instead of a hand-concatenated string. Same fields and values as today.
7. **Tomcat error valve guard.** `ProblemJsonErrorReportValve.report` also skips when the error was already reported (`response.isErrorReportRequired()` / `setErrorReported` semantics), so it never writes twice.
8. **OpenAPI beans only when springdoc is on.** `OpenApiConfig` beans are created only when `springdoc.api-docs.enabled=true`; the existing OpenAPI tests still pass with it enabled, and a test asserts the beans are absent by default.
9. **Stable problem type for "publishing not configured".** The 503 for an unconfigured hook carries a problem `type` URI (e.g. `urn:portfolio:problem:publishing-not-configured`, Claude's call on the exact value); the admin home page checks `type`, not the English `detail` text.
10. **Contact timestamps use one clock.** `created_at` is written by the app clock but the daily cap counts with the database's `now()`. Use the database clock for both: V8 already has `default now()`; the entity stops setting it (`insertable = false`, generated on insert, e.g. Hibernate `@Generated`/`@CurrentTimestamp(source = DB)`, Claude's call) so the 24 h window can't drift. Nothing reads `createdAt` right after save today (only the inbox list), so no refresh is needed beyond what the generator gives.
11. **Advisory lock can't wait forever.** The contact daily-cap lock gets a short `lock_timeout` (`SET LOCAL lock_timeout = '5s'`, Claude's call); a timeout (SQLSTATE 55P03, surfacing as Spring's `CannotAcquireLockException` or `PessimisticLockingFailureException`) answers a plain 503 problem JSON, no custom type (Claude's call).
12. Small cleanups from 9b-1 reviews: `ClientAddress` regex as a `static final Pattern`; `ProblemAuthenticationHandlers` keeps the 503 writer as a named helper instead of a widened `write`; `ProblemErrorController` long builder chain split; `CloudflareDeployHook` import order; `ErrorsAreNotCached` also guards `setDateHeader`/`Expires` *(theoretical, cheap)*.

### Block 2 — Tests that are missing or weak *(test only unless noted)*

13. `AdminTokenFreshnessFilterTests`: policy says "not current" → context cleared, chain not called, 401.
14. Skill case-insensitive index test asserts `DuplicateKeyException` (not the broad parent).
15. `ContactServiceConcurrencyTests` asserts the start latch actually opened.
16. Cloudflare hook: empty body, `null` body and malformed JSON (`{`) all count as triggered with no build id.
17. `ProfileApiTests` restores the profile row with `ProfileSnapshot` instead of a generic `queryForMap` copy; `nCopies` imported; no raw `PostgreSQLContainer` type.
18. Contact: an email containing NUL is rejected (400).
19. Publishing: the hook client's connect/read timeouts are the configured values (5 s / 15 s).
20. Admin endpoints answer `Cache-Control: no-store` (one assert per module's admin controller).
21. At least one admin operation per module is asserted to require a token (401 without one).
22. Frontend: the contact form test proves focus moves to the first invalid field *after render* (today's test passes even if focus never moves); a valid form does not move focus.
23. Build scripts: a new `copy-root` test proves the CSR shells (`index.csr.html`) are copied byte-for-byte apart from the documented injections (no other rewriting).

### Block 3 — Frontend and build scripts

24. The public project page URL-encodes the slug in its API call.
25. `ServerApiUrlBackend` (SSR/prerender) rewrites only requests whose URL starts with the relative `/api/` prefix, not any URL containing `/api/`.
26. The 44 px tap-target size (5 literals in `admin-layout.scss`) becomes one CSS custom property (e.g. `--tap-target`).
27. `preload-font.mjs` also adds the font preload to the 404 pages and the admin shells.
28. `preload-font.mjs` (and any build script that injects into `</head>`) fails the build loudly when `</head>` is missing instead of silently skipping.
29. A production build (when `API_URL` is set) fails in the verify step if any admin shell or page lacks the `api-origin` meta. The runtime relative `/api` fallback stays, because the local compose stack and `ng serve` legitimately use it through the nginx/dev proxy (Claude's call).

### Block 4 — Infrastructure and docs

30. Local nginx (`frontend/nginx.conf`): the three identical proxy blocks share one definition (e.g. an `include` snippet or a regex location); the backend name is re-resolved (Docker DNS `resolver 127.0.0.11` + variable) so a restarted backend container is reached; the `index.csr.html` comment is checked against the actual behavior and corrected only if wrong.
31. README: deploy-order sentence corrected; the admin section names every admin page (not only the projects list); target/limitation notes current.
32. Docs record the known limitations as conscious decisions: missing `CF-Connecting-IP` falls back to the socket address (always present in production behind Cloudflare); zero published projects fails the build (by design, the admin prevents it); rate-limit and size limits values.
33. Main spec body: remove/annotate leftover mentions that contradict the current setup (Pages vs Workers, GCP budget lines, CORS domain), and add the module schemas + rate limits where the body describes the architecture.
34. Maven: the README says Maven 3.9 while the wrapper uses 3.10.0; the README states the wrapper's version once (or just says "the bundled Maven wrapper").
35. Dependabot: the docker ecosystem entry ignores `node` semver-major updates (`dependency-name: node`, `update-types: ["version-update:semver-major"]`); today only npm ignores some majors.

## Non-goals

- Admin day-to-day UX items (lingering notices, unsaved-changes guard on Skills, expiry notice, disabled buttons during row requests, back-navigation scroll, dashboard error states, inbox a11y polish, last-write-wins across tabs) — postponed by the owner.
- Project images, videogame entry, technology icons — the next "improvements" part.
- Soft-404 for non-prerendered pages, refresh tokens, new features.

## Anti-goals

- Changing what visitors see or what the API accepts/returns (other than the listed error-mapping and problem `type` additions).
- Weakening any 9b-1 security behavior; editing applied migrations (V1–V13); any cost.
- Big-bang refactors: each item stays a focused change with its own commit.

## Constraints

- Spring Boot 4.1.2, Java 17, Spring Modulith (`ModularityTests` green); Angular frontend; Testcontainers (Docker Desktop must be running).
- English in code, commits, docs (the main spec is in Spanish and stays Spanish).
- `main` requires the two CI checks; push the branch, wait for green, then push `main`.

## Approaches (owner chose A)

- **A. One delivery in four blocks (chosen):** backend, tests, frontend/scripts, infra/docs; few tasks per block with per-task review, as in 9b-1. Low risk: almost nothing changes for visitors.
- B. Only what a recruiter would notice (~20 items), document the rest: faster, leaves loose ends.
- C. Two deliveries (backend+tests, then frontend+docs): more deploy cycles for no urgency.

## Left to the builder

Exact class shapes for item 3, the problem `type` URI value, the lock timeout value, how nginx shares the proxy block, task grouping and commit order.

## Done when

All items implemented or explicitly skipped with a reason in the plan ledger; backend, frontend and script suites plus CI green; deployed; public pages unchanged (spot-check `/es/`, `/en/`, a project page); main spec and memory updated (9b-2 done).
