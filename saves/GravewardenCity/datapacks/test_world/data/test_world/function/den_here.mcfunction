# On-demand den: places the skyscraper template with its south-west corner on the block under you, wherever you stand in the test world.
# Stand on flat ground (any dimension in the test world), run it. The boss and the sleepers come with the template.
# The template is 70x159x48; it replaces blocks in that box, so pick open ground with at least 70x48 blocks around you.
execute as @s at @s run place template test_world:den_skyscraper ~ ~ ~
tellraw @s [{"text":"Den placed where you stand. ","color":"gold"},{"text":"Rebuilding the same spot again replaces it. For the sleepers to wake up in the Hordes mod, nothing else is needed.","color":"gray"}]
