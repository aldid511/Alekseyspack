# /function test_world:fort_here (v3): concentric rings around YOU, for testing the horde's spread attack.
# Three closed square walls (no gates, 4 high) around the Home Block spot, with a walkable ring between each:
#   outer wall  41x41 (cobblestone), ring 7 wide, middle wall 25x25 (stone bricks), ring 6 wide,
#   inner wall  11x11 (deepslate bricks) around a 9x9 keep with a roof, lights, beds, work area and supply chests.
# Run as the player on flat ground. Place your Home Block in the middle of the keep: /horde night start.
fill ~-22 ~ ~-22 ~22 ~12 ~22 air
fill ~-21 ~-1 ~-21 ~21 ~-1 ~21 stone_bricks
# outer wall, then clear its inside (hollow leaves a floor and roof layer)
fill ~-20 ~ ~-20 ~20 ~3 ~20 cobblestone hollow
fill ~-19 ~ ~-19 ~19 ~3 ~19 air
# middle wall
fill ~-12 ~ ~-12 ~12 ~3 ~12 stone_bricks hollow
fill ~-11 ~ ~-11 ~11 ~3 ~11 air
# inner wall around the keep, with a roof
fill ~-5 ~ ~-5 ~5 ~3 ~5 deepslate_bricks hollow
fill ~-4 ~ ~-4 ~4 ~3 ~4 air
fill ~-5 ~4 ~-5 ~5 ~4 ~5 deepslate_bricks
# lights in the keep
setblock ~-3 ~3 ~-3 sea_lantern
setblock ~3 ~3 ~-3 sea_lantern
setblock ~-3 ~3 ~3 sea_lantern
setblock ~3 ~3 ~3 sea_lantern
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
setworldspawn ~ ~ ~
spawnpoint @s ~ ~ ~
function test_world:fort_stock
give @s alekseyshordes:home_block

setblock ~-8 ~ ~-8 campfire
setblock ~8 ~ ~8 campfire
tellraw @s {"text":"Fort v3 (concentric rings) built. Place your Home Block in the middle of the keep, then /horde night start. Kits: /hordekit 3 all","color":"green"}
