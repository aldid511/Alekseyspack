"""Town landmarks: churches, police, schools, prisons."""
import math
from kit import AIR, B, DIRS, Kit, is_air, is_full, bid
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


@site(11, 'large', 'Police station')
def police_station():
    """The department took people in until the cells were the only locked rooms left. Then they locked those too."""
    g = Kit('police_station', 121); r = g.rng
    g.pave(-27, -21, 27, 23, [B('light_gray_concrete')] * 8 + [B('smooth_stone')] * 2, WALK_WORN, edge=.8, s=5, cut=.7, crack=.025)
    g.pave(-29, 15, 29, 23, ASPHALT, ASPHALT_WORN, s=5, cut=.7, crack=.03); lane_marks(g, -28, 28, 19, color='yellow', dash=(4, 3))
    BR = [B('bricks')] * 10 + [B('granite')]; x0, x1, z0, z1 = -20, 10, -17, 5; fh = 6
    fl = lambda q: q.choice([B('light_gray_concrete')] * 4 + [B('smooth_stone')])
    top = shell(g, x0, z0, x1, z1, 2, fh, BR, fl, 'light_blue_stained_glass_pane', B('smooth_quartz'), bay=4, sill=1, broken=.45, boarded=.3, parapet=B('smooth_quartz'))
    g.walls(x0, 1, z0, x1, 1, z1, B('polished_andesite')); g.fill(x0, fh - 1, z1, x1, fh - 1, z1, B('blue_concrete')); g.fill(x0, fh - 1, z0, x0, fh - 1, z1, B('blue_concrete')); g.fill(x1, fh - 1, z0, x1, fh - 1, z1, B('blue_concrete'))
    # entrance block, projecting, with the sign
    g.fill(-12, 1, z1, 2, fh * 2 - 1, z1, AIR)
    g.fill(-12, 0, z1, 2, 0, z1 + 4, fl); g.walls(-13, 1, z1 - 1, 3, fh * 2 + 1, z1 + 3, B('smooth_quartz')); g.fill(-12, 1, z1 - 1, 2, fh * 2, z1 + 2, AIR); g.fill(-12, fh, z1 - 1, 2, fh, z1 + 2, fl); g.fill(-13, fh * 2 + 1, z1 - 1, 3, fh * 2 + 1, z1 + 3, B('smooth_stone'))
    g.fill(-13, fh + 1, z1 + 3, 3, fh * 2 + 2, z1 + 3, B('blue_concrete'))
    g.fill(-16, fh + 1, z1 + 4, 6, fh * 2 + 1, z1 + 4, B('blue_concrete')); g.text(-15, fh + 2, z1 + 4, 'POLICE', B('white_concrete')); 
    for x in range(-9, 0):
        for y in range(1, 5): g.set(x, y, z1 + 3, AIR if -6 <= x <= -4 and y < 4 else B('light_blue_stained_glass_pane') if r.random() < .4 else AIR)
    for x in (-9, -7, -3, -1): g.fill(x, 1, z1 + 3, x, 4, z1 + 3, B('smooth_quartz'))
    sandbags(g, line(-10, z1 + 7, -7, z1 + 7) + line(-3, z1 + 7, 0, z1 + 7) + [(-10, z1 + 6), (0, z1 + 6)], 2)
    for x in range(-6, -3): g.stair(x, 0, z1 + 5, 'stone_brick', 'north') if False else None
    # ground floor: lobby, desk, offices west, cells east
    IN = B('white_concrete')
    wall_x(g, x0 + 1, x1 - 1, -5, 1, fh - 1, IN, doors=(-15, -6, -5, 5), door='spruce_door'); wall_z(g, -13, z0 + 1, -6, 1, fh - 1, IN, doors=(-10,)); wall_z(g, -14, -4, z1 - 1, 1, fh - 1, IN, doors=(0,)); wall_z(g, 3, -4, z1 - 1, 1, fh - 1, IN, doors=(-1,))
    g.fill(-10, 1, -2, 0, 1, -2, B('dark_oak_planks')); g.fill(-10, 2, -2, 0, 2, -2, B('dark_oak_slab', type='bottom')); g.set(-1, 1, -2, AIR); g.set(-1, 2, -2, AIR); g.set(-8, 2, -2, B('iron_bars')); g.set(-5, 3, -2, B('iron_bars')) if False else None
    for x in (-11, -10, -9): g.stair(x, 1, z1 + 1, 'blackstone', 'south') if x != -9 else None
    for x, z, f in ((-18, -3, 'south'), (-18, 1, 'south'), (5, 0, 'south'), (6, 3, 'north')): desk(g, x, 1, z, f)
    g.crate(8, 1, 3, 'utility')
    # cells: three on the north side, bars to the corridor
    for i, x in enumerate((-12, -7, -2)):
        g.walls(x, 1, z0, x + 5, fh - 1, -11, B('polished_deepslate')) if False else None
        g.fill(x + 5, 1, z0 + 1, x + 5, fh - 1, -11, B('polished_andesite'))
        for a in range(x, x + 5):
            for y in range(1, fh): g.set(a, y, -11, B('iron_bars'))
        opened = i == 1
        g.door(x + 2, 1, -11, 'south', 'iron_door', opened); 
        for y in range(3, fh): g.set(x + 2, y, -11, B('iron_bars'))
        g.bed(x + 1 if i != 1 else x, 1, z0 + 2, 'north', 'gray'); g.set(x + 4, 1, z0 + 1, B('cauldron'))
        g.sleepers((x, 1, z0 + 1, x + 4, 1, -12), 3, (('walker', 1),))
    # armoury behind bars (east)
    wall_z(g, 4, z0 + 1, -6, 1, fh - 1, B('polished_deepslate'), doors=(-8,)); g.door(4, 1, -8, 'east', 'iron_door', False); g.set(3, 2, -9, B('stone_button', face='wall', facing='west', powered='false'))
    g.crate(9, 1, -16, 'weapons'); g.crate(9, 1, -14, 'weapons'); g.crate(7, 1, -16, 'weapons')
    for z in range(-12, -6): g.set(9, 2, z, B('iron_trapdoor', facing='west', half='top', open='true', powered='false', waterlogged='false')); g.set(9, 1, z, B('polished_deepslate')); 
    for x in range(5, 9): g.set(x, 1, -6, B('smooth_stone_slab', type='top')) if x != 5 else None
    # stairs in the west room, up to the squad room
    flight(g, -19, 1, -8, 'north', fh, 'polished_andesite', 2, B('smooth_stone')); g.fill(-19, fh, -12, -18, fh, -8, AIR); g.fill(-19, fh, -13, -18, fh, -13, B('smooth_stone'))
    for z in range(-12, -7): g.set(-17, fh + 1, z, B('iron_bars'))
    wall_x(g, x0 + 1, x1 - 1, -6, fh + 1, fh * 2 - 1, IN, doors=(-15, -4, 6), door='spruce_door'); wall_z(g, 0, -5, z1 - 2, fh + 1, fh * 2 - 1, IN, doors=(-2,)); wall_z(g, 1, z0 + 1, -7, fh + 1, fh * 2 - 1, IN, doors=(-12,))
    for x in (-14, -10, -6, -3):
        for z in (-14, -10): desk(g, x, fh + 1, z, 'south')
    for x in (-17, -13, -9): desk(g, x, fh + 1, -2, 'south')
    g.fill(3, fh + 1, -13, 7, fh + 1, -12, B('dark_oak_slab', type='top')); 
    for x in (3, 5, 7): g.stair(x, fh + 1, -11, 'dark_oak', 'south'); g.stair(x, fh + 1, -14, 'dark_oak', 'north')
    g.fill(2, fh + 2, z0 + 1, 8, fh + 4, z0 + 1, AIR); g.fill(3, fh + 2, z0 + 1, 7, fh + 4, z0 + 1, B('brown_wool'));
    for x, y in ((4, 9), (6, 10), (5, 8), (3, 10)): g.set(x, y, z0 + 2, B('birch_wall_sign', facing='south'), {'id': 'minecraft:sign'})
    g.crate(8, fh + 1, -15, 'utility'); g.crate(2, fh + 1, 2, 'medical'); g.bed(7, fh + 1, 1, 'north', 'blue'); g.bed(5, fh + 1, 1, 'north', 'blue')
    for x in range(-19, 10, 7):
        for f in (0, 1): g.set(x + 3, fh * (f + 1) - 1, -3, B('redstone_lamp', lit='false'))
    # roof nest: ladder, bags, aerial, painted plea
    for y in range(fh + 1, top + 2): g.set(9, y, -2, B('ladder', facing='west'))
    g.set(9, top, -2, B('ladder', facing='west')); g.set(9, top + 1, -2, AIR); g.set(10, top + 1, -2, B('smooth_quartz'))
    sandbags(g, line(-19, z1 - 1, -14, z1 - 1) + line(5, z1 - 1, 9, z1 - 1), 2, top + 1); ac_unit(g, -8, top + 1, -8, 3, 2); ac_unit(g, -2, top + 1, -12, 2, 3); g.crate(-18, top + 1, 2, 'weapons'); g.paste(army_tent(5, 5, 'gray', torn=.1), 4, top, -10, 0)
    for y in range(1, 9): g.set(-18, top + y, -15, B('iron_bars'))
    g.set(-18, top + 9, -15, B('red_wool')) if False else g.set(-18, top + 9, -15, B('lightning_rod', facing='up', powered='false'))
    # garage wing (east): two bays, one door ripped away
    g.fill(11, 0, -17, 24, 0, 1, ASPHALT); g.walls(11, 1, -17, 24, 6, 1, BR); g.fill(12, 1, -16, 23, 6, 0, AIR); g.fill(11, 7, -17, 24, 7, 1, B('smooth_stone')); g.walls(11, 8, -17, 24, 8, 1, B('smooth_quartz')); g.set(10, 1, -1, AIR); g.set(10, 2, -1, AIR); g.set(11, 1, -1, AIR); g.set(11, 2, -1, AIR)
    for x in (13, 19):
        for a in range(4):
            for y in range(1, 5): g.set(x + a, y, 1, AIR if x == 19 or y < 3 else B('light_gray_concrete'))
    g.paste(cop_car(3, .5), 15, 0, -8, 0); g.paste(cop_car(4, .1), 21, 0, -9, 0); g.crate(13, 1, -16, 'utility'); g.set(22, 1, -16, B('anvil', facing='west')); g.barrel(23, 1, -15); g.barrel(23, 1, -14); g.barrel(23, 2, -15)
    # street: cruisers as a barricade, bodies, bus
    g.paste(cop_car(5, .4), -15, 0, 14, 1); g.paste(cop_car(6, .7), 6, 0, 14, 3); g.paste(car('black', .9, 7, 'van'), 17, 0, 18, 1); g.paste(cop_car(8, .2), 20, 0, 9, 2); jersey(g, -8, 14, 'x', 4)
    for x in range(-24, -21): g.set(x, 1, 8, B('polished_andesite'))
    g.fill(-23, 1, 8, -23, 13, 8, B('andesite_wall')); g.fill(-22, 11, 8, -19, 13, 8, B('red_wool')); g.fill(-22, 13, 8, -21, 13, 8, B('blue_wool')); g.set(-20, 11, 8, AIR); g.set(-19, 12, 8, AIR); g.fill(-22, 12, 8, -20, 12, 8, B('white_wool'))
    lamp_post(g, -26, 13, 'south', 7); lamp_post(g, 25, 13, 'south', 7, broken=True)
    # a car bomb or a gas main took the north-west corner
    g.blast(-19, 9, -16, 5.4); g.drop_floating(); g.rubble(-21, 1, -18, 4, BRICK_RUBBLE, 3, .85); g.shrub(-24, 1, -8, 2); g.shrub(26, 1, -12, 2)
    g.vines(.5, 5, .56, skip=('blue_concrete', 'white_concrete'), length=8); g.webs((x0 + 1, 1, z0 + 1, x1 - 1, 11, z1 - 1), .25); g.grow(.25)
    g.sleepers((x0 + 1, 1, -10, 9, 1, z1), 7, (('walker', 4), ('armored', 2))); g.sleepers((x0 + 1, fh + 1, z0 + 1, 9, fh + 1, z1 - 1), 6, (('walker', 4), ('armored', 1)), True); g.sleepers((-26, 1, 8, 26, 1, 22), 8)
    return g.finish()


@site(6, 'large', 'State prison')
def prison():
    """The safest place left in the county, for a while. Crops in the yard, washing on the line, and a fence that finally gave way."""
    g = Kit('prison', 141); r = g.rng
    g.pave(-46, -42, 46, 42, YARD, SOIL, edge=1, s=8, cut=.62); C = [B('light_gray_concrete')] * 8 + [B('andesite'), B('light_gray_concrete_powder')]
    g.pave(-34, -4, 34, 32, [B('grass_block')], SOIL, s=7, cut=.45); g.pave(-3, 26, 3, 42, ASPHALT, ASPHALT_WORN, s=5, cut=.6)
    # ---- double fence with a gate tunnel, breached in the south-east
    outer = line(-40, -38, 40, -38) + line(40, -37, 40, 38) + line(-40, -37, -40, 38) + line(-39, 38, -4, 38) + line(4, 38, 39, 38)
    inner = line(-36, -34, 36, -34) + line(36, -33, 36, 34) + line(-36, -33, -36, 34) + line(-35, 34, -4, 34) + line(4, 34, 35, 34)
    for pts in (outer, inner): chainlink(g, pts, 5, broken=.02)
    for x in range(-39, 40):
        for z in (-36, 36):
            if abs(x) > 4 or z < 0: g.set(x, 0, z, B('gravel'))
    for z in range(-37, 38):
        for x in (-38, 38): g.set(x, 0, z, B('gravel'))
    for x in range(16, 27):                                   # the fence lies flat where the herd pushed it in
        for z in (34, 38):
            if g.noise(x, 0, z, 3) > .2:
                for y in range(1, 7): g.set(x, y, z, AIR)
                if r.random() < .8: g.set(x, 1, z - 1, B('iron_trapdoor', facing='north', half='bottom', open='false', powered='false', waterlogged='false')); g.set(x, 1, z - 2, B('iron_trapdoor', facing='north', half='bottom', open='false', powered='false', waterlogged='false')) if r.random() < .6 else None
    for s in (-4, 4):
        for z in (34, 38): g.fill(s, 1, z, s, 7, z, B('polished_deepslate'))
        for z in range(35, 38): g.fill(s, 1, z, s, 5, z, B('iron_bars'))
    for z in (34, 38): g.fill(-4, 7, z, 4, 7, z, B('polished_deepslate')); 
    for x in range(-3, 4):
        for y in range(1, 6): g.set(x, y, 38, B('iron_bars')) if x < -1 or y > 3 and x < 1 else None
    # ---- corner towers
    for tx, tz in ((-38, -36), (38, -36), (-38, 36), (38, 36)):
        h = 12; k = -1 if tx > 0 else 1
        g.fill(tx - 1, 0, tz - 1, tx + 1, h, tz + 1, C); g.fill(tx, 1, tz, tx, h, tz, B('ladder', facing='east' if k > 0 else 'west')); g.set(tx + k, 1, tz, AIR); g.set(tx + k, 2, tz, AIR)
        g.fill(tx - 3, h, tz - 3, tx + 3, h, tz + 3, B('smooth_stone')); g.set(tx, h, tz, B('ladder', facing='east' if k > 0 else 'west')); g.walls(tx - 3, h + 1, tz - 3, tx + 3, h + 1, tz + 3, C)
        for y in (h + 2, h + 3):
            for a in range(-3, 4):
                for c in range(-3, 4):
                    if max(abs(a), abs(c)) == 3: g.set(tx + a, y, tz + c, B('light_gray_concrete') if abs(a) == abs(c) else B('light_blue_stained_glass_pane') if r.random() < .6 else AIR)
        g.fill(tx - 4, h + 4, tz - 4, tx + 4, h + 4, tz + 4, B('polished_deepslate_slab', type='top')); g.set(tx + 2, h + 1, tz + 2, B('redstone_lamp', lit='false')); g.set(tx, h + 5, tz, B('lightning_rod', facing='up', powered='false'))
        g.crate(tx - 2, h + 1, tz - 2, 'weapons')
        g.set(tx - k, h, tz, B('smooth_stone'))
    # ---- cell block: two tiers of cells either side of an open hall
    x0, x1, z0, z1, H = -30, 12, -32, -14, 13
    g.fill(x0, 0, z0, x1, 0, z1, B('smooth_stone')); g.walls(x0, 1, z0, x1, H, z1, C); g.fill(x0 + 1, 1, z0 + 1, x1 - 1, H, z1 - 1, AIR); g.fill(x0, H + 1, z0, x1, H + 1, z1, B('gray_concrete')); g.walls(x0 - 0, H + 2, z0, x1, H + 2, z1, C)
    for x in range(x0 + 3, x1 - 1, 5):                         # buttresses and slit windows
        for z in (z0 - 1, z1 + 1): g.fill(x - 2, 1, z, x - 2, H, z, B('light_gray_concrete'))
        for z in (z0, z1):
            for y in (3, 4, 9, 10): g.set(x, y, z, B('iron_bars')); g.set(x + 1, y, z, B('iron_bars'))
    IN = B('white_terracotta')
    for f in (0, 1):
        b = f * 6
        if f:
            for x in range(x0 + 1, x1):
                for z in list(range(z0 + 1, z0 + 7)) + list(range(z1 - 6, z1)): g.set(x, b, z, B('smooth_stone'))
                for z in (z0 + 6, z1 - 6): g.set(x, b + 1, z, B('iron_bars')) if r.random() < .93 else None
        for i, x in enumerate(range(x0 + 1, x1 - 4, 5)):
            for side in (0, 1):
                za, zb, front = (z0 + 1, z0 + 3, z0 + 4) if side == 0 else (z1 - 3, z1 - 1, z1 - 4)
                g.fill(x + 4, b + 1, min(za, front), x + 4, b + 4, max(zb, front), IN)
                g.fill(x, b + 5, min(za, front), x + 4, b + 5, max(zb, front), B('smooth_stone')) if f == 1 else None
                for a in range(x, x + 4):
                    for y in range(b + 1, b + 5): g.set(a, y, front, B('iron_bars'))
                g.fill(x, b + 5, front, x + 4, b + 5, front, IN)
                face = 'south' if side else 'north'
                is_open = r.random() < .55
                if is_open: g.set(x + 1, b + 1, front, AIR); g.set(x + 1, b + 2, front, AIR); g.set(x + 1, b + 3, front, B('iron_bars'))
                else: g.door(x + 1, b + 1, front, face, 'iron_door', False)
                back = za if side == 0 else zb
                g.bed(x + 3, b + 1, back if side == 0 else back - 1, 'south' if side == 0 else 'south', r.choice(['gray', 'gray', 'white', 'brown'])); g.set(x, b + 1, back, B('cauldron'))
                if r.random() < .3: g.set(x + 2, b + 2, back, B('iron_bars')) if False else g.set(x + 2, b + 1, back, B('barrel', facing='up', open='false'))
                if not is_open or r.random() < .35: g.sleepers((x, b + 1, min(za, zb), x + 3, b + 1, max(za, zb)), 1)
    for i in range(6):                                         # stair to the upper tier at the west end
        for z in (-24, -23): g.stair(-28 + i, 1 + i, z, 'polished_andesite', 'east') if i < 6 else None
    g.fill(-22, 6, z0 + 7, -21, 6, z1 - 7, B('smooth_stone')); 
    for z in (z0 + 6, z1 - 6): g.set(-22, 7, z, AIR); g.set(-21, 7, z, AIR)
    for z in range(z0 + 7, z1 - 6): g.set(-20, 7, z, B('iron_bars'))
    for x in range(-14, 8, 7): g.fill(x, 1, -23, x + 2, 1, -23, B('smooth_stone_slab', type='top')); g.stair(x, 1, -22, 'polished_andesite', 'south'); g.stair(x + 2, 1, -24, 'polished_andesite', 'north')
    for x in range(x0 + 6, x1 - 2, 8): g.set(x, H, -23, B('redstone_lamp', lit='false'))
    for x in (-1, 0): g.fill(x, 1, z1, x, 3, z1, AIR)
    g.fill(-6, 1, z1 - 4, 4, 5, z1 - 1, AIR); g.fill(-2, 1, z1 + 1, -2, 4, z1 + 1, C); g.fill(1, 1, z1 + 1, 1, 4, z1 + 1, C); g.fill(-2, 4, z1 + 1, 1, 4, z1 + 2, B('smooth_stone'))
    for z in range(z1 - 4, z1): g.set(-6, 1, z, IN)
    g.crate(-29, 7, -31, 'utility'); g.crate(11, 1, -31, 'weapons'); g.crate(11, 7, -15, 'medical'); g.crate(10, 1, -22, 'food'); g.crate(-29, 1, -20, 'food')
    g.bed(4, 1, -26, 'east', 'red') if False else None
    # ---- administration and guard block (east): three storeys, collapsed corner
    BR = [B('bricks')] * 8 + [B('granite')]
    top = shell(g, 14, -32, 32, -14, 3, 5, BR, B('smooth_stone'), 'iron_bars', B('polished_andesite'), bay=4, broken=.1, boarded=0, parapet=B('polished_andesite'))
    for f in range(3):
        b = f * 5
        wall_x(g, 15, 31, -23, b + 1, b + 4, IN, doors=(18, 27), door='spruce_door'); wall_z(g, 23, -31, -24, b + 1, b + 4, IN, doors=(-26,)) 
        for x in (16, 26): desk(g, x, b + 1, -28, 'south')
        for x in (26, 29): desk(g, x, b + 1, -18, 'south')
        if f < 2: flight(g, 16, b + 1, -21, 'east', 5, 'polished_andesite', 2, B('smooth_stone'))
        g.sleepers((15, b + 1, -31, 31, b + 1, -15), 4, (('walker', 3), ('armored', 2)), True)
    for z in (-19, -18): g.fill(14, 1, z, 14, 2, z, AIR); g.fill(12, 1, z, 12, 2, z, AIR); g.set(13, 0, z, B('smooth_stone')); g.set(13, 3, z, B('smooth_stone'))
    for x in (22, 23): g.fill(x, 1, -14, x, 3, -14, AIR)
    g.crate(31, 11, -31, 'weapons'); g.crate(15, 11, -31, 'weapons'); g.crate(31, 6, -15, 'medical'); g.crate(15, 1, -31, 'utility')
    g.blast(33, 13, -13, 6.5); g.drop_floating(); g.rubble(32, 1, -11, 5, BRICK_RUBBLE, 4, .85)
    g.fill(25, top + 1, -30, 26, top + 5, -30, B('polished_andesite')) if False else ac_unit(g, 18, top + 1, -28, 3, 2)
    # ---- yard: court, bleachers, crops, washing, graves
    for x in range(-32, -14):
        for z in range(4, 25): 
            ln = x in (-32, -15) or z in (4, 24, 14) or abs(math.hypot(x + 23.5, z - 14) - 3) < .5
            g.set(x, 0, z, B('white_concrete') if ln and r.random() < .85 else g.pick(ASPHALT) if g.noise(x, 0, z, 4) < .7 else B('gravel'))
    for z, s in ((3, 1), (25, -1)):
        g.fill(-24, 1, z, -24, 5, z, B('andesite_wall')); g.fill(-25, 4, z + s, -23, 6, z + s, B('white_concrete')); g.set(-24, 4, z + 2 * s, B('iron_trapdoor', facing='south' if s > 0 else 'north', half='bottom', open='false', powered='false', waterlogged='false'))
    for i in range(3): 
        for z in range(8, 21): g.stair(-13 + i, 1 + i, z, 'stone_brick', 'east'); g.fill(-13 + i, 1, z, -13 + i, i, z, B('stone_bricks')) if i else None
    for x in range(12, 30):
        for z in range(2, 20):
            row = (x - 12) % 6
            if g.noise(x, 5, z, 4) > .7: continue
            g.set(x, 0, z, B('water', level='0') if row == 2 and 2 < z < 19 else B('coarse_dirt') if row == 5 else B('farmland', moisture='7'))
            if row not in (2, 5) and r.random() < .7: g.set(x, 1, z, r.choice([B('carrots', age='7'), B('potatoes', age='6'), B('beetroots', age='3'), B('wheat', age='7')]) if x < 24 else B('wheat', age='7'))
    for x, z in line(11, 1, 30, 1) + line(11, 20, 30, 20): g.set(x, 1, z, B('spruce_fence')) if r.random() < .8 else None
    for z in (24, 30):
        g.fill(8, 1, z, 8, 3, z, B('spruce_fence')); g.fill(-4, 1, z, -4, 3, z, B('spruce_fence')) if False else g.fill(12, 1, z, 12, 3, z, B('spruce_fence'))
        for x in (9, 10, 11): g.set(x, 3, z, B('chain', axis='x')); g.set(x, 2, z, B(r.choice(['white', 'orange', 'light_blue', 'gray']) + '_wool')) if r.random() < .7 else None
    for i in range(5): x = 30; z = 23 + i * 2; g.set(x, 1, z, B('spruce_fence')); g.set(x + 1, 0, z, B('coarse_dirt')); g.set(x + 2, 0, z, B('coarse_dirt'))
    g.paste(bus(6, 'light_gray', .3, 14), -9, 0, 29, 1); g.paste(army_truck(9, wreck=.3), 7, 0, 6, 0); g.paste(car('green', .1, 4, 'pickup'), -1, 0, 18, 2); g.paste(car('gray', .6, 14), 20, 0, 40, 3); g.paste(tank(4, .35), 1, 0, 41, 1) if False else None
    guard_x = [(-8, 6), (-6, 6)]
    g.paste(army_tent(6, 8, 'brown', torn=.12), -2, 0, 2, 0); g.set(2, 1, 6, B('campfire', lit='false', signal_fire='false', facing='north', waterlogged='false')); g.crate(-2, 1, -2, 'medical'); g.crate(28, 1, 22, 'utility')
    lamp_post(g, -33, 29, 'east', 9); lamp_post(g, 33, 0, 'west', 9); lamp_post(g, -33, 0, 'east', 9, broken=True)
    g.vines(.45, 6, .58, length=9); g.webs((x0 + 1, 1, z0 + 1, x1 - 1, H, z1 - 1), .15); g.grow(.25)
    g.sleepers((14, 1, 20, 34, 1, 41), 14); g.sleepers((-34, 1, -10, 34, 1, 32), 12, (('walker', 8), ('armored', 1), ('runner', 1))); g.sleepers((-28, 1, -25, 9, 1, -21), 8)
    return g.finish()


@site(9, 'large', 'Westfield school')
def school():
    """An evacuation centre that was never evacuated. Cots in the gym, paper stars in the windows, buses still lined up."""
    g = Kit('school', 151); r = g.rng
    g.pave(-38, -26, 38, 30, YARD, SOIL, edge=1, s=7, cut=.64); g.pave(-34, 9, 34, 14, WALK, WALK_WORN, s=5, cut=.7); g.pave(-40, 20, 40, 28, ASPHALT, ASPHALT_WORN, s=5, cut=.7, crack=.03); g.pave(-3, 14, 3, 20, WALK, WALK_WORN); lane_marks(g, -39, 39, 24, color='yellow', dash=(4, 3))
    BR = [B('bricks')] * 9 + [B('granite')]; TR = B('smooth_sandstone'); IN = B('white_concrete'); CH = lambda x, z: B('white_concrete') if (x + z) % 2 else B('light_gray_concrete')
    x0, x1, z0, z1, fh = -34, 12, -12, 8, 5
    top = shell(g, x0, z0, x1, z1, 2, fh, BR, B('smooth_stone'), 'glass_pane', TR, bay=5, broken=.35, boarded=.15, parapet=TR)
    g.walls(x0, 1, z0, x1, 1, z1, B('polished_granite'))
    for f in (0, 1):
        b = f * fh
        for x in range(x0 + 1, x1):
            for z in (-3, -2, -1, 0): g.set(x, b, z, CH(x, z)) 
        doors = (-30, -21, -12, 4)
        wall_x(g, x0 + 1, x1 - 1, -4, b + 1, b + 4, IN, doors, 'birch_door'); wall_x(g, x0 + 1, x1 - 1, 1, b + 1, b + 4, IN, doors if f else (-30, -21), 'birch_door')
        for x in (-25, -16, -7):
            wall_z(g, x, z0 + 1, -5, b + 1, b + 4, IN); wall_z(g, x, 2, z1 - 1, b + 1, b + 4, IN) if f or x < -10 else None
        for x in range(x0 + 2, x1 - 1):                         # lockers along the corridor
            for z, face in ((-3, 'south'), (0, 'north')):
                if x in (-31, -30, -29, -22, -21, -20, -13, -12, -11, 3, 4, 5) or (z == 0 and -8 < x < 9 and not f) or r.random() < .25: continue
                w = -4 if z == -3 else 1
                col = 'blue' if (x // 6) % 2 else 'cyan'
                if is_full(g.get(x, b + 1, w)): g.set(x, b + 1, w, B(col + '_terracotta')); g.set(x, b + 2, w, B(col + '_terracotta')); g.set(x, b + 2, z, B('iron_trapdoor', facing=face, half='bottom', open='true', powered='false', waterlogged='false')) if r.random() < .25 else None
        rooms = [(-33, -26, z0 + 1, -5), (-24, -17, z0 + 1, -5), (-15, -8, z0 + 1, -5), (-33, -26, 2, z1 - 1), (-24, -17, 2, z1 - 1)] + ([(-15, -8, 2, z1 - 1)] if f else [])
        for i, (a, c, d, e) in enumerate(rooms):               # classrooms: board, rows of desks, bookcase
            for x in range(a + 1, a + 5): g.set(x, b + 2, d - 1 if d < 0 else e + 1, B('green_terracotta')); g.set(x, b + 3, d - 1 if d < 0 else e + 1, B('green_terracotta'))
            for x in range(a + 1, c, 2):
                for z in range(d + 2, e, 2):
                    if r.random() < .78:
                        g.set(x, b + 1, z, B('birch_slab', type='top') if r.random() < .8 else B('birch_trapdoor', facing='north', half='bottom', open='true', powered='false', waterlogged='false'))
            g.set(c, b + 1, e - 1, B('bookshelf')); g.set(c, b + 2, e - 1, B('bookshelf'))
        g.sleepers((x0 + 1, b + 1, -3, x1 - 1, b + 1, 0), 4); g.sleepers((x0 + 1, b + 1, z0 + 1, x1 - 1, b + 1, z1 - 1), 7, indoor=True)
    # entrance hall, two storeys, clock gable and name
    g.fill(-14, 1, 1, 2, 9, 8, AIR); g.fill(-14, 0, 1, 2, 0, 11, lambda q: q.choice([B('smooth_stone')])); 
    for x in range(-14, 3):
        for z in range(1, 12): g.set(x, 0, z, CH(x // 2, z // 2))
    g.fill(-15, 1, 2, -15, 9, 11, IN); g.fill(3, 1, 2, 3, 9, 11, IN); g.fill(-15, 1, 8, -15, 9, 11, BR); g.fill(3, 1, 8, 3, 9, 11, BR); g.fill(-15, 1, 11, 3, 14, 11, BR); g.fill(-15, 10, 1, 3, 10, 11, B('smooth_stone'))
    for x in range(-14, 3): 
        for y in range(1, 9): g.set(x, y, 11, B('light_blue_stained_glass_pane') if r.random() < .55 else AIR)
        g.set(x, 5, 11, TR); g.set(x, 6, 1, B('birch_fence')) if False else g.set(x, 6, 1, B('iron_bars')) if x not in (-14, 2) else None
    for x in (-15, -10, -8, -4, -2, 3): g.fill(x, 1, 11, x, 9, 11, TR)
    for x in (-7, -6, -5): g.fill(x, 1, 11, x, 3, 11, AIR)
    g.fill(-15, 9, 11, 3, 15, 11, BR); g.fill(-15, 9, 11, 3, 9, 11, TR); 
    for i in range(6): g.fill(-15 + i * 1, 16 + i // 1, 11, 3 - i, 16 + i, 11, BR) if False else None
    g.fill(-20, 9, 12, 8, 15, 12, B('smooth_sandstone')) if False else None
    g.fill(-18, 11, 11, 6, 17, 11, TR); g.text(-17, 12, 11, 'SCHOOL', B('blue_concrete'))
    for x, h in ((-18, 1), (6, 1)): g.fill(x, 11, 11, x, 17, 11, BR)
    for y in range(11, 18): g.set(-19, y, 11, AIR)
    flight(g, -13, 1, 6, 'north', 5, 'polished_andesite', 2, B('smooth_stone')) if False else flight(g, -12, 1, 7, 'east', 5, 'polished_andesite', 2, B('smooth_stone'))
    g.fill(-7, 5, 7, -7, 5, 8, B('smooth_stone')); g.fill(-7, 5, 1, -6, 5, 8, B('smooth_stone')); g.set(-7, 6, 1, AIR); g.set(-6, 6, 1, AIR); g.fill(-7, 6, 1, -6, 7, 1, AIR)
    for z in range(2, 9): g.set(-5, 6, z, B('iron_bars'))
    for z in range(2, 7): g.set(-8, 6, z, B('iron_bars'))
    g.fill(-10, 5, 1, 2, 5, 1, B('smooth_stone')); g.fill(-14, 5, 1, 2, 5, 1, B('smooth_stone'))
    for x in (-3, 1): g.fill(x, 1, 3, x, 1, 5, B('oak_planks')); 
    # office and library (east end)
    g.crate(10, 1, -11, 'utility'); g.crate(11, 6, -11, 'medical'); g.crate(-33, 6, -11, 'food'); g.crate(-8, 6, 7, 'utility'); g.crate(-26, 1, 7, 'medical')
    for x in range(-5, 10, 3):
        for z in (-10, -8, -6):
            if r.random() < .85: g.set(x, 6, z, B('bookshelf')); g.set(x + 1, 6, z, B('bookshelf')); g.set(x, 7, z, r.choice([B('bookshelf'), B('chiseled_bookshelf', facing='south')])); g.set(x + 1, 7, z, B('bookshelf')) if r.random() < .7 else None
    # ---- gym (east): one tall hall with cots
    gx0, gx1, gz0, gz1, gh = 13, 33, -20, 8, 10
    g.fill(gx0, 0, gz0, gx1, 0, gz1, B('birch_planks')); g.walls(gx0, 1, gz0, gx1, gh, gz1, BR); g.fill(gx0 + 1, 1, gz0 + 1, gx1 - 1, gh, gz1 - 1, AIR); g.fill(gx0, gh + 1, gz0, gx1, gh + 1, gz1, B('light_gray_concrete')); g.walls(gx0, gh + 2, gz0, gx1, gh + 2, gz1, TR)
    for z in range(gz0 + 3, gz1 - 2, 4):
        for x in (gx0, gx1):
            for y in (7, 8, 9):
                for a in (0, 1): g.set(x, y, z + a, B('glass_pane') if r.random() < .55 else AIR)
        for x in range(gx0 + 1, gx1): g.set(x, gh, z - 1, B('iron_bars'))
    cx, cz = 23, -6
    for x in range(gx0 + 2, gx1 - 1):
        for z in range(gz0 + 2, gz1 - 1):
            if x in (gx0 + 2, gx1 - 2) or z in (gz0 + 2, gz1 - 2, cz) or abs(math.hypot(x - cx, z - cz) - 3) < .5: g.set(x, 0, z, B('red_concrete') if z == cz else B('white_concrete'))
    for z, s in ((gz0 + 1, 1), (gz1 - 1, -1)):
        g.fill(cx - 1, 4, z, cx + 1, 6, z, B('white_concrete')); g.set(cx, 4, z + s, B('iron_trapdoor', facing='south' if s > 0 else 'north', half='bottom', open='false', powered='false', waterlogged='false'))
    for x in range(gx0 + 3, gx1 - 2, 3):
        for z in range(gz0 + 4, gz1 - 3, 4):
            if r.random() < .72: g.bed(x, 1, z, 'north', r.choice(['white', 'green', 'light_gray', 'white', 'blue']))
            if r.random() < .3: g.set(x + 1, 1, z, B('barrel', facing='up', open=r.choice(['true', 'false'])))
    for z in (-2, -1): g.fill(gx0, 1, z, gx0, 3, z, AIR); g.fill(x1, 1, z, x1, 3, z, AIR)
    for x in (22, 23, 24): g.fill(x, 1, gz1, x, 3, gz1, AIR); g.set(x, 1, gz1 + 1, B('birch_slab', type='bottom')) if r.random() < .6 else None
    g.crate(32, 1, -19, 'medical'); g.crate(14, 1, -19, 'food'); g.crate(32, 1, 6, 'weapons')
    g.sleepers((gx0 + 1, 1, gz0 + 1, gx1 - 1, 1, gz1 - 1), 14, (('walker', 8), ('runner', 2)))
    g.blast(31, 11, -17, 6); g.drop_floating(); g.rubble(29, 1, -16, 4, [B('bricks')] * 3 + [B('light_gray_concrete'), B('iron_block')], 2, .8)
    # ---- outside: buses, flag, playground, triage tape
    g.paste(bus(1, 'yellow', .2), -26, 0, 17, 1); g.paste(bus(2, 'yellow', .35), -9 - 1, 0, 17, 1) if False else g.paste(bus(2, 'yellow', .35), 14, 0, 17, 1); g.paste(car('white', .2, 5, 'van'), -12, 0, 25, 1); g.paste(humvee(6, True, .2), 27, 0, 25, 3); g.paste(car('red', .6, 6), 2, 0, 22, 0)
    g.fill(8, 1, 14, 8, 12, 14, B('andesite_wall')); g.fill(9, 9, 14, 13, 11, 14, B('red_wool')); g.fill(9, 11, 14, 10, 11, 14, B('blue_wool')); g.fill(9, 10, 14, 12, 10, 14, B('white_wool')); g.set(13, 9, 14, AIR)
    for x in (-36, -30): g.fill(x, 1, -18, x, 4, -18, B('red_concrete')); g.fill(x, 1, -15, x, 4, -15, B('red_concrete')) if False else None   # swings
    g.fill(-36, 5, -18, -30, 5, -18, B('red_concrete'))
    for x in (-34, -32): g.set(x, 4, -18, B('chain', axis='y')); g.set(x, 3, -18, B('chain', axis='y')); g.set(x, 2, -18, B('dark_oak_slab', type='top'))
    for i in range(4): g.stair(-26 + i, 1 + i, -19, 'smooth_quartz' if False else 'cut_red_sandstone' if False else 'bamboo', 'east'); 
    g.fill(-22, 1, -20, -21, 4, -18, B('yellow_concrete')); g.fill(-22, 1, -19, -21, 3, -19, AIR); g.set(-20, 1, -19, B('ladder', facing='east')); g.set(-20, 2, -19, B('ladder', facing='east')); g.set(-20, 3, -19, B('ladder', facing='east')); g.set(-20, 4, -19, B('ladder', facing='east')); g.fill(-21, 1, -19, -21, 3, -19, B('yellow_concrete'))
    for x in range(-14, -5): 
        for z in range(-21, -15): g.set(x, 0, z, B('sand')) if 0 < abs(x + 10) + abs(z + 18) < 6 else None
    chainlink(g, line(-37, -24, 12, -24) + line(-37, -23, -37, 6), 3, wire=False, broken=.12); sandbags(g, line(-10, 14, -4, 14), 2, gaps=.2); jersey(g, 18, 21, 'x', 4)
    g.sign(-3, 3, 12, 'south', ['EVACUATION', 'CENTRE 4', 'CLOSED']); ac_unit(g, -28, top + 1, -6, 3, 2); ac_unit(g, 2, top + 1, -8, 2, 2); g.tree(-22, 1, 12, 6) if False else g.tree(35, 1, 13, 7)
    lamp_post(g, -38, 19, 'south', 7); g.shrub(-36, 1, 10, 2); g.shrub(5, 1, 12, 1)
    g.vines(.5, 6, .55, skip=('blue_concrete', 'smooth_sandstone'), length=8); g.webs((x0 + 1, 1, z0 + 1, x1 - 1, 9, z1 - 1), .2); g.grow(.25); g.sleepers((-37, 1, 9, 37, 1, 28), 9)
    return g.finish()
