# Admin panel

Three parts: the **admin remote** (UI), **user-management-service** and **admin-dashboard-service**, on top of admin endpoints in document-service.

## Who can use it

Only users with role `ADMIN`. The shell hides the Admin link and blocks `/admin` for everyone else, and the services check the role again on every call.

## User management

The UI lists users and lets an admin change a role or disable and enable an account. Rules, enforced in document-service:

- The last active ADMIN cannot be demoted or disabled.
- You cannot disable yourself.
- Changing a role or disabling revokes that user's refresh tokens.
- Disabled users get HTTP 403 "account disabled" on login and refresh.
- Every change is written to an audit log with the actor, target, action and time.

user-management-service verifies the admin's JWT and forwards the call with the internal token and `X-Actor-*` headers. Rules live upstream so there is one place to get them right.

## Analytics

admin-dashboard-service stores events in Postgres schema `analytics` (H2 locally), created by Flyway. A row has a type, time, optional user and document, and a small payload.

| Event type | Source | Status |
| --- | --- | --- |
| `LOGIN`, `SIGNUP` | document-service via `POST /internal/events` | working |
| `DOC_UPSERT`, `DOC_DELETE` | document-service outbox, consumer `analytics` | working |
| `SEARCH` | search-service | dashboard supports it, emitter not implemented |
| `VERSION_RECORDED` | version-service | dashboard supports it, emitter not implemented |
| `AI_ASK` | memex-ai | dashboard supports it, emitter not implemented |

Until the three emitters exist, the Searches and AI cards show zero. Aggregation runs `GROUP BY` over raw events on each request; daily rollup tables are future work. User and document counts come live from document-service.

## Deviations from the original plan

- user-management-service has no database; the audit log lives in document-service.
- Flyway history sits in the default schema, data tables in `analytics`.
- No admin-created users or password reset yet.

The current backlog is in `PLAN.md` in the repo root.
