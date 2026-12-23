"""Industry and transport."""
import math
from kit import AIR, B, DIRS, Kit, is_air, is_full, bid
from parts import *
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
        if n.endswith('_slab'): b = B(n.replace('_slab', '') if False else 'polished_blackstone' if 'blackstone' in n else 'polished_andesite' if 'andesite' in n else 'smooth_stone')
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
            if x % 2 == 0 and not (torn and r.random() < .6): g.set(x, 0, z, B('stripped_dark_oak_log', axis='z') if False else B('dark_oak_planks'))
        if not (torn and r.random() < .75): g.set(x, 1, 0, B('rail', shape='east_west', waterlogged='false'))
    g.pave(-8, -22, 34, 22, YARD, SOIL, edge=1, s=6, cut=.5) if False else None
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
        for k in range(7): g.set(x + (k if a == 'x' else 0), 1, z + (k if a == 'z' else 0), B('quartz_pillar', axis=a) if False else B('stripped_pale_oak_log', axis=a) if False else B('basalt', axis=a))
    # locomotive nose down off the bank, on its smashed barricade
    g.paste(loco(), 30, -1, -6, 3)
    g.fill(34, 1, -8, 41, 1, -3, B('gravel'), only_air=True) if False else None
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
    pallets(g, -14, 9, 2); pallets(g, 1, 14, 2)
    # a small camp that used the wagons as walls
    g.paste(army_tent(6, 3, 'brown', torn=.2), -19, 0, 7, 2); g.set(-15, 1, 7, B('campfire', lit='false', signal_fire='false', facing='north', waterlogged='false')); g.set(-13, 1, 6, B('skeleton_skull', rotation='2'))
    for x, z in ((-28, 9), (22, -16), (0, 17)): g.set(x, 0, z, B('dirt')); g.tree(x, 1, z, 6, dead=x == 22)
    g.vines(.4, 4, .6); g.grow(.3)
    g.sleepers((-44, 1, -8, 44, 1, 16), 18, (('walker', 7), ('runner', 1), ('bloater', 1))); g.sleepers((-43, 3, -1, 0, 3, 8), 4, indoor=True)
    return g.finish()
