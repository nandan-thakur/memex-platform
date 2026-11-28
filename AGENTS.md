# AGENTS.md

Guidance for coding agents (and humans) working in this repository. Full documentation: `docs/index.md`, published at https://nandan-thakur.github.io/memex-platform/.

## What this is

Memex is a knowledge and documentation hub for engineering teams: rich-text documents, version history, full-text and semantic search, and AI Q&A with citations. One Nx monorepo holds a React micro-frontend UI, Java Spring Boot services and a Python AI service.

## Structure

```
apps/shell                  MFE host: nav, header, footer, theme, login, auth gate, routing (no features)
apps/docs                   MFE remote: catalogue, editor, search, AI, history
apps/admin                  MFE remote: dashboard charts, user management, audit log
libs/auth-client            shared session client; Module Federation singleton
services/common             shared Java lib (JWT verification, AnalyticsClient)
services/document-service   :8081 identity, documents, outbox, admin back end
services/search-service     :8082 Lucene full-text search
services/version-service    :8083 diff-based version history
services/admin-dashboard-service  :8084 analytics (Postgres schema "analytics", Flyway)
services/user-management-service  :8085 stateless admin proxy
services/memex-ai           :8090 FastAPI, embeddings, RAG, summaries (uv)
docker/                     UI Dockerfile + nginx config
docs/                       documentation site (VitePress, published from the gh-pages branch)
PLAN.md                     pending work only
```

## Setup, build, test, run

Requirements: Node 24, pnpm 12, JDK 25, uv. The Gradle wrapper downloads itself.

```bash
pnpm install
pnpm dev                                             # shell :4200, docs :4201, admin :4202
pnpm exec nx bootRun :document-service               # any Java service
pnpm exec nx serve memex-ai                          # AI service
pnpm exec nx run-many -t lint test typecheck build   # UI check, run before finishing
./gradlew test                                       # all Java tests (JDK 25)
pnpm exec nx test memex-ai                           # Python tests
cp .env.example .env && docker compose up --build    # full stack, UI on http://localhost
```

Prefer `nx affected -t test` while iterating.

## Conventions

- **Boundaries:** apps may use libs; remotes never import each other or the shell; shared UI logic goes into a lib. ESLint enforces the Nx tags, so keep `pnpm exec nx lint` green.
- **Module Federation:** `react`, `react-dom`, `react-router-dom` and `@memex/auth-client` are shared singletons. Remote routes are relative to their mount point (`/` for docs, `/admin` for admin).
- **Auth:** HS256 access JWT verified by each service with `AccessTokenVerifier`; refresh token is an httpOnly cookie; service-to-service calls use the `X-Internal-Token` header on `/internal/*` endpoints. Roles: ADMIN, EDITOR, VIEWER.
- **Identity rules live in document-service** (last-admin guard, disabled users, audit log). Do not duplicate them in other services.
- **Events:** document changes go through the transactional outbox; each consumer has its own cursor. Adding a consumer means adding it to `MEMEX_OUTBOX_CONSUMERS` and running it.
- **Java:** Spring Boot 4, Jackson 3 (`tools.jackson`), Flyway for new schemas, Groovy Gradle DSL. Add tests next to the code.
- **TypeScript:** strict mode, Vitest + Testing Library, no chart or UI libraries unless needed.
- **Python:** managed with uv; keep the key-free `dev` AI provider working so tests need no network.
- **Config:** every setting is an env var with a dev default. Never commit real keys or a `.env`; dev defaults (`dev-only-secret-change-me-...`, DB password `memex`) are for local use only.
- **Docs site:** markdown in `docs/`, VitePress config in `docs/.vitepress`. Preview with `cd docs && npm install && npm run dev`. Publish with `docs/deploy.sh` (builds and force-pushes the `gh-pages` branch; never use GitHub Actions for this).
- **Docs:** update `README.md`, the affected page in `docs/`, and `PLAN.md` (pending work only) when behaviour changes.
- **Commits:** small, imperative subject lines. CI (`.github/workflows/ci.yml`) is manual only (`workflow_dispatch`); do not make it run automatically.

## Known gaps

See `PLAN.md`. Notably: SEARCH, VERSION_RECORDED and AI_ASK analytics events are not emitted yet, and the Docker images and compose stack were never built or run in the original development environment.
