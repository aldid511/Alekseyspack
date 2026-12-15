// /end: how players reach the End in this pack (void worlds have no strongholds).
// Unlocked by the "Twelve Eyes" quest (it tags the player with end_access).
// Each trip costs PEARL_COST ender pearls, works only from the Overworld, and takes
// WARMUP_SECONDS with an on-screen countdown. You land on the vanilla obsidian spawn platform.
// Next to the platform is a small shrine with a 2x1 End portal that takes you back home.

const Level = Java.loadClass('net.minecraft.world.level.Level')
const BlockPos = Java.loadClass('net.minecraft.core.BlockPos')
const Blocks = Java.loadClass('net.minecraft.world.level.block.Blocks')

const PEARL_COST = 4
const PEARL = 'minecraft:ender_pearl'
const WARMUP_SECONDS = 4

function set(level, x, y, z, block) {
  level.setBlockAndUpdate(new BlockPos(x, y, z), block.defaultBlockState())
}

function buildArrival(end) {
  // Vanilla platform: 5x5 obsidian at y 48 around (100, 0), air above.
  for (let x = 98; x <= 102; x++) {
    for (let z = -2; z <= 2; z++) {
      set(end, x, 48, z, Blocks.OBSIDIAN)
      for (let y = 49; y <= 51; y++) set(end, x, y, z, Blocks.AIR)
    }
  }
  // Return shrine on the east edge: x 103-105, z -1..2. Walk in from the platform side.
  for (let x = 103; x <= 105; x++) {
    for (let z = -1; z <= 2; z++) {
      set(end, x, 47, z, Blocks.OBSIDIAN)
      set(end, x, 48, z, Blocks.END_STONE_BRICKS)
      for (let y = 49; y <= 51; y++) set(end, x, y, z, Blocks.AIR)
      set(end, x, 52, z, Blocks.PURPUR_SLAB)
    }
  }
  for (const [x, z] of [[103, -1], [105, -1], [103, 2], [105, 2]]) {
    for (let y = 49; y <= 51; y++) set(end, x, y, z, Blocks.PURPUR_PILLAR)
    set(end, x, 52, z, Blocks.PURPUR_BLOCK)
  }
  // Back wall and side walls, open toward the platform (x = 103 side).
  for (let y = 49; y <= 51; y++) {
    for (let z = 0; z <= 1; z++) set(end, 105, y, z, Blocks.END_STONE_BRICK_WALL)
    set(end, 104, y, -1, Blocks.END_STONE_BRICK_WALL)
    set(end, 104, y, 2, Blocks.END_STONE_BRICK_WALL)
  }
  set(end, 104, 51, 0, Blocks.END_ROD)
  set(end, 104, 51, 1, Blocks.END_ROD)
  // The portal itself: two End portal blocks in the floor. In the End they send you to the Overworld.
  set(end, 104, 48, 0, Blocks.END_PORTAL)
  set(end, 104, 48, 1, Blocks.END_PORTAL)
}

function pearlCount(player) {
  return player.inventory.countItem(Item.of(PEARL).item)
}

function takePearls(player) {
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

function canGo(player) {
  if (!player.getTags().contains('end_access')) return 'The End is locked. Finish the "Twelve Eyes" quest first.'
  if (!player.level().dimension().equals(Level.OVERWORLD)) return 'This only works from the Overworld.'
  if (!player.isCreative() && pearlCount(player) < PEARL_COST) return `The trip costs ${PEARL_COST} ender pearls.`
  return null
}

function title(server, name, json) {
  server.runCommandSilent(`title ${name} ${json}`)
}

ServerEvents.commandRegistry(event => {
  const Commands = event.commands
  event.register(Commands.literal('end').executes(ctx => {
    const player = ctx.source.playerOrException
    const server = ctx.source.server
    const name = player.username
    const uuid = player.getUUID()
    const problem = canGo(player)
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
    for (let i = 0; i < WARMUP_SECONDS; i++) {
      const left = WARMUP_SECONDS - i
      server.scheduleInTicks(i * 20 + 1, () => {
        const p = server.getPlayerList().getPlayer(uuid)
        if (!p) return
        title(server, name, `subtitle {"text":"Stepping into the void in ${left}...","color":"light_purple"}`)
        title(server, name, 'title {"text":"The End is calling","color":"dark_purple","bold":true}')
        server.runCommandSilent(`execute at ${name} run particle minecraft:reverse_portal ~ ~1 ~ 0.4 0.9 0.4 0.03 80`)
        server.runCommandSilent(`execute at ${name} run playsound minecraft:block.portal.ambient master ${name} ~ ~ ~ 0.6 ${1 + i * 0.25}`)
      })
    }
    server.scheduleInTicks(WARMUP_SECONDS * 20, () => {
      const p = server.getPlayerList().getPlayer(uuid)
      if (!p) return
      p.persistentData.putBoolean('end_tp_pending', false)
      const stillProblem = canGo(p)
      if (stillProblem) {
        title(server, name, 'clear')
        p.tell(Text.red(stillProblem))
        return
      }
      const end = server.getLevel(Level.END)
      buildArrival(end)
      if (!p.isCreative()) takePearls(p)
      p.teleportTo(end, 100.5, 49, 0.5, p.getYRot(), p.getXRot())
      title(server, name, 'title {"text":"Welcome to the End","color":"dark_purple","bold":true}')
      title(server, name, 'subtitle {"text":"The shrine on the edge takes you home","color":"light_purple"}')
      server.runCommandSilent(`execute at ${name} run playsound minecraft:block.end_portal.spawn master ${name} ~ ~ ~ 0.5 1.2`)
    })
    return 1
  }))
})

// If someone logs out mid-countdown, don't leave them stuck as "pending".
PlayerEvents.loggedIn(event => {
  event.player.persistentData.putBoolean('end_tp_pending', false)
})
