# Memex Platform documentation

Memex is a knowledge and documentation hub for engineering teams: write documents in a rich-text editor, keep a version history, search them (full text and semantic), and ask questions answered from your own docs with citations. This repository is the monorepo that holds all of it.

Source: <https://github.com/nandan-thakur/memex-platform>

## Start here

| If you want to... | Read |
| --- | --- |
| Understand how the pieces fit | [Architecture](architecture.md) |
| Run it on your machine | [Getting started](getting-started.md) |
| Run the whole stack in Docker | [Running with Docker](docker.md) |
| Understand the UI apps | [Micro-frontends](frontend.md) |
| Understand each backend service | [Backend services](services.md) |
| Look up endpoints | [API reference](api.md) |
| Understand the AI service | [AI service](ai-service.md) |
| Understand the admin panel | [Admin panel](admin-panel.md) |
| Know why it is built this way | [Tech stack and decisions](tech-decisions.md) |
| Run tests, know what is verified | [Testing](testing.md) |
| Configure it (env vars, dev defaults) | [Configuration and security](configuration.md) |
| Fix something that broke | [Troubleshooting](troubleshooting.md) |
| Find what is not built yet | [PLAN.md](https://github.com/nandan-thakur/memex-platform/blob/main/PLAN.md) |

## The system in one picture

```
Browser
  |
  v
apps/shell  (:4200 dev, :80 docker)  host: nav, theme, login, auth gate
  |-- loads at runtime --> apps/docs   (:4201)  catalogue, editor, search, AI, history
  |-- loads at runtime --> apps/admin  (:4202)  dashboard, users, audit log
  |   (react, react-router, @memex/auth-client shared as singletons)
  v  REST + JWT
document-service :8081 --- Postgres (H2 in local dev)
  |  outbox events                \
  |-- search-service :8082 (Lucene)\--- admin-dashboard-service :8084 (analytics schema)
  |-- memex-ai :8090 (FastAPI, RAG)     ^ user-management-service :8085 (admin proxy)
version-service :8083 (diffs)
```

Repository layout:

```
apps/        shell, docs, admin          (React + Vite + Module Federation)
libs/        auth-client                 (shared session client)
services/    common, document-service, search-service, version-service,
             user-management-service, admin-dashboard-service   (Spring Boot, Java 25)
             memex-ai                    (Python, FastAPI, uv)
docker/      UI Dockerfile and nginx config
docs/        this documentation
```
