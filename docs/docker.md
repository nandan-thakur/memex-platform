# Running with Docker

```bash
cp .env.example .env          # optional
docker compose up --build
```

Open <http://localhost>. The first account to sign up is `ADMIN`.

## What starts

| Container | Port (loopback only) | Notes |
| --- | --- | --- |
| ui (shell) | 80 | nginx serving the shell build |
| ui-docs | 4201 | nginx, docs remote |
| ui-admin | 4202 | nginx, admin remote |
| document-service | 8081 | Postgres |
| search-service | 8082 | Lucene index on a volume |
| version-service | 8083 | Postgres |
| admin-dashboard-service | 8084 | Postgres, schema `analytics` |
| user-management-service | 8085 | stateless |
| memex-ai | 8090 | SQLite on a volume |
| postgres | internal (pgvector image) | one instance, one database `memex`; admin-dashboard-service keeps its tables in schema `analytics` |
| opensearch | 9200 | optional, only with `--profile opensearch`; search-service does not use it yet |

Every published port binds to `127.0.0.1`. The stack is a local demo, so use dummy data.

## How the images are built

- UI: one `docker/frontend.Dockerfile`, parameterised by build arg `APP` (`shell`, `docs`, `admin`). It builds with Nx and serves the output with nginx using `docker/frontend.nginx.conf` (CORS for cross-origin remotes, no-cache for `remoteEntry.js`, SPA fallback).
- The remote and API URLs are baked in at build time through build args (`VITE_MEMEX_DOCS_REMOTE`, `VITE_MEMEX_ADMIN_REMOTE`, `VITE_MEMEX_API_URL`, `..._SEARCH_URL`, `..._VERSION_URL`, `..._AI_URL`, `..._USERS_URL`, `..._ADMIN_URL`). If you serve the remotes elsewhere, rebuild the shell with those set.
- Java services: a Dockerfile per service, built from the repo root so Gradle sees the whole multi-module build.
- memex-ai builds from `services/memex-ai`.

## Configuration

See [Configuration and security](configuration.md). The defaults need no `.env`. Add Gemini or Groq keys to `.env` to use a real LLM.

## Honest status

The compose file and the image builds were written and reviewed but **could not be run** in the environment where the code was developed (no Docker daemon). The same services were run as plain jars against H2 in an end-to-end browser test. If `docker compose up --build` fails for you, see [Troubleshooting](troubleshooting.md) and please open an issue.
