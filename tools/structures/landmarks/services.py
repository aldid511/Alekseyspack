"""Shops, services and the big public works: motel, fire station, supermarket, hospital, power plant."""
import math
from kit import AIR, B, DIRS, Kit, is_air, is_full, bid
from parts import *
import puzzles
from . import site


def motel_wing(n, seed, locked=()):
    """n rooms side by side on two floors, doors and a balcony on the south. Rooms are 7 wide and 8 deep; origin is the front left corner."""
    g = Kit('wing', seed); r = g.rng
    WALL = [B('white_terracotta')] * 9 + [B('smooth_sandstone')]; TR = B('cyan_terracotta')
    w = n * 7
    for f in (0, 1):
        b = f * 5
        for x in range(0, w + 1):
            for z in range(-8, 1): g.set(x, b, z, B('smooth_stone') if x in (0, w) or z in (-8, 0) else B(('light_gray_wool', 'brown_wool')[f]))
        for x in range(0, w + 1):
            for z in range(1, 4): g.set(x, b, z, B('smooth_stone'))
            if f: g.set(x, b + 1, 3, B('iron_bars') if r.random() < .88 else AIR); g.set(x, b, 3, TR)
        g.walls(0, b + 1, -8, w, b + 4, 0, WALL); g.fill(1, b + 1, -7, w - 1, b + 4, -1, AIR)
        for i in range(n):
            x = i * 7
            if i: g.fill(x, b + 1, -7, x, b + 4, -1, WALL)
            g.fill(x + 4, b + 1, -5, x + 6, b + 4, -5, WALL); g.fill(x + 4, b + 1, -7, x + 4, b + 4, -6, WALL); g.set(x + 4, b + 1, -6, AIR); g.set(x + 4, b + 2, -6, AIR)
            g.set(x + 6, b + 1, -7, B('water_cauldron', level='1')); g.set(x + 5, b + 1, -7, B('smooth_quartz_slab', type='bottom'))
            k = i + f * n
            shut = k in locked
            g.door(x + 2, b + 1, 0, 'south', 'iron_door' if shut else 'warped_door', not shut and r.random() < .6)
            for a in (4, 5):
                for y in (2, 3): g.set(x + a, b + y, 0, B('spruce_planks') if shut or r.random() < .2 else AIR if r.random() < .4 else B('glass_pane'))
            c = r.choice(['red', 'orange', 'green', 'brown'])
            g.bed(x + 2, b + 1, -5, 'west', c); g.bed(x + 2, b + 1, -3, 'west', c) if r.random() < .7 else None
            g.set(x + 1, b + 1, -4, B('barrel', facing='up', open='false')); g.set(x + 1, b + 2, -4, B('lantern', hanging='false', waterlogged='false')) if r.random() < .3 else None
            g.set(x + 6, b + 1, -3, B('spruce_slab', type='top')); g.set(x + 6, b + 2, -3, B('black_concrete')) if r.random() < .7 else None
            g.sign(x + 3, b + 3, 1, 'south', ['', 'ROOM ' + str((f + 1) * 100 + i + 1), 'DO NOT OPEN' if shut else ''], color='red' if shut else 'black')
            if shut: g.set(x + 1, b + 2, 0, B('red_concrete')); g.set(x + 3, b + 1, 0, B('red_concrete'))
    g.fill(-1, 10, -9, w + 1, 10, 4, B('polished_deepslate_slab', type='bottom')); g.fill(0, 10, -8, w, 10, 3, B('polished_deepslate')); g.walls(-1, 10, -9, w + 1, 10, 4, TR)
    for x in range(0, w + 1, 7):
        for y in list(range(1, 5)) + list(range(6, 10)): g.set(x, y, 3, B('stripped_birch_log', axis='y'))
    return g


@site(9, 'small', 'Vacancy motel')
def motel():
    """The manager chained the doors of the bitten and painted them red. Two of them are still shut."""
    g = Kit('motel', 221); r = g.rng
    g.pave(-26, -16, 26, 24, ASPHALT, ASPHALT_WORN, edge=.4, s=6, cut=.68, crack=.03)
    A, C = motel_wing(5, 3, (3, 6)), motel_wing(3, 5, (4,))
    g.paste(A, -23, 0, -8, 0); g.paste(C, 14, 0, -6, 1)
    g.fill(12, 0, -16, 24, 0, -7, B('smooth_stone'))
    # corner office joins the wings
    shell(g, 13, -16, 24, -7, 2, 5, [B('white_terracotta')] * 9 + [B('smooth_sandstone')], B('spruce_planks'), 'glass_pane', B('cyan_terracotta'), bay=4, broken=.4, parapet=B('cyan_terracotta'))
    g.fill(13, 1, -10, 13, 2, -9, AIR); g.fill(13, 6, -10, 13, 7, -9, AIR); g.fill(12, 1, -16, 12, 9, -8, AIR)
    for z in range(-7, -3): g.fill(11, 5, z, 13, 5, z, B('smooth_stone')) 
    g.fill(16, 1, -14, 16, 1, -10, B('dark_oak_planks')); g.set(16, 2, -12, B('lectern', facing='west', has_book='false', powered='false')); g.crate(18, 1, -15, 'utility'); g.crate(23, 1, -8, 'weapons'); g.set(16, 1, -9, AIR)
    flight(g, 19, 1, -13, 'east', 5, 'spruce', 2, B('spruce_planks')); g.bed(15, 6, -15, 'west', 'cyan'); g.crate(22, 6, -8, 'food'); g.crate(14, 6, -8, 'medical')
    for z in range(-14, -8): g.set(23, 6, z, B('barrel', facing='west', open='false')) if r.random() < .5 else None
    # stairs to the balcony at the west end
    for i in range(5): g.fill(-26, 1 + i, -1 - i, -25, 1 + i, -1 - i, B('smooth_quartz_stairs', facing='north', half='bottom')); g.fill(-26, i, -1 - i, -25, i, -1 - i, B('smooth_stone')) if i else None
    g.fill(-26, 5, -8, -23, 5, -6, B('smooth_stone')); g.set(-23, 6, -6, AIR); g.set(-23, 6, -7, AIR); g.set(-23, 6, -5, B('iron_bars'))
    # drained pool with things in it
    g.walls(-14, 0, 3, 4, 0, 14, B('smooth_quartz')); g.fill(-13, -3, 4, 3, 0, 13, AIR); g.fill(-14, -4, 3, 4, -4, 14, B('light_blue_terracotta')); g.walls(-14, -3, 3, 4, -1, 14, B('light_blue_concrete'))
    for x in range(-13, -5): g.fill(x, -3, 4, x, -3 + (1 if x < -9 else 0), 13, B('light_blue_concrete')) if x < -5 else None
    for i in range(3): g.stair(-13 + i, -1 - i, 8, 'smooth_quartz', 'west'); g.stair(-13 + i, -1 - i, 9, 'smooth_quartz', 'west'); [g.set(-13 + i, y, z, B('light_blue_concrete')) for z in (8, 9) for y in range(-3, -1 - i)]
    g.swap('light_blue_concrete', [B('cyan_terracotta'), B('light_blue_terracotta'), B('moss_block')], .8, s=3, cut=.55)
    for x in range(-4, 4):
        for z in range(4, 14):
            if g.noise(x, 0, z, 3) > .5: g.set(x, -3, z, r.choice([B('moss_carpet'), B('brown_carpet'), B('moss_carpet')]))
    g.set(4, 1, 8, B('smooth_quartz')); g.fill(2, 1, 8, 4, 1, 8, B('smooth_quartz_slab', type='top')); g.crate(2, -3, 12, 'weapons'); g.set(0, -3, 5, B('skeleton_skull', rotation='3'))
    for x in range(-16, 7, 1):
        for z in (1, 16):
            if r.random() < .8 and x not in (-5, -4): g.set(x, 1, z, B('birch_fence'))
    for z in range(2, 16):
        for x in (-16, 6):
            if r.random() < .8: g.set(x, 1, z, B('birch_fence'))
    for x in (-11, -7, -2, 2): g.stair(x, 1, 15, 'birch', 'south')
    # the sign: a blue tower with the letters stacked, seen from far down the road
    g.fill(15, 1, 20, 21, 35, 21, B('blue_concrete')); g.fill(16, 1, 20, 20, 3, 21, B('andesite'))
    for k, ch in enumerate('MOTEL'): g.text(17, 29 - k * 6, 22, ch, B('white_concrete'))
    for x in (14, 22): g.fill(x, 4, 20, x, 35, 21, B('yellow_concrete'))
    g.fill(14, 36, 20, 22, 36, 21, B('yellow_concrete')); g.fill(11, 0, 20, 11, 0, 20, B('smooth_stone'))
    for i in range(7):                                         # a diamond on top, bulbs dead
        for a in range(-3 + abs(i - 3), 4 - abs(i - 3)): g.set(18 + a, 37 + i, 21, B('redstone_lamp', lit='false') if abs(a) + abs(i - 3) == 3 else B('red_concrete'))
    g.fill(8, 5, 21, 13, 8, 21, B('white_concrete')); g.sign(10, 7, 22, 'south', ['', 'NO VACANCY', 'NO HOPE'], color='red')
    g.paste(car('blue', .4, 2), -20, 0, 6, 0); g.paste(car('white', .2, 3, 'pickup'), 10, 0, 17, 1); g.paste(car('brown', .8, 4, 'wagon'), -9, 0, 20, 3)
    for x in (-24, -20, -16): g.fill(x, 0, 18, x, 0, 23, B('white_concrete'))
    g.crate(-20, 6, -10, 'food'); g.crate(-6, 1, -9, 'medical'); g.crate(-1, 6, -9, 'weapons'); g.crate(18, 1, 0, 'food')
    lamp_post(g, -26, 14, 'east', 6); g.shrub(-24, 1, -1, 1); g.shrub(9, 1, 3, 1)
    g.vines(.5, 5, .56, skip=('blue_concrete', 'white_concrete', 'yellow_concrete', 'red_concrete')); g.webs((-22, 1, -15, 23, 9, -9), .2); g.grow(.25)
    g.sleepers((-12, -3, 4, 3, -3, 13), 7); g.sleepers((-22, 1, -15, 11, 1, -9), 6, indoor=True); g.sleepers((-22, 6, -15, 11, 6, -9), 5, indoor=True); g.sleepers((15, 1, -6, 22, 1, 13), 3, indoor=True); g.sleepers((-24, 1, 1, 24, 1, 22), 4)
    return g.finish()


@site(9, 'small', 'Fire station 12')
def fire_station():
    """They kept answering calls after everyone else stopped. The second engine never made it out of the bay."""
    g = Kit('fire_station', 231); r = g.rng
    g.pave(-22, -16, 24, 22, WALK, WALK_WORN, edge=.6, s=6, cut=.68, crack=.02); g.pave(-14, 4, 10, 16, [B('light_gray_concrete')] * 9 + [B('smooth_stone')], WALK_WORN, s=5, cut=.7, crack=.03); g.pave(-24, 16, 26, 24, ASPHALT, ASPHALT_WORN, s=6, cut=.7, crack=.03); lane_marks(g, -23, 25, 20, color='yellow', dash=(4, 3))
    BR = [B('bricks')] * 10 + [B('granite'), B('terracotta')]; ST = B('smooth_sandstone')
    # truck bays, one tall storey
    g.fill(-13, 0, -14, 8, 0, 4, [B('smooth_stone')] * 6 + [B('light_gray_concrete')]); g.walls(-13, 1, -14, 8, 8, 4, BR); g.fill(-12, 1, -13, 7, 8, 3, AIR); g.fill(-13, 9, -14, 8, 9, 4, B('smooth_stone')); g.walls(-13, 10, -14, 8, 10, 4, ST); g.walls(-13, 8, -14, 8, 8, 4, ST)
    for x0 in (-11, 0):                                       # arched red doors, one rolled up, one rammed from inside
        g.fill(x0, 1, 4, x0 + 6, 6, 4, AIR); g.fill(x0 - 1, 1, 4, x0 - 1, 6, 4, ST); g.fill(x0 + 7, 1, 4, x0 + 7, 6, 4, ST); g.fill(x0 - 1, 7, 4, x0 + 7, 7, 4, ST)
        g.set(x0, 6, 4, ST); g.set(x0 + 6, 6, 4, ST)
        for x in range(x0 + 1, x0 + 6): g.set(x, 6, 4, B('red_concrete'))
    for x in range(0, 7):
        for y in range(1, 6):
            if g.noise(x, y, 0, 2.5) > .5 and not (x in (5, 6) and y < 3): g.set(x, y, 4, B('red_concrete') if y != 4 else B('gray_stained_glass'))
    g.paste(fire_engine(3), 3, 0, -11, 0); g.paste(fire_engine(5, raised=True, wreck=.3), -8, 0, 5, 0)
    for z in range(-11, 2, 2): g.set(-12, 1, z, B('red_terracotta')); g.set(-12, 2, z, B('smooth_quartz_slab', type='bottom')) if r.random() < .5 else None
    for z in range(-12, 0, 2): g.set(-12, 3, z, B('yellow_wool')) if r.random() < .6 else None
    for x in (-8, 3):
        for z in (-9, -3): g.set(x, 8, z, B('redstone_lamp', lit='false'))
    g.crate(-10, 1, -13, 'utility'); g.crate(-9, 1, -13, 'utility'); g.crate(6, 1, -13, 'medical'); g.set(-6, 1, -13, B('smithing_table')); g.set(-5, 1, -13, B('anvil', facing='north'))
    # two-storey quarters on the east with the pole
    top = shell(g, 8, -14, 21, 2, 2, 5, BR, B('spruce_planks'), 'glass_pane', ST, bay=4, broken=.35, boarded=.25, parapet=ST)
    g.fill(8, 1, -4, 8, 2, -3, AIR); g.fill(14, 1, 2, 15, 3, 2, AIR); g.door(14, 1, 2, 'north', 'iron_door', True); g.set(14, 3, 2, ST); g.set(15, 3, 2, ST)
    wall_x(g, 9, 20, -6, 1, 4, B('white_terracotta'), doors=(11, 17), door='spruce_door'); wall_x(g, 9, 20, -6, 6, 9, B('white_terracotta'), doors=(12, 18), door='spruce_door')
    flight(g, 14, 1, -13, 'east', 5, 'spruce', 2, B('spruce_planks'))
    g.set(10, 5, -9, AIR); g.set(11, 5, -9, AIR); g.set(10, 5, -8, AIR); g.set(11, 5, -8, AIR)
    for y in range(1, 9): g.set(10, y, -9, B('iron_bars'))
    for y in range(1, 6): g.set(11, y, -9, B('ladder', facing='east'))
    for x, z in ((10, -2), (13, -2), (16, -2)): g.bed(x, 6, z, 'south', 'red'); g.set(x + 1, 6, z + 1, B('barrel', facing='up', open='false'))
    g.set(10, 1, 1, B('smoker', facing='north', lit='false')); g.set(11, 1, 1, B('smooth_quartz')); g.set(12, 1, 1, B('water_cauldron', level='2')); g.crate(9, 1, 1, 'food'); g.fill(17, 1, -2, 19, 1, -1, B('dark_oak_slab', type='top')); g.stair(16, 1, -2, 'dark_oak', 'west')
    desk(g, 11, 1, -12, 'south'); g.crate(20, 1, -7, 'weapons'); g.crate(20, 6, 1, 'medical'); g.crate(9, 6, -13, 'food'); g.crate(20, 6, -13, 'weapons')
    # hose tower, five storeys, with a siren and a last lookout
    x0, z0 = 16, -20
    g.fill(x0, 0, z0, x0 + 5, 0, z0 + 5, B('smooth_stone')); g.walls(x0, 1, z0, x0 + 5, 20, z0 + 5, BR); g.fill(x0 + 1, 1, z0 + 1, x0 + 4, 19, z0 + 4, AIR)
    for y in (5, 10, 15, 20): g.walls(x0, y, z0, x0 + 5, y, z0 + 5, ST)
    for y in (7, 12, 17):
        for a in (2, 3):
            for h in (0, 1): g.set(x0 + a, y + h, z0, AIR); g.set(x0, y + h, z0 + a, AIR); g.set(x0 + a, y + h, z0 + 5, AIR); g.set(x0 + 5, y + h, z0 + a, AIR)
    g.fill(x0, 1, z0 + 2, x0, 2, z0 + 2, AIR)
    g.fill(x0 + 1, 16, z0 + 1, x0 + 4, 16, z0 + 4, B('spruce_planks'))
    for y in range(1, 17): g.set(x0 + 4, y, z0 + 1, B('ladder', facing='south')); 
    g.fill(x0 + 1, 17, z0 + 1, x0 + 4, 18, z0 + 4, AIR); g.crate(x0 + 1, 17, z0 + 4, 'weapons'); g.set(x0 + 2, 17, z0 + 4, B('red_carpet'))
    for i in range(3): g.fill(x0 - 1 + i, 21 + i, z0 - 1 + i, x0 + 6 - i, 21 + i, z0 + 6 - i, B('deepslate_tiles')); g.walls(x0 - 1 + i, 21 + i, z0 - 1 + i, x0 + 6 - i, 21 + i, z0 + 6 - i, B('deepslate_tile_slab', type='bottom'))
    # front lettering, flag, last stand on the apron
    g.fill(9, top + 1, 3, 21, top + 7, 3, B('red_concrete')); g.text(10, top + 2, 3, 'E12', B('smooth_sandstone')); g.fill(9, top, 3, 21, top, 3, ST)
    for x in range(-13, 9, 3): g.set(x, 11, 4, ST)
    g.sign(13, 3, 3, 'south', ['STATION 12', 'STILL', 'ANSWERING'])
    sandbags(g, line(-2, 14, 9, 14), 2, gaps=.2); g.crate(5, 1, 12, 'weapons'); g.set(3, 1, 13, B('dispenser', facing='south'))
    g.paste(car('black', .95, 3), -18, 0, 17, 1); g.paste(car('white', .4, 5, 'van'), 18, 0, 19, 1); g.paste(car('red', .1, 6, 'pickup'), 18, 0, 6, 0)
    g.fill(-20, 1, -4, -20, 1, -4, B('red_concrete')); g.set(-20, 2, -4, B('red_concrete')); g.set(-20, 3, -4, B('stone_button', face='floor', facing='north', powered='false'))
    g.set(-18, 0, -10, B('dirt')); g.tree(-18, 1, -10, 7); lamp_post(g, -21, 14, 'south', 6)
    g.swap(['bricks', 'granite'], [B('black_concrete_powder'), B('blackstone')], .6, (-14, 1, -14, 0, 10, 4), 3.5, .66)
    g.vines(.5, 5, .55, skip=('red_concrete',)); g.webs((-12, 1, -13, 20, 9, 1), .12); g.grow(.25)
    g.sleepers((-12, 1, -13, 7, 1, 3), 5, indoor=True); g.sleepers((9, 1, -13, 20, 1, 1), 4, indoor=True); g.sleepers((9, 6, -13, 20, 6, 1), 4, indoor=True); g.sleepers((-20, 1, 5, 22, 1, 22), 6, (('walker', 6), ('runner', 1), ('bloater', 1)))
    return g.finish()


@site(9, 'large', 'Supermarket')
def supermarket():
    """Looted on day three, defended on day nine. The trolleys were chained into a wall and the wall gave way."""
    g = Kit('supermarket', 241); r = g.rng
    x0, x1, z0, z1 = -26, 26, -26, 4
    g.pave(-34, -30, 34, 34, ASPHALT, ASPHALT_WORN, edge=.6, s=7, cut=.68, crack=.03); g.pave(-30, 4, 30, 8, WALK, WALK_WORN, s=5, cut=.72)
    W = [B('smooth_sandstone')] * 9 + [B('sandstone')]; GR = B('green_concrete'); FL = [B('white_concrete')] * 7 + [B('light_gray_concrete')]
    g.fill(x0, 0, z0, x1, 0, z1, FL); g.walls(x0, 1, z0, x1, 8, z1, W); g.fill(x0 + 1, 1, z0 + 1, x1 - 1, 7, z1 - 1, AIR); g.fill(x0, 8, z0, x1, 8, z1, B('smooth_stone')); g.walls(x0, 9, z0, x1, 9, z1, B('smooth_stone')); g.walls(x0, 1, z0, x1, 1, z1, B('polished_andesite')); g.walls(x0, 7, z0, x1, 7, z1, GR)
    for x in range(-18, 19):                                   # glass front between pillars
        for y in range(1, 6): g.set(x, y, z1, B('polished_andesite') if x % 6 == 0 else B('light_gray_stained_glass_pane') if r.random() < .5 and not -5 <= x <= 5 else AIR)
    for x in (-11, -10, 10, 11): g.set(x, 1, z1, B('spruce_planks')); g.set(x, 2, z1, B('spruce_planks'))
    # entrance block standing proud with the name over it
    for x in (-8, 8): g.fill(x, 1, z1 + 1, x, 9, z1 + 3, W)
    g.fill(-8, 6, z1 + 1, 8, 6, z1 + 3, B('smooth_stone')); g.fill(-12, 7, z1 + 4, 12, 15, z1 + 4, GR); g.fill(-12, 7, z1 + 3, 12, 9, z1 + 3, W); g.text(-11 + 3, 9, z1 + 4, 'MART', B('white_concrete'))
    g.fill(-12, 7, z1 + 4, 12, 7, z1 + 4, B('yellow_concrete')); g.fill(-12, 15, z1 + 4, 12, 15, z1 + 4, B('yellow_concrete'))
    for x in (-10, 0, 10): g.set(x, 10, z1 + 2, B('andesite_wall')); g.set(x, 10, z1 + 3, B('andesite_wall'))
    # aisles
    GOODS = [B('barrel', facing='up', open='false'), B('hay_block', axis='y'), B('melon'), B('pumpkin'), B('red_wool'), B('yellow_wool'), B('lime_wool'), B('orange_wool'), B('light_blue_wool')]
    for i, x in enumerate(range(-20, 14, 5)):
        fallen = i in (2, 5)
        for z in range(-18, -5):
            if fallen and z > -13:
                if r.random() < .6: g.set(x + r.choice([-1, 0, 1]), 1, z, r.choice([B('smooth_stone_slab', type='bottom'), B('light_gray_concrete'), B('barrel', facing='north', open='true')]))
                continue
            g.set(x, 1, z, B('light_gray_concrete')); g.set(x, 2, z, r.choice(GOODS) if r.random() < .3 else B('smooth_stone_slab', type='bottom') if r.random() < .5 else AIR); g.set(x, 3, z, B('smooth_stone_slab', type='bottom'))
            if r.random() < .18: g.set(x, 4, z, r.choice(GOODS))
        g.set(x, 4, -5 - 1, AIR); g.fill(x, 5, -6, x, 5, -6, B(('red', 'blue', 'orange', 'green', 'purple', 'cyan', 'yellow')[i] + '_concrete')); g.set(x, 6, -6, B('iron_bars')); g.set(x, 7, -6, B('iron_bars'))
    for x in range(-15, 6, 5):                                 # checkouts, one row, belts and tills
        g.fill(x, 1, -2, x, 1, 0, B('black_concrete')); g.set(x, 1, 1, B('light_gray_concrete')); g.set(x, 2, 1, B('iron_trapdoor', facing='north', half='bottom', open='true', powered='false', waterlogged='false')) if r.random() < .7 else None; g.fill(x + 1, 1, 0, x + 1, 1, 0, B('smooth_stone_slab', type='bottom'))
    for z in range(-22, -4):                                   # fridges on the west wall, produce on the east
        g.set(x0 + 1, 1, z, B('light_gray_concrete')); g.set(x0 + 1, 2, z, B('glass_pane') if r.random() < .5 else AIR); g.set(x0 + 1, 3, z, B('glass_pane') if r.random() < .5 else AIR); g.set(x0 + 1, 4, z, B('light_gray_concrete'))
    for x, z in ((18, -17), (18, -13), (18, -9), (22, -17), (22, -13), (22, -9)):
        g.fill(x, 1, z, x + 1, 1, z + 2, B('composter', level='7') if r.random() < .5 else B('spruce_slab', type='top'))
        for c in range(3): g.set(x, 2, z + c, r.choice([B('melon'), B('pumpkin'), B('moss_carpet'), B('brown_carpet'), AIR])) if bid(g.get(x, 1, z + c)) != 'composter' else None
    # back of house: butcher, store room, manager upstairs
    wall_x(g, x0 + 1, x1 - 1, -20, 1, 7, B('white_concrete'), doors=(-16, -15, 8, 9))
    g.fill(x0 + 1, 1, -25, x0 + 1, 4, -21, AIR); wall_z(g, -6, z0 + 1, -21, 1, 7, B('white_concrete'), doors=(-23,)); wall_z(g, 14, z0 + 1, -21, 1, 7, B('white_concrete'), doors=(-23,), door='iron_door')
    for x in range(-24, -8, 3): g.set(x, 7, -24, B('chain', axis='y')); g.set(x, 6, -24, B('chain', axis='y')); g.set(x, 5, -24, B('red_terracotta')); g.set(x, 4, -24, B('red_terracotta') if r.random() < .6 else AIR)
    g.fill(-22, 1, -22, -19, 1, -22, B('smooth_stone')); g.crate(-25, 1, -25, 'food'); g.crate(-24, 1, -25, 'food'); g.crate(-9, 1, -25, 'food')
    pallets(g, -3, -25, 3); pallets(g, 7, -25, 1); g.crate(12, 1, -25, 'food'); g.crate(11, 1, -25, 'utility'); g.fill(3, 1, z0, 6, 4, z0, AIR); g.fill(3, 5, z0, 6, 5, z0, B('iron_bars'))
    # the last camp, in the manager's corner behind the freezer door
    g.bed(20, 1, -25, 'east', 'blue'); g.bed(20, 1, -23, 'east', 'red'); g.bed(17, 1, -25, 'east', 'green'); g.crate(25, 1, -21, 'weapons'); g.crate(25, 1, -24, 'medical'); g.crate(16, 1, -21, 'food'); g.set(18, 1, -21, B('campfire', lit='false', signal_fire='false', facing='north', waterlogged='false')); g.set(22, 1, -21, B('skeleton_skull', rotation='6'))
    # pharmacy counter in the front corner
    wall_z(g, 17, -4, 3, 1, 4, B('white_concrete'), doors=(-1,)); g.fill(18, 1, -4, 25, 1, -4, B('lime_concrete')); g.set(21, 1, -4, AIR); g.fill(18, 4, -4, 25, 4, -4, B('lime_concrete')); g.crate(25, 1, 2, 'medical'); g.crate(24, 1, 2, 'medical'); g.set(25, 1, -2, B('brewing_stand', has_bottle_0='true', has_bottle_1='false', has_bottle_2='false'))
    for z in range(-3, 2): g.set(25, 3, z, B('smooth_quartz_slab', type='bottom'))
    # wall of trolleys and shelves across the doors, broken in the middle
    for x in range(-16, 17):
        if -2 <= x <= 1: continue
        for y in range(1, 3 + (x % 3 == 0)):
            if r.random() < .85: g.set(x, y, z1 + 1 if abs(x) > 8 else z1 + 2, r.choice([B('iron_bars'), B('iron_bars'), B('light_gray_concrete'), B('spruce_planks'), B('chain', axis='x')]))
    for x, z, c in ((-1, 5, 3), (3, 9, 1), (-4, 12, 2)): g.set(x, 1, z, B('skeleton_skull', rotation=str(c * 4)))
    # skylight hole in the roof, rooftop plant, survivors' SOS
    g.blast(-14, 8, -12, 3.6); g.rubble(-14, 1, -12, 3, RUBBLE, 2, .7); g.shrub(-14, 2, -12, 2); ac_unit(g, 6, 9, -18, 3, 3); ac_unit(g, 14, 9, -10, 3, 2); ac_unit(g, -4, 9, -20, 2, 2)
    for z in (-8,):
        for i, ch in enumerate('SOS'):
            F = {'S': ('111', '100', '111', '001', '111'), 'O': ('111', '101', '101', '101', '111')}[ch]
            for a, row in enumerate(F):
                for b, v in enumerate(row):
                    if v == '1': g.set(-4 + i * 5 + b, 9, z + a, B('red_carpet'))
    for y in range(1, 10): g.set(x1 + 1, y, -14, B('ladder', facing='east'))
    g.crate(20, 9, -20, 'weapons'); g.set(19, 9, -20, B('green_wool')); g.set(19, 9, -21, B('green_wool'))
    # car park
    for x in range(-30, 31, 4):
        for z0_ in (12, 24): g.fill(x, 0, z0_, x, 0, z0_ + 6, B('white_concrete')) if r.random() < .85 else None
    cols = ['white', 'red', 'blue', 'gray', 'black', 'green', 'yellow', 'orange']
    for x, z, t in ((-28, 12, 0), (-20, 12, 2), (-8, 13, 0), (4, 12, 2), (12, 12, 0), (24, 12, 2), (-24, 24, 0), (-16, 25, 2), (0, 24, 0), (16, 24, 0), (28, 24, 2)):
        g.paste(car(cols[(x + z) % 8], r.choice([.1, .3, .5, .9]), x + 50, r.choice(['sedan', 'sedan', 'wagon', 'van', 'pickup'])), x + 2, 0, z + (6 if t else 0), t)
    g.paste(humvee(4, True, .2), 8, 0, 21, 1)
    for x in (-18, 18): g.fill(x, 1, 21, x, 1, 21, B('yellow_concrete')); lamp_post(g, x, 21, 'south', 8, broken=x > 0)
    for x in (-13, -12): g.fill(x, 1, 20, x, 1, 22, B('iron_bars'))
    for _ in range(12):
        x, z = r.randint(-30, 30), r.randint(9, 32)
        if is_air(g.get(x, 1, z)): shopping_cart(g, x, 1, z, r.choice(list(DIRS)))
    g.fill(28, 1, -26, 31, 2, -25, B('green_concrete')); g.fill(28, 3, -26, 31, 3, -25, B('polished_blackstone_slab', type='bottom'))
    g.crate(29, 1, -23, 'utility')
    g.vines(.55, 6, .52, skip=('green_concrete', 'white_concrete', 'yellow_concrete')); g.webs((x0 + 1, 1, z0 + 1, x1 - 1, 7, z1 - 1), .12); g.grow(.25)
    g.sleepers((x0 + 2, 1, -19, 16, 1, 2), 14, (('walker', 8), ('runner', 1), ('bloater', 1)), True); g.sleepers((x0 + 2, 1, z0 + 1, 12, 1, -21), 5, indoor=True); g.sleepers((-30, 1, 9, 30, 1, 32), 12)
    return g.finish()


@site(6, 'large', 'Mercy hospital')
def hospital():
    """Four floors, one working stairwell. Quarantine started on the third floor and came down."""
    g = Kit('hospital', 251); r = g.rng
    x0, x1, z0, z1, FH = -24, 24, -22, -4, 5
    g.pave(-34, -28, 34, 32, YARD, SOIL, edge=1, s=8, cut=.66); g.pave(-32, 2, 32, 30, ASPHALT, ASPHALT_WORN, edge=.4, s=7, cut=.7, crack=.03); g.pave(-28, -4, 28, 4, WALK, WALK_WORN, s=5, cut=.7)
    WALL = [B('white_concrete')] * 11 + [B('smooth_quartz'), B('light_gray_concrete')]; BAND = B('light_blue_terracotta')
    top = shell(g, x0, z0, x1, z1, 4, FH, WALL, [B('smooth_quartz')] * 6 + [B('light_gray_concrete')], 'light_blue_stained_glass_pane', BAND, bay=4, broken=.4, boarded=.12, parapet=B('white_concrete'))
    IN = B('white_terracotta')
    for f in range(4):                                         # a corridor down the middle, wards both sides
        b = f * FH + 1; t = b + FH - 2
        for z in (-15, -11): wall_x(g, x0 + 1, x1 - 1, z, b, t, IN, doors=tuple(range(x0 + 4, x1 - 2, 8)) + (-1, 0), door='birch_door')
        for x in range(x0 + 8, x1 - 2, 8):
            g.fill(x, b, z0 + 1, x, t, -16, IN); g.fill(x, b, -10, x, t, z1 - 1, IN)
        for x in range(x0 + 1, x1): g.set(x, b - 1, -13, B(('lime', 'light_blue', 'red', 'yellow')[f] + '_concrete')) if x % 9 else None
        for x in range(x0 + 3, x1, 7): g.set(x, t + 1, -13, B('redstone_lamp', lit='false'))
    # lift shaft (open, ladder) and the main stair in the middle bays
    for f in range(4): g.fill(-7, f * FH + 1, -21, -1, f * FH + 4, -16, AIR)
    for f in range(4):
        b = f * FH + 1
        g.fill(-7, b, -21, -7, b + 3, -16, IN)
        if f < 3: flight(g, -6, b, -20, 'east', 5, 'polished_andesite', 2, B('smooth_stone'))
        else:
            flight(g, -6, b, -20, 'east', 5, 'polished_andesite', 2, B('smooth_stone'))
    g.fill(-2, top, -20, 0, top, -19, AIR); g.set(-2, top, -20, B('polished_andesite_stairs', facing='east', half='bottom')); g.set(-2, top, -19, B('polished_andesite_stairs', facing='east', half='bottom'))
    g.walls(-7, top + 1, -22, 2, top + 4, -17, WALL); g.fill(-6, top + 1, -21, 1, top + 4, -18, AIR); g.fill(-7, top + 5, -22, 2, top + 5, -17, B('smooth_stone')); g.fill(2, top + 1, -20, 2, top + 2, -19, AIR); g.fill(-1, top, -21, 1, top, -18, B('smooth_stone')); g.fill(-6, top, -20, -3, top, -19, AIR)
    g.fill(4, 1, -21, 7, top - 1, -18, AIR); g.walls(3, 1, -21, 7, top - 1, -17, B('light_gray_concrete')); g.fill(4, 0, -20, 6, 0, -18, B('smooth_stone'))
    for f in range(4): g.fill(5, f * FH + 1, -17, 5, f * FH + 2, -17, AIR); g.fill(4, f * FH + 5, -20, 6, f * FH + 5, -18, AIR) if f < 3 else None
    for y in range(1, top - 3): g.set(5, y, -20, B('ladder', facing='south'))
    g.fill(4, 1, -20, 4, 1, -18, B('smooth_stone')); g.fill(3, 1, -21, 3, top - 1, -21, IN)
    # ground floor: open lobby and emergency hall
    g.fill(-7, 1, -11, 7, 4, z1 - 1, AIR); g.fill(-7, 1, -11, -7, 4, z1 - 1, IN); g.fill(7, 1, -11, 7, 4, z1 - 1, IN); g.fill(-7, 1, -8, -7, 2, -7, AIR); g.fill(7, 1, -8, 7, 2, -7, AIR)
    g.fill(-3, 1, -10, 3, 1, -10, B('birch_planks')); g.set(-3, 1, -9, B('birch_planks')); g.set(3, 1, -9, B('birch_planks')); g.set(0, 1, -10, AIR); g.set(2, 2, -10, B('lectern', facing='south', has_book='false', powered='false'))
    for x in (-5, 5):
        for z in (-9, -7, -6): g.stair(x, 1, z, 'warped', 'west' if x < 0 else 'east')
    g.fill(-4, 1, z1, 4, 4, z1, AIR); [g.set(x, y, z1, B('light_blue_stained_glass_pane')) for x in (-4, -3, 3, 4) for y in (1, 2, 3, 4) if r.random() < .6]
    # wards, operating theatres, pharmacy, lab
    for f in range(4):
        b = f * FH + 1
        for i, x in enumerate(range(x0, x1 - 6, 8)):
            for z, face in ((-21, 'north'), (-6, 'south')):
                if face == 'north' and -9 < x < 8 or f == 0 and face == 'south' and -9 < x < 7: continue
                kind = (i + f * 3 + (z > -10)) % 5
                bz = z + (1 if face == 'north' else -1) * 1
                if kind in (0, 1, 2):
                    for a in (2, 5):
                        if r.random() < .85: g.bed(x + a, b, bz, face, 'white')
                        g.set(x + a + 1, b, z if face == 'north' else z + 1, B('barrel', facing='up', open='false')) if r.random() < .5 else None
                        if r.random() < .4: g.fill(x + a - 1, b, bz, x + a - 1, b + 1, bz, B('light_blue_wool'))
                elif kind == 3:
                    g.fill(x + 3, b, bz, x + 5, b, bz, B('smooth_quartz')); g.set(x + 4, b + 3, bz, B('redstone_lamp', lit='false')); g.set(x + 4, b + 1, bz, B('red_carpet')); g.set(x + 2, b, bz, B('brewing_stand', has_bottle_0='true', has_bottle_1='false', has_bottle_2='true'))
                else:
                    desk(g, x + 3, b, bz, 'south' if face == 'north' else 'north', 'birch'); g.set(x + 6, b, bz, B('bookshelf')); g.set(x + 6, b + 1, bz, B('bookshelf'))
    for x, f, z, k in ((-23, 0, -21, 'medical'), (-10, 0, -21, 'medical'), (22, 0, -5, 'medical'), (-22, 1, -5, 'medical'), (10, 1, -21, 'food'), (22, 1, -16, 'utility'), (-23, 2, -16, 'medical'), (6, 2, -5, 'medical'), (22, 2, -21, 'weapons'), (-10, 3, -5, 'medical'), (12, 3, -5, 'medical'), (-17, 3, -21, 'weapons')): g.set(x, f * FH + 2, z, AIR); g.crate(x, f * FH + 1, z, k)
    # third floor quarantine: plastic sheets, red tape, burnt patch
    for x in (-9, 9):
        for z in (-14, -13, -12):
            for y in range(11, 15): g.set(x, y, z, B('white_stained_glass_pane') if r.random() < .75 else AIR)
        g.set(x, 11, -13, AIR); g.set(x, 12, -13, AIR)
    # a bite out of the east corner, every floor open to the air
    for y in (18, 13, 8): g.blast(25, y, -4, 5.5 - (18 - y) * .15)
    g.rubble(26, 1, -1, 5, RUBBLE + [B('white_concrete')] * 4, 3, .9)
    # roof: helipad with the last flight on it, plant, the great red cross
    g.fill(8, top + 1, -21, 22, top + 1, -8, B('smooth_stone'))
    for a in range(-6, 7):
        for c in range(-6, 7):
            d = math.hypot(a, c)
            if d < 6.5: g.set(15 + a, top + 1, -14 + c, B('yellow_concrete') if d > 5.4 else B('white_concrete') if abs(a) == 2 and abs(c) < 4 or c == 0 and abs(a) < 2 else B('gray_concrete'))
    for z in (-20, -19): g.stair(7, top + 1, z, 'polished_andesite', 'east')
    g.crate(21, top + 2, -20, 'weapons'); g.crate(20, top + 2, -20, 'medical'); g.set(9, top + 2, -9, B('skeleton_skull', rotation='5')); g.set(12, top + 2, -17, B('skeleton_skull', rotation='11'))
    ac_unit(g, -20, top + 1, -18, 4, 3); ac_unit(g, -13, top + 1, -18, 3, 3)
    X = -14
    g.fill(X - 6, top + 1, z1 + 0, X + 6, top + 13, z1 + 0, B('white_concrete')); g.fill(X - 1, top + 3, z1 + 1, X + 1, top + 11, z1 + 1, B('red_concrete')); g.fill(X - 4, top + 6, z1 + 1, X + 4, top + 8, z1 + 1, B('red_concrete'))
    for x in (X - 5, X, X + 5):
        for k in range(5): g.set(x, top + 1 + k * 2, z1 - 5 + k, B('andesite_wall')); g.set(x, top + 2 + k * 2, z1 - 5 + k, B('andesite_wall'))
    # emergency canopy with ambulances backed up to it
    g.fill(-9, 5, z1 + 1, 9, 5, 4, B('smooth_quartz')); g.fill(-9, 5, 5, 9, 9, 5, B('red_concrete')); g.fill(-9, 10, 5, 9, 11, 5, B('red_concrete')); g.text(-3, 6, 5, 'ER', B('white_concrete'))
    for x in (-9, 9): g.fill(x, 1, 4, x, 4, 4, B('smooth_quartz')); 
    g.paste(ambulance(1), -13, 0, 1, 0); g.paste(ambulance(2, .5), 13, 0, 8, 1); g.paste(ambulance(3, .3), 4, 0, 10, 3)
    # triage tents and a barrier line in the car park
    g.paste(army_tent(9, 4, 'white'), -20, 0, 22, 1); g.paste(army_tent(9, 6, 'white'), -20, 0, 14, 1)
    for z in (14, 22): g.bed(-17, 1, z - 1, 'west', 'white') if is_air(g.get(-17, 1, z - 1)) else None
    g.crate(-13, 1, 22, 'medical'); g.crate(-13, 1, 14, 'medical')
    for i, (x, z) in enumerate(line(-4, 26, 28, 26)): g.set(x, 1, z, B('orange_concrete') if i % 2 else B('white_concrete')) if r.random() < .8 else None
    g.paste(humvee(7, True, .2), 6, 0, 21, 1); g.paste(car('white', .9, 3), 22, 0, 20, 0); g.paste(car('blue', .3, 4, 'wagon'), 28, 0, 14, 0); g.paste(car('gray', .5, 5, 'van'), 14, 0, 28, 1)
    for x in range(12, 32, 4): g.fill(x, 0, 12, x, 0, 18, B('white_concrete'))
    for i in range(9): g.set(-28 + i % 3, 1, -16 + (i // 3) * 3, B('white_wool')); g.set(-28 + i % 3, 1, -15 + (i // 3) * 3, B('white_wool')) if r.random() < .8 else None
    lamp_post(g, -32, 6, 'east', 7); lamp_post(g, 32, 24, 'west', 7, broken=True)
    for x, z in ((-31, -4), (31, -10)): g.set(x, 0, z, B('dirt')); g.tree(x, 1, z, 7)
    g.vines(.45, 6, .57, skip=('red_concrete',), length=9); g.webs((x0 + 1, 1, z0 + 1, x1 - 1, top - 1, z1 - 1), .1); g.grow(.25)
    for f in range(4): g.sleepers((x0 + 1, f * FH + 1, z0 + 1, x1 - 1, f * FH + 1, z1 - 1), (7, 8, 11, 8)[f], (('walker', 9), ('runner', 1), ('bloater', 1)), True)
    g.sleepers((-28, 1, 2, 30, 1, 28), 10); g.sleepers((8, top + 2, -20, 21, top + 2, -9), 3, (('armored', 1),))
    # up the outside: an AC unit, the window ledges, round the corner to a balcony on the west face
    puzzles.route(g, [(-12, 2, -2, 'iron_block'), (-15, 3, -3, 'iron_block'), (-18, 4, -3, 'smooth_quartz'), (-21, 5, -3, 'smooth_quartz'), (-24, 6, -3, 'smooth_quartz'),
                      (-25, 6, -5, 'smooth_quartz'), (-25, 7, -8, 'iron_block'), (-25, 8, -11, 'smooth_quartz'), (-25, 9, -14, 'light_gray_concrete')],
                  (-26, -17, -25, -14), 'rifle_case', (-25, -16), 'south', ledge_block='light_gray_concrete')
    for z in range(-17, -13): g.set(-26, 9, z, B('iron_bars'))
    g.fill(-27, 12, -18, -24, 12, -13, B('light_gray_concrete'))            # a canopy, so nothing falls onto it from the roof
    g.fill(-24, 9, -18, -24, 13, -13, WALL)                                  # no dropping onto it from a window
    return g.finish()


STACK = [B('light_gray_concrete')] * 8 + [B('andesite')]


def cooling_tower(g, cx, cz, h=30, broken=None, seed=0):
    """Hollow hyperbolic shell on slanted legs. broken: angle in degrees where the wall has come down."""
    CON = [B('light_gray_concrete')] * 9 + [B('light_gray_concrete_powder'), B('andesite')]
    rad = lambda y: 6.6 * math.sqrt(1 + ((y - h * .72) / (h * .62)) ** 2) + .4
    for y in range(0, h + 1):
        R = rad(y)
        for x in range(-13, 14):
            for z in range(-13, 14):
                d = math.hypot(x, z)
                if y == 0 and d < R + .5: g.set(cx + x, 0, cz + z, B('smooth_stone') if d > R - 1.2 else g.pick([B('mud'), B('coarse_dirt'), B('packed_mud'), B('moss_block')])); continue
                if not R - 1.05 < d <= R + (.25 if y < h else .8): continue
                a = math.degrees(math.atan2(z, x)) % 360
                if y < 4 and int(a / 12) % 2: continue         # legs
                if broken is not None:
                    da = abs((a - broken + 180) % 360 - 180)
                    if y > 6 + da * .42 + g.noise(x, y, z, 3) * 7: continue
                m = g.pick(CON)
                if y in (h - 2, h - 5): m = B('red_terracotta') if y == h - 2 else m
                if g.noise(cx + x, y * .35, z, 2.2) > .74: m = B('light_gray_terracotta') if y > h * .4 else B('mossy_cobblestone')
                g.set(cx + x, y, cz + z, m)


@site(5, 'large', 'Dead power plant')
def power_plant():
    """The grid went when the last shift stopped answering. One tower fell on the switchyard."""
    g = Kit('power_plant', 261); r = g.rng
    g.pave(-46, -36, 46, 36, YARD, SOIL, edge=1, s=9, cut=.6); g.pave(-42, -6, 42, 32, [B('light_gray_concrete')] * 8 + [B('smooth_stone'), B('gravel')], WALK_WORN, edge=.4, s=7, cut=.66, crack=.02)
    cooling_tower(g, -28, -18, 32); cooling_tower(g, 0, -20, 32, broken=60)
    g.rubble(8, 1, -7, 6, RUBBLE + [B('light_gray_concrete')] * 6, 4, .9); g.rubble(12, 1, -13, 4, RUBBLE + [B('light_gray_concrete')] * 5, 3, .85)
    for x, z, w, h in ((14, -9, 3, 4), (4, -4, 4, 2)):
        for i in range(w):
            for k in range(h): g.set(x + i, 1 + k, z + k // 2, B('light_gray_concrete')) if r.random() < .9 else None
    # turbine hall
    x0, x1, z0, z1, H = -34, 2, 4, 20, 13
    BR = [B('bricks')] * 9 + [B('granite'), B('terracotta')]; ST = B('polished_deepslate')
    g.fill(x0, 0, z0, x1, 0, z1, [B('smooth_stone')] * 5 + [B('polished_andesite')]); g.walls(x0, 1, z0, x1, H, z1, BR); g.fill(x0 + 1, 1, z0 + 1, x1 - 1, H - 1, z1 - 1, AIR)
    for x in range(x0, x1 + 1, 6):
        for z in (z0, z1): g.fill(x, 1, z, x, H + 1, z, ST)
        for y in range(3, 10):
            for z in (z0, z1):
                for k in range(2, 5):
                    if x + k < x1: g.set(x + k, y, z, B('light_blue_stained_glass_pane') if r.random() < .5 else AIR if r.random() < .8 else B('iron_bars'))
    for z in range(z0, z1 + 1):                                # saw-tooth roof
        for x in range(x0, x1 + 1):
            k = (z - z0) % 8
            y = H + (k // 2 if z < z1 else 0)
            g.set(x, y, z, B('gray_stained_glass') if k == 7 and x % 6 else B('deepslate_tiles'))
            if k == 7:
                for q in range(H, y): g.set(x, q, z, B('gray_stained_glass') if x % 6 and r.random() < .7 else B('polished_deepslate') if x % 6 == 0 else AIR)
            if x in (x0, x1):
                for q in range(H, y): g.set(x, q, z, g.pick(BR))
    g.blast(-10, H + 1, 12, 4); g.rubble(-10, 1, 9, 3, RUBBLE, 2, .7)
    for x in range(-30, -4, 9):                                # three turbines
        for i in range(7):
            R = (1.6, 2.4, 2.9, 2.9, 2.4, 2.4, 1.6)[i]
            for a in range(-3, 4):
                for c in range(-3, 4):
                    if math.hypot(a, c) <= R: g.set(x + i, 3 + a, 12 + c, B('cyan_terracotta') if i in (2, 3) else B('light_gray_concrete') if i in (1, 4, 5) else B('polished_deepslate')) if 3 + a > 0 else None
            g.fill(x + i, 1, 10, x + i, 1, 14, ST)
        g.set(x + 7, 3, 12, B('basalt', axis='x')); g.set(x - 1, 3, 12, B('basalt', axis='x'))
    for x in range(x0 + 1, x1):                                # gantry crane rail and catwalk
        for z in (z0 + 1, z1 - 1): g.set(x, 10, z, B('yellow_concrete') if z == z0 + 1 else B('polished_deepslate')) 
        g.set(x, 6, z1 - 1, B('smooth_stone_slab', type='top')); g.set(x, 6, z1 - 2, B('smooth_stone_slab', type='top'))
    g.fill(-17, 10, z0 + 1, -15, 11, z1 - 1, B('yellow_concrete')); g.fill(-16, 7, 11, -16, 9, 11, B('chain', axis='y'))
    for y in range(1, 7): g.set(-33, y, z1 - 1, B('ladder', facing='east')); 
    g.set(-33, 6, z1 - 2, AIR)
    for x in range(-28, 2, 7): g.fill(x, 1, z1 - 1, x, 5, z1 - 1, B('andesite_wall'))
    g.crate(-1, 7, z1 - 1, 'weapons'); g.crate(-2, 7, z1 - 2, 'utility')
    for x in (-20, -19, -18): g.fill(x, 1, z1, x, 4, z1, AIR)
    g.fill(x1, 1, 10, x1, 3, 11, AIR)
    # control block on the east end, two floors, wall of dials
    top = shell(g, 2, 4, 16, 20, 2, 5, [B('light_gray_concrete')] * 8 + [B('andesite')], B('polished_andesite'), 'gray_stained_glass_pane', B('yellow_terracotta'), bay=4, broken=.4, parapet=B('light_gray_concrete'))
    g.fill(x1, 1, 10, x1, 2, 11, AIR); g.fill(x1, 6, 18, x1, 9, 19, B('light_gray_concrete')); g.set(x1, 7, 18, AIR); g.set(x1, 8, 18, AIR); g.set(x1, 7, 19, AIR); g.set(x1, 8, 19, AIR); g.set(3, 6, 18, B('smooth_stone')); g.set(3, 6, 19, B('smooth_stone'))
    flight(g, 6, 1, 17, 'east', 5, 'polished_andesite', 2, B('smooth_stone')); g.fill(16, 1, 12, 16, 2, 13, AIR)
    for x in range(4, 15):
        for y in (7, 8, 9): g.set(x, y, 5, r.choice([B('light_gray_concrete'), B('light_gray_concrete'), B('redstone_lamp', lit='false'), B('black_concrete'), B('observer', facing='north', powered='false'), B('red_concrete')]))
        g.set(x, 6, 5, B('light_gray_concrete'))
    for x in (4, 8, 12): desk(g, x, 6, 8, 'south', 'dark_oak')
    g.crate(15, 6, 10, 'utility'); g.crate(3, 6, 12, 'food'); g.crate(15, 1, 5, 'weapons'); g.crate(3, 1, 5, 'utility'); g.crate(14, 1, 19, 'medical')
    # twin stacks, banded
    for x, h in ((22, 38), (30, 38)):
        for y in range(1, h if x == 22 else 31):
            R = 2.5 if y < 12 else 1.9
            for a in range(-3, 4):
                for c in range(-3, 4):
                    if R - 1.1 < math.hypot(a, c) <= R: g.set(x + a, y, 10 + c, B('red_concrete' if (y // 4) % 2 else 'white_concrete') if y > 18 else g.pick(STACK)) if x == 22 or y < 26 or g.noise(a, y, c, 2) < .5 else None
        g.fill(x - 3, 0, 7, x + 3, 0, 13, B('smooth_stone'))
    for y in range(1, 37): g.set(22, y, 13 if y < 12 else 12, B('ladder', facing='south')) 
    g.fill(17, 7, 10, 19, 8, 11, B('light_gray_concrete')); g.fill(25, 6, 10, 27, 7, 11, B('light_gray_concrete'))
    # switchyard: transformers and lattice gantries, half under the fallen wall
    chainlink(g, line(18, -28, 42, -28) + line(42, -27, 42, -2) + line(41, -2, 28, -2) + line(18, -27, 18, -18), 3)
    for x in (23, 31, 38):
        for z in (-23, -13):
            g.fill(x - 1, 1, z - 1, x + 1, 3, z + 2, B('light_gray_concrete') if r.random() < .7 else B('black_concrete')); g.fill(x - 2, 1, z, x - 2, 2, z + 1, B('iron_bars')); g.fill(x + 2, 1, z, x + 2, 2, z + 1, B('iron_bars'))
            for a in (-1, 1): g.set(x + a, 4, z, B('brown_terracotta')); g.set(x + a, 5, z, B('lightning_rod', facing='up', powered='false'))
    for z in (-26, -18, -8):
        for x in (20, 40): 
            for y in range(1, 13): g.set(x, y, z, B('iron_bars') if y % 3 else B('andesite_wall'))
        for x in range(20, 41): g.set(x, 12, z, B('iron_bars') if x % 4 else B('polished_andesite'))
        for x in (25, 30, 35): g.set(x, 11, z, B('brown_terracotta')); g.set(x, 10, z, B('chain', axis='y'))
    for x in (25, 30, 35):
        for z in range(-25, -8):
            if z != -18: g.set(x, 10 if min(abs(z + 26), abs(z + 18), abs(z + 8)) < 3 else 9, z, B('chain', axis='z')) if r.random() < .92 else None
    g.crate(39, 1, -4, 'utility'); g.crate(27, 1, -18, 'utility')
    # coal heap, conveyor to the hall, gate, last convoy
    g.rubble(30, 1, 24, 6, [B('coal_block'), B('black_concrete_powder'), B('black_concrete_powder')], 5, .97)
    for i in range(12): g.fill(28 - i, 6 + i // 3, 21, 28 - i, 6 + i // 3, 22, B('polished_deepslate')); g.set(28 - i, 7 + i // 3, 21, B('black_carpet')); g.set(28 - i, 7 + i // 3, 22, B('black_carpet')); 
    for x in (27, 22, 17): g.fill(x, 1, 21, x, 5 + (28 - x) // 3, 21, B('andesite_wall'))
    chainlink(g, line(-44, 34, -6, 34) + line(4, 34, 44, 34) + line(44, 33, 44, 0), 3); g.paste(humvee(9, True, .3), -1, 0, 30, 1); sandbags(g, line(-6, 31, -2, 31) + line(3, 32, 8, 32), 2, gaps=.2); g.crate(4, 1, 30, 'weapons')
    g.paste(army_truck(5, wreck=.3), -14, 0, 24, 1); g.paste(car('yellow', .3, 3, 'pickup'), 12, 0, 26, 0); g.paste(car('white', .8, 4, 'van'), -30, 0, 27, 3); generator(g, -38, 26); generator(g, -38, 22, color='orange')
    flood_light(g, 14, 31, 7); flood_light(g, -42, 30, 7)
    # nest inside the standing tower
    g.set(-28, 0, -18, B('water', level='0')); g.webs((-34, 1, -24, -22, 4, -12), .1); g.crate(-27, 1, -21, 'weapons'); g.crate(-31, 1, -17, 'medical'); g.tree(1, 1, -22, 9); g.shrub(-3, 1, -19, 2)
    for a in range(0, 360, 40): g.set(-28 + round(5 * math.cos(math.radians(a))), 1, -18 + round(5 * math.sin(math.radians(a))), B('bone_block', axis='y')) if a % 80 else None
    g.vines(.5, 7, .55, length=10); g.webs((x0 + 1, 1, z0 + 1, 15, 9, z1 - 1), .08); g.grow(.25)
    g.sleepers((-34, 1, -25, -22, 1, -12), 10, (('walker', 5), ('bloater', 2), ('brute', 1))); g.sleepers((x0 + 1, 1, z0 + 1, x1 - 1, 1, z1 - 1), 9, (('walker', 6), ('armored', 1), ('bloater', 1)), True); g.sleepers((3, 6, 6, 15, 6, 16), 4, indoor=True); g.sleepers((3, 1, 5, 15, 1, 16), 3, indoor=True); g.sleepers((-40, 1, 22, 40, 1, 32), 7); g.sleepers((19, 1, -27, 41, 1, -3), 5)
    # in the turbine hall: off the catwalk over broken pipe brackets to the crane driver's cab
    pipe = 'waxed_weathered_cut_copper'
    puzzles.route(g, [(-7, 7, 18, None), (-7, 8, 15, pipe), (-4, 9, 15, pipe), (-4, 9, 12, pipe), (-1, 10, 12, pipe)],
                  (-2, 7, 0, 9), 'rifle_case', (-2, 8), 'east', ledge_block='polished_deepslate')
    for x, y, z in ((-7, 6, 15), (-4, 7, 15), (-4, 7, 12), (-1, 8, 12)): g.set(x, y, z, B('chain', axis='y'))
    for z in range(7, 10): g.set(1, 10, z, B('iron_bars'))
    puzzles.sump(g, 8, 4, wall='light_gray_concrete')
    return g.finish()
