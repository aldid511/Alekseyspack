#!/usr/bin/env bash
# Generates a pack's ready-made test world by running the real pack on a headless NeoForge server,
# so the world is made by the mods' own code (Skyblock Builder island, superflat arena, ...).
# Usage: scripts/test-worlds/gen.sh <horde|tech> <out-dir>   (used by .github/workflows/test-worlds.yml)
# Needs: java 21, packwiz on PATH, python3 with nbtlib, curl.
set -euo pipefail
PACK="$1"; OUT="$(realpath -m "$2")"
KEY="$PACK"; [ "$PACK" = gwcity ] && PACK=horde   # gwcity = Gravewarden city world, built from the horde pack
ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
case "$KEY" in
  gwcity) FOLDER=GravewardenCity; NAME="Gravewarden City Assault"
         LEVEL_TYPE="minecraft:flat"; GEN='{"layers":[{"block":"minecraft:bedrock","height":1},{"block":"minecraft:stone","height":3},{"block":"minecraft:grass_block","height":1}],"biome":"minecraft:plains","features":false,"lakes":false,"structure_overrides":[]}' ;;
  horde) FOLDER=HordeTest; NAME="Horde Test"
         LEVEL_TYPE="minecraft:flat"
         GEN='{"layers":[{"block":"minecraft:bedrock","height":1},{"block":"minecraft:dirt","height":2},{"block":"minecraft:grass_block","height":1}],"biome":"minecraft:plains","features":false,"lakes":false,"structure_overrides":[]}' ;;
  tech)  FOLDER=TechTest; NAME="Tech Test"
         LEVEL_TYPE="skyblockbuilder:skyblock"; GEN='' ;;
  *) echo "unknown pack $PACK"; exit 1 ;;
esac
NEO="$(grep '^neoforge' "$ROOT/packs/$PACK/pack.toml" | cut -d'"' -f2)"
SRV="${RUNNER_TEMP:-/tmp}/testworld-$KEY"
rm -rf "$SRV"; mkdir -p "$SRV"; cd "$SRV"

echo "== NeoForge $NEO server"
curl -fsSL -o installer.jar "https://maven.neoforged.net/releases/net/neoforged/neoforge/$NEO/neoforge-$NEO-installer.jar"
java -jar installer.jar --installServer > installer.log 2>&1 || { tail -50 installer.log; exit 1; }

echo "== Pack files (server side)"
(cd "$ROOT/packs/$PACK" && packwiz serve --port 8123 > "$SRV/serve.log" 2>&1 &)
for i in $(seq 1 30); do curl -fs http://localhost:8123/pack.toml >/dev/null && break; sleep 1; done
curl -fsSL -o packwiz-installer-bootstrap.jar https://github.com/packwiz/packwiz-installer-bootstrap/releases/latest/download/packwiz-installer-bootstrap.jar
for try in 1 2 3 4; do   # api.github.com rate-limits the installer download now and then (HTTP 403): retry
  java -jar packwiz-installer-bootstrap.jar -g -s server http://localhost:8123/pack.toml && break
  [ "$try" = 4 ] && exit 1; echo "installer failed, retry $try"; sleep $((try*45))
done
rm -rf saves   # the pack's own copy of the test world; we are making it fresh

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
cp -r "$ROOT/packs/$PACK/saves/$FOLDER/datapacks/test_world" world/datapacks/
if [ "$KEY" = gwcity ]; then
  # This world only: pick the always-a-big-city profile (packs/horde/config/lostcities/profiles/gwcity.json).
  # It is saved into the world's serverconfig, so the pack's sparse "horde" profile does not apply here.
  mkdir -p world/serverconfig
  printf '[profiles]\n\tselectedProfile = "gwcity"\n' > world/serverconfig/lostcities-server.toml
fi

if [ "$KEY" = gwcity ]; then
  # Debug aid: dump the Lost Cities built-in profiles so we can see the real keys (jar cannot be fetched from the cloud session).
  LCJ="$(ls mods/lostcities*.jar | head -1)"; LCI="$OUT/$FOLDER-lcprofiles-server.log"; mkdir -p "$OUT"
  unzip -Z1 "$LCJ" > lc-files.txt || true
  { echo "== data files"; grep -E '^data/' lc-files.txt | grep -v -E '/(buildings|parts|palettes|multibuildings|styles|citystyles|stuff|variants|conditions|lootTables|loot_table|worldstyles)/' | head -80
    for f in $(grep -E '^data/.*(profile|dimension|worldgen).*\.json$' lc-files.txt | head -12); do echo "=== $f"; unzip -p "$LCJ" "$f" | head -c 3000; echo; done; } > "$LCI" 2>&1 || true
fi
if [ "$KEY" = gwcity ]; then
  # Lost Cities only builds cities in its own dimension, and that dimension takes its profile from
  # config/lostcities/common.toml (dimensionsWithProfiles, default biosphere), NOT from selectedProfile.
  # Boot once so the mod writes that file, then point the dimension at our always-a-city profile.
  echo "-Xmx6G" > user_jvm_args.txt
  printf 'stop\n' | ./run.sh nogui > first-boot.log 2>&1 || true
  sed -i 's#lostcities:lostcity=[A-Za-z0-9_]*#lostcities:lostcity=gwcity#' config/lostcities/common.toml
  grep -n dimensionsWithProfiles config/lostcities/common.toml > "$OUT/$FOLDER-common-server.log" || echo "no common.toml line" > "$OUT/$FOLDER-common-server.log"
  rm -rf world
  mkdir -p world/datapacks world/serverconfig
  cp -r "$ROOT/packs/$PACK/saves/$FOLDER/datapacks/test_world" world/datapacks/
  printf '[profiles]\n\tselectedProfile = "gwcity"\n' > world/serverconfig/lostcities-server.toml
fi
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
  # Pre-generate the city with Chunky (in the pack), and wait for it, before placing anything.
  # Fallback if Chunky is missing: forceload is asynchronous, so just wait a while.
  if ls mods | grep -qi chunky; then
    send "chunky world lostcities:lostcity"
    send "chunky center 0 0"
    send "chunky radius 128"
    send "chunky start"
    for i in $(seq 1 300); do grep -qi 'task finished\|Task .* finished' server.log && break; sleep 2; done
    echo "== chunky done"; grep -i chunky server.log | tail -5
  else
    sleep 150
  fi
  send "function test_world:build"
  for i in $(seq 1 300); do grep -q 'gw-setup-done' server.log && break; sleep 2; done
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
find "$OUT/$FOLDER" -type f -empty -delete  # empty files hang packwiz-installer; the game recreates them
du -sh "$OUT/$FOLDER"; find "$OUT/$FOLDER" -type f | head -50
