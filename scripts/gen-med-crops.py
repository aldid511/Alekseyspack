#!/usr/bin/env python3
"""Generates the medicine crop assets (textures, models, blockstates, loot tables, lang lines are hand-kept in en_us.json).
Output: custom-mods/alekseyshordes/src/main/resources/{assets,data}/alekseyshordes/... Re-run after editing CROPS."""
import json, os
from PIL import Image, ImageDraw

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "custom-mods", "alekseyshordes", "src", "main", "resources")
A = os.path.join(ROOT, "assets", "alekseyshordes")
D = os.path.join(ROOT, "data", "alekseyshordes")
# id, leaf colour, produce colour
CROPS = [("cotton", (70, 140, 60), (245, 245, 245)), ("yarrow", (80, 150, 70), (240, 230, 130)),
         ("aloe", (60, 150, 100), (110, 200, 120)), ("garlic", (90, 160, 70), (235, 225, 205)),
         ("medicinal_poppy", (80, 140, 80), (200, 40, 50)), ("tobacco", (70, 130, 50), (150, 110, 50))]
MAP = [0, 0, 1, 1, 2, 2, 2, 3]  # age -> stage texture


def keep(img, path):
    """Save a placeholder texture unless real art (scripts/gen-gritty-art.py) is already there."""
    if not os.path.exists(path): img.save(path)


def mk(*p):
    path = os.path.join(*p)
    os.makedirs(os.path.dirname(path), exist_ok=True)
    return path


def dump(obj, *p):
    with open(mk(*p), "w") as f:
        json.dump(obj, f, indent=2)


for cid, leaf, prod in CROPS:
    for stage, height in enumerate((4, 7, 11, 14)):
        im = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
        d = ImageDraw.Draw(im)
        for x in (3, 8, 12):  # three stalks
            d.rectangle([x, 15 - height, x + 1, 15], fill=leaf + (255,))
            if stage == 3:
                d.rectangle([x - 1, 14 - height, x + 2, 16 - height], fill=prod + (255,))
        keep(im, mk(A, "textures", "block", f"{cid}_s{stage}.png"))
        dump({"parent": "minecraft:block/crop", "textures": {"crop": f"alekseyshordes:block/{cid}_s{stage}"}}, A, "models", "block", f"{cid}_s{stage}.json")
    dump({"variants": {f"age={a}": {"model": f"alekseyshordes:block/{cid}_s{MAP[a]}"} for a in range(8)}}, A, "blockstates", f"{cid}_crop.json")
    # seed item and produce item
    seed = Image.new("RGBA", (16, 16), (0, 0, 0, 0)); sd = ImageDraw.Draw(seed)
    for x, y in ((5, 6), (9, 5), (7, 10), (11, 9)):
        sd.rectangle([x, y, x + 1, y + 1], fill=prod + (255,))
    keep(seed, mk(A, "textures", "item", f"{cid}_seeds.png"))
    pr = Image.new("RGBA", (16, 16), (0, 0, 0, 0)); pd = ImageDraw.Draw(pr)
    pd.ellipse([4, 4, 12, 12], fill=prod + (255,)); pd.rectangle([7, 2, 8, 5], fill=leaf + (255,))
    keep(pr, mk(A, "textures", "item", f"{cid}.png"))
    for it in (f"{cid}_seeds", cid):
        dump({"parent": "minecraft:item/generated", "textures": {"layer0": f"alekseyshordes:item/{it}"}}, A, "models", "item", f"{it}.json")
    dump({"type": "minecraft:block", "pools": [
        {"rolls": 1, "entries": [{"type": "minecraft:item", "name": f"alekseyshordes:{cid}_seeds"}]},
        {"rolls": 1, "conditions": [{"condition": "minecraft:block_state_property", "block": f"alekseyshordes:{cid}_crop", "properties": {"age": "7"}}],
         "entries": [{"type": "minecraft:item", "name": f"alekseyshordes:{cid}", "functions": [{"function": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": 1, "max": 3}}]}]}]},
         D, "loot_table", "blocks", f"{cid}_crop.json")

# hand-craft recipes into Triage meds (early game); tobacco feeds cigarettes
def shapeless(name, ings, result, count=1):
    dump({"type": "minecraft:crafting_shapeless", "category": "misc",
          "ingredients": [{"item": i} for i in ings], "result": {"id": result, "count": count}}, D, "recipe", f"{name}.json")

shapeless("bandage_from_cotton", ["alekseyshordes:cotton"] * 3, "triage:bandage")
shapeless("antiseptic_from_garlic", ["alekseyshordes:garlic", "alekseyshordes:garlic", "minecraft:glass_bottle"], "triage:antiseptic")
shapeless("painkillers_from_herbs", ["alekseyshordes:yarrow", "alekseyshordes:medicinal_poppy", "minecraft:paper"], "triage:painkillers", 2)
shapeless("burn_salve_from_aloe", ["alekseyshordes:aloe", "alekseyshordes:aloe", "minecraft:bowl"], "triage:burn_salve")
shapeless("cigarette", ["minecraft:paper", "alekseyshordes:tobacco"], "alekseyshordes:cigarette", 2)
print("medicine crop assets written")
