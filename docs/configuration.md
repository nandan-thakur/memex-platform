# Configuration and security notes

Every setting is a Spring property or env var with a default for local development. Compose passes overrides from `.env` (copy `.env.example`; `.env` is git-ignored).

## Shared across services

| Variable | Default (dev only) | Purpose |
| --- | --- | --- |
| `MEMEX_JWT_SECRET` | `dev-only-secret-change-me-0123456789abcdef0123456789abcdef` | HS256 key for access tokens, same on every service |
| `MEMEX_INTERNAL_TOKEN` | `dev-internal-token-change-me` | service-to-service header secret |
| `MEMEX_DOCUMENT_SERVICE_URL` | `http://localhost:8081` | where services find document-service |
| `MEMEX_CORS_ALLOWED_ORIGINS` | `http://localhost:4200` (`http://localhost` in compose) | browser origins allowed |
| `SPRING_DATASOURCE_URL` | H2 file under `./data` | set to Postgres in Docker |

## Service specific

| Variable | Service | Default |
| --- | --- | --- |
| `MEMEX_OUTBOX_CONSUMERS` | document-service | `search,ai` (compose: `search,ai,analytics`) |
| `MEMEX_ANALYTICS_URL` | document-service | empty (analytics events off) |
| `MEMEX_INDEXER_POLL_MS`, `MEMEX_INDEX_DIR` | search-service | `2000`, `./data/lucene` |
| `MEMEX_POLLER_ENABLED` | admin-dashboard-service | `true` |
| `MEMEX_EMBEDDING_PROVIDER`, `MEMEX_CHAT_PROVIDER` | memex-ai | `dev` |
| `MEMEX_GEMINI_API_KEY`, `MEMEX_GROQ_API_KEY`, `MEMEX_OPENAI_API_KEY` | memex-ai | empty |
| `MEMEX_DB_PATH` | memex-ai | local SQLite file |
| `VITE_MEMEX_DOCS_REMOTE`, `VITE_MEMEX_ADMIN_REMOTE` | shell (build time) | `http://localhost:4201/remoteEntry.js`, `:4202` |

## Dev defaults in this public repo

These values are published on purpose so the demo runs with no setup. They are **not secrets and must be replaced** for any real deployment:

- the default JWT secret and internal token above,
- Postgres user and password `memex` in `docker-compose.yml` and the service properties,
- `OPENSEARCH_ADMIN_PASSWORD` default `Memex-ChangeMe-1` (optional profile, security plugin disabled in the demo),
- H2 console is enabled in document-service for local development.

Compose binds every port to `127.0.0.1`. Do not expose the stack to a network with these defaults. No real API keys are in the repository; AI keys are read from your own `.env`.

## Reporting a problem

Open a GitHub issue, or if it concerns security, use a private security advisory on the repository.
