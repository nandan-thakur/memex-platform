# Pending work

- Verify `docker compose up --build` end to end on a machine with Docker (not run during migration: no Docker daemon available)
- Run the manual CI workflow once from the Actions tab and fix anything it finds
- Test coverage push (JUnit + Testcontainers for the Java services, UI component tests)
- Enforce module boundaries with tags (`@nx/enforce-module-boundaries` for TS; tags exist on `memex-ai`)
- Search: OpenSearch indexing pipeline (transactional outbox) as the production swap for the embedded Lucene index
- Optional: Nx remote cache, and `nx affected` in CI once the workflow is trusted
- Stretch: auto-documentation agent watching API/code changes
- Once happy with this repo, archive `memex-ui`, `memex-api`, `memex-ai`
