# Architecture

## Shape

One Nx workspace, three stacks (TypeScript, Java, Python), one repository. Services talk over HTTP. The browser only ever talks to services with a user JWT. Services talk to each other with an **internal token**, a shared secret sent as a header, and never with a user's credentials.

## Request flow

1. The user opens the **shell**. It renders the chrome and, if there is no session, the login or signup page.
2. After login, the shell mounts a **remote** for the current path: `/` and the docs paths load `apps/docs`, `/admin/*` loads `apps/admin`. Remotes are separate builds fetched at runtime through Module Federation (`remoteEntry.js`).
3. Remotes call the services with the access token held by the shared `@memex/auth-client`. Because that library is a singleton, one login serves every remote.
4. **document-service** is the system of record for identity and documents. It owns users, roles, refresh tokens, spaces, documents and the audit log.

## Events: the transactional outbox

When a document is created, updated or deleted, document-service writes an `outbox_events` row in the same database transaction as the change. Consumers poll `GET /internal/outbox?afterId=N` (oldest first, 100 at a time) and acknowledge with `POST /internal/outbox/ack` (`{consumer, through}`). Each consumer keeps its own cursor, so adding a consumer never disturbs the others.

| Consumer | Service | Reaction |
| --- | --- | --- |
| `search` | search-service | (re)index or remove the document in Lucene |
| `ai` | memex-ai | chunk and embed the document |
| `analytics` | admin-dashboard-service | store a `DOC_*` analytics event |

The consumers are listed in `MEMEX_OUTBOX_CONSUMERS` on document-service (compose default `search,ai,analytics`; code default `search,ai`). Events are only trimmed once every listed consumer has acknowledged them, so listing a consumer that does not run makes the outbox grow.

## Analytics events

Besides the outbox, services can push events to admin-dashboard-service `POST /internal/events` (shared `AnalyticsClient` in `services/common`). Today document-service pushes `LOGIN` and `SIGNUP`. See [Admin panel](admin-panel.md) for the event model and the gaps.

## Auth model

- Access token: JWT (HS256), 15 minutes, kept in memory by the client.
- Refresh token: random, stored hashed (SHA-256) server-side, sent as an `httpOnly`, `SameSite=Strict` cookie scoped to `/auth`. Every refresh rotates it and revokes the old one.
- Roles: `ADMIN`, `EDITOR`, `VIEWER`. The first account to sign up is `ADMIN`.
- Every service verifies the JWT itself with the shared secret (`AccessTokenVerifier` in `services/common`). There is no gateway.
- Disabled accounts cannot log in or refresh (HTTP 403 "account disabled").

## Data stores

| Service | Local dev | Docker |
| --- | --- | --- |
| document-service | H2 file | Postgres |
| version-service | H2 file | Postgres |
| admin-dashboard-service | H2 file | Postgres, schema `analytics` (Flyway) |
| search-service | Lucene index on disk | Lucene on a volume (an optional OpenSearch compose profile exists for future work) |
| memex-ai | SQLite | SQLite on a volume |
| user-management-service | none (stateless) | none |

## Why no API gateway

Each service validates tokens itself and CORS is configured per service. A gateway would be the next step for production (single origin, TLS, rate limits). It is listed as future work, not hidden.
