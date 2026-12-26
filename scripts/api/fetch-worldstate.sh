#!/bin/bash
# Downloads the WFCD warframe-worldstate-data files the name tables are made from into apps/wfhub-api/.sources/worldstate (not committed).
set -euo pipefail
cd "$(dirname "$0")/../../apps/wfhub-api"
mkdir -p .sources/worldstate
# Every file from the same commit, which the exporter puts in the manifest.
rm -f .sources/worldstate/REVISION
revision="$(git ls-remote https://github.com/WFCD/warframe-worldstate-data refs/heads/master | cut -f1)"
[ -n "$revision" ] || { echo "error: cannot read the revision of WFCD/warframe-worldstate-data" >&2; exit 1; }
base="https://raw.githubusercontent.com/WFCD/warframe-worldstate-data/$revision/data"
for name in solNodes missionTypes factionsData fissureModifiers sortieData syndicatesData upgradeTypes steelPath languages; do
  curl -fsSL --retry 3 -o ".sources/worldstate/$name.json" "$base/$name.json"
  echo "$name"
done
echo "$revision" > .sources/worldstate/REVISION
