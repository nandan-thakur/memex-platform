# Testing and verification

```bash
pnpm exec nx run-many -t lint test typecheck build   # UI projects and everything Nx knows
./gradlew test                                       # all Java modules, JDK 25
pnpm exec nx test memex-ai                           # Python
```

| Area | Tooling | Covers |
| --- | --- | --- |
| UI | Vitest + Testing Library | shell auth pages, docs panels, admin pages and charts |
| Java | JUnit, Spring test | auth, document rules, last-admin and audit rules (`UserAdminServiceTest`), proxy (`UserManagementApiTest`), analytics ingest and dashboard (`DashboardTest`), `CommonTest` |
| Python | pytest | chunking, RAG, providers, API |
| Lint | ESLint with Nx boundary rules | import boundaries between apps and libs |

## End-to-end check that was run

Headless Chrome against the real stack: three Spring jars (document, user-management, admin-dashboard) on H2, plus production builds of shell and both remotes served on separate origins. It verified: first signup is ADMIN, second is EDITOR; the dashboard shows real numbers and a document event arrived through the outbox consumer; the user table lists both users; demoting the only admin is refused with a visible message; disabling a user works, appears in the audit log, and that user's next login returns 403; no page errors.

## Not verified

- `docker compose up --build` and the Docker image builds (no Docker daemon was available).
- search-service, version-service and memex-ai were not part of that browser e2e (they have their own unit tests).
- The manual GitHub Actions workflow has not been run.
