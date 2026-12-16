# Builds the den skyscraper (tools/structures/den_skyscraper.py) into the city, replacing the block at x -16..31, z 16..63.
# Step 1: load the site chunks (forceload is asynchronous), then den_place runs 10 s later by itself.
execute in lostcities:lostcity run forceload add -16 16 53 63
tellraw @a [{"text":"Den skyscraper: loading the site, building in 10 seconds...","color":"gold"}]
schedule function test_world:den_place 200t replace
