#!/usr/bin/env bash
# Boots the whole pack on a headless server with a freshly built alekseyshordes jar and runs scripts/ci/smoke.py.
# Usage: scripts/ci/smoke.sh <alekseyshordes.jar>. Needs java 21, packwiz on PATH, python3, curl.
set -euo pipefail
JAR="$(realpath "$1")"
ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
NEO="$(grep '^neoforge' "$ROOT/pack.toml" | cut -d'"' -f2)"
SRV="${RUNNER_TEMP:-/tmp}/smoke"; PACK="${RUNNER_TEMP:-/tmp}/smoke-pack"
rm -rf "$SRV" "$PACK"; mkdir -p "$SRV"; cp -r "$ROOT" "$PACK"
(cd "$PACK" && rm -rf saves && packwiz refresh) # feature branches leave index.toml to the release step
cd "$SRV"
curl -fsSL -o installer.jar "https://maven.neoforged.net/releases/net/neoforged/neoforge/$NEO/neoforge-$NEO-installer.jar"
java -jar installer.jar --installServer > installer.log 2>&1 || { tail -50 installer.log; exit 1; }
(cd "$PACK" && packwiz serve --port 8123 > "$SRV/serve.log" 2>&1) &
SERVE_PID=$!
trap 'kill $SERVE_PID 2>/dev/null || true' EXIT
for _ in $(seq 1 30); do curl -fs http://localhost:8123/pack.toml >/dev/null && break; sleep 1; done
curl -fsSL -o bootstrap.jar https://github.com/packwiz/packwiz-installer-bootstrap/releases/latest/download/packwiz-installer-bootstrap.jar
# The bootstrap asks api.github.com for the installer's version, and GitHub's runners often get a 403 there: fetch it ourselves
curl -fsSL --retry 5 --retry-all-errors -o packwiz-installer.jar https://github.com/packwiz/packwiz-installer/releases/latest/download/packwiz-installer.jar
for try in 1 2 3 4; do
  java -jar bootstrap.jar --bootstrap-no-update -g -s server http://localhost:8123/pack.toml && break
  [ "$try" = 4 ] && exit 1; sleep $((try*30))
done
rm -f mods/alekseyshordes-*.jar mods/alekseyssurvival-*.jar; cp "$JAR" mods/
for j in "$(dirname "$JAR")"/../../../alekseyssurvival/build/libs/*.jar; do [ ! -e "$j" ] || cp "$j" mods/; done # built along with it
echo "eula=true" > eula.txt
printf 'level-seed=4242\nlevel-type=alekseyshordes\\:random_land\nonline-mode=false\nenable-rcon=true\nrcon.password=smoke\nrcon.port=25575\nmax-tick-time=-1\nview-distance=6\nspawn-protection=0\n' > server.properties
echo "-Xmx5G" > user_jvm_args.txt
export REPO_DATA="$ROOT/custom-mods/alekseyshordes/src/main/resources/data/alekseyshordes"
status=0
# ONLY empty runs everything; "atlanta" and "showcase" are boots of their own, below
REST=" ${ONLY:-all} "; REST="${REST/ showcase / }"; REST="${REST/ atlanta / }"
[ -z "${REST// /}" ] || ONLY="$(case "$REST" in " all ") ;; *) echo $REST;; esac)" python3 -u "$ROOT/scripts/ci/smoke.py" || status=1
case " ${ONLY:-atlanta} " in *" atlanta "*) python3 -u "$ROOT/scripts/ci/smoke.py" atlanta || status=1;; esac
case " ${ONLY:-showcase} " in *" showcase "*) ;; *) exit $status ;; esac
cp -r "$ROOT/saves/HordeShowcase" showcase
# a stand-in Gemini design, so the second side is built even while the mod ships none
G=showcase/datapacks/showcase/data/alekseyshordes/structure/gemini
mkdir -p "$G"; cp "$REPO_DATA/structure/landmark/police_station.nbt" "$G/ci_stand_in.nbt"
python3 -u "$ROOT/scripts/ci/smoke.py" showcase || status=1
exit $status
