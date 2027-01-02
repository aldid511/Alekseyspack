#!/usr/bin/env python3
"""Recipes by horde tier, following balancing.md. Prints what each one costs and fails if a recipe misses its
cost target or uses a material of a later tier.

Writes kubejs/server_scripts/balance.js (guns, ammo, magazines, turrets, warheads: other mods' recipes) and
custom-mods/alekseyshordes/.../data/alekseyshordes/recipe/*.json (armor, repair kits, refractories, field hospital).
Medicine is scripts/gen-med-recipes.py, ammo types are kubejs/server_scripts/ammo_types.js.
Gun tiers are read from GearTuning.java, so a gun's recipe always matches its tooltip and damage bonus.
scripts/data/tacz-default-recipes.json holds TaCZ 1.2.0's own recipes: they decide which gun of a tier costs more."""
import json, os, re, statistics

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..")
MOD = os.path.join(ROOT, "custom-mods", "alekseyshordes", "src", "main")
OUT = os.path.join(MOD, "resources", "data", "alekseyshordes", "recipe")
TACZ = json.load(open(os.path.join(ROOT, "scripts", "data", "tacz-default-recipes.json")))
E = 6                                                       # the endless tier

# short name -> (item or #tag, iron-equivalent (assumed, machine time included), first tier that may use it)
ITEMS = {
    "iron": ("#c:ingots/iron", 1, 0), "copper": ("#c:ingots/copper", .3, 0), "log": ("#minecraft:logs", .1, 0),
    "powder": ("#c:gunpowders", .2, 0), "nugget": ("#c:nuggets/iron", .11, 0), "chest": ("minecraft:chest", .1, 0),
    "planks": ("#minecraft:planks", .02, 0), "bricks": ("minecraft:bricks", .2, 0), "stonebrick": ("minecraft:stone_bricks", .1, 0),
    "ironblock": ("minecraft:iron_block", 9, 0), "glass": ("minecraft:glass", .1, 0), "lapis": ("#c:gems/lapis", .25, 0),
    "gold": ("#c:ingots/gold", 2, 1), "redstone": ("#c:dusts/redstone", .25, 1), "goldblock": ("minecraft:gold_block", 18, 1),
    "brass": ("#c:ingots/brass", .4, 2), "casing": ("create:brass_casing", .5, 2), "cog": ("create:cogwheel", .1, 2),
    "andesite": ("create:andesite_alloy", .2, 2), "precision": ("create:precision_mechanism", 4, 2), "ironplate": ("#c:plates/iron", 1, 2),
    "steel": ("#c:ingots/steel", 2, 3), "steelplate": ("#c:plates/steel", 2, 3), "steelblock": ("#c:storage_blocks/steel", 18, 3),
    "component": ("immersiveengineering:component_steel", 8, 3), "lighteng": ("immersiveengineering:light_engineering", 4, 3),
    "treated": ("immersiveengineering:treated_wood_horizontal", .1, 3), "crate": ("alekseyshordes:crate_shell", 8, 3),
    "blaze": ("#c:rods/blaze", 1, 4), "diamond": ("#c:gems/diamond", 8, 4), "diamondblock": ("minecraft:diamond_block", 72, 4),
    "infused": ("mekanism:alloy_infused", 1.5, 4), "reinforced": ("mekanism:alloy_reinforced", 4, 4),
    "advanced": ("mekanism:advanced_control_circuit", 5, 4),
    "netherite": ("#c:ingots/netherite", 40, 5), "elite": ("mekanism:elite_control_circuit", 13, 5),
    "atomic": ("mekanism:alloy_atomic", 8, E), "ultimate": ("mekanism:ultimate_control_circuit", 29, E),
    "star": ("minecraft:nether_star", 150, E), "netheriteblock": ("minecraft:netherite_block", 360, E),
    # The Basic turret is the step from IE steel into Mekanism, so its parts are allowed one tier early.
    "osmium": ("#c:ingots/osmium", 1, 3), "basiccircuit": ("mekanism:basic_control_circuit", 2, 3), "steelcasing": ("mekanism:steel_casing", 9, 3),
}
GATES = {0: [], 1: ["gold", "redstone", "goldblock"], 2: ["precision", "brass"], 3: ["steel", "component", "steelplate", "steelblock"],
         4: ["infused", "advanced", "reinforced"], 5: ["elite", "netherite"], E: ["ultimate", "atomic"]}
problems, rows = [], []


def cost(m): return sum(ITEMS[k][1] * n for k, n in m.items())


def check(kind, name, tier, m, target=None, slack=.25, extra=0):
    c = cost(m) + extra
    if tier and not any(g in m for g in GATES[tier]): problems.append(f"{name}: no H{tier} gate item")
    for k in m:
        if ITEMS[k][2] > tier: problems.append(f"{name}: {k} belongs to a later tier than H{tier}")
    if target and abs(c - target) > target * slack: problems.append(f"{name}: costs {c:.0f}, target {target:.0f}")
    rows.append((kind, tier, name, c, target))
    return c


def ing(k):
    i = ITEMS[k][0]
    return {"tag": i[1:]} if i.startswith("#") else {"item": i}


js = {}


def table(rid, m, result, extra=()):
    """A recipe on TaCZ's gun smith table (also used by the turret workbench)."""
    js[rid] = {"type": "tacz:gun_smith_table_crafting",
               "materials": [{"item": {"item": i}, "count": n} for i, n in extra] + [{"item": ing(k), "count": n} for k, n in m.items()],
               "result": result}


# ---------------------------------------------------------------- guns
GUN_TARGET = {0: 16, 1: 30, 2: 60, 3: 110, 4: 200, 5: 400, E: 800}
GUN_PARTS = {0: {"log": 4}, 1: {"gold": 2, "redstone": 4}, 2: {"brass": 12, "precision": 3}, 3: {"component": 3, "brass": 8},
             4: {"infused": 12, "advanced": 6, "diamond": 4}, 5: {"elite": 6, "netherite": 3, "diamond": 6},
             E: {"ultimate": 8, "atomic": 16, "netherite": 4, "star": 1}}
GUN_FILL = {0: "iron", 1: "iron", 2: "iron"}                # steel from H3 on
STARTERS = {"glock_17", "db_short", "db_long", "springfield1873", "taurus943", "cz75", "m1911"}
ENDLESS = {"fn_evolys", "minigun", "hm50b"}
BASIS = {"#c:ingots/iron": 1, "#c:ingots/gold": 2, "#c:gems/diamond": 8, "#c:ingots/netherite": 40, "#c:rods/blaze": 1, "#c:gems/quartz": .3,
         "#c:gems/lapis": .25, "#minecraft:logs": .1, "#c:ingots/copper": .3, "#c:gems/amethyst": .3, "#minecraft:planks": .02, "#c:rods/wooden": .01}


def gun_tiers():
    src = open(os.path.join(MOD, "java", "dev", "aleksey", "hordes", "gear", "GearTuning.java")).read()
    t = {g: int(n) for g, n in re.findall(r'Map\.entry\("tacz:(\w+)", (\d)\)', src)}
    t.update({g: 0 for g in STARTERS}); t.update({g: E for g in ENDLESS})
    return t


def guns():
    tiers = gun_tiers()
    basis = {k[4:]: sum(BASIS[i] * n for i, n in d["m"].items()) for k, d in TACZ.items() if k.startswith("gun/")}
    assert set(basis) == set(tiers), set(basis) ^ set(tiers)
    for g, t in sorted(tiers.items(), key=lambda x: (x[1], basis[x[0]])):
        mid = statistics.median(basis[o] for o in tiers if tiers[o] == t)
        target = GUN_TARGET[t] * max(.75, min(1.3, basis[g] / mid))
        m = dict(GUN_PARTS[t]); fill = GUN_FILL.get(t, "steel")
        m[fill] = max(4, round((target - cost(m)) / ITEMS[fill][1]))
        check("gun", g, t, m, target, .15)
        table("tacz:gun/" + g, dict(sorted(m.items(), key=lambda x: -x[1])), TACZ["gun/" + g]["r"])


# ---------------------------------------------------------------- ammo
HAND = {  # rounds per hand craft, where TaCZ's own yield starves the turrets of a tier that has no machines yet
    "9mm": 100, "12g": 36, "45acp": 60}
HAND_COST = {"50bmg": {"copper": 60, "powder": 12, "lapis": 6, "blaze": 1}}
NO_LINE = {"40mm", "rpg_rocket"}                            # explosives stay slow and expensive
PISTOL = {"9mm", "45acp", "12g", "57x28", "46x30", "22wmr", "762x25", "357mag", "50ae"}
AMMO_KEYS = {"#c:ingots/copper": "copper", "#c:gunpowders": "powder", "#c:nuggets/iron": "nugget", "#c:gems/lapis": "lapis",
             "#c:ingots/iron": "iron", "#c:rods/blaze": "blaze"}


def ammo():
    """By hand at the table (never locked, so nobody runs dry), or half the price on a Create line."""
    for k, d in TACZ.items():
        if not k.startswith("ammo/"): continue
        a = k[5:]; m = HAND_COST.get(a) or {AMMO_KEYS[i]: n for i, n in d["m"].items()}
        r = dict(d["r"]); r["count"] = HAND.get(a, r["count"])
        table("tacz:ammo/" + a, m, r)
        each = cost(m) / r["count"]
        if a in NO_LINE:
            rows.append(("ammo", 4, a + " (100)", each * 100, None)); continue
        tip = "#c:nuggets/iron" if a in PISTOL else "#c:nuggets/steel"
        steps = ["#c:gunpowders", tip]
        line = .3 + .2 + (.11 if a in PISTOL else .22)
        n = max(1, round(line / (each / 2)))
        half = {"id": "create:copper_sheet"}
        ref = lambda i: {"tag": i[1:]} if i[0] == "#" else {"item": i}
        js["alekseyshordes:ammo_line/" + a] = {
            # The base is one round of the same caliber, given back below: Create tells lines apart by base and first step.
            "type": "create:sequenced_assembly", "ingredient": {"type": "neoforge:components", "items": "tacz:ammo", "strict": False,
                "components": {"minecraft:custom_data": {"AmmoId": "tacz:" + a}}}, "transitional_item": half, "loops": 1,
            "sequence": [{"type": "create:deploying", "ingredients": [{"item": "create:copper_sheet"}, ref(s)], "results": [half]} for s in ["#c:plates/copper"] + steps]
            + [{"type": "create:pressing", "ingredients": [{"item": "create:copper_sheet"}], "results": [half]}],
            "results": [{"id": "tacz:ammo", "count": n + 1, "components": {"minecraft:custom_data": {"AmmoId": "tacz:" + a}}}]}
        rows.append(("ammo", 2 if a in PISTOL else 3, a + " (100)", each * 100, None))
        rows.append(("ammo line", 2 if a in PISTOL else 3, a + " (100)", line / n * 100, None))


def magazines():
    """Extended magazines: level 1 H3, level 2 H4, level 3 H5."""
    for k, d in TACZ.items():
        m = re.search(r"extended_mag_(\d)$", k)
        if not m: continue
        lvl = int(m[1])
        parts = [{"steel": 6, "component": 1}, {"steel": 12, "infused": 4, "advanced": 1}, {"steel": 16, "elite": 2, "diamond": 2}][lvl - 1]
        check("magazine", k.split("/")[1], lvl + 2, parts, [20, 35, 74][lvl - 1])
        table("tacz:" + k, parts, d["r"])


# ---------------------------------------------------------------- turrets (balancing.md section 3; 1.5x for the ones that need nothing)
def turrets():
    done = {}
    for name, t, target, m, base in [
        ("scrap", 0, 20, {"iron": 14, "copper": 16, "log": 8}, None),
        ("brass", 2, 25, {"iron": 4, "brass": 16, "casing": 2, "precision": 3, "cog": 1, "andesite": 8}, None),
        ("modern", 2, 37, {"iron": 20, "brass": 8, "precision": 3, "redstone": 8}, None),
        ("steel", 3, 40, {"steel": 12, "component": 1, "lighteng": 2, "treated": 4}, None),
        ("industrial", 3, 60, {"steel": 20, "component": 2, "copper": 16}, None),
        ("basic", 3, 40, {"steel": 12, "osmium": 4, "basiccircuit": 2, "steelcasing": 1}, None),
        ("advanced", 4, 60, {"infused": 6, "advanced": 2}, "basic"),
        ("tactical", 4, 90, {"steel": 26, "infused": 8, "advanced": 4, "gold": 3}, None),
        ("elite", 5, 100, {"reinforced": 4, "elite": 2}, "advanced"),
        ("ultimate", E, 250, {"atomic": 8, "ultimate": 3}, "elite")]:
        done[name] = check("turret", name, t, m, target, .15, done[base] if base else 0)
        table(f"tacz_turrets:{name}_turret", m, {"type": "custom", "group": "tacz_turrets:turrets", "item": {"id": f"tacz_turrets:{name}_turret"}},
              [(f"tacz_turrets:{base}_turret", 1)] if base else [])


# ---------------------------------------------------------------- this mod's own crafting table recipes
def shaped(name, tier, kind, pattern, key, target=None, mod="alekseyshordes"):
    m = {}
    for ch in "".join(pattern).replace(" ", ""): m[key[ch]] = m.get(key[ch], 0) + 1
    c = check(kind, name, tier, m, target)
    with open(os.path.join(OUT, name + ".json"), "w") as f:
        json.dump({"type": "minecraft:crafting_shaped", "category": "misc", "pattern": pattern, "key": {c: ing(k) for c, k in key.items()},
                   "result": {"id": f"{mod}:{name}", "count": 1}}, f, indent=2)
        f.write("\n")
    return c


# Police and army gear (the Survival mod's): helmet, carrier or suit, pants, boots and plate of a tier. H2 wears H1's boots, H4 wears H3's pants and boots.
H, C, P, B, V, L = ["MGM", "M M"], ["M M", "MGM"], ["MGM", "M M", "M M"], ["M M", "MGM"], ["M M", "MGM", "MMM"], ["MMM", "MGM"]
ARMOR = {
    1: (28, {"police_helmet": (H, "iron", "gold"), "stab_vest": (V, "iron", "gold"), "police_pants": (P, "iron", "gold"), "work_boots": (B, "iron", "gold")}),
    2: (36, {"light_combat_helmet": (H, "iron", "precision"), "light_carrier": (V, "iron", "precision"), "field_pants": (P, "iron", "precision"), "steel_plate": (L, "ironplate", "precision")}),
    3: (85, {"combat_helmet": (H, "steelplate", "component"), "plate_carrier": (C, "steelplate", "component"), "combat_pants": (P, "steelplate", "component"),
             "combat_boots": (B, "steelplate", "component"), "ceramic_plate": (L, "steelplate", "component")}),
    4: (80, {"riot_helmet": (H, "reinforced", "advanced"), "heavy_carrier": (V, "reinforced", "advanced"), "composite_plate": (L, "reinforced", "advanced")}),
    5: (265, {"heavy_combat_helmet": (H, "reinforced", "netherite"), "assault_carrier": (C, "reinforced", "netherite"), "heavy_combat_pants": (P, "reinforced", "netherite"),
              "assault_boots": (B, "reinforced", "netherite"), "heavy_plate": (L, "reinforced", "elite")})}
SUITS = {"riot_suit": (4, ["MGM", "SMS", "MGM"], {"M": "reinforced", "G": "advanced", "S": "component"}, 46),
         "heavy_riot_suit": (5, ["MGM", "EME", "MGM"], {"M": "reinforced", "G": "netherite", "E": "elite"}, 126)}


def own():
    for t, (target, pieces) in ARMOR.items():
        total = sum(shaped(name, t, "armor piece", pat, {"M": m, "G": g}, mod="alekseyssurvival") for name, (pat, m, g) in pieces.items())
        rows.append(("armor set", t, f"armor of H{t}", total, target))
        if abs(total - target) > target * .15: problems.append(f"armor h{t}: {total:.0f}, target {target}")
    for name, (t, pattern, key, target) in SUITS.items(): shaped(name, t, "armor piece", pattern, key, target, "alekseyssurvival")
    X = ["CEC", "EME", "CEC"]
    shaped("basic_repair_kit", 0, "repair kit", X, {"C": "planks", "E": "iron", "M": "chest"}, 4)
    shaped("reinforced_repair_kit", 1, "repair kit", ["CIC", "GMG", "CIC"], {"C": "bricks", "I": "ironblock", "G": "gold", "M": "chest"}, 23)
    shaped("heavy_repair_kit", 4, "repair kit", X, {"C": "reinforced", "E": "advanced", "M": "chest"}, 36)
    shaped("military_repair_kit", E, "repair kit", X, {"C": "atomic", "E": "ultimate", "M": "chest"}, 148)
    for r, t, c, e, m, target in [(1, 1, "stonebrick", "iron", "goldblock", 22), (2, 2, "iron", "precision", "goldblock", 38),
                                  (3, 3, "steelblock", "component", "goldblock", 122), (4, 4, "steelblock", "advanced", "diamondblock", 164),
                                  (5, 5, "netherite", "elite", "diamondblock", 284), (6, E, "netherite", "ultimate", "star", 426),
                                  (7, E, "ultimate", "star", "netheriteblock", 1076)]:
        shaped(f"refractory_r{r}", t, "refractory", X, {"C": c, "E": e, "M": m}, target)
    shaped("field_hospital", 3, "field hospital", X, {"C": "component", "E": "glass", "M": "crate"}, 40)


# ---------------------------------------------------------------- Ballistix: endless-only warheads and the H5 cluster missile
def warheads():
    def grid(result, pattern, key):
        return {"type": "minecraft:crafting_shaped", "category": "misc", "pattern": pattern,
                "key": {c: {"tag": i[1:]} if i[0] == "#" else {"item": i} for c, i in key.items()}, "result": {"id": "ballistix:" + result, "count": 1}}
    star, ult = "minecraft:nether_star", "mekanism:ultimate_control_circuit"
    B = "ballistix:"
    # Antimatter used to start from the disabled nuclear warhead, which made all three antimatter tiers impossible.
    js["alekseyshordes:warhead/antimatter"] = grid("antimatter", ["CUC", "CSC", "CUC"], {"C": "#c:cells/anti_matter_large", "S": star, "U": ult})
    js["alekseyshordes:warhead/antigravity"] = grid("antigravity", ["EUE", "SAS", "EUE"], {"E": "minecraft:ender_eye", "A": B + "attractive", "S": star, "U": ult})
    js["alekseyshordes:warhead/missilecluster"] = grid("missilecluster", ["CMC", "MBM", "CMC"],
                                                       {"C": "mekanism:elite_control_circuit", "M": B + "missiletier3", "B": B + "condensive"})


guns(); ammo(); magazines(); turrets(); own(); warheads()
REMOVE = ["ballistix:" + w for w in ("antimatter", "antigravity", "missilecluster")]
with open(os.path.join(ROOT, "kubejs", "server_scripts", "balance.js"), "w") as f:
    f.write("""// Written by scripts/gen-balance-recipes.py from balancing.md. Do not edit by hand.
// Guns, ammo, extended magazines, turrets and the biggest warheads, priced by horde tier.
// Runs after ballistix_warheads.js (lower priority), which removes everything that needs a disabled warhead.
// priority: -10
ServerEvents.recipes(event => {
  const recipes = {
""" + ",\n".join(f"    {json.dumps(k)}: {json.dumps(v)}" for k, v in js.items()) + """
  }
  const warheads = """ + json.dumps(REMOVE) + """
  warheads.forEach(id => event.remove({ output: id }))
  let replaced = 0, added = 0
  Object.keys(recipes).forEach(id => {
    if (event.containsRecipe({ id: id })) replaced++
    event.remove({ id: id })
    event.custom(recipes[id]).id(id)
    added++
  })
  console.info(`balance: ${added} recipes set, ${replaced} default recipes replaced`)
})
""")
for kind, t, n, c, target in rows:
    print(f"{kind:14} {'E' if t == E else 'H%d' % t:3} {n:28} {c:8.1f} {'' if target is None else '%8.0f' % target}")
print(len(js), "script recipes")
if problems: raise SystemExit("\n".join(["PROBLEMS"] + problems))
