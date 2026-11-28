# Tech stack and decisions

| Area | Choice | Why |
| --- | --- | --- |
| Monorepo | Nx | one dependency graph across TypeScript, Java and Python; affected-only runs; computation caching |
| UI | React 19, Vite 8, TypeScript | fast dev server and builds; Vitest shares Vite config |
| Micro-frontends | Module Federation via `@module-federation/vite` 1.25.1 | runtime composition with shared singletons; works with Vite |
| Editor | TipTap | structured JSON documents, extensible |
| Backend | Java 25 LTS, Spring Boot 4 | current LTS stack |
| Java build | Gradle multi-module, Groovy DSL | fast incremental builds, shared config, official Nx plugin |
| Python | FastAPI, LangGraph-ready, `uv` | LLM tooling is Python-native; `uv` gives lockfile and Python version management |
| Search | Lucene in-process | no extra infrastructure; OpenSearch profile kept for later |
| Databases | H2 locally, Postgres (pgvector image) in Docker | JPA keeps the switch a config change |
| Analytics schema | Flyway migrations | new services use real migrations instead of `ddl-auto` |
| Packaging | Docker, one compose file | one command for the demo stack |

## Decisions with reasons

**Shell, host and remotes.** The shell owns chrome, theme, login and routing and has no features, so features can ship and fail independently. A broken remote shows a retry message, not a blank page.

**Singletons.** `react`, `react-dom`, `react-router-dom` and `@memex/auth-client` are shared, so there is one router, one React and one session.

**Module Federation spike first.** The Vite plugin was proven in dev and production builds (host plus two remotes, shared auth token) before the restructure. No fallback was needed.

**Several small services.** They mirror real boundaries (documents, search, versions, analytics, user admin) and force honest APIs. The cost is operational complexity; `common` is kept thin to avoid coupling through shared code.

**Transactional outbox.** Document changes and their events commit atomically; each consumer has its own cursor, so adding search, AI or analytics does not change the writer.

**Internal token between services.** Simple shared-secret service auth for this stage. Next steps would be mTLS or signed service tokens and a gateway.

**Refresh token as httpOnly SameSite cookie, access token in memory.** XSS cannot read the long-lived credential; SameSite covers CSRF. Refresh rotation kills a stolen token on first reuse.

**Admin rules in document-service.** It owns identity, so the last-admin guard and audit log sit next to the data and cannot be bypassed by another service.

**Raw-event analytics with GROUP BY.** Enough at this scale; rollup tables are listed as future work.

**Gradle root at repo root.** The Nx Gradle plugin expects it; `settings.gradle` maps modules into `services/`.

**Python without an Nx plugin.** One Python project, no Python-to-Python dependencies; `uv` run-commands are enough.

**Manual-only CI.** The GitHub Actions workflow is `workflow_dispatch` only, to avoid spending Actions minutes. Run it from the Actions tab.

**Imported history.** The monorepo was built from three earlier repos with their history kept.
