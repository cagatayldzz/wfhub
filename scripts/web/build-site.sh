#!/bin/bash
# Assembles the site Cloudflare serves into dist/site (not committed): the website (apps/wfhub-web, built with Vite, fully static) and what
# belongs to the API (apps/wfhub-api): its data (/data), its documentation (/swagger, which the Worker answers /api/ with) and its status
# (/status) and feedback (/feedback) pages, with the cache rules of its own (`_headers`). Cloudflare takes one assets folder, hence this copy.
set -euo pipefail
cd "$(dirname "$0")/../.."

bun install --cwd apps/wfhub-web --frozen-lockfile || bun install --cwd apps/wfhub-web
bun run --cwd apps/wfhub-web build

rm -rf dist/site
mkdir -p dist/site/data dist/site/swagger dist/site/status dist/site/feedback
cp -R apps/wfhub-web/dist/. dist/site/
cp -R apps/wfhub-api/data/. dist/site/data/
cp -R apps/wfhub-api/swagger/. dist/site/swagger/
cp -R apps/wfhub-api/status/. dist/site/status/
cp -R apps/wfhub-api/feedback/. dist/site/feedback/
printf '\n' >> dist/site/_headers
cat apps/wfhub-api/_headers >> dist/site/_headers
find dist/site -name .DS_Store -delete
echo "dist/site: $(find dist/site -type f | wc -l | tr -d ' ') files"
