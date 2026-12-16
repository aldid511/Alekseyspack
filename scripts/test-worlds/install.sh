#!/usr/bin/env bash
# Copies generated worlds (artifact folder from the "Generate test worlds" workflow) into the packs,
# keeping the test_world datapack from the repo, then marks world files as "preserve" in the index
# so the launcher never overwrites a world you've been playing in. Usage: install.sh <artifact-dir>
set -euo pipefail
IN="$(realpath "$1")"; ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
for pair in horde:HordeTest horde:GravewardenCity tech:TechTest; do
  pack="${pair%%:*}"; folder="${pair#*:}"
  src="$(find "$IN" -maxdepth 2 -type d -name "$folder" | head -1)"
  [ -n "$src" ] || { echo "no $folder in $IN, skipping"; continue; }
  dst="$ROOT/packs/$pack/saves/$folder"
  find "$dst" -mindepth 1 -maxdepth 1 ! -name datapacks -exec rm -rf {} +
  cp -r "$src"/. "$dst"/
  (cd "$ROOT/packs/$pack" && packwiz refresh)
  python3 "$ROOT/scripts/test-worlds/preserve.py" "$ROOT/packs/$pack/index.toml" "saves/$folder/"
  (cd "$ROOT/packs/$pack" && packwiz refresh)
done
# keep the tail of each generator server log, so a failed placement can be debugged without downloading artifacts
mkdir -p "$ROOT/scripts/test-worlds/logs"
for l in $(find "$IN" -name "*-server.log"); do tail -n 400 "$l" > "$ROOT/scripts/test-worlds/logs/$(basename "$l")"; done
