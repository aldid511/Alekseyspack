"""Example design: a two-storey hardware store. Copy the shape of this file."""
from ruin import *


def hardware_store(cond='looted', seed=1):
    g = Grid(26, 24, 26, seed)                                      # plot width, room above the roof, plot depth
    for x in range(26):
        for z in range(26): g.set(x, 0, z, *sidewalk(g, x, z))
    x0, z0, x1, z1 = 3, 3, 22, 20                                   # outside walls; the front is z1 (south)
    brick = mix(seed, 'bricks', ('granite', .18), ('mud_bricks', .1))
    f0, f1, top = shell(g, x0, z0, x1, z1, 0, brick, floors=2, corner='polished_andesite', band='smooth_stone')
    for x in range(x0, x1 + 1, 5): g.fill(x, 1, z1 + 1, x, top, z1 + 1, 'polished_andesite', 'wall')      # piers give relief
    # front: shop windows, open entrance, awning, sign
    for x in (4, 9, 14, 19): g.window(x, f0 + 1, z1, 3, 2, 'south', g.pick('broken', 'ok', 'boarded'))
    for x in (5, 10, 15, 20): g.window(x, f1 + 2, z1, 2, 2, 'south', g.pick('broken', 'ok'))
    g.fill(12, 1, z1, 13, 2, z1, AIR)
    for x in range(x0 + 1, x1): g.set(x, 4, z1 + 2, B('red_wool' if x % 2 else 'white_wool'), 'trim')
    for i, ch in enumerate('TOOLS'):                                # letters are 3 wide, 5 high, on the parapet
        for r, row in enumerate(FONT[ch]):
            for c, bit in enumerate(row): g.set(x0 + i * 4 + c, top + 5 - r, z1, 'red_concrete' if bit == '1' else 'smooth_stone', 'wall')
    for a, b, c, d in ((x0, z0, x1, z0), (x0, z0, x0, z1), (x1, z0, x1, z1)): g.fill(a, top + 1, b, c, top + 1, d, brick, 'wall')
    for side, x in (('west', x0), ('east', x1)):
        for z in (6, 12, 16): g.window(x, f1 + 2, z, 2, 2, side, g.pick('broken', 'ok'))
    # inside: walls first, then stairs, then furniture
    g.fill(x0 + 1, f0 + 1, 9, x1 - 1, f0 + 3, 9, 'white_terracotta', 'wall'); g.fill(8, 1, 9, 9, 2, 9, AIR)
    g.fill(13, f1 + 1, z0 + 1, 13, f1 + 3, z1 - 1, 'white_terracotta', 'wall'); g.fill(13, f1 + 1, 14, 13, f1 + 2, 14, AIR)
    steps(g, 20, 17, 'north', 1, 4, 'spruce', width=2); protect(g, 19, 0, 12, 22, 7, 19)
    for x in (6, 10, 14):
        for z in range(12, 17): g.furn(x, 1, z, g.pick(B('barrel', facing='east', open=False), 'chiseled_bookshelf', B('barrel', facing='up', open=True)))
    room(g, 'garage', 4, 1, 4, 21, 8); room(g, 'storage', 4, f1 + 1, 4, 12, 19); room(g, 'study', 14, f1 + 1, 4, 21, 11)
    rooms = [(4, 1, 10, 18, 19), (4, 1, 4, 21, 8), (4, f1 + 1, 4, 12, 19), (14, f1 + 1, 4, 21, 11)]          # x0, first air layer, z0, x1, z1
    return finish(g, rooms, cond, (x0, z0, x1, z1), top)
