from ruin import *


def clubhouse_with_pool(cond='looted', seed=1):
    g = Grid(26, 18, 26, seed)
    for x in range(26):
        for z in range(26):
            g.set(x, 0, z, 'grass_block', 'floor')
    for x in range(26):
        for z in range(24, 26):
            g.set(x, 0, z, *sidewalk(g, x, z))
    # clubhouse building (20 x 9)
    x0, z0, x1, z1 = 3, 2, 22, 10
    wall = mix(seed, 'smooth_sandstone', ('sandstone', .2), ('birch_planks', .1))
    f0, top = shell(g, x0, z0, x1, z1, 0, wall, floors=1, corner='bricks', floor='oak_planks', h=3, band='smooth_stone')
    for x in (x0, 9, 16, x1):
        g.fill(x, 1, z1 + 1, x, top - 1, z1 + 1, 'bricks', 'wall')
    g.roof(x0 - 1, z0 - 1, x1 + 1, z1 + 1, top, 'x', 1, 'hip')
    g.build_roof('dark_oak', wall, footprint=[(x0, z0, x1, z1, top)])
    # front entrance, windows, and sign
    g.fill(12, 1, z1, 13, 2, z1, AIR)
    g.sign(10, 3, z1 + 1, 'south', ['SUBURBAN', 'CLUBHOUSE'], 'dark_oak', 'dark_blue')
    for x in (5, 18):
        g.window(x, 2, z1, 3, 2, 'south', g.pick('ok', 'broken', 'boarded'), sill='smooth_stone')
    for x in (6, 12, 18):
        g.window(x, 2, z0, 2, 2, 'north', g.pick('ok', 'broken'))
    for side, x in (('west', x0), ('east', x1)):
        g.window(x, 2, 5, 2, 2, side, g.pick('ok', 'broken'))
    # interior partitions: lounge (west), kitchenette (center), changing/bath (east)
    g.fill(10, 1, z0 + 1, 10, 3, z1 - 1, 'white_terracotta', 'wall')
    g.fill(10, 1, 6, 10, 2, 6, AIR)
    g.fill(16, 1, z0 + 1, 16, 3, z1 - 1, 'white_terracotta', 'wall')
    g.fill(16, 1, 6, 16, 2, 6, AIR)
    room(g, 'lounge', 4, 1, 3, 9, 9)
    room(g, 'kitchenette', 11, 1, 3, 15, 8)
    room(g, 'bath', 17, 1, 3, 21, 9)
    for x, z in ((12, 9), (13, 9), (10, 6), (16, 6)):
        g.fill(x, 1, z, x, 2, z, AIR)
    # pool deck and fenced enclosure
    deck = mix(seed + 1, 'smooth_stone', ('stone', .15), ('andesite', .1))
    g.fill(2, 0, 11, 23, 0, 22, deck, 'floor')
    g.fill(11, 0, 23, 14, 0, 23, deck, 'floor')
    g.fence_line(2, 11, 2, 22, 'oak_fence')
    g.fence_line(23, 11, 23, 22, 'oak_fence')
    g.fence_line(2, 22, 10, 22, 'oak_fence')
    g.fence_line(15, 22, 23, 22, 'oak_fence')
    # filled swimming pool
    g.walls(4, 0, 13, 17, 0, 20, 'quartz_block', 'floor')
    g.fill(5, 0, 14, 16, 0, 19, 'water', 'floor')
    # poolside loungers and umbrella
    for z in (14, 17, 20):
        g.furn(20, 1, z, B('birch_stairs', facing='east'))
        g.furn(21, 1, z, 'light_blue_wool')
    g.fill(20, 1, 12, 20, 3, 12, 'oak_fence', 'trim')
    g.fill(19, 4, 11, 21, 4, 13, 'white_wool', 'trim')
    g.set(20, 4, 12, 'blue_wool', 'trim')
    g.bush(1, 12)
    g.bush(24, 12)
    g.tree(1, 21)
    g.tree(24, 21)
    rooms = [(4, 1, 3, 9, 9), (11, 1, 3, 15, 9), (17, 1, 3, 21, 9)]
    return finish(g, rooms, cond, (x0, z0, x1, z1), top, loot=('food', 'medical', 'utility'))


def daycare(cond='looted', seed=1):
    g = Grid(26, 18, 26, seed)
    for x in range(26):
        for z in range(26):
            g.set(x, 0, z, 'grass_block', 'floor')
    for x in range(26):
        for z in range(24, 26):
            g.set(x, 0, z, *sidewalk(g, x, z))
    walk = mix(seed, 'smooth_stone', ('cobblestone', .15))
    g.fill(12, 0, 16, 14, 0, 23, walk, 'floor')
    # main daycare building (19 x 13)
    x0, z0, x1, z1 = 3, 3, 21, 15
    wall = mix(seed + 1, 'yellow_terracotta', ('white_terracotta', .18), ('sandstone', .12))
    f0, top = shell(g, x0, z0, x1, z1, 0, wall, floors=1, corner='bricks', floor='birch_planks', h=3, band='white_concrete')
    for x in (x0, 9, 15, x1):
        g.fill(x, 1, z1 + 1, x, top - 1, z1 + 1, 'bricks', 'wall')
    # colorful front awning
    awning = ('red_wool', 'yellow_wool', 'blue_wool')
    for x in range(x0 + 1, x1):
        g.set(x, 4, z1 + 1, awning[x % 3], 'trim')
    g.roof(x0 - 1, z0 - 1, x1 + 1, z1 + 1, top, 'x', 2, 'gable')
    g.build_roof('spruce', wall, footprint=[(x0, z0, x1, z1, top)])
    # door, sign, windows
    g.door(13, 1, z1, 'north', 'oak', 'left', open=True)
    g.sign(11, 3, z1 + 1, 'south', ['SUNSHINE', 'DAYCARE'], 'oak', 'red')
    for x in (5, 17):
        g.window(x, 2, z1, 3, 2, 'south', g.pick('ok', 'broken', 'boarded'), sill='white_concrete')
    for x in (6, 12, 17):
        g.window(x, 2, z0, 2, 2, 'north', g.pick('ok', 'broken'))
    for side, x in (('west', x0), ('east', x1)):
        for z in (6, 11):
            g.window(x, 2, z, 2, 2, side, g.pick('ok', 'broken'))
    # interior: south playroom, northwest nap room, northeast snack kitchen
    g.fill(x0 + 1, 1, 9, x1 - 1, 3, 9, 'white_terracotta', 'wall')
    g.fill(13, 1, 9, 13, 2, 9, AIR)
    g.fill(10, 1, z0 + 1, 10, 3, 8, 'white_terracotta', 'wall')
    g.fill(10, 1, 6, 10, 2, 6, AIR)
    room(g, 'kids', 4, 1, 10, 20, 14)
    g.rug(6, 1, 11, 10, 13, 'blue')
    g.rug(15, 1, 11, 19, 13, 'red')
    room(g, 'kids', 4, 1, 4, 9, 8)
    room(g, 'kitchen', 11, 1, 4, 20, 8)
    for x, z in ((13, 14), (13, 10), (13, 9), (10, 6)):
        g.fill(x, 1, z, x, 2, z, AIR)
    # fenced front-west playground
    g.fence_line(3, 17, 10, 17, 'oak_fence')
    g.fence_line(3, 17, 3, 22, 'oak_fence')
    g.fence_line(10, 17, 10, 22, 'oak_fence')
    g.fence_line(3, 22, 10, 22, 'oak_fence')
    g.fill(4, 0, 18, 9, 0, 21, 'sand', 'floor')
    # small wooden play fort
    for x in (5, 7):
        for z in (19, 21):
            g.fill(x, 1, z, x, 3, z, 'oak_fence', 'trim')
    g.fill(5, 3, 19, 7, 3, 21, B('oak_slab', type='top'), 'trim')
    g.fill(8, 1, 20, 8, 2, 20, B('oak_stairs', facing='west'), 'trim')
    # east yard greenery and bench
    g.seat(18, 1, 19, 'south')
    g.seat(19, 1, 19, 'south')
    g.tree(22, 20)
    g.bush(16, 17)
    g.bush(22, 17)
    rooms = [(4, 1, 10, 20, 14), (4, 1, 4, 9, 8), (11, 1, 4, 20, 8)]
    return finish(g, rooms, cond, (x0, z0, x1, z1), top, loot=('food', 'medical'))


def corner_store(cond='looted', seed=1):
    g = Grid(26, 24, 26, seed)
    for x in range(26):
        for z in range(26):
            g.set(x, 0, z, *sidewalk(g, x, z))
    # two-storey corner store (19 x 17)
    x0, z0, x1, z1 = 3, 3, 21, 19
    brick = mix(seed, 'bricks', ('granite', .18), ('terracotta', .12))
    upper = mix(seed + 1, 'oak_planks', ('stripped_oak_log', .15), ('birch_planks', .1))
    f0, f1, top = shell(g, x0, z0, x1, z1, 0, brick, floors=2, corner='stone_bricks', floor='polished_andesite', h=3, band='smooth_stone')
    g.walls(x0, f1 + 1, z0, x1, top - 1, z1, upper, 'wall')
    # stone piers on south and east street-facing facades
    for x in (x0, 9, 15, x1):
        g.fill(x, 1, z1 + 1, x, top, z1 + 1, 'stone_bricks', 'wall')
    for z in (z0, 9, 14, z1):
        g.fill(x1 + 1, 1, z, x1 + 1, top, z, 'stone_bricks', 'wall')
    # green and white striped awning on south and east
    for x in range(x0 + 1, x1):
        g.set(x, 4, z1 + 2, 'green_wool' if x % 2 else 'white_wool', 'trim')
    for z in range(z0 + 1, z1):
        g.set(x1 + 2, 4, z, 'green_wool' if z % 2 else 'white_wool', 'trim')
    # parapet and big MART sign on south roof edge
    for a, b, c, d in ((x0, z0, x1, z0), (x0, z0, x0, z1), (x1, z0, x1, z1)):
        g.fill(a, top + 1, b, c, top + 1, d, brick, 'wall')
    for i, ch in enumerate('MART'):
        for r, row in enumerate(FONT[ch]):
            for c, bit in enumerate(row):
                g.set(x0 + 2 + i * 4 + c, top + 5 - r, z1, 'lime_concrete' if bit == '1' else 'smooth_stone', 'wall')
    # entrance, shop windows, upper apartment windows, sign
    g.fill(11, 1, z1, 12, 2, z1, AIR)
    g.sign(10, 3, z1 + 1, 'south', ['CORNER', 'MART'], 'oak', 'dark_green')
    for x in (5, 16):
        g.window(x, f0 + 1, z1, 3, 2, 'south', g.pick('broken', 'ok', 'boarded'))
    for z in (5, 11, 15):
        g.window(x1, f0 + 1, z, 2, 2, 'east', g.pick('broken', 'ok', 'boarded'))
    for x in (5, 10, 16):
        g.window(x, f1 + 2, z1, 2, 2, 'south', g.pick('ok', 'broken'), sill='smooth_stone')
        g.window(x, f1 + 2, z0, 2, 2, 'north', g.pick('ok',