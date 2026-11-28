# memex-platform

Monorepo for **Memex**, a knowledge and documentation hub for engineering teams. One [Nx](https://nx.dev) workspace holds the React UI, three Spring Boot services and the Python AI service.

**Documentation:** https://nandan-thakur.github.io/memex-platform/ (source in [`docs/`](docs/index.md): architecture, running it, every module, API, Docker, decisions). Coding agents: see [AGENTS.md](AGENTS.md). The docs site is VitePress (`docs/`): `cd docs && npm install && npm run dev`; publish with `docs/deploy.sh` (builds and pushes the `gh-pages` branch, no GitHub Actions).

## Screenshots

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="docs/public/screenshots/home-dark.png">
  <img alt="Document catalogue" src="docs/public/screenshots/home-light.png">
</picture>

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="docs/public/screenshots/history-dark.png">
  <img alt="Version history" src="docs/public/screenshots/history-light.png">
</picture>

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="docs/public/screenshots/search-hybrid-dark.png">
  <img alt="Hybrid search" src="docs/public/screenshots/search-hybrid-light.png">
</picture>

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="docs/public/screenshots/ai-ask-dark.png">
  <img alt="Ask across your documents" src="docs/public/screenshots/ai-ask-light.png">
</picture>

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="docs/public/screenshots/admin-dashboard-dark.png">
  <img alt="Admin dashboard" src="docs/public/screenshots/admin-dashboard-light.png">
</picture>

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="docs/public/screenshots/admin-users-dark.png">
  <img alt="Admin users" src="docs/public/screenshots/admin-users-light.png">
</picture>

More in the [docs site](https://nandan-thakur.github.io/memex-platform/screenshots).

## Layout

```
apps/shell                  MFE host: chrome, theme, login, auth gate, routing   :4200
apps/docs                   MFE remote: catalogue, editor, search, AI            :4201
apps/admin                  MFE remote: user management + analytics              :4202
libs/auth-client            shared session client (Module Federation singleton)
services/common             shared Java lib: AccessTokenVerifier (JWT verify), AnalyticsClient
services/document-service   Spring Boot: auth, documents, outbox      :8081
services/search-service     Spring Boot: Lucene index, search         :8082
services/version-service    Spring Boot: version history + diffs      :8083
services/user-management-service  Spring Boot: admin user API (stateless)  :8085
services/admin-dashboard-service  Spring Boot: analytics + dashboard data   :8084
services/memex-ai           FastAPI: embeddings, RAG, summaries       :8090
docs/                       project documentation (published with GitHub Pages)
docker-compose.yml          full demo stack (postgres + 6 services + AI + 3 UI containers)
```

## How Nx sees each stack

| Stack | Integration | Notes |
| --- | --- | --- |
| UI | `@nx/vite`, `@nx/vitest`, `@nx/eslint` plugins | projects `@memex/shell`, `@memex/docs`, `@memex/admin` (host + remotes via `@module-federation/vite`), lib `@memex/auth-client` |
| Spring Boot | official `@nx/gradle` + Gradle plugin `dev.nx.gradle.project-graph` | Gradle root is the repo root; `settings.gradle` maps modules into `services/`. Projects are named `:document-service`, `:common`, ... and Nx reads the real `common` dependency edges from Gradle. |
| Python | plain `project.json` with `uv` run-commands | `install`, `test`, `build`, `serve`, `docker-build`. No Python plugin: one Python project, no Python-to-Python deps. |

## Prerequisites

Node 24 + pnpm 12 (corepack), JDK 25, [uv](https://docs.astral.sh/uv/), Docker (only for the compose stack). The Gradle wrapper (9.9.3) downloads itself.

## Everyday commands

```bash
pnpm install
pnpm exec nx run-many -t test            # all tests, all stacks
pnpm exec nx run-many -t lint test build # what CI runs
pnpm exec nx affected -t test            # only what your change touches
pnpm exec nx graph                       # dependency graph in the browser

pnpm dev                                 # shell + docs + admin dev servers (open :4200)
pnpm exec nx test :document-service      # one Java service
pnpm exec nx test memex-ai               # Python tests via uv
pnpm exec nx serve memex-ai              # AI service with reload on :8090
pnpm exec nx bootRun :document-service   # run a service locally
```

Second runs hit the Nx cache (unchanged projects replay in about 2 seconds).

## Full stack with Docker

```bash
cp .env.example .env          # optional: Gemini/Groq keys, secrets
docker compose up --build     # shell on http://localhost, remotes on :4201/:4202
```

- The first account to sign up becomes ADMIN.
- AI providers default to the key-free `dev` provider. See `.env.example` for Gemini/Groq.
- All ports bind to loopback only. Use dummy data.

Per-service detail: the [docs](docs/index.md) and `services/memex-ai/README.md`.

## Decision notes

- **Nx monorepo:** affected-only builds, computation caching and one dependency graph across Java, Python and TypeScript.
- **Gradle root at repo root:** the official Nx Gradle plugin expects it. Spring modules stay under `services/` through `projectDir` mapping.
- **Python without a plugin:** `uv` already handles the environment and lockfile; Nx only needs to call it and cache the results.
- **Docker contexts:** Java and UI images build from the repo root (`-f` path to the Dockerfile); the AI image builds from `services/memex-ai`.
- **CI:** manual-only (`workflow_dispatch`) to avoid spending Actions minutes. Run it from the Actions tab.

## Admin panel (micro-frontend + two services)

- `/admin` in the shell loads the **admin remote** (ADMIN role only): dashboard charts, user management (change role, disable/enable), audit log.
- **user-management-service** (:8085) is stateless. It verifies the admin's JWT, then calls document-service `/internal/users` with the internal token and an `X-Actor-*` header. document-service owns identity, so the rules live there: last active ADMIN cannot be demoted or disabled, you cannot disable yourself, disabled users cannot sign in or refresh, every change goes to an audit log.
- **admin-dashboard-service** (:8084) stores raw events in its own Postgres schema `analytics` (Flyway; H2 locally). Sources: document-service outbox (consumer `analytics`: document upserts and deletes), `POST /internal/events` (LOGIN and SIGNUP from document-service), plus live identity/content stats from document-service `/internal/stats`.
- Compose sets `MEMEX_OUTBOX_CONSUMERS=search,ai,analytics`. Run document-service without the dashboard and keep the default (`search,ai`), or the outbox will wait for an `analytics` ack that never comes.
- Module Federation: shell is the host, remotes are loaded from `VITE_MEMEX_DOCS_REMOTE` / `VITE_MEMEX_ADMIN_REMOTE` (build-time). `react`, `react-dom`, `react-router-dom` and `@memex/auth-client` are shared singletons, so one login serves every module. Remote routes are relative to their mount point (`/` for docs, `/admin` for admin).
