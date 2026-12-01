#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")/.."

action="${1:-}"
case "$action" in
  build)
    shift
    bash scripts/check-worker.sh
    bash scripts/build-site.sh "$@"
    exit
    ;;
  deploy|preview)
    bash scripts/check-worker.sh
    bash scripts/build-site.sh
    ;;
  local)
    bash scripts/build-site.sh
    ;;
  *)
    echo "Usage: bash scripts/cloudflare.sh {build|deploy|preview|local}" >&2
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
