#!/bin/bash
# Android app (apps/wfhub-android). Needs the Android SDK (ANDROID_HOME), NDK r28+, JDK 17+, cargo-ndk and the Rust Android targets:
#   rustup target add aarch64-linux-android armv7-linux-androideabi x86_64-linux-android && cargo install cargo-ndk
#   bash scripts/app/android.sh install   build, install and launch on the connected device or emulator
#   bash scripts/app/android.sh release   release bundle (needs signing set up in your own Gradle properties)
set -euo pipefail
scripts="$(cd "$(dirname "$0")" && pwd)"
cd "$scripts/../../apps/wfhub-android"

gradle() {
  if [ -x ./gradlew ]; then
    ./gradlew "$@"
  elif command -v gradle >/dev/null; then
    # First run: create the wrapper (gradle-wrapper.properties is committed, the jar and script are generated).
    command gradle wrapper --gradle-version 8.14.3 >/dev/null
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

case "${1:-}" in
  install) install ;;
  build) bash "$scripts/build-core.sh" android; gradle assembleDebug ;;
  release) bash "$scripts/build-core.sh" android; gradle bundleRelease ;;
  *) echo "Usage: bash scripts/app/android.sh {install|build|release}" >&2; exit 2 ;;
esac
