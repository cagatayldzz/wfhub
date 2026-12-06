#!/usr/bin/env bash
# CI: works out the app version of a build and writes `version=...` to $GITHUB_OUTPUT.
# Usage: ci-version.sh ios|android     (env: INPUT_VERSION, GH_TOKEN, GITHUB_REF_TYPE, GITHUB_REF_NAME)
# The version is the one typed in the Run workflow box, or the tag (v2.3), or else the newest vX.Y release of the repository
# (drafts included; two numbers only, the v0.64.0-style tags are something else), or else the one in the project files.
set -euo pipefail
cd "$(dirname "$0")/../.."

version="${INPUT_VERSION:-}"
if [ "${GITHUB_REF_TYPE:-}" = tag ]; then version="${GITHUB_REF_NAME#v}"; fi
if [ -z "$version" ]; then
  version=$(gh release list --limit 100 --json tagName --jq '.[].tagName' | grep -E '^v[0-9]+\.[0-9]+$' | sed 's/^v//' | sort -V | tail -1 || true)
fi
if [ -z "$version" ]; then
  case "${1:?ios or android}" in
    ios) version=$(grep -m1 'MARKETING_VERSION' apps/wfhub-ios/project.yml | grep -oE '[0-9]+\.[0-9]+(\.[0-9]+)?' | head -1) ;;
    android) version=$(grep -m1 'WFHUB_VERSION_NAME' apps/wfhub-android/app/build.gradle.kts | grep -oE '"[0-9]+\.[0-9]+(\.[0-9]+)?"' | tr -d '"') ;;
  esac
fi
if ! [[ "$version" =~ ^[0-9]+\.[0-9]+(\.[0-9]+)?$ ]]; then echo "Bad version: '$version' (use 2.3)"; exit 1; fi
echo "version=$version" >> "$GITHUB_OUTPUT"
echo "Building version $version (build ${GITHUB_RUN_NUMBER:-?})"
