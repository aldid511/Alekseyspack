#!/usr/bin/env python3
"""Clothes, armor and bags of the Survival mod: gear.json (what the mod reads), icons, item models, names, worn looks, what
each work bag takes, sizes and weights. Every number is in scripts/data/gear.csv (columns: scripts/gear.py); gear/WorkBag.java has the work bags.

Usage: python3 scripts/gen-clothes.py [art-bank INPUT folder]    the folder is only needed to bring in new pictures
New piece: a row in gear.csv and a look in WORN, run this, then gen-loot-tables.py and gen-balance-recipes.py. Without a
picture in the art bank it gets a plain colored icon; a better one later replaces textures/item/<id>.png under the same name."""
import json, os, re, shutil, sys
import numpy as np
from PIL import Image

from gear import GEAR

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "custom-mods", "alekseyssurvival", "src", "main")
RES = os.path.join(ROOT, "resources")
ASSETS, DATA = os.path.join(RES, "assets", "alekseyssurvival"), os.path.join(RES, "data", "alekseyssurvival")
ART = sys.argv[1] if len(sys.argv) > 1 else None

NAMES = {"t_shirt": "T-shirt"}


def rows(file):
    """The names of an enum's rows."""
    return [m.lower() for m in re.findall(r"^    ([A-Z][A-Z_]*)\(", open(os.path.join(ROOT, "java/dev/aleksey/survival/gear", file)).read(), re.M)]


def write(path, obj):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w") as f:
        json.dump(obj, f, indent=2, ensure_ascii=False)
        f.write("\n")


CLOTHES = [g["id"] for g in GEAR]


def row(g):
    """One piece as the mod reads it; what is 0 is left out."""
    out = {"place": g["place"], "armor": int(g["kind"] == "armor"), "kg": g["kg"], **{k: g[k] for k in ("tier", "slots", "rifles", "plate", "melee", "shot", "wounds", "lasts", "search", "speed", "strips")}}
    if g["grid"]: out["width"], out["height"] = map(int, g["grid"].split("x"))
    if g["covers"]: out["covers"] = g["covers"]
    if g["shape"]:
        n = g["shape"].split()
        out["shape"] = {**dict(zip(("w", "h", "d", "top"), map(int, n))), "roll": n[-1] == "roll"}
    return {k: v for k, v in out.items() if v != 0 or k == "kg"}


with open(f"{DATA}/gear.json", "w") as f:
    f.write("{\n" + ",\n".join(f'  "{g["id"]}": {json.dumps(row(g))}' for g in GEAR) + "\n}\n")
BAGS = [b + "_bag" for b in rows("WorkBag.java")]

for item in CLOTHES + BAGS:
    write(f"{ASSETS}/models/item/{item}.json", {"parent": "minecraft:item/generated", "textures": {"layer0": f"alekseyssurvival:item/{item}"}})
    if ART:
        src = next(p for p in (f"{ART}/03-clothing-icons/out/{item}.png", f"{ART}/10-herbs-and-bags/out/{item}.png") if os.path.exists(p))
        shutil.copyfile(src, f"{ASSETS}/textures/item/{item}.png")

lang_file = f"{ASSETS}/lang/en_us.json"
lang = json.load(open(lang_file))
for item in CLOTHES + BAGS: lang[f"item.alekseyssurvival.{item}"] = NAMES.get(item, item.replace("_", " ").capitalize())
lang["item.alekseyssurvival.builders_bag"] = "Builder's bag"
P, T = "alekseyssurvival.place.", "tooltip.alekseyssurvival."
lang.update({
    "itemGroup.alekseyssurvival.gear": "Clothes, armor and bags",
    P + "head": "Head", P + "top": "Top", P + "body": "Rig or armor", P + "pants": "Pants", P + "gloves": "Gloves", P + "shoes": "Shoes", P + "back": "Backpack",
    T + "wear.worn": "Worn: %s",
    T + "wear.slots": "Opens %s inventory slots",
    T + "wear.grid": "Room: %s (%s x %s)",
    T + "wear.rifles": "Rifle slots: %s",
    T + "wear.stops": "Stops %s%% of the damage and %s%% of bleeds and infection",
    T + "wear.stops_shots": "Stops %s%% of bullets, things thrown and blasts",
    T + "wear.plate": "Armor plate: %s",
    T + "wear.no_plate": "none",
    T + "wear.goes_in_carrier": "Goes into a plate carrier: right-click while you wear one",
    T + "wear.broken": "Broken: swap it for another plate",
    "message.alekseyssurvival.no_carrier": "Put on a plate carrier first",
    "message.alekseyssurvival.plate_broken": "Your armor plate broke",
    "menu.alekseyssurvival.insert_plate": "Into the carrier",
    "menu.alekseyssurvival.take_plate": "Take the plate out",
    T + "wear.search": "Search %s%% faster",
    T + "wear.faster": "%s%% faster on your feet",
    T + "wear.slower": "%s%% slower on your feet",
    T + "wear.inside": "Holds %s stacks",
    T + "wear.worn_out": "Worn out: no protection until it is mended",
    T + "wear.rips": "Rips into %s cloth strips",
    "menu.alekseyssurvival.rip": "Rip into cloth strips",
    "item.alekseyssurvival.cloth_strip": "Cloth strip",
    T + "wear.kg": "%s kg",
    T + "tool_bag": "For wrenches, hammers, pickaxes and other tools. No weapons.",
    T + "ore_bag": "For raw ore, coal, gems, dust and scrap.",
    T + "block_bag": "For dirt, sand, gravel, stone and other fill.",
    T + "builders_bag": "For planks, bricks, concrete, glass, stairs, slabs, doors and lights.",
    T + "electronics_bag": "For redstone, circuits, wires, pipes, gears and machine parts.",
    T + "bag.room": "Room for %s stacks, %s in use. What you pick up goes in here first.",
    T + "bag.builds": "Builds straight from the bag. Sneak and right-click the air to change the block.",
    "message.alekseyssurvival.building_with": "Building with: %s",
    "key.alekseyssurvival.drop_pack": "Drop backpack",
    "screen.alekseyssurvival.crafting": "Crafting",
    "screen.alekseyssurvival.load.light": "%s kg",
    "screen.alekseyssurvival.load.medium": "%s kg, a bit slow",
    "screen.alekseyssurvival.load.heavy": "%s kg, heavy",
    "screen.alekseyssurvival.load.overloaded": "%s kg, too heavy",
})
write(lang_file, lang)

write(f"{ASSETS}/models/item/cloth_strip.json", {"parent": "minecraft:item/generated", "textures": {"layer0": "alekseyssurvival:item/cloth_strip"}})
if not os.path.exists(f"{ASSETS}/textures/item/cloth_strip.png"):     # a cheap one until it is drawn: two crossed rags
    im = np.zeros((32, 32, 4), np.uint8); rnd = np.random.default_rng(4)
    for slope, c in ((1, (150, 140, 122)), (-1, (186, 176, 156))):
        for x in range(4, 28):
            mid = 16 + slope * (x - 16) * .6 + 1.5 * np.sin(x / 3)
            for y in range(int(mid) - 4, int(mid) + 4):
                edge = y in (int(mid) - 4, int(mid) + 3) or x in (4, 27)
                if edge and x in (4, 27) and rnd.random() < .4: continue
                im[y, x] = (*[int(v * (.45 if edge else rnd.uniform(.88, 1.08))) for v in c], 255)
    Image.fromarray(im).save(f"{ASSETS}/textures/item/cloth_strip.png")

# What each work bag takes: tags first, so other mods' things of the kind come along.
TAKES = {
    "tool_bag": "#minecraft:pickaxes #minecraft:shovels #minecraft:hoes #c:tools/wrench #c:tools/shear #c:tools/brush #c:tools/igniter #c:tools/fishing_rod "
                "create:wrench create:goggles create:super_glue create:hand_crank immersiveengineering:hammer immersiveengineering:wirecutter "
                "immersiveengineering:screwdriver immersiveengineering:voltmeter immersiveengineering:drill immersiveengineering:toolbox mekanism:configurator mekanism:network_reader "
                "mekanism:configuration_card mekanism:gauge_dropper mekanism:meka_tool mekanism:atomic_disassembler ae2:certus_quartz_wrench ae2:nether_quartz_wrench ae2:network_tool "
                "ae2:memory_card minecraft:shears minecraft:flint_and_steel minecraft:brush minecraft:compass minecraft:spyglass minecraft:lead minecraft:bucket "
                "alekseyshordes:gun_repair_kit alekseyshordes:wall_repair_kit",
    "ore_bag": "#c:raw_materials #c:gems #c:dusts #c:nuggets #c:ores #minecraft:coals #alekseyssurvival:scrap minecraft:flint minecraft:clay_ball minecraft:ancient_debris",
    "block_bag": "#minecraft:dirt #minecraft:sand #c:gravels #c:sands #c:stones #c:cobblestones #minecraft:base_stone_overworld #minecraft:base_stone_nether "
                 "#minecraft:terracotta #c:netherracks minecraft:clay minecraft:mud minecraft:packed_mud minecraft:snow_block minecraft:gravel",
    "builders_bag": "#minecraft:planks #minecraft:logs #minecraft:stairs #minecraft:slabs #minecraft:walls #minecraft:fences #minecraft:fence_gates #minecraft:doors "
                    "#minecraft:trapdoors #minecraft:wool #minecraft:wool_carpets #minecraft:beds #minecraft:candles #minecraft:all_signs #minecraft:stone_bricks "
                    "#c:glass_blocks #c:glass_panes #c:concretes #c:glazed_terracottas #c:storage_blocks minecraft:ladder minecraft:torch minecraft:lantern minecraft:soul_lantern "
                    "minecraft:bricks minecraft:scaffolding minecraft:iron_bars minecraft:chain minecraft:smooth_stone minecraft:chest minecraft:barrel minecraft:glowstone "
                    "minecraft:sea_lantern minecraft:redstone_lamp #alekseyshordes:refractory",
    "electronics_bag": "#c:dusts/redstone #c:gears #c:wires #c:rods #c:plates #c:circuits #mekanism:alloys ae2:cable_anchor create:cogwheel create:large_cogwheel create:shaft create:gearbox "
                       "create:belt_connector create:electron_tube create:precision_mechanism create:andesite_alloy create:mechanical_piston create:fluid_pipe create:mechanical_pump "
                       "create:andesite_casing create:brass_casing create:copper_casing immersiveengineering:component_iron immersiveengineering:component_steel "
                       "immersiveengineering:component_electronic immersiveengineering:component_electronic_adv immersiveengineering:wirecoil_copper immersiveengineering:wirecoil_electrum "
                       "immersiveengineering:wirecoil_steel mekanism:basic_universal_cable mekanism:basic_mechanical_pipe mekanism:basic_logistical_transporter mekanism:steel_casing "
                       "minecraft:repeater minecraft:comparator minecraft:observer minecraft:piston minecraft:sticky_piston minecraft:hopper minecraft:lever minecraft:tripwire_hook "
                       "minecraft:daylight_detector minecraft:rail minecraft:powered_rail #minecraft:buttons",
}
for bag, takes in TAKES.items():
    write(f"{DATA}/tags/item/bag/{bag}.json", {"values": [{"id": t, "required": False} for t in takes.split()]})

# Cells and kg of one item; what is not here is 1x1 and weighed by kind (gear/Carry.java). Sizes of guns come with the item phase.
CARRY = {**{f"alekseyssurvival:canned_{c}": {"kg": 0.4} for c in ("beans", "soup", "meat", "peaches")}, 
    "tacz:modern_kinetic_gun": {"kg": 3.5},
    "alekseyssurvival:cloth_strip": {"kg": 0.02},
    "tacz:ammo": {"kg": 0.012},
    "tacz:attachment": {"kg": 0.3},
}
write(f"{DATA}/data_maps/item/carry.json", {"values": {k: {**v, **({"neoforge:conditions": [{"type": "neoforge:mod_loaded", "modid": k.split(":")[0]}]} if ":" in k and not k.startswith("minecraft") else {})} for k, v in CARRY.items()}})

# ---- the work bags are made, clothes and backpacks only found. Prices and gates: balancing.md, section 5a
def bag(name, rows, mods=(), **key):
    write(f"{DATA}/recipe/{name}.json", {**({"neoforge:conditions": [{"type": "neoforge:mod_loaded", "modid": m} for m in mods]} if mods else {}),
          "type": "minecraft:crafting_shaped", "category": "equipment", "pattern": rows,
          "key": {k: {"tag": v[1:]} if v[0] == "#" else {"item": v} for k, v in key.items()}, "result": {"id": "alekseyssurvival:" + name, "count": 1}})


WOOL, LEATHER, IRON = "#minecraft:wool", "minecraft:leather", "#c:ingots/iron"
bag("tool_bag", ["SIS", "WLW", "WWW"], S="minecraft:string", I=IRON, W=WOOL, L=LEATHER)
bag("ore_bag", ["SIS", "LIL", "LLL"], S="minecraft:string", I=IRON, L=LEATHER)
bag("block_bag", ["SIS", "LWL", "WWW"], S="minecraft:string", I=IRON, W=WOOL, L=LEATHER)
bag("builders_bag", ["LIL", "BKB", "LLL"], ["create"], L=LEATHER, I=IRON, B="#c:ingots/brass", K="alekseyssurvival:block_bag")
bag("electronics_bag", ["CTC", "WKW", "BTB"], ["create"], C="#c:ingots/copper", T="create:electron_tube", W=WOOL, B="#c:ingots/brass", K="alekseyssurvival:tool_bag")

# ---- how it looks when worn: 128 x 128, a skin at double size; right arm and leg only, the model mirrors them ----
FABRICS = os.path.join(os.path.dirname(os.path.abspath(__file__)), "data", "fabrics")
if ART:
    os.makedirs(FABRICS, exist_ok=True)
    for f in os.listdir(f"{ART}/04-clothing-fabrics/out"):
        if f.endswith(".png") and f != "preview.png": shutil.copyfile(f"{ART}/04-clothing-fabrics/out/{f}", f"{FABRICS}/{f}")


PARTS = {"head": (0, 0, 8, 8, 8), "body": (16, 16, 8, 12, 4), "arm": (40, 16, 4, 12, 4), "leg": (0, 16, 4, 12, 4)}


class Skin:
    def __init__(self): self.px = np.zeros((128, 128, 4), np.uint8)

    def cloth(self, fabric, tint=1.0):
        """The fabric over the whole sheet, darker or lighter."""
        t = np.asarray(Image.open(f"{FABRICS}/{fabric}.png").convert("RGB")).astype(float)
        return np.clip(np.tile(t, (4, 4, 1)) * tint, 0, 255).astype(np.uint8)

    def rect(self, cloth, x, y, w, h, shade=True):
        """In skin pixels (halves allowed). shade = darker towards the lower edge and at both sides, like a fold."""
        x0, y0, x1, y1 = (int(round(v * 2)) for v in (x, y, x + w, y + h))
        c = cloth[y0:y1, x0:x1].astype(float) if isinstance(cloth, np.ndarray) else np.tile(np.array(cloth, float), (y1 - y0, x1 - x0, 1))
        if shade and y1 - y0 > 2 and x1 - x0 > 2:
            c *= np.linspace(1.06, 0.86, y1 - y0)[:, None, None]
            c[:, 0] *= 0.82; c[:, -1] *= 0.82; c[-1] *= 0.75
        self.px[y0:y1, x0:x1, :3] = np.clip(c, 0, 255); self.px[y0:y1, x0:x1, 3] = 255

    def wrap(self, part, cloth, top, rows, cap=False, base=False):
        """Around a part from row top on, rows high; cap = also its upper face, base = also its lower one."""
        u, v, w, h, d = PARTS[part]
        for x, width in ((u, d), (u + d, w), (u + d + w, d), (u + 2 * d + w, w)): self.rect(cloth, x, v + d + top, width, rows)
        if cap: self.rect(cloth, u + d, v, w, d)
        if base: self.rect(cloth, u + d + w, v, w, d)

    def front(self, part, cloth, x, y, w, h, back=False, shade=True):
        u, v, pw, ph, d = PARTS[part]
        self.rect(cloth, (u + 2 * d + pw if back else u + d) + x, v + d + y, w, h, shade)


def dark(c, f): return np.clip(c.astype(float) * f, 0, 255).astype(np.uint8)


def top(fabric, tint=1.0, sleeve=11, zipper=None, collar=False, bands=None, hood=False, pocket=False):
    s = Skin(); c = s.cloth(fabric, tint)
    s.wrap("body", c, 0, 12, cap=True); s.wrap("arm", c, 0, sleeve, cap=True)
    s.wrap("body", dark(c, 0.8), 11, 1); s.wrap("arm", dark(c, 0.8), sleeve - 1, 1)
    s.front("body", (28, 24, 22), 2.5, 0, 3, 1, shade=False)
    if collar: s.wrap("body", dark(c, 0.75), 0, 1); s.front("body", (28, 24, 22), 3, 0, 2, 1.5, shade=False)
    if zipper: s.front("body", zipper, 3.75, 1, 0.5, 11, shade=False)
    if pocket: s.front("body", dark(c, 0.85), 1.5, 7, 5, 3.5)
    if hood: s.front("body", dark(c, 0.85), 1, 0, 6, 3, back=True)
    if bands:
        for y in (5, 8.5): s.wrap("body", np.full((128, 128, 3), bands, np.uint8), y, 1)
        s.wrap("arm", np.full((128, 128, 3), bands, np.uint8), 6, 1)
    return s


def pants(fabric, tint=1.0, belt=None, cargo=False, knee=False):
    s = Skin(); c = s.cloth(fabric, tint)
    s.wrap("leg", c, 0, 11, cap=True); s.wrap("leg", dark(c, 0.8), 10, 1)
    if belt: s.wrap("leg", np.full((128, 128, 3), belt, np.uint8), 0, 1)
    if cargo:
        s.rect(dark(c, 0.86), 0.5, 24, 3, 3.5); s.rect(dark(c, 0.7), 0.5, 24, 3, 0.5, shade=False)
    if knee: s.front("leg", dark(c, 1.35), 1, 4.5, 2, 1.5)
    return s


def shoes(fabric, tint, high, sole, lace):
    s = Skin(); c = s.cloth(fabric, tint)
    s.wrap("leg", c, 12 - high, high, base=True); s.wrap("leg", np.full((128, 128, 3), sole, np.uint8), 11, 1, base=True)
    for y in range(1, high - 1): s.front("leg", lace, 1, 12 - high + y - 0.5, 2, 0.5, shade=False)
    return s


def gloves(fabric, tint):
    s = Skin(); c = s.cloth(fabric, tint)
    s.wrap("arm", c, 9, 3, base=True); s.wrap("arm", dark(c, 0.7), 9, 0.5)
    return s


def hat(fabric, tint, rows, rim, brim=False):
    s = Skin(); c = s.cloth(fabric, tint)
    s.wrap("head", c, 0, rows, cap=True); s.wrap("head", dark(c, rim), rows - 1, 1)
    if brim: s.front("head", dark(c, 0.6), 0, rows - 0.5, 8, 1)
    return s


def rig(fabric, tint):
    s = Skin(); c = s.cloth(fabric, tint)
    for back in (False, True):
        for x in (1, 5.5): s.front("body", c, x, 0, 1.5, 7, back=back)
    s.wrap("body", dark(c, 0.85), 6, 3)
    for i in range(4): s.front("body", dark(c, 1.15), i * 2 + 0.25, 5.5, 1.5, 4)
    return s


def helmet(fabric, tint, rows=5, rim=0.7, visor=None, rails=False, ears=False, ridge=None):
    """A shell over the head; the face stays free unless there is a visor."""
    s = Skin(); c = s.cloth(fabric, tint)
    s.wrap("head", c, 0, rows, cap=True); s.wrap("head", dark(c, rim), rows - 1, 0.5)
    s.front("head", dark(c, rim), 0, 3, 8, 0.5)
    u, v, w, h, d = PARTS["head"]
    x0, y0 = (u + d) * 2, int((v + d + 3.5) * 2)
    s.px[y0:(v + d + 8) * 2, x0:x0 + w * 2] = 0                                    # the face
    if ears:
        for x in (u, u + d + w): s.rect(dark(c, 0.8), x + 2, v + d + 3, 4, 4)
    if rails:
        for x in (u, u + d + w): s.rect(dark(c, 0.55), x + 1, v + d + 3, 6, 1, shade=False)
    if ridge:
        for x in range(1, 8, 2): s.rect(np.full((128, 128, 3), ridge, np.uint8), u + d + x, v, 0.5, d, shade=False)
    if visor:
        for y in range(y0, (v + d + 7) * 2):
            for x in range(x0, x0 + w * 2):
                if (x + y) % 2 or y == y0: s.px[y, x] = (*visor, 255)                  # every other pixel: see-through
    return s


def camo_sleeves(): return two("khaki", 0.9, "woodland_camo", 1.0)


def two(body, tint, sleeves, tint2):
    """A combat shirt: thin cloth under the vest, sleeves of another."""
    s = top(body, tint); c = s.cloth(sleeves, tint2)
    s.wrap("arm", c, 0, 11, cap=True); s.wrap("arm", dark(c, 0.8), 10, 1); s.wrap("body", c, 0, 1.5, cap=True)
    return s


def carrier(fabric, tint, pouches=3, side=False, shoulders=False, back_pouch=False, plain=False):
    s = Skin(); c = s.cloth(fabric, tint)
    for back in (False, True):
        for x in (1, 5.5): s.front("body", dark(c, 0.8), x, 0, 1.5, 2, back=back)
        s.front("body", c, 0.75, 1.5, 6.5, 7.5, back=back)
    s.wrap("body", dark(c, 0.75), 6, 2.5 if side else 1.5)
    s.front("body", c, 0.75, 1.5, 6.5, 7.5)
    if plain: s.wrap("body", c, 1, 9); s.front("body", dark(c, 0.6), 3.75, 1, 0.5, 9, shade=False); return s
    for i in range(pouches):
        w = 6.5 / pouches
        s.front("body", dark(c, 1.25), 0.75 + i * w + 0.15, 5, w - 0.3, 3.5)
    if back_pouch: s.front("body", dark(c, 1.2), 2, 3.5, 4, 4, back=True); s.front("body", (40, 42, 40), 6, 1, 1, 3)
    if shoulders: s.wrap("body", c, 0, 1, cap=True)
    return s


def suit(fabric, tint, thick):
    """Riot armor: plates over the torso, arms and legs."""
    s = Skin(); c = s.cloth(fabric, tint); gap = dark(c, 0.45)
    s.wrap("body", c, 0, 11, cap=True); s.wrap("arm", gap, 0, 9.5, cap=True); s.wrap("leg", gap, 0, 10)
    for y in (4, 7): s.wrap("body", gap, y, 0.5)
    for part, rows in (("arm", ((0, 3.5), (4, 2), (6.5, 3))), ("leg", ((1, 3.5), (5, 1.5), (7, 3)))):
        for y, h in rows: s.wrap(part, dark(c, 1.1 if thick else 1), y, h)
    if thick: s.wrap("body", dark(c, 1.25), 0, 1.5, cap=True); s.wrap("arm", dark(c, 1.25), 0, 2, cap=True)
    return s


def knees(s, color, thighs=False):
    s.front("leg", color, 0.5, 4, 3, 2.5)
    if thighs: s.front("leg", color, 0.5, 0.75, 3, 2.75)
    return s


def knuckles(s, color):
    s.wrap("arm", np.full((128, 128, 3), color, np.uint8), 10, 0.75)
    return s


def pack(name, fabric, tint, strap=0.65):
    """Backpacks: boxes of the size in the table's shape column (client/Packs.java draws them)."""
    size = next(g["shape"] for g in GEAR if g["id"] == name).split()
    w, h, d = map(int, size[:3]); roll = size[-1]
    s = Skin(); c = s.cloth(fabric, tint)

    def box(u, v, w, h, d, c):
        s.rect(c, u + d, v, w, d); s.rect(dark(c, 0.7), u + d + w, v, w, d)
        for x, width in ((u, d), (u + d, w), (u + d + w, d), (u + 2 * d + w, w)): s.rect(c, x, v + d, width, h)
    box(0, 0, w, h, d, c)
    for x in (1, w - 2): s.rect(dark(c, strap), 2 * d + w + x, d, 1, h, shade=False)     # straps down the outside
    s.rect(dark(c, 0.6), 2 * d + w, d + 2.5, w, 0.5, shade=False)                        # the lid's seam
    box(0, 24, w - 2, h // 2 - 1, 2, dark(c, 0.92))
    s.rect(dark(c, 0.55), 2 * 2 + w - 2, 24 + 2 + 1, w - 2, 0.5, shade=False)
    if roll == "roll": box(0, 44, w + 2, 3, 3, s.cloth("olive_cloth", 1.1) if fabric != "olive_cloth" else s.cloth("khaki", 0.8))
    return s


WORN = {
    "beanie": hat("grey_fleece", 0.42, 4, 1.35), "ball_cap": hat("prison_orange", 0.8, 3, 0.8, brim=True),
    "t_shirt": top("white_cotton", 0.92, sleeve=5), "hoodie": top("grey_fleece", 0.8, hood=True, pocket=True),
    "denim_jacket": top("blue_denim", 0.95, zipper=(70, 80, 95), collar=True), "leather_jacket": top("brown_leather", 0.8, zipper=(150, 140, 120), collar=True),
    "work_jacket": top("work_orange", 0.95, zipper=(60, 50, 40), collar=True, bands=(190, 192, 185)),
    "bike_helmet": helmet("blue_denim", 1.25, 4, ridge=(30, 32, 38)), "hard_hat": helmet("work_orange", 1.25, 4, 0.85, ridge=(225, 190, 60)),
    "police_helmet": helmet("navy_uniform", 0.9), "light_combat_helmet": helmet("olive_cloth", 0.75), "combat_helmet": helmet("khaki", 0.95, rails=True),
    "riot_helmet": helmet("riot_plate", 0.9, 6, visor=(150, 175, 190)), "heavy_combat_helmet": helmet("black_nylon", 1.15, 6, rails=True, ears=True),
    "scrubs": top("teal_scrubs", 1.0, sleeve=5), "prison_shirt": top("prison_orange", 0.95, sleeve=5),
    "police_shirt": top("navy_uniform", 1.0, collar=True, zipper=(150, 145, 110)), "field_jacket": top("olive_cloth", 0.95, collar=True, zipper=(60, 62, 48), pocket=True),
    "combat_shirt": camo_sleeves(), "softshell": top("black_nylon", 1.35, collar=True, zipper=(20, 20, 22)),
    "stab_vest": carrier("black_nylon", 0.95, plain=True), "light_carrier": carrier("khaki", 0.85, 2), "plate_carrier": carrier("olive_cloth", 0.8, 3),
    "heavy_carrier": carrier("olive_cloth", 0.55, 3, side=True, shoulders=True), "assault_carrier": carrier("black_nylon", 0.9, 4, side=True, back_pouch=True),
    "riot_suit": suit("riot_plate", 0.75, False), "heavy_riot_suit": suit("riot_plate", 1.2, True),
    "work_pants": pants("brown_canvas", 0.9, belt=(58, 40, 28), knee=True), "police_pants": pants("navy_uniform", 0.85, belt=(24, 24, 26)),
    "field_pants": pants("olive_cloth", 0.85, cargo=True), "combat_pants": knees(pants("woodland_camo", 0.95, cargo=True), (52, 54, 44)),
    "heavy_combat_pants": knees(pants("urban_camo", 0.7, cargo=True), (38, 40, 42), True),
    "mechanic_gloves": gloves("black_nylon", 1.3), "tactical_gloves": knuckles(gloves("olive_cloth", 0.8), (44, 46, 38)), "armored_gloves": knuckles(gloves("black_leather", 0.9), (128, 130, 134)),
    "work_boots": shoes("khaki", 0.8, 4, (70, 56, 40), (96, 92, 86)), "combat_boots": shoes("black_leather", 0.9, 5, (18, 18, 18), (46, 46, 46)), "assault_boots": shoes("khaki", 0.6, 5, (34, 30, 26), (70, 62, 48)),
    "chest_rig": rig("olive_cloth", 0.85),
    "sweatpants": pants("grey_fleece", 0.95), "jeans": pants("blue_denim", 0.72, belt=(58, 40, 28), knee=True), "cargo_pants": pants("khaki", 0.85, belt=(60, 50, 36), cargo=True),
    "work_gloves": gloves("khaki", 0.95), "leather_gloves": gloves("brown_leather", 0.9),
    "sneakers": shoes("white_cotton", 0.85, 2, (150, 146, 138), (120, 116, 108)), "hiking_boots": shoes("brown_leather", 0.75, 4, (45, 36, 30), (150, 44, 36)),
    "school_bag": pack("school_bag", "blue_denim", 0.9), "duffel": pack("duffel", "olive_cloth", 0.6), "daypack": pack("daypack", "grey_fleece", 0.62),
    "tourist_pack": pack("tourist_pack", "work_orange", 0.85), "assault_pack": pack("assault_pack", "khaki", 0.9), "field_pack": pack("field_pack", "olive_cloth", 0.9),
}
os.makedirs(f"{ASSETS}/textures/clothes", exist_ok=True)
for g in GEAR:
    if g["place"] != "plate": Image.fromarray(WORN[g["id"]].px).save(f"{ASSETS}/textures/clothes/{g['id']}.png")
    icon = f"{ASSETS}/textures/item/{g['id']}.png"
    if not os.path.exists(icon):                            # no drawing yet: a square of the worn cloth
        px = WORN[g["id"]].px if g["place"] != "plate" else np.full((128, 128, 4), 120, np.uint8)
        seen = px[px[..., 3] > 0][:, :3].mean(0)
        im = np.zeros((32, 32, 4), np.uint8); im[5:27, 5:27] = (*(seen * .6), 255); im[6:26, 6:26] = (*seen, 255)
        Image.fromarray(im).save(icon)

print(len(CLOTHES), "pieces to wear,", len(BAGS), "work bags")
