#!/usr/bin/env bash
# CI: the steps of the iOS build (.github/workflows/ios.yml).
# Usage: scripts/ci/ios.sh xcode|key|archive|export|upload|record
# Env: VERSION, ASC_KEY_BASE64 (key), ASC_KEY_ID + ASC_ISSUER_ID (archive, export, upload), GH_TOKEN (record).
# The build number is the number of the workflow run, so every upload is higher than the one before.
set -euo pipefail
cd "$(dirname "$0")/../.."
tmp="${RUNNER_TEMP:?}"
auth=(-allowProvisioningUpdates -authenticationKeyPath "$tmp/AuthKey.p8" -authenticationKeyID "${ASC_KEY_ID:-}" -authenticationKeyIssuerID "${ASC_ISSUER_ID:-}")

export_with() { # export_with <plist> <path>
  xcodebuild -exportArchive -archivePath "$tmp/WFHub.xcarchive" -exportPath "$2" -exportOptionsPlist "$1" "${auth[@]}"
}

case "${1:?xcode|key|archive|export|upload|record}" in
  xcode)
    # Apple wants new uploads built with the newest SDK (ITMS-90725): use the newest release Xcode of the runner, not its default.
    newest="$(ls -d /Applications/Xcode_*.app 2>/dev/null | grep -viE 'beta|RC|preview' | sort -V | tail -1)"
    if [ -n "$newest" ]; then sudo xcode-select -s "$newest"; fi
    xcodebuild -version
    xcrun --sdk iphoneos --show-sdk-version
    ;;
  key)
    echo "$ASC_KEY_BASE64" | base64 --decode > "$tmp/AuthKey.p8"
    ;;
  archive)
    brew install xcodegen
    bash scripts/app/build-core.sh ios
    (cd apps/wfhub-ios && xcodegen generate)
    cd apps/wfhub-ios
    xcodebuild archive -project WFHub.xcodeproj -scheme WFHub -destination 'generic/platform=iOS' \
      -archivePath "$tmp/WFHub.xcarchive" "${auth[@]}" \
      MARKETING_VERSION="$VERSION" CURRENT_PROJECT_VERSION="$GITHUB_RUN_NUMBER" -quiet
    ;;
  export)
    cat > "$tmp/ExportOptions.plist" <<PLIST
<?xml version="1.0" encoding="UTF-8"?>
<!DOCTYPE plist PUBLIC "-//Apple//DTD PLIST 1.0//EN" "http://www.apple.com/DTDs/PropertyList-1.0.dtd">
<plist version="1.0"><dict>
  <key>method</key><string>app-store-connect</string>
  <key>destination</key><string>export</string>
  <key>teamID</key><string>4U6KP93722</string>
  <key>signingStyle</key><string>automatic</string>
</dict></plist>
PLIST
    export_with "$tmp/ExportOptions.plist" "$tmp/ipa"
    ;;
  upload)
    sed 's#<string>export</string>#<string>upload</string>#' "$tmp/ExportOptions.plist" > "$tmp/UploadOptions.plist"
    export_with "$tmp/UploadOptions.plist" "$tmp/upload"
    {
      echo "### iOS $VERSION (build $GITHUB_RUN_NUMBER)"
      echo "Uploaded to App Store Connect. It appears in TestFlight after Apple finishes processing (a few minutes)."
    } >> "$GITHUB_STEP_SUMMARY"
    ;;
  record) # remembers the version as a draft release, so a run without a version continues from it
    gh release view "v$VERSION" >/dev/null 2>&1 \
      || gh release create "v$VERSION" --draft --target "$GITHUB_SHA" --title "WFHub $VERSION" --notes "iOS build $GITHUB_RUN_NUMBER"
    ;;
esac
