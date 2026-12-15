// Twerk growth, saplings only: each time a player starts crouching, every sapling within
// RADIUS blocks has a CHANCE to grow a stage, like a bit of bone meal.
// Crops (including Mystical Agriculture and AgriCraft plants) are deliberately left alone.

const SaplingBlock = Java.loadClass('net.minecraft.world.level.block.SaplingBlock')

const RADIUS = 2
const CHANCE = 0.3

PlayerEvents.tick(event => {
  const player = event.player
  const crouching = player.isCrouching()
  const data = player.persistentData
  if (data.getBoolean('twerk_crouching') === crouching) return
  data.putBoolean('twerk_crouching', crouching)
  if (!crouching) return

  const level = event.level
  const origin = player.blockPosition()
  for (let dx = -RADIUS; dx <= RADIUS; dx++) {
    for (let dy = -1; dy <= 1; dy++) {
      for (let dz = -RADIUS; dz <= RADIUS; dz++) {
        const pos = origin.offset(dx, dy, dz)
        const state = level.getBlockState(pos)
        if (!(state.block instanceof SaplingBlock)) continue
        if (Math.random() > CHANCE) continue
        state.block.advanceTree(level, pos, state, level.random)
        level.levelEvent(1505, pos, 5) // bone meal particles
      }
    }
  }
})
