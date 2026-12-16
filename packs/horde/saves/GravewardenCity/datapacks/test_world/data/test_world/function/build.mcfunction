# Step 2 of 2: needs the city chunks from test_world:setup to be generated already.
scoreboard objectives add gwy dummy
execute in lostcities:lostcity if loaded 0 100 0 run say gw-diag chunk-loaded
execute in lostcities:lostcity unless loaded 0 100 0 run say gw-diag chunk-NOT-loaded
execute in lostcities:lostcity if block 0 239 0 minecraft:air run say gw-diag air-at-239
execute in lostcities:lostcity unless block 0 239 0 minecraft:air run say gw-diag solid-at-239
execute in lostcities:lostcity if block 0 60 0 minecraft:air run say gw-diag air-at-60
kill @e[type=marker,tag=gwp]
kill @e[type=marker,tag=gwboss]
kill @e[type=marker,tag=gwstart]
execute in lostcities:lostcity run summon marker -24.5 240 -24.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker -24.5 240 -18.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker -24.5 240 -12.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker -24.5 240 -6.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker -24.5 240 0.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker -24.5 240 6.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker -24.5 240 12.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker -24.5 240 18.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker -24.5 240 24.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker -18.5 240 -24.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker -18.5 240 -18.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker -18.5 240 -12.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker -18.5 240 -6.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker -18.5 240 0.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker -18.5 240 6.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker -18.5 240 12.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker -18.5 240 18.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker -18.5 240 24.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker -12.5 240 -24.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker -12.5 240 -18.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker -12.5 240 -12.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker -12.5 240 -6.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker -12.5 240 0.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker -12.5 240 6.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker -12.5 240 12.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker -12.5 240 18.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker -12.5 240 24.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker -6.5 240 -24.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker -6.5 240 -18.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker -6.5 240 -12.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker -6.5 240 -6.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker -6.5 240 0.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker -6.5 240 6.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker -6.5 240 12.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker -6.5 240 18.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker -6.5 240 24.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker 0.5 240 -24.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker 0.5 240 -18.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker 0.5 240 -12.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker 0.5 240 -6.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker 0.5 240 0.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker 0.5 240 6.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker 0.5 240 12.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker 0.5 240 18.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker 0.5 240 24.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker 6.5 240 -24.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker 6.5 240 -18.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker 6.5 240 -12.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker 6.5 240 -6.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker 6.5 240 0.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker 6.5 240 6.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker 6.5 240 12.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker 6.5 240 18.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker 6.5 240 24.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker 12.5 240 -24.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker 12.5 240 -18.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker 12.5 240 -12.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker 12.5 240 -6.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker 12.5 240 0.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker 12.5 240 6.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker 12.5 240 12.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker 12.5 240 18.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker 12.5 240 24.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker 18.5 240 -24.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker 18.5 240 -18.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker 18.5 240 -12.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker 18.5 240 -6.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker 18.5 240 0.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker 18.5 240 6.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker 18.5 240 12.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker 18.5 240 18.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker 18.5 240 24.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker 24.5 240 -24.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker 24.5 240 -18.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker 24.5 240 -12.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker 24.5 240 -6.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker 24.5 240 0.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker 24.5 240 6.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker 24.5 240 12.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker 24.5 240 18.5 {Tags:["gwp"]}
execute in lostcities:lostcity run summon marker 24.5 240 24.5 {Tags:["gwp"]}
execute in lostcities:lostcity as @e[type=marker,tag=gwp] at @s run function test_world:descend
execute as @e[type=marker,tag=gwp] store result score @s gwy run data get entity @s Pos[1]
scoreboard players set #min gwy 9999
execute as @e[type=marker,tag=gwp] if score @s gwy < #min gwy run scoreboard players operation #min gwy = @s gwy
execute as @e[type=marker,tag=gwp] if score @s gwy = #min gwy run tag @s add gwanchor
execute in lostcities:lostcity positioned 0 0 0 run tag @e[type=marker,tag=gwanchor,limit=1,sort=nearest] add gwboss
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
execute in lostcities:lostcity run forceload remove -64 -64 64 64
say gw-setup-done
