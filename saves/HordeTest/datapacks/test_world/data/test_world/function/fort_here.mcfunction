# /function test_world:fort_here (v2): a test fort around YOU. 25x25 walls with battlements, 4 corner towers with ladders,
# a north gate with a gatehouse, a 7x7 keep (central room) with door, lights, beds, work area and supply chests.
# Run as the player on flat ground. Then place your Home Block in the keep: /horde night start.
fill ~-12 ~ ~-12 ~12 ~12 ~12 air
fill ~-12 ~-1 ~-12 ~12 ~-1 ~12 stone_bricks
fill ~-11 ~-1 ~-11 ~11 ~-1 ~11 cobblestone
# outer wall 5 high, walkway at y+4, battlements on top
fill ~-12 ~ ~-12 ~12 ~4 ~12 stone_bricks hollow
fill ~-11 ~4 ~-11 ~11 ~4 ~11 oak_planks hollow
fill ~-12 ~5 ~-12 ~12 ~5 ~12 stone_brick_wall hollow
fill ~-11 ~5 ~-11 ~11 ~5 ~11 air
# courtyard clear: hollow fills made a solid floor layer and a plank roof; open the courtyard
fill ~-10 ~ ~-10 ~10 ~4 ~10 air
# gate (3 wide, 3 high) north, gatehouse arch
fill ~-1 ~ ~-12 ~1 ~2 ~-12 air
fill ~-1 ~3 ~-12 ~1 ~3 ~-12 stone_brick_slab
# corner towers 5x5, 9 high, ladder inside, top battlements
fill ~-14 ~ ~-14 ~-10 ~8 ~-10 stone_bricks hollow
fill ~10 ~ ~-14 ~14 ~8 ~-10 stone_bricks hollow
fill ~-14 ~ ~10 ~-10 ~8 ~14 stone_bricks hollow
fill ~10 ~ ~10 ~14 ~8 ~14 stone_bricks hollow
fill ~-14 ~9 ~-14 ~-10 ~9 ~-10 stone_brick_wall hollow
fill ~10 ~9 ~-14 ~14 ~9 ~-10 stone_brick_wall hollow
fill ~-14 ~9 ~10 ~-10 ~9 ~14 stone_brick_wall hollow
fill ~10 ~9 ~10 ~14 ~9 ~14 stone_brick_wall hollow
fill ~-13 ~9 ~-13 ~-11 ~9 ~-11 air
fill ~11 ~9 ~-13 ~13 ~9 ~-11 air
fill ~-13 ~9 ~11 ~-11 ~9 ~13 air
fill ~11 ~9 ~11 ~13 ~9 ~13 air
# tower interiors: clear floor layer (hollow made one)
fill ~-13 ~ ~-13 ~-11 ~7 ~-11 air
fill ~11 ~ ~-13 ~13 ~7 ~-11 air
fill ~-13 ~ ~11 ~-11 ~7 ~13 air
fill ~11 ~ ~11 ~13 ~7 ~13 air
fill ~-13 ~1 ~-12 ~-13 ~8 ~-12 ladder[facing=east]
fill ~13 ~1 ~-12 ~13 ~8 ~-12 ladder[facing=west]
fill ~-13 ~1 ~12 ~-13 ~8 ~12 ladder[facing=east]
fill ~13 ~1 ~12 ~13 ~8 ~12 ladder[facing=west]
# tower doors toward the courtyard and arrow slits
fill ~-10 ~ ~-11 ~-10 ~1 ~-11 air
fill ~10 ~ ~-11 ~10 ~1 ~-11 air
fill ~-10 ~ ~11 ~-10 ~1 ~11 air
fill ~10 ~ ~11 ~10 ~1 ~11 air
# keep: 9x9 outer, 7x7 inner room, door south and north
fill ~-4 ~ ~-4 ~4 ~4 ~4 stone_bricks hollow
fill ~-3 ~ ~-3 ~3 ~3 ~3 air
fill ~ ~ ~-4 ~ ~1 ~-4 air
fill ~ ~ ~4 ~ ~1 ~4 air
# lights
setblock ~-3 ~3 ~-3 sea_lantern
setblock ~3 ~3 ~-3 sea_lantern
setblock ~-3 ~3 ~3 sea_lantern
setblock ~3 ~3 ~3 sea_lantern
setblock ~-11 ~5 ~-11 lantern
setblock ~11 ~5 ~-11 lantern
setblock ~-11 ~5 ~11 lantern
setblock ~11 ~5 ~11 lantern
setblock ~-2 ~2 ~-12 lantern
setblock ~2 ~2 ~-12 lantern
# keep furnishings: beds, crafting, supply chests (west: building, east: food and tools)
setblock ~-3 ~ ~ white_bed[facing=east,part=foot]
setblock ~-2 ~ ~ white_bed[facing=east,part=head]
setblock ~3 ~ ~-3 crafting_table
setblock ~3 ~ ~-2 furnace[facing=west]
setblock ~3 ~ ~ chest[facing=west]
setblock ~3 ~ ~2 chest[facing=west]
setblock ~-3 ~ ~2 chest[facing=east]
item replace block ~3 ~ ~ container.0 with cobblestone 64
item replace block ~3 ~ ~ container.1 with oak_planks 64
item replace block ~3 ~ ~ container.2 with stone_bricks 64
item replace block ~3 ~ ~ container.3 with oak_log 64
item replace block ~3 ~ ~ container.4 with iron_block 64
item replace block ~3 ~ ~ container.5 with torch 64
item replace block ~3 ~ ~ container.6 with ladder 64
item replace block ~3 ~ ~2 container.0 with cooked_beef 64
item replace block ~3 ~ ~2 container.1 with bread 64
item replace block ~3 ~ ~2 container.2 with iron_pickaxe 1
item replace block ~3 ~ ~2 container.3 with iron_axe 1
item replace block ~3 ~ ~2 container.4 with iron_shovel 1
item replace block ~-3 ~ ~2 container.0 with arrow 64
item replace block ~-3 ~ ~2 container.1 with bow 1
item replace block ~-3 ~ ~2 container.2 with shield 1
# courtyard: well, campfire, trees would be nice later
setblock ~-8 ~ ~-8 campfire
setblock ~8 ~ ~-8 campfire
setblock ~ ~ ~-8 water_cauldron[level=3]
setworldspawn ~ ~ ~
spawnpoint @s ~ ~ ~
function test_world:fort_stock
give @s alekseyshordes:home_block
tellraw @s {"text":"Fort v2 built. Place your Home Block in the keep, then /horde night start. Kits: /hordekit 3 all","color":"green"}
