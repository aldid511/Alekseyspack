// Ammo magazines by horde tier (balancing.md section 4). TaCZ ships them; only their recipes change here.
ServerEvents.recipes(event => {
  const tiers = {
    slug: { 'minecraft:copper_block': 1, 'minecraft:gold_ingot': 4, 'minecraft:redstone': 4 }, // H1
    hp: { 'create:brass_ingot': 8, 'create:precision_mechanism': 1 }, // H2
    fmj: { 'immersiveengineering:ingot_steel': 8, 'immersiveengineering:component_steel': 2 }, // H3
    i: { 'mekanism:alloy_infused': 4, 'mekanism:advanced_control_circuit': 1, 'minecraft:blaze_rod': 4 }, // H4
    he: { 'minecraft:netherite_ingot': 1, 'mekanism:elite_control_circuit': 1, 'minecraft:tnt': 4 } // H5
  }
  let replaced = 0
  Object.keys(tiers).forEach(kind => {
    const id = `tacz:attachments/ammo_mod_${kind}`
    if (event.containsRecipe({ id: id })) replaced++
    event.remove({ id: id })
    event.custom({
      type: 'tacz:gun_smith_table_crafting',
      materials: Object.keys(tiers[kind]).map(item => ({ item: { item: item }, count: tiers[kind][item] })),
      result: { type: 'attachment', id: `tacz:ammo_mod_${kind}` }
    }).id(id)
  })
  console.info(`ammo magazines: ${replaced} of 5 default recipes replaced`)
})
