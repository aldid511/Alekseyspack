#!/usr/bin/env bash
# Rolls every loot pool a few thousand times with the game's own roller and prints what it is worth.
# Usage: tools/loot/report.sh [danger 0-3, also prints every single container]. Needs java 21 and curl.
set -euo pipefail
cd "$(dirname "$0")/../.."
T="${TMPDIR:-/tmp}/loot-report"; mkdir -p "$T/out"
[ -f "$T/gson.jar" ] || curl -fsSL -o "$T/gson.jar" https://repo1.maven.org/maven2/com/google/code/gson/gson/2.10.1/gson-2.10.1.jar
M=custom-mods/alekseyshordes/src/main
javac -d "$T/out" -cp "$T/gson.jar" "$M/java/dev/aleksey/hordes/loot/LootRoller.java" tools/loot/Report.java
java -cp "$T/out:$T/gson.jar" Report "$M/resources/data/alekseyshordes/scavenge" "$@"
