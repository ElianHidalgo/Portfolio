# Part 9b-1 Security Hardening Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Close the security risks deferred from parts 5b–8c (token revocation, limiter fairness, cap race, DB-level uniqueness, error caching, hook validation, least-privilege grants, stray logout endpoint).

**Architecture:** Changes stay inside the existing Modulith modules (`auth`, `contact`, `profile`, `publishing`, `shared`). Database changes go in new Flyway migrations V12 and V13 (never edit applied ones). Every item is one task with its own failing-first test.

**Tech Stack:** Java 17, Spring Boot 4.1.2, Spring Security resource server (HS256 JWT), Spring Data JPA, Flyway, PostgreSQL 17 (Testcontainers), Bucket4j, JUnit 5 + MockMvc.

**Spec:** `docs/superpowers/specs/2026-11-29-part-9b1-security-hardening-design.md`

## Global Constraints

- English in code, comments, commits and docs.
- Never edit applied migrations (V1–V11); new ones are V12, V13.
- Never log or return the deploy hook URL, passwords or tokens.
- Public endpoints keep `Cache-Control: public, max-age=60` on success and keep ignoring bearer tokens.
- Modulith boundary test (`ModularityTests`) stays green.
- Run backend tests from `backend/`: `./mvnw -q test -Dtest=<Class>` for one class, `./mvnw -q verify` for all.
- Commit messages end with `Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>`.
- No production login probes.

## Review Focus

1. Owner signs in in the same second a password-change deploy finishes → token accepted (Task 1 test `tokenIssuedInTheSameSecondAsThePasswordChangeIsAccepted`).
2. Neon asleep or failing during an admin request → 503 problem JSON, never 401 (Task 1 test `databaseFailureAnswers503`).
3. `CF-Connecting-IP: ::ffff:203.0.113.7` → keyed as `203.0.113.7` (Task 3 test `ipv4MappedIpv6CountsAsIpv4`).
4. `CF-Connecting-IP` holding a hostname or garbage → raw string, no DNS lookup (Task 3 test `nonLiteralValuesAreKeptRawWithoutLookup`).
5. Hook URL with uppercase host or surrounding spaces → accepted; with a port or `http` → not configured (Task 7 tests).

---

### Task 1: Tokens die when the admin changes (spec items 1 and 11)

**Files:**
- Create: `backend/src/main/java/dev/elianhidalgo/portfolio/auth/application/AdminTokenPolicy.java`
- Create: `backend/src/main/java/dev/elianhidalgo/portfolio/auth/web/AdminTokenFreshnessFilter.java`
- Modify: `backend/src/main/java/dev/elianhidalgo/portfolio/auth/web/SecurityConfig.java`
- Modify: `backend/src/main/java/dev/elianhidalgo/portfolio/auth/web/ProblemAuthenticationHandlers.java` (only if a 503 writer helper fits there)
- Modify: `backend/src/test/java/dev/elianhidalgo/portfolio/TestTokens.java`
- Test: `backend/src/test/java/dev/elianhidalgo/portfolio/auth/AdminAccessTests.java`, new `backend/src/test/java/dev/elianhidalgo/portfolio/auth/AdminTokenFreshnessFilterTests.java`

**Interfaces:**
- Produces: `AdminTokenPolicy` (`@Service`, auth.application) with `boolean isCurrent(String subject, Instant issuedAt)` — true only when an account with that username exists and `issuedAt` (whole seconds) is not before `account.getUpdatedAt().truncatedTo(ChronoUnit.SECONDS)`. `issuedAt == null` → false. Database errors (`DataAccessException`) propagate.
- Produces: `AdminTokenFreshnessFilter extends OncePerRequestFilter` (auth.web, **not** a `@Component`, so Boot doesn't register it globally), constructed in `SecurityConfig` and added with `.addFilterAfter(filter, BearerTokenAuthenticationFilter.class)`. When the `SecurityContext` holds a `JwtAuthenticationToken`: not current → clear the context and call the existing `ProblemAuthenticationHandlers.commence(...)` with an `InvalidBearerTokenException` (same 401 body/headers as any bad token); `DataAccessException` → 503 `application/problem+json`, `Cache-Control: no-store`, detail `"Sign-in check unavailable, try again"`. Otherwise continue the chain.
- Produces (tests): `TestTokens.signed(String base64Secret, String issuer, String subject, Instant issuedAt, Instant notBefore, Duration lifetime)`; existing overload delegates with subject `admin`, `notBefore` null.

- [ ] **Step 1: Write failing tests in `AdminAccessTests`** (use an owner `JdbcTemplate` built like `DatabasePrivilegesTests.tablesLiveInTheirModuleSchema` to move `auth.admin_user.updated_at`; restore it in `@AfterEach` to `now() - interval '1 day'`):
  - `rejectsTokenIssuedBeforeThePasswordChange`: set `updated_at = now()`, token `iat = now - 10 min` → `expectUnauthorized`.
  - `tokenIssuedInTheSameSecondAsThePasswordChangeIsAccepted`: set `updated_at` to `T` with a fraction (e.g. `date_trunc('second', now()) + interval '0.7 second'`), token `iat = date_trunc(second)` → 200.
  - `rejectsTokenForAnotherUsername`: subject `someone-else` → 401.
  - `rejectsTokenOnceTheAdminIsRemoved`: delete the row (re-insert in `@AfterEach` by calling `AdminAccountInitializer.sync(new AdminCredentials(ADMIN_USERNAME, ADMIN_PASSWORD))`) → 401.
  - `rejectsTokenNotValidYet`: `nbf = now + 5 min` (beyond the 60 s default skew) → 401.
  - `secretRotationRevokesEveryToken`: token signed with `TestTokens.OTHER_SECRET` while the app uses `JWT_SECRET` → 401 (documents rotation as global revoke).
- [ ] **Step 2: Write failing `AdminTokenFreshnessFilterTests`** (plain unit test, Mockito `AdminTokenPolicy`, `MockHttpServletRequest/Response`, context holding a `JwtAuthenticationToken`):
  - `databaseFailureAnswers503`: policy throws `DataAccessResourceFailureException` → status 503, content type problem JSON, `Cache-Control: no-store`, chain not called, body does not contain the token.
  - `currentTokenPassesThrough`: policy true → chain called once.
  - `requestsWithoutJwtAreUntouched`: empty context → policy never called, chain called.
- [ ] **Step 3: Run** `./mvnw -q test -Dtest='AdminAccessTests,AdminTokenFreshnessFilterTests'` → new tests FAIL.
- [ ] **Step 4: Implement** `AdminTokenPolicy`, `AdminTokenFreshnessFilter`, wire in `SecurityConfig`, extend `TestTokens`.
- [ ] **Step 5: Run** the same command, then `./mvnw -q test -Dtest='Admin*Tests,Login*Tests'` → all PASS (initializer tests that change the password still pass: they issue no tokens).
- [ ] **Step 6: Commit** `feat(auth): reject tokens issued before the latest admin change`.

### Task 2: Successful logins give the attempt back (spec item 2)

**Files:**
- Modify: `backend/src/main/java/dev/elianhidalgo/portfolio/shared/ClientRateLimiter.java`
- Modify: `backend/src/main/java/dev/elianhidalgo/portfolio/auth/web/LoginController.java`
- Test: `backend/src/test/java/dev/elianhidalgo/portfolio/shared/ClientRateLimiterTests.java`, `backend/src/test/java/dev/elianhidalgo/portfolio/auth/LoginApiTests.java`

**Interfaces:**
- Produces: `ClientRateLimiter.refund(String clientKey)` — adds one token back to an existing bucket (Bucket4j `addTokens(1)`, never above capacity); unknown key → no-op.

- [ ] **Step 1: Failing tests:**
  - `ClientRateLimiterTests.refundReturnsOneAttempt`: capacity 2, consume twice, `refund`, next `tryConsume` empty; then rejected.
  - `ClientRateLimiterTests.refundNeverExceedsCapacity`: fresh key, `refund` ×3, then only `capacity` consumes succeed.
  - `LoginApiTests.successfulLoginsDoNotUseUpAttempts`: from one `CF-Connecting-IP`, 6 correct logins → all 200, then 5 wrong → 401 each, 6th wrong → 429.
- [ ] **Step 2: Run** `./mvnw -q test -Dtest='ClientRateLimiterTests,LoginApiTests'` → FAIL.
- [ ] **Step 3: Implement** `refund`; in `LoginController.login` call `attemptLimiter.refund(key)` after `loginService.login` returns (consume stays before the password check).
- [ ] **Step 4: Run** same → PASS.
- [ ] **Step 5: Commit** `fix(auth): successful sign-ins no longer count against the attempt limit`.

### Task 3: IPv6 clients share one bucket per /64 (spec item 3)

**Files:**
- Modify: `backend/src/main/java/dev/elianhidalgo/portfolio/shared/ClientAddress.java`
- Test: new `backend/src/test/java/dev/elianhidalgo/portfolio/shared/ClientAddressTests.java`, `backend/src/test/java/dev/elianhidalgo/portfolio/shared/RateLimitTests.java`

**Interfaces:**
- Produces: `ClientAddress.of(HttpServletRequest)` keeps its signature and now returns a rate-limit key; new `static String keyFor(String address)`:
  - Only values matching `^[0-9A-Fa-f:.]+$` and containing `:` are parsed (`InetAddress.getByName` on such a literal never does DNS); zone ids (`%`) and anything else are returned unchanged.
  - IPv4-mapped (`::ffff:a.b.c.d`) → `a.b.c.d`.
  - Other IPv6 → first 8 bytes kept, rest zeroed, formatted as `<hostAddress>/64`.
  - IPv4 → unchanged.

- [ ] **Step 1: Failing `ClientAddressTests`:**
  - `ipv6AddressesInTheSame64ShareAKey`: `keyFor("2001:db8:1:2:aaaa::1")` equals `keyFor("2001:db8:1:2:bbbb::9")` and ends with `/64`.
  - `differentIpv6PrefixesGetDifferentKeys`: `2001:db8:1:2::1` vs `2001:db8:1:3::1` differ.
  - `ipv4MappedIpv6CountsAsIpv4`: `keyFor("::ffff:203.0.113.7")` → `"203.0.113.7"`.
  - `ipv4IsUnchanged`: `"203.0.113.7"` → same.
  - `nonLiteralValuesAreKeptRawWithoutLookup`: `"example.com"` and `"not an ip"` → unchanged.
- [ ] **Step 2: Failing `RateLimitTests.ipv6RotationInsideA64IsStillLimited`**: requests to `/api/profile` with `CF-Connecting-IP` `2001:db8:9:9::<n>` for n=1..61 → the 61st is 429 (limit 60/min from config).
- [ ] **Step 3: Run** `./mvnw -q test -Dtest='ClientAddressTests,RateLimitTests'` → FAIL.
- [ ] **Step 4: Implement** `keyFor` and use it in `of`; update the class Javadoc.
- [ ] **Step 5: Run** same plus `ContactApiTests,LoginApiTests` → PASS.
- [ ] **Step 6: Commit** `fix(shared): rate-limit IPv6 clients per /64`.

### Task 4: The contact daily cap holds under parallel sends (spec item 4)

**Files:**
- Modify: `backend/src/main/java/dev/elianhidalgo/portfolio/contact/domain/ContactMessageRepository.java`
- Modify: `backend/src/main/java/dev/elianhidalgo/portfolio/contact/application/ContactService.java`
- Test: `backend/src/test/java/dev/elianhidalgo/portfolio/contact/ContactApiTests.java` (or a new `ContactServiceConcurrencyTests.java` in the same package)

**Interfaces:**
- Produces: `ContactMessageRepository.lockDailyCap()` — native query `select 1 from (select pg_advisory_xact_lock(:key)) as l` returning `Integer`, with the key a constant `DAILY_CAP_LOCK_KEY = 8_100_001L` declared in `ContactService` (passed as a parameter). `submit` calls it first, inside its transaction.

- [ ] **Step 1: Failing test `parallelSubmitsNeverPassTheDailyCap`**: owner JDBC clears `contact.message` and inserts `dailyCap - 2` rows (cap read from `@Value("${app.contact.daily-cap:50}")`); 10 threads call `ContactService.submit` at once (start latch); count `InboxFullException`s; assert final row count == cap and exactly 8 rejections. Clean up rows after.
- [ ] **Step 2: Run** `./mvnw -q test -Dtest=<that class>` → FAIL (count > cap; may need a few repetitions — use `@RepeatedTest(5)`).
- [ ] **Step 3: Implement** the lock.
- [ ] **Step 4: Run** same → PASS; then `ContactApiTests,AdminMessagesApiTests` → PASS.
- [ ] **Step 5: Commit** `fix(contact): serialize the daily-cap check with an advisory lock`.

### Task 5: Skill names unique regardless of case in the database (spec item 5)

**Files:**
- Create: `backend/src/main/resources/db/migration/V12__skill_name_unique_ignoring_case.sql` — `create unique index skill_name_lower_key on profile.skill (lower(name));`
- Test: `backend/src/test/java/dev/elianhidalgo/portfolio/profile/AdminSkillsApiTests.java`

- [ ] **Step 1: Failing test `databaseRejectsANameDifferingOnlyInCase`**: as the app role (`JdbcTemplate` autowired), insert a skill whose name is an existing skill's name upper-cased → `DataIntegrityViolationException` (`DuplicateKeyException`).
- [ ] **Step 2: Run** `./mvnw -q test -Dtest=AdminSkillsApiTests` → FAIL.
- [ ] **Step 3: Add V12.**
- [ ] **Step 4: Run** same plus `DatabasePrivilegesTests,ProfileApiTests` → PASS (existing 409 tests unchanged).
- [ ] **Step 5: Commit** `fix(profile): enforce case-insensitive skill names in the database`.

### Task 6: Error answers are never cached (spec item 6)

**Files:**
- Modify: `backend/src/main/java/dev/elianhidalgo/portfolio/shared/web/ApiHeadersFilter.java`
- Modify: `backend/src/main/java/dev/elianhidalgo/portfolio/shared/web/ProblemErrorController.java`
- Test: `backend/src/test/java/dev/elianhidalgo/portfolio/shared/ErrorAndHeadersTests.java`, new `backend/src/test/java/dev/elianhidalgo/portfolio/shared/PublicErrorCachingTests.java`

**Interfaces:**
- `ApiHeadersFilter` wraps the response (`HttpServletResponseWrapper`) for public GETs so that `setStatus(code)` / `sendError(...)` with code ≥ 400 replaces `Cache-Control` with `no-store` before delegating. `ProblemErrorController` sets `Cache-Control: no-store` on its response (covers container error dispatches).

- [ ] **Step 1: Failing tests:**
  - `ErrorAndHeadersTests.unknownProjectIsNotCached`: `GET /api/projects/does-not-exist` → 404, `Cache-Control: no-store`.
  - `ErrorAndHeadersTests.successStaysCacheable`: `GET /api/projects` → 200, `public, max-age=60` (keep if an equivalent exists).
  - `PublicErrorCachingTests.serverErrorOnAPublicPathIsNotCached`: `@MockitoBean ProfileService` whose read method throws `IllegalStateException` → `GET /api/profile` → 500, `Cache-Control: no-store`, problem JSON.
- [ ] **Step 2: Run** `./mvnw -q test -Dtest='ErrorAndHeadersTests,PublicErrorCachingTests'` → FAIL.
- [ ] **Step 3: Implement.**
- [ ] **Step 4: Run** same plus `ProfileApiTests,ProjectsApiTests,RateLimitTests` → PASS.
- [ ] **Step 5: Commit** `fix(api): never cache error responses on public paths`.

### Task 7: Deploy hook URL and answers handled safely (spec items 7 and 8)

**Files:**
- Modify: `backend/src/main/java/dev/elianhidalgo/portfolio/publishing/infrastructure/PublishingConfig.java`
- Modify: `backend/src/main/java/dev/elianhidalgo/portfolio/publishing/infrastructure/CloudflareDeployHook.java`
- Test: `backend/src/test/java/dev/elianhidalgo/portfolio/publishing/CloudflareDeployHookTests.java`, new `backend/src/test/java/dev/elianhidalgo/portfolio/publishing/PublishingConfigTests.java` (same package as `PublishingConfig` → place it in `...publishing.infrastructure` test package so it can call the package-private config)

**Interfaces:**
- `PublishingConfig` gains `static boolean isAcceptedHookUrl(String url)`: parse with `URI`; true only if scheme equals `https` (case-insensitive), host equals `api.cloudflare.com` (case-insensitive), port is `-1`, no user-info. Invalid → `NotConfigured` and a `log.warn` that never includes the URL (`"CLOUDFLARE_DEPLOY_HOOK_URL is not a Cloudflare deploy hook URL: publishing disabled"`).
- `CloudflareDeployHook.trigger()`: read the body as `String`; status errors and unreachable keep current behavior; parse JSON separately — parse failure, missing id, or id longer than 64 chars → `Optional.empty()` (log `debug` without the body).

- [ ] **Step 1: Failing tests:**
  - `PublishingConfigTests`: accepted — `https://api.cloudflare.com/client/v4/workers/builds/deploy_hooks/x`, `HTTPS://API.CLOUDFLARE.COM/x`, and the same with surrounding spaces (config strips first); rejected — `http://api.cloudflare.com/x`, `https://api.cloudflare.com:8443/x`, `https://evil.example/x`, `https://api.cloudflare.com.evil.example/x`, `https://user@api.cloudflare.com/x`, `not a url`. `siteRebuildTrigger("https://evil.example/x").isConfigured()` is false and captured output does not contain `evil.example`.
  - `CloudflareDeployHookTests.unreadableSuccessBodyStillCountsAsTriggered`: 200 `text/plain` "ok" → `Optional.empty()`, no exception.
  - `CloudflareDeployHookTests.overlongBuildIdIsDropped`: `build_uuid` of 65 chars → `Optional.empty()`.
- [ ] **Step 2: Run** `./mvnw -q test -Dtest='PublishingConfigTests,CloudflareDeployHookTests'` → FAIL.
- [ ] **Step 3: Implement.**
- [ ] **Step 4: Run** same plus `PublishApiTests` → PASS.
- [ ] **Step 5: Commit** `fix(publishing): accept only Cloudflare hook URLs and tolerate odd hook answers`.

### Task 8: Least-privilege grants and no default logout (spec items 9 and 10)

**Files:**
- Create: `backend/src/main/resources/db/migration/V13__revoke_unused_app_rights.sql`:
  ```sql
  -- Publications are append-only; the profile is a single row that is only updated.
  revoke update, delete on publishing.publication from portfolio_app;
  revoke insert, delete on profile.profile from portfolio_app;
  ```
- Modify: `backend/src/main/java/dev/elianhidalgo/portfolio/auth/web/SecurityConfig.java` — `.logout(AbstractHttpConfigurer::disable)`.
- Modify: `backend/src/test/java/dev/elianhidalgo/portfolio/profile/ProfileApiTests.java` (and `ProfileSnapshot` if it inserts/deletes `profile.profile`) — use an owner `JdbcTemplate` for profile-row deletes/inserts.
- Test: `backend/src/test/java/dev/elianhidalgo/portfolio/DatabasePrivilegesTests.java`, `backend/src/test/java/dev/elianhidalgo/portfolio/auth/AdminAccessTests.java`

- [ ] **Step 1: Failing tests:**
  - `DatabasePrivilegesTests.runtimeRoleCannotRewritePublicationHistory`: as app role, `update publishing.publication set build_id = null` and `delete from publishing.publication` → SQLState `42501`; `insert` (in a rolled-back transaction) succeeds.
  - `DatabasePrivilegesTests.runtimeRoleCanOnlyUpdateTheProfile`: `delete from profile.profile` and an `insert` → `42501`; `update profile.profile set ... = ...` (rolled back) → 1 row.
  - `AdminAccessTests.defaultLogoutEndpointIsGone`: `POST /logout` → status is not 302 and no `Location` header.
- [ ] **Step 2: Run** `./mvnw -q test -Dtest='DatabasePrivilegesTests,AdminAccessTests'` → FAIL.
- [ ] **Step 3: Add V13, disable logout, switch the profile tests to the owner connection.**
- [ ] **Step 4: Run** `./mvnw -q verify` → all PASS (this also runs `ModularityTests`).
- [ ] **Step 5: Commit** `fix(security): drop unused database rights and the default logout endpoint`.

### Task 9: Docs, deploy and production checks

**Files:**
- Modify: `docs/superpowers/specs/2026-11-14-portafolio-design.md` (section 6 item 9: split 9b into 9b-1 done / 9b-2 pending, one line on what 9b-1 changed)
- Modify: `README.md` security section, only where it lists behavior changed here (token revocation, IPv6 limiting) — skip if it has no such list.

- [ ] **Step 1:** Update the docs; commit `docs: part 9b-1 security hardening done`.
- [ ] **Step 2:** `cd frontend && npm test -- --watch=false` → PASS (frontend untouched, sanity).
- [ ] **Step 3:** Push the branch, wait for both CI checks green, fast-forward `main`, push `main`.
- [ ] **Step 4:** After Render deploys (watch `GET /api/health/liveness` and a new-behavior check), anonymous checks against `https://portfolio-api-nthv.onrender.com`:
  - `GET /api/admin/session` → 401.
  - `GET /api/projects` → 200, `Cache-Control: public, max-age=60`.
  - `GET /api/projects/does-not-exist` → 404, `Cache-Control: no-store`.
  - `POST /logout` → not 302.
- [ ] **Step 5:** Ask the owner to sign in once and confirm Inicio shows Publicar available.
