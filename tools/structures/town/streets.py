"""Streets of the town: road pieces that follow the ground, and the wrecks, barricades and lamps that stand on them.

Road pieces are 11 wide (x: 2 pavement, 7 asphalt, 2 pavement) and run along z. They are placed terrain_matching, so
only things one block wide are drawn into them; everything bigger is its own rigid piece, hung on an 'up' connector.
"""
from townkit import *
from civic import sos, firetruck

ROAD_H = 12  # height of a road piece's box: wrecks must fit inside it, also on a slope
NS = 'alekseyshordes:town/'


def lane(g, x0, x1, z0, z1, crack=.7):
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1): g.set(x, 0, z, *asphalt(g, x, z, crack))


def paint(g, x, z, c='white_concrete', worn='light_gray_concrete', keep=.75):
    if g.role.get((x, 0, z)) == 'path' and g.rng.random() < keep: g.set(x, 0, z, c if g.rng.random() < .7 else worn, 'path')


def socket(g, x, z, pool, name='prop', top=None):
    """Connector for something that stands on the road."""
    under = g.get(x, 0, z)
    g.jigsaw(x, 0, z, 'up', NS + name, NS + name, NS + pool, under[0], 'aligned' if top else 'rollable', top or 'north')


def trash(g, xs, zs, share=.02):
    for x in xs:
        for z in zs:
            if g.empty(x, 1, z) and g.role.get((x, 0, z)) == 'path' and g.rng.random() < share:
                g.set(x, 1, z, g.pick(B('light_gray_carpet'), B('brown_carpet'), B('white_carpet'), B('stone_button', face='floor', facing='north', powered=False), B('dead_fire_coral_fan', waterlogged=False)), 'mess')


def kerb(g, z0, z1, density=.12):
    """Small street furniture along both pavements."""
    for x, f in ((1, 'east'), (9, 'west')):
        for z in range(z0, z1 + 1):
            if g.role.get((x, 0, z)) != 'path' or not g.empty(x, 1, z) or g.rng.random() > density: continue
            k = g.rng.choice(['hydrant', 'bin', 'bin', 'meter', 'meter', 'post', 'paper', 'planter', 'bench'])
            if k == 'hydrant': g.set(x, 1, z, 'red_nether_brick_wall', 'trim')
            elif k == 'bin': g.set(x, 1, z, g.pick(B('composter', level=g.rng.randint(0, 6)), B('cauldron')), 'trim')
            elif k == 'meter': g.set(x, 1, z, 'andesite_wall', 'trim')
            elif k == 'post': g.set(x, 1, z, B('blue_concrete'), 'trim')
            elif k == 'paper': g.set(x, 1, z, B('barrel', facing=f, open=True), 'trim')
            elif k == 'planter': g.set(x, 1, z, B('rooted_dirt'), 'trim'); g.set(x, 2, z, B('oak_leaves', persistent=True, distance=7, waterlogged=False), 'trim')
            else: g.seat(x, 1, z, f, 'spruce')


def road(L, lots=None, lot_pool=None, ends=('ends', 'ends'), target='road', seed=1, main=False, props=2, crack=.78):
    """Straight piece. lots: z positions of the lot connectors; lot_pool: pools for the west and the east side."""
    g = Grid(11, ROAD_H, L, seed)
    lane(g, 2, 8, 0, L - 1, crack)
    for z in range(L):
        for x in (0, 1, 9, 10): g.set(x, 0, z, *sidewalk(g, x, z))
        if z % 5 < 3: paint(g, 5, z, 'yellow_concrete', 'yellow_terracotta', .8)
        if main and z % 6 == 2:
            for x in (2, 8): paint(g, x, z)
    n = Noise(seed + 8, 3)
    for z in range(L):  # a crack that wandered across the road
        x = 2 + int(6 * n(3, 0, z * .7))
        if g.rng.random() < .55 and g.role.get((x, 0, z)) == 'path': g.set(x, 0, z, g.pick('cobbled_deepslate', 'gravel', 'tuff'), 'path')
    kerb(g, 1, L - 2, .13 if main else .06)
    trash(g, range(0, 11), range(L), .025)
    g.set(5, 1, L - 1, AIR); g.set(5, 1, 0, AIR)
    g.jigsaw(5, 1, 0, 'north', NS + 'road', NS + target, NS + ends[0]); g.jigsaw(5, 1, L - 1, 'south', NS + 'road', NS + target, NS + ends[1])
    for z in lots or []:
        g.set(0, 1, z, AIR); g.set(10, 1, z, AIR)
        g.jigsaw(0, 1, z, 'west', NS + 'lot_street', NS + 'lot', NS + lot_pool[0] if lot_pool[0] else 'minecraft:empty'); g.jigsaw(10, 1, z, 'east', NS + 'lot_street', NS + 'lot', NS + lot_pool[1] if lot_pool[1] else 'minecraft:empty')
    for i in range(props):
        z = int((i + .5) * L / props) + g.rng.randint(-1, 1)
        big = i == props // 2
        socket(g, 5 if big else 3 if (i + seed) % 2 else 7, z, 'props_big' if big else 'props')
    for z in range(6, L - 3, 14):
        for x, s in ((1, 'lamps'), (9, 'lamps')):
            if (z // 14 + (x > 5)) % 2 == 0: g.set(x, 1, z, AIR); g.set(x, 0, z, 'smooth_stone', 'path'); socket(g, x, z, s, 'lamp', 'north' if x < 5 else 'south')
    g.plants(.7)
    g.connect()
    return g


def crossing(pools, seed=5, lights=True, names=('road',) * 4):
    """Four-way crossing, 11x11, with zebra stripes. pools and names: north, east, south, west."""
    g = Grid(11, ROAD_H, 11, seed)
    for x in range(11):
        for z in range(11):
            corner = (x < 2 or x > 8) and (z < 2 or z > 8)
            g.set(x, 0, z, *(sidewalk(g, x, z) if corner else asphalt(g, x, z, .8)))
    for i in range(2, 9, 2):
        for a, b in ((i, 0), (i, 10), (0, i), (10, i), (i, 1), (i, 9), (1, i), (9, i)): paint(g, a, b)
    trash(g, range(11), range(11), .04)
    for (x, z, f), p, n in zip(((5, 0, 'north'), (10, 5, 'east'), (5, 10, 'south'), (0, 5, 'west')), pools, names):
        g.set(x, 1, z, AIR); g.jigsaw(x, 1, z, f, NS + n, NS + 'road', NS + p)
    socket(g, 5, 5, 'props_crossing')
    if lights:
        for x, z in ((1, 1), (9, 9)): g.set(x, 0, z, 'smooth_stone', 'path'); socket(g, x, z, 'signals', 'lamp', 'north' if x < 5 else 'south')
    g.plants(.6); g.connect()
    return g


def end(kind='barricade', seed=6):
    """Where the town stops: a roadblock, or asphalt that crumbles into the field."""
    L = 12
    g = Grid(11, ROAD_H, L, seed)
    for z in range(L):
        for x in range(11):
            k = (L - 1 - z) / L  # 0 at the town side
            if g.rng.random() < k * 1.25 - .15: g.set(x, 0, z, *((B('coarse_dirt'), 'ground') if g.rng.random() < .45 else (B('grass_block', snowy=False), 'ground')) if g.rng.random() < .9 else (B('gravel'), 'path'))
            else: g.set(x, 0, z, *(asphalt if 2 <= x <= 8 else sidewalk)(g, x, z))
    g.set(5, 1, L - 1, AIR); g.jigsaw(5, 1, L - 1, 'south', NS + 'road', NS + 'road', 'minecraft:empty')
    if kind == 'barricade': socket(g, 5, 7, 'roadblock')
    g.plants(.8); g.connect()
    return g


# ------------------------------------------------------------------------------------------- things on the road
def prop(w, d, h=8, seed=1):
    g = Grid(w, h, d, seed)
    g.loose = True
    return g


def plug(g, x, z, name='prop', top='north'):
    """Foot of a rigid prop: sits in the block it stands on (y=1), points down."""
    b = g.get(x, 1, z)
    final = b[0] + ('[' + ','.join(f'{k}={v}' for k, v in b[1]) + ']' if b[1] else '')
    if nm(b).endswith('_stairs') or 'sign' in nm(b): raise ValueError('plug on ' + b[0])
    g.jigsaw(x, 1, z, 'down', NS + name, NS + name, 'minecraft:empty', final, 'rollable', top)
    return g


def p_car(kind='sedan', paint_='red', state='rust', seed=1, load=False):
    g = prop(5, 9, 6, seed)
    car(g, 2, 1, 1, 'south', kind, paint_, state)
    if load:  # a family's things tied to the roof
        for z, b in ((3, B('brown_wool')), (4, B('barrel', facing='up', open=False))): g.set(2, 4, z, b, 'car')
        g.set(1, 4, 4, B('red_carpet'), 'car')
    if state in ('wreck', 'burnt') and g.rng.random() < .5: g.blood(0, 1, 3, 1)
    g.connect()
    return plug(g, 2, 4)


def p_pile(seed=2):
    """Two cars that hit each other."""
    g = prop(9, 9, 7, seed)
    car(g, 2, 1, 1, 'south', 'sedan', g.pick('red', 'white', 'silver'), 'wreck')
    car(g, 6, 1, 7, 'north', 'pickup', g.pick('blue', 'green', 'tan'), 'wreck')
    g.set(4, 1, 4, B('cobblestone_slab', type='bottom'), 'car')
    g.body(4, 1, 6); g.connect()
    return plug(g, 4, 4)


def p_bus(state='wreck', seed=3, body='yellow_concrete', trim='bamboo_mosaic'):
    """School bus, 13 long; its windows are boarded from the inside."""
    g = prop(5, 15, 8, seed)
    if state == 'burnt': body, trim = 'blackstone', 'blackstone'
    r = g.rng
    for z in range(1, 14):
        for x in (1, 2, 3):
            wheel = z in (3, 10) and x != 2
            rusty = Noise(seed, 2)(x, 1, z) > .68 and state != 'burnt'
            g.set(x, 1, z, 'black_concrete' if wheel else 'brown_terracotta' if rusty else body, 'car')
            if z < 12:
                side = x != 2 or z == 1
                if side: 
                    g.set(x, 2, z, 'black_concrete' if z % 12 == 0 else 'brown_terracotta' if rusty else body, 'car')
                    win_ = z % 2 == 0 and z != 1
                    g.set(x, 3, z, (AIR if r.random() < .4 or state == 'burnt' else B('spruce_planks') if r.random() < .4 else B('gray_stained_glass')) if win_ else B(body), 'car')
                elif z % 2 and z > 2: g.seat(x, 2, z, 'south', 'dark_oak')
                g.set(x, 4, z, B(trim + '_slab', type='bottom') if r.random() > .05 or state != 'burnt' else AIR, 'car')
            elif z == 12: g.set(x, 2, z, B(trim + '_slab', type='bottom') if x != 2 else body, 'car')
            else: g.set(x, 2, z, AIR)
    for x in (1, 2, 3): g.set(x, 3, 11, 'gray_stained_glass' if state != 'burnt' and r.random() < .6 else AIR, 'car')
    g.set(3, 2, 9, AIR); g.set(3, 3, 9, AIR)
    g.set(3, 1, 9, B('smooth_stone_slab', type='bottom'), 'car')
    g.sign(4, 3, 6, 'east', ['SCHOOL', 'BUS 12'], 'bamboo') if not g.empty(3, 3, 6) and state != 'burnt' else None
    if state != 'burnt': g.crate(2, 2, 3, 'food')
    g.connect()
    return plug(g, 2, 7)


def p_police(seed=4):
    g = prop(9, 9, 7, seed)
    car(g, 2, 1, 1, 'south', 'police', 'black', 'rust')
    for z in range(1, 8): 
        if z != 4: g.set(6, 1, z, B('smooth_quartz_slab', type='bottom') if z % 2 else B('orange_candle', candles=1, lit=False, waterlogged=False), 'fence')
    g.set(4, 1, 4, B('black_carpet'), 'mess'); g.body(5, 1, 6)
    g.connect()
    return plug(g, 4, 4)


def p_roadblock(seed=5):
    """Sandbags, wire and a warning across the whole road."""
    g = prop(11, 7, 7, seed)
    for x in range(11):
        if x == 7: continue
        g.set(x, 1, 3, g.pick('smooth_sandstone', B('smooth_sandstone_slab', type='double'), 'sandstone_wall'), 'fence')
        if g.rng.random() < .6: g.set(x, 2, 3, g.pick(B('smooth_sandstone_slab', type='bottom'), 'sandstone_wall'), 'fence')
        if g.rng.random() < .55: g.set(x, 1, 1, g.pick('cobweb', 'iron_bars', 'cobweb'), 'fence')
    g.set(5, 1, 3, 'smooth_sandstone', 'fence'); g.set(5, 2, 3, 'smooth_sandstone', 'fence')
    g.sign(5, 2, 2, 'north', ['QUARANTINE', 'TURN BACK', 'WE WILL FIRE'], 'spruce', 'red')
    for x, z in ((3, 5), (9, 5)): g.set(x, 1, z, B('barrel', facing='up', open=False), 'fence')
    g.crate(9, 1, 6, 'weapons'); g.set(2, 1, 5, B('campfire', lit=False, facing='north', signal_fire=False, waterlogged=False), 'fence')
    g.body(6, 1, 5); g.connect()
    return plug(g, 5, 3)


def p_barrier(seed=6):
    """Concrete barriers and cones."""
    g = prop(9, 4, 5, seed)
    for x in range(9):
        if x not in (6,): g.set(x, 1, 1 + (x > 4), 'diorite_wall' if g.rng.random() < .85 else AIR, 'fence')
    g.set(4, 1, 1, 'diorite_wall', 'fence')
    for x in (1, 6, 8): g.set(x, 1, 3, B('orange_candle', candles=1, lit=False, waterlogged=False), 'fence')
    g.connect()
    return plug(g, 4, 1)


def p_tree(seed=7):
    """A big tree that came down across the road."""
    g = prop(11, 9, 7, seed)
    for x in range(1, 10): g.set(x, 1, 4, B('oak_log', axis='x'), 'tree')
    for x, z in ((3, 3), (3, 5), (5, 5), (7, 3)): g.set(x, 1, z, B('oak_log', axis='z'), 'tree')
    g.set(0, 1, 4, B('rooted_dirt'), 'tree'); g.set(0, 2, 4, B('rooted_dirt'), 'tree'); g.set(0, 1, 3, 'rooted_dirt', 'tree'); g.set(0, 1, 5, 'coarse_dirt', 'tree')
    for x in range(5, 11):
        for y in range(1, 5):
            for z in range(1, 8):
                if ((x - 8) / 3) ** 2 + ((y - 1) / 2.6) ** 2 + ((z - 4) / 3) ** 2 + g.rng.uniform(-.2, .35) < 1 and g.empty(x, y, z): g.set(x, y, z, B('oak_leaves', persistent=True, distance=7, waterlogged=False), 'tree')
    g.connect()
    return plug(g, 5, 4)


def p_rubble(seed=8):
    g = prop(7, 7, 5, seed)
    for x in range(7):
        for z in range(7):
            d = math.hypot(x - 3, z - 3) / 3.4 + g.rng.uniform(-.25, .25)
            if d < 1: g.set(x, 1, z, g.pick('bricks', 'cobblestone', 'cracked_stone_bricks', B('brick_slab', type='bottom'), B('cobblestone_slab', type='bottom'), 'gravel'), 'mess')
            if d < .4: g.set(x, 2, z, g.pick(B('brick_slab', type='bottom'), B('cobblestone_stairs', facing=g.pick(*RING), half='bottom', shape='straight'), AIR), 'mess')
    g.set(3, 1, 3, 'bricks', 'mess'); g.connect()
    return plug(g, 3, 3)


def p_graves(seed=9):
    """Sheeted bodies in a row and a burn barrel."""
    g = prop(7, 5, 5, seed)
    for x in (0, 2, 4):
        for z in (0, 1): g.set(x, 1, z, B('white_carpet'), 'mess')
        if g.rng.random() < .6: g.blood(x, 1, 2, 2)
    g.set(6, 1, 2, B('cauldron'), 'fence')
    g.set(3, 1, 3, 'coarse_dirt', 'mess'); g.set(3, 2, 3, B('spruce_fence'), 'mess'); g.connect()
    return plug(g, 3, 3)


def p_lamp(seed=10, state='ok'):
    """Street lamp with an arm over the road."""
    g = prop(3, 1, 9, seed)
    h = 6 if state == 'ok' else 3
    g.fill(0, 1, 0, 0, h, 0, 'andesite_wall', 'trim')
    if state == 'ok':
        g.set(0, 7, 0, B('smooth_stone_slab', type='bottom'), 'trim'); g.set(1, 7, 0, B('smooth_stone_slab', type='bottom'), 'trim'); g.set(1, 6, 0, B('redstone_lamp', lit=False), 'trim')
    g.connect()
    return plug(g, 0, 0, 'lamp')


def p_pole(seed=11):
    """Power pole with its cross arm and a missing-person note."""
    g = prop(5, 2, 11, seed)
    g.fill(2, 1, 0, 2, 9, 0, B('stripped_spruce_log', axis='y'), 'trim')
    for x in range(5): g.set(x, 8, 0, B('stripped_spruce_log', axis='x') if x != 2 else B('stripped_spruce_log', axis='y'), 'trim')
    for x in (0, 4): g.set(x, 9, 0, B('lightning_rod', facing='up', powered=False), 'trim')
    g.sign(2, 2, 1, 'south', g.pick(['MISSING', 'ELLA, AGE 6', 'RED COAT'], ['CURFEW', 'SUNSET', 'TO SUNRISE'], ['LOST DOG', 'BISCUIT'], ['EVAC BUSES', 'LEFT AT 4 PM']), 'birch')
    g.connect()
    return plug(g, 2, 0, 'lamp', 'east')  # the cross arm runs along the road


def p_signal(seed=12):
    """Traffic lights on an arm, dead."""
    g = prop(5, 1, 9, seed)
    g.fill(0, 1, 0, 0, 7, 0, 'andesite_wall', 'trim')
    for x in range(1, 5): g.set(x, 7, 0, B('iron_bars'), 'trim')
    g.set(4, 5, 0, 'yellow_terracotta', 'trim')
    g.set(4, 6, 0, 'red_terracotta', 'trim'); g.set(4, 4, 0, 'green_terracotta', 'trim')
    g.connect()
    return plug(g, 0, 0, 'lamp')


def p_truck(seed=13):
    """Box truck with its load doors open."""
    g = prop(5, 12, 8, seed)
    m = mix(seed, 'white_concrete', ('light_gray_concrete', .15), ('brown_terracotta', .08))
    for z in range(1, 11):
        for x in (1, 2, 3):
            g.set(x, 1, z, 'black_concrete' if z in (3, 9) and x != 2 else 'gray_concrete', 'car')
            if z < 8:
                for y in (2, 3, 4):
                    if x != 2 or z == 7: g.set(x, y, z, m(x, y, z), 'car')
                g.set(x, 5, z, m(x, 5, z), 'car')
            elif z < 10: g.set(x, 2, z, m(x, 2, z) if x != 2 or z == 8 else B('spruce_stairs', facing='north', half='bottom', shape='straight'), 'car'); g.set(x, 3, z, B('gray_stained_glass') if g.rng.random() < .6 else AIR, 'car'); g.set(x, 4, z, B('smooth_quartz_slab', type='bottom'), 'car')
            else: g.set(x, 2, z, B('smooth_quartz_slab', type='bottom'), 'car')
    g.crate(2, 2, 5, g.pick('food', 'utility')); g.set(2, 2, 6, B('barrel', facing='north', open=True), 'car')
    g.set(4, 2, 1, B('iron_trapdoor', facing='north', half='bottom', open=True, powered=False), 'car')
    g.connect()
    return plug(g, 2, 5)


# ------------------------------------------------------------------------------------------- small lots
def pocket(seed=61):
    """Pocket park between two buildings."""
    g = Grid(11, 12, 13, seed); g.ground()
    for z in range(13): g.set(5, 0, z, g.pick('stone_bricks', 'cracked_stone_bricks', 'andesite'), 'path')
    g.tree(2, 5, 6, 2, 'oak'); g.tree(8, 9, 5, 2, 'birch'); g.seat(4, 1, 8, 'east', 'spruce'); g.seat(4, 1, 7, 'east', 'spruce'); g.set(6, 1, 4, B('composter', level=3), 'trim')
    g.body(3, 1, 9); g.plants(.8); g.connect()
    return g


def vacant(seed=62):
    """Vacant lot with a billboard, a tent and burn barrels."""
    g = Grid(17, 14, 17, seed); g.ground()
    for x in range(17):
        for z in range(17):
            if Noise(seed, 5)(x, 0, z) < .42: g.set(x, 0, z, g.pick('gravel', 'coarse_dirt', 'cobblestone'), 'path')
    for x in (4, 12): g.fill(x, 1, 3, x, 5, 3, B('stripped_spruce_log', axis='y'), 'trim')
    for x in range(2, 15):
        for y in range(5, 10): g.set(x, y, 4, ('white_concrete' if y in (6, 7, 8) and 2 < x < 14 else 'spruce_planks') if g.rng.random() > .1 else AIR, 'trim')
    for x in range(4, 13): g.set(x, 7, 4, 'red_concrete' if x % 3 else 'white_concrete', 'trim')
    g.sign(8, 6, 5, 'south', ['REPENT', 'THE END', 'IS HERE'], 'spruce', 'red')
    for z in range(9, 13):
        for i, x in enumerate(range(2, 7)): g.set(x, (1, 2, 3, 2, 1)[i], z, g.pick('green_wool', 'green_wool', 'lime_terracotta') if g.rng.random() > .06 else AIR, 'tent')
    g.bed(4, 1, 10, 'south', 'green'); g.crate(4, 1, 9, 'utility'); g.set(9, 1, 11, B('campfire', lit=False, facing='north', signal_fire=False, waterlogged=False), 'trim')
    g.seat(9, 1, 13, 'north', 'spruce'); g.seat(11, 1, 11, 'west', 'spruce'); g.set(13, 1, 8, 'cauldron', 'trim')
    for x in range(12, 16): g.fill(x, 1, 13, x, g.rng.randint(1, 2), 13, 'black_concrete', 'junk')
    g.fence_line(0, 0, 16, 0, 'iron_bars', .3); g.plants(.7); g.connect()
    return g


def playground(seed=63):
    """Playground: swings, slide, climbing frame, sandpit."""
    g = Grid(19, 12, 19, seed); g.ground()
    for x in range(2, 17):
        for z in range(3, 15): g.set(x, 0, z, g.pick('brown_terracotta', 'packed_mud', 'packed_mud', 'coarse_dirt'), 'path')
    # swings
    for x in (3, 9): 
        for z in (4, 6): g.fill(x, 1, z, x, 3, z, B('mangrove_fence'), 'trim')
        g.set(x, 4, 5, B('mangrove_fence'), 'trim'); g.set(x, 4, 4, B('mangrove_fence'), 'trim'); g.set(x, 4, 6, B('mangrove_fence'), 'trim')
    for x in range(3, 10): g.set(x, 4, 5, B('mangrove_log', axis='x'), 'trim')
    for x in (5, 7):
        g.set(x, 3, 5, B('chain', axis='y'), 'trim'); g.set(x, 2, 5, B('chain', axis='y'), 'trim')
        if g.rng.random() < .8: g.set(x, 1, 5, B('spruce_slab', type='top'), 'trim')
    # tower with a slide
    for x in (12, 15):
        for z in (4, 7): g.fill(x, 1, z, x, 6, z, B('warped_fence'), 'trim')
    g.fill(12, 3, 4, 15, 3, 7, 'warped_planks', 'trim')
    for i in range(3):
        for a in range(12 + i if i < 2 else 13, 16 - i if i < 2 else 15):
            for z in (4 + i if i < 2 else 5, 7 - i if i < 2 else 6): g.set(a, 7 + min(i, 1), z, B('yellow_concrete') if i else B('bamboo_mosaic_slab', type='bottom'), 'trim')
    for i, z in enumerate((8, 9, 10)):
        for x in (13, 14): g.set(x, 3 - i, z, B('bamboo_mosaic_stairs', facing='north', half='bottom', shape='straight'), 'trim')
    for y in (1, 2, 3): g.set(11, y, 5, B('ladder', facing='west'), 'trim')
    # sandpit and roundabout
    for x in range(3, 8):
        for z in range(9, 14):
            e = x in (3, 7) or z in (9, 13)
            g.set(x, 1 if e else 0, z, B('spruce_slab', type='bottom') if e else B('smooth_sandstone'), 'trim')
    g.set(5, 1, 11, B('decorated_pot', facing='south'), 'trim')
    g.crate(14, 1, 5, 'medical'); g.body(6, 1, 10); g.blood(13, 1, 12, 8)
    for x in range(19):
        for z in (0, 17):
            if g.rng.random() > .12 and not (z == 17 and x in (8, 9, 10)): g.set(x, 1, z, B('birch_fence'), 'fence')
    for z in range(17):
        for x in (0, 18): g.set(x, 1, z, B('birch_fence'), 'fence') if g.rng.random() > .12 else None
    g.seat(16, 1, 12, 'west', 'spruce'); g.seat(16, 1, 13, 'west', 'spruce'); g.tree(16, 15, 6, 2, 'oak')
    g.plants(.7); vines(g, .3); g.connect()
    return g


def props():
    """name: (pool, weight, function)"""
    P = {}
    combos = [('sedan', 'red', 'rust'), ('sedan', 'white', 'wreck'), ('sedan', 'blue', 'rust'), ('suv', 'green', 'wreck'), ('suv', 'silver', 'rust'), ('van', 'white', 'rust'), ('van', 'tan', 'wreck'),
              ('pickup', 'rust', 'rust'), ('pickup', 'red', 'wreck'), ('sedan', 'gray', 'burnt'), ('suv', 'gray', 'burnt'), ('sedan', 'yellow', 'wreck')]
    for i, (k, p, s) in enumerate(combos): P[f'car_{i}'] = ('props', 3, p_car(k, p, s, 100 + i, load=i in (4, 6)))
    P['pile'] = ('props_big', 3, p_pile()); P['barrier'] = ('props', 4, p_barrier()); P['tree_down'] = ('props_big', 3, p_tree()); P['rubble'] = ('props', 4, p_rubble()); P['bodies'] = ('props', 3, p_graves())
    P['truck'] = ('props', 3, p_truck()); P['police'] = ('props_big', 3, p_police()); P['bus'] = ('props_big', 3, p_bus()); P['bus_burnt'] = ('props_big', 2, p_bus('burnt', 33)); P['roadblock'] = ('roadblock', 1, p_roadblock())
    P['lamp'] = ('lamps', 5, p_lamp()); P['lamp_broken'] = ('lamps', 2, p_lamp(14, 'broken')); P['pole'] = ('lamps', 2, p_pole()); P['pole_b'] = ('lamps', 2, p_pole(29)); P['signal'] = ('signals', 1, p_signal())
    return P
