#!/bin/bash
# What Cloudflare's Workers Builds runs (root directory `/`; build command `bun run cf:build`, deploy command `bun run cf:deploy`, and
# `bun run cf:preview` for branches other than main). A fresh checkout has no node_modules, so the build installs them first.
#   build    install, build the site and the Worker, run the tests (a failing test stops the deploy)
#   deploy   apply the pending remote D1 migrations (a failed migration stops the deploy), then deploy the Worker with dist/site as its assets
#   preview  upload a version of the Worker without making it live
set -euo pipefail
cd "$(dirname "$0")/.."

config=dist-api/server/wrangler.json
case "${1:-}" in
  build)
    bun install --frozen-lockfile || bun install
    bash scripts/build.sh
    bun test
    ;;
  deploy)
    bunx wrangler d1 migrations apply DB --remote --config "$config"
    bunx wrangler deploy --config "$config" --assets dist/site
    ;;
  preview)
    bunx wrangler versions upload --config "$config" --assets dist/site
    ;;
  *)
    echo "usage: ci.sh build|deploy|preview" >&2
    exit 2
    ;;
esac
