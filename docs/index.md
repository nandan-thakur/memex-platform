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
