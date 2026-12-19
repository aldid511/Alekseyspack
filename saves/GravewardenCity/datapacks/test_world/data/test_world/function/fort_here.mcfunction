# /function test_world:fort_here : builds the test fort around YOU (flat ground works best), 21x21 walls with a north gate,
# a 7x7 central room with a door, lights, and gives you a Home Block to place in the middle. Run as the player.
fill ~-10 ~ ~-10 ~10 ~6 ~10 air
fill ~-10 ~-1 ~-10 ~10 ~-1 ~10 stone_bricks
fill ~-10 ~ ~-10 ~10 ~4 ~10 stone_bricks hollow
fill ~-1 ~ ~-10 ~1 ~2 ~-10 air
fill ~-3 ~ ~-3 ~3 ~3 ~3 stone_bricks hollow
fill ~ ~ ~-3 ~ ~1 ~-3 air
setblock ~-2 ~3 ~-2 sea_lantern
setblock ~2 ~3 ~-2 sea_lantern
setblock ~-2 ~3 ~2 sea_lantern
setblock ~2 ~3 ~2 sea_lantern
setblock ~-9 ~3 ~-9 sea_lantern
setblock ~9 ~3 ~-9 sea_lantern
setblock ~-9 ~3 ~9 sea_lantern
setblock ~9 ~3 ~9 sea_lantern
setblock ~ ~ ~2 chest
setworldspawn ~ ~ ~
spawnpoint @s ~ ~ ~
give @s alekseyshordes:home_block
tellraw @s {"text":"Fort built. Place your Home Block in the middle room, then /horde night start. Kits: /hordekit 3 all","color":"green"}
