"""Quest descriptions for the tech pack, keyed by quest key.

Every quest needs one (gen-quests.py fails otherwise). The rule: make it a bit
funny, but always tell the player how to actually finish the quest.
Use \\n for a line break and \\n\\n for a new paragraph.
"""

DESC = {
    # ------------------------------------------------------------ 1. Stranded
    "welcome": "One tree. A bit of dirt. That's the whole world, and you're in charge of it now. Good luck.\n\n"
               "Before you punch that tree, get saplings out of its leaves. Lose the tree with no sapling and you're starting over.\n\n"
               "The book reads left to right. Finishing a quest opens the next ones. Faded quests are optional.\n\n"
               "Click the checkmark to claim some bread, then do the little square quest for the island you picked on the left. Ignore the other four.",
    "start_classic": "The comfy start. A whole lawn, practically a mansion.\n\n"
                     "Your grass spreads onto dirt you place next to it, which is handy for growing trees later. "
                     "Plant a second tree as soon as you have saplings so one bad swing doesn't end the run. Click the checkmark when you've read this.",
    "start_lone_tree": "One block of grass and a tree. You're standing on the leaves. Don't look down.\n\n"
                       "Break leaves from the edge inward, never the ones you're standing on. Use the first logs to build a platform, "
                       "then take the rest of the tree. Get 2 saplings and 4 logs.",
    "start_sapling": "Hard mode. Two dirt blocks and a stick with leaves. Bold choice.\n\n"
                     "Leave the sapling alone and wait. It needs light, so play in the daytime and don't build over it. "
                     "When it's a tree, get 4 logs and save every sapling the leaves drop. Here's some bone meal for the next one.",
    "start_pond": "The easy start. A pond, some sand, basically a resort.\n\n"
                  "The 2x2 pond is an infinite water source, so you can skip Leaf Soup if you want. "
                  "Don't dig the sand under the water or it drains. The sand on the side is free sifting material later. Click the checkmark.",
    "start_old_school": "The classic. A chest, a bucket of lava, two ice blocks, and your life in your hands.\n\n"
                        "Dig a hole for the lava first so you don't pour it over the edge. Break an ice block next to it to get water "
                        "and build a cobble generator right away. Mine 16 cobblestone. You can skip the pebble route for Cobble.",
    "crook": "Leaves have more to give than your fist lets on.\n\n"
             "Craft a Crook from sticks (look it up in EMI). Break leaves with it for way more saplings, and now and then a Silkworm.",
    "barrel": "A barrel full of garbage. Truly the start of every empire.\n\n"
              "Craft an Oak Barrel from planks and slabs. Right click leaves, saplings, rotten flesh or spare food into it. "
              "When it's full it slowly composts into a block of dirt. Click to take the dirt out. Make a few, it's slow.",
    "dirt": "Every block of this was once a leaf. Think about that while you stand on it.\n\n"
            "Collect 32 dirt from your barrels. Use some to make the island bigger so you stop falling off it.",
    "silkworm": "You found a worm in a tree. Congratulations, you're a farmer now.\n\n"
                "Crook leaves until a Silkworm drops. Right click it onto a leaf block. The leaves slowly turn into webby infested leaves and the infestation spreads.",
    "string": "Silk, from worms, from leaves, from one tree. Very sustainable.\n\n"
              "Break fully infested leaves with your crook to get string. Grab 8. You'll need lots more later for meshes and the sieve.",
    "cobble": "Rocks. The most exciting thing you will own for the next hour.\n\n"
              "No stone on this island, so you make it. Sift dirt with the string mesh to get Stone Pebbles, "
              "and craft 4 pebbles in a square into 1 cobblestone. Make 16. Later a cobble generator does this for you.\n\n"
              "Old School islands: your lava and ice start already unlocked this one.",
    "water_crucible": "Leaf Soup: zero stars, would not drink.\n\n"
                      "Craft a wooden crucible and fill it with leaves or saplings. They slowly melt into water. "
                      "Right click it with a bucket to take the water out. Pond islands already have water, so this one is optional for you.",
    "hammer": "Smash things until they're smaller things. Very therapeutic.\n\n"
              "Craft a Wooden Hammer. Breaking cobble with it gives gravel, gravel gives sand, and sand gives dust.",
    "gravel": "You've made a lot of very small rocks. Your mother would be proud.\n\n"
              "Keep hammering. Collect 32 gravel, 32 sand and 16 dust. You'll be sifting all of it.",
    "sieve": "This is going to be your best friend for a while. Say hi.\n\n"
             "Craft an Oak Sieve and a String Mesh. Put the mesh in the sieve, then right click dirt, gravel, sand or dust into it "
             "and keep clicking until it's done. Dirt gives seeds, pebbles and more. Better meshes find better stuff.",
    "porcelain": "Fancy clay for fancy people.\n\n"
                 "Drop dust into a barrel of water to get clay. Then craft clay with bone meal to get Porcelain Clay. You need 8.",
    "lava_crucible": "A pot that turns rocks into lava. What could go wrong.\n\n"
                     "Craft an unfired porcelain crucible and smelt it in a furnace. Put it on top of a heat source "
                     "(a torch works, lava works better) and fill it with cobble. Right click with a bucket to get lava out.",
    "cobblegen": "Infinite rocks. You are now, technically, rich.\n\n"
                 "Build a cobblestone generator with your water and lava. Click the checkmark once it's working.",

    # ------------------------------------------------------------ 2. Sifting
    "flint_mesh": "Upgrade time. String was cute.\n\n"
                  "Craft a Flint Mesh and swap it into your sieve. Sift gravel to get ore pieces. Four pieces make an ore chunk, and the chunk smelts into an ingot.",
    "iron": "Finally, buckets.\n\n"
            "Sift gravel on the flint mesh for iron pieces, craft them into 4 Iron Ore Chunks, and smelt 8 Iron Ingots.",
    "copper": "Orange iron. Still useful.\n\n"
              "Same trick as iron: sift gravel on a flint mesh, craft copper pieces into 4 chunks, smelt 8 Copper Ingots.",
    "gold": "Shiny, soft, and mostly used for things that aren't swords.\n\n"
            "Sift gravel (sand helps too) on a flint mesh, craft 4 Gold Ore Chunks and smelt 8 Gold Ingots.",
    "iron_mesh": "Now gravel starts coughing up the good stuff.\n\n"
                 "Craft an Iron Mesh and put it in your sieve. Gravel now drops diamonds, lapis, redstone, emeralds, and Prosperity Shards.",
    "stone_hammer": "Wooden hammers break if you look at them wrong.\n\n"
                    "Craft an Iron Hammer. It lasts a lot longer and turns cobble into gravel just as fast.",
    "redstone": "The magic red dust that makes everything work.\n\n"
                "Sift gravel and sand on an iron mesh until you have 32 redstone.",
    "diamond": "Your first diamond came out of a pile of gravel. Don't think about it too hard.\n\n"
               "Sift gravel on an iron mesh. You'll get one eventually.",
    "prosperity": "Crunchy magic rocks.\n\n"
                  "There's no prosperity ore out here, so sift gravel on an iron mesh or better until you get 4 Prosperity Shards. "
                  "Save them, the farming chapter needs them for Infusion Crystals.",
    "compressed": "One click, a whole stack. Your wrist says thank you.\n\n"
                  "Craft a Compressed Sieve. It only takes compressed blocks (9 of a block crafted together) and gives a lot more per sift.",
    "mech_sieve": "Let a machine click for you. You've earned it.\n\n"
                  "Craft a Mechanical Sieve. It runs on FE, so you'll need power from a later chapter to actually run it. Feed it with a hopper or pipe.",

    # ------------------------------------------------------------ 3. Crop Sticks
    "inferium_essence": "Green goo that falls out of monsters. Lovely.\n\n"
                        "Mobs sometimes drop Inferium Essence, about one in five kills. Build a dark spot for mobs to spawn and get 16. "
                        "You can also get a little from sifting dirt.",
    "inferium_seeds": "The only seed in this pack you're allowed to craft. Enjoy it.\n\n"
                      "Put 8 Inferium Essence around a Wheat Seed in a crafting table. Make 2. Every other resource seed has to be bred.",
    "crop_sticks": "Plants on a stick. Plant dating, basically.\n\n"
                   "Craft 16 Wooden Crop Sticks. Place them on farmland and plant seeds on them. Right click an empty stick with another stick to make a cross. "
                   "If two grown plants sit next to a cross, a baby plant can grow on it. Sometimes it's something new.",
    "analyzer": "Nosy plant science.\n\n"
                "Craft a Seed Analyzer and a Journal. Put a seed in the analyzer to see its stats. Growth, Gain and Strength matter most early. "
                "Cross two good parents and the kids can come out better. 10 is the max.",
    "first_cross": "The four elements. Very mystical. Very farm.\n\n"
                   "Cross Inferium with normal crops:\n- Wheat for Air\n- Potato for Earth\n- Sugar Cane for Water\n- Beetroot for Fire\n\n"
                   "Grow one of each and collect the essence. Look up any seed in EMI to see every cross.",
    "farmland": "Fancy crops want fancy dirt.\n\n"
                "Craft 8 Inferium Farmland (farmland with inferium essence). Higher tier crops grow faster on their own tier of farmland.",
    "tier1": "Stone, dirt and wood. You already have these. Now you have them as a crop. Progress!\n\n"
             "Cross:\n- Earth + Fire for Stone\n- Earth + Water for Dirt\n- Earth + Air for Wood\n\nGrow each one and get one of each essence.",
    "infusion_crystal": "A crystal that upgrades goo into better goo.\n\n"
                        "Craft an Infusion Crystal with your diamond, Prosperity Shards and Inferium Essence. It's reusable, so you only need one for a while.",
    "prudentium": "Inferium, but better and more green.\n\n"
                  "Craft 4 Inferium Essence with the Infusion Crystal to make Prudentium Essence. Make 16, and craft 4 Prudentium Farmland.",
    "tier2": "Coal and Nature. Both are just fancy wood, really.\n\n"
             "Cross:\n- Wood + Fire for Coal\n- Wood + Dirt for Nature\n\nGrow them on Prudentium farmland and get one essence of each.",
    "iron_crop": "Iron grows on sticks now. Physics has left the chat.\n\n"
                 "Cross Stone + Coal for the Iron crop. It needs Tertium farmland, so upgrade Prudentium the same way you made it. Collect 8 Iron Essence.",
    "stats": "Perfect plant. Ten out of ten. No notes.\n\n"
             "Keep crossing your best plants until any crop hits 10 Growth, 10 Gain and 10 Strength, then click the checkmark. "
             "Max Gain means about four times the harvest.",
    "gold_crop": "Literally farming gold. Your accountant is confused.\n\n"
                 "Cross Iron + Glowstone. Grow it and collect 8 Gold Essence.",
    "diamond_crop": "Diamonds, farmed. Took a while, huh.\n\n"
                    "Cross Gold + Obsidian and grow it on Supremium farmland. Collect 8 Diamond Essence.",
    "harvester": "Right clicking crops is not a hobby. Stop it.\n\n"
                 "Craft a Harvester. Give it power and it harvests and replants the crops around it.",

    # ------------------------------------------------------------ 4. Create
    "andesite_alloy": "The duct tape of Create. You'll need stacks.\n\n"
                      "Sift for andesite pebbles, craft them into andesite, and craft it with iron nuggets to get Andesite Alloy. Get 16.",
    "water_wheel": "Spinny thing go round.\n\n"
                   "Craft a Water Wheel, 8 Shafts and 4 Cogwheels. Place the wheel next to flowing water and it'll start turning.",
    "goggles": "Look smart. Also see numbers.\n\n"
               "Craft Engineer's Goggles. Wear them to see the speed and stress of anything you look at.",
    "press": "Squish.\n\n"
             "Craft a Mechanical Press. Put it above a depot or belt, give it rotation, and it flattens ingots into plates.",
    "fan": "A fan. In a box. Somehow the most useful thing in this chapter.\n\n"
           "Craft an Encased Fan. Blow through water to wash items, through lava to smelt them, through fire to smoke them. Bulk washing crushed gravel is great.",
    "millstone": "Grind it into powder. Grind everything into powder.\n\n"
                 "Craft a Millstone, give it rotation, and right click things into it. It grinds gravel and ores into smaller stuff.",
    "mixer": "A whisk the size of a car.\n\n"
             "Craft a Mechanical Mixer and a Basin. Put the basin under the mixer, give it rotation, and drop ingredients in the basin.",
    "zinc": "Zinc is the friend nobody asked for, but brass needs it.\n\n"
            "Sift for zinc and smelt 8 Zinc Ingots. Then mix copper and zinc in a heated basin for 8 Brass Ingots. "
            "Heated means a Blaze Burner with a blaze in it under the basin.",
    "auto_sieve": "You've officially stopped doing manual labor. Finally.\n\n"
                  "Hook your cobble generator up to crushing, washing and sifting so ore lands in a chest without you touching anything. "
                  "Click the checkmark when it works.",
    "precision": "Very precise. Very fiddly. Very worth it.\n\n"
                 "Make a Precision Mechanism with Sequenced Assembly: a gold plate on a belt with a deployer, press and saw. EMI shows the steps.",
    "crafter": "Crafting table, but huge and slightly unhinged.\n\n"
               "Craft 4 Mechanical Crafters. Put them in a grid, connect them, and give them rotation to craft big recipes automatically.",
    "steam": "Steam power. Very Victorian.\n\n"
             "Craft a Steam Engine and a Blaze Burner. The burner needs a live blaze inside, so this waits until you've been to the Nether.",

    # ------------------------------------------------------------ 5. Chickens and Bees
    "chickens": "Some of these chickens lay iron. Don't ask how.\n\n"
                "Look up chickens in EMI to see which lays what. Get one, put it in a roost, and click the checkmark once it's laying.",
    "chicken_breeder": "Chicken matchmaking. Romance is in the air.\n\n"
                       "Put two chickens in the breeder to get new kinds. Better chickens need better parents. "
                       "They have stats too, so breed the good ones together. Click the checkmark when you've bred a new chicken.",
    "bees": "Bees that make ore. Nature is weird out here.\n\n"
            "Find or craft a bee nest, get some bees into an Advanced Hive, and click the checkmark once it makes a comb.",
    "bee_breeding": "Bees, but make it genetics.\n\n"
                    "Bees breed and mutate like your crops. Check EMI for which pairs make which bee. "
                    "Some of them sting, so wear a bee suit. Click the checkmark when you've bred a new species.",

    # ------------------------------------------------------------ 6. Immersive Engineering
    "manual": "RTFM.\n\n"
              "Craft the Engineer's Manual (a book and a lever). Every multiblock layout in this chapter is in there.",
    "hammer_ie": "Hit things until they become machines. Engineering!\n\n"
                 "Craft an Engineer's Hammer. Build a multiblock from the manual and hit it with the hammer to form it.",
    "coke_oven": "A 3x3x3 oven. Does not make cookies.\n\n"
                 "Craft 27 Coke Bricks from clay, brick and sandstone. Build a 3x3x3 cube and hit the middle of a side with the hammer.",
    "coke": "Coal, but cooked. It's an upgrade, trust us.\n\n"
            "Put coal in the coke oven. It slowly makes Coal Coke and Creosote. Get 16 Coal Coke.",
    "blast_furnace": "Like the coke oven but angrier.\n\n"
                     "Craft 27 Blast Bricks (nether brick, brick, magma). Build a 3x3x3 cube and hammer it.",
    "steel": "Iron and coke, plus a bit of patience.\n\n"
             "Put iron and Coal Coke in the blast furnace. It's slow, so feed it and go do something else. Get 16 Steel Ingots.",
    "dynamo": "Turn spinning into electricity. Thank you, Create.\n\n"
              "Craft a Kinetic Dynamo and connect a Create shaft to it. It turns rotation into power.",
    "wires": "Wires everywhere. Very professional.\n\n"
             "Craft 4 LV Connectors and an LV Capacitor. Put connectors on machines and connect them with LV wire coils.",
    "engineering": "The building blocks of serious machines.\n\n"
                   "Craft 8 Light Engineering Blocks and 8 Heavy Engineering Blocks. Most big IE machines need both.",
    "crusher": "Doubles your ore. Also crushes your spirit if you build it wrong.\n\n"
               "Build the Crusher from the manual, hammer it, and give it power. Click the checkmark when it runs.",
    "metal_press": "Plates, rods, gears. Everything wants plates.\n\n"
                   "Build the Metal Press from the manual, hammer it, and give it power. Put a mold in it and click the checkmark when it runs.",
    "arc_furnace": "The big one. Your power bill will notice.\n\n"
                   "Build the Arc Furnace from the manual. It needs electrodes and lots of power. Click the checkmark when it makes its first ingot.",
    "cloche": "A tiny garden in a jar.\n\n"
              "Craft a Garden Cloche. Plant your best bred crops inside, give it power and water, and it grows them forever.",

    # ------------------------------------------------------------ 7. Mekanism
    "osmium": "A metal nobody had heard of before Mekanism.\n\n"
              "Breed the Osmium crop (Iron + Tin) or sift gravel for osmium pieces. Get 16 Osmium Ingots.",
    "casing": "The box every Mekanism machine lives in.\n\n"
              "Craft a Steel Casing from steel, glass and osmium.",
    "enrichment": "Two ingots per ore. The first step of the ore ladder.\n\n"
                  "Craft an Enrichment Chamber and put ore chunks in it. Smelt what comes out.",
    "purification": "Three ingots per ore. Smells like oxygen.\n\n"
                    "Craft a Purification Chamber. It needs oxygen, which you get by splitting water.",
    "injection": "Four ingots per ore. Things are getting chemical.\n\n"
                 "Craft a Chemical Injection Chamber. It runs on hydrogen chloride, which comes from mixing hydrogen and chlorine.",
    "five_x": "Five ingots per ore. You have become the factory.\n\n"
              "Craft a Chemical Dissolution Chamber, a Chemical Washer and a Chemical Crystallizer. EMI shows the whole chain. It's a lot of pipes.",
    "energy_cube": "A box full of power.\n\n"
                   "Craft a Basic Energy Cube. Put it between your generator and your machines to store spare power.",
    "gas_gen": "Burn gas, make power. Smells awful.\n\n"
               "Craft a Gas-Burning Generator. Hydrogen or ethylene goes in, power comes out.",
    "powah_orb": "A shiny orb that makes crystals. Very wizard.\n\n"
                 "Craft an Energizing Orb and some Energizing Rods. Place the rods near the orb, power them, and put items on the orb.",
    "powah_crystals": "Crystals made of power. Or power made of crystals.\n\n"
                      "Use the Energizing Orb to make a Blazing Crystal and a Niotic Crystal. EMI shows what goes in.",
    "powah_reactor": "A lot of power. A lot of uranium.\n\n"
                     "Craft 36 Basic Reactor blocks, build the reactor, and put uranium in it.",
    "fission": "If you're feeling brave. Keep it cool. Seriously.\n\n"
               "Craft 16 Fission Reactor Casings. Build the reactor, put coolant in, and never let it overheat.",

    # ------------------------------------------------------------ 8. Storage
    "backpack": "Your inventory is already full, isn't it.\n\n"
                "Craft a Backpack from leather, string and a chest.",
    "drawers": "For when you have 47 stacks of cobblestone and nowhere to put them.\n\n"
               "Craft 4 Oak Drawers and a Storage Controller. Drawers hold a lot of one item. The controller lets you dump into all of them at once.",
    "pipez": "Pipes. Item goes in, item comes out.\n\n"
             "Craft 16 Item Pipes and 16 Energy Pipes. Hook up your machines and stop carrying stuff by hand.",
    "certus": "Rocks that glow. Science says they're useful.\n\n"
              "Breed the Certus Quartz crop (Nether Quartz + Silicon) and get 16 Certus Quartz Crystals.",
    "inscriber": "Prints circuits. Very high tech.\n\n"
                 "Craft an Inscriber. Put presses in it to make processors.",
    "processors": "Tiny brains for your big computer.\n\n"
                  "Use the Inscriber to make a Logic, Calculation and Engineering Processor.",
    "me_network": "One terminal, everything you own. Feels good.\n\n"
                  "Craft an ME Controller, a Drive and a Terminal. Put storage cells in the drive and connect everything with cables.",
    "autocraft": "Teach it once, never craft by hand again.\n\n"
                 "Craft a Pattern Provider and a Crafting Unit. Write patterns, and your ME system crafts stuff for you.",

    # ------------------------------------------------------------ 9. Getting Around
    "jetpack": "Falling into the void gets old.\n\n"
               "Craft a Strap and a Basic Coil. EMI shows how they make a jetpack. Charge it before you jump.",
    "angel_ring": "You can fly now. Do not abuse this.\n\n"
                  "Craft the Angel Ring. Creative flight, but it drains your XP while you fly, so keep a mob farm running.",
    "building_gadget": "Walls, floors and pillars in one click. Your island just got a lot bigger.\n\n"
                       "Craft a Building Gadget. It uses blocks from your inventory and needs power.",
    "exchanger": "Swap a whole wall of cobble for something pretty.\n\n"
                 "Craft an Exchanging Gadget. Pick a block, then click the wall you want to swap.",
    "copy_paste": "Ctrl C, Ctrl V. For houses.\n\n"
                  "Craft a Copy-Paste Gadget. Copy a build, then paste it somewhere else.",
    "wands": "Simpler than gadgets. Still magic.\n\n"
             "Craft any Building Wand. Click a wall and it gets longer. Click the checkmark when you've made one.",
    "meka": "Fly on power instead of XP. Classy.\n\n"
            "Craft the MekaSuit Bodyarmor. Add a Gravitational Modulating Unit and you can fly as long as it's charged.",

    # ------------------------------------------------------------ 10. After the Wither
    "nether": "Bring a bucket of water. Oh wait.\n\n"
              "Build a Nether portal and go through it.",
    "blaze": "Fire guys. Bring snowballs.\n\n"
             "Kill blazes at a Nether fortress, or breed the Blaze crop. Get 8 Blaze Rods.",
    "wither_skulls": "Three spooky heads. Collect them all.\n\n"
                     "Kill Wither Skeletons in a fortress, or breed the Wither Skeleton crop (Skeleton + Blaze). Get 3 skulls.",
    "wither": "Don't fight it next to your base. Seriously.\n\n"
              "Put 4 soul sand in a T shape and 3 Wither Skeleton Skulls on top. Bring good armor, potions and food. Kill it.",
    "star_crop": "Yes, you can farm nether stars. No, it isn't fair.\n\n"
                 "The Nether Star seed is crafted, not bred (EMI has the recipe, and yes, it wants a star). Grow it and harvest a Nether Star Shard.",
    "end": "Into the void. Fitting, really.\n\n"
           "Find or build an End Portal and go through it.",
    "dragon": "Big lizard. Very rude.\n\n"
              "Kill the Ender Dragon. Break the crystals first. Grab the dragon egg on your way out.",
    "draconium": "Purple metal from the End.\n\n"
                 "Breed the Draconium crop (End + Diamond) so you never have to go looking for ore. Get 16 Draconium Ingots.",
    "fusion": "A crafting ring. Very sci-fi.\n\n"
              "Craft a Fusion Crafting Core and some injectors. Put the core in the middle and injectors around it. Most of Draconic gets made here.",
    "draconium_core": "Tiny core, big future.\n\n"
                      "Craft 4 Draconium Cores. EMI shows the recipe.",
    "wyvern_core": "Getting serious now.\n\n"
                   "Use fusion crafting to make a Wyvern Core. It needs Draconium Cores and a Dragon Heart.",
    "wyvern_chest": "Flight on RF, and a shield that actually works.\n\n"
                    "Fusion craft a Wyvern Chestpiece.",
    "energy_core": "A battery the size of a house.\n\n"
                   "Craft an Energy Core and 2 Energy Pylons. Build the core structure, then put pylons next to it to get power in and out.",
    "awakened": "Draconium, but woke.\n\n"
                "Fusion craft 4 Awakened Draconium Ingots. It needs dragon hearts and a lot of power.",
    "draconic_core": "The biggest little core yet.\n\n"
                     "Fusion craft an Awakened Core.",
    "draconic_chest": "The best chestpiece around. You look great.\n\n"
                      "Fusion craft a Draconic Chestpiece.",
    "chaos": "It's on its own island in the End. It hits very hard.\n\n"
             "Find the Chaos Guardian's island and kill it. Bring your Draconic armor and a lot of food. Grab a Chaos Shard.",
    "reactor": "Absurd power. Can also delete a good chunk of your base.\n\n"
               "Craft 4 Reactor Stabilizers and a Reactor Injector. Build it far from anything you care about.",

    # ------------------------------------------------------------ 11. Making Worlds
    "shards": "Shiny rocks from other worlds.\n\n"
              "Collect 16 Dimensional Shards. Look them up in EMI to see where they come from.",
    "machine_frame": "The base of every RFTools machine.\n\n"
                     "Craft a Machine Frame.",
    "researcher": "Science time.\n\n"
                  "Craft a Researcher and a Dimlet Workbench. The researcher learns about the world. The workbench turns that into dimlets.",
    "dimlets": "Little cards that make up a world.\n\n"
               "Craft 16 Empty Dimlets.",
    "builder": "The machine that makes planets.\n\n"
               "Craft a Dimension Builder.",
    "power": "A world costs power every second, forever.\n\n"
             "Craft an Advanced Dimensional Cell. If your power runs out, the dimension dies.",
    "first_dim": "You started on one tree. Now you're making planets.\n\n"
                 "Put dimlets together and build a dimension. Get a Realized Dimension Tab.",
    "ec_tables": "Bigger tables for bigger recipes.\n\n"
                 "Craft 8 Black Iron Ingots. Then make the bigger crafting tables.",
    "ec_components": "Fancy ingots for fancy recipes.\n\n"
                     "Craft 8 Enhanced Ender Ingots and 8 Crystaltine Ingots.",
    "ultimate": "The last big ingredient.\n\n"
                "Craft The Ultimate Catalyst on the biggest table. You need a bit of everything from this pack.",
    "chaos_link": "Chaos, in a box.\n\n"
                  "Fusion craft a Chaotic Core from Chaos Shards. The last few recipes need it.",
    "creative": "That's the book. Infinite power, from one tree and some dirt.\n\n"
                "Craft the Creative Energy Cell. You did it. Nice work.",
}
