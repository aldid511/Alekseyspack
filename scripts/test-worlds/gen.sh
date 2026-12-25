#!/usr/bin/env bash
# Generates a Horde test world (HordeTest or GravewardenCity) by running the pack on a headless NeoForge server.
# Usage: scripts/test-worlds/gen.sh <horde|gwcity> <out-dir> [alekseyshordes.jar to use instead of the released one]
# Needs: java 21, packwiz on PATH, python3 with nbtlib, curl.
set -euo pipefail
KEY="$1"; OUT="$(realpath -m "$2")"; JAR="${3:+$(realpath "$3")}"
ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
case "$KEY" in
  gwcity) FOLDER=GravewardenCity; NAME="Gravewarden City Assault"
         LEVEL_TYPE="minecraft:flat"; GEN='{"layers":[{"block":"minecraft:bedrock","height":1},{"block":"minecraft:stone","height":123},{"block":"minecraft:dirt","height":3},{"block":"minecraft:grass_block","height":1}],"biome":"minecraft:plains","features":false,"lakes":false,"structure_overrides":["alekseyshordes:dens","alekseyshordes:cities"]}' ;;
  horde) FOLDER=HordeTest; NAME="Horde Test"
         LEVEL_TYPE="minecraft:flat"
         GEN='{"layers":[{"block":"minecraft:bedrock","height":1},{"block":"minecraft:dirt","height":2},{"block":"minecraft:grass_block","height":1}],"biome":"minecraft:plains","features":false,"lakes":false,"structure_overrides":[]}' ;;
  *) echo "unknown world key $KEY (expected horde or gwcity)"; exit 1 ;;
esac
NEO="$(grep '^neoforge' "$ROOT/pack.toml" | cut -d'"' -f2)"
SRV="${RUNNER_TEMP:-/tmp}/testworld-$KEY"
rm -rf "$SRV"; mkdir -p "$SRV"; cd "$SRV"

echo "== NeoForge $NEO server"
curl -fsSL -o installer.jar "https://maven.neoforged.net/releases/net/neoforged/neoforge/$NEO/neoforge-$NEO-installer.jar"
java -jar installer.jar --installServer > installer.log 2>&1 || { tail -50 installer.log; exit 1; }

echo "== Pack files (server side)"
rm -rf "$SRV-pack"; cp -r "$ROOT" "$SRV-pack"
(cd "$SRV-pack" && rm -rf saves && packwiz refresh) # feature branches leave index.toml to the release step
(cd "$SRV-pack" && exec packwiz serve --port 8123 > "$SRV/serve.log" 2>&1) &
SERVE_PID=$!
trap 'kill $SERVE_PID 2>/dev/null || true' EXIT
for i in $(seq 1 30); do curl -fs http://localhost:8123/pack.toml >/dev/null && break; sleep 1; done
curl -fsSL -o packwiz-installer-bootstrap.jar https://github.com/packwiz/packwiz-installer-bootstrap/releases/latest/download/packwiz-installer-bootstrap.jar
for try in 1 2 3 4; do
  java -jar packwiz-installer-bootstrap.jar -g -s server http://localhost:8123/pack.toml && break
  [ "$try" = 4 ] && exit 1; echo "installer failed, retry $try"; sleep $((try*45))
done
if [ -n "$JAR" ]; then rm -f mods/aleksey{shordes,ssurvival}-*.jar; cp "$JAR" "$(dirname "$JAR")"/../../../alekseyssurvival/build/libs/*.jar mods/; fi

echo "eula=true" > eula.txt
cat > server.properties <<PROPS
level-name=world
level-type=${LEVEL_TYPE/:/\\:}
generator-settings=${GEN//:/\\:}
gamemode=creative
difficulty=normal
online-mode=false
spawn-protection=0
server-port=25599
PROPS
mkdir -p world/datapacks
cp -r "$ROOT/saves/$FOLDER/datapacks/test_world" world/datapacks/
echo "== Start server"
echo "-Xmx6G" > user_jvm_args.txt
mkfifo console
exec 3<>console
./run.sh nogui < console > server.log 2>&1 &
PID=$!
for i in $(seq 1 1200); do
  grep -q 'Done (' server.log && break
  kill -0 $PID 2>/dev/null || { tail -100 server.log; echo "server died"; exit 1; }
  sleep 1
done
grep -q 'Done (' server.log || { tail -100 server.log; echo "server did not start in 20 min"; exit 1; }
send() { echo "$*" >&3; sleep 3; }
send "datapack enable \"file/test_world\""
send "function test_world:setup"
if [ "$KEY" = gwcity ]; then
  # The city stands around the nearest den tower. Start 60 blocks off the tower, above the roofs.
  send "locate structure alekseyshordes:den_skyscraper"
  for i in $(seq 1 60); do grep -q 'alekseyshordes:den_skyscraper is at' server.log && break; sleep 2; done
  read -r CX CZ < <(sed -nE 's/.*alekseyshordes:den_skyscraper is at \[(-?[0-9]+), [^,]+, (-?[0-9]+)\].*/\1 \2/p' server.log | head -1)
  [ -n "${CZ:-}" ] || { tail -50 server.log; echo "no city found"; exit 1; }
  echo "== city at $CX $CZ"
  send "data modify storage test_world:gw x set value $((CX - 60))"
  send "data modify storage test_world:gw y set value 175"
  send "data modify storage test_world:gw z set value $((CZ - 60))"
fi
sleep 10
send "save-all flush"
sleep 10
send "stop"
wait $PID || true
grep -E 'ERROR|Unknown|Incorrect' server.log | grep -iv 'Narrator\|realms' | tail -40 || true
grep -E 'Executed|function test_world|Changed the|Set the world spawn' server.log | tail -20 || true

echo "== Package world"
python3 "$ROOT/scripts/test-worlds/fix_level.py" world/level.dat "$NAME"
rm -rf "$OUT/$FOLDER"; mkdir -p "$OUT/$FOLDER"
for f in level.dat region entities poi data serverconfig DIM-1 DIM1 dimensions; do
  [ -e "world/$f" ] && cp -r "world/$f" "$OUT/$FOLDER/"
done
cp server.log "$OUT/$FOLDER-server.log"
find "$OUT/$FOLDER" -type f -empty -delete
du -sh "$OUT/$FOLDER"; find "$OUT/$FOLDER" -type f | head -50
