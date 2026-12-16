# Sleeper loop (every 4 ticks): wake den sleepers that a player walks up to (6 blocks) or that got hurt (within 48 blocks).
# Stand-in for the horde mod's sound AI (asleep -> waking -> alert); gunfire noise is not detected yet.
execute as @a[gamemode=!spectator] at @s as @e[tag=den_asleep,distance=..6] run function test_world:den_wake
execute as @a[gamemode=!spectator] at @s as @e[tag=den_asleep,distance=..48,nbt=!{HurtTime:0s}] run function test_world:den_wake
schedule function test_world:den_tick 4t replace
