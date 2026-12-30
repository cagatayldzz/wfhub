#!/bin/bash
# Tells CI which jobs to run: prints the changed files, then writes api|web|android|ios=true|false to $GITHUB_OUTPUT
# (to the terminal without it).
#   bash scripts/ci/changes.sh <base commit>
set -euo pipefail
cd "$(dirname "$0")/../.."

base="${1:-}"
# A change to CI itself runs everything, and so does a missing base (new branch, force push).
all='\.github/workflows|scripts/ci'
if git cat-file -e "$base^{commit}" 2>/dev/null; then
  files="$(git diff --no-renames --name-only "$base" HEAD)"
else
  files="scripts/ci/"
fi
echo "$files"

changed() { grep -qE "^($1|$all)/" <<<"$files" && echo true || echo false; }

{
  echo "api=$(changed 'apps/wfhub-api|scripts/api')"
  echo "web=$(changed 'apps/wfhub-web')"
  echo "android=$(changed 'apps/wfhub-android|crates')"
  echo "ios=$(changed 'apps/wfhub-ios|crates')"
} >>"${GITHUB_OUTPUT:-/dev/stdout}"
