# Step 2 of 2: needs the city chunks from test_world:setup to be generated already.
gamerule maxCommandChainLength 1000000
scoreboard objectives add gwy dummy
execute in lostcities:lostcity if loaded 0 100 0 run say gw-diag chunk-loaded
execute in lostcities:lostcity unless loaded 0 100 0 run say gw-diag chunk-NOT-loaded
execute in lostcities:lostcity if block 0 239 0 minecraft:air run say gw-diag air-at-239
execute in lostcities:lostcity unless block 0 239 0 minecraft:air run say gw-diag solid-at-239
execute in lostcities:lostcity if block 0 60 0 minecraft:air run say gw-diag air-at-60
kill @e[type=marker,tag=gwp]
kill @e[type=marker,tag=gwboss]
kill @e[type=marker,tag=gwstart]
execute in lostcities:lostcity run summon marker -40.5 160 -40.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker -40.5 160 -32.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker -40.5 160 -24.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker -40.5 160 -16.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker -40.5 160 -8.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker -40.5 160 0.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker -40.5 160 8.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker -40.5 160 16.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker -40.5 160 24.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker -40.5 160 32.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker -40.5 160 40.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker -32.5 160 -40.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker -32.5 160 -32.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker -32.5 160 -24.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker -32.5 160 -16.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker -32.5 160 -8.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker -32.5 160 0.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker -32.5 160 8.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker -32.5 160 16.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker -32.5 160 24.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker -32.5 160 32.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker -32.5 160 40.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker -24.5 160 -40.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker -24.5 160 -32.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker -24.5 160 -24.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker -24.5 160 -16.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker -24.5 160 -8.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker -24.5 160 0.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker -24.5 160 8.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker -24.5 160 16.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker -24.5 160 24.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker -24.5 160 32.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker -24.5 160 40.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker -16.5 160 -40.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker -16.5 160 -32.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker -16.5 160 -24.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker -16.5 160 -16.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker -16.5 160 -8.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker -16.5 160 0.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker -16.5 160 8.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker -16.5 160 16.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker -16.5 160 24.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker -16.5 160 32.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker -16.5 160 40.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker -8.5 160 -40.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker -8.5 160 -32.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker -8.5 160 -24.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker -8.5 160 -16.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker -8.5 160 -8.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker -8.5 160 0.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker -8.5 160 8.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker -8.5 160 16.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker -8.5 160 24.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker -8.5 160 32.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker -8.5 160 40.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker 0.5 160 -40.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker 0.5 160 -32.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker 0.5 160 -24.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker 0.5 160 -16.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker 0.5 160 -8.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker 0.5 160 0.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker 0.5 160 8.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker 0.5 160 16.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker 0.5 160 24.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker 0.5 160 32.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker 0.5 160 40.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker 8.5 160 -40.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker 8.5 160 -32.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker 8.5 160 -24.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker 8.5 160 -16.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker 8.5 160 -8.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker 8.5 160 0.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker 8.5 160 8.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker 8.5 160 16.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker 8.5 160 24.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker 8.5 160 32.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker 8.5 160 40.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker 16.5 160 -40.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker 16.5 160 -32.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker 16.5 160 -24.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker 16.5 160 -16.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker 16.5 160 -8.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker 16.5 160 0.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker 16.5 160 8.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker 16.5 160 16.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker 16.5 160 24.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker 16.5 160 32.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker 16.5 160 40.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker 24.5 160 -40.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker 24.5 160 -32.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker 24.5 160 -24.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker 24.5 160 -16.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker 24.5 160 -8.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker 24.5 160 0.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker 24.5 160 8.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker 24.5 160 16.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker 24.5 160 24.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker 24.5 160 32.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker 24.5 160 40.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker 32.5 160 -40.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker 32.5 160 -32.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker 32.5 160 -24.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker 32.5 160 -16.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker 32.5 160 -8.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker 32.5 160 0.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker 32.5 160 8.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker 32.5 160 16.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker 32.5 160 24.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker 32.5 160 32.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker 32.5 160 40.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker 40.5 160 -40.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker 40.5 160 -32.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker 40.5 160 -24.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker 40.5 160 -16.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker 40.5 160 -8.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker 40.5 160 0.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker 40.5 160 8.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker 40.5 160 16.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker 40.5 160 24.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker 40.5 160 32.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker 40.5 160 40.5 {Tags:["gwp"]}
execute in lostcities:lostcity as @e[type=marker,tag=gwp] at @s run function test_world:descend
# Street level: Lost Cities streets are smooth stone slab. Prefer a marker that landed on street with street 3 blocks out on every side (room for the boss crater), nearest the centre.
execute in lostcities:lostcity as @e[type=marker,tag=gwp] at @s if block ~ ~-1 ~ minecraft:smooth_stone_slab if block ~3 ~-1 ~ minecraft:smooth_stone_slab if block ~-3 ~-1 ~ minecraft:smooth_stone_slab if block ~ ~-1 ~3 minecraft:smooth_stone_slab if block ~ ~-1 ~-3 minecraft:smooth_stone_slab run tag @s add gwstreet
execute in lostcities:lostcity positioned 0.5 72 0.5 run tag @e[type=marker,tag=gwstreet,limit=1,sort=nearest] add gwboss
execute if entity @e[type=marker,tag=gwboss] run say gw-diag boss-on-street
# Fallback: no street marker found, use the lowest landing (street or ground is lower than rooftops).
execute as @e[type=marker,tag=gwp] store result score @s gwy run data get entity @s Pos[1]
scoreboard players set #min gwy 9999
execute as @e[type=marker,tag=gwp] if score @s gwy < #min gwy run scoreboard players operation #min gwy = @s gwy
execute as @e[type=marker,tag=gwp] if score @s gwy = #min gwy run tag @s add gwanchor
execute unless entity @e[type=marker,tag=gwboss] in lostcities:lostcity positioned 0 0 0 run tag @e[type=marker,tag=gwanchor,limit=1,sort=nearest] add gwboss
# Boss spot: clear a 7x7 crater (den epicentre) so the 4-block-tall boss has room, then place him.
execute at @e[type=marker,tag=gwboss] run fill ~-3 ~ ~-3 ~3 ~7 ~3 air
execute at @e[type=marker,tag=gwboss] run summon alekseyshordes:gravewarden ~ ~ ~ {PersistenceRequired:1b}
execute if entity @e[type=marker,tag=gwboss] run say gw-diag boss-marker-found
execute unless entity @e[type=marker,tag=gwboss] run say gw-diag NO-boss-marker
execute as @e[type=marker,tag=gwboss] at @s if block ~ ~-1 ~ minecraft:air run say gw-diag boss-marker-has-air-below
function test_world:horde
# Start point: 32 blocks west of the boss, 45 blocks up, so the whole den is in view.
execute at @e[type=marker,tag=gwboss] run summon marker ~-32 ~45 ~ {Tags:["gwstart"]}
execute as @e[type=marker,tag=gwstart] store result storage test_world:gw x int 1 run data get entity @s Pos[0]
execute as @e[type=marker,tag=gwstart] store result storage test_world:gw y int 1 run data get entity @s Pos[1]
execute as @e[type=marker,tag=gwstart] store result storage test_world:gw z int 1 run data get entity @s Pos[2]
kill @e[type=marker,tag=gwp]
kill @e[type=marker,tag=gwanchor]
kill @e[type=marker,tag=gwstreet]
execute in lostcities:lostcity run forceload remove -64 -64 64 64
say gw-setup-done
