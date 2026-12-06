#!/bin/bash
# `bun run update`: upgrades Bun (stable), then lets you pick the dependency updates of the website (apps/wfhub-web) with `bun update -i`,
# and finally type checks and builds the site, so a bad upgrade shows up at once.
# The Rust crates (crates/, apps/wfhub-api) are not touched: `cargo update --manifest-path <crate>/Cargo.toml` does those.
set -euo pipefail
cd "$(dirname "$0")/../../apps/wfhub-web"

bun upgrade --stable
bun update -i
bun run typecheck
bun run build
