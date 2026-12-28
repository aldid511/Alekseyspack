"""Reusable pieces for modern ruins: road surfaces, vehicles, barricades, furniture."""
import os
from kit import AIR, B, DIRS, Kit, ORDER, turn

ASPHALT = [B('gray_concrete')] * 14 + [B('gray_concrete_powder')] * 2 + [B('cyan_terracotta')]
ASPHALT_WORN = [B('gray_concrete_powder'), B('gray_concrete_powder'), B('gravel'), B('coarse_dirt'), B('grass_block')]
WALK = [B('light_gray_concrete')] * 3 + [B('smooth_stone')] * 3 + [B('andesite')]
WALK_WORN = [B('light_gray_concrete_powder'), B('andesite'), B('gravel'), B('grass_block')]
CONC = [B('light_gray_concrete')] * 6 + [B('light_gray_concrete_powder')] + [B('andesite')]
SOIL = [B('dirt'), B('coarse_dirt'), B('coarse_dirt'), B('gravel')]
YARD = [B('grass_block')]
TRACK = [B('gravel')] * 5 + [B('coarse_dirt')]
TRACK_WORN = [B('coarse_dirt'), B('coarse_dirt'), B('grass_block')]
RUBBLE = [B('cobblestone'), B('gravel'), B('andesite'), B('tuff'), B('light_gray_concrete_powder')]
BRICK_RUBBLE = [B('bricks')] * 4 + [B('gravel'), B('granite'), B('coarse_dirt')]


def lane_marks(g, x0, x1, z, y=0, color='white', dash=(3, 3), p=0.75):
    """Dashed line along x, partly worn away."""
    for i, x in enumerate(range(x0, x1 + 1)):
        if i % sum(dash) < dash[0] and g.rng.random() < p and 'concrete' in g.get(x, y, z)[0]:
            g.set(x, y, z, B(color + '_concrete' if g.rng.random() < 0.7 else color + '_concrete_powder'))


def door_button(g, x, y, z, facing, kind='polished_blackstone'):
    g.set(x, y, z, B(kind + '_button', face='wall', facing=facing, powered='false'))


def trap(g, x, y, z, facing, kind='iron', open=True, half='bottom'):
    g.set(x, y, z, B(kind + '_trapdoor', facing=facing, half=half, open=open, powered='false', waterlogged='false'))


# ---------------------------------------------------------------- vehicles. All face south, origin at the middle of the footprint on the road.
def car(color='white', wreck=0.0, seed=1, kind='sedan'):
    """3 wide, 6 to 7 long. wreck 0..1 burns it out and knocks parts off."""
    g = Kit('car', seed); r = g.rng
    burnt = wreck > 0.6
    body = 'black' if burnt and r.random() < 0.5 else 'gray' if burnt else color
    C = B(body + '_concrete')
    slab = {'white': 'smooth_quartz', 'light_gray': 'smooth_stone', 'gray': 'polished_deepslate', 'black': 'polished_blackstone', 'red': 'mangrove', 'blue': 'polished_deepslate',
            'yellow': 'bamboo', 'orange': 'cut_red_sandstone', 'green': 'polished_tuff', 'cyan': 'polished_tuff', 'brown': 'dark_oak'}.get(body, 'smooth_stone')
    glass = [AIR] * 3 if burnt else [B('gray_stained_glass')] * (1 if wreck > 0.3 else 4) + [AIR] * (1 if wreck > 0.3 else 0)
    tire = B('black_concrete') if not burnt else B('coal_block')
    L = 7 if kind in ('wagon', 'van', 'pickup') else 6
    for z in range(L):
        for x in (-1, 0, 1):
            wheel = x and z in (1, L - 2)
            g.set(x, 1, z, tire if wheel else C if x else B('polished_blackstone'))
    front = L - 1
    if kind == 'van':
        for z in range(L - 1):
            for x in (-1, 0, 1):
                g.set(x, 2, z, C if x else AIR); g.set(x, 3, z, B(slab + '_slab', type='bottom'))
                g.set(x, 3, z, B(slab + '_slab', type='bottom'))
        for x in (-1, 0, 1): g.set(x, 2, L - 1, B(slab + '_slab', type='bottom')); g.set(x, 2, L - 2, g.pick(glass))
        for x in (-1, 1): g.set(x, 2, L - 3, g.pick(glass))
        g.set(0, 2, 0, C)
    elif kind == 'pickup':
        for x in (-1, 0, 1):
            for z in (L - 1, L - 2): g.set(x, 2, z, B(slab + '_slab', type='bottom'))
            g.set(x, 2, L - 3, g.pick(glass)); g.set(x, 3, L - 3, B(slab + '_slab', type='bottom')); g.set(x, 3, L - 4, B(slab + '_slab', type='bottom'))
            g.set(x, 2, L - 4, g.pick(glass) if x else AIR)
        for z in range(0, L - 4):
            for x in (-1, 1): g.set(x, 2, z, B(slab + '_slab', type='bottom'))
            g.set(0, 1, z, B('polished_blackstone_slab', type='bottom'))
        g.set(0, 2, 0, AIR); trap(g, 0, 1, -1, 'south', 'iron', False, 'bottom') if not burnt else None
    else:
        cab = range(1, L - 2) if kind == 'sedan' else range(0, L - 2)
        for z in range(L):
            for x in (-1, 0, 1):
                if z in cab:
                    edge = z in (cab[0], cab[-1])
                    g.set(x, 2, z, (g.pick(glass) if edge or x else AIR))
                    g.set(x, 3, z, B(slab + '_slab', type='bottom'))
                else: g.set(x, 2, z, B(slab + '_slab', type='bottom'))
        if kind == 'wagon': g.set(0, 2, 0, C)
    # lights, bumpers, handles
    for x in (-1, 1):
        door_button(g, x, 1, front + 1, 'south', 'birch' if not burnt else 'polished_blackstone')
        door_button(g, x, 1, -1, 'north', 'crimson')
    trap(g, 0, 1, front + 1, 'south', 'iron')
    if wreck > 0.25:  # knocked about: missing doors and roof, open bonnet
        for (x, y, z), b in list(g.cells.items()):
            if y > 1 and r.random() < wreck * 0.28: g.set(x, y, z, AIR)
            if y == 1 and x and r.random() < wreck * 0.12: g.set(x, y, z, B('iron_bars'))
        if r.random() < 0.6: trap(g, 0, 2, front, 'south', 'iron', True)
    if burnt:
        g.swap(['gray_concrete', 'black_concrete'], [B('gray_concrete_powder'), B('coal_block'), B('black_concrete')], 0.4)
    return shift(g, 0, 0, -(L // 2))


def shift(g, dx, dy, dz):
    h = Kit(g.name, 1); h.rng = g.rng
    h.paste(g, dx, dy, dz)
    return h


def humvee(seed=1, gun=True, wreck=0.0, c='green'):
    """Military truck, 5 wide 9 long, with a roof gun ring."""
    g = Kit('humvee', seed)
    G = [B('green_terracotta')] * 4 + [B('green_concrete_powder')] if c == 'green' else [B('brown_terracotta')] * 3 + [B('packed_mud')]
    T = B('black_concrete')
    for z in range(9):
        for x in range(-2, 3):
            if abs(x) == 2 and z in (1, 2, 6, 7): g.set(x, 1, z, T if z in (1, 6) or 1 else T)
            elif abs(x) < 2: g.set(x, 1, z, B('polished_deepslate'))
            elif z in (3, 4, 5): g.set(x, 1, z, B('dark_oak_slab', type='top'))
    for z in range(9):
        for x in range(-2, 3): g.set(x, 2, z, g.pick(G))
    for z in range(1, 6):
        for x in range(-2, 3):
            side = abs(x) == 2 or z in (1, 5)
            g.set(x, 3, z, (g.pick(G) if z in (1, 3) and abs(x) == 2 else B('gray_stained_glass')) if side else AIR)
            g.set(x, 4, z, B('polished_tuff_slab', type='bottom'))
    for z in (2, 3, 4):
        for x in (-1, 0, 1): g.set(x, 2, z, B('dark_oak_slab', type='bottom'))
    for x in range(-2, 3): g.set(x, 3, 6, B('polished_tuff_slab', type='bottom') if abs(x) < 2 else AIR)
    for x in (-2, 2): door_button(g, x, 2, 9, 'south', 'birch')
    for x in (-1, 0, 1): trap(g, x, 2, 9, 'south', 'iron')
    for x in range(-2, 3): trap(g, x, 1, 9, 'south', 'dark_oak', True)
    g.set(0, 3, 0, T); g.set(0, 2, 0, g.pick(G)); trap(g, 0, 3, -1, 'north', 'iron')
    if gun:
        g.set(0, 4, 3, AIR)
        for x, z, f in ((-1, 3, 'west'), (1, 3, 'east'), (0, 2, 'north')): trap(g, x, 5, z, f, 'dark_oak', True)
        g.set(0, 5, 4, B('polished_blackstone_wall')); g.set(0, 5, 5, B('lightning_rod', facing='south', powered='false')); g.set(0, 5, 6, B('lightning_rod', facing='south', powered='false'))
    if wreck:
        for (x, y, z), b in list(g.cells.items()):
            if y > 1 and g.rng.random() < wreck * 0.25: g.set(x, y, z, AIR)
    return shift(g, 0, 0, -4)


def army_truck(seed=1, cover=True, load=True, wreck=0.0):
    """Canvas-top cargo truck, 5 wide 13 long."""
    g = Kit('truck', seed); G = [B('green_terracotta')] * 4 + [B('green_concrete_powder')]
    for z in range(13):
        for x in range(-2, 3):
            if abs(x) == 2 and z in (1, 2, 4, 5, 9, 10): g.set(x, 1, z, B('black_concrete'))
            elif abs(x) < 2: g.set(x, 1, z, B('polished_deepslate'))
    for z in range(0, 8):
        for x in range(-2, 3):
            g.set(x, 2, z, B('spruce_planks') if abs(x) < 2 else g.pick(G))
            if abs(x) == 2: trap(g, x, 3, z, 'west' if x < 0 else 'east', 'dark_oak', True)
    for x in range(-2, 3): trap(g, x, 2, -1, 'south', 'dark_oak', True)
    if cover:
        for z in range(0, 8):
            torn = g.rng.random() < 0.22 + wreck * 0.5
            for x in (-2, 2): g.set(x, 3, z, B('green_terracotta')); (None if torn else g.set(x, 4, z, B('green_terracotta')))
            for x in (-1, 0, 1): (None if torn and g.rng.random() < .8 else g.set(x, 5, z, B('green_terracotta') if x == 0 else B('green_terracotta')))
            for x in (-1, 0, 1):
                if z == 7: g.set(x, 3, z, B('green_terracotta')); g.set(x, 4, z, B('green_terracotta'))
    for z in range(8, 13):
        for x in range(-2, 3):
            g.set(x, 2, z, g.pick(G))
            if z < 11:
                s = abs(x) == 2 or z in (8, 10)
                g.set(x, 3, z, g.pick(G) if s else AIR)
                g.set(x, 4, z, (B('gray_stained_glass') if z != 8 else g.pick(G)) if s else AIR); g.set(x, 5, z, B('polished_tuff_slab', type='bottom'))
    for x in range(-1, 2): g.set(x, 3, 11, B('polished_tuff_slab', type='bottom')); trap(g, x, 2, 13, 'south', 'iron')
    for x in (-2, 2): door_button(g, x, 2, 13, 'south', 'birch')
    if load:
        g.barrel(-1, 3, 2); g.barrel(1, 3, 4)
    if wreck:
        for (x, y, z), b in list(g.cells.items()):
            if y > 2 and g.rng.random() < wreck * 0.2: g.set(x, y, z, AIR)
    g.beds = {(x, 3, z) for x in (-1, 0, 1) for z in range(0, 7)}
    return shift(g, 0, 0, -6)


def bus(seed=1, color='yellow', wreck=0.2, length=15):
    """School or city bus, 5 wide. The aisle can be walked."""
    g = Kit('bus', seed); C = B(color + '_concrete'); K = B('black_concrete')
    n = length
    for z in range(n):
        for x in range(-2, 3):
            if abs(x) == 2: g.set(x, 1, z, K if z in (2, 3, n - 4, n - 3) else B('black_terracotta'))
            else: g.set(x, 1, z, B('polished_blackstone'))
        hood = z >= n - 2
        for x in range(-2, 3):
            if hood:
                g.set(x, 2, z, C); g.set(x, 3, z, B('bamboo_slab' if color == 'yellow' else 'smooth_stone_slab', type='bottom') if abs(x) < 2 else AIR)
                continue
            end = z in (0, n - 3)
            if abs(x) == 2 or end:
                g.set(x, 2, z, C)
                g.set(x, 3, z, K if z % 4 == 0 and abs(x) == 2 else B('gray_stained_glass_pane') if not end else B('gray_stained_glass') if abs(x) < 2 else C)
                g.set(x, 4, z, C)
            g.set(x, 5, z, B(('bamboo' if color == 'yellow' else 'smooth_quartz') + '_slab', type='bottom'))
        if not hood and z % 2 == 0 and 1 < z < n - 4:
            for x in (-1, 1): g.stair(x, 2, z, 'dark_oak', 'north')
    for x in (-2, 2): door_button(g, x, 2, n, 'south', 'birch'); door_button(g, x, 3, -1, 'north', 'crimson')
    for x in (-1, 0, 1): trap(g, x, 2, n, 'south', 'iron')
    for y in (2, 3): g.set(2, y, n - 5, AIR); g.set(0, y, 0, AIR)   # front door and rear emergency door
    g.stair(2, 1, n - 5, 'polished_blackstone', 'west')
    for (x, y, z), b in list(g.cells.items()):
        if y > 2 and ('glass' in b[0] and g.rng.random() < 0.35 + wreck * 0.4 or g.rng.random() < wreck * 0.1): g.set(x, y, z, AIR)
    return shift(g, 0, 0, -(n // 2))


def semi(seed=1, cab='red', trailer='white', wreck=0.2, open_back=True, length=15, spill=None):
    """Articulated lorry: 5 wide, tractor in front of a box trailer with a hollow inside."""
    g = Kit('semi', seed); n = length; W = B(trailer + '_concrete'); C = B(cab + '_concrete')
    for z in range(n):
        for x in range(-2, 3):
            if abs(x) == 2 and z in (1, 2, 3): g.set(x, 1, z, B('black_concrete'))
            g.set(x, 2, z, B('smooth_stone_slab' if abs(x) == 2 else 'spruce_slab', type='top'))
            for y in (3, 4, 5):
                if abs(x) == 2 or z == n - 1: g.set(x, y, z, W if y != 4 or trailer != 'white' else B('light_gray_concrete') if (z // 3) % 2 else W)
            g.set(x, 6, z, B('smooth_quartz_slab' if trailer == 'white' else 'smooth_stone_slab', type='bottom'))
    if open_back:
        for y in (3, 4, 5): trap(g, -3, y, 0, 'west', 'iron'); trap(g, 3, y, 0, 'east', 'iron')
    else:
        for x in (-1, 0, 1):
            for y in (3, 4, 5): g.set(x, y, 0, W)
    for z in range(n, n + 6):
        for x in range(-2, 3):
            if abs(x) == 2 and z in (n, n + 1, n + 4): g.set(x, 1, z, B('black_concrete'))
            elif abs(x) < 2: g.set(x, 1, z, B('polished_blackstone'))
            if n + 1 <= z: g.set(x, 2, z, C if abs(x) < 2 or z < n + 4 else B('polished_blackstone_slab', type='bottom'))
            if n + 1 <= z <= n + 3:
                e = abs(x) == 2 or z in (n + 1, n + 3)
                g.set(x, 3, z, C if e else AIR); g.set(x, 4, z, (C if z == n + 1 else B('gray_stained_glass')) if e else AIR); g.set(x, 5, z, C if z < n + 3 else B('smooth_stone_slab', type='bottom'))
            if z in (n + 4, n + 5) and abs(x) < 2: g.set(x, 3, z, C)
    for x in (-1, 0, 1): trap(g, x, 2, n + 6, 'south', 'iron'); trap(g, x, 3, n + 6, 'south', 'iron')
    for x in (-2, 2):
        g.set(x, 5, n, B('iron_bars')); g.set(x, 4, n, B('iron_bars')); g.set(x, 3, n, B('iron_bars')); g.set(x, 2, n, B('polished_blackstone'))
    for (x, y, z), b in list(g.cells.items()):
        if y > 2 and g.rng.random() < wreck * (0.5 if 'glass' in b[0] else 0.12): g.set(x, y, z, AIR)
    g.beds = {(x, 3, z) for x in (-1, 0, 1) for z in range(1, n - 1)}
    return shift(g, 0, 0, -((n + 6) // 2))


def tank(seed=1, wreck=0.0, az='south'):
    """Main battle tank, 7 wide 11 long plus the gun."""
    g = Kit('tank', seed); G = [B('green_terracotta')] * 5 + [B('green_concrete_powder')] * 2 + [B('brown_terracotta')]
    for z in range(11):
        for x in range(-3, 4):
            tr = abs(x) >= 2
            if tr:
                if z in (0, 10): g.stair(x, 1, z, 'polished_blackstone', 'south' if z == 0 else 'north', 'top')
                else: g.set(x, 1, z, B('black_concrete') if z % 2 else B('polished_blackstone'))
                g.set(x, 2, z, B('polished_tuff_slab', type='bottom') if z in (0, 10) else g.pick(G))
            else:
                if 0 < z < 10: g.set(x, 1, z, B('polished_deepslate'))
                if z == 10: g.stair(x, 2, z, 'polished_tuff', 'north')
                else: g.set(x, 2, z, g.pick(G) if z else B('polished_deepslate'))
    for x in (-1, 0, 1): trap(g, x, 2, -1, 'north', 'iron')
    for x in range(-2, 3):
        for z in range(2, 8):
            if abs(x) == 2 and z in (2, 7): continue
            g.set(x, 3, z, g.pick(G)); 
            if abs(x) < 2 and z < 7: g.set(x, 4, z, B('polished_tuff_slab', type='bottom'))
    g.stair(-1, 3, 8, 'polished_tuff', 'north'); g.stair(1, 3, 8, 'polished_tuff', 'north'); g.set(0, 3, 8, B('polished_deepslate'))
    for z in range(9, 14): g.set(0, 3, z, B('polished_deepslate_wall') if z < 13 else B('polished_blackstone'))
    trap(g, 1, 4, 3, 'south', 'iron', not wreck == 0); g.set(-1, 5, 4, B('lightning_rod', facing='south', powered='false')) ; g.set(-1, 4, 4, B('polished_tuff_slab', type='double'))
    g.set(1, 4, 3, AIR if wreck else g.get(1, 4, 3))
    if wreck:
        g.swap(['green_terracotta', 'green_concrete_powder', 'brown_terracotta'], [B('black_terracotta'), B('gray_terracotta'), B('coal_block')], 0.55, s=3, cut=0.45)
    return shift(g, 0, 0, -5)


# ---------------------------------------------------------------- barricades
def sandbags(g, pts, h=2, y=1, gaps=0.06):
    """Sandbag wall over a list of (x, z)."""
    for i, (x, z) in enumerate(pts):
        if g.rng.random() < gaps: continue
        for k in range(h - 1): g.set(x, y + k, z, B('mud_bricks') if g.rng.random() < 0.6 else B('packed_mud'))
        g.set(x, y + h - 1, z, B('mud_brick_slab', type=g.rng.choice(['bottom', 'bottom', 'double']))) if g.rng.random() < 0.9 else None


def line(x0, z0, x1, z1):
    n = max(abs(x1 - x0), abs(z1 - z0))
    return [(round(x0 + (x1 - x0) * i / n), round(z0 + (z1 - z0) * i / n)) for i in range(n + 1)] if n else [(x0, z0)]


def ring(cx, cz, r, open=()):
    import math
    out = []
    for a in range(0, 360, 6):
        p = (round(cx + r * math.sin(math.radians(a))), round(cz + r * math.cos(math.radians(a))))
        if p not in out and not any(lo <= a <= hi for lo, hi in open): out.append(p)
    return out


def jersey(g, x, z, axis='x', n=2, y=1):
    """Concrete road barriers."""
    for i in range(n):
        a, c = (x + i, z) if axis == 'x' else (x, z + i)
        g.set(a, y, c, B(g.rng.choice(['andesite_wall', 'diorite_wall', 'andesite_wall'])))


def chainlink(g, pts, h=3, y=1, wire=True, broken=0.08):
    """Security fence: posts, bars and coils of wire on top."""
    for i, (x, z) in enumerate(pts):
        if g.rng.random() < broken: continue
        post = i % 6 == 0
        for k in range(h): g.set(x, y + k, z, B('andesite_wall') if post else B('iron_bars'))
        if wire and not post and g.rng.random() < 0.8: g.set(x, y + h, z, B('iron_bars'))


def hesco(g, x, z, w, d, h=2, y=1):
    """Earth-filled wire baskets."""
    for a in range(w):
        for c in range(d):
            for k in range(h): g.set(x + a, y + k, z + c, g.pick([B('sandstone')] * 3 + [B('packed_mud'), B('smooth_sandstone')]))
            if g.rng.random() < 0.3: g.set(x + a, y + h, z + c, B('sandstone_slab', type='bottom'))


def army_tent(L=9, seed=1, color='green', side=3, torn=0.12, floor=None):
    """Ridge tent, 7 wide, open at the south end. Origin: middle of the south doorway."""
    g = Kit('tent', seed); W = B(color + ('_terracotta' if color == 'green' else '_wool'))
    # CANVAS=1: thin canvas sheets of our own in place of full blocks (builds/props_sample.py)
    cloth = 'alekseyshordes:' + ('' if color == 'green' else 'white_') + 'canvas_' if os.environ.get('CANVAS') else None
    def sheet(x, y, z, kind, facing): g.set(x, y, z, B(cloth + kind, facing=facing) if cloth else W)
    for z in range(-L + 1, 1):
        post = z in (0, -L + 1)
        for x in range(-3, 4):
            if floor: g.set(x, 0, z, g.pick(floor))
        hole = lambda: not post and g.noise(z * 3 + x, x + 9, z, 2.5) < torn
        for x in (-3, 3):
            for y in (1, 2):
                if not hole(): sheet(x, y, z, 'wall', 'east' if x < 0 else 'west')
        for x, y in ((-2, 3), (2, 3), (-1, 4), (1, 4), (0, 4)):
            if cloth and z == -L + 1: sheet(x, y, z, 'wall', 'north')       # closed back gable
            elif not hole(): sheet(x, y, z, 'top' if x == 0 else 'slope', 'east' if x <= 0 else 'west')
        if z == -L + 1:
            for x in range(-2, 3):
                for y in (1, 2, 3):
                    if not (abs(x) == 2 and y == 3): sheet(x, y, z, 'wall', 'north')
        if z == 0:
            for x in (-2, 2):
                for y in (1, 2): sheet(x, y, z, 'wall', 'south')
            sheet(-1, 3, 0, 'wall', 'south'); sheet(1, 3, 0, 'wall', 'south')
    for z in (-1, -L + 2): 
        for y in (1, 2, 3): g.set(0, y, z, B('spruce_fence')) if z != -1 else None
    return g


def shelf(g, x, y, z, facing='south', full=0.5, n=3):
    """Metal shop shelf, one block of width."""
    for k in range(n):
        trap(g, x, y + k, z, facing, 'iron', False, 'top')


def lamp_post(g, x, z, facing='south', h=6, y=1, broken=False):
    dx, dz = DIRS[facing]
    for k in range(h): g.set(x, y + k, z, B('polished_deepslate_wall') if k == 0 else B('andesite_wall'))
    if broken: return
    g.set(x, y + h, z, B('smooth_stone_slab', type='bottom')); g.set(x + dx, y + h, z + dz, B('smooth_stone_slab', type='bottom'))
    g.set(x + 2 * dx, y + h, z + 2 * dz, B('smooth_stone_slab', type='bottom')); g.set(x + 2 * dx, y + h - 1, z + 2 * dz, B('redstone_lamp', lit='false'))


def power_pole(g, x, z, axis='x', h=9, y=1, lean=False):
    for k in range(h): g.set(x + (1 if lean and k > h // 2 else 0), y + k, z, B('stripped_spruce_log', axis='y'))
    for i in (-2, -1, 0, 1, 2):
        a, c = (x + i, z) if axis == 'x' else (x, z + i)
        g.set(a + (1 if lean else 0), y + h - 2, c, B('stripped_spruce_log', axis=axis))
        if abs(i) == 2: g.set(a + (1 if lean else 0), y + h - 1, c, B('lightning_rod', facing='up', powered='false'))


def ac_unit(g, x, y, z, w=2, d=2):
    """Rooftop air conditioner."""
    for a in range(w):
        for c in range(d):
            g.set(x + a, y, z + c, B('light_gray_concrete')); trap(g, x + a, y + 1, z + c, 'north', 'iron', False)
    for a in range(w): trap(g, x + a, y, z + d, 'south', 'iron', True)


def pallets(g, x, z, n=1, y=1, mats=None, h=2):
    """Supply pallets, 2x2 each, in a row along x."""
    for i in range(n):
        m = g.pick(mats or [B('white_wool'), B('light_gray_wool'), B('barrel', facing='up', open='false'), B('green_terracotta')])
        for a in (0, 1):
            for c in (0, 1):
                g.set(x + i * 3 + a, y, z + c, B('spruce_trapdoor', half='bottom', facing='north', open='false', powered='false', waterlogged='false')) if g.rng.random() < .12 else g.set(x + i * 3 + a, y, z + c, m)
                if h > 1 and g.rng.random() < .6: g.set(x + i * 3 + a, y + 1, z + c, m)


def generator(g, x, z, y=1, color='yellow'):
    """Diesel generator, 2 by 3, with an exhaust."""
    for a in (0, 1):
        for c in (0, 1, 2): g.set(x + a, y, z + c, B(color + '_concrete')); g.set(x + a, y + 1, z + c, B('polished_blackstone_slab', type='bottom'))
    g.set(x, y, z + 2, B('blast_furnace', facing='south', lit='false')); g.set(x + 1, y + 1, z, B('polished_blackstone_wall')); trap(g, x + 1, y, z + 3, 'south', 'iron')


def flood_light(g, x, z, h=5, y=1):
    for k in range(h): g.set(x, y + k, z, B('iron_bars') if k else B('smooth_stone'))
    for a in (-1, 0, 1): g.set(x + a, y + h, z, B('redstone_lamp', lit='false')); trap(g, x + a, y + h, z - 1, 'north', 'iron')


# ---------------------------------------------------------------- buildings
def flight(g, x, y, z, facing, n, kind='stone_brick', w=2, under=None):
    """Straight stairs climbing n steps towards facing, w wide to the right-hand side. Clears headroom; top step is at y + n - 1."""
    dx, dz = DIRS[facing]; sx, sz = DIRS[turn(facing, 1)]
    for i in range(n):
        for j in range(w):
            a, c = x + dx * i + sx * j, z + dz * i + sz * j
            for h in range(1, 4): g.set(a, y + i + h, c, AIR)
            g.stair(a, y + i, c, kind, facing)
            if i and under: g.set(a, y + i - 1, c, under)


def shell(g, x0, z0, x1, z1, floors, fh, wall, floor, glass=None, trim=None, bay=4, sill=1, roof=None, parapet=None, broken=.35, boarded=.15, y=0):
    """Rectangular building: floors storeys of fh blocks (slab included), a window in every bay, flat roof. Roof slab is at y + floors * fh."""
    r = g.rng
    for f in range(floors):
        b = y + f * fh
        g.fill(x0, b, z0, x1, b, z1, floor); g.walls(x0, b + 1, z0, x1, b + fh - 1, z1, wall); g.fill(x0 + 1, b + 1, z0 + 1, x1 - 1, b + fh - 1, z1 - 1, AIR)
        if trim and f: g.walls(x0, b, z0, x1, b, z1, trim)
        if not glass: continue
        for axis, lo, hi, fixed in (('x', x0, x1, (z0, z1)), ('z', z0, z1, (x0, x1))):
            for w in fixed:
                for p in range(lo + 2, hi - 1):
                    k = (p - lo - 2) % bay
                    if k == bay - 1 or p > lo + 2 + ((hi - lo - 3) // bay) * bay + bay - 2: continue
                    q = r.random() if k == 0 else q
                    for h in range(b + 1 + sill, b + fh - 1):
                        pos = (p, h, w) if axis == 'x' else (w, h, p)
                        s = r.random()
                        g.set(*pos, B('spruce_planks') if q < boarded and s < .85 else AIR if s < broken else B(glass))
    t = y + floors * fh
    g.fill(x0, t, z0, x1, t, z1, roof or B('smooth_stone')); g.walls(x0, t + 1, z0, x1, t + 1, z1, parapet or trim or wall)
    return t


def wall_x(g, x0, x1, z, y0, y1, b, doors=(), door=None):
    """Inner wall along x with 2-high door gaps."""
    for x in range(x0, x1 + 1):
        for y in range(y0, y1 + 1):
            if x in doors and y < y0 + 2: g.set(x, y, z, AIR)
            else: g.set(x, y, z, g.pick(b))
    for x in doors:
        if door and g.rng.random() < .7: g.door(x, y0, z, 'north', door, g.rng.random() < .6)


def wall_z(g, x, z0, z1, y0, y1, b, doors=(), door=None):
    for z in range(z0, z1 + 1):
        for y in range(y0, y1 + 1):
            if z in doors and y < y0 + 2: g.set(x, y, z, AIR)
            else: g.set(x, y, z, g.pick(b))
    for z in doors:
        if door and g.rng.random() < .7: g.door(x, y0, z, 'east', door, g.rng.random() < .6)


def desk(g, x, y, z, facing='south', wood='spruce', pc=True):
    """Two-wide desk with a chair; facing is the side the chair is on."""
    dx, dz = DIRS[facing]; sx, sz = abs(dz), abs(dx)
    for i in (0, 1): g.set(x + sx * i, y, z + sz * i, B(wood + '_slab', type='top'))
    if g.rng.random() < .8: g.stair(x + dx, y, z + dz, 'dark_oak', facing)
    if pc and g.rng.random() < .7: g.set(x + sx, y + 1, z + sz, B('iron_trapdoor', facing=facing, half='bottom', open='true', powered='false', waterlogged='false'))


def cop_car(seed=1, wreck=.2):
    g = car('white', 0, seed); K = B('black_concrete')
    for (x, y, z), b in list(g.cells.items()):
        if y == 1 and b == B('white_concrete') and z in (-2, 2, 3): g.set(x, y, z, K)
        if y == 2 and z in (2,) : g.set(x, y, z, B('polished_blackstone_slab', type='bottom'))
    g.set(-1, 4, 0, B('red_carpet')); g.set(1, 4, 0, B('blue_carpet')); g.set(0, 4, 0, B('light_gray_carpet'))
    for p in list(g.cells):
        if p[1] in (2, 3) and g.rng.random() < wreck * .4 and (p[0], 4, p[2]) not in g.cells: g.set(*p, AIR)
    return g


def tractor(seed=1, color='green'):
    g = Kit('tractor', seed); C = B(color + '_concrete'); K = B('black_concrete')
    for s in (-2, 2):
        for z in (-3, -2, -1):
            for y in (1, 2, 3):
                if (z, y) in ((-3, 3), (-1, 3)) and False: continue
                g.set(s, y, z, K if (z, y) != (-2, 2) else B('yellow_concrete'))
        for z in (3, 4): g.set(s, 1, z, K)
    for z in range(-3, 5):
        for x in (-1, 0, 1):
            if z > 0 or z < 1: g.set(x, 2, z, C if z > -3 else B('polished_blackstone'))
            if z > 0: g.set(x, 3, z, C if x == 0 or z == 4 else B('polished_tuff_slab', type='bottom'))
    g.set(0, 1, 3, B('polished_blackstone')); g.set(0, 1, 4, B('polished_blackstone')); g.stair(0, 3, -2, 'dark_oak', 'north'); g.set(0, 4, 3, B('polished_blackstone_wall')); g.set(0, 5, 3, B('iron_bars'))
    for x in (-1, 1):
        for z in (-3, 0): g.set(x, 3, z, B('iron_bars')); g.set(x, 4, z, B('iron_bars'))
        for z in (-3, -2, -1, 0): g.set(x, 5, z, B('polished_tuff_slab', type='bottom')); g.set(0, 5, z, B('polished_tuff_slab', type='bottom'))
    trap(g, 0, 3, 5, 'south', 'iron'); trap(g, 0, 2, 5, 'south', 'iron')
    return g


def fir(g, x, z, h=8, y=1):
    g.tree(x, y, z, h, 'spruce_leaves', 'spruce_log')


def blackhawk(seed=1, wreck=0.0):
    """Parked army helicopter: 5 wide, 26 long with the tail, nose to the south."""
    g = Kit('heli', seed); OL = [B('green_terracotta')] * 6 + [B('gray_terracotta')]
    for z in range(-8, 8):
        for x in range(-2, 3):
            for y in range(2, 6):
                if abs(x) == 2 and y == 5 or z == 7 and (abs(x) == 2 or y > 3) or z == 6 and y == 5: continue
                skin = abs(x) == 2 or y in (2, 5) or z in (-8, 6, 7)
                g.set(x, y, z, g.pick(OL) if skin else AIR)
        if z < 6:
            for x in (-2, 2): g.slab(x, 5, z, 'polished_tuff')
    for x in (-2, 2):
        for z in (-2, -1, 0, 1):
            for y in (3, 4): g.set(x, y, z, AIR)
        g.set(x, 4, 4, B('gray_stained_glass')); g.set(x, 4, 3, B('gray_stained_glass')); g.set(x, 1, 3, B('black_concrete')); g.set(x, 1, -5, B('polished_blackstone_wall'))
    for x in (-1, 0, 1): g.set(x, 4, 6, B('gray_stained_glass')); g.set(x, 5, 5, B('gray_stained_glass')); g.slab(x, 6, 3, 'polished_tuff')
    for x in (-1, 0, 1):
        for z in range(-6, 3): g.set(x, 6, z, g.pick(OL) if x == 0 or z in (-5, -4, 0, 1) else B('polished_tuff_slab', type='bottom'))
    for z in range(-18, -8):
        g.set(0, 4, z, g.pick(OL)); g.set(0, 5, z, g.pick(OL) if z > -14 else B('polished_tuff_slab', type='bottom'))
    for y in range(4, 9): g.set(0, y, -18, g.pick(OL)); g.set(0, y, -17, g.pick(OL)) if y < 7 else None
    for i in (-2, -1, 1, 2): g.set(1, 7 + i, -18, B('iron_bars')); g.set(1, 7, -18 + i, B('iron_bars'))
    g.set(1, 7, -18, B('polished_deepslate')); g.set(0, 1, -14, B('polished_blackstone_wall')); g.set(0, 2, -14, B('polished_blackstone_wall')); g.set(0, 3, -14, B('polished_blackstone_wall'))
    for x in (-1, 0, 1): g.slab(x, 4, -15, 'polished_tuff')
    g.set(0, 7, -1, B('polished_deepslate')); g.set(0, 8, -1, B('polished_deepslate'))
    for a in range(1, 10):
        for p in ((a, -1), (-a, -1), (0, -1 + a), (0, -1 - a)):
            if not (wreck and p[0] > 4): g.set(p[0], 8 if a < 7 else 7, p[1], B('polished_deepslate_slab', type='top' if a >= 7 else 'bottom'))
    return g


def quonset(g, x, z, r, L, mat, floor, axis='z', ribs=5, end=True, door=2, y=0):
    """Half-round hut, r blocks from the middle to the wall, L long. x, z is the middle of the south (or east) doorway."""
    import math
    h = Kit('hut', 1); h.rng = g.rng; h.noise = g.noise
    for c in range(-L + 1, 1):
        for a in range(-r, r + 1):
            h.set(a, 0, c, h.pick(floor))
            for b in range(1, r + 2):
                d = math.hypot(a, b - .5)
                if d <= r + .4:
                    skin = d > r - .75
                    wall = end and c in (0, -L + 1)
                    if skin or wall: h.set(a, b, c, h.pick(mat) if not (c % ribs == 0 and skin and not wall) else B('smooth_stone'))
                    else: h.set(a, b, c, AIR)
    for a in range(-door + 1, door):
        for b in range(1, max(3, door + 1) + 1): h.set(a, b, 0, AIR)
    g.paste(h, x, y, z, {'z': 0, 'x': 3, '-z': 2, '-x': 1}[axis])


def coil(g, pts, y=1):
    """Loose razor wire on the ground."""
    for x, z in pts:
        if g.rng.random() < .85: g.set(x, y, z, B('iron_bars'))


def fire_engine(seed=1, raised=False, wreck=.1):
    """5 wide, 13 long, front to the south. raised puts the ladder up at an angle."""
    g = Kit('engine', seed); R, W, K, S = B('red_concrete'), B('white_concrete'), B('black_concrete'), B('light_gray_concrete')
    n = 13
    g.fill(-2, 1, 0, 2, 1, n - 1, B('polished_blackstone')); g.fill(-2, 2, 0, 2, 3, n - 1, R)
    for z in (1, 2, 9, 10):
        for x in (-2, 2): g.set(x, 1, z, K)
    for z in range(n):
        for x in (-2, 2):
            if z not in (1, 2, 9, 10): g.set(x, 1, z, R)
            g.set(x, 2, z, W if z < 8 else R)
    for z in range(1, 7, 2):                                   # shutters along the sides
        for x in (-2, 2): g.set(x, 3, z, S); g.set(x, 3, z + 1, S)
    g.fill(-1, 2, 8, 1, 4, 11, AIR); g.fill(-2, 4, 8, 2, 4, 12, R)
    for x in (-2, 2):
        for z in (8, 9, 11): g.set(x, 3, z, B('gray_stained_glass') if g.rng.random() > wreck else AIR)
    for x in range(-2, 3): g.set(x, 3, 12, B('gray_stained_glass') if g.rng.random() > wreck else AIR); g.set(x, 1, 12, W if x % 2 else S); g.set(x, 4, 12, B('mangrove_slab', type='bottom'))
    g.stair(-1, 2, 11, 'polished_blackstone', 'south'); g.stair(1, 2, 11, 'polished_blackstone', 'south')
    for x in (-1, 1): g.set(x, 5, 10, B('red_stained_glass')); g.set(x, 5, 9, B('blue_stained_glass'))
    for z in range(0, 8): g.set(0, 4, z, B('polished_andesite_slab', type='bottom'))
    if raised:
        g.fill(-1, 4, 0, 1, 4, 2, S)
        for i in range(18):
            y, z = 5 + i * 3 // 4, 1 + i
            for x in (-1, 1): g.set(x, y, z, S); g.set(x, y + 1, z, B('iron_bars'))
            g.set(0, y, z, B('iron_bars') if i % 2 else S)
        g.fill(-1, y, z + 1, 1, y, z + 2, B('smooth_stone')); g.walls(-1, y + 1, z + 1, 1, y + 1, z + 3, B('iron_bars')); g.set(0, y + 1, z + 2, AIR); g.fill(-1, y, z + 3, 1, y, z + 3, B('smooth_stone'))
    else:
        for z in range(0, 13):
            for x in (-1, 1): g.set(x, 5, z, S) if z < 8 or z % 2 else g.set(x, 5, z, B('light_gray_concrete'))
            if z % 2: g.set(0, 5, z, B('iron_bars'))
    return g


def ambulance(seed=1, wreck=.2):
    """5 wide, 9 long, front to the south, back doors open."""
    g = Kit('ambulance', seed); W, R, K = B('white_concrete'), B('red_concrete'), B('black_concrete')
    g.fill(-1, 1, 0, 1, 1, 8, B('smooth_stone'))
    for z in range(9):
        for x in (-2, 2): g.set(x, 1, z, K if z in (1, 7) else W)
    for z in range(6):
        for x in (-2, 2): g.set(x, 2, z, R if z % 5 else W); g.set(x, 3, z, W)
        for x in range(-2, 3): g.set(x, 4, z, W)
    for x in (-1, 0, 1): g.set(x, 2, 5, W); g.set(x, 3, 5, W)
    for x in (-2, 2): g.set(x, 2, 6, W); g.set(x, 3, 6, B('gray_stained_glass') if g.rng.random() > wreck else AIR); g.set(x, 2, 7, W)
    for x in range(-2, 3): g.set(x, 4, 6, B('smooth_quartz_slab', type='bottom')); g.set(x, 3, 7, B('gray_stained_glass') if g.rng.random() > wreck else AIR); g.set(x, 2, 8, B('smooth_quartz_slab', type='bottom')); g.set(x, 1, 8, W); g.set(x, 2, 7, W)
    g.fill(-2, 4, 7, 2, 4, 7, B('smooth_quartz_slab', type='bottom'))
    for x in (-1, 1): g.set(x, 5, 5, B('red_stained_glass' if x < 0 else 'blue_stained_glass'))
    g.set(1, 2, 3, B('white_wool')); g.set(1, 2, 2, B('white_wool')); g.set(-1, 2, 4, B('barrel', facing='up', open='false'))
    return g


def shopping_cart(g, x, y, z, facing='south'):
    g.set(x, y, z, B('hopper', facing='down', enabled='true')) if g.rng.random() < .3 else g.set(x, y, z, B('iron_trapdoor', facing=facing, half='bottom', open='false', powered='false', waterlogged='false'))
