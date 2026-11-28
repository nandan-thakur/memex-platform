# API reference

All browser-facing endpoints take `Authorization: Bearer <access token>`. Endpoints under `/internal` are service-to-service and need the header `X-Internal-Token`. They are not meant to be exposed publicly. This list is derived from the controllers; the source is authoritative.

## document-service :8081

| Method and path | Purpose |
| --- | --- |
| `POST /auth/signup` | create account (first user becomes ADMIN) |
| `POST /auth/login` | returns access token, sets refresh cookie; 403 if disabled |
| `POST /auth/refresh` | rotates the refresh cookie, new access token; 403 if disabled |
| `POST /auth/logout` | revokes the refresh token |
| `GET /api/me` | current user |
| `GET, POST /api/spaces` | list and create spaces |
| `GET, POST /api/documents` | list and create documents |
| `GET, PUT, DELETE /api/documents/{id}` | read, update (409 on stale version), delete |
| `GET /api/admin/ping` | ADMIN-only check |
| `GET /health` | liveness |
| `GET /internal/outbox?afterId=` | outbox events, oldest first |
| `POST /internal/outbox/ack` | acknowledge `{consumer, through}` |
| `GET /internal/documents/{id}/index-doc` | document content for indexing |
| `GET /internal/documents/index-all` | everything, for a full re-index |
| `GET /internal/documents/{id}/access` | may this user and role access the document |
| `GET /internal/users`, `GET /internal/users/{id}` | user list and detail |
| `PATCH /internal/users/{id}/role` | change role (last-admin guard) |
| `PATCH /internal/users/{id}/disabled` | disable or enable (last-admin and self guards) |
| `GET /internal/audit?limit=` | audit log |
| `GET /internal/stats` | identity and content counts |

## search-service :8082

`GET /api/search?q=...` ranked full-text hits. `GET /health`.

## version-service :8083

`POST /api/documents/{documentId}/versions` record a version. `GET` the same path lists them. `GET .../versions/{versionNo}` reconstructs one. `GET /health`.

## user-management-service :8085

ADMIN-only proxy for the admin UI: `GET /api/admin/users`, `PATCH /api/admin/users/{id}/role`, `PATCH /api/admin/users/{id}/disabled`, `GET /api/admin/audit`, `GET /health`.

## admin-dashboard-service :8084

`GET /api/admin/dashboard/overview?days=30` aggregated analytics (ADMIN). `POST /internal/events` ingest an event.

## memex-ai :8090

| Method and path | Purpose |
| --- | --- |
| `GET /health` | liveness |
| `GET /api/search/semantic` | vector search |
| `GET /api/search/hybrid` | blended keyword and vector search |
| `POST /api/ai/ask` | RAG question answering with citations (streams) |
| `POST /api/ai/documents/{document_id}/summary` | summarise a document |
| `POST /api/ai/versions/summary` | summarise a change between versions |
