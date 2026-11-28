# Pending work

- Verify `docker compose up --build` end to end on a machine with Docker (not run: no Docker daemon in the build environment). The three Java and three UI images were not built either; only the Gradle bootJars and Vite builds were.
- Run the manual CI workflow once from the Actions tab and fix anything it finds
- Analytics emitters: search-service (SEARCH), version-service (VERSION_RECORDED) and memex-ai (AI_ASK) should post to `admin-dashboard-service /internal/events` (use `AnalyticsClient` from `services/common` in the Java ones). The dashboard already charts these types; today only LOGIN, SIGNUP and document events arrive.
- Dashboard: daily rollup tables if the raw `analytics_events` table grows large (it is grouped on read today)
- Admin: invite/create user and password reset by admin; pagination on users and audit
- Consolidate the duplicated JWT filter/verifier code in document-service, search-service and version-service onto `services/common`
- Shell: per-environment remote URLs at runtime (a `/config.json`) instead of build-time env, so remotes can deploy independently without rebuilding the shell
- Test coverage push (Testcontainers for Postgres paths, Playwright e2e for the shell + remotes)
- Search: OpenSearch indexing pipeline (transactional outbox) as the production swap for the embedded Lucene index
- Optional: Nx remote cache, and `nx affected` in CI once the workflow is trusted
- Stretch: auto-documentation agent watching API/code changes
- Once happy with this repo, archive `memex-ui`, `memex-api`, `memex-ai`
