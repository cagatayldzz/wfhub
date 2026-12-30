#!/bin/bash
# Builds the shared Rust core (crates/wfhub-core) and its UniFFI bindings for a client.
#   bash scripts/app/build-core.sh ios      -> apps/wfhub-ios/Generated  (WFHubCore.xcframework + Sources/wfhub_core.swift)
#   bash scripts/app/build-core.sh android  -> apps/wfhub-android/app/src/main/{jniLibs,generated}
#   bash scripts/app/build-core.sh android-bindings  -> only app/src/main/generated: enough for the unit tests, no NDK needed
set -euo pipefail
root="$(cd "$(dirname "$0")/../.." && pwd)"
manifest="$root/crates/Cargo.toml"
target_dir="$root/crates/target"

bindgen() { # <library> <language> <out-dir>
  # Library mode reads `cargo metadata` of the working directory.
  (cd "$root/crates" && cargo run --quiet -p uniffi-bindgen -- generate --library "$1" --language "$2" --out-dir "$3" --no-format)
}

host_library() {
  cargo build --quiet --manifest-path "$manifest" -p wfhub-core
  case "$(uname)" in Darwin) echo "$target_dir/debug/libwfhub_core.dylib" ;; *) echo "$target_dir/debug/libwfhub_core.so" ;; esac
}

ios() {
  local out="$root/apps/wfhub-ios/Generated" device=aarch64-apple-ios sim=aarch64-apple-ios-sim
  for target in $device $sim; do
    cargo build --quiet --release --manifest-path "$manifest" -p wfhub-core --target "$target"
  done
  rm -rf "$out"
  mkdir -p "$out/Sources" "$out/headers"
  bindgen "$(host_library)" swift "$out/headers.tmp"
  cp "$out/headers.tmp"/*.swift "$out/Sources/"
  cp "$out/headers.tmp"/*.h "$out/headers/"
  cp "$out/headers.tmp"/*.modulemap "$out/headers/module.modulemap"
  rm -rf "$out/headers.tmp"
  xcodebuild -create-xcframework \
    -library "$target_dir/$device/release/libwfhub_core.a" -headers "$out/headers" \
    -library "$target_dir/$sim/release/libwfhub_core.a" -headers "$out/headers" \
    -output "$out/WFHubCore.xcframework" >/dev/null
  rm -rf "$out/headers"
  echo "iOS core ready: $out"
}

android_bindings() {
  bindgen "$(host_library)" kotlin "$root/apps/wfhub-android/app/src/main/generated"
}

android() {
  command -v cargo-ndk >/dev/null || { echo "error: cargo-ndk not found; run: cargo install cargo-ndk" >&2; exit 1; }
  local app="$root/apps/wfhub-android/app/src/main"
  rm -rf "$app/jniLibs" "$app/generated"
  # cargo-ndk reads the Cargo.toml of the folder it runs in (newer versions ignore --manifest-path for that), so it runs in crates/.
  (cd "$root/crates" && cargo ndk -t arm64-v8a -t armeabi-v7a -t x86_64 -o "$app/jniLibs" build --release -p wfhub-core)
  android_bindings
  echo "Android core ready: $app"
}

case "${1:-}" in
  ios|android) "$1" ;;
  android-bindings) android_bindings ;;
  *) echo "Usage: bash scripts/app/build-core.sh {ios|android|android-bindings}" >&2; exit 2 ;;
esac
