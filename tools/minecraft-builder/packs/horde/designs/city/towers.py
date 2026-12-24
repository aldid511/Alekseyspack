"""City buildings. One parametric tower (`tower`) makes every high-rise: a style, a footprint, a list of tiers and a state of ruin.

    tower('glass', tiers=[(0, 12)], cond='looted', seed=3)      12 floors, straight up
    tower('deco', tiers=[(0, 7), (2, 4), (4, 3)])               14 floors with two setbacks

tiers: (how far this part steps in from the footprint, floors). Styles: glass, deco, flats, hotel, loft.
Conditions: looted, overgrown, burnt, collapsed (the top is gone, the rubble lies around the foot).
Same rules as the town kit: front = south (highest z), y = 0 is the ground layer.
"""
import math, os, sys
HERE = os.path.dirname(os.path.abspath(__file__))
sys.path[:0] = [os.path.join(HERE, '..', '..'), os.path.join(HERE, '..', 'town')]
from townkit import *
from houses import win
from shops import dumpster
from grid import FONT

CONDS = ('looted', 'overgrown', 'burnt', 'collapsed')
F = 4  # floor to floor
# style: wall, worn (patches), band (slab edge), pier, glass, inner wall, floor
LOOKS = {
    'glass': [dict(wall='light_gray_concrete', worn='andesite', band='gray_concrete', pier='polished_andesite', glass='light_blue_stained_glass'),
              dict(wall='gray_concrete', worn='cyan_terracotta', band='black_concrete', pier='polished_deepslate', glass='gray_stained_glass'),
              dict(wall='white_concrete', worn='calcite', band='cyan_terracotta', pier='quartz_bricks', glass='cyan_stained_glass')],
    'deco': [dict(wall='smooth_sandstone', worn='cut_sandstone', band='brown_terracotta', pier='sandstone', glass='glass_pane'),
             dict(wall='bricks', worn='granite', band='polished_blackstone_bricks', pier='stone_bricks', glass='glass_pane'),
             dict(wall='stone_bricks', worn='cracked_stone_bricks', band='deepslate_tiles', pier='polished_andesite', glass='glass_pane')],
    'flats': [dict(wall='light_gray_terracotta', worn='white_terracotta', band='smooth_stone', pier='light_gray_concrete', glass='glass_pane'),
              dict(wall='white_terracotta', worn='calcite', band='orange_terracotta', pier='white_concrete', glass='glass_pane'),
              dict(wall='mud_bricks', worn='packed_mud', band='smooth_stone', pier='bricks', glass='glass_pane')],
    'hotel': [dict(wall='red_terracotta', worn='brown_terracotta', band='smooth_quartz', pier='smooth_quartz', glass='gray_stained_glass'),
              dict(wall='cyan_terracotta', worn='gray_terracotta', band='white_concrete', pier='white_concrete', glass='light_gray_stained_glass')],
    'loft': [dict(wall='bricks', worn='mud_bricks', band='stone_bricks', pier='bricks', glass='glass_pane'),
             dict(wall='brown_terracotta', worn='mud_bricks', band='polished_andesite', pier='bricks', glass='glass_pane')],
}
ROOMKINDS = {'glass': ['study', 'storage', 'study', 'lounge'], 'deco': ['study', 'dining', 'study', 'storage'], 'loft': ['storage', 'garage', 'study', 'storage'],
             'flats': ['living', 'kitchen', 'bedroom', 'bath', 'kids', 'kitchenette'], 'hotel': ['bedroom', 'bath', 'bedroom', 'lounge']}


class Core:
    """Stairs (3 x 7) and an open lift shaft with a ladder (2 x 7). 8 wide, 9 deep, the same on every floor."""
    W, D = 8, 9

    def __init__(self, x, z): self.x, self.z = x, z

    def floor(self, g, y, i, wall, last):
        x, z = self.x, self.z
        g.walls(x, y, z, x + 7, y + 2, z + 8, wall); g.fill(x + 4, y, z + 1, x + 4, y + 2, z + 7, wall, 'wall')
        g.fill(x + 1, y, z + 1, x + 3, y + 2, z + 7, AIR); g.fill(x + 5, y, z + 1, x + 6, y + 2, z + 7, AIR)
        even = i % 2 == 0
        g.fill(x + 2, y, z + 8 if even else z, x + 2, y + 1, z + 8 if even else z, AIR)
        if g.rng.random() < .5: g.door(x + 2, y, z + 8 if even else z, 'north' if even else 'south', 'spruce', open=g.rng.random() < .7)
        if i: g.fill(x + 5, y - 1, z + 1, x + 6, y - 1, z + 3, AIR)     # the shaft
        g.fill(x + 5, y, z + 4, x + 6, y + 2, z + 4, 'iron_block' if i % 3 else 'smooth_stone', 'wall'); g.fill(x + 5, y, z + 4, x + 6, y + 1, z + 4, AIR)
        g.fill(x + 5, y, z + 8, x + 6, y + 1, z + 8, AIR)
        for h in range(-1 if i else 0, 3): g.set(x + 5, y + h, z + 1, B('ladder', facing='south', waterlogged=False), 'trim')

    def flight(self, g, y, i):
        up = i % 2 == 0
        steps(g, self.x + (1 if up else 3), self.z + (5 if up else 3), 'north' if up else 'south', y, 4, 'stone_brick')


def facade(g, style, L, box, y, i, cond, front):
    """One storey of outside wall. y = first air layer; y - 1 is the slab edge."""
    x0, z0, x1, z1 = box
    n = Noise(g.seed + 17, 6)
    bad = {'looted': .4, 'overgrown': .47, 'burnt': .45, 'collapsed': .52}[cond]
    m = L['mix']
    for side in RING:
        along = range(x0, x1 + 1) if side in ('north', 'south') else range(z0, z1 + 1)
        a0, a1 = along[0], along[-1]
        ox, oz = DIRS[side]
        for a in along:
            x, z = (a, z0 if side == 'north' else z1) if side in ('north', 'south') else (x0 if side == 'west' else x1, a)
            u = min(a - a0, a1 - a)     # counted from the nearest corner, so every face is symmetric
            put = lambda h, b, role='wall': g.set(x, y + h, z, b, role)
            def pane(h, b=None):
                broken = n(x, y + h, z) < bad and g.rng.random() < .85
                put(h, AIR, None) if broken else put(h, B(b or L['glass']), 'glass')
            put(-1, B(L['band']))
            for h in range(3): put(h, m(x, y + h, z))
            corner = u == 0
            if front and not corner:                                    # shop windows round the ground floor
                if u % 5 == 0: [put(h, B(L['pier'])) for h in range(3)]
                else: pane(0); pane(1); pane(2, None if style == 'glass' else L['glass'])
                continue
            if style == 'glass':
                if u % 5 == 0: [put(h, B(L['pier'])) for h in range(3)]
                else: [pane(h) for h in range(3)]
            elif style == 'deco':
                if u % 4 == 0:
                    for h in range(-1, 3): put(h, B(L['pier'])); g.set(x + ox, y + h, z + oz, B(L['pier']), 'wall') if not corner else None
                elif u % 4 != 2 or a1 - a0 < 12: pane(0); pane(1); put(2, m(x, y + 2, z))
                else: put(0, B(L['band'])); pane(1); pane(2)
            elif style == 'flats':
                if u % 6 in (2, 3): pane(0) if u % 12 in (2, 3) else None; pane(1)
                elif u % 6 == 5: pane(1)
                if u % 12 in (1, 2, 3, 4):                               # balcony
                    g.set(x + ox, y - 1, z + oz, 'smooth_stone', 'trim') if g.rng.random() > .06 else None
                    if g.rng.random() > .15: g.set(x + ox, y, z + oz, B('iron_bars'), 'trim')
            elif style == 'hotel':
                if u > 1: pane(1); pane(2) if u % 4 else put(2, B(L['pier']))
            elif style == 'loft':
                if u % 5 == 0: g.set(x + ox, y + 2, z + oz, B('stone_brick_wall'), 'trim') if not corner else None
                elif u % 5 in (1, 2, 3, 4): pane(0); pane(1); pane(2) if u % 5 in (2, 3) else put(2, B('brick_stairs', facing=(cw(side) if (a - a0 <= a1 - a) == (u % 5 == 4) else cw(side, 3)) if side in ('north', 'east') else (cw(side, 3) if (a - a0 <= a1 - a) == (u % 5 == 4) else cw(side)), half='top', shape='straight'))


def cubicles(g, x0, y, z0, x1, z1):
    """Rows of office desks in the middle of a big floor."""
    for x in range(x0 + 2, x1 - 2, 4):
        for z in range(z0 + 2, z1 - 1, 4):
            if g.rng.random() < .2 or not all(g.empty(x + a, y, z + b) and not g.empty(x + a, y - 1, z + b) for a in (0, 1) for b in (0, 1)): continue
            f = g.pick('south', 'south', 'north')
            for a in (0, 1): g.furn(x + a, y, z, B('birch_slab', type='top'))
            g.furn(x, y + 1, z, g.pick(B('gray_stained_glass_pane'), B('gray_stained_glass_pane'), B('potted_dead_bush'), AIR))
            if g.rng.random() < .75: g.seat(x + g.rng.randrange(2), y, z + 1, g.pick(f, 'north'), 'dark_oak')
            if g.rng.random() < .4: g.set(x + 2, y, z, B('andesite_wall'), 'furn')


def storey(g, style, core, box, y, i, cond):
    """Inside of one floor: rooms in a west and an east strip, halls north and south of the core. Returns the rooms."""
    x0, z0, x1, z1 = (box[0] + 1, box[1] + 1, box[2] - 1, box[3] - 1)
    cx0, cx1, cz0, cz1 = core.x, core.x + 7, core.z, core.z + 8
    iw = B({'glass': 'white_concrete', 'deco': 'stripped_oak_wood', 'flats': 'white_terracotta', 'hotel': 'yellow_terracotta', 'loft': 'mud_bricks'}[style])
    r, kinds = g.rng, ROOMKINDS[style]
    rooms = []
    open_plan = style in ('glass', 'loft') and r.random() < .55
    todo = []
    for s, (a, b, wx) in enumerate(((x0, cx0 - 2, cx0 - 1), (cx1 + 2, x1, cx1 + 1))):
        if b - a < 2: a, b, wx = (x0, cx0 - 1, None) if s == 0 else (cx1 + 1, x1, None)
        if open_plan or wx is None:
            todo.append(('open', a if s else a, z0, b, z1)); continue
        g.fill(wx, y, z0, wx, y + 2, z1, iw, 'wall')
        for z in (z0 + 1, z1 - 1): g.door(wx, y, z, 'west' if s == 0 else 'east', 'birch' if style == 'glass' else 'spruce', open=r.random() < .6)
        span = z1 - z0 + 1
        cut = [z0 + span // 2] if span < 16 else [z0 + span // 3, z0 + 2 * span // 3]
        for c in cut:
            g.fill(a, y, c, b, y + 2, c, iw if style != 'glass' or r.random() < .5 else B('glass_pane'), 'wall')
            d = r.randint(a, b - 1); g.fill(d, y, c, d, y + 1, c, AIR)
        for c0, c1 in zip([z0] + [c + 1 for c in cut], [c - 1 for c in cut] + [z1]): todo.append((r.choice(kinds), a, c0, b, c1))
    for a, b in ((z0, cz0 - 1), (cz1 + 1, z1)): todo.append(('hall', cx0, a, cx1, b))
    for k, a, c, b, d in todo:
        if b < a or d < c: continue
        if k in ('open', 'hall'):
            if k == 'open' and style == 'glass' or b - a > 8 and d - c > 8: cubicles(g, a, y, c, b, d)
            if k == 'hall' and b - a > 3 and d - c > 2: room(g, 'lounge' if i == 0 or style == 'hotel' else 'hall', a, y, c, b, d)
            elif k == 'open': room(g, 'storage' if style == 'loft' else 'study', a, y, c, b, d)
        else:
            room(g, k, a, y, c, b, d)
            if b - a > 8 and d - c > 6 and style != 'flats': cubicles(g, a, y, c, b, d)
        rooms.append((a, y, c, b, d))
    return rooms


def roof(g, style, L, box, y, top, use):
    """Parapet and gear on a roof slab at y. top = False for the ledge of a setback."""
    x0, z0, x1, z1 = box
    g.walls(x0, y, z0, x1, y + 1, z1, B(L['band']))
    for x in range(x0, x1 + 1):
        for z in (z0, z1): g.set(x, y + 2, z, B('smooth_stone_slab', type='bottom'), 'trim') if g.rng.random() > .08 else None
    for z in range(z0, z1 + 1):
        for x in (x0, x1): g.set(x, y + 2, z, B('smooth_stone_slab', type='bottom'), 'trim') if g.rng.random() > .08 else None
    if not top: return
    def clear(a, b, c, d): return all(g.empty(x, y + 1, z) for x in range(a, c + 1) for z in range(b, d + 1))
    if use == 'pad' and x1 - x0 > 14:       # landing pad with an H, north side
        cx, cz = (x0 + x1) // 2, z0 + 1
    for _ in range(3):                      # air conditioners and vents
        a, c = g.rng.randint(x0 + 2, x1 - 3), g.rng.randint(z0 + 2, z1 - 3)
        if clear(a, c, a + 1, c + 1):
            for p in ((a, c), (a + 1, c), (a, c + 1), (a + 1, c + 1)): g.set(p[0], y + 1, p[1], 'light_gray_concrete', 'trim'); g.set(p[0], y + 2, p[1], B('iron_trapdoor', half='bottom', facing='north', open=False, powered=False), 'trim')
    if use == 'tank':
        a, c = x0 + 2, z0 + 2
        if clear(a, c, a + 3, c + 3):
            for p in ((a, c), (a + 3, c), (a, c + 3), (a + 3, c + 3)): g.fill(p[0], y + 1, p[1], p[0], y + 3, p[1], 'spruce_fence', 'trim')
            for h in range(4, 8):
                for p in range(a, a + 4):
                    for q in range(c, c + 4):
                        if h in (4, 7) or p in (a, a + 3) or q in (c, c + 3): g.set(p, y + h, q, B('spruce_planks') if h != 5 else B('stripped_spruce_wood', axis='y'), 'wall')
            for p in range(a, a + 4):
                for q in range(c, c + 4): g.set(p, y + 8, q, B('spruce_slab', type='bottom'), 'roof')
    if use == 'mast':
        a, c = x1 - 3, z0 + 3
        g.fill(a, y + 1, c, a, y + 5, c, 'iron_block', 'wall'); g.fill(a, y + 6, c, a, y + 14, c, 'iron_bars', 'wall'); g.set(a, y + 15, c, B('lightning_rod', facing='up', powered=False, waterlogged=False), 'trim')
        for h in (8, 11):
            for d in RING: g.set(a + DIRS[d][0], y + h, c + DIRS[d][1], 'iron_bars', 'trim')


@perches.damage
def collapse(g, y_low, y_high, seed):
    """Cuts the building off along a slanting, ragged plane and heaps the rest around its foot."""
    r, n = g.rng, Noise(seed + 5, 3.2)
    ang = r.uniform(0, 6.28); dx, dz = math.cos(ang), math.sin(ang)
    half = (g.W * abs(dx) + g.D * abs(dz)) / 2
    fell = []
    for p in list(g.cells):
        x, y, z = p
        if y < y_low or nm(g.cells[p]) == 'air': continue
        t = ((x - g.W / 2) * dx + (z - g.D / 2) * dz) / half / 2 + .5
        cut = y_low + (y_high - y_low) * t + (n(x, y / 2, z) - .5) * 9
        role = g.role.get(p)
        if y > cut:
            fell.append(g.cells[p]); g.set(*p, AIR)
        elif y > cut - 1.6 and role in ('floor', 'wall') and r.random() < .3: g.set(*p, 'iron_bars', 'trim')     # bare rebar
    mats = [b for b in fell if solid(b) and not any(s in nm(b) for s in ('barrel', 'shelf', 'iron', 'log'))][:4000] or [B('stone_bricks')]
    for _ in range(6):      # heaps where the top came down
        t = r.uniform(-.8, .8)
        cx = min(g.W - 4, max(3, g.W / 2 - dx * g.W * .5 + dz * t * g.W * .5)); cz = min(g.D - 4, max(3, g.D / 2 - dz * g.D * .5 - dx * t * g.D * .5))
        R = r.uniform(2.5, 4.5)
        for x in range(int(cx - R), int(cx + R) + 1):
            for z in range(int(cz - R), int(cz + R) + 1):
                h = (1 - math.dist((x, z), (cx, cz)) / R) * R * .8 + (n(x, 0, z) - .5) * 1.5
                for y in range(1, int(h) + 1):
                    if g.empty(x, y, z): g.set(x, y, z, r.choice(mats), 'mess')


@perches.damage
def drop_loose(g):
    """Removes whatever no longer hangs on the ground."""
    solid_ = {p for p, b in g.cells.items() if nm(b) != 'air'}
    seen = {p for p in solid_ if p[1] == 0}; todo = list(seen)
    while todo:
        x, y, z = todo.pop()
        for q in ((x + 1, y, z), (x - 1, y, z), (x, y + 1, z), (x, y - 1, z), (x, y, z + 1), (x, y, z - 1)):
            if q in solid_ and q not in seen: seen.add(q); todo.append(q)
    for p in solid_ - seen: g.set(*p, AIR)
    for p in [p for p in seen if nm(g.cells[p]) in ('ladder', 'candle', 'potted_dead_bush') or nm(g.cells[p]).endswith(('_door', '_carpet', '_bed', '_plate', '_button'))]:     # need something to stand on or hang from
        b = g.cells[p]; q = (p[0], p[1] - 1, p[2])
        if nm(b) == 'ladder': f = DIRS[opp(dict(b[1])['facing'])]; q = (p[0] + f[0], p[1], p[2] + f[1])
        if nm(b).endswith('_button') and dict(b[1])['face'] == 'wall': f = DIRS[opp(dict(b[1])['facing'])]; q = (p[0] + f[0], p[1], p[2] + f[1])
        if g.empty(*q): g.set(*p, AIR)


def usable(g, rooms, cond):
    """The rooms a player can walk into. Only a collapsed building may lose more than a few."""
    seen, out = reach(g), []
    for r in rooms:
        free = free_spots(g, *r)
        if len(free) >= max(4, (r[3] - r[0] + 1) * (r[4] - r[2] + 1) * .3) and sum((x, r[1], z) in seen for x, z in free) >= .6 * len(free): out.append(r)
    g.sound = len(out) >= len(rooms) * (.15 if cond == 'collapsed' else .8)
    return out


def letters(g, x, y, z, text, block):
    """Letters under each other on the front, 3 wide."""
    for ch in text:
        for r_, row in enumerate(FONT[ch]):
            for c, bit in enumerate(row): g.set(x + c + (1 if len(row) == 1 else 0), y - r_, z, B(block) if bit == '1' else B('black_concrete'), 'trim')
            for c in range(len(row), 3): g.set(x + c, y - r_, z, B('black_concrete'), 'trim') if len(row) > 1 else None
        y -= 6


def tower(style='glass', tiers=((0, 12),), plot=(26, 26), cond='looted', look=0, seed=1, roofuse='mast', name=None, crates_every=3):
    W, D = plot
    floors = sum(t[1] for t in tiers)
    g = Grid(W, 1 + floors * F + 22, D, seed)
    g.tower = floors >= 5       # a high-rise: few boxes with much in them (spots.py)
    if W > 40: g.loot_share = .6    # the headquarters has floor enough for far too many
    g.place_kind = 'home' if style in ('flats', 'hotel') else 'office'      # what the ordinary loot boxes are (spots.py)
    L = dict(LOOKS[style][look % len(LOOKS[style])])
    L['mix'] = mix(seed, L['wall'], (L['worn'], .14 if style in ('flats', 'hotel') else .3), size=5)
    for x in range(W):
        for z in range(D): g.set(x, 0, z, *sidewalk(g, x, z, .7))
    x0, z0, x1, z1 = 2, 2, W - 3, D - 4
    core = Core((x0 + x1 + 1) // 2 - 4, (z0 + z1 + 1) // 2 - 4)
    cw_ = mix(seed + 3, 'smooth_stone', ('andesite', .3))
    floor = {'glass': 'light_gray_concrete', 'deco': 'polished_granite', 'flats': 'spruce_planks', 'hotel': 'spruce_planks', 'loft': 'oak_planks'}[style]
    rooms, i, ledges = [], 0, []
    for t, (inset, n) in enumerate(tiers):
        box = (x0 + inset, z0 + inset, x1 - inset, z1 - inset)
        for k in range(n):
            y = 1 + i * F
            g.fill(box[0], y - 1, box[1], box[2], y - 1, box[3], floor if i else 'polished_andesite', 'floor')
            g.fill(box[0] + 1, y, box[1] + 1, box[2] - 1, y + 2, box[3] - 1, AIR)
            facade(g, style, L, box, y, i, cond, i == 0)
            core.floor(g, y, i, cw_, False)
            if i: core.flight(g, y - F, i - 1)
            i += 1
        ledges.append((box, 1 + i * F - 1, t == len(tiers) - 1))
    # inside after the walls stand, so furniture knows what is behind it
    i = 0
    for inset, n in tiers:
        for k in range(n):
            y = 1 + i * F
            rooms += storey(g, style, core, (x0 + inset, z0 + inset, x1 - inset, z1 - inset), y, i, cond); i += 1
    ry = 1 + floors * F                     # roof: slab, stair head, gear
    b = ledges[-1][0]
    g.fill(b[0], ry - 1, b[1], b[2], ry - 1, b[3], lambda x, y, z: B('gravel') if g.rng.random() < .15 else B('gray_concrete_powder') if g.rng.random() < .05 else B('gray_concrete'), 'roof')
    core.floor(g, ry, floors, cw_, True); core.flight(g, ry - F, floors - 1)
    g.fill(core.x, ry + 3, core.z, core.x + 7, ry + 3, core.z + 8, 'smooth_stone', 'roof')
    for (box, y, top), (inset, _) in zip(ledges, list(tiers[1:]) + [(0, 0)]):
        if not top:                         # ledge of a setback: slab around the next, smaller part
            for x in range(box[0], box[2] + 1):
                for z in range(box[1], box[3] + 1):
                    if g.empty(x, y, z): g.set(x, y, z, 'gray_concrete', 'roof')
        roof(g, style, L, box, y, top, roofuse)
    # the way in: two open doorways in front, one at the back, a canopy
    mx = core.x + 3
    for dx in (-1, 0, 1): g.fill(mx + dx, 1, z1, mx + dx, 2, z1, AIR)
    g.fill(mx, 1, z0, mx + 1, 2, z0, AIR)
    for x in range(mx - 3, mx + 4): g.set(x, 4, z1 + 1, B(L['band']), 'trim'); g.set(x, 4, z1 + 2, B('smooth_stone_slab', type='top'), 'trim')
    if style == 'hotel' and floors >= 8: letters(g, x1 - 4, floors * F - 1, z1 + 1, name or 'HOTEL', g.pick('red_concrete', 'yellow_concrete'))
    top = floors * F
    if cond == 'collapsed': collapse(g, max(7, top * .3), top * 1.02, seed)
    for p in g.cells:                       # hits never cut the stairs
        if core.x <= p[0] <= core.x + 7 and core.z <= p[2] <= core.z + 8 and g.role.get(p) in ('wall', 'floor'): g.role[p] = 'core'
    for _ in range(max(1, floors // 4) + (cond == 'burnt')):      # shell hits in the outside walls
        s = g.rng.choice(RING); hy = g.rng.randint(3, max(4, top - 3)); R = g.rng.uniform(2, 4.2)
        hx, hz = (g.rng.randint(x0 + 3, x1 - 3), z0 if s == 'north' else z1) if s in ('north', 'south') else (x0 if s == 'west' else x1, g.rng.randint(z0 + 3, z1 - 3))
        if cond == 'burnt': burn(g, hx, hy, hz, R * 2.1)
        hole(g, hx, hy, hz, R, edge=B('mossy_cobblestone') if cond == 'overgrown' else None)
    drop_loose(g)
    alive = usable(g, rooms, cond)
    g.rooms = alive
    pick = alive[:]; g.rng.shuffle(pick)
    kinds = {'glass': ['utility', 'food', 'medical', 'weapons'], 'deco': ['utility', 'weapons', 'food', 'medical'], 'flats': ['food', 'medical', 'food', 'utility'], 'hotel': ['food', 'utility', 'medical', 'food'], 'loft': ['utility', 'weapons', 'utility', 'food']}[style]
    many = max(2, round(floors / crates_every * (.6 if cond == 'collapsed' else 1)))
    crates(g, [kinds[k % 4] for k in range(many)], pick[:many])
    vines(g, {'overgrown': .5, 'burnt': .16}.get(cond, .27))
    for r in alive:
        litter(g, r[0], r[1], r[2], r[3], r[4], .06)
        if g.rng.random() < .4: cobwebs(g, r[0], r[1], r[2], r[3], r[1] + 2, r[4], .02)
        if g.rng.random() < .12:
            s = free_spots(g, *r); x, z = g.rng.choice(s); g.body(x, r[1], z, g.pick(*RING)); g.blood(x, r[1], z, 5)
    if g.rng.random() < .6: dumpster(g, 0, 4 + g.rng.randrange(6), 'east')
    g.plants(.8 if cond == 'overgrown' else .4)
    g.connect()
    return g


def garage(cond='looted', seed=1, floors=5, look=0):
    """Parking garage: open decks, a ramp along the back, parked wrecks."""
    W, D = 26, 26
    g = Grid(W, floors * F + 12, D, seed)
    g.loot_share = .3       # bare parking decks
    m = mix(seed, ['light_gray_concrete', 'smooth_stone'][look % 2], ('andesite', .3), ('gray_concrete', .1), size=5)
    for x in range(W):
        for z in range(D): g.set(x, 0, z, *asphalt(g, x, z, .75))
    x0, z0, x1, z1 = 1, 1, 24, 23
    rooms = []
    for i in range(floors + 1):
        y = 1 + i * F
        if i:
            g.fill(x0, y - 1, z0, x1, y - 1, z1, lambda x, yy, z: B('gray_concrete') if g.rng.random() > .12 else B('andesite'), 'floor'); g.walls(x0, y - 1, z0, x1, y - 1, z1, m)
            g.walls(x0, y, z0, x1, y, z1, m)
            for x in range(x0, x1 + 1):
                for z in (z0, z1):
                    if g.rng.random() < .07: g.set(x, y, z, 'iron_bars', 'trim')
        if i < floors:
            for x in (x0, 8, 16, x1):
                for z in (z0, 8, 16, z1): g.fill(x, y, z, x, y + 2, z, m, 'wall')
        rooms.append((x0 + 1, y, 9, x1 - 1, z1 - 1))
    for i in range(floors):     # ramps: four up over eight, back and forth along the north side
        y = 1 + i * F; east = i % 2 == 0
        for k in range(8):
            x = 8 + k if east else 17 - k
            for z in range(2, 5) if east else range(5, 8):
                for h in range(y + k // 2, y + k // 2 + 4): g.set(x, h, z, AIR)
                g.set(x, y + k // 2, z, B('andesite_slab', type='bottom') if k % 2 == 0 else B('polished_andesite'), 'floor')
                if k and k % 2 == 0: g.set(x, y + k // 2 - 1, z, 'polished_andesite', 'floor')
    for x in range(10, 16): g.fill(x, 1, z1, x, 3, z1, AIR)
    for x in (9, 16): g.set(x, 1, z1 + 1, B('yellow_concrete'), 'trim')
    paints = ['red', 'white', 'blue', 'gray', 'silver', 'green', 'tan', 'yellow', 'black', 'rust']
    for i in range(floors + 1):
        y = 1 + i * F
        for x in (3, 7, 11, 19, 23) if i else (3, 7, 20, 23):
            for z in range(14, 23): g.set(x + 2, y - 1, z, 'white_concrete', 'floor') if i and 1 < x + 2 < x1 and g.rng.random() > .3 and nm(g.get(x + 2, y - 1, z)) == 'gray_concrete' else None
            if g.rng.random() < (.55 if i < floors else .3) and x + 1 < x1 and x % 8 not in (0, 7, 1): car(g, x, y, 14 if g.rng.random() < .5 else 15, 'south', g.pick('sedan', 'suv', 'pickup', 'van'), g.pick(*paints), 'burnt' if cond == 'burnt' else g.pick('rust', 'wreck'))
    sg = B('blue_concrete')
    g.fill(18, 5, z1 + 1, 22, 11, z1 + 1, sg, 'trim')
    for r_, row in enumerate(FONT['P']):
        for c, bit in enumerate(row):
            if bit == '1': g.set(19 + c, 10 - r_, z1 + 1, 'white_concrete', 'trim')
    top = floors * F
    if cond == 'collapsed': collapse(g, 6, top * 1.6, seed)
    for _ in range(2):
        hx, hy, hz = g.rng.randint(4, 21), g.rng.randint(5, top), g.pick(z0 + 9, z1)
        if cond == 'burnt': burn(g, hx, hy, hz, 7)
        hole(g, hx, hy, hz, g.rng.uniform(2, 3.6), roles=('wall', 'floor', 'trim'))
    drop_loose(g)
    g.rooms = usable(g, rooms, cond)
    pick = g.rooms[:]; g.rng.shuffle(pick)
    crates(g, ['utility', 'utility', 'weapons'][:2 + (floors > 4)], pick)
    vines(g, .5 if cond == 'overgrown' else .28)
    for r in g.rooms: litter(g, *r, .03)
    g.plants(.6); g.connect()
    return g


def fallen(cond='looted', seed=1, look=0):
    """A glass tower that toppled over and broke its back across the whole block."""
    src = tower('glass', ((0, 11),), cond='looted', look=look, seed=seed, roofuse=None)
    W, D = 53, 34
    g = Grid(W, 30, D, seed)
    for x in range(W):
        for z in range(D): g.set(x, 0, z, *asphalt(g, x, z, .6))
    n = Noise(seed + 9, 3)
    for (x, y, z), b in src.cells.items():
        role = src.role.get((x, y, z))
        if y < 1 or role not in ('wall', 'floor', 'glass', 'roof') or not (solid(b) or role == 'glass'): continue
        if role == 'glass' and g.rng.random() < .5 or g.rng.random() < .04: continue
        X = 2 + y; Z = 5 + x; Y = 21 - z + round(math.sin(X * .13) * 1.5) - (2 if X > 27 else 0)     # its front faces the ground
        if abs(X - 27 + (n(0, Y, Z) - .5) * 6) < 2: continue                 # the break
        if Y > 0 and X < W: g.set(X, Y, Z, b, role)
    for _ in range(9): hole(g, g.rng.randint(4, W - 5), g.rng.randint(1, 16), g.rng.randint(6, 26), g.rng.uniform(2.5, 4.5), floor_y=0)
    drop_loose(g)
    mats = [B('gray_concrete'), B('light_gray_concrete'), B('cobblestone'), B('polished_andesite'), B('gravel')]
    for _ in range(16):
        cx, cz, R = g.rng.randint(2, W - 3), g.rng.choice([3, 4, 29, 30, 31]), g.rng.uniform(1.5, 3.4)
        for x in range(int(cx - R), int(cx + R) + 1):
            for z in range(int(cz - R), int(cz + R) + 1):
                for y in range(1, int((1 - math.dist((x, z), (cx, cz)) / R) * R + n(x, 0, z)) + 1):
                    if g.empty(x, y, z): g.set(x, y, z, g.rng.choice(mats), 'mess')
    g.rooms = [(1, 1, 1, W - 2, D - 2)]
    seen = reach(g)
    spots = sorted(p for p in seen if p[1] <= 6 and g.empty(*p) and solid(g.get(p[0], p[1] - 1, p[2])) and 5 < p[2] < 28)
    for k in ('utility', 'weapons', 'medical'):
        if spots: g.crate(*g.rng.choice(spots), k)
    vines(g, .4); g.plants(.7); g.connect()
    g.rooms = []
    return g


def park(cond='overgrown', seed=1):
    """City square gone wild: paths, a dry fountain, trees and an abandoned aid camp."""
    W = D = 53
    g = Grid(W, 16, D, seed)
    g.ground()
    c = 26
    for x in range(W):
        for z in range(D):
            d = math.dist((x, z), (c, c))
            if min(x, z, W - 1 - x, D - 1 - z) < 2 or abs(x - z) < 2 or abs(x + z - W + 1) < 2 or 8 < d < 12: g.set(x, 0, z, *sidewalk(g, x, z, .62))
            if d <= 6.5:
                g.set(x, 0, z, B('stone_bricks'), 'path')
                if d > 5.5: g.set(x, 1, z, B('stone_brick_slab', type='bottom') if g.rng.random() < .8 else B('mossy_stone_brick_slab', type='bottom'), 'trim')
                elif g.rng.random() < .4: g.set(x, 1, z, B('moss_carpet'), 'plant')
    g.fill(c, 1, c, c, 4, c, 'chiseled_stone_bricks', 'trim'); g.set(c, 5, c, 'mossy_stone_brick_wall', 'trim')
    for d in RING: g.set(c + DIRS[d][0], 3, c + DIRS[d][1], B('stone_brick_stairs', facing=opp(d), half='top', shape='straight'), 'trim')
    for _ in range(60):
        x, z = g.rng.randint(4, W - 5), g.rng.randint(4, D - 5)
        if g.role.get((x, 0, z)) == 'ground' and math.dist((x, z), (c, c)) > 13 and all(g.empty(x + a, 1, z + b) for a in (-3, 0, 3) for b in (-3, 0, 3)) and abs(x - 12) + abs(z - 26) > 9: g.tree(x, z, g.rng.randint(6, 9), 2, g.pick('oak', 'oak', 'birch'), dead=g.rng.random() < .25)
    for k, z in enumerate((21, 26, 31)):                       # tents
        col = g.pick('white', 'green', 'light_gray') + '_wool'
        for x in range(8, 13):
            for h, o in ((1, 2), (2, 1), (3, 0)):
                for s in (-o, o):
                    if g.rng.random() > .08: g.set(x, h, z + s, col, 'wall')
        g.bed(9, 1, z, 'east', 'white')
        if k != 1: g.crate(8, 1, z, ('medical', 'food', 'utility')[k])
        else: g.body(12, 1, z, 'east')
    for d in range(4):
        x, z = g.at(c, c, RING[d], 0, 10); g.seat(x, 1, z, opp(RING[d]), 'spruce')
    g.rooms = []; g.fence_line(2, 0, W - 3, 0, 'iron_bars', .3)
    g.plants(.9); g.connect()
    return g


def yard(seed=1, green=.6, size=53):
    """Ground of a city block: follows the land, so only single blocks stand on it."""
    g = Grid(size, 8, size, seed)
    for x in range(size):
        for z in range(size):
            g.set(x, 0, z, *(sidewalk if min(x, z, size - 1 - x, size - 1 - z) < 2 else asphalt)(g, x, z, green))
            if g.role.get((x, 0, z)) == 'path' and g.rng.random() < .02: g.set(x, 1, z, g.pick(B('light_gray_carpet'), B('brown_carpet'), B('cobblestone_slab', type='bottom'), B('composter', level=0), B('dead_fire_coral_fan', waterlogged=False)), 'mess')
    g.plants(.7); g.connect()
    return g
