#!/usr/bin/env python3
"""Clothes and bags of the Survival mod: icons, item models, names, what each work bag takes, sizes and weights.
The rows themselves (slots, grids, protection) are gear/Wear.java and gear/WorkBag.java.

Usage: python3 scripts/gen-clothes.py [art-bank INPUT folder]    the folder is only needed to bring in new pictures
New piece: a row in Wear.java, its name in NAMES, run this with the folder."""
import json, os, re, shutil, sys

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


CLOTHES = rows("Wear.java")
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
    "itemGroup.alekseyssurvival.gear": "Clothes and bags",
    P + "head": "Head", P + "top": "Top", P + "body": "Rig or armor", P + "pants": "Pants", P + "gloves": "Gloves", P + "shoes": "Shoes", P + "back": "Backpack",
    T + "wear.worn": "Worn: %s",
    T + "wear.slots": "Opens %s inventory slots",
    T + "wear.grid": "Room: %s (%s x %s)",
    T + "wear.rifles": "Rifle slots: %s",
    T + "wear.stops": "Stops %s%% of the damage and %s%% of bleeds and infection",
    T + "wear.search": "Search %s%% faster",
    T + "wear.faster": "%s%% faster on your feet",
    T + "wear.slower": "%s%% slower on your feet",
    T + "wear.inside": "Holds %s stacks",
    T + "wear.worn_out": "Worn out: no protection until it is mended",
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
CARRY = {
    "tacz:modern_kinetic_gun": {"kg": 3.5},
    "tacz:ammo": {"kg": 0.012},
    "tacz:attachment": {"kg": 0.3},
}
write(f"{DATA}/data_maps/item/carry.json", {"values": {k: {**v, **({"neoforge:conditions": [{"type": "neoforge:mod_loaded", "modid": k.split(":")[0]}]} if ":" in k and not k.startswith("minecraft") else {})} for k, v in CARRY.items()}})
print(len(CLOTHES), "clothes and backpacks,", len(BAGS), "work bags")
