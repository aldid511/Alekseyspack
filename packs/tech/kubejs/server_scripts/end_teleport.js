// /end: how players reach the End in this pack (void worlds have no strongholds).
// Unlocked by the "Twelve Eyes" quest (it tags the player with end_access).
// Each trip costs PEARL_COST ender pearls, works only from the Overworld, and lands on the
// vanilla obsidian spawn platform. A return portal block sits in the platform's corner.

const Level = Java.loadClass('net.minecraft.world.level.Level')
const BlockPos = Java.loadClass('net.minecraft.core.BlockPos')
const Blocks = Java.loadClass('net.minecraft.world.level.block.Blocks')

const PEARL_COST = 4
const PEARL = 'minecraft:ender_pearl'

function buildPlatform(end) {
  // Same spot and size as the vanilla platform: 5x5 obsidian at y 48 around (100, 0), air above.
  for (let x = -2; x <= 2; x++) {
    for (let z = -2; z <= 2; z++) {
      end.setBlockAndUpdate(new BlockPos(100 + x, 48, z), Blocks.OBSIDIAN.defaultBlockState())
      for (let y = 49; y <= 51; y++) end.setBlockAndUpdate(new BlockPos(100 + x, y, z), Blocks.AIR.defaultBlockState())
    }
  }
  // An End portal block in the End sends you back to the Overworld.
  end.setBlockAndUpdate(new BlockPos(102, 48, 2), Blocks.END_PORTAL.defaultBlockState())
}

ServerEvents.commandRegistry(event => {
  const Commands = event.commands
  event.register(Commands.literal('end').executes(ctx => {
    const player = ctx.source.playerOrException
    if (!player.getTags().contains('end_access')) {
      player.tell(Text.red('The End is locked. Finish the "Twelve Eyes" quest first.'))
      return 0
    }
    if (!player.level().dimension().equals(Level.OVERWORLD)) {
      player.tell(Text.red('This only works from the Overworld.'))
      return 0
    }
    if (!player.isCreative() && player.inventory.countItem(Item.of(PEARL).item) < PEARL_COST) {
      player.tell(Text.red(`The trip costs ${PEARL_COST} ender pearls.`))
      return 0
    }
    const end = ctx.source.server.getLevel(Level.END)
    buildPlatform(end)
    if (!player.isCreative()) {
      let left = PEARL_COST
      const inv = player.inventory
      for (let i = 0; i < inv.getContainerSize() && left > 0; i++) {
        const stack = inv.getItem(i)
        if (!stack.isEmpty() && String(stack.id) == PEARL) {
          const take = Math.min(left, stack.count)
          stack.shrink(take)
          left -= take
        }
      }
    }
    player.teleportTo(end, 100.5, 49, 0.5, player.getYRot(), player.getXRot())
    player.tell(Text.darkPurple('Whoosh. The portal in the corner of the platform takes you home.'))
    return 1
  }))
})
