#!/bin/bash
# Android app (apps/wfhub-android). Needs the Android SDK (ANDROID_HOME), NDK r28+, JDK 17+, cargo-ndk and the Rust Android targets:
#   rustup target add aarch64-linux-android armv7-linux-androideabi x86_64-linux-android && cargo install cargo-ndk
#   bash scripts/app/android.sh install   build, install and launch on the connected device or emulator
#   bash scripts/app/android.sh release   create the release bundle using the signing environment
#   bash scripts/app/android.sh publish   sign a local release bundle and upload it to Google Play closed testing
set -euo pipefail
scripts="$(cd "$(dirname "$0")" && pwd)"
cd "$scripts/../../apps/wfhub-android"
source "$scripts/steps.sh"

# Gradle and cargo-ndk need the same SDK even when the shell has no Android variables.
if [ -z "${ANDROID_HOME:-}" ]; then
  sdk="${ANDROID_SDK_ROOT:-}"
  if [ -z "$sdk" ] && [ -f local.properties ]; then
    sdk="$(sed -n 's/^sdk\.dir[[:space:]]*=[[:space:]]*//p' local.properties | head -n 1)"
  fi
  if [ -z "$sdk" ] && [ -d "$HOME/Library/Android/sdk" ]; then
    sdk="$HOME/Library/Android/sdk"
  fi
  if [ -n "$sdk" ]; then
    export ANDROID_HOME="$sdk"
  fi
fi

if [ -z "${JAVA_HOME:-}" ] && jdk_prefix="$(brew --prefix openjdk@17 2>/dev/null)"; then
  jdk="$jdk_prefix/libexec/openjdk.jdk/Contents/Home"
  if [ -x "$jdk/bin/java" ]; then
    export JAVA_HOME="$jdk"
  fi
fi

gradle() {
  if [ -x ./gradlew ]; then
    ./gradlew "$@"
  elif command -v gradle >/dev/null; then
    # Bootstrap outside the app so the system Gradle never loads its Android plugin.
    (
      wrapper_dir="$(mktemp -d "${TMPDIR:-/tmp}/wfhub-gradle.XXXXXX")"
      trap 'rm -r "$wrapper_dir"' EXIT
      touch "$wrapper_dir/settings.gradle"
      command gradle -p "$wrapper_dir" wrapper --gradle-version 8.14.3 >/dev/null
      cp "$wrapper_dir/gradle/wrapper/gradle-wrapper.jar" gradle/wrapper/
      cp "$wrapper_dir/gradlew" .
    )
    ./gradlew "$@"
  else
    echo "error: gradle not found; install it (brew install gradle) or open apps/wfhub-android in Android Studio" >&2
    exit 1
  fi
}

install() {
  local sdk adb serial
  sdk="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}"
  if [ -n "$sdk" ] && [ -x "$sdk/platform-tools/adb" ]; then
    adb="$sdk/platform-tools/adb"
  else
    adb="$(command -v adb)" || { echo "error: adb not found; set ANDROID_HOME or add platform-tools to PATH" >&2; return 1; }
  fi
  serial="$("$adb" get-serialno)"
  bash "$scripts/build-core.sh" android
  ANDROID_SERIAL="$serial" gradle installDebug
  "$adb" -s "$serial" shell am start -n com.wfhub.cagatayldzz/.MainActivity
}

release_bundle() {
  step "Rust core and bindings (arm64-v8a, armeabi-v7a, x86_64)" bash "$scripts/build-core.sh" android
  step "Release bundle" gradle bundleRelease
}

# One above the highest version code Play knows on any track, so nobody has to count.
next_version_code() {
  local track out codes="" highest
  for track in production beta alpha internal; do
    out="$(fastlane run google_play_track_version_codes package_name:com.wfhub.cagatayldzz track:"$track" json_key:"$WFHUB_PLAY_JSON_FILE" 2>&1)" || true
    codes+=" $(grep -o 'Result: \[[0-9, ]*\]' <<<"$out" | tr -dc '0-9,' | tr ',' ' ')"
  done
  highest="$(tr ' ' '\n' <<<"$codes" | grep -E '^[0-9]+$' | sort -n | tail -n 1)"
  [ -n "$highest" ] || { echo "error: could not read the version codes from Play; set WFHUB_VERSION_CODE yourself" >&2; return 1; }
  echo $((highest + 1))
}

# The signing variables are the secrets of the "android" category in gCode (Settings > Secrets); a terminal there starts with
# them. The keystore and the service account JSON are file secrets, so their variables hold the path of a private copy.
publish() {
  : "${WFHUB_KEYSTORE_FILE:?Missing: add the upload keystore as a file secret in gCode (Settings > Secrets) or export the path}"
  : "${WFHUB_KEYSTORE_PASSWORD:?Missing: add the upload keystore password as a secret in gCode or export it}"
  : "${WFHUB_KEY_ALIAS:?Missing: add the upload key alias as a secret in gCode or export it}"
  : "${WFHUB_KEY_PASSWORD:?Missing: add the upload key password as a secret in gCode or export it}"
  : "${WFHUB_PLAY_JSON_FILE:?Missing: add the Google Play service account JSON as a file secret in gCode or export the path}"
  if [[ "$WFHUB_KEYSTORE_FILE" != /* || ! -r "$WFHUB_KEYSTORE_FILE" ||
        "$WFHUB_PLAY_JSON_FILE" != /* || ! -r "$WFHUB_PLAY_JSON_FILE" ]]; then
    echo "error: provide readable absolute paths for the keystore and Play credentials" >&2
    return 1
  fi
  if ! command -v fastlane >/dev/null; then
    echo "error: fastlane not found; install it with brew install fastlane" >&2
    return 1
  fi

  heading "Android release"
  ok "Signing and Play credentials"
  if [ -z "${WFHUB_VERSION_CODE:-}" ]; then
    step "Version code from Google Play" next_version_code
    WFHUB_VERSION_CODE="$(tail -n 1 "$STEP_LOG")"
    export WFHUB_VERSION_CODE
  fi
  if [[ ! "$WFHUB_VERSION_CODE" =~ ^[1-9][0-9]{0,9}$ ]] ||
     [ "$WFHUB_VERSION_CODE" -gt 2100000000 ]; then
    echo "error: WFHUB_VERSION_CODE must be an integer between 1 and 2100000000" >&2
    return 1
  fi
  # Same app version as iOS (MARKETING_VERSION), so Play shows 2.3.1 instead of the 1.0 default of the Gradle file.
  if [ -z "${WFHUB_VERSION_NAME:-}" ]; then
    WFHUB_VERSION_NAME="$(sed -nE 's/.*MARKETING_VERSION: "([0-9.]+)".*/\1/p' "$scripts/../../apps/wfhub-ios/project.yml" | head -n 1)"
  fi
  [[ "$WFHUB_VERSION_NAME" =~ ^[0-9]+\.[0-9]+(\.[0-9]+)?$ ]] || { echo "error: set WFHUB_VERSION_NAME like 2.3" >&2; return 1; }
  export WFHUB_VERSION_NAME
  note "version $WFHUB_VERSION_NAME ($WFHUB_VERSION_CODE)"
  release_bundle
  step "Upload to Google Play (alpha)" fastlane supply \
    --package_name com.wfhub.cagatayldzz \
    --json_key "$WFHUB_PLAY_JSON_FILE" \
    --aab app/build/outputs/bundle/release/app-release.aab \
    --track alpha \
    --release_status completed \
    --skip_upload_apk true \
    --skip_upload_metadata true \
    --skip_upload_changelogs true \
    --skip_upload_images true \
    --skip_upload_screenshots true
  finish "Android $WFHUB_VERSION_NAME ($WFHUB_VERSION_CODE) uploaded to Google Play"
}

case "${1:-}" in
  install) install ;;
  build) step "Rust core and bindings" bash "$scripts/build-core.sh" android; step "Debug APK" gradle assembleDebug ;;
  release) release_bundle ;;
  publish) publish ;;
  *) echo "Usage: bash scripts/app/android.sh {install|build|release|publish}" >&2; exit 2 ;;
esac
