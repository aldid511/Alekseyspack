from ruin import *


def community_garden(cond='looted', seed=1):
    g = Grid(26, 18, 26, seed)
    for x in range(26):
        for z in range(26):
            g.set(x, 0, z, 'grass_block', 'floor')
    # perimeter fence with south entrance
    g.fence_line(1, 1, 24, 1, 'oak_fence')
    g.fence_line(1, 1, 1, 24, 'oak_fence')
    g.fence_line(24, 1, 24, 24, 'oak_fence')
    g.fence_line(1, 24, 10, 24, 'oak_fence')
    g.fence_line(15, 24, 24, 24, 'oak_fence')
    for x in (10, 15):
        g.fill(x, 1, 24, x, 3, 24, 'oak_log', 'trim')
    g.fill(10, 4, 24, 15, 4, 24, 'spruce_slab', 'trim')
    g.sign(10, 2, 25, 'south', ['COMMUNITY', 'GARDEN'], 'oak', 'dark_green')
    # gravel paths
    path = mix(seed, 'gravel', ('coarse_dirt', .35), ('cobblestone', .1))
    g.fill(11, 0, 9, 14, 0, 25, path, 'floor')
    g.fill(3, 0, 10, 22, 0, 11, path, 'floor')
    g.fill(7, 0, 8, 9, 0, 10, path, 'floor')
    # garden shed (11 x 7)
    x0, z0, x1, z1 = 3, 2, 13, 8
    wall = mix(seed + 1, 'spruce_planks', ('oak_planks', .2), ('stripped_spruce_log', .1))
    f0, top = shell(g, x0, z0, x1, z1, 0, wall, floors=1, corner='oak_log', floor='cobblestone', h=3, band='spruce_slab')
    for x in (x0, x1):
        g.fill(x, 1, z1 + 1, x, top - 1, z1 + 1, 'oak_log', 'trim')
    g.fill(x0, top, z1 + 1, x1, top, z1 + 1, B('spruce_slab', type='bottom'), 'roof')
    g.roof(x0 - 1, z0 - 1, x1 + 1, z1 + 1, top, 'x', 1, 'gable')
    g.build_roof('deepslate_tile', wall, footprint=[(x0, z0, x1, z1, top)])
    g.door(8, 1, z1, 'north', 'oak', 'left', open=True)
    g.window(5, 2, z1, 2, 1, 'south', g.pick('ok', 'broken'), sill='spruce_slab')
    g.window(10, 2, z1, 2, 1, 'south', g.pick('ok', 'broken'), sill='spruce_slab')
    g.window(x1, 2, 4, 2, 1, 'east', g.pick('ok', 'boarded'))
    g.sign(7, 3, z1 + 1, 'south', ['TOOL SHED', 'PLOT 1-6'], 'oak', 'black')
    # inside shed
    room(g, 'storage', x0 + 1, 1, z0 + 1, x1 - 1, z1 - 1)
    g.fill(8, 1, z1 - 1, 8, 2, z1 - 1, AIR)
    # composters and barrels east of shed
    for z in (3, 5, 7):
        g.furn(15, 1, z, 'composter')
        g.furn(16, 1, z, B('barrel', facing='up', open=False))
    # picnic area in northeast corner
    g.fill(18, 0, 3, 22, 0, 7, path, 'floor')
    g.table(20, 1, 5)
    g.seat(19, 1, 5, 'east')
    g.seat(21, 1, 5, 'west')
    g.tree(22, 3)
    # raised garden beds
    crops = ('wheat', 'carrots', 'potatoes', 'beetroots')
    for bx0, bz0, bx1, bz1 in ((3, 13, 9, 16), (3, 19, 9, 22), (16, 13, 22, 16), (16, 19, 22, 22)):
        g.walls(bx0, 1, bz0, bx1, 1, bz1, 'spruce_planks', 'trim')
        g.fill(bx0 + 1, 1, bz0 + 1, bx1 - 1, 1, bz1 - 1, 'farmland', 'floor')
        crop = g.pick(*crops)
        for x in range(bx0 + 1, bx1):
            for z in range(bz0 + 1, bz1):
                if g.rng.random() < 0.7:
                    g.set(x, 2, z, crop, 'trim')
    # water trough between beds
    g.walls(11, 1, 16, 14, 1, 18, 'cobblestone', 'trim')
    g.fill(12, 1, 17, 13, 1, 17, 'water', 'floor')
    g.bush(2, 11)
    g.bush(23, 11)
    rooms = [(x0 + 1, 1, z0 + 1, x1 - 1, z1 - 1)]
    return finish(g, rooms, cond, (x0, z0, x1, z1), top, loot=('food', 'utility'))


def backyard_with_pool(cond='looted', seed=1):
    g = Grid(26, 18, 26, seed)
    for x in range(26):
        for z in range(26):
            g.set(x, 0, z, 'grass_block', 'floor')
    # privacy fence
    fence = mix(seed, 'spruce_planks', ('stripped_spruce_log', .15))
    g.fill(1, 1, 1, 24, 2, 1, fence, 'wall')
    g.fill(1, 1, 1, 1, 2, 24, fence, 'wall')
    g.fill(24, 1, 1, 24, 2, 24, fence, 'wall')
    g.fence_line(1, 24, 10, 24, 'spruce_fence')
    g.fence_line(15, 24, 24, 24, 'spruce_fence')
    # pool house (12 x 7)
    x0, z0, x1, z1 = 4, 2, 15, 8
    wall = mix(seed + 1, 'white_concrete', ('smooth_quartz', .25), ('calcite', .15))
    f0, top = shell(g, x0, z0, x1, z1, 0, wall, floors=1, corner='bricks', floor='birch_planks', h=3, band='smooth_stone')
    for x in (x0, 10, x1):
        g.fill(x, 1, z1 + 1, x, top - 1, z1 + 1, 'bricks', 'wall')
    g.roof(x0 - 1, z0 - 1, x1 + 1, z1 + 1, top, 'x', 1, 'hip')
    g.build_roof('dark_oak', wall, footprint=[(x0, z0, x1, z1, top)])
    g.door(8, 1, z1, 'north', 'birch', 'left', open=True)
    g.window(5, 2, z1, 2, 2, 'south', g.pick('ok', 'broken'), sill='smooth_stone')
    g.window(12, 2, z1, 2, 2, 'south', g.pick('ok', 'broken'), sill='smooth_stone')
    g.window(x1, 2, 4, 2, 2, 'east', g.pick('ok', 'boarded'))
    g.sign(9, 3, z1 + 1, 'south', ['POOL', 'HOUSE'], 'birch', 'blue')
    # inside pool house: lounge + changing bath
    g.fill(10, 1, z0 + 1, 10, 3, z1 - 1, 'white_terracotta', 'wall')
    g.fill(10, 1, 5, 10, 2, 5, AIR)
    room(g, 'lounge', x0 + 1, 1, z0 + 1, 9, z1 - 1)
    room(g, 'bath', 11, 1, z0 + 1, x1 - 1, z1 - 1)
    g.fill(8, 1, z1 - 1, 8, 2, z1 - 1, AIR)
    g.fill(10, 1, 5, 10, 2, 5, AIR)
    # patio deck and filled pool
    deck = mix(seed + 2, 'smooth_stone', ('stone', .15), ('andesite', .1))
    g.fill(3, 0, 9, 22, 0, 22, deck, 'floor')
    g.fill(11, 0, 23, 14, 0, 25, deck, 'floor')
    g.walls(5, 0, 12, 18, 0, 20, 'quartz_block', 'floor')
    g.fill(6, 0, 13, 17, 0, 19, 'water', 'floor')
    # diving board on west end
    g.fill(4, 1, 16, 6, 1, 16, B('quartz_slab', type='top'), 'trim')
    # lounge chairs and umbrella on east patio
    for z in (13, 16, 19):
        g.furn(20, 1, z, B('oak_stairs', facing='east'))
        g.furn(21, 1, z, 'white_wool')
    g.fill(20, 1, 11, 20, 3, 11, 'oak_fence', 'trim')
    g.fill(19, 4, 10, 21, 4, 12, 'blue_wool', 'trim')
    g.set(20, 4, 11, 'white_wool', 'trim')
    # brick grill in northeast yard
    g.fill(18, 1, 4, 20, 1, 5, 'bricks', 'trim')
    g.set(19, 2, 4, 'campfire', 'furn')
    g.tree(22, 5)
    g.bush(3, 22)
    g.bush(22, 22)
    rooms = [(x0 + 1, 1, z0 + 1, 9, z1 - 1), (11, 1, z0 + 1, x1 - 1, z1 - 1)]
    return finish(g, rooms, cond, (x0, z0, x1, z1), top, loot=('food', 'utility'))


def duplex(cond='looted', seed=1):
    g = Grid(26, 24, 26, seed)
    for x in range(26):
        for z in range(26):
            g.set(x, 0, z, 'grass_block', 'floor')
    for x in range(26):
        for z in range(23, 26):
            g.set(x, 0, z, *sidewalk(g, x, z))
    drive = mix(seed, 'cobblestone', ('gravel', .25), ('andesite', .15))
    g.fill(4, 0, 18, 8, 0, 22, drive, 'floor')
    g.fill(17, 0, 18, 21, 0, 22, drive, 'floor')
    # main two-storey duplex (20 x 14)
    x0, z0, x1, z1 = 3, 4, 22, 17
    brick = mix(seed + 1, 'bricks', ('granite', .15), ('terracotta', .1))
    siding = mix(seed + 2, 'birch_planks', ('oak_planks', .15))
    f0, f1, top = shell(g, x0, z0, x1, z1, 0, brick, floors=2, corner='smooth_stone', floor='oak_planks', h=3, band='polished_andesite')
    # upper floor wood siding
    g.walls(x0, f1 + 1, z0, x1, top - 1, z1, siding, 'wall')
    for x in (x0, 12, x1):
        g.fill(x, 1, z1 + 1, x, top - 1, z1 + 1, 'smooth_stone', 'wall')
    # front porch overhang and posts
    g.fill(x0, 4, z1 + 1, x1, 4, z1 + 2, B('dark_oak_slab', type='bottom'), 'roof')
    for x in (x0, 10, 15, x1):
        g.fill(x, 1, z1 + 2, x, 3, z1 + 2, 'oak_fence', 'trim')
    # pitched gable roof
    g.roof(x0 - 1, z0 - 1, x1 + 1, z1 + 1, top, 'x', 2, 'gable')
    g.build_roof('deepslate_tile', siding, footprint=[(x0, z0, x1, z1, top)])
    # front doors and unit signs
    g.door(8, 1, z1, 'north', 'dark_oak', 'left', open=True)
    g.door(17, 1, z1, 'north', 'dark_oak', 'right', open=True)
    g.sign(7, 2, z1 + 1, 'south', ['UNIT A', '104-A'], 'oak', 'black')
    g.sign(18, 2, z1 + 1, 'south', ['UNIT B', '104-B'], 'oak', 'black')
    # windows on all sides
    for x in (5, 14):
        g.window(x, f0 + 2, z1, 2, 2, 'south', g.pick('ok', 'broken', 'boarded'), sill='smooth_stone', shutters='dark_oak')
    for x in (5, 9, 14, 18):
        g.window(x, f1 + 2, z1, 2, 2, 'south', g.pick('ok', 'broken'), sill='smooth_stone', shutters='dark_oak')
    for x in (5, 14, 18):
        g.window(x, f0 + 2, z0, 2, 2, 'north', g.pick('ok', 'broken'))
        g.window(x, f1 + 2, z0, 2, 2, 'north', g.pick('ok', 'broken'))
    for side, x in (('west', x0), ('east', x1)):
        for z in (7, 13):
            g.window(x, f0 + 2, z, 2, 2, side, g.pick('ok', 'broken'))
            g.window(x, f1 + 2, z, 2, 2, side, g.pick('ok', 'broken'))
    # center dividing wall between Unit A and Unit B
    g.fill(12, 1, z0 + 1, 12, top - 1, z1 - 1, 'stone_bricks', 'wall')
    # upper floor interior partitions
    g.fill(4, f1 + 1, 10, 11, f1 + 3, 10, 'white_terracotta', 'wall')
    g.fill(9, f1 + 1, 10, 9, f1 + 2, 10, AIR)
    g.fill(13, f1 + 1, 10, 21, f1 + 3, 10, 'white_terracotta', 'wall')
    g.fill(16, f1 + 1, 10, 16, f1 + 2, 10, AIR)
    # protected stairs for each unit
    steps(g, 5, 11, 'north', 1, 4, 'oak', width=2)
    protect(g, 4, 0, 6, 7, 7, 13)
    steps(g, 20, 11, 'north', 1, 4, 'oak', width=2)
    protect(g, 19, 0, 6, 22, 7, 13)
    # furnish Unit A (west)
    room(g, 'living', 4, 1, 12, 11, 16)
    room(g, 'kitchen', 7, 1, 5, 11, 10)
    room(g, 'bedroom', 4, f1 + 1, 11, 11, 16)
    room(g, 'bath', 8, f1 + 1, 5, 11, 9)
    # furnish Unit B (east)
    room(g, 'living', 13, 1, 12, 21, 16)
    room(g, 'kitchen', 13, 1, 5, 18, 10)
    room(g, 'bedroom', 13, f1 + 1, 11, 21, 16)
    room(g, 'bath', 13, f1 + 1, 5, 17, 9)
    # keep doorways clear
    for x in (8, 17):
        g.fill(x, 1, z1 - 1, x, 2, z1 - 1, AIR)
    # yard details and parked car
    car(g, 19, 1, 24, 'north', 'sedan', g.pick('blue', 'silver', 'red'), g.pick('rust', 'ok'))
    g.tree(5, 2)
    g.tree(20, 2)
    g.bush(2, 16)
    g.bush(23, 16)
    rooms = [
        (4, 1, 12, 11, 16), (7, 1, 5, 11, 10),
        (4, f1 + 1, 11, 11, 16), (8, f1 + 1, 5, 11, 9),
        (13, 1, 12, 21, 16), (13, 1, 5, 18, 10),
        (13, f1 + 1, 11, 21, 16), (13, f1 + 1, 5, 17, 9),
    ]
    return finish(g, rooms, cond, (x0, z0, x1, z1), top, loot=('food', 'medical', 'utility'))