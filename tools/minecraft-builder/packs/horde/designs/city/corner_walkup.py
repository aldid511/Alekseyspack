"""Corner brick apartment walk-up: ground-floor corner deli, two flats per upper floor, stairwell, iron fire escape, rooftop water tank."""
from ruin import *
import math


def st(mat, f, half='bottom'):
    return B(mat + '_stairs', facing=f, half=half, shape='straight')


def l_footprint(x, z):
    """True if (x, z) lies inside the L-shaped building footprint (including outer walls)."""
    return (3 <= x <= 19 and 10 <= z <= 19) or (10 <= x <= 19 and 3 <= z <= 19)


def l_interior(x, z):
    """True if (x, z) lies strictly inside the L-shaped outer walls."""
    return (4 <= x <= 18 and 11 <= z <= 18) or (11 <= x <= 18 and 4 <= z <= 18)


def l_outer_wall(x, z):
    return l_footprint(x, z) and not l_interior(x, z)


def draw_sign_south(g, text, start_x, top_y, z, fg, bg):
    """Draw 5-row FONT text reading left-to-right when viewed from the south (+z)."""
    cur = start_x
    for ch in text:
        rows = FONT[ch]
        w = len(rows[0])
        for r, row in enumerate(rows):
            for c, bit in enumerate(row):
                g.set(cur + c, top_y - r, z, fg if bit == '1' else bg, 'wall')
        cur += w + 1


def draw_sign_east(g, text, start_z, top_y, x, fg, bg):
    """Draw 5-row FONT text reading left-to-right when viewed from the east (+x).
    Facing west from +x, +z is left and -z is right, so z decreases left-to-right."""
    cur = start_z
    for ch in text:
        rows = FONT[ch]
        w = len(rows[0])
        for r, row in enumerate(rows):
            for c, bit in enumerate(row):
                g.set(x, top_y - r, cur - c, fg if bit == '1' else bg, 'wall')
        cur -= w + 1


def build_exterior(g, cond):
    seed = g.seed
    base = mix(seed, 'deepslate_bricks', ('polished_deepslate', .25), ('cracked_deepslate_bricks', .15))
    shop_wall = mix(seed + 1, 'stone_bricks', ('andesite', .2), ('cracked_stone_bricks', .12))
    brick = mix(seed + 2, 'bricks', ('terracotta', .16), ('granite', .1), ('mud_bricks', .06))
    pier_brick = mix(seed + 11, 'bricks', ('polished_granite', .12), ('mud_bricks', .12))
    roof_mat = mix(seed + 3, 'gray_concrete', ('andesite', .25), ('gravel', .18), ('tuff', .12))
    trim = 'smooth_sandstone'

    # Floors & outer walls for all 3 storeys:
    # Floor 1 (ground): floor y=0, air y=1..4 (tall corner shop)
    # Floor 2: floor y=5, air y=6..8
    # Floor 3: floor y=9, air y=10..12
    # Roof: slab y=13, parapet y=14..15
    for x in range(3, 20):
        for z in range(3, 20):
            if not l_footprint(x, z):
                continue
            if l_interior(x, z):
                if x <= 7:
                    g.set(x, 0, z, 'polished_andesite' if (x + z) % 2 else 'stone_bricks', 'floor')
                elif z >= 11:
                    g.set(x, 0, z, 'white_terracotta' if (x + z) % 2 else 'light_gray_terracotta', 'floor')
                else:
                    g.set(x, 0, z, 'spruce_planks', 'floor')
                g.set(x, 5, z, 'oak_planks', 'floor')
                g.set(x, 9, z, 'oak_planks', 'floor')
                g.set(x, 13, z, roof_mat(x, 13, z), 'roof')

            if l_outer_wall(x, z):
                g.set(x, 0, z, 'polished_deepslate', 'wall')
                g.set(x, 1, z, base(x, 1, z), 'wall')
                for y in range(2, 5):
                    g.set(x, y, z, shop_wall(x, y, z), 'wall')
                g.set(x, 5, z, trim, 'wall')
                for y in range(6, 13):
                    g.set(x, y, z, brick(x, y, z), 'wall')
                g.set(x, 13, z, trim, 'wall')
                g.set(x, 14, z, brick(x, 14, z), 'wall')
                g.set(x, 15, z, B('smooth_sandstone_slab', type='bottom'), 'trim')

    # Brick piers every 4 blocks (1 block proud) with stone bases & limestone capitals
    south_piers = [(x, 20) for x in (3, 7, 11, 15, 19)]
    east_piers = [(20, z) for z in (3, 7, 11, 15, 19)]
    north_piers = [(x, 2) for x in (10, 14, 19)] + [(x, 9) for x in (3, 7)]
    west_piers = [(2, z) for z in (10, 14, 19)] + [(9, z) for z in (3, 7)]

    for px, pz in south_piers + east_piers + north_piers + west_piers:
        g.set(px, 1, pz, 'polished_deepslate', 'wall')
        for y in range(2, 5):
            g.set(px, y, pz, 'stone_bricks', 'wall')
        g.set(px, 5, pz, 'cut_sandstone', 'wall')
        for y in range(6, 13):
            g.set(px, y, pz, pier_brick(px, y, pz), 'wall')
        g.set(px, 13, pz, 'cut_sandstone', 'wall')
        g.set(px, 14, pz, 'bricks', 'wall')
        g.set(px, 15, pz, B('smooth_sandstone_slab', type='bottom'), 'trim')

    # Proud stone belt course at y=5, subtle brick stringcourse at y=9, corbeled cornice at y=13
    def add_trim_ledge(x, z, outward_f):
        opp = {'north': 'south', 'south': 'north', 'east': 'west', 'west': 'east'}[outward_f]
        if g.empty(x, 5, z):
            g.set(x, 5, z, B('smooth_sandstone_slab', type='bottom'), 'trim')
        if g.empty(x, 9, z):
            g.set(x, 9, z, B('brick_slab', type='top'), 'trim')
        if g.empty(x, 13, z):
            g.set(x, 13, z, st('smooth_sandstone', opp, 'top'), 'trim')

    for x in range(3, 20):
        add_trim_ledge(x, 20, 'south')
    for z in range(3, 20):
        add_trim_ledge(20, z, 'east')
    for x in range(10, 20):
        add_trim_ledge(x, 2, 'north')
    for x in range(3, 10):
        add_trim_ledge(x, 9, 'north')
    for z in range(10, 20):
        add_trim_ledge(2, z, 'west')
    for z in range(3, 10):
        add_trim_ledge(9, z, 'west')

    # Proud dark base plinth on rear/side walls
    for x in range(10, 20):
        if g.empty(x, 1, 2):
            g.set(x, 1, 2, B('deepslate_brick_slab', type='bottom'), 'trim')
    for z in range(10, 20):
        if g.empty(2, 1, z):
            g.set(2, 1, z, B('deepslate_brick_slab', type='bottom'), 'trim')
    for z in range(3, 10):
        if g.empty(9, 1, z):
            g.set(9, 1, z, B('deepslate_brick_slab', type='bottom'), 'trim')

    # Recessed corner shop entrance at SE corner (x=18..19, z=18..19, y=1..4)
    g.fill(18, 1, 18, 19, 4, 19, AIR)
    g.fill(19, 1, 19, 19, 4, 19, 'polished_deepslate', 'wall')
    g.set(19, 1, 19, 'chiseled_deepslate', 'wall')
    g.set(19, 4, 19, 'cut_sandstone', 'wall')
    g.set(18, 0, 19, 'polished_andesite', 'floor')
    g.set(19, 0, 18, 'polished_andesite', 'floor')
    g.set(18, 0, 18, 'polished_diorite', 'floor')
    g.set(18, 4, 19, 'glass_pane', 'glass')
    g.set(19, 4, 18, 'glass_pane', 'glass')
    g.set(18, 4, 18, B('lantern', hanging=True, waterlogged=False), 'trim')

    # Residential entrance on South front (x=6, z=19) framed with pilasters, lintel & lantern
    g.fill(6, 1, 19, 6, 3, 19, AIR)
    g.door(6, 1, 19, 'north', 'dark_oak', 'left', open=True)
    g.set(6, 3, 19, 'glass_pane', 'glass')
    g.set(6, 4, 19, 'cut_sandstone', 'wall')
    g.set(5, 1, 20, 'polished_deepslate', 'wall')
    g.set(5, 2, 20, 'stone_brick_wall', 'trim')
    g.set(5, 3, 20, 'stone_brick_wall', 'trim')
    g.set(5, 4, 20, 'cut_sandstone', 'wall')
    g.set(6, 4, 20, B('smooth_sandstone_slab', type='top'), 'trim')
    g.set(6, 3, 20, B('lantern', hanging=True, waterlogged=False), 'trim')

    # Back alley door from lobby to NW courtyard (x=6, z=10)
    g.fill(6, 1, 10, 6, 2, 10, AIR)
    g.door(6, 1, 10, 'south', 'spruce', 'right', open=False)
    g.set(6, 3, 9, B('smooth_sandstone_slab', type='top'), 'trim')

    # Ground-floor shopfront windows (South & East fronts)
    w_state = lambda: g.pick('broken', 'ok', 'ok', 'boarded')
    g.window(12, 2, 19, 3, 2, 'south', w_state(), sill='deepslate_bricks')
    g.window(16, 2, 19, 2, 2, 'south', w_state(), sill='deepslate_bricks')
    g.window(19, 2, 12, 3, 2, 'east', w_state(), sill='deepslate_bricks')
    g.window(19, 2, 16, 2, 2, 'east', w_state(), sill='deepslate_bricks')
    # Ground-floor back-room & lobby windows
    g.window(19, 2, 5, 2, 2, 'east', g.pick('bars', 'ok', 'broken'), sill='deepslate_bricks')
    g.window(19, 2, 8, 2, 2, 'east', g.pick('bars', 'ok', 'broken'), sill='deepslate_bricks')
    g.window(12, 2, 3, 2, 2, 'north', 'bars', sill='deepslate_bricks')
    g.window(16, 2, 3, 2, 2, 'north', 'bars', sill='deepslate_bricks')
    g.window(4, 2, 19, 1, 2, 'south', g.pick('ok', 'broken'), sill='deepslate_bricks')
    g.window(3, 2, 15, 2, 2, 'west', g.pick('ok', 'broken'), sill='deepslate_bricks')

    # Crisp green-and-cream striped shop awning wrapping South (x=9..20) and East (z=11..20)
    for x in range(9, 21):
        g.set(x, 4, 20, 'green_wool' if x % 2 == 0 else 'white_wool', 'trim')
        g.set(x, 4, 21, B('green_carpet' if x % 2 == 0 else 'white_carpet'), 'trim') if False else None
        g.set(x, 4, 21, B('dark_oak_slab' if x % 2 == 0 else 'smooth_quartz_slab', type='bottom'), 'trim')
    for z in range(11, 21):
        g.set(20, 4, z, 'green_wool' if z % 2 == 0 else 'white_wool', 'trim')
        g.set(21, 4, z, B('dark_oak_slab' if z % 2 == 0 else 'smooth_quartz_slab', type='bottom'), 'trim')
    g.set(21, 4, 21, B('dark_oak_slab', type='bottom'), 'trim')

    # Upper floors (Floor 2 y=6..8, Floor 3 y=10..12) windows with crisp sills
    for fy in (6, 10):
        g.window(4, fy + 1, 19, 2, 2, 'south', g.pick('ok', 'broken'), sill='smooth_sandstone_stairs')
        g.window(9, fy + 1, 19, 2, 2, 'south', g.pick('ok', 'broken', 'boarded'), sill='smooth_sandstone_stairs')
        g.window(16, fy + 1, 19, 2, 2, 'south', g.pick('ok', 'broken'), sill='smooth_sandstone_stairs')
        g.window(19, fy + 1, 12, 2, 2, 'east', g.pick('ok', 'broken'), sill='smooth_sandstone_stairs')
        g.window(19, fy + 1, 16, 2, 2, 'east', g.pick('ok', 'broken'), sill='smooth_sandstone_stairs')
        g.window(19, fy + 1, 5, 2, 2, 'east', 'broken' if fy == 6 else g.pick('ok', 'broken'), sill='smooth_sandstone_stairs')
        g.window(19, fy + 1, 8, 2, 2, 'east', g.pick('ok', 'broken'), sill='smooth_sandstone_stairs')
        g.window(12, fy + 1, 3, 2, 2, 'north', g.pick('ok', 'broken'), sill='smooth_sandstone_stairs')
        g.window(16, fy + 1, 3, 2, 2, 'north', g.pick('ok', 'broken'), sill='smooth_sandstone_stairs')
        g.window(3, fy + 1, 12, 2, 2, 'west', g.pick('ok', 'broken'), sill='smooth_sandstone_stairs')
        g.window(3, fy + 1, 16, 2, 2, 'west', g.pick('ok', 'broken'), sill='smooth_sandstone_stairs')
        g.window(10, fy + 1, 5, 2, 2, 'west', g.pick('ok', 'broken'), sill='smooth_sandstone_stairs')
        g.window(10, fy + 1, 8, 2, 2, 'west', g.pick('ok', 'broken'), sill='smooth_sandstone_stairs')

    # Projecting dark-timber & copper oriel bay window on South front (x=12..14, z=20, floors 2 & 3)
    for x in (12, 13, 14):
        g.set(x, 5, 20, st('smooth_sandstone', 'north', 'top'), 'trim')
        g.set(x, 9, 20, 'dark_oak_planks', 'wall')
        g.set(x, 13, 20, 'waxed_oxidized_cut_copper', 'trim')
        g.set(x, 14, 20, B('waxed_oxidized_cut_copper_slab', type='bottom'), 'trim')
    for fy in (6, 10):
        g.fill(12, fy, 19, 14, fy + 2, 19, AIR)
        for x in (12, 13, 14):
            g.set(x, fy, 20, 'stripped_dark_oak_log', 'wall')
            g.set(x, fy + 1, 20, 'glass_pane' if (x != 13 or g.rng.random() > .25) else AIR, 'glass')
            g.set(x, fy + 2, 20, 'glass_pane', 'glass')
            g.set(x, fy, 19, 'oak_planks', 'floor')

    # External black-iron FIRE ESCAPE on the East street front (x=21..22, z=4..10)
    for fy in (5, 9):
        for z in range(4, 11):
            g.set(21, fy, z, B('polished_blackstone_slab', type='top'), 'trim')
            g.set(22, fy, z, B('polished_blackstone_slab', type='top'), 'trim')
            if not (fy == 5 and z == 10):
                g.set(22, fy + 1, z, 'iron_bars', 'trim')
        g.set(21, fy + 1, 4, 'iron_bars', 'trim')
        g.set(21, fy + 1, 10, 'iron_bars', 'trim')
        for z in (4, 7, 10):
            g.set(20, fy, z, 'polished_blackstone', 'trim')
            g.set(21, fy - 1, z, st('polished_blackstone', 'west', 'top'), 'trim')
    # Diagonal iron stair flight between Floor 2 (y=5) and Floor 3 (y=9)
    for i, z in enumerate((9, 8, 7, 6)):
        g.set(21, 6 + i, z, st('polished_blackstone', 'north'), 'trim')
        g.set(22, 6 + i, z, 'iron_bars', 'trim')
    g.set(21, 9, 6, AIR)
    # Ladder from Floor 3 balcony up to the roof parapet (z=5, y=10..14)
    for y in range(10, 15):
        g.set(20, y, 5, 'polished_blackstone', 'wall')
        g.set(21, y, 5, B('ladder', facing='east'), 'trim')
    # Drop ladder hanging from Floor 2 balcony toward East sidewalk (x=21..22, z=10, y=2..5)
    g.set(22, 5, 10, 'polished_blackstone', 'trim')
    for y in range(2, 6):
        g.set(22, y, 10, 'iron_bars', 'trim')
        g.set(21, y, 10, B('ladder', facing='south'), 'trim')

    # Big FONT sign entablatures on both street fronts, framed by sandstone corner piers, with clean brick backing!
    # South sign frieze: "APTS" (y=14..18), cornice y=19, stepped cap y=20
    g.fill(3, 14, 19, 19, 18, 19, 'deepslate_tiles', 'wall')
    g.fill(4, 14, 18, 18, 18, 18, brick, 'wall')
    draw_sign_south(g, 'APTS', 4, 18, 19, 'smooth_quartz', 'deepslate_tiles')

    # East sign frieze: "DELI" reading left-to-right from East (z=17 down to z=4, y=14..18)
    g.fill(19, 14, 3, 19, 18, 18, 'green_terracotta', 'wall')
    g.fill(18, 14, 4, 18, 18, 18, brick, 'wall')
    draw_sign_east(g, 'DELI', 18, 18, 19, 'smooth_quartz', 'green_terracotta')

    # Corner limestone piers framing both signs + stepped cornice cap at y=19..20
    for px, pz in ((3, 19), (19, 19), (19, 3)):
        g.fill(px, 14, pz, px, 19, pz, 'cut_sandstone', 'wall')
        g.set(px, 20, pz, 'chiseled_sandstone', 'wall')
        g.set(px, 21, pz, B('smooth_sandstone_slab', type='bottom'), 'trim')
    g.fill(4, 19, 18, 18, 19, 19, 'cut_sandstone', 'wall')
    g.fill(18, 19, 4, 19, 19, 18, 'cut_sandstone', 'wall')
    for x in range(3, 20):
        g.set(x, 19, 20, st('smooth_sandstone', 'north', 'top'), 'trim')
        if 4 <= x <= 18:
            g.set(x, 20, 19, B('smooth_sandstone_slab', type='bottom'), 'trim')
    for z in range(3, 20):
        g.set(20, 19, z, st('smooth_sandstone', 'west', 'top'), 'trim')
        if 4 <= z <= 18:
            g.set(19, 20, z, B('smooth_sandstone_slab', type='bottom'), 'trim')

    # Rooftop features (Rule 3: put something on a flat roof!)
    # 1) Brick rooftop stair/hatch bulkhead (x=3..7, z=10..14, y=14..16)
    g.walls(3, 14, 10, 7, 16, 14, brick, 'wall')
    g.fill(3, 17, 10, 7, 17, 14, 'deepslate_tiles', 'roof')
    for x in range(3, 8):
        for z in range(10, 15):
            if x in (3, 7) or z in (10, 14):
                g.set(x, 18, z, B('smooth_sandstone_slab', type='bottom'), 'trim')
    # Door out of bulkhead onto the flat roof (east side at x=7, z=12)
    g.fill(7, 14, 12, 7, 15, 12, AIR)
    g.door(7, 14, 12, 'east', 'spruce', 'left', open=False)
    # Roof hatch ladder from Floor 3 landing (x=4, z=11, y=10..14)
    g.set(4, 13, 11, AIR)
    for y in range(10, 15):
        g.set(4, y, 11, B('ladder', facing='east'), 'core')
    g.set(4, 14, 11, B('ladder', facing='east'), 'core')

    # 2) Classic wooden rooftop water tank on steel legs (x=12..16, z=5..9, y=14..21)
    for lx in (12, 16):
        for lz in (5, 9):
            g.fill(lx, 14, lz, lx, 16, lz, 'deepslate_brick_wall', 'trim')
    g.fill(12, 16, 5, 16, 16, 9, 'deepslate_tiles', 'trim')
    for x in range(12, 17):
        for z in range(5, 10):
            if (x in (12, 16)) and (z in (5, 9)):
                continue
            for y in (17, 18, 19):
                blk = 'stripped_dark_oak_log' if y == 18 else 'spruce_planks'
                g.set(x, y, z, blk, 'wall')
    for x in range(12, 17):
        for z in range(5, 10):
            d = math.hypot(x - 14, z - 7)
            if d <= 2.3:
                g.set(x, 20, z, 'deepslate_tile_slab' if d > 1.3 else 'deepslate_tiles', 'roof')
    g.set(14, 21, 7, 'deepslate_brick_wall', 'trim')
    g.set(14, 22, 7, B('lightning_rod', facing='up', powered=False, waterlogged=False), 'trim')

    # 3) Rooftop HVAC box, skylight & brick chimney stack on South-East roof
    for x in (13, 14):
        for z in (14, 15):
            g.set(x, 14, z, 'light_gray_concrete', 'trim')
            g.set(x, 15, z, B('iron_trapdoor', facing='north', half='bottom', open=False, powered=False), 'trim')
    g.fill(10, 14, 15, 11, 17, 16, brick, 'wall')
    g.fill(10, 18, 15, 11, 18, 16, B('smooth_sandstone_slab', type='bottom'), 'trim')
    for x in (14, 15):
        for z in (11, 12):
            g.set(x, 13, z, 'glass', 'glass')


def build_interior(g, cond):
    seed = g.seed
    iw = mix(seed + 5, 'white_terracotta', ('calcite', .18))
    shop_iw = mix(seed + 6, 'light_gray_terracotta', ('white_terracotta', .25))

    # --- GROUND FLOOR (y=1..4) ---
    g.fill(8, 1, 11, 8, 4, 18, iw, 'wall')
    g.fill(11, 1, 10, 18, 4, 10, shop_iw, 'wall')
    g.fill(15, 1, 4, 15, 4, 9, shop_iw, 'wall')

    # Doorways into Stockroom (12, 1..2, 10) and Manager Office (17, 1..2, 10)
    g.fill(12, 1, 10, 12, 2, 10, AIR)
    g.door(12, 1, 10, 'north', 'spruce', 'left', open=True)
    g.fill(17, 1, 10, 17, 2, 10, AIR)
    g.door(17, 1, 10, 'north', 'dark_oak', 'right', open=False)

    # --- UPPER FLOORS (Floor 2: y=6..8, Floor 3: y=10..12) ---
    for fy in (6, 10):
        g.fill(8, fy, 13, 8, fy + 2, 18, iw, 'wall')
        g.fill(8, fy + 2, 11, 8, fy + 2, 12, iw, 'wall')
        g.fill(11, fy, 10, 18, fy + 2, 10, iw, 'wall')
        g.fill(12, fy, 10, 12, fy + 1, 10, AIR)
        g.door(12, fy, 10, 'north', 'oak', 'left', open=g.rng.random() < .6)
        g.fill(15, fy, 4, 15, fy + 2, 9, iw, 'wall')
        g.fill(15, fy, 6, 15, fy + 1, 6, AIR)
        g.door(15, fy, 6, 'east', 'oak', 'left', open=False)

        g.fill(9, fy, 13, 13, fy + 2, 13, iw, 'wall')
        g.fill(13, fy, 11, 13, fy + 2, 12, iw, 'wall')
        g.fill(13, fy, 12, 13, fy + 1, 12, AIR)
        g.door(13, fy, 12, 'east', 'oak', 'right', open=True)
        g.fill(13, fy, 14, 13, fy + 2, 18, iw, 'wall')
        g.fill(13, fy, 15, 13, fy + 1, 15, AIR)
        g.door(13, fy, 15, 'west', 'oak', 'left', open=False)

    # --- STAIRWELL (x=4..7, z=11..18) ---
    # Ground -> Floor 2 (y=1..5, n=5)
    steps(g, 4, 17, 'north', 1, 5, 'dark_oak', width=2)
    g.fill(4, 5, 17, 5, 5, 18, 'oak_planks', 'core')
    # Floor 2 -> Floor 3 (y=6..9, n=4) — completely open ceiling above (y=10..12) so full headroom!
    steps(g, 4, 16, 'north', 6, 4, 'dark_oak', width=2)
    g.fill(4, 9, 17, 5, 9, 18, 'oak_planks', 'core')
    # Stairwell guard rails along x=6 on Floor 2 & Floor 3
    for fy in (6, 10):
        for z in range(13, 17):
            g.set(6, fy, z, 'dark_oak_fence', 'core')
    # Protect stairwell + roof hatch ladder so damage never cuts vertical access
    protect(g, 4, 0, 11, 7, 15, 18)

    # --- FURNISHING ---
    # Ground floor: Lobby mailboxes, mat, hanging lamp
    g.rug(5, 1, 18, 7, 18, 'red')
    g.furn(7, 1, 15, 'chiseled_bookshelf')
    g.furn(7, 2, 15, B('barrel', facing='west', open=False))
    g.furn(7, 1, 14, 'chiseled_bookshelf')
    g.furn(7, 2, 14, B('barrel', facing='west', open=True))
    g.set(6, 4, 12, B('lantern', hanging=True, waterlogged=False), 'trim')
    g.sign(7, 2, 16, 'west', ['APTS', '2A  2B', '3A  3B', ''], 'dark_oak', 'white')

    # Ground floor: Corner Deli / Grocery Shop (x=9..18, z=11..18)
    g.counter(9, 1, 12, 'east', 'csfdo')
    for z in range(12, 17):
        g.furn(10, 1, z, 'stripped_spruce_log' if z % 2 else 'spruce_planks')
        if z in (13, 14, 15):
            g.furn(10, 2, z, 'glass_pane')
    g.furn(10, 2, 12, 'heavy_weighted_pressure_plate')
    g.sign(9, 3, 14, 'east', ['DAILY SPECIAL', 'SANDWICH $4', 'COFFEE   $1', ''], 'dark_oak', 'white')
    for x in (13, 14, 15):
        g.furn(x, 1, 14, g.pick(B('barrel', facing='south', open=False), 'chiseled_bookshelf', 'bookshelf'))
        g.furn(x, 2, 14, g.pick('potted_fern', B('spruce_slab', type='bottom'), AIR))
    for x in (14, 15, 16):
        g.furn(x, 1, 11, 'white_concrete')
        g.furn(x, 2, 11, 'light_blue_stained_glass')
        g.furn(x, 3, 11, 'white_concrete')
    g.set(12, 4, 15, B('lantern', hanging=True, waterlogged=False), 'trim')
    g.set(16, 4, 15, B('lantern', hanging=True, waterlogged=False), 'trim')
    g.table(11, 1, 18)
    g.seat(12, 1, 18, 'west', 'spruce')

    # Ground floor: Stockroom (x=11..14, z=4..9)
    room(g, 'storage', 11, 1, 4, 14, 7)
    g.furn(14, 1, 8, B('barrel', facing='west', open=False))
    g.furn(14, 2, 8, B('barrel', facing='west', open=True))
    g.furn(11, 1, 4, 'crafting_table')
    g.set(12, 4, 6, B('lantern', hanging=True, waterlogged=False), 'trim')

    # Ground floor: Shop Manager Office (x=16..18, z=4..9)
    room(g, 'study', 16, 1, 4, 18, 7)
    g.furn(16, 1, 4, 'iron_block')
    g.furn(16, 2, 4, 'heavy_weighted_pressure_plate')
    g.books(18, 1, 4, 'west', 2, 2)
    g.set(17, 4, 6, B('lantern', hanging=True, waterlogged=False), 'trim')

    # Upper Floors (Floor 2 & Floor 3): two full apartments per floor
    for idx, fy in enumerate((6, 10)):
        g.rug(9, fy, 11, 11, 12, 'brown' if idx == 0 else 'gray')
        g.set(10, fy + 2, 11, B('lantern', hanging=True, waterlogged=False), 'trim')

        # Flat A Living + Kitchenette (x=14..18, z=11..18)
        room(g, 'kitchenette', 15, fy, 11, 18, 12)
        room(g, 'living' if idx == 0 else 'lounge', 15, fy, 15, 18, 18)
        g.furn(18, fy, 13, 'iron_bars')
        g.furn(18, fy, 14, 'iron_bars')
        g.rug(15, fy, 15, 17, 17, 'blue' if idx == 0 else 'red')
        g.books(14, fy, 18, 'north', 2, 2)
        g.set(16, fy + 2, 14, B('lantern', hanging=True, waterlogged=False), 'trim')

        # Flat A Bedroom (x=9..12, z=14..18)
        room(g, 'bedroom', 9, fy, 14, 11, 18)
        g.furn(12, fy, 18, B('barrel', facing='north', open=False))
        g.furn(12, fy + 1, 18, 'potted_poppy' if idx == 0 else 'potted_fern')
        g.rug(10, fy, 15, 11, 17, 'light_blue' if idx == 0 else 'yellow')
        g.set(10, fy + 2, 16, B('lantern', hanging=True, waterlogged=False), 'trim')

        # Flat B Living/Kitchen (x=11..14, z=4..9)
        room(g, 'kitchenette' if idx == 0 else 'dining', 11, fy, 4, 14, 6)
        g.table(11, fy, 8)
        g.seat(11, fy, 7, 'south', 'oak')
        g.furn(14, fy, 9, 'chiseled_bookshelf')
        g.furn(14, fy, 4, B('smoker', facing='south'))
        g.set(12, fy + 2, 6, B('lantern', hanging=True, waterlogged=False), 'trim')

        # Flat B Bedroom (x=16..18, z=4..9)
        room(g, 'kids' if idx == 0 else 'bedroom', 16, fy, 7, 18, 9)
        g.furn(18, fy, 4, B('barrel', facing='west', open=False))
        g.furn(17, fy, 4, 'crafting_table' if idx == 0 else 'bookshelf')
        g.rug(16, fy, 5, 17, 7, 'green' if idx == 0 else 'orange')
        g.set(17, fy + 2, 6, B('lantern', hanging=True, waterlogged=False), 'trim')

        # Ensure 2 free cells inside every doorway on upper floors
        for dx, dz in ((14, 12), (15, 12), (14, 15), (15, 15), (12, 15), (11, 15),
                       (12, 9), (12, 8), (14, 6), (13, 6), (16, 6), (17, 6)):
            g.fill(dx, fy, dz, dx, fy + 1, dz, AIR)

    # Ensure 2 free cells inside every doorway on ground floor
    for dx, dz in ((6, 18), (6, 17), (6, 11), (6, 12), (12, 9), (12, 8), (17, 9), (17, 8),
                   (17, 18), (18, 17), (17, 17)):
        g.fill(dx, 1, dz, dx, 2, dz, AIR)


def build_yard(g, cond):
    for x in range(26):
        for z in range(26):
            g.set(x, 0, z, *sidewalk(g, x, z))

    asphalt = mix(g.seed + 9, 'gray_concrete', ('black_concrete', .15), ('tuff', .15))
    for x in range(26):
        g.set(x, 0, 23, 'polished_andesite', 'ground')
        for z in (24, 25):
            g.set(x, 0, z, asphalt(x, 0, z), 'ground')
    for z in range(24):
        g.set(23, 0, z, 'polished_andesite', 'ground')
        for x in (24, 25):
            g.set(x, 0, z, asphalt(x, 0, z), 'ground')
    for x in (17, 19, 21):
        g.set(x, 0, 24, 'light_gray_concrete', 'ground')
    for z in (17, 19, 21):
        g.set(24, 0, z, 'light_gray_concrete', 'ground')

    # NW Rear Service Courtyard (x=1..9, z=1..9)
    for x in range(1, 10):
        for z in range(1, 10):
            if (x == 6 and z >= 2) or (z == 2 and 1 <= x <= 6):
                g.set(x, 0, z, g.pick('cobblestone', 'stone_bricks', 'gravel'), 'ground')
            else:
                g.set(x, 0, z, g.pick('grass_block', 'coarse_dirt', 'gravel'), 'ground')

    g.fence_line(1, 1, 9, 1, 'dark_oak_fence')
    g.fence_line(1, 1, 1, 9, 'dark_oak_fence')
    for fx, fz in ((1, 1), (1, 9), (9, 1)):
        g.set(fx, 1, fz, 'stone_bricks', 'wall')
        g.set(fx, 2, fz, B('stone_brick_slab', type='bottom'), 'trim')
    g.fill(1, 1, 2, 1, 2, 3, AIR)
    g.set(1, 1, 2, B('dark_oak_fence_gate', facing='west', open=True), 'door')
    dumpster(g, 2, 6, 'east')
    g.tree(4, 3)
    g.bush(8, 2)
    g.bush(8, 5)
    g.seat(2, 1, 9, 'north', 'spruce')
    g.seat(3, 1, 9, 'north', 'spruce')

    # Street props on South & East sidewalks
    car(g, 5, 1, 23, 'east', 'sedan', g.pick('blue', 'red', 'yellow', 'tan'), g.pick('ok', 'rust'))

    for lx, lz in ((22, 22), (22, 13), (2, 21)):
        g.fill(lx, 1, lz, lx, 4, lz, 'polished_blackstone_wall', 'trim')
        g.set(lx, 1, lz, 'polished_deepslate', 'trim')
        g.set(lx, 5, lz, B('lantern', hanging=False, waterlogged=False), 'trim')

    for px, pz in ((22, 3), (22, 16), (13, 22)):
        g.set(px, 0, pz, B('grass_block', snowy=False), 'ground')
        g.set(px, 1, pz, 'moss_block', 'trim')
        g.bush(px, pz)
    g.set(21, 1, 19, 'cauldron', 'trim')
    g.set(15, 1, 22, 'red_concrete', 'trim')
    g.set(15, 2, 22, B('dark_oak_slab', type='bottom'), 'trim')
    g.sign(16, 3, 20, 'south', ['CORNER DELI', 'GROCERY', '& SANDWICHES', ''], 'dark_oak', 'white')
    g.sign(4, 3, 20, 'south', ['412 WALK-UP', 'APARTMENTS', 'RING BELL', ''], 'dark_oak', 'white')


def corner_walkup(cond='looted', seed=1):
    g = Grid(26, 26, 26, seed)
    build_yard(g, cond)
    build_exterior(g, cond)
    build_interior(g, cond)

    rooms = [
        (4, 1, 11, 7, 18),      # Residential lobby & stairwell
        (9, 1, 11, 18, 18),     # Corner deli / shop
        (11, 1, 4, 14, 9),      # Shop stockroom
        (16, 1, 4, 18, 9),      # Shop manager office
        (9, 6, 11, 12, 12),     # Floor 2 hall
        (14, 6, 11, 18, 18),    # Flat 2A living/kitchenette
        (9, 6, 14, 12, 18),     # Flat 2A bedroom
        (11, 6, 4, 14, 9),      # Flat 2B living/kitchenette
        (16, 6, 4, 18, 9),      # Flat 2B bedroom
        (9, 10, 11, 12, 12),    # Floor 3 hall
        (14, 10, 11, 18, 18),   # Flat 3A living/kitchenette
        (9, 10, 14, 12, 18),    # Flat 3A bedroom
        (11, 10, 4, 14, 9),     # Flat 3B living/kitchenette
        (16, 10, 4, 18, 9),     # Flat 3B bedroom
    ]
    return finish(g, rooms, cond, (3, 3, 19, 19), 13, loot=('food', 'medical', 'utility', 'weapons'))
