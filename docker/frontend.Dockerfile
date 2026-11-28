# One image recipe for all three UI apps (shell host, docs + admin remotes).
# Build context is the monorepo root:
#   docker build -f docker/frontend.Dockerfile --build-arg APP=shell -t memex-shell .
FROM node:24-alpine AS build
ARG APP
WORKDIR /app
RUN corepack enable
COPY package.json pnpm-lock.yaml pnpm-workspace.yaml nx.json tsconfig.base.json tsconfig.json vitest.config.mts eslint.config.mjs ./
COPY apps ./apps
COPY libs ./libs
RUN pnpm install --frozen-lockfile
# Vite inlines these at build time; compose passes browser-reachable URLs.
ARG VITE_MEMEX_API_URL=http://localhost:8081
ARG VITE_MEMEX_VERSION_URL=http://localhost:8083
ARG VITE_MEMEX_SEARCH_URL=http://localhost:8082
ARG VITE_MEMEX_AI_URL=http://localhost:8090
ARG VITE_MEMEX_USERS_URL=http://localhost:8085
ARG VITE_MEMEX_ADMIN_URL=http://localhost:8084
ARG VITE_MEMEX_DOCS_REMOTE=http://localhost:4201/remoteEntry.js
ARG VITE_MEMEX_ADMIN_REMOTE=http://localhost:4202/remoteEntry.js
ENV VITE_MEMEX_API_URL=$VITE_MEMEX_API_URL \
    VITE_MEMEX_VERSION_URL=$VITE_MEMEX_VERSION_URL \
    VITE_MEMEX_SEARCH_URL=$VITE_MEMEX_SEARCH_URL \
    VITE_MEMEX_AI_URL=$VITE_MEMEX_AI_URL \
    VITE_MEMEX_USERS_URL=$VITE_MEMEX_USERS_URL \
    VITE_MEMEX_ADMIN_URL=$VITE_MEMEX_ADMIN_URL \
    VITE_MEMEX_DOCS_REMOTE=$VITE_MEMEX_DOCS_REMOTE \
    VITE_MEMEX_ADMIN_REMOTE=$VITE_MEMEX_ADMIN_REMOTE
RUN pnpm exec nx build $APP

FROM nginx:alpine
ARG APP
COPY --from=build /app/apps/${APP}/dist /usr/share/nginx/html
COPY docker/frontend.nginx.conf /etc/nginx/conf.d/default.conf
EXPOSE 80
