// Twerk growth, saplings only: each time a player starts crouching, every sapling within
// RADIUS blocks has a CHANCE to grow a stage, like a bit of bone meal.
// Crops (including Mystical Agriculture and AgriCraft plants) are deliberately left alone.

var SaplingBlock = Java.loadClass('net.minecraft.world.level.block.SaplingBlock')

var RADIUS = 2
var CHANCE = 0.3

// Particles go through the vanilla command (level.levelEvent showed nothing in game).
function particle(server, dim, args) {
  server.runCommandSilent('execute in ' + dim + ' run particle ' + args + ' force')
}

PlayerEvents.tick(event => {
  var player = event.player
  var crouching = player.isCrouching()
  var data = player.persistentData
  if (data.getBoolean('twerk_crouching') === crouching) return
  data.putBoolean('twerk_crouching', crouching)
  if (!crouching) return

  var level = event.level
  var dim = String(level.dimension)
  var origin = player.blockPosition()
  for (var dx = -RADIUS; dx <= RADIUS; dx++) {
    for (var dy = -1; dy <= 1; dy++) {
      for (var dz = -RADIUS; dz <= RADIUS; dz++) {
        var pos = origin.offset(dx, dy, dz)
        var state = level.getBlockState(pos)
        if (!(state.block instanceof SaplingBlock)) continue
        var at = (pos.x + 0.5) + ' ' + (pos.y + 0.4) + ' ' + (pos.z + 0.5)
        if (Math.random() > CHANCE) {
          // A small puff on every nearby sapling so you can tell it's working.
          particle(event.server, dim, 'minecraft:composter ' + at + ' 0.25 0.25 0.25 0 3')
          continue
        }
        state.block.advanceTree(level, pos, state, level.random)
        particle(event.server, dim, 'minecraft:happy_villager ' + at + ' 0.35 0.35 0.35 0 10')
      }
    }
  }
})
