# Swarm: group AI for hordes and dens

Code: `custom-mods/alekseyshordes/src/main/java/dev/aleksey/hordes/swarm/` and `mixin/MobMixin.java`.

## Why

Vanilla gives every zombie its own brain, ticked 20 times a second: target search, wandering, pathfinding, and the
extra EnhancedAI goals (mining, climbing, mounting). With 400 awake den zombies the server fell 37 s behind
(2026-12-16). Profiling showed the time going into plain zombie AI: wandering, pathfinding, and bumping into
each other.

## How it works

Twice a second the group pass (`Swarm.onLevelTick`) puts every hostile mob within 64 blocks of a survival player
into that player's group, ranks the group by distance, and hands out roles:

| Role | Who | Own AI runs | Extra AI | Targets |
|---|---|---|---|---|
| CHASER | the 32 nearest | every 4 ticks | yes | gets the group's player if it has none (within 32 blocks) |
| FOLLOWER | the rest | every 20 ticks | no | none: waits 16-24 blocks out, steps in when a chaser dies |
| IDLE | no player within 64 | every 40 ticks | yes | own |

Any mob within 5 blocks of a player thinks every tick. A ranged mob (skeletons, drowned) also thinks every tick while
within 16 blocks of its target. Movement (navigation, move/look/jump control) runs every tick for everyone, so mobs
still walk smoothly; they only decide less often.

"Extra AI" = our `BreachGoal` plus EnhancedAI goals whose class names mention mining, climbing, mounting, pillaring
or bridging. They are wrapped in `GatedGoal` the first time the swarm sees a mob.

Sleep is not the swarm's job: the den code (`sleep/Sleepers`) owns asleep / waking / dormant. The swarm skips any
mob that `Sleepers.isInactive` reports or that has NoAI, and takes it over once it is awake.

Bosses (the Gravewarden, anything in `c:bosses`) and farm mobs are never managed.

## Testing

`/hordeswarm` prints the roles and the server tick time. `/hordeswarm off|on` switches it (resets to on after a
restart). `/hordeswarm spawn <n>` drops n zombies on a ring 30 blocks around you. Run it at night or the zombies burn.

Results on the home PC (GravewardenCity, survival, player in a glass box in the sky):

| Zombies near the player | Swarm off | Swarm on |
|---|---|---|
| 86 | 27.4 ms per tick | 22.1 ms |
| ~480 | (not measured; ~1000 zombies with it off took 857 ms per tick) | 25.6 ms, no lag warnings |

Limit is 50 ms per tick.
