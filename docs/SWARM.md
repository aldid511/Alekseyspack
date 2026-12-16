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

**Sight and losing track.** A mob hunts a player only after it has seen them (budgeted line-of-sight checks,
nearest mobs first, 256 per pass) or been hit by them, and it remembers when and where. In sight it chases with full AI
up to 40 blocks (its follow range is capped at 40, which also caps how far a route may go). Out of sight it drops the
target, its follow range drops to 16 and its route search to a quarter of the normal size, and it only walks to the
spot where it last saw the player, if that spot is within 16 blocks. After 20 s without seeing the player it gives up
and wanders again. That holds even if the player just stays put out of sight: Aleksey wants to be able to rest and
recover in the den skyscraper, not be swarmed non-stop. Horde-night mobs (The Hordes' HordeTrackPlayerGoal) are the
exception: they always come for their player, keep hearing a player who stays within 4 blocks of where they were last
seen (that is what a siege is), and get the same pathfinding limits. When a hunting den sleeper loses track after 20 s,
`Swarm.loseTrack` calls `Sleepers.lostTrack(mob)` to return it to corner-lurking (`ROAMING`) on its current floor.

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
