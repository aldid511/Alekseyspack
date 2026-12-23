"""Second round of lots: a brownstone row, a modern house, a cabin, a walled last stand, a library, a strip mall, storage units and a bowling alley."""
from townkit import *
from houses import win, path, driveway, finish
from civic import paved, curb, box_, done, glass_row, pole_sign
from shops import flat_roof, dumpster, aisles, checkout, laundromat, barber, bar, sos, tank

ST = lambda m, f, half='bottom': B(m + '_stairs', facing=f, half=half, shape='straight')


def brownstones(cond='looted', seed=51, tones=('mud_bricks', 'bricks', 'smooth_sandstone')):
    """Three narrow townhouses in one row: stoops, bay windows, cornices, a flat on every floor."""
    W, D = 26, 24
    g = Grid(W, 26, D, seed)
    g.ground(); curb(g)
    z0, z1 = 5, 16
    rooms = []
    for i, tone in enumerate(tones):
        x0 = 1 + i * 8; x1 = x0 + 7
        floors = (3, 3, 2)[(i + seed) % 3]
        m = mix(seed + i, tone, ({'bricks': 'granite', 'mud_bricks': 'packed_mud'}.get(tone, 'sandstone'), .12))
        trim = ('smooth_sandstone', 'smooth_stone', 'stone_bricks')[i]
        a = shell(g, x0, z0, x1, z1, 1, m, floors, floor='spruce_planks', base='stone_bricks', band=trim, h=3)
        top = a[-1]
        # bay window over the full height on the left, door on the right
        for f, y in enumerate(a[:-1]):
            g.fill(x0 + 1, y, z1 + 1, x0 + 4, y, z1 + 1, trim, 'floor')
            for x in range(x0 + 1, x0 + 5):
                for yy in (1, 2, 3): g.set(x, y + yy, z1 + 1, m(x, y + yy, z1 + 1) if x in (x0 + 1, x0 + 4) or yy == 1 else AIR, 'wall')
                g.set(x, y + 4, z1 + 1, trim, 'wall')
            g.fill(x0 + 2, y + 1, z1, x0 + 3, y + 3, z1, AIR)
            g.window(x0 + 2, y + 2, z1 + 1, 2, 2, 'south', win(g, cond))
            if f: g.window(x0 + 6, y + 2, z1, 1, 2, 'south', win(g, cond))
            for x in (x0 + 2, x0 + 5): g.window(x, y + 2, z0, 1, 2, 'north', win(g, cond))
            if i == 0: g.window(x0, y + 2, 9, 1, 2, 'west', win(g, cond))
            if i == 2: g.window(x1, y + 2, 12, 1, 2, 'east', win(g, cond))
        g.fill(x0 + 1, 0, z1 + 1, x0 + 4, 0, z1 + 1, 'stone_bricks', 'wall')
        g.door(x0 + 6, 2, z1, 'north', ('dark_oak', 'spruce', 'mangrove')[i], open=g.rng.random() < .6 and cond != 'boarded')
        g.set(x0 + 5, 4, z1 + 1, ST('stone_brick', 'east', 'top'), 'trim'); g.set(x0 + 6, 4, z1 + 1, B('stone_brick_slab', type='top'), 'trim')
        # stoop
        for x in (x0 + 5, x0 + 6): g.set(x, 1, z1 + 1, trim, 'floor'); g.set(x, 1, z1 + 2, ST({'smooth_stone': 'stone_brick', 'stone_bricks': 'stone_brick'}.get(trim, trim), 'north'), 'trim')
        path(g, x0 + 5, z1 + 3, x0 + 6, D - 2)
        # roof with a deep cornice
        flat_roof(g, x0, z0, x1, z1, top, m, trim, True)
        if floors == 3 and i != 1: tank(g, x0 + 2, top + 1, z0 + 5)
        # floors: hall with the stairs on the right, rooms on the left
        for f, y in enumerate(a[:-1]):
            y += 1
            g.fill(x0 + 4, y, z0 + 5, x0 + 4, y + 2, z1 - 1, 'white_terracotta', 'wall'); g.fill(x0 + 1, y, 10, x0 + 3, y + 2, 10, 'white_terracotta', 'wall')
            g.fill(x0 + 4, y, 13, x0 + 4, y + 1, 13, AIR); g.fill(x0 + 2, y, 10, x0 + 2, y + 1, 10, AIR)
        for f, y in enumerate(a[:-2]): steps(g, x0 + (5 if f % 2 else 6), 9 if f % 2 else 12, 'north' if f % 2 == 0 else 'south', y + 1, 4, 'spruce')
        for f, y in enumerate(a[:-1]):
            y += 1
            room(g, ('living', 'bedroom', 'study')[f], x0 + 1, y, 11, x0 + 3, z1 - 1)
            if f == 0: room(g, 'kitchen', x0 + 1, y, z0 + 1, x0 + 4, 9)
            else: room(g, ('kids', 'bath')[f % 2], x0 + 1, y, z0 + 1, x0 + 4, 9)
            rooms.append((x0 + 1, y, z0 + 1, x1 - 1, z1 - 1))
        g.fence_line(x0, z1 + 5, x0 + 4, z1 + 5, 'iron_bars', .1); g.bush(x0 + 2, z1 + 3, 1, 'azalea' if i % 2 else 'oak')
        g.set(x0 + 4, 1, z1 + 3, g.pick(B('composter', level=4), B('cauldron')), 'trim')
    crates(g, ['food', 'medical', 'weapons', 'utility'], [rooms[0], rooms[2], rooms[4], rooms[-1]])
    if cond == 'boarded': g.sign(6, 3, z1 + 1, 'south', ['', 'KNOCK 3X', 'OR GET SHOT'], 'spruce', 'red')
    if cond in ('looted', 'overgrown'): g.blood(7, 1, 20, 6); g.body(15, 1, 19)
    for x in (2, 12, 20): g.fill(x, 1, 1, x + g.rng.randint(0, 2), 1, 2, 'black_concrete', 'junk') if g.rng.random() < .7 else None
    g.fence_line(0, 0, W - 1, 0, 'spruce_fence', .15)
    return done(g, cond, rooms, (18, 7, 13, 3.8))


def modern(cond='looted', seed=52, wall='white_concrete', wood='stripped_spruce_wood', kind='weapons', paint='black'):
    """Architect's house: two stacked boxes, a glass living room, wood cladding, a carport and a pool gone green."""
    W, D = 27, 27
    g = Grid(W, 18, D, seed)
    g.ground()
    w0 = mix(seed, wall, ('light_gray_concrete' if 'gray' in wall else 'calcite', .14)); wd = B(wood, axis='x')
    # ground floor
    x0, z0, x1, z1 = 3, 7, 17, 17
    g.fill(x0, 0, z0, x1, 0, z1, 'polished_andesite', 'floor')
    g.walls(x0, 1, z0, x1, 4, z1, lambda x, y, z: wd if x >= 13 and z == z1 else w0(x, y, z)); g.fill(x0 + 1, 1, z0 + 1, x1 - 1, 3, z1 - 1, AIR)
    # upper box, shifted right over the carport
    a0, b0, a1, b1 = 9, 8, 24, 18
    g.fill(a0, 4, b0, a1, 4, b1, 'smooth_stone', 'floor'); g.fill(a0 + 1, 4, b0 + 1, a1 - 1, 4, b1 - 1, 'birch_planks', 'floor')
    g.walls(a0, 5, b0, a1, 8, b1, lambda x, y, z: wd if y in (5, 6, 7) and (z in (b0, b1) and x > 16) else w0(x, y, z)); g.fill(a0 + 1, 5, b0 + 1, a1 - 1, 7, b1 - 1, AIR)
    g.fill(x0, 4, z0, x1, 4, z1, lambda x, y, z: g.get(x, y, z) if a0 <= x <= a1 and b0 <= z <= b1 else B('light_gray_concrete') if g.rng.random() > .15 else B('gravel'), 'roof')
    g.fill(a0, 8, b0, a1, 8, b1, lambda x, y, z: w0(x, y, z) if x in (a0, a1) or z in (b0, b1) else B('light_gray_concrete'), 'roof')
    g.walls(a0, 9, b0, a1, 9, b1, B('smooth_stone_slab', type='bottom'), 'trim'); g.walls(x0, 5, z0, 8, 5, z1, B('smooth_stone_slab', type='bottom'), 'trim')
    for x in (12, 15): g.set(x, 9, 12, B('daylight_detector', inverted=False, power=0), 'trim'); g.set(x + 1, 9, 12, B('daylight_detector', inverted=False, power=0), 'trim')
    # glass
    glass_row(g, range(4, 9), 1, 3, z1, cond); glass_row(g, range(10, 16), 1, 3, x0, cond, 'west')
    g.window(11, 6, b1, 5, 2, 'south', win(g, cond), glass='glass'); g.window(19, 7, b1, 4, 1, 'south', win(g, cond)); g.window(12, 6, b0, 2, 2, 'north', win(g, cond)); g.window(19, 6, b0, 3, 1, 'north', win(g, cond))
    g.window(a1, 6, 11, 3, 2, 'east', win(g, cond)); g.window(6, 2, z0, 3, 1, 'north', win(g, cond))
    g.door(11, 1, z1, 'north', 'dark_oak', open=cond != 'boarded'); g.set(10, 1, z1, wd, 'wall'); g.set(12, 1, z1, wd, 'wall')
    # carport under the overhang
    for x in (24,):
        for z in (8, 18): g.fill(x, 1, z, x, 3, z, 'smooth_stone', 'wall')
    g.fill(18, 0, 7, 24, 0, 19, lambda *p: B(g.pick('smooth_stone', 'smooth_stone', 'andesite')), 'path')
    driveway(g, 18, 19, 24, D - 1); path(g, 10, z1 + 1, 12, D - 1, ('smooth_stone', 'polished_andesite'))
    car(g, 21, 1, 10, 'south', 'suv', paint, 'burnt' if cond == 'burnt' else 'wreck')
    # ground floor rooms: open living and kitchen, stairs, a small office
    iw = B('white_concrete')
    g.fill(12, 1, z0 + 1, 12, 3, 12, iw, 'wall'); g.fill(13, 1, 12, 16, 3, 12, iw, 'wall'); g.fill(14, 1, 12, 14, 2, 12, AIR)
    steps(g, 16, 14, 'west', 1, 4, 'birch')
    room(g, 'living', 4, 1, 12, 9, 16); room(g, 'kitchen', 4, 1, 8, 11, 10); room(g, 'study', 13, 1, 8, 16, 11)
    # upstairs
    g.fill(17, 5, 9, 17, 7, 17, iw, 'wall'); g.fill(17, 5, 13, 17, 6, 13, AIR); g.fill(18, 5, 13, 23, 7, 13, iw, 'wall'); g.fill(18, 5, 13, 18, 6, 13, AIR); g.fill(10, 5, 12, 16, 7, 12, iw, 'wall'); g.fill(11, 5, 12, 11, 6, 12, AIR)
    room(g, 'bedroom', 18, 5, 14, 23, 17); room(g, 'bath', 18, 5, 9, 23, 12); room(g, 'kids', 10, 5, 9, 16, 11)
    # pool
    for x in range(3, 11):
        for z in range(1, 6): g.set(x, 0, z, 'smooth_quartz' if x in (3, 10) or z in (1, 5) else 'green_terracotta' if g.rng.random() < .75 else 'moss_block', 'path')
    for x in range(3, 11):
        for z in (1, 5): g.set(x, 1, z, B('smooth_quartz_slab', type='bottom'), 'trim')
    for z in range(2, 5):
        for x in (3, 10): g.set(x, 1, z, B('smooth_quartz_slab', type='bottom'), 'trim')
    for x, z in ((5, 2), (7, 3), (8, 4)): g.set(x, 1, z, B('moss_carpet'), 'mess')
    g.body(6, 1, 3); g.seat(13, 1, 3, 'west', 'birch'); g.seat(13, 1, 5, 'west', 'birch')
    crates(g, [kind, 'food', 'medical'], [(13, 1, 8, 16, 11), (4, 1, 8, 11, 10), (18, 5, 14, 23, 17)])
    if cond == 'boarded': g.sign(13, 3, z1 + 1, 'south', ['', 'GENERATOR', 'IS GONE.', 'LEAVE'], 'spruce', 'red')
    if cond in ('looted', 'overgrown'): g.blood(11, 1, 15, 7)
    for x in (4, 6, 8): g.bush(x, 19, 1, 'azalea')
    g.tree(2, 23, 6, 2, 'birch')
    for x in range(W): g.set(x, 1, 0, 'stripped_spruce_log', 'fence') if g.rng.random() > .1 else None
    for z in range(1, 9):
        for x in (0, W - 1): g.set(x, 1, z, 'stripped_spruce_log', 'fence') if g.rng.random() > .1 else None
    return finish(g, cond, [(4, 1, 8, 11, 16), (13, 1, 8, 16, 11), (10, 5, 9, 16, 17), (18, 5, 9, 23, 17)], (14, 6, 15, 3.8), None)


def cabin(cond='boarded', seed=53, roof='dark_oak', kind='weapons'):
    """A-frame hunting cabin with a loft, a deck, a woodpile and a grave."""
    W, D = 21, 22
    g = Grid(W, 18, D, seed)
    g.ground()
    x0, z0, x1, z1 = 5, 4, 15, 13
    log = B('stripped_spruce_log', axis='x'); w = mix(seed, log, (B('stripped_dark_oak_log', axis='x'), .14))
    g.fill(x0, 1, z0, x1, 1, z1, 'spruce_planks', 'floor')
    for z in (z0, z1 + 3):
        for x in (x0, 10, x1): g.set(x, 1, z, B('spruce_log', axis='y'), 'floor')
    g.roof(x0 - 1, z0 - 1, x1 + 1, z1 + 2, 4, 'z', 2); g.walls(x0, 2, z0, x1, 4, z1, w)
    g.build_roof(roof, wall=w, footprint=[])
    for z in (z0, z1):  # gable ends
        for x in range(x0, x1 + 1):
            for y in range(2, g.top[(x, z)]): g.set(x, y, z, w(x, y, z), 'wall')
    # loft over the back half
    g.fill(7, 5, z0 + 1, 13, 5, 8, 'spruce_planks', 'ceil')
    for x in range(7, 14): g.set(x, 6, 8, B('spruce_fence'), 'trim') if x != 11 else None
    for y in range(2, 6): g.set(11, y, 9, B('ladder', facing='south'), 'trim'); g.set(11, y, 8, 'spruce_planks', 'wall')
    # tall glass front and door
    for x, h in ((7, 5), (8, 6), (12, 6), (13, 5)):
        for y in range(3, h + 1):
            k = win(g, cond, .4); g.set(x, y, z1, g.pick('spruce_planks', 'oak_planks') if k == 'boarded' else AIR if k == 'broken' else 'glass_pane', 'board' if k == 'boarded' else 'glass')
    g.window(9, 6, z1, 3, 3, 'south', win(g, cond)); g.window(9, 7, z0, 3, 2, 'north', win(g, cond)); g.window(8, 3, z0, 2, 1, 'north', win(g, cond))
    g.door(10, 2, z1, 'north', 'spruce', open=cond != 'boarded')
    # deck
    g.fill(4, 1, z1 + 1, 16, 1, z1 + 3, 'spruce_planks', 'floor')
    for x in range(4, 17):
        if x not in (9, 10, 11) and g.rng.random() > .1: g.set(x, 2, z1 + 3, B('spruce_fence'), 'trim')
    for x in (9, 10, 11): g.set(x, 1, z1 + 4, ST('spruce', 'north'), 'trim')
    g.seat(6, 2, z1 + 1, 'south', 'spruce'); g.seat(14, 2, z1 + 1, 'south', 'spruce'); g.furn(13, 2, z1 + 1, B('barrel', facing='up', open=False))
    # stove with a pipe, table, kitchen strip, bed in the loft
    g.furn(7, 2, 10, B('smoker', facing='east', lit=False)); g.fill(7, 3, 10, 7, 11, 10, B('polished_blackstone_wall'), 'chimney')
    g.counter(8, 2, 5, 'south', 'csdc', 'spruce_planks', None); g.seat(13, 2, 11, 'west', 'spruce'); g.seat(13, 2, 12, 'west', 'spruce'); g.table(9, 2, 10, 'spruce'); g.seat(9, 2, 9, 'south', 'spruce')
    g.rug(9, 2, 11, 12, 12, 'brown', 'red')
    g.bed(9, 6, 5, 'south', 'green'); g.furn(8, 6, 5, B('barrel', facing='south', open=False)); g.furn(12, 6, 5, B('fletching_table'))
    g.set(10, 5, 14, B('skeleton_wall_skull', facing='south', powered=False), 'trim') if solid(g.get(10, 5, 13)) else None
    g.fill(6, 2, z0 + 1, 6, 2, 9, 'spruce_planks', 'furn')
    crates(g, [kind, 'food'], [(8, 6, 5, 12, 7), (8, 2, 6, 13, 9)])
    # yard: woodpile, chopping block, grave, fire pit
    for z in range(5, 11):
        for y in (1, 2): g.set(18, y, z, B('spruce_log', axis='x'), 'trim') if g.rng.random() > .2 * y - .1 else None
    g.set(18, 1, 13, B('oak_log', axis='y'), 'trim')
    g.set(2, 1, 8, B('coarse_dirt'), 'trim'); g.set(2, 1, 9, B('coarse_dirt'), 'trim'); g.set(2, 1, 7, B('cobblestone_wall'), 'trim'); g.sign(2, 1, 6, 'north', ['', 'DAD', 'I HAD TO'], 'spruce', standing=True)
    g.set(4, 1, 19, B('campfire', lit=False, facing='north', signal_fire=False, waterlogged=False), 'trim')
    for x, z in ((3, 19), (4, 18), (5, 19), (4, 20)): g.set(x, 1, z, B('cobblestone_slab', type='bottom'), 'trim')
    path(g, 9, z1 + 5, 11, D - 1, ('coarse_dirt', 'gravel', 'packed_mud'))
    car(g, 16, 1, 19, 'west', 'pickup', 'green', 'rust')
    g.tree(1, 2, 8, 2, 'spruce'); g.tree(19, 2, 9, 2, 'spruce'); g.tree(1, 14, 7, 2, 'spruce')
    if cond == 'boarded': g.sign(11, 3, z1 + 1, 'south', ['', 'BITTEN?', 'TELL US FIRST'], 'spruce', 'red')
    if cond in ('looted', 'overgrown'): g.blood(10, 2, 11, 7); g.body(11, 2, 7)
    return finish(g, cond, [(8, 2, 6, 13, 12)], (8, 5, 6, 3), 'spruce')


def laststand(cond='boarded', seed=54):
    """A bungalow turned into a fort: walls of cars, doors and sheet metal, a watch post, beds in rows, a garden and graves."""
    W, D = 31, 31
    g = Grid(W, 18, D, seed)
    g.ground()
    x0, z0, x1, z1 = 9, 8, 21, 16
    w = mix(seed, 'light_gray_terracotta', ('light_gray_concrete', .14), ('mud_bricks', .06))
    a, top = shell(g, x0, z0, x1, z1, 0, w, 1, corner=B('stripped_oak_log', axis='y'), floor='oak_planks', ceil='oak_planks')
    g.roof(x0 - 1, z0 - 1, x1 + 1, z1 + 1, top + 1, 'x', 1); g.build_roof('cobbled_deepslate', wall=w, footprint=[(x0, z0, x1, z1, top)])
    for x in (11, 17): g.window(x, 2, z1, 2, 2, 'south', 'boarded' if cond != 'overgrown' else 'broken'); g.window(x, 2, z0, 2, 2, 'north', 'boarded')
    g.window(x0, 2, 11, 2, 1, 'west', 'boarded'); g.window(x1, 2, 11, 2, 1, 'east', 'boarded')
    g.door(14, 1, z1, 'north', 'iron', open=cond != 'boarded'); g.door(15, 1, z0, 'south', 'spruce', open=True)
    g.fill(15, 1, 9, 15, 3, 15, 'oak_planks', 'wall'); g.fill(15, 1, 12, 15, 2, 12, AIR)
    for z in (9, 11, 13, 15):
        g.bed(20, 1, z, 'west', g.pick('white', 'light_gray', 'green')); g.furn(18, 1, z, B('barrel', facing='west', open=g.rng.random() < .5)) if z % 4 == 1 else None
    g.counter(10, 1, 9, 'south', 'fdsoc', 'spruce_planks', 'spruce'); g.table(11, 1, 13, 'spruce'); g.furn(12, 1, 13, B('cartography_table')); g.seat(10, 1, 13, 'east', 'spruce')
    g.furn(13, 1, 15, B('loom', facing='north')); g.furn(10, 1, 15, B('anvil', facing='west'))
    g.sign(14, 2, 13, 'west', ['DAY 41', 'WATER 9', 'AMMO 30', 'US 5'], 'birch')
    # the wall: two high, of whatever they found
    junk = ['spruce_planks', 'gray_concrete', 'oak_planks', 'brown_terracotta', 'polished_andesite', 'spruce_planks', 'light_gray_concrete', 'dark_oak_planks']
    ring = [(x, z) for x in range(1, W - 1) for z in (2, D - 5)] + [(x, z) for z in range(3, D - 5) for x in (1, W - 2)]
    n = Noise(seed, 3.2); lost = Noise(seed + 4, 4)
    for x, z in ring:
        if z == D - 5 and 12 <= x <= 17: continue
        if lost(x, 0, z) > (.7 if cond == 'boarded' else .6): continue
        k = junk[int(n(x, 0, z) * 2.2 * len(junk)) % len(junk)]
        h = 2 + (n(x, 5, z) > .5)
        for y in range(1, h + 1): g.set(x, y, z, k if g.rng.random() > .06 else g.pick(*junk), 'fence')
        if g.rng.random() < .4: g.set(x, h + 1, z, B('iron_bars') if g.rng.random() < .85 else B('cobweb'), 'fence')
        if g.rng.random() < .3:  # stakes outside
            ox, oz = x + (-1 if x == 1 else 1 if x == W - 2 else 0), z + (-1 if z == 2 else 1 if z == D - 5 else 0)
            if (x in (1, W - 2)) != (z in (2, D - 5)): g.set(ox, 1, oz, B('pointed_dripstone', thickness='tip', vertical_direction='up', waterlogged=False) if g.rng.random() < .5 else B('spruce_fence'), 'fence')
    # gate: a car pushed aside
    for x in (12, 17): g.fill(x, 1, D - 5, x, 4, D - 5, B('oak_log', axis='y'), 'fence')
    g.fill(12, 5, D - 5, 17, 5, D - 5, B('stripped_oak_log', axis='x'), 'fence')
    g.sign(12, 3, D - 4, 'south', ['SURVIVORS', 'INSIDE', 'HANDS UP'], 'spruce', 'red')
    car(g, 9, 1, D - 6, 'west', 'sedan', 'red', 'wreck'); car(g, 25, 1, D - 7, 'west', 'van', 'white', 'rust')
    # watch post
    for x in (3, 6):
        for z in (4, 7): g.fill(x, 1, z, x, 7, z, B('stripped_spruce_log', axis='y'), 'trim')
    g.fill(3, 5, 4, 6, 5, 7, 'spruce_planks', 'floor')
    for x in range(3, 7):
        for z in range(4, 8):
            if (x in (3, 6) or z in (4, 7)) and g.empty(x, 6, z): g.set(x, 6, z, g.pick(B('smooth_sandstone_slab', type='bottom'), 'sandstone_wall'), 'trim')
    g.fill(2, 8, 3, 7, 8, 8, lambda *p: B('green_wool') if g.rng.random() > .12 else AIR, 'trim')
    g.fill(5, 5, 7, 5, 5, 7, AIR); g.set(5, 6, 7, AIR)
    for y in range(1, 6): g.set(5, y, 7, B('ladder', facing='south'), 'trim'); g.set(5, y, 6, 'spruce_planks', 'trim')
    g.set(4, 6, 5, B('barrel', facing='up', open=False), 'trim')
    # garden, graves, fire
    for x in range(24, 28):
        for z in range(5, 11): g.set(x, 0, z, B('farmland', moisture=0) if x % 2 == 0 else B('coarse_dirt'), 'path'); g.set(x, 1, z, B(g.pick('potatoes', 'carrots', 'wheat'), age=g.rng.randint(2, 7)) if x % 2 == 0 and g.rng.random() < .6 else AIR, 'plant')
    for x in (24, 26, 28) if cond != 'boarded' else (24, 26):
        g.set(x, 1, 15, B('coarse_dirt'), 'trim'); g.set(x, 1, 16, B('coarse_dirt'), 'trim'); g.set(x, 1, 14, B('spruce_fence'), 'trim')
    g.set(6, 1, 13, B('campfire', lit=False, facing='north', signal_fire=False, waterlogged=False), 'trim')
    for x, z, f in ((6, 15, 'north'), (4, 13, 'east'), (6, 11, 'south')): g.seat(x, 1, z, f, 'spruce')
    path(g, 13, 17, 15, D - 1, ('coarse_dirt', 'gravel'))
    crates(g, ['food', 'medical', 'weapons'], [(10, 1, 9, 14, 15), (16, 1, 9, 20, 15), (16, 1, 9, 20, 15)]); g.crate(4, 6, 6, 'weapons')
    if cond != 'boarded': g.blood(14, 1, 18, 9); g.body(16, 1, 20); g.body(10, 1, 19); g.blood(18, 1, 12, 7)
    return finish(g, cond, [(10, 1, 9, 14, 15), (16, 1, 9, 20, 15)], (19, 4, 14, 3.4), 'deepslate_tile')


def library(cond='looted', seed=55):
    """Town library: steps, columns under a pediment, a two-storey reading room with a gallery of shelves."""
    W, D = 29, 27
    g = Grid(W, 22, D, seed)
    g.ground(); curb(g)
    x0, z0, x1, z1 = 3, 3, 25, 17
    m = mix(seed, 'smooth_sandstone', ('sandstone', .14), ('cut_sandstone', .1)); w = lambda x, y, z: B('chiseled_sandstone') if y == 10 else m(x, y, z)
    g.fill(x0, 1, z0, x1, 1, z1, 'dark_oak_planks', 'floor'); g.walls(x0, 1, z0, x1, 1, z1, 'stone_bricks'); g.walls(x0, 2, z0, x1, 10, z1, w); g.fill(x0 + 1, 2, z0 + 1, x1 - 1, 9, z1 - 1, AIR)
    g.fill(x0 + 1, 10, z0 + 1, x1 - 1, 10, z1 - 1, 'smooth_quartz', 'ceil')
    g.roof(x0 - 1, z0 - 1, x1 + 1, z1 + 1, 11, 'x', 1); g.roof(8, 12, 20, 20, 11, 'z', 1)
    g.build_roof('weathered_cut_copper', wall='smooth_sandstone', footprint=[(x0, z0, x1, z1, 10), (9, 12, 19, 20, 10)])
    g.fill(9, 10, 18, 19, 10, 20, 'smooth_sandstone', 'wall')
    # porch
    g.fill(8, 1, 18, 20, 1, 20, 'stone_bricks', 'floor')
    for x in range(8, 21): g.set(x, 1, 21, ST('stone_brick', 'north'), 'trim')
    for x in (9, 12, 16, 19):
        g.set(x, 2, 20, 'chiseled_quartz_block' if x in (9, 19) else 'chiseled_quartz_block', 'wall'); g.fill(x, 3, 20, x, 8, 20, B('quartz_pillar', axis='y'), 'wall'); g.set(x, 9, 20, 'chiseled_quartz_block', 'wall')
    for x in (13, 14, 15): g.sign(x, 10, 21, 'south', {13: ['', 'PUBLIC'], 14: ['', 'LIBRARY'], 15: ['', 'EST. 1911']}[x], 'birch')
    for x in (13, 15): g.door(x, 2, z1, 'north', 'dark_oak', open=g.rng.random() < .6, hinge='left' if x == 13 else 'right')
    g.set(14, 2, z1, 'smooth_sandstone', 'wall'); g.fill(13, 4, z1, 15, 5, z1, 'glass_pane', 'glass')
    for x in (5, 10, 17, 22): 
        for y in (3, 7): g.window(x, y, z1, 2, 2 if y == 3 else 2, 'south', win(g, cond, .4)); g.window(x, y, z0, 2, 2, 'north', win(g, cond, .4))
    for z in (6, 12):
        for y in (3, 7): g.window(x0, y, z, 2, 2, 'west', win(g, cond, .4)); g.window(x1, y, z, 2, 2, 'east', win(g, cond, .4))
    # gallery round the room at y=6
    for x in range(x0 + 1, x1):
        for z in range(z0 + 1, z1):
            if x <= 6 or x >= 22 or z <= 6: g.set(x, 6, z, 'dark_oak_planks', 'floor')
    for x in range(7, 22):
        g.set(x, 7, 6, B('dark_oak_fence'), 'trim') if g.rng.random() > .06 else None
    for z in range(7, z1):
        for x in (6, 22): g.set(x, 7, z, B('dark_oak_fence'), 'trim') if g.rng.random() > .06 else None
    for x, z in ((6, 9), (6, 14), (22, 9), (22, 14), (10, 6), (18, 6)): g.fill(x, 2, z, x, 5, z, B('stripped_dark_oak_log', axis='y'), 'wall')
    steps(g, 4, 16, 'north', 2, 5, 'dark_oak')
    # shelves
    for x in range(5, 25, 3):
        if x in (14,): continue
        g.books(x, 7, z0 + 1, 'south', 2, 3)
    for z in (8, 11): g.books(x1 - 1, 7, z, 'west', 2, 3)
    for x in (9, 12, 16, 19):
        for z in range(8, 13):
            if g.rng.random() < .12: continue
            for y in (2, 3, 4):
                if y == 4 and g.rng.random() < .3: break
                g.furn(x, y, z, 'bookshelf' if g.rng.random() < .55 else B('chiseled_bookshelf', facing=g.pick('east', 'west'), **{f'slot_{k}_occupied': g.rng.random() < .5 for k in range(6)}))
    for x in range(5, 24, 4): g.books(x, 2, z0 + 1, 'south', 2, 3)
    # desk, tables with lamps, children's corner
    for x in range(12, 17): g.furn(x, 2, 15, 'dark_oak_planks') if x != 14 else g.furn(14, 2, 15, B('lectern', facing='south', has_book=False, powered=False))
    for x in (8, 20):
        g.furn(x, 2, 15, B('dark_oak_slab', type='top')); g.furn(x, 3, 15, B('candle', candles=1, lit=False, waterlogged=False)); g.seat(x - 1, 2, 15, 'east', 'dark_oak'); g.seat(x + 1, 2, 15, 'west', 'dark_oak')
    g.rug(23, 2, 11, 24, 15, 'light_blue', 'yellow'); g.rug(13, 2, 8, 15, 13, 'red')
    for x in (9, 14, 19):
        for y in (8, 9): g.set(x, y, 10, B('chain', axis='y'), 'trim')
        g.set(x, 7, 10, B('lantern', hanging=True, waterlogged=False), 'trim')
    crates(g, ['utility', 'medical', 'food'], [(4, 2, 4, 24, 7), (23, 7, 4, 24, 16), (4, 7, 7, 5, 12)])
    path(g, 12, 22, 16, D - 2); g.tree(4, 22, 6, 2, 'oak'); g.tree(24, 22, 6, 2, 'oak'); g.seat(9, 1, 24, 'south', 'spruce'); g.seat(19, 1, 24, 'south', 'spruce')
    if cond == 'boarded': g.sign(12, 4, 21, 'south', ['', 'SAFE HAVEN', 'QUIET PLEASE'], 'spruce', 'red') if solid(g.get(12, 4, 20)) else None; g.fill(8, 2, 13, 11, 2, 13, 'dark_oak_planks', 'furn')
    if cond in ('looted', 'overgrown'): g.blood(14, 2, 12, 9); g.body(17, 2, 14)
    return done(g, cond, [(4, 2, 4, 24, 16), (4, 7, 4, 24, 5), (23, 7, 6, 24, 16)], (20, 9, 8, 4.4))


def stripmall(cond='looted', seed=56, c='orange_terracotta'):
    """Low strip mall: laundromat, barber, bar and a pizza place under one covered walk, with a big car park."""
    W, D = 35, 28
    g = Grid(W, 14, D, seed)
    g.ground(); paved(g, 0, 13, W - 1, D - 2, (3, 32, 19, 23, 4)); curb(g)
    m = mix(seed, 'smooth_sandstone', ('sandstone', .15)); w = lambda x, y, z: B(c) if y >= 5 else m(x, y, z)
    x0, z0, x1, z1 = 1, 2, 33, 10
    box_(g, x0, z0, x1, z1, 4, w, 'polished_diorite', base='smooth_stone')
    flat_roof(g, x0, z0, x1, z1, 5, w, 'smooth_quartz', cornice=False)
    g.fill(x0, 0, z1 + 1, x1, 0, z1 + 2, 'smooth_stone', 'path')
    # covered walk
    for x in range(x0, x1 + 1):
        g.set(x, 5, z1 + 1, B('smooth_quartz_slab', type='bottom'), 'roof'); g.set(x, 5, z1 + 2, B('smooth_quartz_slab', type='bottom') if x % 8 != 1 else 'smooth_quartz', 'roof')
        if x % 8 == 1: g.fill(x, 1, z1 + 2, x, 4, z1 + 2, 'smooth_sandstone' if x not in (1, 33) else 'smooth_sandstone', 'wall')
    names = [('laundromat', ['', 'WASH & GO'], 'light_blue_concrete'), ('barber', ['', "TONY'S CUTS"], 'red_concrete'), ('bar', ['', 'LUCKY 7 BAR'], 'green_concrete'), ('pizza', ['', "SAL'S PIZZA"], 'yellow_concrete')]
    rooms = []
    for i, (k, s, col) in enumerate(names):
        a = x0 + i * 8; b = a + 8
        if i: g.fill(a, 1, z0 + 1, a, 4, z1 - 1, 'smooth_quartz', 'wall')
        for x in range(a + 2, b - 1): g.set(x, 6, z1 + 1, col, 'trim') if g.rng.random() > .08 else None
        g.sign(a + 4, 6, z1 + 2, 'south', s, 'dark_oak', 'white', True) if not g.empty(a + 4, 6, z1 + 1) else None
        glass_row(g, [a + 1, a + 2, a + 5, a + 6, a + 7][:5], 1, 3, z1, cond)
        g.door(a + 4, 1, z1, 'north', 'birch', open=cond != 'boarded' or g.rng.random() < .3)
        g.door(a + 6, 1, z0, 'south', 'iron', open=True)
        r = (a + 1, z0 + 1, b - 1, z1 - 1)
        if k == 'laundromat': laundromat(g, *r)
        elif k == 'barber': barber(g, *r)
        elif k == 'bar': bar(g, *r)
        else:
            for x in range(a + 1, a + 6): g.furn(x, 1, 6, 'bricks' if x % 2 else 'white_terracotta')
            g.furn(a + 1, 1, 3, 'bricks'); g.furn(a + 2, 1, 3, B('furnace', facing='south', lit=False)); g.furn(a + 3, 1, 3, 'bricks'); 
            for x in (1, 2, 3): g.furn(a + x, 2, 3, ST('brick', 'north'))
            g.furn(a + 4, 1, 3, B('barrel', facing='south', open=True))
            g.table(a + 2, 1, 8, 'spruce', 'red'); g.seat(a + 1, 1, 8, 'east', 'spruce'); g.table(a + 6, 1, 8, 'spruce', 'red'); g.seat(a + 6, 1, 7, 'south', 'spruce')
        rooms.append((a + 1, 1, z0 + 1, b - 1, z1 - 1))
    crates(g, ['utility', 'medical', 'food', 'food'], rooms)
    pole_sign(g, 31, 25, 7, c, 'white_concrete', ['MAPLE PLAZA', 'WASH  CUTS', 'BAR  PIZZA'], 5)
    car(g, 5, 1, 18, 'south', 'sedan', 'yellow', 'wreck'); car(g, 13, 1, 18, 'south', 'van', 'silver', 'burnt' if cond == 'burnt' else 'rust'); car(g, 25, 1, 19, 'south', 'suv', 'red', 'wreck') if cond != 'boarded' else None
    for x, z in ((9, 16), (10, 16), (20, 21), (28, 17)): g.set(x, 1, z, B('hopper', facing='down', enabled=True), 'junk')  # shopping carts
    dumpster(g, 3, 0); dumpster(g, 20, 0)
    if cond == 'boarded': g.sign(10, 3, z1 + 3, 'south', ['', 'BITTEN TIED', 'UP IN THE BAR'], 'spruce', 'red') if solid(g.get(10, 3, z1 + 2)) else None
    if cond in ('looted', 'overgrown'): g.blood(18, 1, 14, 9); g.body(21, 1, 14)
    return done(g, cond, rooms, (22, 5, 6, 3.8))


def storage(cond='looted', seed=57, c='orange_terracotta'):
    """Self storage: two rows of roll-door units behind a chain fence. Some doors are up."""
    W, D = 31, 29
    g = Grid(W, 14, D, seed)
    g.ground(); paved(g, 1, 1, W - 2, D - 2); curb(g)
    m = mix(seed, 'light_gray_concrete', ('polished_andesite', .14)); kinds = ['utility', 'weapons', 'food', 'medical']
    rooms = []; k = 0
    for z0, f in ((2, 'south'), (15, 'north')):
        z1 = z0 + 6
        x0, x1 = 2, 26
        g.fill(x0, 0, z0, x1, 0, z1, 'smooth_stone', 'floor'); g.walls(x0, 1, z0, x1, 4, z1, m); g.fill(x0 + 1, 1, z0 + 1, x1 - 1, 3, z1 - 1, AIR); g.fill(x0, 4, z0, x1, 4, z1, 'light_gray_concrete', 'ceil')
        g.roof(x0 - 1, z0 - 1, x1 + 1, z1 + 1, 5, 'x', 1); g.build_roof('cobbled_deepslate', wall=m, footprint=[(x0, z0, x1, z1, 4)]); g.roofs.clear()
        front = z1 if f == 'south' else z0
        for i in range(6):
            a = x0 + i * 4
            if i: g.fill(a, 1, z0 + 1, a, 3, z1 - 1, 'light_gray_concrete', 'wall')
            state = 'open' if g.rng.random() < (.55 if cond != 'boarded' else .4) or i == 2 else 'half' if g.rng.random() < .4 else 'shut'
            for x in (a + 1, a + 2, a + 3):
                for y in (1, 2, 3):
                    g.set(x, y, front, AIR if state == 'open' or state == 'half' and y < 3 else B(c), 'wall')
            g.sign(a + 4, 2, front + (1 if f == 'south' else -1), f, ['', 'UNIT', str(i + 1 + (6 if z0 > 9 else 0))], 'birch')
            if state != 'shut':
                room(g, g.pick('storage', 'storage', 'garage', 'living', 'study'), a + 1, 1, z0 + 1, a + 3, z1 - 1); rooms.append((a + 1, 1, z0 + 1, a + 3, z1 - 1))
    crates(g, kinds, g.rng.sample(rooms, min(4, len(rooms))))
    # office at the gate
    box_(g, 21, 23, 27, 26, 3, mix(seed, 'white_concrete', ('calcite', .2)), 'spruce_planks', base='smooth_stone'); g.fill(20, 5, 22, 28, 5, 27, B('smooth_quartz_slab', type='bottom'), 'roof')
    g.door(21, 1, 25, 'east', 'spruce', open=True); g.window(23, 2, 26, 3, 1, 'south', win(g, cond, .5)); g.window(23, 2, 23, 3, 1, 'north', win(g, cond, .5)); g.furn(24, 1, 25, 'spruce_planks'); g.furn(24, 1, 24, B('spruce_slab', type='top')); g.seat(25, 1, 24, 'west', 'dark_oak'); g.furn(26, 1, 25, B('barrel', facing='west', open=True))
    for x in range(21, 28): g.set(x, 5, 27, c, 'trim')
    g.fence_line(0, 0, W - 1, 0, 'iron_bars', .06); g.fence_line(0, 0, 0, D - 3, 'iron_bars', .06); g.fence_line(W - 1, 0, W - 1, D - 3, 'iron_bars', .06); g.fence_line(0, D - 3, 9, D - 3, 'iron_bars', .06)
    for p in [p for p, r in g.role.items() if r == 'fence']: g.set(p[0], 2, p[2], B('iron_bars') if g.rng.random() > .1 else B('cobweb'), 'fence') if g.empty(p[0], 2, p[2]) else None
    for x in (10, 18): g.fill(x, 1, D - 3, x, 4, D - 3, 'polished_andesite', 'fence')
    g.sign(10, 3, D - 2, 'south', ['', 'U-LOCK-IT', 'STORAGE'], 'dark_oak', 'yellow', True)
    car(g, 14, 1, 22, 'south', 'pickup', 'rust', 'wreck'); car(g, 9, 1, 11, 'east', 'van', 'white', 'burnt' if cond == 'burnt' else 'rust')
    for x, z in ((19, 11), (20, 12), (5, 12)): g.set(x, 1, z, g.pick(B('barrel', facing='up', open=False), 'brown_wool', B('hay_block', axis='x')), 'junk')
    g.sofa(23, 1, 12, 'north', 3, 'mangrove'); g.body(12, 1, 13); g.blood(16, 1, 11, 7)
    return done(g, cond, rooms + [(22, 1, 24, 26, 25)], (17, 4, 5, 3.2))


def bowling(cond='looted', seed=58, c='blue_concrete'):
    """Bowling alley: four lanes with pins, shoe desk, snack bar and a giant pin on the roof."""
    W, D = 27, 34
    g = Grid(W, 22, D, seed)
    g.ground(); paved(g, 0, 25, W - 1, D - 2, (3, 23, 27, 31, 4)); curb(g)
    x0, z0, x1, z1 = 2, 2, 24, 23
    m = mix(seed, 'light_gray_concrete', ('polished_andesite', .1), ('white_concrete', .1)); w = lambda x, y, z: B(c) if y in (4, 6) else m(x, y, z)
    box_(g, x0, z0, x1, z1, 5, w, 'gray_concrete', base='smooth_stone', ceil='black_concrete')
    flat_roof(g, x0, z0, x1, z1, 6, w, 'smooth_quartz')
    # facade: raised centre with the pin
    g.fill(9, 1, z1 + 1, 17, 9, z1 + 1, lambda x, y, z: B(c) if (x + y) % 3 else B('white_concrete'), 'wall'); g.fill(11, 1, z1, 15, 3, z1 + 1, AIR); 
    for x in (12, 14): g.door(x, 1, z1, 'north', 'birch', open=cond != 'boarded', hinge='left' if x == 12 else 'right')
    g.set(13, 1, z1, 'smooth_quartz', 'wall'); g.set(13, 2, z1, 'smooth_quartz', 'wall'); g.fill(11, 1, z1, 11, 3, z1, 'smooth_quartz', 'wall'); g.fill(15, 1, z1, 15, 3, z1, 'smooth_quartz', 'wall'); g.fill(12, 3, z1, 14, 3, z1, 'glass_pane', 'glass')
    for y, r in ((10, 1), (11, 2), (12, 2), (13, 1), (14, 0), (15, 0), (16, 1), (17, 0)):
        for x in (12, 13, 14):
            for z in (z1 - 1, z1, z1 + 1):
                if abs(x - 13) + abs(z - z1) <= r: g.set(x, y, z, 'red_concrete' if y == 14 else 'white_concrete', 'trim')
    for x, l in ((11, ['', 'COSMIC']), (13, ['', 'LANES']), (15, ['', 'OPEN LATE'])): g.sign(x, 6, z1 + 2, 'south', l, 'dark_oak', 'yellow', True)
    glass_row(g, range(4, 8), 2, 3, z1, cond); glass_row(g, range(19, 23), 2, 3, z1, cond)
    # lanes at the back, one step down into the pins
    for i, a in enumerate((4, 9, 14, 19)):
        for z in range(z0 + 1, 15):
            for x in range(a, a + 3): g.set(x, 0, z, B('stripped_birch_log', axis='z') if g.rng.random() > .05 else B('birch_planks'), 'floor')
            for x in (a - 1, a + 3): g.set(x, 0, z, 'black_concrete', 'floor')
        for x, z in ((a, 4), (a + 1, 4), (a + 2, 4), (a + 1, 5)):
            if g.rng.random() < .6: g.furn(x, 1, z, B('white_candle', candles=1, lit=False, waterlogged=False))
        g.fill(a, 3, 5, a + 2, 4, 5, ('red_concrete', 'yellow_concrete', 'lime_concrete', 'magenta_concrete')[i], 'trim')
        g.furn(a + 3, 1, 15, 'polished_blackstone'); g.furn(a + 3, 2, 15, B('gray_stained_glass_pane'))
        for x, z, f in ((a, 17, 'north'), (a + 1, 17, 'north'), (a + 2, 17, 'north')): g.seat(x, 1, z, f, ('mangrove', 'warped')[i % 2])
        g.furn(a + 3, 1, 17, B('barrel', facing='up', open=True) if i % 2 else B('decorated_pot', facing='south'))
    # shoe desk left, snack bar right
    for z in range(19, 23): g.furn(6, 1, z, 'smooth_quartz') if z != 22 else None
    for z in (19, 20, 21): g.furn(3, 1, z, B('barrel', facing='east', open=g.rng.random() < .4)); g.furn(3, 2, z, B('chiseled_bookshelf', facing='east', **{f'slot_{k}_occupied': g.rng.random() < .6 for k in range(6)}))
    for z in range(19, 23): g.furn(20, 1, z, 'smooth_quartz') if z != 19 else None
    for z in (20, 21, 22): g.furn(18, 1, z, B('crimson_slab', type='bottom'))
    g.furn(23, 1, 20, B('smoker', facing='west', lit=False)); g.furn(23, 1, 21, B('cauldron')); g.furn(23, 1, 22, 'white_concrete'); g.furn(23, 2, 22, 'white_concrete')
    g.furn(9, 1, 22, B('jukebox', has_record=False)); g.door(23, 1, z0, 'south', 'iron', open=True)
    crates(g, ['food', 'utility', 'weapons'], [(21, 1, 19, 23, 22), (4, 1, 19, 5, 22), (3, 1, 3, 23, 6)])
    car(g, 5, 1, 27, 'south', 'pickup', 'blue', 'wreck'); car(g, 17, 1, 27, 'south', 'sedan', 'white', 'burnt' if cond == 'burnt' else 'rust'); dumpster(g, 6, 0)
    if cond == 'boarded': g.sign(10, 3, z1 + 2, 'south', ['', 'SHELTER FULL', 'SORRY'], 'spruce', 'red')
    if cond in ('looted', 'overgrown'): g.blood(12, 1, 18, 9); g.body(15, 1, 19); g.blood(10, 1, 9, 6)
    return done(g, cond, [(3, 1, 3, 23, 22)], (17, 7, 11, 4.4))


MORE_HOUSES = [brownstones, modern, cabin, laststand]
MORE_CIVIC = [library, stripmall, storage, bowling]

if __name__ == '__main__':
    from houses import CONDS
    for fn in MORE_HOUSES + MORE_CIVIC:
        for i, c in enumerate(CONDS): check(fn(c, seed=10 * i + 1), f'{fn.__name__} {c}')
