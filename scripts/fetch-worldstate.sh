#!/bin/bash
# Downloads the WFCD warframe-worldstate-data files the name tables are made from into tools/data-export/.sources/worldstate (not committed).
set -euo pipefail
cd "$(dirname "$0")/../tools/data-export"
mkdir -p .sources/worldstate
base="https://raw.githubusercontent.com/WFCD/warframe-worldstate-data/master/data"
for name in solNodes missionTypes factionsData fissureModifiers sortieData syndicatesData upgradeTypes steelPath languages; do
  curl -fsSL --retry 3 -o ".sources/worldstate/$name.json" "$base/$name.json"
  echo "$name"
done
