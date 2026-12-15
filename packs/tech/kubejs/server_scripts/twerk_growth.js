// Twerk growth, saplings only: each time a player starts crouching, every sapling within
// RADIUS blocks has a CHANCE to grow a stage, like a bit of bone meal.
// Crops (including Mystical Agriculture and AgriCraft plants) are deliberately left alone.

var SaplingBlock = Java.loadClass('net.minecraft.world.level.block.SaplingBlock')

var RADIUS = 2
var CHANCE = 0.3

PlayerEvents.tick(event => {
  var player = event.player
  var crouching = player.isCrouching()
  var data = player.persistentData
  if (data.getBoolean('twerk_crouching') === crouching) return
  data.putBoolean('twerk_crouching', crouching)
  if (!crouching) return

  var level = event.level
  var origin = player.blockPosition()
  for (var dx = -RADIUS; dx <= RADIUS; dx++) {
    for (var dy = -1; dy <= 1; dy++) {
      for (var dz = -RADIUS; dz <= RADIUS; dz++) {
        var pos = origin.offset(dx, dy, dz)
        var state = level.getBlockState(pos)
        if (!(state.block instanceof SaplingBlock)) continue
        if (Math.random() > CHANCE) continue
        state.block.advanceTree(level, pos, state, level.random)
        level.levelEvent(1505, pos, 5) // bone meal particles
      }
    }
  }
})
