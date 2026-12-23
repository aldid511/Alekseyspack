// Written by scripts/gen-med-recipes.py. Triage's own recipes go: medicine is made the pack's way
// (recipes in Aleksey's Hordes), and tools for ailments that are switched off can't be made at all.
ServerEvents.recipes(event => {
  const ids = ["anaesthetic", "antibiotics", "anticoagulant", "antipsychotic", "antiseptic", "bandage", "bandage_scissors", "blood_bag", "bone_saw", "bracelet", "burn_salve", "cooling_cloth", "decompression_needle", "epinephrine", "flask", "forceps", "heat_pack", "hook", "jointed_leg", "mechanical_hand", "medical_table", "medkit", "morphine", "naloxone", "painkillers", "rehydration_salts", "saline", "salts_flask", "splint", "stethoscope", "surgical_kit", "thermometer", "tourniquet", "triage_tag", "wooden_leg", "worming", "xray_machine"]
  ids.forEach(id => event.remove({ id: `triage:${id}` }))
})
