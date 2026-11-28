# memex-platform

Monorepo for **Memex**, a knowledge and documentation hub for engineering teams. One [Nx](https://nx.dev) workspace holds the React UI, three Spring Boot services and the Python AI service. It was built from the former `memex-ui`, `memex-api` and `memex-ai` repos with their git history kept.

## Layout

```
apps/shell                  MFE host: chrome, theme, login, auth gate, routing   :4200
apps/docs                   MFE remote: catalogue, editor, search, AI            :4201
apps/admin                  MFE remote: user management + analytics              :4202
libs/auth-client            shared session client (Module Federation singleton)
services/common             shared Java module (auth, JWT, internal-token filter)
services/document-service   Spring Boot: auth, documents, outbox      :8081
services/search-service     Spring Boot: Lucene index, search         :8082
services/version-service    Spring Boot: version history + diffs      :8083
services/memex-ai           FastAPI: embeddings, RAG, summaries       :8090
docs/legacy                 READMEs and plans from the three old repos
docker-compose.yml          full demo stack (postgres + 4 services + ui)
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

Per-service detail: `docs/legacy/memex-api-README.md` and `services/memex-ai/README.md` (the AI service README still describes the standalone setup; paths are now relative to `services/memex-ai`).

## Decision notes

- **Nx monorepo:** affected-only builds, computation caching and one dependency graph across Java, Python and TypeScript.
- **Gradle root at repo root:** the official Nx Gradle plugin expects it. Spring modules stay under `services/` through `projectDir` mapping.
- **Python without a plugin:** `uv` already handles the environment and lockfile; Nx only needs to call it and cache the results.
- **Docker contexts:** Java and UI images build from the repo root (`-f` path to the Dockerfile); the AI image builds from `services/memex-ai`.
- **CI:** manual-only (`workflow_dispatch`) to avoid spending Actions minutes. Run it from the Actions tab.
- **History:** imported with `git filter-repo`; the original three repos are unchanged. Dev databases that were committed in the old repos are untracked here (still present in old history).
