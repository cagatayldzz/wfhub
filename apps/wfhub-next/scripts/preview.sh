#!/bin/bash
# Runs the built site and API locally in workerd on http://localhost:3000 (the same Worker, assets, cron handler and D1 as production,
# with a local database in .wrangler/state). Needs `bun run build` first. To work on the code use `bun run dev` instead (hot reload).
#   - Pages are served with `no-store`, not the year-long cache of production: after a rebuild the browser would otherwise keep the old
#     HTML, which asks for chunk files (`/_next/static/chunks/<hash>.js`) that no longer exist. PREVIEW_PRODUCTION_HEADERS=1 keeps the real headers.
#   - Secrets: put them in apps/wfhub-next/.dev.vars (gitignored); without one a local-only rate-limit secret is used.
#   - The cron does not run by itself locally: curl "localhost:3000/cdn-cgi/handler/scheduled?cron=*+*+*+*+*" runs it once.
set -euo pipefail
cd "$(dirname "$0")/.."

[ -d dist/site ] && [ -f dist-api/server/wrangler.json ] || { echo "error: run 'bun run build' first" >&2; exit 1; }
if [ -f .dev.vars ]; then cp .dev.vars dist-api/server/.dev.vars; else echo "FEEDBACK_RATE_LIMIT_SECRET=local-only-secret" > dist-api/server/.dev.vars; fi

# What is served is a copy of dist/site, so dist/site (what is deployed) keeps its production headers.
rm -rf dist/preview
cp -R dist/site dist/preview
if [ "${PREVIEW_PRODUCTION_HEADERS:-}" != "1" ]; then printf '/*\n  Cache-Control: no-store\n' > dist/preview/_headers; fi

bunx wrangler d1 migrations apply DB --local --persist-to .wrangler/state --config dist-api/server/wrangler.json
exec bunx wrangler dev --local --persist-to .wrangler/state --config dist-api/server/wrangler.json --assets dist/preview --port "${PORT:-3000}" --test-scheduled
