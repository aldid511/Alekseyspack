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
         ("medicinal_poppy", (80, 140, 80), (200, 40, 50)), ("tobacco", (70, 130, 50), (150, 110, 50)),
         ("sage", (120, 140, 110), (130, 110, 170))]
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
        dump({"parent": "minecraft:block/crop", "render_type": "minecraft:cutout", "textures": {"crop": f"alekseyshordes:block/{cid}_s{stage}"}}, A, "models", "block", f"{cid}_s{stage}.json")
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

# Bred strains: child, parent, parent, the wild crop it looks like. Produce is an item; the plant only exists on AgriCraft
# crop sticks (no seeds listed, so the only way to get one is cross-breeding).
STRAINS = [("long_staple_cotton", "alekseyshordes:cotton", "minecraft:wheat", "cotton"),
           ("surgical_cotton", "alekseyshordes:long_staple_cotton", "alekseyshordes:aloe", "cotton"),
           ("healing_yarrow", "alekseyshordes:yarrow", "alekseyshordes:aloe", "yarrow"),
           ("regenerative_aloe", "alekseyshordes:healing_yarrow", "minecraft:sweet_berries", "aloe"),
           ("wolfsbane", "alekseyshordes:sage", "alekseyshordes:medicinal_poppy", "sage"),
           ("valerian", "alekseyshordes:yarrow", "alekseyshordes:sage", "yarrow"),
           ("opiate_poppy", "alekseyshordes:medicinal_poppy", "alekseyshordes:tobacco", "medicinal_poppy"),
           ("cured_tobacco", "alekseyshordes:tobacco", "minecraft:wheat", "tobacco")]
TIER3 = {"surgical_cotton", "regenerative_aloe", "opiate_poppy"}


def plant(cid, seeds, growth):
    """AgriCraft plant with wheat's soil needs, so one farm suits every medicine crop."""
    dump({"cloneable": True, "growth_bonus": 0.025, "growth_chance": growth, "harvest_stage": 4, "mods": [],
          "products": [{"chance": 0.95, "item": f"alekseyshordes:{cid}", "max": 3, "min": 1, "required": True}],
          "requirement": {"light_tolerance_factor": 0.5, "max_light": 16, "min_light": 10, "seasons": ["spring", "summer", "autumn"],
                          "soil_acidity": {"type": "equal", "tolerance_factor": 0.2, "value": "slightly_acidic"},
                          "soil_humidity": {"type": "equal", "tolerance_factor": 0.15, "value": "wet"},
                          "soil_nutrients": {"type": "equal_or_higher", "tolerance_factor": 0.1, "value": "high"}},
          "seeds": [{"grass_drop_chance": 0.0, "item": s, "override_planting": False, "seed_drop_bonus": 0.0, "seed_drop_chance": 1.0} for s in seeds],
          "spread_chance": 0.1, "stages": [2, 4, 6, 8, 10, 12, 14, 16]}, D, "agricraft", "plants", f"{cid}.json")
    for a in range(8):
        dump({"parent": "agricraft:crop/crop_hash", "textures": {"crop": f"alekseyshordes:block/{cid}_s{MAP[a]}"}},
             A, "models", "crop", f"{cid}_stage{a}.json")
    dump({"parent": "minecraft:item/generated", "textures": {"layer0": f"alekseyshordes:item/{cid}_seeds"}}, A, "models", "seed", f"{cid}.json")


for cid, _, _ in CROPS: plant(cid, [f"alekseyshordes:{cid}_seeds"], 0.75)
for cid, p1, p2, _ in STRAINS:
    plant(cid, [], 0.5 if cid in TIER3 else 0.65)
    dump({"chance": 0.25 if cid in TIER3 else 0.5, "child": f"alekseyshordes:{cid}", "parent1": p1, "parent2": p2}, D, "agricraft", "mutations", f"{cid}.json")
    dump({"parent": "minecraft:item/generated", "textures": {"layer0": f"alekseyshordes:item/{cid}"}}, A, "models", "item", f"{cid}.json")
# Structure farm beds (crops/GardenCrop.java): a wild strain is one ripe plant giving produce and no seeds; garden_crop
# is the marker a design places, turned into a real crop when the bed loads.
for cid, _, _, _ in STRAINS:
    dump({"parent": "minecraft:block/crop", "render_type": "minecraft:cutout", "textures": {"crop": f"alekseyshordes:block/{cid}_s3"}}, A, "models", "block", f"{cid}_s3.json")
    dump({"variants": {"": {"model": f"alekseyshordes:block/{cid}_s3"}}}, A, "blockstates", f"{cid}_crop.json")
    dump({"type": "minecraft:block", "pools": [{"rolls": 1, "entries": [{"type": "minecraft:item", "name": f"alekseyshordes:{cid}",
          "functions": [{"function": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": 1, "max": 3}}]}]}]},
         D, "loot_table", "blocks", f"{cid}_crop.json")
dump({"variants": {"": {"model": "alekseyshordes:block/cotton_s3"}}}, A, "blockstates", "garden_crop.json")
# farmland under any of these stays farmland
dump({"values": [f"alekseyshordes:{c[0]}_crop" for c in CROPS + STRAINS] + ["alekseyshordes:garden_crop"]},
     ROOT, "data", "minecraft", "tags", "block", "maintains_farmland.json")
print("medicine crop assets written (recipes: scripts/gen-med-recipes.py; textures: scripts/gen-gritty-art.py)")
