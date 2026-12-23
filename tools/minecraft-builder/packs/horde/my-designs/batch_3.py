from ruin import *


def dog_park(cond='looted', seed=1):
    g = Grid(26, 18, 26, seed)
    for x in range(26):
        for z in range(26):
            g.set(x, 0, z, 'grass_block', 'floor')
    # perimeter fence with double-gate south entry
    g.fence_line(1, 1, 24, 1, 'oak_fence')
    g.fence_line(1, 1, 1, 24, 'oak_fence')
    g.fence_line(24, 1, 24, 24, 'oak_fence')
    g.fence_line(1, 24, 10, 24, 'oak_fence')
    g.fence_line(15, 24, 24, 24, 'oak_fence')
    for x in (10, 15):
        g.fill(x, 1, 24, x, 3, 24, 'spruce_log', 'trim')
    g.fill(10, 4, 24, 15, 4, 24, B('spruce_slab', type='bottom'), 'trim')
    g.sign(10, 2, 25, 'south', ['PAWS', 'DOG PARK'], 'oak', 'dark_green')
    # gravel entry path and agility loop
    path = mix(seed, 'gravel', ('coarse_dirt', .35), ('dirt_path', .15))
    g.fill(11, 0, 18, 14, 0, 25, path, 'floor')
    g.fill(7, 0, 9, 10, 0, 18, path, 'floor')
    # dog wash & supply shed (11 x 7)
    x0, z0, x1, z1 = 3, 2, 13, 8
    wall = mix(seed + 1, 'oak_planks', ('stripped_oak_log', .2), ('spruce_planks', .1))
    f0, top = shell(g, x0, z0, x1, z1, 0, wall, floors=1, corner='cobblestone', floor='stone_bricks', h=3, band='oak_slab')
    for x in (x0, x1):
        g.fill(x, 1, z1 + 1, x, top - 1, z1 + 1, 'cobblestone', 'wall')
    g.roof(x0 - 1, z0 - 1, x1 + 1, z1 + 1, top, 'x', 1, 'gable')
    g.build_roof('spruce', wall, footprint=[(x0, z0, x1, z1, top)])
    g.door(8, 1, z1, 'north', 'spruce', 'left', open=True)
    g.window(5, 2, z1, 2, 1, 'south', g.pick('ok', 'broken'), sill='oak_slab')
    g.window(10, 2, z1, 2, 1, 'south', g.pick('ok', 'broken'), sill='oak_slab')
    g.window(x1, 2, 4, 2, 1, 'east', g.pick('ok', 'boarded'))
    g.sign(7, 3, z1 + 1, 'south', ['DOG WASH', '& SUPPLIES'], 'oak', 'black')
    # inside shed
    room(g, 'storage', x0 + 1, 1, z0 + 1, x1 - 1, z1 - 1)
    g.fill(8, 1, z1 - 1, 8, 2, z1 - 1, AIR)
    # agility A-frame ramp on east side
    for x in range(17, 21):
        g.set(x, 1, 10, B('oak_stairs', facing='south'), 'trim')
        g.set(x, 2, 11, B('oak_stairs', facing='south'), 'trim')
        g.fill(x, 1, 11, x, 1, 13, 'oak_planks', 'trim')
        g.set(x, 2, 12, 'oak_planks', 'trim')
        g.set(x, 2, 13, B('oak_stairs', facing='north'), 'trim')
        g.set(x, 1, 14, B('oak_stairs', facing='north'), 'trim')
    # jump hurdles in southeast area
    for z in (18, 21):
        g.set(17, 1, z, 'oak_fence', 'trim')
        g.set(20, 1, z, 'oak_fence', 'trim')
        g.fill(18, 1, z, 19, 1, z, 'white_wool', 'trim')
    # sand digging pit on west side
    g.walls(3, 1, 12, 6, 1, 17, 'spruce_planks', 'trim')
    g.fill(4, 0, 13, 5, 0, 16, 'sand', 'floor')
    # water bowl trough and fire hydrant
    g.walls(15, 1, 4, 18, 1, 6, 'cobblestone', 'trim')
    g.fill(16, 1, 5, 17, 1, 5, 'water', 'floor')
    g.set(13, 1, 15, 'red_concrete', 'trim')
    g.set(13, 2, 15, B('stone_slab', type='bottom'), 'trim')
    # owner benches and shade trees
    g.seat(5, 1, 21, 'north')
    g.seat(6, 1, 21, 'north')
    g.seat(21, 1, 5, 'west')
    g.seat(21, 1, 6, 'west')
    g.tree(22, 3)
    g.tree(3, 22)
    g.bush(2, 10)
    g.bush(23, 16)
    rooms = [(x0 + 1, 1, z0 + 1, x1 - 1, z1 - 1)]
    return finish(g, rooms, cond, (x0, z0, x1, z1), top, loot=('utility', 'food'))


def greenhouse(cond='looted', seed=1):
    g = Grid(26, 18, 26, seed)
    for x in range(26):
        for z in range(26):
            g.set(x, 0, z, 'grass_block', 'floor')
    path = mix(seed, 'gravel', ('cobblestone', .2), ('coarse_dirt', .2))
    g.fill(11, 0, 20, 14, 0, 25, path, 'floor')
    # main greenhouse building (18 x 16)
    x0, z0, x1, z1 = 4, 4, 21, 19
    brick = mix(seed + 1, 'bricks', ('granite', .15), ('terracotta', .1))
    f0, top = shell(g, x0, z0, x1, z1, 0, brick, floors=1, corner='stone_bricks', floor='cobblestone', h=3, band='white_concrete')
    for x in (x0, 10, 15, x1):
        g.fill(x, 1, z1 + 1, x, top - 1, z1 + 1, 'stone_bricks', 'wall')
    # pitched roof with glass ridge skylights
    g.roof(x0 - 1, z0 - 1, x1 + 1, z1 + 1, top, 'z', 2, 'gable')
    g.build_roof('stone_brick', 'white_concrete', footprint=[(x0, z0, x1, z1, top)])
    # wide greenhouse windows on all sides
    for x in (6, 16):
        g.window(x, 2, z1, 3, 2, 'south', g.pick('ok', 'broken'), sill='white_concrete')
        g.window(x, 2, z0, 3, 2, 'north', g.pick('ok', 'broken'), sill='white_concrete')
    for side, x in (('west', x0), ('east', x1)):
        for z in (6, 10, 14):
            g.window(x, 2, z, 3, 2, side, g.pick('ok', 'broken'), sill='white_concrete')
    # open double front entrance and sign
    g.fill(12, 1, z1, 13, 2, z1, AIR)
    g.sign(10, 3, z1 + 1, 'south', ['SUBURBAN', 'GREENHOUSE'], 'oak', 'dark_green')
    # interior partition: north potting room, south growing hall
    g.fill(x0 + 1, 1, 8, x1 - 1, 3, 8, 'white_terracotta', 'wall')
    g.fill(12, 1, 8, 13, 2, 8, AIR)
    room(g, 'storage', x0 + 1, 1, z0 + 1, x1 - 1, 7)
    # raised planter beds inside the growing hall
    crops = ('wheat', 'carrots', 'potatoes', 'beetroots')
    for bx0, bx1 in ((6, 9), (16, 19)):
        g.walls(bx0, 1, 10, bx1, 1, 17, 'spruce_planks', 'trim')
        g.fill(bx0 + 1, 1, 11, bx1 - 1, 1, 16, 'farmland', 'floor')
        crop = g.pick(*crops)
        for x in range(bx0 + 1, bx1):
            for z in range(11, 17):
                if g.rng.random() < 0.75:
                    g.set(x, 2, z, crop, 'trim')
    # central watering basin inside
    g.walls(11, 1, 12, 14, 1, 15, 'stone_bricks', 'trim')
    g.fill(12, 1, 13, 13, 1, 14, 'water', 'floor')
    # outside composters, barrels, and landscaping
    for z in (5, 7, 9):
        g.furn(2, 1, z, 'composter')
        g.furn(23, 1, z, B('barrel', facing='up', open=False))
    g.fence_line(1, 1, 24, 1, 'oak_fence')
    g.fence_line(1, 1, 1, 24, 'oak_fence')
    g.fence_line(24, 1, 24, 24, 'oak_fence')
    g.tree(2, 22)
    g.tree(23, 22)
    g.bush(6, 22)
    g.bush(19, 22)
    rooms = [(x0 + 1, 1, z0 + 1, x1 - 1, 7), (x0 + 1, 1, 9, x1 - 1, z1 - 1)]
    return finish(g, rooms, cond, (x0, z0, x1, z1), top, loot=('food', 'utility'))


def small_chapel(cond='looted', seed=1):
    g = Grid(26, 24, 26, seed)
    for x in range(26):
        for z in range(26):
            g.set(x, 0, z, 'grass_block', 'floor')
    for x in range(26):
        for z in range(24, 26):
            g.set(x, 0, z, *sidewalk(g, x, z))
    walk = mix(seed, 'stone_bricks', ('cobblestone', .2), ('andesite', .1))
    g.fill(11, 0, 20, 14, 0, 23, walk, 'floor')
    # main chapel hall (16 x 16)
    x0, z0, x1, z1 = 5, 4, 20, 19
    wall = mix(seed + 1, 'white_concrete', ('calcite', .22), ('smooth_quartz', .15))
    f0, top = shell(g, x0, z0, x1, z1, 0, wall, floors=1, corner='stone_bricks', floor='spruce_planks', h=3, band='smooth_stone')
    # buttress piers along east, west, and front walls
    for z in (z0, 9, 14, z1):
        g.fill(x0 - 1, 1, z, x0 - 1, top - 1, z, 'stone_bricks', 'wall')
        g.fill(x1 + 1, 1, z, x1 + 1, top - 1, z, 'stone_bricks', 'wall')
    for x in (x0, 10, 15, x1):
        g.fill(x, 1, z1 + 1, x, top - 1, z1 + 1, 'stone_bricks', 'wall')
    # steep gable roof
    g.roof(x0 - 1, z0 - 1, x1 + 1, z1 + 1, top, 'z', 2, 'gable')
    g.build_roof('deepslate_tile', wall, footprint=[(x0, z0, x1, z1, top)])
    # front bell tower / steeple
    g.walls(11, top + 1, 16, 14, top + 6, 19, wall, 'wall')
    g.fill(11, top + 7, 16, 14, top + 7, 19, 'deepslate_tile_slab', 'roof')
    for x in (12, 13):
        g.fill(x, top + 4, 16, x, top + 5, 16, AIR)
        g.fill(x, top + 4, 19, x, top + 5, 19, AIR)
    for z in (17, 18):
        g.fill(11, top + 4, z, 11, top + 5, z, AIR)
        g.fill(14, top + 4, z, 14, top + 5, z, AIR)
    g.set(12, top + 5, 17, 'bell', 'trim')
    g.fill(12, top + 8, 17, 12, top + 11, 17, 'dark_oak_fence', 'trim')
    g.fill(11, top + 10, 17, 13, top + 10, 17, 'dark_oak_fence', 'trim')
    # double front entrance, sign, and tall windows
    g.door(12, 1, z1, 'north', 'dark_oak', 'left', open=True)
    g.door(13, 1, z1, 'north', 'dark_oak', 'right', open=True)
    g.sign(9, 2, z1 + 1, 'south', ['GRACE', 'CHAPEL'], 'dark_oak', 'black')
    for side, x in (('west', x0), ('east', x1)):
        for z in (6, 11, 16):
            g.window(x, 2, z, 2, 2, side, g.pick('ok', 'broken', 'boarded'), sill='smooth_stone')
    g.window(11, 2, z0, 3, 2, 'north', g.pick('ok', 'broken'), sill='smooth_stone')
    # interior: north vestry/study + main sanctuary
    g.fill(x0 + 1, 1, 8, x1 - 1, 3, 8, 'white_terracotta', 'wall')
    g.fill(12, 1, 8, 13, 2, 8, AIR)
    room(g, 'study', x0 + 1, 1, z0 + 1, x1 - 1, 7)
    # sanctuary carpet, altar, lectern, and wooden pews
    g.rug(12, 1, 10, 13, 17, 'red')
    g.fill(11, 1, 9, 14, 1, 9, 'quartz_block', 'furn')
    g.furn(12, 2, 9, B('lectern', facing='south'))
    for z in (12, 14, 16):
        for x in range(7, 11):
            g.furn(x, 1, z, B('spruce_stairs', facing='south'))
        for x in range(15, 19):
            g.furn(x, 1, z, B('spruce_stairs', facing='south'))
    for x in (12, 13):
        g.fill(x, 1, z1 - 1, x, 2, z1 - 1, AIR)
    # low front fence and trees
    g.fence_line(2, 22, 10, 22, 'oak_fence')
    g.fence_line(15, 22, 23, 22, 'oak_fence')
    g.tree(2, 18)
    g.tree(23, 18)
    g.bush(3, 21)
    g.bush(22, 21)
    rooms = [(x0 + 1, 1, z0 + 1, x1 - 1, 7), (x0 + 1, 1, 9, x1 - 1, z1 - 1)]
    return finish(g, rooms, cond, (x0, z0, x1, z1), top, loot=('medical', 'food'))