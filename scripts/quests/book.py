"""Quest book content for the tech (skyblock) pack.

Each chapter is a list of quests. A quest is built with Q(key, title, tasks, deps, ...).
Task helpers: item(id, count), check() (checkmark), kill(entity, count), dim(dimension).
Reward helpers: xp(levels), give(id, count).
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


def item(id, count=1):
    return {"type": "item", "id": id, "count": count}


def check():
    return {"type": "checkmark"}


def kill(entity, count=1):
    return {"type": "kill", "entity": entity, "count": count}


def dim(dimension):
    return {"type": "dimension", "dimension": dimension}


def xp(levels):
    return {"type": "xp_levels", "levels": levels}


def give(id, count=1):
    return {"type": "item", "id": id, "count": count}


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
c = chapter("island_life", "1. Island Life", f"{ED}:crook")
c += [
    Q("welcome", "Welcome to the Island", [check()], shape="gear", size=2.0,
      desc="You start with a tree, some dirt and nothing else. Everything in this pack is made from those.\n\n"
           "Follow the book from left to right. Quests unlock when the ones before them are done, and later chapters open as you progress. Side quests are optional.",
      rewards=[give("minecraft:bread", 8)]),
    Q("crook", "Crook", [item(f"{ED}:crook")], ["welcome"],
      desc="Break leaves with a Crook for a much better chance at saplings, and a chance at Silkworms."),
    Q("barrel", "Composting", [item(f"{ED}:oak_barrel")], ["welcome"],
      desc="Fill a Barrel with saplings, leaves and food. It slowly turns into Dirt. More dirt means a bigger island."),
    Q("dirt", "More Ground", [item("minecraft:dirt", 32)], ["barrel"],
      rewards=[xp(2)]),
    Q("silkworm", "Silkworms", [item(f"{ED}:silkworm")], ["crook"],
      desc="Use a Silkworm on leaves. They become Infested Leaves, which drop String when broken with a Crook."),
    Q("string", "String", [item("minecraft:string", 8)], ["silkworm"]),
    Q("cobble", "Cobblestone", [item("minecraft:cobblestone", 64)], ["welcome"],
      desc="Water from a Wooden Crucible full of leaves, plus Lava from a Porcelain Crucible, makes a cobble generator."),
    Q("water_crucible", "Water from Leaves", [item(f"{ED}:oak_crucible")], ["crook"],
      desc="A Wooden Crucible melts leaves and saplings into Water. Put a torch or glowstone under it to speed it up."),
    Q("hammer", "Hammer Time", [item(f"{ED}:wooden_hammer")], ["cobble"],
      desc="Hammers break Cobblestone into Gravel, Gravel into Sand, and Sand into Dust."),
    Q("gravel", "Gravel and Sand", [item("minecraft:gravel", 32), item("minecraft:sand", 32), item(f"{ED}:dust", 16)], ["hammer"],
      rewards=[xp(3)]),
    Q("sieve", "The Sieve", [item(f"{ED}:oak_sieve"), item(f"{ED}:string_mesh")], ["string", "dirt"], shape="hexagon", size=1.5,
      desc="Sieves are your main source of everything. Put a mesh in, then sift Dirt, Gravel, Sand and Dust.\n\n"
           "String mesh is for dirt. Better meshes give better ores."),
    Q("porcelain", "Porcelain", [item(f"{ED}:porcelain_clay_ball", 8)], ["sieve", "gravel"],
      desc="Mix Clay with Bone Meal to get Porcelain Clay. Clay comes from Dust in a Barrel of water."),
    Q("lava_crucible", "Lava Crucible", [item(f"{ED}:porcelain_crucible")], ["porcelain"],
      desc="Fire an Unfired Porcelain Crucible in a furnace. It melts Cobblestone into Lava when it sits over a heat source."),
    Q("cobblegen", "Cobble Generator", [check()], ["lava_crucible", "water_crucible"], shape="diamond",
      desc="Build a cobblestone generator. Tick this when it runs.", rewards=[xp(5)]),
]

# ---------------------------------------------------------------- 2
c = chapter("ores_from_dust", "2. Ores from Dust", f"{ED}:iron_ore_chunk")
c += [
    Q("flint_mesh", "Flint Mesh", [item(f"{ED}:flint_mesh")], ["sieve"], shape="hexagon",
      desc="Flint mesh on gravel gives ore pieces. Combine 4 pieces into a chunk and smelt it."),
    Q("iron", "Iron", [item(f"{ED}:iron_ore_chunk", 4), item("minecraft:iron_ingot", 8)], ["flint_mesh"], rewards=[xp(3)]),
    Q("copper", "Copper", [item(f"{ED}:copper_ore_chunk", 4), item("minecraft:copper_ingot", 8)], ["flint_mesh"]),
    Q("gold", "Gold", [item(f"{ED}:gold_ore_chunk", 4), item("minecraft:gold_ingot", 8)], ["flint_mesh"]),
    Q("iron_mesh", "Iron Mesh", [item(f"{ED}:iron_mesh")], ["iron"], shape="hexagon",
      desc="Iron mesh finds gems: Diamonds, Emeralds, Lapis and Redstone. It is also the first mesh that finds Prosperity Shards."),
    Q("stone_hammer", "Better Hammers", [item(f"{ED}:iron_hammer")], ["iron"]),
    Q("redstone", "Redstone", [item("minecraft:redstone", 32)], ["iron_mesh"]),
    Q("diamond", "First Diamond", [item("minecraft:diamond")], ["iron_mesh"], rewards=[xp(5)]),
    Q("prosperity", "Prosperity Shards", [item(f"{MA}:prosperity_shard", 4)], ["iron_mesh"],
      desc="Sifting Gravel with an Iron Mesh or better has a small chance to give Prosperity Shards. "
           "You need them for Infusion Crystals in the Mystical Agriculture chapter."),
    Q("compressed", "Compressed Sieving", [item(f"{ED}:oak_compressed_sieve")], ["iron_mesh"], optional=True,
      desc="Compressed blocks sift into many times the loot. Worth it once you have a cobble generator."),
    Q("mech_sieve", "Mechanical Sieve", [item(f"{ED}:mechanical_sieve")], ["redstone"], shape="gear",
      desc="Runs on FE. You will automate it properly in the Immersive Engineering and Mekanism chapters, "
           "but it is worth keeping in mind now."),
]

# ---------------------------------------------------------------- 3
c = chapter("mystical_breeding", "3. Mystical Breeding", f"{MA}:inferium_essence")
c += [
    Q("inferium_essence", "Inferium Essence", [item(f"{MA}:inferium_essence", 16)], ["sieve"], shape="hexagon", size=1.5,
      desc="Mobs have a 20% chance to drop Inferium Essence. Build a dark spawning platform, or sift Dirt with a String Mesh "
           "for a small chance at it."),
    Q("inferium_seeds", "Inferium Seeds", [item(f"{MA}:inferium_seeds", 2)], ["inferium_essence"],
      desc="8 Inferium Essence around Wheat Seeds. These are the only Mystical Agriculture seeds you can craft. "
           "Every other resource seed has to be bred."),
    Q("crop_sticks", "Crop Sticks", [item("agricraft:wooden_crop_sticks", 16)], ["inferium_essence"],
      desc="Plant seeds on Crop Sticks. Right-click an empty stick with another stick to make Cross Sticks. "
           "When two mature plants touch Cross Sticks, they can breed a child there."),
    Q("analyzer", "Seed Analyzer", [item("agricraft:seed_analyzer"), item("agricraft:journal")], ["crop_sticks"],
      desc="The Analyzer shows a seed's six stats: Growth, Gain, Strength, Resistance, Fertility and Mutativity. "
           "Breed two good parents and the children can inherit better stats, up to 10."),
    Q("first_cross", "The Elements", [item(f"{MA}:air_essence"), item(f"{MA}:earth_essence"),
                                       item(f"{MA}:water_essence"), item(f"{MA}:fire_essence")],
      ["inferium_seeds", "analyzer"], shape="diamond", size=1.5,
      desc="Cross Inferium with vanilla crops:\n- Inferium + Wheat = Air\n- Inferium + Potato = Earth\n"
           "- Inferium + Sugar Cane = Water\n- Inferium + Beetroot = Fire\n\n"
           "The full tree is in docs/ma-crop-tree.md and in EMI under AgriCraft mutations.",
      rewards=[xp(5)]),
    Q("farmland", "Inferium Farmland", [item(f"{MA}:inferium_farmland", 8)], ["first_cross"],
      desc="Higher tier crops only grow on farmland of their tier."),
    Q("tier1", "Stone, Dirt, Wood", [item(f"{MA}:stone_essence"), item(f"{MA}:dirt_essence"), item(f"{MA}:wood_essence")],
      ["first_cross"], desc="Earth + Fire = Stone. Earth + Water = Dirt. Earth + Air = Wood."),
    Q("infusion_crystal", "Infusion Crystal", [item(f"{MA}:infusion_crystal")], ["tier1", "diamond", "prosperity"],
      desc="Needs a Diamond and Prosperity Shards. Turns Inferium Essence into Prudentium, the next tier."),
    Q("prudentium", "Prudentium", [item(f"{MA}:prudentium_essence", 16), item(f"{MA}:prudentium_farmland", 4)],
      ["infusion_crystal", "farmland"]),
    Q("tier2", "Coal and Nature", [item(f"{MA}:coal_essence"), item(f"{MA}:nature_essence")], ["prudentium"],
      desc="Wood + Fire = Coal. Wood + Dirt = Nature."),
    Q("iron_crop", "Iron Crop", [item(f"{MA}:iron_essence", 8)], ["tier2"], shape="diamond", size=1.5,
      desc="Stone + Coal = Iron. Iron is tier 3 and needs Tertium Farmland.", rewards=[xp(10)]),
    Q("stats", "Perfect Seeds", [check()], ["analyzer", "iron_crop"], optional=True,
      desc="Breed any crop up to 10 Growth, 10 Gain and 10 Strength. Gain 10 gives four harvest rolls instead of one."),
    Q("gold_crop", "Gold Crop", [item(f"{MA}:gold_essence", 8)], ["iron_crop"], desc="Iron + Glowstone = Gold. Tier 4."),
    Q("diamond_crop", "Diamond Crop", [item(f"{MA}:diamond_essence", 8)], ["gold_crop"], shape="diamond", size=1.5,
      desc="Gold + Obsidian = Diamond. Tier 5, needs Supremium Farmland.", rewards=[xp(20)]),
    Q("harvester", "Automatic Harvest", [item(f"{MA}:harvester")], ["iron_crop"], optional=True),
]

# ---------------------------------------------------------------- 4
c = chapter("create", "4. Create: First Machines", f"{CR}:cogwheel")
c += [
    Q("andesite_alloy", "Andesite Alloy", [item(f"{CR}:andesite_alloy", 16)], ["iron"], shape="hexagon",
      desc="Andesite and Diorite come from Ex Deorum pebbles. Mix with Iron Nuggets or Zinc Nuggets."),
    Q("water_wheel", "Rotational Power", [item(f"{CR}:water_wheel"), item(f"{CR}:shaft", 8), item(f"{CR}:cogwheel", 4)],
      ["andesite_alloy"]),
    Q("goggles", "Engineer's Goggles", [item(f"{CR}:goggles")], ["water_wheel"], optional=True),
    Q("press", "Mechanical Press", [item(f"{CR}:mechanical_press")], ["water_wheel"]),
    Q("fan", "Encased Fan", [item(f"{CR}:encased_fan")], ["water_wheel"],
      desc="Fans blowing through water wash gravel and sand. Through lava they smelt. Bulk processing for your sieve output."),
    Q("millstone", "Millstone", [item(f"{CR}:millstone")], ["water_wheel"]),
    Q("mixer", "Mixing", [item(f"{CR}:mechanical_mixer"), item(f"{CR}:basin")], ["press"]),
    Q("zinc", "Zinc and Brass", [item(f"{CR}:zinc_ingot", 8), item(f"{CR}:brass_ingot", 8)], ["mixer"],
      desc="Zinc comes from Ex Deorum ore chunks. Mix it with copper in a heated Basin for Brass."),
    Q("auto_sieve", "Automate the Sieve", [check()], ["fan", "press"], shape="gear", size=1.5,
      desc="Feed your cobble generator into a crushing line and sieves. Tick when your ore is coming in without you.",
      rewards=[xp(10)]),
    Q("precision", "Precision Mechanism", [item(f"{CR}:precision_mechanism")], ["zinc"]),
    Q("crafter", "Mechanical Crafting", [item(f"{CR}:mechanical_crafter", 4)], ["precision"], optional=True),
    Q("steam", "Steam Engine", [item(f"{CR}:steam_engine"), item(f"{CR}:blaze_burner")], ["precision"],
      desc="Blaze Burners need a Blaze. You will find them once the Nether is open."),
]

# ---------------------------------------------------------------- 5
c = chapter("resource_animals", "5. Chickens and Bees", "minecraft:egg")
c += [
    Q("chickens", "Resource Chickens", [check()], ["iron"], shape="hexagon",
      desc="Modern Chickens adds chickens that lay resources. Breed two chickens to get a new type, and check their "
           "Growth, Gain and Strength with the Analyzer, just like crops. Tick this when you have a Roost running."),
    Q("chicken_breeder", "Breeding Chickens", [check()], ["chickens"],
      desc="Use the Breeder to cross two chickens. Higher tier chickens need higher tier parents."),
    Q("bees", "Productive Bees", [check()], ["iron"], shape="hexagon",
      desc="Bees that make combs full of ore. Start with an Advanced Beehive and a Bee Nest from your island."),
    Q("bee_breeding", "Bee Genetics", [check()], ["bees"], optional=True,
      desc="Bees breed and mutate too. Their genes control productivity and temper."),
]

# ---------------------------------------------------------------- 6
c = chapter("immersive_engineering", "6. Immersive Engineering", f"{IE}:hammer")
c += [
    Q("manual", "Engineer's Manual", [item(f"{IE}:manual")], ["auto_sieve"], shape="hexagon"),
    Q("hammer_ie", "Engineer's Hammer", [item(f"{IE}:hammer")], ["manual"]),
    Q("coke_oven", "Coke Oven", [item(f"{IE}:cokebrick", 27)], ["hammer_ie"],
      desc="Build the 3x3x3 Coke Oven and form it with the Hammer. Coal becomes Coal Coke."),
    Q("coke", "Coal Coke", [item(f"{IE}:coal_coke", 16)], ["coke_oven"]),
    Q("blast_furnace", "Blast Furnace", [item(f"{IE}:blastbrick", 27)], ["coke"]),
    Q("steel", "Steel", [item(f"{IE}:ingot_steel", 16)], ["blast_furnace"], shape="diamond", size=1.5, rewards=[xp(10)]),
    Q("dynamo", "Kinetic Dynamo", [item(f"{IE}:dynamo")], ["steel"],
      desc="Turns Create rotation into power. Your first real electricity."),
    Q("wires", "Power Grid", [item(f"{IE}:connector_lv", 4), item(f"{IE}:capacitor_lv")], ["dynamo"]),
    Q("engineering", "Engineering Blocks", [item(f"{IE}:light_engineering", 8), item(f"{IE}:heavy_engineering", 8)], ["steel"]),
    Q("crusher", "Crusher", [check()], ["engineering", "wires"], desc="Form the Crusher multiblock. Ore doubling."),
    Q("metal_press", "Metal Press", [check()], ["engineering", "wires"], desc="Form the Metal Press. Plates, rods and gears."),
    Q("arc_furnace", "Arc Furnace", [check()], ["crusher", "metal_press"], shape="gear", size=1.5,
      desc="Form the Arc Furnace. Alloys and better ore processing.", rewards=[xp(15)]),
    Q("cloche", "Garden Cloche", [item(f"{IE}:cloche")], ["wires"], optional=True,
      desc="Grows plants with power and water. A compact farm for your bred crops."),
]

# ---------------------------------------------------------------- 7
c = chapter("mekanism", "7. Mekanism and Power", f"{MEK}:steel_casing")
c += [
    Q("osmium", "Osmium", [item(f"{MEK}:ingot_osmium", 16)], ["arc_furnace"], shape="hexagon",
      desc="Breed the Osmium crop (Iron + Tin) or sift for it."),
    Q("casing", "Steel Casing", [item(f"{MEK}:steel_casing")], ["osmium"]),
    Q("enrichment", "Enrichment Chamber", [item(f"{MEK}:enrichment_chamber")], ["casing"], desc="2x ore processing."),
    Q("purification", "Purification Chamber", [item(f"{MEK}:purification_chamber")], ["enrichment"], desc="3x ore processing."),
    Q("injection", "Chemical Injection", [item(f"{MEK}:chemical_injection_chamber")], ["purification"], desc="4x ore processing."),
    Q("five_x", "Five Times the Ore", [item(f"{MEK}:chemical_dissolution_chamber"), item(f"{MEK}:chemical_washer"),
                                        item(f"{MEK}:chemical_crystallizer")], ["injection"], shape="diamond", size=1.5,
      rewards=[xp(20)]),
    Q("energy_cube", "Energy Storage", [item(f"{MEK}:basic_energy_cube")], ["casing"]),
    Q("gas_gen", "Gas-Burning Generator", [item("mekanismgenerators:gas_burning_generator")], ["energy_cube"], optional=True),
    Q("powah_orb", "Energizing Orb", [item("powah:energizing_orb"), item("powah:energizing_rod_basic")], ["casing"],
      desc="Powah uses energy to infuse crystals. Its reactors and generators scale well into late game."),
    Q("powah_crystals", "Powah Crystals", [item("powah:crystal_blazing"), item("powah:crystal_niotic")], ["powah_orb"]),
    Q("powah_reactor", "Powah Reactor", [item("powah:reactor_basic", 36)], ["powah_crystals"], optional=True),
    Q("fission", "Fission", [item("mekanismgenerators:fission_reactor_casing", 16)], ["five_x"], optional=True),
]

# ---------------------------------------------------------------- 8
c = chapter("storage", "8. Storage and Logistics", "ae2:controller")
c += [
    Q("backpack", "Backpack", [item("sophisticatedbackpacks:backpack")], ["iron"], shape="hexagon"),
    Q("drawers", "Drawers", [item("functionalstorage:oak_1", 4), item("functionalstorage:storage_controller")], ["backpack"]),
    Q("pipez", "Pipes", [item("pipez:item_pipe", 16), item("pipez:energy_pipe", 16)], ["backpack"]),
    Q("certus", "Certus Quartz", [item("ae2:certus_quartz_crystal", 16)], ["pipez", "five_x"],
      desc="Breed the Certus Quartz crop (Nether Quartz + Silicon)."),
    Q("inscriber", "Inscriber", [item("ae2:inscriber")], ["certus"]),
    Q("processors", "Processors", [item("ae2:logic_processor"), item("ae2:calculation_processor"),
                                   item("ae2:engineering_processor")], ["inscriber"]),
    Q("me_network", "ME Network", [item("ae2:controller"), item("ae2:drive"), item("ae2:terminal")], ["processors"],
      shape="diamond", size=1.5, rewards=[xp(15)]),
    Q("autocraft", "Autocrafting", [item("ae2:pattern_provider"), item("ae2:crafting_unit")], ["me_network"],
      desc="Patterns and a Crafting CPU let the network craft for you."),
]

# ---------------------------------------------------------------- 9
c = chapter("gear", "9. Flight and Building", "angelring:angel_ring")
c += [
    Q("jetpack", "Jetpack", [item("ironjetpacks:strap"), item("ironjetpacks:basic_coil")], ["steel"], shape="hexagon",
      desc="Iron Jetpacks get you around the island early on."),
    Q("angel_ring", "Angel Ring", [item("angelring:angel_ring")], ["jetpack"], shape="diamond", size=1.5,
      desc="Creative flight, paid for with XP while you fly. Your first real flight.", rewards=[xp(10)]),
    Q("building_gadget", "Building Gadget", [item("buildinggadgets2:gadget_building")], ["diamond"], shape="hexagon",
      desc="Places rows, walls and floors from blocks in your inventory."),
    Q("exchanger", "Exchanging Gadget", [item("buildinggadgets2:gadget_exchanging")], ["building_gadget"]),
    Q("copy_paste", "Copy Paste Gadget", [item("buildinggadgets2:gadget_copy_paste")], ["exchanger"]),
    Q("wands", "Construction Wands", [check()], ["building_gadget"], optional=True,
      desc="RE:Constructed Wands extends walls and floors with one click."),
    Q("meka", "MekaSuit Flight", [item(f"{MEK}:mekasuit_bodyarmor")], ["angel_ring", "five_x"], shape="gear",
      desc="Add a Gravitational Modulating Unit to the MekaSuit for flight that doesn't cost XP."),
]

# ---------------------------------------------------------------- 10
c = chapter("beyond_the_wither", "10. Beyond the Wither", "minecraft:nether_star")
c += [
    Q("nether", "The Nether", [dim("minecraft:the_nether")], ["me_network"], shape="hexagon"),
    Q("blaze", "Blazes", [item("minecraft:blaze_rod", 8)], ["nether"]),
    Q("wither_skulls", "Wither Skulls", [item("minecraft:wither_skeleton_skull", 3)], ["nether"],
      desc="Or breed the Wither Skeleton crop (Skeleton + Blaze)."),
    Q("wither", "Kill the Wither", [kill("minecraft:wither")], ["wither_skulls", "blaze"], shape="diamond", size=2.0,
      rewards=[xp(30)]),
    Q("star_crop", "Nether Star Crop", [item("mysticalagradditions:nether_star_shard")], ["wither"],
      desc="Mystical Agradditions crops sit above Supremium. They are crafted normally, not bred."),
    Q("end", "The End", [dim("minecraft:the_end")], ["wither"]),
    Q("dragon", "Kill the Dragon", [kill("minecraft:ender_dragon")], ["end"], shape="diamond", size=2.0, rewards=[xp(30)]),
    Q("draconium", "Draconium", [item("draconicevolution:draconium_ingot", 16)], ["end"],
      desc="Breed the Draconium crop (End + Diamond) for a steady supply."),
    Q("fusion", "Fusion Crafting", [item("draconicevolution:crafting_core")], ["draconium"],
      desc="Draconic Evolution's top items are made in a Fusion Crafting setup with injectors around a core."),
    Q("draconium_core", "Draconium Core", [item("draconicevolution:draconium_core", 4)], ["fusion"]),
    Q("wyvern_core", "Wyvern Core", [item("draconicevolution:wyvern_core")], ["draconium_core", "dragon"]),
    Q("wyvern_chest", "Wyvern Chestpiece", [item("draconicevolution:wyvern_chestpiece")], ["wyvern_core"],
      desc="Creative flight, powered by RF."),
    Q("energy_core", "Energy Core", [item("draconicevolution:energy_core"), item("draconicevolution:energy_pylon", 2)],
      ["wyvern_core"]),
    Q("awakened", "Awakened Draconium", [item("draconicevolution:awakened_draconium_ingot", 4)], ["wyvern_core"]),
    Q("draconic_core", "Draconic Core", [item("draconicevolution:awakened_core")], ["awakened"]),
    Q("draconic_chest", "Draconic Chestpiece", [item("draconicevolution:draconic_chestpiece")], ["draconic_core"],
      shape="gear", size=1.5),
    Q("chaos", "Chaos Guardian", [item("draconicevolution:chaos_shard")], ["draconic_core"], shape="diamond", size=2.0,
      desc="The Chaos Guardian waits in the End. Its shards make the Chaotic tier.", rewards=[xp(50)]),
    Q("reactor", "Draconic Reactor", [item("draconicevolution:reactor_stabilizer", 4), item("draconicevolution:reactor_injector")],
      ["chaos", "energy_core"], optional=True),
]

# ---------------------------------------------------------------- 11
c = chapter("new_worlds", "11. New Worlds", "rftoolsdim:dimension_builder")
c += [
    Q("shards", "Dimensional Shards", [item("rftoolsbase:dimensionalshard", 16)], ["me_network", "wither"], shape="hexagon"),
    Q("machine_frame", "Machine Frame", [item("rftoolsbase:machine_frame")], ["shards"]),
    Q("researcher", "Research", [item("rftoolsdim:researcher"), item("rftoolsdim:dimlet_workbench")], ["machine_frame"],
      desc="Research Knowledge from the world, then turn it into Dimlets."),
    Q("dimlets", "Dimlets", [item("rftoolsdim:empty_dimlet", 16)], ["researcher"]),
    Q("builder", "Dimension Builder", [item("rftoolsdim:dimension_builder")], ["dimlets"]),
    Q("power", "Power a World", [item("rftoolspower:dimensionalcell_advanced")], ["builder"],
      desc="Dimensions drain power every tick. Your whole factory has to keep up."),
    Q("first_dim", "Your First Dimension", [item("rftoolsdim:realized_dimension_tab")], ["power"], shape="diamond", size=2.0,
      rewards=[xp(30)]),
    Q("ec_tables", "Extended Crafting", [item("extendedcrafting:black_iron_ingot", 8)], ["wither"], shape="hexagon"),
    Q("ec_components", "Ender and Crystaltine", [item("extendedcrafting:enhanced_ender_ingot", 8),
                                                 item("extendedcrafting:crystaltine_ingot", 8)], ["ec_tables"]),
    Q("ultimate", "The Ultimate Catalyst", [item("extendedcrafting:the_ultimate_catalyst")], ["ec_components", "first_dim", "chaos_link", "chaos"],
      shape="gear", size=1.5),
    Q("chaos_link", "Chaotic Power", [item("draconicevolution:chaotic_core")], ["ec_tables"],
      desc="The Chaotic Core from Draconic Evolution feeds the final crafts."),
    Q("creative", "Creative Power", [item("powah:energy_cell_creative")], ["ultimate"], shape="gear", size=3.0,
      desc="The end of the book: infinite power, crafted the hard way.", rewards=[xp(100)]),
]
