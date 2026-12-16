# Wakes one sleeper and, through it, its cluster (sleepers within 4 blocks), so a whole group comes around the corner together.
tag @s remove den_asleep
data merge entity @s {NoAI:0b,Silent:0b}
execute at @s as @e[tag=den_asleep,distance=..4] run function test_world:den_wake
