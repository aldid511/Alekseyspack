#!/usr/bin/env python3
"""Every medicine recipe in the pack, in tier order. Writes custom-mods/alekseyshordes/.../data/alekseyshordes/recipe/*.json
and kubejs/server_scripts/meds.js (which removes Triage's own recipes, all cheap vanilla ones).
Tiers follow balancing.md: H0-H1 by hand from crops, H2-H3 Create lines, H4-H5 Mekanism parts on a Create line.
Re-run after editing; a recipe dropped from this file must have its .json deleted by hand."""
import json, os

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..")
OUT = os.path.join(ROOT, "custom-mods", "alekseyshordes", "src", "main", "resources", "data", "alekseyshordes", "recipe")
UNFINISHED = "alekseyshordes:unfinished_med"


def full(i):
    """Short names: "x" is ours, "#c:..." is a tag, "mod:x" stays as it is."""
    return i if ":" in i else "alekseyshordes:" + i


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
        base = {"item": UNFINISHED}
        if s == "press": typ, i = "create:pressing", [base]
        elif s.startswith("water:"): typ, i = "create:filling", [base, {"type": "neoforge:single", "amount": int(s[6:]), "fluid": "minecraft:water"}]
        else: typ, i = "create:deploying", [base, ing(s)]
        seq.append({"type": typ, "ingredients": i, "results": [{"id": UNFINISHED}]})
    write(name, {"type": "create:sequenced_assembly", "ingredient": ing(start), "loops": loops, "results": [out(result, count)],
                 "sequence": seq, "transitional_item": {"id": UNFINISHED}}, "create", *mods)


def infuse(name, item, tag, amount, result):
    """Mekanism metallurgic infuser."""
    write(name, {"type": "mekanism:metallurgic_infusing", "chemical_input": {"amount": amount, "tag": tag},
                 "item_input": {"count": 1, **ing(item)}, "output": out(result), "per_tick_usage": False}, "mekanism")


# ---- H0-H1: by hand, straight from the garden. Cheap on purpose: medicine is never a wall early.
hand("bandage_from_cotton", ["cotton"] * 2, "triage:bandage")
hand("bandage_from_wool", ["#minecraft:wool", "minecraft:string"], "triage:bandage", 2)
hand("tourniquet", ["cotton", "minecraft:string", "minecraft:stick"], "triage:tourniquet", 2)
hand("splint", ["minecraft:stick", "minecraft:stick", "minecraft:string"], "triage:splint")
hand("antiseptic_from_garlic", ["garlic", "garlic", "minecraft:glass_bottle"], "triage:antiseptic")
hand("painkillers_from_herbs", ["yarrow", "medicinal_poppy", "minecraft:paper"], "triage:painkillers", 2)
hand("herbal_salve", ["yarrow", "aloe", "minecraft:bowl"], "herbal_salve", 2)
hand("herbal_antibiotics", ["garlic", "garlic", "minecraft:honey_bottle"], "herbal_antibiotics")
hand("herbal_antibiotics_brew", ["garlic", "garlic", "garlic", "yarrow", "minecraft:glass_bottle"], "herbal_antibiotics")  # without a bee nest
hand("poppy_tea", ["medicinal_poppy", "medicinal_poppy", "minecraft:sugar", "minecraft:glass_bottle"], "poppy_tea")
hand("cigarette", ["minecraft:paper", "tobacco"], "cigarette", 2)

# ---- H2: first Create lines, fed by the first bred strains
line("sterile_gauze", "triage:bandage", ["long_staple_cotton", "water:250", "press"], "sterile_gauze", 2)
mix("wound_gel", ["healing_yarrow", "aloe", "aloe", "minecraft:glass_bottle"], "wound_gel", 2, water=250)
mix("antibiotics", ["black_garlic", "black_garlic", "minecraft:brown_mushroom", "minecraft:glass_bottle"], "triage:antibiotics", 2, water=250)
mix("saline", ["minecraft:sugar", "triage:antiseptic", "minecraft:glass_bottle"], "triage:saline", 1, water=500)
hand("syringe", ["minecraft:glass_pane", "minecraft:iron_nugget", "minecraft:iron_nugget"], "syringe", 2)
line("morphine", "syringe", ["medicinal_poppy", "medicinal_poppy", "water:250", "press"], "triage:morphine")

# ---- H3: medical alcohol from the still, steel and plaster
mix("vodka", ["minecraft:potato"] * 3 + ["minecraft:wheat", "minecraft:glass_bottle"], "vodka", 1, water=250)
mix("medical_alcohol", ["vodka", "vodka", "minecraft:charcoal"], "medical_alcohol")
hand("medkit", ["sterile_gauze", "sterile_gauze", "triage:antiseptic", "triage:painkillers", "minecraft:leather", "#c:plates/steel"], "triage:medkit")
line("medkit_line", "#c:plates/steel", ["sterile_gauze", "sterile_gauze", "wound_gel", "triage:painkillers", "press"], "triage:medkit", 2,
     mods=("immersiveengineering",))
hand("surgical_kit", ["triage:medkit", "medical_alcohol", "sterile_gauze", "minecraft:shears", "#c:ingots/steel"], "triage:surgical_kit", 1,
     "immersiveengineering")
mix("plaster_cast", ["sterile_gauze", "sterile_gauze", "minecraft:calcite", "minecraft:bone_meal"], "plaster_cast", 2, water=250, heat=None)
line("packaged_cigarette", "minecraft:paper", ["cured_tobacco", "cured_tobacco", "press"], "packaged_cigarette", 6)

# ---- H4: Mekanism compounds and plastic packaging
hand("auto_injector", ["syringe", "#c:plates/steel", "mekanism:hdpe_sheet", "mekanism:alloy_infused"], "auto_injector", 1,
     "immersiveengineering", "mekanism")
infuse("antiviral_compound", "antiseptic_garlic", "mekanism:bio", 40, "antiviral_compound")
infuse("bone_compound", "minecraft:bone_block", "mekanism:bio", 40, "bone_compound")
line("hemostatic_dressing", "sterile_gauze", ["surgical_cotton", "medical_alcohol", "mekanism:hdpe_sheet", "press"], "hemostatic_dressing", 2,
     mods=("mekanism",))
line("antiviral_injector", "auto_injector", ["antiviral_compound", "medical_alcohol", "press"], "antiviral_injector")
line("bone_knit_serum", "auto_injector", ["bone_compound", "regenerative_aloe", "medical_alcohol", "press"], "bone_knit_serum")

# ---- H5: expensive on purpose
line("combat_stim", "auto_injector", ["opiate_poppy", "regenerative_aloe", "medical_alcohol", "minecraft:netherite_scrap", "press"], "combat_stim",
     mods=("mekanism",))
line("panacea_injector", "combat_stim", ["antiviral_injector", "bone_knit_serum", "hemostatic_dressing", "mekanism:alloy_atomic", "press"],
     "panacea_injector", mods=("mekanism",))

# ---- crates for the field hospital: more goes in than comes out (field.MedCrate)
hand("alloy_crate_shell", ["crate_shell", "mekanism:hdpe_sheet", "mekanism:hdpe_sheet", "mekanism:alloy_reinforced", "mekanism:alloy_reinforced"],
     "alloy_crate_shell", 1, "mekanism")
line("bandage_crate", "minecraft:barrel", ["sterile_gauze"], "bandage_crate", loops=20)
line("antibiotic_crate", "crate_shell", ["triage:antibiotics"], "antibiotic_crate", loops=20)
line("trauma_crate", "crate_shell", ["triage:medkit", "triage:surgical_kit", "triage:morphine", "triage:morphine"], "trauma_crate", loops=5)
line("stim_crate", "alloy_crate_shell", ["combat_stim"], "stim_crate", loops=10)
line("full_cure_crate", "alloy_crate_shell", ["panacea_injector"], "full_cure_crate", loops=5)
# hand-packed starter crate: 8 meds in, 6 mixed doses out
write("medicine_crate", {"type": "minecraft:crafting_shapeless", "category": "misc",
      "ingredients": [ing(i) for i in ["crate_shell"] + ["triage:bandage"] * 3 + ["herbal_salve"] * 2 + ["herbal_antibiotics"] * 3],
      "result": {**out("medicine_crate"), "components": {"minecraft:custom_data": {"doses": 6}}}})

# ---- Triage's own recipes: replaced above, or for ailments this pack switches off
TRIAGE = ["anaesthetic", "antibiotics", "anticoagulant", "antipsychotic", "antiseptic", "bandage", "bandage_scissors", "blood_bag", "bone_saw",
          "bracelet", "burn_salve", "cooling_cloth", "decompression_needle", "epinephrine", "flask", "forceps", "heat_pack", "hook", "jointed_leg",
          "mechanical_hand", "medical_table", "medkit", "morphine", "naloxone", "painkillers", "rehydration_salts", "saline", "salts_flask", "splint",
          "stethoscope", "surgical_kit", "thermometer", "tourniquet", "triage_tag", "wooden_leg", "worming", "xray_machine"]
with open(os.path.join(ROOT, "kubejs", "server_scripts", "meds.js"), "w") as f:
    f.write("// Written by scripts/gen-med-recipes.py. Triage's own recipes go: medicine is made the pack's way\n"
            "// (recipes in Aleksey's Hordes), and tools for ailments that are switched off can't be made at all.\n"
            "ServerEvents.recipes(event => {\n  const ids = " + json.dumps(TRIAGE) + "\n"
            "  ids.forEach(id => event.remove({ id: `triage:${id}` }))\n})\n")
print("medicine recipes written")
