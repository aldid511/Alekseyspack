#!/usr/bin/env bash
# Adds every mod listed in packs/shared-mods.txt and packs/<pack>/mods.txt to that pack
# with packwiz, skipping ones already added. Needs network access to Modrinth/CurseForge.
# Usage: scripts/sync-mods.sh [tech|horde ...]   (default: both)
set -uo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
PACKWIZ="${PACKWIZ:-packwiz}"
PACKS=("$@"); [ ${#PACKS[@]} -eq 0 ] && PACKS=(tech horde)
FAILED=()

for pack in "${PACKS[@]}"; do
  dir="$ROOT/packs/$pack"
  echo "== $pack =="
  while read -r src slug _; do
    [ -z "${src:-}" ] && continue
    case "$src" in \#*) continue ;; esac
    if [ -e "$dir/mods/$slug.pw.toml" ]; then echo "   have $slug"; continue; fi
    case "$src" in
      mr) cmd=(modrinth add "$slug") ;;
      cf) cmd=(curseforge add "$slug") ;;
      *) echo "   ?? unknown source '$src' for $slug"; FAILED+=("$pack:$slug"); continue ;;
    esac
    echo "   add $src $slug"
    if ! (cd "$dir" && "$PACKWIZ" -y "${cmd[@]}" </dev/null); then
      FAILED+=("$pack:$src:$slug")
    fi
  done < <(cat "$ROOT/packs/shared-mods.txt" "$dir/mods.txt")
  (cd "$dir" && "$PACKWIZ" refresh)
done

if [ ${#FAILED[@]} -gt 0 ]; then
  echo
  echo "Could not add (wrong slug, or no NeoForge 1.21.1 build):"
  printf '  %s\n' "${FAILED[@]}"
  exit 1
fi
