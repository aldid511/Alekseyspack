#!/usr/bin/env python3
"""How big and how heavy every item is: scripts/data/carry.csv -> carry.json in the Survival mod (read by gear/Carry.java).

Usage: python3 scripts/gen-carry.py      after a change in carry.csv, gear.csv or a gun's "weight"
Columns. item: one or more of
  an item id, or the id of a TaCZ gun, round or attachment (tacz:glock_17, tacz:9mm)
  #tag, or a name with * in it (*:*_generator)
  cloth:<place> or armor:<place>: those rows of gear.csv
size: width x height in cells of a rig or backpack, empty = 1x1. kg: of one item. stack: most of them in one place of a bag, empty = a normal stack.
Each column by itself: the first row that has one counts, ids before tags and names, then from top to bottom (so a shiv
needs its 1x1, or it would be as long as #minecraft:swords). An item with no kg
anywhere is weighed by kind in Carry.java. Guns weigh what their TaCZ file says (kubejs/data/tacz/data/guns).

To try a number without a build: config/alekseyssurvival-carry.json, {"tacz:uzi": {"size": "3x2", "kg": 3}, "#c:ingots": {"kg": 0.2}}."""
import csv, glob, json, os, re

from gear import GEAR

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..")
OUT = os.path.join(ROOT, "custom-mods/alekseyssurvival/src/main/resources/data/alekseyssurvival/carry.json")

rules = {}
for r in csv.DictReader(open(os.path.join(ROOT, "scripts/data/carry.csv"))):
    if r["item"].startswith("# "): continue
    rule = {**({"size": r["size"]} if r["size"] else {}), **({"kg": float(r["kg"])} if r["kg"] else {}), **({"stack": int(r["stack"])} if r["stack"] else {})}
    assert not r["size"] or re.fullmatch(r"[1-9]x[1-9]", r["size"]), r
    for name in r["item"].split():
        kind, _, place = name.partition(":")
        ids = [f'alekseyssurvival:{g["id"]}' for g in GEAR if g["kind"] == kind and g["place"] == place] if kind in ("cloth", "armor") else [name]
        assert ids, f"nothing is {name}"
        for i in ids: rules[i] = {**rules.get(i, {}), **rule}
for path in sorted(glob.glob(os.path.join(ROOT, "kubejs/data/tacz/data/guns/*_data.json"))):
    gun = "tacz:" + os.path.basename(path)[:-len("_data.json")]
    kg = float(re.search(r'^  "weight"\s*:\s*([\d.]+)', open(path).read(), re.M)[1])   # the files carry comments
    rules[gun] = {"kg": kg, **rules.get(gun, {})}

general = lambda name: name.startswith("#") or "*" in name
with open(OUT, "w") as f:
    f.write("{\n" + ",\n".join(f"  {json.dumps(k)}: {json.dumps(rules[k])}" for k in sorted(rules, key=general) if rules[k]) + "\n}\n")
print(f"{len(rules)} rules")
