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
for try in 1 2 3 4; do
  java -jar bootstrap.jar -g -s server http://localhost:8123/pack.toml && break
  [ "$try" = 4 ] && exit 1; sleep $((try*30))
done
rm -f mods/alekseyshordes-*.jar; cp "$JAR" mods/
echo "eula=true" > eula.txt
printf 'level-seed=4242\nonline-mode=false\nenable-rcon=true\nrcon.password=smoke\nrcon.port=25575\nmax-tick-time=-1\nview-distance=6\nspawn-protection=0\n' > server.properties
echo "-Xmx5G" > user_jvm_args.txt
export REPO_DATA="$ROOT/custom-mods/alekseyshordes/src/main/resources/data/alekseyshordes"
status=0
python3 "$ROOT/scripts/ci/smoke.py" || status=1
cp -r "$ROOT/saves/HordeShowcase" showcase
python3 "$ROOT/scripts/ci/smoke.py" showcase || status=1

# A world made by an older version of the pack (with mods that are gone now) must still open.
mv world world-smoke; cp -r "$ROOT/saves/HordeTest" world; rm -f old-world.log
(for _ in $(seq 1 100); do grep -q 'Done (' old-world.log 2>/dev/null && break; sleep 3; done; sleep 5; echo stop) | timeout 400 ./run.sh nogui > old-world.log 2>&1 || true
if grep -q 'Done (' old-world.log; then echo "OK   an older world opens"; else echo "FAIL an older world opens"; tail -60 old-world.log; status=1; fi
grep -iE 'lostcities|missing (mod|registr|dimension)|unknown (dimension|registry)' old-world.log | head -10 || true
exit $status
