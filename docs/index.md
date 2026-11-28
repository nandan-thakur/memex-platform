---
layout: home
title: Memex
hero:
  name: Memex
  text: Knowledge for engineering teams
  tagline: "A documentation hub with rich-text editing, version history, full-text and semantic search, and AI answers with citations. One Nx monorepo: React micro-frontends, Spring Boot services and a FastAPI AI service."
  actions:
    - theme: brand
      text: Get started
      link: /getting-started
    - theme: alt
      text: Architecture
      link: /architecture
    - theme: alt
      text: GitHub
      link: https://github.com/nandan-thakur/memex-platform
features:
  - title: Micro-frontends
    details: A shell host composes the docs and admin remotes at runtime with Module Federation. One login, one router, shared singletons.
    link: /frontend
  - title: Backend services
    details: Document, search, version, user-management and analytics services on Spring Boot 4 and Java 25, joined by a transactional outbox.
    link: /services
  - title: AI service
    details: FastAPI and uv. Chunking, embeddings, hybrid retrieval and cited RAG answers, with a key-free dev provider for offline work.
    link: /ai-service
  - title: Admin panel
    details: User management with a last-admin guard and audit log, plus analytics dashboards drawn in plain SVG.
    link: /admin-panel
  - title: Run anywhere
    details: pnpm dev for the UI, Gradle for the services, or docker compose up for the whole stack.
    link: /docker
  - title: Decisions explained
    details: Why Nx, Module Federation, Gradle multi-module, uv, an outbox and cookie-based refresh tokens.
    link: /tech-decisions
---

## How it fits together

<div class="diagram"><svg viewBox="0 0 880 392" role="img" aria-label="High level architecture: shell, remotes, services and data stores" xmlns="http://www.w3.org/2000/svg"><defs><marker id="ah" viewBox="0 0 10 10" refX="9" refY="5" markerWidth="7" markerHeight="7" orient="auto-start-reverse"><path d="M0 0L10 5L0 10z" class="arrowhead"/></marker></defs><text class="cap" x="20" y="26">BROWSER</text><rect class="accent" x="20" y="38" width="840" height="50" rx="10"/><text class="t1" x="440.0" y="60.0" text-anchor="middle">Shell (host)</text><text class="t2" x="440.0" y="78.0" text-anchor="middle">React, Vite, Module Federation: login, router, theme</text><rect class="box" x="120" y="118" width="240" height="50" rx="10"/><text class="t1" x="240.0" y="140.0" text-anchor="middle">Docs remote</text><text class="t2" x="240.0" y="158.0" text-anchor="middle">catalogue, editor, history, search, AI</text><rect class="box" x="520" y="118" width="240" height="50" rx="10"/><text class="t1" x="640.0" y="140.0" text-anchor="middle">Admin remote</text><text class="t2" x="640.0" y="158.0" text-anchor="middle">users, audit log, dashboards</text><line class="line" x1="240" y1="88" x2="240" y2="118" marker-end="url(#ah)"/><line class="line" x1="640" y1="88" x2="640" y2="118" marker-end="url(#ah)"/><text class="cap" x="860" y="212" text-anchor="end">SERVICES (JWT VERIFIED BY EACH)</text><rect class="box" x="20" y="224" width="130" height="52" rx="10"/><text class="t1" x="85.0" y="247.0" text-anchor="middle">document</text><text class="t2" x="85.0" y="265.0" text-anchor="middle">:8081</text><rect class="box" x="162" y="224" width="130" height="52" rx="10"/><text class="t1" x="227.0" y="247.0" text-anchor="middle">search</text><text class="t2" x="227.0" y="265.0" text-anchor="middle">:8082</text><rect class="box" x="304" y="224" width="130" height="52" rx="10"/><text class="t1" x="369.0" y="247.0" text-anchor="middle">version</text><text class="t2" x="369.0" y="265.0" text-anchor="middle">:8083</text><rect class="box" x="446" y="224" width="130" height="52" rx="10"/><text class="t1" x="511.0" y="247.0" text-anchor="middle">user-mgmt</text><text class="t2" x="511.0" y="265.0" text-anchor="middle">:8085</text><rect class="box" x="588" y="224" width="130" height="52" rx="10"/><text class="t1" x="653.0" y="247.0" text-anchor="middle">dashboard</text><text class="t2" x="653.0" y="265.0" text-anchor="middle">:8084</text><rect class="box" x="730" y="224" width="130" height="52" rx="10"/><text class="t1" x="795.0" y="247.0" text-anchor="middle">memex-ai</text><text class="t2" x="795.0" y="265.0" text-anchor="middle">:8090</text><line class="line" x1="240" y1="168" x2="85" y2="224" marker-end="url(#ah)"/><line class="line" x1="240" y1="168" x2="227" y2="224" marker-end="url(#ah)"/><line class="line" x1="240" y1="168" x2="369" y2="224" marker-end="url(#ah)"/><line class="line" x1="640" y1="168" x2="511" y2="224" marker-end="url(#ah)"/><line class="line" x1="640" y1="168" x2="653" y2="224" marker-end="url(#ah)"/><line class="line dash" x1="240" y1="168" x2="795" y2="224" marker-end="url(#ah)"/><text class="cap" x="20" y="316">DATA</text><rect class="store" x="20" y="328" width="130" height="40" rx="10"/><text class="t1" x="85.0" y="353.0" text-anchor="middle">Postgres / H2</text><rect class="store" x="162" y="328" width="130" height="40" rx="10"/><text class="t1" x="227.0" y="353.0" text-anchor="middle">Lucene index</text><rect class="store" x="304" y="328" width="130" height="40" rx="10"/><text class="t1" x="369.0" y="353.0" text-anchor="middle">Postgres / H2</text><rect class="store" x="588" y="328" width="130" height="40" rx="10"/><text class="t1" x="653.0" y="353.0" text-anchor="middle">Postgres / H2</text><rect class="store" x="730" y="328" width="130" height="40" rx="10"/><text class="t1" x="795.0" y="353.0" text-anchor="middle">SQLite</text><line class="line" x1="85" y1="276" x2="85" y2="328" marker-end="url(#ah)"/><line class="line" x1="227" y1="276" x2="227" y2="328" marker-end="url(#ah)"/><line class="line" x1="369" y1="276" x2="369" y2="328" marker-end="url(#ah)"/><line class="line" x1="653" y1="276" x2="653" y2="328" marker-end="url(#ah)"/><line class="line" x1="795" y1="276" x2="795" y2="328" marker-end="url(#ah)"/></svg></div>

## Repository layout

| Folder | Kind | What it does | Stack |
| --- | --- | --- | --- |
| `apps/shell` | UI | Host app: login, router, theme, loads the remotes | React, Vite, Module Federation |
| `apps/docs` | UI | Catalogue, editor, version history, search, AI panel | React, TipTap |
| `apps/admin` | UI | Users, audit log, analytics dashboards | React, plain SVG charts |
| `libs/auth-client` | UI lib | Shared session and API client singleton | TypeScript |
| `services/document-service` | Service | Identity, documents, spaces, outbox | Spring Boot, Java 25 |
| `services/search-service` | Service | Full-text index and search | Spring Boot, Lucene |
| `services/version-service` | Service | Version history and diffs | Spring Boot |
| `services/user-management-service` | Service | Admin user and role operations | Spring Boot |
| `services/admin-dashboard-service` | Service | Analytics events and dashboards | Spring Boot, Flyway |
| `services/memex-ai` | Service | Embeddings, hybrid retrieval, cited answers | FastAPI, uv |
| `services/common` | Service lib | JWT verification and shared clients | Java |
