# Starts (or restarts) the assault: creative, T5 loadout, dropped above the Gravewarden's city.
gamemode creative @s
function test_world:go with storage test_world:gw
effect give @s minecraft:slow_falling 40 0 true
clear @s
hordekit 5
tellraw @s ["",{"text":"Gravewarden city assault. ","color":"gold","bold":true},{"text":"You are in creative with the full T5 kit, above the den. Fly down and fight, or ","color":"gray"},{"text":"/gamemode survival","color":"yellow"},{"text":" for the real thing (zombies ignore creative players). ","color":"gray"},{"text":"/function test_world:assault","color":"yellow"},{"text":" restarts at the start point with a fresh kit.","color":"gray"}]
