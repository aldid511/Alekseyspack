#!/usr/bin/env bash
# Adds every mod listed in mods.txt to the Horde pack with packwiz, skipping ones already added.
# Needs network access to Modrinth/CurseForge. Usage: scripts/sync-mods.sh
set -uo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
PACKWIZ="${PACKWIZ:-packwiz}"
FAILED=()

while read -r src slug _; do
  [ -z "${src:-}" ] && continue
  case "$src" in \#*) continue ;; esac
  if [ -e "$ROOT/mods/$slug.pw.toml" ]; then echo "   have $slug"; continue; fi
  case "$src" in
    mr) cmd=(modrinth add "$slug") ;;
    cf) cmd=(curseforge add "$slug") ;;
    *) echo "   ?? unknown source '$src' for $slug"; FAILED+=("$slug"); continue ;;
  esac
  echo "   add $src $slug"
  if ! (cd "$ROOT" && "$PACKWIZ" -y "${cmd[@]}" </dev/null); then
    FAILED+=("$src:$slug")
  fi
done < "$ROOT/mods.txt"
(cd "$ROOT" && "$PACKWIZ" refresh)

if [ ${#FAILED[@]} -gt 0 ]; then
  echo
  echo "Could not add (wrong slug, or no NeoForge 1.21.1 build):"
  printf '  %s\n' "${FAILED[@]}"
  exit 1
fi
