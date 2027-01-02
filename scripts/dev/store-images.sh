#!/usr/bin/env bash
# Renders the boards of docs/designs.html to PNGs with headless Chrome.
# Usage: store-images.sh [filter] [output folder]    e.g. store-images.sh google-play/phone
set -euo pipefail

root="$(cd "$(dirname "$0")/../.." && pwd)"
filter="${1:-}"
out="${2:-$root/docs/store}"
chrome="${CHROME:-/Applications/Google Chrome.app/Contents/MacOS/Google Chrome}"

render() { # id width height
  [[ "$1" == *"$filter"* ]] || return 0
  mkdir -p "$out/$(dirname "$1")"
  "$chrome" --headless=new --disable-gpu --hide-scrollbars --force-device-scale-factor=1 \
    --allow-file-access-from-files --window-size="$2,$3" --virtual-time-budget=3000 \
    --screenshot="$out/$1.png" "file://$root/docs/designs.html?board=$1" >/dev/null 2>&1
  echo "$out/$1.png"
}

render app-store/icon 1024 1024
render app-store/header 3840 1646
render google-play/icon 512 512
render google-play/feature-graphic 1024 500
for i in 1 2 3 4 5; do
  render "app-store/iphone-$i" 1179 2556
  render "app-store/ipad-$i" 2064 2752
  render "app-store/iphone-duo-$i" 1398 2034
  render "google-play/phone-$i" 1080 1920
  render "google-play/tablet-$i" 1440 2560
done
