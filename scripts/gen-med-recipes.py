#!/usr/bin/env python3
"""Every medicine recipe in the pack, in tier order. Writes custom-mods/alekseyshordes/.../data/alekseyshordes/recipe/*.json.
The medicines are items of the Survival mod (custom-mods/alekseyssurvival); crops and crates are the horde mod's.
Tiers follow balancing.md: H0-H1 by hand from crops, H2-H3 Create lines, H4-H5 Mekanism parts on a Create line.
Re-run after editing; a recipe dropped from this file must have its .json deleted by hand."""
import json, os

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..")
OUT = os.path.join(ROOT, "custom-mods", "alekseyshordes", "src", "main", "resources", "data", "alekseyshordes", "recipe")
UNFINISHED = "s:unfinished_med"


def full(i):
    """Short names: "x" is the horde mod's, "s:x" the Survival mod's, "#c:..." is a tag, "mod:x" stays as it is."""
    return "alekseyssurvival:" + i[2:] if i.startswith("s:") else i if ":" in i else "alekseyshordes:" + i


def ing(i):
    return {"tag": i[1:]} if i.startswith("#") else {"item": full(i)}


def write(name, obj, *mods):
    if mods: obj = {"neoforge:conditions": [{"type": "neoforge:mod_loaded", "modid": m} for m in mods], **obj}
    with open(os.path.join(OUT, name + ".json"), "w") as f:
        json.dump(obj, f, indent=2)
        f.write("\n")


def out(item, count=1): return {"id": full(item), "count": count}


def hand(name, ings, result, count=1, *mods):
    assert len(ings) <= 9, name
    write(name, {"type": "minecraft:crafting_shapeless", "category": "misc", "ingredients": [ing(i) for i in ings],
                 "result": out(result, count)}, *mods)


def mix(name, ings, result, count=1, water=0, heat="heated"):
    """Create mixer; water in mB, heat "heated" or None."""
    i = [ing(x) for x in ings]
    if water: i.append({"type": "neoforge:single", "amount": water, "fluid": "minecraft:water"})
    r = {"type": "create:mixing", "ingredients": i, "results": [out(result, count)]}
    if heat: r["heat_requirement"] = heat
    write(name, r, "create")


def line(name, start, steps, result, count=1, loops=1, mods=()):
    """Create sequenced assembly. Steps: an item (deployer), "water:<mB>" (spout) or "press"."""
    seq = []
    for s in steps:
        base = {"item": full(UNFINISHED)}
        if s == "press": typ, i = "create:pressing", [base]
        elif s.startswith("water:"): typ, i = "create:filling", [base, {"type": "neoforge:single", "amount": int(s[6:]), "fluid": "minecraft:water"}]
        else: typ, i = "create:deploying", [base, ing(s)]
        seq.append({"type": typ, "ingredients": i, "results": [{"id": full(UNFINISHED)}]})
    write(name, {"type": "create:sequenced_assembly", "ingredient": ing(start), "loops": loops, "results": [out(result, count)],
                 "sequence": seq, "transitional_item": {"id": full(UNFINISHED)}}, "create", *mods)


def infuse(name, item, tag, amount, result):
    """Mekanism metallurgic infuser."""
    write(name, {"type": "mekanism:metallurgic_infusing", "chemical_input": {"amount": amount, "tag": tag},
                 "item_input": {"count": 1, **ing(item)}, "output": out(result), "per_tick_usage": False}, "mekanism")


# ---- H0-H1: by hand, straight from the garden. Cheap on purpose: medicine is never a wall early.
hand("bandage_from_cotton", ["cotton"] * 2, "s:bandage")
hand("bandage_from_wool", ["#minecraft:wool", "minecraft:string"], "s:bandage", 2)
hand("bandage_from_cloth", ["s:cloth_strip"] * 2, "s:bandage")
hand("tourniquet_from_cloth", ["s:cloth_strip"] * 2 + ["minecraft:stick"], "s:tourniquet")
hand("splint_from_cloth", ["minecraft:stick", "minecraft:stick", "s:cloth_strip"], "s:splint")
hand("tourniquet", ["cotton", "minecraft:string", "minecraft:stick"], "s:tourniquet", 2)
hand("splint", ["minecraft:stick", "minecraft:stick", "minecraft:string"], "s:splint")
hand("antiseptic_from_garlic", ["garlic", "garlic", "minecraft:glass_bottle"], "s:antiseptic")
hand("painkillers_from_herbs", ["yarrow", "medicinal_poppy", "minecraft:paper"], "s:painkillers", 2)
hand("herbal_salve", ["yarrow", "aloe", "minecraft:bowl"], "s:herbal_salve", 2)
hand("herbal_antibiotics", ["garlic", "sage", "minecraft:honey_bottle"], "s:herbal_antibiotics")
hand("herbal_antibiotics_brew", ["garlic", "garlic", "sage", "sage", "minecraft:glass_bottle"], "s:herbal_antibiotics")  # without a bee nest
hand("poppy_tea", ["medicinal_poppy", "medicinal_poppy", "minecraft:sugar", "minecraft:glass_bottle"], "s:poppy_tea")
hand("cigarette", ["minecraft:paper", "tobacco"], "s:cigarette", 2)

# ---- H2: first Create lines, fed by the first bred strains
line("sterile_gauze", "s:bandage", ["long_staple_cotton", "water:250", "press"], "s:sterile_gauze", 2)
mix("wound_gel", ["healing_yarrow", "aloe", "aloe", "minecraft:glass_bottle"], "s:wound_gel", 2, water=250)
mix("antibiotics", ["wolfsbane", "wolfsbane", "minecraft:brown_mushroom", "minecraft:glass_bottle"], "s:antibiotics", 2, water=250)
mix("calming_drops", ["valerian", "valerian", "minecraft:sugar", "minecraft:glass_bottle"], "s:calming_drops", 2, water=250)
mix("saline", ["minecraft:sugar", "s:antiseptic", "minecraft:glass_bottle"], "s:saline", 1, water=500)
hand("syringe", ["minecraft:glass_pane", "minecraft:iron_nugget", "minecraft:iron_nugget"], "s:syringe", 2)
line("morphine", "s:syringe", ["medicinal_poppy", "medicinal_poppy", "water:250", "press"], "s:morphine")

# ---- H3: medical alcohol from the still, steel and plaster
mix("vodka", ["minecraft:potato"] * 3 + ["minecraft:wheat", "minecraft:glass_bottle"], "s:vodka", 1, water=250)
mix("medical_alcohol", ["s:vodka", "s:vodka", "minecraft:charcoal"], "s:medical_alcohol")
hand("medkit", ["s:sterile_gauze", "s:sterile_gauze", "s:antiseptic", "s:painkillers", "minecraft:leather", "#c:plates/steel"], "s:medkit")
line("medkit_line", "#c:plates/steel", ["s:sterile_gauze", "s:sterile_gauze", "s:wound_gel", "s:painkillers", "press"], "s:medkit", 2,
     mods=("immersiveengineering",))
hand("surgical_kit", ["s:medkit", "s:medical_alcohol", "s:sterile_gauze", "minecraft:shears", "#c:ingots/steel"], "s:surgical_kit", 1,
     "immersiveengineering")
mix("plaster_cast", ["s:sterile_gauze", "s:sterile_gauze", "minecraft:calcite", "minecraft:bone_meal"], "s:plaster_cast", 2, water=250, heat=None)
line("packaged_cigarette", "minecraft:paper", ["cured_tobacco", "cured_tobacco", "press"], "s:packaged_cigarette", 6)

# ---- Blight samples (blight/Blight.java): from the strong Blighted of hot zones, or grown here, slow and power hungry
def react(name, item, count, water, oxygen, ticks, power, result):
    """Mekanism pressurized reaction chamber. power: joules a tick on top of the machine's own."""
    write(name, {"type": "mekanism:reaction", "item_input": {"count": count, **ing(item)},
                 "fluid_input": {"amount": water, "tag": "minecraft:water"},
                 "chemical_input": {"amount": oxygen, "chemical": "mekanism:oxygen"},
                 "duration": ticks, "energy_required": power, "item_output": {"count": 1, "id": full(result)}}, "mekanism")


react("blight_culture", "minecraft:rotten_flesh", 8, 1000, 100, 600, 100, "blight_culture")
react("blight_sample", "blight_culture", 1, 500, 500, 3600, 200, "blight_sample")
hand("blight_fertilizer", ["farmersdelight:organic_compost"] * 2 + ["blight_sample"] * 2, "blight_fertilizer", 1, "farmersdelight")

# ---- H4: Mekanism compounds and plastic packaging. The late ones take a blight sample. When the campus comes, these take its herbs too.
hand("auto_injector", ["s:syringe", "#c:plates/steel", "mekanism:hdpe_sheet", "mekanism:alloy_infused"], "s:auto_injector", 1,
     "immersiveengineering", "mekanism")
infuse("antiviral_compound", "wolfsbane", "mekanism:bio", 40, "s:antiviral_compound")
infuse("bone_compound", "minecraft:bone_block", "mekanism:bio", 40, "s:bone_compound")
line("hemostatic_dressing", "s:sterile_gauze", ["surgical_cotton", "s:medical_alcohol", "mekanism:hdpe_sheet", "press"], "s:hemostatic_dressing", 2,
     mods=("mekanism",))
line("antiviral_injector", "s:auto_injector", ["s:antiviral_compound", "s:medical_alcohol", "blight_sample", "press"], "s:antiviral_injector")
line("bone_knit_serum", "s:auto_injector", ["s:bone_compound", "regenerative_aloe", "s:medical_alcohol", "blight_sample", "press"], "s:bone_knit_serum")

# ---- H5: expensive on purpose
line("combat_stim", "s:auto_injector", ["opiate_poppy", "regenerative_aloe", "s:medical_alcohol", "blight_sample", "minecraft:netherite_scrap", "press"], "s:combat_stim",
     mods=("mekanism",))
line("panacea_injector", "s:combat_stim", ["s:antiviral_injector", "s:bone_knit_serum", "s:hemostatic_dressing", "mekanism:alloy_atomic", "press"],
     "panacea_injector", mods=("mekanism",))

# ---- crates for the field hospital: more goes in than comes out (field.MedCrate)
hand("alloy_crate_shell", ["crate_shell", "mekanism:hdpe_sheet", "mekanism:hdpe_sheet", "mekanism:alloy_reinforced", "mekanism:alloy_reinforced"],
     "alloy_crate_shell", 1, "mekanism")
line("bandage_crate", "minecraft:barrel", ["s:sterile_gauze"], "bandage_crate", loops=20)
line("antibiotic_crate", "crate_shell", ["s:antibiotics"], "antibiotic_crate", loops=20)
line("trauma_crate", "crate_shell", ["s:medkit", "s:surgical_kit", "s:morphine", "s:morphine"], "trauma_crate", loops=5)
line("stim_crate", "alloy_crate_shell", ["s:combat_stim"], "stim_crate", loops=10)
line("full_cure_crate", "alloy_crate_shell", ["panacea_injector"], "full_cure_crate", loops=5)
# hand-packed starter crate: 8 meds in, 6 mixed doses out
write("medicine_crate", {"type": "minecraft:crafting_shapeless", "category": "misc",
      "ingredients": [ing(i) for i in ["crate_shell"] + ["s:bandage"] * 3 + ["s:herbal_salve"] * 2 + ["s:herbal_antibiotics"] * 3],
      "result": {**out("medicine_crate"), "components": {"minecraft:custom_data": {"doses": 6}}}})

print("medicine recipes written")
