# Step 2: clear old mobs on the site, place the template, put the boss in the arena, move the start point to the loading dock.
execute in lostcities:lostcity run kill @e[type=!player,type=!marker,x=-16,y=40,z=16,dx=69,dy=200,dz=47]
execute in lostcities:lostcity run place template test_world:den_skyscraper -16 71 16
# Arena = tower footprint + boss floor (slab y) for the boss mod's dust and rage scream; below/above = slab y of the neighbour floors.
# Placeholder boss until the redesigned Gravewarden lands: arena centre, floor 20 (boss floor, local y 105).
execute in lostcities:lostcity run summon alekseyshordes:gravewarden 5.5 176 39.5 {PersistenceRequired:1b,Tags:["den_skyscraper","den_boss"],Arena:{minX:-13,minZ:19,maxX:28,maxZ:60,floorY:175,floorHeight:9,belowY:169,aboveY:184}}
execute in lostcities:lostcity run kill @e[type=item,x=-16,y=40,z=16,dx=69,dy=200,dz=47]
# New start point: street in front of the loading dock (east side), facing the tower.
data modify storage test_world:gw x set value 36
data modify storage test_world:gw y set value 72
data modify storage test_world:gw z set value 40
execute in lostcities:lostcity run forceload remove -16 16 53 63
tellraw @a ["",{"text":"Den skyscraper built. ","color":"gold","bold":true},{"text":"Breach through the loading dock (east) or the collapsed wall (west); the front doors are sealed. Sleepers wake to gunfire, explosions, footsteps nearby or getting hit, and take about 5 seconds to get up. ","color":"gray"},{"text":"/function test_world:assault","color":"yellow"},{"text":" now starts you at the loading dock.","color":"gray"}]
