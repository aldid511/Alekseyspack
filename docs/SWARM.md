# Swarm: group AI for hordes and dens

Code: `custom-mods/alekseyshordes/src/main/java/dev/aleksey/hordes/swarm/`, `mixin/MobMixin.java`, and the
siege parts of `breach/` (`BreachGoal`, `RouteCache`, `BreachPathfinder.findSiege`).

## Goal

Zombies move in groups and overwhelm the player with raw numbers. On horde night they break through walls together.
The server has to keep up with hundreds of them.

## Why it was needed

Vanilla gives every zombie its own brain, ticked 20 times a second: target search, wandering, pathfinding, and the
extra EnhancedAI goals (mining, climbing, mounting). With 405 awake den zombies the server fell 37 s behind
(2026-12-16). Profiling showed the time going into plain zombie AI: wandering, pathfinding, and bumping into
each other.

## How it works

Twice a second the group pass (`Swarm.onLevelTick`) puts every hostile mob within 64 blocks of a survival player
into that player's group and ranks it by distance. The group decides; the mobs carry it out.

**Open ground.** Everyone advances.

| Role | Who | Own AI runs | Extra AI | Movement |
|---|---|---|---|---|
| FRONT | the 48 nearest | every 4 ticks | yes | its own chase AI, targets the player |
| PACK | everyone behind | every 20 ticks | no | within 24 blocks: steered straight at the player, no route search (a crowd pushing in); further out: a budgeted route toward the player (12 per pass, each mob at most every 3 s) |
| IDLE | no player within 64 | every 40 ticks | yes | own |

**Siege.** Every 5 s (or when the player moves) the group plans one breach route from its nearest zombie that is still more than 5 blocks out to the
player (`BreachPathfinder.findSiege`). If the route has blocks to break, the player is walled in and every breacher in
the group switches to SIEGE: it follows that one shared route, joining at the step nearest to it, and hits the same
wall blocks as everyone else, so the damage stacks. At the end of the route it fights the player normally.
`findSiege` searches forward first and, if that runs out of nodes outside the walls, backwards from the player
(from inside a sealed base the only way out is through the wall, so that search is short).

Home Block breaches without a player use `RouteCache`: one mob pays for the route search and the others within 6
blocks of a recent route to the same block join it.

**Throttling.** A mob's own AI (goal and target selectors, sensing) runs every few ticks by role. Within 5 blocks of
a player it runs every tick, and so does a ranged mob (skeletons, drowned) within 16 blocks of its target. Movement
runs every tick for everyone, and `BreachGoal`'s hits and timers run on game time, so throttled mobs still walk and
hit at full speed.

"Extra AI" means EnhancedAI goals whose class names mention mining, climbing, mounting, pillaring or bridging. They
are wrapped in `GatedGoal` the first time the swarm sees a mob, so only FRONT and idle mobs run them. Group breaching
replaces them during a siege.

**Hunting and losing track.** Our own zombies and the den mobs (`Swarm.hunter`; not horde-night mobs) know a player only
by the last sign of them, and `swarm/Senses` decides what counts as one:

| Sign | Not noticed anyone yet | Searching | Chasing |
|---|---|---|---|
| Sight (through glass and bars) | 40 blocks, 12 if you sneak, 70 degrees to each side | 40, 20 if you sneak, 90 degrees to each side | 40, all round |
| Behind its back | 2.5 blocks, 1.5 if you sneak; footsteps count too, in clear view | the same | |
| Footsteps | | walking 5 blocks, sprinting 12, less through walls and doors (`Muffle`) | the same |
| Blood trail (`Senses.bleed`, 10 s after a hit) | | within 24 blocks, to where you were 3 s ago | the same |
| A zombie in its sight within 16 blocks that sees you | yes | | |

A player who is knocked down (Survival mod) is ignored by all of them, horde night included: not seen, heard, tracked or
targeted, their shots and searched boxes make no call, and zombies on them or near them give up until they are up again.

Within 6 blocks, a zombie that knows where you are, can't hit you and has not got closer for 2 s breaks what is in between,
upwards and under your feet too (`ChaseUnstick.reach`): a tree or a low roof is no shelter.

Our zombies, brutes aside, path and climb ladders and vines (`mob/ClimbNavigation`). Crowded climbers knock each other off now and then
(`climbKnockOffChance` in the world config, 0.10 per half second).

Sneaking and standing still are silent. A chasing zombie sees which way you went for under a second after you step out of sight. Then
it walks to that place (`Swarm.search`), breaks what is in the way, and looks around 4 to 14 blocks from there. If the
place is inside a building the group plans a breach to it, as for a siege, and one in four uses a second plan that keeps
off doors (`BreachPathfinder.findAround`): a window or a wall. Every new sign starts the clock again. After 80 to 120 seconds
without one (45 to 70 in a den tower) it goes back to where it was, or on with its herd. `Swarm.unaware(mob)` is true for
a zombie that has not noticed anyone. A player's own body system should call `Senses.bleed` while a wound is open.

Walls swallow noise (`swarm/Muffle`, world config "sound"). A gunshot carries 48 blocks in the open. On the straight line to
each listener, every wall or floor takes 12 blocks off, a closed door 6 and a window 4; open doors and holes take nothing.
Explosions carry further and lose half as much. Den sleepers use the same walls.

A shot inside a building sends every zombie in earshot there, and they search it like a last known place (`mob/Lure`). In the
open they walk to about where it was, less exact from far away. Underground (`mob/CaveSound`) it follows open caves up to
64 blocks and each zombie walks at most 24 blocks towards it.

Horde-night mobs keep the older rules: 20 s, live hearing within 4 blocks of the last known place, Home Block first.

**Vanilla AI trimmed.** The first time the swarm sees a zombie (not drowned, which need their water AI) it deletes
the vanilla goals the group replaces: looking around, turtle-egg hunting and village walking, plus
the targeting of villagers, iron golems and turtles. Horde zombies only hunt players. They keep swimming, melee,
fighting back, door breaking, BreachGoal and EnhancedAI's goals. Random wandering stays, but only runs while the
zombie is not hunting. This took 300 zombies from 15 to 11.5 ms per tick.

Sleep is not the swarm's job: the den code (`sleep/Sleepers`) owns asleep / waking / dormant and caps active den mobs
at 40. The swarm skips any mob that `Sleepers.isInactive` reports or that has NoAI, and takes it over once it is awake.

Bosses (the Gravewarden, anything in `c:bosses`) and farm mobs are never managed.

## Testing

`/hordeswarm` prints the roles, the server tick time and the last siege plan (lead mob, route length, blocks to break). `/hordeswarm off|on` switches it (resets to on after a
restart). `/hordeswarm spawn <n>` drops n zombies on a ring 30 blocks around you. Run it at night or the zombies burn.

Results on the home PC (GravewardenCity, survival). The limit is 50 ms per tick.

| Test | Swarm off | Swarm on |
|---|---|---|
| 86 zombies, player in a glass box in the sky | 27.4 ms per tick | 22.1 ms |
| ~1000 zombies | 857 ms per tick (80 s single ticks) | not run |
| 300 zombies on open ground | not run | 15.1 ms (48 front, 252 pack) |
| 309 zombies besieging a sealed 5x5 stone-brick box | not run | 17.7 ms; they broke in and killed the player in about 90 s |
| 300 zombies on open ground, vanilla goals removed | not run | 11.5 ms |
| 308 zombies besieging the box, vanilla goals removed | not run | 15.2 ms; through the wall in about 40 s |
