# Step 1 of 2: load the city chunks (forceload is asynchronous). Then wait about a minute and run test_world:build.
# Generator: scripts/test-worlds/gen.sh gwcity.
function test_world:rules
execute in lostcities:lostcity run forceload add -64 -64 64 64
say gw-setup-loading
