# Victor Hidalgo — Portfolio

[![CI](https://github.com/ElianHidalgo/Portfolio/actions/workflows/ci.yml/badge.svg)](https://github.com/ElianHidalgo/Portfolio/actions/workflows/ci.yml)

My personal portfolio, built as a full-stack showcase: a **Spring Boot** API designed as a modular monolith, an **Angular** front end prerendered to static HTML and published in English and Spanish, and a private admin panel to manage the content. It runs entirely on free tiers.

**Live:** https://victor-hidalgo.victorelianhe.workers.dev · API: https://portfolio-api-nthv.onrender.com/api/profile

![Portfolio home page, light theme](docs/images/portfolio-home.png)

**Stack:** Java 17 · Spring Boot 4 · Spring Modulith · Flyway · PostgreSQL · Angular 22 (SSR prerender, i18n) · Docker Compose · GitHub Actions · Cloudflare Workers · Render · Neon.

See the [design spec](docs/superpowers/specs/2026-11-14-portafolio-design.md) (in Spanish) for the roadmap and decisions.

## Architecture

```
portfolio/
  backend/             Spring Boot 4 API (Java 17, Maven), Spring Modulith, Flyway, PostgreSQL
  frontend/            Angular 22 app, built once per locale (/en/ and /es/)
  docker-compose.yml   db (PostgreSQL) + backend + frontend (nginx)
  docs/                design spec and implementation plans
```

The backend is a modular monolith. Each feature is a top-level package with `web`, `application` and `domain` layers and its own database schema, and `ModularityTests` fails the build if a module reaches into another module's internals (it also generates the module documentation). Arrows mean "depends on":

```mermaid
flowchart LR
    profile --> shared
    projects --> shared
    contact --> shared
    auth --> shared
    publishing
```

Hosting: the public site is static prerendered HTML on **Cloudflare Workers static assets**, the API is a **Render** free web service, and the database is **Neon** free PostgreSQL.

When running with Docker Compose, **nginx is the single entry point** at `http://localhost:8080`:

| Path | Served by |
|---|---|
| `/` | Redirects to `/es/` (default language) |
| `/es/`, `/en/` | Angular app for each language |
| `/api/*` | Proxied to the Spring Boot backend |

## API

`Auth` is **Public**, or **Bearer** (`Authorization: Bearer <token>`, from `POST /api/auth/login`). Every `/api/admin/**` endpoint answers `401` problem JSON without a valid token.

| Method | Path | Auth |
|---|---|---|
| GET | `/api/health` | Public |
| GET | `/api/profile` | Public |
| GET | `/api/projects` | Public |
| GET | `/api/projects/{slug}` | Public |
| POST | `/api/contact` | Public |
| POST | `/api/auth/login` | Public |
| GET | `/api/admin/session` | Bearer |
| GET | `/api/admin/messages` | Bearer |
| PATCH | `/api/admin/messages/{id}/read` | Bearer |
| DELETE | `/api/admin/messages/{id}` | Bearer |
| GET, PUT | `/api/admin/profile` | Bearer |
| POST | `/api/admin/skills` | Bearer |
| PUT, DELETE | `/api/admin/skills/{id}` | Bearer |
| PUT | `/api/admin/skills/order` | Bearer |
| GET, POST | `/api/admin/projects` | Bearer |
| GET, PUT, DELETE | `/api/admin/projects/{id}` | Bearer |
| PUT | `/api/admin/projects/order` | Bearer |
| POST | `/api/admin/publish` | Bearer |
| GET | `/api/admin/publish/status` | Bearer |

### API docs

Swagger UI is for local development only. With the compose stack running, open `http://localhost:8080/swagger-ui.html`. With hot reload:

```bash
cd backend && SPRINGDOC_ENABLED=true ./mvnw spring-boot:run   # then http://localhost:8080/swagger-ui.html
```

Log in with `POST /api/auth/login` ("Try it out"), paste the token under **Authorize**, then call the `/api/admin/**` operations. The docs are **never enabled in production**: `SPRINGDOC_ENABLED` defaults to `false` and those paths answer 404.

### Endpoint details

| Endpoint | Description |
|---|---|
| `GET /api/health` | Liveness check → `{"status":"UP", ...}`; also used to wake the backend up |
| `GET /api/profile` | Public profile, skills, work experience and certifications; `404` problem detail if no profile exists |
| `GET /api/projects` | Published projects in display order (summary fields) |
| `GET /api/projects/{slug}` | One published project with its description; `404` problem detail if missing or unpublished |
| `POST /api/auth/login` | `{username, password}` → `200 {token, expiresAt}` (JWT, 2 h); `401` for any wrong credentials (same answer for unknown users); `429` after 5 attempts per client in 15 min |
| `GET /api/admin/session` | Requires `Authorization: Bearer <token>`; `{username, expiresAt}`. Every `/api/admin/**` endpoint answers `401` problem JSON without a valid token |
| `GET /api/admin/messages?before&size` | Admin inbox, newest first: `{items, total, unread}`; `before` is the id of the oldest message already shown (a cursor, so deletions do not shift pages); size 1–50 |
| `PATCH /api/admin/messages/{id}/read` · `DELETE /api/admin/messages/{id}` | Mark a message read/unread (`{"read": true}`) · delete it; `404` if it does not exist |
| `POST /api/admin/publish` · `GET /api/admin/publish/status` | "Publicar": rebuilds the public site through the Cloudflare deploy hook → `202 {configured, lastRequestedAt}`; `429` within a minute of the last one, `503` when no hook is configured, `502` when Cloudflare fails |
| `GET /api/admin/profile` · `PUT /api/admin/profile` | Read/replace the profile, same shape as the public `GET /api/profile`. `githubUrl`/`linkedinUrl` must be `https`; `avatarUrl` and `cvUrl.*` are `https` or a relative path (`^[A-Za-z0-9][A-Za-z0-9._/-]*$`, no `..`); blank optional fields become `null`; texts are trimmed; `about` ≤ 2500 characters; `400` if invalid |
| `POST /api/admin/skills` · `PUT /api/admin/skills/{id}` · `DELETE /api/admin/skills/{id}` | Add a skill (`201`, placed last) · edit it · delete it (`204`); `409` for a duplicate name (case-insensitive), `404` if unknown |
| `PUT /api/admin/skills/order` | Reorder skills with `{"ids": [every id]}`; `400` on a partial or stale list |
| `GET /api/admin/projects` · `GET /api/admin/projects/{id}` | List every project, hidden ones included · read one; `404` if unknown |
| `POST /api/admin/projects` · `PUT /api/admin/projects/{id}` · `DELETE /api/admin/projects/{id}` | Create a project (`201`, with `slug`, placed last; `409` for a duplicate slug) · edit it (the `slug` and `imageUrl` never change) · delete it (`204`). Hiding or deleting the last published project answers `409`. `featured`, `academic` (coursework, listed in its own section) and `published` are required; title ≤ 120, summary ≤ 300, description ≤ 4000, up to 20 technologies of ≤ 40 characters with no case-insensitive duplicates; repo/demo links must be `https`; `400` if invalid. Bodies under `/api/admin/` may be up to 64 KiB (16 KiB elsewhere) |
| `PUT /api/admin/projects/order` | Reorder projects with `{"ids": [every id]}`; `400` on a partial or stale list |
| `POST /api/contact` | Stores a contact message `{name, email, message, locale, website}` → `202`; `400` if invalid, `429` past 5 messages per client per hour or 50 stored per 24 h; `website` is a honeypot (filled → `202`, nothing stored) |

### Changing the CV or avatar

The admin panel (`/es/admin/perfil/`) edits text and links only; it does not upload files. To change the CV or avatar, replace the file in `frontend/public/` and keep the same path, or set the field to an `https://` link. Profile and skills edits reach the public site after pressing "Publicar". Work experience and certifications are read-only for the application; change them with a Flyway migration.

The projects editor (`/es/admin/proyectos/`) works the same way: text and links only. A project's image is not editable in the panel; to change it, put the file in `frontend/public/` and update `image_url` with a Flyway migration. New projects start hidden and last; edits reach the public site after pressing "Publicar".

Translatable texts are returned in both languages as `{"es": "...", "en": "..."}`; the front end picks the one for the page's language. Errors use the `application/problem+json` format (RFC 9457).

## Admin panel

A private panel at `/es/admin/` (Spanish only, rendered in the browser, never indexed) manages the content:

- **Inicio**: overview, plus the Publicar button that rebuilds the public site through the Cloudflare deploy hook.
- **Mensajes**: contact inbox (read/unread, delete).
- **Perfil**: bilingual profile text and links.
- **Skills**: add, edit, delete and reorder.
- **Proyectos**: list (visibility, order) and the edit page.

## Prerequisites

- Java 17 (Maven comes with the project: use the bundled `./mvnw` wrapper, currently Maven 3.10.0)
- Node.js `^22.22.3` or `^24.15.0`
- Docker, **running** — required by Docker Compose and by the backend tests (Testcontainers)

## Run everything

```bash
docker compose up --build
```

Open `http://localhost:8080`. No `.env` file is needed; defaults are used.

API docs (local only): `http://localhost:8080/swagger-ui.html`, see [API docs](#api-docs).

## Develop with hot reload

```bash
docker compose up db                 # PostgreSQL only
cd backend && ./mvnw spring-boot:run # API on http://localhost:8080 (needs JWT_SECRET, see below)
cd frontend && npm start             # Spanish build on http://localhost:4200, /api proxied to :8080
```

`npm start` serves **only the Spanish build** — Angular's dev server handles one locale at a time, so `/en/` (and the "English" link) shows Spanish there. To check both languages, run the full stack (`docker compose up --build`, or `APP_PORT=8081` if 8080 is busy) and open `/es/` and `/en/`.

Run outside Docker, the backend needs `JWT_SECRET` (and, to sign in at `/es/admin/`, `ADMIN_USERNAME`/`ADMIN_PASSWORD`) in its environment — for example the development values from `.env.example`.

If you changed `DB_PORT`, the backend does not read `.env`: point it at that port before starting it.

```bash
export DB_URL=jdbc:postgresql://localhost:5433/portfolio       # bash
$env:DB_URL = "jdbc:postgresql://localhost:5433/portfolio"     # PowerShell
```

## Configuration

Copy `.env.example` to `.env` to override any default.

| Variable | Default | Purpose |
|---|---|---|
| `DB_NAME` | `portfolio` | PostgreSQL database name |
| `DB_USERNAME` | `portfolio` | PostgreSQL user (also used by the backend) |
| `DB_PASSWORD` | `portfolio` | PostgreSQL password (also used by the backend) |
| `DB_PORT` | `5432` | Host port for PostgreSQL — change it if a local PostgreSQL already uses 5432 |
| `APP_PORT` | `8080` | Host port for the app (nginx) |

The backend reads `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` and `PORT` (default `8080`), plus `JWT_SECRET` (required: base64, at least 32 bytes — the app refuses to start without it), `ADMIN_USERNAME` and `ADMIN_PASSWORD` (the single admin, kept in line with these values at every startup; changing the password in Render and redeploying rotates it), `CORS_ALLOWED_ORIGINS` (exact site origins, comma-separated; default `http://localhost:4200`), `CONTACT_PER_CLIENT_PER_HOUR` (default `5`), `CONTACT_DAILY_CAP` (default `50`) and `SPRINGDOC_ENABLED` (default `false`; `true` serves the OpenAPI docs and Swagger UI — local development only, never in Render).

## Run tests

```bash
cd backend && ./mvnw test               # integration tests with Testcontainers + module boundary check
cd frontend && npx ng test --watch=false
cd frontend && npm run test:scripts     # build scripts (language picker, prerender guard)
```

## Production build (prerendered)

`npm run build` (in `frontend/`) generates the public site as static HTML, so visitors never wait for the API and the backend is not on the request path:

1. Checks that every UI text has a Spanish translation.
2. Builds both languages and **prerenders** `/es/`, `/en/` and every published project (`/es/projects/<slug>/`, `/en/projects/<slug>/`), reading the API at build time. The browser reuses that data (hydration + transfer cache) instead of fetching it again.
3. Writes the root page `/`, which sends visitors to `/es/` or `/en/` from their browser language (Spanish by default).
4. **Fails the build** if a language is missing, no project page was generated, or any page was captured in its loading/error state.

| Variable | Default | Purpose |
|---|---|---|
| `API_URL` | `http://localhost:8080` | API read while prerendering (the backend must be running) |
| `SITE_URL` | `http://localhost:8080` | Public origin for canonical, `hreflang` and Open Graph links |
| `PRERENDER` | `true` | `false` builds a client-only app |

The Docker image builds with `PRERENDER=false`: no API exists while `docker compose` builds images, and this keeps `docker compose up` working from a clean clone. Pages that were not prerendered (e.g. a new project before the next build) are served by the client-only shell (`index.csr.html`).

## Deployment (zero cost)

| Piece | Service (free tier, no card) | Notes |
|---|---|---|
| Public site | Cloudflare Workers static assets (`frontend/wrangler.jsonc`) | Static prerendered HTML only (no Worker script); build `npm run build`, deploy `npx wrangler deploy`, root `frontend`; build env `API_URL`, `SITE_URL`, `NODE_VERSION`; unknown paths get the nearest `404.html` (each language's client shell) with a real 404 |
| API | Render web service (Docker, `backend/`) | 512 MB / 0.1 CPU, sleeps after 15 min (~2 min to wake); health check `/api/health/liveness`; env `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `DB_MIGRATION_USERNAME`, `DB_MIGRATION_PASSWORD`, `CORS_ALLOWED_ORIGINS` (the site's exact origin), `JWT_SECRET`, `ADMIN_USERNAME`, `ADMIN_PASSWORD`, `CLOUDFLARE_DEPLOY_HOOK_URL` |
| Database | Neon PostgreSQL (AWS us-east-1) | Direct (non-pooler) host, `sslmode=require` |

Visitors only load static files: public links point at prerendered pages and the first load reuses build-time data, so nobody waits for the sleeping API. The Cloudflare build wakes it first: `scripts/wait-for-api.mjs` polls `/api/health` (which also checks the database) for up to 5 min before `ng build`, because Angular's route extraction has its own timeout and fails on a sleeping API even though the prerender fetches retry. The only browser calls go to the contact form: a `no-cors` ping to `/api/health/liveness` when the section comes near the viewport wakes the API before the visitor presses Send, and the CSP `connect-src` allows exactly the `API_URL` origin.

Admin: the panel lives at `/es/admin/` (Spanish only, rendered in the browser, never indexed). Generate `JWT_SECRET` in PowerShell with `$b = New-Object byte[] 48; [Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($b); [Convert]::ToBase64String($b)`. **Deploy order: set `JWT_SECRET`, `ADMIN_USERNAME` and `ADMIN_PASSWORD` in Render before deploying the backend code that needs them** (a missing or short `JWT_SECRET` stops the new deploy, and Render keeps serving the previous one), and set `CORS_ALLOWED_ORIGINS` before the site (built by Cloudflare) calls the API. Locally, `docker compose` provides development-only values (see `.env.example`).

Publishing: create the hook in the Cloudflare dashboard (Worker `victor-hidalgo` → Settings → Builds → Deploy Hooks → name it, branch `main`) and set its URL as `CLOUDFLARE_DEPLOY_HOOK_URL` in Render. The URL is a secret: anyone who has it can trigger builds, and the API never logs or returns it. Without it, "Publicar" answers 503 and the rest of the panel works.

Database roles: each module owns a schema (`profile`, `projects`, `contact`, `auth`, `publishing`). Flyway migrates as the owner (`DB_MIGRATION_USERNAME`/`DB_MIGRATION_PASSWORD`); the app connects as `portfolio_app`, which can read and write data but not create, alter or drop anything. Create that role **with SQL** as the owner — `CREATE ROLE portfolio_app WITH LOGIN PASSWORD '…'; GRANT CONNECT ON DATABASE neondb TO portfolio_app;` — never in the Neon console, whose roles join `neon_superuser`. The API also rate-limits each client (60 requests/minute, keyed on Cloudflare's `CF-Connecting-IP`), refuses POST bodies over 16 KiB, and allows CORS only from `CORS_ALLOWED_ORIGINS`.

Security: `_headers` sets a CSP whose script allow-list is the SHA-256 of each inline script found in the build (no `'unsafe-inline'` for scripts), plus HSTS, `nosniff`, `X-Frame-Options: DENY`, a referrer policy and a permissions policy. Secrets live only in the Render dashboard. Admin tokens stop working as soon as the admin password changes or the admin is removed; rotating `JWT_SECRET` revokes every token at once. Rate limits count IPv6 clients per /64. `CLOUDFLARE_DEPLOY_HOOK_URL` must be an `https://api.cloudflare.com/...` URL, otherwise publishing stays disabled. CI runs every test suite on each push; Dependabot proposes weekly updates.

### Known limitations (conscious decisions)

- **Client address.** Rate limits key on Cloudflare's `CF-Connecting-IP`; when that header is missing the socket address is used instead. Behind Cloudflare in production the header is always present, so the fallback only matters for local runs and direct calls to Render.
- **Zero published projects fails the build.** The prerender refuses to produce a site without project pages. The admin panel prevents this state (hiding or deleting the last published project answers `409`), so it only happens if the database is edited by hand.
- **Rate limits** (per client, in memory, so a restart resets them): 60 API requests per minute (`RATE_LIMIT_PER_MINUTE`); 5 contact messages per hour (`CONTACT_PER_CLIENT_PER_HOUR`) and at most 50 stored per rolling 24 hours across all clients (`CONTACT_DAILY_CAP`); 5 failed login attempts per 15 minutes (`LOGIN_ATTEMPTS`, `LOGIN_WINDOW`). Concurrent contact submits wait at most 5 s for the daily-cap lock, then get `503` and may retry.
- **Body limits.** Requests that send a body must declare its size; at most 16 KiB, and 64 KiB under `/api/admin/`.

## Translations

UI texts are written in English in the templates and marked with `i18n`. After adding or changing one:

```bash
cd frontend
npx ng extract-i18n --output-path src/locale
```

Then copy the new entries into `src/locale/messages.es.xlf` with a Spanish `<target>` and delete the generated `messages.xlf`.

`npm run build` refuses to build when a Spanish translation is missing: `scripts/check-translations.mjs` rejects units without a `<target>`, and Angular's `i18nMissingTranslation: "error"` rejects texts that have no unit at all.
