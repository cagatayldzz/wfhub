#!/bin/bash
set -euo pipefail
scripts="$(cd "$(dirname "$0")" && pwd)"
cd "$scripts/../../apps/wfhub-ios"
source "$scripts/steps.sh"

# The Rust core (crates/wfhub-core) and its Swift bindings are build output; every action starts from a fresh build of them.
core() { bash "$scripts/build-core.sh" ios >/dev/null; }

require_xcodegen() {
  if ! command -v xcodegen >/dev/null; then
    echo "error: xcodegen not found; run: brew install xcodegen" >&2
    exit 1
  fi
}

project_backup=""
upload_dir=""
cleanup_release() {
  if [ -n "$project_backup" ]; then cp "$project_backup" project.yml; rm -f "$project_backup"; fi
  if [ -n "$upload_dir" ]; then rm -r "$upload_dir"; fi
}

build_archive() {
local archive_path="$1"
shift
require_xcodegen
ok "Tools"
step "Shared core tests" bash "$scripts/../dev/rust.sh" core-test
step "Rust core and Swift bindings" bash "$scripts/build-core.sh" ios

if [ "${1:-}" = "--no-bump" ]; then
  shift
else
  # The build number counts from 1 for each version (MARKETING_VERSION): the first archive of a new version is build 1,
  # and `BUILD_NUMBER_OF_VERSION` in project.yml remembers which version the number belongs to.
  # The bump stays only if the whole release passes: a failure or Ctrl+C puts project.yml back (see release).
  project_backup="$(mktemp "${TMPDIR:-/tmp}/wfhub-project.XXXXXX")"
  cp project.yml "$project_backup"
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
  ok "Version $version, build number $current → $next"
fi

step "Xcode project" xcodegen generate
mkdir -p "$(dirname "$archive_path")"

step "Archive" xcodebuild archive \
  -project WFHub.xcodeproj \
  -scheme WFHub \
  -destination 'generic/platform=iOS' \
  -archivePath "$archive_path" \
  -allowProvisioningUpdates \
  -quiet \
  "$@"
note "$archive_path"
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
  local booted simulator developer_dir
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
  if [ -z "$simulator" ] && ! printf '%s\n' "$booted" | grep -q '(Booted)'; then
    # Nothing is running: boot the requested simulator, or else the first available iPhone.
    simulator="${1:-}"
    if [ -z "$simulator" ]; then
      simulator="$(xcrun simctl list devices available | awk '/^-- / { ios = ($2 == "iOS") } ios && /iPhone/ { d = $(NF - 1); gsub(/[()]/, "", d); print d; exit }')"
    fi
    if [ -n "$simulator" ]; then
      echo "No simulator is running; booting $simulator"
      xcrun simctl boot "$simulator"
      xcrun simctl bootstatus "$simulator" -b >/dev/null
    fi
  fi
  if [ -z "$simulator" ]; then
    echo "Open one iOS simulator, or pass a booted simulator's UDID to ios:install." >&2
    printf '%s\n' "$booted" >&2
    return 1
  fi
  echo "Installing on simulator $simulator"
  build_simulator "id=$simulator"
  xcrun simctl install "$simulator" "$simulator_app"
  xcrun simctl launch "$simulator" com.wfhub.cagatayldzz

  # A running simulator UI already shows the device; opening it again adds a second window.
  if pgrep -xq 'DeviceHub|Simulator'; then
    return 0
  fi

  developer_dir="$(xcode-select -p)"
  # Xcode 27 moved the simulator UI to Device Hub.
  if [ -d "$developer_dir/../Applications/DeviceHub.app" ]; then
    open -a "$developer_dir/../Applications/DeviceHub.app" "devices://manage/select?id=$simulator" ||
      echo "warning: WFHub launched, but Device Hub could not be opened." >&2
  else
    open -a "$developer_dir/Applications/Simulator.app" ||
      echo "warning: WFHub launched, but Simulator could not be opened." >&2
  fi
}

release() (
  local path
  heading "iOS release"
  trap cleanup_release EXIT
  path="$(archive_path)"
  build_archive "$path" "$@"

  upload_dir="$(mktemp -d "${TMPDIR:-/tmp}/wfhub-testflight.XXXXXX")"
  cat >"$upload_dir/ExportOptions.plist" <<'PLIST'
<?xml version="1.0" encoding="UTF-8"?>
<!DOCTYPE plist PUBLIC "-//Apple//DTD PLIST 1.0//EN" "http://www.apple.com/DTDs/PropertyList-1.0.dtd">
<plist version="1.0"><dict>
  <key>method</key><string>app-store-connect</string>
  <key>destination</key><string>upload</string>
  <key>teamID</key><string>4U6KP93722</string>
  <key>signingStyle</key><string>automatic</string>
</dict></plist>
PLIST

  step "Upload to TestFlight" xcodebuild -exportArchive \
    -archivePath "$path" \
    -exportPath "$upload_dir/upload" \
    -exportOptionsPlist "$upload_dir/ExportOptions.plist" \
    -allowProvisioningUpdates
  rm -f "$project_backup"
  project_backup=""
  finish "Uploaded to App Store Connect"
  note "The build appears in TestFlight after Apple finishes processing."
)

action="${1:-}"
case "$action" in
  install|release) shift; "$action" "$@" ;;
  *) echo "Usage: bash scripts/app/ios.sh {install [simulator-udid]|release [options]}" >&2; exit 2 ;;
esac
