#!/bin/bash
set -euo pipefail
scripts="$(cd "$(dirname "$0")" && pwd)"
cd "$scripts/../../apps/wfhub-ios"

# The Rust core (crates/wfhub-core) and its Swift bindings are build output; every action starts from a fresh build of them.
core() { bash "$scripts/app/build-core.sh" ios >/dev/null; }

archive() {
core
if ! command -v xcodegen >/dev/null; then
  echo "error: xcodegen not found; run: brew install xcodegen" >&2
  exit 1
fi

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

# Archives in this folder show up in the Organizer by themselves.
folder="$HOME/Library/Developer/Xcode/Archives/$(date +%Y-%m-%d)"
mkdir -p "$folder"
archive="$folder/WFHub $(date '+%Y-%m-%d, %H.%M').xcarchive"

echo "Creating archive (this may take a few minutes)..."
log_file="$(mktemp "${TMPDIR:-/tmp}/wfhub-archive.XXXXXX")"
xcodebuild archive \
  -project WFHub.xcodeproj \
  -scheme WFHub \
  -destination 'generic/platform=iOS' \
  -archivePath "$archive" \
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

echo "Archive ready: $archive"
# Opening an archive starts Xcode and shows it in the Organizer.
open "$archive"
}

simulator() {
core
if command -v xcodegen >/dev/null; then
  xcodegen generate >/dev/null
fi

# Which simulator to use.
pick() { grep -oE '[0-9A-F]{8}-([0-9A-F]{4}-){3}[0-9A-F]{12}' | head -1; }
if [ -n "${WFHUB_SIMULATOR:-}" ]; then
  udid="$(xcrun simctl list devices available | grep -F "$WFHUB_SIMULATOR" | pick || true)"
  [ -n "$udid" ] || udid="$WFHUB_SIMULATOR"
else
  udid="$(xcrun simctl list devices available | grep -E '^ *iPhone 15 \(' | pick || true)"
fi
if [ -z "$udid" ]; then
  echo "error: iPhone 15 simulator not found; create one in Xcode or set WFHUB_SIMULATOR" >&2
  exit 1
fi
echo "Simulator: $(xcrun simctl list devices | grep "$udid" | sed 's/^ *//')"

xcodebuild \
  -project WFHub.xcodeproj \
  -scheme WFHub \
  -sdk iphonesimulator \
  -destination "id=$udid" \
  -derivedDataPath build/derived \
  CODE_SIGNING_ALLOWED=NO \
  -quiet \
  build

xcrun simctl boot "$udid" 2>/dev/null || true
xcrun simctl bootstatus "$udid" -b >/dev/null
xcrun simctl install "$udid" build/derived/Build/Products/Debug-iphonesimulator/WFHub.app
xcrun simctl terminate "$udid" com.wfhub.cagatayldzz 2>/dev/null || true
xcrun simctl launch "$udid" com.wfhub.cagatayldzz "$@"

# The window of the simulator: Simulator in older Xcode versions, DeviceHub in newer ones.
developer="$(xcode-select -p)"
for window in "$developer/Applications/Simulator.app" "$developer/../Applications/DeviceHub.app"; do
  if [ -d "$window" ]; then
    open "$window" --args -CurrentDeviceUDID "$udid"
    break
  fi
done
}

action="${1:-}"
case "$action" in
  archive|simulator) shift; "$action" "$@" ;;
  project) shift; core; xcodegen generate "$@" ;;
  *) echo "Usage: bash scripts/app/ios.sh {archive|project|simulator} [options]" >&2; exit 2 ;;
esac
