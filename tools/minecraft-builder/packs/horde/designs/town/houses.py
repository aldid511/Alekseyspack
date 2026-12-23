"""Family houses. Every function returns a finished Grid; `cond` picks the state the house was left in."""
from townkit import *

CONDS = ('looted', 'boarded', 'burnt', 'overgrown')


def win(g, cond, share=.35):
    """State of one window."""
    r = g.rng.random()
    if cond == 'boarded': return 'boarded' if r < .85 else 'broken'
    if cond == 'overgrown': return 'broken' if r < .65 else 'ok'
    return 'broken' if r < share else 'boarded' if r < share + .2 else 'ok'


def path(g, x0, z0, x1, z1, mats=('stone_bricks', 'cracked_stone_bricks', 'andesite', 'mossy_stone_bricks')):
    for x in range(min(x0, x1), max(x0, x1) + 1):
        for z in range(min(z0, z1), max(z0, z1) + 1):
            if g.rng.random() > .1: g.set(x, 0, z, g.pick(*mats), 'path')


def finish(g, cond, inside, hurt=None, alt='cobbled_deepslate'):
    """Common last pass. inside: rooms as (x0, y, z0, x1, z1) with y the first air layer. hurt: (x, y, z, r) of the damage.
    alt: second shingle for worn roofs."""
    g.rooms = inside
    x, y, z, r = hurt
    if alt: age_roof(g, alt, {'overgrown': .3}.get(cond, .12), .03 if cond == 'overgrown' else .012)
    if cond == 'burnt':
        burn(g, x, y, z, r * 1.9)
        hole(g, x, y + 1, z, r)
    elif cond == 'overgrown':
        hole(g, x, y + 1, z, r * .85, edge=B('mossy_cobblestone'))
        vines(g, .42)
        moss(g, .6)
    elif cond == 'looted':
        hole(g, x, y + 2, z, r * .6)
        vines(g, .32)
    else: vines(g, .25)
    for x0, y, z0, x1, z1 in inside:
        litter(g, x0, y, z0, x1, z1, .09 if cond != 'boarded' else .04)
        cobwebs(g, x0, y, z0, x1, y + 2, z1)
    g.plants({'overgrown': .85, 'looted': .5, 'boarded': .4, 'burnt': .3}[cond])
    g.connect()
    return g


def colonial(cond='looted', seed=1, wall='bricks', trim='smooth_quartz', roof='deepslate_tile', shutter='dark_oak', kind='medical', door='dark_oak'):
    """Two-storey brick colonial: five windows wide, white portico, chimney at the side."""
    W, D = 21, 25
    g = Grid(W, 26, D, seed)
    g.ground()
    x0, z0, x1, z1 = 3, 6, 17, 15
    if wall == 'bricks': w = dirty(mix(seed, 'bricks', ('granite', .12), ('mud_bricks', .08)), seed, 'mud_bricks')
    else: w = dirty(mix(seed, wall, ('diorite', .10), ('calcite', .15)), seed, 'light_gray_concrete')
    L = shell(g, x0, z0, x1, z1, 1, w, 2, corner=B('quartz_bricks'), floor='spruce_planks', base='stone_bricks',
              ceil='smooth_quartz', band=None)
    a, b, top = L
    # white string course between the storeys and cornice under the eaves
    for x in range(x0 - 1, x1 + 2):
        for z in (z0 - 1, z1 + 1):
            g.set(x, top, z, B('smooth_quartz_stairs', facing='south' if z < z0 else 'north', half='top', shape='straight'), 'trim')
    g.roof(x0 - 1, z0 - 1, x1 + 1, z1 + 1, top + 1, 'x', 2)
    g.build_roof(roof, wall=w, footprint=[(x0, z0, x1, z1, top)])
    chimney(g, x1 + 1, 10, 0, top + 8, w=1, d=2)
    chimney(g, x1 + 1, 9, 0, 3, cap='brick_slab', d=1); chimney(g, x1 + 1, 12, 0, 3, cap='brick_slab', d=1)
    # front: centre door, five narrow windows with shutters
    cx = 10
    for y, xs in ((a, (5, 8, 12, 15)), (b, (5, 8, 10, 12, 15))):
        for wx in xs:
            g.window(wx, y + 2, z1, 1, 2, 'south', win(g, cond), shutter)
            if wx != 10 and not (y == a and wx in (8, 12)): g.window(wx, y + 2, z0, 1, 2, 'north', win(g, cond), shutter)
        g.window(x0, y + 2, 8, 1, 2, 'west', win(g, cond), shutter)
        g.window(x0, y + 2, 12, 2, 2, 'west', win(g, cond), shutter)
        g.window(x1, y + 2, 7, 1, 2, 'east', win(g, cond))
        g.window(x1, y + 2, 14, 1, 2, 'east', win(g, cond))
    g.window(x0, top + 2, 10, 2, 2, 'west', win(g, cond))
    # portico
    for x in range(cx - 2, cx + 3):
        for z in range(z1 + 1, z1 + 4):
            g.set(x, 1, z, 'smooth_stone', 'floor')
    for x in range(cx - 1, cx + 2): g.set(x, 1, z1 + 4, B('stone_brick_stairs', facing='north', half='bottom', shape='straight'), 'trim')
    for x in (cx - 2, cx + 2):
        g.fill(x, 2, z1 + 3, x, 4, z1 + 3, B('quartz_pillar', axis='y'), 'wall')
    for x in range(cx - 2, cx + 3):
        for z in range(z1 + 1, z1 + 4):
            e = x in (cx - 2, cx + 2) or z == z1 + 3
            g.set(x, 5, z, B('smooth_quartz') if e else B('smooth_quartz_slab', type='top'), 'trim')
            if e: g.set(x, 6, z, B('iron_bars'), 'trim')
    g.door(cx, 2, z1, 'north', door, open=cond in ('looted', 'overgrown'))
    for x in (cx - 1, cx + 1): g.set(x, 2, z1 + 1, B('flower_pot') if x < cx else B('potted_dead_bush'), 'furn')
    path(g, cx - 1, z1 + 5, cx + 1, D - 1)
    # ---- ground floor: hall with stairs, living room west, kitchen east
    iw = B('birch_planks') if wall != 'bricks' else B('white_terracotta')
    y = a + 1
    g.fill(8, y, 7, 8, y + 2, 14, iw, 'wall'); g.fill(12, y, 7, 12, y + 2, 14, iw, 'wall')
    for z in (12, 13): g.fill(8, y, z, 8, y + 1, z, AIR)
    g.fill(12, y, 12, 12, y + 1, 12, AIR); g.fill(12, y, 8, 12, y + 1, 8, AIR)
    steps(g, 9, 12, 'north', y, 4, 'spruce')
    g.fill(9, b + 1, 9, 9, b + 1, 12, AIR); 
    for z in range(9, 13): g.set(10, b + 1, z, B('spruce_fence'), 'trim')
    g.rug(10, y, 9, 11, 14, 'red')
    g.furn(11, y, 7, B('barrel', facing='west', open=False)); g.furn(11, y + 1, 7, B('flower_pot'))
    room(g, 'lounge', 4, y, 7, 7, 14); room(g, 'kitchen', 13, y, 7, 16, 14)
    # ---- upstairs: landing, two bedrooms, bath
    y = b + 1
    g.fill(8, y, 7, 8, y + 2, 14, iw, 'wall'); g.fill(12, y, 7, 12, y + 2, 14, iw, 'wall'); g.fill(9, y, 14, 11, y + 2, 14, AIR)
    g.fill(8, y, 13, 8, y + 1, 13, AIR); g.fill(12, y, 13, 12, y + 1, 13, AIR)
    g.set(8, y, 13, AIR)
    g.fill(13, y, 10, 16, y + 2, 10, iw, 'wall'); g.fill(14, y, 10, 14, y + 1, 10, AIR)
    g.fill(13, b, 7, 16, b, 9, 'polished_diorite', 'floor')
    room(g, 'bedroom', 4, y, 7, 7, 14); room(g, 'bath', 13, y, 7, 16, 9); room(g, 'kids', 13, y, 11, 16, 14)
    crates(g, [kind, 'utility'], [(4, b + 1, 7, 7, 14), (13, a + 1, 7, 16, 14)])
    if cond == 'boarded':
        g.crate(11, a + 1, 8, 'weapons')
        for x in (cx,): g.furn(x, a + 1, z1 - 1, B('barrel', facing='up', open=False)); g.furn(x, a + 2, z1 - 1, B('spruce_planks'))
        g.sign(cx + 1, 3, z1 + 1, 'south', ['', 'KEEP OUT', 'WE ARE ARMED'], 'spruce', 'red')
    if cond in ('looted', 'overgrown'): g.blood(cx, a + 1, z1 - 1, 7); g.body(6, b + 1, 11)
    # yard
    g.tree(2, 21, 6, 2, 'oak'); g.fence_line(0, 0, 0, D - 9, 'spruce_fence'); g.fence_line(0, 0, W - 1, 0, 'spruce_fence'); g.fence_line(W - 1, 0, W - 1, D - 9, 'spruce_fence')
    for x in (4, 5, 6, 14, 15, 16): g.bush(x, z1 + 1, h=1 if g.rng.random() < .7 else 2)
    return finish(g, cond, [(4, 2, 7, 16, 14), (4, 6, 7, 16, 14)], (14, 8, 12, 4.2))


def driveway(g, x0, z0, x1, z1):
    n = Noise(g.seed + 3, 3)
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            v = n(x, 0, z)
            if v < .8: g.set(x, 0, z, 'andesite' if v < .3 else 'polished_andesite' if g.rng.random() < .15 else 'smooth_stone', 'path')


def garage_door(g, x0, z, x1, y, h, state):
    """Sectional door seen from the south. state: shut, half, gone."""
    for x in range(x0, x1 + 1):
        for j in range(h):
            b = B('smooth_quartz_slab', type='double') if j % 2 else B('quartz_bricks')
            if state == 'gone' and (j < h - 1 or g.rng.random() < .4): b = AIR
            if state == 'half' and j < h - 1: b = AIR
            if state == 'half' and j == h - 1: b = B('quartz_bricks')
            g.set(x, y + j, z, b, 'door')


def ranch(cond='looted', seed=2, wall='smooth_sandstone', low='bricks', roof='cobbled_deepslate', alt='deepslate_tile', kind='food', paint='blue'):
    """Long single-storey ranch house with a low roof, brick skirt, front stoop and a garage wing."""
    W, D = 27, 23
    g = Grid(W, 16, D, seed)
    g.ground()
    x0, z0, x1, z1 = 2, 6, 16, 14
    w0 = mix(seed, wall, ('cut_sandstone' if 'sand' in wall else 'light_gray_concrete', .14))
    w = lambda x, y, z: B(low) if y <= 2 else w0(x, y, z)
    a, top = shell(g, x0, z0, x1, z1, 1, w, 1, corner=B('stripped_birch_log', axis='y'), floor='oak_planks', base='stone_bricks', ceil='smooth_quartz')
    # garage wing, floor at ground level
    gx0, gz0, gx1, gz1 = 17, 7, 24, 16
    g.fill(gx0, 0, gz0, gx1, 0, gz1, lambda *p: B(g.pick('smooth_stone', 'smooth_stone', 'andesite')), 'floor')
    g.walls(gx0, 1, gz0, gx1, 5, gz1, w); g.fill(gx0 + 1, 1, gz0 + 1, gx1 - 1, 5, gz1 - 1, AIR)
    for x in (gx0, gx1): g.fill(x, 1, gz1, x, 5, gz1, B('stripped_birch_log', axis='y'), 'wall')
    garage_door(g, 19, gz1, 22, 1, 3, 'half' if cond in ('looted', 'overgrown') else 'shut' if cond == 'boarded' else 'gone')
    g.roof(x0 - 1, z0 - 1, gx1, z1 + 1, top + 1, 'x', 1)
    g.roof(gx0 - 1, 9, gx1 + 1, gz1 + 1, top + 1, 'z', 1)
    g.build_roof(roof, wall=w0, footprint=[(x0, z0, x1, z1, top), (gx0, gz0, gx1, gz1, 5)])
    chimney(g, 9, 9, top + 1, top + 5, 'bricks', w=2)
    # big picture window, door, small windows
    g.window(4, 3, z1, 4, 2, 'south', win(g, cond, .5)); g.window(13, 3, z1, 2, 2, 'south', win(g, cond), 'spruce')
    g.window(4, 3, z0, 2, 2, 'north', win(g, cond)); g.window(9, 3, z0, 1, 1, 'north', win(g, cond)); g.window(13, 3, z0, 2, 2, 'north', win(g, cond))
    g.window(x0, 3, 8, 2, 2, 'west', win(g, cond), 'spruce'); g.window(gx1, 3, 10, 3, 1, 'east', win(g, cond))
    g.door(10, 2, z1, 'north', 'spruce', open=cond != 'boarded')
    g.fill(8, 1, z1 + 1, 12, 1, z1 + 2, 'smooth_stone', 'floor')
    for x in (9, 10, 11): g.set(x, 1, z1 + 3, B('stone_brick_stairs', facing='north', half='bottom', shape='straight'), 'trim')
    for x in (8, 12): g.fill(x, 2, z1 + 2, x, top, z1 + 2, B('birch_fence'), 'trim')
    for x in (4, 5, 6, 7): g.set(x, 1, z1 + 1, B('rooted_dirt'), 'trim'); g.bush(x, z1 + 1, 2, 'azalea' if g.rng.random() < .5 else 'oak') if g.rng.random() < .7 else None
    path(g, 9, z1 + 4, 11, D - 1); driveway(g, 18, 17, 23, D - 1)
    # rooms: living west, hall and bath in the middle, kitchen behind, bedroom east
    iw = B('white_terracotta')
    g.fill(9, 2, 7, 9, 4, 10, iw, 'wall'); g.fill(3, 2, 10, 15, 4, 10, iw, 'wall'); g.fill(12, 2, 7, 12, 4, 13, iw, 'wall'); 
    g.fill(5, 2, 10, 6, 4, 10, AIR); g.fill(12, 2, 12, 12, 3, 12, AIR); g.fill(10, 2, 10, 10, 3, 10, AIR); g.fill(14, 2, 10, 14, 3, 10, AIR)
    g.door(16, 2, 8, 'west', 'spruce', open=True); g.fill(17, 2, 8, 17, 4, 8, AIR); g.set(18, 1, 8, B('stone_brick_stairs', facing='west', half='bottom', shape='straight'), 'floor'); g.set(17, 1, 8, 'smooth_stone', 'floor')
    room(g, 'living', 3, 2, 11, 11, 13); room(g, 'kitchen', 3, 2, 7, 8, 9)
    g.fill(10, 1, 7, 11, 1, 9, 'polished_diorite', 'floor'); room(g, 'bath', 10, 2, 7, 11, 9)
    room(g, 'bedroom', 13, 2, 11, 15, 13); room(g, 'kids', 13, 2, 7, 15, 9)
    room(g, 'garage', 18, 1, 8, 23, 10)
    crates(g, [kind, 'utility'], [(3, 2, 7, 8, 9), (18, 1, 8, 23, 12)])
    if cond in ('looted', 'burnt'): car(g, 21, 1, 16, 'south', g.pick('sedan', 'suv'), paint, 'wreck' if cond == 'looted' else 'burnt')
    if cond == 'boarded':
        for x in range(8, 13): g.set(x, 2, z1 + 2, B('spruce_trapdoor', facing='south', half='bottom', open=True), 'fence')
        g.sign(11, 3, z1 + 1, 'south', ['', 'NO FOOD LEFT', 'GO AWAY'], 'spruce', 'red')
    if cond in ('looted', 'overgrown'): g.blood(10, 2, 13, 6); g.body(6, 2, 12)
    g.tree(2, 19, 5, 2, 'birch'); g.fence_line(0, 0, W - 1, 0, 'birch_fence', .15); g.fence_line(0, 0, 0, 8, 'birch_fence', .15); g.fence_line(W - 1, 0, W - 1, 8, 'birch_fence', .15)
    g.set(13, 1, D - 1, B('spruce_fence'), 'fence'); g.set(13, 2, D - 1, B('barrel', facing='south', open=False), 'fence')
    return finish(g, cond, [(3, 2, 7, 15, 13), (18, 1, 8, 23, 15)], (13, 6, 12, 4), alt)


def bungalow(cond='looted', seed=3, wall='cyan_terracotta', other='gray_concrete', roof='mud_brick', alt='brick', trim='birch', kind='weapons', paint='green'):
    """Craftsman bungalow: one big roof sweeping down over a deep front porch, with a dormer and a stone chimney."""
    W, D = 21, 26
    g = Grid(W, 20, D, seed)
    g.ground()
    x0, z0, x1, z1 = 3, 6, 17, 15
    w = mix(seed, wall, (other, .10))
    a, top = shell(g, x0, z0, x1, z1, 1, w, 1, corner=B('stripped_%s_log' % trim, axis='y'), floor='spruce_planks', base='cobblestone', ceil='birch_planks')
    # porch
    g.fill(x0, 1, z1 + 1, x1, 1, 19, 'spruce_planks', 'floor')
    for x in range(x0, x1 + 1): g.set(x, 1, 19, B('cobblestone'), 'wall')
    for x in (x0, 7, 13, x1):
        g.set(x, 2, 19, 'cobblestone', 'wall'); g.set(x, 3, 19, B('stripped_%s_log' % trim, axis='y'), 'wall'); g.set(x, 4, 19, B('stripped_%s_log' % trim, axis='y'), 'wall')
    for x in range(x0, x1 + 1):
        g.set(x, 5, 19, B('stripped_%s_log' % trim, axis='x'), 'wall')
        if g.empty(x, 2, 19) and x not in (9, 10, 11): g.set(x, 2, 19, B(trim + '_fence'), 'trim')
    for x in (9, 10, 11): g.set(x, 1, 20, B('cobblestone_stairs', facing='north', half='bottom', shape='straight'), 'trim')
    g.roof(x0 - 1, z0 - 1, x1 + 1, 20, top + 0, 'x', 2)
    g.roof(6, 11, 14, 18, 9, 'z', 2)
    g.build_roof(roof, wall=w, footprint=[(x0, z0, x1, 19, top)])
    # dormer front and cheeks
    for x in range(7, 14):
        for y in range(7, g.top.get((x, 17), 0)):
            if g.empty(x, y, 17): g.set(x, y, 17, w(x, y, 17), 'wall')
    for z in range(12, 17):
        for x in (7, 13):
            for y in range(7, g.top.get((x, z), 0)):
                if g.empty(x, y, z): g.set(x, y, z, w(x, y, z), 'wall')
    for y in range(6, 13): 
        for x in range(x0 + 1, x1):  # the attic front wall gives way to the dormer
            if 8 <= x <= 12 and g.role.get((x, y, 15)) == 'wall' and y > top: g.set(x, y, 15, AIR)
    g.window(9, 9, 17, 3, 1, 'south', win(g, cond))
    chimney(g, x0 - 1, 10, 0, 14, 'cobblestone', 'cobblestone_wall', d=2)
    dark = 'dark_oak'
    g.window(5, 3, z1, 3, 2, 'south', win(g, cond, .5)); g.window(13, 3, z1, 3, 2, 'south', win(g, cond))
    g.window(4, 3, z0, 2, 2, 'north', win(g, cond)); g.window(9, 3, z0, 2, 1, 'north', win(g, cond)); g.window(14, 3, z0, 2, 2, 'north', win(g, cond))
    g.window(x1, 3, 8, 2, 2, 'east', win(g, cond)); g.window(x1, 3, 12, 2, 2, 'east', win(g, cond)); g.window(x0, 3, 13, 1, 2, 'west', win(g, cond)); g.window(x0, 3, 7, 1, 2, 'west', win(g, cond))
    g.window(x0, 7, 11, 2, 2, 'west', win(g, cond)); g.window(x1, 7, 11, 2, 2, 'east', win(g, cond))
    g.door(10, 2, z1, 'north', dark, open=cond != 'boarded')
    g.furn(5, 2, 17, B('spruce_stairs', facing='west', half='bottom', shape='straight')); g.seat(14, 2, 16, 'south', 'spruce'); g.seat(15, 2, 16, 'south', 'spruce')
    path(g, 9, 21, 11, D - 1, ('cobblestone', 'gravel', 'andesite', 'mossy_cobblestone'))
    # rooms: living across the front, kitchen, bath and bedroom at the back; attic den under the dormer
    iw = B('birch_planks')
    g.fill(4, 2, 10, 16, 4, 10, iw, 'wall'); g.fill(8, 2, 7, 8, 4, 9, iw, 'wall'); g.fill(11, 2, 7, 11, 4, 9, iw, 'wall')
    g.fill(6, 2, 10, 6, 3, 10, AIR); g.fill(9, 2, 10, 9, 3, 10, AIR); g.fill(12, 2, 10, 12, 3, 10, AIR)
    steps(g, 13, 11, 'east', 2, 3, 'spruce')
    g.set(16, 5, 11, B('spruce_planks'), 'floor')
    g.fill(9, 1, 7, 10, 1, 9, 'polished_diorite', 'floor')
    room(g, 'living', 4, 2, 11, 11, 14); room(g, 'kitchenette', 4, 2, 7, 7, 9); room(g, 'bath', 9, 2, 7, 10, 9); room(g, 'bedroom', 12, 2, 7, 16, 9)
    room(g, 'kids', 6, 6, 9, 13, 14)
    crates(g, [kind, 'utility', 'food'][:2 + (seed % 2)], [(6, 6, 8, 13, 14), (12, 2, 7, 16, 9), (4, 2, 7, 7, 9)])
    if cond == 'boarded':
        for x in (4, 5, 6, 8, 12, 14, 15, 16):
            g.set(x, 3, 19, B('spruce_slab', type=g.pick('top', 'bottom')), 'fence')
        g.sign(9, 3, 16, 'south', ['FAMILY INSIDE', 'PLEASE', 'KNOCK'], 'spruce', 'black')
    if cond in ('looted', 'overgrown'): g.blood(10, 2, 13, 7); g.body(12, 2, 17)
    g.tree(17, 23, 6, 2, 'oak'); g.tree(2, 2, 7, 2, 'oak', dead=cond == 'burnt')
    for x in (3, 4, 5, 6, 13, 14, 15): g.bush(x, 20, h=1)
    g.fence_line(0, 6, 0, 0, 'cobblestone_wall', .2); g.fence_line(0, 0, W - 1, 0, 'cobblestone_wall', .2); g.fence_line(W - 1, 0, W - 1, 6, 'cobblestone_wall', .2)
    return finish(g, cond, [(4, 2, 7, 16, 14), (5, 6, 8, 15, 15), (x0, 2, 16, x1, 18)], (12, 7, 9, 4.2), alt)


def suburban(cond='looted', seed=4, wall='white_concrete', other='calcite', low='stone_bricks', roof='polished_blackstone_brick', alt='deepslate_tile', trim='smooth_quartz', shutter='dark_oak', kind='utility', paint='silver'):
    """Two-storey tract house: stone front below, siding above, a gabled front bay and a double garage."""
    W, D = 27, 27
    g = Grid(W, 26, D, seed)
    g.ground()
    x0, z0, x1, z1 = 3, 6, 15, 15
    w0 = mix(seed, wall, (other, .14), ('light_gray_concrete', .05) if 'white' in wall else (other, .02))
    w = lambda x, y, z: (B(low) if g.rng.random() > .2 else B('cracked_stone_bricks' if low == 'stone_bricks' else low)) if y <= 4 and z >= z1 else w0(x, y, z)
    a, b, top = shell(g, x0, z0, x1, z1, 1, w, 2, floor='oak_planks', base=low, ceil='smooth_quartz')
    # front bay, two storeys
    bx0, bx1, bz = 4, 8, 17
    for fy, fh in ((a, 3), (b, 3)):
        g.fill(bx0, fy, z1, bx1, fy, bz, 'oak_planks', 'floor')
        for y in range(fy + 1, fy + fh + 2):
            for x in range(bx0, bx1 + 1):
                for z in range(z1, bz + 1):
                    e = x in (bx0, bx1) or z == bz
                    if e: g.set(x, y, z, w(x, y, z), 'wall')
                    elif y == fy + fh + 1: g.set(x, y, z, 'smooth_quartz' if fy == b else 'oak_planks', 'ceil')
                    else: g.set(x, y, z, AIR)
    g.fill(bx0, 1, z1 + 1, bx1, 1, bz, low, 'wall')
    # garage
    gx0, gz0, gx1, gz1 = 16, 8, 23, 17
    g.fill(gx0, 0, gz0, gx1, 0, gz1, lambda *p: B(g.pick('smooth_stone', 'andesite', 'smooth_stone')), 'floor')
    g.walls(gx0, 1, gz0, gx1, 4, gz1, w); g.fill(gx0 + 1, 1, gz0 + 1, gx1 - 1, 4, gz1 - 1, AIR)
    garage_door(g, 17, gz1, 22, 1, 3, {'looted': 'half', 'boarded': 'shut', 'burnt': 'gone', 'overgrown': 'half'}[cond])
    for x in range(gx0, gx1 + 1): g.set(x, 4, gz1, B(trim), 'trim')
    g.roof(x0 - 1, z0 - 1, x1 + 1, z1 + 1, top + 1, 'x', 2)
    g.roof(bx0 - 1, 10, bx1 + 1, bz + 1, top + 1, 'z', 2)
    g.roof(gx0 - 1 + 1, gz0 - 1, gx1 + 1, gz1 + 1, 5, 'z', 2)
    g.build_roof(roof, wall=w0, footprint=[(x0, z0, x1, z1, top), (bx0, z1, bx1, bz, top), (gx0, gz0, gx1, gz1, 4)])
    for y in range(top + 1, 26):  # open the bay attic to the main one
        for x in range(bx0 + 1, bx1):
            if g.role.get((x, y, z1)) == 'wall': g.set(x, y, z1, AIR)
    for cxz in ((x0, z0), (x1, z0), (x0, z1), (bx0, bz), (bx1, bz), (x1, z1), (gx1, gz1), (gx1, gz0)): 
        hi = 4 if cxz[0] == gx1 else top
        g.fill(cxz[0], 2 if cxz[0] != gx1 else 1, cxz[1], cxz[0], hi, cxz[1], trim, 'wall')
    for x in range(bx0, bx1 + 1): g.set(x, b, bz, trim, 'wall')
    # entry porch between bay and garage
    g.fill(9, 1, z1 + 1, 15, 1, z1 + 2, 'smooth_stone', 'floor')
    for x in (11, 12, 13): g.set(x, 1, z1 + 3, B('stone_brick_stairs', facing='north', half='bottom', shape='straight'), 'trim')
    for x in range(9, 16):
        g.set(x, 5, z1 + 1, B(roof + '_stairs', facing='north', half='bottom', shape='straight'), 'roof'); g.set(x, 5, z1 + 2, B(roof + '_slab', type='bottom'), 'roof')
    for x in (10, 14): g.fill(x, 2, z1 + 2, x, 4, z1 + 2, B('birch_fence'), 'trim')
    g.door(12, 2, z1, 'north', 'spruce', open=cond != 'boarded'); g.window(14, 3, z1, 1, 2, 'south', win(g, cond)); g.window(10, 3, z1, 1, 2, 'south', win(g, cond))
    g.window(5, 3, bz, 3, 2, 'south', win(g, cond, .5)); g.window(5, 7, bz, 3, 2, 'south', win(g, cond)); g.window(6, 12, bz, 1, 1, 'south', win(g, cond))
    g.window(10, 7, z1, 2, 2, 'south', win(g, cond), shutter); g.window(13, 7, z1, 1, 2, 'south', win(g, cond))
    for y in (3, 7):
        g.window(5, y, z0, 2, 2, 'north', win(g, cond)); g.window(12, y, z0, 2, 2, 'north', win(g, cond)); g.window(x0, y, 8, 2, 2, 'west', win(g, cond), shutter); g.window(x0, y, 12, 2, 2, 'west', win(g, cond), shutter)
    g.window(x1, 7, 11, 2, 2, 'east', win(g, cond), None); g.window(gx1, 2, 11, 3, 1, 'east', win(g, cond))
    # back deck
    g.fill(8, 1, 3, 13, 1, 5, 'spruce_planks', 'floor'); g.door(9, 2, z0, 'south', 'spruce', open=cond != 'boarded')
    for x in range(8, 14):
        if x not in (10, 11): g.set(x, 2, 3, B('spruce_fence'), 'trim')
    g.set(12, 2, 4, B('smoker', facing='south', lit=False), 'furn'); g.set(10, 1, 2, B('spruce_stairs', facing='south', half='bottom', shape='straight'), 'trim'); g.set(11, 1, 2, B('spruce_stairs', facing='south', half='bottom', shape='straight'), 'trim')
    path(g, 11, z1 + 4, 13, D - 1); driveway(g, 17, 18, 22, D - 1)
    # rooms
    iw = B('white_terracotta') if 'white' in wall else B('smooth_quartz')
    y = 2
    g.fill(9, y, 7, 9, y + 2, 14, iw, 'wall'); g.fill(9, y, 12, 9, y + 1, 13, AIR); g.fill(9, y, 8, 9, y + 1, 8, AIR); g.fill(4, y, 10, 8, y + 2, 10, iw, 'wall'); g.fill(6, y, 10, 7, y + 2, 10, AIR)
    steps(g, 14, 14, 'north', y, 4, 'spruce')
    g.door(15, 2, 9, 'east', 'spruce', open=False); g.fill(16, 2, 9, 16, 3, 9, AIR); g.set(17, 1, 9, B('stone_brick_stairs', facing='west', half='bottom', shape='straight'), 'floor'); g.set(16, 1, 9, low, 'floor')
    room(g, 'living', 5, y, 11, 8, 16); room(g, 'kitchen', 4, y, 7, 8, 9); room(g, 'dining', 10, y, 7, 13, 10)
    y = 6
    for z in range(11, 15): g.set(13, y, z, B('spruce_fence'), 'trim')
    g.fill(9, y, 7, 9, y + 2, 14, iw, 'wall'); g.fill(9, y, 13, 9, y + 1, 13, AIR); g.fill(4, y, 10, 8, y + 2, 10, iw, 'wall'); g.fill(9, y, 8, 9, y + 1, 8, AIR); g.fill(10, y, 9, 14, y + 2, 9, iw, 'wall'); g.fill(11, y, 9, 11, y + 1, 9, AIR)
    g.fill(10, 5, 7, 14, 5, 8, 'polished_diorite', 'floor')
    room(g, 'bedroom', 5, y, 11, 8, 16); room(g, 'kids', 4, y, 7, 8, 9); room(g, 'bath', 10, y, 7, 14, 8)
    room(g, 'garage', 18, 1, 9, 22, 11)
    crates(g, [kind, 'food', 'medical'][:2 + (seed % 2)], [(17, 1, 9, 22, 13), (4, 2, 7, 8, 9), (10, 6, 7, 14, 8)])
    if cond != 'boarded': car(g, 20, 1, 19 if cond != 'overgrown' else 9, 'south', g.pick('van', 'suv'), paint, {'burnt': 'burnt', 'looted': 'rust'}.get(cond, 'wreck'))
    if cond == 'boarded':
        g.crate(12, 6, 11, 'weapons')
        for x in range(9, 16): g.set(x, 2, z1 + 2, B('sandstone_wall'), 'fence') if x != 12 else None
        for x in range(17, 23): g.set(x, 1, 19, g.pick(B('sandstone_wall'), B('smooth_sandstone_slab', type='double'), B('sandstone_wall')), 'fence')
        g.sign(20, 2, 18, 'south', ['4 ALIVE', 'NEED INSULIN', 'JUNE 9'], 'spruce', 'red')
    if cond in ('looted', 'overgrown'): g.blood(12, 2, 14, 8); g.body(7, 6, 13)
    for x in (5, 6, 7): g.bush(x, bz + 1)
    g.tree(3, 23, 6, 2, 'birch' if seed % 2 else 'oak')
    g.fence_line(0, 10, 0, 0, 'birch_fence', .1); g.fence_line(0, 0, W - 1, 0, 'birch_fence', .1); g.fence_line(W - 1, 0, W - 1, 10, 'birch_fence', .1)
    return finish(g, cond, [(4, 2, 7, 14, 14), (5, 2, 14, 7, 16), (4, 6, 7, 14, 14), (5, 6, 14, 7, 16), (17, 1, 9, 22, 16)], (12, 8, 9, 4.3), alt)


def victorian(cond='overgrown', seed=5, wall='warped_planks', other='dark_prismarine', roof='deepslate_tile', alt='cobbled_deepslate', trim='quartz_bricks', kind='medical'):
    """Tall Victorian with a round corner tower, a wrap-around porch and steep crossing gables."""
    W, D = 25, 27
    g = Grid(W, 34, D, seed)
    g.ground()
    x0, z0, x1, z1 = 6, 6, 18, 16
    w = mix(seed, wall, (other, .10))
    a, b, top = shell(g, x0, z0, x1, z1, 1, w, 2, corner=trim, floor='dark_oak_planks', base='stone_bricks', h=4, ceil='birch_planks', band=B(trim))
    # tower: octagon at the front left corner, three storeys
    tx, tz, r = 7, 16, 3
    oct_ = [(x, z) for x in range(tx - r, tx + r + 1) for z in range(tz - r, tz + r + 1) if abs(x - tx) + abs(z - tz) <= r + 1]
    ring = [(x, z) for x, z in oct_ if abs(x - tx) == r or abs(z - tz) == r or abs(x - tx) + abs(z - tz) == r + 1]
    ttop = top + 5
    for x, z in oct_:
        for y in range(1, ttop + 1):
            if (x, z) in ring:
                in_house = x0 < x < x1 and z0 < z < z1
                if in_house and y < top: g.set(x, y, z, AIR if y not in (a, b) else B('dark_oak_planks'), 'floor' if y in (a, b) else None); continue
                lvl = y in (b, top, ttop)
                g.set(x, y, z, B(trim) if lvl else B('stone_bricks') if y == 1 else w(x, y, z), 'wall')
            else: g.set(x, y, z, B('dark_oak_planks') if y in (1, b, top) else B('birch_planks') if y == ttop else AIR, 'floor' if y in (1, b, top) else 'ceil' if y == ttop else None)
    for y, h in ((a + 2, 2), (b + 2, 2), (top + 2, 2)):
        for side, (px, pz) in (('south', (tx - 1, tz + r)), ('west', (tx - r, tz - 1))): g.window(px, y, pz, 3, h, side, win(g, cond))
    for px, pz, s in ((tx - 1, tz - r, 'north'), (tx + r, tz - 1, 'east')): g.window(px, top + 2, pz, 3, 2, s, win(g, cond))
    # cone
    for i in range(7):
        rr = (r + 1.6) * (1 - i / 6.4)
        for x in range(tx - 5, tx + 6):
            for z in range(tz - 5, tz + 6):
                dd = math.hypot(x - tx, z - tz)
                if dd <= rr and dd > rr - 1.5 - (i > 4) * 2:
                    dx, dz = x - tx, z - tz
                    f = ('west' if dx > 0 else 'east') if abs(dx) >= abs(dz) else ('north' if dz > 0 else 'south')
                    for k in (0, 1):
                        g.set(x, ttop + 1 + i * 2 + k, z, B(roof + '_stairs', facing=f, half='bottom', shape='straight') if k and dd > rr - 1 else B('deepslate_tiles'), 'roof')
    g.fill(tx, ttop + 14, tz, tx, ttop + 16, tz, B('lightning_rod', facing='up', powered=False) , 'trim')
    # roofs: steep main plus a front gable
    g.roof(x0 - 1, z0 - 1, x1 + 1, z1 + 1, top + 1, 'x', 2)
    g.roof(12, 9, 19, z1 + 2, top + 1, 'z', 2)
    tower = {(x, y, z): (c, g.role.get((x, y, z))) for (x, y, z), c in g.cells.items() if y > top and math.hypot(x - tx, z - tz) <= r + 1.2}
    g.build_roof(roof, wall=w, footprint=[(x0, z0, x1, z1, top)])
    for x in range(tx - r, tx + r + 1):
        for z in range(tz - r, tz + r + 1):
            if (x, z) in oct_:
                for y in range(top + 1, ttop + 1): g.set(x, y, z, *tower.get((x, y, z), (AIR, None)))
    for p, (c, ro) in tower.items(): g.set(*p, c, ro)
    g.window(15, top + 2, z1, 2, 2, 'south', win(g, cond)) ; g.window(x1, top + 2, 11, 2, 2, 'east', win(g, cond))
    chimney(g, 14, 8, top + 1, top + 11, 'bricks', d=2)
    # porch: front and right side
    P = [(x, z) for x in range(11, 22) for z in range(z1 + 1, z1 + 4)] + [(x, z) for x in range(x1 + 1, 22) for z in range(10, z1 + 1)]
    for x, z in P:
        g.set(x, 1, z, 'dark_oak_planks', 'floor')
        edge = x == 21 or z == z1 + 3
        g.set(x, 6, z, B('birch_slab', type='top'), 'trim')
        out = (x == 21) or (z == z1 + 3)
        g.set(x, 7, z, B(roof + ('_stairs' if out else '_slab'), **(dict(facing='west' if x == 21 and z != z1 + 3 else 'north', half='bottom', shape='straight') if out else dict(type='double'))), 'roof')
        if edge and (x, z) not in ((14, z1 + 3), (15, z1 + 3)): g.set(x, 2, z, B('birch_fence'), 'trim')
    for x, z in ((11, z1 + 3), (13, z1 + 3), (16, z1 + 3), (21, z1 + 3), (21, 14), (21, 10)):
        g.fill(x, 2, z, x, 5, z, B('quartz_pillar', axis='y'), 'wall')
    for x in (14, 15): g.set(x, 1, z1 + 4, B('stone_brick_stairs', facing='north', half='bottom', shape='straight'), 'trim')
    path(g, 14, z1 + 5, 15, D - 1)
    g.door(14, 2, z1, 'north', 'dark_oak', 'left', open=True); g.door(15, 2, z1, 'north', 'dark_oak', 'right', open=cond != 'boarded')
    for x in (14, 15): g.set(x, 4, z1, B('purple_stained_glass_pane'), 'glass')
    g.window(12, 3, z1, 1, 3, 'south', win(g, cond)); g.window(17, 3, z1, 1, 3, 'south', win(g, cond))
    for x in (13, 16): g.window(x, b + 2, z1, 2, 3, 'south', win(g, cond))
    for y in (3, b + 2):
        for x in (8, 12, 15): g.window(x, y, z0, 1, 3, 'north', win(g, cond))
        for z in (8, 12): g.window(x0, y, z - 1, 1, 3, 'west', win(g, cond))
        for z in (8, 12): g.window(x1, y, z, 1, 3, 'east', win(g, cond))
    # rooms
    iw = B('stripped_spruce_wood', axis='y')
    for y in (2, b + 1):
        g.fill(11, y, 7, 11, y + 3, 15, iw, 'wall'); g.fill(11, y, 13, 11, y + 2, 14, AIR); g.fill(7, y, 11, 10, y + 3, 11, iw, 'wall'); g.fill(8, y, 11, 8, y + 1, 11, AIR)
    g.fill(12, 2, 11, 17, 5, 11, iw, 'wall'); g.fill(14, 2, 11, 14, 3, 11, AIR); g.fill(12, b + 1, 10, 17, b + 4, 10, iw, 'wall'); g.fill(13, b + 1, 10, 13, b + 2, 10, AIR)
    steps(g, 17, 15, 'north', 2, 4, 'dark_oak'); g.set(17, b, 11, B('dark_oak_stairs', facing='north', half='bottom', shape='straight'), 'floor')
    for yy in range(b + 1, b + 4): g.set(17, yy, 11, AIR)
    for yy in (2, 3, 4, 5): g.set(17, yy, 11, iw, 'wall')
    for z in range(12, 16): g.set(16, b + 1, z, B('dark_oak_fence'), 'trim')
    room(g, 'lounge', 7, 2, 12, 10, 16); room(g, 'study', 7, 2, 7, 10, 10); room(g, 'kitchen', 12, 2, 7, 17, 10)
    room(g, 'bedroom', 7, b + 1, 12, 10, 16); room(g, 'bath', 7, b + 1, 7, 10, 10); room(g, 'bedroom', 12, b + 1, 7, 17, 9)
    room(g, 'study', 5, top + 1, 14, 9, 18)
    g.fill(9, 2, 17, 9, 5, 17, AIR); g.fill(5, b + 1, 15, 5, b + 1, 17, AIR)
    for y in range(b + 1, top): g.set(5, y, 17, B('ladder', facing='north'), 'furn'); g.set(5, y, 18, w(5, y, 18), 'wall')
    g.set(5, top, 17, B('spruce_trapdoor', facing='north', half='top', open=False), 'floor'); g.set(5, top + 1, 17, AIR); g.set(5, top + 2, 17, AIR)
    crates(g, [kind, 'utility', 'weapons'], [(7, b + 1, 7, 10, 10), (12, 2, 7, 17, 10), (5, top + 1, 14, 9, 18)])
    if cond in ('looted', 'overgrown'): g.blood(14, 2, 15, 9); g.body(9, b + 1, 13)
    g.tree(3, 5, 7, 2, 'oak', dead=True); g.tree(22, 23, 7, 3, 'oak')
    for i in range(0, W): 
        if i not in (13, 14, 15, 16) and g.rng.random() > .12: g.set(i, 1, D - 1, B('iron_bars'), 'fence')
    for x in (13, 16): g.fill(x, 1, D - 1, x, 2, D - 1, 'stone_brick_wall', 'fence')
    g.fence_line(0, 0, 0, D - 2, 'iron_bars', .15); g.fence_line(W - 1, 0, W - 1, D - 2, 'iron_bars', .15)
    return finish(g, cond, [(7, 2, 7, 17, 15), (7, b + 1, 7, 17, 15), (5, 2, 14, 9, 18), (5, b + 1, 14, 9, 18), (5, top + 1, 14, 9, 18), (11, 2, 17, 20, 18), (19, 2, 11, 20, 16)], (15, b + 4, 9, 4.2), alt)


def capecod(cond='boarded', seed=6, wall='white_concrete', other='calcite', roof='dark_oak', alt='spruce', shutter='dark_oak', kind='food', paint='red'):
    """Small Cape Cod cottage: steep roof with two dormers, centre chimney, side porch and picket fence."""
    W, D = 21, 22
    g = Grid(W, 18, D, seed)
    g.ground()
    x0, z0, x1, z1 = 3, 5, 15, 13
    w = mix(seed, wall, (other, .08))
    a, top = shell(g, x0, z0, x1, z1, 1, w, 1, corner='smooth_quartz', floor='birch_planks', base='bricks', ceil='birch_planks')
    g.roof(x0 - 1, z0 - 1, x1 + 1, z1 + 1, top, 'x', 2)
    for dx in (4, 10): g.roof(dx, 9, dx + 4, z1 + 1, top + 3, 'z', 2)
    g.build_roof(roof, wall=w, footprint=[(x0, z0, x1, z1, top)])
    for dx in (4, 10):
        for z in range(10, z1 + 1):
            for x in (dx + 1, dx + 2, dx + 3):
                for y in range(top + 1, g.top[(x, z)]):
                    if z == z1 or x != dx + 2: g.set(x, y, z, w(x, y, z), 'wall') if (z == z1 or z == z1 - 1) else None
        g.window(dx + 2, top + 2, z1, 1, 2, 'south', 'broken' if cond == 'burnt' else 'ok')
    chimney(g, 9, 9, 2, top + 7, 'bricks')
    g.door(9, 2, z1, 'north', 'warped', open=cond in ('looted', 'overgrown'))
    for x in (8, 9, 10): g.set(x, 1, z1 + 1, 'bricks', 'floor'); g.set(x, 1, z1 + 2, B('brick_stairs', facing='north', half='bottom', shape='straight'), 'trim')
    g.set(9, 4, z1 + 1, B(roof + '_slab', type='top'), 'trim'); g.set(8, 4, z1 + 1, B(roof + '_stairs', facing='east', half='bottom', shape='straight'), 'trim'); g.set(10, 4, z1 + 1, B(roof + '_stairs', facing='west', half='bottom', shape='straight'), 'trim')
    for x in (5, 12): g.window(x, 3, z1, 2, 2, 'south', win(g, cond), shutter); g.window(x, 3, z0, 2, 2, 'north', win(g, cond), shutter)
    for z in (7, 10): g.window(x0, 3, z, 2, 2, 'west', win(g, cond)); g.window(x1, 3, z, 2, 2, 'east', win(g, cond)) if z == 7 else None
    for x in (x0, x1): g.window(x, 7, 8, 3, 1, 'west' if x == x0 else 'east', win(g, cond))
    # screened side porch
    g.fill(16, 1, 6, 18, 1, 12, 'spruce_planks', 'floor'); g.fill(16, 5, 6, 18, 5, 12, B(roof + '_slab', type='bottom'), 'roof'); 
    for z in range(6, 13):
        for x in (16, 17, 18):
            if x == 18 or z in (6, 12):
                post = (x, z) in ((18, 6), (18, 12), (18, 9))
                for y in (2, 3, 4): g.set(x, y, z, B('birch_fence') if post or y == 2 else B('iron_bars') if g.rng.random() > .25 else AIR, 'trim')
    g.door(x1, 2, 11, 'west', 'spruce', open=True); g.fill(17, 2, 12, 17, 3, 12, AIR); g.set(17, 1, 13, B('spruce_stairs', facing='north', half='bottom', shape='straight'), 'trim'); g.seat(17, 2, 8, 'south', 'spruce')
    iw = B('smooth_quartz')
    g.fill(9, 2, 6, 9, 4, 11, iw, 'wall'); g.fill(9, 2, 9, 9, 4, 9, 'bricks', 'chimney'); g.fill(9, 2, 7, 9, 3, 7, AIR); g.fill(10, 2, 9, 14, 4, 9, iw, 'wall'); g.fill(12, 2, 9, 12, 3, 9, AIR)
    steps(g, 4, 12, 'north', 2, 3, 'birch'); g.set(4, 5, 9, B('birch_stairs', facing='north', half='bottom', shape='straight'), 'floor'); 
    for y in (6, 7): g.set(4, y, 9, AIR)
    g.set(4, 4, 9, B('birch_stairs', facing='south', half='top', shape='straight'), 'floor')
    room(g, 'lounge', 5, 2, 6, 8, 12); room(g, 'kitchen', 10, 2, 10, 14, 12); room(g, 'bath', 10, 2, 6, 14, 8)
    room(g, 'kids', 5, 6, 7, 13, 11)
    crates(g, [kind, 'utility'], [(5, 6, 7, 13, 11), (10, 2, 10, 14, 12)])
    if cond == 'boarded':
        g.crate(10, 2, 7, 'medical')
        for x in (7, 8, 10, 11): g.set(x, 2, z1 + 2, B('spruce_trapdoor', facing='south', half='bottom', open=True), 'fence') if x in (7, 11) else None
        g.sign(8, 3, z1 + 1, 'south', ['INFECTED', 'DO NOT OPEN'], 'spruce', 'red')
    if cond in ('looted', 'overgrown'): g.blood(9, 2, 12, 7); g.body(11, 2, 11)
    path(g, 8, z1 + 3, 10, D - 1, ('bricks', 'bricks', 'granite'))
    for i in range(W):
        if i not in (8, 9, 10) and g.rng.random() > .12: g.set(i, 1, D - 1, 'birch_fence', 'fence')
    g.fence_line(0, 0, 0, D - 2, 'birch_fence', .12); g.fence_line(W - 1, 0, W - 1, D - 2, 'birch_fence', .12); g.fence_line(0, 0, W - 1, 0, 'birch_fence', .12)
    for x in (4, 5, 6, 12, 13, 14): g.bush(x, z1 + 1, kind='flowering_azalea' if g.rng.random() < .4 else 'oak')
    g.tree(17, 17, 6, 2, 'cherry' if cond != 'burnt' else 'oak')
    return finish(g, cond, [(4, 2, 6, 14, 12), (4, 6, 6, 14, 12), (16, 2, 6, 17, 11)], (12, 7, 8, 3.8), alt)


def trailer(cond='looted', seed=7, wall='white_concrete', stripe='cyan_terracotta', kind='utility', paint='rust'):
    """Mobile home on blocks with a plank deck, awning, propane tank and a yard full of junk."""
    W, D = 23, 19
    g = Grid(W, 12, D, seed)
    g.ground()
    x0, z0, x1, z1 = 3, 4, 17, 9
    m = mix(seed, wall, ('light_gray_concrete', .15), ('brown_terracotta', .03))
    w = lambda x, y, z: B(stripe) if y == 3 else m(x, y, z)
    a, top = shell(g, x0, z0, x1, z1, 1, w, 1, floor='birch_planks', base='air', ceil='smooth_quartz')
    for x in range(x0, x1 + 1):
        for z in (z0, z1): g.set(x, 1, z, B('polished_andesite'), 'wall') ; g.set(x, 5, z, B('smooth_quartz_slab', type='bottom'), 'roof')
        for z in range(z0, z1 + 1): g.set(x, 5, z, B('light_gray_concrete' if g.rng.random() > .15 else 'brown_terracotta') if z not in (z0, z1) else B('smooth_quartz_slab', type='bottom'), 'roof')
    g.set(6, 6, 6, B('hopper', facing='down', enabled=True), 'trim'); g.set(14, 6, 7, B('lightning_rod', facing='up', powered=False), 'trim'); g.set(14, 7, 7, B('iron_trapdoor', facing='south', half='bottom', open=True, powered=False), 'trim')
    for x, n in ((4, 2), (8, 1), (14, 3)): g.window(x, 3, z1, n, 1, 'south', win(g, cond))
    for x, n in ((5, 2), (10, 1), (13, 2)): g.window(x, 3, z0, n, 1, 'north', win(g, cond))
    g.window(x0, 3, 6, 2, 1, 'west', win(g, cond)); g.window(x1, 3, 6, 2, 1, 'east', win(g, cond))
    g.door(11, 2, z1, 'north', 'birch', open=True)
    # deck and awning
    g.fill(8, 1, z1 + 1, 15, 1, 12, 'spruce_planks', 'floor')
    for x in range(8, 16):
        if x not in (11, 12): g.set(x, 2, 12, 'spruce_fence', 'trim')
        for z in range(z1 + 1, 13): 
            if g.rng.random() > .08: g.set(x, 4 if z > 11 else 5, z, B('spruce_slab', type='top' if z == 12 else 'bottom'), 'roof')
    for x in (8, 15): g.fill(x, 2, 12, x, 4, 12, 'spruce_fence', 'trim')
    for x in (11, 12): g.set(x, 1, 13, B('spruce_stairs', facing='north', half='bottom', shape='straight'), 'trim')
    g.seat(9, 2, 10, 'south', 'warped'); g.furn(14, 2, 11, B('smoker', facing='west', lit=False)); g.furn(13, 2, 10, B('barrel', facing='up', open=True))
    # propane tank, tyres, washing machine, fire pit
    for i in (0, 1, 2): g.set(18, 2, 6 + i, B('white_concrete') if i == 1 else B('smooth_quartz_stairs', facing='south' if i == 0 else 'north', half='top', shape='straight'), 'junk')
    g.set(18, 1, 6, 'stone_brick_wall', 'junk'); g.set(18, 1, 8, 'stone_brick_wall', 'junk')
    g.set(3, 1, 12, 'black_concrete', 'junk'); g.set(3, 2, 12, B('polished_blackstone_slab', type='bottom'), 'junk'); g.set(4, 1, 13, B('polished_blackstone_slab', type='bottom'), 'junk')
    g.set(5, 1, 11, B('blast_furnace', facing='south', lit=False), 'junk'); g.set(5, 1, 16, B('campfire', lit=False, facing='south', signal_fire=False, waterlogged=False), 'junk')
    for f, (x, z) in (('east', (3, 16)), ('south', (5, 14))): g.seat(x, 1, z, f, 'mangrove')
    iw = B('birch_planks')
    g.fill(8, 2, 5, 8, 4, 8, iw, 'wall'); g.fill(8, 2, 7, 8, 3, 7, AIR); g.fill(13, 2, 5, 13, 4, 8, iw, 'wall'); g.fill(13, 2, 8, 13, 3, 8, AIR)
    room(g, 'kitchenette', 9, 2, 5, 12, 8); room(g, 'bedroom', 4, 2, 5, 7, 8); room(g, 'living', 14, 2, 5, 16, 8)
    crates(g, [kind], [(4, 2, 5, 7, 8)])
    if cond == 'boarded': g.crate(16, 2, 8, 'weapons'); g.sign(12, 3, 10, 'south', ['', 'BITE = BULLET', 'NO EXCEPTIONS'], 'spruce', 'red')
    if cond in ('looted', 'overgrown'): g.blood(11, 2, 8, 6)
    car(g, 20, 1, 16, 'north', 'pickup', paint, 'burnt' if cond == 'burnt' else 'wreck')
    path(g, 11, 14, 12, D - 1, ('gravel', 'coarse_dirt', 'gravel'))
    g.tree(1, 3, 6, 2, 'oak', dead=True)
    g.fence_line(0, 0, W - 1, 0, 'spruce_fence', .3)
    return finish(g, cond, [(4, 2, 5, 16, 8), (8, 2, 10, 15, 11)], (6, 4, 6, 3.2), None)


HOUSES = [colonial, ranch, bungalow, suburban, victorian, capecod, trailer]

if __name__ == '__main__':
    for fn in HOUSES:
        for i, c in enumerate(CONDS): check(fn(c, seed=10 * i + 1), f'{fn.__name__} {c}')
