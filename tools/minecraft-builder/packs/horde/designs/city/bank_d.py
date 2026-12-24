from towers import *


def bank(cond='looted', seed=1):
    g = Grid(26, 26, 26, seed)
    r = g.rng
    g.ground()
    for x in range(26):
        for z in (24, 25):
            b, role = sidewalk(g, x, z)
            g.set(x, 0, z, b, role)
    wall = mix(seed, 'smooth_sandstone', ('cut_sandstone', .14), ('sandstone', .08))
    base = mix(seed + 1, 'stone_bricks', ('cracked_stone_bricks', .15), ('mossy_stone_bricks', .08))
    trim = B('smooth_quartz')
    pil = B('quartz_bricks')

    def stair(mat, f, half='bottom'):
        return B(mat + '_stairs', facing=f, half=half, shape='straight')

    # ---- body: plinth, two storeys, roof slab
    x0, z0, x1, z1 = 3, 2, 22, 17
    g.fill(x0, 1, z0, x1, 2, z1, base, 'wall')
    g.fill(x0 + 1, 2, z0 + 1, x1 - 1, 2, z1 - 1, lambda x, y, z: B('polished_andesite' if (x + z) % 2 else 'polished_diorite'), 'floor')
    g.walls(x0, 3, z0, x1, 11, z1, wall)
    g.fill(x0 + 1, 7, z0 + 1, x1 - 1, 7, z1 - 1, 'dark_oak_planks', 'floor')
    g.walls(x0, 7, z0, x1, 7, z1, trim, 'wall')
    g.fill(x0, 12, z0, x1, 12, z1, 'smooth_stone', 'ceil')
    # cornice, parapet
    for x in range(x0 - 1, x1 + 2):
        g.set(x, 12, z0 - 1, stair('quartz', 'south', 'top'), 'trim')
        g.set(x, 12, z1 + 1, stair('quartz', 'north', 'top'), 'trim')
    for z in range(z0, z1 + 1):
        g.set(x0 - 1, 12, z, stair('quartz', 'east', 'top'), 'trim')
        g.set(x1 + 1, 12, z, stair('quartz', 'west', 'top'), 'trim')
    g.walls(x0, 13, z0, x1, 13, z1, base)
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            if x in (x0, x1) or z in (z0, z1):
                corner = x in (x0, x1) and z in (z0, z1)
                if corner:
                    g.fill(x, 14, z, x, 15, z, pil, 'wall')
                    g.set(x, 16, z, B('stone_brick_wall'), 'trim')
                elif (x + z) % 2:
                    g.set(x, 14, z, B('stone_brick_slab', type='bottom'), 'trim')
    # pilasters for relief
    for z in (z0, 7, 12, z1):
        for x in (x0 - 1, x1 + 1):
            g.fill(x, 1, z, x, 2, z, base, 'wall')
            g.fill(x, 3, z, x, 11, z, pil, 'wall')

    # ---- windows
    def state():
        bad = {'looted': .6, 'overgrown': .45, 'burnt': .85, 'collapsed': .75}[cond]
        v = r.random()
        return 'broken' if v < bad else 'boarded' if v < bad + .1 else 'ok'

    for z in (4, 9, 14):
        for x, side in ((x0, 'west'), (x1, 'east')):
            if not (side == 'east' and z == 4):
                g.window(x, 4, z, 1 if z == 4 else 2, 3, side, state(), head=B('smooth_stone_slab', type='bottom'))
            g.window(x, 9, z, 2, 2, side, state())
    for x in (5, 9, 12):
        g.window(x, 9, z0, 2, 2, 'north', state())
        g.window(x, 4, z0, 2, 2, 'north', 'bars')
    for x, w in ((6, 2), (10, 1), (15, 1), (18, 2)):
        g.window(x, 4, z1, w, 3, 'south', state())
        g.window(x, 9, z1, w, 2, 'south', state())
    g.window(12, 9, z1, 2, 2, 'south', state())

    # ---- portico, steps, columns, pediment
    g.fill(4, 1, 18, 21, 2, 20, base, 'floor')
    for x in range(4, 22):
        g.set(x, 2, 21, stair('stone_brick', 'north'), 'floor')
        g.set(x, 1, 21, base(x, 1, 21), 'floor')
        g.set(x, 1, 22, stair('stone_brick', 'north'), 'floor')
    for x in (3, 22):
        g.fill(x, 1, 18, x, 2, 22, base, 'wall')
        g.set(x, 3, 22, B('chiseled_stone_bricks'), 'trim')
        g.set(x, 4, 22, B('lantern', hanging=False), 'trim')
    for x in (5, 9, 16, 20):
        g.set(x, 3, 20, B('chiseled_quartz_block'), 'wall')
        g.fill(x, 4, 20, x, 9, 20, B('quartz_pillar', axis='y'), 'wall')
        g.set(x, 10, 20, B('chiseled_quartz_block'), 'wall')
        for d, f in ((-1, 'east'), (1, 'west')):
            g.set(x + d, 10, 20, stair('quartz', f, 'top'), 'trim')
    g.fill(4, 11, 18, 21, 11, 20, trim, 'roof')
    g.fill(4, 12, 18, 21, 12, 20, 'quartz_bricks', 'roof')
    for i in range(5):
        a, b = 4 + 2 * i, 21 - 2 * i
        y = 13 + i
        g.fill(a, y, 19, b, y, 19, wall, 'wall')
        g.fill(a, y, 20, b, y, 20, wall, 'wall')
        for k, x in enumerate((a, a + 1)):
            g.set(x, y, 20, stair('deepslate_tile', 'east') if k == 0 else B('deepslate_tiles'), 'roof')
        for k, x in enumerate((b, b - 1)):
            g.set(x, y, 20, stair('deepslate_tile', 'west') if k == 0 else B('deepslate_tiles'), 'roof')
    g.set(12, 15, 20, B('gold_block'), 'trim')
    g.set(13, 15, 20, B('gold_block'), 'trim')
    for x, lines in ((11, ['', 'FIRST', '', '']), (12, ['', 'NATIONAL', '', '']), (13, ['', 'BANK', '', '']), (14, ['', 'EST. 1887', '', ''])):
        g.sign(x, 11, 21, 'south', lines, 'dark_oak', 'yellow', True)

    # ---- copper dome on a drum
    cx, cz = 12.5, 9.5
    for x in range(6, 20):
        for z in range(3, 17):
            d = math.dist((x, z), (cx, cz))
            if 4.2 < d <= 5.4:
                g.set(x, 13, z, pil, 'wall')
                g.set(x, 14, z, B('glass_pane') if (x + z) % 3 == 0 else pil, 'wall')
            for y in range(15, 21):
                e = math.dist((x, y - 15, z), (cx, 0, cz))
                if 4.1 < e <= 5.4:
                    g.set(x, y, z, B('oxidized_cut_copper' if r.random() < .75 else 'weathered_cut_copper'), 'roof')
    for x in (12, 13):
        for z in (9, 10):
            g.set(x, 21, z, B('oxidized_copper'), 'roof')
    g.set(12, 22, 9, B('lightning_rod', facing='up'), 'trim')

    # ---- front doors
    for x in (12, 13):
        g.fill(x, 3, z1, x, 5, z1, AIR)
        g.door(x, 3, z1, 'north', 'dark_oak', 'left' if x == 12 else 'right', open=True)
        g.set(x, 5, z1, B('glass_pane'), 'glass')
    for x in (11, 14):
        g.fill(x, 3, 18, x, 5, 18, pil, 'trim')
    g.fill(11, 6, 18, 14, 6, 18, B('smooth_quartz_slab', type='bottom'), 'trim')

    # ---- teller hall
    for x in range(6, 14):
        if x >= 12:
            continue
        g.furn(x, 3, 9, B('dark_oak_planks'))
        g.furn(x, 4, 9, B('iron_bars') if x % 3 else B('smooth_quartz_slab', type='bottom'))
    for x in (7, 10):
        g.seat(x, 3, 8, 'south', 'spruce')
    for z in (12, 15):
        g.fill(10, 3, z, 10, 6, z, pil, 'wall')
        g.fill(17, 3, z, 17, 6, z, pil, 'wall')
    for x in (19, 20):
        g.seat(x, 3, 16, 'north', 'dark_oak')
    g.table(8, 3, 15, 'dark_oak')
    g.table(14, 3, 13, 'dark_oak')
    g.rug(12, 3, 11, 13, 16, 'red')
    for z in (3, 4, 5):
        g.furn(13, 3, z, B('barrel', facing='west', open=False))
    g.furn(6, 3, 3, B('chiseled_bookshelf', facing='south'))
    g.furn(7, 3, 3, B('bookshelf'))

    # ---- vault: thick walls, round-cornered frame, door swung open
    steel = B('polished_deepslate')
    g.fill(14, 3, 3, 14, 6, 9, steel, 'wall')
    g.fill(15, 3, 9, 21, 6, 9, steel, 'wall')
    g.fill(16, 3, 9, 19, 6, 9, 'iron_block', 'wall')
    g.fill(17, 3, 9, 18, 5, 9, AIR)
    g.fill(19, 3, 10, 19, 5, 11, 'iron_block', 'wall')
    g.set(18, 4, 11, B('polished_blackstone_button', face='wall', facing='west', powered=False), 'trim')
    g.set(18, 4, 10, B('lever', face='wall', facing='west', powered=False), 'trim')
    for z in range(3, 9):
        for y in (3, 4, 5):
            g.furn(21, y, z, B('barrel', facing='west', open=r.random() < .4))
    g.furn(15, 3, 3, B('alekseyshordes:prize_gold_block'))
    for x in (16, 17): g.furn(x, 3, 3, B('alekseyshordes:prize_iron_block'))
    g.furn(15, 4, 3, B('gold_block'))

    # ---- stairs
    steps(g, 4, 12, 'north', 3, 5, 'spruce', width=2)
    g.fill(6, 8, 8, 6, 8, 12, 'iron_bars', 'trim')

    # ---- offices upstairs
    iw = B('white_terracotta')
    g.fill(8, 8, 3, 8, 11, 16, iw, 'wall')
    g.fill(9, 8, 10, 21, 11, 10, iw, 'wall')
    g.fill(15, 8, 11, 15, 11, 16, iw, 'wall')
    for x, z, f in ((8, 5, 'east'), (8, 13, 'east'), (18, 10, 'south')):
        g.fill(x, 8, z, x, 9, z, AIR)
        g.door(x, 8, z, f, 'spruce', open=True)
    for a in (11, 18):
        g.furn(a, 8, 13, B('spruce_slab', type='top'))
        g.furn(a + 1, 8, 13, B('spruce_slab', type='top'))
        g.furn(a, 9, 13, B('candle', candles=2, lit=False))
        g.seat(a + 1, 8, 12, 'south', 'dark_oak')
        g.rug(a - 1, 8, 14, a + 2, 15, 'green' if a == 11 else 'blue')
    for y in (8, 9, 10):
        g.furn(9, y, 16, B('bookshelf'))
        g.furn(21, y, 14, B('bookshelf'))
        for x in (11, 12, 14, 15):
            g.furn(x, y, 3, B('bookshelf') if y < 10 else B('barrel', facing='south', open=False))
    for x in (11, 12, 13, 14):
        g.furn(x, 8, 6, B('spruce_slab', type='top'))

    # ---- crates
    kinds = ['medical', 'food', 'utility']
    r.shuffle(kinds)
    g.crate(19, 3, 4, 'weapons')
    g.crate(8, 3, 3, kinds[0])
    g.crate(9, 8, 11, kinds[1])
    g.crate(20, 8, 4, kinds[2])

    g.rooms = [(6, 3, 10, 21, 16), (6, 3, 3, 13, 8), (15, 3, 3, 21, 8),
               (9, 8, 11, 14, 16), (16, 8, 11, 21, 16), (9, 8, 3, 21, 9), (4, 8, 3, 7, 7)]

    # ---- ruin
    litter(g, 6, 3, 10, 21, 16, .09)
    litter(g, 6, 3, 3, 13, 8, .07)
    litter(g, 9, 8, 3, 21, 9, .08)
    litter(g, 9, 8, 11, 21, 16, .06)
    for x in range(26):
        for z in (23, 24):
            if r.random() < .07 and g.empty(x, 1, z):
                g.set(x, 1, z, B('cobblestone_slab', type='bottom'), 'mess')
    cobwebs(g, 4, 6, 3, 21, 6, 16, .02)
    cobwebs(g, 9, 11, 3, 21, 11, 16, .03)
    if cond == 'looted':
        hole(g, 23, 10, 3, 2.6, floor_y=2)
        g.blood(11, 3, 14, 7)
        g.body(7, 3, 12)
        vines(g, .28)
    elif cond == 'overgrown':
        vines(g, .55, minrun=3)
        moss(g, .7)
        for p, role in list(g.role.items()):
            x, y, z = p
            q = (x, y + 1, z)
            if role in ('roof', 'wall', 'ground') and g.empty(*q) and solid(g.get(*p)) and y >= 11 and r.random() < .12:
                g.set(*q, B('oak_leaves', persistent=True, distance=7, waterlogged=False), 'plant')
        g.tree(1, 21, 6, 2)
        g.tree(24, 19, 7, 2)
        g.plants(.35)
        hole(g, 6, 19, 8, 3, floor_y=2)
    elif cond == 'burnt':
        burn(g, 20, 10, 15, 14)
        burn(g, 4, 8, 4, 8)
        hole(g, 15, 18, 12, 4, floor_y=2)
        vines(g, .1)
    else:
        hole(g, 22, 14, 18, 7, floor_y=2)
        hole(g, 10, 19, 6, 5, floor_y=2)
        hole(g, 2, 13, 2, 4, floor_y=2)
        vines(g, .3)
    drop_loose(g)
    g.connect()
    return g
