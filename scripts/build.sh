#!/usr/bin/env bash
# Exports each pack as a Modrinth (.mrpack) and a CurseForge (.zip) file into dist/.
# Either file can be imported into Prism Launcher. Usage: scripts/build.sh [tech|horde ...]
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
PACKWIZ="${PACKWIZ:-packwiz}"
PACKS=("$@"); [ ${#PACKS[@]} -eq 0 ] && PACKS=(tech horde)
mkdir -p "$ROOT/dist"
for pack in "${PACKS[@]}"; do
  dir="$ROOT/packs/$pack"
  ver="$(grep '^version' "$dir/pack.toml" | cut -d'"' -f2)"
  (cd "$dir" && "$PACKWIZ" refresh --build)
  ok=0
  (cd "$dir" && "$PACKWIZ" -y modrinth export --output "$ROOT/dist/alekseyspack-$pack-$ver.mrpack") && ok=1 \
    || echo "WARN: $pack .mrpack export failed (often a CurseForge-only mod); use the CurseForge zip"
  (cd "$dir" && "$PACKWIZ" -y curseforge export --output "$ROOT/dist/alekseyspack-$pack-$ver-curseforge.zip") && ok=1 \
    || echo "WARN: $pack CurseForge export failed"
  [ "$ok" = 1 ] || { echo "ERROR: no export worked for $pack"; exit 1; }
done
ls -l "$ROOT/dist"
