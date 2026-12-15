// /end: how players reach the End in this pack (void worlds have no strongholds).
// Unlocked by the "Twelve Eyes" quest (it tags the player with end_access).
// Each trip costs PEARL_COST ender pearls, works only from the Overworld, and takes
// WARMUP_SECONDS with an on-screen countdown. You land on the vanilla obsidian spawn platform.
// Next to the platform is a small shrine with a 2x1 End portal that takes you back home.


var PEARL_COST = 4
var PEARL = 'minecraft:ender_pearl'
var WARMUP_SECONDS = 4

// Everything in the End is done with vanilla commands (they proved reliable from KubeJS).
var ARRIVAL_BUILD = [
  // Vanilla platform: 5x5 obsidian at y 48 around (100, 0), air above.
  'fill 98 48 -2 102 48 2 minecraft:obsidian',
  'fill 98 49 -2 102 51 2 minecraft:air',
  // Return shrine on the east edge (x 103-105, z -1..2), open toward the platform.
  'fill 103 47 -1 105 47 2 minecraft:obsidian',
  'fill 103 48 -1 105 48 2 minecraft:end_stone_bricks',
  'fill 103 49 -1 105 51 2 minecraft:air',
  'fill 103 52 -1 105 52 2 minecraft:purpur_slab',
  'fill 103 49 -1 103 51 -1 minecraft:purpur_pillar',
  'fill 105 49 -1 105 51 -1 minecraft:purpur_pillar',
  'fill 103 49 2 103 51 2 minecraft:purpur_pillar',
  'fill 105 49 2 105 51 2 minecraft:purpur_pillar',
  'setblock 103 52 -1 minecraft:purpur_block',
  'setblock 105 52 -1 minecraft:purpur_block',
  'setblock 103 52 2 minecraft:purpur_block',
  'setblock 105 52 2 minecraft:purpur_block',
  'fill 105 49 0 105 51 1 minecraft:end_stone_brick_wall',
  'fill 104 49 -1 104 51 -1 minecraft:end_stone_brick_wall',
  'fill 104 49 2 104 51 2 minecraft:end_stone_brick_wall',
  'fill 104 51 0 104 51 1 minecraft:end_rod[facing=down]',
  // The portal: End portal blocks in the End send you to the Overworld.
  'fill 104 48 0 104 48 1 minecraft:end_portal'
]

function inEnd(server, cmd) {
  server.runCommandSilent('execute in minecraft:the_end run ' + cmd)
}

function pearlCount(player) {
  return player.inventory.countItem(Item.of(PEARL).item)
}

function canGo(player) {
  if (!player.tags.contains('end_access')) return 'The End is locked. Finish the "Twelve Eyes" quest first.'
  if (String(player.level.dimension) != 'minecraft:overworld') return 'This only works from the Overworld.'
  if (!player.isCreative() && pearlCount(player) < PEARL_COST) return 'The trip costs ' + (PEARL_COST) + ' ender pearls.'
  return null
}

function title(server, name, json) {
  server.runCommandSilent('title ' + (name) + ' ' + (json))
}

// Use KubeJS bean properties (player.tags, server.playerList), not Java getters like getUUID():
// KubeJS hides some getters, which fails at runtime with "Cannot find function".
// Written in plain ES5 style (var, no destructuring or template strings): KubeJS's Rhino engine
// is picky, and one unsupported bit of syntax stops the whole file from loading.

// Built by a function so each tick keeps its own step number (var is function scoped).
function countdownTick(server, name, step) {
  var left = WARMUP_SECONDS - step
  return function () {
    if (!server.playerList.getPlayerByName(name)) return
    title(server, name, 'subtitle {"text":"Stepping into the void in ' + left + '...","color":"light_purple"}')
    title(server, name, 'title {"text":"The End is calling","color":"dark_purple","bold":true}')
    server.runCommandSilent('execute at ' + name + ' run particle minecraft:reverse_portal ~ ~1 ~ 0.4 0.9 0.4 0.03 80')
    server.runCommandSilent('execute at ' + name + ' run playsound minecraft:block.portal.ambient master ' + name + ' ~ ~ ~ 0.6 ' + (1 + step * 0.25))
  }
}

ServerEvents.commandRegistry(event => {
  var Commands = event.commands
  event.register(Commands.literal('end').executes(ctx => {
    try {
      return startTrip(ctx)
    } catch (e) {
      console.error('/end failed: ' + e)
      ctx.source.sendFailure(Text.red('/end broke: ' + e))
      return 0
    }
  }))
})

function startTrip(ctx) {
    var player = ctx.source.playerOrException
    var server = ctx.source.server
    var name = player.username
    var problem = canGo(player)
    if (problem) {
      player.tell(Text.red(problem))
      return 0
    }
    if (player.persistentData.getBoolean('end_tp_pending')) {
      player.tell(Text.red('Hold on, you are already on your way.'))
      return 0
    }
    player.persistentData.putBoolean('end_tp_pending', true)

    title(server, name, 'times 0 30 10')
    title(server, name, 'title {"text":"The End is calling","color":"dark_purple","bold":true}')
    for (var i = 0; i < WARMUP_SECONDS; i++) {
      server.scheduleInTicks(i * 20 + 1, countdownTick(server, name, i))
    }
    server.scheduleInTicks(WARMUP_SECONDS * 20, () => {
      try { arrive(server, name) } catch (e) { console.error('/end arrival failed: ' + e); server.runCommandSilent('tellraw ' + name + ' {"text":"/end arrival broke: ' + String(e).replace(/"/g, "'") + '","color":"red"}') }
    })
    return 1
}

function arrive(server, name) {
  var p = server.playerList.getPlayerByName(name)
  if (!p) return
  p.persistentData.putBoolean('end_tp_pending', false)
  var stillProblem = canGo(p)
  if (stillProblem) {
    title(server, name, 'clear')
    p.tell(Text.red(stillProblem))
    return
  }
  // Load the landing chunks first, then build and teleport a few ticks later.
  inEnd(server, 'forceload add 96 -4 108 4')
  server.scheduleInTicks(5, function () {
    try {
      for (var i = 0; i < ARRIVAL_BUILD.length; i++) inEnd(server, ARRIVAL_BUILD[i])
      var q = server.playerList.getPlayerByName(name)
      if (!q) return
      if (!q.isCreative()) server.runCommandSilent('clear ' + name + ' minecraft:ender_pearl ' + PEARL_COST)
      server.runCommandSilent('execute in minecraft:the_end run tp ' + name + ' 100.5 49 0.5 -90 0')
      title(server, name, 'title {"text":"Welcome to the End","color":"dark_purple","bold":true}')
      title(server, name, 'subtitle {"text":"The shrine on the edge takes you home","color":"light_purple"}')
      server.runCommandSilent('execute at ' + name + ' run playsound minecraft:block.end_portal.spawn master ' + name + ' ~ ~ ~ 0.5 1.2')
    } catch (e) {
      console.error('/end arrival failed: ' + e)
      server.runCommandSilent('tellraw ' + name + ' {"text":"/end arrival broke: ' + String(e).replace(/"/g, "'") + '","color":"red"}')
    }
    server.scheduleInTicks(200, function () { inEnd(server, 'forceload remove 96 -4 108 4') })
  })
}

// If someone logs out mid-countdown, don't leave them stuck as "pending".
PlayerEvents.loggedIn(event => {
  event.player.persistentData.putBoolean('end_tp_pending', false)
})
