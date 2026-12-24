"""Ruined city bank: columned portico with a pediment, copper dome over the teller hall, vault at the back, offices on a gallery."""
from towers import *

GLYPH = {'B': ('110', '101', '110', '101', '110'), 'A': ('010', '101', '111', '101', '101'), 'N': ('110', '101', '101', '101', '101'), 'K': ('101', '101', '110', '101', '101')}
QS = lambda f, half='bottom': B('smooth_quartz_stairs', facing=f, half=half, shape='straight')


def bank(cond='looted', seed=1):
    g = Grid(26, 32, 26, seed); r = g.rng
    for x in range(26):
        for z in range(26): g.set(x, 0, z, *sidewalk(g, x, z, {'overgrown': .55}.get(cond, .68)))
    X0, Z0, X1, Z1 = 2, 1, 23, 17
    stone = mix(seed, 'smooth_sandstone', ('cut_sandstone', .2), ('sandstone', .12), size=5)
    base = mix(seed + 1, 'stone_bricks', ('cracked_stone_bricks', .25), ('mossy_stone_bricks', .15))
    trim, iw = B('smooth_quartz'), B('stripped_dark_oak_wood', axis='y')
    marble = lambda x, y, z: B('polished_diorite') if (x + z) % 2 else B('polished_andesite')
    # ---- body: podium, hall 5 high, offices 4 high, flat roof with parapet
    g.fill(X0, 1, Z0, X1, 2, Z1, base, 'floor'); g.fill(X0 + 1, 2, Z0 + 1, X1 - 1, 2, Z1 - 1, marble, 'floor')
    g.walls(X0, 1, Z0, X1, 3, Z1, base); g.walls(X0, 4, Z0, X1, 12, Z1, stone)
    g.fill(X0 + 1, 3, Z0 + 1, X1 - 1, 12, Z1 - 1, AIR)
    g.fill(X0 + 1, 8, Z0 + 1, X1 - 1, 8, Z1 - 1, 'dark_oak_planks', 'floor')
    g.fill(X0, 13, Z0, X1, 13, Z1, 'stone_bricks', 'roof')
    for x in range(X0 - 1, X1 + 2):                                   # string course, cornice, parapet
        for z in range(Z0 - 1, Z1 + 2):
            side = 'west' if x < X0 else 'east' if x > X1 else 'north' if z < Z0 else 'south' if z > Z1 else None
            if side:
                g.set(x, 8, z, B('smooth_quartz_slab', type='top'), 'trim'); g.set(x, 13, z, QS(opp(side), 'top'), 'trim')
            elif x in (X0, X1) or z in (Z0, Z1):
                post = (z in (1, 7, 12, 17)) if x in (X0, X1) else x in (2, 8, 17, 23)
                g.set(x, 14, z, trim if post else B('diorite_wall'), 'wall'); g.set(x, 15, z, trim if post else B('smooth_quartz_slab', type='bottom'), 'wall')
                if post and x in (X0, X1): g.set(x, 16, z, 'stone_brick_wall', 'trim')

    def pilaster(x, z):
        g.fill(x, 1, z, x, 2, z, 'chiseled_stone_bricks', 'wall'); g.fill(x, 3, z, x, 12, z, B('quartz_pillar', axis='y'), 'wall'); g.set(x, 13, z, trim, 'wall')
    for z in (1, 7, 12, 17): pilaster(1, z); pilaster(24, z)
    for x in (2, 8, 17, 23): pilaster(x, 0)
    for x in (2, 23, 5, 8, 17, 20): pilaster(x, 18)
    share = {'looted': .45, 'burnt': .75, 'collapsed': .65}.get(cond, .4)
    def windows(x, z, w, side, low=True):
        for y, h in ((4, 3), (10, 2)):
            if y == 10 or low: g.window(x, y, z, w, h, side, win(g, cond, share), sill='stone_brick_stairs', head=B('smooth_quartz_slab', type='bottom'))
    for z, w in ((3, 3), (9, 2), (14, 2)): windows(X0, z, w, 'west'); windows(X1, z, w, 'east')
    for x, w in ((4, 3), (19, 3)): windows(x, Z0, w, 'north')
    for x in (10, 14): windows(x, Z0, 2, 'north', False)
    for x, w in ((3, 1), (6, 2), (9, 2), (15, 2), (18, 2), (22, 1)): windows(x, Z1, w, 'south')
    g.window(12, 10, Z1, 2, 2, 'south', 'broken')

    # ---- portico: steps, six columns, lettered frieze, pediment
    g.fill(4, 1, 18, 21, 2, 20, base, 'floor'); g.fill(5, 2, 18, 20, 2, 20, marble, 'floor')
    for x in range(5, 21):
        g.set(x, 1, 21, 'stone_bricks', 'floor')
        for y, z in ((2, 21), (1, 22)): g.set(x, y, z, B('stone_brick_stairs', facing='north', half='bottom', shape='straight'), 'floor')
    for x in (4, 21):
        g.fill(x, 1, 21, x, 2, 22, base, 'wall'); g.set(x, 3, 22, 'chiseled_stone_bricks', 'trim'); g.set(x, 4, 22, 'polished_andesite', 'trim'); g.set(x, 5, 22, B('lantern', hanging=False), 'trim')
    for x in (5, 8, 11, 14, 17, 20):
        g.fill(x, 3, 20, x, 11, 20, B('quartz_pillar', axis='y'), 'wall'); g.set(x, 3, 20, 'chiseled_quartz_block', 'wall'); g.set(x, 11, 20, 'chiseled_quartz_block', 'wall')
        for f in ('west', 'east', 'south'):
            a, b = x + DIRS[f][0], 20 + DIRS[f][1]
            if x + DIRS[f][0] > 3: g.set(a, 11, b, QS(opp(f), 'top'), 'trim')
    g.fill(4, 12, 18, 21, 12, 20, trim, 'wall'); g.fill(4, 13, 18, 21, 17, 20, stone, 'wall'); g.fill(5, 13, 18, 20, 17, 19, AIR); g.fill(4, 18, 18, 21, 18, 20, trim, 'wall')
    g.fill(5, 13, 20, 20, 17, 20, 'deepslate_tiles', 'wall')
    for i, ch in enumerate('BANK'):
        for k, row in enumerate(GLYPH[ch]):
            for c, bit in enumerate(row):
                if bit == '1': g.set(5 + i * 4 + c, 17 - k, 21, 'gold_block' if r.random() > .06 else 'raw_gold_block', 'trim')
    for x in range(3, 23): g.set(x, 18, 21, QS('north', 'top'), 'trim')
    g.roof(3, 18, 22, 21, 19, 'z', 1); g.build_roof('stone_brick', wall=B('smooth_sandstone'), footprint=[(4, 18, 21, 20, 18)])
    for x in (12, 13): g.set(x, 20, 21, 'gold_block' if x == 12 else 'raw_gold_block', 'trim')

    # ---- dome on a drum, open to the hall
    cx, cz, R = 12.5, 11.5, 5.7
    cop = mix(seed + 4, 'oxidized_cut_copper', ('weathered_cut_copper', .25), ('oxidized_copper', .2))
    for x in range(6, 20):
        for z in range(5, 19):
            d = math.hypot(x - cx, z - cz)
            if d < 4.7: g.set(x, 13, z, AIR)
            if 4.7 <= d < R:
                slot = (abs(x - cx) in (.5, 2.5) or abs(z - cz) in (.5, 2.5))
                for y in range(14, 19): g.set(x, y, z, B('glass_pane') if slot and 15 <= y <= 17 and r.random() > share else AIR if slot and 15 <= y <= 17 else trim if y == 18 else stone(x, y, z), 'glass' if slot and 15 <= y <= 17 else 'roof')
            for y in range(19, 26):
                q = math.dist((x, y, z), (cx, 18.6, cz))
                if R - 1.15 <= q < R: g.set(x, y, z, cop(x, y, z), 'roof')
    for x in (12, 13):
        for z in (11, 12): g.set(x, 24, z, 'smooth_quartz', 'roof'); g.set(x, 25, z, B('oxidized_cut_copper_slab', type='bottom'), 'roof')
    g.set(12, 25, 11, 'gold_block', 'roof'); g.fill(12, 26, 11, 12, 27, 11, B('lightning_rod', facing='up', powered=False, waterlogged=False), 'trim')
    g.fill(12, 15, 11, 12, 23, 11, B('chain', axis='y'), 'trim'); g.set(12, 14, 11, 'chiseled_quartz_block', 'trim')
    for f in RING: g.set(12 + DIRS[f][0], 14, 11 + DIRS[f][1], B('dark_oak_fence'), 'trim'); g.set(12 + DIRS[f][0], 13, 11 + DIRS[f][1], B('lantern', hanging=True), 'trim')

    # ---- ground floor
    g.fill(3, 3, 7, 22, 7, 7, iw, 'wall')
    g.fill(8, 2, 2, 17, 7, 8, 'iron_block', 'vault'); g.fill(9, 3, 3, 16, 6, 6, AIR)
    for x in range(8, 18):
        for y in range(3, 8):
            if x in (8, 17) or y == 7 or x in (11, 14): g.set(x, y, 8, 'polished_deepslate', 'vault')
    g.fill(12, 3, 7, 13, 5, 8, AIR)                                    # doorway two blocks deep
    g.fill(11, 3, 9, 11, 5, 10, 'iron_block', 'vault'); g.set(11, 4, 9, 'chiseled_copper', 'vault')
    for z in (9, 10): g.set(12, 4, z, B('iron_trapdoor', facing='east', half='bottom', open=True, powered=False), 'vault')
    for x in (9, 16):                                                  # deposit boxes, gold left behind
        for z in range(3, 7):
            for y in range(3, 6): g.set(x, y, z, B('barrel', facing='east' if x == 9 else 'west', open=r.random() < .4) if r.random() < .8 else B('chiseled_bookshelf', facing='east' if x == 9 else 'west'), 'vault')
    for x in range(10, 16):
        if x not in (12, 13): g.set(x, 3, 3, B('smooth_stone_slab', type='top'), 'vault')
    g.set(10, 4, 3, B('light_weighted_pressure_plate', power=0), 'vault'); g.set(14, 4, 3, 'alekseyshordes:prize_gold_block', 'vault')
    g.set(10, 3, 4, 'alekseyshordes:prize_iron_block', 'vault')
    g.crate(15, 3, 4, 'weapons')
    g.door(5, 3, 7, 'north', 'dark_oak', open=True); g.door(19, 3, 7, 'north', 'dark_oak', open=True)
    room(g, 'study', 3, 3, 2, 7, 6); room(g, 'storage', 18, 3, 2, 22, 6)
    for x in (8, 17): g.fill(x, 3, 15, x, 7, 15, B('quartz_pillar', axis='y'), 'wall')
    for x in range(5, 18):                                             # teller counter with grilles
        gap = x in (9, 10)
        if gap: continue
        g.furn(x, 3, 12, 'dark_oak_planks' if x % 3 else 'smooth_quartz')
        g.furn(x, 4, 12, B('iron_bars') if x % 3 == 0 else B('dark_oak_slab', type='bottom'))
        if x % 3 == 0: g.furn(x, 5, 12, B('iron_bars'))
        elif x % 3 == 1 and x != 13: g.seat(x, 3, 11, 'south', 'spruce')
    for x, z in ((6, 14), (15, 14), (6, 15), (15, 15)):
        if r.random() < .8: g.furn(x, 3, z, B('andesite_wall'))
    for x in (12, 13):
        for z in range(13, 17):
            if r.random() > .15: g.furn(x, 3, z, B('red_carpet'))
    g.sofa(4, 3, 14, 'east', 2, 'red_nether_brick', 'dark_oak')
    for x, h in ((12, 'left'), (13, 'right')): g.door(x, 3, Z1, 'north', 'dark_oak', h, True)
    g.fill(12, 5, Z1, 13, 6, Z1, 'glass_pane', 'glass')
    for x, y in ((11, 3), (11, 4), (11, 5), (11, 6), (14, 3), (14, 4), (14, 5), (14, 6), (12, 7), (13, 7), (11, 7), (14, 7)): g.set(x, y, 18, 'polished_deepslate', 'wall')
    g.sign(11, 5, 19, 'south', ['FIRST CITY', 'BANK', 'est. 1891'], 'dark_oak', 'yellow', True)
    g.sign(14, 5, 19, 'south', ['CLOSED', 'no cash left', 'go home'], 'dark_oak', 'white')

    # ---- offices round the gallery
    g.fill(3, 9, 7, 22, 12, 7, iw, 'wall')
    g.fill(8, 9, 2, 8, 12, 16, iw, 'wall'); g.fill(17, 9, 2, 17, 12, 7, iw, 'wall'); g.fill(3, 9, 12, 7, 12, 12, iw, 'wall')
    for x in range(10, 16):
        for z in range(9, 15):
            if x in (10, 15) or z in (9, 14): g.set(x, 9, z, B('dark_oak_fence'), 'trim'); g.set(x, 8, z, trim, 'floor')
            else: g.set(x, 8, z, AIR)
    steps(g, 21, 15, 'north', 3, 6, 'stone_brick', 2)
    g.fill(21, 8, 14, 22, 8, 14, AIR)
    for z in range(10, 16): g.set(20, 9, z, B('dark_oak_fence'), 'stair')
    for x in (21, 22): g.set(x, 9, 15, B('dark_oak_fence'), 'stair')
    g.door(4, 9, 7, 'north', 'spruce', open=True); g.door(8, 9, 10, 'west', 'spruce', open=True); g.door(8, 9, 15, 'west', 'spruce', open=True)
    for x, h in ((12, 'left'), (13, 'right')): g.door(x, 9, 7, 'north', 'dark_oak', h, True)
    g.door(19, 9, 7, 'north', 'spruce', open=True)
    offices = [(3, 9, 2, 7, 6), (3, 9, 8, 7, 11), (3, 9, 13, 7, 16), (9, 9, 2, 16, 6), (18, 9, 2, 22, 6)]
    for o, k in zip(offices, ('storage', 'study', 'study', 'dining', 'lounge')): room(g, k, *o)
    rooms = [(3, 3, 9, 20, 16), (9, 3, 3, 16, 6), (3, 3, 2, 7, 6), (18, 3, 2, 22, 6)] + offices

    # ---- ruin: the stairs and the vault survive
    for p in list(g.cells):
        if 20 <= p[0] <= 22 and 9 <= p[2] <= 15 and 2 <= p[1] <= 8 and p in g.role: g.role[p] = 'stair'
        if p[1] <= 2 and g.role.get(p) == 'floor': g.role[p] = 'podium'
    if cond == 'looted':
        hole(g, 2, 11, 14, 2.7); hole(g, 16, 21, 14, 2.6); hole(g, 21, 18, 20, 2.2)
    elif cond == 'overgrown':
        m = B('mossy_cobblestone'); hole(g, 9, 21, 9, 3.4, edge=m); hole(g, 23, 12, 4, 3, edge=m); hole(g, 4, 18, 20, 2.4, edge=m)
    elif cond == 'burnt':
        burn(g, 6, 11, 13, 9.5); burn(g, 13, 21, 11, 6.5); hole(g, 3, 13, 14, 3.8); hole(g, 12, 23, 10, 3.6)
    else:
        hole(g, 3, 13, 15, 6.3); hole(g, 6, 18, 20, 4.6); hole(g, 10, 22, 12, 5); g.fill(5, 3, 20, 5, 6 + r.randrange(3), 20, B('quartz_pillar', axis='y'), 'wall')
        for x in range(4, 9): g.set(x, 1, 23, B('quartz_pillar', axis='x'), 'mess')       # a fallen column
    drop_loose(g)
    mats = [B('stone_bricks'), B('cobblestone'), B('sandstone'), B('smooth_quartz_slab', type='bottom'), B('cobblestone_slab', type='bottom'), B('stone_brick_stairs', facing='west', half='bottom', shape='straight')]
    for x, z, s in ((1, 21, 2.6), (24, 20, 2)) + (((2, 20, 3.8), (6, 23, 2.6)) if cond == 'collapsed' else ()):
        for a in range(26):
            for b in range(18, 26):
                h = s - math.hypot(a - x, b - z) + r.uniform(-.6, .4)
                for y in range(1, int(h) + 1):
                    if g.empty(a, y, b) and solid(g.get(a, y - 1, b)): g.set(a, y, b, r.choice(mats if y + 1 > int(h) else mats[:3]), 'mess')
    g.rooms = usable(g, rooms, cond)
    up = [o for o in offices if o in g.rooms]; low = [o for o in rooms[2:4] if o in g.rooms]
    crates(g, ['medical', 'food', 'utility'][:len(low[:1] + up[-2:])], low[:1] + up[-2:])
    vines(g, {'overgrown': .56, 'burnt': .16}.get(cond, .3)); 
    if cond == 'overgrown':
        moss(g, .6)
        for x, z in ((0, 24), (25, 23), (1, 22), (24, 21)): g.bush(x, z, h=r.randint(1, 2))
        g.tree(23, 21, 6, 2)
    for o in g.rooms:
        if o != rooms[1]: litter(g, *o, .07); cobwebs(g, o[0], o[1], o[2], o[3], o[1] + 3, o[4], .02)
    g.blood(13, 3, 10, 7); g.body(16, 3, 14, 'west')
    g.plants(.9 if cond == 'overgrown' else .4)
    g.connect()
    return g
