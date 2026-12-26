#!/bin/bash
# Downloads the WFCD warframe-items files the catalogue and the recipes are made from into apps/wfhub-api/.sources (not
# committed). All come from one commit, noted in .sources/recipes/source.json as the provenance of the recipes.
set -euo pipefail
cd "$(dirname "$0")/../../apps/wfhub-api"
mkdir -p .sources/catalogue .sources/recipes .sources/market
repository="https://github.com/WFCD/warframe-items"
commit="$(git ls-remote "$repository" refs/heads/master | cut -f1)"
[ -n "$commit" ] || { echo "error: cannot read the latest commit of $repository" >&2; exit 1; }
base="https://raw.githubusercontent.com/WFCD/warframe-items/$commit/data/json"
# A download that fails halfway must not leave the provenance of the previous one.
rm -f .sources/recipes/source.json
rm -f .sources/catalogue/REVISION
for name in Arcanes Arch-Gun Arch-Melee Archwing Enemy Fish Gear Glyphs Melee Misc Mods Node Pets Primary Quests Railjack Relics \
  Resources Secondary Sentinels SentinelWeapons Sigils Skins Warframes; do
  curl -fsSL --retry 3 -o ".sources/catalogue/$name.json" "$base/$name.json"
  echo "$name"
done
# Not next to the others: export-worldstate reads every file there, and component names ("Blueprint") are not item names.
curl -fsSL --retry 3 -o .sources/recipes/Components.json "$base/Components.json"
echo Components
printf '{"source":"WFCD / warframe-items","repository":"%s","commit":"%s","license":"MIT","fetchedAt":"%s"}\n' \
  "$repository" "$commit" "$(date -u +%Y-%m-%dT%H:%M:%SZ)" > .sources/recipes/source.json
# The commit the exporters put in the manifests.
echo "$commit" > .sources/catalogue/REVISION
# The items of warframe.market, for the mapping to the Codex (export-market-map).
curl -fsSL --retry 3 -o .sources/market/items.json https://api.warframe.market/v2/items
echo "Market items"
