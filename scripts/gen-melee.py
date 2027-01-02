#!/usr/bin/env python3
"""Our melee weapons: icons, item models, names, recipes and tags. The rows are melee/Weapon.java, the numbers config/alekseyshordes-melee.toml.

Usage: python3 scripts/gen-melee.py [folder with <weapon>.png, 32x32]    the folder is only needed to bring in new pictures
New weapon: a row in Weapon.java, its recipe in RECIPES, run this with the folder. Costs follow the tiers in balancing.md: nothing of a later tier."""
import json, os, re, shutil, sys

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "custom-mods", "alekseyshordes", "src", "main")
RES = os.path.join(ROOT, "resources")
ASSETS, DATA = os.path.join(RES, "assets", "alekseyshordes"), os.path.join(RES, "data", "alekseyshordes")
ART = sys.argv[1] if len(sys.argv) > 1 else None
AH = "alekseyshordes:"

KEY = {"S": "#c:rods/wooden", "P": "#minecraft:planks", "L": "#minecraft:logs", "F": "minecraft:flint", "W": "minecraft:string", "I": "#c:ingots/iron", "N": "#c:nuggets/iron",
       "C": "#c:ingots/copper", "H": "#c:leathers", "B": "#c:ingots/brass", "T": "#c:ingots/steel", "K": "#c:storage_blocks/steel", "R": "#c:dyes/red", "A": "mekanism:alloy_infused",
       "b": AH + "baseball_bat", "s": AH + "sword"}
RECIPES = {
    "shiv": ["F", "W", "S"], "kitchen_knife": [" I", "P "], "combat_knife": ["T", "T", "H"],
    "machete": [" I", " I", "H "], "sword": ["  T", " T ", "SH "], "katana": [" A ", "AsA", " W "],
    "baseball_bat": ["P", "P", "L"], "lead_pipe": ["CC", "C ", "C "], "nail_bat": ["NNN", "NbN"], "pipe_wrench": ["I I", " I ", " I "],
    "crowbar": ["II", "I ", "I "], "police_baton": ["B", "B", "H"],
    "fire_axe": ["IIR", "IS ", "BS "], "sledgehammer": ["K", "S", "S"],
    "sharpened_pole": ["F  ", " S ", "  S"], "pitchfork": ["III", " S ", " S "],
}
WOODEN = {"baseball_bat", "nail_bat", "sharpened_pole"}


def write(path, obj):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w") as f:
        json.dump(obj, f, indent=2, ensure_ascii=False)
        f.write("\n")


WEAPONS = [m.lower() for m in re.findall(r"^    ([A-Z][A-Z_]*)\(Family\.", open(os.path.join(ROOT, "java/dev/aleksey/hordes/melee/Weapon.java")).read(), re.M)]
assert set(WEAPONS) == set(RECIPES), set(WEAPONS) ^ set(RECIPES)

for w in WEAPONS:
    write(f"{ASSETS}/models/item/{w}.json", {"parent": "minecraft:item/handheld", "textures": {"layer0": f"{AH}item/{w}"}})
    if ART: shutil.copyfile(f"{ART}/{w}.png", f"{ASSETS}/textures/item/{w}.png")
    rows = RECIPES[w]
    key = {c: ({"tag": KEY[c][1:]} if KEY[c][0] == "#" else {"item": KEY[c]}) for c in sorted(set("".join(rows)) - {" "})}
    write(f"{DATA}/recipe/{w}.json", {"type": "minecraft:crafting_shaped", "category": "equipment", "pattern": rows, "key": key, "result": {"id": AH + w}})

lang_file = f"{ASSETS}/lang/en_us.json"
lang = json.load(open(lang_file))
for w in WEAPONS: lang[f"item.alekseyshordes.{w}"] = w.replace("_", " ").capitalize()
T = "tooltip.alekseyshordes.melee."
lang.update({
    T + "held": "Hold the attack button for a stronger swing",
    T + "stun": "Stuns: %s s, held %s s",
    T + "two_hands": "Needs two good arms",
    T + "pry": "Opens locked containers and doors quickly",
    "message.alekseyshordes.melee.two_hands": "You need two good arms for this",
})
write(lang_file, lang)

ids = [AH + w for w in WEAPONS]
for tag in ("weapon", "sharp_weapon", "durability", "fire_aspect"): write(f"{RES}/data/minecraft/tags/item/enchantable/{tag}.json", {"values": ids})
write(f"{RES}/data/c/tags/item/tools/melee_weapon.json", {"values": ids})
write(f"{DATA}/tags/block/pryable.json", {"values": ["minecraft:iron_door", "minecraft:iron_trapdoor", "minecraft:iron_bars", "#minecraft:wooden_doors", "#minecraft:wooden_trapdoors", "#minecraft:planks", "#minecraft:wooden_slabs", "#minecraft:wooden_fences", "minecraft:chain"]})
write(f"{DATA}/tags/block/spear_passes.json", {"values": ["minecraft:iron_bars", "minecraft:chain", "minecraft:ladder", "#minecraft:fences", "#minecraft:fence_gates", "#minecraft:trapdoors"]})
print(len(WEAPONS), "weapons")
