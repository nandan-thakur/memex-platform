# Troubleshooting

**Shell shows "Loading docs..." forever or a retry box.** The remote is not running or its URL is wrong. In dev start `pnpm dev` (all three). In production check `VITE_MEMEX_*_REMOTE` at build time and that `remoteEntry.js` is reachable with CORS.

**`/admin` shows nothing or the wrong page.** Remote routes must be relative to the mount (`index`, `users`, `audit`). Absolute paths do not match under `/admin/*`.

**Admin dashboard is empty or shows no analytics.** Start document-service with `MEMEX_ANALYTICS_URL` and, if you want document events, `MEMEX_OUTBOX_CONSUMERS=search,ai,analytics` while admin-dashboard-service runs.

**Outbox keeps growing.** An `analytics` (or other) consumer is listed but not running, so events are never trimmed. Remove it from `MEMEX_OUTBOX_CONSUMERS`.

**Every error is a 403 in a Spring service.** Spring Security must permit the ERROR dispatch, or controller errors surface as 403. The services do this already; keep it when adding security config.

**Error messages missing in responses.** Boot 4 uses `spring.web.error.include-message=always`; the services set it so the UI can show reasons.

**Out of memory when running everything locally.** Three or more JVMs plus Chrome need roughly 2 GB. Start only the services you need, or add `-Xmx` limits.

**Gradle cannot find Java 25.** Install JDK 25 or let toolchains download it, and make sure `JAVA_HOME` points at it.

**First signup was not admin.** Only the very first account in an empty database is `ADMIN`. Remove the `./data` folder (local H2) or the Postgres volume to start fresh. An admin can promote others in the admin panel.

**Docker build fails.** The compose stack was written without being run on a Docker daemon (see [Testing](testing.md)). Please open an issue with the failing step.
