"""Red timber barn with hayloft, tall round silo, horse stalls, tack room, feed store, fenced barnyard, block-built tractor, and garden bed."""
from ruin import *
import math


def st(mat, f, half='bottom'):
    return B(mat + '_stairs', facing=f, half=half, shape='straight')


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


def build_tractor(g, x0, z0):
    """Build a classic green-and-yellow farm tractor facing east at (x0..x0+5, y=1..4, z0..z0+2)."""
    # Large 2x2 rear wheels at x0..x0+1 on both sides (z0 and z0+2)
    for x in (x0, x0 + 1):
        for y in (1, 2):
            for z in (z0, z0 + 2):
                g.set(x, y, z, 'black_concrete' if (x + y) % 2 else 'coal_block', 'trim')
    # Small front wheels at x0+4 on both sides
    for z in (z0, z0 + 2):
        g.set(x0 + 4, 1, z, 'coal_block', 'trim')
    # Axles & chassis frame
    g.set(x0, 1, z0 + 1, 'deepslate_tiles', 'trim')
    g.set(x0 + 1, 1, z0 + 1, 'deepslate_tiles', 'trim')
    g.set(x0 + 2, 1, z0 + 1, 'polished_deepslate', 'trim')
    g.set(x0 + 3, 1, z0 + 1, 'polished_deepslate', 'trim')
    g.set(x0 + 4, 1, z0 + 1, 'deepslate_tiles', 'trim')
    # Green engine hood + yellow radiator grille & headlights
    g.set(x0 + 2, 2, z0 + 1, 'green_concrete', 'trim')
    g.set(x0 + 3, 2, z0 + 1, 'green_concrete', 'trim')
    g.set(x0 + 4, 2, z0 + 1, 'yellow_concrete', 'trim')
    g.set(x0 + 5, 2, z0 + 1, 'iron_bars', 'trim')
    # Exhaust stack on top of hood
    g.set(x0 + 3, 3, z0 + 1, 'polished_blackstone_wall', 'trim')
    g.set(x0 + 3, 4, z0 + 1, 'iron_bars', 'trim')
    # Wheel fenders & open driver cab
    for z in (z0, z0 + 2):
        g.set(x0, 3, z, B('green_carpet'), 'trim')
        g.set(x0 + 1, 3, z, B('green_carpet'), 'trim')
    g.set(x0 + 1, 2, z0 + 1, st('dark_oak', 'east'), 'trim')  # driver seat
    g.set(x0, 2, z0 + 1, 'green_concrete', 'trim')
    # Roll-bar canopy over driver
    g.set(x0, 3, z0 + 1, 'dark_oak_fence', 'trim')
    g.set(x0, 4, z0 + 1, 'yellow_concrete', 'trim')
    g.set(x0 + 1, 4, z0 + 1, B('oak_slab', type='bottom'), 'trim')
    g.set(x0 + 2, 3, z0 + 1, B('lever', face='floor', facing='east', powered=False), 'trim')  # steering column


def build_yard(g, cond):
    seed = g.seed
    grass = mix(seed + 20, 'grass_block', ('coarse_dirt', .18), ('moss_block', .08))
    drive = mix(seed + 21, 'gravel', ('coarse_dirt', .32), ('cobblestone', .15))

    # Base rural ground across the 26x26 plot
    for x in range(26):
        for z in range(26):
            g.set(x, 0, z, grass(x, 0, z), 'ground')

    # Gravel/dirt farm road strip along the south front (z=24..25) and driveway into the barn doors (x=7..11, z=16..24)
    for x in range(26):
        for z in (24, 25):
            g.set(x, 0, z, drive(x, 0, z), 'ground')
    for x in range(7, 12):
        for z in range(16, 25):
            g.set(x, 0, z, drive(x, 0, z), 'ground')
    # Stone stepping path from driveway to East lean-to door (x=12..18, z=17)
    for x in range(12, 19):
        g.set(x, 0, 17, g.pick('cobblestone', 'gravel', 'coarse_dirt'), 'ground')
    # Muddy puddle/trough area near the yard edge
    for x in range(12, 14):
        for z in range(18, 20):
            g.set(x, 0, z, g.pick('mud', 'coarse_dirt', 'packed_mud'), 'ground')

    # Fenced barnyard perimeter (x=1..24, z=17..23) with open farm gate at x=7..11, z=23
    g.fence_line(1, 17, 1, 23, 'spruce_fence')
    g.fence_line(24, 17, 24, 23, 'spruce_fence')
    g.fence_line(1, 23, 6, 23, 'spruce_fence')
    g.fence_line(12, 23, 24, 23, 'spruce_fence')
    # Tall timber gate posts flanking the barn driveway
    for gx in (6, 12):
        g.fill(gx, 1, 23, gx, 3, 23, 'stripped_spruce_log', 'wall')
        g.set(gx, 4, 23, B('lantern', hanging=False, waterlogged=False), 'trim')
    # Corner fence posts
    for fx, fz in ((1, 17), (1, 23), (24, 17), (24, 23)):
        g.set(fx, 1, fz, 'stripped_spruce_log', 'wall')
        g.set(fx, 2, fz, B('spruce_slab', type='bottom'), 'trim')
    # Open fence gate wings
    g.set(7, 1, 23, B('spruce_fence_gate', facing='north', open=True), 'door')
    g.set(11, 1, 23, B('spruce_fence_gate', facing='north', open=True), 'door')

    # Block-built tractor parked in the SW barnyard (x=2..7, z=19..21)
    build_tractor(g, 2, 19)

    # Raised farm garden bed in the SE barnyard (using KIT's g.garden_bed!)
    g.garden_bed(14, 1, 19, 21, 22, frame='spruce_planks')

    # Yard props: watering trough, hay bales, barrels, farm sign, tree, bushes
    g.set(12, 1, 18, 'cauldron', 'trim')
    g.set(13, 1, 18, 'composter', 'trim')
    # Stacked hay bales near west barn corner & east lean-to (leave tractor clearly visible!)
    g.set(2, 1, 17, B('hay_block', axis='y'), 'trim')
    g.set(2, 2, 17, B('hay_block', axis='y'), 'trim')
    g.set(22, 1, 17, B('hay_block', axis='y'), 'trim')
    g.set(23, 1, 17, B('barrel', facing='up', open=False), 'trim')
    g.set(23, 1, 18, B('barrel', facing='west', open=True), 'trim')
    g.tree(23, 13)
    for bx, bz in ((13, 22), (22, 21), (22, 11)):
        if g.empty(bx, 1, bz):
            g.bush(bx, bz)
    # Roadside farm sign on the gatepost
    g.sign(12, 2, 24, 'south', ['RED OAK FARM', 'HAY & FEED', 'KEEP GATE SHUT', ''], 'spruce', 'white')


def build_barn_and_silo(g, cond):
    seed = g.seed
    stone = mix(seed, 'cobblestone', ('mossy_cobblestone', .18), ('stone_bricks', .25))
    red_wood = mix(seed + 1, 'mangrove_planks', ('red_terracotta', .22), ('stripped_mangrove_log', .1))
    silo_wall = mix(seed + 2, 'stone_bricks', ('andesite', .22), ('light_gray_concrete', .18), ('cracked_stone_bricks', .12))
    cop = mix(seed + 3, 'waxed_oxidized_cut_copper', ('waxed_weathered_cut_copper', .28), ('waxed_oxidized_copper', .15))
    white = 'white_concrete'

    # --- 1. MAIN BARN SHELL (x=2..16, z=3..16; 15 wide x 14 deep) ---
    # Ground floor y=0 (air y=1..4), Hayloft floor y=5 (air y=6..9 + gambrel vault y=10..13)
    for x in range(2, 17):
        for z in range(3, 17):
            # Ground floor material: dirt/cobble aisle & stalls, spruce planks in tack/feed rooms
            if 3 <= x <= 15 and 4 <= z <= 15:
                if x >= 12:
                    g.set(x, 0, z, 'spruce_planks', 'floor')
                elif x <= 7:
                    g.set(x, 0, z, g.pick('coarse_dirt', 'podzol', 'cobblestone'), 'floor')
                else:
                    g.set(x, 0, z, g.pick('cobblestone', 'spruce_planks', 'coarse_dirt'), 'floor')
                g.set(x, 5, z, 'spruce_planks', 'floor')

            if x in (2, 16) or z in (3, 16):
                g.set(x, 0, z, 'cobblestone', 'wall')
                g.set(x, 1, z, stone(x, 1, z), 'wall')
                for y in range(2, 10):
                    # White vertical corner boards at the four barn corners
                    if x in (2, 16) and z in (3, 16):
                        g.set(x, y, z, white, 'wall')
                    else:
                        g.set(x, y, z, red_wood(x, y, z), 'wall')

    # --- 2. GAMBREL BARN ROOF (ridge along z, spanning x=2..16, z=3..16, y=9..14) ---
    # Profile by distance dx = abs(x - 9) from ridge center x=9 (dx = 0..7):
    # dx=7 (x=2,16): y=10 (lower steep slope start)
    # dx=6 (x=3,15): y=11..12 (steep gambrel break)
    # dx=5 (x=4,14): y=13
    # dx=4 (x=5,13): y=13
    # dx=3 (x=6,12): y=14
    # dx=2 (x=7,11): y=14
    # dx=1 (x=8,10): y=15 (ridge slope)
    # dx=0 (x=9):    y=15 (ridge cap)
    # Max roof height = 5 blocks above y=9 walls (well below 9-block wall height!).
    roof_y = {7: 10, 6: 12, 5: 13, 4: 13, 3: 14, 2: 14, 1: 15, 0: 15}
    # Fill gable end walls (z=3 and z=16) up to roof underside
    for z in (3, 16):
        for x in range(2, 17):
            top_y = roof_y[abs(x - 9)]
            for y in range(10, top_y):
                g.set(x, y, z, red_wood(x, y, z), 'wall')
    # Build deepslate tile gambrel roof with 1-block overhang north & south (z=2..17) and sealed backing
    # Keep South verge eave at y=10 (dx=7) so it never covers the BARN sign at y=5..9!
    for z in range(2, 18):
        is_verge = z in (2, 17)
        for x in range(1, 18):
            dx = abs(x - 9)
            if dx == 8:
                if z == 17:
                    continue
                f = 'east' if x < 9 else 'west'
                mat = 'smooth_quartz' if is_verge else 'deepslate_tile'
                g.set(x, 10, z, st(mat, f), 'roof')
                continue
            y = roof_y[dx]
            if dx == 0:
                g.set(x, y, z, B('smooth_quartz_slab' if is_verge else 'deepslate_tile_slab', type='bottom'), 'roof')
                g.set(x, y - 1, z, 'spruce_planks', 'roof')
            elif dx in (7, 6):
                f = 'east' if x < 9 else 'west'
                mat = 'smooth_quartz' if is_verge else 'deepslate_tile'
                g.set(x, y, z, st(mat, f), 'roof')
                if dx == 6:
                    g.set(x, y - 1, z, 'smooth_quartz' if is_verge else 'deepslate_tiles', 'roof')
            elif dx in (5, 3, 1):
                f = 'east' if x < 9 else 'west'
                mat = 'smooth_quartz' if is_verge else 'deepslate_tile'
                g.set(x, y, z, st(mat, f), 'roof')
                g.set(x, y - 1, z, 'spruce_planks', 'roof')
            else:
                mat = 'smooth_quartz_slab' if is_verge else 'deepslate_tile_slab'
                g.set(x, y, z, B(mat, type='bottom'), 'roof')
                g.set(x, y - 1, z, 'spruce_planks', 'roof')

    # Classic ventilated white-and-red barn CUPOLA on the roof ridge (x=8..10, z=8..10, y=15..18)
    for x in (8, 9, 10):
        for z in (8, 9, 10):
            g.set(x, 15, z, white if (x in (8, 10) and z in (8, 10)) else red_wood(x, 15, z), 'wall')
            if x in (8, 10) and z in (8, 10):
                g.set(x, 16, z, white, 'wall')
            elif x == 9 and z == 9:
                g.set(x, 16, z, AIR)
            else:
                g.set(x, 16, z, 'spruce_trapdoor', 'trim')
            g.set(x, 17, z, B('deepslate_tile_slab', type='bottom') if (x != 9 or z != 9) else 'deepslate_tiles', 'roof')
    g.set(9, 18, 9, 'deepslate_brick_wall', 'trim')
    g.set(9, 19, 9, B('lightning_rod', facing='up', powered=False, waterlogged=False), 'trim')

    # --- 3. EXTERIOR DEPTH: PROUD BATTEN PIERS, BASE PLINTH, WHITE BELT & BARN DOORS ---
    # Vertical white timber piers (1 block proud) every 4 blocks on West, North, and South walls
    for z in (3, 7, 11, 16):
        g.set(1, 1, z, 'cobblestone', 'wall')
        for y in range(2, 9):
            g.set(1, y, z, white if y in (2, 5, 8) else 'stripped_spruce_log', 'wall')
    for x in (2, 6, 12, 16):
        g.set(x, 1, 2, 'cobblestone', 'wall')
        for y in range(2, 10):
            g.set(x, y, 2, white if y in (2, 5, 9) else 'stripped_spruce_log', 'wall')
    for x in (2, 6, 12, 16):
        g.set(x, 1, 17, 'cobblestone', 'wall')
        for y in range(2, 5):
            g.set(x, y, 17, white, 'wall')
    # Proud cobblestone plinth along West & North bays
    for z in range(4, 16):
        if g.empty(1, 1, z):
            g.set(1, 1, z, B('cobblestone_slab', type='bottom'), 'trim')
    for x in range(3, 16):
        if x not in (9, 10) and g.empty(x, 1, 2):
            g.set(x, 1, 2, B('cobblestone_slab', type='bottom'), 'trim')
    # Proud horizontal white belt beam at y=5 on West and North walls
    for z in range(3, 17):
        if g.empty(1, 5, z):
            g.set(1, 5, z, B('smooth_quartz_slab', type='bottom'), 'trim')
    for x in range(2, 17):
        if g.empty(x, 5, 2):
            g.set(x, 5, 2, B('smooth_quartz_slab', type='bottom'), 'trim')

    # Big double red-and-white SLIDING BARN DOORS on South front (opening x=8..10, y=1..3, z=16)
    g.fill(8, 1, 16, 10, 3, 16, AIR)
    # Heavy white lintel & iron sliding track across x=4..14 at y=4, z=17
    for x in range(4, 15):
        g.set(x, 4, 17, 'polished_deepslate' if x in (5, 9, 13) else 'smooth_quartz_slab', 'trim')
    # Hanging lantern right over the barn entrance
    g.set(9, 3, 17, B('lantern', hanging=True, waterlogged=False), 'trim')
    # Slid-open red barn door panels with white X-trim mounted proud at z=17 (left x=5..7, right x=11..13)
    for dx0 in (5, 11):
        for dx in (0, 1, 2):
            for dy in (1, 2, 3):
                is_x = (dx == dy - 1) or (dx == 3 - dy)
                g.set(dx0 + dx, dy, 17, white if is_x else 'mangrove_planks', 'trim')

    # Big painted white FONT sign "BARN" across the South front upper wall (x=2..16, y=5..9, z=16)
    draw_sign_south(g, 'BARN', 2, 9, 16, white, 'mangrove_planks')

    # Projecting timber HAY HOIST BEAM at the South gable peak (x=9, y=13, z=17..19) + hanging chain & hay bale above BARN
    for z in (17, 18, 19):
        g.set(9, 13, z, B('stripped_spruce_log', axis='z'), 'trim')
    g.set(9, 12, 19, B('chain', axis='y'), 'trim')
    g.set(9, 11, 19, B('hay_block', axis='y'), 'trim')
    # Small hayloft peak window behind the hoist beam (x=9, y=11..12, z=16)
    g.set(9, 11, 16, 'spruce_fence', 'trim')
    g.set(9, 12, 16, 'spruce_fence', 'trim')

    # North back service door (x=10, y=1..2, z=3) + Hayloft double loading doors on North gable (x=8..10, y=6..8, z=3)
    g.fill(10, 1, 3, 10, 2, 3, AIR)
    g.door(10, 1, 3, 'south', 'spruce', 'left', open=True)
    g.fill(8, 6, 3, 10, 8, 3, AIR)
    g.set(8, 6, 3, 'spruce_fence', 'trim')
    g.set(9, 6, 3, 'spruce_fence', 'trim')
    g.set(10, 6, 3, 'spruce_fence', 'trim')
    # Shutters flanking the North hayloft opening
    for y in (6, 7, 8):
        g.set(7, y, 2, 'mangrove_planks', 'trim')
        g.set(11, y, 2, 'mangrove_planks', 'trim')

    # Barn windows with white sills on West, North, and South walls
    w_st = lambda: g.pick('ok', 'broken', 'ok')
    g.window(3, 2, 16, 2, 2, 'south', w_st(), sill='smooth_quartz')
    g.window(14, 2, 16, 2, 2, 'south', w_st(), sill='smooth_quartz')
    g.window(2, 2, 5, 2, 2, 'west', w_st(), sill='smooth_quartz')
    g.window(2, 2, 9, 2, 2, 'west', w_st(), sill='smooth_quartz')
    g.window(2, 2, 13, 2, 2, 'west', w_st(), sill='smooth_quartz')
    g.window(2, 6, 8, 3, 2, 'west', 'ok', sill='smooth_quartz')  # hayloft west window
    g.window(2, 6, 13, 2, 2, 'west', w_st(), sill='smooth_quartz')
    g.window(4, 2, 3, 2, 2, 'north', w_st(), sill='smooth_quartz')
    g.window(13, 2, 3, 2, 2, 'north', w_st(), sill='smooth_quartz')
    g.window(13, 6, 3, 2, 2, 'north', w_st(), sill='smooth_quartz')

    # --- 4. EAST LEAN-TO TOOL SHED WING (x=16..21, z=10..16, y=1..5) ---
    for x in range(17, 22):
        for z in range(10, 17):
            if 17 <= x <= 20 and 11 <= z <= 15:
                g.set(x, 0, z, 'spruce_planks', 'floor')
            if x == 21 or z in (10, 16):
                g.set(x, 0, z, 'cobblestone', 'wall')
                g.set(x, 1, z, stone(x, 1, z), 'wall')
                for y in (2, 3):
                    g.set(x, y, z, white if (x == 21 and z in (10, 16)) else red_wood(x, y, z), 'wall')
    # Sloped shed roof over the lean-to (y=4 at x=21..22 rising to y=6 at x=16)
    for z in range(10, 17):
        g.set(17, 6, z, st('deepslate_tile', 'west'), 'roof')
        g.set(17, 5, z, 'spruce_planks', 'roof')
        g.set(18, 5, z, st('deepslate_tile', 'west'), 'roof')
        g.set(18, 4, z, 'spruce_planks', 'roof')
        g.set(19, 5, z, B('deepslate_tile_slab', type='bottom'), 'roof')
        g.set(19, 4, z, 'spruce_planks', 'roof')
        g.set(20, 4, z, st('deepslate_tile', 'west'), 'roof')
        g.set(21, 4, z, B('deepslate_tile_slab', type='bottom'), 'roof')
        g.set(22, 3, z, st('deepslate_tile', 'west', 'top'), 'roof')
    # Fill gable triangles on North & South ends of the lean-to
    for z in (10, 16):
        g.set(17, 4, z, red_wood(17, 4, z), 'wall')
        g.set(17, 5, z, red_wood(17, 5, z), 'wall')
        g.set(18, 4, z, red_wood(18, 4, z), 'wall')
        g.set(19, 4, z, red_wood(19, 4, z), 'wall')
    # Proud piers & window on the East lean-to wall (x=21..22)
    for z in (10, 13, 16):
        g.set(22, 1, z, 'cobblestone', 'wall')
        g.set(22, 2, z, white if z != 13 else 'stripped_spruce_log', 'wall')
    g.window(21, 2, 11, 2, 2, 'east', w_st(), sill='smooth_quartz')
    g.window(21, 2, 14, 2, 2, 'east', w_st(), sill='smooth_quartz')
    # Lean-to door from South barnyard (x=18, y=1..2, z=16)
    g.fill(18, 1, 16, 18, 2, 16, AIR)
    g.door(18, 1, 16, 'north', 'spruce', 'left', open=True)
    g.set(18, 3, 17, B('lantern', hanging=True, waterlogged=False), 'trim')

    # --- 5. TALL ROUND SILO (cx=20, cz=6, radius ~3 -> x=17..23, z=3..9, height y=1..22) ---
    cx, cz = 20, 6
    dome_mat = mix(seed + 14, 'light_gray_concrete', ('polished_andesite', .35), ('smooth_stone', .2))
    for x in range(17, 24):
        for z in range(3, 10):
            d = math.hypot(x - cx, z - cz)
            if d <= 2.35:
                # Silo interior floors: ground y=0, hayloft-level deck y=5, high lookout deck y=14, dome ceiling y=18
                g.set(x, 0, z, 'cobblestone', 'floor')
                g.set(x, 5, z, 'spruce_planks', 'floor')
                g.set(x, 14, z, 'spruce_planks', 'floor')
                g.set(x, 18, z, 'deepslate_tiles', 'roof')
            elif d <= 3.35:
                g.set(x, 0, z, 'polished_deepslate', 'wall')
                for y in range(1, 18):
                    # Horizontal dark metal tension bands every 4 blocks
                    if y in (1, 5, 9, 13, 17):
                        g.set(x, y, z, 'deepslate_bricks', 'wall')
                    else:
                        g.set(x, y, z, silo_wall(x, y, z), 'wall')
                # High lookout slits at y=15..16 on the 4 cardinal points
                if (x == cx and z in (3, 9)) or (z == cz and x in (17, 23)):
                    g.set(x, 15, z, 'iron_bars', 'trim')
                    g.set(x, 16, z, AIR)
                # Silo dome cornice ring at y=18
                g.set(x, 18, z, 'polished_deepslate', 'roof')
            # Solid stepped galvanized-steel dome cap (y=19..21, zero floating blocks!)
            if d <= 2.55:
                g.set(x, 19, z, dome_mat(x, 19, z), 'roof')
            elif d <= 3.35:
                g.set(x, 19, z, B('smooth_stone_slab', type='bottom'), 'roof')
            if d <= 1.65:
                g.set(x, 20, z, dome_mat(x, 20, z), 'roof')
            elif d <= 2.45:
                g.set(x, 20, z, B('smooth_stone_slab', type='bottom'), 'roof')
            if d <= 1.1:
                g.set(x, 21, z, B('smooth_stone_slab', type='bottom') if d > 0.5 else 'polished_andesite', 'roof')
    # Dome crown & lightning rod
    g.set(cx, 22, cz, B('lightning_rod', facing='up', powered=False, waterlogged=False), 'trim')
    # Exterior iron/stone silo chute ribs on the south-west rim
    for y in range(2, 17):
        g.set(17, y, 8, 'deepslate_brick_wall', 'trim')

    # Doorway connecting East Lean-to (z=10) into Silo Base (z=9) at x=20, y=1..2
    g.fill(20, 1, 9, 20, 2, 10, AIR)
    g.door(20, 1, 9, 'north', 'dark_oak', 'left', open=True)
    # Silo internal ladder on east inside wall (x=22, z=6, y=1..15) climbing from Base -> Mid-loft -> Lookout!
    g.set(22, 5, 6, AIR)
    g.set(22, 14, 6, AIR)
    for y in range(1, 16):
        g.set(22, y, 6, B('ladder', facing='west'), 'core')
    protect(g, 21, 0, 5, 23, 16, 7)

    # Covered bridge connecting Barn Hayloft (x=15..16) into Silo Mid-loft (x=17..18) at z=6, y=6..7
    g.fill(16, 6, 6, 17, 7, 6, AIR)
    g.set(16, 5, 6, 'spruce_planks', 'core')
    g.set(17, 5, 6, 'spruce_planks', 'core')
    g.set(16, 8, 6, 'deepslate_tiles', 'roof')
    g.set(17, 8, 6, 'deepslate_tiles', 'roof')
    g.door(16, 6, 6, 'east', 'spruce', 'right', open=True)


def build_interior(g, cond):
    seed = g.seed
    wall_mat = mix(seed + 7, 'spruce_planks', ('stripped_spruce_log', .2))

    # --- GROUND FLOOR PARTITIONS (y=1..4) ---
    # Partition wall between Central Aisle (x=8..10) and East Rooms (x=12..15) at x=11, z=4..15
    g.fill(11, 1, 4, 11, 4, 15, wall_mat, 'wall')
    # Partition wall between Feed Store (z=4..9) and Tack Room (z=11..15) at z=10, x=12..15
    g.fill(12, 1, 10, 15, 4, 10, wall_mat, 'wall')

    # Feed Store doorway (11, 1..2, 7) — 1 wide x 2 high, solid wall both sides & lintel above
    g.fill(11, 1, 7, 11, 2, 7, AIR)
    g.door(11, 1, 7, 'east', 'spruce', 'left', open=True)
    # Tack Room doorway (11, 1..2, 13) — 1 wide x 2 high, solid wall both sides & lintel above
    g.fill(11, 1, 13, 11, 2, 13, AIR)
    g.door(11, 1, 13, 'east', 'dark_oak', 'right', open=False)

    # --- WEST LIVESTOCK STALLS (x=3..7, z=6..15) ---
    # 3 stalls: z=6..8, z=9..11, z=12..15
    for pz in (9, 12):
        for x in range(3, 8):
            g.set(x, 1, pz, 'spruce_planks', 'furn')
            g.set(x, 2, pz, 'oak_fence', 'furn')
    # Front fence along x=7 with open stall gates into the central aisle
    for z in range(6, 16):
        if z in (7, 10, 13):
            g.set(7, 1, z, B('oak_fence_gate', facing='west', open=True), 'door')
        elif z not in (9, 12):
            g.set(7, 1, z, 'spruce_planks', 'furn')
            g.set(7, 2, z, 'oak_fence', 'furn')
    # Stall interiors: hay blocks, feed troughs (composter), water buckets (cauldron)
    for sz in (6, 10, 14):
        g.furn(3, 1, sz, B('hay_block', axis='y'))
        g.furn(3, 1, sz + 1, 'composter')
        g.furn(4, 1, sz, 'cauldron')
    g.furn(3, 2, 6, B('hay_block', axis='x'))
    g.furn(3, 2, 14, B('hay_block', axis='y'))
    # Hanging lanterns along the central barn aisle ceiling + farm aisle props tucked along the wall (keep 2-wide walkway!)
    for lz in (6, 10, 14):
        g.set(9, 4, lz, B('lantern', hanging=True, waterlogged=False), 'trim')
    g.furn(10, 1, 9, B('hay_block', axis='y'))
    g.furn(10, 2, 9, B('hay_block', axis='x'))
    g.furn(10, 1, 10, 'composter')
    g.furn(10, 1, 11, B('barrel', facing='west', open=False))
    g.furn(10, 2, 11, B('barrel', facing='west', open=True))
    g.furn(10, 1, 15, 'cauldron')
    g.furn(8, 1, 15, B('barrel', facing='east', open=False))
    g.furn(8, 1, 11, B('hay_block', axis='y'))
    g.furn(10, 1, 6, 'crafting_table')
    g.rug(8, 1, 8, 9, 13, 'yellow')

    # --- HAYLOFT STAIRS (along North wall z=4..5, climbing west from x=9 to x=5) ---
    steps(g, 9, 4, 'west', 1, 5, 'spruce', width=2)
    # Guard rail on Hayloft south of stair opening (x=5..9, z=6, y=6)
    for x in range(5, 10):
        g.set(x, 6, 6, 'spruce_fence', 'core')
    protect(g, 3, 0, 4, 10, 8, 6)

    # --- HAYLOFT PARTITIONS & HAY-DROP WELL (y=6..9) ---
    # Open hay-drop well in center of hayloft (x=8..10, z=11..13) with wooden railing
    g.fill(8, 5, 11, 10, 5, 13, AIR)
    for x in range(7, 12):
        for z in range(10, 15):
            if (x in (7, 11) or z in (10, 14)) and not (x == 11 and z == 10):
                if g.empty(x, 6, z):
                    g.set(x, 6, z, 'spruce_fence', 'trim')
    # Closed-off Loft Grain / Caretaker Room (NE hayloft: x=12..15, z=4..9) — Blocked Room candidate #3!
    g.fill(11, 6, 4, 11, 9, 9, wall_mat, 'wall')
    g.fill(12, 6, 10, 15, 9, 10, wall_mat, 'wall')
    # Fill above ceiling of Loft Grain Room at y=10 so it has a real ceiling under the roof slope
    g.fill(11, 10, 4, 15, 10, 10, 'spruce_planks', 'ceil')
    g.fill(11, 6, 7, 11, 7, 7, AIR)
    g.door(11, 6, 7, 'east', 'spruce', 'left', open=False)
    # Note: remove silo bridge from NE grain room if we want NE grain room to have strictly 1 doorway!
    # Instead, connect the silo bridge at z=10? No, silo is z=3..9 -> move Loft Grain Room to SE hayloft (x=12..15, z=10..15)!
    # Wait: let's keep NE hayloft open to the silo bridge at (16, 6, 6), and make SE hayloft (x=12..15, z=10..15) the closed Loft Room?
    # Actually let's check: NE grain room ALREADY has door (11,6,7) AND silo door (16,6,6) = 2 doorways,
    # whereas Ground Floor Feed Store (24 cells, 1 door) AND Tack Room (20 cells, 1 door) ALREADY give 2 blocked rooms!
    # Even better: let's add a 3rd 1-doorway room in the SE hayloft (x=12..15, z=11..15, 20 cells, 1 door at (11, 6..7, 13))
    # AND keep the NE hayloft open with a wide walkway to the silo bridge!

    # --- FURNISHING GROUND FLOOR ROOMS ---
    # Feed Store (x=12..15, z=4..9) — door at (11, 1..2, 7), keep (12..13, 1, 7) clear!
    room(g, 'storage', 12, 1, 4, 15, 6)
    g.furn(15, 1, 8, B('hay_block', axis='y'))
    g.furn(15, 2, 8, B('hay_block', axis='y'))
    g.furn(14, 1, 9, 'composter')
    g.furn(15, 1, 9, B('barrel', facing='north', open=False))
    g.furn(15, 2, 9, B('barrel', facing='north', open=True))
    g.set(13, 4, 6, B('lantern', hanging=True, waterlogged=False), 'trim')

    # Tack Room (x=12..15, z=11..15) — door at (11, 1..2, 13), keep (12..13, 1, 13) clear!
    room(g, 'study', 12, 1, 11, 15, 12)
    g.furn(14, 1, 15, 'smithing_table')
    g.furn(15, 1, 15, 'loom')
    g.furn(15, 1, 14, B('barrel', facing='west', open=False))
    g.furn(12, 1, 15, 'oak_fence')  # saddle stand
    g.furn(12, 2, 15, B('brown_carpet'))
    g.set(13, 4, 13, B('lantern', hanging=True, waterlogged=False), 'trim')
    g.sign(14, 2, 11, 'south', ['TACK ROOM', 'SADDLES &', 'HARNESS', ''], 'spruce', 'white')

    # East Lean-to Tool Shed (x=17..20, z=11..15) — doors at (18, 1, 16) and (20, 1, 9)
    room(g, 'garage', 17, 1, 11, 18, 13)
    g.furn(17, 1, 15, 'crafting_table')
    g.furn(20, 1, 14, B('barrel', facing='west', open=False))
    g.furn(20, 1, 15, 'composter')
    g.set(19, 3, 13, B('lantern', hanging=True, waterlogged=False), 'trim')

    # Silo Base (x=18..22, z=4..8) — door at (20, 1, 9), ladder at (22, 1..15, 6)
    g.furn(19, 1, 4, B('hay_block', axis='y'))
    g.furn(20, 1, 4, B('hay_block', axis='y'))
    g.furn(19, 2, 4, B('hay_block', axis='y'))
    g.furn(18, 1, 6, B('barrel', facing='east', open=False))
    g.furn(18, 1, 7, 'composter')
    g.set(20, 4, 6, B('lantern', hanging=True, waterlogged=False), 'trim')

    # --- FURNISHING HAYLOFT (y=6) ---
    # West Hayloft (x=3..6, z=7..15): massive stacked hay mounds + farm storage
    room(g, 'storage', 3, 6, 12, 6, 15)
    for x, z, h in ((3, 7, 2), (4, 7, 1), (3, 8, 3), (4, 8, 2), (3, 9, 2), (3, 10, 1), (3, 15, 2), (4, 15, 1)):
        for dy in range(h):
            g.furn(x, 6 + dy, z, B('hay_block', axis='y' if (x + dy) % 2 else 'z'))
    g.set(5, 9, 9, B('lantern', hanging=True, waterlogged=False), 'trim')

    # NE Hayloft Loft Room (x=12..15, z=4..9) — connects to Silo bridge at (16, 6, 6)
    room(g, 'bedroom', 12, 6, 4, 15, 5)
    g.furn(15, 6, 8, B('barrel', facing='west', open=False))
    g.furn(15, 7, 8, B('barrel', facing='west', open=True))
    g.furn(15, 6, 9, B('hay_block', axis='y'))
    g.furn(14, 6, 9, B('hay_block', axis='x'))
    g.furn(13, 6, 9, 'bookshelf')
    g.furn(13, 7, 9, 'chiseled_bookshelf')
    g.furn(12, 6, 9, 'crafting_table')
    g.furn(12, 6, 8, B('furnace', facing='east'))
    g.rug(12, 6, 6, 14, 8, 'red')
    g.set(13, 9, 7, B('lantern', hanging=True, waterlogged=False), 'trim')

    # SE Hayloft Watch Corner (x=12..15, z=11..15)
    room(g, 'lounge', 12, 6, 12, 15, 15)
    g.furn(15, 6, 11, B('barrel', facing='west', open=False))
    g.furn(14, 6, 11, B('hay_block', axis='x'))
    g.set(13, 9, 13, B('lantern', hanging=True, waterlogged=False), 'trim')

    # Silo Mid-loft (y=6) & Lookout Deck (y=15)
    g.furn(19, 6, 4, B('hay_block', axis='y'))
    g.furn(20, 6, 4, B('barrel', facing='south', open=False))
    g.furn(19, 15, 5, B('barrel', facing='south', open=True))
    g.set(20, 17, 6, B('lantern', hanging=True, waterlogged=False), 'trim')

    # Clear 2 cells inside every doorway so nothing is ever blocked!
    for dx, dz in ((12, 7), (13, 7), (10, 7), (12, 13), (13, 13), (10, 13),
                   (18, 15), (18, 14), (20, 11), (20, 8), (20, 7),
                   (9, 15), (9, 14), (10, 4), (10, 5)):
        g.fill(dx, 1, dz, dx, 2, dz, AIR)
    for dx, dz in ((12, 7), (13, 7), (10, 7), (15, 6), (14, 6), (18, 6), (19, 6)):
        g.fill(dx, 6, dz, dx, 7, dz, AIR)


def barn_with_silo(cond='looted', seed=1):
    g = Grid(26, 26, 26, seed)
    build_yard(g, cond)
    build_barn_and_silo(g, cond)
    build_interior(g, cond)

    rooms = [
        # Ground floor (y=1)
        (8, 1, 4, 10, 15),      # Central barn aisle
        (3, 1, 6, 7, 15),       # Livestock stalls wing
        (12, 1, 4, 15, 9),      # Feed store (blocked room candidate)
        (12, 1, 11, 15, 15),    # Tack room (blocked room candidate)
        (17, 1, 11, 20, 15),    # East lean-to tool shed
        (18, 1, 4, 22, 8),      # Silo base
        # Hayloft (y=6)
        (3, 6, 6, 7, 15),       # West hayloft
        (12, 6, 4, 15, 9),      # NE hayloft & grain room
        (12, 6, 11, 15, 15),    # SE hayloft lounge/lookout
        (18, 6, 4, 22, 8),      # Silo mid-loft
    ]
    return finish(g, rooms, cond, (2, 3, 23, 16), 14, loot=('food', 'utility', 'medical', 'weapons'))
