"""The table of everything you wear, scripts/data/gear.csv: change a number or add a row there, then run
gen-clothes.py (the mod's items), gen-loot-tables.py and gen-balance-recipes.py.

place: head top body pants gloves shoes back, or plate (goes into a body piece with plate = 1). tier: H tier it is good for.
kind: cloth, or armor = police and army gear that replaces the old military sets. slots: inventory slots it opens.
grid: cells of its own, width x height. rifles: rifle slots. melee, shot: percent of the damage it stops, hits and bullets.
wounds: percent of bleeds and infections. lasts: hits. search, speed: percent faster (- = slower). strips: cloth strips it rips into, empty = it does not rip.
covers: body parts, when not the usual ones of its place. shape: backpacks, width height depth top [roll]."""
import csv, os

NUMBERS = ("tier", "slots", "rifles", "plate", "melee", "shot", "wounds", "lasts", "search", "speed", "strips")


def load():
    out = []
    for r in csv.DictReader(open(os.path.join(os.path.dirname(os.path.abspath(__file__)), "data", "gear.csv"))):
        r.update({k: int(r[k] or 0) for k in NUMBERS})
        r["kg"] = float(r["kg"])
        out.append(r)
    return out


GEAR = load()
PLACES = ("head", "top", "body", "pants", "gloves", "shoes", "plate")


def best(place, tier):
    """The armor a player of this tier has there: of the newest tier up to theirs the first in the table. Same rule as Wear.best."""
    rows = [g for g in GEAR if g["kind"] == "armor" and g["place"] == place and g["tier"] <= tier]
    return max(rows, key=lambda g: g["tier"]) if rows else None
