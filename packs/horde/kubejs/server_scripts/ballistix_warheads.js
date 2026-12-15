// Ballistix warheads that don't fit the pack (see the plan doc, "Ranged explosives").
// Chemical/biological weapons, hypersonic (throws blocks as falling entities) and nuclear
// (the only warhead that leaves radiation) are removed in every form: block, grenade, minecart.
// Missiles take their warhead from a launcher slot, so removing the explosive item is enough.
// Keep this list in sync with client_scripts/ballistix_hide.js.
const DISABLED_WARHEADS = ['chemical', 'debilitation', 'contagious', 'infestive', 'hypersonic', 'nuclear']

ServerEvents.recipes(event => {
  const ids = ['ballistix:dustpoison']
  DISABLED_WARHEADS.forEach(w => {
    ids.push(`ballistix:${w}`, `ballistix:grenade${w}`, `ballistix:minecart${w}`)
  })
  ids.filter(id => Item.exists(id)).forEach(id => {
    event.remove({ output: id })
    event.remove({ input: id })
  })
})
