"""Army landmarks: where the military tried to hold."""
import math
from kit import AIR, B, DIRS, Kit, is_air, is_full
from parts import *
import puzzles
from . import site


def guard_tower(g, x, z, h=8, ladder='south', roof=True):
    """5x5 timber watch tower with a sandbagged deck. x, z is the middle."""
    L = B('stripped_spruce_log', axis='y')
    for y in range(1, h + 4):
        for a in (-2, 2):
            for c in (-2, 2): g.set(x + a, y, z + c, L)
    for y in range(2, h - 1, 3):  # braces
        for i in (-1, 0, 1):
            for s in (-2, 2):
                g.set(x + i, y, z + s, B('spruce_fence')); g.set(x + s, y, z + i, B('spruce_fence'))
    for a in range(-3, 4):
        for c in range(-3, 4):
            g.set(x + a, h, z + c, B('spruce_planks') if g.rng.random() < 0.9 else B('spruce_slab', type='top'))
            if max(abs(a), abs(c)) == 3:
                g.set(x + a, h + 1, z + c, B('mud_bricks') if (a + c) % 2 or abs(a) == abs(c) else B('packed_mud'))
                if g.rng.random() < 0.3: g.slab(x + a, h + 2, z + c, 'mud_brick')
            if roof and g.rng.random() < 0.93: g.slab(x + a, h + 4, z + c, 'deepslate_tile')
    dx, dz = DIRS[ladder]; sx, sz = x + dx * 2, z + dz * 2
    g.set(x - dx * 2, 2, z - dz * 2, AIR)   # the way in, under the braces
    for y in range(1, h + 1):
        g.set(sx, y, sz, B('spruce_planks')); g.set(sx - dx, y, sz - dz, B('ladder', facing={'south': 'north', 'north': 'south', 'east': 'west', 'west': 'east'}[ladder]))
    g.set(sx - dx, h, sz - dz, B('ladder', facing={'south': 'north', 'north': 'south', 'east': 'west', 'west': 'east'}[ladder]))
    g.set(sx, h, sz, B('spruce_planks'))


@site(12, 'small', 'Overrun checkpoint')
def checkpoint():
    """The army closed the road. The queue of cars never got through, then the line broke from behind."""
    g = Kit('checkpoint', 11); r = g.rng
    g.pave(-30, -16, 30, 16, YARD, SOIL, edge=0.9, s=6, cut=0.55)
    g.pave(-32, -5, 32, 5, ASPHALT, ASPHALT_WORN, s=5, cut=0.68, crack=0.035)
    for x in range(-32, 33):
        for z in (-5, 5): g.set(x, 0, z, g.pick(WALK) if g.noise(x, 0, z, 4) < .6 else B('gravel'))
    lane_marks(g, -31, 31, 0, color='yellow', dash=(4, 3))
    # the wall across the road: hesco baskets with one gated lane each way
    for z0, d in ((-15, 9), (7, 9)): hesco(g, -1, z0, 2, d, 3)
    hesco(g, -2, -6, 4, 2, 2); hesco(g, -2, 5, 4, 2, 2)
    g.fill(-1, 1, -1, 2, 1, 1, B('smooth_stone')); g.walls(-1, 2, -1, 2, 4, 1, B('white_concrete'))  # guard booth on the island
    for x in (0, 1):
        for z in (-1, 1): g.set(x, 3, z, B('glass_pane') if r.random() < .5 else AIR)
    g.set(2, 3, 0, AIR); g.set(-1, 2, 0, AIR); g.set(-1, 3, 0, AIR); g.fill(0, 2, 0, 1, 4, 0, AIR)
    g.fill(-2, 5, -2, 3, 5, 2, B('smooth_stone_slab', type='bottom')); g.crate(1, 2, 0, 'weapons')
    g.stair(-2, 1, 0, 'smooth_quartz', 'east')
    for s, up in ((-1, False), (1, True)):  # boom gates: one snapped, one up
        g.set(3, 1, 2 * s, B('red_concrete')); g.set(3, 2, 2 * s, B('polished_blackstone_wall'))
        if up:
            for k in range(5): g.set(3, 3 + k, 2 * s, B('red_concrete' if k % 2 else 'white_concrete'))
        else:
            for k in range(1, 3): g.set(3, 2, s * (2 + k), B('white_concrete' if k % 2 else 'red_concrete'))
            g.set(5, 1, -5, B('red_concrete')); g.set(6, 1, -5, B('white_concrete'))
    # chicane and sandbag nests on the approach (east)
    for x, z in ((9, -4), (9, 2), (15, 0), (15, -2), (21, -4), (21, 3)): jersey(g, x, z, 'z', 3)
    sandbags(g, line(5, 7, 5, 10) + line(6, 10, 9, 10) + line(6, 6, 9, 6), 2); g.set(7, 1, 8, B('polished_deepslate_wall')); g.set(7, 2, 8, B('dispenser', facing='east'))
    sandbags(g, line(5, -7, 5, -10) + line(6, -10, 9, -10) + line(6, -6, 9, -6), 2, gaps=.25)
    g.barrel(6, 1, -8)
    # the queue
    for i, (x, z, c, k, w, m) in enumerate([(13, 3, 'white', 'sedan', .35, 3), (24, 3, 'red', 'wagon', .2, 3), (18, -3, 'gray', 'sedan', .9, 1), (27, -3, 'blue', 'sedan', .4, 1),
                                            (26, 7, 'yellow', 'pickup', .3, 2)]):
        g.paste(car(c, w, 20 + i, k), x, 0, z, m)
    # army side (west): trucks, tents, tower
    g.paste(humvee(3), -8, 0, 3, 3); g.paste(army_truck(4, wreck=.3), -19, 0, -2, 1)
    guard_tower(g, -6, -11, 8, 'west'); g.place((-5, 9, -11), 'rifle_case', 'south'); guard_tower(g, 14, 12, 6, 'north', roof=False)
    g.paste(army_tent(9, 5, floor=[B('spruce_planks'), B('packed_mud')]), -21, 0, 7, 2); g.paste(army_tent(8, 6, torn=.3), -13, 0, 7, 2)
    for x, z in ((-23, 9), (-23, 11), (-19, 10)): g.bed(x, 1, z, 'south', 'green')
    g.crate(-19, 1, 13, 'medical'); g.crate(-11, 1, 12, 'food'); g.barrel(-15, 1, 11); g.barrel(-15, 1, 12); g.barrel(-15, 2, 11); g.set(-12, 1, 9, B('crafting_table'))
    chainlink(g, line(-28, -14, -28, -7) + line(-27, -14, -10, -14), broken=.12); chainlink(g, line(-28, 7, -28, 15) + line(-27, 15, -3, 15), broken=.15)
    # breach in the fence where they came through
    for x in (-18, -17, -16, -15):
        for y in range(1, 5): g.set(x, y, 15, AIR)
        if r.random() < .6: trap(g, x, 1, 14, 'north', 'iron', False)
    # comms table, fuel, signs
    g.set(-23, 1, -10, B('barrel', facing='up', open='false')); g.set(-22, 1, -10, B('barrel', facing='up', open='false')); g.set(-23, 2, -10, B('barrel', facing='north', open='false'))
    g.crate(-24, 1, -11, 'weapons'); g.set(-20, 1, -11, B('red_concrete')); g.set(-19, 1, -11, B('red_concrete')); g.set(-20, 1, -12, B('red_concrete'))
    for z in (-7, 7):
        for y in (1, 2, 3): g.set(28, y, z, B('spruce_fence'))
        for a in (-1, 0, 1):
            for y in (4, 5): g.set(28, y, z + a, B('yellow_concrete'))
        g.sign(29, 5, z, 'east', ['QUARANTINE', 'ZONE AHEAD', 'STOP ENGINE'], glow=True); g.sign(29, 4, z, 'east', ['USE OF LETHAL', 'FORCE', 'AUTHORISED'])
    g.set(3, 1, 4, B('skeleton_skull', rotation='3')); g.set(11, 1, -1, B('skeleton_skull', rotation='9')); g.set(-9, 1, 0, B('skeleton_skull', rotation='13'))
    lamp_post(g, -9, -6, 'south', 6); lamp_post(g, 7, 12, 'north', 5, broken=True)
    g.paste(tank_trap(), 24, 0, 0); g.paste(tank_trap(), -26, 0, 0)
    g.swap('gray_concrete', B('black_concrete_powder'), .7, (15, 0, -7, 22, 0, 1), 3, .4)
    g.vines(.4, 5, .62); g.grow(.22)
    g.sleepers((8, 1, -6, 30, 1, 6), 9); g.sleepers((-27, 1, -12, -4, 1, 14), 8, (('walker', 6), ('armored', 2), ('runner', 1)))
    puzzles.armory(g, 12, -7)
    return g.finish()


def tank_trap():
    g = Kit('trap', 1)
    for y in (1, 2): g.set(0, y, 0, B('polished_deepslate_wall'))
    for a, c in ((1, 0), (-1, 0), (0, 1), (0, -1)): g.set(a, 1, c, B('polished_deepslate_wall'))
    return g


@site(9, 'large', 'Fallen field hospital')
def field_hospital():
    """White tents around a triage square. The dead outnumbered the beds, and the helicopters stopped coming."""
    g = Kit('field_hospital', 21); r = g.rng
    g.pave(-30, -27, 30, 27, YARD, SOIL, edge=1.0, s=6, cut=0.52)
    g.pave(-8, -24, 8, 24, TRACK, TRACK_WORN, edge=.6); g.pave(-26, -4, 26, 5, TRACK, TRACK_WORN, edge=.6)
    fl = [B('birch_planks')] * 5 + [B('white_concrete_powder')]

    def ward(x, z, k, L, seed, beds, torn=.05):
        """Wide white ward tent, 11 across, with a red cross on the roof and beds down both sides. Opens south before turning."""
        t = Kit('ward', seed); W = B('white_wool'); G2 = B('light_gray_wool')
        for c in range(-L + 1, 1):
            rib = (-c) % 4 == 0
            for a in range(-5, 6):
                t.set(a, 0, c, t.pick(fl))
                for y in range(1, 7): t.set(a, y, c, AIR)
                y = 3 if abs(a) == 5 else 4 if abs(a) == 4 else 5 if abs(a) >= 2 else 6
                cross = (abs(a) <= 1 and -L // 2 - 3 <= c <= -L // 2 + 3) or (abs(a) <= 3 and -L // 2 - 1 <= c <= -L // 2 + 1)
                if rib or t.noise(a, 0, c, 3.2) > .08 + torn: t.set(a, y, c, B('red_wool') if cross else G2 if rib else W)
                if abs(a) == 5:
                    for h in (1, 2): t.set(a, h, c, B('white_stained_glass_pane') if h == 2 and not rib and c % 2 else W)
            if c in (0, -L + 1):
                for a in range(-4, 5):
                    for h in range(1, 6):
                        lim = 3 if abs(a) == 4 else 4 if abs(a) >= 2 else 5
                        if h <= lim and not (abs(a) <= 1 and h <= 3 and c == 0) and not (a == 0 and h <= 2 and c): t.set(a, h, c, W)
            if rib and -L + 1 < c < 0: t.set(0, 5, c, B('chain', axis='y')); t.set(0, 4, c, B('lantern', hanging='true') if r.random() < .3 else B('redstone_lamp', lit='false'))
        n = 0
        for c in range(-L + 3, -2, 3):
            for side, f in ((-3, 'west'), (3, 'east')):
                if r.random() < beds:
                    t.bed(side, 1, c, f, r.choice(['white', 'white', 'light_gray', 'red'])); n += 1
                    if r.random() < .5: t.set(side + (1 if side > 0 else -1), 1, c + 1, B('iron_bars')); t.set(side + (1 if side > 0 else -1), 2, c + 1, B('glass_pane')) if r.random() < .5 else None
                    elif r.random() < .5: t.set(side + (1 if side > 0 else -1), 1, c + 1, B('brewing_stand', has_bottle_0='true', has_bottle_1='false', has_bottle_2='false'))
        g.paste(t, x, 0, z, k)
    ward(-9, -6, 1, 19, 3, .9); ward(9, 14, 3, 19, 4, .75, .12); ward(-9, 14, 1, 16, 5, .5, .22)
    for x, z in ((-24, -7), (-12, -9), (24, 12), (12, 10), (-21, 13)): g.crate(x, 1, z, 'medical')
    # operating room in a container trailer
    g.walls(12, 1, -18, 25, 5, -10, B('white_concrete')); g.fill(12, 0, -18, 25, 0, -10, B('smooth_quartz')); g.fill(12, 5, -18, 25, 5, -10, B('smooth_stone')); g.fill(13, 1, -17, 24, 4, -11, AIR)
    for x in range(12, 26):
        for z in (-18, -10): g.set(x, 1, z, B('light_blue_concrete')) if x % 13 else None; g.set(x, 4, z, B('light_blue_concrete'))
    for x in (14, 15, 21, 22): g.set(x, 2, -10, B('glass_pane')); g.set(x, 3, -10, B('glass_pane')) if r.random() < .6 else g.set(x, 3, -10, AIR)
    for a, c in ((18, -10), (12, -14)):
        g.set(a, 1, c, AIR); g.set(a, 2, c, AIR)
    g.door(18, 1, -10, 'north', 'iron_door', True)
    g.fill(16, 1, -14, 16, 1, -13, B('smooth_quartz_slab', type='top')); g.set(17, 1, -14, B('smooth_quartz_slab', type='top')); g.set(17, 1, -13, B('smooth_quartz_slab', type='top')); g.set(15, 1, -13, B('red_concrete'))
    g.set(16, 4, -13, B('redstone_lamp', lit='false')); g.set(17, 4, -13, B('redstone_lamp', lit='false'))
    for x in range(20, 25): g.set(x, 1, -17, B('smooth_quartz')); 
    for x in (20, 22, 23): g.set(x, 2, -17, B('brewing_stand', has_bottle_0=r.random() < .5, has_bottle_1='false', has_bottle_2=r.random() < .5))
    g.crate(24, 1, -12, 'medical'); g.crate(13, 1, -17, 'medical'); g.set(24, 1, -15, B('cauldron')); g.bed(21, 1, -12, 'west', 'white')
    for x in range(14, 24, 3): g.set(x, 6, -15, B('iron_trapdoor', facing='north', half='bottom', open='false', powered='false', waterlogged='false'))
    g.fill(20, 6, -13, 22, 6, -12, B('iron_block')); g.fill(20, 7, -13, 22, 7, -12, B('smooth_stone_slab', type='bottom'))
    # helipad
    for a in range(-6, 7):
        for c in range(-6, 7):
            d = math.hypot(a, c)
            if d <= 6.4:
                H = abs(a) == 2 and abs(c) <= 3 or c == 0 and abs(a) <= 2
                g.set(a, 0, -19 + c, B('white_concrete') if H or 5.2 < d <= 6.0 else g.pick(ASPHALT) if g.noise(a, 0, c, 4) < .65 else B('gray_concrete_powder'))
                g.set(a, 1, -19 + c, AIR)
    for a, c in ((-6, -19), (6, -19), (0, -13)): g.set(a, 1, c, B('redstone_torch', lit='false'))
    # rows of the dead beside the pit
    for i in range(6):
        for j in range(3):
            if r.random() < .85:
                x, z = -28 + i * 3, -23 + j * 3
                g.set(x, 1, z, B('white_carpet')); g.set(x, 1, z + 1, B('white_carpet'))
                if r.random() < .25: g.set(x, 1, z, B('skeleton_skull', rotation='8'))
    for a in range(-4, 5):
        for c in range(-3, 4):
            if a * a / 16 + c * c / 9 <= 1: g.set(-22 + a, 0, -11 + c, AIR) if abs(a) < 3 and abs(c) < 2 else g.set(-22 + a, 0, -11 + c, B('coarse_dirt')); g.set(-22 + a, -1, -11 + c, g.pick([B('coal_block'), B('bone_block', axis='y'), B('gray_concrete_powder'), B('soul_soil')]))
    # triage square: ambulance, humvee, queue barriers, decontamination arch
    amb = car('white', .15, 9, 'van')
    for x in (-1, 1): amb.set(x, 1, 0, B('red_concrete')); amb.set(x, 1, -1, B('red_concrete'))
    g.paste(amb, 3, 0, 3, 1); g.paste(car('white', .5, 10, 'van'), -4, 0, 20, 2); g.paste(humvee(8, True, .2), 16, 0, 22, 3)
    for z in (-1, 2): 
        for x in range(15, 23): g.set(x, 1, z, B('iron_bars')) if r.random() < .8 else None
    for s in (-3, 3):
        for y in (1, 2, 3): g.set(s, y, 24, B('yellow_concrete'))
    for x in range(-3, 4): g.set(x, 4, 24, B('yellow_concrete') if x % 2 else B('black_concrete')); 
    g.sign(0, 4, 25, 'south', ['TRIAGE', 'BITES: LEFT', 'OTHERS: RIGHT'], glow=True)
    chainlink(g, line(-29, 25, -4, 25) + line(4, 25, 29, 25), broken=.1); chainlink(g, line(29, -24, 29, 24), broken=.2); chainlink(g, line(-29, 24, -29, -25), broken=.1)
    for x, z in ((5, -8), (6, -8), (5, -9)): g.barrel(x, 1, z)
    g.set(7, 1, -8, B('white_wool')); g.crate(5, 2, -8, 'utility'); g.crate(16, 1, 18, 'weapons'); g.crate(-20, 1, 18, 'food')
    flood_light(g, 8, 7); flood_light(g, -8, -13); flood_light(g, 20, -4)
    generator(g, 26, -7); generator(g, 23, -7); pallets(g, 9, -6, 3); pallets(g, 18, 20, 3, mats=[B('barrel', facing='up', open='false'), B('white_wool')]); pallets(g, -27, 20, 2)
    g.paste(army_tent(8, 12, 'white', torn=.1, floor=fl), -24, 0, 1, 1); g.paste(army_tent(8, 13, floor=fl), 25, 0, 6, 0); g.paste(army_tent(8, 14, torn=.2, floor=fl), -13, 0, -10, 0)
    for x in (24, 26): g.bed(x, 1, 0, 'north', 'green')
    g.crate(24, 1, 3, 'food')
    g.vines(.35, 5, .66); g.grow(.25)
    g.sleepers((-27, 1, -10, -10, 1, 20), 12, (('walker', 6), ('bloater', 1)), True); g.sleepers((10, 1, -17, 28, 1, 18), 9); g.sleepers((-8, 1, -14, 8, 1, 22), 6)
    return g.finish()


@site(11, 'small', 'Downed helicopter', 'any')
def helicopter():
    """An evacuation flight that came down short. A gouge through the trees leads to the wreck."""
    g = Kit('helicopter', 31); r = g.rng
    # the scar: a trench along z, ploughed earth to both sides
    for z in range(-20, 21):
        for x in range(-13, 14):
            w = 4.5 if z < 0 else 4.5 + z * .22
            d = abs(x) + (g.noise(x, 0, z, 4) - .5) * 5
            if d < w: g.set(x, 0, z, AIR if d < w - 2.4 and -18 < z < 10 else g.pick([B('coarse_dirt')] * 3 + [B('dirt')] * 2 + [B('gravel')])); g.set(x, -1, z, g.pick([B('coarse_dirt')] * 3 + [B('dirt'), B('gravel')])) 
            elif d < w + 5: g.set(x, 0, z, g.pick([B('coarse_dirt')] + [B('grass_block')] * 4)); (g.set(x, 1, z, g.pick([B('coarse_dirt'), B('dirt')])) if w + .2 < d < w + 1.5 and r.random() < .6 and z > -16 else None)
    h = Kit('heli', 5)
    OL = [B('green_terracotta')] * 5 + [B('gray_terracotta')]
    for z in range(-9, 8):                                      # fuselage: 5 wide, 5 tall, hollow
        nose = z > 4
        for x in range(-2, 3):
            for y in range(1, 6):
                e = abs(x) == 2 or y in (1, 5)
                corner = abs(x) == 2 and y in (1, 5)
                if corner: continue
                if z >= 6 and (y > 3 or abs(x) == 2) or z == 7 and (abs(x) == 2 or y == 1): continue
                if e or z == -9 or z >= 6: h.set(x, y, z, h.pick(OL))
                else: h.set(x, y, z, AIR)
        for x in (-1, 0, 1):
            if z < 6: h.set(x, 1, z, B('polished_deepslate'))
        if z < 5:
            for s in (-2, 2): h.slab(s, 5, z, 'polished_tuff')
    for x in (-2, 2):                                           # side doors and cockpit glass
        for z in range(-2, 2):
            for y in (2, 3, 4): h.set(x, y, z, AIR)
        for z in (3, 4): h.set(x, 3, z, B('gray_stained_glass')); 
        h.set(x, 4, 4, B('gray_stained_glass'))
        for z in (-6, -4): h.set(x, 3, z, B('gray_stained_glass_pane'))
    for x in (-1, 0, 1): h.set(x, 4, 5, B('gray_stained_glass')); h.set(x, 3, 6, B('gray_stained_glass')) if x != 1 else h.set(x, 3, 6, AIR); h.stair(x, 5, 5, 'polished_tuff', 'north')
    for x in (-1, 1): h.stair(x, 2, 4, 'polished_blackstone', 'north'); h.stair(x, 2, -7, 'polished_blackstone', 'south')
    for x in (-1, 0, 1):                                        # engine deck
        for z in range(-7, 3): h.set(x, 6, z, h.pick(OL) if abs(x) == 0 or z in (-6, -5, 0, 1) else B('polished_tuff_slab', type='bottom'))
    for x in (-1, 1): h.set(x, 6, -7, B('polished_blackstone')); h.set(x, 6, 2, B('iron_bars'))
    h.set(0, 7, -2, B('polished_deepslate')); h.set(0, 8, -2, B('polished_deepslate'))
    for a in range(1, 13):                                      # rotor blades: two whole, one bent, one snapped off
        h.set(a, 8 - (a > 6) - (a > 9), -2, B('polished_deepslate_slab', type='bottom'))
        if a < 11: h.set(0, 8, -2 - a, B('polished_deepslate_slab', type='bottom'))
        if a < 5: h.set(-a, 8, -2, B('polished_deepslate_slab', type='bottom'))
        if a < 9: h.set(0, 8 - (a > 4) , -2 + a, B('polished_deepslate_slab', type='bottom'))
    for z in range(-2, 5): h.set(3, 1, z, B('polished_deepslate_slab', type='bottom'))
    g.paste(h, 0, -1, 4)
    for i, z in enumerate(range(-9, -19, -1)):                  # tail boom broken off behind, lying twisted
        x = 2 + i // 3
        for a in (0, 1):
            for y in (0, 1): g.set(x + a, y, z, g.pick(OL)) if not (i == 0 and r.random() < .5) else None
        g.slab(x, 2, z, 'polished_tuff')
    for y in range(2, 6): g.set(5, y, -18, g.pick(OL)); g.set(5, y, -17, g.pick(OL)) if y < 4 else None
    for a in (-2, -1, 1, 2): g.set(6, 4, -18 + a, B('polished_deepslate_slab', type='bottom')); g.set(6, 4 + (1 if a > 0 else -1), -18, B('iron_bars'))
    g.set(6, 4, -18, B('polished_deepslate'))
    for i in range(7): g.set(-9 + i, 1 if r.random() < .8 else 0, -6 - i // 3, B('polished_deepslate_slab', type='bottom'))   # thrown blade
    g.swap(['green_terracotta', 'gray_terracotta'], [B('black_terracotta'), B('gray_concrete_powder'), B('coal_block')], .8, (-3, -1, -7, 3, 8, 0), 3.5, .5)
    g.swap(['coarse_dirt', 'dirt', 'grass_block', 'gravel'], [B('gray_concrete_powder'), B('coal_block'), B('black_concrete_powder'), B('soul_soil')], .7, (-9, -1, -12, 9, 1, 8), 4, .5)
    for x, z in ((3, -6), (-3, -5)): g.set(x, 0, z, B('magma_block')) ; g.set(x, 1, z, B('campfire', lit='true', signal_fire='true', facing='north', waterlogged='false'))
    # snapped trees along the approach
    for x, z, hh in ((-7, -17, 4), (8, -14, 3), (-9, -9, 6), (10, -3, 5)):
        g.set(x, 0, z, B('dirt')); g.tree(x, 1, z, hh, dead=True)
    for i in range(7): g.set(-12 + i, 1, -13 + i // 3, B('oak_log', axis='x'))
    # last stand: crates and a half circle of bags facing south
    sandbags(g, [(x, z) for x, z in ring(0, 11, 6, [(130, 230)])], 2, gaps=.15)
    g.crate(-1, 1, 10, 'weapons'); g.crate(2, 1, 12, 'medical'); g.crate(0, 1, 0, 'weapons'); g.barrel(1, 1, 10); g.set(-2, 1, 13, B('skeleton_skull', rotation='2')); g.set(3, 1, 10, B('skeleton_skull', rotation='7'))
    g.set(0, 1, 14, B('campfire', lit='false', signal_fire='false', facing='north', waterlogged='false')); g.crate(-8, 1, 3, 'utility')
    for a, c in ((-6, 8), (-7, 8)): g.set(a, 1, c, B('orange_wool'))
    g.grow(.3); g.sleepers((-12, 1, -12, 12, 1, 18), 7, (('walker', 5), ('armored', 1), ('runner', 1)))
    return g.finish()


@site(8, 'large', 'Hidden bunker', 'any')
def bunker():
    """A concrete hatch house in an empty field. Two levels down, the lights are still on and the command staff still walk the halls."""
    g = Kit('bunker', 131); r = g.rng
    C = [B('light_gray_concrete')] * 5 + [B('smooth_stone')]; S = [B('gray_concrete')] * 4 + [B('polished_deepslate')]; F = [B('polished_andesite')] * 4 + [B('smooth_stone')]
    g.pave(-22, -20, 22, 20, YARD, SOIL, edge=1, s=6, cut=.62)
    A, D = -9, -17                                             # floor heights of level 1 and level 2
    # solid shell first, so caves never cut into the rooms
    g.fill(-20, A - 1, -16, 20, A + 7, 16, C); g.fill(-15, D - 1, -14, 15, A - 1, 14, C)
    for x in range(-21, 22):
        for z in range(-18, 19): 
            if (x, -1, z) not in g.cells and g.cells.get((x, 0, z)): g.set(x, -1, z, B('dirt'))
    def room(x0, z0, x1, z1, y, h=4, fl=F, wall=C):
        g.fill(x0 - 1, y, z0 - 1, x1 + 1, y, z1 + 1, fl); g.walls(x0 - 1, y + 1, z0 - 1, x1 + 1, y + h, z1 + 1, wall); g.fill(x0, y + 1, z0, x1, y + h, z1, AIR)
    def gap(x, y, z, axis, w=2, h=3):
        for i in range(w):
            for k in range(1, h + 1): g.set(x + (i if axis == 'x' else 0), y + k, z + (i if axis == 'z' else 0), AIR)
    def stripe(x0, z0, x1, z1, y, c):
        for x in range(x0 - 1, x1 + 2):
            for z in range(z0 - 1, z1 + 2):
                if (x in (x0 - 1, x1 + 1) or z in (z0 - 1, z1 + 1)) and is_full(g.get(x, y + 2, z)): g.set(x, y + 2, z, B(c))
    def lights(x0, z0, x1, z1, y, lit=.6):
        for x in range(x0 + 1, x1 + 1, 4):
            for z in range(z0 + 1, z1 + 1, 4): g.set(x, y, z, B('ochre_froglight', axis='y') if r.random() < lit else B('redstone_lamp', lit='false'))
    # ---- level 1: entry hall, guard post, barracks, mess, medbay
    halls = (-18, -1, 18, 1); room(*halls, A); lights(*halls, A + 5)
    R1 = dict(barracks=(-18, -14, -6, -4), mess=(-3, -14, 8, -4), med=(11, -14, 18, -4), store=(-18, 4, -8, 14), gen=(5, 4, 18, 14))
    for k, q in R1.items(): room(*q, A, wall=C); lights(*q, A + 5, .45)
    room(-5, 4, 2, 14, A)                                      # stair hall
    for x, z in ((-12, -2), (2, -2), (14, -2), (-13, 2), (-2, 2), (10, 2)): gap(x, A, z, 'x'); gap(x, A, z - (1 if z < 0 else -1), 'x')
    stripe(*halls, A, 'yellow_terracotta'); stripe(*R1['barracks'], A, 'green_terracotta'); stripe(*R1['mess'], A, 'orange_terracotta'); stripe(*R1['med'], A, 'red_terracotta'); stripe(*R1['store'], A, 'blue_terracotta'); stripe(*R1['gen'], A, 'black_terracotta')
    for x in range(-18, -6, 3):
        for z, f in ((-13, 'north'), (-9, 'north'), (-6, 'south')):
            if z == -6 and x == -12: continue
            g.bed(x, A + 1, z, f, 'green')
            g.set(x + 1, A + 1, z, B('barrel', facing='up', open='false')) if r.random() < .5 else None
    for x in (-2, 2, 6):
        g.fill(x, A + 1, -11, x + 1, A + 1, -7, B('smooth_stone_slab', type='top'))
        for z in range(-11, -6):
            if r.random() < .6: g.stair(x - 1, A + 1, z, 'polished_andesite', 'west') if r.random() < .8 else None
    g.fill(-3, A + 1, -14, 8, A + 1, -14, B('smooth_stone'));
    for x, b in ((-2, B('smoker', facing='south', lit='false')), (0, B('water_cauldron', level='2')), (4, B('blast_furnace', facing='south', lit='false'))): g.set(x, A + 1, -14, b)
    for z in (-13, -10, -7): g.bed(17, A + 1, z, 'west', 'white')
    g.crate(12, A + 1, -14, 'medical'); g.crate(18, A + 1, -5, 'medical'); g.set(13, A + 1, -14, B('brewing_stand', has_bottle_0='true', has_bottle_1='true', has_bottle_2='false')); g.crate(8, A + 1, -13, 'food'); g.crate(-7, A + 1, -14, 'utility')
    for x in range(-17, -8, 3):
        for z in range(5, 14):
            if z % 4 == 0: continue
            for y in (1, 2, 3): g.set(x, A + y, z, r.choice([B('barrel', facing='west', open='false'), B('white_wool'), B('smooth_stone_slab', type='top'), B('smooth_stone_slab', type='top'), B('light_gray_wool')]))
    g.crate(-9, A + 1, 13, 'food'); g.crate(-18, A + 1, 13, 'utility'); g.crate(-12, A + 1, 13, 'food')
    for x in (7, 11, 15):                                      # generators with pipes to the ceiling
        g.fill(x, A + 1, 8, x + 1, A + 2, 11, B('yellow_concrete')); g.fill(x, A + 3, 8, x + 1, A + 3, 11, B('polished_blackstone_slab', type='bottom')); g.set(x, A + 1, 12, B('blast_furnace', facing='south', lit='true' if x == 11 else 'false')); g.fill(x, A + 3, 9, x, A + 4, 9, B('waxed_copper_block')); 
    g.fill(6, A + 4, 13, 17, A + 4, 13, B('waxed_cut_copper')); g.crate(18, A + 1, 5, 'utility')
    # ---- way in: hatch house, then a switchback stair down the entry shaft
    room(-5, 5, 2, 14, A, 8 + 1, wall=S)
    for y in range(A + 1, 1): g.fill(-5, y, 5, 2, y, 14, AIR)
    g.walls(-6, A + 1, 4, 3, 0, 15, S); gap(-2, A, 4, 'x'); gap(-2, A, 3, 'x')
    for i in range(5):                                         # lower flight climbs east along z 6..7, upper flight climbs west along z 11..12
        for z in (6, 7): g.stair(-4 + i, A + 1 + i, z, 'polished_andesite', 'east'); g.set(-4 + i, A + i, z, B('smooth_stone')) if i else None
        for z in (11, 12): g.stair(0 - i, A + 6 + i - 0, z, 'polished_andesite', 'west') if i < 4 else None; g.set(0 - i, A + 5 + i, z, B('smooth_stone')) if i < 4 else None
    g.fill(1, A + 5, 6, 2, A + 5, 12, B('smooth_stone')); g.fill(0, A + 6, 8, 0, A + 6, 10, B('iron_bars'))
    g.fill(-5, 0, 11, -4, 0, 12, B('smooth_stone')); g.fill(-5, 0, 13, 2, 0, 14, B('smooth_stone')); g.fill(-5, 0, 5, 2, 0, 10, B('smooth_stone')); g.fill(-4, -1, 11, -4, -1, 12, B('smooth_stone')); g.fill(-3, 0, 11, 0, 0, 12, AIR); g.fill(1, 0, 11, 2, 0, 12, B('smooth_stone'))
    g.walls(-6, 1, 4, 3, 4, 15, S); g.fill(-5, 1, 5, 2, 4, 14, AIR); g.fill(-7, 5, 3, 4, 5, 16, B('smooth_stone')); g.fill(-6, 6, 4, 3, 6, 15, B('smooth_stone_slab', type='bottom'))
    for x in range(-3, 1):                                     # blast door, peeled open
        for y in (1, 2, 3): g.set(x, y, 15, AIR)
        g.set(x, 4, 15, B('yellow_concrete') if x % 2 else B('black_concrete'))
    for y in (1, 2, 3): g.set(-4, y, 15, B('iron_block')); g.set(-4, y, 16, B('iron_block')); g.set(-4, y, 17, B('iron_block')) if y < 3 else None
    g.set(1, 1, 16, B('iron_block')); g.set(2, 1, 17, B('iron_block'))
    for x in range(-2, 1, 2): g.set(x, 1, 13, B('iron_bars'))
    # ---- level 2 through the mess-side lift shaft stair: command, armoury, cells
    halls2 = (-13, -1, 13, 1); room(*halls2, D); lights(*halls2, D + 5, .7)
    R2 = dict(command=(-13, -12, 3, -4), armoury=(6, -12, 13, -4), lab=(-13, 4, -2, 12), server=(1, 4, 13, 12))
    for k, q in R2.items(): room(*q, D); lights(*q, D + 5, .55)
    for x, z in ((-6, -2), (9, -2), (-4, 2), (6, 2)): gap(x, D, z, 'x'); gap(x, D, z - (1 if z < 0 else -1), 'x')
    stripe(*halls2, D, 'red_terracotta'); stripe(*R2['command'], D, 'blue_terracotta'); stripe(*R2['armoury'], D, 'green_terracotta'); stripe(*R2['lab'], D, 'white_terracotta'); stripe(*R2['server'], D, 'cyan_terracotta')
    # stairs between the levels: west end of both halls
    for i in range(8):
        for z in (0, 1):
            x = -5 - i; g.stair(x, D + 1 + i, z, 'polished_andesite', 'west')
            for h in range(1, 4): g.set(x, D + 1 + i + h, z, AIR)
            for k in range(D + 1, D + 1 + i): g.set(x, k, z, B('smooth_stone'))
    g.set(-8, A + 1, 0, B('iron_bars')); g.set(-8, A + 1, 1, B('iron_bars'))
    # command room: map table, screens, desks
    g.fill(-8, D + 1, -9, -3, D + 1, -7, B('dark_oak_planks')); 
    for x in range(-8, -2):
        for z in range(-9, -6): g.set(x, D + 2, z, B(r.choice(['green_carpet', 'lime_carpet', 'light_blue_carpet', 'green_carpet', 'red_carpet'])))
    for x in range(-12, 3):
        for y in (2, 3, 4): g.set(x, D + y, -13, B('black_concrete') if (x + 12) % 5 == 4 or y == 5 else r.choice([B('sea_lantern'), B('black_stained_glass'), B('light_blue_stained_glass'), B('black_stained_glass')]))
        if (x + 12) % 3 == 0: desk(g, x, D + 1, -11, 'south', 'polished_andesite')
    for x, z in ((-9, -8), (-2, -8), (-6, -6), (-5, -10)): g.stair(x, D + 1, z, 'dark_oak', {-9: 'west', -2: 'east', -6: 'south', -5: 'north'}[x])
    g.crate(2, D + 1, -5, 'utility')
    # armoury racks and lab tanks
    for z in range(-11, -5, 2):
        for x in (7, 8, 11, 12): g.set(x, D + 1, z, B('polished_deepslate')); g.set(x, D + 2, z, B('iron_trapdoor', facing='south', half='bottom', open='true', powered='false', waterlogged='false'))
    for x, z in ((6, -12), (9, -12), (10, -12), (13, -12), (13, -4)): g.crate(x, D + 1, z, 'weapons')
    for x in (-12, -8, -4):
        g.set(x, D + 1, 11, B('polished_deepslate')); g.set(x, D + 4, 11, B('polished_deepslate')); g.set(x, D + 2, 11, B('lime_stained_glass')); g.set(x, D + 3, 11, B('lime_stained_glass') if x != -8 else AIR)
    g.fill(-12, D + 1, 5, -9, D + 1, 5, B('smooth_quartz')); g.set(-11, D + 2, 5, B('brewing_stand', has_bottle_0='true', has_bottle_1='false', has_bottle_2='true')); g.crate(-13, D + 1, 8, 'medical'); g.crate(-3, D + 1, 4, 'medical')
    for x in range(2, 13, 3):
        for z in range(6, 11):
            for y in (1, 2, 3): g.set(x, D + y, z, B('polished_blackstone') if y == 2 or r.random() < .5 else r.choice([B('observer', facing='west', powered='false'), B('chiseled_deepslate')]))
    g.crate(13, D + 1, 12, 'utility')
    # surface: fence, vents, aerial, buried truck, warning signs
    for x, z in ((-14, -8), (12, -10), (9, 9)): g.fill(x, 1, z, x + 1, 2, z + 1, B('light_gray_concrete')); g.fill(x, 3, z, x + 1, 3, z + 1, B('smooth_stone_slab', type='bottom')); trap(g, x, 2, z + 2, 'south', 'iron'); trap(g, x + 1, 2, z + 2, 'south', 'iron')
    for y in range(6, 15): g.set(2, y, 6, B('iron_bars'))
    g.set(2, 15, 6, B('lightning_rod', facing='up', powered='false')); 
    for q in (-1, 1): g.set(2 + q, 11, 6, B('iron_bars')); g.set(2, 13, 6 + q, B('iron_bars'))
    pts = line(-19, -17, 19, -17) + line(19, -16, 19, 19) + line(-19, -16, -19, 19) + line(-18, 19, -5, 19) + line(3, 19, 18, 19)
    chainlink(g, pts, broken=.14); g.sign(5, 2, 20, 'south', ['US GOVERNMENT', 'PROPERTY', 'NO TRESPASSING']) if not is_air(g.get(5, 2, 19)) else None
    g.sign(1, 2, 16, 'south', ['AUTHORISED', 'PERSONNEL', 'ONLY']); g.paste(humvee(4, True, .35), 10, 0, 1, 3); g.paste(army_truck(5, wreck=.5), -12, 0, 10, 0)
    sandbags(g, line(-8, 17, -5, 18) + line(2, 18, 5, 17), 2); g.set(-1, 1, 17, B('skeleton_skull', rotation='1')); fir(g, -15, -13, 8); fir(g, 15, 14, 9); g.shrub(5, 1, -13, 2)
    # a cave-in broke the store room wall
    g.blast(-19, A + 3, 9, 3.2, keep=lambda x, y, z: x < -20 or y <= A); g.rubble(-17, A + 1, 9, 2, RUBBLE, 2)
    g.vines(.35, 4, .62); g.webs((-18, A + 1, -14, 18, A + 4, 14), .2); g.webs((-13, D + 1, -12, 13, D + 4, 12), .2); g.grow(.3)
    g.sleepers((-18, A + 1, -14, 18, A + 1, 14), 14, (('walker', 5), ('armored', 3))); g.sleepers((-13, D + 1, -12, 13, D + 1, 12), 14, (('walker', 3), ('armored', 4), ('runner', 1))); g.sleepers((-18, 1, -16, 18, 1, 18), 5)
    return g.finish()


@site(6, 'large', 'Overrun army base')
def military_base():
    """Fort Halden held for eleven weeks. The last order on the board says: burn the fuel, leave the armour."""
    g = Kit('military_base', 191); r = g.rng
    g.pave(-44, -40, 44, 40, YARD, SOIL, edge=1, s=8, cut=.6)
    AP = [B('light_gray_concrete')] * 10 + [B('smooth_stone')]
    g.pave(-36, -4, 36, 8, AP, WALK_WORN, edge=.3, s=6, cut=.7, crack=.025); g.pave(-34, -34, -4, -3, AP, WALK_WORN, edge=.3, s=6, cut=.72, crack=.02); g.pave(-4, 8, 4, 40, ASPHALT, ASPHALT_WORN, s=5, cut=.7, crack=.03)
    # ---- perimeter: baskets, wire, four towers, gate to the south
    for pts in (line(-41, -38, 41, -38), line(41, -37, 41, 37), line(-41, -37, -41, 37), line(-40, 37, -6, 37) + line(6, 37, 40, 37)):
        for i, (x, z) in enumerate(pts):
            if -38 < z < 37 and x > 0 and 4 < z < 13: continue   # the breach on the east side
            for y in (1, 2): g.set(x, y, z, g.pick([B('sandstone')] * 4 + [B('smooth_sandstone'), B('packed_mud')]))
            for y in (3,): g.set(x, y, z, B('iron_bars')) if r.random() < .85 else None
            if i % 6 == 0: g.set(x, 3, z, B('andesite_wall')); g.set(x, 4, z, B('andesite_wall'))
    g.rubble(41, 1, 8, 5, [B('sandstone'), B('packed_mud'), B('smooth_sandstone')], 2, .7); g.paste(car('gray', .9, 3, 'van'), 39, 0, 8, 1)
    for x, z, l in ((-36, 32, 'north'), (36, 32, 'north'), (-36, -33, 'south'), (36, -33, 'south')): guard_tower(g, x, z, 9, l); g.crate(x + 1, 10, z + (-1 if l == 'south' else 1), 'weapons')
    for s in (-1, 1):
        g.walls(s * 8 - 2, 1, 33, s * 8 + 2, 4, 36, B('smooth_stone')); g.fill(s * 8 - 1, 1, 34, s * 8 + 1, 4, 35, AIR); g.fill(s * 8 - 3, 5, 32, s * 8 + 3, 5, 37, B('smooth_stone_slab', type='bottom')); g.fill(s * 8 - 1, 3, 36, s * 8 + 1, 3, 36, AIR); g.fill(s * 8, 1, 33, s * 8, 2, 33, AIR)
    for x in range(-5, 1): g.set(x, 2, 37, B('red_concrete' if x % 2 else 'white_concrete'))
    g.set(-5, 1, 37, B('polished_blackstone')); g.set(5, 1, 37, B('polished_blackstone')); 
    for k in range(5): g.set(5, 2 + k, 37, B('red_concrete' if k % 2 else 'white_concrete'))
    g.fill(12, 1, 39, 26, 1, 39, B('smooth_stone')); g.fill(11, 2, 39, 27, 8, 39, B('green_terracotta')); g.text(12, 3, 39, 'ARMY', B('smooth_sandstone'))
    # ---- hangar: 25 wide, 28 deep, one parked helicopter
    quonset(g, -21, -5, 12, 28, [B('light_gray_concrete')] * 4 + [B('light_gray_concrete_powder')], AP, ribs=6, door=9)
    for x in range(-30, -11): 
        for y in (9, 10): g.set(x, y, -5, B('light_gray_concrete')) if math.hypot(x + 21, y) < 12 else None
    for x in (-29, -28, -14, -13): 
        for y in range(1, 9): g.set(x, y, -5, B('yellow_concrete') if y == 1 else B('light_gray_concrete')) if math.hypot(x + 21, y) < 12 else None
    g.paste(blackhawk(3), -21, 0, -17, 0)
    g.prize((-21, 3, -22), 'military_crate', 'south')          # inside the helicopter, at the end of the jump through its door
    for z in (-28, -25, -10): g.barrel(-31, 1, z); g.barrel(-31, 1, z + 1); g.barrel(-31, 2, z)
    g.crate(-12, 1, -30, 'utility'); g.crate(-13, 1, -30, 'utility'); g.crate(-30, 1, -31, 'weapons'); g.crate(-29, 1, -31, 'weapons'); g.set(-11, 1, -20, B('anvil', facing='north')); g.set(-11, 1, -22, B('smithing_table')); g.set(-11, 1, -24, B('blast_furnace', facing='west', lit='false'))
    for z in (-26, -18, -10): g.set(-21, 12, z, B('redstone_lamp', lit='false'))
    # ---- command block with a radar dome on the roof (north-east)
    x0, x1, z0, z1 = 4, 22, -34, -20
    top = shell(g, x0, z0, x1, z1, 2, 5, [B('light_gray_concrete')] * 9 + [B('andesite')], B('polished_andesite'), 'gray_stained_glass_pane', B('green_terracotta'), bay=4, broken=.4, boarded=.2, parapet=B('light_gray_concrete'))
    IN = B('white_terracotta')
    for f in (0, 1):
        b = f * 5; wall_x(g, x0 + 1, x1 - 1, -27, b + 1, b + 4, IN, doors=(7, 17), door='spruce_door'); wall_z(g, 13, z0 + 1, -28, b + 1, b + 4, IN, doors=(-30,))
    for x in (12, 13): g.fill(x, 1, z1, x, 3, z1, AIR)
    flight(g, 15, 1, -23, 'east', 5, 'polished_andesite', 2, B('smooth_stone'))
    for x, z in ((6, -31), (10, -31), (16, -31), (19, -31), (6, -24)): desk(g, x, 1, z, 'south')
    g.fill(8, 6, -32, 11, 6, -30, B('dark_oak_planks'))
    for x in range(8, 12):
        for z in range(-32, -29): g.set(x, 7, z, B(r.choice(['green_carpet', 'lime_carpet', 'light_blue_carpet', 'red_carpet'])))
    for x in range(15, 21): g.set(x, 7, z0 + 1, r.choice([B('sea_lantern'), B('black_concrete'), B('black_concrete')])); g.set(x, 6, z0 + 1, B('polished_deepslate'))
    desk(g, 16, 6, -31, 'south'); desk(g, 19, 6, -31, 'south'); g.crate(20, 6, -28, 'weapons'); g.crate(5, 6, -33, 'utility'); g.crate(20, 1, -33, 'medical'); g.crate(5, 6, -21, 'medical')
    for y in range(6, top + 2): g.set(5, y, -24, B('ladder', facing='east')); 
    g.set(5, top, -24, B('ladder', facing='east')); g.set(5, top + 1, -24, AIR)
    for x in range(-5, 6):
        for z in range(-5, 6):
            for y in range(0, 6):
                d = math.sqrt(x * x + z * z + (y * 1.0) ** 2)
                if 3.9 < d <= 5.1: g.set(15 + x, top + 1 + y, -27 + z, B('white_concrete')) if g.noise(x, y, z, 2.5) > .2 else None
    for y in range(1, 9): g.set(6, top + y, -32, B('iron_bars'))
    g.set(6, top + 9, -32, B('lightning_rod', facing='up', powered='false'))
    # ---- three barracks huts and a mess (east side)
    for i, z in enumerate((-13, 16, 27)):
        quonset(g, 13, z, 4, 21, [B('green_terracotta')] * 5 + [B('green_concrete_powder')], [B('spruce_planks')], axis='-x', ribs=5)
        for k in range(16, 32, 3):
            for s, f in ((-1, 'north'), (1, 'south')):
                if i < 2 and r.random() < .85: g.bed(k, 1, z + s * 2, f, 'green'); g.set(k + 1, 1, z + s * 3, B('barrel', facing='up', open='false')) if r.random() < .5 else None
                elif i == 2 and k % 2: g.fill(k, 1, z + s, k + 2, 1, z + s, B('spruce_slab', type='top'))
        g.crate(31, 1, z, ('weapons', 'medical', 'food')[i]); g.sleepers((14, 1, z - 3, 32, 1, z + 3), 4, (('walker', 2), ('armored', 3)), True)
    # ---- motor pool (south-west): tanks, trucks, launcher
    g.pave(-34, 11, -8, 33, AP, WALK_WORN, edge=.4, s=6, cut=.7)
    g.paste(tank(2), -29, 0, 17, 0); g.paste(tank(3, .5), -19, 0, 18, 0); g.paste(humvee(2, True, .1), -11, 0, 17, 0); g.paste(army_truck(3, wreck=.2), -29, 0, 0, 1); g.paste(army_truck(6, load=False, wreck=.5), 24, 0, 2, 3)
    sam = army_truck(8, cover=False, load=False)
    for x in (-1, 0, 1):
        for i in range(7): sam.set(x, 4 + (i + 1) // 2, i - 6 + 0, B('white_concrete') if i < 6 else B('red_concrete')) if x else None
    for z in (-4, -3): sam.set(0, 3, z, B('polished_deepslate')); sam.set(0, 4, z, B('polished_deepslate')); sam.set(0, 5, z, B('polished_deepslate')) if z == -3 else None
    g.paste(sam, -20, 0, 29, 3)
    g.walls(-34, 1, 24, -30, 3, 32, B('iron_bars')); g.set(-30, 1, 28, AIR); g.set(-30, 2, 28, AIR)
    for z in range(25, 32, 2):
        for x in (-33, -32): g.set(x, 1, z, B('red_concrete')); g.set(x, 2, z, B('red_concrete')) if r.random() < .6 else None
    # parade ground: flag, stands, sandbag nests, a burnt helicopter pad
    for y in range(1, 14): g.set(0, y, -10, B('andesite_wall'))
    g.fill(1, 11, -10, 5, 13, -10, B('red_wool')); g.fill(1, 12, -10, 4, 12, -10, B('white_wool')); g.fill(1, 13, -10, 2, 13, -10, B('blue_wool')); g.set(5, 11, -10, AIR); g.set(5, 12, -10, AIR)
    sandbags(g, ring(0, 14, 4, [(150, 210)]), 2); g.set(0, 1, 14, B('polished_deepslate')); g.set(0, 2, 14, B('polished_deepslate_wall')); g.set(0, 3, 14, B('dispenser', facing='south')); g.crate(1, 1, 13, 'weapons')
    sandbags(g, line(30, 1, 30, 11) + line(27, 12, 30, 12), 2, gaps=.15); g.set(28, 1, 6, B('dispenser', facing='east')); g.crate(28, 1, 9, 'weapons')
    flood_light(g, -6, -4, 7); flood_light(g, 8, 10, 7); generator(g, 25, -30); generator(g, 28, -30, color='green'); pallets(g, 24, -24, 4, mats=[B('barrel', facing='up', open='false'), B('green_terracotta')]); pallets(g, -8, 34, 1)
    g.crate(31, 1, -31, 'utility')
    g.swap(['light_gray_concrete', 'smooth_stone'], [B('gray_concrete_powder'), B('black_concrete_powder')], .7, (18, 0, -6, 36, 0, 10), 4, .5)
    g.set(10, 1, 3, B('skeleton_skull', rotation='1')); g.set(-6, 1, 5, B('skeleton_skull', rotation='8')); g.set(33, 1, 8, B('skeleton_skull', rotation='4'))
    g.vines(.35, 5, .63, skip=('green_terracotta', 'smooth_sandstone')); g.webs((x0 + 1, 1, z0 + 1, x1 - 1, 9, z1 - 1), .25); g.grow(.25)
    g.sleepers((-32, 1, -32, -10, 1, -6), 9, (('walker', 3), ('armored', 3))); g.sleepers((x0 + 1, 1, z0 + 1, x1 - 1, 1, z1 - 1), 5, (('walker', 2), ('armored', 2))); g.sleepers((x0 + 1, 6, z0 + 1, x1 - 1, 6, z1 - 1), 5, (('armored', 1),), True); g.sleepers((-38, 1, -4, 40, 1, 34), 18, (('walker', 6), ('armored', 3), ('brute', 1)))
    return g.finish()
