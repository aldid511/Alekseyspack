# On-demand den, step 2 of 2: clears the 76x54x159 footprint around the player, then places the template with its
# south-west corner at the player's block (the template's own margin covers the 3-block rim).
# Clearing is done in layers of 7 (76*54*7 = 28728 blocks, under the 32768 fill limit).
execute as @a[tag=den_here_user,limit=1] at @s run tellraw @s [{"text":"Den here: clearing now...","color":"gray"}]
execute as @a[tag=den_here_user,limit=1] at @s run fill ~-3 ~0 ~-3 ~72 ~6 ~50 minecraft:air
execute as @a[tag=den_here_user,limit=1] at @s run fill ~-3 ~7 ~-3 ~72 ~13 ~50 minecraft:air
execute as @a[tag=den_here_user,limit=1] at @s run fill ~-3 ~14 ~-3 ~72 ~20 ~50 minecraft:air
execute as @a[tag=den_here_user,limit=1] at @s run fill ~-3 ~21 ~-3 ~72 ~27 ~50 minecraft:air
execute as @a[tag=den_here_user,limit=1] at @s run fill ~-3 ~28 ~-3 ~72 ~34 ~50 minecraft:air
execute as @a[tag=den_here_user,limit=1] at @s run fill ~-3 ~35 ~-3 ~72 ~41 ~50 minecraft:air
execute as @a[tag=den_here_user,limit=1] at @s run fill ~-3 ~42 ~-3 ~72 ~48 ~50 minecraft:air
execute as @a[tag=den_here_user,limit=1] at @s run fill ~-3 ~49 ~-3 ~72 ~55 ~50 minecraft:air
execute as @a[tag=den_here_user,limit=1] at @s run fill ~-3 ~56 ~-3 ~72 ~62 ~50 minecraft:air
execute as @a[tag=den_here_user,limit=1] at @s run fill ~-3 ~63 ~-3 ~72 ~69 ~50 minecraft:air
execute as @a[tag=den_here_user,limit=1] at @s run fill ~-3 ~70 ~-3 ~72 ~76 ~50 minecraft:air
execute as @a[tag=den_here_user,limit=1] at @s run fill ~-3 ~77 ~-3 ~72 ~83 ~50 minecraft:air
execute as @a[tag=den_here_user,limit=1] at @s run fill ~-3 ~84 ~-3 ~72 ~90 ~50 minecraft:air
execute as @a[tag=den_here_user,limit=1] at @s run fill ~-3 ~91 ~-3 ~72 ~97 ~50 minecraft:air
execute as @a[tag=den_here_user,limit=1] at @s run fill ~-3 ~98 ~-3 ~72 ~104 ~50 minecraft:air
execute as @a[tag=den_here_user,limit=1] at @s run fill ~-3 ~105 ~-3 ~72 ~111 ~50 minecraft:air
execute as @a[tag=den_here_user,limit=1] at @s run fill ~-3 ~112 ~-3 ~72 ~118 ~50 minecraft:air
execute as @a[tag=den_here_user,limit=1] at @s run fill ~-3 ~119 ~-3 ~72 ~125 ~50 minecraft:air
execute as @a[tag=den_here_user,limit=1] at @s run fill ~-3 ~126 ~-3 ~72 ~132 ~50 minecraft:air
execute as @a[tag=den_here_user,limit=1] at @s run fill ~-3 ~133 ~-3 ~72 ~139 ~50 minecraft:air
execute as @a[tag=den_here_user,limit=1] at @s run fill ~-3 ~140 ~-3 ~72 ~146 ~50 minecraft:air
execute as @a[tag=den_here_user,limit=1] at @s run fill ~-3 ~147 ~-3 ~72 ~153 ~50 minecraft:air
execute as @a[tag=den_here_user,limit=1] at @s run fill ~-3 ~154 ~-3 ~72 ~158 ~50 minecraft:air
execute as @a[tag=den_here_user,limit=1] at @s run place template test_world:den_skyscraper ~ ~ ~
tellraw @a [{"text":"Den placed. ","color":"gold"},{"text":"Its sleepers wake to gunfire and to you walking close.","color":"gray"}]
tag @a[tag=den_here_user] remove den_here_user
