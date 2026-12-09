#!/bin/bash
set -euo pipefail
scripts="$(cd "$(dirname "$0")" && pwd)"
cd "$scripts/../../apps/wfhub-ios"

# The Rust core (crates/wfhub-core) and its Swift bindings are build output; every action starts from a fresh build of them.
core() { bash "$scripts/build-core.sh" ios >/dev/null; }

require_xcodegen() {
  if ! command -v xcodegen >/dev/null; then
    echo "error: xcodegen not found; run: brew install xcodegen" >&2
    exit 1
  fi
}

build_archive() {
local archive_path="$1"
shift
require_xcodegen
core

if [ "${1:-}" = "--no-bump" ]; then
  shift
else
  # The build number counts from 1 for each version (MARKETING_VERSION): the first archive of a new version is build 1,
  # and `BUILD_NUMBER_OF_VERSION` in project.yml remembers which version the number belongs to.
  version="$(sed -nE 's/.*MARKETING_VERSION: "([0-9.]+)".*/\1/p' project.yml | head -n 1)"
  counted="$(sed -nE 's/.*BUILD_NUMBER_OF_VERSION: "([0-9.]+)".*/\1/p' project.yml | head -n 1)"
  current="$(grep -E 'CURRENT_PROJECT_VERSION:' project.yml | grep -oE '[0-9]+' | head -1)"
  if [ "$version" = "$counted" ]; then
    next=$((current + 1))
  else
    next=1
    sed -i '' "s/BUILD_NUMBER_OF_VERSION: \"$counted\"/BUILD_NUMBER_OF_VERSION: \"$version\"/" project.yml
  fi
  sed -i '' "s/CURRENT_PROJECT_VERSION: \"$current\"/CURRENT_PROJECT_VERSION: \"$next\"/" project.yml
  echo "Version $version, build number $current -> $next"
fi

echo "Preparing Xcode project..."
xcodegen generate >/dev/null

mkdir -p "$(dirname "$archive_path")"

echo "Creating archive (this may take a few minutes)..."
log_file="$(mktemp "${TMPDIR:-/tmp}/wfhub-archive.XXXXXX")"
xcodebuild archive \
  -project WFHub.xcodeproj \
  -scheme WFHub \
  -destination 'generic/platform=iOS' \
  -archivePath "$archive_path" \
  -allowProvisioningUpdates \
  -quiet \
  "$@" >"$log_file" 2>&1 &
build_pid=$!
trap 'kill "$build_pid" 2>/dev/null || true; wait "$build_pid" 2>/dev/null || true; rm -f "$log_file"; exit 130' INT TERM
if [ -t 1 ]; then
  frames='|/-\'
  frame=0
  while kill -0 "$build_pid" 2>/dev/null; do
    printf '\r  %s Archiving...' "${frames:frame:1}"
    frame=$(((frame + 1) % 4))
    sleep 0.2
  done
  printf '\r\033[K'
fi
if wait "$build_pid"; then
  trap - INT TERM
  if [ -s "$log_file" ]; then cat "$log_file"; fi
  rm -f "$log_file"
else
  status=$?
  trap - INT TERM
  cat "$log_file" >&2
  rm -f "$log_file"
  echo "Archive failed." >&2
  return "$status"
fi

echo "Archive ready: $archive_path"
}

archive_path() {
  printf '%s/WFHub %s.xcarchive\n' "$HOME/Library/Developer/Xcode/Archives/$(date +%Y-%m-%d)" "$(date '+%Y-%m-%d, %H.%M.%S')"
}

simulator_app="build/derived/Build/Products/Debug-iphonesimulator/WFHub.app"

build_simulator() {
  local destination="$1"
  require_xcodegen
  core
  xcodegen generate >/dev/null
  xcodebuild build \
    -project WFHub.xcodeproj \
    -scheme WFHub \
    -configuration Debug \
    -destination "$destination" \
    -derivedDataPath build/derived \
    CODE_SIGNING_ALLOWED=NO \
    -quiet
  echo "Built $simulator_app"
}

install() {
  local booted simulator
  booted="$(xcrun simctl list devices booted)"
  simulator="$(printf '%s\n' "$booted" | awk -v requested="${1:-}" '
    /^-- / { ios = ($2 == "iOS") }
    ios && /\(Booted\)/ {
      device = $(NF - 1)
      gsub(/[()]/, "", device)
      if (requested == "" || toupper(requested) == toupper(device)) {
        selected = device
        count++
      }
    }
    END { if (count == 1) print selected }
  ')"
  if [ -z "$simulator" ]; then
    echo "Open one iOS simulator, or pass a booted simulator's UDID to ios:install." >&2
    printf '%s\n' "$booted" >&2
    return 1
  fi
  echo "Installing on simulator $simulator"
  build_simulator "id=$simulator"
  xcrun simctl install "$simulator" "$simulator_app"
  xcrun simctl launch "$simulator" com.wfhub.cagatayldzz
}

release() (
  local path upload_dir
  path="$(archive_path)"
  build_archive "$path" "$@"

  upload_dir="$(mktemp -d "${TMPDIR:-/tmp}/wfhub-testflight.XXXXXX")"
  trap 'rm -r "$upload_dir"' EXIT
  cat >"$upload_dir/ExportOptions.plist" <<'PLIST'
<?xml version="1.0" encoding="UTF-8"?>
<!DOCTYPE plist PUBLIC "-//Apple//DTD PLIST 1.0//EN" "http://www.apple.com/DTDs/PropertyList-1.0.dtd">
<plist version="1.0"><dict>
  <key>method</key><string>app-store-connect</string>
  <key>destination</key><string>upload</string>
  <key>signingStyle</key><string>automatic</string>
</dict></plist>
PLIST

  echo "Uploading to App Store Connect..."
  xcodebuild -exportArchive \
    -archivePath "$path" \
    -exportPath "$upload_dir/upload" \
    -exportOptionsPlist "$upload_dir/ExportOptions.plist" \
    -allowProvisioningUpdates
  echo "Uploaded to App Store Connect. The build appears in TestFlight after Apple finishes processing."
)

action="${1:-}"
case "$action" in
  install|release) shift; "$action" "$@" ;;
  *) echo "Usage: bash scripts/app/ios.sh {install [simulator-udid]|release [options]}" >&2; exit 2 ;;
esac
