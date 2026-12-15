"""Turns a dedicated-server level.dat into a singleplayer test world: cheats on, creative, renamed."""
import sys
import nbtlib
from nbtlib.tag import Byte, Int, String

path, name = sys.argv[1], sys.argv[2]
f = nbtlib.load(path)
d = f["Data"]
d["LevelName"] = String(name)
d["allowCommands"] = Byte(1)
d["GameType"] = Int(1)
d.pop("Player", None)
f.save()
print("level.dat:", name, "spawn", int(d["SpawnX"]), int(d["SpawnY"]), int(d["SpawnZ"]),
      "rules", {k: str(v) for k, v in d["GameRules"].items() if k in ("doDaylightCycle", "doMobSpawning", "doWeatherCycle")})
