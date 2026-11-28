#!/usr/bin/env bash
# Build the docs site and publish it to the gh-pages branch. No GitHub Actions.
# Usage: docs/deploy.sh [remote-or-url]   (default: origin)
set -euo pipefail
REMOTE="${1:-origin}"
cd "$(dirname "$0")"
[ -d node_modules ] || npm install --no-audit --no-fund
npx vitepress build
DIST="$(pwd)/.vitepress/dist"
TMP="$(mktemp -d)"
cp -R "$DIST/." "$TMP/"
touch "$TMP/.nojekyll"
cd "$TMP"
git init -q -b gh-pages
git add -A
git -c user.name="${GIT_AUTHOR_NAME:-$(git -C "$OLDPWD" config user.name)}" \
    -c user.email="${GIT_AUTHOR_EMAIL:-$(git -C "$OLDPWD" config user.email)}" \
    commit -q -m "Deploy docs"
URL="$REMOTE"
if git -C "$OLDPWD" remote get-url "$REMOTE" >/dev/null 2>&1; then URL="$(git -C "$OLDPWD" remote get-url "$REMOTE")"; fi
git push -f "$URL" gh-pages
echo "Published. Site: https://nandan-thakur.github.io/memex-platform/"
