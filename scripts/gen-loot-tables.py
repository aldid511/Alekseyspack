#!/usr/bin/env python3
"""Loot pools of every container: writes data/alekseyshordes/scavenge/*.json (read by loot/ScavengeTables.java, rolled by loot/LootRoller.java).
Targets: balancing.md section 12. Run from the repo root: python3 scripts/gen-loot-tables.py, then tools/loot/report.sh for the numbers.

Entry: item(id, weight, count, tiers, rarity). Tiers are H0..H5 and 6 = endless; "2" = from H2 on, "0-1" = only H0 and H1.
Rarity: 0 common, 1 uncommon, 2 rare, 3 epic. Dangerous places raise the weight of everything above common.
Ids starting with @ are made by the roller for the week's tier (@gun, @pistol, @long, @ammo, @armor, @sight, @magazine, @bayonet, @heavy);
ids starting with # roll once in another pool.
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


FOOD = [item("alekseyssurvival:canned_beans", 9, "1-2"), item("alekseyssurvival:canned_soup", 7, "1-2"), item("alekseyssurvival:canned_meat", 5), item("alekseyssurvival:canned_peaches", 6, "1-2"),
        item("bread", 6, "1-3"), item("baked_potato", 5, "1-4"), item("carrot", 4, "2-4"), item("apple", 4, "1-3"), item("beetroot_soup", 4), item("mushroom_stew", 4),
        item("cooked_chicken", 7, "1-3", "1"), item("cooked_porkchop", 6, "1-3", "1"), item("cooked_beef", 6, "1-3", "1"), item("farmersdelight:beef_stew", 3, "1", "1", 1),
        item("honey_bottle", 3, "1", "0", 1), item("golden_carrot", 6, "2-5", "3", 1), item("golden_apple", 2, "1", "5", 2)]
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

# Clothes and civilian backpacks (Survival mod, scripts/data/gear.csv): empty when found in a box. The two army packs are finds of military crates.
S = "alekseyssurvival:"
CLOTHES = [item(S + "t_shirt", 12), item(S + "hoodie", 10), item(S + "sweatpants", 10), item(S + "jeans", 12), item(S + "beanie", 7), item(S + "ball_cap", 7), item(S + "sneakers", 10),
           item(S + "work_gloves", 7), item(S + "school_bag", 9), item(S + "denim_jacket", 5, tier="1"), item(S + "leather_jacket", 4, tier="1", r=1), item(S + "work_jacket", 4, tier="1", r=1),
           item(S + "cargo_pants", 5, tier="1", r=1), item(S + "leather_gloves", 4, tier="1"), item(S + "hiking_boots", 5, tier="1"), item(S + "chest_rig", 3, tier="1", r=1),
           item(S + "duffel", 4, tier="1", r=1), item(S + "daypack", 5, tier="1"), item(S + "tourist_pack", 3, tier="2", r=1),
           item(S + "work_pants", 6), item(S + "scrubs", 3), item(S + "prison_shirt", 2), item(S + "bike_helmet", 4), item(S + "hard_hat", 3), item(S + "mechanic_gloves", 3, tier="1"), item(S + "work_boots", 4, tier="1")]

# Early melee weapons (H0 and H1 only), so a first weapon turns up within a few ordinary buildings. By place: knives in kitchens, bats in bedrooms, tools in garages.
# MELEE_ODDS scales how often: 1 = about 8 in 10 that three small buildings hold a weapon.
MELEE = [item(AH + "baseball_bat", 18), item(AH + "lead_pipe", 14), item(AH + "kitchen_knife", 12), item(AH + "sharpened_pole", 8), item(AH + "shiv", 8), item(AH + "nail_bat", 8), item("stone_axe", 8), item("stone_shovel", 6),
         item(AH + "crowbar", 6, r=1), item(AH + "pipe_wrench", 5, r=1), item(AH + "pitchfork", 4, r=1), item(AH + "machete", 4, r=1)]
MELEE_KITCHEN = [item(AH + "kitchen_knife", 30), item("farmersdelight:iron_knife", 8), item(AH + "shiv", 4)]
MELEE_BEDROOM = [item(AH + "baseball_bat", 30), item(AH + "nail_bat", 8), item(AH + "shiv", 6), item(AH + "machete", 3, r=1)]
MELEE_TOOLS = [item(AH + "lead_pipe", 16), item(AH + "pipe_wrench", 12), item(AH + "crowbar", 12), item("stone_axe", 8), item("iron_shovel", 8), item(AH + "pitchfork", 6), item("iron_axe", 5, r=1)]
# From H2 on. Steel weapons can also be made.
MELEE_LATE = [item(AH + "police_baton", 14, tier="2"), item(AH + "fire_axe", 12, tier="2"), item(AH + "combat_knife", 12, tier="3"), item(AH + "sword", 8, tier="3", r=1), item(AH + "sledgehammer", 8, tier="3", r=1),
              item(AH + "katana", 4, tier="4", r=2)]
MELEE_ODDS = 1.0


def melee(p, pool="melee"): return find("#" + pool, round(min(1, p * MELEE_ODDS), 3), tier="0-1")


def late(p): return find("#melee_late", p, tier="2")


# Beat-up starter guns and worn clothes, in ordinary boxes everywhere: enough to equip a group, on top of the normal loot.
# JUNK_ODDS scales how often: 1 = about one gun in three small buildings and one piece of clothing per building.
JUNK_ODDS = 1.0


# Of the clothing, 7 in 10 are ordinary clothes that open inventory slots, the rest worn leather and chainmail.
def junk(gun, gear): return [find(id, round(min(1, p * JUNK_ODDS), 3)) for id, p in (("@junkgun", gun), ("#clothes", gear * .7), ("@junkgear", gear * .3)) if p]


T = {}


def table(name, rolls, entries, chances=()):
    T[name] = {"rolls": rolls, "entries": entries, **({"chances": list(chances)} if chances else {})}


# shared pools
table("food", "1", FOOD)
table("meds_basic", "1", MEDS_BASIC)
table("meds", "1", MEDS)
table("parts", "1", PARTS)
table("tools", "1", TOOLS)
table("melee", "1", MELEE)
table("melee_kitchen", "1", MELEE_KITCHEN)
table("melee_bedroom", "1", MELEE_BEDROOM)
table("melee_tools", "1", MELEE_TOOLS)
table("melee_late", "1", MELEE_LATE)
table("clothes", "1", CLOTHES)


# On dead zombies (survival/BodyHooks.java). Few of them wear anything worth taking, far fewer than boxes hold, because it always comes off.
# DEAD_CLOTHES = chance per zombie. Pockets: about half are empty. A zombie with a bag rolls its pockets 4 times.
DEAD_CLOTHES = .10
table("dead_clothes", "0", [item("#clothes", 1)], [find("#clothes", DEAD_CLOTHES)])
table("dead_pockets", "0-1", [item(S + "cigarette", 14, "1-2"), item(S + "bandage", 9), item("@ammo", 7), item(S + "canned_beans", 5), item(S + "canned_peaches", 4), item("glass_bottle", 6), item("book", 3),
                              item("torch", 5, "1-2"), item(S + "painkillers", 3), item("create:cogwheel", 4, "1-2"), item("create:shaft", 4, "1-3"), item("#meds_basic", 3)])
table("dead_soldier", "0-2", [item("@ammo", 24), item(S + "bandage", 8, "1-2"), item(S + "cigarette", 8, "1-2"), item("#meds", 5), item(S + "canned_meat", 4)], [find(AH + "frag_grenade", .04)])


def packs(p): return [find(S + "assault_pack", p, tier="3", r=2), find(S + "field_pack", round(p / 2, 3), tier="5", r=3), find(S + "chest_rig", p, r=1)]

def mines(p, n="1-2"): return find(AH + "landmine", p, n)
def frags(p, n="1"): return find(AH + "frag_grenade", p, n)


# military
table("military_crate", "3-5", [item("@ammo", 40), item("#meds", 16), item("@armor", 9, r=1), item("#tools", 8), item(AH + "field_kit_meal", 5, "1", "2", 1),
                                item("@heavy", 4, tier="4", r=2)],
      [find("@gun", .30), find("@sight", .15, tier="2"), find("@magazine", .08, tier="1"), find("@bayonet", .08), late(.08), frags(.35, "1-2"), mines(.20), *packs(.06)])
table("ordnance_crate", "2-4", [item("tnt", 10, "1-3", "1", 1), item("@heavy", 18, tier="4", r=1), item("@ammo", 34), item("fire_charge", 6, "1-3", "1")],
      [find("@magazine", .35, tier="1"), find("@launcher", .06, tier="4"), frags(.60, "2-4"), mines(.50, "2-4")])
table("rifle_case", "1-2", [item("@ammo", 10)], [find("@long", .70), find("@sight", .35, tier="2"), find("@bayonet", .15)])
table("ammo_box", "2-3", [item("@ammo", 10)], [find("@magazine", .05, tier="1"), find(AH + "bandoleer", .03, r=2), frags(.12)])
table("gun_safe", "1-3", [item("@ammo", 30), item(AH + "gun_repair_kit", 6, r=1)],
      [find("@gun", .80), find("@pistol", .30), find("@sight", .30, tier="2"), find("@magazine", .10, tier="1"), find("@bayonet", .15), frags(.15)])
table("airdrop_crate", "5-7", [item("@ammo", 40), item("#meds", 22), item("#parts", 14), item("@armor", 8, r=1), item("@heavy", 6, tier="4", r=1), item("#food", 8)],
      [find("@gun", 1), find("@armor", 1), find("@gun", .30), find("@sight", .60, tier="2"), find("@magazine", .50, tier="1"), find(AH + "bandoleer", .15, r=2), frags(.80, "2-3"), mines(.40, "2-3"), *packs(.15)])

# supplies
table("medical_chest", "3-5", [item("#meds", 10)], [find("alekseyssurvival:medkit", .10, tier="1", r=1)])
table("ration_crate", "3-4", [item("bread", 10, "3-7"), item("baked_potato", 10, "4-8"), item("cooked_beef", 9, "3-6"), item("golden_carrot", 8, "4-9", "3"), item(AH + "sentry_rations", 4, "1", "1", 1),
                              item(AH + "field_kit_meal", 4, "1", "2", 1), item(AH + "siege_feast", 2, "1", "5", 2)])
table("parts_crate", "4-6", [item("#parts", 40), item("#tools", 6)], [find("create:precision_mechanism", .06, tier="2", r=2)])
table("tool_chest", "3-5", [item("#parts", 30), item("#tools", 14)], [find(AH + "gun_repair_kit", .08, r=1), melee(.40, "melee_tools"), late(.10), *junk(0.08, 0.15), mines(.08)])
table("cooler", "1-3", [item("#food", 20), item("melon_slice", 8, "2-5"), item("sweet_berries", 7, "2-6"), item("alekseyssurvival:vodka", 3, r=1), item("cooked_cod", 6, "1-3")])

# homes and offices
table("kitchen_cabinet", "2-4", [item("#food", 34), item("bowl", 5, "1-2"), item("glass_bottle", 8, "1-2"), item("farmersdelight:iron_knife", 2, r=1)],
      [find("#meds_basic", .06), find("flint_and_steel", .04), melee(.20, "melee_kitchen"), *junk(0.05, 0.05)])
table("fridge", "2-3", [item("rotten_flesh", 14, "1-4"), item("#food", 26), item("milk_bucket", 4), item("sweet_berries", 5, "2-5"), item("poisonous_potato", 4), item("egg", 5, "1-4")])
table("medicine_cabinet", "1-2", [item("#meds_basic", 30), item("glass_bottle", 5)])
table("dresser", "1-3", [item("alekseyssurvival:cigarette", 10, "1-3"), item("#clothes", 26), item("book", 3),
                         item("torch", 4, "2-5"), item("#meds_basic", 12), item("@ammo", 8)],
      [find("@pistol", .05), find("clock", .02, r=1), melee(.25, "melee_bedroom"), late(.04), *junk(0.1, 0.45)])
table("filing_cabinet", "1-3", [item("book", 8), item("alekseyssurvival:cigarette", 10, "1-2"), item("#meds_basic", 7), item("#parts", 8), item("experience_bottle", 5, "1-2", r=1), item("compass", 2, r=1)],
      [find("@ammo", .12), find("@pistol", .02), melee(.10), *junk(0.08, 0.12)])
table("duffel_bag", "3-4", [item("#food", 24), item("@ammo", 22), item("#meds_basic", 22), item("#tools", 14), item("#parts", 8)], [find("@pistol", .10), find("@gun", .05), find(AH + "bandoleer", .02, r=2), melee(.30), late(.06), *junk(0.15, 0.35), frags(.06)])
table("trash_pile", "1-2", [item("rotten_flesh", 14, "1-2"), item("glass_bottle", 12), item("alekseyssurvival:cigarette", 8, "1-2"), item("#parts", 8), item("torch", 6, "1-3"), item("alekseyssurvival:bandage", 5)],
      [find("@ammo", .08), find("#meds_basic", .04), melee(.10), *junk(0.06, 0.15)])

# the many ordinary boxes of a building (LootSpots.java): a little, never gear
table("scraps", "2-3", [item("alekseyssurvival:cigarette", 12, "1-2"), item("torch", 10, "1-3"), item("glass_bottle", 9), item("alekseyssurvival:bandage", 8), item("book", 3), item("create:shaft", 9, "1-3"),
                        item("create:cogwheel", 8, "1-2")], [find("@ammo", .15), find("#food", .15), find("#meds_basic", .10), melee(.10), *junk(.05, .15)])
table("scraps_food", "2-3", [item("alekseyssurvival:canned_beans", 5), item("alekseyssurvival:canned_peaches", 5), item("bread", 5), item("baked_potato", 5, "1-2"), item("carrot", 8, "1-2"), item("apple", 8), item("glass_bottle", 10), item("bowl", 6), item("rotten_flesh", 10, "1-2"),
                             item("sweet_berries", 7, "1-3"), item("melon_slice", 6, "1-2")], [melee(.06), *junk(0.03, 0.05)])
table("scraps_meds", "1", [item("glass_bottle", 12), item("alekseyssurvival:bandage", 18, "1-2"), item("alekseyssurvival:painkillers", 7), item("alekseyssurvival:antiseptic", 5), item("alekseyssurvival:cigarette", 6)])
table("scraps_tools", "2", [item("create:shaft", 14, "2-4"), item("create:cogwheel", 12, "1-3"), item("torch", 10, "1-3"), item("create:fluid_pipe", 6, "1-3"), item("flint_and_steel", 2)],
      [find("@ammo", .15), melee(.20, "melee_tools"), *junk(.05, .12)])

# on top of what the box in a blocked room holds (LootSpots.java, access.py): better melee and poor guns behind boards,
# the better of the poor guns behind metal
GOOD_MELEE = [item(AH + "machete", 12), item(AH + "crowbar", 10), item(AH + "pipe_wrench", 8), item(AH + "nail_bat", 8), item("iron_axe", 6), item(AH + "fire_axe", 5, tier="2"), item(AH + "police_baton", 5, tier="2")]
table("good_melee", "1", GOOD_MELEE)
table("behind_boards", "1", [item("@ammo", 10), item("#food", 6), item("#meds_basic", 8)], [find("#good_melee", .60, tier="0-2"), find("@junkgun", .40), find("@junkgear", .50)])
table("behind_metal", "1-2", [item("@ammo", 14), item("#meds", 6), item(AH + "gun_repair_kit", 3, r=1)], [find("@pistol", .40), find("@gun", .15), find("#good_melee", .40, tier="0-2"), find("@armor", .20)])

# the four old crates
table("supply_crate_medical", "3-4", [item("#meds", 10)])
table("supply_crate_food", "3-5", [item("#food", 20), item("golden_carrot", 3, "1-3", "2", 1)])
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
site("tent_camp", "duffel_bag", "3-4", [item("#meds", 26), item("#food", 26), item("@ammo", 14)],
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


def main():
    os.makedirs(OUT, exist_ok=True)
    for f in os.listdir(OUT): os.remove(os.path.join(OUT, f))
    parts = lambda rows: [{"id": i, "tier": t, "w": w} for i, t, w in rows]
    files = dict(T); files["_gear"] = {"guns": guns(), "ammo": AMMO, "ammo_by_week": AMMO_BY_WEEK, "heavy": HEAVY, "sights": parts(SIGHTS), "magazines": parts(MAGAZINES), "bayonets": parts(BAYONETS), "armor": armor()}
    for name, v in files.items():
        text = json.dumps(v, indent=1)
        text = re.sub(r"\{\s+([^{}\[\]]*?)\s+\}", lambda m: "{" + re.sub(r"\s*\n\s*", " ", m[1]) + "}", text)     # one entry per line
        with open(os.path.join(OUT, name + ".json"), "w") as f: f.write(text + "\n")
    print(len(T), "pools,", len(files["_gear"]["guns"]), "guns")


if __name__ == "__main__":
    main()
