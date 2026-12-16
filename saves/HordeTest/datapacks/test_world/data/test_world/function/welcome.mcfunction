gamemode creative @s
give @s alekseyshordes:refractory_r1
give @s zombie_spawn_egg 16
give @s spider_spawn_egg 8
give @s skeleton_spawn_egg 8
give @s cobblestone 64
tellraw @s ["",{"text":"Horde test world. ","color":"gold","bold":true},{"text":"Put your Home Block on the gold block inside the ring, then spawn mobs on the red pad. Time is frozen at noon and natural spawns are off. ","color":"gray"},{"text":"/function test_world:setup","color":"yellow"},{"text":" rebuilds the arena; ","color":"gray"},{"text":"/gamerule doDaylightCycle true","color":"yellow"},{"text":" lets days (and horde nights) run.","color":"gray"}]
