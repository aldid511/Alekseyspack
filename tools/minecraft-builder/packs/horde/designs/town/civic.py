"""Single buildings of a small town, each on its own lot with its own parking or yard."""
from townkit import *
from houses import win, path, driveway, CONDS
from shops import grocery, pharmacy, flat_roof, awning, checkout, tank, dumpster, aisles, sos


def paved(g, x0, z0, x1, z1, bays=None):
    """Parking lot. bays = (x start, x end, z start, z end, step): white lines along z."""
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1): g.set(x, 0, z, *asphalt(g, x, z))
    if bays:
        a, b, c, d, s = bays
        for x in range(a, b + 1, s):
            for z in range(c, d + 1):
                if g.role.get((x, 0, z)) == 'path' and g.rng.random() > .2: g.set(x, 0, z, 'white_concrete' if g.rng.random() > .3 else 'light_gray_concrete', 'path')


def curb(g):
    for x in range(g.W): g.set(x, 0, g.D - 1, *sidewalk(g, x, g.D - 1))


def box_(g, x0, z0, x1, z1, h, wall, floor, y=0, ceil='smooth_quartz', base=None):
    """Single tall room: floor at y, air h high, ceiling."""
    g.fill(x0, y, z0, x1, y, z1, floor, 'floor')
    g.walls(x0, y + 1, z0, x1, y + h + 1, z1, wall)
    g.fill(x0 + 1, y + 1, z0 + 1, x1 - 1, y + h, z1 - 1, AIR)
    g.fill(x0 + 1, y + h + 1, z0 + 1, x1 - 1, y + h + 1, z1 - 1, ceil, 'ceil')
    if base: g.walls(x0, y, z0, x1, y, z1, base)


def done(g, cond, rooms, hurt, holes=True, green=True):
    g.rooms = rooms
    x, y, z, r = hurt
    if cond == 'burnt': burn(g, x, y, z, r * 2); hole(g, x, y + 1, z, r)
    elif cond == 'overgrown': hole(g, x, y + 1, z, r * .9, edge=B('mossy_cobblestone')); vines(g, .42); moss(g, .6)
    elif cond == 'looted': hole(g, x, y + 1, z, r * .65); vines(g, .3)
    else: vines(g, .22)
    for x0, yy, z0, x1, z1 in rooms: litter(g, x0, yy, z0, x1, z1, .07); cobwebs(g, x0, yy, z0, x1, yy + 3, z1)
    g.plants({'overgrown': .85, 'looted': .5, 'boarded': .4, 'burnt': .3}[cond])
    g.connect()
    return g


def glass_row(g, xs, y0, y1, z, cond, side='south', fixed=None):
    for x in xs:
        for y in range(y0, y1 + 1):
            k = fixed or win(g, cond, .5)
            p = (x, y, z) if side in ('south', 'north') else (z, y, x)
            if k == 'boarded': g.set(*p, g.pick('spruce_planks', 'oak_planks', 'spruce_planks'), 'board')
            elif k == 'broken': g.set(*p, AIR) if g.rng.random() < .7 else g.set(*p, 'glass_pane', 'glass')
            else: g.set(*p, 'glass_pane', 'glass')


def pole_sign(g, x, z, h, c1, c2, lines, w=3):
    """Tall roadside sign facing the street."""
    g.fill(x, 1, z, x, h, z, B('andesite_wall'), 'trim')
    for a in range(-(w // 2), w // 2 + 1):
        for y in range(h + 1, h + 4): g.set(x + a, y, z, c1 if y != h + 2 else c2, 'trim')
    g.sign(x, h + 2, z + 1, 'south', lines, 'dark_oak', 'yellow', True)
    g.set(x + w // 2, h + 3, z, AIR) if g.rng.random() < .5 else None


def diner(cond='looted', seed=31, c='red_concrete', name="ROSIE'S"):
    """Chrome fifties diner: ribbon windows, counter with stools, booths, neon roof fin."""
    W, D = 25, 23
    g = Grid(W, 16, D, seed)
    g.ground(); paved(g, 0, 13, W - 1, D - 2, (2, 22, 17, 20, 4)); curb(g)
    x0, z0, x1, z1 = 3, 3, 20, 11
    m = mix(seed, 'light_gray_concrete', ('polished_andesite', .12))
    w = lambda x, y, z: B(c) if y in (1, 4) else B('smooth_quartz') if y == 5 else m(x, y, z)
    box_(g, x0, z0, x1, z1, 4, w, 'polished_diorite', base='smooth_stone')
    for x in range(x0 + 1, x1, 1):  # checker floor
        for z in range(z0 + 1, z1): g.set(x, 0, z, 'white_concrete' if (x + z) % 2 else 'black_concrete' if c != 'red_concrete' else 'red_concrete', 'floor')
    for x, z in ((x0, z0), (x1, z0), (x0, z1), (x1, z1)):
        g.fill(x, 1, z, x, 5, z, AIR); g.set(x, 0, z, 'smooth_stone', 'floor')
        ix, iz = x + (1 if x == x0 else -1), z + (1 if z == z0 else -1)
        for y in range(1, 6): g.set(ix, y, iz, w(ix, y, iz), 'wall')
    glass_row(g, range(5, 11), 2, 3, z1, cond); glass_row(g, range(14, 19), 2, 3, z1, cond)
    glass_row(g, range(5, 10), 2, 3, x0, cond, 'west'); glass_row(g, range(5, 10), 2, 3, x1, cond, 'east')
    g.fill(x0, 6, z0, x1, 6, z1, lambda x, y, z: B('smooth_quartz_slab', type='bottom') if x in (x0, x1) or z in (z0, z1) else B('light_gray_concrete'), 'roof')
    for x, z in ((x0, z0), (x1, z0), (x0, z1), (x1, z1)): g.set(x, 6, z, AIR)
    # entry vestibule with the fin
    g.fill(11, 1, z1, 13, 4, z1 + 1, lambda x, y, z: B(c), 'wall'); g.fill(12, 1, z1, 12, 3, z1 + 1, AIR); g.fill(11, 5, z1, 13, 6, z1 + 1, 'smooth_quartz', 'wall')
    g.door(12, 1, z1 + 1, 'north', 'birch', open=cond != 'boarded'); g.set(12, 0, z1 + 1, 'smooth_stone', 'floor')
    for i in range(6): 
        g.fill(12, 7 + i, z1 + 1 - i // 2, 12, 7 + i, z1 - 1 - i // 2, c if i % 2 else 'yellow_concrete', 'trim')
    for i, l in enumerate((['', name, 'DINER'], ['', 'EAT HERE'])): g.sign(11 + i * 2, 4, z1 + 2, 'south', l, 'dark_oak', 'yellow', True)
    # inside: counter and stools, booths along the glass, kitchen strip
    for x in range(6, 18):
        g.furn(x, 1, 7, B('smooth_quartz') if x not in (6, 17) else AIR)
        if x % 2 and 6 < x < 17: g.furn(x, 1, 8, B('crimson_slab' if c == 'red_concrete' else 'warped_slab', type='bottom'))
        if x % 5 == 0: g.furn(x, 2, 7, B('candle', candles=2, lit=False, waterlogged=False)) 
    g.counter(6, 1, 4, 'south', 'fdosodcocd', 'polished_andesite', 'birch')
    for x in (5, 8, 15, 18):
        if x < 18: g.seat(x - 1 if x > 5 else 5, 1, 10, 'east', 'mangrove')
        px = {5: 6, 8: 8, 15: 15, 18: 17}[x]
        g.furn(px, 1, 10, B('smooth_quartz_slab', type='top')); g.seat(px + 1, 1, 10, 'west', 'mangrove')
    g.furn(18, 1, 8, B('jukebox', has_record=False)); g.door(4, 1, z0, 'south', 'birch', open=True)
    crates(g, ['food', 'food'] if cond != 'boarded' else ['food', 'weapons'], [(5, 1, 4, 18, 6), (5, 1, 8, 18, 10)])
    pole_sign(g, 22, 19, 6, c, 'yellow_concrete', ['', name, 'OPEN 24 HRS'])
    if cond in ('looted', 'overgrown'): g.blood(12, 1, 9, 8); g.body(10, 1, 9)
    if cond == 'boarded': g.sign(14, 3, z1 + 1, 'south', ['', 'NO FOOD.', 'NO MERCY.'], 'spruce', 'red')
    car(g, 4, 1, 14, 'south', 'sedan', g.pick('tan', 'blue', 'silver'), 'burnt' if cond == 'burnt' else 'wreck'); car(g, 16, 1, 14, 'south', 'pickup', 'rust', 'wreck')
    dumpster(g, 7, 1); g.tree(1, 4, 6, 2, 'oak', dead=True); g.tree(23, 5, 6, 2, 'oak')
    return done(g, cond, [(5, 1, 4, 18, 10)], (14, 5, 7, 3.4))


def gas(cond='burnt', seed=32, c='red_concrete', c2='white_concrete'):
    """Corner gas station: canopy over two pump islands, small store and a price board."""
    W, D = 27, 25
    g = Grid(W, 14, D, seed)
    g.ground(); paved(g, 0, 4, W - 1, D - 2); curb(g)
    x0, z0, x1, z1 = 2, 2, 14, 9
    m = mix(seed, c2, ('calcite', .16)); w = lambda x, y, z: B(c) if y == 5 else m(x, y, z)
    box_(g, x0, z0, x1, z1, 4, w, 'smooth_quartz', base='smooth_stone')
    flat_roof(g, x0, z0, x1, z1, 5, w, 'smooth_quartz', para=0)
    glass_row(g, [3, 4, 5, 6, 10, 11, 12, 13], 1, 3, z1, cond); g.door(8, 1, z1, 'north', 'birch', open=True); g.set(7, 1, z1, c2, 'wall'); g.set(9, 1, z1, c2, 'wall')
    aisles(g, 'grocery', 4, 5, 12, 7, gap=3); checkout(g, 4, 8, 'south', 'smooth_quartz', 2)
    for x in range(3, 12): 
        g.furn(x, 1, 3, 'white_concrete'); g.furn(x, 2, 3, B('light_blue_stained_glass') if g.rng.random() < .6 else AIR)
    # canopy
    a0, b0, a1, b1 = 5, 13, 21, 20
    for x in range(a0, a1 + 1):
        for z in range(b0, b1 + 1):
            e = x in (a0, a1) or z in (b0, b1)
            g.set(x, 6, z, B(c if (e and x % 4) else 'white_concrete') if e else B('smooth_quartz_slab', type='top'), 'roof')
            if not e: g.set(x, 7, z, B('light_gray_concrete') if g.rng.random() > .1 else B('gravel'), 'roof')
            else: g.set(x, 7, z, B('smooth_quartz_slab', type='bottom'), 'roof')
    for x in (8, 18):
        for z in range(15, 19): g.set(x, 1, z, B('smooth_stone_slab', type='bottom'), 'trim')
        for z in (15, 18): g.fill(x, 1, z, x, 5, z, 'smooth_quartz', 'wall')
        for z in (16, 17):
            if g.rng.random() < .85:
                g.set(x, 1, z, c, 'junk'); g.set(x, 2, z, B('polished_blackstone'), 'junk'); g.set(x, 3, z, B('smooth_quartz_slab', type='bottom'), 'junk')
                g.set(x + 1, 2, z, B('lever', face='wall', facing='east', powered=g.rng.random() < .5), 'junk')
    pole_sign(g, 24, 21, 5, c, 'white_concrete', ['REGULAR 9.89', 'CASH ONLY', 'NO GAS'])
    car(g, 12, 1, 14, 'south', 'suv', 'blue', 'burnt' if cond == 'burnt' else 'wreck'); car(g, 21, 1, 12, 'south', 'van', 'white', 'wreck') if cond != 'boarded' else None
    crates(g, ['food', 'utility'], [(3, 1, 3, 13, 8)] * 2)
    dumpster(g, 17, 4); g.set(20, 1, 3, B('barrel', facing='up', open=False), 'junk'); g.set(21, 1, 3, 'red_terracotta', 'junk'); g.set(21, 2, 3, 'red_terracotta', 'junk')
    if cond in ('looted', 'overgrown'): g.blood(8, 1, 8, 7)
    if cond == 'boarded':
        for x in range(4, 13): g.set(x, 1, 11, g.pick(B('sandstone_wall'), B('smooth_sandstone_slab', type='double')), 'fence') if x != 8 else None
        g.sign(9, 3, z1 + 1, 'south', ['', 'PUMPS ARE', 'RIGGED'], 'spruce', 'red')
    return done(g, cond, [(3, 1, 3, 13, 8)], (15, 6, 16, 3.8))


def clinic(cond='overgrown', seed=33):
    """Urgent care clinic: waiting room, front desk, exam rooms, ambulance bay and a triage tent outside."""
    W, D = 29, 25
    g = Grid(W, 14, D, seed)
    g.ground(); paved(g, 16, 13, W - 1, D - 2, (17, 27, 18, 21, 5)); curb(g)
    x0, z0, x1, z1 = 3, 3, 23, 13
    m = mix(seed, 'white_concrete', ('calcite', .16)); w = lambda x, y, z: B('cyan_concrete' if y == 4 else 'light_gray_concrete') if y in (1, 4) else m(x, y, z)
    box_(g, x0, z0, x1, z1, 4, w, 'smooth_quartz', base='smooth_stone')
    flat_roof(g, x0, z0, x1, z1, 5, w, 'smooth_quartz', para=1)
    for x in range(6, 11):  # red cross board on the roof edge
        for y in range(8, 13): g.set(x, y, z1, 'red_concrete' if x == 8 and 8 < y < 12 or y == 10 and 6 < x < 10 else 'white_concrete', 'trim')
    glass_row(g, [4, 5, 6, 10, 11, 12], 2, 3, z1, cond); glass_row(g, [15, 16, 19, 20, 21], 3, 3, z1, cond)
    g.door(8, 1, z1, 'north', 'birch', 'left', open=True); 
    glass_row(g, [5, 6, 9, 10], 2, 3, x0, cond, 'west'); glass_row(g, [5, 6, 13, 14, 17, 18, 21], 3, 3, z0, cond, 'north')
    # porch roof
    for x in range(6, 12):
        for z in range(z1 + 1, z1 + 4): g.set(x, 4, z, B('smooth_quartz_slab', type='top'), 'roof')
    for x in (6, 11): g.fill(x, 1, z1 + 3, x, 3, z1 + 3, B('andesite_wall'), 'trim')
    path(g, 7, z1 + 1, 10, D - 2, ('smooth_stone', 'andesite', 'smooth_stone'))
    # inside: waiting room west, corridor, four exam rooms, store
    iw = 'smooth_quartz'
    g.fill(13, 1, z0 + 1, 13, 4, z1 - 1, iw, 'wall'); g.fill(14, 1, 8, x1 - 1, 4, 8, iw, 'wall'); g.fill(18, 1, z0 + 1, 18, 4, 7, iw, 'wall'); g.fill(18, 1, 11, 18, 4, z1 - 1, iw, 'wall'); g.fill(14, 1, 10, x1 - 1, 4, 10, iw, 'wall')
    g.door(13, 1, 9, 'east', 'birch', open=True); g.fill(16, 1, 8, 16, 2, 8, AIR); g.door(20, 1, 8, 'north', 'birch', open=False); g.door(16, 1, 10, 'south', 'birch', open=True); g.fill(20, 1, 10, 20, 2, 10, AIR)
    for x in range(5, 11): g.furn(x, 1, 7, 'smooth_quartz' if x not in (5, 10) else 'cyan_concrete')
    g.furn(7, 2, 7, B('light_gray_stained_glass_pane')); g.seat(7, 1, 6, 'south', 'polished_andesite'); g.books(5, 1, 4, 'south', 3, 3)
    for z in (9, 10, 11): g.seat(4, 1, z, 'east', 'warped')
    for x in (10, 11, 12): g.seat(x, 1, 10, 'south', 'warped') if x != 10 else None
    def exam(ax, az, bx, bz, f):
        g.bed(ax, 1, az, f, 'white'); g.furn(bx, 1, bz, B('brewing_stand', has_bottle_0=True, has_bottle_1=False, has_bottle_2=False) if g.rng.random() < .5 else B('cauldron')); 
    exam(15, 4, 17, 4, 'south'); exam(22, 4, 19, 4, 'south'); exam(14, 12, 17, 12, 'east'); 
    room(g, 'storage', 19, 1, 11, 22, 12)
    for x, c in ((17, 'light_blue'), (19, 'lime')): g.furn(x, 1, 6, B(c + '_stained_glass_pane')); g.furn(x, 2, 6, B(c + '_stained_glass_pane'))
    crates(g, ['medical', 'medical', 'medical'], [(19, 1, 11, 22, 12), (14, 1, 4, 17, 7), (4, 1, 4, 12, 6)])
    # triage tent and body bags on the lawn
    for z in range(17, 21):
        for i, x in enumerate(range(1, 6)):
            y = (1, 2, 3, 2, 1)[i]
            g.set(x, y, z, 'white_wool' if g.rng.random() > .1 else AIR, 'tent')
            if i in (1, 3): g.set(x, 1, z, AIR)
    g.bed(3, 1, 18, 'south', 'white')
    for x in (12, 14): 
        for z in (17, 20): g.set(x, 1, z, B('black_carpet'), 'mess'); g.set(x, 1, z + 1, B('black_carpet'), 'mess')
    van = 'burnt' if cond == 'burnt' else 'ok' if cond == 'boarded' else 'wreck'
    car(g, 26, 1, 14, 'south', 'van', 'white', van); g.set(25, 3, 16, 'red_stained_glass_pane', 'car') if g.empty(25, 4, 16) else None
    if van != 'burnt':
        for a in (25, 27): g.set(a, 2, 15, 'red_concrete', 'car')
    if cond in ('looted', 'overgrown'): g.blood(8, 1, 12, 9); g.blood(17, 1, 9, 6); g.body(15, 1, 9)
    if cond == 'boarded': g.sign(10, 3, z1 + 1, 'south', ['', 'NO BITTEN', 'PAST THIS DOOR'], 'spruce', 'red')
    g.tree(1, 9, 6, 2, 'birch'); g.tree(26, 7, 6, 2, 'birch')
    return done(g, cond, [(4, 1, 4, 12, 12), (14, 1, 4, 22, 12)], (19, 5, 6, 3.6))


def townhall(cond='boarded', seed=34):
    """Courthouse: columns, broad steps, clock tower. The town's last stand happened on its steps."""
    W, D = 31, 29
    g = Grid(W, 34, D, seed)
    g.ground(); curb(g)
    x0, z0, x1, z1 = 4, 4, 26, 17
    w = mix(seed, 'bricks', ('granite', .1), ('mud_bricks', .06)); T = 'smooth_quartz'
    L = shell(g, x0, z0, x1, z1, 2, w, 2, corner='quartz_bricks', floor='dark_oak_planks', base='stone_bricks', h=4, ceil='birch_planks', band=B(T))
    a, b, top = L
    g.fill(x0 + 1, a, z0 + 1, x1 - 1, a, z1 - 1, lambda x, y, z: B('polished_diorite' if (x + z) % 2 else 'polished_andesite'), 'floor')
    g.roof(x0 - 1, z0 - 1, x1 + 1, z1 + 1, top + 1, 'x', 1, 'hip')
    g.roof(9, 10, 21, z1 + 5, top + 1, 'z', 1)
    g.build_roof('deepslate_tile', wall=B(T), footprint=[(10, z1, 20, z1 + 4, top)])
    # portico
    g.fill(10, 1, z1 + 1, 20, 2, z1 + 4, 'stone_bricks', 'floor')
    for i, z in enumerate((z1 + 5, z1 + 6)):
        for x in range(11, 20): g.set(x, 2 - i, z, B('stone_brick_stairs', facing='north', half='bottom', shape='straight'), 'trim'); g.set(x, 1, z1 + 5, 'stone_bricks', 'floor')
    for x in (10, 13, 17, 20):
        g.fill(x, 3, z1 + 4, x, top - 1, z1 + 4, B('quartz_pillar', axis='y'), 'wall'); g.set(x, 3, z1 + 4, 'chiseled_quartz_block', 'wall'); g.set(x, top - 1, z1 + 4, 'chiseled_quartz_block', 'wall')
    g.fill(10, top, z1 + 1, 20, top, z1 + 4, T, 'ceil')
    g.door(14, 3, z1, 'north', 'dark_oak', 'left', open=cond != 'boarded'); g.door(15, 3, z1, 'north', 'dark_oak', 'right', open=cond in ('looted', 'overgrown')); g.fill(14, 5, z1, 15, 5, z1, B('glass_pane'), 'glass')
    for y in (a + 2, b + 2):
        for x in (6, 8, 11, 18, 22, 24): g.window(x, y, z1, 1, 3, 'south', win(g, cond)); g.window(x, y, z0, 1, 3, 'north', win(g, cond))
        for z in (6, 9, 12, 15): g.window(x0, y, z, 1, 3, 'west', win(g, cond)); g.window(x1, y, z, 1, 3, 'east', win(g, cond))
    # clock tower over the middle
    ty = top + 1
    g.walls(13, ty, 8, 17, ty + 12, 12, w); g.fill(14, ty, 9, 16, ty + 12, 11, AIR)
    for x in (13, 17):
        for z in (8, 12): g.fill(x, ty, z, x, ty + 13, z, 'quartz_bricks', 'wall')
    for yy in (ty + 7, ty + 13): g.walls(12, yy, 7, 18, yy, 13, B('smooth_quartz_slab', type='top'), 'trim'); g.walls(13, yy, 8, 17, yy, 12, T)
    for side, (x, z) in (('south', (15, 12)), ('north', (15, 8))):
        for a_ in (-1, 0, 1):
            for c_ in (-1, 0, 1): g.set(x + a_, ty + 10 + c_, z, 'white_concrete', 'wall')
        dz = 1 if side == 'south' else -1
        g.set(x, ty + 11, z + dz, B('polished_blackstone_button', face='wall', facing=side, powered=False), 'trim'); g.set(x, ty + 10, z, 'black_concrete', 'wall'); g.set(x + dz, ty + 10, z, 'black_concrete', 'wall')
    for x, s in ((13, 'west'), (17, 'east')):
        for z in (9, 10, 11): g.fill(x, ty + 9, z, x, ty + 11, z, 'white_concrete', 'wall')
        g.set(x, ty + 10, 10, 'black_concrete', 'wall'); g.set(x, ty + 11, 10, 'black_concrete', 'wall')
    for i in range(4): 
        for x in range(12 + i, 19 - i):
            for z in range(7 + i, 14 - i):
                if x in (12 + i, 18 - i) or z in (7 + i, 13 - i):
                    f = 'east' if x == 12 + i else 'west' if x == 18 - i else 'south' if z == 7 + i else 'north'
                    g.set(x, ty + 14 + i, z, B('waxed_oxidized_cut_copper_stairs', facing=f, half='bottom', shape='straight') if i < 3 else B('waxed_oxidized_copper'), 'roof')
    g.set(15, ty + 18, 10, B('lightning_rod', facing='up', powered=False), 'trim'); g.set(15, ty + 8, 10, B('bell', attachment='ceiling', facing='north', powered=False), 'furn'); g.set(15, ty + 9, 10, 'dark_oak_planks', 'ceil')
    # inside
    iw = B('stripped_dark_oak_wood', axis='y')
    y = a + 1
    for x in (11, 19): g.fill(x, y, z0 + 1, x, y + 3, z1 - 1, iw, 'wall'); g.fill(x, y, 13, x, y + 2, 14, AIR); g.fill(x, y, 7, x, y + 1, 7, AIR)
    for x in (13, 17): 
        for z in (8, 12): g.fill(x, y, z, x, y + 3, z, B('quartz_pillar', axis='y'), 'wall')
    steps(g, 13, 6, 'east', y, 5, 'dark_oak', width=1); steps(g, 13, 5, 'east', y, 5, 'dark_oak')
    room(g, 'study', 5, y, 5, 10, 10); room(g, 'storage', 5, y, 11, 10, 16); room(g, 'study', 20, y, 5, 25, 10); room(g, 'lounge', 20, y, 11, 25, 16)
    for x in range(14, 17): g.furn(x, y, 10, 'dark_oak_planks')
    y = b + 1
    g.fill(11, y, z0 + 1, 11, y + 3, z1 - 1, iw, 'wall'); g.fill(11, y, 10, 11, y + 2, 11, AIR)
    for x in range(13, 18): g.set(x, y, 7, 'dark_oak_fence', 'trim')
    for x in range(20, 25): g.furn(x, y, 7, B('dark_oak_slab', type='top')); g.seat(x, y, 6, 'south', 'mangrove') if x % 2 == 0 else None  # council bench
    for z in (10, 12, 14):
        for x in range(18, 25): g.seat(x, y, z, 'north', 'spruce') if g.rng.random() < .8 and x != 21 else None
    room(g, 'study', 5, y, 5, 10, 15)
    for i in range(b + 1, ty + 9 - 1): g.set(15, i, 11, B('ladder', facing='north'), 'furn') if i > top - 1 else None
    crates(g, ['weapons', 'medical', 'food', 'utility'], [(20, b + 1, 5, 25, 15), (5, a + 1, 11, 10, 16), (20, a + 1, 11, 25, 16), (5, b + 1, 5, 10, 15)])
    # sandbags and wire on the steps
    if True:
        for x in range(7, 24):
            if x in (15, 16): continue
            if g.rng.random() < .88: g.set(x, 1, 25, g.pick('smooth_sandstone', 'smooth_sandstone', B('sandstone_wall')), 'fence')
            if g.rng.random() < .5: g.set(x, 2, 25, g.pick(B('smooth_sandstone_slab', type='bottom'), B('sandstone_wall')), 'fence')
        for x in (3, 5, 26, 28): g.set(x, 1, 26, B('spruce_fence'), 'fence'); g.set(x + (1 if x < 15 else -1), 1, 26, 'cobweb', 'fence')
        g.sign(12, 2, 26, 'south', ['', 'SAFE ZONE 3', 'FALL BACK HERE'], 'spruce', 'red') if not g.empty(12, 2, 25) else None
    for _ in range(5): g.body(g.rng.randrange(6, 25), 1, 27)
    path(g, 12, z1 + 7, 18, D - 2, ('stone_bricks', 'cracked_stone_bricks', 'andesite'))
    g.fill(27, 1, 22, 27, 9, 22, 'andesite_wall', 'trim'); 
    for y in (7, 8, 9): g.set(28, y, 22, B('red_wool') if y != 8 else B('white_wool'), 'trim'); g.set(29, y, 22, B('blue_wool') if y > 7 else B('white_wool'), 'trim') if g.rng.random() < .7 else None
    g.tree(2, 22, 7, 3, 'oak'); g.tree(29, 8, 7, 2, 'oak'); 
    return done(g, cond, [(5, a + 1, 5, 25, 16), (5, b + 1, 5, 25, 16)], (22, b + 3, 8, 4.6))


def firetruck(g, x, z, f, state='rust'):
    """Fire engine, 11 long and 3 wide. (x, z) = middle of the rear."""
    r = g.rng
    red = 'red_concrete' if state != 'burnt' else 'blackstone'
    def put(a, b, h, k):
        px, pz = g.at(x, z, f, a, b); g.set(px, 1 + h, pz, B(k) if isinstance(k, str) else k, 'car')
    for b in range(11):
        for a in (-1, 0, 1):
            put(a, b, 0, 'black_concrete' if a and b in (1, 2, 8) else red)
            put(a, b, 1, red if (b + abs(a)) % 3 or b > 7 else 'polished_andesite')
            if b < 7: put(a, b, 2, 'smooth_quartz' if a else red)
            elif b in (8, 9): put(a, b, 2, 'gray_stained_glass' if a or b == 9 else AIR); put(a, b, 3, B('red_nether_brick_slab', type='bottom'))
            elif b == 7: put(a, b, 2, red); put(a, b, 3, B('red_nether_brick_slab', type='bottom'))
        if b < 8: put(0, b, 3, B('iron_bars'))
    for a in (-1, 0, 1): put(a, 10, 2, 'gray_stained_glass'); put(a, 10, 3, B('red_nether_brick_slab', type='bottom'))
    put(-1, 9, 4, B('blue_stained_glass_pane')); put(1, 9, 4, B('red_stained_glass_pane'))


def firehouse(cond='looted', seed=35):
    """Two-bay firehouse with a hose tower, an engine in one bay, bunk room and pole upstairs."""
    W, D = 25, 25
    g = Grid(W, 24, D, seed)
    g.ground(); paved(g, 3, 18, 17, D - 2); curb(g)
    w = mix(seed, 'bricks', ('granite', .1), ('mud_bricks', .08)); T = 'smooth_quartz'
    x0, z0, x1, z1 = 3, 3, 17, 17
    box_(g, x0, z0, x1, z1, 5, w, 'smooth_stone', base='stone_bricks', ceil='spruce_planks')
    g.walls(x0, 7, z0, x1, 11, z1, w); g.fill(x0 + 1, 7, z0 + 1, x1 - 1, 10, z1 - 1, AIR); g.fill(x0 + 1, 11, z0 + 1, x1 - 1, 11, z1 - 1, T, 'ceil')
    g.walls(x0, 6, z0, x1, 6, z1, T)
    flat_roof(g, x0, z0, x1, z1, 11, w, 'smooth_stone')
    # bays
    for i, bx in enumerate((5, 11)):
        for x in range(bx, bx + 5):
            for y in range(1, 6): g.set(x, y, z1, AIR)
            g.set(x, 5, z1, B(T))
        shut = (i == 0) == (cond != 'boarded') or cond == 'boarded'
        if shut:
            for x in range(bx, bx + 5):
                for y in range(1, 5):
                    if not (cond in ('looted', 'overgrown') and x == bx + 2 and y < 3): g.set(x, y, z1, B('gray_stained_glass') if y == 3 and x % 2 else B('red_concrete'), 'door')
        else:
            for x in range(bx, bx + 5): g.set(x, 4, z1, 'red_concrete', 'door')
    if cond == 'boarded': g.fill(7, 1, z1, 7, 2, z1, AIR)
    for x in (4, 10, 16): g.fill(x, 1, z1, x, 5, z1, 'stone_bricks', 'wall')
    for x in (5, 8, 11, 14): g.window(x, 8, z1, 2, 2, 'south', win(g, cond)); g.window(x, 8, z0, 2, 2, 'north', win(g, cond))
    for z in (5, 9, 13): g.window(x0, 8, z, 2, 2, 'west', win(g, cond)); g.window(x0, 3, z, 2, 2, 'west', win(g, cond))
    g.sign(10, 7, z1 + 1, 'south', ['', 'ENGINE CO. 7'], 'dark_oak', 'yellow', True)
    # hose tower
    g.walls(18, 0, 5, 22, 18, 9, w); g.fill(19, 0, 6, 21, 0, 8, 'smooth_stone', 'floor'); g.fill(19, 1, 6, 21, 17, 8, AIR); g.walls(18, 18, 5, 22, 18, 9, T); g.fill(19, 18, 6, 21, 18, 8, 'spruce_planks', 'ceil')
    for x, z in ((18, 5), (22, 5), (18, 9), (22, 9)): g.set(x, 19, z, 'stone_brick_wall', 'trim')
    for yy in (13, 14, 15, 16):
        for x in (19, 21): g.set(x, yy, 9, AIR); g.set(x, yy, 5, AIR)
    for y in range(1, 19): g.set(19, y, 6, B('ladder', facing='south'), 'furn')
    for x in (20, 21): g.fill(x, 9, 7, x, 17, 7, B('chain', axis='y'), 'furn')
    g.fill(17, 1, 7, 18, 2, 7, AIR); g.fill(18, 7, 7, 17, 8, 7, AIR); g.fill(19, 6, 7, 21, 6, 8, 'spruce_planks', 'floor')
    # inside
    firetruck(g, 13, 5, 'south', 'burnt' if cond == 'burnt' else 'rust')
    room(g, 'garage', 4, 1, 4, 10, 8)
    for z in range(9, 15): g.furn(4, 1, z, B('dark_oak_fence') if z % 2 else B('barrel', facing='east', open=False)); g.furn(4, 2, z, B('red_wool') if z % 2 else AIR)
    g.set(9, 6, 10, AIR); g.fill(9, 1, 10, 9, 8, 10, B('chain', axis='y'), 'furn')
    iw = B('white_terracotta')
    g.fill(4, 7, 11, 16, 10, 11, iw, 'wall'); g.fill(12, 7, 11, 12, 8, 11, AIR)
    for x in (4, 7, 10, 13): g.bed(x, 7, 13, 'south', g.pick('red', 'gray', 'red')); g.furn(x + 1, 7, 12, B('barrel', facing='up', open=g.rng.random() < .4))
    room(g, 'kitchen', 4, 7, 4, 9, 9); room(g, 'living', 11, 7, 4, 16, 10)
    crates(g, ['utility', 'medical', 'weapons'], [(4, 1, 4, 10, 15), (11, 7, 4, 16, 10), (4, 7, 12, 16, 16)])
    if cond in ('looted', 'overgrown'): g.blood(8, 1, 15, 7); g.body(6, 1, 11)
    if cond == 'boarded': g.sign(9, 2, z1 + 1, 'south', ['', 'CREW OF 7', '3 LEFT'], 'spruce', 'red')
    g.tree(21, 14, 7, 2, 'oak'); g.set(20, 1, 21, 'red_concrete', 'trim'); g.set(20, 2, 21, B('red_nether_brick_slab', type='bottom'), 'trim')
    return done(g, cond, [(4, 1, 4, 16, 16), (4, 7, 4, 16, 16)], (7, 9, 7, 3.8))


def autoshop(cond='looted', seed=36):
    """Repair garage: tin walls, roll-up doors, a car on the lift, tyre stacks and a fenced scrap yard."""
    W, D = 27, 24
    g = Grid(W, 14, D, seed)
    g.ground(); paved(g, 0, 3, W - 1, D - 2); curb(g)
    m = mix(seed, 'light_blue_terracotta' if seed % 2 else 'cyan_terracotta', ('brown_terracotta', .08)); w = lambda x, y, z: B('stone_bricks') if y < 2 else B('white_concrete') if y == 5 else m(x, y, z)
    x0, z0, x1, z1 = 2, 4, 18, 14
    box_(g, x0, z0, x1, z1, 5, w, 'smooth_stone', ceil='light_gray_concrete')
    g.roof(x0 - 1, z0 - 1, x1 + 1, z1 + 1, 7, 'x', 1); g.build_roof('polished_andesite', wall=w, footprint=[(x0, z0, x1, z1, 6)])
    for i, bx in enumerate((3, 8)):
        for x in range(bx, bx + 4):
            for y in range(1, 5): g.set(x, y, z1, AIR if (i == 0 or y < 4) and cond != 'boarded' or cond == 'boarded' and i == 0 and x == bx and y < 3 else B('polished_andesite' if y % 2 else 'andesite'), 'door')
    g.fill(13, 1, z0 + 1, 13, 5, z1 - 1, 'smooth_quartz', 'wall'); g.door(13, 1, 10, 'west', 'birch', open=True)
    g.door(16, 1, z1, 'north', 'birch', open=cond != 'boarded'); glass_row(g, [14, 15, 17], 2, 3, z1, cond); glass_row(g, [6, 7, 11, 12], 3, 3, x1, cond, 'east'); glass_row(g, [4, 5, 9, 10], 4, 4, z0, cond, 'north')
    room(g, 'study', 14, 1, 5, 17, 13); room(g, 'garage', 3, 1, 5, 12, 7)
    # car on a lift
    car(g, 9, 3, 7, 'south', 'sedan', g.pick('red', 'green', 'white'), 'rust')
    for a, b in ((8, 8), (10, 8), (8, 11), (10, 11)): g.fill(a, 1, b, a, 2, b, B('andesite_wall'), 'furn')
    for x, z, h in ((4, 9, 3), (4, 11, 2), (12, 13, 2)): g.fill(x, 1, z, x, h, z, 'black_concrete', 'junk')
    car(g, 5, 1, 15, 'south', 'pickup', 'rust', 'wreck') if cond != 'boarded' else None
    # scrap yard
    for z in range(4, 17): g.set(25, 1, z, B('iron_bars'), 'fence') if g.rng.random() > .1 else None; g.set(25, 2, z, B('iron_bars'), 'fence') if g.rng.random() > .2 else None
    for x in range(19, 26): g.set(x, 1, 4, B('iron_bars'), 'fence'); g.set(x, 2, 4, B('iron_bars'), 'fence') if g.rng.random() > .2 else None
    car(g, 22, 1, 6, 'south', 'sedan', 'rust', 'wreck'); car(g, 22, 4, 6, 'south', 'van', 'silver', 'burnt')
    for x, z, h in ((20, 14, 3), (21, 15, 2), (23, 15, 3), (20, 15, 1)): g.fill(x, 1, z, x, h, z, 'black_concrete', 'junk')
    g.sign(12, 5, z1 + 1, 'south', ['', "MURPHY'S", 'AUTO REPAIR'], 'dark_oak', 'yellow', True)
    pole_sign(g, 22, 21, 5, 'orange_concrete', 'white_concrete', ['', 'TIRES', 'BRAKES'])
    crates(g, ['utility', 'utility', 'weapons'], [(3, 1, 5, 12, 13), (14, 1, 5, 17, 13), (3, 1, 9, 7, 13)])
    if cond in ('looted', 'overgrown'): g.blood(10, 1, 13, 7)
    if cond == 'boarded': g.sign(4, 3, z1 + 1, 'south', ['', 'WE HAVE FUEL', 'TRADE ONLY'], 'spruce', 'red')
    return done(g, cond, [(3, 1, 5, 12, 13), (14, 1, 5, 17, 13)], (15, 6, 7, 3.2))


def cinema(cond='overgrown', seed=37, c='bricks'):
    """The Orpheum: lit marquee, tall vertical sign, lobby bar and an auditorium with a torn screen."""
    W, D = 23, 31
    g = Grid(W, 22, D, seed)
    g.ground(); curb(g)
    for x in range(W): 
        for z in (D - 3, D - 2): g.set(x, 0, z, *sidewalk(g, x, z))
    x0, z0, x1, z1 = 2, 2, 20, 27
    m = mix(seed, c, ('granite', .1), ('mud_bricks', .08)); w = lambda x, y, z: B('smooth_sandstone') if z == z1 and (y in (6, 12) or x in (x0, x1, 7, 15)) else m(x, y, z)
    box_(g, x0, z0, x1, z1, 8, w, 'dark_oak_planks', base='stone_bricks', ceil='black_concrete')
    g.walls(x0, 9, z1 - 1, x1, 12, z1, w)
    flat_roof(g, x0, z0, x1, z1 - 1, 9, m, 'smooth_stone', cornice=False); 
    for i in range(3):
        for x in range(x0 + 5 + i, x1 - 4 - i): g.set(x, 13 + i, z1, 'smooth_sandstone', 'wall')
    # doors, ticket booth, posters
    for x in range(4, 19): 
        if x in (5, 6, 8, 9, 13, 14, 16, 17): 
            for y in (1, 2, 3): g.set(x, y, z1, AIR)
    for x, h in ((5, 'left'), (6, 'right'), (16, 'left'), (17, 'right')): g.door(x, 1, z1, 'north', 'dark_oak', h, open=g.rng.random() < .5); g.set(x, 3, z1, 'glass_pane', 'glass')
    glass_row(g, [8, 9, 13, 14], 1, 3, z1, cond); g.fill(10, 1, z1, 12, 1, z1, 'smooth_sandstone', 'wall'); glass_row(g, [10, 11, 12], 2, 3, z1, cond)
    # marquee
    for x in range(4, 19):
        for z in range(z1 + 1, D - 1):
            e = z == D - 2 or x in (4, 18)
            g.set(x, 5, z, B('redstone_lamp', lit=False) if (x + z) % 3 == 0 and not e else 'smooth_quartz', 'trim'); 
            if e: g.set(x, 6, z, 'white_concrete' if g.rng.random() > .08 else AIR, 'trim'); g.set(x, 7, z, B('red_concrete') if x % 2 else B('yellow_concrete'), 'trim')
            else: g.set(x, 6, z, B('smooth_quartz_slab', type='bottom'), 'trim')
    for x, l in ((7, ['', 'NOW SHOWING']), (9, ['', 'NIGHT OF', 'THE LIVING']), (11, ['', 'CLOSED UNTIL']), (13, ['', 'FURTHER', 'NOTICE']), (15, ['', 'STAY HOME'])): g.sign(x, 6, D - 1, 'south', l, 'birch')
    # vertical sign
    for y in range(8, 19):
        for z in (z1 + 1, z1 + 2): g.set(11, y, z, ('yellow_concrete' if z == z1 + 2 or y in (8, 18) else 'red_concrete') if g.rng.random() > .05 else B('gray_concrete'), 'trim')
    # lobby
    g.fill(3, 1, 20, 19, 8, 20, 'mangrove_planks', 'wall')
    for x in (6, 16): g.fill(x, 1, 20, x + 1, 3, 20, AIR)
    for x in range(8, 15): g.furn(x, 1, 22, 'mangrove_planks' if x % 2 else 'polished_blackstone'); 
    g.furn(9, 2, 22, B('decorated_pot', facing='south')); g.furn(13, 2, 22, B('lectern', facing='north', has_book=False, powered=False)); g.counter(9, 1, 21, 'south', 'odcfd', 'polished_andesite', None)
    for x in range(4, 19):
        for z in range(23, 27):
            if g.empty(x, 1, z) and g.rng.random() > .15: g.furn(x, 1, z, 'red_carpet')
    for x in (3, 19): 
        for z in (22, 24, 26): g.furn(x, 1, z, B('chiseled_bookshelf', facing='east' if x == 3 else 'west')) if z != 24 else g.furn(x, 1, z, B('jukebox', has_record=False))
    # auditorium: screen north, seats facing it, aisle in the middle
    for x in range(5, 18):
        for y in range(3, 8):
            if g.rng.random() > .1 and not (x > 13 and y < 5): g.set(x, y, 3, 'white_wool', 'furn')
    for x in (3, 4, 18, 19): g.fill(x, 1, 3, x, 8, 3, 'red_wool', 'furn')
    g.fill(4, 1, 4, 18, 1, 5, 'dark_oak_planks', 'floor')
    for z in range(8, 19, 2):
        for x in range(4, 19):
            if x in (11, 4, 18): continue
            if g.rng.random() > .12: g.seat(x, 1, z, 'north', 'red_nether_brick')
    g.body(8, 1, 9); g.blood(11, 1, 12, 14)
    crates(g, ['food', 'weapons', 'medical'], [(4, 1, 21, 18, 22), (4, 2, 4, 18, 5), (3, 1, 17, 19, 19)])
    g.door(x0, 1, 6, 'east', 'spruce', open=True)
    if cond == 'boarded': 
        g.sign(9, 4, z1 + 1, 'south', ['', '40 SOULS', 'IN ROOM ONE'], 'spruce', 'red')
    return done(g, cond, [(3, 1, 4, 19, 19), (3, 1, 21, 19, 26)], (13, 8, 10, 4.6))


def supermarket(cond='looted', seed=38, c='green_concrete', name='SAVE-MART'):
    """Supermarket with a car park, trolleys, checkouts and a stock room at the back."""
    W, D = 35, 38
    g = Grid(W, 14, D, seed)
    g.ground(); paved(g, 0, 21, W - 1, D - 2, (3, 31, 28, 33, 4)); curb(g)
    m = mix(seed, 'smooth_sandstone', ('cut_sandstone', .12)); x0, z0, x1, z1 = 2, 2, 32, 20
    w = lambda x, y, z: B('mud_bricks') if y < 3 else B(c) if y == 6 else m(x, y, z)
    box_(g, x0, z0, x1, z1, 5, w, 'polished_diorite', base='smooth_stone')
    flat_roof(g, x0, z0, x1, z1, 6, w, 'smooth_quartz', cornice=False)
    for x in range(12, 23):  # raised entrance gable
        for y in range(1, 11 - abs(x - 17) // 3): g.set(x, y, z1 + 1, m(x, y, z1 + 1) if not (6 <= y <= 8 and abs(x - 17) < 5) else B(c), 'wall')
    g.fill(14, 1, z1, 20, 3, z1 + 1, AIR); 
    for x in range(14, 21): 
        if x not in (16, 17, 18): glass_row(g, [x], 1, 3, z1 + 1, cond)
    for i, l in enumerate((['', name[:4]], ['', name], ['', 'FRESH DAILY'])): g.sign(15 + i * 2, 7, z1 + 2, 'south', l, 'dark_oak', 'yellow', True)
    glass_row(g, list(range(4, 11)) + list(range(24, 31)), 2, 4, z1, cond)
    # shelves, checkouts, fridges, stock room
    g.fill(3, 1, 7, 31, 5, 7, 'smooth_quartz', 'wall'); g.fill(8, 1, 7, 9, 3, 7, AIR); g.fill(26, 1, 7, 26, 3, 7, AIR)
    for x in range(3, 32):
        if x in (8, 9, 26) or not solid(g.get(x, 1, 7)): continue
        g.furn(x, 1, 8, 'white_concrete'); g.furn(x, 2, 8, B('light_blue_stained_glass') if g.rng.random() < .6 else AIR); g.furn(x, 3, 8, B('smooth_quartz_slab', type='bottom'))
    aisles(g, 'grocery', 3, 10, 31, 15, gap=3)
    for x in range(5, 30, 4):
        if x in (17,): continue
        g.furn(x, 1, 17, 'smooth_quartz'); g.furn(x, 1, 18, B('polished_andesite')); g.furn(x, 2, 18, B('lectern', facing='west', has_book=False, powered=False)) if g.rng.random() < .7 else None
    room(g, 'storage', 3, 1, 3, 15, 6); room(g, 'storage', 17, 1, 3, 31, 6); g.door(5, 1, z0, 'south', 'spruce', open=True)
    crates(g, ['food', 'food', 'medical', 'utility'], [(3, 1, 3, 15, 6), (3, 1, 9, 16, 16), (17, 1, 9, 31, 16), (17, 1, 3, 31, 6)])
    # car park
    for x, k, p, st in ((5, 'sedan', 'red', 'wreck'), (13, 'suv', 'silver', 'rust'), (25, 'van', 'tan', 'burnt' if cond == 'burnt' else 'wreck'), (29, 'sedan', 'blue', 'rust')): car(g, x, 1, 27, 'south', k, p, st)
    for _ in range(6):
        x, z = g.rng.randrange(3, 32), g.rng.randrange(23, 27)
        if g.empty(x, 1, z): g.set(x, 1, z, B('iron_bars'), 'junk')
    for x in (9, 21): g.fill(x, 1, 31, x, 6, 31, B('andesite_wall'), 'trim'); g.set(x, 7, 31, B('redstone_lamp', lit=False), 'trim'); g.set(x + 1, 7, 31, B('smooth_stone_slab', type='top'), 'trim')
    if cond in ('looted', 'overgrown'): g.blood(17, 1, 18, 12); g.body(15, 1, 16); g.body(22, 1, 25)
    if cond == 'boarded': sos(g, 11, 6, 10); g.sign(18, 4, z1 + 2, 'south', ['', 'FOOD FOR', 'AMMO'], 'spruce', 'red')
    return done(g, cond, [(3, 1, 3, 31, 6), (3, 1, 8, 31, 19)], (23, 7, 12, 4.4))


def apartments(cond='looted', seed=39, c='bricks', c2='granite'):
    """Four-storey walk-up: two flats a floor, fire escape on the front, laundry on the roof."""
    W, D = 23, 23
    g = Grid(W, 28, D, seed)
    g.ground(); curb(g)
    x0, z0, x1, z1 = 3, 3, 19, 16
    w = mix(seed, c, (c2, .12), ('mud_bricks', .06)); T = 'smooth_stone'
    L = shell(g, x0, z0, x1, z1, 1, w, 4, floor='spruce_planks', base='stone_bricks', ceil='smooth_quartz', band=B(T))
    flat_roof(g, x0, z0, x1, z1, L[-1], w, T)
    iw = B('white_terracotta')
    rooms = []
    for i, a in enumerate(L[:-1]):
        y = a + 1
        # stair hall in the middle
        for x in (9, 13): g.fill(x, y, z0 + 1, x, y + 2, z1 - 1, iw, 'wall'); g.door(x, y, 14 if i % 2 == 0 else 6, 'west' if x == 9 else 'east', 'spruce', open=g.rng.random() < .5)
        for s, (ax, bx) in enumerate(((x0 + 1, 8), (14, x1 - 1))):
            g.fill(ax, y, 10, bx, y + 2, 10, iw, 'wall'); g.fill(ax + 2, y, 10, ax + 2, y + 1, 10, AIR)
            room(g, 'living' if i % 2 == 0 else 'kitchen', ax, y, 11, bx, z1 - 1); room(g, 'kitchen' if i % 2 == 0 else 'bedroom', ax, y, z0 + 1, bx, 9)
            rooms.append((ax, y, z0 + 1, bx, z1 - 1))
            for z, side in ((z1, 'south'), (z0, 'north')):
                g.window(ax + 1 if s == 0 else ax, y + 1, z, 2, 2, side, win(g, cond)); g.window(ax + 4 if s == 0 else ax + 3, y + 1, z, 1, 2, side, win(g, cond))
        for z in (6, 12):
            for x, side in ((x0, 'west'), (x1, 'east')): g.window(x, y + 1, z, 2, 2, side, win(g, cond))
        if i: g.window(11, y + 1, z1, 1, 2, 'south', win(g, cond))
    for i, a in enumerate(L[:-1]):  # flights, one above the other, climbing the hall back and forth
        up = i % 2 == 0
        steps(g, 10 if up else 12, 11 if up else 8, 'north' if up else 'south', a + 1, 4, 'spruce')
    top = L[-1]
    g.set(12, top, 12, AIR); g.set(12, top, 11, AIR)
    # lobby door and stoop
    g.door(11, 2, z1, 'north', 'dark_oak', open=cond != 'boarded')
    for x in (10, 11, 12): g.set(x, 1, z1 + 1, 'stone_bricks', 'floor'); g.set(x, 1, z1 + 2, B('stone_brick_stairs', facing='north', half='bottom', shape='straight'), 'trim'); g.set(x, 4, z1 + 1, B('smooth_stone_slab', type='bottom'), 'trim')
    # fire escape
    for i, a in enumerate(L[1:]):
        for x in range(14, 19):
            if a < top: g.set(x, a, z1 + 1, B('iron_trapdoor', facing='south', half='top', open=False, powered=False), 'trim'); g.set(x, a, z1 + 2, B('iron_trapdoor', facing='south', half='top', open=False, powered=False), 'trim') if g.rng.random() > .1 else None; g.set(x, a + 1, z1 + 2, B('iron_bars'), 'trim')
        for yy in range(a - 3 if i else 3, a + 1): g.set(18 if i % 2 else 14, yy, z1 + 1, B('ladder', facing='south'), 'trim')
    # roof: washing line, chairs, camp
    g.set(6, top + 1, 8, 'spruce_fence', 'trim'); g.set(6, top + 2, 8, 'spruce_fence', 'trim'); g.set(14, top + 1, 8, 'spruce_fence', 'trim'); g.set(14, top + 2, 8, 'spruce_fence', 'trim')
    for x in range(7, 14):
        g.set(x, top + 2, 8, B('chain', axis='x'), 'trim')
        if x % 2: g.set(x, top + 1, 8, B(g.pick('white', 'light_blue', 'red', 'yellow') + '_carpet') if g.rng.random() < .5 else AIR, 'mess')
    if cond == 'boarded': sos(g, 6, top, 10)
    kinds = ['food', 'medical', 'utility', 'weapons']; g.rng.shuffle(kinds)
    crates(g, kinds, [rooms[1], rooms[2], rooms[5], rooms[6]])
    if cond in ('looted', 'overgrown'): g.blood(11, 2, 14, 8); g.body(6, 6, 12)
    path(g, 10, z1 + 3, 12, D - 2); dumpster(g, 4, 18, 'south', 'blue_terracotta')
    for x in range(W):
        if x not in (10, 11, 12) and g.rng.random() > .15: g.set(x, 1, D - 2, 'iron_bars', 'fence')
    g.tree(20, 19, 7, 2, 'oak', dead=cond == 'burnt')
    return done(g, cond, [r_ for r_ in rooms] + [(10, a + 1, 4, 12, 15) for a in L[:-1]], (17, 14, 14, 5.2))


def motel(cond='looted', seed=40, c='orange_terracotta', name='STARLITE'):
    """Two-storey motor court: eight rooms on open walkways, office, dry pool and a tall sign."""
    W, D = 33, 27
    g = Grid(W, 18, D, seed)
    g.ground(); paved(g, 0, 13, W - 1, D - 2, (3, 19, 14, 18, 4)); curb(g)
    m = mix(seed, 'white_concrete', ('calcite', .16)); w = lambda x, y, z: B(c) if y in (1, 5, 9) else m(x, y, z)
    x0, z0, x1, z1 = 1, 2, 29, 9
    rooms = []
    for fl, a in enumerate((0, 4)):
        g.fill(x0, a, z0, x1, a, z1, 'spruce_planks', 'floor'); g.walls(x0, a + 1, z0, x1, a + 4, z1, w); g.fill(x0 + 1, a + 1, z0 + 1, x1 - 1, a + 3, z1 - 1, AIR); g.fill(x0 + 1, a + 4, z0 + 1, x1 - 1, a + 4, z1 - 1, 'spruce_planks', 'floor')
        g.fill(x0, a, z1 + 1, x1, a, z1 + 2, 'smooth_stone' if fl == 0 else B('smooth_stone'), 'floor')
        for i in range(4):
            rx = x0 + i * 7
            y = a + 1
            if i: g.fill(rx, y, z0 + 1, rx, y + 2, z1 - 1, B(c), 'wall')
            col = g.pick('red', 'light_blue', 'yellow', 'green')
            g.door(rx + 2, y, z1, 'north', {'red': 'mangrove', 'light_blue': 'warped', 'yellow': 'bamboo', 'green': 'warped'}[col], open=g.rng.random() < .5); g.window(rx + 4, y + 1, z1, 2, 2, 'south', win(g, cond, .5))
            if fl == 0 and i == 3:  # office
                for x in range(rx + 1, rx + 6): g.furn(x, y, 6, 'dark_oak_planks') if x != rx + 1 else None
                g.books(rx + 2, y, 3, 'south', 4, 3)
            else:
                g.fill(rx + 1, y, 5, rx + 6 if i < 3 else rx + 6, y + 2, 5, B('smooth_quartz'), 'wall'); g.fill(rx + 1, y, 5, rx + 1, y + 1, 5, AIR); 
                room(g, 'bath', rx + 1, y, z0 + 1, rx + 6, 4); 
                g.bed(rx + 6, y, 7, 'west', col); g.furn(rx + 6, y, 6, B('barrel', facing='west', open=False)); g.tv(rx + 3, y, 6, 'south', 1) if g.rng.random() < .6 else None
            g.window(rx + 3, y + 2, z0, 1, 1, 'north', win(g, cond)); rooms.append((rx + 1, y, z0 + 1, rx + 6, z1 - 1))
    g.fill(x0, 8, z0, x1, 8, z1 + 2, 'smooth_quartz', 'ceil'); 
    g.roof(x0 - 1, z0 - 1, x1 + 1, z1 + 3, 9, 'x', 1); g.build_roof('brick', wall=B(c), footprint=[(x0, z0, x1, z1, 8)])
    for x in range(x0, x1 + 1):
        if x % 7 == 1: g.fill(x, 1, z1 + 2, x, 7, z1 + 2, 'birch_fence', 'trim'); g.set(x, 4, z1 + 2, 'smooth_stone', 'floor')
        elif x < 26: g.set(x, 5, z1 + 2, B('birch_fence') if g.rng.random() > .1 else AIR, 'trim')
    # outside stairs at the right end
    for x in range(26, 30):
        for z in (10, 11): g.set(x, 4, z, AIR)
    for i, x in enumerate((29, 28, 27, 26)):
        for z in (10, 11):
            g.set(x, 1 + i, z, B('stone_brick_stairs', facing='west', half='bottom', shape='straight'), 'floor')
            if i: g.set(x, i, z, B('stone_brick_stairs', facing='east', half='top', shape='straight'), 'floor')
    for x in (26, 27, 28, 29): g.set(x, 5, z1 + 2, AIR) if x != 26 else None
    # dry pool
    for x in range(22, 31):
        for z in range(15, 21): g.set(x, 0, z, 'smooth_stone', 'path')
    for x in range(23, 30):
        for z in range(16, 20): g.set(x, 0, z, 'light_blue_concrete' if g.rng.random() > .2 else B('cyan_terracotta'), 'path')
    for x in range(22, 31):
        for z in range(15, 21):
            if x in (22, 30) or z in (15, 20): g.set(x, 1, z, B('smooth_quartz_slab', type='bottom'), 'trim')
    for x, z in ((24, 17), (25, 18), (27, 17)): g.set(x, 1, z, g.pick(B('brown_carpet'), B('moss_carpet')), 'mess')
    g.body(27, 1, 18); g.blood(25, 1, 17, 6); g.seat(21, 1, 17, 'east', 'warped')
    pole_sign(g, 28, 24, 8, 'light_blue_concrete', 'yellow_concrete', ['', name, 'MOTEL', 'NO VACANCY'], 5)
    car(g, 5, 1, 13, 'south', 'suv', 'green', 'wreck'); car(g, 13, 1, 13, 'south', 'sedan', 'yellow', 'burnt' if cond == 'burnt' else 'rust')
    crates(g, ['food', 'medical', 'weapons'], [rooms[0], rooms[5], rooms[3]])
    if cond == 'boarded': g.sign(24, 2, z1 + 1, 'south', ['', 'ROOMS 1-4', 'TURNED'], 'spruce', 'red')
    return done(g, cond, rooms, (10, 6, 6, 3.8))


def square(cond='overgrown', seed=41):
    """Town square: bandstand, dry fountain, benches, a memorial wall and a row of fresh graves."""
    W, D = 29, 25
    g = Grid(W, 14, D, seed)
    g.ground(); curb(g)
    cx, cz = 14, 9
    for x in range(W):
        for z in range(D - 1):
            if abs(x - cx) <= 1 or abs(z - 16) <= 1 and 2 <= x <= 26: 
                if g.rng.random() > .12: g.set(x, 0, z, g.pick('stone_bricks', 'cracked_stone_bricks', 'andesite', 'mossy_stone_bricks'), 'path')
    # bandstand: octagon on a plinth
    for x in range(cx - 4, cx + 5):
        for z in range(cz - 4, cz + 5):
            d = max(abs(x - cx), abs(z - cz), (abs(x - cx) + abs(z - cz)) * .72)
            if d <= 4: g.set(x, 1, z, 'spruce_planks' if d < 3.4 else 'stone_bricks', 'floor')
            if 3.4 <= d <= 4 and abs(x - cx) > 1: g.set(x, 2, z, 'birch_fence', 'trim')
            for i in range(5):
                if d <= 4.7 - i and d > 3.4 - i:
                    ax, az = x - cx, z - cz
                    f = ('west' if ax > 0 else 'east') if abs(ax) >= abs(az) else ('north' if az > 0 else 'south')
                    g.set(x, 6 + i, z, B('dark_oak_stairs', facing=f, half='bottom', shape='straight') if i < 4 else B('dark_oak_planks'), 'roof')
    for ax, az in ((-4, -2), (-4, 2), (4, -2), (4, 2), (-2, -4), (2, -4), (-2, 4), (2, 4)): g.fill(cx + ax, 2, cz + az, cx + ax, 5, cz + az, 'birch_fence', 'trim')
    g.set(cx, 11, cz, B('lightning_rod', facing='up', powered=False), 'trim')
    for x in (cx - 1, cx, cx + 1): g.set(x, 1, cz + 5, B('stone_brick_stairs', facing='north', half='bottom', shape='straight'), 'trim')
    g.furn(cx - 2, 2, cz - 1, B('note_block')); g.furn(cx + 1, 2, cz - 2, B('barrel', facing='up', open=False)); g.seat(cx, 2, cz - 2, 'south', 'spruce')
    # fountain
    fx, fz = 5, 19
    for x in range(fx - 3, fx + 4):
        for z in range(fz - 3, fz + 4):
            d = math.hypot(x - fx, z - fz)
            if d < 3.4: g.set(x, 0, z, 'stone_bricks', 'path'); 
            if 2.4 < d < 3.4: g.set(x, 1, z, B('stone_brick_slab', type='bottom') if (x + z) % 2 else B('stone_bricks'), 'trim')
    g.fill(fx, 1, fz, fx, 3, fz, 'stone_brick_wall', 'trim'); g.set(fx, 4, fz, B('stone_brick_slab', type='bottom'), 'trim')
    for x, z in ((4, 18), (6, 20), (6, 18)): g.set(x, 1, z, 'moss_carpet', 'plant')
    # graves: mounds with crosses
    for i, x in enumerate(range(18, 28, 2)):
        for j, z in enumerate((19, 22)):
            if g.rng.random() < .2: continue
            g.set(x, 0, z, 'coarse_dirt', 'path'); g.set(x, 1, z, B('spruce_fence'), 'trim'); g.set(x, 2, z, B('spruce_trapdoor', facing='south', half='bottom', open=True), 'trim') if g.rng.random() < .5 else g.set(x, 2, z, B('skeleton_skull', rotation=0, powered=False), 'trim')
            g.set(x, 0, z + 1, B('podzol', snowy=False), 'path'); g.set(x, 1, z + 1, B('mud_brick_slab', type='bottom') if g.rng.random() < .8 else AIR, 'trim')
    g.sign(26, 1, 17, 'south', ['', 'FORGIVE US', 'WE HAD TO'], 'spruce', 'black', standing=True)
    # memorial wall of missing-person notes
    g.fill(2, 1, 3, 8, 3, 3, 'deepslate_bricks', 'wall'); g.fill(2, 4, 3, 8, 4, 3, B('deepslate_brick_slab', type='bottom'), 'trim')
    for i, l in enumerate((['MISSING', 'ANNA R.', 'AGE 9'], ['TOM - GONE', 'NORTH TO', 'GRANDMA'], ['HAVE YOU', 'SEEN HER?'], ['DAD', 'WE WAITED'], ['MISSING', 'J. OKAFOR'], ['DO NOT GO', 'TO THE CITY'])):
        g.sign(2 + i + (i > 2), 2 + i % 2, 4, 'south', l, g.pick('oak', 'birch', 'spruce'))
    for x in (3, 5, 7): g.set(x, 1, 4, B('candle', candles=g.rng.randint(1, 4), lit=False, waterlogged=False), 'mess') if g.empty(x, 1, 4) else None
    for x, z, f in ((10, 13, 'south'), (18, 13, 'south'), (22, 14, 'south'), (10, 19, 'north')):
        for a in (0, 1): g.seat(x + a, 1, z, f, 'spruce')
    for x, z in ((23, 4), (25, 10), (1, 9)): g.tree(x, z, 7, 3, 'oak')
    g.tree(20, 3, 6, 2, 'birch')
    for x in (11, 17): g.fill(x, 1, 23, x, 4, 23, 'andesite_wall', 'trim'); g.set(x, 5, 23, B('redstone_lamp', lit=False), 'trim')
    crates(g, ['utility', 'medical'], [(cx - 2, 2, cz - 2, cx + 2, cz + 2)] * 2)
    return done(g, cond, [], (cx + 3, 8, cz + 2, 2.6))


CIVIC = [diner, gas, clinic, townhall, firehouse, autoshop, cinema, supermarket, apartments, motel, square]

if __name__ == '__main__':
    for fn in CIVIC:
        for i, c in enumerate(CONDS): check(fn(c, seed=10 * i + 1), f'{fn.__name__} {c}')
