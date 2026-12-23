"""Ruined city bank: temple front with six columns and BANK in the frieze, copper dome over the teller hall, vault behind the counters."""
from towers import *

Q = 'smooth_quartz'
CX, CZ = 12.5, 11.5      # middle of the dome


def st(mat, f, half='bottom'): return B(mat + '_stairs', facing=f, half=half, shape='straight')


def outside(g, cond):
    """Walls, pilasters, cornice, portico, dome."""
    low = mix(g.seed, 'stone_bricks', ('andesite', .2), ('cracked_stone_bricks', .14), size=4)
    up = mix(g.seed + 1, 'smooth_sandstone', ('cut_sandstone', .2), ('sandstone', .08), size=4)
    pil = B('quartz_pillar', axis='y')
    x0, z0, x1, z1 = 2, 1, 23, 17
    g.fill(x0, 1, z0, x1, 1, z1, 'polished_deepslate', 'floor')
    g.fill(x0, 2, z0, x1, 2, z1, lambda x, y, z: B('polished_diorite' if (x + z) % 2 else 'polished_andesite'), 'floor')
    for y in (1, 2): g.walls(x0, y, z0, x1, y, z1, 'polished_deepslate' if y == 1 else 'deepslate_bricks')
    g.walls(x0, 3, z0, x1, 7, z1, low)
    g.fill(x0, 8, z0, x1, 8, z1, 'dark_oak_planks', 'floor'); g.walls(x0, 8, z0, x1, 8, z1, B(Q))
    g.walls(x0, 9, z0, x1, 12, z1, up)
    g.fill(x0, 13, z0, x1, 13, z1, lambda x, y, z: B(g.pick('smooth_stone', 'smooth_stone', 'andesite', 'gravel')), 'roof'); g.walls(x0, 13, z0, x1, 13, z1, B(Q))
    g.walls(x0, 14, z0, x1, 14, z1, up)
    # pilasters stand one block proud; the cornice runs over them, a balustrade on top
    posts = [(1, z, 'west') for z in (1, 5, 9, 13, 17)] + [(24, z, 'east') for z in (1, 5, 9, 13, 17)] + [(x, 0, 'north') for x in (2, 7, 18, 23)] + [(x, 18, 'south') for x in (2, 23)]
    for x, z, f in posts:
        g.fill(x, 1, z, x, 2, z, 'deepslate_bricks', 'wall'); g.fill(x, 3, z, x, 12, z, pil, 'wall')
        for y in (3, 8, 12): g.set(x, y, z, 'chiseled_quartz_block', 'wall')
        g.fill(x - DIRS[f][0], 15, z - DIRS[f][1], x - DIRS[f][0], 16, z - DIRS[f][1], Q, 'wall')
    for y in (8, 13):
        for x in range(x0 - 1, x1 + 2):
            for z, f in ((z0 - 1, 'south'), (z1 + 1, 'north')):
                if g.empty(x, y, z) and (y == 13 or 2 <= x <= 23): g.set(x, y, z, st(Q, f, 'top') if y == 13 else B(Q + '_slab', type='bottom'), 'trim')
        for z in range(z0, z1 + 1):
            for x, f in ((x0 - 1, 'east'), (x1 + 1, 'west')):
                if g.empty(x, y, z): g.set(x, y, z, st(Q, f, 'top') if y == 13 else B(Q + '_slab', type='bottom'), 'trim')
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            if (x in (x0, x1) or z in (z0, z1)) and g.empty(x, 15, z): g.set(x, 15, z, 'stone_brick_wall', 'trim')
    # windows: arched three-wide ones below, tall slits with hoods above
    for x, side in ((x0, 'west'), (x1, 'east')):
        for z in (2, 6, 10, 14):
            g.window(x, 4, z, 3, 3, side, win(g, cond, .45), sill='stone_brick_stairs')
            g.set(x, 6, z, st('stone_brick', 'north', 'top'), 'wall'); g.set(x, 6, z + 2, st('stone_brick', 'south', 'top'), 'wall')
            g.window(x, 10, z + 1, 1, 2, side, win(g, cond, .45), sill=Q + '_stairs', head=B(Q + '_slab', type='bottom'))
    for x in (3, 22):
        g.window(x, 4, z1, 1, 3, 'south', win(g, cond), sill='stone_brick_stairs', head=B(Q + '_slab', type='bottom')); g.window(x, 10, z1, 1, 2, 'south', win(g, cond), sill=Q + '_stairs', head=B(Q + '_slab', type='bottom'))
    for x in (4, 20):
        for y in (4, 10): g.window(x, y, z0, 2, 2, 'north', win(g, cond), sill='stone_brick_stairs')
    for x in (10, 14): g.window(x, 10, z0, 2, 2, 'north', win(g, cond), sill=Q + '_stairs')
    g.fill(8, 3, z0, 17, 7, z0, lambda x, y, z: B('deepslate_tiles' if y % 2 else 'polished_deepslate'), 'core')     # back of the vault
    # portico
    g.fill(4, 1, 18, 21, 2, 21, 'stone_bricks', 'floor'); g.fill(5, 2, 18, 20, 2, 21, lambda x, y, z: B(g.pick('polished_andesite', 'polished_andesite', 'andesite')), 'floor')
    for x in range(5, 21):
        g.set(x, 1, 22, 'stone_bricks', 'floor'); g.set(x, 2, 22, st('stone_brick', 'north'), 'floor'); g.set(x, 1, 23, st('stone_brick', 'north'), 'floor')
    for x in (4, 21):
        g.fill(x, 1, 22, x, 2, 23, 'deepslate_bricks', 'wall'); g.fill(x, 3, 23, x, 4, 23, 'polished_blackstone_wall', 'trim'); g.set(x, 5, 23, B('lantern', hanging=False, waterlogged=False) if cond != 'burnt' else B('polished_blackstone_slab', type='bottom'), 'trim')
        g.set(x, 3, 22, B(Q + '_slab', type='bottom'), 'trim')
    for x in (5, 8, 11, 14, 17, 20):
        g.fill(x, 3, 21, x, 9, 21, pil, 'wall')
        for y in (3, 9): g.set(x, y, 21, 'chiseled_quartz_block', 'wall')
        for d, f in ((-1, 'east'), (1, 'west')): g.set(x + d, 9, 21, st(Q, f, 'top'), 'trim')
        g.fill(x, 3, 17, x, 9, 17, pil, 'wall')
    marble = mix(g.seed + 2, Q, ('quartz_block', .3), size=4)
    g.fill(4, 10, 18, 21, 10, 21, Q, 'ceil'); g.walls(4, 11, 18, 21, 15, 21, marble); g.fill(4, 10, 21, 21, 10, 21, 'quartz_bricks', 'wall')
    for x in range(4, 22): g.set(x, 10, 22, B(Q + '_slab', type='top'), 'trim')
    x = 5
    for ch in 'BANK':
        for r, row in enumerate(FONT[ch]):
            for c, bit in enumerate(row):
                if bit == '1': g.set(x + c, 15 - r, 21, 'black_concrete', 'wall')
        x += len(FONT[ch][0]) + 1
    g.roof(3, 18, 22, 22, 16, 'z', 1)
    g.build_roof('waxed_oxidized_cut_copper', wall=up, footprint=[(4, 18, 21, 21, 15)])
    for x in (12, 13):
        for y in (17, 18): g.set(x, y, 21, 'waxed_cut_copper', 'wall')
    # front doors with a tall fanlight, windows behind the columns
    g.fill(12, 3, 17, 13, 6, 17, AIR)
    g.door(12, 3, 17, 'north', 'dark_oak', 'left', open=True); g.door(13, 3, 17, 'north', 'dark_oak', 'right', open=cond != 'looted')
    for x in (12, 13): g.set(x, 5, 17, 'polished_blackstone', 'wall'); g.set(x, 6, 17, 'glass_pane', 'glass')
    for x in (9, 15): g.window(x, 4, 17, 2, 3, 'south', win(g, cond, .5), sill='stone_brick_stairs')
    # dome on a drum
    cop = mix(g.seed + 4, 'waxed_oxidized_cut_copper', ('waxed_weathered_cut_copper', .3), ('waxed_oxidized_copper', .15), size=3)
    for x in range(6, 20):
        for z in range(5, 19):
            d = math.hypot(x - CX, z - CZ)
            if d < 4.4: g.set(x, 13, z, AIR)
            elif d < 5.4:
                for y in range(13, 18): g.set(x, y, z, Q if y in (13, 14, 17) else 'quartz_bricks', 'wall')
                if min(abs(x - CX), abs(z - CZ)) < 1 or abs(abs(x - CX) - abs(z - CZ)) < .1:
                    for y in (15, 16): g.set(x, y, z, 'glass_pane' if g.rng.random() < .5 else AIR, 'glass')
            elif d < 6.3 and g.empty(x, 17, z): g.set(x, 17, z, B(Q + '_slab', type='top'), 'trim')
            for y in range(18, 24):
                e = math.hypot(d, y - 17.6)
                if 4.4 <= e < 5.45: g.set(x, y, z, cop(x, y, z), 'wall')
    for x in (12, 13):
        for z in (11, 12): g.set(x, 23, z, Q, 'wall'); g.set(x, 24, z, 'waxed_oxidized_cut_copper_slab', 'trim')
    g.set(12, 24, 12, 'waxed_oxidized_cut_copper', 'trim'); g.set(12, 25, 12, B('lightning_rod', facing='up', powered=False, waterlogged=False), 'trim')
    # roof gear at the back
    for a, c in ((4, 3), (20, 4)):
        for i in (0, 1):
            for j in (0, 1): g.set(a + i, 14, c + j, 'light_gray_concrete', 'trim'); g.set(a + i, 15, c + j, B('iron_trapdoor', half='bottom', facing='north', open=False, powered=False), 'trim')


def inside_(g, cond):
    iw, pw = mix(g.seed + 6, 'white_terracotta', ('calcite', .2)), B('dark_oak_planks')
    wall = lambda x, y, z: pw if y in (3, 9) else iw(x, y, z)
    pil = B('quartz_pillar', axis='y')
    for x in (7, 18): g.fill(x, 3, 2, x, 7, 16, wall, 'wall'); g.fill(x, 9, 2, x, 12, 16, wall, 'wall')
    # the hall is open to the dome: a well with a railing, a gallery around it
    g.fill(10, 8, 9, 15, 8, 14, AIR)
    for x in range(9, 17):
        for z in range(8, 16):
            if x in (9, 16) or z in (8, 15): g.set(x, 8, z, Q, 'floor'); g.set(x, 9, z, B('iron_bars') if g.rng.random() > .08 else AIR, 'trim')
    for x in (9, 16):
        for z in (8, 15): g.fill(x, 9, z, x, 12, z, pil, 'wall')
        g.fill(x, 3, 15, x, 7, 15, pil, 'wall'); g.fill(x, 3, 10, x, 7, 10, pil, 'wall')
    for x in range(8, 18):      # compass rose under the dome
        for z in range(11, 17):
            d = math.hypot(x - 12.5, z - 13.5)
            if d < 2.9: g.set(x, 2, z, 'polished_blackstone' if d > 2 else 'waxed_cut_copper' if d < 1 else 'smooth_quartz', 'floor')
    # vault: two-thick front, round frame, door swung out into the staff area
    dark = lambda x, y, z: B('polished_deepslate' if y % 2 else 'deepslate_tiles')
    g.fill(8, 2, 1, 17, 2, 6, 'polished_deepslate', 'core'); g.fill(8, 3, 2, 17, 7, 6, dark, 'core'); g.fill(9, 3, 2, 16, 6, 4, AIR)
    for x in range(10, 16):
        for y in range(3, 8):
            if math.hypot(x - 12.5, y - 4.2) < 2.6: g.set(x, y, 6, 'light_gray_concrete', 'core')
    g.fill(12, 3, 5, 13, 5, 6, AIR)
    g.set(11, 5, 6, 'gray_concrete', 'core'); g.set(14, 5, 6, 'gray_concrete', 'core')
    for z in (7, 8, 9):
        for x in (14, 15):
            for y in range(3, 7): g.set(x, y, z, 'light_gray_concrete' if x == 15 else 'polished_andesite', 'core')
            if z != 8: g.set(x, 6, z, st('polished_andesite', 'south' if z == 7 else 'north'), 'core')
    for y in (4, 5): g.set(13, y, 9, B('lever', face='wall', facing='west', powered=y == 4), 'core')      # locking bolts
    g.set(16, 5, 8, B('iron_trapdoor', facing='east', half='bottom', open=True, powered=False), 'core')      # hand wheel
    for x in (9, 10, 15, 16):
        for y in (3, 4, 5): g.set(x, y, 2, g.pick(B('barrel', facing='south', open=True), B('barrel', facing='south', open=False), 'chiseled_deepslate'), 'core')
    for x, z in ((12, 2), (9, 3), (14, 3), (12, 4), (13, 7), (12, 8)): g.set(x, 3, z, g.pick('green_carpet', 'green_carpet', 'yellow_carpet'), 'mess')      # spilled cash
    g.set(12, 6, 3, B('lantern', hanging=True, waterlogged=False), 'core')
    g.crate(13, 3, 2, 'weapons')
    # teller counter with cages; ways through at both ends
    for x in range(10, 16):
        g.furn(x, 3, 10, 'dark_oak_planks' if x % 3 else 'stripped_dark_oak_wood')
        g.furn(x, 4, 10, B('dark_oak_fence') if x in (12, 13) else B('iron_bars') if g.rng.random() > .25 else AIR)
        if x in (12, 13): g.furn(x, 5, 10, 'dark_oak_fence')
        g.furn(x, 6, 10, B('dark_oak_slab', type='bottom'))
    for x in (10, 11, 13): g.seat(x, 3, 9, 'south', 'mangrove') if x != 13 else None
    g.furn(8, 3, 7, B('barrel', facing='south', open=True)); g.furn(17, 3, 7, B('barrel', facing='south', open=False))
    for x in (9, 16):           # queue ropes
        for z in (12, 14): g.furn(x, 3, z, 'polished_blackstone_wall')
        g.furn(x, 3, 13, B('chain', axis='z'))
    for z in (12, 13): g.seat(8, 3, z, 'east', 'dark_oak')
    # doorways
    g.fill(7, 3, 13, 7, 5, 14, AIR); g.fill(7, 9, 7, 7, 10, 7, AIR)
    g.door(18, 3, 14, 'east', 'dark_oak', open=True); g.door(18, 9, 12, 'east', 'dark_oak', open=True)
    for y in (3, 9): g.fill(19, y, 9, 22, y + 4 - (y == 9), 9, wall, 'wall'); g.door(20, y, 9, 'north', 'spruce', open=g.rng.random() < .6)
    g.fill(3, 9, 9, 6, 12, 9, wall, 'wall'); g.door(6, 9, 9, 'south', 'spruce', open=True)
    g.fill(8, 9, 6, 17, 12, 6, wall, 'wall'); g.door(12, 9, 6, 'north', 'dark_oak', 'left', open=True); g.door(13, 9, 6, 'north', 'dark_oak', 'right', open=False)
    # stairs to the offices
    steps(g, 3, 9, 'north', 3, 6, 'polished_andesite', width=2, fill=B('stone_bricks'))
    for z in range(4, 10): g.set(5, 3 + 9 - z, z, 'iron_bars', 'trim') if z > 4 else None
    for z in (5, 6, 7): g.set(5, 9, z, 'iron_bars', 'core')
    for x in (3, 4, 5): g.set(x, 9, 8, 'iron_bars', 'core')
    for p, r in list(g.role.items()):       # hits never cut the stairs or the landing
        if 2 < p[0] < 7 and 1 < p[2] < 10 and p[1] <= 9 and r == 'floor': g.role[p] = 'core'
    # furniture
    room(g, 'study', 19, 3, 10, 22, 16); room(g, 'storage', 19, 3, 2, 22, 8); room(g, 'lounge', 3, 3, 11, 6, 16)
    room(g, 'study', 19, 9, 10, 22, 16); room(g, 'storage', 19, 9, 2, 22, 8); room(g, 'study', 3, 9, 10, 6, 16)
    for x in range(10, 16): g.furn(x, 9, 3, B('dark_oak_slab', type='top')); g.seat(x, 9, 2, 'south', 'mangrove') if x % 2 else None
    g.seat(9, 9, 3, 'east', 'mangrove'); g.books(17, 9, 5, 'west', 1, 3); g.books(8, 9, 5, 'east', 1, 3)
    g.sign(10, 4, 18, 'south', ['', 'WITHDRAWAL', 'LIMIT: $0', ''], 'dark_oak', 'white') if solid(g.get(10, 4, 17)) else g.sign(11, 5, 18, 'south', ['', 'WITHDRAWAL', 'LIMIT: $0', ''], 'dark_oak', 'white')


ROOMLIST = [(9, 3, 2, 16, 4), (8, 3, 11, 17, 16), (8, 3, 7, 17, 9), (3, 3, 2, 6, 16), (19, 3, 10, 22, 16), (19, 3, 2, 22, 8),
            (3, 9, 2, 6, 8), (3, 9, 10, 6, 16), (8, 9, 2, 17, 5), (8, 9, 7, 17, 7), (19, 9, 10, 22, 16), (19, 9, 2, 22, 8)]


def place(g, kinds, rooms):
    """One crate per kind, only where a player can walk up to it."""
    seen, kinds = reach(g), list(kinds)
    for r in rooms:
        if not kinds: return
        sp = [(x, z) for x, z in free_spots(g, *r) if (x, r[1], z) in seen]
        walls_ = lambda s: sum(solid(g.get(s[0] + a, r[1], s[1] + b)) for a, b in DIRS.values())
        sp = [s for s in sp if walls_(s) in (1, 2) and not any('door' in nm(g.get(s[0] + a, r[1], s[1] + b)) for a, b in DIRS.values())]
        if sp: g.crate(*(lambda s: (s[0], r[1], s[1]))(max(sp, key=lambda s: walls_(s) + g.rng.random())), kinds.pop(0))


def bank(cond='looted', seed=1):
    g = Grid(26, 30, 26, seed)
    for x in range(26):
        for z in range(26): g.set(x, 0, z, *sidewalk(g, x, z, .7))
    for a, b in ((0, 3), (22, 25)):         # planting beds beside the steps
        for x in range(a, b + 1):
            for z in range(19, 23):
                edge = x in (a, b) or z in (19, 22)
                g.set(x, 0, z, B('grass_block', snowy=False), 'ground')
                if edge: g.set(x, 1, z, B('stone_brick_slab', type='bottom') if g.rng.random() > .15 else AIR, 'trim')
                elif cond != 'burnt': g.bush(x, z, 1, 'azalea' if (x + z) % 2 else 'oak', 1)
    outside(g, cond); inside_(g, cond)
    if cond == 'collapsed':
        collapse(g, 8, 25, seed); hole(g, 17, 18, 14, 4.5); hole(g, 23, 11, 13, 5)
    elif cond == 'burnt':
        burn(g, 20, 11, 12, 10); burn(g, 13, 18, 14, 7); hole(g, 23, 11, 13, 3.6); hole(g, 14, 20, 13, 4.2)
    elif cond == 'overgrown':
        e = B('mossy_cobblestone'); hole(g, 15, 20, 13, 4.2, edge=e); hole(g, 23, 12, 6, 3.2, edge=e); hole(g, 3, 13, 15, 2.8, edge=e)
    else:
        hole(g, 17, 19, 14, 2.5); hole(g, 23, 11, 12, 2.7); hole(g, 22, 18, 19, 2)
    if cond == 'overgrown':                 # an oak has come up through the hall floor
        for x in range(10, 16):
            for z in range(11, 16):
                if math.hypot(x - 12, z - 13) < 2.4 and g.rng.random() < .8: g.set(x, 2, z, g.pick('moss_block', 'rooted_dirt', 'moss_block'), 'floor')
        g.fill(12, 3, 13, 12, 9, 13, AIR); g.tree(12, 13, 15, 3, 'oak', y=3)
    drop_loose(g)
    alive = usable(g, ROOMLIST, cond)
    g.rooms = alive
    pick = [r for r in alive if r not in (ROOMLIST[0], ROOMLIST[1], ROOMLIST[9])]
    g.rng.shuffle(pick); pick.sort(key=lambda r: -r[1])      # the good stuff is upstairs
    if len(pick) > 3: pick = pick[:2] + pick[-1:] + pick[2:-1]
    place(g, ['utility', 'medical', 'food'], pick)
    vines(g, {'overgrown': .52, 'burnt': .14}.get(cond, .28))
    for x in range(4, 22):                  # creepers leave the name readable
        for y in range(9, 16):
            if nm(g.get(x, y, 22)) == 'vine' and (4 < x < 21 or g.rng.random() < .5): g.set(x, y, 22, AIR)
    if cond == 'overgrown': moss(g, .7)
    for r in alive:
        litter(g, *r, .07); cobwebs(g, r[0], r[1], r[2], r[3], r[1] + 3, r[4], .02)
    g.blood(12, 3, 16, 7); g.body(16, 3, 12, 'west'); g.body(15, 3, 3, 'west') if g.empty(15, 3, 3) else None
    for x in (6, 7, 9, 10, 15, 16, 18):     # barricade across the steps
        if g.rng.random() < .75 and g.empty(x, 3, 20): g.set(x, 3, 20, g.pick('smooth_sandstone', B('sandstone_wall'), B('smooth_sandstone_slab', type='bottom')), 'fence')
    dumpster(g, 0, 7, 'east')
    g.plants(.85 if cond == 'overgrown' else .4)
    g.connect()
    seen = reach(g)                         # a room whose floor is mostly gone no longer counts as one
    def left(r):
        n = [(x, r[1], z) in seen for x in range(r[0], r[3] + 1) for z in range(r[2], r[4] + 1) if g.empty(x, r[1], z)]
        return n and sum(n) >= .45 * len(n)
    g.rooms = [r for r in g.rooms if left(r)]
    return g
