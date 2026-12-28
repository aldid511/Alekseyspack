#!/usr/bin/env bash
# Boots a server with only our mod and draws its land with /hordemap. Usage: scripts/worldmap/run.sh [seed ...]; the seed "atlanta" is the fixed map, "places-town" draws towns (see PLACES in draw.py), "roads-1-4" drives the first quarter of its roads
# Numbers go to the output; so do the pictures, as text between PNG lines (scripts/worldmap/fetch.py turns them back).
set -euo pipefail
HERE="$(cd "$(dirname "$0")" && pwd)"
cd "$HERE/../../custom-mods/alekseyshordes"
[ $# -gt 0 ] || set -- 4242 777
./gradlew build --console=plain | tail -5
mkdir -p run; echo "eula=true" > run/eula.txt
for seed in "$@"; do
  rm -rf run/world run/hordemap-*.png
  TYPE='alekseyshordes\:random_land'; [[ "$seed" != atlanta && "$seed" != roads-* && "$seed" != places-* ]] || TYPE='alekseyshordes\:atlanta'
  printf 'level-type=%s\nlevel-seed=%s\nonline-mode=false\nenable-rcon=true\nrcon.password=smoke\nrcon.port=25575\nmax-tick-time=-1\nview-distance=6\nspawn-protection=0\n' "$TYPE" "$seed" > run/server.properties
  ./gradlew runServer --console=plain > "run/server-$seed.log" 2>&1 &
  GRADLE=$!
  python3 "$HERE/draw.py" "$seed" "run/server-$seed.log" run || { tail -80 "run/server-$seed.log"; exit 1; }
  sleep 5; pkill -P $GRADLE 2>/dev/null || true; kill $GRADLE 2>/dev/null || true # the game can hang on its way out
  ./gradlew --stop > /dev/null; pkill -f 'run/world|DevLaunch' || true; sleep 2
done
