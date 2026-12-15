// Strict progression: the first machine of each tier needs parts from the tier before it.
// Ladder: Create -> Immersive Engineering -> Mekanism / Powah -> AE2 -> Draconic -> RFTools Dimensions.
// Each gate removes the mod's own crafting-table recipe and adds ours with the same output.
// Plain ES5 style on purpose (see docs/QUESTS.md / repo notes on KubeJS's Rhino engine).

ServerEvents.recipes(function (event) {
  function gate(output, count, pattern, key) {
    var id = String(output).split(':')[1]
    // Remove by output only: Mekanism machines use their own shaped type (mekanism:mek_data).
    event.remove({ output: output })
    event.shaped(Item.of(output, count), pattern, key).id('alekseyspack:gate/' + id)
  }

  // ---- Immersive Engineering needs Create ----
  // Engineer's Hammer: andesite alloy handle instead of sticks.
  gate('immersiveengineering:hammer', 1, [' IS', ' AI', 'A  '], {
    I: '#c:ingots/iron', S: '#c:strings', A: 'create:andesite_alloy'
  })
  // Light Engineering Block: brass sheets and an andesite casing.
  gate('immersiveengineering:light_engineering', 2, ['PBP', 'CAC', 'PBP'], {
    P: 'immersiveengineering:plate_iron', B: 'create:brass_sheet',
    C: 'immersiveengineering:component_iron', A: 'create:andesite_casing'
  })
  // Heavy Engineering Block: a precision mechanism at the heart of it.
  gate('immersiveengineering:heavy_engineering', 2, ['SES', 'CMC', 'SES'], {
    S: 'immersiveengineering:plate_steel', E: '#c:ingots/electrum',
    C: 'immersiveengineering:component_steel', M: 'create:precision_mechanism'
  })

  // ---- Mekanism and Powah need IE steel ----
  // Metallurgic Infuser is Mekanism's first machine (and its own steel route), so it needs IE steel parts.
  gate('mekanism:metallurgic_infuser', 1, ['SFS', 'ROR', 'SCS'], {
    S: 'immersiveengineering:plate_steel', F: 'minecraft:furnace', R: '#c:dusts/redstone',
    O: 'mekanism:ingot_osmium', C: 'immersiveengineering:component_steel'
  })
  // Steel Casing: every other Mekanism machine sits on this.
  gate('mekanism:steel_casing', 1, ['PGP', 'GOG', 'PHP'], {
    P: 'immersiveengineering:plate_steel', G: '#c:glass_blocks',
    O: 'mekanism:ingot_osmium', H: 'immersiveengineering:heavy_engineering'
  })
  // Energizing Orb: Powah's crafting station needs a Mekanism circuit.
  gate('powah:energizing_orb', 1, [' G ', 'GCG', 'PPP'], {
    G: '#c:glass_blocks', C: 'mekanism:basic_control_circuit', P: 'immersiveengineering:plate_steel'
  })

  // ---- AE2 needs Mekanism ----
  gate('ae2:inscriber', 1, ['IPI', 'CMC', 'IPI'], {
    I: '#c:ingots/iron', P: 'minecraft:sticky_piston',
    C: 'mekanism:basic_control_circuit', M: 'mekanism:steel_casing'
  })

  // ---- Draconic needs AE2 ----
  gate('draconicevolution:crafting_core', 1, ['DPD', 'PNP', 'DPD'], {
    D: 'draconicevolution:draconium_ingot', P: 'ae2:engineering_processor', N: 'minecraft:nether_star'
  })

  // ---- Extended Crafting combination crafting needs Mekanism ----
  gate('extendedcrafting:crafting_core', 1, ['CAC', 'BIB', 'CSC'], {
    C: 'extendedcrafting:black_iron_ingot', A: 'extendedcrafting:elite_catalyst',
    B: 'extendedcrafting:elite_component', I: 'mekanism:steel_casing',
    S: 'mekanism:advanced_control_circuit'
  })

  // ---- Making worlds needs Draconic ----
  gate('rftoolsdim:dimension_builder', 1, ['SES', 'CMC', 'SWS'], {
    S: 'rftoolsbase:dimensionalshard', E: 'minecraft:ender_eye', C: 'ae2:engineering_processor',
    M: 'rftoolsbase:machine_frame', W: 'draconicevolution:wyvern_core'
  })
})
