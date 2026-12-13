#!/bin/bash
# Run against a local Wrangler instance serving the current dist/site.
set -euo pipefail
cd "$(dirname "$0")/../.."

base_url="${1:-http://127.0.0.1:3000}"

check_cache_control() {
  local path="$1" expected="$2" headers actual
  headers="$(curl --fail --silent --show-error --dump-header - --output /dev/null "${base_url%/}$path")"
  actual="$(awk 'tolower($1) == "cache-control:" { sub(/\r$/, ""); sub(/^[^:]*: */, ""); print }' <<< "$headers")"
  if [[ "$actual" != "$expected" ]]; then
    echo "$path expected Cache-Control '$expected', got '$actual'" >&2
    return 1
  fi
}

check_cache_control / no-cache
check_cache_control /legal/privacy-policy no-cache
check_cache_control /legal/terms-of-service no-cache
check_cache_control /assets/icon.png 'public, max-age=300'
check_cache_control /status/ no-cache
check_cache_control /api/ no-cache
check_cache_control /data/events.json 'public, max-age=3600'

for bundle in dist/site/_app/*.js dist/site/_app/*.css; do
  check_cache_control "/${bundle#dist/site/}" 'public, max-age=31536000, immutable'
done

echo "Cache headers passed"
