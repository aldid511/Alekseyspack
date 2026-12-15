"""Hand placement and art for each quest chapter.

POS: quest key -> (x, y) in quest-book units (one quest icon is about 1 unit; y grows downwards).
LABELS: (text, x, y) section labels drawn as pixel-art images.
COLOR: banner and label colour for the chapter.
Quests missing from POS fall back to the automatic column layout.
"""

CHAPTERS = {
    "island_life": {
        "color": "5a8f3c",
        "subtitle": "don't drop the sapling",
        "pos": {
            "welcome": (0, 0),
            "start_classic": (-2.5, -3), "start_lone_tree": (-2.5, -1.5), "start_sapling": (-2.5, 0),
            "start_pond": (-2.5, 1.5), "start_old_school": (-2.5, 3),
            "crook": (2, -1.5), "barrel": (2, 1.5),
            "silkworm": (4, -3), "water_crucible": (4, -0.5), "dirt": (4, 1.5),
            "string": (6, -3),
            "sieve": (8, 0),
            "cobble": (10, 1.5), "hammer": (12, 1.5), "gravel": (14, 1.5),
            "porcelain": (14, -0.5), "lava_crucible": (16, -0.5),
            "cobblegen": (18, -1.5),
        },
        "labels": [("Your Island", -2.5, -4.6), ("Wood and Leaves", 4, -4.6), ("Stone", 12, 3.1)],
    },
    "ores_from_dust": {
        "color": "8c8c94",
        "subtitle": "there's ore in that",
        "pos": {
            "flint_mesh": (0, 0),
            "iron": (2, -1.5), "copper": (2, 0), "gold": (2, 1.5),
            "stone_hammer": (4, -3), "iron_mesh": (4, -1.5),
            "redstone": (6, -3), "diamond": (6, -1.5), "prosperity": (6, 0), "compressed": (6, 1.5),
            "mech_sieve": (8, -3),
        },
        "labels": [("Gems", 6, -4.6)],
    },
    "mystical_breeding": {
        "color": "7b3fa0",
        "subtitle": "no free seeds",
        "pos": {
            "inferium_essence": (0, 0),
            "inferium_seeds": (2, -1), "crop_sticks": (2, 1),
            "analyzer": (4, 1),
            "first_cross": (6, 0),
            "tier1": (8, -1), "farmland": (8, 1.5),
            "infusion_crystal": (10, -1),
            "prudentium": (12, 0),
            "tier2": (14, 0),
            "harvester": (16, -2), "iron_crop": (16, 0), "stats": (16, 2),
            "gold_crop": (18, 0),
            "diamond_crop": (20, 0),
        },
        "labels": [("First Steps", 2, -3), ("The Crop Tree", 13, -3.4)],
    },
    "create": {
        "color": "c69c5d",
        "subtitle": "make it spin",
        "pos": {
            "andesite_alloy": (0, 0),
            "goggles": (2, -2), "water_wheel": (2, 0),
            "press": (4, -1.5), "fan": (4, 0), "millstone": (4, 1.5),
            "mixer": (6, -1.5), "auto_sieve": (6, 1),
            "zinc": (8, -1.5),
            "precision": (10, -1.5),
            "crafter": (12, -3), "steam": (12, 0),
        },
        "labels": [("Processing", 4, -3.4), ("Brass", 9, -3.4)],
    },
    "resource_animals": {
        "color": "d9b443",
        "subtitle": "optional but fun",
        "pos": {
            "chickens": (0, -1.5), "chicken_breeder": (2, -1.5),
            "bees": (0, 1.5), "bee_breeding": (2, 1.5),
        },
        "labels": [("Chickens", 1, -3), ("Bees", 1, 3)],
    },
    "immersive_engineering": {
        "color": "c0571b",
        "subtitle": "steel and copper wire",
        "pos": {
            "manual": (0, 0), "hammer_ie": (2, 0), "coke_oven": (4, 0), "coke": (6, 0),
            "blast_furnace": (8, 0), "steel": (10, 0),
            "dynamo": (12, -1.5), "engineering": (12, 1.5),
            "wires": (14, -1.5),
            "cloche": (16, -3), "crusher": (16, -0.25), "metal_press": (16, 1.5),
            "arc_furnace": (18, 0.6),
        },
        "labels": [("Steel", 5, -1.8), ("Power and Multiblocks", 15, -4.6)],
    },
    "mekanism": {
        "color": "3f86c7",
        "subtitle": "more ore per ore",
        "pos": {
            "osmium": (0, 0), "casing": (2, 0),
            "enrichment": (4, -1.5), "purification": (6, -1.5), "injection": (8, -1.5),
            "five_x": (10, -1.5), "fission": (12, -1.5),
            "energy_cube": (4, 0.5), "gas_gen": (6, 0.5),
            "powah_orb": (4, 3), "powah_crystals": (6, 3), "powah_reactor": (8, 3),
        },
        "labels": [("Ore Processing", 7, -3.2), ("Powah", 6, 4.4)],
    },
    "storage": {
        "color": "6a4fc9",
        "subtitle": "clean up that mess",
        "pos": {
            "backpack": (0, 0), "drawers": (2, -1.5), "pipez": (2, 1.5),
            "certus": (4, 1.5), "inscriber": (6, 1.5), "processors": (8, 1.5),
            "me_network": (10, 0.5), "autocraft": (12, 0.5),
        },
        "labels": [("Applied Energistics", 8, -1)],
    },
    "gear": {
        "color": "3fb0c9",
        "subtitle": "fly and build big",
        "pos": {
            "jetpack": (0, -1.5), "angel_ring": (2, -1.5), "meka": (4, -1.5),
            "building_gadget": (0, 1.5), "exchanger": (2, 1.5), "copy_paste": (4, 1.5), "wands": (2, 3),
        },
        "labels": [("Flight", 2, -3), ("Building", 2, 4.4)],
    },
    "beyond_the_wither": {
        "color": "8a2b3a",
        "subtitle": "the fun part",
        "pos": {
            "nether": (0, 0), "blaze": (2, -1.5), "wither_skulls": (2, 1.5), "wither": (4, 0),
            "end_eyes": (6, -1), "end": (8, -1), "star_crop": (6, 2),
            "dragon": (10, -3), "draconium": (10, -1),
            "fusion": (12, -1), "draconium_core": (14, -1), "wyvern_core": (16, -1),
            "wyvern_chest": (18, -3), "awakened": (18, -1), "energy_core": (18, 1),
            "draconic_core": (20, -1),
            "draconic_chest": (22, -3.5), "chaos": (23, -1),
            "reactor": (25.5, 0.5),
        },
        "labels": [("Draconic Evolution", 15, -4.6)],
    },
    "new_worlds": {
        "color": "2f9e8f",
        "subtitle": "the last page",
        "pos": {
            "shards": (0, -2), "machine_frame": (2, -2), "researcher": (4, -2), "dimlets": (6, -2),
            "builder": (8, -2), "power": (10, -2), "first_dim": (12, -2),
            "ec_tables": (0, 2), "ec_components": (3, 1.25), "chaos_link": (3, 2.75),
            "ultimate": (14, 0),
            "creative": (17, 0),
        },
        "labels": [("RFTools Dimensions", 6, -3.8), ("Extended Crafting", 1.5, 4.2)],
    },
}
