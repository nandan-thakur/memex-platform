# Getting started (local development)

## Prerequisites

| Tool | Version | Notes |
| --- | --- | --- |
| Node | 24 | with corepack enabled for pnpm |
| pnpm | 12 | `corepack enable` |
| JDK | 25 | Gradle toolchains can fetch it |
| uv | current | only for the Python service |
| Docker | optional | only for the full stack, see [Docker](docker.md) |

The Gradle wrapper (9.9.3) downloads itself. You do not install Gradle.

## Install and run the UI

```bash
git clone https://github.com/nandan-thakur/memex-platform.git
cd memex-platform
pnpm install
pnpm dev          # shell :4200, docs :4201, admin :4202
```

Open <http://localhost:4200>. The shell loads the two remotes from `localhost:4201` and `localhost:4202`. Run one app alone with `pnpm exec nx serve @memex/docs`, but the shell is the only entry point with login and navigation.

## Run the backends (H2, no database needed)

Each in its own terminal:

```bash
pnpm exec nx bootRun :document-service     # :8081
pnpm exec nx bootRun :search-service       # :8082
pnpm exec nx bootRun :version-service      # :8083
pnpm exec nx bootRun :admin-dashboard-service   # :8084
pnpm exec nx bootRun :user-management-service   # :8085
pnpm exec nx serve memex-ai                # :8090, AI sidecar
```

You do not need all of them. Documents and login need only document-service. For the admin panel you also need user-management-service and admin-dashboard-service. To get LOGIN and SIGNUP events and the `analytics` outbox consumer on the dashboard, start document-service with:

```bash
MEMEX_ANALYTICS_URL=http://localhost:8084 MEMEX_OUTBOX_CONSUMERS=search,ai,analytics \
  pnpm exec nx bootRun :document-service
```

Only add `analytics` to the consumers when admin-dashboard-service runs.

## First use

1. Sign up. The first account is `ADMIN`.
2. Create a space and a document. Search finds it a couple of seconds later (the indexer polls the outbox).
3. As admin, open **Admin** in the top bar.

## Everyday commands

```bash
pnpm exec nx run-many -t lint test typecheck build   # everything
pnpm exec nx affected -t test                        # what your change touches
pnpm exec nx test :document-service                  # one Java service
pnpm exec nx test memex-ai                           # Python tests via uv
pnpm exec nx graph                                   # dependency graph
```

Nx caches results; an unchanged project replays from cache.
