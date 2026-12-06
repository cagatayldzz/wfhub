#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")/../.."

action="${1:-}"
case "$action" in
  build)
    shift
    bash scripts/api/check-worker.sh
    bash scripts/web/build-site.sh "$@"
    exit
    ;;
  deploy|preview)
    bash scripts/api/check-worker.sh
    bash scripts/web/build-site.sh
    ;;
  local)
    bash scripts/web/build-site.sh
    ;;
  *)
    echo "Usage: bash scripts/web/cloudflare.sh {build|deploy|preview|local}" >&2
    exit 2
    ;;
esac
shift

case "$action" in
  deploy)
    npx wrangler d1 migrations apply DB --remote
    npx wrangler deploy "$@"
    ;;
  preview)
    npx wrangler versions upload "$@"
    ;;
  local)
    npx wrangler d1 migrations apply DB --local
    npx wrangler dev --local --port 3000 "$@"
    ;;
esac
