"""Town landmarks: churches, police, schools, prisons."""
import math
from kit import AIR, B, DIRS, Kit, is_air, bid
from parts import *
from . import site


def gable(g, x0, x1, z0, z1, y, stair, over=1, fill=None):
    """Pitched roof with its ridge along z. fill closes the two gable ends."""
    n = (x1 - x0) // 2 + 1 + over
    for i in range(n):
        a, b = x0 - over + i, x1 + over - i
        if a > b: break
        for z in range(z0 - over, z1 + over + 1):
            if a == b: g.slab(a, y + i, z, stair) if False else g.set(a, y + i, z, B(stair + '_slab', type='bottom'))
            else: g.stair(a, y + i, z, stair, 'east'); g.stair(b, y + i, z, stair, 'west')
        if fill:
            for z in (z0, z1):
                for x in range(max(a + 1, x0), min(b - 1, x1) + 1): g.set(x, y + i, z, g.pick(fill))


@site(10, 'small', 'Barricaded church')
def church():
    """The congregation nailed the doors shut and rang the bell. The bell is what brought them."""
    g = Kit('church', 81); r = g.rng
    g.pave(-19, -23, 19, 22, YARD, SOIL, edge=1, s=6, cut=.6); g.pave(-2, 11, 2, 22, [B('gravel')] * 3 + [B('cobblestone')], TRACK_WORN, edge=.2)
    W = B('white_concrete'); ST = [B('stone_bricks')] * 4 + [B('mossy_stone_bricks'), B('cracked_stone_bricks')]
    # nave: 13 wide, 26 long; door to the south, chancel to the north
    g.fill(-6, 0, -18, 6, 0, 8, B('spruce_planks')); g.walls(-6, 1, -18, 6, 1, 8, ST); g.walls(-6, 2, -18, 6, 7, 8, W)
    for z in range(-18, 9):
        if z % 5 == 2 or z in (-18, 8):
            for x in (-6, 6): g.fill(x, 2, z, x, 7, z, B('stripped_birch_log', axis='y')) if False else None
            for x in (-7, 7): g.fill(x, 1, z, x, 4, z, g.pick(ST)); g.stair(x, 5, z, 'stone_brick', 'east' if x < 0 else 'west')
    pal = ['red', 'blue', 'yellow', 'purple', 'light_blue', 'orange']
    for z in range(-15, 7, 5):                                         # stained windows, three wide with a pointed head
        for x in (-6, 6):
            for a in (-1, 0, 1):
                for y in range(3, 7):
                    if y == 6 and a: continue
                    broke = g.noise(x, y, z + a, 2) < .3
                    g.set(x, y, z + a, AIR if broke else B(r.choice(pal) + '_stained_glass_pane'))
            if r.random() < .6:
                for a in (-1, 0, 1): g.set(x + (1 if x < 0 else -1), r.choice([3, 4]), z + a, B('spruce_trapdoor', facing='east' if x < 0 else 'west', half='bottom', open='true', powered='false', waterlogged='false'))
    gable(g, -6, 6, -18, 8, 8, 'deepslate_tile', 1, W)
    for z in range(-16, 8, 4):                                         # tie beams
        for x in range(-5, 6): g.set(x, 8, z, B('stripped_spruce_log', axis='x'))
        g.set(0, 7, z, B('chain', axis='y')); g.set(0, 6, z, B('lantern', hanging='true') if z == -16 else B('chain', axis='y'))
    # rose window in the chancel
    for a in range(-2, 3):
        for y in range(4, 9):
            if math.hypot(a, y - 6) <= 2.3: g.set(a, y, -18, B(('yellow' if abs(a) + abs(y - 6) < 2 else r.choice(pal)) + '_stained_glass'))
    # steeple over the door: 7x7
    g.walls(-3, 1, 8, 3, 2, 14, ST); g.walls(-3, 3, 8, 3, 17, 14, W); g.fill(-2, 1, 9, 2, 17, 13, AIR); g.fill(-3, 0, 8, 3, 0, 14, B('spruce_planks'))
    for y in range(3, 18):
        for x in (-3, 3):
            for z in (8, 14): g.set(x, y, z, B('smooth_quartz'))
    for y in (9, 15): g.walls(-4, y, 7, 4, y, 15, B('smooth_quartz_slab', type='top')) if False else None
    g.fill(-2, 9, 9, 2, 9, 13, B('spruce_planks')); g.fill(-2, 14, 9, 2, 14, 13, B('spruce_planks'))
    for z in range(9, 14):
        for x in (-3, 3):
            if 10 <= z <= 12: g.fill(x, 15, z, x, 17, z, AIR); g.set(x, 15, z, B('birch_fence'))
    for x in (-1, 0, 1):
        g.fill(x, 15, 14, x, 17, 14, AIR); g.set(x, 15, 14, B('birch_fence')); g.fill(x, 15, 8, x, 17, 8, AIR); g.set(x, 15, 8, B('birch_fence'))
        for y in (11, 12): g.set(x, y, 14, B('light_blue_stained_glass_pane') if r.random() < .6 else AIR)
    g.fill(-3, 18, 8, 3, 18, 14, B('smooth_quartz')); g.set(0, 17, 11, B('bell', attachment='ceiling', facing='north', powered='false'))
    for i in range(5):                                                 # spire
        h = 4 - i
        for k in range(2):
            y = 19 + i * 2 + k
            for x in range(-h, h + 1):
                for z in range(-h, h + 1):
                    if max(abs(x), abs(z)) == h and h:
                        if k == 0 and h < 5:
                            f = 'east' if x == -h else 'west' if x == h else 'south' if z == -h else 'north'
                            g.stair(x, y, 11 + z, 'deepslate_tile', f)
                        else: (g.set(x, y, 11 + z, B('deepslate_tiles')) if max(abs(x), abs(z)) <= h - 1 or False else None)
                    elif max(abs(x), abs(z)) == h - 1 and k == 1: g.set(x, y, 11 + z, B('deepslate_tiles'))
    for y in range(27, 32): g.set(0, y, 11, B('smooth_quartz' if y > 28 else 'deepslate_tiles'))
    g.set(-1, 30, 11, B('smooth_quartz')); g.set(1, 30, 11, B('smooth_quartz'))
    for y in range(1, 15): g.set(2, y, 9, B('ladder', facing='west'))
    # doors: broken barricade
    g.fill(-1, 1, 14, 1, 3, 14, AIR); g.fill(-1, 1, 8, 1, 3, 8, AIR); g.set(-1, 1, 14, B('spruce_planks')); g.set(-1, 3, 14, B('spruce_planks')); g.set(1, 3, 14, B('spruce_slab', type='top')); g.set(0, 3, 14, B('spruce_planks'))
    for x in (-1, 0, 1): g.stair(x, 0, 15, 'stone_brick', 'north')
    # pews, some dragged to the door
    for z in range(-10, 5, 2):
        for s in (-1, 1):
            if r.random() < .2: continue
            for x in range(2, 6): g.stair(s * x, 1, z, 'spruce', 'south') if r.random() < .92 else None
    for x, z in ((-2, 6), (-1, 6), (1, 6), (2, 7), (-1, 7)): g.stair(x, 1, z, 'spruce', r.choice(['north', 'east', 'west']))
    g.set(-1, 2, 6, B('spruce_slab', type='bottom'))
    for z in range(-12, 6): g.set(0, 1, z, B('red_carpet')) if r.random() < .8 and is_air(g.get(0, 1, z)) else None
    g.fill(-5, 1, -17, 5, 1, -14, B('spruce_planks')); 
    for x in (-1, 0, 1): g.stair(x, 1, -13, 'spruce', 'north')
    g.fill(-1, 2, -16, 1, 2, -16, B('smooth_quartz')); g.set(0, 3, -16, B('candle', candles='3', lit='true', waterlogged='false')); g.set(-1, 3, -16, B('candle', candles='2', lit='false', waterlogged='false')); g.set(3, 2, -15, B('lectern', facing='south', has_book='false', powered='false'))
    g.crate(-4, 2, -16, 'food'); g.crate(4, 2, -16, 'medical'); g.crate(-2, 15, 12, 'weapons'); g.crate(-2, 10, 12, 'utility')
    for x, z in ((-4, -9), (4, -7), (-4, -3)): g.bed(x, 1, z, 'east' if x < 0 else 'west', r.choice(['white', 'brown', 'red'])) if is_air(g.get(x, 1, z)) and is_air(g.get(x + (1 if x < 0 else -1), 1, z)) else None
    # part of the roof has fallen in
    g.blast(5, 11, -4, 4.4, keep=lambda x, y, z: y < 6); g.rubble(3, 1, -4, 3, [B('deepslate_tiles'), B('spruce_planks'), B('cobbled_deepslate')], 2, .75)
    # graveyard east and west; three fresh graves
    for i, (x, z) in enumerate([(x, z) for x in (11, 14, 17) for z in range(-17, 3, 4)] + [(x, z) for x in (-16, -12) for z in range(-15, 0, 4)]):
        if r.random() < .15: continue
        g.set(x, 1, z, r.choice([B('stone_brick_wall'), B('mossy_stone_brick_wall'), B('cobblestone_slab', type='double'), B('chiseled_stone_bricks')])); 
        fresh = x < 0 and z > -8
        for k in (1, 2): g.set(x, 0, z + k, B('coarse_dirt') if fresh else B('podzol', snowy='false') if r.random() < .5 else B('grass_block'))
        if fresh: g.set(x, 1, z, B('spruce_fence'))
        elif r.random() < .3: g.set(x, 1, z + 1, r.choice([B('poppy'), B('dandelion'), B('dead_bush')]))
    g.set(-13, 0, 1, AIR); g.set(-13, 0, 2, AIR); g.set(-13, -1, 1, B('coarse_dirt')); g.set(-13, -1, 2, B('coarse_dirt')); g.set(-14, 1, 1, B('coarse_dirt')); g.set(-14, 1, 2, B('coarse_dirt'))
    for x, z in line(-18, -21, 18, -21) + line(-18, -20, -18, 16) + line(18, -20, 18, 16) + line(-18, 17, -4, 17) + line(4, 17, 18, 17):
        if r.random() < .86: g.set(x, 1, z, B('cobblestone_wall') if (x + z) % 6 == 0 else B('iron_bars'))
    g.tree(-13, 1, 9, 7, 'dark_oak_leaves', 'dark_oak_log', dead=True); g.tree(14, 1, 10, 6); g.paste(car('green', .3, 12, 'wagon'), 9, 0, 14, 1); g.paste(car('white', .5, 13), -10, 0, 20, 3)
    g.swap('white_concrete', [B('calcite'), B('diorite'), B('light_gray_concrete_powder')], .8, s=3, cut=.66)
    g.vines(.5, 5, .52, length=8); g.webs((-5, 1, -17, 5, 9, 7), .3); g.grow(.35)
    g.sleepers((-5, 1, -13, 5, 1, 6), 8, indoor=True); g.sleepers((-17, 1, -20, 17, 1, 16), 9); g.sleepers((-2, 10, 9, 2, 10, 13), 1)
    return g.finish()
