"""Quest descriptions for the tech pack, keyed by quest key.

Every quest needs one (gen-quests.py fails otherwise).
Style (Aleksey, 2026-12-15): a funny quip plus a HINT. Don't spell out the steps or recipes;
EMI has those. For big multiblocks or systems, point at the mod's own guide (Engineer's Manual,
Create's Ponder, AE2 Guide, Powah manual, Draconic Information Tablet, RFTools Technology Guide,
AgriCraft Journal).
Use \\n for a line break and \\n\\n for a new paragraph.
"""

DESC = {
    # ------------------------------------------------------------ 1. Stranded
    "welcome": "One tree. A bit of dirt. Population: you. Good luck.\n\n"
               "Whatever you do, don't lose that tree without saplings to replace it.\n\n"
               "Grab your bread, then find the little square quest for the island you picked. The other four aren't your problem.\n\n"
               "Quests pay in coins. Spend them in the shop (the coin button on the sidebar, or /hqs shop). "
               "Big milestones open new shelves.",
    "start_classic": "The comfy start. A whole lawn. Practically a mansion.\n\n"
                     "Grass spreads. A second tree is cheap insurance against one bad swing.",
    "start_lone_tree": "One block of grass and a tree, and you're standing in the leaves. Don't look down.\n\n"
                       "Think about which leaf you're standing on before you break it.",
    "start_sapling": "Two dirt blocks and a stick with leaves on it. Bold choice.\n\n"
                     "Trees like light and patience. Here's a little bone meal for the impatient part. "
                     "Also, try crouching next to it. Repeatedly. Nobody's watching.",
    "start_pond": "A pond, some sand. Basically a resort.\n\n"
                  "Two by two is a magic number for water. Maybe don't dig under it.",
    "start_old_school": "A chest with a bucket of lava and some ice. What could possibly go wrong.\n\n"
                        "Ice melts. Lava flows. Put them next to each other and you've got rocks. Just don't pour the lava off the edge.",
    "crook": "Your fist is not a gardening tool.\n\n"
             "Leaves are hiding more saplings than they let on, and maybe something that wriggles.",
    "barrel": "A barrel full of garbage. The humble start of every empire.\n\n"
              "Anything that used to be alive goes in. Wait. Dirt comes out. Nature is gross and wonderful.",
    "dirt": "Every one of these used to be a leaf. Think about that while you stand on it.\n\n"
            "Make more room. Falling off the island is not a strategy.",
    "silkworm": "You found a worm in a tree. You're a farmer now.\n\n"
                "It looks hungry, and you have a lot of leaves.",
    "string": "Silk, from worms, from leaves, from one tree. Very sustainable.\n\n"
              "Wait for the worms to do their thing, then bring the crook.",
    "cobble": "Rocks. The most exciting thing you'll own for the next hour.\n\n"
              "There's no stone on this island. There are little stones hiding in the dirt, though. Four small rocks make one big rock.",
    "water_crucible": "Leaf Soup. Zero stars. Would not drink.\n\n"
                      "Leaves are mostly water if you squint. Give them a pot and some time. Pond people can skip this one.",
    "hammer": "Smash things until they're smaller things. Very therapeutic.\n\n"
              "Rock, gravel, sand, dust. Every hit makes it a little smaller.",
    "gravel": "A lot of very small rocks. Your mother would be proud.\n\n"
              "Keep smashing. You'll be sifting all of it.",
    "sieve": "Say hi to your new best friend.\n\n"
             "There's stuff in the dirt. Seeds, rocks, and a lot more once you get a better mesh. Lots of clicking ahead.",
    "porcelain": "Fancy clay for fancy pots.\n\n"
                 "Dust plus water makes clay if you let it sit in a barrel. Then add a little bone to it.",
    "lava_crucible": "A pot that turns rocks into lava. Totally safe.\n\n"
                     "Wood would catch fire, so you need something sturdier. It also wants a heat source underneath.",
    "cobblegen": "Infinite rocks. You're technically rich now.\n\n"
                 "You've got water and you've got lava. You know what to do. Click the checkmark when the rocks keep coming.",

    # ------------------------------------------------------------ 2. Sifting
    "flint_mesh": "String was cute. Time to upgrade.\n\n"
                  "A sharper mesh finds shinier things in gravel. Little pieces add up to something you can smelt.",
    "iron": "Finally, buckets.\n\n"
            "Ore pieces, ore chunks, ingots. Patience is a resource too.",
    "copper": "Orange iron. Still useful, mostly.\n\n"
              "Same gravel, same mesh, different color.",
    "gold": "Shiny, soft, and mostly used for things that aren't swords.\n\n"
            "Gravel's not the only thing worth sifting.",
    "iron_mesh": "Now the gravel starts coughing up the good stuff.\n\n"
                 "A better mesh means better loot. Keep an eye out for anything glittery.",
    "stone_hammer": "Wooden hammers break if you look at them wrong.\n\n"
                    "You have iron now. Your hammer should too.",
    "redstone": "The magic red dust that makes everything work.\n\n"
                "It's in the gravel. It's always in the gravel.",
    "diamond": "Your first diamond came out of a pile of gravel. Don't think about it too hard.\n\n"
               "Keep sifting. It'll show up.",
    "prosperity": "Crunchy magic rocks.\n\n"
                  "There's no ore for these out here. Your sieve's better meshes might know something. Save them, the farming chapter wants them.",
    "compressed": "One click, a whole stack. Your wrist says thanks.\n\n"
                  "It only eats compressed blocks. You know how to squish nine things into one.",
    "mech_sieve": "Let a machine do the clicking. You've earned it.\n\n"
                  "Runs on power, which you don't have yet. Worth knowing it exists.",

    # ------------------------------------------------------------ 3. Crop Sticks
    "inferium_essence": "Green goo that falls out of monsters. Lovely.\n\n"
                        "Monsters drop it now and then. Monsters like the dark. Make some dark.",
    "inferium_seeds": "The only seed in this pack you're allowed to craft. Treasure it.\n\n"
                      "Goo plus a normal seed. Every other seed has to be bred, no shortcuts.",
    "crop_sticks": "Plants on sticks. Basically a dating app for crops.\n\n"
                   "Two grown plants next to the right setup sometimes have a baby. Sometimes the baby is something brand new. "
                   "The Agricultural Journal explains how it all works.",
    "analyzer": "Nosy plant science.\n\n"
                "Seeds have stats. Good parents make better kids. 10 is the best a stat gets.",
    "first_cross": "The four elements. Very mystical. Very farm.\n\n"
                   "Inferium has to cross with some ordinary crops you've probably already got. "
                   "EMI knows every pair of parents. Look up the seed you want.",
    "farmland": "Fancy crops want fancy dirt.\n\n"
                "Normal farmland, but with essence. Higher tier crops sulk on lower tier dirt.",
    "tier1": "Stone, dirt and wood. You already have those. Now you have them as a crop. Progress!\n\n"
             "Earth plus one of the other elements. EMI has the rest.",
    "infusion_crystal": "A rock that upgrades goo into better goo.\n\n"
                        "Remember those prosperity shards? This is what they're for. A diamond helps too.",
    "prudentium": "Inferium, but greener and better.\n\n"
                  "Your new crystal and a pile of old goo. Then fancier dirt for the fancier crops.",
    "tier2": "Coal and Nature. Both are basically fancy wood.\n\n"
             "Wood crosses with two of its neighbors.",
    "iron_crop": "Iron grows on sticks now. Physics has left the chat.\n\n"
                 "Rocks plus something you burn. It wants even fancier dirt than Prudentium.",
    "stats": "The perfect plant. Ten out of ten. No notes.\n\n"
             "Breed the best with the best until one crop maxes Growth, Gain and Strength. Gain is the one that fills your chests.",
    "gold_crop": "Literally farming gold. Your accountant is confused.\n\n"
                 "Iron plus something that glows.",
    "diamond_crop": "Diamonds, farmed. Took a while, huh.\n\n"
                    "Gold plus the hardest block you can make with a bucket. It wants the best dirt you can make.",
    "harvester": "Right clicking crops is not a hobby. Stop.\n\n"
                 "Give it power and it'll do the harvesting for you.",

    # ------------------------------------------------------------ 4. Create
    "andesite_alloy": "The duct tape of Create. You'll need stacks.\n\n"
                      "Andesite hides in the sieve too. Mix it with a bit of iron. Hold W over almost any Create item to see a Ponder scene that shows how it works.",
    "water_wheel": "Spinny thing go round.\n\n"
                   "Water makes it spin, shafts and cogs carry the spin. Ponder (hold W) shows you how.",
    "goggles": "Look smart. Also see numbers.\n\n"
               "If something's spinning too slowly or overloaded, these will tell you.",
    "press": "Squish.\n\n"
             "Ingots go in, plates come out. It needs something underneath to press on.",
    "fan": "A fan in a box. Somehow the most useful thing in this chapter.\n\n"
           "What it blows through changes what it does to items. Try water. Try lava. Try fire.",
    "millstone": "Grind it to powder. Grind everything to powder.\n\n"
                 "Give it a spin and feed it something crunchy.",
    "mixer": "A whisk the size of a car.\n\n"
             "It needs a bowl underneath. Ponder knows the rest.\n\n"
             "Here's a little friend for later. Keep it somewhere safe and warm. Well, it's already warm.",
    "zinc": "Zinc is the friend nobody asked for, but brass needs it.\n\n"
            "Brass wants its mixing bowl hot. Not campfire hot. Blaze hot. Good thing you've got a roommate.",
    "auto_sieve": "You've officially stopped doing manual labor.\n\n"
                  "Rocks in one end, ore out the other, you nowhere near it. Click the checkmark when it works on its own.",
    "precision": "Very precise. Very fiddly. Very worth it.\n\n"
                 "This one's built step by step on a belt. Look up Sequenced Assembly in Ponder.",
    "crafter": "A crafting table, but huge and slightly unhinged.\n\n"
               "Lots of crafters, one grid, one spinning shaft. Ponder has a scene for it.",
    "steam": "Steam power. Very Victorian.\n\n"
             "Your one blaze is busy with the brass. Its cousins live in the Nether, if you want more.",

    # ------------------------------------------------------------ 5. Chickens and Bees
    "chickens": "Some of these chickens lay iron. Don't ask how.\n\n"
                "Everyone has to start with a normal chicken. Here are two. Check EMI for how plain chickens become fancy ones. Click the checkmark once something useful is laying.",
    "chicken_breeder": "Chicken matchmaking. Romance is in the air. So are feathers.\n\n"
                       "Two parents, one new kind of chicken. They have stats too, just like your crops. Click the checkmark when you get a new one.",
    "bees": "Bees that make ore. Nature is weird out here.\n\n"
            "Here are a couple of ordinary bees to get you started. They need a proper home before they'll make anything interesting. Click the checkmark when you've got a comb.",
    "bee_breeding": "Bees, but make it genetics.\n\n"
                    "Some pairs make new species. Some bees sting. Dress for the occasion. Click the checkmark when you breed a new one.",

    # ------------------------------------------------------------ 6. Immersive Engineering
    "manual": "RTFM. Seriously.\n\n"
              "Every machine in this chapter is in the Engineer's Manual, with pictures. It's a good book.",
    "hammer_ie": "Hit things until they turn into machines. Engineering!\n\n"
                 "The handle's made of something you've been making a lot of lately. Build machines the way the manual shows, then give them a whack.",
    "coke_oven": "A big brick cube. It does not make cookies.\n\n"
                 "The manual has the layout. You'll need a lot of bricks.",
    "coke": "Coal, but cooked. It's an upgrade, trust me.\n\n"
            "Feed the oven and go do something else for a while. It also makes a gross byproduct you might want later.",
    "blast_furnace": "The coke oven's angrier cousin.\n\n"
                     "Hotter bricks, same idea. Check the manual.",
    "steel": "Iron, coke, and a bit of patience.\n\n"
             "It's slow. Bring a book. Not that one, you've read that one.",
    "dynamo": "Turn spinning into electricity. Thanks, Create.\n\n"
              "Hook it up to something that spins.",
    "wires": "Wires everywhere. Very professional.\n\n"
             "Connectors go on the machines, wire goes between them. The manual covers which wire is which.",
    "engineering": "The building blocks of serious machines.\n\n"
                   "Most of the big multiblocks need both kinds. Make a pile. Your Create workshop is about to pay off.",
    "crusher": "Doubles your ore. Also crushes your spirit if you build it wrong.\n\n"
               "Manual, layout, hammer, power. Click the checkmark when it runs.",
    "metal_press": "Plates, rods, gears. Everything wants plates.\n\n"
                   "It needs a mold to know what to make. The manual has the build. Click the checkmark when it runs.",
    "arc_furnace": "The big one. Your power bill will notice.\n\n"
                   "Biggest build in the manual so far, and it eats electrodes. Click the checkmark when it makes something.",
    "cloche": "A tiny garden in a jar.\n\n"
              "Your best bred crops, power, water, forever.",

    # ------------------------------------------------------------ 7. Mekanism
    "osmium": "A metal nobody had heard of before Mekanism.\n\n"
              "Rocks change the deeper you go. A cobble generator below the bottom of the world makes something darker, and that's worth sifting. "
              "Breeding it means you never have to again.",
    "casing": "The box every Mekanism machine lives in.\n\n"
              "Steel from your blast furnace, glass, your new favorite metal, and a chunk of serious engineering.",
    "enrichment": "Two ingots per ore. The first rung on the ladder.\n\n"
                  "Ore goes in, something better comes out. Put the result in a furnace.",
    "purification": "Three ingots per ore. Smells like oxygen.\n\n"
                    "This one needs a gas. Water has some in it, if you can split it.",
    "injection": "Four ingots per ore. Things are getting chemical.\n\n"
                 "Another gas, a slightly nastier one. EMI shows where it comes from.",
    "five_x": "Five ingots per ore. You have become the factory.\n\n"
              "Dissolve, wash, crystallize. It's a lot of machines and a lot of pipes. EMI follows the chain backwards nicely.",
    "energy_cube": "A box full of power.\n\n"
                   "Put it between the thing that makes power and the things that eat it.",
    "gas_gen": "Burn gas, make power. Smells awful.\n\n"
               "You've already got some burnable gas lying around from the ore chain.",
    "powah_orb": "A shiny orb that makes crystals. Very wizard.\n\n"
                 "Rods around it carry power in. The Powah manual explains the setup.",
    "powah_crystals": "Crystals made of power. Or power made of crystals. Nobody knows.\n\n"
                      "Your orb does the work. EMI shows what goes on it.",
    "powah_reactor": "A lot of power. A lot of uranium.\n\n"
                     "The Powah manual has the shape. Keep it cool.",
    "fission": "If you're feeling brave. Keep it cool. Seriously.\n\n"
               "A big build with a lot of ways to go wrong. Read up before you fuel it, and build it far away.",

    # ------------------------------------------------------------ 8. Storage
    "backpack": "Your inventory is already full, isn't it.\n\n"
                "Leather, string, and a place to put things.",
    "drawers": "For when you have 47 stacks of cobblestone and nowhere to put them.\n\n"
               "Drawers hold a lot of one thing. A controller lets you dump into all of them at once.",
    "pipez": "Pipes. Item goes in, item comes out. Magic.\n\n"
             "One kind for items, one kind for power. Stop carrying things by hand.",
    "certus": "Rocks that glow. Science says they're useful.\n\n"
              "It's a crop, of course. One parent comes from the Nether side of things, the other from the sand.",
    "inscriber": "Prints circuits. Very high tech.\n\n"
                 "It's built around a Mekanism casing, so no skipping ahead. Press the AE2 Guide key while hovering over anything AE2 and it'll tell you more than you wanted to know.",
    "processors": "Tiny brains for your big computer.\n\n"
                  "The Inscriber needs the right presses. The Guide explains where those come from.",
    "me_network": "One terminal, everything you own. Feels good.\n\n"
                  "A brain, a drive, a screen, and cables between them. The AE2 Guide walks through the first setup.",
    "autocraft": "Teach it once, never craft it by hand again.\n\n"
                 "Patterns tell it how, crafting units give it room to think. The Guide has a whole section on this.",

    # ------------------------------------------------------------ 9. Getting Around
    "jetpack": "Falling into the void gets old.\n\n"
               "It's made of parts. EMI has them. Charge it before you jump.",
    "angel_ring": "You can fly now. Do not abuse this.\n\n"
                  "It runs on XP while you fly. A mob farm suddenly sounds like a good idea.",
    "building_gadget": "Walls, floors and pillars in one click. Your island just got a lot bigger.\n\n"
                       "It builds from blocks in your inventory and runs on power.",
    "exchanger": "Swap a whole wall of cobble for something pretty.\n\n"
                 "Pick the new block, point at the old wall.",
    "copy_paste": "Ctrl C, Ctrl V. For houses.\n\n"
                  "Copy something you built. Paste it somewhere else.",
    "wands": "Simpler than gadgets. Still magic.\n\n"
             "Click a wall, it gets longer. Click the checkmark when you have one.",
    "meka": "Fly on power instead of XP. Classy.\n\n"
            "The suit is just the start. Some of its upgrades let you leave the ground.",

    # ------------------------------------------------------------ 10. After the Wither
    "nether": "Bring a bucket of water. Oh wait.\n\n"
              "You know how portals work. Obsidian isn't as hard to get as it used to be.\n\n"
              "The Nether here is mostly empty space, but fortresses still float out there somewhere.",
    "blaze": "Fire guys. Bring snowballs.\n\n"
             "Fortresses have them. So does your farm, if you breed the right crop.",
    "wither_skulls": "Three spooky heads. Collect them all.\n\n"
                     "Wither skeletons hang out in fortresses. Or, you know, there's probably a crop for that.",
    "wither": "Don't fight it next to your base. Seriously.\n\n"
              "You know the shape. Bring armor, food, potions, and a backup plan.",
    "star_crop": "Yes, you can farm nether stars. No, it isn't fair.\n\n"
                 "This seed is crafted, not bred, and it wants a star to get started.",
    "end_eyes": "Twelve eyes, all staring at you. Creepy.\n\n"
                "There are no strongholds out here, so there's no portal to find. Give the eyes to the book and it'll open the way for you. "
                "Pearls come from endermen, and endermen love dark places.",
    "end": "Into the void. Fitting, really.\n\n"
           "Twelve eyes opened the way. From now on, type /end in the Overworld. Every trip costs 4 ender pearls.\n\n"
           "There's a little shrine at the edge of the landing platform. Step into it to go home. Or you could just die. Your call.",
    "dragon": "Big lizard. Very rude.\n\n"
              "Deal with the crystals first. Don't forget your souvenirs.",
    "draconium": "Purple metal from the End.\n\n"
                 "Mining it means going back to the End. Breeding it means not doing that.",
    "fusion": "A crafting ring. Very sci-fi.\n\n"
              "A core in the middle, injectors around it. Draconic's Information Tablet explains the layout.",
    "draconium_core": "Tiny core, big future.\n\n"
                      "The first of many cores. EMI has the recipe.",
    "wyvern_core": "Getting serious now.\n\n"
                   "This one needs a souvenir from the dragon.",
    "wyvern_chest": "Flight on power, and a shield that actually works.\n\n"
                    "Fusion crafting again.",
    "energy_core": "A battery the size of a house.\n\n"
                   "It's a multiblock, and it's picky about the layout. Check the Information Tablet.",
    "awakened": "Draconium, but woke.\n\n"
                "Takes a lot of power and more dragon bits than you'd like.",
    "draconic_core": "The biggest little core yet.\n\n"
                     "You know the drill. Fusion crafting.",
    "draconic_chest": "The best chestpiece around. You look great.\n\n"
                      "More fusion. More power. Totally worth it.",
    "chaos": "It lives on its own island in the End, and it hits very hard.\n\n"
             "Chaos islands are very far out in the End. Fly far. Then a bit further.\n\n"
             "Wear your best armor. Bring more food than you think you need.",
    "reactor": "Absurd power. It can also delete a good chunk of your base.\n\n"
               "Read the Information Tablet twice. Build it far away. Then read it again.",

    # ------------------------------------------------------------ 11. Making Worlds
    "shards": "Shiny rocks from other worlds.\n\n"
              "There's no ore for these out here. Crushed rocks from other dimensions on your best mesh might have some.",
    "machine_frame": "The base of every RFTools machine.\n\n"
                     "The Technology Guide covers everything in this chapter.",
    "researcher": "Science time.\n\n"
                  "Learn about the world, then turn what you learned into dimlets. The Technology Guide explains it.",
    "dimlets": "Little cards that make up a world.\n\n"
               "Start with blanks. You'll fill them in later.",
    "builder": "The machine that makes planets.\n\n"
               "Feed it dimlets and a lot of patience.",
    "power": "A world costs power every second, forever.\n\n"
             "Run out of power and the world goes with it. Plan ahead.",
    "first_dim": "You started on one tree. Now you're making planets.\n\n"
                 "Put the pieces together and build it. Step inside if you dare.",
    "ec_tables": "Bigger tables for bigger recipes.\n\n"
                 "It starts with a dark metal. EMI has the rest.",
    "ec_components": "Fancy ingots for fancy recipes.\n\n"
                     "Ender stuff and sparkly stuff. The big tables need both.",
    "ultimate": "The last big ingredient.\n\n"
                "It wants a little of everything you've done. The biggest table makes it.",
    "chaos_link": "Chaos, in a box.\n\n"
                  "Bring back pieces of the Chaos Guardian. Fusion crafting takes it from there.",
    "creative": "That's the book. Infinite power, from one tree and some dirt.\n\n"
                "One last recipe on the biggest table. It wants a little of everything. You did it. Nice work.",
}
