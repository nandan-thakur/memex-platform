# Backend services

Six Spring Boot 4 / Java 25 modules in one Gradle multi-module build (root `build.gradle`, `settings.gradle` maps them into `services/`), plus the Python [AI service](ai-service.md). Endpoint details are in the [API reference](api.md).

| Module | Port | Owns | Data |
| --- | --- | --- | --- |
| `common` | none | shared library: JWT verification (`AccessTokenVerifier`), `AnalyticsClient` | none |
| `document-service` | 8081 | identity, roles, spaces, documents, outbox, audit log | H2 / Postgres |
| `search-service` | 8082 | full-text index and queries | Lucene on disk |
| `version-service` | 8083 | diff-based version history | H2 / Postgres |
| `admin-dashboard-service` | 8084 | analytics events and dashboard data | H2 / Postgres schema `analytics` |
| `user-management-service` | 8085 | admin user API (proxy with rules enforced upstream) | none |

## common

Kept deliberately thin so services do not couple through it. `AccessTokenVerifier` validates the HS256 access JWT with the shared secret and yields user id and role. `AnalyticsClient` posts analytics events to admin-dashboard-service and never lets a failure break the caller.

## document-service

The system of record. Auth (signup, login, refresh rotation, logout), `/api/me`, spaces, documents (TipTap JSON plus extracted plain text, optimistic concurrency with `@Version`, a stale save gets 409), role-based access, the transactional outbox, and the admin back end under `/internal/users`, `/internal/audit`, `/internal/stats`.

Admin rules live here because this service owns identity: the last active ADMIN cannot be demoted or disabled, you cannot disable yourself, a role change or disable revokes the user's refresh tokens, and every admin action is written to an audit log. It also emits `LOGIN` and `SIGNUP` analytics events when `memex.analytics.url` is set.

## search-service

Polls document-service's outbox (consumer `search`, every `MEMEX_INDEXER_POLL_MS`, default 2 s), fetches changed documents through `/internal/documents/{id}/index-doc` and keeps a Lucene index. `GET /api/search?q=` returns ranked hits with snippets for the signed-in caller. `/internal/documents/index-all` supports a full re-index.

## version-service

Stores each document revision as a diff against the previous one and reconstructs any version on demand. `POST` records a version, `GET` lists them, `GET /{versionNo}` rebuilds one. It asks document-service whether the caller may access the document.

## user-management-service

Stateless proxy for the admin UI. It verifies the caller is an ADMIN, then calls document-service `/internal/users` with the internal token and `X-Actor-*` headers naming who acted. No database, no business rules of its own.

## admin-dashboard-service

Stores raw analytics events in schema `analytics` (Flyway migration `V1__analytics_events.sql`: `analytics_events`, `poll_cursor`). Ingests from the outbox (consumer `analytics`) and from `POST /internal/events`. `GET /api/admin/dashboard/overview?days=30` aggregates by `GROUP BY` and merges live identity and content counts from document-service `/internal/stats`.

## Running and testing one service

```bash
pnpm exec nx bootRun :document-service
./gradlew :document-service:test          # JDK 25
./gradlew build                           # everything
```

Properties are plain Spring `application.properties` with env overrides, listed in [Configuration](configuration.md).
