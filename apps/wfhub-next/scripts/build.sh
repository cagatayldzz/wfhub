#!/bin/bash
# Builds everything the site and the API need into apps/wfhub-next/dist/site and dist-api:
#   1. the static site (`output: "export"`) -> dist/client
#   2. the API (app/api, needs a server) -> dist-api
#   3. dist/site = the static site + the API's data files (apps/wfhub-next/data, served at /data): the one assets folder Cloudflare serves.
set -euo pipefail
cd "$(dirname "$0")/.."

rm -rf dist dist-api
bunx vite build
WFHUB_TARGET=api bunx vite build

rm -rf dist/site
mkdir -p dist/site/data
cp -R dist/client/. dist/site/
cp -R data/. dist/site/data/
find dist/site -name .DS_Store -delete
echo "dist/site: $(find dist/site -type f | wc -l | tr -d ' ') files"
