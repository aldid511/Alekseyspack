"""Everyday places along the road."""
import math
from kit import AIR, B, DIRS, Kit, is_air, is_full
from parts import *
from . import site


def shop_shelf(g, x0, x1, z, y=1, h=3, full=.45):
    """Double-sided aisle shelf along x with leftovers on it."""
    goods = [B('barrel', facing='up', open='false'), B('red_wool'), B('yellow_wool'), B('light_blue_wool'), B('decorated_pot', facing='north', cracked='false', waterlogged='false')]
    for x in range(x0, x1 + 1):
        end = x in (x0, x1)
        for k in range(h):
            if end: g.set(x, y + k, z, B('iron_bars'))
            else: g.set(x, y + k, z, B('smooth_stone_slab', type='top') if k < h - 1 or g.rng.random() < .8 else AIR)


@site(14, 'small', 'Burnt gas station')
def gas_station():
    """Someone hit pump three at speed. Half the canopy came down on the queue."""
    g = Kit('gas_station', 41); r = g.rng
    g.pave(-22, -20, 22, 18, [B('light_gray_concrete')] * 7 + [B('smooth_stone')] * 2, WALK_WORN, edge=.8, s=5, cut=.68, crack=.03)
    g.pave(-24, 12, 24, 19, ASPHALT, ASPHALT_WORN, crack=.03); lane_marks(g, -23, 23, 16, color='yellow', dash=(4, 3))
    W, R, Q = B('white_concrete'), B('red_concrete'), B('smooth_quartz')
    # shop: 21 x 11, glass front
    g.fill(-10, 0, -18, 10, 0, -8, lambda q: q.choice([B('white_concrete')] * 3 + [B('light_gray_concrete')] * 2)); g.walls(-10, 1, -18, 10, 5, -8, [B('bricks')] * 9 + [B('granite')])
    g.fill(-9, 1, -17, 9, 4, -9, AIR); g.fill(-10, 5, -18, 10, 5, -8, B('smooth_stone')); g.walls(-11, 6, -19, 11, 6, -7, W); g.fill(-11, 5, -7, 11, 5, -7, R); g.fill(-11, 6, -7, 11, 6, -7, R)
    g.fill(-11, 7, -7, 11, 7, -7, B('smooth_quartz_slab', type='bottom'))
    for x in range(-9, 10):
        if x in (0, 1): g.fill(x, 1, -8, x, 3, -8, AIR); continue
        g.set(x, 1, -8, B('light_gray_concrete'))
        for y in (2, 3, 4): g.set(x, y, -8, B('light_gray_concrete') if x % 5 == 0 else B('light_blue_stained_glass_pane') if r.random() < .55 else AIR)
    for x, y in ((-7, 2), (-7, 3), (-6, 2), (4, 3), (6, 2)): g.set(x, y, -8, B('spruce_planks'))
    g.door(0, 1, -8, 'north', 'iron_door', True, 'right')
    for z in (-15, -13, -11): shop_shelf(g, -8, -2, z)
    for x, y, z in ((-7, 3, -15), (-5, 3, -13), (-4, 3, -11), (-6, 1, -12), (-3, 1, -14)): g.barrel(x, y, z)
    g.set(-4, 1, -12, B('red_wool')); g.set(-6, 1, -10, B('decorated_pot', facing='north', cracked='false', waterlogged='false'))
    g.fill(4, 1, -12, 8, 1, -12, B('smooth_quartz')); g.fill(4, 1, -11, 4, 1, -10, B('smooth_quartz')); g.set(5, 2, -12, B('observer', facing='south', powered='false')); g.set(8, 1, -12, AIR)
    g.fill(1, 1, -17, 1, 4, -14, W); g.fill(1, 1, -14, 9, 4, -14, W); g.door(7, 1, -14, 'south', 'spruce_door', True)      # back room
    g.crate(9, 1, -16, 'utility'); g.crate(6, 1, -10, 'food'); g.barrel(2, 1, -17); g.barrel(2, 2, -17); g.barrel(3, 1, -17); g.bed(5, 1, -17, 'west', 'gray'); g.set(8, 1, -17, B('campfire', lit='false', signal_fire='false', facing='north', waterlogged='false'))
    for x in range(-9, -3):  # drinks coolers
        g.set(x, 1, -17, B('light_blue_concrete')); g.set(x, 2, -17, B('light_blue_stained_glass')) ; g.set(x, 3, -17, B('light_blue_stained_glass')) if r.random() < .7 else g.set(x, 3, -17, AIR)
    for x in (-6, 0, 6): g.set(x, 4, -12, B('redstone_lamp', lit='false'))
    # canopy
    for x in range(-13, 14):
        for z in range(-2, 9):
            e = x in (-13, 13) or z in (-2, 8)
            g.set(x, 7, z, R if e else W); g.set(x, 8, z, B('smooth_quartz_slab', type='bottom') if not e else W)
            if not e and x % 6 == 0 and z in (0, 4): g.set(x, 7, z, B('redstone_lamp', lit='false'))
    for x in (-9, 9):
        for z in (0, 5): g.fill(x, 1, z, x, 6, z, B('quartz_pillar', axis='y')); g.set(x, 1, z, R)
    for x in (-9, 0, 9):                                       # pump islands
        g.fill(x, 0, -1, x, 0, 6, B('smooth_stone')); 
        for z in (-1, 6): g.set(x, 1, z, B('yellow_concrete'))
        for z in (2, 3): 
            g.set(x, 1, z, R); g.set(x, 2, z, B('white_concrete')) ; g.slab(x, 3, z, 'smooth_quartz')
            for s, f in ((1, 'east'), (-1, 'west')): door_button(g, x + s, 2, z, f)
    # blast at the east island: scorch, crater, fallen canopy corner
    g.blast(9, 3, 3, 4.2); g.blast(11, 7, 5, 5.0)
    for x in range(4, 15):
        for z in range(-3, 10):
            d = ((x - 9) ** 2 + (z - 3) ** 2) ** .5 + (g.noise(x, 0, z, 3) - .5) * 3
            if d < 2: g.set(x, 0, z, AIR); g.set(x, -1, z, g.pick([B('coal_block'), B('blackstone'), B('gray_concrete_powder')]))
            elif d < 6: g.set(x, 0, z, g.pick([B('black_concrete_powder'), B('gray_concrete_powder'), B('coal_block'), B('blackstone')]))
    for i, x in enumerate(range(8, 15)):                      # slab of roof hanging to the ground
        for z in range(4, 9):
            if g.noise(x, 0, z, 2.5) > .32: g.set(x, max(1, 6 - i), z, W if z < 8 else R)
    g.drop_floating(); g.rubble(12, 1, 1, 3, [B('white_concrete'), B('red_concrete'), B('light_gray_concrete_powder'), B('gravel')], 2, .7)
    g.paste(car('gray', .95, 5), 6, 0, 2, 1); g.paste(car('blue', .3, 6, 'wagon'), -5, 0, 2, 2); g.paste(car('white', .2, 7, 'pickup'), -13, 0, 3, 0); g.paste(car('red', .45, 8), 3, 0, 14, 1)
    # tall sign, readable from far off
    for x in (-21, -13): g.fill(x, 1, 9, x, 9, 9, B('polished_andesite')); g.fill(x, 1, 9, x, 1, 9, B('smooth_stone'))
    g.fill(-24, 10, 9, -10, 20, 9, W); g.fill(-23, 14, 9, -11, 19, 9, R); g.fill(-23, 11, 9, -11, 13, 9, B('black_concrete'))
    g.fill(-23, 14, 9, -11, 20, 9, R); g.fill(-24, 21, 9, -10, 21, 9, W)
    g.text(-22, 15, 9, 'GAS', B('yellow_concrete'))
    for x in (-22, -21, -20, -18, -17, -15, -14, -13): g.set(x, 12, 9, B('lime_concrete') if r.random() < .8 else B('black_concrete'))
    g.blast(-10, 12, 9, 2.6)
    ac_unit(g, -7, 6, -15, 3, 2); ac_unit(g, 5, 6, -12, 2, 2); g.fill(-1, 6, -14, 0, 6, -13, B('smooth_stone_slab', type='bottom'))
    g.sign(-2, 4, -7, 'south', ['NO GAS', 'NO FOOD', 'WE ARE ARMED']) ; g.sign(-3, 4, -7, 'south', ['', 'GO AWAY', ''])
    for x in (-14, -15): g.fill(x, 1, -14, x, 2, -13, B('green_concrete')); 
    g.fill(-15, 3, -14, -14, 3, -13, B('polished_blackstone_slab', type='bottom')); g.set(-13, 1, -12, B('black_wool')); g.set(-12, 1, -16, B('barrel', facing='west', open='true'))
    g.crate(-13, 1, -17, 'utility'); g.set(12, 1, -12, B('white_concrete')); g.set(12, 2, -12, B('white_concrete')); g.set(12, 1, -13, B('white_concrete')); g.set(12, 2, -13, B('white_concrete'))
    lamp_post(g, 18, 9, 'west', 7)
    g.vines(.5, 5, .55, skip=('polished_deepslate', 'red_concrete', 'yellow_concrete', 'black_concrete')); g.webs((-9, 1, -17, 9, 4, -9), .4); g.shrub(-17, 1, -9, 2); g.shrub(16, 1, -17, 2); g.grow(.25)
    g.sleepers((-9, 1, -16, 9, 1, -9), 5, indoor=True); g.sleepers((-15, 1, -5, 15, 1, 15), 8)
    return g.finish()


@site(12, 'large', 'Highway pile-up')
def highway():
    """Both sides of the interstate, solid with cars. A tanker went up in the middle of it."""
    g = Kit('highway', 91); r = g.rng
    g.pave(-44, -17, 44, 17, YARD, SOIL, edge=1, s=7, cut=.62)
    for z0, z1 in ((-13, -3), (3, 13)):
        g.pave(-46, z0, 46, z1, ASPHALT, ASPHALT_WORN, s=6, cut=.72, crack=.025)
        for x in range(-46, 47):
            for z in (z0, z1):
                if g.noise(x, 0, z, 5) < .75: g.set(x, 0, z, B('white_concrete') if z in (z0, z1) and r.random() < .75 else B('light_gray_concrete_powder'))
        lane_marks(g, -45, 45, (z0 + z1) // 2, dash=(3, 4))
    for x in range(-46, 47):                                 # median with a barrier, broken through once
        for z in (-2, -1, 0, 1, 2): g.set(x, 0, z, B('grass_block') if g.noise(x, 0, z, 4) < .6 else B('coarse_dirt'))
        if not -6 < x < 5: g.set(x, 1, 0, B('smooth_stone_slab', type='bottom') if x % 9 == 0 and False else B('andesite_wall'))
    for z in (-15, 15):                                      # guard rails
        for x in range(-44, 45):
            if abs(x - 20) > 4 or z < 0: g.set(x, 1, z, B('stone_brick_wall') if x % 5 == 0 else B('iron_bars')) if r.random() < .94 else None
    # sign gantry across the southbound side and over the median
    for z in (-15, 15): g.fill(-26, 1, z, -26, 11, z, B('polished_andesite'))
    for z in range(-15, 16): g.set(-26, 11, z, B('polished_andesite')); g.set(-26, 9, z, B('iron_bars')) ; g.set(-26, 10, z, B('iron_bars'))
    for z0, txt in ((15, 'I-95'), (-1, 'EXIT')):
        g.fill(-25, 6, z0 - 14, -25, 12, z0, B('green_concrete'))
        g.text(-25, 7, z0 - 1, txt, B('white_concrete'), axis='z')
    g.blast(-25, 12, -14, 2.4)
    # blast centre: a burnt tanker across the median
    t = tanker(2); g.paste(t, 0, 0, 1, 0)
    for x in range(-14, 15):
        for z in range(-12, 14):
            d = math.hypot(x, z) + (g.noise(x, 0, z, 3) - .5) * 6
            if d < 11 and not is_air(g.get(x, 0, z)): g.set(x, 0, z, g.pick([B('black_concrete_powder')] * 3 + [B('gray_concrete_powder'), B('coal_block'), B('blackstone')]))
    # vehicles, thick near the middle; east side runs west, west side runs east
    cols = ['white', 'red', 'blue', 'light_gray', 'black', 'white', 'yellow', 'brown', 'orange', 'cyan']
    kinds = ['sedan', 'wagon', 'van', 'sedan', 'pickup']
    busy = []
    def put(k, x, z, turn_, w, d):
        a, b = (w, d) if turn_ % 2 == 0 else (d, w)
        if any(abs(x - q[0]) * 2 < a + q[2] and abs(z - q[1]) * 2 < b + q[3] for q in busy): return False
        busy.append((x, z, a, b)); g.paste(k, x, 0, z, turn_); return True
    busy.append((0, 1, 7, 26))
    put(bus(5, 'yellow', .35), 19, -10, 1, 6, 18); put(semi(6, 'red', 'white', .3), -16, 10, 3, 6, 23); put(army_truck(7, wreck=.4), 31, 6, 1, 6, 15); put(humvee(8, True, .3), -34, -6, 3, 6, 10)
    for i in range(120):
        x, lane = r.randint(-42, 42), r.choice([-11, -8, -5, 5, 8, 11])
        far = abs(x) > 14
        w = r.uniform(.7, 1) if not far else r.uniform(.05, .55)
        put(car(r.choice(cols), w, 200 + i, r.choice(kinds)), x, lane, (1 if lane < 0 else 3) if r.random() < .72 else r.randint(0, 3), 5, 8)
        if len(busy) > 26: break
    g.paste(car('white', .3, 77, 'wagon'), 20, 0, 17, 0)
    g.crate(15, 1, -7, 'medical') if is_air(g.get(15, 1, -7)) else None
    for (x, z, k) in ((-10, 10, 'food'), (31, 9, 'weapons'), (-30, -3, 'weapons'), (22, 14, 'utility'), (-20, 7, 'utility')):
        q = next(((x + a, z + c) for a in range(0, 5) for c in range(0, 4) if is_air(g.get(x + a, 1, z + c)) and not is_air(g.get(x + a, 0, z + c))), None)
        if q: g.crate(q[0], 1, q[1], k)
    # suitcases and lost things
    for i in range(26):
        x, z = r.randint(-42, 42), r.randint(-13, 13)
        if is_air(g.get(x, 1, z)) and not is_air(g.get(x, 0, z)) and is_full(g.get(x, 0, z)): g.set(x, 1, z, r.choice([B('barrel', facing='north', open='true'), B('red_carpet'), B('blue_carpet'), B('skeleton_skull', rotation='5'), B('brown_carpet'), B('black_carpet')]))
    lamp_post(g, 38, -15, 'south', 9); lamp_post(g, -4, 15, 'north', 9); lamp_post(g, 9, -15, 'south', 9, broken=True)
    g.vines(.3, 5, .66, skip=('green_concrete', 'white_concrete')); g.grow(.3)
    g.sleepers((-43, 1, -13, 43, 1, 13), 26, (('walker', 10), ('runner', 2), ('bloater', 1)))
    g.set(31, 3, 6, AIR)                                                      # the army truck's crate cannot be got at here
    return g.finish()


def tanker(seed=1):
    """Burst fuel tanker, lying where it stopped: cab to the south."""
    g = Kit('tanker', seed)
    for z in range(-13, 6):
        for x in range(-2, 3):
            if abs(x) == 2 and z in (-12, -11, -10, 3, 4): g.set(x, 1, z, B('coal_block'))
            g.set(x, 2, z, B('polished_blackstone_slab', type='top'))
            for y in range(3, 7):
                e = (abs(x) == 2) + (y in (3, 6))
                if e == 2: continue
                g.set(x, y, z, B('light_gray_concrete') if e or z in (-13, 5) else AIR)
    g.swap('light_gray_concrete', [B('black_concrete'), B('gray_concrete_powder'), B('brown_terracotta')], .8, s=4, cut=.42)
    c = semi(3, 'gray', 'white', .5)
    for (x, y, z), b in c.cells.items():
        if z >= 5 and not is_air(b): g.set(x, y, z + 1, b)
    g.blast(1, 6, -3, 4.2, keep=lambda x, y, z: y < 3)
    return g


@site(9, 'large', 'Collapsed overpass')
def overpass():
    """The army dropped the bridge to stop the herd. People were still driving on it."""
    g = Kit('overpass', 201); r = g.rng
    H = 10; CON = [B('light_gray_concrete')] * 8 + [B('light_gray_concrete_powder'), B('andesite')]
    g.pave(-30, -46, 30, 46, YARD, SOIL, edge=1, s=8, cut=.66)
    g.pave(-34, -7, 34, 7, ASPHALT, ASPHALT_WORN, s=6, cut=.7, crack=.03); lane_marks(g, -33, 33, 0, color='yellow', dash=(5, 3))
    for x in range(-34, 35):
        for z in (-7, 7): g.set(x, 0, z, g.pick(WALK) if g.noise(x, 0, z, 5) < .7 else B('gravel'))
    def height(z):
        a = abs(z)
        return H if a <= 17 else max(0, H - (a - 17) * 10 / 28)
    for z in range(-45, 46):                                   # deck across, on earth ramps at both ends
        h = height(z); y = int(h); half = h - y >= .5
        for x in range(-7, 8):
            edge = abs(x) == 7
            if abs(z) > 17:                                    # retaining walls and fill
                for q in range(0, y): g.set(x, q, z, g.pick(CON) if edge else B('dirt') if q else B('dirt'))
            m = g.pick(CON) if edge else g.pick(ASPHALT) if g.noise(x, 1, z, 5) < .7 else B('gray_concrete_powder')
            if x == 0 and (z // 3) % 2: m = B('yellow_concrete')
            if abs(x) == 6 and z % 1 == 0: m = B('white_concrete') if r.random() < .8 else m
            if y or half: g.set(x, y, z, m) if y else None
            if half and not edge: g.set(x, y + 1, z, B('polished_deepslate_slab' if abs(x) != 6 else 'smooth_stone_slab', type='bottom'))
            if abs(z) <= 17 and not edge: g.set(x, y - 1, z, B('smooth_stone'))
            if edge and y > 0: g.set(x, y + 1, z, g.pick(CON)); g.set(x, y + 2, z, B('iron_bars')) if y > 3 and r.random() < .9 else None
        if abs(z) <= 17:
            for x in (-5, 0, 5): g.set(x, y - 2, z, B('polished_andesite')); 
    for z in (-11, 11):                                        # piers either side of the road
        g.fill(-7, H - 3, z - 1, 7, H - 3, z + 1, B('smooth_stone'))
        for x in (-5, 0, 5): [g.set(x + a, y, z + c, g.pick(CON)) for a in (-1, 0, 1) for c in (-1, 0, 1) for y in range(0, H - 3)]
    for z in (-18, 18): g.fill(-7, 0, z, 7, H - 1, z, CON)
    # the drop: the middle span broke at one pier and hangs down to the road
    for (x, y, z) in [p for p in g.cells if -9 < p[2] < 9 and p[1] > 4 and abs(p[0]) <= 7]: g.set(x, y, z, AIR)
    for i in range(17):
        z = 9 - i; y = 9 - round(i * .58)
        if y < 0: break
        for x in range(-7, 8):
            if g.noise(x, 0, z, 2.6) < .24 - (x == 0) * .2: 
                if r.random() < .5: g.set(x, y, z, B('iron_bars'))
                continue
            g.set(x, y, z, g.pick(CON) if abs(x) == 7 else B('yellow_concrete') if x == 0 and i // 3 % 2 else g.pick(ASPHALT)); 
            if y > 1: g.set(x, y - 1, z, B('smooth_stone') if r.random() < .85 else B('iron_bars'))
            if abs(x) == 7 and r.random() < .6: g.set(x, y + 1, z, g.pick(CON))
    for x in range(-6, 7):                                     # snapped rebar on the north side
        for k in range(r.randint(0, 3)): g.set(x, H - 1, -8 + k, B('iron_bars'))
        if g.noise(x, 9, 0, 2) > .45: g.set(x, H, -8, B('light_gray_concrete')); g.set(x, H - 1, -8, B('smooth_stone'))
    g.rubble(-3, 1, -5, 5, RUBBLE + [B('light_gray_concrete')] * 4, 4, .9); g.rubble(4, 1, -4, 4, RUBBLE + [B('light_gray_concrete')] * 4, 3, .9)
    # traffic: on the deck, over the edge, and crushed beneath
    def put(k, x, y, z, t): g.paste(k, x, y, z, t)
    bs = semi(5, 'red', 'light_gray', .25, length=14)
    put(car('white', .3, 1, 'wagon'), -4, H, 13, 0); put(car('blue', .5, 2), 3, H, 14, 2); put(car('red', .2, 3, 'pickup'), 4, H, -13, 0)
    b = bus(3, 'white', .35, 13); put(b, -3, H, -11, 0)       # the bus hangs over the gap
    put(car('black', .95, 4), 11, 0, -3, 1); put(car('yellow', .7, 5), -13, 0, 3, 3); put(car('white', .5, 6, 'van'), 22, 0, 3, 3); put(humvee(5, True, .3), -23, 0, -3, 1)
    # shelter under the south span
    x0 = -6
    for x in range(-7, 8):
        for y in range(1, H - 3):
            if g.noise(x, y, 14, 3) > .22 and not (x in (2, 3) and y < 3): g.set(x, y, 13, r.choice([B('spruce_planks'), B('spruce_planks'), B('waxed_weathered_cut_copper'), B('light_gray_concrete'), B('brown_terracotta')]))
    g.fill(-6, 0, 14, 6, 0, 17, [B('packed_mud'), B('spruce_planks'), B('coarse_dirt')])
    g.bed(-5, 1, 15, 'south', 'red'); g.bed(-3, 1, 15, 'south', 'gray'); g.set(0, 1, 15, B('campfire', lit='false', signal_fire='false', facing='north', waterlogged='false')); g.crate(5, 1, 16, 'food'); g.crate(-6, 1, 14, 'utility'); g.barrel(6, 1, 15); g.set(6, 1, 14, B('crafting_table'))
    for x, y, c in ((-4, 4, 'red'), (-3, 4, 'red'), (-2, 5, 'red'), (0, 4, 'red'), (1, 5, 'red'), (1, 4, 'red'), (4, 4, 'red')): g.set(x, y, 13, B(c + '_concrete')) if not is_air(g.get(x, y, 13)) else None
    # road signs on the deck edge and a gantry board for the lower road
    for z in (-24, 24):
        s = 1 if z > 0 else -1; g.fill(9, 1, z, 9, 6, z, B('andesite_wall'))
    g.fill(-34, 8, 10, -10, 14, 10, B('green_concrete')); g.text(-33, 9, 10, 'EXIT 9', B('white_concrete')); g.fill(-31, 1, 10, -31, 8, 10, B('polished_andesite')); g.fill(-14, 1, 10, -14, 8, 10, B('polished_andesite'))
    # barricade the army left on top
    for x in range(-5, 6):
        if r.random() < .85: g.set(x, H + 1, 16, B('mud_bricks')); g.slab(x, H + 2, 16, 'mud_brick') if r.random() < .6 else None
    g.set(0, H + 1, 16, AIR); g.set(0, H + 2, 16, AIR); g.set(1, H + 1, 16, AIR); g.set(1, H + 2, 16, AIR)
    g.crate(-5, H + 1, 17, 'weapons'); g.crate(5, H + 1, -16, 'weapons'); g.crate(-3, H + 2, -13, 'food'); g.crate(8, 1, -6, 'medical')
    lamp_post(g, 9, -34, 'west', 7); lamp_post(g, -9, 36, 'east', 7, broken=True); lamp_post(g, 28, 8, 'north', 8)
    for x, z in ((14, 20), (-16, -22), (20, -30), (-18, 34)): g.set(x, 0, z, B('dirt')); g.tree(x, 1, z, r.randint(5, 7), dead=r.random() < .4)
    g.vines(.55, 5, .5, skip=('green_concrete', 'white_concrete', 'yellow_concrete'), length=9); g.shrub(-11, 1, 14, 2); g.shrub(12, 1, -13, 2); g.grow(.28)
    g.sleepers((-30, 1, -9, 30, 1, 9), 12, (('walker', 7), ('runner', 1), ('bloater', 1))); g.sleepers((-6, H + 1, 9, 6, H + 1, 17), 3); g.sleepers((-6, H + 1, -17, 6, H + 1, -9), 3); g.sleepers((-25, 1, -44, 25, 1, 44), 5)
    return g.finish()


@site(11, 'small', 'Roadside diner')
def diner():
    """Coffee is still on the counter. The cook barred the kitchen from the inside, and it held."""
    g = Kit('diner', 211); r = g.rng
    g.pave(-19, -13, 19, 17, [B('light_gray_concrete')] * 8 + [B('smooth_stone')], WALK_WORN, edge=.8, s=5, cut=.68, crack=.03); g.pave(-22, 14, 22, 21, ASPHALT, ASPHALT_WORN, s=5, cut=.7, crack=.03); lane_marks(g, -21, 21, 18, color='yellow', dash=(4, 3))
    ST, RD, TQ = B('smooth_quartz'), B('red_concrete'), B('cyan_concrete')
    x0, x1, z0, z1 = -13, 11, -8, 3
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1): g.set(x, 0, z, B('black_concrete') if (x + z) % 2 else B('white_concrete'))
    g.walls(x0, 1, z0, x1, 5, z1, B('light_gray_concrete')); g.fill(x0 + 1, 1, z0 + 1, x1 - 1, 5, z1 - 1, AIR)
    g.walls(x0, 1, z0, x1, 1, z1, TQ); g.walls(x0, 5, z0, x1, 5, z1, RD); g.fill(x0, 6, z0, x1, 6, z1, ST); g.walls(x0 - 1, 6, z0 - 1, x1 + 1, 6, z1 + 1, B('smooth_quartz_slab', type='top')); 
    for x in range(x0 + 1, x1): g.set(x, 7, z1, B('smooth_quartz_slab', type='bottom')); g.set(x, 7, z0, B('smooth_quartz_slab', type='bottom'))
    for x in (x0, x1):                                         # rounded chrome ends
        for z in (z0, z1): g.fill(x, 1, z, x, 6, z, AIR); g.set(x + (1 if x < 0 else -1), 1, z, TQ)
    for x in range(x0 + 1, x1):
        for y in (2, 3, 4): g.set(x, y, z1, B('polished_andesite') if (x - x0) % 5 == 0 else B('glass_pane') if r.random() < .55 else AIR)
    for z in range(z0 + 1, z1):
        for y in (2, 3, 4): g.set(x0, y, z, B('glass_pane') if r.random() < .6 and z > -4 else AIR if z > -4 else B('light_gray_concrete')); g.set(x1, y, z, B('glass_pane') if r.random() < .6 and z > -4 else B('light_gray_concrete') if z <= -4 else AIR)
    g.door(-1, 1, z1, 'north', 'iron_door', True); g.set(-1, 3, z1, B('light_gray_concrete')); g.set(0, 1, z1, AIR); g.set(0, 2, z1, AIR); g.set(0, 3, z1, B('light_gray_concrete')); g.fill(-2, 1, z1, -2, 4, z1, RD); g.fill(1, 1, z1, 1, 4, z1, RD)
    for x in (-11, -7, 4, 8):                                  # booths by the window
        g.stair(x - 1, 1, 2, 'mangrove', 'west'); g.stair(x - 1, 1, 1, 'mangrove', 'west'); g.stair(x + 1, 1, 2, 'mangrove', 'east'); g.stair(x + 1, 1, 1, 'mangrove', 'east'); g.set(x, 1, 2, B('smooth_quartz_slab', type='top')); g.set(x, 1, 1, B('smooth_quartz_slab', type='top')) if r.random() < .8 else None
    for x in range(-11, 8):                                    # counter with stools
        g.set(x, 1, -2, RD if x % 2 else ST); g.set(x, 2, -2, B('smooth_quartz_slab', type='bottom')) if r.random() < .9 else None
        if x % 2 and r.random() < .85: g.set(x, 1, 0, B('mangrove_slab', type='bottom'))
    g.set(3, 2, -2, B('brewing_stand', has_bottle_0='false', has_bottle_1='true', has_bottle_2='false')); g.set(8, 1, -2, AIR); g.set(-4, 2, -2, B('flower_pot')); g.set(-8, 2, -2, B('potted_dead_bush'))
    g.fill(x0 + 1, 1, -4, x1 - 1, 5, -4, B('white_concrete')); g.fill(-6, 2, -4, -1, 3, -4, AIR); g.set(-6, 2, -4, B('iron_bars')); g.set(-5, 2, -4, B('iron_bars')); g.door(6, 1, -4, 'north', 'spruce_door', False)
    for x in range(-10, -5): g.set(x, 3, -3, B('smooth_stone_slab', type='top'))
    for x, b in ((-11, B('smooth_stone')), (-10, B('smoker', facing='south', lit='false')), (-9, B('smoker', facing='south', lit='false')), (-8, B('smooth_stone')), (-7, B('water_cauldron', level='1')), (-6, B('smooth_stone')), (-3, B('blast_furnace', facing='south', lit='false'))): g.set(x, 1, z0 + 1, b)
    g.fill(-11, 4, z0 + 1, -7, 4, z0 + 1, B('iron_block')); g.fill(3, 1, z0 + 1, 3, 4, -5, B('white_concrete')); g.set(3, 1, -6, AIR); g.set(3, 2, -6, AIR)
    g.crate(-1, 1, z0 + 1, 'food'); g.crate(9, 1, -7, 'food'); g.bed(7, 1, -7, 'west', 'red'); g.crate(4, 1, -5, 'weapons')
    g.set(-12, 1, -3, B('jukebox', has_record='false')); g.set(-12, 2, -3, B('ochre_froglight', axis='y'))
    for x in range(-9, 10, 6): g.set(x, 5, -1, B('redstone_lamp', lit='false'))
    # big roof sign on a frame
    for x in (-9, 7): g.fill(x, 7, 1, x, 9, 1, B('andesite_wall'))
    g.fill(-12, 9, 2, 10, 15, 2, TQ); g.text(-11 + 1, 10, 2, 'DINER', B('white_concrete')); g.fill(-12, 9, 2, 10, 9, 2, RD); g.fill(-12, 15, 2, 10, 15, 2, RD)
    for x in range(-12, 11, 2): g.set(x, 16, 2, B('redstone_lamp', lit='false'))
    g.blast(11, 16, 2, 1.6); ac_unit(g, 3, 7, -6, 2, 2)
    # arrow sign by the road, cars, bins, outdoor tables
    g.fill(17, 1, 11, 17, 9, 11, B('andesite_wall')); g.fill(14, 10, 11, 20, 13, 11, RD); g.fill(15, 11, 11, 19, 12, 11, B('yellow_concrete')); g.set(13, 11, 11, RD); g.set(13, 12, 11, RD)
    g.sign(-3, 3, 4, 'south', ['OPEN 24 HRS', '(crossed out)', 'NOT ANYMORE']); g.paste(car('red', .1, 2, 'pickup'), -9, 0, 9, 2); g.paste(car('white', .55, 3), -3, 0, 10, 2); g.paste(car('black', .9, 4), 9, 0, 9, 0); g.paste(car('orange', .3, 5, 'wagon'), 4, 0, 18, 1)
    g.fill(14, 1, -7, 16, 2, -6, B('green_concrete')); g.fill(14, 3, -7, 16, 3, -6, B('polished_blackstone_slab', type='bottom')); g.set(14, 1, -4, B('black_wool')); g.set(15, 1, -4, B('black_wool')); g.crate(16, 1, -3, 'utility')
    for x in (-17, -14): g.set(x, 1, 6, B('spruce_fence')); g.set(x, 2, 6, B('spruce_pressure_plate', powered='false'))
    lamp_post(g, -18, 12, 'south', 6); g.shrub(17, 1, -10, 2); g.shrub(-17, 1, -10, 1)
    g.vines(.5, 5, .56, skip=('cyan_concrete', 'white_concrete', 'red_concrete', 'yellow_concrete', 'redstone_lamp')); g.webs((x0 + 1, 1, z0 + 1, x1 - 1, 5, z1 - 1), .5); g.grow(.25)
    g.sleepers((x0 + 1, 1, -3, x1 - 1, 1, 2), 5, indoor=True); g.sleepers((-18, 1, 4, 18, 1, 20), 6)
    return g.finish()
