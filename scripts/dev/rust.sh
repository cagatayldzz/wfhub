#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")/../.."

api=apps/wfhub-api
action="${1:-}"
if [ "$#" -gt 0 ]; then
  shift
fi

case "$action" in
  format)
    cargo fmt --manifest-path "$api/Cargo.toml"
    cargo fmt --manifest-path crates/Cargo.toml "$@"
    ;;
  api-test)
    cargo test --release --manifest-path "$api/Cargo.toml" "$@"
    ;;
  core-test)
    cargo test --manifest-path crates/Cargo.toml "$@"
    ;;
  test)
    cargo test --release --manifest-path "$api/Cargo.toml"
    cargo test --manifest-path crates/Cargo.toml "$@"
    ;;
  export-catalogue)
    cargo run --release --manifest-path "$api/Cargo.toml" --bin export-catalogue -- \
      "$api/.sources/catalogue" "$api/data/catalogue" "$api/catalogue-report.md" "$@"
    ;;
  export-market-map)
    cargo run --release --manifest-path "$api/Cargo.toml" --bin export-market-map -- \
      "$api/.sources/catalogue" "$api/.sources/market/items.json" "$api/data/catalogue" "$api/market-overrides.json" \
      crates/wfhub-core/data/market-codex.json "$api/market-map-report.md" "$@"
    ;;
  export-recipes)
    cargo run --release --manifest-path "$api/Cargo.toml" --bin export-recipes -- \
      "$api/.sources/catalogue" "$api/.sources/recipes" "$api/data/catalogue" "$api/data/recipes" "$@"
    ;;
  export-worldstate)
    cargo run --release --manifest-path "$api/Cargo.toml" --bin export-worldstate -- \
      "$api/.sources/worldstate" "$api/.sources/catalogue" "$api/data/worldstate" "$@"
    ;;
  *)
    echo "Usage: bash scripts/dev/rust.sh {format|api-test|core-test|test|export-catalogue|export-market-map|export-recipes|export-worldstate}" >&2
    exit 2
    ;;
esac
