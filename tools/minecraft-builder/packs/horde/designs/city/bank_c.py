"""Ruined city bank, 26 x 26: portico with BANK frieze, pediment, copper dome, teller hall, open vault, offices upstairs."""
from towers import *

SHARE = {'looted': .6, 'overgrown': .5, 'burnt': .92, 'collapsed': .8}   # windows broken
NS = ('north', 'south')

GLYPHS = {'B': ['110', '101', '110', '101', '110'], 'A': ['010', '101', '111', '101', '101'],
          'N': ['1001', '1101', '1111', '1011', '1001'], 'K': ['101', '101', '110', '101', '101']}


def stair(name, f, half='bottom'):
    return B(name + '_stairs', facing=f, half=half, shape='straight')


def pane(g, cond, x, y, z, w, h, side, ground=False):
    r = g.rng.random()
    state = 'ok'
    if r < SHARE[cond]: state = 'boarded' if ground and cond == 'looted' and r < .15 else 'broken'
    elif ground and r > .85: state = 'bars'
    g.window(x, y, z, w, h, side, state, sill='stone_brick_stairs', head=B('smooth_stone_slab', type='top'))


def shell_(g, seed):
    """Plinth, two storeys, pilasters, cornice and parapet. Body x 2..23, z 2..19."""
    wall = mix(seed, 'stone_bricks', ('andesite', .14), ('cracked_stone_bricks', .08))
    back = mix(seed + 1, 'bricks', ('granite', .14), ('mud_bricks', .08))
    base = mix(seed + 2, 'polished_andesite', ('andesite', .15))
    for y in (1, 2): g.walls(2, y, 2, 23, y, 19, base)
    g.fill(3, 1, 3, 22, 2, 18, 'dirt', 'floor')
    for x in range(3, 23):
        for z in range(3, 19):
            g.set(x, 3, z, B('polished_diorite' if (x + z) % 2 else 'polished_deepslate'), 'floor')
    g.walls(2, 3, 2, 23, 3, 19, base)
    g.walls(2, 4, 2, 23, 13, 19, wall)
    g.fill(2, 4, 2, 23, 13, 2, back, 'wall')                       # brick back wall
    g.fill(3, 4, 3, 22, 8, 18, AIR)
    g.fill(3, 9, 3, 22, 9, 18, 'spruce_planks', 'floor')
    g.walls(2, 9, 2, 23, 9, 19, 'smooth_stone')
    g.fill(3, 10, 3, 22, 13, 18, AIR)
    g.fill(2, 14, 2, 23, 14, 19, 'smooth_stone', 'ceil')
    # pilasters stand one block proud of the walls
    for x in (1, 24):
        for z in (2, 8, 13, 19):
            g.set(x, 1, z, 'polished_andesite', 'wall'); g.set(x, 2, z, 'polished_andesite', 'wall')
            g.fill(x, 3, z, x, 12, z, 'polished_andesite', 'wall')
            g.set(x, 13, z, 'chiseled_stone_bricks', 'wall')
    for x in (2, 8, 17, 23):
        g.fill(x, 1, 1, x, 12, 1, 'polished_andesite', 'wall'); g.set(x, 13, 1, 'chiseled_stone_bricks', 'wall')
    # cornice
    for z in range(1, 21):
        g.set(1, 14, z, stair('smooth_quartz', 'east', 'top'), 'trim'); g.set(24, 14, z, stair('smooth_quartz', 'west', 'top'), 'trim')
    for x in range(2, 24):
        g.set(x, 14, 1, stair('smooth_quartz', 'south', 'top'), 'trim'); g.set(x, 14, 20, stair('smooth_quartz', 'north', 'top'), 'trim')
    # heavy parapet with merlons and corner urns
    g.walls(2, 15, 2, 23, 15, 19, wall)
    for x in range(2, 24):
        for z in range(2, 20):
            if (x in (2, 23) or z in (2, 19)) and (x + z) % 3:
                g.set(x, 16, z, B('stone_brick_slab', type='bottom'), 'trim')
    for x in (2, 23):
        for z in (2, 19):
            g.set(x, 16, z, 'chiseled_stone_bricks', 'wall'); g.set(x, 17, z, B('stone_brick_wall'), 'trim')


def windows(g, cond):
    for z in (4, 10, 15):
        for x, side in ((2, 'west'), (23, 'east')):
            pane(g, cond, x, 5, z, 2, 3, side, True); pane(g, cond, x, 11, z, 2, 2, side)
    for x in (5, 12, 19):
        pane(g, cond, x, 11, 2, 2, 2, 'north')
    pane(g, cond, 21, 5, 2, 1, 2, 'north', True)
    for x in (3, 22):
        pane(g, cond, x, 5, 19, 1, 3, 'south', True); pane(g, cond, x, 11, 19, 1, 2, 'south')
    for x in (6, 18):
        pane(g, cond, x, 5, 19, 2, 3, 'south', True); pane(g, cond, x, 11, 19, 2, 2, 'south')


def portico(g, cond):
    """Steps, six columns, the BANK frieze and a pediment."""
    base = mix(g.seed + 4, 'polished_andesite', ('andesite', .2))
    g.fill(4, 1, 20, 21, 3, 21, base, 'floor')
    for i, z in enumerate((24, 23, 22)):
        for x in range(6, 20):
            if i: g.fill(x, 1, z, x, i, z, 'stone_bricks', 'floor')
            g.set(x, i + 1, z, stair('stone_brick', 'north'), 'floor')
        for x in (4, 5, 20, 21):
            g.fill(x, 1, z, x, 3 if z < 24 else 1, z, base, 'floor')
    for x in (4, 21):
        g.set(x, 4, 23, B('polished_andesite_slab', type='bottom'), 'trim')
    for x in (5, 20): g.set(x, 4, 23, B('lantern', hanging=False), 'trim')
    # entrance
    g.fill(11, 4, 19, 14, 7, 19, 'smooth_quartz', 'wall')
    g.fill(12, 4, 19, 13, 6, 19, AIR)
    g.door(12, 4, 19, 'north', 'dark_oak', 'left', open=True)
    g.door(13, 4, 19, 'north', 'dark_oak', 'right', open=cond != 'looted')
    if cond == 'looted': g.set(13, 4, 19, AIR); g.set(13, 5, 19, AIR)
    for x in (12, 13): g.set(x, 6, 19, B('iron_bars'), 'glass')
    g.set(12, 7, 19, 'chiseled_quartz_block', 'wall'); g.set(13, 7, 19, 'chiseled_quartz_block', 'wall')
    # columns
    for x in (5, 8, 10, 15, 17, 20):
        g.set(x, 4, 21, 'chiseled_quartz_block', 'wall')
        g.fill(x, 5, 21, x, 8, 21, B('quartz_pillar', axis='y'), 'wall')
        g.set(x, 9, 21, 'chiseled_quartz_block', 'wall')
        for d, f in ((-1, 'east'), (1, 'west')):
            g.set(x + d, 9, 21, stair('quartz', f, 'top'), 'trim')
    # entablature: architrave, frieze with letters, cornice
    g.fill(4, 10, 20, 21, 10, 21, 'smooth_quartz', 'frieze')
    g.fill(4, 11, 21, 21, 15, 21, 'calcite', 'frieze')
    for x in (4, 21): g.fill(x, 11, 20, x, 15, 20, 'calcite', 'frieze')
    x = 5
    for ch in 'BANK':
        for row, bits in enumerate(GLYPHS[ch]):
            for c, bit in enumerate(bits):
                if bit == '1': g.set(x + c, 15 - row, 21, 'polished_blackstone', 'frieze')
        x += len(GLYPHS[ch][0]) + 1
    g.fill(4, 16, 20, 21, 16, 21, 'smooth_quartz', 'frieze')
    for x in range(4, 22): g.set(x, 16, 22, stair('smooth_quartz', 'north', 'top'), 'trim')
    # pediment, one block of rise for two of run
    for i in range(5):
        a, b, y = 4 + 2 * i, 21 - 2 * i, 17 + i
        if a > b: break
        for x in range(a, b + 1):
            edge = x < a + 2 or x > b - 2
            for z in (20, 21):
                if edge:
                    g.set(x, y, z, B('deepslate_tile_slab', type='bottom') if x in (a, b) else B('deepslate_tiles'), 'roof')
                else:
                    g.set(x, y, z, 'calcite', 'frieze')
    for x in (12, 13):
        g.set(x, 18, 21, 'gold_block' if cond != 'burnt' else 'blackstone', 'frieze'); g.set(x, 19, 21, 'chiseled_stone_bricks', 'frieze')
    g.sign(11, 6, 20, 'south', ['FIRST', 'NATIONAL', 'BANK', 'EST. 1894'], 'dark_oak', 'yellow', True)
    g.sign(14, 6, 20, 'south', ['', 'NO CASH', 'VAULT OPEN', ''] if cond != 'burnt' else ['', 'DO NOT ENTER', 'FIRE', ''], 'spruce', 'black')


def dome(g):
    cx, cz, R = 12.5, 10.5, 6.2
    skin = mix(g.seed + 6, 'oxidized_cut_copper', ('weathered_cut_copper', .16), ('oxidized_copper', .08))
    def h(x, z):
        d = math.hypot(x - cx, z - cz)
        return math.sqrt(R * R - d * d) if d <= R else -1
    for x in range(5, 21):
        for z in range(3, 19):
            v = h(x, z)
            if v < 0: continue
            d = math.hypot(x - cx, z - cz)
            if d > R - 1.4:                      # drum
                col = 'iron_bars' if (x + 2 * z) % 4 == 0 else 'smooth_quartz'
                g.set(x, 15, z, 'smooth_quartz', 'wall'); g.set(x, 16, z, col, 'wall')
                g.set(x, 17, z, 'chiseled_stone_bricks', 'wall')
            low = min(h(x + a, z + b) for a, b in DIRS.values())
            top = 17 + int(v)
            for y in range(18 + max(0, int(low)) if low >= 0 else 18, top + 1):
                g.set(x, y, z, skin(x, y, z), 'wall')
            if top > 17: g.set(x, top, z, skin(x, top, z), 'wall')
            if v - int(v) > .45: g.set(x, top + 1, z, B('oxidized_cut_copper_slab', type='bottom'), 'roof')
    for x in (12, 13):
        for z in (10, 11):
            g.fill(x, 24, z, x, 25, z, 'smooth_quartz', 'wall')
            g.set(x, 26, z, B('oxidized_cut_copper_slab', type='bottom'), 'roof')
    g.set(12, 26, 10, 'oxidized_copper', 'wall'); g.set(12, 27, 10, B('lightning_rod', facing='up', powered=False), 'trim')


def ground_floor(g, cond):
    iw = B('white_terracotta')
    g.fill(3, 4, 8, 22, 8, 8, iw, 'wall')                                    # back-of-house wall
    for x in (10, 19): g.fill(x, 4, 3, x, 8, 7, iw, 'wall')
    # stair hall
    g.fill(7, 4, 8, 8, 6, 8, AIR)
    steps(g, 8, 4, 'west', 4, 6, 'dark_oak', width=2, fill=B('dark_oak_planks'))
    g.furn(3, 4, 7, B('barrel', facing='up', open=False)); g.furn(4, 4, 7, 'composter')
    # vault: two blocks of steel in front, a lining all round, a round-headed door standing open
    steel = mix(g.seed + 8, 'iron_block', ('polished_deepslate', .3))
    g.fill(10, 4, 7, 19, 8, 8, steel, 'vault')
    for x in (10, 19): g.fill(x, 4, 3, x, 8, 6, steel, 'vault')
    g.fill(10, 4, 2, 19, 8, 2, steel, 'vault')
    g.fill(11, 8, 3, 18, 8, 6, 'polished_deepslate', 'vault')
    for x in range(11, 15):
        for y in range(4, 8):
            if x in (11, 14) or y == 7: g.set(x, y, 8, 'polished_blackstone_bricks', 'vault')
    g.fill(12, 4, 7, 13, 6, 8, AIR)
    g.fill(14, 4, 9, 14, 6, 10, 'iron_block', 'vault')                       # the door, swung out
    for y, z in ((5, 9), (5, 10), (4, 10), (6, 10)):
        g.set(13, y, z, B('polished_blackstone_button', face='wall', facing='west', powered=False), 'vault')
    for x in range(11, 19):                                                  # deposit boxes
        for y in range(4, 7):
            r = g.rng.random()
            g.furn(x, y, 3, B('barrel', facing='south', open=r < .2) if r < .5 else B('iron_block') if r < .75 else B('chiseled_bookshelf', facing='south'))
    for x in (11, 12): g.furn(x, 4, 4, 'alekseyshordes:prize_iron_block')
    g.furn(18, 4, 6, 'raw_gold_block'); g.furn(18, 5, 6, B('light_weighted_pressure_plate', power=0))
    if cond != 'looted': g.furn(18, 4, 5, 'alekseyshordes:prize_gold_block')
    for x, z in ((12, 5), (15, 4), (16, 6), (13, 4), (15, 5)):
        g.set(x, 4, z, B('light_weighted_pressure_plate', power=0) if (x + z) % 2 else B('green_carpet'), 'mess')
    g.set(14, 7, 4, B('lantern', hanging=True), 'furn')
    # records room
    g.fill(21, 4, 8, 21, 5, 8, AIR)
    g.door(21, 4, 8, 'north', 'iron', open=True)
    for z in (3, 4, 5):
        g.furn(22, 4, z, B('barrel', facing='west', open=False)); g.furn(22, 5, z, 'bookshelf')
    g.furn(20, 4, 3, 'cartography_table')
    # teller line: two counters with grilles, a gate in the middle, passages at both ends
    for x in list(range(5, 11)) + list(range(15, 17)) + list(range(19, 21)):
        g.furn(x, 4, 11, 'dark_oak_planks')
        g.furn(x, 5, 11, B('iron_bars') if x % 3 else B('dark_oak_slab', type='bottom'))
    g.furn(11, 4, 11, B('dark_oak_fence_gate', facing='north', open=True, in_wall=False, powered=False))
    for x in (6, 9, 16): g.seat(x, 4, 10, 'south', 'spruce')
    for x in (5, 8): g.furn(x, 4, 9, B('barrel', facing='south', open=True))
    # hall: columns under the gallery, writing desks, benches, rope posts
    for x in (10, 15):
        for z in (12, 17):
            g.set(x, 4, z, 'chiseled_quartz_block', 'wall'); g.fill(x, 5, z, x, 8, z, B('quartz_pillar', axis='y'), 'wall')
    for z in (14, 15, 16):
        g.seat(3, 4, z, 'east', 'dark_oak'); g.seat(22, 4, z, 'west', 'dark_oak')
    for x in (6, 19):
        g.furn(x, 4, 15, B('dark_oak_slab', type='top')); g.furn(x + 1 if x < 12 else x - 1, 4, 15, B('dark_oak_slab', type='top'))
    for x in (8, 17):
        for z in (13, 14): g.furn(x, 4, z, B('dark_oak_fence'))
    g.rug(12, 4, 13, 13, 18, 'red')
    for x in (6, 19): g.set(x, 8, 14, B('lantern', hanging=True), 'furn')


def upper_floor(g, cond):
    iw = B('white_terracotta'); wd = 'dark_oak_planks'
    def wall(x0, z0, x1, z1):
        g.fill(x0, 10, z0, x1, 10, z1, wd, 'wall'); g.fill(x0, 11, z0, x1, 13, z1, iw, 'wall')
    wall(3, 7, 22, 7); wall(10, 3, 10, 6)
    wall(9, 11, 9, 18); wall(16, 11, 16, 18); wall(3, 11, 8, 11); wall(17, 11, 22, 11)
    for x in (5, 6, 14, 15): g.fill(x, 10, 7, x, 12, 7, AIR)
    for x, hinge in ((6, 'left'), (19, 'right')): g.door(x, 10, 11, 'south', 'spruce', hinge, open=True)
    # atrium over the hall, railed, with a chandelier
    g.fill(11, 10, 12, 14, 10, 17, B('dark_oak_fence'), 'trim')     # a walkway stays on both sides
    g.fill(12, 10, 13, 13, 10, 16, AIR); g.fill(12, 9, 13, 13, 9, 16, AIR)
    for x in (12, 13):
        for z in (14, 15):
            g.fill(x, 11, z, x, 13, z, B('chain', axis='y'), 'trim') if (x + z) % 2 == 0 else None
            g.set(x, 10, z, B('lantern', hanging=True), 'trim') if (x + z) % 2 == 0 else None
    for x in range(4, 9): g.furn(x, 10, 5, B('dark_oak_fence'))
    # board room
    for x in range(13, 20): g.furn(x, 10, 4, B('dark_oak_slab', type='top'))
    for x in (13, 15, 17, 19): g.seat(x, 10, 3, 'south', 'spruce')
    g.books(22, 10, 3, 'west', 3, 3)
    # manager (west) and accounts (east)
    for x0, f in ((3, 'east'), (22, 'west')):
        d = 1 if x0 == 3 else -1
        for z in (14, 15): g.furn(x0 + 2 * d, 10, z, B('dark_oak_slab', type='top'))
        g.furn(x0 + 2 * d, 11, 14, B('candle', candles=2, lit=False, waterlogged=False))
        g.seat(x0 + d, 10, 15, f, 'mangrove')
        g.books(x0, 10, 12 if x0 == 3 else 13, f, 2, 3)
        g.furn(x0, 10, 18, B('barrel', facing=f, open=False))
    g.rug(5, 10, 13, 7, 17, 'green'); g.rug(18, 10, 13, 20, 17, 'brown')
    g.set(5, 13, 15, B('lantern', hanging=True), 'furn'); g.set(19, 13, 15, B('lantern', hanging=True), 'furn')


def street(g, cond):
    g.ground()
    for x in range(26):
        for z in range(20, 25): g.set(x, 0, z, *sidewalk(g, x, z, .8))
        g.set(x, 0, 25, *asphalt(g, x, 25))
    for x in (1, 24):
        g.fill(x, 1, 24, x, 3, 24, B('cobblestone_wall'), 'fence')
        if cond != 'collapsed' or x == 1: g.set(x, 4, 24, B('lantern', hanging=False), 'fence')


def decay(g, cond, seed):
    for x0, y, z0, x1, z1 in ((3, 4, 12, 22, 18), (3, 4, 9, 22, 10), (3, 10, 8, 22, 10), (3, 10, 12, 8, 18), (17, 10, 12, 22, 18), (11, 10, 3, 22, 6)):
        litter(g, x0, y, z0, x1, z1, .07 if cond != 'collapsed' else .14)
    papers = [B('white_carpet'), B('light_gray_carpet'), B('green_carpet')]
    if cond != 'burnt': litter(g, 3, 4, 9, 22, 18, .07, papers)
    if cond == 'looted':
        hole(g, 24, 7, 12, 2.8, floor_y=3)
        g.blood(12, 4, 17, 9); g.body(7, 4, 13); g.body(18, 4, 9)
        for x, z in ((2, 22), (3, 23), (23, 23)): g.set(x, 1, z, B('barrel', facing='east', open=True), 'mess')
        litter(g, 4, 1, 20, 22, 25, .08, papers)
        vines(g, .28)
    elif cond == 'overgrown':
        hole(g, 3, 15, 3, 3.5, floor_y=3, edge=B('mossy_stone_bricks'))
        for p, role in list(g.role.items()):
            if role in ('wall', 'floor') and nm(g.cells[p]) in ('stone_bricks', 'cracked_stone_bricks') and g.rng.random() < .3:
                g.set(*p, 'mossy_stone_bricks', role)
        vines(g, .55, minrun=3)
        moss(g, .8)
        for x, z, y in ((4, 5, 15), (19, 4, 15), (21, 15, 15), (5, 17, 15), (2, 9, 17)):
            for a in range(-1, 2):
                for b in range(-1, 2):
                    if g.empty(x + a, y, z + b) and g.rng.random() < .7: g.bush(x + a, z + b, y, 'azalea' if a else 'oak')
        g.tree(1, 22, 7, 2, 'oak'); g.tree(24, 21, 5, 1, 'birch')
        for x, z in ((4, 17), (5, 18), (22, 9), (3, 9)): g.bush(x, z, 4)
        for x in range(4, 22):
            for z in range(20, 25):
                y = next((v for v in range(1, 6) if g.empty(x, v, z)), None)
                if y and g.rng.random() < .16 and x not in (12, 13): g.set(x, y, z, B('moss_carpet'), 'plant')
        g.plants(.45)
    elif cond == 'burnt':
        burn(g, 4, 9, 16, 10); burn(g, 22, 15, 5, 10); burn(g, 13, 22, 10, 6); burn(g, 12, 6, 14, 7)
        hole(g, 6, 14, 17, 3.5, floor_y=9)
        litter(g, 3, 4, 12, 22, 18, .1, [B('gray_carpet'), B('black_carpet'), B('blackstone_slab', type='bottom')])
        litter(g, 1, 1, 20, 24, 25, .07, [B('gray_carpet'), B('black_carpet')])
        g.body(16, 4, 14)
    else:
        hole(g, 24, 15, 20, 8.5, floor_y=3, edge=B('cobblestone'))
        hole(g, 16, 22, 9, 4.8, floor_y=14)
        hole(g, 1, 13, 2, 5, floor_y=3, edge=B('cracked_stone_bricks'))
        for cx, cz, R in ((22.5, 23, 3.2), (1, 4, 2.5)):
            for x in range(26):
                for z in range(26):
                    top = int((1 - math.hypot(x - cx, z - cz) / R) * 4 + g.rng.random())
                    for y in range(1, top + 1):
                        if g.empty(x, y, z): g.set(x, y, z, g.pick('stone_bricks', 'cobblestone', 'andesite', 'calcite', 'bricks'), 'mess')
        vines(g, .25)
    # keep the way from the street to the vault open
    for x in (12, 13):
        for z in range(9, 25):
            y = 4 if z <= 21 else 25 - z + 1
            for yy in (y, y + 1):
                if g.role.get((x, yy, z)) in ('mess', 'plant', 'tree'): g.set(x, yy, z, AIR)


def bank(cond='looted', seed=1):
    g = Grid(26, 30, 26, seed)
    street(g, cond)
    shell_(g, seed)
    windows(g, cond)
    dome(g)
    ground_floor(g, cond)
    upper_floor(g, cond)
    portico(g, cond)
    rooms = [(3, 4, 12, 22, 18), (3, 4, 9, 22, 10), (11, 4, 3, 18, 6), (20, 4, 3, 22, 7), (3, 4, 3, 9, 7),
             (3, 10, 12, 8, 18), (10, 10, 8, 15, 18), (17, 10, 12, 22, 18), (11, 10, 3, 22, 6)]
    g.rooms = list(rooms)                      # set before decay so vines stay outdoors
    crate_at = [(17, 4, 5, 'weapons'), (21, 4, 6, 'utility'), (3, 10, 16, 'medical'), (4, 4, 9, 'food')]
    for x, y, z, k in crate_at: g.crate(x, y, z, k)
    decay(g, cond, seed)
    for x, y, z, k in crate_at:                # nothing may bury a crate
        if g.role.get((x, y + 1, z)) in ('mess', 'plant'): g.set(x, y + 1, z, AIR)
    drop_loose(g)
    g.connect()
    seen = reach(g)                             # a room whose floor fell away no longer counts
    def walkable(r):
        air = [(x, r[1], z) in seen for x in range(r[0], r[3] + 1) for z in range(r[2], r[4] + 1) if g.empty(x, r[1], z)]
        return bool(air) and sum(air) >= .5 * len(air)
    g.rooms = [r for r in rooms if walkable(r)]
    return g
