#!/usr/bin/env bash
# CI: the steps of the Android build (.github/workflows/android.yml).
# Usage: ci-android.sh tools|key|summary|release
# Env: VERSION, KEYSTORE_BASE64 (key), GH_TOKEN (release).
set -euo pipefail
cd "$(dirname "$0")/../.."
out=apps/wfhub-android/app/build/outputs

case "${1:?tools|key|summary|release}" in
  tools) # the NDK and cargo-ndk, which the Rust core needs
    yes | "$ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager" --licenses >/dev/null || true
    "$ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager" "ndk;28.2.13676358"
    echo "ANDROID_NDK_HOME=$ANDROID_HOME/ndk/28.2.13676358" >> "$GITHUB_ENV"
    cargo install cargo-ndk --locked
    ;;
  key) # the upload key that signs the release bundle
    if [ -n "${KEYSTORE_BASE64:-}" ]; then
      echo "$KEYSTORE_BASE64" | base64 --decode > "$RUNNER_TEMP/upload.jks"
      echo "WFHUB_KEYSTORE_FILE=$RUNNER_TEMP/upload.jks" >> "$GITHUB_ENV"
    else
      echo "No ANDROID_KEYSTORE_BASE64 secret: the release bundle will be unsigned."
    fi
    ;;
  summary)
    {
      echo "### Android $VERSION (versionCode $GITHUB_RUN_NUMBER)"
      echo "- **WFHub-release-aab**: signed bundle to upload to Google Play"
      echo "- **WFHub-debug-apk**: APK to install on a device"
      echo "Both are in the *Artifacts* section at the bottom of this page."
    } >> "$GITHUB_STEP_SUMMARY"
    ;;
  release) # a draft GitHub release (only you see it) with the .aab and the debug .apk
    aab="$RUNNER_TEMP/WFHub-$VERSION.aab"
    apk="$RUNNER_TEMP/WFHub-$VERSION-debug.apk"
    cp "$(ls $out/bundle/release/*.aab)" "$aab"
    cp "$(ls $out/apk/debug/*.apk)" "$apk"
    if gh release view "v$VERSION" >/dev/null 2>&1; then
      gh release upload "v$VERSION" "$aab" "$apk" --clobber
    else
      gh release create "v$VERSION" "$aab" "$apk" --target "$GITHUB_SHA" --title "WFHub $VERSION" --notes "Android build $GITHUB_RUN_NUMBER" --draft
    fi
    echo "Draft release v$VERSION has the .aab (for Google Play) and the debug .apk." >> "$GITHUB_STEP_SUMMARY"
    ;;
esac
