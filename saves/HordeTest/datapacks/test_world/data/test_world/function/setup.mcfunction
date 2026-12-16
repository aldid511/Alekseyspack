# Builds the horde test arena around 0,0 on the superflat floor (grass at y=-61).
# Run again any time with /function test_world:setup to reset the arena.
function test_world:rules
forceload add -32 -32 32 32
fill -24 -60 -24 24 -50 24 air
fill -24 -61 -24 24 -61 24 grass_block
# 2-high cobblestone ring, 13x13, around the Home Block spot.
fill -6 -60 -6 6 -59 6 cobblestone
fill -5 -60 -5 5 -59 5 air
# Gold block = put your Home Block on top of it.
setblock 0 -61 0 gold_block
# Red pad = spawn the horde here (20 blocks south of the ring).
fill -2 -61 18 2 -61 22 red_concrete
setworldspawn 0 -60 -16
forceload remove -32 -32 32 32
