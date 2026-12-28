#!/usr/bin/env bash
# Starts the real game without a screen, plays a list of steps and saves the pictures (Shots.java explains the steps).
# Usage: scripts/shots/run.sh <steps.txt> ["mod other-mod ..." = files in mods/ to add, or "all"]. Needs java 21, packwiz, Xvfb.
# The pictures also go to the output as text; scripts/worldmap/fetch.py saves them from a log.
set -euo pipefail
STEPS="$(realpath "$1")"; WANT="${2:-}"
ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
MOD="$ROOT/custom-mods/alekseyshordes"; RUN="$MOD/run-shots"; PACK="${RUNNER_TEMP:-/tmp}/shots-pack"
rm -rf "$RUN" "$PACK"; mkdir -p "$RUN"
printf 'onboardAccessibility:false\ntutorialStep:none\npauseOnLostFocus:false\nskipMultiplayerWarning:true\nrenderDistance:12\nsimulationDistance:5\nmaxFps:260\nenableVsync:false\nsoundCategory_master:0.0\nnarrator:0\n' > "$RUN/options.txt"
if [ -n "$WANT" ]; then
  mkdir -p "$PACK/mods"; cp "$ROOT/pack.toml" "$PACK/"; : > "$PACK/index.toml"
  if [ "$WANT" = all ]; then cp -r "$ROOT"/{mods,config,kubejs,defaultconfigs,tacz} "$PACK/"
  else for m in $WANT; do cp "$ROOT/mods/$m.pw.toml" "$PACK/mods/"; done; fi
  rm -f "$PACK"/mods/{aleksey-s-hordes,aleksey-s-survival,geckolib}.pw.toml # these come from the project itself
  (cd "$PACK" && packwiz refresh && exec packwiz serve --port 8123 > ../shots-serve.log 2>&1) & SERVE=$!
  trap 'kill $SERVE 2>/dev/null || true' EXIT
  for _ in $(seq 1 30); do curl -fs http://localhost:8123/pack.toml > /dev/null && break; sleep 1; done
  curl -fsSL -o "$PACK-bootstrap.jar" https://github.com/packwiz/packwiz-installer-bootstrap/releases/latest/download/packwiz-installer-bootstrap.jar
  # The bootstrap asks api.github.com for the installer's version, and GitHub's runners often get a 403 there: fetch it ourselves
  curl -fsSL --retry 5 --retry-all-errors -o "$RUN/packwiz-installer.jar" https://github.com/packwiz/packwiz-installer/releases/latest/download/packwiz-installer.jar
  for try in 1 2 3 4; do
    (cd "$RUN" && java -jar "$PACK-bootstrap.jar" --bootstrap-no-update -g -s client http://localhost:8123/pack.toml) && break
    [ "$try" = 4 ] && exit 1; sleep $((try*30))
  done
fi
# PROBE (temporary)
P=/tmp/probe; mkdir -p $P; cd $P
for j in clientsort appliedenergistics2 Mekanism-1 SecurityCraft ImmersiveEngineering emi- create-1 ftb-library ftb-quests; do f="$(ls "$RUN"/mods/*"$j"*.jar | head -1)"; mkdir -p "$j"; (cd "$j" && unzip -qo "$f"); done
echo "=== overrides of mayPlace / isActive"; for d in */; do for c in $(grep -rlE 'mayPlace|isActive' "$d" --include=*.class | grep -iE 'slot|menu|container' | head -60); do
 javap -p "$c" 2>/dev/null | grep -E '(class |boolean mayPlace\(|boolean isActive\()' | tr '\n' ' ' | grep -E 'boolean (mayPlace|isActive)\(' && echo "   in $c"; done; done
echo "=== clientsort"; find clientsort -name '*.class' | head -150; for c in $(find clientsort -name '*.class' | grep -iE 'helper|sorter|policy|scope'); do echo "--- $c"; javap -p -c "$c" | grep -E 'Method|Field|^  [a-z]' | sed 's/^ *[0-9]*: //' | cut -c1-170; done | head -900
cd "$MOD"
SHOTS_SCRIPT="$STEPS" timeout 1500 xvfb-run -a -s '-screen 0 1280x720x24' ./gradlew runShots --console=plain > "$RUN/game.log" 2>&1 || true
grep -E 'SHOTS|\.java:[0-9]+: error|hotzone.*(rror|ailed)|(rror|ailed).*hotzone' "$RUN/game.log" | head -200 || true
grep -q 'SHOTS done' "$RUN/game.log" || { tail -150 "$RUN/game.log"; exit 1; }
for f in "$RUN"/shots/*; do
  case "$f" in
    *.png) echo "PNG $(basename "$f" .png)"; base64 -w 8000 "$f"; echo "PNG end";;
    *) echo "[$(basename "$f")] $(cat "$f")";;
  esac
done
