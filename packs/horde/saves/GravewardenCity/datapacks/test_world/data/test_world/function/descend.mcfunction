# Marker walks down until it stands on something solid.
execute at @s if entity @s[y=-50,dy=400] if block ~ ~-1 ~ minecraft:air run tp @s ~ ~-1 ~
execute at @s if entity @s[y=-50,dy=400] if block ~ ~-1 ~ minecraft:air run function test_world:descend
