#!/bin/bash
# Builds, applies the D1 migrations and deploys the Worker with the static site as its assets.
set -euo pipefail
cd "$(dirname "$0")/.."

bash scripts/build.sh
bun test
bunx wrangler d1 migrations apply DB --remote --config dist-api/server/wrangler.json
bunx wrangler deploy --config dist-api/server/wrangler.json --assets dist/site
