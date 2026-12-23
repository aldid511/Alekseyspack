"""Main street: shop interiors, the brick shop unit they sit in, and rows of shops that share walls."""
from townkit import *
from houses import win, path, driveway, CONDS


# ------------------------------------------------------------------------------------------- shop interiors
# (g, x0, z0, x1, z1): interior rectangle, floor at y=0, air from y=1, street side south
STOCK = {'grocery': ['barrel', 'barrel', 'composter', 'hay_block', 'melon', 'pumpkin', 'chiseled_bookshelf', None, None],
         'pharmacy': ['chiseled_bookshelf', 'chiseled_bookshelf', 'barrel', 'white_wool', 'decorated_pot', None, None],
         'hardware': ['barrel', 'crafting_table', 'stonecutter', 'grindstone', 'bricks', 'spruce_planks', 'cut_copper', 'smithing_table', None],
         'general': ['barrel', 'chiseled_bookshelf', 'bookshelf', 'loom', 'decorated_pot', 'red_wool', 'cyan_wool', None, None]}


def stock(g, kind, f):
    k = g.rng.choice(STOCK[kind])
    if k is None: return AIR
    if k == 'barrel': return B(k, facing=f, open=g.rng.random() < .35)
    if k == 'chiseled_bookshelf': return B(k, facing=f, **{f'slot_{i}_occupied': g.rng.random() < .35 for i in range(6)})
    if k in ('stonecutter', 'loom', 'decorated_pot'): return B(k, facing=f)
    if k == 'grindstone': return B(k, face='floor', facing=f)
    if k == 'hay_block': return B(k, axis='y')
    return B(k)


def aisles(g, kind, x0, z0, x1, z1, base='polished_andesite', gap=3):
    """Shelf rows running away from the street; a few have been knocked over."""
    for x in range(x0 + 2, x1 - 0, gap):
        for z in range(z0, z1 + 1):
            if g.rng.random() < .1: continue
            fallen = Noise(g.seed + 3, 2)(x, 0, z) > .78
            if fallen:
                if g.rng.random() < .5: g.furn(x + g.rng.choice((0, 1)), 1, z, B(base + '_slab', type='bottom'))
                continue
            f = 'east' if g.rng.random() < .5 else 'west'
            b = stock(g, kind, f)
            g.furn(x, 1, z, b if nm(b) != 'air' else B(base + '_slab', type='bottom'))
            if nm(b) != 'air' and g.rng.random() < .6:
                g.furn(x, 2, z, stock(g, kind, f))


def checkout(g, x, z, f, mat='smooth_quartz', n=3):
    for i in range(n):
        px, pz = g.at(x, z, f, i)
        g.furn(px, 1, pz, B(mat))
    g.furn(*g_at(g, x, z, f, 0, 2), B('lectern', facing=opp(f), has_book=False, powered=False))


def g_at(g, x, z, f, a, y):
    px, pz = g.at(x, z, f, a)
    return px, y, pz


def grocery(g, x0, z0, x1, z1):
    for x in range(x0, x1 + 1):  # wall of dead fridges
        if g.empty(x, 1, z0) and not (nm(g.get(x, 1, z0 - 1)).endswith('_door') or nm(g.get(x, 1, z0 - 1)) == 'air'):
            g.furn(x, 1, z0, 'white_concrete' if g.rng.random() < .7 else B('blue_ice')); g.furn(x, 2, z0, B('light_blue_stained_glass') if g.rng.random() < .6 else AIR); g.furn(x, 3, z0, B('smooth_quartz_slab', type='bottom'))
    aisles(g, 'grocery', x0, z0 + 3, x1, z1 - 4)
    checkout(g, x0 + 1, z1 - 1, 'south', 'smooth_quartz', 2)
    if x1 - x0 > 8: checkout(g, x1 - 2, z1 - 1, 'south', 'smooth_quartz', 2)


def pharmacy(g, x0, z0, x1, z1):
    for x in range(x0, x1 + 1):
        if x != x0 + 1: g.furn(x, 1, z0 + 3, 'smooth_quartz')
        if g.empty(x, 1, z0) and solid(g.get(x, 1, z0 - 1)):
            for y in (1, 2, 3): g.furn(x, y, z0, stock(g, 'pharmacy', 'south'))
    g.furn(x0 + 3, 2, z0 + 3, B('brewing_stand', has_bottle_0=True, has_bottle_1=False, has_bottle_2=False))
    g.furn(x1 - 1, 2, z0 + 3, B('lectern', facing='north', has_book=True, powered=False))
    aisles(g, 'pharmacy', x0, z0 + 6, x1, z1 - 2, 'smooth_quartz')
    for z in (z1 - 3, z1 - 2, z1 - 1): g.seat(x0, 1, z, 'east', 'warped')


def gunshop(g, x0, z0, x1, z1):
    for x in range(x0, x1 + 1):
        if solid(g.get(x, 1, z0 - 1)) and g.empty(x, 1, z0):
            g.furn(x, 1, z0, B('barrel', facing='south', open=g.rng.random() < .5)); g.furn(x, 2, z0, B('iron_bars')) if g.rng.random() < .6 else None; g.furn(x, 3, z0, B('dark_oak_slab', type='bottom'))
        if x != x1: g.furn(x, 1, z0 + 3, 'dark_oak_planks' if (x - x0) % 3 else B('gray_stained_glass'))
    for z in range(z0 + 4, z1 - 2): g.furn(x0, 1, z, B('gray_stained_glass') if z % 2 else B('dark_oak_planks'))
    g.furn(x0 + 2, 2, z0 + 3, B('grindstone', face='floor', facing='south')); g.furn(x1 - 2, 2, z0 + 3, B('lectern', facing='north', has_book=False, powered=False))
    for z in (z0 + 6, z0 + 8):
        if z < z1 - 1: g.furn(x1 - 2, 1, z, 'target'); g.furn(x1 - 2, 2, z, 'target') if g.rng.random() < .4 else None
    g.furn(x1, 1, z1 - 1, 'fletching_table'); g.furn(x1, 1, z1 - 2, B('damaged_anvil', facing='north'))


def hardware(g, x0, z0, x1, z1):
    for x in range(x0, x1 + 1):
        if solid(g.get(x, 1, z0 - 1)) and g.empty(x, 1, z0):
            for y in (1, 2, 3): g.furn(x, y, z0, stock(g, 'hardware', 'south'))
    for z in range(z0 + 2, z1 - 2, 2): g.furn(x0, 1, z, B(g.rng.choice(['oak_planks', 'spruce_log', 'bricks', 'cut_copper', 'birch_planks']))); g.furn(x0, 2, z, B('chain', axis='y') if g.rng.random() < .4 else AIR)
    aisles(g, 'hardware', x0 + 1, z0 + 3, x1, z1 - 3)
    checkout(g, x1 - 2, z1 - 1, 'south', 'spruce_planks', 2)


def general(g, x0, z0, x1, z1):
    aisles(g, 'general', x0, z0 + 2, x1, z1 - 3); checkout(g, x0 + 1, z1 - 1, 'south', 'birch_planks', 2)
    for z in range(z0 + 1, z1 - 3): g.furn(x0, 1, z, stock(g, 'general', 'east')); g.furn(x0, 2, z, stock(g, 'general', 'east')) if not g.empty(x0, 1, z) else None


def bookshop(g, x0, z0, x1, z1):
    for z in range(z0, z1 - 1):
        for x, f in ((x0, 'east'), (x1, 'west')):
            if g.empty(x, 1, z) and solid(g.get(x + (-1 if x == x0 else 1), 1, z)): g.books(x, 1, z, f, 1, 3)
    for x in range(x0 + 2, x1 - 1, 3):
        for z in range(z0 + 2, z1 - 4): g.books(x, 1, z, 'east', 1, 2) if g.rng.random() < .85 else None
    g.furn((x0 + x1) // 2, 1, z1 - 2, B('lectern', facing='north', has_book=True, powered=False)); g.seat(x0 + 1, 1, z1 - 1, 'east', 'mangrove')


def laundromat(g, x0, z0, x1, z1):
    for z in range(z0 + 1, z1 - 1):
        for x, f in ((x0, 'east'), (x1, 'west')):
            if g.rng.random() < .1: continue
            g.furn(x, 1, z, B('blast_furnace', facing=f, lit=False)); g.furn(x, 2, z, B('blast_furnace', facing=f, lit=False) if x == x1 else B('smooth_quartz_slab', type='bottom'))
    cx = (x0 + x1) // 2
    for z in range(z0 + 3, z1 - 3):
        g.furn(cx, 1, z, B('oak_slab', type='top')); 
        if g.rng.random() < .4: g.furn(cx, 2, z, B(g.rng.choice(['white', 'light_blue', 'red', 'gray']) + '_carpet'))
    g.furn(cx, 1, z0, B('water_cauldron', level=1))


def barber(g, x0, z0, x1, z1):
    for z in range(z0 + 2, z1 - 1, 2):
        g.furn(x0, 1, z, 'smooth_quartz'); g.furn(x0, 2, z, B('light_gray_stained_glass_pane')); g.furn(x0, 3, z, B('light_gray_stained_glass_pane')); g.furn(x0, 1, z + 1, B('smooth_quartz_slab', type='top'))
        g.seat(x0 + 2, 1, z, 'west', 'red_nether_brick')
    for z in range(z0 + 2, z1 - 1): g.seat(x1, 1, z, 'west', 'spruce') if g.rng.random() < .7 else None
    g.furn(x1, 1, z0 + 1, B('cauldron'))


def bar(g, x0, z0, x1, z1):
    for z in range(z0 + 2, z1 - 2):
        g.furn(x0 + 2, 1, z, B('dark_oak_planks') if z % 3 else B('barrel', facing='east', open=False)); 
        if g.rng.random() < .3: g.furn(x0 + 2, 2, z, B('candle', candles=g.rng.randint(1, 3), lit=False, waterlogged=False))
        if z % 2: g.furn(x0 + 3, 1, z, B('spruce_slab', type='bottom'))
        if solid(g.get(x0 - 1, 2, z)):
            g.furn(x0, 1, z, B('barrel', facing='east', open=False)); g.furn(x0, 2, z, g.rng.choice([B('brewing_stand', has_bottle_0=True, has_bottle_1=True, has_bottle_2=False), B('decorated_pot', facing='east'), AIR]))
            g.furn(x0, 3, z, B('dark_oak_slab', type='bottom'))
    if x1 - x0 >= 7:
        for x in (x1 - 2, x1 - 1):  # pool table
            for z in (z0 + 4, z0 + 5, z0 + 6): g.furn(x, 1, z, B('dark_oak_slab', type='top')); g.furn(x, 2, z, B('green_carpet'))
    g.furn(x1, 1, z0, B('jukebox', has_record=False)); g.table(x1 - 1, 1, z1 - 2, 'dark_oak'); g.seat(x1, 1, z1 - 2, 'west', 'dark_oak')


def bank(g, x0, z0, x1, z1):
    zv = z0 + 3
    g.fill(x0, 1, zv, x1, 4, zv, 'white_concrete', 'wall'); g.door((x0 + x1) // 2, 1, zv, 'north', 'iron', open=True)
    for x in range(x0, x1 + 1):
        if g.empty(x, 1, z0) and g.rng.random() < .75: g.furn(x, 1, z0, B('barrel', facing='south', open=g.rng.random() < .6)); g.furn(x, 2, z0, B('barrel', facing='south', open=g.rng.random() < .6))
        if x != x0 + 1: g.furn(x, 1, z0 + 6, 'polished_granite'); g.furn(x, 2, z0 + 6, B('iron_bars')) if x % 3 else None
    for x in (x0 + 2, x1 - 2):
        for z in (z1 - 3, z1 - 1): g.furn(x, 1, z, B('dark_oak_fence'))


def office(g, x0, z0, x1, z1):
    for x in range(x0 + 1, x1, 4):
        for z in range(z0 + 1, z1, 4):
            g.furn(x, 1, z, B('birch_slab', type='top')); g.furn(x + 1, 1, z, B('birch_slab', type='top')); g.furn(x, 2, z, B('gray_stained_glass_pane')); 
            if z + 1 <= z1: g.seat(x, 1, z + 1, 'north', 'polished_andesite')


SHOPS = {  # interior, crate kind, sign, awning colours, floor
    'grocery': (grocery, 'food', ['', "PETE'S", 'GROCERY'], ('dark_prismarine', 'smooth_quartz'), 'smooth_quartz'),
    'pharmacy': (pharmacy, 'medical', ['', 'MAIN ST', 'PHARMACY'], ('red_nether_brick', 'smooth_quartz'), 'white_concrete'),
    'gunshop': (gunshop, 'weapons', ['', 'COLE & SONS', 'GUNS - AMMO'], ('dark_oak', 'spruce'), 'spruce_planks'),
    'hardware': (hardware, 'utility', ['', 'HARLAN', 'HARDWARE'], ('brick', 'brick'), 'polished_andesite'),
    'general': (general, 'utility', ['', 'FIVE & DIME'], ('warped', 'smooth_quartz'), 'birch_planks'),
    'bookshop': (bookshop, 'utility', ['', 'PAGE TURNER', 'BOOKS'], ('mangrove', 'dark_oak'), 'dark_oak_planks'),
    'laundromat': (laundromat, 'utility', ['', 'SPIN CYCLE', 'COIN LAUNDRY'], ('warped', 'warped'), 'polished_diorite'),
    'barber': (barber, 'medical', ['', "SAL'S", 'BARBER SHOP'], ('red_nether_brick', 'smooth_quartz'), 'polished_diorite'),
    'bar': (bar, 'food', ['', 'THE RUSTY', 'ANCHOR'], ('dark_oak', 'dark_oak'), 'dark_oak_planks'),
    'bank': (bank, 'weapons', ['', 'FIRST COUNTY', 'BANK'], (None, None), 'polished_granite'),
    'office': (office, 'utility', ['', 'WARD & PIKE', 'INSURANCE'], ('polished_andesite', 'polished_andesite'), 'gray_wool')}

FACADE = {  # wall, patches, trim
    'brick': ('bricks', [('granite', .10), ('mud_bricks', .10)], 'smooth_stone'), 'dark': ('deepslate_bricks', [('cracked_deepslate_bricks', .2)], 'polished_andesite'),
    'white': ('white_concrete', [('calcite', .15), ('light_gray_concrete', .06)], 'stone_bricks'), 'tan': ('smooth_sandstone', [('cut_sandstone', .18)], 'mud_bricks'),
    'mud': ('mud_bricks', [('packed_mud', .15)], 'smooth_sandstone'), 'stone': ('stone_bricks', [('cracked_stone_bricks', .2), ('andesite', .1)], 'polished_deepslate'),
    'red': ('red_nether_bricks', [('bricks', .2)], 'smooth_quartz'), 'teal': ('waxed_oxidized_cut_copper', [('waxed_weathered_cut_copper', .22)], 'smooth_quartz'),
    'orange': ('terracotta', [('granite', .1), ('packed_mud', .08)], 'smooth_sandstone')}


def awning(g, x0, x1, z, y, a, b, torn=.12):
    for x in range(x0, x1 + 1):
        if g.rng.random() > torn: g.set(x, y, z, B((a if (x - x0) // 1 % 2 else b) + '_stairs', facing='north', half='bottom', shape='straight'), 'trim')


def flat_roof(g, x0, z0, x1, z1, y, wall, trim, cornice=True, gear=True, para=1):
    """Parapet roof with a cornice on the street side, tar and gravel, and dead air conditioners."""
    g.fill(x0, y, z0, x1, y, z1, lambda x, y, z: asphalt(g, x, z, .72)[0] if asphalt(g, x, z, .72)[1] == 'path' else B('moss_block'), 'roof')
    g.walls(x0, y, z0, x1, y + para, z1, wall)
    for x in range(x0, x1 + 1):
        g.set(x, y + para, z1, B(trim), 'wall')
        for z in (z0, z1): g.set(x, y + para + 1, z, B('smooth_stone_slab' if trim != 'smooth_sandstone' else 'smooth_sandstone_slab', type='bottom'), 'trim')
        if cornice: g.set(x, y + para, z1 + 1, B({'smooth_stone': 'stone_brick', 'stone_bricks': 'stone_brick', 'mud_bricks': 'mud_brick'}.get(trim, trim) + '_stairs', facing='north', half='top', shape='straight'), 'trim')
    for z in range(z0, z1 + 1):
        for x in (x0, x1): g.set(x, y + para + 1, z, B('smooth_stone_slab' if trim != 'smooth_sandstone' else 'smooth_sandstone_slab', type='bottom'), 'trim')
    if gear and x1 - x0 > 5:
        ax, az = x0 + 2 + g.rng.randrange(max(1, x1 - x0 - 5)), z0 + 2 + g.rng.randrange(3)
        for a in (0, 1):
            g.set(ax + a, y + 1, az, B('white_concrete') if a else B('blast_furnace', facing='south', lit=False), 'trim'); g.set(ax + a, y + 2, az, B('iron_trapdoor', facing='north', half='bottom', open=False, powered=False), 'trim')
        g.set(x1 - 2, y + 1, z1 - 3, 'hopper', 'trim') if g.rng.random() < .5 else None


def shop(g, kind, x0, z1, w, d, facade='brick', floors=2, cond='looted', sign=None, upstairs='flat'):
    """One shop unit. z1 = its street wall. Ground floor 4 high, upper floors 3 high."""
    fn, crate, text, (aw1, aw2), fl = SHOPS[kind]
    wm, patches, trim = FACADE[facade]
    x1, z0 = x0 + w - 1, z1 - d + 1
    wall = mix(g.seed + x0, wm, *patches)
    g.fill(x0, 0, z0, x1, 0, z1, fl, 'floor'); g.walls(x0, 0, z0, x1, 0, z1, 'stone_bricks')
    g.walls(x0, 1, z0, x1, 5, z1, wall); g.fill(x0 + 1, 1, z0 + 1, x1 - 1, 4, z1 - 1, AIR)
    g.fill(x0 + 1, 5, z0 + 1, x1 - 1, 5, z1 - 1, 'spruce_planks' if floors > 1 else 'smooth_quartz', 'floor' if floors > 1 else 'ceil')
    cx = (x0 + x1) // 2
    wood = {'dark_prismarine': 'warped', 'warped': 'warped', 'red_nether_brick': 'mangrove', 'mangrove': 'mangrove', 'brick': 'acacia', 'polished_andesite': 'birch'}.get(aw1, 'dark_oak')
    # street front: trim piers, glass, recessed door
    for x in range(x0 + 1, x1):
        g.set(x, 5, z1, trim, 'wall')
        g.set(x, 4, z1, wood + '_planks', 'wall')
        if abs(x - cx) > 1:
            g.set(x, 1, z1, wood + '_planks', 'wall')
            r = g.rng.random()
            for y in (2, 3):
                st = {'looted': 'broken', 'boarded': 'boarded', 'burnt': 'gone', 'overgrown': 'broken'}[cond]
                if kind == 'gunshop': st = 'bars'
                q = AIR if st == 'gone' or st == 'broken' and g.rng.random() < .6 else B('iron_bars') if st == 'bars' else B(g.rng.choice(['spruce_planks', 'oak_planks', 'stripped_spruce_log'])) if st == 'boarded' and g.rng.random() < .8 else B('glass_pane')
                g.set(x, y, z1, q, 'glass' if 'glass' in nm(q) else 'board' if 'plank' in nm(q) else None)
    for x in (cx - 1, cx, cx + 1): 
        for y in (1, 2, 3): g.set(x, y, z1, AIR)
        g.set(x, 1, z1 - 1, AIR)
    for y in (1, 2, 3):
        for x in (cx - 1, cx + 1): g.set(x, y, z1 - 1, B('glass_pane') if y > 1 and g.rng.random() < .5 else B(wood + '_planks') if y == 1 else AIR, 'glass' if y > 1 else 'wall')
    for x in (cx - 1, cx, cx + 1): g.set(x, 4, z1 - 1, wood + '_planks', 'wall')
    g.set(cx, 3, z1 - 1, B(wood + '_slab', type='top'), 'wall')
    g.door(cx, 1, z1 - 1, 'north', wood, open=g.rng.random() < .6)
    if aw1: awning(g, x0, x1, z1 + 1, 4, aw1, aw2, {'burnt': .7, 'overgrown': .25}.get(cond, .1))
    for i, sx in enumerate((cx - 1, cx, cx + 1) if w > 8 else (cx,)): g.sign(sx, 5, z1 + 1, 'south', text if sx == cx else ['', {-1: '* * *', 1: '* * *'}[sx - cx]], 'dark_oak', 'yellow' if facade != 'white' else 'red', True)
    # back door and stairs in the rear right corner
    bx = x0 + 2
    g.door(bx, 1, z0, 'south', 'spruce', open=g.rng.random() < .4)
    top = 5 + (floors - 1) * 4
    zi = z0 + 1
    if floors > 1:
        steps(g, x1 - 1, zi, 'west', 1, 5, 'spruce')
        g.fill(x1 - 5, 1, zi + 1, x1 - 1, 4, zi + 1, 'spruce_planks', 'wall'); g.fill(x1 - 1, 1, zi + 1, x1 - 1, 3, zi + 1, AIR)
        zi += 2
    fn(g, x0 + 1, zi if floors > 1 else zi, x1 - 1, z1 - 2)
    if floors > 1:  # keep the way to the stairs and the back door open
        for x in range(x0 + 1, x1):
            for y in (1, 2, 3):
                if g.role.get((x, y, zi)) == 'furn': g.set(x, y, zi, AIR)
    rooms = [(x0 + 1, 1, z0 + 1, x1 - 1, z1 - 2)]
    for i in range(1, floors):
        fy = 5 + (i - 1) * 4
        g.walls(x0, fy + 1, z0, x1, fy + 4, z1, wall); g.fill(x0 + 1, fy + 1, z0 + 1, x1 - 1, fy + 3, z1 - 1, AIR)
        g.fill(x0 + 1, fy + 4, z0 + 1, x1 - 1, fy + 4, z1 - 1, 'spruce_planks' if i < floors - 1 else 'smooth_quartz', 'floor' if i < floors - 1 else 'ceil')
        n = (w - 1) // 3
        for k in range(n):
            wx = x0 + 1 + round((k + .5) * (w - 2) / n - .5)
            for z, s in ((z1, 'south'), (z0, 'north')):
                if z == z0 and g.rng.random() < .4: continue
                g.window(wx, fy + 2, z, 1, 2, s, win(g, cond))
                g.set(wx, fy + 4, z, trim, 'wall'); g.set(wx, fy + 1, z, trim, 'wall')
        y = fy + 1
        mz = (z0 + z1) // 2
        if i == 1:
            for x in range(x1 - 5, x1): g.set(x, 5, z0 + 1, AIR) if g.role.get((x, 5, z0 + 1)) == 'floor' and nm(g.get(x, 5, z0 + 1)) == 'spruce_planks' and x > x1 - 5 else None
            for x in range(x1 - 4, x1): g.set(x, y, z0 + 2, B('spruce_fence'), 'trim')
        if floors > 2 and i < floors - 1:
            steps(g, x1 - 1, z0 + 3, 'west', y, 4, 'spruce'); [g.set(x, y + 4, z0 + 4, B('spruce_fence'), 'trim') for x in range(x1 - 3, x1)]
        zr = z0 + (5 if floors > 2 else 3)
        g.fill(x0 + 1, y, mz + 1, x1 - 1, y + 2, mz + 1, 'white_terracotta', 'wall'); g.fill(x0 + 3, y, mz + 1, x0 + 3, y + 1, mz + 1, AIR)
        if upstairs == 'office': room(g, 'study', x0 + 1, y, mz + 2, x1 - 1, z1 - 1); room(g, 'storage', x0 + 1, y, zr, x1 - 1, mz)
        else: room(g, 'bedroom' if i % 2 else 'living', x0 + 1, y, mz + 2, x1 - 1, z1 - 1); room(g, 'kitchen', x0 + 1, y, zr, x1 - 1, mz)
        rooms += [(x0 + 1, y, z0 + 1, x1 - 1, mz), (x0 + 1, y, mz + 2, x1 - 1, z1 - 1)]
    flat_roof(g, x0, z0, x1, z1, top, wall, trim, para=1 + (g.rng.random() < .4))
    if floors > 2: tank(g, x0 + 2, top + 1, z0 + 2)
    if cond == 'boarded' and w >= 13: sos(g, cx - 5, top, z0 + 3); g.set(x0 + 1, top + 1, z1 - 2, B('campfire', lit=False, facing='south', signal_fire=False, waterlogged=False), 'trim')
    ks = [(crate, rooms[0])] + ([(g.rng.choice(['utility', 'food', 'medical']), rooms[-1])] if floors > 1 and g.rng.random() < .7 else [])
    for k, rm in ks: crates(g, [k], [rm])
    if kind == 'pharmacy': cross(g, x1, 7 if floors > 1 else 4, z1 + 1, 'lime_concrete' if floors > 1 else 'red_concrete')
    if kind == 'barber':
        for y, c in ((1, 'smooth_quartz_slab'), (2, 'red_concrete'), (3, 'white_concrete')): g.set(x0, y, z1 + 1, B(c, type='top') if 'slab' in c else B(c), 'trim')
    g.rooms += rooms
    return rooms


def tank(g, x, y, z):
    """Wooden water tank on legs."""
    for a in (0, 2):
        for b in (0, 2): g.fill(x + a, y, z + b, x + a, y + 1, z + b, 'spruce_fence', 'trim')
    g.fill(x, y + 2, z, x + 2, y + 4, z + 2, B('stripped_spruce_log', axis='y'), 'trim')
    for a in range(3):
        for b in range(3): g.set(x + a, y + 5, z + b, B('cobbled_deepslate_slab', type='bottom') if (a, b) != (1, 1) else B('cobbled_deepslate'), 'trim')


def sos(g, x, y, z):
    """SOS laid out in white wool on a flat roof."""
    S, O = ('111', '100', '111', '001', '111'), ('111', '101', '101', '101', '111')
    for i, L in enumerate((S, O, S)):
        for r, line in enumerate(L):
            for c, v in enumerate(line):
                if v == '1' and g.role.get((x + i * 4 + c, y, z + r)) == 'roof': g.set(x + i * 4 + c, y, z + r, 'white_wool', 'roof'); g.set(x + i * 4 + c, y + 1, z + r, AIR)


def cross(g, x, y, z, c): 
    for a, b in ((0, 0), (0, 1), (0, -1)): g.set(x, y + b, z, c, 'trim')


def dumpster(g, x, z, f='south', c='green_terracotta'):
    for i in range(3):
        px, pz = g.at(x, z, f, i)
        g.set(px, 1, pz, c, 'junk')
        if g.rng.random() < .7: g.set(px, 2, pz, B('dark_oak_trapdoor', facing=f, half='bottom', open=g.rng.random() < .3), 'junk')


def row(spec, cond='looted', seed=20, depth=22):
    """spec: [(shop, width, depth, facade, floors), ...] from left to right. Neighbours share the party wall."""
    W = sum(s[1] for s in spec) - len(spec) + 1
    g = Grid(W, 26, depth, seed)
    for x in range(W):
        for z in range(depth):  # alley of broken asphalt behind, sidewalk in front
            g.set(x, 0, z, *(asphalt if z < depth - 2 else sidewalk)(g, x, z))
    x = 0
    conds = cond if isinstance(cond, (list, tuple)) else [cond] * len(spec)
    for (k, w, d, fac, fl), c in zip(spec, conds):
        shop(g, k, x, depth - 3, w, d, fac, fl, c)
        x += w - 1
    x = 0
    for (k, w, d, fac, fl), c in zip(spec, conds):
        z1 = depth - 3
        cx = x + w // 2
        if c == 'burnt': burn(g, cx, 4, z1 - d // 2, 9); hole(g, cx + 1, 5 + fl * 4 - 3, z1 - d // 2 + 1, 4.2)
        elif c == 'overgrown': hole(g, cx + 2, 5 + fl * 4 - 3, z1 - 1, 3.6, edge=B('mossy_cobblestone'))
        elif c == 'looted' and g.rng.random() < .5: hole(g, cx, 5 + fl * 4 - 4, z1 - d + 2, 2.6)
        if c in ('looted', 'overgrown'): g.blood(cx, 1, z1 - 3, 7); g.body(cx + 2, 1, z1 - 4)
        if c == 'boarded': g.sign(cx + 1, 2, z1 + 1, 'south', g.pick(['', 'ALIVE INSIDE', 'KNOCK 3 TIMES'], ['', 'LOOTERS', 'WILL BE SHOT'], ['', 'CLOSED', 'GOD HELP US']), 'spruce', 'red')
        x += w - 1
    dumpster(g, 2 + g.rng.randrange(W // 2), 1, 'south', g.pick('green_terracotta', 'blue_terracotta', 'dark_prismarine'))
    if W > 24: car(g, W - 6, 1, 2, 'west', g.pick('van', 'pickup', 'sedan'), g.pick('white', 'red', 'silver', 'tan'), 'wreck')
    g.fence_line(0, 0, W - 1, 0, 'iron_bars', .25)
    vines(g, .42 if 'overgrown' in conds else .28)
    for x0, y, z0, x1, z1 in g.rooms: litter(g, x0, y, z0, x1, z1, .08); cobwebs(g, x0, y, z0, x1, y + 2, z1)
    g.plants(.6)
    g.connect()
    return g


ROWS = {
    'row_a': [('pharmacy', 11, 14, 'white', 2), ('bar', 10, 13, 'dark', 2), ('hardware', 12, 15, 'brick', 1)],
    'row_b': [('grocery', 14, 16, 'tan', 1), ('barber', 9, 12, 'brick', 3), ('bookshop', 10, 13, 'teal', 2)],
    'row_c': [('gunshop', 11, 14, 'mud', 2), ('laundromat', 10, 13, 'orange', 1), ('bank', 13, 15, 'stone', 2)],
    'row_d': [('general', 12, 14, 'red', 3), ('office', 10, 13, 'stone', 2), ('pharmacy', 10, 14, 'orange', 1)],
}


def row_a(cond='looted', seed=21): return row(ROWS['row_a'], cond, seed)
def row_b(cond='looted', seed=22): return row(ROWS['row_b'], cond, seed)
def row_c(cond='looted', seed=23): return row(ROWS['row_c'], cond, seed)
def row_d(cond='looted', seed=24): return row(ROWS['row_d'], cond, seed)


if __name__ == '__main__':
    for fn in (row_a, row_b, row_c, row_d):
        for i, c in enumerate(CONDS): check(fn(c, seed=10 * i + 1), f'{fn.__name__} {c}')
