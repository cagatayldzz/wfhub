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
    bunx wrangler d1 migrations apply DB --remote
    bunx wrangler deploy "$@"
    ;;
  preview)
    bunx wrangler versions upload "$@"
    ;;
  local)
    bunx wrangler d1 migrations apply DB --local
    bunx wrangler dev --local --port 3000 "$@"
    ;;
esac
