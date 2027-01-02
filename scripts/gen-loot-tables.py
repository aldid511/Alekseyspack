#!/usr/bin/env python3
"""Loot pools of every container: writes data/alekseyshordes/scavenge/*.json (read by loot/ScavengeTables.java, rolled by loot/LootRoller.java).
Targets: balancing.md section 12. Run from the repo root: python3 scripts/gen-loot-tables.py, then tools/loot/report.sh for the numbers.

Entry: item(id, weight, count, tiers, rarity). Tiers are H0..H5 and 6 = endless; "2" = from H2 on, "0-1" = only H0 and H1.
Rarity: 0 common, 1 uncommon, 2 rare, 3 epic. Dangerous places raise the weight of everything above common.
Ids starting with @ are made by the roller for the week's tier (@gun, @junkgun, @pistol, @long, @ammo, @armor, @sight, @magazine, @bayonet, @heavy);
ids starting with # roll once in another pool.
Places: in a hospital "clothes" means "clothes-hospital" if there is such a pool, and so for every pool, "#clothes" too.
Which building is which place, and which boxes become lockers there: PLACES and LOCKERS below.
rolls = how many stacks; chances = extra finds, each with its own chance (also higher in dangerous places).
"""
import json, os, re

from gear import GEAR

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..")
RES = os.path.join(ROOT, "custom-mods/alekseyshordes/src/main")
OUT = os.path.join(RES, "resources/data/alekseyshordes/scavenge")
AH = "alekseyshordes:"


def item(id, w=10, n="1", tier="0", r=0):
    e = {"id": id if ":" in id or id[0] in "@#" else "minecraft:" + id, "w": w}
    if n != "1": e["n"] = n
    if tier != "0": e["tier"] = tier if "-" in tier else tier + "-6"
    if r: e["r"] = r
    return e


def find(id, p, n="1", tier="0", r=0):
    e = item(id, 0, n, tier, r); del e["w"]; e["p"] = p
    return e


# Food is what keeps: cans. Nothing cooked lies around, and fresh things are only found on farms.
CAN = "alekseyssurvival:canned_"
FOOD = [item(CAN + "beans", 10), item(CAN + "soup", 9), item(CAN + "peaches", 8), item(CAN + "meat", 7), item("honey_bottle", 2, r=1), item("apple", 2)]
FOOD_FARM = [item(CAN + "beans", 6), item(CAN + "soup", 5), item(CAN + "peaches", 8), item(CAN + "meat", 4), item("potato", 8, "1-3"), item("carrot", 7, "1-3"), item("apple", 6, "1-2"), item("honey_bottle", 5)]
FOOD_ARMY = [item(CAN + "meat", 12), item(CAN + "beans", 10), item(CAN + "soup", 6), item(AH + "sentry_rations", 4, tier="1", r=1), item(AH + "field_kit_meal", 4, tier="2", r=1)]
MEDS_BASIC = [item("alekseyssurvival:bandage", 26, "1-3"), item("alekseyssurvival:painkillers", 12, "1-2"), item("alekseyssurvival:antiseptic", 9), item("alekseyssurvival:herbal_salve", 9), item("alekseyssurvival:splint", 6),
              item("alekseyssurvival:cigarette", 5, "1-3"), item("alekseyssurvival:herbal_antibiotics", 4, "1", "0", 1), item("alekseyssurvival:tourniquet", 6, "1", "0", 1), item("alekseyssurvival:sterile_gauze", 10, "1-2", "2"),
              item("alekseyssurvival:antibiotics", 4, "1", "1", 1)]
MEDS = MEDS_BASIC + [item("alekseyssurvival:sterile_gauze", 8, "1-3", "1-1"), item("alekseyssurvival:wound_gel", 9, "1-2", "1"), item("alekseyssurvival:morphine", 5, "1", "2", 1), item("alekseyssurvival:calming_drops", 5, "1", "2", 1), item("alekseyssurvival:saline", 5, "1", "2", 1),
                     item("alekseyssurvival:medkit", 5, "1", "2", 1), item("alekseyssurvival:plaster_cast", 4, "1", "2", 1), item("alekseyssurvival:surgical_kit", 3, "1", "2", 2),
                     item("alekseyssurvival:hemostatic_dressing", 7, "1-2", "4", 1), item("alekseyssurvival:antiviral_injector", 3, "1", "3", 2), item("alekseyssurvival:bone_knit_serum", 3, "1", "3", 2),
                     item("alekseyssurvival:combat_stim", 3, "1", "4", 2), item(AH + "panacea_injector", 1, "1", "5", 3)]
# Boxes hold made things from the mods, never raw resources: those come from mining and machines (balancing.md section 12).
# Create's basic parts are common. Later machine parts are rare and come only from their H tier on.
PARTS = [item("create:shaft", 18, "3-8"), item("create:cogwheel", 16, "2-6"), item("create:large_cogwheel", 9, "1-4"), item("create:belt_connector", 9, "1-3"), item("create:fluid_pipe", 8, "3-8"),
         item("create:propeller", 5, "1-2"), item("create:whisk", 4), item("create:andesite_casing", 6, "1-3"), item("immersiveengineering:component_iron", 9, "1-3", "1"),
         item("create:electron_tube", 8, "1-3", "2", 1), item("create:precision_mechanism", 2, "1", "2", 2), item("immersiveengineering:component_steel", 2, "1-2", "3", 2),
         item("mekanism:basic_control_circuit", 4, "1-2", "4", 1), item("mekanism:advanced_control_circuit", 2, "1", "4", 2), item("mekanism:elite_control_circuit", 2, "1", "5", 2),
         item("mekanism:ultimate_control_circuit", 1, "1", "6", 3)]
TOOLS = [item("torch", 12, "4-10"), item("flint_and_steel", 4), item("bucket", 4), item("shears", 3), item("iron_axe", 3, "1", "0", 1), item("iron_pickaxe", 3, "1", "0", 1),
         item("create:wrench", 3, "1", "0", 1), item(AH + "basic_repair_kit", 6, "1", "0-1", 1), item(AH + "reinforced_repair_kit", 5, "1", "2-3", 1), item(AH + "heavy_repair_kit", 5, "1", "4", 1),
         item(AH + "gun_repair_kit", 5, "1", "0", 1)]

# Never in a pool: nobody can do anything worth a slot with these. main() checks it.
USELESS = {"rotten_flesh", "poisonous_potato", "egg", "bowl", "glass_bottle", "book", "clock", "compass", "milk_bucket", "fire_charge", "experience_bottle", "melon_slice", "sweet_berries"}

# ---------------------------------------------------------------- places
# What kind of place a box or a dead zombie is in. Looked up in this order: the building's template (begins with), the
# structure (begins with), the zone of the Atlanta map. Any other building is "home", no building at all is "street".
# A zombie counts for where it slept, or else for where it died (survival/BodyHooks.java).
PLACES = {
    "camp": {"templates": ["military/tent_camp", "town/cabin"], "structures": ["military/tent_camp", "landmark_survivor_camp"]},
    "army": {"templates": ["military/"], "structures": ["military/", "landmark_checkpoint", "landmark_bunker", "landmark_military_base", "landmark_helicopter"], "zones": ["army", "base"]},
    "police": {"structures": ["landmark_police_station"]},
    "prison": {"structures": ["landmark_prison"], "zones": ["prison"]},
    "hospital": {"templates": ["town/clinic"], "structures": ["landmark_hospital", "landmark_field_hospital"]},
    "fire": {"templates": ["town/firehouse"], "structures": ["landmark_fire_station"]},
    "school": {"templates": ["town/library"], "structures": ["landmark_school"]},
    "work": {"templates": ["city/factory", "city/garage", "city/scrapyard", "city/small_warehouse", "city/tank_yard", "city/truck_depot", "town/autoshop", "town/gas", "town/storage"],
             "structures": ["landmark_gas_station", "landmark_power_plant", "landmark_radio_tower", "landmark_train_wreck", "landmark_warehouse", "landmark_water_tower"], "zones": ["industry", "power_plant"]},
    "office": {"templates": ["city/bank", "city/deco", "city/glass", "city/headquarters", "city/loft", "city/low_office", "town/townhall"], "structures": ["den_skyscraper"]},
    "farm": {"templates": ["city/barn"], "structures": ["landmark_farmstead"], "zones": ["farm"]},
}
# Share of the boxes drawn in a place that stand there as a locker or a wardrobe instead. New land and new weeks only.
LOCKERS = {
    "home": {"dresser": {"wardrobe": .45}},
    "farm": {"dresser": {"wardrobe": .45}},
    "camp": {"dresser": {"wardrobe": .45}},
    "office": {"dresser": {"locker": .5, "wardrobe": .2}, "filing_cabinet": {"locker": .12}},
    "work": {"dresser": {"locker": 1}, "filing_cabinet": {"locker": .4}, "tool_chest": {"locker": .15}},
    "police": {"dresser": {"locker": 1}, "filing_cabinet": {"locker": .45}, "duffel_bag": {"locker": .4}, "trash_pile": {"locker": .3}},
    "prison": {"dresser": {"locker": 1}, "filing_cabinet": {"locker": .45}, "tool_chest": {"locker": .3}, "trash_pile": {"locker": .3}},
    "hospital": {"dresser": {"locker": 1}, "filing_cabinet": {"locker": .4}, "trash_pile": {"locker": .3}},
    "fire": {"dresser": {"locker": 1}, "filing_cabinet": {"locker": .5}, "tool_chest": {"locker": .3}, "trash_pile": {"locker": .3}},
    "school": {"dresser": {"locker": 1}, "filing_cabinet": {"locker": .6}, "trash_pile": {"locker": .4}},
    "army": {"dresser": {"locker": 1}, "filing_cabinet": {"locker": .6}, "duffel_bag": {"locker": .4}, "trash_pile": {"locker": .5}},
}

# Clothes, armor and backpacks (Survival mod, scripts/data/gear.csv), by place: piece and weight. The tier is the table's.
# Boxes hold them empty. Armor lies only where somebody wore it to work.
S = "alekseyssurvival:"
TIER = {g["id"]: g for g in GEAR}


def wear(text):
    words = text.split()
    return [item(S + i, int(w), tier=str(TIER[i]["tier"]), r=2 if TIER[i]["kind"] == "armor" and TIER[i]["tier"] > 1 else min(1, TIER[i]["tier"])) for i, w in zip(words[::2], words[1::2])]


CLOTHES = {
    "": "t_shirt 12 hoodie 10 sweatpants 10 jeans 12 beanie 7 ball_cap 7 sneakers 10 work_gloves 5 school_bag 8 bike_helmet 4 work_pants 4 denim_jacket 6 leather_jacket 5 work_jacket 3 "
        "cargo_pants 6 leather_gloves 4 hiking_boots 5 chest_rig 1 duffel 4 daypack 5 tourist_pack 3",
    "office": "t_shirt 9 jeans 9 sneakers 9 hoodie 5 ball_cap 3 school_bag 4 denim_jacket 6 leather_jacket 7 leather_gloves 4 daypack 7",
    "work": "work_pants 14 hard_hat 12 work_gloves 12 t_shirt 6 jeans 4 work_jacket 12 work_boots 12 mechanic_gloves 9 duffel 4",
    "fire": "hard_hat 12 work_pants 12 t_shirt 6 work_gloves 6 work_jacket 14 work_boots 12 leather_gloves 8 duffel 6",
    "police": "t_shirt 3 jeans 3 ball_cap 3 sneakers 3 police_shirt 14 police_pants 14 stab_vest 6 police_helmet 6 work_boots 6 leather_gloves 4 duffel 3 riot_helmet 2 riot_suit 1",
    "prison": "prison_shirt 26 sweatpants 10 sneakers 10 beanie 6 t_shirt 5 police_shirt 4 police_pants 4 police_helmet 2 stab_vest 2 riot_helmet 2 riot_suit 1 heavy_riot_suit 1",
    "hospital": "scrubs 34 sneakers 12 sweatpants 6 t_shirt 6 jeans 3 daypack 3",
    "school": "school_bag 20 hoodie 12 t_shirt 10 sneakers 12 jeans 8 sweatpants 8 ball_cap 6 bike_helmet 8 beanie 5 daypack 5",
    "farm": "work_pants 10 jeans 10 work_gloves 12 ball_cap 8 t_shirt 6 denim_jacket 8 hiking_boots 8 leather_gloves 5 work_boots 5 cargo_pants 5 tourist_pack 3",
    "camp": "beanie 8 hoodie 8 jeans 6 work_gloves 5 tourist_pack 8 hiking_boots 10 cargo_pants 8 daypack 8 leather_jacket 4 chest_rig 3",
    "army": "t_shirt 10 sweatpants 5 beanie 5 work_gloves 4 police_shirt 4 work_boots 6 chest_rig 4 field_jacket 10 field_pants 10 light_combat_helmet 5 light_carrier 5 steel_plate 3 "
            "combat_shirt 8 combat_pants 6 combat_boots 8 combat_helmet 5 plate_carrier 4 ceramic_plate 3 tactical_gloves 5 assault_pack 3 softshell 6 heavy_carrier 3 composite_plate 3 "
            "heavy_combat_pants 3 assault_boots 4 heavy_combat_helmet 3 assault_carrier 3 heavy_plate 3 armored_gloves 3 field_pack 1",
}

# ---------------------------------------------------------------- MELEE WEAPONS: the one place for new ones
# MELEE = early weapons in ordinary boxes (H0 and H1 only), so a first one turns up within a few buildings. GOOD_MELEE = behind
# boards and metal. MELEE_KITCHEN, _BEDROOM, _TOOLS = what that kind of box holds.
# MELEE_LATE = H2 on, through late(). MELEE_BY_PLACE = pools for one place instead of MELEE, as {"police": [item("mod:baton", 10)], "fire": [...]}.
# MELEE_ODDS scales how often: 1 = about 8 in 10 that three small buildings hold a weapon.
MELEE = [item(AH + "baseball_bat", 18), item(AH + "lead_pipe", 14), item(AH + "kitchen_knife", 12), item(AH + "sharpened_pole", 8), item(AH + "shiv", 8), item(AH + "nail_bat", 8), item("stone_axe", 8), item("stone_shovel", 6),
         item(AH + "crowbar", 6, r=1), item(AH + "pipe_wrench", 5, r=1), item(AH + "pitchfork", 4, r=1), item(AH + "machete", 4, r=1)]
MELEE_KITCHEN = [item(AH + "kitchen_knife", 30), item("farmersdelight:iron_knife", 8), item(AH + "shiv", 4)]
MELEE_BEDROOM = [item(AH + "baseball_bat", 30), item(AH + "nail_bat", 8), item(AH + "shiv", 6), item(AH + "machete", 3, r=1)]
MELEE_TOOLS = [item(AH + "lead_pipe", 16), item(AH + "pipe_wrench", 12), item(AH + "crowbar", 12), item("stone_axe", 8), item("iron_shovel", 8), item(AH + "pitchfork", 6), item("iron_axe", 5, r=1)]
# From H2 on. Steel weapons can also be made.
MELEE_LATE = [item(AH + "police_baton", 14, tier="2"), item(AH + "fire_axe", 12, tier="2"), item(AH + "combat_knife", 12, tier="3"), item(AH + "sword", 8, tier="3", r=1), item(AH + "sledgehammer", 8, tier="3", r=1),
              item(AH + "katana", 4, tier="4", r=2)]
GOOD_MELEE = [item(AH + "machete", 12), item(AH + "crowbar", 10), item(AH + "pipe_wrench", 8), item(AH + "nail_bat", 8), item("iron_axe", 6), item(AH + "fire_axe", 5, tier="2"), item(AH + "police_baton", 5, tier="2")]
MELEE_BY_PLACE = {}
MELEE_ODDS = 1.0


def melee(p, pool="melee"): return find("#" + pool, round(min(1, p * MELEE_ODDS), 3), tier="0-1")


def late(p): return find("#melee_late", p, tier="2")


# Beat-up starter guns and a piece of clothing in ordinary boxes, on top of the normal loot: enough to equip a group.
# JUNK_ODDS scales how often: 1 = about one gun in three small buildings.
JUNK_ODDS = 1.0


def junk(gun, clothes=0): return [find(id, round(min(1, p * JUNK_ODDS), 3)) for id, p in (("@junkgun", gun), ("#clothes", clothes)) if p]


RAG = S + "cloth_strip"
T = {}


def table(name, rolls, entries, chances=()):
    T[name] = {"rolls": rolls, "entries": entries, **({"chances": list(chances)} if chances else {})}


# shared pools
table("food", "1", FOOD)
table("food-farm", "1", FOOD_FARM)
table("food-army", "1", FOOD_ARMY)
table("meds_basic", "1", MEDS_BASIC)
table("meds", "1", MEDS)
table("parts", "1", PARTS)
table("tools", "1", TOOLS)
table("melee", "1", MELEE)
table("melee_kitchen", "1", MELEE_KITCHEN)
table("melee_bedroom", "1", MELEE_BEDROOM)
table("melee_tools", "1", MELEE_TOOLS)
table("melee_late", "1", MELEE_LATE)
table("good_melee", "1", GOOD_MELEE)
for where, rows in MELEE_BY_PLACE.items(): table("melee-" + where, "1", rows)
for where, text in CLOTHES.items(): table("clothes" + (where and "-" + where), "1", wear(text))


# On dead zombies (survival/BodyHooks.java), dressed by their place: nurses in scrubs, workers in hard hats. Few wear anything
# worth taking, far fewer than boxes hold, because it always comes off. DEAD_CLOTHES = chance per zombie. Pockets: about half
# are empty. A zombie with a bag rolls its pockets 4 times. This is all a zombie has: entities/world_walker.json drops nothing.
DEAD_CLOTHES = .10
table("dead_clothes", "0", [item("#clothes", 1)], [find("#clothes", DEAD_CLOTHES)])
table("dressed", "1-3", [item("#clothes", 1)])      # /horde loot dead
SMOKES, BANDAGE = item(S + "cigarette", 14, "1-2"), item(S + "bandage", 8)
table("dead_pockets", "0-1", [SMOKES, BANDAGE, item(RAG, 10, "1-2"), item("@ammo", 7), item(CAN + "peaches", 3), item(CAN + "beans", 3), item("torch", 5, "1-2"), item(S + "painkillers", 3), item("#meds_basic", 3)])
table("dead_pockets-work", "0-1", [SMOKES, item("#parts", 20), item("torch", 8, "1-3"), BANDAGE, item(RAG, 6, "1-2"), item(CAN + "beans", 3), item(AH + "gun_repair_kit", 1, r=1)])
table("dead_pockets-hospital", "0-1", [item("#meds_basic", 34), item(S + "bandage", 14, "1-2"), item(S + "cigarette", 8, "1-2"), item(RAG, 4, "1-2")])
table("dead_pockets-prison", "0-1", [item(S + "cigarette", 34, "1-4"), item(RAG, 12, "1-3"), BANDAGE, item("#melee", 4, tier="0-1")])
table("dead_pockets-police", "0-1", [item("@ammo", 28), SMOKES, BANDAGE, item(S + "painkillers", 4)], [find("@pistol", .02)])
SOLDIER = "0-2", [item("@ammo", 24), item(S + "bandage", 8, "1-2"), item(S + "cigarette", 8, "1-2"), item("#meds", 5), item(CAN + "meat", 4)], [find(AH + "frag_grenade", .04)]
table("dead_soldier", *SOLDIER)
table("dead_pockets-army", *SOLDIER)


def packs(p): return [find(S + "assault_pack", p, tier="3", r=2), find(S + "field_pack", round(p / 2, 3), tier="5", r=3), find(S + "chest_rig", p, r=1)]

def mines(p, n="1-2"): return find(AH + "landmine", p, n)
def frags(p, n="1"): return find(AH + "frag_grenade", p, n)


# military
table("military_crate", "3-5", [item("@ammo", 40), item("#meds", 16), item("@armor", 9, r=1), item("#tools", 8), item(AH + "field_kit_meal", 5, "1", "2", 1),
                                item("@heavy", 4, tier="4", r=2)],
      [find("@gun", .30), find("@sight", .15, tier="2"), find("@magazine", .08, tier="1"), find("@bayonet", .08), late(.08), frags(.35, "1-2"), mines(.20), *packs(.06)])
table("ordnance_crate", "2-4", [item("tnt", 10, "1-3", "1", 1), item("@heavy", 18, tier="4", r=1), item("@ammo", 34)],
      [find("@magazine", .35, tier="1"), find("@launcher", .06, tier="4"), frags(.60, "2-4"), mines(.50, "2-4")])
table("rifle_case", "1-2", [item("@ammo", 10)], [find("@long", .70), find("@sight", .35, tier="2"), find("@bayonet", .15)])
table("ammo_box", "2-3", [item("@ammo", 10)], [find("@magazine", .05, tier="1"), find(AH + "bandoleer", .03, r=2), frags(.12)])
table("gun_safe", "1-3", [item("@ammo", 30), item(AH + "gun_repair_kit", 6, r=1)],
      [find("@gun", .80), find("@pistol", .30), find("@sight", .30, tier="2"), find("@magazine", .10, tier="1"), find("@bayonet", .15), frags(.15)])
table("airdrop_crate", "5-7", [item("@ammo", 40), item("#meds", 22), item("#parts", 14), item("@armor", 8, r=1), item("@heavy", 6, tier="4", r=1), item("#food", 8)],
      [find("@gun", 1), find("@armor", 1), find("@gun", .30), find("@sight", .60, tier="2"), find("@magazine", .50, tier="1"), find(AH + "bandoleer", .15, r=2), frags(.80, "2-3"), mines(.40, "2-3"), *packs(.15)])

# supplies
table("medical_chest", "3-5", [item("#meds", 10)], [find("alekseyssurvival:medkit", .10, tier="1", r=1)])
table("ration_crate", "2-3", [item(CAN + "meat", 10, "1-3"), item(CAN + "beans", 10, "1-3"), item(CAN + "soup", 8, "1-3"), item(CAN + "peaches", 6, "1-2"), item(AH + "sentry_rations", 5, "1", "1", 1),
                              item(AH + "field_kit_meal", 5, "1", "2", 1), item(AH + "siege_feast", 2, "1", "5", 2)])
table("parts_crate", "4-6", [item("#parts", 40), item("#tools", 6)], [find("create:precision_mechanism", .06, tier="2", r=2)])
table("tool_chest", "3-5", [item("#parts", 30), item("#tools", 14)], [find(AH + "gun_repair_kit", .08, r=1), melee(.40, "melee_tools"), late(.10), *junk(.08, .05), mines(.08)])
table("cooler", "1-2", [item("#food", 18), item(S + "vodka", 5, r=1), item(S + "cigarette", 4, "1-2"), item(S + "bandage", 3)])

# homes and offices
table("kitchen_cabinet", "1-2", [item("#food", 26), item("torch", 4, "1-3"), item(S + "cigarette", 4, "1-2"), item(RAG, 4, "1-2"), item(S + "vodka", 2, r=1), item("farmersdelight:iron_knife", 3, r=1)],
      [find("#meds_basic", .06), find("flint_and_steel", .04), melee(.20, "melee_kitchen"), *junk(.05)])
table("fridge", "1", [item("#food", 24), item(S + "vodka", 5, r=1), item(S + "herbal_antibiotics", 3, r=1), item(S + "saline", 3, tier="2", r=1), item(S + "antibiotics", 2, tier="1", r=1)], [find("#food", .25)])
table("medicine_cabinet", "1-2", [item("#meds_basic", 30), item(RAG, 4, "1-2")])
table("dresser", "1-2", [item("#clothes", 36), item(S + "cigarette", 8, "1-3"), item("#meds_basic", 10), item("@ammo", 8), item(RAG, 8, "1-3")],
      [find("@pistol", .05), melee(.25, "melee_bedroom"), late(.04), *junk(.10, .35)])
table("wardrobe", "2-3", [item("#clothes", 52), item(RAG, 10, "1-3"), item(S + "cigarette", 5, "1-2"), item("@ammo", 4)], [find("@pistol", .05), melee(.15, "melee_bedroom"), *junk(.05)])
table("filing_cabinet", "1-2", [item(S + "cigarette", 12, "1-2"), item("#meds_basic", 9), item("paper", 6, "2-5"), item("create:electron_tube", 4, tier="2", r=1), item("torch", 5, "1-3"), item("@ammo", 4)],
      [find("@ammo", .12), find("@pistol", .02), melee(.10), *junk(.08, .04)])
table("duffel_bag", "3-4", [item("@ammo", 24), item("#meds_basic", 22), item("#food", 15), item("#clothes", 12), item("#tools", 14), item("#parts", 6)], [find("@pistol", .10), find("@gun", .05), find(AH + "bandoleer", .02, r=2), melee(.30), late(.06), *junk(.15), frags(.06)])
table("trash_pile", "1-2", [item(RAG, 16, "1-3"), item(S + "cigarette", 10, "1-2"), item("#parts", 10), item("torch", 7, "1-3"), item(S + "bandage", 5)],
      [find("@ammo", .08), find("#meds_basic", .04), melee(.10), *junk(.06, .08)])

# lockers stand where people changed for work (LOCKERS above), so each place has its own
REST = [item(S + "cigarette", 9, "1-2"), item(S + "bandage", 5), item(RAG, 5, "1-3")]
table("locker", "1-2", [item("#clothes", 40), *REST, item("torch", 4, "1-3"), item("@ammo", 4)], [find("@pistol", .03), melee(.25), *junk(.06, .40)])
table("locker-work", "1-3", [item("#clothes", 36), *REST, item("#parts", 16), item("#tools", 8)], [melee(.35, "melee_tools"), *junk(.05, .30)])
table("locker-fire", "1-3", [item("#clothes", 38), *REST, item("#meds_basic", 12), item("#tools", 8)], [melee(.40), *junk(.03, .30)])
table("locker-hospital", "1-3", [item("#clothes", 32), item("#meds_basic", 26), item(S + "cigarette", 6, "1-2")], [find("#meds", .15), melee(.08), *junk(.02, .25)])
table("locker-school", "1-3", [item("#clothes", 40), *REST, item("#food", 6)], [melee(.15), *junk(.02, .30)])
table("locker-prison", "1-2", [item("#clothes", 32), item(S + "cigarette", 18, "1-4"), item(RAG, 8, "1-3"), item(S + "bandage", 5)], [melee(.35), *junk(.04, .25)])
table("locker-police", "2-3", [item("#clothes", 34), item("@ammo", 24), item(S + "bandage", 8, "1-2"), item(S + "cigarette", 6, "1-2")], [find("@pistol", .12), melee(.35), *junk(.05, .35)])
table("locker-army", "2-3", [item("#clothes", 30), item("@ammo", 24), item("#meds", 9), item(CAN + "meat", 4), item(S + "cigarette", 6, "1-3")],
      [find("@armor", .25, r=1), find("@pistol", .08), frags(.08), melee(.15), *packs(.05)])

# the many ordinary boxes of a building (LootSpots.java): a little, never gear
table("scraps", "1-3", [item(S + "cigarette", 12, "1-2"), item("torch", 9, "1-3"), item(RAG, 12, "1-3"), item(S + "bandage", 7), item("create:shaft", 9, "1-3"), item("create:cogwheel", 8, "1-2")],
      [find("@ammo", .15), find("#food", .08), find("#meds_basic", .10), melee(.10), *junk(.05, .05)])
table("scraps_clothes", "1-2", [item("#clothes", 20), item(RAG, 16, "1-3"), item(S + "cigarette", 9, "1-2"), item(S + "bandage", 4)], [find("@ammo", .12), melee(.10), *junk(.05)])
table("scraps_food", "1-2", [item(CAN + "beans", 7), item(CAN + "peaches", 7), item(CAN + "soup", 6), item(S + "cigarette", 8, "1-2"), item(RAG, 10, "1-2"), item("torch", 7, "1-2"), item(S + "vodka", 2, r=1)], [melee(.06), *junk(.03)])
table("scraps_meds", "1", [item(S + "bandage", 18, "1-2"), item(RAG, 14, "1-3"), item(S + "painkillers", 7), item(S + "antiseptic", 5), item(S + "cigarette", 4)])
table("scraps_tools", "2", [item("create:shaft", 14, "2-4"), item("create:cogwheel", 12, "1-3"), item("torch", 10, "1-3"), item("create:fluid_pipe", 6, "1-3"), item("flint_and_steel", 2), item(RAG, 4, "1-2")],
      [find("@ammo", .15), melee(.20, "melee_tools"), *junk(.05, .04)])

# on top of what the box in a blocked room holds (LootSpots.java, access.py): better melee and poor guns behind boards,
# the better of the poor guns behind metal
table("behind_boards", "1", [item("@ammo", 10), item("#food", 6), item("#meds_basic", 8)], [find("#good_melee", .60, tier="0-2"), find("@junkgun", .40), find("#clothes", .50)])
table("behind_metal", "1-2", [item("@ammo", 14), item("#meds", 6), item(AH + "gun_repair_kit", 3, r=1)], [find("@pistol", .40), find("@gun", .15), find("#good_melee", .40, tier="0-2"), find("@armor", .20)])

# the four old crates
table("supply_crate_medical", "3-4", [item("#meds", 10)])
table("supply_crate_food", "2-3", [item("#food", 20), item(S + "vodka", 1, r=1)], [find("#food", .30)])
table("supply_crate_utility", "3-5", [item("#parts", 20), item("#tools", 14)])
table("supply_crate_weapons", "2-4", [item("@ammo", 30), item("@armor", 3, r=1)], [find("@gun", .22), find("@sight", .10, tier="2"), find("@bayonet", .08), frags(.20, "1-2"), mines(.12)])

# ---------------------------------------------------------------- military places (loot/LootDanger.java)
# A container standing in one of these places rolls "<place>-<container>" instead of its own pool; a container without
# one keeps its pool. Worth of a visit: tools/loot/report.sh. Container counts are those of the designs.
def site(place, container, rolls, entries, chances=()): table(place + "-" + container, rolls, entries, chances)


def gun(p, tier="0"): return find("@gun", p, tier=tier)


def junkgun(p): return find("@junkgun", p, tier="0-1")


# street roadblock: a patrol's leftovers, open to someone with no weapon
site("street_roadblock", "ammo_box", "2-3", [item("@ammo", 30), item("alekseyssurvival:bandage", 10, "1-2")],
     [junkgun(.17), find("@pistol", .25, tier="2"), gun(.30, "4"), find("@armor", .06, tier="2", r=1)])
site("street_roadblock", "military_crate", "2-3", [item("@ammo", 40), item("#meds_basic", 16)],
     [junkgun(.17), find("@pistol", .25, tier="2"), gun(.30, "4"), find("@armor", .06, tier="2", r=1)])
# tent camp: medicine and food, a gun only by luck
site("tent_camp", "duffel_bag", "3-4", [item("#meds", 26), item("#food", 16), item("#clothes", 12), item("@ammo", 14)],
     [find("@pistol", .06), gun(.20, "2")])
# town checkpoint: one sure gun
site("town_checkpoint", "military_crate", "3-4", [item("@ammo", 40), item("#meds_basic", 16), item("#tools", 8)],
     [gun(1), find("@armor", .25, r=1), find("@sight", .20, tier="2"), find("@magazine", .20, tier="4"), frags(.15)])
site("town_checkpoint", "ammo_box", "2-3", [item("@ammo", 10)], [find("@long", .20, tier="2"), find("@magazine", .15, tier="4")])
# outpost: a long gun. After its climb the other crates are ammo boxes, so they carry the chance
site("street_outpost", "ammo_box", "2-3", [item("@ammo", 10)], [find("@long", .25), find("@sight", .12, tier="2"), frags(.06)])
site("street_outpost", "military_crate", "3-4", [item("@ammo", 40), item("#meds", 16), item("@armor", 9, r=1)],
     [find("@long", .50), find("@sight", .25, tier="2"), frags(.20)])
# command post: the safe
site("command_post", "gun_safe", "2-3", [item("@ammo", 30)],
     [gun(1), gun(.50), find(AH + "gun_repair_kit", .90, r=1), find("@sight", .60, tier="2"), find("@magazine", .35, tier="1")])
site("command_post", "military_crate", "3-5", [item("@ammo", 40), item("#meds", 16), item("@armor", 9, r=1), item("#tools", 8)],
     [gun(.25), find("@sight", .30, tier="2"), find("@magazine", .20, tier="1")])
# forward operating base: several guns, armor, heavy weapons
site("city_fob", "military_crate", "3-5", [item("@ammo", 40), item("#meds", 16), item("@armor", 9, r=1), item("@heavy", 4, tier="4", r=2)],
     [gun(.45), find("@armor", .40), find("@sight", .15, tier="2"), frags(.35, "1-2")])
site("city_fob", "rifle_case", "1-2", [item("@ammo", 10)], [find("@long", 1), find("@sight", .50, tier="2")])
site("city_fob", "ordnance_crate", "3-4", [item("tnt", 10, "1-3", "1", 1), item("@heavy", 20, tier="4", r=1), item("@ammo", 30)],
     [frags(1, "2-4"), mines(.60, "2-4"), find("@launcher", .20, tier="4")])

# ---------------------------------------------------------------- guns: tier from GearTuning, week 1 and endless picked by hand, ammo and magazine from the gun pack
H0 = {"glock_17": 20, "db_short": 14, "taurus943": 10, "m1911": 8, "p320": 8, "m1866": 6}
ENDLESS = {"fn_evolys", "minigun", "hm50b"}
MAIN = {"m9a4", "m870", "deagle", "ump45", "uzi", "p90", "ak47", "m4a1", "fn_fal", "mk14", "rpk", "svd", "pkm", "m107", "ai_awp", "fn_evolys"}
RARE = {"deagle_golden", "lonetrail", "springfield1873", "minigun", "taurus500"}
LAUNCHERS = {"m320", "rpg7"}
PISTOLS = {"glock_17", "taurus943", "m1911", "p320", "m9a4", "deagle", "deagle_golden", "rhino357", "hk_mk23", "cz75", "timeless50", "b93r", "tec_9", "taurus500"}


def guns():
    java = open(os.path.join(RES, "java/dev/aleksey/hordes/gear/GearTuning.java")).read()
    out = []
    for g, t in re.findall(r'entry\("tacz:(\w+)", (\d)\)', java):
        d = json.load(open(os.path.join(ROOT, f"kubejs/data/tacz/data/guns/{g}_data.json")))
        t = 0 if g in H0 else 6 if g in ENDLESS else int(t)
        kind = "launcher" if g in LAUNCHERS else "pistol" if g in PISTOLS else "long"
        out.append({"id": g, "tier": t, "w": H0.get(g) or (2 if g in RARE else 20 if g in MAIN else 6), "kind": kind, "ammo": d["ammo"].split(":")[1],
                    "mag": d.get("ammo_amount") or 100, "mode": d["fire_mode"][0].upper()})
    return sorted(out, key=lambda e: (e["tier"], e["id"]))


def ammo(*rows): return [{"id": i, "w": w, "n": n} for i, w, n in rows]


AMMO = [ammo(("9mm", 20, "10-22"), ("12g", 12, "5-11"), ("45acp", 6, "8-16"), ("22wmr", 4, "10-20")),
        ammo(("9mm", 20, "14-30"), ("12g", 14, "6-14"), ("50ae", 6, "7-14"), ("45acp", 5, "10-20"), ("357mag", 3, "6-12")),
        ammo(("45acp", 20, "20-40"), ("9mm", 16, "20-45"), ("57x28", 8, "25-50"), ("12g", 7, "8-16"), ("46x30", 4, "20-40")),
        ammo(("762x39", 20, "25-60"), ("556x45", 20, "25-60"), ("308", 12, "15-40"), ("545x39", 7, "25-60"), ("12g", 4, "10-20"), ("58x42", 3, "25-50")),
        ammo(("308", 20, "25-55"), ("762x39", 14, "35-75"), ("556x45", 10, "35-75"), ("762x54", 8, "20-45"), ("792x57", 3, "8-20")),
        ammo(("762x54", 20, "35-75"), ("50bmg", 12, "6-14"), ("338", 8, "8-18"), ("308", 10, "30-60"), ("30_06", 3, "10-20")),
        ammo(("308", 20, "45-90"), ("50bmg", 14, "8-18"), ("762x54", 12, "45-90"), ("338", 6, "10-20"))]
# Share of a normal stack that ammo has, by calendar week from week 1 (balancing.md section 12). Later weeks: full stacks.
AMMO_BY_WEEK = [0.7]
HEAVY = [{"id": "40mm", "tier": 4, "w": 10, "n": "1-3"}, {"id": "rpg_rocket", "tier": 5, "w": 8, "n": "1-2"}]
# balancing.md section 4: sights from H2, muzzles from H3; ammo types and magazine levels by tier
SIGHTS = [("sight_rmr_dot", 2, 12), ("sight_t2", 2, 12), ("laser_compact", 2, 8), ("scope_acog_ta31", 3, 8), ("muzzle_brake_cyclone_d2", 3, 8), ("muzzle_silencer_ursus", 3, 6), ("grip_magpul_afg", 3, 6),
          ("scope_elcan_4x", 3, 6), ("scope_standard_8x", 4, 6), ("muzzle_silencer_phantom_s1", 4, 5), ("scope_mk5hd", 5, 5), ("muzzle_silencer_vulture", 5, 4)]
MAGAZINES = [("ammo_mod_slug", 1, 10), ("ammo_mod_hp", 2, 10), ("extended_mag_1", 3, 10), ("light_extended_mag_1", 3, 8), ("shotgun_extended_mag_1", 3, 5), ("ammo_mod_fmj", 3, 8), ("extended_mag_2", 4, 10),
             ("light_extended_mag_2", 4, 6), ("sniper_extended_mag_2", 4, 6), ("ammo_mod_i", 4, 7), ("extended_mag_3", 5, 8), ("sniper_extended_mag_3", 5, 6), ("ammo_mod_he", 5, 5)]
BAYONETS = [("horde_bayonet_rusted", 1, 60), ("horde_bayonet_surplus", 2, 30), ("horde_bayonet_tempered", 3, 15), ("horde_bayonet_warden", 5, 4)]


# @armor: police and army gear of the week's tier; before the first horde night what people had at home. Plates are found more often, suits seldom.
def armor():
    first = [{"id": i, "tier": 0, "w": 10} for i in ("bike_helmet", "hard_hat", "work_pants", "police_shirt")]
    return first + [{"id": g["id"], "tier": g["tier"], "w": 20 if g["place"] == "plate" else 4 if "suit" in g["id"] else 10} for g in GEAR if g["kind"] == "armor"]


def check():
    """Mistakes in the tables above that the game would hide."""
    for name, t in T.items():
        for e in t["entries"] + t.get("chances", []):
            i = e["id"]
            assert i.removeprefix("minecraft:") not in USELESS, f"{name}: {i} is of no use"
            assert i[0] != "#" or i[1:] in T, f"{name}: no pool {i}"
        for tier in "0123456":
            assert name in ("dead_clothes", "melee_late") or any(e.get("tier", "0-6")[0] <= tier <= e.get("tier", "0-6")[-1] for e in t["entries"]), f"{name} is empty at tier {tier}"
    known = {*PLACES, "home", "street"}
    suffixes = [n.split("-", 1)[1] for n in T if "-" in n and n.split("-")[0] in T]
    assert set(suffixes) <= known and set(LOCKERS) <= known, set(suffixes) - known
    there = os.path.join(OUT, "../structure"), os.path.join(OUT, "../worldgen/structure")
    for where, p in PLACES.items():
        for key, root in zip(("templates", "structures"), there):
            for start in p.get(key, []):
                folder, begin = os.path.split(start)
                assert any(f.startswith(begin) for f in os.listdir(os.path.join(root, folder))), f"{where}: nothing is called {start}"


def main():
    os.makedirs(OUT, exist_ok=True)
    for f in os.listdir(OUT): os.remove(os.path.join(OUT, f))
    check()
    parts = lambda rows: [{"id": i, "tier": t, "w": w} for i, t, w in rows]
    files = dict(T); files["_places"] = {"places": PLACES, "lockers": LOCKERS}; files["_gear"] = {"guns": guns(), "ammo": AMMO, "ammo_by_week": AMMO_BY_WEEK, "heavy": HEAVY, "sights": parts(SIGHTS), "magazines": parts(MAGAZINES), "bayonets": parts(BAYONETS), "armor": armor()}
    for name, v in files.items():
        text = json.dumps(v, indent=1)
        text = re.sub(r"\{\s+([^{}\[\]]*?)\s+\}", lambda m: "{" + re.sub(r"\s*\n\s*", " ", m[1]) + "}", text)     # one entry per line
        with open(os.path.join(OUT, name + ".json"), "w") as f: f.write(text + "\n")
    # a dead zombie has what the dead_* pools give, nothing else
    with open(os.path.join(OUT, "../loot_table/entities/world_walker.json"), "w") as f: f.write('{"type": "minecraft:entity", "pools": []}\n')
    print(len(T), "pools,", len(files["_gear"]["guns"]), "guns")


if __name__ == "__main__":
    main()
