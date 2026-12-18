# On-demand den, step 1 of 2: warns in chat, then clears and places in 5 seconds (so nobody is surprised by a wipe).
# Footprint: 76 x 54 blocks (the 70 x 48 template plus a 3-block margin), 159 blocks up, starting at the block under you.
# Stand on flat ground where you want the den. Rebuilding the same spot replaces it.
tellraw @a [{"text":"Den here: ","color":"gold","bold":true},{"text":"clearing a 76x54 area and placing the skyscraper in 5 seconds. Anything inside that area is removed.","color":"red"}]
execute as @s at @s run schedule function test_world:den_here_place 100t replace
tag @s add den_here_user
