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
c = chapter("island_life", "1. Stranded", f"{ED}:crook")
c += [
    Q("welcome", "Well, Here We Are", [check()], shape="gear", size=2.0,
      desc="One tree. A bit of dirt. That's the whole world for now.\n\n"
           "Don't punch the tree yet. Seriously. Get some saplings out of it first, or you'll be starting over.\n\n"
           "The book goes left to right. Quests open up as you finish the ones before them, and the faded ones are optional.",
      rewards=[give("minecraft:bread", 8)]),
    Q("crook", "Crook", [item(f"{ED}:crook")], ["welcome"],
      desc="Hit leaves with this instead of your fist. Way more saplings, and every so often a Silkworm."),
    Q("barrel", "Rot Barrel", [item(f"{ED}:oak_barrel")], ["welcome"],
      desc="Throw leaves, saplings and old food in here and wait. You get dirt. It's slow, so make a few."),
    Q("dirt", "Room to Breathe", [item("minecraft:dirt", 32)], ["barrel"],
      desc="Enough to stop worrying about falling off the edge.",
      rewards=[xp(2)]),
    Q("silkworm", "Worms!", [item(f"{ED}:silkworm")], ["crook"],
      desc="Put it on some leaves and let it spread. Crook the infested leaves for string."),
    Q("string", "String", [item("minecraft:string", 8)], ["silkworm"],
      desc="You'll want a lot more of this than you think. Mesh, wool, the works."),
    Q("cobble", "Cobble", [item("minecraft:cobblestone", 64)], ["welcome"],
      desc="Water on one side, lava on the other. Same trick as always, you just have to make both yourself first."),
    Q("water_crucible", "Leaf Soup", [item(f"{ED}:oak_crucible")], ["crook"],
      desc="A wooden crucible melts leaves down into water. Stick a torch underneath and it goes faster."),
    Q("hammer", "Smash", [item(f"{ED}:wooden_hammer")], ["cobble"],
      desc="Cobble to gravel, gravel to sand, sand to dust. Everything you sift starts here."),
    Q("gravel", "A Pile of Rubble", [item("minecraft:gravel", 32), item("minecraft:sand", 32), item(f"{ED}:dust", 16)], ["hammer"],
      rewards=[xp(3)]),
    Q("sieve", "The Sieve", [item(f"{ED}:oak_sieve"), item(f"{ED}:string_mesh")], ["string", "dirt"], shape="hexagon", size=1.5,
      desc="This is going to be your best friend for a while. Dirt, gravel, sand and dust all have stuff hiding in them.\n\n"
           "String mesh for dirt to start. Better meshes find better loot."),
    Q("porcelain", "Porcelain", [item(f"{ED}:porcelain_clay_ball", 8)], ["sieve", "gravel"],
      desc="Clay plus bone meal. You get clay by dropping dust into a barrel of water."),
    Q("lava_crucible", "Hot Pot", [item(f"{ED}:porcelain_crucible")], ["porcelain"],
      desc="Bake the unfired one in a furnace. Fill it with cobble and set it over something hot (a torch works, lava works better)."),
    Q("cobblegen", "Infinite Rocks", [check()], ["lava_crucible", "water_crucible"], shape="diamond",
      desc="Build a cobble generator and tick this once it's running. Congrats, you're no longer poor.", rewards=[xp(5)]),
]

# ---------------------------------------------------------------- 2
c = chapter("ores_from_dust", "2. Sifting", f"{ED}:iron_ore_chunk")
c += [
    Q("flint_mesh", "Flint Mesh", [item(f"{ED}:flint_mesh")], ["sieve"], shape="hexagon",
      desc="Swap the string mesh for this and run gravel through. You'll start getting little ore pieces. Four pieces make a chunk, smelt the chunk."),
    Q("iron", "Iron", [item(f"{ED}:iron_ore_chunk", 4), item("minecraft:iron_ingot", 8)], ["flint_mesh"],
      desc="Finally. Buckets.", rewards=[xp(3)]),
    Q("copper", "Copper", [item(f"{ED}:copper_ore_chunk", 4), item("minecraft:copper_ingot", 8)], ["flint_mesh"]),
    Q("gold", "Gold", [item(f"{ED}:gold_ore_chunk", 4), item("minecraft:gold_ingot", 8)], ["flint_mesh"]),
    Q("iron_mesh", "Iron Mesh", [item(f"{ED}:iron_mesh")], ["iron"], shape="hexagon",
      desc="Now gravel starts coughing up diamonds, lapis, redstone and emeralds. Also Prosperity Shards, which you'll need later for farming."),
    Q("stone_hammer", "A Hammer That Lasts", [item(f"{ED}:iron_hammer")], ["iron"],
      desc="Wooden hammers break if you look at them wrong."),
    Q("redstone", "Redstone", [item("minecraft:redstone", 32)], ["iron_mesh"]),
    Q("diamond", "Shiny", [item("minecraft:diamond")], ["iron_mesh"],
      desc="Your first diamond came out of a pile of gravel. Don't think about it too hard.", rewards=[xp(5)]),
    Q("prosperity", "Prosperity Shards", [item(f"{MA}:prosperity_shard", 4)], ["iron_mesh"],
      desc="Rare drop from gravel on an iron mesh or better. There's no prosperity ore out here, so this is the only way. "
           "Hang onto them, the farming chapter needs them for Infusion Crystals."),
    Q("compressed", "Bigger Sieve", [item(f"{ED}:oak_compressed_sieve")], ["iron_mesh"], optional=True,
      desc="Takes compressed blocks and gives a whole stack's worth of loot per sift. Saves your wrists."),
    Q("mech_sieve", "Let a Machine Do It", [item(f"{ED}:mechanical_sieve")], ["redstone"], shape="gear",
      desc="Runs on FE. You won't have proper power for a bit, but it's worth knowing this exists."),
]

# ---------------------------------------------------------------- 3
c = chapter("mystical_breeding", "3. Crop Sticks", f"{MA}:inferium_essence")
c += [
    Q("inferium_essence", "Inferium", [item(f"{MA}:inferium_essence", 16)], ["sieve"], shape="hexagon", size=1.5,
      desc="Mobs drop it sometimes, roughly one in five kills. You can also get the odd bit from sifting dirt, but a dark mob platform is a lot faster."),
    Q("inferium_seeds", "The Only Seed You Can Craft", [item(f"{MA}:inferium_seeds", 2)], ["inferium_essence"],
      desc="Eight essence around a wheat seed. Every other resource seed in this pack has to be bred. No shortcuts."),
    Q("crop_sticks", "Crop Sticks", [item("agricraft:wooden_crop_sticks", 16)], ["inferium_essence"],
      desc="Plant on sticks, not dirt. Click an empty stick with another stick to make a cross. "
           "Two grown plants next to a cross can make a baby there. Sometimes it's a new plant."),
    Q("analyzer", "Know Your Seeds", [item("agricraft:seed_analyzer"), item("agricraft:journal")], ["crop_sticks"],
      desc="Shows the six stats on a seed. Growth, Gain and Strength are the ones you care about early. "
           "Cross good parents and the kids can come out better. 10 is the cap."),
    Q("first_cross", "The Elements", [item(f"{MA}:air_essence"), item(f"{MA}:earth_essence"),
                                      item(f"{MA}:water_essence"), item(f"{MA}:fire_essence")],
      ["inferium_seeds", "analyzer"], shape="diamond", size=1.5,
      desc="Cross inferium with normal crops:\n- Wheat for Air\n- Potato for Earth\n- Sugar Cane for Water\n- Beetroot for Fire\n\n"
           "Everything else comes from these. EMI shows every cross if you look up a seed.",
      rewards=[xp(5)]),
    Q("farmland", "Proper Farmland", [item(f"{MA}:inferium_farmland", 8)], ["first_cross"],
      desc="Better crops sulk on regular dirt. Each tier wants its own farmland."),
    Q("tier1", "Stone, Dirt and Wood", [item(f"{MA}:stone_essence"), item(f"{MA}:dirt_essence"), item(f"{MA}:wood_essence")],
      ["first_cross"], desc="Earth and Fire make Stone. Earth and Water make Dirt. Earth and Air make Wood."),
    Q("infusion_crystal", "Infusion Crystal", [item(f"{MA}:infusion_crystal")], ["tier1", "diamond", "prosperity"],
      desc="Diamond in the middle, prosperity shards and inferium around it. Lets you upgrade essence to the next tier."),
    Q("prudentium", "Prudentium", [item(f"{MA}:prudentium_essence", 16), item(f"{MA}:prudentium_farmland", 4)],
      ["infusion_crystal", "farmland"]),
    Q("tier2", "Coal and Nature", [item(f"{MA}:coal_essence"), item(f"{MA}:nature_essence")], ["prudentium"],
      desc="Wood and Fire make Coal. Wood and Dirt make Nature."),
    Q("iron_crop", "Iron Grows on Trees Now", [item(f"{MA}:iron_essence", 8)], ["tier2"], shape="diamond", size=1.5,
      desc="Well, on sticks. Stone and Coal. You'll need Tertium farmland for it.", rewards=[xp(10)]),
    Q("stats", "10/10/10", [check()], ["analyzer", "iron_crop"], optional=True,
      desc="Get any crop to 10 Growth, 10 Gain and 10 Strength. Max Gain roughly quadruples what you harvest. Worth the effort."),
    Q("gold_crop", "Gold", [item(f"{MA}:gold_essence", 8)], ["iron_crop"], desc="Iron and Glowstone."),
    Q("diamond_crop", "Diamonds, Farmed", [item(f"{MA}:diamond_essence", 8)], ["gold_crop"], shape="diamond", size=1.5,
      desc="Gold and Obsidian, on Supremium farmland. Took a while, huh.", rewards=[xp(20)]),
    Q("harvester", "Stop Clicking Crops", [item(f"{MA}:harvester")], ["iron_crop"], optional=True),
]

# ---------------------------------------------------------------- 4
c = chapter("create", "4. Create", f"{CR}:cogwheel")
c += [
    Q("andesite_alloy", "Andesite Alloy", [item(f"{CR}:andesite_alloy", 16)], ["iron"], shape="hexagon",
      desc="Andesite and diorite come from pebbles in the sieve. Mix with iron nuggets. You're going to need stacks of this."),
    Q("water_wheel", "Make It Spin", [item(f"{CR}:water_wheel"), item(f"{CR}:shaft", 8), item(f"{CR}:cogwheel", 4)],
      ["andesite_alloy"]),
    Q("goggles", "Goggles", [item(f"{CR}:goggles")], ["water_wheel"], optional=True,
      desc="Shows you speed and stress when you look at stuff. Make these, trust me."),
    Q("press", "Press", [item(f"{CR}:mechanical_press")], ["water_wheel"]),
    Q("fan", "Fans", [item(f"{CR}:encased_fan")], ["water_wheel"],
      desc="Blow through water to wash things, through lava to cook them. Bulk washing gravel is the big one here."),
    Q("millstone", "Millstone", [item(f"{CR}:millstone")], ["water_wheel"]),
    Q("mixer", "Mixer", [item(f"{CR}:mechanical_mixer"), item(f"{CR}:basin")], ["press"]),
    Q("zinc", "Brass", [item(f"{CR}:zinc_ingot", 8), item(f"{CR}:brass_ingot", 8)], ["mixer"],
      desc="Zinc comes from the sieve like everything else. Mix it with copper over heat."),
    Q("auto_sieve", "Hands Off", [check()], ["fan", "press"], shape="gear", size=1.5,
      desc="Hook your cobble gen up to a crushing and sifting line. Tick this when ore shows up in a chest without you touching anything.",
      rewards=[xp(10)]),
    Q("precision", "Precision Mechanism", [item(f"{CR}:precision_mechanism")], ["zinc"]),
    Q("crafter", "Big Crafting", [item(f"{CR}:mechanical_crafter", 4)], ["precision"], optional=True),
    Q("steam", "Steam", [item(f"{CR}:steam_engine"), item(f"{CR}:blaze_burner")], ["precision"],
      desc="Blaze burners need an actual blaze inside. That has to wait until you get to the Nether."),
]

# ---------------------------------------------------------------- 5
c = chapter("resource_animals", "5. Chickens and Bees", "minecraft:egg")
c += [
    Q("chickens", "Chickens", [check()], ["iron"], shape="hexagon",
      desc="Some of these chickens lay iron. Don't ask. They have stats just like your crops, and you can check them the same way. Tick this when you've got a roost running."),
    Q("chicken_breeder", "Chicken Matchmaking", [check()], ["chickens"],
      desc="Put two chickens in the breeder and see what comes out. Better chickens need better parents."),
    Q("bees", "Bees", [check()], ["iron"], shape="hexagon",
      desc="Bees that make ore combs. Grab a nest, build an advanced hive, go from there."),
    Q("bee_breeding", "Bee Genetics", [check()], ["bees"], optional=True,
      desc="They breed and mutate too. Some of them are grumpy, so wear a suit."),
]

# ---------------------------------------------------------------- 6
c = chapter("immersive_engineering", "6. Immersive Engineering", f"{IE}:hammer")
c += [
    Q("manual", "Read the Manual", [item(f"{IE}:manual")], ["auto_sieve"], shape="hexagon",
      desc="Seriously, it's a good manual. All the multiblock layouts are in there."),
    Q("hammer_ie", "Engineer's Hammer", [item(f"{IE}:hammer")], ["manual"],
      desc="Build a multiblock, whack it with this, and it forms."),
    Q("coke_oven", "Coke Oven", [item(f"{IE}:cokebrick", 27)], ["hammer_ie"],
      desc="3x3x3 of coke bricks. Coal goes in, coal coke and creosote come out."),
    Q("coke", "Coal Coke", [item(f"{IE}:coal_coke", 16)], ["coke_oven"]),
    Q("blast_furnace", "Blast Furnace", [item(f"{IE}:blastbrick", 27)], ["coke"]),
    Q("steel", "Steel", [item(f"{IE}:ingot_steel", 16)], ["blast_furnace"], shape="diamond", size=1.5,
      desc="Iron and coke, and a bit of patience.", rewards=[xp(10)]),
    Q("dynamo", "Spin to Power", [item(f"{IE}:dynamo")], ["steel"],
      desc="Bolt this onto a Create shaft and you've got electricity."),
    Q("wires", "Wiring It Up", [item(f"{IE}:connector_lv", 4), item(f"{IE}:capacitor_lv")], ["dynamo"]),
    Q("engineering", "Engineering Blocks", [item(f"{IE}:light_engineering", 8), item(f"{IE}:heavy_engineering", 8)], ["steel"]),
    Q("crusher", "Crusher", [check()], ["engineering", "wires"], desc="Build and form it. Doubles your ore."),
    Q("metal_press", "Metal Press", [check()], ["engineering", "wires"], desc="Plates, rods, gears. Everything wants plates."),
    Q("arc_furnace", "Arc Furnace", [check()], ["crusher", "metal_press"], shape="gear", size=1.5,
      desc="The big one. Alloys and better ore processing. Uses a lot of power, so build your grid first.", rewards=[xp(15)]),
    Q("cloche", "Garden Cloche", [item(f"{IE}:cloche")], ["wires"], optional=True,
      desc="Grows a plant in a box with power and water. Good for your best bred crops."),
]

# ---------------------------------------------------------------- 7
c = chapter("mekanism", "7. Mekanism", f"{MEK}:steel_casing")
c += [
    Q("osmium", "Osmium", [item(f"{MEK}:ingot_osmium", 16)], ["arc_furnace"], shape="hexagon",
      desc="Breed it (Iron and Tin) or sift for it. Breeding is less annoying long term."),
    Q("casing", "Steel Casing", [item(f"{MEK}:steel_casing")], ["osmium"]),
    Q("enrichment", "Enrichment Chamber", [item(f"{MEK}:enrichment_chamber")], ["casing"], desc="Two ingots per ore."),
    Q("purification", "Purification Chamber", [item(f"{MEK}:purification_chamber")], ["enrichment"], desc="Three."),
    Q("injection", "Chemical Injection", [item(f"{MEK}:chemical_injection_chamber")], ["purification"], desc="Four."),
    Q("five_x", "Five", [item(f"{MEK}:chemical_dissolution_chamber"), item(f"{MEK}:chemical_washer"),
                         item(f"{MEK}:chemical_crystallizer")], ["injection"], shape="diamond", size=1.5,
      desc="Five ingots per ore. It's a lot of machines and a lot of pipes. Totally worth it.", rewards=[xp(20)]),
    Q("energy_cube", "Battery", [item(f"{MEK}:basic_energy_cube")], ["casing"]),
    Q("gas_gen", "Burning Gas", [item("mekanismgenerators:gas_burning_generator")], ["energy_cube"], optional=True),
    Q("powah_orb", "Energizing Orb", [item("powah:energizing_orb"), item("powah:energizing_rod_basic")], ["casing"],
      desc="Powah's crafting station. Power goes into the rods, items go on the orb, crystals come out."),
    Q("powah_crystals", "Crystals", [item("powah:crystal_blazing"), item("powah:crystal_niotic")], ["powah_orb"]),
    Q("powah_reactor", "Powah Reactor", [item("powah:reactor_basic", 36)], ["powah_crystals"], optional=True,
      desc="Uranium in, a silly amount of power out."),
    Q("fission", "Fission", [item("mekanismgenerators:fission_reactor_casing", 16)], ["five_x"], optional=True,
      desc="If you're feeling brave. Keep it cool."),
]

# ---------------------------------------------------------------- 8
c = chapter("storage", "8. Storage", "ae2:controller")
c += [
    Q("backpack", "Backpack", [item("sophisticatedbackpacks:backpack")], ["iron"], shape="hexagon",
      desc="Your inventory is already full, isn't it."),
    Q("drawers", "Drawers", [item("functionalstorage:oak_1", 4), item("functionalstorage:storage_controller")], ["backpack"],
      desc="Cheap bulk storage. Good for cobble, dirt, all the sieve junk."),
    Q("pipez", "Pipes", [item("pipez:item_pipe", 16), item("pipez:energy_pipe", 16)], ["backpack"]),
    Q("certus", "Certus Quartz", [item("ae2:certus_quartz_crystal", 16)], ["pipez", "five_x"],
      desc="Breed it from Nether Quartz and Silicon."),
    Q("inscriber", "Inscriber", [item("ae2:inscriber")], ["certus"]),
    Q("processors", "Processors", [item("ae2:logic_processor"), item("ae2:calculation_processor"),
                                   item("ae2:engineering_processor")], ["inscriber"]),
    Q("me_network", "ME System", [item("ae2:controller"), item("ae2:drive"), item("ae2:terminal")], ["processors"],
      shape="diamond", size=1.5, desc="One terminal, everything you own. Feels good.", rewards=[xp(15)]),
    Q("autocraft", "Autocrafting", [item("ae2:pattern_provider"), item("ae2:crafting_unit")], ["me_network"],
      desc="Teach it a recipe once, never craft it by hand again."),
]

# ---------------------------------------------------------------- 9
c = chapter("gear", "9. Getting Around", "angelring:angel_ring")
c += [
    Q("jetpack", "Jetpack", [item("ironjetpacks:strap"), item("ironjetpacks:basic_coil")], ["steel"], shape="hexagon",
      desc="Falling into the void gets old. This helps."),
    Q("angel_ring", "Angel Ring", [item("angelring:angel_ring")], ["jetpack"], shape="diamond", size=1.5,
      desc="Creative flight. It eats your XP while you fly, so keep a mob farm going.", rewards=[xp(10)]),
    Q("building_gadget", "Building Gadget", [item("buildinggadgets2:gadget_building")], ["diamond"], shape="hexagon",
      desc="Walls, floors and pillars from whatever's in your inventory. Your island is about to get a lot bigger."),
    Q("exchanger", "Exchanging Gadget", [item("buildinggadgets2:gadget_exchanging")], ["building_gadget"],
      desc="Swap a whole wall of cobble for something nicer in one go."),
    Q("copy_paste", "Copy Paste", [item("buildinggadgets2:gadget_copy_paste")], ["exchanger"]),
    Q("wands", "Building Wands", [check()], ["building_gadget"], optional=True,
      desc="Simpler than gadgets. Click a wall, it gets longer."),
    Q("meka", "MekaSuit", [item(f"{MEK}:mekasuit_bodyarmor")], ["angel_ring", "five_x"], shape="gear",
      desc="Add a Gravitational Modulating Unit and you can fly on power instead of XP."),
]

# ---------------------------------------------------------------- 10
c = chapter("beyond_the_wither", "10. After the Wither", "minecraft:nether_star")
c += [
    Q("nether", "The Nether", [dim("minecraft:the_nether")], ["me_network"], shape="hexagon",
      desc="Bring a bucket of water. Oh wait."),
    Q("blaze", "Blaze Rods", [item("minecraft:blaze_rod", 8)], ["nether"]),
    Q("wither_skulls", "Three Skulls", [item("minecraft:wither_skeleton_skull", 3)], ["nether"],
      desc="Hunt them, or breed the Wither Skeleton crop (Skeleton and Blaze) and skip the fortress."),
    Q("wither", "The Wither", [kill("minecraft:wither")], ["wither_skulls", "blaze"], shape="diamond", size=2.0,
      desc="Don't fight it next to your base.", rewards=[xp(30)]),
    Q("star_crop", "Nether Star Crop", [item("mysticalagradditions:nether_star_shard")], ["wither"],
      desc="Yes, you can farm nether stars. These crops are crafted normally, not bred."),
    Q("end", "The End", [dim("minecraft:the_end")], ["wither"]),
    Q("dragon", "The Dragon", [kill("minecraft:ender_dragon")], ["end"], shape="diamond", size=2.0,
      desc="You'll want the heart for later.", rewards=[xp(30)]),
    Q("draconium", "Draconium", [item("draconicevolution:draconium_ingot", 16)], ["end"],
      desc="Breed the Draconium crop (End and Diamond) so you never have to go looking for it."),
    Q("fusion", "Fusion Crafting", [item("draconicevolution:crafting_core")], ["draconium"],
      desc="A core in the middle, injectors around it. Most of Draconic gets made here."),
    Q("draconium_core", "Draconium Core", [item("draconicevolution:draconium_core", 4)], ["fusion"]),
    Q("wyvern_core", "Wyvern Core", [item("draconicevolution:wyvern_core")], ["draconium_core", "dragon"]),
    Q("wyvern_chest", "Wyvern Chestpiece", [item("draconicevolution:wyvern_chestpiece")], ["wyvern_core"],
      desc="Flight on RF, and a shield that actually works."),
    Q("energy_core", "Energy Core", [item("draconicevolution:energy_core"), item("draconicevolution:energy_pylon", 2)],
      ["wyvern_core"], desc="A battery the size of a house."),
    Q("awakened", "Awakened Draconium", [item("draconicevolution:awakened_draconium_ingot", 4)], ["wyvern_core"]),
    Q("draconic_core", "Draconic Core", [item("draconicevolution:awakened_core")], ["awakened"]),
    Q("draconic_chest", "Draconic Chestpiece", [item("draconicevolution:draconic_chestpiece")], ["draconic_core"],
      shape="gear", size=1.5),
    Q("chaos", "Chaos Guardian", [item("draconicevolution:chaos_shard")], ["draconic_core"], shape="diamond", size=2.0,
      desc="It's in the End, on its own island. It hits very hard. Bring the Draconic armor.", rewards=[xp(50)]),
    Q("reactor", "Draconic Reactor", [item("draconicevolution:reactor_stabilizer", 4), item("draconicevolution:reactor_injector")],
      ["chaos", "energy_core"], optional=True,
      desc="Absurd power. It can also delete a good chunk of your base if you get it wrong. Build it far away."),
]

# ---------------------------------------------------------------- 11
c = chapter("new_worlds", "11. Making Worlds", "rftoolsdim:dimension_builder")
c += [
    Q("shards", "Dimensional Shards", [item("rftoolsbase:dimensionalshard", 16)], ["me_network", "wither"], shape="hexagon"),
    Q("machine_frame", "Machine Frame", [item("rftoolsbase:machine_frame")], ["shards"]),
    Q("researcher", "Research", [item("rftoolsdim:researcher"), item("rftoolsdim:dimlet_workbench")], ["machine_frame"],
      desc="Collect knowledge from the world and turn it into dimlets. Dimlets are the ingredients of a dimension."),
    Q("dimlets", "Dimlets", [item("rftoolsdim:empty_dimlet", 16)], ["researcher"]),
    Q("builder", "Dimension Builder", [item("rftoolsdim:dimension_builder")], ["dimlets"]),
    Q("power", "Feeding It", [item("rftoolspower:dimensionalcell_advanced")], ["builder"],
      desc="A dimension drains power every tick, forever. If your factory can't keep up, the world dies."),
    Q("first_dim", "A World of Your Own", [item("rftoolsdim:realized_dimension_tab")], ["power"], shape="diamond", size=2.0,
      desc="You started on one tree. Now you're making planets.", rewards=[xp(30)]),
    Q("ec_tables", "Extended Crafting", [item("extendedcrafting:black_iron_ingot", 8)], ["wither"], shape="hexagon",
      desc="Bigger crafting tables for bigger recipes."),
    Q("ec_components", "Ender and Crystaltine", [item("extendedcrafting:enhanced_ender_ingot", 8),
                                                 item("extendedcrafting:crystaltine_ingot", 8)], ["ec_tables"]),
    Q("ultimate", "The Ultimate Catalyst", [item("extendedcrafting:the_ultimate_catalyst")],
      ["ec_components", "first_dim", "chaos_link", "chaos"], shape="gear", size=1.5),
    Q("chaos_link", "Chaotic Core", [item("draconicevolution:chaotic_core")], ["ec_tables"],
      desc="Chaos shards go in here. The last few recipes all need one."),
    Q("creative", "Unlimited Power", [item("powah:energy_cell_creative")], ["ultimate"], shape="gear", size=3.0,
      desc="That's the book. Infinite power, and you made every bit of it from one tree and some dirt. Nice work.",
      rewards=[xp(100)]),
]
