#!/usr/bin/env bash
# Copies generated worlds (HordeTest / GravewardenCity) into saves/, preserving the test_world datapack,
# then marks world files as preserve = true in index.toml. Usage: install.sh <artifact-dir>
set -euo pipefail
IN="$(realpath "$1")"; ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
for folder in HordeTest GravewardenCity; do
  src="$(find "$IN" -maxdepth 2 -type d -name "$folder" | head -1)"
  [ -n "$src" ] || { echo "no $folder in $IN, skipping"; continue; }
  dst="$ROOT/saves/$folder"
  find "$dst" -mindepth 1 -maxdepth 1 ! -name datapacks -exec rm -rf {} +
  cp -r "$src"/. "$dst"/
  (cd "$ROOT" && packwiz refresh)
  python3 "$ROOT/scripts/test-worlds/preserve.py" "$ROOT/index.toml" "saves/$folder/"
  (cd "$ROOT" && packwiz refresh)
done
mkdir -p "$ROOT/scripts/test-worlds/logs"
for l in $(find "$IN" -name "*-server.log"); do tail -n 400 "$l" > "$ROOT/scripts/test-worlds/logs/$(basename "$l")"; done
