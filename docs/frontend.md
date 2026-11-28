# Micro-frontends

Three React 19 apps built with Vite 8 and wired together with Module Federation (`@module-federation/vite` 1.25.1). Code lives in `apps/` and `libs/`.

## apps/shell (host, :4200)

The root application. It owns everything that must exist once: navigation bar, header, footer, theme (light/dark), the login and signup pages, the auth gate, and the routing that mounts remotes. It contains **no product features**.

- `src/app/App.tsx` routes: `/login`, `/signup`, `/admin/*` (ADMIN only), everything else goes to the docs remote.
- `RemoteBoundary.tsx` lazy-loads a remote and shows a loading state or an error with a retry if the remote is down, so one broken remote does not take down the shell.
- Remote locations come from `VITE_MEMEX_DOCS_REMOTE` and `VITE_MEMEX_ADMIN_REMOTE` at build time (defaults to `localhost:4201` and `:4202`).

## apps/docs (remote, :4201)

The original single-page app, refactored into a remote. It exposes `./App`. The shell mounts it at `/*`, so URLs are unchanged.

| Route | Page |
| --- | --- |
| `/` | catalogue of spaces and documents |
| `/docs/:id` | TipTap editor with save, optimistic-concurrency conflict handling, history panel, AI panel |
| `/search` | full-text and semantic/hybrid search |

It has no login page and no chrome of its own. It calls document-service, search-service, version-service and memex-ai through small typed clients (`documents.ts`, `search.ts`, `versions.ts`, `ai.ts`).

## apps/admin (remote, :4202)

New remote, exposes `./App`, mounted at `/admin/*` behind an ADMIN check. Routes inside it are **relative** to that mount (`index`, `users`, `audit`); absolute paths do not work under a splat mount.

- Dashboard: stat cards plus SVG charts (signups, documents, active users and searches per day, users by role, events by type, top authors). Charts are hand-written SVG, so the remote carries no chart library.
- Users: filter, change role, disable or enable. The server's refusal reasons (last admin, self-disable) are shown to the user.
- Audit log: who changed what and when.

See [Admin panel](admin-panel.md).

## libs/auth-client

Shared session client: signup, login, refresh, logout, the in-memory access token, `apiFetch`/`apiFetchTo`/`apiSend` helpers that attach the token, `restoreSession` (silently restores the session from the refresh cookie on page load), and the `AuthProvider` / `useAuth` React context. It is a **Module Federation singleton** together with `react`, `react-dom` and `react-router-dom`, so the browser loads exactly one copy and one login serves every module. A 403 from a disabled account surfaces as an "account disabled" message.

## Boundaries

ESLint enforces Nx module-boundary tags: apps may depend on libs, remotes may not depend on each other or on the shell, libs may not depend on apps. Cross-remote sharing goes through a lib.

## Building and serving

```bash
pnpm dev                                   # all three dev servers
pnpm exec nx build @memex/shell            # production build to apps/shell/dist
pnpm exec nx run-many -t lint test typecheck build -p @memex/shell @memex/docs @memex/admin @memex/auth-client
```

Production: each app is a static folder. A remote must be served with permissive CORS and an uncached `remoteEntry.js` (see `docker/frontend.nginx.conf`).
