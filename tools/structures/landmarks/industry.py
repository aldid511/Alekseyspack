"""Industry and transport."""
import math
from kit import AIR, B, DIRS, Kit, is_air, is_full, bid
from parts import *
import puzzles
from . import site


def boxcar(seed, color, L=13, open_=True):
    """Goods wagon, 5 wide, along z."""
    g = Kit('boxcar', seed); C = [B(color)] * 7 + [B('brown_terracotta')]
    for z in range(L):
        for x in range(-2, 3):
            g.set(x, 2, z, B('polished_blackstone_slab', type='top') if abs(x) == 2 else B('spruce_planks'))
            for y in range(3, 7):
                if abs(x) == 2 or z in (0, L - 1): g.set(x, y, z, B('stripped_dark_oak_log', axis='y') if (z % 4 == 0 and abs(x) == 2) else g.pick(C))
                else: g.set(x, y, z, AIR)
            g.set(x, 7, z, B('polished_blackstone_slab', type='bottom') if abs(x) == 2 else B('polished_andesite_slab', type='bottom'))
    for z in (1, 2, L - 3, L - 2):
        for x in (-2, 2): g.set(x, 1, z, B('black_concrete'))
        for x in (-1, 0, 1): g.set(x, 1, z, B('polished_blackstone_wall')) if z in (1, L - 2) else None
    m = L // 2
    for z in (m - 1, m, m + 1):
        for y in (3, 4, 5):
            g.set(2, y, z, AIR) if open_ else None
            g.set(-2, y, z, AIR) if open_ and g.rng.random() < .2 else None
    g.set(0, 2, -1, B('polished_blackstone')); g.set(0, 2, L, B('polished_blackstone'))
    return shift(g, 0, 0, -(L // 2))


def tankcar(seed, color='black_concrete', L=13):
    g = Kit('tankcar', seed)
    for z in range(L):
        for x in range(-2, 3):
            g.set(x, 2, z, B('polished_blackstone_slab', type='top'))
            if 0 < z < L - 1:
                for y in range(3, 7):
                    e = (abs(x) == 2) + (y in (3, 6))
                    if e < 2: g.set(x, y, z, B(color) if e or z in (1, L - 2) else AIR)
    for z in (1, 2, L - 3, L - 2):
        for x in (-2, 2): g.set(x, 1, z, B('black_concrete'))
    for z in range(5, 8): g.set(0, 7, z, B('polished_blackstone_slab', type='bottom'))
    for x in (-2, 2):
        for z in range(4, 9): g.set(x, 5, z, B('yellow_concrete')) if color.startswith('black') else None
    return shift(g, 0, 0, -(L // 2))


def loco(seed=1, L=19):
    """Diesel locomotive, 5 wide, cab near the south end."""
    g = Kit('loco', seed); BL, YE = B('blue_concrete'), B('yellow_concrete')
    for z in range(L):
        for x in range(-2, 3):
            g.set(x, 2, z, B('polished_blackstone'))
            hood = 1 <= z < L - 7
            if hood and abs(x) < 2:
                for y in (3, 4, 5): g.set(x, y, z, (YE if y == 4 else BL) if y != 5 or z % 5 else B('iron_block'))
                g.set(x, 6, z, B('polished_blackstone_slab', type='bottom'))
            if hood and abs(x) == 2: g.set(x, 3, z, B('iron_bars'))
            if L - 7 <= z < L - 2:
                e = abs(x) == 2 or z in (L - 7, L - 3)
                for y in (3, 4, 5, 6): g.set(x, y, z, (YE if y == 4 else B('gray_stained_glass') if y == 5 and (z in (L - 5, L - 4) or z == L - 3) else BL) if e else AIR)
                g.set(x, 7, z, B('polished_blackstone_slab', type='bottom'))
            if z >= L - 2 and abs(x) < 2:
                g.set(x, 3, z, YE); g.set(x, 4, z, BL) if z == L - 2 else g.set(x, 4, z, B('polished_deepslate_slab', type='bottom'))
    for z in (1, 2, 3, L - 5, L - 4, L - 3):
        for x in (-2, 2): g.set(x, 1, z, B('black_concrete'))
    for z in range(6, 12):
        for x in (-2, -1, 0, 1, 2): g.set(x, 1, z, B('gray_concrete'))
    for z in (3, 8): g.set(0, 6, z, B('iron_trapdoor', facing='north', half='bottom', open='false', powered='false', waterlogged='false'))
    g.set(0, 6, 6, B('polished_blackstone_wall')); g.set(-2, 3, L - 5, AIR); g.set(-2, 4, L - 5, AIR)
    for x in (-1, 1): door_button(g, x, 3, L, 'south', 'birch')
    for x in range(-2, 3): g.stair(x, 1, L - 1, 'polished_blackstone', 'north', 'top')
    g.stair(0, 3, L - 5, 'dark_oak', 'north')
    return shift(g, 0, 0, -(L // 2))


def tipped(k, deg=1):
    """Lays a vehicle on its side (turned a quarter around z)."""
    out = Kit(k.name + '_side', 1); out.rng = k.rng
    for (x, y, z), b in k.cells.items():
        d = dict(b[1]); n = bid(b)
        if n.endswith('_slab'): b = B('polished_blackstone' if 'blackstone' in n else 'polished_andesite' if 'andesite' in n else 'smooth_stone')
        elif 'trapdoor' in n or 'button' in n or 'stairs' in n or n.endswith('_wall') or n == 'iron_bars': continue
        elif d.get('axis') == 'y': b = B(n, axis='x')
        out.set(y - 4, x + 3, z, b)
    return out


@site(9, 'large', 'Derailed freight train', 'any')
def train_wreck():
    """Someone built a wall of cars on the line. The driver did not brake."""
    g = Kit('train_wreck', 101); r = g.rng
    X0, X1 = -46, 46
    for x in range(X0, X1 + 1):                              # low ballast bank with one track along x
        for z in range(-8, 9):
            e = abs(z) + (g.noise(x, 0, z, 4) - .5) * 3
            if e < 7: g.set(x, 0, z, B('gravel') if e < 4.5 else g.pick([B('coarse_dirt'), B('gravel'), B('grass_block')]))
        torn = -6 < x < 34
        for z in range(-2, 3):
            if x % 2 == 0 and not (torn and r.random() < .6): g.set(x, 0, z, B('dark_oak_planks'))
        if not (torn and r.random() < .75): g.set(x, 1, 0, B('rail', shape='east_west', waterlogged='false'))
    for x in range(-12, 40):                                 # ploughed ground where the cars slid
        for z in range(-20, 21):
            if abs(z) > 5 and math.hypot((x - 14) / 26, z / 18) + (g.noise(x, 0, z, 5) - .5) * .5 < 1: g.set(x, 0, z, g.pick([B('coarse_dirt')] * 3 + [B('dirt')]) if g.noise(x, 3, z, 5) > .42 else B('grass_block'))
    # tail of the train still on the rails (west)
    g.paste(boxcar(1, 'red_terracotta'), -38, 0, 0, 3); g.paste(tankcar(2), -23, 0, 0, 3)
    # the jackknife
    g.paste(boxcar(3, 'cyan_terracotta'), -10, 0, 3, 0); g.paste(boxcar(4, 'orange_terracotta'), -3, 0, -7, 0); g.paste(tipped(boxcar(5, 'light_gray_concrete')), 6, 0, 9, 1)
    tk = tankcar(6, 'white_concrete'); tk.swap('white_concrete', [B('brown_terracotta'), B('light_gray_concrete')], .6, s=3, cut=.6); g.paste(tipped(tk), 9, 0, -9, 0)
    fl = Kit('flat', 7)                                      # flat car that spilled its load of pipes
    for z in range(-6, 7):
        for x in range(-2, 3): fl.set(x, 2, z, B('spruce_planks'))
        for x in (-2, 2): fl.set(x, 1, z, B('black_concrete')) if abs(z) in (4, 5) else None
    g.paste(fl, 19, 0, 5, 1)
    for i, (x, z, a) in enumerate([(16, 10, 'x'), (18, 12, 'x'), (22, 9, 'x'), (14, 13, 'x'), (24, 12, 'z'), (27, 9, 'z')]):
        for k in range(7): g.set(x + (k if a == 'x' else 0), 1, z + (k if a == 'z' else 0), B('basalt', axis=a))
    # locomotive nose down off the bank, on its smashed barricade
    g.paste(loco(), 30, -1, -6, 3)
    for i, (x, z) in enumerate([(43, -10), (44, -4), (42, 1), (37, 3)]): g.paste(car(['white', 'red', 'gray', 'black'][i], .85, 30 + i), x, 0, z, i)
    g.rubble(41, 1, -6, 4, [B('iron_block'), B('gray_concrete'), B('polished_deepslate'), B('gravel')], 2, .6)
    # fire around the engine and the white tank
    for cx, cz, R in ((33, -7, 9), (9, -9, 6)):
        for x in range(cx - R, cx + R + 1):
            for z in range(cz - R, cz + R + 1):
                if math.hypot(x - cx, z - cz) + (g.noise(x, 0, z, 3) - .5) * 5 < R - 2 and is_full(g.get(x, 0, z)) and not is_air(g.get(x, 0, z)): g.set(x, 0, z, g.pick([B('black_concrete_powder')] * 2 + [B('gray_concrete_powder'), B('soul_soil'), B('coal_block')]))
    g.swap(['blue_concrete', 'yellow_concrete'], [B('gray_concrete_powder'), B('black_concrete')], .8, (28, 0, -12, 46, 9, 0), 5, .62)
    for x, z in ((38, -9), (12, -6)): g.set(x, 0, z, B('magma_block')); g.set(x, 1, z, B('campfire', lit='true', signal_fire='true', facing='north', waterlogged='false'))
    # loot: army freight in the wagons
    g.crate(-42, 3, 0, 'food'); g.crate(-34, 3, 1, 'utility'); g.crate(-10, 3, 7, 'weapons'); g.crate(-11, 3, -1, 'weapons'); g.crate(-3, 3, -11, 'medical'); g.crate(33, 2, -6, 'utility'); g.crate(4, 1, 5, 'weapons')
    for x, y, z in ((-37, 3, 1), (-36, 3, 1), (-37, 4, 1), (-9, 3, 5), (-2, 3, -9), (-2, 3, -10), (-4, 3, -11)): g.barrel(x, y, z)
    g.set(0, 1, -7, B('barrel', facing='up', open='false')); g.set(-7, 1, 3, B('barrel', facing='up', open='false')); g.set(-38, 1, -3, B('spruce_planks'))
    pallets(g, -14, 9, 2); pallets(g, 1, 14, 2)
    # a small camp that used the wagons as walls
    g.paste(army_tent(6, 3, 'brown', torn=.2), -19, 0, 7, 2); g.set(-15, 1, 7, B('campfire', lit='false', signal_fire='false', facing='north', waterlogged='false')); g.set(-13, 1, 6, B('skeleton_skull', rotation='2'))
    for x, z in ((-28, 9), (22, -16), (0, 17)): g.set(x, 0, z, B('dirt')); g.tree(x, 1, z, 6, dead=x == 22)
    g.vines(.4, 4, .6); g.grow(.3)
    g.sleepers((-44, 1, -8, 44, 1, 16), 18, (('walker', 7), ('runner', 1), ('bloater', 1))); g.sleepers((-43, 3, -1, 0, 3, 8), 4, indoor=True)
    # up stacked crates onto the wagon roofs, across the jackknife, to a container left hanging off the last one
    puzzles.route(g, [(-16, 2, 14, 'red_concrete'), (-16, 3, 11, 'blue_concrete'), (-16, 4, 8, 'red_concrete'), (-14, 5, 7, 'orange_concrete'), (-14, 6, 10, 'green_concrete'), (-14, 7, 13, 'blue_concrete'),
                      (-12, 8, 13, 'polished_andesite'), (-10, 8, 11, 'polished_andesite'), (-10, 8, 8, None), (-10, 8, 5, None), (-8, 8, 5, None),
                      (-5, 8, 5, 'polished_andesite'), (-3, 8, 3, 'polished_andesite'), (-3, 8, 0, 'polished_andesite'), (-3, 8, -3, None), (-1, 8, -4, None), (2, 9, -4, 'red_concrete')],
                  (2, -6, 4, -4), 'military_crate', (2, -6), ledge_block='red_concrete')
    for x in (2, 4):
        for z in (-6, -4):
            for y in range(1, 8): g.set(x, y, z, B('blue_concrete'))
    return g.finish()


@site(10, 'large', 'Distribution warehouse')
def warehouse():
    """Racks to the ceiling and most of it picked clean. A crew was still loading the last lorry when the lights went."""
    g = Kit('warehouse', 161); r = g.rng
    g.pave(-30, -24, 30, 28, [B('light_gray_concrete')] * 8 + [B('smooth_stone')] * 2, WALK_WORN, edge=.8, s=6, cut=.7, crack=.03)
    x0, x1, z0, z1, H = -24, 24, -20, 8, 13
    BL, WH = B('blue_concrete'), B('white_concrete')
    F = [B('smooth_stone')] * 5 + [B('light_gray_concrete')]
    g.fill(x0, 0, z0, x1, 1, z1, F); g.walls(x0, 1, z0, x1, 3, z1, [B('gray_concrete')]); g.fill(x0 + 1, 2, z0 + 1, x1 - 1, H + 3, z1 - 1, AIR)
    for x in range(x0, x1 + 1):                                # ribbed metal cladding
        for z in range(z0, z1 + 1):
            if x in (x0, x1) or z in (z0, z1):
                for y in range(4, H + 1): g.set(x, y, z, BL if y in (H - 1, H - 2) else B('light_gray_concrete') if (x + z) % 3 else B('smooth_stone'))
    for x in range(x0, x1 + 1):                                # sawtooth roof with skylights
        k = (x - x0) % 12
        for z in range(z0, z1 + 1):
            y = H + 1 + k // 3
            if (x - x0) // 12 > 3: y = H + 1
            edge = z in (z0, z1)
            for yy in range(H + 1, y): (g.set(x, yy, z, B('light_gray_concrete')) if edge else None)
            g.set(x, y, z, B('gray_concrete') if k % 3 != 2 or edge else B('gray_concrete'))
            if k == 11 or (x == x1):
                for yy in range(H + 1, y): g.set(x, yy, z, B('light_blue_stained_glass') if not edge and z % 4 and r.random() < .75 else B('light_gray_concrete') if edge or z % 4 == 0 else AIR)
    for x in range(x0 + 12, x1, 12):                           # columns
        for z in range(z0 + 7, z1 - 2, 8): g.fill(x, 2, z, x, H, z, B('polished_deepslate')); g.fill(x, 2, z, x, 3, z, B('yellow_concrete'))
    # docks on the south side: five doors with a sill, two trailers backed in
    for i, x in enumerate(range(-21, 5, 6)):
        g.fill(x, 2, z1, x + 3, 5, z1, AIR); st = i in (1, 3)
        if not st: g.fill(x, 3 if i != 4 else 5, z1, x + 3, 5, z1, B('white_concrete'))
        if i == 0: g.fill(x, 2, z1, x + 3, 5, z1, WH)
        g.fill(x, 1, z1 + 1, x + 3, 1, z1 + 1, B('black_concrete')); 
        for s in (x - 1, x + 4): g.fill(s, 1, z1, s, 6, z1, B('yellow_concrete')); g.set(s, 1, z1 + 1, B('yellow_concrete'))
        g.fill(x - 1, 6, z1, x + 4, 6, z1, B('yellow_concrete')); g.set(x + 1, 7, z1, B('black_concrete')); 
    g.paste(semi(2, 'orange', 'white', .12), -14, 0, 20, 0); g.paste(semi(3, 'green', 'light_gray', .35), -2, 0, 20, 0)
    g.crate(-13, 3, 32, 'food')
    # sign and customer door
    g.fill(4, 8, z1 + 1, 24, 14, z1 + 1, BL); g.text(5, 9, z1 + 1, 'CARGO', WH)
    for x in (13, 14): g.fill(x, 1, z1, x, 3, z1, AIR); g.set(x, 0, z1, B('smooth_stone')); g.stair(x, 1, z1 - 1, 'polished_andesite', 'north') 
    for x in (13, 14): g.fill(x, 2, z1 - 1, x, 4, z1 - 1, AIR); g.fill(x, 2, z1, x, 4, z1, AIR)
    # racks: rows along z, four levels
    goods = [B('barrel', facing='up', open='false')] * 4 + [B('brown_wool'), B('white_wool'), B('light_gray_wool'), B('hay_block', axis='y'), B('black_wool'), B('brown_terracotta'), B('birch_planks')]
    for x in range(-21, 9, 5):
        for z in range(z0 + 2, 1):
            for y in range(2, 12):
                post = (z - z0 - 2) % 5 == 0
                for a in (0, 1):
                    if post: g.set(x + a, y, z, B('orange_terracotta' if (z // 5) % 2 else 'blue_terracotta') if y < 11 else AIR) if a == 0 or True else None
                    elif y in (4, 7, 10): g.set(x + a, y, z, B('smooth_stone_slab', type='top'))
                    elif y in (2, 5, 8) and r.random() < .42: 
                        m = g.pick(goods); g.set(x + a, y, z, m)
                        if r.random() < .4: g.set(x + a, y + 1, z, m)
    for x, y, z, k in ((-16, 5, -14, 'food'), (-11, 5, -9, 'utility'), (-6, 8, -13, 'utility'), (5, 5, -13, 'food'), (-21, 2, 4, 'utility'), (-1, 8, -9, 'medical')): 
        g.set(x, y + 1, z, AIR); g.crate(x, y, z, k)
    # one rack went over and took the next with it
    g.fill(-11, 2, -7, -10, 12, 0, AIR); 
    for i in range(7):
        for z in range(-7, 0):
            if g.noise(i, 0, z, 2) > .3: g.set(-10 + i // 1 - 3, 2 + max(0, 3 - i // 2) - 0, z, g.pick([B('smooth_stone_slab', type='bottom'), B('barrel', facing='east', open='true'), B('brown_wool'), B('orange_terracotta')])) if i < 5 else None
    g.rubble(-8, 2, -3, 3, [B('barrel', facing='north', open='true'), B('brown_wool'), B('birch_planks'), B('white_wool')], 2, .7)
    for x, z in ((-16, -10), (4, -14), (-1, -3)):                # pallets used as ladders up the racks
        for y in range(2, 9): g.set(x + 2, y, z, B('scaffolding', distance='0', bottom='false', waterlogged='false'))
    # offices on a mezzanine (east), with the crew's hideout above
    g.walls(12, 2, z0 + 1, x1 - 1, 5, -8, WH); g.fill(13, 2, z0 + 2, x1 - 2, 5, -9, AIR); g.fill(12, 6, z0 + 1, x1 - 1, 6, -8, B('smooth_stone')); g.door(17, 2, -8, 'north', 'spruce_door', True)
    for x in (13, 14, 20, 21): g.set(x, 3, -8, B('glass_pane')); g.set(x, 4, -8, B('glass_pane'))
    for x, z in ((14, -16), (18, -16), (14, -12), (20, -12)): desk(g, x, 2, z, 'south')
    g.crate(22, 2, -18, 'medical')
    for x in range(12, x1): g.set(x, 7, -8, B('iron_bars')) if x not in (22, 21) else None
    for z in range(z0 + 1, -8): g.set(12, 7, z, B('iron_bars'))
    for i in range(5): 
        for x in (21, 22): g.stair(x, 2 + i, -3 - i, 'polished_andesite', 'north'); g.set(x, 1 + i, -3 - i, B('smooth_stone')) if i else None
    g.bed(14, 7, -17, 'north', 'red'); g.bed(16, 7, -17, 'north', 'green'); g.bed(18, 7, -17, 'north', 'gray'); g.crate(23, 7, -19, 'weapons'); g.crate(13, 7, -10, 'food'); g.set(17, 7, -13, B('campfire', lit='false', signal_fire='false', facing='north', waterlogged='false')); g.set(20, 7, -14, B('crafting_table')); g.set(21, 7, -14, B('smoker', facing='south', lit='false'))
    # forklift, loose pallets, packing line
    fk = Kit('fork', 2)
    for z in (0, 1, 2):
        for x in (0, 1): fk.set(x, 1, z, B('yellow_concrete') if z else B('black_concrete')); fk.set(x, 4, z, B('polished_blackstone_slab', type='bottom')) if z < 2 else None
    fk.stair(0, 2, 1, 'dark_oak', 'north'); 
    for x in (0, 1): fk.set(x, 2, 0, B('yellow_concrete')); fk.set(x, 3, 0, B('iron_bars')); fk.fill(x, 1, 3, x, 4, 3, B('iron_bars')); fk.set(x, 1, 4, B('polished_blackstone_slab', type='bottom')); fk.set(x, 1, 5, B('polished_blackstone_slab', type='bottom'))
    g.paste(fk, 10, 1, 0, 0); g.paste(fk, -18, 1, 3, 3); pallets(g, 14, 3, 3, y=2); pallets(g, -8, 4, 2, y=2)
    # crane beam, lamps, roof hole over the west end
    for z in range(z0 + 1, z1): g.set(-3, H, z, B('yellow_concrete'))
    for x in range(-18, 22, 9):
        for z in (-14, -4): g.set(x, H, z, B('chain', axis='y')); g.set(x, H - 1, z, B('redstone_lamp', lit='false'))
    g.blast(-22, H + 1, 3, 6.5, keep=lambda x, y, z: y < 5); g.drop_floating(); g.rubble(-20, 2, 3, 3, [B('gray_concrete'), B('light_gray_concrete'), B('iron_block')], 2, .7)
    # outside: skip, tanks, fence, forklift ramp, gatehouse
    g.walls(26, 1, -14, 29, 2, -9, B('green_concrete')); g.fill(27, 1, -13, 28, 1, -10, [B('coarse_dirt'), B('brown_wool'), B('gravel')])
    pallets(g, 18, 12, 4); g.paste(car('white', .3, 5, 'van'), 24, 0, 20, 2); g.paste(car('blue', .5, 6), 14, 0, 22, 1); g.barrel(27, 1, 2); g.barrel(27, 1, 3); g.barrel(27, 2, 2)
    lamp_post(g, 8, 24, 'north', 8); lamp_post(g, -28, 14, 'east', 8)
    for z in range(9, 13): g.set(9, 0, z, B('smooth_stone'))
    g.swap(['light_gray_concrete', 'smooth_stone', 'blue_concrete'], [B('brown_terracotta'), B('orange_terracotta')], .5, (x0, 4, z0, x1, H + 4, z1), 3, .77)
    g.vines(.5, 6, .57, skip=('white_concrete',), length=9); g.webs((x0 + 1, 2, z0 + 1, x1 - 1, 6, z1 - 1), .12); g.grow(.25); g.shrub(-28, 1, -10, 2)
    g.sleepers((x0 + 1, 2, z0 + 1, x1 - 1, 2, z1 - 1), 16, (('walker', 8), ('runner', 1), ('bloater', 1))); g.sleepers((13, 7, -19, 23, 7, -9), 3); g.sleepers((-28, 1, 9, 28, 1, 27), 8)
    # up the racking: from the second shelf over barrels and post tops to a loft under the roof
    for x in (4, 5):
        for z in range(-18, -8): g.set(x, 10, z, AIR); g.set(x, 11, z, AIR)
    barrel = B('barrel', facing='up', open='false')
    puzzles.route(g, [(0, 8, -2, None), (0, 9, -4, barrel), (0, 10, -6, barrel), (0, 11, -8, None), (4, 11, -8, 'blue_terracotta'), (4, 11, -12, 'smooth_stone'), (4, 12, -15, 'spruce_planks')],
                  (4, -18, 5, -15), 'ammo_box', (4, -17), ledge_block='spruce_planks')
    for y in (12, 13): g.set(5, y, -18, B('chain', axis='y'))
    return g.finish()
