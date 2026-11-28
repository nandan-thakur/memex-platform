# memex-ui

Frontend for **Memex**, a knowledge and documentation hub for engineering teams. Named after Vannevar Bush's 1945 essay "As We May Think".

## Stack

- React 19.3 + TypeScript 6, Vite 8 bundler
- Nx monorepo (pnpm workspaces underneath)
- React Router for pages, Vitest + React Testing Library for tests

## Layout

- `apps/web` - the main Memex web app
- `libs/` - shared libraries as the app grows (added per phase, not upfront)

Pages arrive phase by phase: auth (login/signup) -> document editor -> catalogue -> version history -> search -> AI Q&A.

## Run

```bash
pnpm install
npx nx serve web      # dev server
npx nx build web      # production build
npx nx test web       # unit tests
npx nx lint web       # lint
```

## Decision notes

- **Nx over plain pnpm workspaces:** task caching, dependency graph and per-project targets matter once the repo has multiple apps/libs; this also mirrors a real front-end monorepo setup.
- **Vite over webpack:** faster dev server and simpler config; the team standard for new React apps.
- **CI/CD:** intentionally no GitHub Actions yet. Added in Phase 7 after the app has something worth building in CI.
- **Theme:** CSS custom properties with a `data-theme` attribute, system preference on first load, persisted choice. Both auth pages and the app shell ship in light and dark.
- **Session restore:** on load the app calls `/auth/refresh` (httpOnly cookie) to mint a fresh in-memory access token, so a page reload does not log the user out but no token is ever persisted in JS-readable storage.
