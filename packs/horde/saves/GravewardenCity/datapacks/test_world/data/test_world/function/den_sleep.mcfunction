# Debug: put every awake den zombie back to sleep where it stands.
execute as @e[tag=den_sleeper,tag=!den_asleep] run data merge entity @s {NoAI:1b,Silent:1b}
tag @e[tag=den_sleeper] add den_asleep
