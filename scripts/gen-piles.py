#!/usr/bin/env python3
"""Models and block states of the debris piles (survival mod, world/PileBlock.java): a few boxes each, in Minecraft's own textures.
Run from the repo root: python3 scripts/gen-piles.py"""
import json, os
A = os.path.join(os.path.dirname(os.path.abspath(__file__)), "../custom-mods/alekseyssurvival/src/main/resources/assets/alekseyssurvival")


def box(x, y, z, w, h, d, tex, turn=0, axis="y"):
    """Corner, size, texture, and a turn of -45 to 45 in steps of 22.5 around its middle."""
    def uv(a, b): return [0, 0, min(16, max(1, a)), min(16, max(1, b))]
    e = {"from": [x, y, z], "to": [x + w, y + h, z + d],
         "faces": {f: {"uv": uv(*s), "texture": "#" + tex} for f, s in {"north": (w, h), "south": (w, h), "east": (d, h), "west": (d, h), "up": (w, d), "down": (w, d)}.items()}}
    if turn: e["rotation"] = {"origin": [x + w / 2, y + h / 2, z + d / 2], "axis": axis, "angle": turn}
    return e


PILES = {
    "wood": ({"a": "oak_planks", "b": "spruce_planks", "c": "oak_log"},
             [box(1, 0, 3, 14, 1, 3, "a", 22.5), box(2, 0, 9, 13, 1, 3, "b", -22.5), box(3, 1, 2, 3, 1, 12, "a", -22.5), box(5, 1, 5, 9, 2, 2, "c", 45), box(7, 2, 3, 2, 1, 11, "b", 22.5), box(4, 3, 7, 8, 1, 2, "a", 22.5, "z")]),
    "metal": ({"a": "iron_block", "b": "anvil", "c": "rusted_iron"},
              [box(2, 0, 2, 9, 1, 8, "c", 22.5), box(6, 0, 7, 8, 1, 7, "b", -22.5), box(3, 1, 8, 10, 1, 2, "a", 22.5), box(5, 1, 3, 2, 2, 9, "c", -22.5), box(8, 2, 4, 5, 1, 6, "a", 22.5, "z"), box(10, 1, 10, 3, 3, 3, "b", 45)]),
    "industrial": ({"a": "iron_block", "b": "blast_furnace_side", "c": "copper_block", "d": "polished_deepslate"},
                   [box(2, 0, 3, 7, 4, 6, "b", 22.5), box(9, 0, 8, 5, 3, 5, "d", -22.5), box(3, 0, 11, 11, 1, 1, "c", -22.5), box(10, 0, 2, 2, 2, 7, "c", 22.5), box(4, 4, 5, 3, 1, 3, "a", 22.5), box(10, 3, 9, 3, 1, 3, "a", -22.5)]),
    "rubble": ({"a": "cobblestone", "b": "gravel", "c": "stone"},
               [box(1, 0, 2, 13, 1, 12, "b"), box(3, 1, 4, 6, 3, 5, "a", 22.5), box(8, 1, 7, 5, 2, 5, "c", -22.5), box(4, 1, 10, 4, 2, 3, "c", 45), box(9, 1, 3, 3, 2, 3, "a", 45), box(6, 3, 6, 4, 1, 3, "a", -22.5)]),
    "weapons": ({"a": "green_wool", "b": "black_wool", "c": "anvil"},
                [box(1, 0, 5, 14, 4, 6, "a"), box(2, 4, 6, 12, 1, 4, "a"), box(4, 0, 4.8, 1, 5.2, 6.4, "b"), box(11, 0, 4.8, 1, 5.2, 6.4, "b"), box(5, 5, 7, 6, 1, 1, "b"), box(1.5, 0, 12, 11, 1, 1, "c", 22.5)]),
    "bag": ({"a": "brown_wool", "b": "gray_wool", "c": "barrel_side"},
            [box(3, 0, 4, 9, 5, 7, "a", 22.5), box(4, 5, 5, 7, 1, 5, "a", 22.5), box(6, 2, 2.6, 4, 2, 1.5, "b", 22.5), box(10, 0, 10, 4, 3, 4, "c", -22.5), box(2, 0, 11, 5, 1, 3, "b", 22.5)]),
}
OWN = {"rusted_iron": "exposed_copper"}


def write(path, obj):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w") as f: f.write(json.dumps(obj, separators=(",", ":")) + "\n")


variants = {}
for name, (tex, parts) in PILES.items():
    t = {k: "minecraft:block/" + OWN.get(v, v) for k, v in tex.items()}
    write(f"{A}/models/block/pile_{name}.json", {"parent": "minecraft:block/block", "textures": {"particle": t["a"], **t}, "elements": parts})
    for i, facing in enumerate(("north", "east", "south", "west")):
        variants[f"look={name},facing={facing}"] = {"model": f"alekseyssurvival:block/pile_{name}", **({"y": 90 * i} if i else {})}
write(f"{A}/blockstates/pile.json", {"variants": dict(sorted(variants.items()))})
print(len(PILES), "piles")
