#!/bin/bash
# Android app (apps/wfhub-android). Needs the Android SDK (ANDROID_HOME), NDK r28+, JDK 17+, cargo-ndk and the Rust Android targets:
#   rustup target add aarch64-linux-android armv7-linux-androideabi x86_64-linux-android && cargo install cargo-ndk
#   bash scripts/app/android.sh install   build, install and launch on the connected device or emulator
#   bash scripts/app/android.sh bundle    create the release bundle using the signing environment
#   bash scripts/app/android.sh release   sign a local release bundle and upload it to Google Play closed testing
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
  # The tests run here, on this machine: there is no Android job in GitHub Actions on purpose (see README, "CI").
  step "Shared core tests" bash "$scripts/../dev/rust.sh" core-test
  step "Rust core and bindings (arm64-v8a, armeabi-v7a, x86_64)" bash "$scripts/build-core.sh" android
  step "Unit tests" gradle :app:testDebugUnitTest
  step "Release bundle" gradle bundleRelease
}

# One above the highest version code Play knows on any track, so nobody has to count.
next_version_code() {
  local track out codes="" highest
  for track in production beta alpha internal; do
    out="$(fastlane run google_play_track_version_codes package_name:com.wfhub.cagatayldzz track:"$track" json_key:"$ANDROID_PLAY_JSON_FILE" 2>&1)" || true
    codes+=" $(grep -o 'Result: \[[0-9, ]*\]' <<<"$out" | tr -dc '0-9,' | tr ',' ' ')"
  done
  highest="$(tr ' ' '\n' <<<"$codes" | grep -E '^[0-9]+$' | sort -n | tail -n 1)"
  [ -n "$highest" ] || { echo "error: could not read the version codes from Play" >&2; return 1; }
  echo $((highest + 1))
}

# The signing variables are the secrets of the "android" category in gCode (Settings > Secrets); a terminal there starts with
# them. The keystore and the service account JSON are file secrets, so their variables hold the path of a private copy.
publish() {
  : "${ANDROID_KEYSTORE_FILE:?Missing: add the upload keystore as a file secret in gCode (Settings > Secrets) or export the path}"
  : "${ANDROID_KEYSTORE_PASSWORD:?Missing: add the upload keystore password as a secret in gCode or export it}"
  : "${ANDROID_KEY_ALIAS:?Missing: add the upload key alias as a secret in gCode or export it}"
  : "${ANDROID_KEY_PASSWORD:?Missing: add the upload key password as a secret in gCode or export it}"
  : "${ANDROID_PLAY_JSON_FILE:?Missing: add the Google Play service account JSON as a file secret in gCode or export the path}"
  if [[ "$ANDROID_KEYSTORE_FILE" != /* || ! -r "$ANDROID_KEYSTORE_FILE" ||
        "$ANDROID_PLAY_JSON_FILE" != /* || ! -r "$ANDROID_PLAY_JSON_FILE" ]]; then
    echo "error: provide readable absolute paths for the keystore and Play credentials" >&2
    return 1
  fi
  if ! command -v fastlane >/dev/null; then
    echo "error: fastlane not found; install it with brew install fastlane" >&2
    return 1
  fi

  heading "Android release"
  ok "Signing and Play credentials"
  # Like iOS: the app version and the build number live in the project (build.gradle.kts), and every release counts the build
  # number up and writes it back. Play wants a code above every code it has seen on any track, so that is the lower bound.
  gradle_file=app/build.gradle.kts
  version="$(sed -nE 's/^[[:space:]]*versionName = "([0-9.]+)".*/\1/p' "$gradle_file" | head -n 1)"
  current="$(sed -nE 's/^[[:space:]]*versionCode = ([0-9]+).*/\1/p' "$gradle_file" | head -n 1)"
  [ -n "$version" ] && [ -n "$current" ] || { echo "error: could not read the version from $gradle_file" >&2; return 1; }
  step "Build number from Google Play" next_version_code
  play_next="$(tail -n 1 "$STEP_LOG")"
  next=$((current + 1))
  if [ "$play_next" -gt "$next" ]; then next="$play_next"; fi
  if [ "$next" -gt 2100000000 ]; then echo "error: the build number $next is too large for Play" >&2; return 1; fi
  # Gradle reads the number from the file, so it is written before the build; if any later step fails or is interrupted,
  # the file goes back to what it was and the number is only kept once the upload has passed.
  gradle_backup="$(mktemp "${TMPDIR:-/tmp}/wfhub-gradle-file.XXXXXX")"
  cp "$gradle_file" "$gradle_backup"
  trap 'cp "$gradle_backup" "$gradle_file"; rm -f "$gradle_backup"' EXIT
  sed -i '' -E "s/^([[:space:]]*versionCode = )$current/\1$next/" "$gradle_file"
  ok "Version $version, build number $current → $next"
  release_bundle
  step "Upload to Google Play (alpha)" fastlane supply \
    --package_name com.wfhub.cagatayldzz \
    --json_key "$ANDROID_PLAY_JSON_FILE" \
    --aab app/build/outputs/bundle/release/app-release.aab \
    --track alpha \
    --release_status completed \
    --skip_upload_apk true \
    --skip_upload_metadata true \
    --skip_upload_changelogs true \
    --skip_upload_images true \
    --skip_upload_screenshots true
  trap - EXIT
  rm -f "$gradle_backup"
  finish "Android $version ($next) uploaded to Google Play"
}

case "${1:-}" in
  install) install ;;
  build) step "Rust core and bindings" bash "$scripts/build-core.sh" android; step "Debug APK" gradle assembleDebug ;;
  bundle) release_bundle ;;
  release) publish ;;
  *) echo "Usage: bash scripts/app/android.sh {install|build|bundle|release}" >&2; exit 2 ;;
esac
