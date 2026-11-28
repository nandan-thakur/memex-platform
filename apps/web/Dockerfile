# Build context is the monorepo root:
#   docker build -f apps/web/Dockerfile -t memex-ui .
FROM node:24-alpine AS build
WORKDIR /app
RUN corepack enable
COPY package.json pnpm-lock.yaml pnpm-workspace.yaml nx.json tsconfig.base.json tsconfig.json vitest.config.mts eslint.config.mjs ./
COPY apps ./apps
RUN pnpm install --frozen-lockfile
# Vite inlines these at build time; compose passes the host-reachable URLs.
ARG VITE_MEMEX_API_URL=http://localhost:8081
ARG VITE_MEMEX_VERSION_URL=http://localhost:8083
ARG VITE_MEMEX_SEARCH_URL=http://localhost:8082
ARG VITE_MEMEX_AI_URL=http://localhost:8090
ENV VITE_MEMEX_API_URL=$VITE_MEMEX_API_URL \
    VITE_MEMEX_VERSION_URL=$VITE_MEMEX_VERSION_URL \
    VITE_MEMEX_SEARCH_URL=$VITE_MEMEX_SEARCH_URL \
    VITE_MEMEX_AI_URL=$VITE_MEMEX_AI_URL
RUN pnpm exec nx build web

FROM nginx:alpine
COPY --from=build /app/apps/web/dist /usr/share/nginx/html
COPY apps/web/nginx.conf /etc/nginx/conf.d/default.conf
EXPOSE 80
