"""Quest book content for the tech (skyblock) pack.

Each chapter is a list of quests. A quest is built with Q(key, title, tasks, deps, ...).
Task helpers: item(id, count), check() (checkmark), kill(entity, count), dim(dimension).
Reward helpers: xp(levels), give(id, count), coins(n), unlock(shop_category).
Every quest also gets a coin reward automatically (see coin_reward below); pass coins(n) to override it.
Run scripts/gen-quests.py to turn this into FTB Quests files.
"""

from dataclasses import dataclass, field


@dataclass
class Q:
    key: str
    title: str
    tasks: list
    deps: list = field(default_factory=list)
    desc: str = ""
    subtitle: str = ""
    rewards: list = field(default_factory=list)
    icon: str = ""
    shape: str = ""
    size: float = 0.0
    optional: bool = False
    any_dep: bool = False  # True: any one dependency unlocks it (default: all of them)


def item(id, count=1):
    return {"type": "item", "id": id, "count": count}


def check():
    return {"type": "checkmark"}


def consume(id, count=1):
    """Item task that takes the items away when the quest completes."""
    return {"type": "item", "id": id, "count": count, "consume": True}


def command(cmd):
    """Reward that runs a command as the player (permission level 2)."""
    return {"type": "command", "command": cmd}


def kill(entity, count=1):
    return {"type": "kill", "entity": entity, "count": count}


def dim(dimension):
    return {"type": "dimension", "dimension": dimension}


def xp(levels):
    return {"type": "xp_levels", "levels": levels}


def give(id, count=1):
    return {"type": "item", "id": id, "count": count}


def coins(n):
    """QuestShop coins. Overrides the automatic coin reward for this quest."""
    return {"type": "coins", "amount": n}


def unlock(category):
    """Unlocks a QuestShop category (kubejs/data/alekseyspack/questshop/shop_categories)."""
    return {"type": "shop_unlock", "category": category}


# Automatic coin reward: base by chapter number (1-based), times a shape bonus.
CHAPTER_COINS = [5, 8, 10, 12, 12, 15, 20, 20, 25, 30, 40]
SHAPE_BONUS = {"diamond": 3, "gear": 4}


def coin_reward(chapter_index, q):
    if q.key.startswith("start_") or q.key == "welcome":
        return 0
    if any(r["type"] == "coins" for r in q.rewards):
        return None  # set by hand
    base = CHAPTER_COINS[min(chapter_index, len(CHAPTER_COINS) - 1)]
    mult = SHAPE_BONUS.get(q.shape, 1)
    if q.size >= 2.0:
        mult += 1
    return base * mult


def prestige_xp(chapter_index, q):
    """Prestige XP for completing a quest: the same size as its automatic coin reward."""
    if q.key.startswith("start_") or q.key == "welcome":
        return 0
    base = CHAPTER_COINS[min(chapter_index, len(CHAPTER_COINS) - 1)]
    mult = SHAPE_BONUS.get(q.shape, 1)
    if q.size >= 2.0:
        mult += 1
    return base * mult


MA = "mysticalagriculture"
ED = "exdeorum"
CR = "create"
IE = "immersiveengineering"
MEK = "mekanism"

# (filename, title, icon, quests)
CHAPTERS = []


def chapter(filename, title, icon):
    quests = []
    CHAPTERS.append((filename, title, icon, quests))
    return quests


# ---------------------------------------------------------------- 1
c = chapter("island_life", "1. Stranded", f"{ED}:crook")
c += [
    Q("welcome", "Well, Here We Are", [check()], shape="gear", size=2.0,
      rewards=[give("minecraft:bread", 8)]),
    # Which island did you pick? Optional, so the ones you didn't pick don't block the chapter.
    Q("start_classic", "Classic: Lawn Care", [check()], ["welcome"], optional=True, shape="square",
      rewards=[give("minecraft:oak_sapling", 2)]),
    Q("start_lone_tree", "Lone Tree: Down From the Leaves", [item("minecraft:oak_sapling", 2), item("minecraft:oak_log", 4)],
      ["welcome"], optional=True, shape="square"),
    Q("start_sapling", "Sapling: Grow Up", [item("minecraft:oak_log", 4)], ["welcome"], optional=True, shape="square",
      rewards=[give("minecraft:bone_meal", 2)]),
    Q("start_pond", "Pond: Free Water", [check()], ["welcome"], optional=True, shape="square"),
    Q("start_old_school", "Old School: Lava, Ice, Panic", [item("minecraft:cobblestone", 16)], ["welcome"],
      optional=True, shape="square"),
    Q("crook", "Crook", [item(f"{ED}:crook")], ["welcome"]),
    Q("barrel", "Rot Barrel", [item(f"{ED}:oak_barrel")], ["welcome"]),
    Q("dirt", "Room to Breathe", [item("minecraft:dirt", 32)], ["barrel"],
      rewards=[xp(2)]),
    Q("silkworm", "Worms!", [item(f"{ED}:silkworm")], ["crook"]),
    Q("string", "String", [item("minecraft:string", 8)], ["silkworm"]),
    Q("cobble", "Cobble", [item("minecraft:cobblestone", 16)], ["sieve", "start_old_school"], any_dep=True),
    Q("water_crucible", "Leaf Soup", [item(f"{ED}:oak_crucible")], ["crook"]),
    Q("hammer", "Smash", [item(f"{ED}:wooden_hammer")], ["cobble"]),
    Q("gravel", "A Pile of Rubble", [item("minecraft:gravel", 32), item("minecraft:sand", 32), item(f"{ED}:dust", 16)], ["hammer"],
      rewards=[xp(3)]),
    Q("sieve", "The Sieve", [item(f"{ED}:oak_sieve"), item(f"{ED}:string_mesh")], ["string", "dirt"], shape="hexagon", size=1.5),
    Q("porcelain", "Porcelain", [item(f"{ED}:porcelain_clay_ball", 8)], ["sieve", "gravel"]),
    Q("lava_crucible", "Hot Pot", [item(f"{ED}:porcelain_crucible")], ["porcelain"]),
    Q("cobblegen", "Infinite Rocks", [check()], ["lava_crucible", "water_crucible"], shape="diamond", rewards=[xp(5), unlock("mob_drops")]),
]

# ---------------------------------------------------------------- 2
c = chapter("ores_from_dust", "2. Sifting", f"{ED}:iron_ore_chunk")
c += [
    Q("flint_mesh", "Flint Mesh", [item(f"{ED}:flint_mesh")], ["sieve"], shape="hexagon"),
    Q("iron", "Iron", [item(f"{ED}:iron_ore_chunk", 4), item("minecraft:iron_ingot", 8)], ["flint_mesh"], rewards=[xp(3)]),
    Q("copper", "Copper", [item(f"{ED}:copper_ore_chunk", 4), item("minecraft:copper_ingot", 8)], ["flint_mesh"]),
    Q("gold", "Gold", [item(f"{ED}:gold_ore_chunk", 4), item("minecraft:gold_ingot", 8)], ["flint_mesh"]),
    Q("iron_mesh", "Iron Mesh", [item(f"{ED}:iron_mesh")], ["iron"], shape="hexagon"),
    Q("stone_hammer", "A Hammer That Lasts", [item(f"{ED}:iron_hammer")], ["iron"]),
    Q("redstone", "Redstone", [item("minecraft:redstone", 32)], ["iron_mesh"]),
    Q("diamond", "Shiny", [item("minecraft:diamond")], ["iron_mesh"], rewards=[xp(5)]),
    Q("prosperity", "Prosperity Shards", [item(f"{MA}:prosperity_shard", 4)], ["iron_mesh"]),
    Q("compressed", "Bigger Sieve", [item(f"{ED}:oak_compressed_sieve")], ["iron_mesh"], optional=True),
    Q("mech_sieve", "Let a Machine Do It", [item(f"{ED}:mechanical_sieve")], ["redstone"], shape="gear"),
]

# ---------------------------------------------------------------- 3
c = chapter("mystical_breeding", "3. Crop Sticks", f"{MA}:inferium_essence")
c += [
    Q("inferium_essence", "Inferium", [item(f"{MA}:inferium_essence", 16)], ["sieve"], shape="hexagon", size=1.5),
    Q("inferium_seeds", "The Only Seed You Can Craft", [item(f"{MA}:inferium_seeds", 2)], ["inferium_essence"]),
    Q("crop_sticks", "Crop Sticks", [item("agricraft:wooden_crop_sticks", 16)], ["inferium_essence"]),
    Q("analyzer", "Know Your Seeds", [item("agricraft:seed_analyzer"), item("agricraft:journal")], ["crop_sticks"]),
    Q("first_cross", "The Elements", [item(f"{MA}:air_essence"), item(f"{MA}:earth_essence"),
                                      item(f"{MA}:water_essence"), item(f"{MA}:fire_essence")],
      ["inferium_seeds", "analyzer"], shape="diamond", size=1.5,
      rewards=[xp(5)]),
    Q("farmland", "Proper Farmland", [item(f"{MA}:inferium_farmland", 8)], ["first_cross"]),
    Q("tier1", "Stone, Dirt and Wood", [item(f"{MA}:stone_essence"), item(f"{MA}:dirt_essence"), item(f"{MA}:wood_essence")],
      ["first_cross"]),
    Q("infusion_crystal", "Infusion Crystal", [item(f"{MA}:infusion_crystal")], ["tier1", "diamond", "prosperity"]),
    Q("prudentium", "Prudentium", [item(f"{MA}:prudentium_essence", 16), item(f"{MA}:prudentium_farmland", 4)],
      ["infusion_crystal", "farmland"]),
    Q("tier2", "Coal and Nature", [item(f"{MA}:coal_essence"), item(f"{MA}:nature_essence")], ["prudentium"]),
    Q("iron_crop", "Iron Grows on Trees Now", [item(f"{MA}:iron_essence", 8)], ["tier2"], shape="diamond", size=1.5, rewards=[xp(10)]),
    Q("stats", "10/10/10", [check()], ["analyzer", "iron_crop"], optional=True),
    Q("gold_crop", "Gold", [item(f"{MA}:gold_essence", 8)], ["iron_crop"]),
    Q("diamond_crop", "Diamonds, Farmed", [item(f"{MA}:diamond_essence", 8)], ["gold_crop"], shape="diamond", size=1.5, rewards=[xp(20)]),
    Q("harvester", "Stop Clicking Crops", [item(f"{MA}:harvester")], ["iron_crop"], optional=True),
]

# ---------------------------------------------------------------- 4
c = chapter("create", "4. Create", f"{CR}:cogwheel")
c += [
    Q("andesite_alloy", "Andesite Alloy", [item(f"{CR}:andesite_alloy", 16)], ["iron"], shape="hexagon"),
    Q("water_wheel", "Make It Spin", [item(f"{CR}:water_wheel"), item(f"{CR}:shaft", 8), item(f"{CR}:cogwheel", 4)],
      ["andesite_alloy"]),
    Q("goggles", "Goggles", [item(f"{CR}:goggles")], ["water_wheel"], optional=True),
    Q("press", "Press", [item(f"{CR}:mechanical_press")], ["water_wheel"]),
    Q("fan", "Fans", [item(f"{CR}:encased_fan")], ["water_wheel"]),
    Q("millstone", "Millstone", [item(f"{CR}:millstone")], ["water_wheel"]),
    Q("mixer", "Mixer", [item(f"{CR}:mechanical_mixer"), item(f"{CR}:basin")], ["press"], rewards=[give(f"{CR}:blaze_burner")]),
    Q("zinc", "Brass", [item(f"{CR}:zinc_ingot", 8), item(f"{CR}:brass_ingot", 8)], ["mixer"]),
    Q("auto_sieve", "Hands Off", [check()], ["fan", "press"], shape="gear", size=1.5,
      rewards=[xp(10)]),
    Q("precision", "Precision Mechanism", [item(f"{CR}:precision_mechanism")], ["zinc"]),
    Q("crafter", "Big Crafting", [item(f"{CR}:mechanical_crafter", 4)], ["precision"], optional=True),
    Q("steam", "Steam", [item(f"{CR}:steam_engine"), item(f"{CR}:blaze_burner")], ["precision"]),
]

# ---------------------------------------------------------------- 5
c = chapter("resource_animals", "5. Chickens and Bees", "minecraft:egg")
c += [
    Q("chickens", "Chickens", [check()], ["iron"], shape="hexagon", rewards=[give("minecraft:chicken_spawn_egg", 2)]),
    Q("chicken_breeder", "Chicken Matchmaking", [check()], ["chickens"]),
    Q("bees", "Bees", [check()], ["iron"], shape="hexagon", rewards=[give("minecraft:bee_spawn_egg", 2)]),
    Q("bee_breeding", "Bee Genetics", [check()], ["bees"], optional=True),
]

# ---------------------------------------------------------------- 6
c = chapter("immersive_engineering", "6. Immersive Engineering", f"{IE}:hammer")
c += [
    Q("manual", "Read the Manual", [item(f"{IE}:manual")], ["auto_sieve"], shape="hexagon"),
    Q("hammer_ie", "Engineer's Hammer", [item(f"{IE}:hammer")], ["manual"]),
    Q("coke_oven", "Coke Oven", [item(f"{IE}:cokebrick", 27)], ["hammer_ie"]),
    Q("coke", "Coal Coke", [item(f"{IE}:coal_coke", 16)], ["coke_oven"]),
    Q("blast_furnace", "Blast Furnace", [item(f"{IE}:blastbrick", 27)], ["coke"]),
    Q("steel", "Steel", [item(f"{IE}:ingot_steel", 16)], ["blast_furnace"], shape="diamond", size=1.5,
      rewards=[xp(10), unlock("metals")]),
    Q("dynamo", "Spin to Power", [item(f"{IE}:dynamo")], ["steel"]),
    Q("wires", "Wiring It Up", [item(f"{IE}:connector_lv", 4), item(f"{IE}:capacitor_lv")], ["dynamo"]),
    Q("engineering", "Engineering Blocks", [item(f"{IE}:light_engineering", 8), item(f"{IE}:heavy_engineering", 8)], ["steel"]),
    Q("crusher", "Crusher", [check()], ["engineering", "wires"]),
    Q("metal_press", "Metal Press", [check()], ["engineering", "wires"]),
    Q("arc_furnace", "Arc Furnace", [check()], ["crusher", "metal_press"], shape="gear", size=1.5, rewards=[xp(15)]),
    Q("cloche", "Garden Cloche", [item(f"{IE}:cloche")], ["wires"], optional=True),
]

# ---------------------------------------------------------------- 7
c = chapter("mekanism", "7. Mekanism", f"{MEK}:steel_casing")
c += [
    Q("osmium", "Osmium", [item(f"{MEK}:ingot_osmium", 16)], ["arc_furnace"], shape="hexagon"),
    Q("casing", "Steel Casing", [item(f"{MEK}:steel_casing")], ["osmium"]),
    Q("enrichment", "Enrichment Chamber", [item(f"{MEK}:enrichment_chamber")], ["casing"]),
    Q("purification", "Purification Chamber", [item(f"{MEK}:purification_chamber")], ["enrichment"]),
    Q("injection", "Chemical Injection", [item(f"{MEK}:chemical_injection_chamber")], ["purification"]),
    Q("five_x", "Five", [item(f"{MEK}:chemical_dissolution_chamber"), item(f"{MEK}:chemical_washer"),
                         item(f"{MEK}:chemical_crystallizer")], ["injection"], shape="diamond", size=1.5, rewards=[xp(20)]),
    Q("energy_cube", "Battery", [item(f"{MEK}:basic_energy_cube")], ["casing"]),
    Q("gas_gen", "Burning Gas", [item("mekanismgenerators:gas_burning_generator")], ["energy_cube"], optional=True),
    Q("powah_orb", "Energizing Orb", [item("powah:energizing_orb"), item("powah:energizing_rod_basic")], ["casing"]),
    Q("powah_crystals", "Crystals", [item("powah:crystal_blazing"), item("powah:crystal_niotic")], ["powah_orb"]),
    Q("powah_reactor", "Powah Reactor", [item("powah:reactor_basic", 36)], ["powah_crystals"], optional=True),
    Q("fission", "Fission", [item("mekanismgenerators:fission_reactor_casing", 16)], ["five_x"], optional=True),
]

# ---------------------------------------------------------------- 8
c = chapter("storage", "8. Storage", "ae2:controller")
c += [
    Q("backpack", "Backpack", [item("sophisticatedbackpacks:backpack")], ["iron"], shape="hexagon"),
    Q("drawers", "Drawers", [item("functionalstorage:oak_1", 4), item("functionalstorage:storage_controller")], ["backpack"]),
    Q("pipez", "Pipes", [item("pipez:item_pipe", 16), item("pipez:energy_pipe", 16)], ["backpack"]),
    Q("certus", "Certus Quartz", [item("ae2:certus_quartz_crystal", 16)], ["pipez", "five_x"]),
    Q("inscriber", "Inscriber", [item("ae2:inscriber")], ["certus"]),
    Q("processors", "Processors", [item("ae2:logic_processor"), item("ae2:calculation_processor"),
                                   item("ae2:engineering_processor")], ["inscriber"]),
    Q("me_network", "ME System", [item("ae2:controller"), item("ae2:drive"), item("ae2:terminal")], ["processors"],
      shape="diamond", size=1.5, rewards=[xp(15)]),
    Q("autocraft", "Autocrafting", [item("ae2:pattern_provider"), item("ae2:crafting_unit")], ["me_network"]),
]

# ---------------------------------------------------------------- 9
c = chapter("gear", "9. Getting Around", "angelring:angel_ring")
c += [
    Q("jetpack", "Jetpack", [item("ironjetpacks:strap"), item("ironjetpacks:basic_coil")], ["steel"], shape="hexagon"),
    Q("angel_ring", "Angel Ring", [item("angelring:angel_ring")], ["jetpack"], shape="diamond", size=1.5, rewards=[xp(10)]),
    Q("building_gadget", "Building Gadget", [item("buildinggadgets2:gadget_building")], ["diamond"], shape="hexagon"),
    Q("exchanger", "Exchanging Gadget", [item("buildinggadgets2:gadget_exchanging")], ["building_gadget"]),
    Q("copy_paste", "Copy Paste", [item("buildinggadgets2:gadget_copy_paste")], ["exchanger"]),
    Q("wands", "Building Wands", [check()], ["building_gadget"], optional=True),
    Q("meka", "MekaSuit", [item(f"{MEK}:mekasuit_bodyarmor")], ["angel_ring", "five_x"], shape="gear"),
]

# ---------------------------------------------------------------- 10
c = chapter("beyond_the_wither", "10. After the Wither", "minecraft:nether_star")
c += [
    Q("nether", "The Nether", [dim("minecraft:the_nether")], ["me_network"], shape="hexagon",
      rewards=[unlock("nether")]),
    Q("blaze", "Blaze Rods", [item("minecraft:blaze_rod", 8)], ["nether"]),
    Q("wither_skulls", "Three Skulls", [item("minecraft:wither_skeleton_skull", 3)], ["nether"]),
    Q("wither", "The Wither", [kill("minecraft:wither")], ["wither_skulls", "blaze"], shape="diamond", size=2.0, rewards=[xp(30)]),
    Q("star_crop", "Nether Star Crop", [item("mysticalagradditions:nether_star_shard")], ["wither"]),
    Q("end_eyes", "Twelve Eyes", [consume("minecraft:ender_eye", 12)], ["wither"], shape="hexagon",
      rewards=[command("/tag @s add end_access")]),
    Q("end", "The End", [dim("minecraft:the_end")], ["end_eyes"], rewards=[unlock("the_end")]),
    Q("dragon", "The Dragon", [kill("minecraft:ender_dragon")], ["end"], shape="diamond", size=2.0,
      rewards=[xp(30), unlock("boss_drops")]),
    Q("draconium", "Draconium", [item("draconicevolution:draconium_ingot", 16)], ["end"]),
    Q("fusion", "Fusion Crafting", [item("draconicevolution:crafting_core")], ["draconium"]),
    Q("draconium_core", "Draconium Core", [item("draconicevolution:draconium_core", 4)], ["fusion"]),
    Q("wyvern_core", "Wyvern Core", [item("draconicevolution:wyvern_core")], ["draconium_core", "dragon"]),
    Q("wyvern_chest", "Wyvern Chestpiece", [item("draconicevolution:wyvern_chestpiece")], ["wyvern_core"]),
    Q("energy_core", "Energy Core", [item("draconicevolution:energy_core"), item("draconicevolution:energy_pylon", 2)],
      ["wyvern_core"]),
    Q("awakened", "Awakened Draconium", [item("draconicevolution:awakened_draconium_ingot", 4)], ["wyvern_core"]),
    Q("draconic_core", "Draconic Core", [item("draconicevolution:awakened_core")], ["awakened"]),
    Q("draconic_chest", "Draconic Chestpiece", [item("draconicevolution:draconic_chestpiece")], ["draconic_core"],
      shape="gear", size=1.5),
    Q("chaos", "Chaos Guardian", [item("draconicevolution:chaos_shard")], ["draconic_core"], shape="diamond", size=2.0, rewards=[xp(50)]),
    Q("reactor", "Draconic Reactor", [item("draconicevolution:reactor_stabilizer", 4), item("draconicevolution:reactor_injector")],
      ["chaos", "energy_core"], optional=True),
]

# ---------------------------------------------------------------- 11
c = chapter("new_worlds", "11. Making Worlds", "rftoolsdim:dimension_builder")
c += [
    Q("shards", "Dimensional Shards", [item("rftoolsbase:dimensionalshard", 16)], ["me_network", "wither"], shape="hexagon"),
    Q("machine_frame", "Machine Frame", [item("rftoolsbase:machine_frame")], ["shards"]),
    Q("researcher", "Research", [item("rftoolsdim:researcher"), item("rftoolsdim:dimlet_workbench")], ["machine_frame"]),
    Q("dimlets", "Dimlets", [item("rftoolsdim:empty_dimlet", 16)], ["researcher"]),
    Q("builder", "Dimension Builder", [item("rftoolsdim:dimension_builder")], ["dimlets", "wyvern_core"]),
    Q("power", "Feeding It", [item("rftoolspower:dimensionalcell_advanced")], ["builder"]),
    Q("first_dim", "A World of Your Own", [item("rftoolsdim:realized_dimension_tab")], ["power"], shape="diamond", size=2.0, rewards=[xp(30)]),
    Q("ec_tables", "Extended Crafting", [item("extendedcrafting:black_iron_ingot", 8)], ["wither"], shape="hexagon"),
    Q("ec_components", "Ender and Crystaltine", [item("extendedcrafting:enhanced_ender_ingot", 8),
                                                 item("extendedcrafting:crystaltine_ingot", 8)], ["ec_tables"]),
    Q("ultimate", "The Ultimate Catalyst", [item("extendedcrafting:the_ultimate_catalyst")],
      ["ec_components", "first_dim", "chaos_link", "chaos"], shape="gear", size=1.5),
    Q("chaos_link", "Chaotic Core", [item("draconicevolution:chaotic_core")], ["ec_tables"]),
    Q("creative", "Unlimited Power", [item("powah:energy_cell_creative")], ["ultimate"], shape="gear", size=3.0,
      rewards=[xp(100)]),
]


# ---------------------------------------------------------------- descriptions
from text import DESC  # noqa: E402

for _f, _t, _i, _qs in CHAPTERS:
    for _q in _qs:
        if _q.key not in DESC:
            raise SystemExit(f"quest '{_q.key}' has no description in scripts/quests/text.py")
        _q.desc = DESC[_q.key]
