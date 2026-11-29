# Part 9b-1 — Security hardening — Design

Date: 2026-11-29
Status: draft for owner approval

## Intent and why

Part 9 ("Pulido") is split in three by the owner:

- **9a (done, live 2026-11-29):** visible polish.
- **9b-1 (this document):** close the real security risks deferred from parts 5b–8c.
- **9b-2 (next):** spotless code — precise error mapping, duplication, missing tests, stale docs.
- Admin day-to-day comfort (lingering notices, unsaved-changes guards, expiry notice) is postponed by the owner until after 9b-2.

The owner's goals for 9b, in their words: "código impecable y riesgos de seguridad". Security goes first because it carries real risk and should reach production before the larger cleanup.

## Goals

Each item ships with a test that fails before the fix and passes after it.

1. **Tokens stop working when the admin changes.** Today a JWT stays valid for its full 2 hours after the password is rotated or the admin is removed from the environment.
   - The admin-path JWT validation also checks that the token's subject is the current admin username, and that its `iat` is not earlier than `admin_user.updated_at` (the password-change time, which the initializer already sets).
   - Precision: `iat` has whole seconds; compare against `updated_at` truncated to seconds, so a token issued in the same second as the change stays valid (Claude's call: the 1 s window is harmless, a false rejection right after sign-in is not).
   - Failure answers the same uniform 401 problem JSON as any invalid token.
   - A database error or timeout during this lookup is **not** a token rejection: it answers 503 problem JSON (Claude's call). The admin SPA signs out on any 401, so folding a Neon hiccup into 401 would log the owner out and lose unsaved edits.
   - One DB read per admin request is fine (single admin, low traffic).
2. **Successful logins do not use up attempts.** The login limiter still consumes before the password check (so parallel guesses can't race past it), and gives the attempt back on success.
3. **IPv6 clients are limited per /64.** One IPv6 user owns a whole /64 and can rotate addresses inside it to get a fresh bucket each time. `ClientAddress` (or a key function next to it) maps an IPv6 address to its /64 prefix; IPv4 stays per address. Applies to the global limiter, the contact limiter and the login limiter. IPv4-mapped IPv6 addresses count as IPv4; parsing must never do DNS lookups. Unparseable values fall back to the raw string.
4. **The contact daily cap cannot be passed by sending in parallel.** Today two concurrent submits can both count 49 and store 51. `ContactService.submit` takes a transaction-scoped Postgres advisory lock (`pg_advisory_xact_lock` with a fixed key) before counting. Claude's call: a lock is simpler than a counter table and the endpoint is rare.
5. **Skill names are unique regardless of case at the database level.** Today the case-insensitive check runs in code only, so two parallel requests could store "Java" and "java". A new migration adds a unique index on `lower(name)` in `profile.skill`; the existing `DataIntegrityViolationException → 409` path then covers the race. Before creating it, the migration must not fail on production data (production has no case duplicates because the code check exists; the migration simply creates the index).
6. **Error answers are never cached.** Today an error on a public GET path (`/api/profile`, `/api/projects/**`) keeps `Cache-Control: public, max-age=60` (for example a 404 for an unknown slug or a 500). Every response with status ≥ 400 carries `no-store`. How is the builder's call (for example a response wrapper in `ApiHeadersFilter` that switches the header when an error status is set, or setting it in the error paths); the test covers a 404 and a 500 on a public path.
7. **The deploy hook URL is validated.** At startup, `CLOUDFLARE_DEPLOY_HOOK_URL` must be `https` with host `api.cloudflare.com` (host compared case-insensitively, no explicit port; the path is not checked — Claude's call, Cloudflare may change it); anything else logs a warning (never the URL) and publishing behaves as not configured (503). This stops a misconfigured or tampered variable from turning Publicar into a request to an arbitrary host.
8. **Deploy hook answers are handled safely.**
   - A 2xx answer whose body can't be parsed counts as success with no build id (today it becomes a 502 although Cloudflare accepted the build).
   - A build id longer than 64 characters (the column size) is dropped, not stored and not allowed to fail the insert.
9. **The runtime role has only the rights it uses.** A new migration revokes rights `portfolio_app` never needs:
   - `update, delete` on `publishing.publication` (append-only).
   - `insert, delete` on `profile.profile` (single row, only updated).
   - Tests (Testcontainers, connecting as the app role) assert these are denied and that the app still works.
   - Tests that currently delete the profile row through the app-role connection (for example `ProfileApiTests.returnsNotFoundProblemWhenProfileIsMissing`) switch to the owner connection.
   - Default privileges for future tables stay as they are.
10. **Spring Security's default logout endpoint is gone.** Today `POST /logout` answers a 302 redirect, an endpoint the app never uses. It is disabled; the request then gets the normal 404/403 problem JSON.
11. **Missing auth tests are added:** a token with a future `nbf` is rejected (more than the validator's default 60 s clock skew ahead); a token signed with another secret is rejected after `JWT_SECRET` rotation (documents that rotating the secret is the way to revoke everything at once).

## Non-goals

- Anything in 9b-2 (error mapping beyond what is listed above, duplication, stale docs, the local nginx config).
- Admin UX items (postponed by the owner).
- Fallback when `CF-Connecting-IP` is missing: in production the header is always present (verified live in part 5b); Claude's call is to leave it and document it in 9b-2.
- New features, refresh tokens, multi-admin, logout endpoint for the SPA.

## Anti-goals

- Locking the owner out: rule 1 must never reject a token issued after the latest password change; rule 2 must never block a correct password once the window allows it.
- Leaking secrets: the hook URL, passwords and tokens are never logged or put in error bodies.
- Breaking the public site: the public endpoints keep their 60 s cache on success and keep ignoring bearer tokens.
- Any cost (the project's $0 rule): nothing new outside the existing free tiers.
- Editing applied Flyway migrations: changes go in new migrations (V12+).

## Constraints

- Spring Boot backend, modular monolith (Modulith boundary test must stay green); one instance on Render free, Neon Postgres.
- Flyway runs as the owner role; the app runs as `portfolio_app`.
- English in code, commits and docs.
- `main` requires the two CI checks: push the branch, wait for green, then push `main`.
- Never probe production login from the owner's IP (it rate-limits the owner).

## Approaches (owner chose A)

- **A. Two deliveries, security first (chosen):** 9b-1 security (~12 items, this doc), then 9b-2 code quality (~20). Real risks reach production sooner and each delivery is reviewed whole.
- B. One delivery with everything: one cycle, but a large branch and security waits for the rest.
- C. Fix the important items, document the rest as conscious decisions: fastest, but the README would show a to-do list to recruiters.

## Left to the builder

- Exact class placement inside the auth and shared packages, keeping module boundaries.
- Order of commits (one item per commit is preferred).
- The advisory lock key value.
- How the IPv6 /64 key is computed (for example `InetAddress` bytes masked to 8 bytes).

## Done when

- All items above implemented with tests; backend and frontend suites and CI green.
- Deployed; anonymous production checks: admin endpoints 401, public GET 200 with `max-age=60`, unknown slug 404 with `no-store`, `POST /logout` no longer 302. The owner signs in once to confirm rule 1 doesn't lock them out, and checks that Inicio still shows Publicar as available (proves the production hook URL passes rule 7; if not, publishing reports not configured and the Render value must be fixed).
- Main spec updated (9b-1 done, 9b-2 next) and project memory updated.
