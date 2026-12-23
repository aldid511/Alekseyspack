"""Landmarks out in the country: towers, camps and farms."""
import math
from kit import AIR, B, DIRS, Kit, is_air, is_full, bid
from parts import *
from . import site

DIRT = [B('coarse_dirt')] * 3 + [B('dirt')] * 2 + [B('gravel')]


def dish(g, x, y, z, facing, r=2, mat=None):
    """Parabolic dish: a shallow bowl that faces one way."""
    dx, dz = DIRS[facing]; m = mat or B('white_concrete')
    for a in range(-r, r + 1):
        for b in range(-r, r + 1):
            d = math.hypot(a, b)
            if d > r + .3: continue
            out = 1 if d > r - .8 else 0
            p = (x + dx * out + (a if dz else 0), y + b, z + dz * out + (a if dx else 0))
            g.set(*p, m)
    g.set(x + dx, y, z + dz, B('lightning_rod', facing=facing, powered='false'))
    g.set(x - dx, y, z - dz, B('polished_deepslate'))


@site(8, 'small', 'Broadcast tower', 'any')
def radio_tower():
    """A lattice mast you can see for miles. Its red light still burns, because someone stayed to keep it on."""
    g = Kit('radio_tower', 51); r = g.rng
    g.pave(-15, -14, 15, 14, YARD, SOIL, edge=.9, s=6, cut=.55); g.pave(-3, 2, 3, 14, TRACK, TRACK_WORN, edge=.3)
    R, W = B('red_concrete'), B('white_concrete')
    half = lambda y: 5 if y <= 12 else 4 if y <= 22 else 3 if y <= 32 else 2 if y <= 42 else 1
    top = 52
    for a in (-5, 5):
        for c in (-5, 5): g.fill(a - 1, 0, c - 1, a + 1, 1, c + 1, B('smooth_stone')); g.set(a, 0, c, B('smooth_stone'))
    for y in range(1, top + 1):
        h = half(y); col = R if (y // 7) % 2 == 0 else W
        for a in (-h, h):
            for c in (-h, h): g.set(a, y, c, col)
        if h > 1:
            k = y % (2 * h)                      # crossed braces on every face
            for t in {k - h, h - k}:
                if abs(t) < h:
                    for q in ((t, -h), (t, h), (-h, t), (h, t)): g.set(q[0], y, q[1], B('iron_bars'))
        elif y % 3 == 0:
            for q in ((0, -1), (0, 1), (-1, 0), (1, 0)): g.set(q[0], y, q[1], B('iron_bars'))
        if half(y + 1) != h or y % (2 * h) == 0 and h > 1:
            for t in range(-h + 1, h):
                for q in ((t, -h), (t, h), (-h, t), (h, t)): g.set(q[0], y, q[1], B('iron_bars'))
        g.set(0, y, 0, B('light_gray_concrete')); g.set(0, y, 1, B('ladder', facing='south')) if y < top else None
    for y in (12, 22, 32, 42):                  # platforms, with a hatch by the ladder
        h = half(y)
        for a in range(-h, h + 1):
            for c in range(-h, h + 1):
                if (a, c) in ((0, 0), (0, 1)) or abs(a) == h and abs(c) == h: continue
                if r.random() < (.93 if y < 40 else .85): g.set(a, y, c, B('smooth_stone_slab', type='top'))
                if max(abs(a), abs(c)) == h and y != 42: g.set(a, y + 1, c, B('iron_bars'))
        g.set(0, y + 1, 1, B('ladder', facing='south'))
    # last signal: beacon and aerials
    g.set(0, top + 1, 0, B('glowstone')); g.set(0, top + 2, 0, B('red_stained_glass'))
    for d, (a, c) in DIRS.items(): g.set(a, top + 1, c, B('red_stained_glass'))
    for i in range(3, 9): g.set(0, top + i, 0, B('iron_bars'))
    g.set(0, top + 9, 0, B('lightning_rod', facing='up', powered='false'))
    dish(g, 0, 17, -5, 'north', 3); dish(g, 5, 25, 0, 'east', 2); dish(g, -4, 28, 0, 'west', 2, B('light_gray_concrete')); dish(g, 0, 36, 3, 'south', 2); dish(g, -3, 38, 0, 'west', 1)
    # nest on the first platform
    g.bed(-3, 13, -3, 'east', 'blue'); g.crate(3, 13, -3, 'food'); g.set(-3, 13, 2, B('crafting_table')); g.barrel(3, 13, -2)
    for a in range(-4, 1):
        for c in range(-4, 0): g.set(a, 16, c, B('blue_wool')) if g.noise(a, 0, c, 2) > .25 else None
    g.crate(2, 33, 2, 'weapons'); g.crate(1, 43, -1, 'weapons'); g.set(-2, 33, -2, B('skeleton_skull', rotation='6'))
    # equipment hut
    x0, z0, x1, z1 = 7, -11, 14, -4
    g.fill(x0, 0, z0, x1, 0, z1, B('smooth_stone')); g.walls(x0, 1, z0, x1, 4, z1, CONC); g.fill(x0 + 1, 1, z0 + 1, x1 - 1, 4, z1 - 1, AIR)
    g.fill(x0 - 1, 5, z0 - 1, x1 + 1, 5, z1 + 1, B('smooth_stone_slab', type='bottom')); g.door(9, 1, z1, 'north', 'iron_door', True); g.set(12, 3, z1, B('iron_bars')); g.set(12, 2, z1, B('iron_bars'))
    for x in range(8, 14):
        g.set(x, 1, -10, B('polished_deepslate') if x % 2 else B('blast_furnace', facing='south', lit='false')); g.set(x, 2, -10, g.pick([B('observer', facing='north', powered='false'), B('note_block'), B('jukebox', has_record='false')])); g.set(x, 3, -10, B('iron_trapdoor', facing='south', half='bottom', open='true', powered='false', waterlogged='false'))
    g.stair(10, 1, -8, 'dark_oak', 'south'); g.set(13, 1, -5, B('cauldron')); g.bed(13, 1, -7, 'south', 'red'); g.crate(8, 1, -8, 'utility'); g.set(10, 4, -7, B('lantern', hanging='true'))
    g.sign(8, 3, -3, 'south', ['STILL ON AIR', '7 PM', 'EVERY NIGHT'])
    g.fill(11, 6, -9, 12, 6, -8, B('iron_block')); generator(g, 9, 0); generator(g, 12, 0, color='orange')
    for x, z in ((8, 4), (9, 4), (8, 5)): g.set(x, 1, z, B('red_concrete'))
    pts = line(-14, -13, 14, -13) + line(14, -12, 14, 12) + line(-14, -12, -14, 12) + line(-14, 13, -4, 13) + line(4, 13, 14, 13)
    chainlink(g, pts, broken=.1)
    g.paste(car('white', .15, 4, 'pickup'), -9, 0, 7, 1); g.paste(tank_block(), -10, 0, -8)
    g.vines(.35, 4, .62, skip=('red_concrete', 'white_concrete')); g.grow(.28)
    g.sleepers((-13, 1, -12, 13, 1, 12), 9)
    return g.finish()


def tank_block():
    """Horizontal fuel tank on cradles, 4 wide 9 long along x."""
    g = Kit('fuel', 3)
    for x in range(-4, 5):
        for a in range(-1, 2):
            for y in range(2, 5):
                if abs(a) == 1 and y in (2, 4): g.set(x, y, a, B('smooth_quartz_stairs', facing='south' if a < 0 else 'north', half='bottom' if y == 4 else 'top'))
                else: g.set(x, y, a, B('white_concrete') if abs(x) < 4 else B('light_gray_concrete'))
        if abs(x) == 3:
            for a in (-1, 0, 1): g.set(x, 1, a, B('polished_andesite'))
    g.set(0, 5, 0, B('polished_blackstone_wall')); g.swap('white_concrete', [B('brown_terracotta'), B('orange_terracotta')], .5, s=3, cut=.72)
    return g


@site(9, 'small', 'Water tower', 'any')
def water_tower():
    """People lived on the catwalk once the ground was lost. They pulled the ladder up, and never came down."""
    g = Kit('water_tower', 61); r = g.rng
    g.pave(-15, -15, 15, 15, YARD, SOIL, edge=1, s=6, cut=.56)
    legs = [(round(7 * math.sin(math.radians(a))), round(7 * math.cos(math.radians(a)))) for a in range(30, 390, 60)]
    ST, base, y1 = B('light_gray_concrete'), 22, 32
    for x, z in legs:
        g.fill(x - 1, 0, z - 1, x + 1, 0, z + 1, B('smooth_stone'))
        for y in range(1, base): g.set(x, y, z, ST)
    for y in (7, 14):                          # ring braces between the legs
        for i in range(6):
            for x, z in line(*legs[i], *legs[(i + 1) % 6]):
                if (x, z) not in legs: g.set(x, y, z, B('smooth_stone_slab', type='top'))
        for i in range(6):                     # crossed ties
            a, b = legs[i], legs[(i + 1) % 6]
            for (x, z), k in zip(line(*a, *b), range(9)):
                if (x, z) not in legs: g.set(x, min(y + k, y + 6), z, B('iron_bars')); g.set(x, max(y + 6 - k, y + 1), z, B('iron_bars'))
    for y in range(1, base):                   # riser pipe
        for a, c in ((0, 0), (1, 0), (0, 1), (1, 1)): g.set(a, y, c, B('cyan_terracotta'))
    paint = lambda x, y, z: B('red_concrete') if y in (base + 6, base + 7) else B('white_concrete')
    for x in range(-9, 10):
        for z in range(-9, 10):
            d = math.hypot(x, z)
            if 6.5 < d <= 9: g.set(x, base, z, B('smooth_stone_slab', type='top') if r.random() < .94 else AIR); (g.set(x, base + 1, z, B('iron_bars')) if d > 8.1 else None)
            for y in range(base - 2, y1 + 5):
                R = {base - 2: 3, base - 1: 5}.get(y, 7 if y <= y1 else 7 - (y - y1) * 1.7)
                if d <= R - .3:
                    skin = d > R - 1.35 or y in (base - 2, base - 1) or y > y1
                    if skin: g.set(x, y, z, paint(x, y, z) if y <= y1 else B('light_gray_concrete'))
                    elif y < base + 3: g.set(x, y, z, B('water', level='0'))
                    else: g.set(x, y, z, AIR)
    g.set(0, y1 + 5, 0, B('lightning_rod', facing='up', powered='false'))
    g.swap(['white_concrete', 'red_concrete', 'light_gray_concrete'], [B('brown_terracotta'), B('orange_terracotta'), B('white_terracotta')], .75, (-9, base - 2, -9, 9, y1 + 5, 9), 3.2, .68)
    for x in range(-2, 3): 
        for y in (base + 3, base + 4, base + 5):      # hole cut into the tank: the way in
            if abs(x) < 2 and y > base + 3 - 1 and y < base + 6: g.set(x, y, 6, AIR); g.set(x, y, 7, AIR)
    for x in (-1, 0, 1): g.set(x, base + 2, 7, B('oak_planks')); g.stair(x, base + 1, 8, 'oak', 'north'); 
    for x in range(-3, 4):
        for z in range(-3, 6): g.set(x, base + 3 - 1, z, B('oak_planks')) if g.noise(x, 0, z, 2) > .28 else None
    g.bed(-2, base + 3, 0, 'north', 'red'); g.bed(1, base + 3, -2, 'south', 'lime'); g.crate(3, base + 3, 2, 'weapons'); g.crate(-2, base + 3, 3, 'food'); g.set(0, base + 3, 2, B('campfire', lit='false', signal_fire='false', facing='north', waterlogged='false'))
    g.set(3, base + 3, 0, B('skeleton_skull', rotation='4'))
    # ladder up one leg, broken off above head height, with a scaffold beside it
    lx, lz = legs[0]
    lx, lz = 0, 0
    for y in range(5, base + 1): g.set(-1, y, 0, B('ladder', facing='west'))
    g.set(-1, base - 2, 0, B('ladder', facing='west')); g.set(-1, base - 1, 0, B('ladder', facing='west'))
    for y in range(1, 6): g.set(-2, y, 1, B('scaffolding', distance='0', bottom='false', waterlogged='false'))
    for y in range(base, base + 3): g.set(-1, y, 0, B('ladder', facing='west')); g.set(0, y, 0, ST); 
    # painted plea on a sheet hung from the rail
    for x in range(-8, 9):
        for y in range(base - 4, base + 1):
            if abs(x) <= 8 and (x + 8) < 17: g.set(x, y, 10, B('white_wool')) if not (y == base - 4 and r.random() < .3) else None
    for x in range(-8, 9):
        for y in range(base - 5, base + 1): g.set(x, y, 10, AIR)
    g.fill(-7, base - 6, 9, 7, base, 9, AIR); g.fill(-8, base - 6, 9, 8, base, 9, B('white_wool')); g.text(-7, base - 5, 9, 'HELP', B('red_wool'))
    # below: pump house, camp, crowd
    g.fill(7, 0, -12, 13, 0, -7, B('smooth_stone')); g.walls(7, 1, -12, 13, 4, -7, [B('bricks')] * 6 + [B('granite')]); g.fill(8, 1, -11, 12, 4, -8, AIR); g.fill(6, 5, -13, 14, 5, -6, B('brick_slab', type='bottom'))
    g.door(10, 1, -7, 'north', 'spruce_door', True); g.set(8, 1, -11, B('cyan_terracotta')); g.set(9, 1, -11, B('cyan_terracotta')); g.set(9, 2, -11, B('lever', face='floor', facing='north', powered='false')); g.set(8, 2, -11, B('cyan_terracotta')); g.set(8, 3, -11, B('iron_trapdoor', facing='north', half='bottom', open='false', powered='false', waterlogged='false'))
    g.set(12, 3, -7, B('glass_pane')); g.crate(12, 1, -11, 'utility'); g.barrel(12, 1, -10)
    g.paste(car('blue', .5, 7, 'van'), -11, 0, 5, 1); g.paste(army_tent(6, 9, 'orange', torn=.18), -8, 0, -8, 3); g.set(-5, 1, 11, B('campfire', lit='false', signal_fire='false', facing='north', waterlogged='false'))
    g.crate(-11, 1, -8, 'medical'); g.set(6, 1, 9, B('skeleton_skull', rotation='4')); g.barrel(7, 1, 8); jersey(g, 3, 13, 'x', 3)
    for x, z in ((3, 3), (4, 5), (-3, 4), (3, -4)): g.set(x, 0, z, B('mud'))
    g.pave(-3, -2, 4, 4, [B('mud')], [B('water', level='0')], edge=.7, s=3, cut=.62)
    for x in range(-3, 5):
        for z in range(-2, 5):
            if bid(g.get(x, 0, z)) == 'water': g.set(x, 0, z, B('mud'))
    g.vines(.4, 4, .6, skip=('white_wool', 'red_wool')); g.grow(.25); g.sleepers((-6, 1, -6, 7, 1, 7), 10); g.sleepers((-13, 1, -13, 13, 1, 13), 5)
    return g.finish()


@site(10, 'large', 'Fallen survivor camp', 'any')
def survivor_camp():
    """A ring of buses and scrap walls kept forty people alive for a winter. The gate was opened from inside."""
    g = Kit('survivor_camp', 71); r = g.rng
    g.pave(-27, -26, 27, 26, YARD, SOIL, edge=1, s=6, cut=.54); g.pave(-3, 4, 3, 26, TRACK, TRACK_WORN, edge=.4)
    for x in range(-13, 14):
        for z in range(-12, 13):
            if math.hypot(x, z) + (g.noise(x, 0, z, 4) - .5) * 5 < 11: g.set(x, 0, z, g.pick(DIRT))
    # wall: vehicles first, then planks, sheet metal and pallets in between
    g.paste(bus(1, 'yellow', .15), -21, 0, 0); g.paste(bus(2, 'white', .3, 13), 13, 0, -21, 1); g.paste(semi(3, 'blue', 'white', .15), -9, 0, -21, 1); g.paste(army_truck(4, wreck=.4), 21, 0, 10, 2)
    sheet = [B('spruce_planks')] * 4 + [B('stripped_spruce_log', axis='y')] * 2 + [B('light_gray_concrete')] + [B('brown_terracotta')] * 2 + [B('waxed_weathered_cut_copper')] * 2 + [B('dark_oak_planks')] * 2
    def scrap(pts, h=4):
        m = None
        for i, (x, z) in enumerate(pts):
            if i % 3 == 0 or m is None: m = g.pick(sheet); top = h + r.choice([-1, 0, 0, 1])
            for y in range(1, top + 1):
                if is_air(g.get(x, y, z)): g.set(x, y, z, m if m[1] or r.random() < .9 else B('spruce_planks'))
            if r.random() < .35: g.set(x, top + 1, z, B('iron_bars'))
    scrap(line(-21, -20, -21, -8)); scrap(line(-21, 8, -21, 19)); scrap(line(-20, 20, -5, 20)); scrap(line(5, 20, 20, 20)); scrap(line(21, 19, 21, 17)); scrap(line(21, 3, 21, -20)); scrap(line(20, -21, 21, -21))
    for i in range(0, 16, 3):                   # sharpened stakes outside
        for s in (-1, 1): g.set(s * (6 + i), 1, 22, B('spruce_fence'))
    for i in range(-18, 19, 3): g.set(23, 1, i, B('spruce_fence')); g.set(-24, 1, i, B('spruce_fence'))
    # gatehouse, doors torn off
    for s in (-4, 4):
        for a in (0, 1):
            for c in (19, 20, 21): g.fill(s + (a if s > 0 else -a), 1, c, s + (a if s > 0 else -a), 7, c, B('stripped_spruce_log', axis='y'))
    g.fill(-5, 6, 19, 5, 6, 21, B('spruce_planks')); 
    for x in range(-5, 6): g.set(x, 7, 21, B('mud_bricks')); g.set(x, 7, 19, B('spruce_fence'))
    g.fill(-5, 9, 19, 5, 9, 21, B('waxed_weathered_cut_copper_slab', type='bottom')); 
    for s in (-5, 5):
        for c in (19, 21): g.set(s, 8, c, B('spruce_fence'))
    for y in range(1, 7): g.set(4, y, 18, B('ladder', facing='north'))
    g.crate(3, 7, 20, 'weapons'); g.fill(-3, 1, 16, 0, 1, 17, B('spruce_planks')); g.fill(1, 1, 23, 3, 1, 24, B('dark_oak_planks')); g.set(2, 2, 23, B('dark_oak_slab', type='bottom'))
    for x in range(-3, 4): g.set(x, 5, 21, B('white_wool'))
    g.sign(0, 5, 22, 'south', ['HAVEN', 'POP. 43', 'NO BITES', 'NO THIEVES'])
    # middle: fire ring, long table, tents
    for x, z in ring(0, 0, 2): g.set(x, 1, z, B('cobblestone_slab', type='bottom'))
    g.set(0, 1, 0, B('campfire', lit='false', signal_fire='false', facing='north', waterlogged='false'))
    for x, z, a in ((-4, 0, 'z'), (4, 1, 'z'), (0, -4, 'x'), (1, 4, 'x')):
        for i in (-1, 0, 1): g.set(x + (i if a == 'x' else 0), 1, z + (i if a == 'z' else 0), B('stripped_oak_log', axis=a))
    for x, z, k, c, L in ((-11, -8, 1, 'orange', 6), (-11, 0, 1, 'cyan', 6), (-11, 8, 1, 'brown', 6), (11, -9, 3, 'red', 6), (-2, -11, 0, 'light_gray', 7), (6, -10, 0, 'light_blue', 6)):
        g.paste(army_tent(L, 20 + x, c, torn=.12), x, 0, z, k)
        dx, dz = [(0, -1), (1, 0), (0, 1), (-1, 0)][k]
        g.bed(x + dx * 2 + (1 if dz else 0), 1, z + dz * 2 + (1 if dx else 0), {(0, -1): 'north', (1, 0): 'east', (0, 1): 'south', (-1, 0): 'west'}[(dx, dz)], r.choice(['white', 'brown', 'green']))
    # shipping container clinic and store
    for x0, z0, c, k in ((8, 2, 'green', 'medical'), (8, 7, 'orange', 'food')):
        C = B(c + '_terracotta'); g.walls(x0, 1, z0, x0 + 9, 3, z0 + 3, C); g.fill(x0, 4, z0, x0 + 9, 4, z0 + 3, C); g.fill(x0 + 1, 1, z0 + 1, x0 + 8, 3, z0 + 2, AIR); g.fill(x0, 0, z0, x0 + 9, 0, z0 + 3, B('spruce_planks'))
        for y in (1, 2, 3): g.set(x0, y, z0 + 1, AIR); g.set(x0, y, z0 + 2, AIR); trap(g, x0 - 1, y, z0, 'west', 'iron'); trap(g, x0 - 1, y, z0 + 3, 'west', 'iron')
        g.crate(x0 + 8, 1, z0 + 1, k); g.barrel(x0 + 8, 1, z0 + 2); g.barrel(x0 + 7, 1, z0 + 1); g.bed(x0 + 4, 1, z0 + 2, 'east', 'white')
    g.walls(8, 5, 2, 17, 5, 5, B('iron_bars')); g.set(12, 5, 3, B('water_cauldron', level='2')); 
    # garden, water butts, workshop, lookout on the lorry
    for x in range(-18, -12):
        for z in range(13, 18):
            g.set(x, 0, z, B('water', level='0') if x == -15 and z == 15 else B('farmland', moisture='3') if z % 2 else B('coarse_dirt')); 
            if z % 2 and r.random() < .75 and not (x == -15 and z == 15): g.set(x, 1, z, r.choice([B('wheat', age='6'), B('carrots', age='5'), B('potatoes', age='4'), B('dead_bush')]) if r.random() < .8 else AIR)
    for x, z in line(-19, 12, -11, 12) + line(-11, 13, -11, 18): g.set(x, 1, z, B('spruce_fence')) if r.random() < .8 else None
    for x, z in ((-7, 14), (-8, 14), (-7, 15)): g.set(x, 1, z, B('water_cauldron', level='3'))
    g.fill(12, 3 + 1, 13, 18, 4, 18, B('waxed_weathered_cut_copper_slab', type='bottom'))
    for x, z in ((12, 13), (18, 13), (12, 18), (18, 18)): g.fill(x, 1, z, x, 3, z, B('stripped_spruce_log', axis='y'))
    g.set(14, 1, 17, B('anvil', facing='east')); g.set(15, 1, 17, B('smithing_table')); g.set(16, 1, 17, B('blast_furnace', facing='north', lit='false')); g.crate(17, 1, 15, 'utility'); g.set(13, 1, 17, B('grindstone', face='floor', facing='north'))
    for x in range(-14, -6): g.set(x, 7, -23, B('mud_brick_slab', type='bottom')); 
    for x in range(-13, -8):
        for z in (-22, -21, -20): g.set(x, 7, z, B('spruce_slab', type='bottom')) if r.random() < .8 else None
    for y in range(1, 7): g.set(-6, y, -18, B('ladder', facing='south'))
    # graves
    for i in range(7):
        x, z = 9 + i * 2, 24
        g.set(x, 0, z, B('coarse_dirt')); g.set(x, 1, z, B('spruce_fence')); g.set(x, 2, z, B('spruce_fence_gate', facing='south', in_wall='false', open='false', powered='false')) if r.random() < .7 else None
    fir(g, -17, -14, 9); fir(g, 17, -14, 8); g.shrub(-24, 1, -14, 1, 'spruce_leaves'); g.set(5, 1, 15, B('skeleton_skull', rotation='3')); g.set(-2, 1, 10, B('skeleton_skull', rotation='11'))
    g.swap(['orange_wool', 'light_blue_wool'], [B('gray_wool'), B('black_wool')], .7, s=3, cut=.62)
    g.vines(.35, 5, .64); g.grow(.22)
    g.sleepers((-18, 1, -16, 18, 1, 16), 16, (('walker', 7), ('runner', 2))); g.sleepers((-6, 1, 16, 6, 1, 25), 5); g.sleepers((9, 1, 3, 16, 1, 9), 2, indoor=True)
    return g.finish()


@site(11, 'large', 'Farm with the locked barn')
def farmstead():
    """The family could not shoot their own. They chained the barn instead, and kept feeding what was inside."""
    from .civic import gable
    g = Kit('farmstead', 111); r = g.rng
    g.pave(-34, -30, 34, 30, YARD, SOIL, edge=1, s=8, cut=.62); g.pave(-4, -2, 4, 30, TRACK, TRACK_WORN, edge=.35); g.pave(-20, -6, 22, 3, TRACK, TRACK_WORN, edge=.5)
    # ---- barn: 15 x 23, gambrel roof, hay loft
    x0, x1, z0, z1 = 9, 23, -27, -7
    RED = [B('red_terracotta')] * 5 + [B('mangrove_planks')] * 3; WH = B('white_concrete')
    g.fill(x0, 0, z0, x1, 0, z1, [B('coarse_dirt')] * 3 + [B('packed_mud')] + [B('hay_block', axis='y')] * 0); g.walls(x0, 1, z0, x1, 1, z1, [B('cobblestone')] * 3 + [B('mossy_cobblestone')]); g.walls(x0, 2, z0, x1, 7, z1, RED)
    for x in (x0, x1):
        for z in (z0, z1): g.fill(x, 1, z, x, 7, z, WH)
    prof = [(0, 8), (1, 9), (1, 10), (2, 11), (3, 12), (4, 12), (5, 13), (6, 13), (7, 14)]
    for z in range(z0 - 1, z1 + 2):
        for s in (0, 1):
            f = 'east' if s == 0 else 'west'
            X = (lambda i: x0 - 1 + i) if s == 0 else (lambda i: x1 + 1 - i)
            for i, y in ((0, 7), (1, 8), (1, 9), (2, 10), (3, 11), (5, 12), (7, 13)):
                if y in (8,): g.set(X(i), y, z, B('dark_oak_planks'))
                else: g.stair(X(i), y, z, 'dark_oak', f)
            g.set(X(4), 11, z, B('dark_oak_slab', type='top')); g.set(X(6), 12, z, B('dark_oak_slab', type='top')); 
        g.set((x0 + x1) // 2, 13, z, B('dark_oak_planks')); g.set((x0 + x1) // 2, 14, z, B('dark_oak_slab', type='bottom'))
    for z in (z0, z1):
        for i, y1 in ((0, 7), (1, 9), (2, 10), (3, 11), (4, 11), (5, 12), (6, 12), (7, 12)):
            for x in {x0 + i, x1 - i}:
                for y in range(8, y1): g.set(x, y, z, g.pick(RED))
    cx = (x0 + x1) // 2                                       # big doors, white crosses, chained shut
    for x in range(cx - 3, cx + 4):
        for y in range(1, 7):
            u, v = abs(x - cx), y
            frame = u in (0, 3) or y in (1, 6)
            diag = (u - 1) + 2 == y - 1 or 4 - u == y - 1
            g.set(x, y, z1, WH if frame or diag else g.pick(RED))
    for x in (cx - 1, cx, cx + 1): g.set(x, 3, z1 + 1, B('chain', axis='x'))
    g.set(cx - 2, 3, z1 + 1, B('iron_trapdoor', facing='south', half='bottom', open='true', powered='false', waterlogged='false')); g.set(cx + 2, 3, z1 + 1, B('iron_trapdoor', facing='south', half='bottom', open='true', powered='false', waterlogged='false'))
    for x in (cx - 1, cx, cx + 1):
        for y in (9, 10): g.set(x, y, z1, AIR if x == cx else WH)
        g.set(x, 11, z1, WH); g.set(x, 8, z1, WH)
    g.sign(cx + 5, 3, z1 + 1, 'south', ['DO NOT', 'OPEN', '', '- DAD'])
    for z in range(z0 + 1, z1, 5):                             # posts, stalls, loft
        for x in (x0 + 4, x1 - 4): g.fill(x, 1, z, x, 10, z, B('stripped_dark_oak_log', axis='y'))
    for z in range(z0 + 1, z1 - 7):
        for x in list(range(x0 + 1, x0 + 5)) + list(range(x1 - 4, x1)): g.set(x, 6, z, B('spruce_planks')) if r.random() < .93 else None
    for z in range(z0 + 1, z1, 5):
        for x in list(range(x0 + 1, x0 + 4)) + list(range(x1 - 3, x1)): g.set(x, 1, z, B('spruce_fence')); g.set(x, 2, z, B('spruce_fence')) if r.random() < .6 else None
    for _ in range(26):
        x, z = r.choice(list(range(x0 + 1, x0 + 4)) + list(range(x1 - 3, x1))), r.randint(z0 + 1, z1 - 8); y = r.choice([1, 7])
        if is_air(g.get(x, y, z)) and not is_air(g.get(x, y - 1, z)): g.set(x, y, z, B('hay_block', axis=r.choice('xyz')))
    for y in range(1, 7): g.set(x0 + 3, y, z1 - 8, B('ladder', facing='south')); g.set(x0 + 3, y, z1 - 9, B('stripped_dark_oak_log', axis='y'))
    g.crate(x1 - 1, 7, z0 + 2, 'weapons'); g.crate(x0 + 1, 7, z0 + 3, 'utility'); g.fill(x1, 1, z0 + 8, x1, 2, z0 + 9, AIR); g.set(x1, 1, z0 + 9, B('spruce_planks'))
    g.sleepers((x0 + 1, 1, z0 + 1, x1 - 1, 1, z1 - 1), 16, (('walker', 8), ('runner', 1)))
    # ---- silo
    for x in range(-4, 5):
        for z in range(-4, 5):
            d = math.hypot(x, z)
            if d <= 3.6:
                for y in range(1, 19): g.set(29 + x, y, -20 + z, (B('light_gray_concrete') if y % 4 else B('polished_andesite')) if d > 2.6 else AIR if y > 5 else B('hay_block', axis='y'))
                g.set(29 + x, 19 + (d < 3) + (d < 2) , -20 + z, B('weathered_cut_copper'))
                if d < 3: g.set(29 + x, 19, -20 + z, B('weathered_cut_copper')) if d >= 2.6 else None
    for y in range(1, 20): g.set(29, y, -16, B('ladder', facing='south'))
    g.set(29, 17, -17, AIR); g.set(29, 18, -17, AIR)
    g.crate(29, 6, -20, 'food')
    # ---- farmhouse: two storeys, porch, white boards
    hx0, hx1, hz0, hz1 = -24, -10, -22, -10
    top = shell(g, hx0, hz0, hx1, hz1, 2, 5, B('white_concrete'), B('spruce_planks'), 'glass_pane', B('birch_planks'), bay=5, broken=.3, boarded=.25, roof=B('spruce_planks'))
    g.walls(hx0, 1, hz0, hx1, 1, hz1, B('cobblestone')); g.walls(hx0, top + 1, hz0, hx1, top + 1, hz1, AIR)
    n = 0
    for i in range(0, 9):                                      # hipped ridge along x
        for x in range(hx0 - 1, hx1 + 2):
            a, b = hz0 - 1 + i, hz1 + 1 - i
            if a < b: g.stair(x, top + 1 + i, a, 'deepslate_tile', 'south'); g.stair(x, top + 1 + i, b, 'deepslate_tile', 'north')
            elif a == b: g.set(x, top + 1 + i, a, B('deepslate_tile_slab', type='bottom'))
        if a < b:
            for x in (hx0, hx1):
                for z in range(a + 1, b): g.set(x, top + 1 + i, z, B('white_concrete')); 
    for x in (hx0, hx1): g.set(x, top + 4, -16, B('glass_pane'))
    g.fill(hx1 - 3, top + 2, hz0 + 3, hx1 - 2, top + 10, hz0 + 3, B('bricks')); g.set(hx1 - 3, top + 11, hz0 + 3, B('brick_wall'))
    for x in range(hx0 - 1, hx1 + 2):                          # porch to the south
        for z in range(hz1 + 1, hz1 + 4): g.set(x, 0, z, B('spruce_planks')); g.set(x, 5, z, B('deepslate_tile_slab', type='bottom'))
        if (x - hx0) % 5 == 0 or x in (hx0 - 1, hx1 + 1): g.fill(x, 1, hz1 + 3, x, 4, hz1 + 3, B('birch_fence')); 
        elif abs(x + 17) > 1: g.set(x, 1, hz1 + 3, B('birch_fence'))
    g.door(-17, 1, hz1, 'north', 'spruce_door', True); g.set(-17, 3, hz1, B('white_concrete')); g.stair(-21, 1, hz1 + 1, 'spruce', 'north'); g.stair(-20, 1, hz1 + 1, 'spruce', 'north')
    W = B('birch_planks')
    wall_x(g, hx0 + 1, hx1 - 1, -16, 1, 4, W, doors=(-20, -13)); wall_z(g, -17, hz0 + 1, -17, 1, 4, W)
    flight(g, -15, 1, -12, 'east', 5, 'spruce', 2, B('spruce_planks')); g.fill(-16, 5, -12, -12, 5, -11, AIR); g.stair(-11, 5, -12, 'spruce', 'east'); g.stair(-11, 5, -11, 'spruce', 'east')
    g.fill(-23, 1, -21, -23, 1, -18, B('smooth_stone')); g.set(-23, 1, -20, B('water_cauldron', level='1')); g.set(-22, 1, -21, B('smoker', facing='south', lit='false')); g.set(-21, 1, -21, B('smooth_stone')); g.crate(-19, 1, -21, 'food')   # kitchen
    g.set(-15, 1, -20, B('spruce_fence')); g.set(-14, 1, -20, B('spruce_fence')); g.set(-15, 2, -20, B('white_carpet')); g.set(-14, 2, -20, B('white_carpet')); g.stair(-16, 1, -20, 'spruce', 'west'); g.stair(-13, 1, -20, 'spruce', 'east'); g.stair(-14, 1, -21, 'spruce', 'north')
    for z in (-14, -13): g.stair(-23, 1, z, 'dark_oak', 'west')
    g.set(-23, 1, -12, B('bookshelf')); g.set(-23, 2, -12, B('bookshelf')); g.fill(-21, 1, -14, -20, 1, -13, B('red_carpet'))
    wall_x(g, hx0 + 1, hx1 - 1, -16, 6, 9, W, doors=(-19, -13)); wall_z(g, -17, hz0 + 1, -17, 6, 9, W)
    g.bed(-22, 6, -20, 'north', 'red'); g.bed(-21, 6, -20, 'north', 'red'); g.bed(-12, 6, -19, 'north', 'light_blue'); g.bed(-15, 6, -19, 'north', 'pink'); g.set(-13, 6, -21, B('barrel', facing='south', open='false')); g.crate(-23, 6, -17, 'medical'); g.crate(-22, 6, -14, 'weapons')
    g.webs((hx0 + 1, 1, hz0 + 1, hx1 - 1, 9, hz1 - 1), .3); g.sleepers((hx0 + 1, 1, hz0 + 1, hx1 - 1, 6, hz1 - 1), 4, indoor=True)
    # ---- fields gone to seed
    for x in range(-31, -7):
        for z in range(8, 27):
            row = (z - 8) % 5
            n = g.noise(x, 0, z, 5)
            if n > .74: continue
            g.set(x, 0, z, B('water', level='0') if row == 4 and x not in (-31, -8) and n < .7 else B('farmland', moisture='7') if row != 4 else B('coarse_dirt'))
            if row != 4 and r.random() < .8: g.set(x, 1, z, B('wheat', age=str(r.choice([5, 6, 7, 7]))) if z < 18 else B('carrots', age='7') if r.random() < .6 else AIR)
    g.fill(-19, 1, 17, -19, 2, 17, B('spruce_fence')); g.set(-20, 2, 17, B('spruce_fence')); g.set(-18, 2, 17, B('spruce_fence')); g.set(-19, 3, 17, B('carved_pumpkin', facing='south'))
    for x, z in line(-33, 6, -6, 6) + line(-33, 28, -6, 28) + line(-33, 7, -33, 27) + line(-6, 7, -6, 27):
        if r.random() < .85 and not (x == -6 and 14 < z < 19): g.set(x, 1, z, B('oak_fence'))
    # paddock with bones, tractor, truck, wind pump, family graves
    for x, z in line(9, 6, 31, 6) + line(9, 24, 31, 24) + line(9, 7, 9, 23) + line(31, 7, 31, 23):
        if r.random() < .84: g.set(x, 1, z, B('oak_fence'))
    for x, z in ((15, 12), (24, 18), (20, 9)): g.set(x, 1, z, B('bone_block', axis='x')); g.set(x + 1, 1, z, B('skeleton_skull', rotation='4'))
    g.set(12, 1, 21, B('water_cauldron', level='2'))
    for x, z in ((26, 10), (27, 11), (26, 12)): g.set(x, 1, z, B('hay_block', axis='x'))
    g.paste(tractor(), -10, 0, 18, 1); g.paste(car('red', .15, 6, 'pickup'), 1, 0, -1, 2); g.paste(car('white', .3, 7, 'wagon'), -8, 0, 0, 1)
    px, pz = 0, -20
    for y in range(1, 14):
        h = 2 if y < 6 else 1
        for a in (-h, h):
            for c in (-h, h): g.set(px + a, y, pz + c, B('spruce_fence') if y != 6 else B('stripped_spruce_log', axis='y'))
    g.set(px, 13, pz, B('stripped_spruce_log', axis='z')); g.set(px, 14, pz, B('stripped_spruce_log', axis='z')); g.set(px, 14, pz + 1, B('polished_blackstone'))
    for i in range(1, 5):
        for a, b in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            if (a, b, i) not in ((1, 0, 4), (1, 0, 3)): g.set(px + a * i, 14 + b * i, pz + 2, B('spruce_trapdoor', facing='south', half='bottom', open='true', powered='false', waterlogged='false')); 
    for a, b in ((1, 1), (-1, 1), (1, -1), (-1, -1)):
        for i in (1, 2): g.set(px + a * i, 14 + b * i, pz + 2, B('spruce_trapdoor', facing='south', half='bottom', open='true', powered='false', waterlogged='false'))
    g.set(px, 14, pz + 2, B('polished_blackstone')); g.fill(px, 14, pz - 1, px, 15, pz - 3, B('spruce_planks')); g.set(px, 1, pz, B('water_cauldron', level='3'))
    for i in range(3): g.set(-29 + i * 2, 0, -8, B('coarse_dirt')); g.set(-29 + i * 2, 0, -7, B('coarse_dirt')); g.set(-29 + i * 2, 1, -9, B('oak_fence')); g.set(-29 + i * 2, 1, -8, B('poppy')) if i != 1 else None
    g.tree(-29, 1, -20, 7); g.tree(-28, 1, -2, 6); g.tree(5, 1, 25, 6)
    g.swap('white_concrete', [B('birch_planks'), B('calcite')], .7, (hx0, 1, hz0, hx1, 14, hz1), 3, .64)
    g.vines(.4, 5, .6, length=7); g.grow(.28); g.sleepers((-32, 1, -8, 32, 1, 28), 8)
    return g.finish()


@site(7, 'large', 'Fallen airliner', 'any')
def airliner():
    """Flight 217, down in a field with everyone aboard. They unbuckled themselves, one by one."""
    g = Kit('airliner', 171); r = g.rng
    for z in range(-46, 45):                                   # the furrow
        for x in range(-24, 25):
            w = 7 + (g.noise(x, 0, z, 6) - .5) * 9 - max(0, abs(z) - 34) * .5
            d = abs(x + 2 * math.sin(z / 14))
            if d < w: g.set(x, 0, z, g.pick(DIRT))
            elif d < w + 6 and g.noise(x, 4, z, 5) > .45: g.set(x, 0, z, g.pick([B('coarse_dirt'), B('grass_block'), B('dirt')]))
            if w < d < w + 1.6 and r.random() < .55: g.set(x, 1, z, g.pick(DIRT))
    W, BL = B('white_concrete'), B('blue_concrete')

    def tube(z0, z1, seats=True, seed=1, nose=False, tail=False):
        t = Kit('tube', seed)
        for z in range(z0, z1 + 1):
            R = 4.5
            if nose and z > z1 - 5: R = [4.5, 4.2, 3.6, 2.8, 1.6][z - z1 + 4]
            if tail and z < z0 + 10: R = 1.6 + (z - z0) * .3
            cy = 5 if not tail else 5 + max(0, (z0 + 10 - z)) * .22
            for x in range(-5, 6):
                for y in range(0, 11):
                    d = math.hypot(x, y - cy)
                    if d > R: continue
                    if d > R - 1.1: t.set(x, y, z, BL if y in (4,) and abs(x) >= 3 else B('light_gray_concrete') if y < 2 else W)
                    elif y == 2: t.set(x, y, z, B('gray_concrete') if abs(x) < 2 else B('light_gray_concrete'))
                    elif y < 2: t.set(x, y, z, B('polished_deepslate') if y == 1 and abs(x) < 2 and z % 3 == 0 else AIR)
                    else: t.set(x, y, z, AIR)
            if not nose and not tail or (nose and z < z1 - 8) or (tail and z > z0 + 10):
                if z % 2 == 0:
                    for x in (-4, 4): t.set(x, 5, z, B('light_blue_stained_glass') if t.rng.random() < .6 else AIR)
                if seats and z % 2 == 0:
                    for x in (-3, -2, 2, 3):
                        if t.rng.random() < .8: t.stair(x, 3, z, 'warped', 'north')
                for x in (-3, 3): t.set(x, 7, z, B('smooth_quartz_slab', type='top')) if t.rng.random() < .8 else None
        if nose:
            for x in (-2, -1, 0, 1, 2):
                for y in (6, 7):
                    for z in range(z1 - 4, z1 + 1):
                        if t.get(x, y, z) == W and not is_full(t.get(x, y, z + 1)): t.set(x, y, z, B('gray_stained_glass'))
            for x in range(-3, 4):
                for y in range(3, 8): t.set(x, y, z1 - 7, W) if x or y > 4 else None
            for x in (-1, 1): t.stair(x, 3, z1 - 5, 'polished_blackstone', 'north')
            for y in (3, 4, 5): t.set(4, y, z1 - 9, AIR); t.set(4, y, z1 - 10, AIR); t.set(5, y, z1 - 9, AIR); t.set(5, y, z1 - 10, AIR)
        for end in (z0, z1):                                   # torn, ragged ends
            if nose and end == z1 or tail and end == z0: continue
            for x in range(-5, 6):
                for y in range(0, 11):
                    n = int(t.noise(x + end, y, 3, 2) * 5)
                    for k in range(n): t.set(x, y, end + k if end == z0 else end - k, AIR) if y != 2 or k < 2 else None
        return t
    # nose to the south, middle with the wings, tail skewed off to the north-west
    g.paste(tube(16, 37, True, 2, nose=True), 4, -1, 2); g.paste(tube(-12, 11, True, 3), 0, -1, 0); g.paste(tube(-14, 12, True, 4, tail=True), -8, -1, -31)
    for z in range(-46, -33):                                  # tail fin and planes
        k = z + 46
        for y in range(9, 20):
            if y - 9 <= (13 - k) * .0 + (12 if k < 6 else 12 - (k - 5) * 1.6): g.set(-8, y - 1, z, BL if y > 12 else W)
    for i in range(1, 10):
        for z in range(-45 - 0, -39):
            if z < -45 + 6 - i * .3 and z >= -45 + i * .25 - .3: g.set(-8 + i, 8, z, B('smooth_quartz_slab', type='bottom') if i > 3 else W); (g.set(-8 - i, 8, z, B('smooth_quartz_slab', type='bottom') if i > 3 else W) if i < 6 else None)
    for i in range(4, 25):                                     # port wing still on, starboard wing torn away and thrown south-east
        z0, z1 = round(-6 - i * .55 + 6), round(5 - i * .28 + 3)
        for z in range(z0, z1 + 1):
            y = 2 + (i > 10) + (i > 18)
            m = W if i < 14 else B('smooth_quartz_slab', type='bottom')
            if g.noise(i, 0, z, 2.5) > .2: g.set(-i, y, z, m if z not in (z0,) else B('light_gray_concrete'))
    for i in range(0, 17):
        for z in range(round(18 - i * .5), round(27 - i * .75)): 
            if g.noise(i, 3, z, 2.5) > .22: g.set(12 + i, 1 + (i > 12), z - 6, W if i < 8 else B('smooth_quartz_slab', type='bottom'))

    def engine(x, z, k):
        e = Kit('engine', 5)
        for a in range(-2, 3):
            for b in range(0, 5):
                d = math.hypot(a, b - 2)
                for c in range(0, 7):
                    if 1.4 < d <= 2.4: e.set(a, b, c, B('light_gray_concrete') if c else W)
                    elif d <= 1.4 and c in (1, 5): e.set(a, b, c, B('polished_deepslate') if d < .5 else B('iron_trapdoor', facing='south', half='bottom', open='true', powered='false', waterlogged='false'))
        g.paste(e, x, 0, z, k)
    engine(-13, 0, 0); engine(17, 2, 1); engine(20, 27, 0)
    for cx, cz, R in ((-13, 2, 7), (16, 3, 6), (2, 14, 6)):
        for x in range(cx - R, cx + R + 1):
            for z in range(cz - R, cz + R + 1):
                if math.hypot(x - cx, z - cz) + (g.noise(x, 0, z, 3) - .5) * 5 < R - 1.5 and is_full(g.get(x, 0, z)) and 'concrete' not in bid(g.get(x, 0, z)): g.set(x, 0, z, g.pick([B('black_concrete_powder')] * 2 + [B('gray_concrete_powder'), B('soul_soil'), B('coal_block')]))
    g.set(-14, 0, 6, B('magma_block')); g.set(-14, 1, 6, B('campfire', lit='true', signal_fire='true', facing='north', waterlogged='false'))
    g.swap(['white_concrete', 'light_gray_concrete'], [B('gray_concrete_powder'), B('black_concrete'), B('gray_concrete')], .75, (-7, 0, 6, 10, 12, 24), 4, .56)
    # luggage and slides, first-aid point, graves the survivors dug before they left
    for _ in range(46):
        x, z = r.randint(-18, 18), r.randint(-34, 40)
        if is_air(g.get(x, 1, z)) and is_full(g.get(x, 0, z)): g.set(x, 1, z, r.choice([B('barrel', facing='north', open='true'), B('red_wool'), B('blue_wool'), B('brown_wool'), B('light_gray_carpet'), B('orange_carpet'), B('black_wool')]))
    for i in range(5): [g.set(9 + i, max(1, 2 - i // 2), z, B('yellow_wool') if i < 4 else B('yellow_carpet')) for z in (28, 29, 30)]
    g.paste(army_tent(6, 2, 'orange', torn=.1), -14, 0, 26, 0); g.crate(-15, 1, 22, 'medical'); g.crate(4, 2, 32, 'utility'); g.crate(-1, 2, 0, 'food'); g.crate(-8, 2, -28, 'food'); g.crate(-7, 2, -33, 'medical'); g.crate(1, 2, -8, 'utility'); g.crate(21, 1, 20, 'weapons')
    for i in range(6): x, z = -20 + i * 2, 34; g.set(x, 0, z, B('coarse_dirt')); g.set(x, 0, z + 1, B('coarse_dirt')); g.set(x, 1, z - 1, B('oak_fence'))
    for x, z in ((14, -22), (-20, -14), (18, 36), (-21, 12)): g.set(x, 0, z, B('dirt')); g.tree(x, 1, z, r.randint(4, 7), dead=r.random() < .6)
    g.grow(.3); g.vines(.25, 5, .68)
    g.sleepers((-4, 2, -11, 8, 2, 34), 9, indoor=True); g.sleepers((-12, 2, -40, -4, 2, -20), 4, indoor=True); g.sleepers((-20, 1, -36, 22, 1, 40), 12)
    return g.finish()


@site(6, 'large', 'Funland carnival')
def carnival():
    """The wheel stopped with people still on it. Nobody came to bring them down."""
    g = Kit('carnival', 181); r = g.rng
    g.pave(-32, -28, 32, 30, YARD, SOIL, edge=1, s=7, cut=.56); g.pave(-4, -10, 4, 32, TRACK, TRACK_WORN, edge=.4); g.pave(-26, -4, 26, 6, TRACK, TRACK_WORN, edge=.5)
    RD, WH, YL, BU = B('red_concrete'), B('white_concrete'), B('yellow_concrete'), B('blue_concrete')
    # ---- the wheel: two rims in the x-y plane, spokes, twelve cabins
    cx, cy, cz, R = 0, 18, -18, 14
    for z in (cz - 2, cz + 2):
        for a in range(0, 360, 2):
            x, y = round(cx + R * math.sin(math.radians(a))), round(cy + R * math.cos(math.radians(a))); g.set(x, y, z, RD if (a // 30) % 2 else WH)
        for a in range(0, 360, 45):
            for q in range(2, R): g.set(round(cx + q * math.sin(math.radians(a))), round(cy + q * math.cos(math.radians(a))), z, WH if a % 90 else B('light_gray_concrete'))
    for z in range(cz - 4, cz + 5): 
        g.set(cx, cy, z, B('polished_blackstone'))
        if abs(z - cz) == 2:
            for a in (-1, 0, 1):
                for b in (-1, 0, 1): g.set(cx + a, cy + b, z, YL)
    for s in (-1, 1):                                          # A-frame legs
        for y in range(1, cy + 1):
            o = round((cy - y) * .45)
            for x in {cx - o, cx + o}: g.set(x, y, cz + 4 * s, WH); g.set(x, y, cz + 4 * s, B('light_gray_concrete')) if y % 5 == 0 else None
    cols = ['red', 'yellow', 'blue', 'lime', 'orange', 'magenta', 'light_blue']
    for i, a in enumerate(range(15, 375, 30)):                 # cabins hang between the rims
        x, y = round(cx + R * math.sin(math.radians(a))), round(cy + R * math.cos(math.radians(a)))
        if i == 4: y0 = 1; x += 3                              # one has fallen
        else: y0 = y - 3; [g.set(x, y, z, B('polished_blackstone')) for z in range(cz - 1, cz + 2)]
        C = B(cols[i % 7] + '_concrete')
        if y0 < 1: y0 = 1
        for dx in (-1, 0, 1):
            for dz in (-1, 0, 1): g.set(x + dx, y0, cz + dz, C); (g.set(x + dx, y0 + 1, cz + dz, AIR if not dx and not dz else B('iron_bars')) if abs(dx) + abs(dz) == 2 or not (dx or dz) else None); g.set(x + dx, y0 + 3 - (y0 == 1 and i == 4), cz + dz, C) if y0 > 1 and y0 + 3 != y else None
        if r.random() < .5 and i != 4 and y0 > 1: g.sleeper(x, y0 + 1, cz)
        if i == 6: g.crate(x, y0 + 1, cz, 'food')
    lx = cx + 1                                                # service ladder up the south leg side to the hub, then the spokes
    for y in range(1, cy + 2): g.set(cx, y, cz + 5, B('light_gray_concrete') if y <= cy else AIR); g.set(cx, y, cz + 6, B('ladder', facing='south')) if y <= cy else None
    g.fill(cx - 3, cy + 1 - 1, cz + 5, cx + 3, cy, cz + 5, B('smooth_stone')); g.crate(cx + 3, cy + 1, cz + 5, 'weapons'); g.crate(cx - 3, cy + 1, cz + 5, 'utility')
    g.fill(-6, 0, cz - 5, 6, 0, cz + 7, B('spruce_planks')); g.fill(-7, 1, cz + 8, -2, 1, cz + 8, B('birch_fence')); g.fill(2, 1, cz + 8, 7, 1, cz + 8, B('birch_fence'))
    # ---- carousel
    kx, kz = 19, 13
    for x in range(-8, 9):
        for z in range(-8, 9):
            d = math.hypot(x, z)
            if d <= 7.6: g.set(kx + x, 1, kz + z, B('smooth_quartz_slab', type='bottom') if d > 6.6 else B('spruce_planks'))
            ry = 7 + max(0, int((8.4 - d) / 1.7))
            if d <= 8.3: g.set(kx + x, ry, kz + z, B(('red' if int(math.degrees(math.atan2(x, z)) + 360) // 30 % 2 else 'white') + '_wool')); (g.set(kx + x, 6, kz + z, YL) if d > 7.3 else None)
            if d <= 1.5: g.fill(kx + x, 1, kz + z, kx + x, 7, kz + z, B('gold_block') if d < .5 else B('white_concrete'))
    for a in range(0, 360, 40):
        x, z = kx + round(5 * math.sin(math.radians(a))), kz + round(5 * math.cos(math.radians(a)))
        for y in range(2, 7): g.set(x, y, z, B('birch_fence'))
        if r.random() < .8:
            f = 'east' if abs(math.cos(math.radians(a))) > .7 else 'south'; dx, dz = DIRS[f]; c = r.choice(['white', 'brown', 'black', 'light_gray'])
            for k in (-1, 0, 1): g.set(x + dx * k, 3, z + dz * k, B(c + '_wool')) if k or True else None
            g.set(x + dx, 4, z + dz, B(c + '_wool')); g.set(x - dx, 2, z - dz, B('birch_fence')); g.set(x + dx, 2, z + dz, B('birch_fence'))
    # ---- big top, half burnt
    tx, tz = -19, 13
    for x in range(-10, 11):
        for z in range(-10, 11):
            d = math.hypot(x, z)
            if d > 9.6: continue
            st = int((math.degrees(math.atan2(x, z)) + 360) // 20) % 2
            c = B(('red' if st else 'white') + '_wool'); y = 5 + int((9.6 - d) * .9)
            g.set(tx + x, y, tz + z, c); g.set(tx + x, y - 1, tz + z, c) if 0 < d < 9 and int((9.6 - d - 1.0) * .9) != int((9.6 - d) * .9) else None
            if d > 8.6: g.fill(tx + x, 1, tz + z, tx + x, 5, tz + z, c)
            else: g.set(tx + x, 0, tz + z, B('hay_block', axis='y') if d < 3 and False else g.pick([B('sand'), B('coarse_dirt'), B('sand')]) if d < 6 else B('packed_mud'))
            if 6.4 < d < 8 and not (z > 5 and abs(x) < 3) and x < 5: g.stair(tx + x, 1, tz + z, 'spruce', ('west' if x < 0 else 'east') if abs(x) > abs(z) else ('north' if z < 0 else 'south'))
    g.fill(tx, 1, tz, tx, 15, tz, B('stripped_spruce_log', axis='y')); g.set(tx, 16, tz, B('lightning_rod', facing='up', powered='false'))
    g.fill(tx + 8, 1, tz - 2, tx + 10, 3, tz + 2, AIR); g.blast(tx - 4, 11, tz - 6, 5.5, keep=lambda x, y, z: y < 1)
    g.swap(['red_wool', 'white_wool'], [B('black_wool'), B('gray_wool')], .8, (tx - 10, 1, tz - 10, tx + 10, 14, tz + 2), 3, .5)
    g.crate(tx - 3, 1, tz + 2, 'utility'); g.crate(tx + 3, 1, tz - 4, 'food')
    # ---- stalls along the midway
    for i, (x, z, c, face) in enumerate([(-24, -9, 'yellow', 1), (-17, -9, 'light_blue', 1), (-10, -9, 'lime', 1), (10, -9, 'orange', 1), (17, -9, 'magenta', 1), (24, -9, 'red', 1)]):
        g.fill(x - 2, 0, z - 3, x + 2, 0, z, B('spruce_planks')); g.fill(x - 2, 1, z - 3, x + 2, 3, z - 3, B(c + '_concrete')); g.fill(x - 2, 1, z - 3, x - 2, 3, z, B('birch_planks')); g.fill(x + 2, 1, z - 3, x + 2, 3, z, B('birch_planks')); g.fill(x - 1, 1, z - 2, x + 1, 3, z - 1, AIR)
        g.fill(x - 1, 1, z, x + 1, 1, z, B('birch_slab', type='top')); g.fill(x - 1, 2, z, x + 1, 3, z, AIR)
        for a in range(-3, 4):
            for q in range(3): g.set(x + a, 5 - (q == 2) , z - 3 + q * 2 - (q == 2), B((c if a % 2 else 'white') + '_wool')) if r.random() < .92 else None
            g.set(x + a, 5, z - 2, B((c if a % 2 else 'white') + '_wool')); g.set(x + a, 4, z + 1, B((c if a % 2 else 'white') + '_wool')) if r.random() < .85 else None; g.set(x + a, 4, z - 3, B(c + '_concrete')) if abs(a) < 3 else None
        g.set(x, 1, z - 2, r.choice([B('smoker', facing='south', lit='false'), B('barrel', facing='up', open='false'), B('cauldron')]))
        if i in (0, 3, 5): g.crate(x - 1, 1, z - 2, ('food', 'food', 'medical')[(0, 3, 5).index(i)])
    # ---- gate arch
    for s in (-1, 1):
        g.fill(s * 6, 1, 29, s * 7, 9, 30, RD); 
        for y in (3, 6, 9): g.fill(s * 6, y, 29, s * 7, y, 30, YL)
        g.fill(s * 9, 1, 28, s * 11, 1, 30, WH) if s > 0 else g.fill(-11, 1, 28, -9, 1, 30, WH)
        a = 9 if s > 0 else -11
        g.fill(a, 1, 28, a + 2, 4, 30, B('light_blue_concrete')); g.fill(a + 1, 1, 29, a + 1, 3, 29, AIR); g.set(a + 1, 3, 30, AIR); g.set(a + 1, 2, 30, AIR); g.fill(a, 5, 28, a + 2, 5, 30, B('red_wool')); g.set(a + 1, 1, 28, AIR); g.set(a + 1, 2, 28, AIR)
    # the sign: red frame (no letter is red), a blank blue row above and below the letters, a solid two-wide diagonal on the N, a square D
    g.fill(-21, 9, 30, 20, 17, 30, RD); g.fill(-20, 10, 30, 19, 16, 30, BU)
    big = {'N': '110001 111001 101101 100111 100011', 'D': '1110 1001 1001 1001 1110'}
    g.text(-18, 11, 30, 'FUN', YL, glyphs=big); g.text(-1, 11, 30, 'LAND', WH, glyphs=big)
    for x in range(-20, 20, 3): g.set(x, 18, 30, B('redstone_lamp', lit='false'))
    for x, z in line(-32, 30, -12, 30) + line(12, 30, 32, 30): g.set(x, 1, z, B('birch_fence')) if r.random() < .8 else None
    g.paste(car('red', .3, 3, 'wagon'), 27, 0, 25, 1); g.paste(semi(4, 'yellow', 'white', .2, length=11), -26, 0, -20, 0); g.paste(bus(4, 'red', .4, 13), 24, 0, -20, 0)
    generator(g, -10, -20); g.set(3, 1, 22, B('red_wool')); g.set(-3, 1, 14, B('yellow_wool')); g.set(2, 1, 8, B('light_blue_wool'))
    for x, z in ((-6, 20), (6, 20), (-6, 8), (6, 8)): lamp_post(g, x, z, 'south', 5, broken=r.random() < .4)
    g.vines(.35, 5, .62, skip=('blue_concrete', 'yellow_concrete', 'white_concrete', 'redstone_lamp', 'red_concrete')); g.grow(.28)
    g.sleepers((-28, 1, -8, 28, 1, 28), 18, (('walker', 7), ('runner', 3))); g.sleepers((tx - 7, 1, tz - 7, tx + 7, 1, tz + 7), 6)
    return g.finish()
