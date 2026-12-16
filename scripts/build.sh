#!/usr/bin/env bash
# Exports the Horde pack as a Modrinth (.mrpack) and a CurseForge (.zip) file into dist/.
# Either file can be imported into Prism Launcher. Usage: scripts/build.sh
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
PACKWIZ="${PACKWIZ:-packwiz}"
mkdir -p "$ROOT/dist"
ver="$(grep '^version' "$ROOT/pack.toml" | cut -d'"' -f2)"
(cd "$ROOT" && "$PACKWIZ" refresh --build)
ok=0
(cd "$ROOT" && "$PACKWIZ" -y modrinth export --output "$ROOT/dist/alekseyspack-horde-$ver.mrpack") && ok=1 \
  || echo "WARN: .mrpack export failed (often a CurseForge-only mod); use the CurseForge zip"
(cd "$ROOT" && "$PACKWIZ" -y curseforge export --output "$ROOT/dist/alekseyspack-horde-$ver-curseforge.zip") && ok=1 \
  || echo "WARN: CurseForge export failed"
[ "$ok" = 1 ] || { echo "ERROR: no export worked"; exit 1; }
ls -l "$ROOT/dist"
