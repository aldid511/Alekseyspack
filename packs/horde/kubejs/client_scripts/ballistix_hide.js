// Hide the disabled Ballistix warheads (server_scripts/ballistix_warheads.js) from EMI.
RecipeViewerEvents.removeEntriesCompletely('item', event => {
  ;['chemical', 'debilitation', 'contagious', 'infestive', 'hypersonic', 'nuclear'].forEach(w => {
    ;[`ballistix:${w}`, `ballistix:grenade${w}`, `ballistix:minecart${w}`].forEach(id => {
      if (Item.exists(id)) event.remove(id)
    })
  })
  event.remove('ballistix:dustpoison')
})
