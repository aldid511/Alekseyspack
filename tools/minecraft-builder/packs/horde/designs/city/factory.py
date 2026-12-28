"""Brick industrial factory: long sawtooth-roof production hall, two tall chimneys,
covered loading dock, machine rows, foreman office, and tool rooms."""
from ruin import *
import math


def st(mat, f, half='bottom'):
    return B(mat + '_stairs', facing=f, half=half, shape='straight')


def _clear_sign_bg(g, x0, x1, y0, y1, z, bg):
    g.fill(x0, y0, z, x1, y1, z, bg, 'wall')


def _build_sign(g, text, x_center, y_top, z, fg, bg):
    total = sum(len(FONT[ch][0]) for ch in text) + len(text) - 1
    x0 = x_center - total // 2
    _clear_sign_bg(g, x0 - 1, x0 + total, y_top - 5, y_top + 1, z, bg)
    cx = x0
    for ch in text:
        for r, row in enumerate(FONT[ch]):
            for c, bit in enumerate(row):
                if bit == '1':
                    g.set(cx + c, y_top - r, z, fg, 'wall')
        cx += len(FONT[ch][0]) + 1


def _build_chimney(g, cx, cz, height, brick):
    """Square stone plinth transitioning to a banded brick smokestack."""
    # 5x5 heavy stone plinth at base (y=1..6)
    g.fill(cx - 2, 1, cz - 2, cx + 2, 5, cz + 2, 'deepslate_bricks', 'wall')
    g.fill(cx - 2, 6, cz - 2, cx + 2, 6, cz + 2, 'polished_andesite', 'wall')
    # 3x3 brick shaft (y=7..height) with hollow flue
    for y in range(7, height + 1):
        for x in range(cx - 1, cx + 2):
            for z in range(cz - 1, cz + 2):
                if x == cx and z == cz:
                    g.set(x, y, z, AIR)
                    continue
                if y in (11, 16, 21):
                    blk = 'polished_deepslate'
                elif y >= height - 1:
                    blk = 'deepslate_bricks'
                else:
                    blk = brick(x, y, z)
                g.set(x, y, z, blk, 'wall')
    # Corbeled stone & soot crown
    for x in range(cx - 2, cx + 3):
        for z in range(cz - 2, cz + 3):
            if (x in (cx - 2, cx + 2) or z in (cz - 2, cz + 2)) and not (
                x in (cx - 2, cx + 2) and z in (cz - 2, cz + 2)
            ):
                g.set(x, height - 1, z, B('polished_andesite_slab', type='top'), 'trim')
    # Flue soot interior top
    g.set(cx, height - 2, cz, 'black_concrete', 'wall')


def _build_machine(g, x0, z0, kind, facing='south'):
    """Place a 3x2 industrial machine (press, lathe, or furnace unit)."""
    if kind == 'press':
        g.fill(x0, 1, z0, x0 + 2, 1, z0 + 1, 'polished_deepslate', 'furn')
        g.furn(x0, 2, z0, 'iron_block')
        g.furn(x0 + 2, 2, z0, 'iron_block')
        g.furn(x0 + 1, 2, z0, B('anvil', facing='east'))
        g.furn(x0, 3, z0, 'deepslate_bricks')
        g.furn(x0 + 2, 3, z0, 'deepslate_bricks')
        g.furn(x0 + 1, 3, z0, B('hopper', facing='down', enabled=True))
        g.fill(x0, 4, z0, x0 + 2, 4, z0, 'gray_concrete', 'furn')
        g.furn(x0, 2, z0 + 1, B('lever', face='floor', facing=facing, powered=False))
        g.furn(x0 + 2, 2, z0 + 1, 'waxed_cut_copper')
    elif kind == 'lathe':
        g.fill(x0, 1, z0, x0 + 2, 1, z0, 'gray_concrete', 'furn')
        g.furn(x0, 2, z0, B('blast_furnace', facing=facing, lit=False))
        g.furn(x0 + 1, 2, z0, B('grindstone', face='floor', facing='east'))
        g.furn(x0 + 2, 2, z0, 'iron_block')
        g.furn(x0 + 2, 3, z0, B('waxed_cut_copper_slab', type='bottom'))
        g.furn(x0, 1, z0 + 1, B('stonecutter', facing=facing))
        g.furn(x0 + 2, 1, z0 + 1, B('barrel', facing='up', open=False))
    else:
        g.fill(x0, 1, z0, x0 + 2, 2, z0, 'deepslate_bricks', 'furn')
        g.furn(x0 + 1, 1, z0, B('blast_furnace', facing=facing, lit=False))
        g.furn(x0, 3, z0, 'waxed_weathered_cut_copper')
        g.furn(x0 + 1, 3, z0, B('hopper', facing='down', enabled=True))
        g.furn(x0 + 2, 3, z0, 'waxed_weathered_cut_copper')
        g.furn(x0, 1, z0 + 1, 'cauldron')
        g.furn(x0 + 2, 1, z0 + 1, 'smithing_table')


def factory(cond='looted', seed=1):
    g = Grid(53, 30, 53, seed)

    # ---- 1. Ground & Yard (3+ materials: sidewalk, truck yard, walkway, grass verges) ----
    yard_mix = mix(seed + 10, 'gray_concrete', ('andesite', .28), ('cobblestone', .15), ('gravel', .12))
    walk_mix = mix(seed + 11, 'stone_bricks', ('polished_andesite', .35), ('cracked_stone_bricks', .15))
    for x in range(53):
        for z in range(53):
            g.set(x, 0, z, *sidewalk(g, x, z))
    # Concrete/asphalt truck apron and north/west service yard
    for x in range(3, 34):
        for z in range(35, 50):
            g.set(x, 0, z, yard_mix(x, 0, z), 'ground')
    for x in range(3, 49):
        for z in range(2, 12):
            g.set(x, 0, z, yard_mix(x, 0, z), 'ground')
    # Walkway to office entrance
    for x in range(37, 45):
        for z in range(39, 51):
            g.set(x, 0, z, walk_mix(x, 0, z), 'ground')
    # Grassy perimeter verges (west, east, south-east corner)
    for x in (1, 2):
        for z in range(3, 49):
            g.set(x, 0, z, B('grass_block', snowy=False), 'ground')
    for x in range(49, 52):
        for z in range(3, 49):
            g.set(x, 0, z, B('grass_block', snowy=False), 'ground')
    for x in range(45, 49):
        for z in range(40, 49):
            g.set(x, 0, z, B('grass_block', snowy=False), 'ground')
    for x in range(34, 37):
        for z in range(40, 48):
            g.set(x, 0, z, B('grass_block', snowy=False), 'ground')
    # Yellow loading-bay lane stripes on truck apron
    for z in range(41, 49, 2):
        g.set(7, 0, z, 'yellow_concrete', 'ground')
        g.set(15, 0, z, 'yellow_concrete', 'ground')
        g.set(24, 0, z, 'yellow_concrete', 'ground')

    # ---- Palettes ----
    brick = mix(seed, 'bricks', ('granite', .16), ('terracotta', .10), ('mud_bricks', .08))
    base_wall = mix(seed + 1, 'deepslate_bricks', ('polished_deepslate', .25), ('cracked_deepslate_bricks', .12))
    hall_floor = mix(seed + 2, 'polished_andesite', ('smooth_stone', .35), ('andesite', .15))
    office_wall = mix(seed + 3, 'white_terracotta', ('light_gray_concrete', .18))
    roof_tile = mix(seed + 4, 'deepslate_tiles', ('deepslate_bricks', .22), ('cracked_deepslate_tiles', .12))

    # ---- 2. Main Production Hall (x=4..34, z=12..34, walls y=1..12, sawtooth roof y=12..17) ----
    hx0, hz0, hx1, hz1 = 4, 12, 34, 34
    g.fill(hx0, 0, hz0, hx1, 0, hz1, hall_floor, 'floor')
    # Safety walkway stripes inside hall
    for x in range(6, 33):
        g.set(x, 0, 22, 'yellow_concrete', 'floor')
        g.set(x, 0, 24, 'yellow_concrete', 'floor')
    for z in range(14, 33):
        g.set(30, 0, z, 'yellow_concrete', 'floor')
    # Base course y=1..2, brick walls y=3..11, stone cornice band y=12
    g.walls(hx0, 1, hz0, hx1, 2, hz1, base_wall, 'wall')
    g.walls(hx0, 3, hz0, hx1, 11, hz1, brick, 'wall')
    g.walls(hx0, 12, hz0, hx1, 12, hz1, 'smooth_stone', 'wall')

    # Sawtooth roof: 5 bays of 6 blocks along X (x=4..10, 10..16, 16..22, 22..28, 28..34)
    # Each bay has a vertical clerestory glass face at dx=0 (rising y=13..17) and slopes down east (dx=1..5)
    for b_idx in range(5):
        bx = hx0 + b_idx * 6
        # Vertical clerestory wall along bx (facing west)
        for z in range(hz0, hz1 + 1):
            is_end = z in (hz0, hz1)
            is_post = (z - hz0) % 5 == 0
            g.set(bx, 13, z, 'smooth_stone' if is_end else 'polished_andesite', 'wall')
            for y in range(14, 17):
                if is_end or is_post:
                    g.set(bx, y, z, brick(bx, y, z) if is_end else 'deepslate_bricks', 'wall')
                else:
                    g.set(bx, y, z, 'glass_pane' if g.rng.random() > .12 else AIR, 'glass')
            g.set(bx, 17, z, 'waxed_oxidized_cut_copper', 'roof')
        # Sloped roof descending eastward from dx=1 (y=17) to dx=5 (y=13)
        for dx in range(1, 6):
            rx = bx + dx
            ry = 18 - dx  # dx=1->17, 2->16, 3->15, 4->14, 5->13
            for z in range(hz0, hz1 + 1):
                if z in (hz0, hz1):
                    # Brick gable end wall up to roof line + stone coping
                    g.fill(rx, 13, z, rx, ry - 1, z, brick, 'wall')
                    g.set(rx, ry, z, st('polished_andesite', 'west'), 'roof')
                else:
                    # Solid backing underneath + sloped deepslate tile stairs
                    g.set(rx, ry - 1, z, roof_tile(rx, ry - 1, z), 'roof')
                    g.set(rx, ry, z, st('deepslate_tile', 'west'), 'roof')
        # Valley gutter beam at bx+6
        if b_idx == 4:
            for z in range(hz0, hz1 + 1):
                g.set(hx1, 13, z, 'polished_andesite', 'wall')

    # Steel roof trusses inside hall at y=11
    for z in (16, 22, 28):
        g.fill(hx0 + 1, 11, z, hx1 - 1, 11, z, 'deepslate_bricks', 'ceil')
        for x in range(hx0 + 4, hx1, 6):
            g.set(x, 12, z, 'iron_bars', 'ceil')

    # Proud brick/stone piers on west, south, and north walls of Main Hall
    for x in range(hx0, hx1 + 1, 6):
        # South face piers (z = hz1 + 1 = 35): corner piers go full height; middle piers stop at y=6 so FACTORY sign reads cleanly
        g.fill(x, 1, hz1 + 1, x, 2, hz1 + 1, 'polished_deepslate', 'wall')
        if x in (hx0, hx1):
            g.fill(x, 3, hz1 + 1, x, 11, hz1 + 1, brick, 'wall')
            g.set(x, 12, hz1 + 1, 'polished_andesite', 'wall')
        else:
            g.fill(x, 3, hz1 + 1, x, 5, hz1 + 1, brick, 'wall')
            g.set(x, 6, hz1 + 1, 'polished_andesite', 'wall')
        # North face piers (z = hz0 - 1 = 11) where outside boiler house
        if x < 6 or x > 24:
            g.fill(x, 1, hz0 - 1, x, 2, hz0 - 1, 'polished_deepslate', 'wall')
            g.fill(x, 3, hz0 - 1, x, 11, hz0 - 1, brick, 'wall')
            g.set(x, 12, hz0 - 1, 'polished_andesite', 'wall')
    for z in range(hz0, hz1 + 1, 5):
        # West face piers (x = hx0 - 1 = 3)
        g.fill(hx0 - 1, 1, z, hx0 - 1, 2, z, 'polished_deepslate', 'wall')
        g.fill(hx0 - 1, 3, z, hx0 - 1, 11, z, brick, 'wall')
        g.set(hx0 - 1, 12, z, 'polished_andesite', 'wall')
    # Cornice trim proud on west, south, north of hall
    for x in range(hx0 - 1, hx1 + 1):
        if g.empty(x, 12, hz1 + 1):
            g.set(x, 12, hz1 + 1, B('smooth_stone_slab', type='top'), 'trim')
        if (x < 6 or x > 24) and g.empty(x, 12, hz0 - 1):
            g.set(x, 12, hz0 - 1, B('smooth_stone_slab', type='top'), 'trim')
    for z in range(hz0, hz1 + 1):
        if g.empty(hx0 - 1, 12, z):
            g.set(hx0 - 1, 12, z, B('smooth_stone_slab', type='top'), 'trim')

    # Tall industrial factory windows on west wall (y=3..7, 3 wide x 5 tall)
    for z in (14, 19, 24, 29):
        g.window(hx0, 3, z, 3, 5, 'west', g.pick('broken', 'ok', 'broken'), sill='polished_andesite', head='smooth_stone')
        g.fill(hx0, 5, z, hx0, 5, z + 2, 'iron_bars', 'glass')
    # Tall windows on north wall east of boiler house
    for x in (26, 30):
        g.window(x, 3, hz0, 3, 5, 'north', g.pick('broken', 'ok'), sill='polished_andesite', head='smooth_stone')
        g.fill(x, 5, hz0, x + 2, 5, hz0, 'iron_bars', 'glass')

    # Front FACTORY sign on south frieze of Main Hall (y=7..12, centered around x=19)
    _build_sign(g, 'FACTORY', 19, 11, hz1, 'black_concrete', 'smooth_quartz')
    # Stone signboard frame proud by 1 at top & bottom
    for x in range(5, 34):
        if g.empty(x, 6, hz1 + 1):
            g.set(x, 6, hz1 + 1, B('polished_andesite_slab', type='top'), 'trim')

    # ---- 3. Covered Loading Dock (south of Main Hall, x=5..27, z=35..39) ----
    # Raised dock platform at y=1
    g.fill(5, 1, 35, 27, 1, 39, 'smooth_stone', 'floor')
    g.fill(5, 1, 39, 27, 1, 39, lambda x, y, z: B('yellow_concrete' if x % 2 else 'black_concrete'), 'trim')
    # Rubber dock bumpers on south edge
    for x in (8, 12, 19, 23):
        g.set(x, 1, 40, 'black_concrete', 'trim')
    # Steps down to truck yard on west and east ends of dock
    for z in (36, 37, 38):
        g.set(4, 1, z, st('polished_andesite', 'east'), 'floor')
        g.set(28, 1, z, st('polished_andesite', 'west'), 'floor')
    # Two wide roll-up freight bay doors in south wall of hall (z=34)
    for bx in (8, 19):
        # Clear opening 5 wide x 4 tall (y=1..4) with partially rolled shutter at y=5
        g.fill(bx, 1, hz1, bx + 4, 4, hz1, AIR)
        g.fill(bx, 5, hz1, bx + 4, 5, hz1, 'light_gray_concrete', 'door')
        g.fill(bx - 1, 1, hz1, bx - 1, 5, hz1, 'deepslate_bricks', 'wall')
        g.fill(bx + 5, 1, hz1, bx + 5, 5, hz1, 'deepslate_bricks', 'wall')
        # Concrete ramp slabs inside hall leading up onto y=1 dock
        g.fill(bx, 1, hz1 - 1, bx + 4, 1, hz1 - 1, B('smooth_stone_slab', type='bottom'), 'floor')
    # Small window between the two bay doors
    g.window(15, 3, hz1, 2, 2, 'south', g.pick('broken', 'ok'), sill='polished_andesite', head='smooth_stone')
    # Cantilevered corrugated metal canopy over the dock (y=6)
    g.fill(5, 6, 35, 27, 6, 39, B('waxed_oxidized_cut_copper_slab', type='bottom'), 'roof')
    g.fill(5, 6, 40, 27, 6, 40, B('deepslate_brick_slab', type='top'), 'trim')
    for x in (6, 15, 26):
        g.fill(x, 2, 39, x, 5, 39, 'deepslate_brick_wall', 'wall')
    # Hanging lanterns under canopy
    for x in (10, 21):
        g.set(x, 5, 38, B('lantern', hanging=True, waterlogged=False), 'trim')
    # Cargo pallets & barrels on loading dock (leaving bay doors clear)
    for x, z in ((6, 36), (14, 36), (16, 36), (25, 36), (26, 37)):
        g.furn(x, 2, z, g.pick(B('barrel', facing='up', open=False), 'oak_planks', 'stripped_spruce_wood'))
    g.furn(26, 3, 37, B('barrel', facing='up', open=False))

    # ---- 4. Boiler House & Two Tall Chimneys (north of hall, x=6..24, z=6..12) ----
    bx0, bz0, bx1, bz1 = 6, 6, 24, 12
    g.fill(bx0, 0, bz0, bx1, 0, bz1, hall_floor, 'floor')
    g.walls(bx0, 1, bz0, bx1, 2, bz1, base_wall, 'wall')
    g.walls(bx0, 3, bz0, bx1, 8, bz1, brick, 'wall')
    g.fill(bx0, 9, bz0, bx1, 9, bz1, 'smooth_stone', 'roof')
    g.walls(bx0, 10, bz0, bx1, 10, bz1, brick, 'wall')
    # Proud piers & cornice on Boiler House
    for x in (6, 12, 18, 24):
        g.fill(x, 1, bz0 - 1, x, 8, bz0 - 1, 'deepslate_bricks' if x in (6, 24) else brick, 'wall')
        g.set(x, 9, bz0 - 1, 'polished_andesite', 'wall')
    for x in range(bx0 - 1, bx1 + 2):
        if g.empty(x, 9, bz0 - 1):
            g.set(x, 9, bz0 - 1, B('smooth_stone_slab', type='top'), 'trim')
    # Boiler windows
    g.window(13, 3, bz0, 3, 4, 'north', g.pick('broken', 'ok'), sill='polished_andesite', head='smooth_stone')
    g.window(bx0, 3, 8, 2, 3, 'west', g.pick('broken', 'ok'), sill='polished_andesite', head='smooth_stone')
    g.window(bx1, 3, 8, 2, 3, 'east', g.pick('broken', 'ok'), sill='polished_andesite', head='smooth_stone')
    # Wide doorway connecting Boiler House and Main Hall
    g.fill(14, 1, hz0, 16, 3, hz0, AIR)
    g.fill(13, 1, hz0, 13, 3, hz0, 'deepslate_bricks', 'wall')
    g.fill(17, 1, hz0, 17, 3, hz0, 'deepslate_bricks', 'wall')
    # Two towering brick smokestacks on the north side of the Boiler House
    _build_chimney(g, 9, 4, 26, brick)
    _build_chimney(g, 21, 4, 23, brick)
    # Copper steam pipes running across Boiler House roof into Main Hall
    for x in (11, 19):
        g.fill(x, 10, 7, x, 10, 12, 'waxed_oxidized_cut_copper', 'trim')
        g.fill(x, 11, 12, x, 12, 12, 'waxed_oxidized_cut_copper', 'trim')

    # ---- 5. Two-Storey East Office & Tool Wing (x=34..47, z=16..38) ----
    # Ground floor y=0 (air 1..4), second floor y=5 (air 6..9), roof y=10, parapet y=11
    ox0, oz0, ox1, oz1 = 34, 16, 47, 38
    # Note: north section (z=16..23) steps in to x=44 for richer silhouette & clean room plan
    # Build main block z=23..38, x=34..47
    g.fill(ox0 + 1, 0, 23, ox1, 0, oz1, 'polished_andesite', 'floor')
    g.fill(ox0 + 1, 5, 23, ox1, 5, oz1, 'dark_oak_planks', 'floor')
    g.fill(ox0, 10, 23, ox1, 10, oz1, 'smooth_stone', 'roof')
    # Build stepped north annex z=16..23, x=34..44
    g.fill(ox0 + 1, 0, oz0, 44, 0, 23, 'polished_andesite', 'floor')
    g.fill(ox0 + 1, 5, oz0, 44, 5, 23, 'dark_oak_planks', 'floor')
    g.fill(ox0, 10, oz0, 44, 10, 23, 'smooth_stone', 'roof')

    # Exterior walls of Office Wing (leaving x=34 shared with hall for z=16..34)
    # South wall z=38 (x=34..47)
    g.fill(ox0, 1, oz1, ox1, 2, oz1, base_wall, 'wall')
    g.fill(ox0, 3, oz1, ox1, 4, oz1, brick, 'wall')
    g.fill(ox0, 5, oz1, ox1, 5, oz1, 'smooth_stone', 'wall')
    g.fill(ox0, 6, oz1, ox1, 9, oz1, brick, 'wall')
    g.fill(ox0, 10, oz1, ox1, 10, oz1, 'smooth_stone', 'wall')
    g.fill(ox0, 11, oz1, ox1, 11, oz1, brick, 'wall')
    # West return of protruding south bay x=34, z=35..38
    g.fill(ox0, 1, 35, ox0, 2, oz1, base_wall, 'wall')
    g.fill(ox0, 3, 35, ox0, 4, oz1, brick, 'wall')
    g.fill(ox0, 5, 35, ox0, 5, oz1, 'smooth_stone', 'wall')
    g.fill(ox0, 6, 35, ox0, 9, oz1, brick, 'wall')
    g.fill(ox0, 10, 35, ox0, 10, oz1, 'smooth_stone', 'wall')
    g.fill(ox0, 11, 35, ox0, 11, oz1, brick, 'wall')
    # East wall x=47, z=23..38
    g.fill(ox1, 1, 23, ox1, 2, oz1, base_wall, 'wall')
    g.fill(ox1, 3, 23, ox1, 4, oz1, brick, 'wall')
    g.fill(ox1, 5, 23, ox1, 5, oz1, 'smooth_stone', 'wall')
    g.fill(ox1, 6, 23, ox1, 9, oz1, brick, 'wall')
    g.fill(ox1, 10, 23, ox1, 10, oz1, 'smooth_stone', 'wall')
    g.fill(ox1, 11, 23, ox1, 11, oz1, brick, 'wall')
    # North return at z=23, x=44..47
    g.fill(44, 1, 23, ox1, 2, 23, base_wall, 'wall')
    g.fill(44, 3, 23, ox1, 4, 23, brick, 'wall')
    g.fill(44, 5, 23, ox1, 5, 23, 'smooth_stone', 'wall')
    g.fill(44, 6, 23, ox1, 9, 23, brick, 'wall')
    g.fill(44, 10, 23, ox1, 10, 23, 'smooth_stone', 'wall')
    g.fill(44, 11, 23, ox1, 11, 23, brick, 'wall')
    # East wall of north annex x=44, z=16..23
    g.fill(44, 1, oz0, 44, 2, 23, base_wall, 'wall')
    g.fill(44, 3, oz0, 44, 4, 23, brick, 'wall')
    g.fill(44, 5, oz0, 44, 5, 23, 'smooth_stone', 'wall')
    g.fill(44, 6, oz0, 44, 9, 23, brick, 'wall')
    g.fill(44, 10, oz0, 44, 10, 23, 'smooth_stone', 'wall')
    g.fill(44, 11, oz0, 44, 11, 23, brick, 'wall')
    # North wall of annex z=16, x=34..44
    g.fill(ox0, 1, oz0, 44, 2, oz0, base_wall, 'wall')
    g.fill(ox0, 3, oz0, 44, 4, oz0, brick, 'wall')
    g.fill(ox0, 5, oz0, 44, 5, oz0, 'smooth_stone', 'wall')
    g.fill(ox0, 6, oz0, 44, 9, oz0, brick, 'wall')
    g.fill(ox0, 10, oz0, 44, 10, oz0, 'smooth_stone', 'wall')
    g.fill(ox0, 11, oz0, 44, 11, oz0, brick, 'wall')

    # Proud piers, belt course, and cornice on Office Wing
    for x in (34, 38, 43, 47):
        g.fill(x, 1, oz1 + 1, x, 2, oz1 + 1, 'polished_deepslate', 'wall')
        g.fill(x, 3, oz1 + 1, x, 9, oz1 + 1, brick, 'wall')
        g.set(x, 5, oz1 + 1, 'polished_andesite', 'wall')
        g.set(x, 10, oz1 + 1, 'polished_andesite', 'wall')
    for z in (23, 28, 33, 38):
        g.fill(ox1 + 1, 1, z, ox1 + 1, 2, z, 'polished_deepslate', 'wall')
        g.fill(ox1 + 1, 3, z, ox1 + 1, 9, z, brick, 'wall')
        g.set(ox1 + 1, 5, z, 'polished_andesite', 'wall')
        g.set(ox1 + 1, 10, z, 'polished_andesite', 'wall')
    for z in (16, 20):
        g.fill(45, 1, z, 45, 2, z, 'polished_deepslate', 'wall')
        g.fill(45, 3, z, 45, 9, z, brick, 'wall')
        g.set(45, 5, z, 'polished_andesite', 'wall')
        g.set(45, 10, z, 'polished_andesite', 'wall')
    for x in (35, 39, 44):
        g.fill(x, 1, oz0 - 1, x, 2, oz0 - 1, 'polished_deepslate', 'wall')
        g.fill(x, 3, oz0 - 1, x, 9, oz0 - 1, brick, 'wall')
        g.set(x, 5, oz0 - 1, 'polished_andesite', 'wall')
        g.set(x, 10, oz0 - 1, 'polished_andesite', 'wall')
    # Proud cornice slabs on Office Wing
    for x in range(ox0, ox1 + 1):
        for y in (5, 10):
            if g.empty(x, y, oz1 + 1):
                g.set(x, y, oz1 + 1, B('smooth_stone_slab', type='top'), 'trim')
    for z in range(23, oz1 + 1):
        for y in (5, 10):
            if g.empty(ox1 + 1, y, z):
                g.set(ox1 + 1, y, z, B('smooth_stone_slab', type='top'), 'trim')
    for z in range(oz0, 23):
        for y in (5, 10):
            if g.empty(45, y, z):
                g.set(45, y, z, B('smooth_stone_slab', type='top'), 'trim')
    for x in range(ox0 + 1, 45):
        for y in (5, 10):
            if g.empty(x, y, oz0 - 1):
                g.set(x, y, oz0 - 1, B('smooth_stone_slab', type='top'), 'trim')

    # Framed front office entrance (z=38, x=39..42)
    g.fill(40, 1, oz1, 41, 2, oz1, AIR)
    g.door(40, 1, oz1, 'north', 'dark_oak', 'left', open=True)
    g.door(41, 1, oz1, 'north', 'dark_oak', 'right', open=False)
    g.fill(39, 1, oz1, 39, 3, oz1, 'polished_andesite', 'wall')
    g.fill(42, 1, oz1, 42, 3, oz1, 'polished_andesite', 'wall')
    g.fill(39, 3, oz1, 42, 3, oz1, 'polished_andesite', 'wall')
    # Entrance porch canopy & columns
    g.fill(38, 4, oz1 + 1, 43, 4, oz1 + 3, B('deepslate_brick_slab', type='bottom'), 'roof')
    for x in (38, 43):
        g.fill(x, 1, oz1 + 3, x, 3, oz1 + 3, 'polished_deepslate_wall', 'trim')
    g.set(40, 3, oz1 + 2, B('lantern', hanging=True, waterlogged=False), 'trim')
    g.sign(39, 2, oz1 + 1, 'south', ['', 'OFFICE &', 'RECEIVING', ''], 'dark_oak', 'white')

    # Office Wing exterior windows
    g.window(35, 2, oz1, 2, 2, 'south', g.pick('broken', 'ok'), sill='polished_andesite', head='smooth_stone')
    g.window(44, 2, oz1, 2, 2, 'south', g.pick('broken', 'ok'), sill='polished_andesite', head='smooth_stone')
    for x in (35, 40, 44):
        g.window(x, 7, oz1, 2, 2, 'south', g.pick('broken', 'ok'), sill='polished_andesite', head='smooth_stone')
    for z in (25, 30, 35):
        g.window(ox1, 2, z, 2, 2, 'east', g.pick('broken', 'ok', 'boarded'), sill='polished_andesite', head='smooth_stone')
        g.window(ox1, 7, z, 2, 2, 'east', g.pick('broken', 'ok'), sill='polished_andesite', head='smooth_stone')
    g.window(44, 2, 17, 2, 2, 'east', g.pick('ok', 'bars'), sill='polished_andesite', head='smooth_stone')
    g.window(44, 7, 17, 2, 2, 'east', g.pick('broken', 'ok'), sill='polished_andesite', head='smooth_stone')
    g.window(37, 2, oz0, 2, 2, 'north', g.pick('ok', 'bars'), sill='polished_andesite', head='smooth_stone')
    g.window(37, 7, oz0, 2, 2, 'north', g.pick('broken', 'ok'), sill='polished_andesite', head='smooth_stone')

    # Rooftop wooden water tower & HVAC units on the Office Wing flat roof (y=11..18)
    # 4 steel stilt legs at x=37,41 and z=26,30
    for x in (37, 41):
        for z in (26, 30):
            g.fill(x, 11, z, x, 12, z, 'deepslate_brick_wall', 'trim')
    g.fill(37, 13, 26, 41, 13, 30, 'spruce_planks', 'trim')
    g.walls(37, 14, 26, 41, 16, 30, 'stripped_spruce_log', 'trim')
    g.fill(38, 14, 27, 40, 16, 29, 'spruce_planks', 'trim')
    # Iron tension hoops around water tank
    for x in range(37, 42):
        g.set(x, 15, 25, 'iron_bars', 'trim')
        g.set(x, 15, 31, 'iron_bars', 'trim')
    # Conical roof on water tank
    g.fill(36, 17, 25, 42, 17, 31, B('deepslate_tile_slab', type='bottom'), 'roof')
    g.fill(37, 17, 26, 41, 17, 30, 'deepslate_tiles', 'roof')
    g.fill(38, 18, 27, 40, 18, 29, B('deepslate_tile_slab', type='bottom'), 'roof')
    g.set(39, 18, 28, 'deepslate_tiles', 'roof')
    g.set(39, 19, 28, B('lightning_rod', facing='up', powered=False, waterlogged=False), 'trim')
    # HVAC boxes, galvanized ductwork, skylight, and hatch hood on Office Wing roof
    for ax, az in ((36, 18), (40, 18)):
        g.fill(ax, 11, az, ax + 1, 11, az + 1, 'light_gray_concrete', 'trim')
        g.fill(ax, 12, az, ax + 1, 12, az + 1, B('iron_trapdoor', half='bottom', facing='north', open=False, powered=False), 'trim')
    # Galvanized duct connecting north HVAC to main roof
    g.fill(38, 11, 19, 39, 11, 24, 'light_gray_concrete', 'trim')
    # Skylight over Foreman's Office (x=36..39, z=33..35)
    g.fill(36, 10, 33, 39, 10, 35, 'light_gray_stained_glass', 'glass')
    for x in range(35, 41):
        g.set(x, 11, 32, B('deepslate_brick_slab', type='bottom'), 'trim')
        g.set(x, 11, 36, B('deepslate_brick_slab', type='bottom'), 'trim')
    for z in range(33, 36):
        g.set(35, 11, z, B('deepslate_brick_slab', type='bottom'), 'trim')
        g.set(40, 11, z, B('deepslate_brick_slab', type='bottom'), 'trim')
    # Exhaust vents on south-east office roof
    for vx, vz in ((43, 34), (43, 36)):
        g.set(vx, 11, vz, 'deepslate_bricks', 'trim')
        g.set(vx, 12, vz, B('waxed_oxidized_cut_copper_slab', type='bottom'), 'trim')
    # Copper parapet coping posts at office wing corners
    for cx, cz in ((34, 38), (47, 38), (47, 23), (44, 16), (34, 16)):
        g.set(cx, 12, cz, B('polished_andesite_slab', type='bottom'), 'trim')

    # ---- 6. Interior Partitions, Doorways & Stairs (Office Wing) ----
    # Ground floor partitions (y=1..4):
    # Wall at z=30 separates Lobby (z=31..37) from Tool Room 1 & Parts Crib (z=24..29)
    g.fill(35, 1, 30, 46, 4, 30, office_wall, 'wall')
    # Wall at z=23 separates Tool Room 1 (z=24..29) from Switchgear Room (z=17..22)
    g.fill(35, 1, 23, 43, 4, 23, office_wall, 'wall')
    # Wall at x=41 separates Tool Room 1 (x=35..40) from Parts Crib (x=42..46)
    g.fill(41, 1, 24, 41, 4, 29, office_wall, 'wall')

    # Ground floor doorways (every blocked-room candidate has 1 doorway, 2 wide x 2 high, wall on both sides + lintel)
    # 1. Lobby -> Main Hall (open wide doorway at x=34, z=31..32)
    g.fill(34, 1, 31, 34, 3, 32, AIR)
    # 2. Tool Room 1 (x=35..40, z=24..29, 36 cells) -> ONE doorway into Main Hall at x=34, z=26..27
    g.fill(34, 1, 26, 34, 2, 27, AIR)
    # 3. Parts Crib (x=42..46, z=24..29, 30 cells) -> ONE doorway from Lobby at z=30, x=43..44
    g.fill(43, 1, 30, 44, 2, 30, AIR)
    # 4. Switchgear / Tool Room 2 (x=35..43, z=17..22, 54 cells) -> ONE doorway into Main Hall at x=34, z=19..20
    g.fill(34, 1, 19, 34, 2, 20, AIR)

    # Stairs in Lobby along east wall (x=45..46) climbing north from z=36 to z=32 (n=5 reaches floor y=5, air y=6)
    steps(g, 45, 36, 'north', 1, 5, 'polished_andesite', width=2)
    protect(g, 44, 0, 30, 47, 9, 37)
    # Stairwell railing on 2nd floor
    for z in range(32, 37):
        g.set(44, 6, z, 'iron_bars', 'core')
    g.fill(44, 6, 37, 46, 6, 37, 'iron_bars', 'core')

    # Second floor partitions (y=6..9):
    # Wall at x=41 separates Foreman Office (x=35..40, z=29..37) from Upper Hall (x=42..46, z=29..37)
    g.fill(41, 6, 29, 41, 9, 37, office_wall, 'wall')
    # Wall at z=28 separates South rooms (z=29..37) from Drafting & Quality Lab (z=17..27)
    g.fill(35, 6, 28, 46, 9, 28, office_wall, 'wall')
    # Wall at z=23 splits Drafting Room (x=35..46, z=24..27) from Records/Lab (x=35..43, z=17..22)
    g.fill(35, 6, 23, 43, 9, 23, office_wall, 'wall')
    # Second floor doorways:
    # 5. Foreman Office (x=35..40, z=29..37, 54 cells) -> ONE doorway from Upper Hall at x=41, z=31..32
    g.fill(41, 6, 31, 41, 7, 32, AIR)
    # Observation windows from Foreman Office looking west into Main Hall (at y=7..8, intact glass)
    for z in (29, 30, 31, 32):
        g.set(34, 7, z, 'glass_pane', 'glass')
        g.set(34, 8, z, 'glass_pane', 'glass')
    # Doorway from Upper Hall to Drafting Corridor (z=28, x=43..44)
    g.fill(43, 6, 28, 44, 7, 28, AIR)
    # 6. Quality / Records Lab (x=35..43, z=17..22, 54 cells) -> ONE doorway at z=23, x=38..39
    g.fill(38, 6, 23, 39, 7, 23, AIR)
    # Observation window from Quality Lab into Main Hall
    for z in (18, 19, 20):
        g.set(34, 7, z, 'glass_pane', 'glass')
        g.set(34, 8, z, 'glass_pane', 'glass')

    # Roof hatch ladder in Upper Hall (x=46, z=29 climbing up through y=10 roof to rooftop water tank!)
    g.set(46, 10, 29, AIR)
    for y in range(6, 11):
        g.set(46, y, 29, B('ladder', facing='west', waterlogged=False), 'core')
    protect(g, 45, 5, 28, 47, 11, 30)

    # ---- 7. Interior Furnishing (machines in rows, gantry crane, boilers, offices, tool rooms) ----
    # Main Production Hall: parallel rows of heavy machines, conveyors, workbenches & storage racks
    # Row 1 (north bay, z=15..16)
    _build_machine(g, 8, 15, 'press', 'south')
    _build_machine(g, 13, 15, 'lathe', 'south')
    _build_machine(g, 18, 15, 'press', 'south')
    _build_machine(g, 23, 15, 'furnace', 'south')
    _build_machine(g, 28, 15, 'lathe', 'south')
    # Central conveyor belt & inspection stations (x=7..28, z=19..20)
    for x in range(7, 29):
        g.furn(x, 1, 19, 'deepslate_bricks' if x % 4 == 0 else B('polished_deepslate_slab', type='top'))
        if x % 3 == 0:
            g.furn(x, 2, 19, B('iron_trapdoor', half='bottom', facing='south', open=False, powered=False))
    g.furn(7, 2, 19, B('hopper', facing='east', enabled=True))
    g.furn(28, 2, 19, B('barrel', facing='up', open=False))
    for x in (9, 15, 21, 26):
        g.furn(x, 1, 20, 'crafting_table')
        g.furn(x + 1, 1, 20, B('barrel', facing='south', open=False))
    # Row 2 (south bay, z=26..27)
    _build_machine(g, 8, 26, 'furnace', 'north')
    _build_machine(g, 13, 26, 'press', 'north')
    _build_machine(g, 18, 26, 'lathe', 'north')
    _build_machine(g, 23, 26, 'press', 'north')
    _build_machine(g, 28, 26, 'furnace', 'north')
    # Secondary roller conveyor & sorting tables along z=29 (leaving bay doors z=31..33 clear)
    for x in range(14, 18):
        g.furn(x, 1, 29, 'polished_deepslate')
        g.furn(x, 2, 29, B('iron_trapdoor', half='bottom', facing='north', open=False, powered=False))
    for x in range(25, 29):
        g.furn(x, 1, 29, B('barrel', facing='north', open=False))
        if x % 2 == 0:
            g.furn(x, 2, 29, B('barrel', facing='up', open=False))
    # North-wall supply racks & tool benches (z=13, flanking boiler door at x=14..16)
    for x in (6, 7, 8, 10, 11, 19, 20, 22, 23, 25, 26, 28, 29):
        g.furn(x, 1, 13, g.pick(B('barrel', facing='south', open=False), 'smithing_table', 'crafting_table', 'blast_furnace'))
        if x in (6, 7, 19, 20, 25, 26):
            g.furn(x, 2, 13, B('barrel', facing='south', open=False))
    # West wall workbenches & storage along x=5..6 (away from catwalk ladder at z=21)
    room(g, 'garage', 5, 1, 22, 7, 32)
    for z in (14, 15, 16, 18, 19):
        g.furn(5, 1, z, g.pick(B('barrel', facing='east', open=False), 'anvil', 'crafting_table', 'cauldron'))
    # East wall staging shelves along x=33 (between doorways z=19..20, 26..27, 31..32)
    for z in (14, 15, 16, 22, 23, 29):
        g.furn(33, 1, z, B('barrel', facing='west', open=False))
        g.furn(33, 2, z, B('barrel', facing='west', open=False))
    # Overhead steel gantry crane spanning hall at y=9..10 (x=16..18, z=13..33)
    for z in range(13, 34):
        g.set(16, 9, z, 'yellow_concrete', 'trim')
        g.set(18, 9, z, 'yellow_concrete', 'trim')
        if z % 3 == 0:
            g.set(17, 9, z, 'iron_bars', 'trim')
    g.fill(16, 8, 22, 18, 8, 24, 'deepslate_bricks', 'trim')
    for y in range(5, 8):
        g.set(17, y, 23, B('chain', axis='y'), 'trim')
    g.set(17, 4, 23, B('hopper', facing='down', enabled=True), 'trim')
    # Catwalk & access ladder on west wall (climbable perch!)
    g.fill(5, 7, 13, 6, 7, 20, B('iron_trapdoor', half='top', facing='east', open=False, powered=False), 'core')
    for z in range(13, 21):
        g.set(7, 8, z, 'iron_bars', 'trim')
    for y in range(1, 8):
        g.set(5, y, 21, B('ladder', facing='south', waterlogged=False), 'core')
    protect(g, 5, 0, 13, 7, 9, 21)

    # Boiler House (x=7..23, z=7..11): two large coal-fired boilers + coal bin + tools
    room(g, 'garage', 7, 1, 7, 12, 11)
    for bx in (8, 19):
        g.fill(bx, 1, 7, bx + 2, 4, 8, 'deepslate_bricks', 'furn')
        g.furn(bx + 1, 1, 8, B('blast_furnace', facing='south', lit=False))
        g.furn(bx + 1, 2, 8, B('blast_furnace', facing='south', lit=False))
        g.fill(bx, 5, 7, bx + 2, 5, 8, 'waxed_weathered_cut_copper', 'furn')
        g.furn(bx, 3, 9, B('lever', face='wall', facing='south', powered=False))
    g.fill(13, 1, 7, 16, 2, 7, 'coal_block', 'furn')
    g.furn(17, 1, 7, 'cauldron')

    # Ground-floor Office Wing rooms
    # Lobby (x=35..43, z=31..37) - reception desk, timeclock lockers, waiting benches, rug
    room(g, 'hall', 35, 1, 31, 43, 37)
    g.rug(39, 1, 33, 42, 36, 'gray')
    # Reception desk & security partition on west side of lobby (leaving z=31..32 hall doorway clear!)
    for z in (34, 35, 36):
        g.furn(36, 1, z, 'dark_oak_planks')
        g.furn(36, 2, z, 'iron_bars' if z == 35 else B('dark_oak_slab', type='bottom'))
    g.furn(35, 1, 36, 'crafting_table')
    g.furn(35, 1, 35, 'cartography_table')
    g.seat(35, 1, 34, 'east', 'dark_oak')
    # Locker / timeclock bank along north wall z=31 (west of Parts Crib door at x=43..44)
    for x in (37, 38, 39, 40):
        g.furn(x, 1, 31, B('barrel', facing='south', open=False))
        g.furn(x, 2, 31, B('barrel', facing='south', open=False))
    # Waiting bench & table along south wall z=37 (west of front doors at x=40..41)
    g.seat(37, 1, 37, 'north', 'dark_oak')
    g.seat(38, 1, 37, 'north', 'dark_oak')
    g.table(43, 1, 37)
    g.furn(43, 2, 37, B('lantern', hanging=False, waterlogged=False))
    g.sign(36, 2, 31, 'south', ['SHIFT BOARD', '06:00 - 14:00', '14:00 - 22:00', 'SAFETY FIRST'], 'spruce', 'white')

    # Tool Room 1 (x=35..40, z=24..29)
    room(g, 'storage', 35, 1, 24, 40, 29)
    g.furn(39, 1, 25, B('anvil', facing='west'))
    g.furn(39, 1, 28, 'smithing_table')
    g.furn(37, 1, 24, B('grindstone', face='floor', facing='south'))
    g.furn(36, 1, 24, 'crafting_table')

    # Parts Crib (x=42..46, z=24..29)
    room(g, 'storage', 42, 1, 24, 46, 29)
    for y in (1, 2):
        g.furn(46, y, 25, B('barrel', facing='west', open=False))
        g.furn(46, y, 27, B('barrel', facing='west', open=False))
    g.furn(42, 1, 25, 'stonecutter')
    g.furn(42, 1, 27, 'crafting_table')

    # Switchgear / Maintenance Room (x=35..43, z=17..22)
    room(g, 'garage', 35, 1, 17, 43, 22)
    for x in (37, 39, 41):
        g.fill(x, 1, 17, x, 3, 17, 'iron_block', 'furn')
        g.furn(x, 2, 18, B('lever', face='wall', facing='south', powered=(x == 39)))
    g.furn(42, 1, 21, B('anvil', facing='north'))
    g.furn(42, 1, 20, 'blast_furnace')

    # Second-floor Office Wing rooms
    # Foreman's Office (x=35..40, z=29..37)
    room(g, 'study', 35, 6, 29, 40, 37)
    g.furn(36, 6, 33, 'dark_oak_planks')
    g.furn(36, 6, 34, 'dark_oak_planks')
    g.furn(36, 7, 33, B('lantern', hanging=False, waterlogged=False))
    g.seat(37, 6, 33, 'west', 'dark_oak')
    g.books(36, 6, 37, 'north', 3, 3)

    # Upper Hall (x=42..46, z=29..37)
    room(g, 'hall', 42, 6, 29, 43, 36)
    g.furn(42, 6, 36, B('barrel', facing='north', open=False))
    g.seat(42, 6, 34, 'east', 'spruce')
    g.furn(42, 6, 30, 'crafting_table')

    # Drafting Corridor / Break Room (x=35..46, z=24..27)
    room(g, 'lounge', 35, 6, 24, 46, 27)
    g.table(37, 6, 25)
    g.table(38, 6, 25)
    g.seat(37, 6, 26, 'north', 'spruce')
    g.furn(45, 6, 25, 'smoker')

    # Quality & Records Lab (x=35..43, z=17..22)
    room(g, 'study', 35, 6, 17, 43, 22)
    g.books(37, 6, 17, 'south', 4, 3)
    g.furn(42, 6, 19, 'cartography_table')
    g.furn(42, 6, 20, 'loom')
    g.furn(36, 6, 21, 'cauldron')

    # ---- 8. Yard Props (trucks, dumpsters, security fence, trees, bushes, planters) ----
    # Delivery van backed toward dock bay 1, pickup truck near bay 2
    car(g, 11, 1, 49, 'north', 'van', 'white', 'rust')
    car(g, 21, 1, 49, 'north', 'pickup', 'tan', 'rust')
    # Industrial dumpsters
    dumpster(g, 2, 20, 'east')
    dumpster(g, 28, 7, 'south')
    # Security fence along north, west, and east lot edges with brick gate posts on south
    g.fence_line(2, 2, 50, 2, 'iron_bars')
    g.fence_line(2, 2, 2, 48, 'iron_bars')
    g.fence_line(50, 2, 50, 48, 'iron_bars')
    g.fence_line(2, 49, 6, 49, 'iron_bars')
    g.fence_line(26, 49, 36, 49, 'iron_bars')
    g.fence_line(45, 49, 50, 49, 'iron_bars')
    # Brick gate pillars flanking the truck gate and pedestrian walkway
    for gx in (6, 26, 36, 45):
        g.fill(gx, 1, 49, gx, 3, 49, 'deepslate_bricks', 'wall')
        g.set(gx, 4, 49, B('lantern', hanging=False, waterlogged=False), 'trim')
    # Planter benches & trees/bushes in yard verges
    for bx in (37, 44):
        g.set(bx, 1, 43, 'bricks', 'trim')
        g.set(bx, 2, 43, B('oak_leaves', persistent=True), 'trim')
    g.tree(49, 44)
    g.tree(49, 10)
    g.tree(2, 43)
    for tx, tz in ((46, 45), (48, 35), (35, 44), (49, 25), (2, 14)):
        g.bush(tx, tz)
    # Outdoor fuel oil storage tank & material pipe racks in north-east service yard
    # Concrete cradles at x=33, 39 (z=5..7) supporting horizontal steel tank
    for cx in (33, 39):
        g.fill(cx, 1, 5, cx, 1, 7, 'deepslate_bricks', 'trim')
    g.fill(32, 2, 5, 40, 3, 7, 'light_gray_concrete', 'trim')
    g.fill(32, 4, 6, 40, 4, 6, 'gray_concrete', 'trim')
    g.fill(32, 2, 6, 40, 3, 6, 'iron_block', 'trim')
    # Copper feed pipe running west from tank toward boiler house
    g.fill(25, 2, 6, 31, 2, 6, 'waxed_oxidized_cut_copper', 'trim')
    g.set(28, 1, 6, 'deepslate_brick_wall', 'trim')
    # Timber & steel pipe racks + barrel pallet on east side of north yard
    for x in range(43, 48):
        g.furn(x, 1, 5, B('stripped_spruce_log', axis='x'))
        g.furn(x, 1, 6, B('stripped_spruce_log', axis='x'))
        g.furn(x, 2, 5, B('stripped_spruce_log', axis='x'))
    for x, z in ((35, 9), (36, 9), (38, 9), (35, 10)):
        g.furn(x, 1, z, g.pick(B('barrel', facing='up', open=False), 'oak_planks'))

    # ---- 9. Rooms List & Finish ----
    rooms = [
        (5, 1, 13, 33, 33),    # Main Production Hall
        (7, 1, 7, 23, 11),     # Boiler House
        (35, 1, 31, 43, 37),   # Office Entry Lobby
        (35, 1, 24, 40, 29),   # Tool Room 1 (36 cells, 1 door)
        (42, 1, 24, 46, 29),   # Parts Crib (30 cells, 1 door)
        (35, 1, 17, 43, 22),   # Switchgear / Maintenance (54 cells, 1 door)
        (35, 6, 29, 40, 37),   # Foreman's Office (54 cells, 1 door)
        (42, 6, 29, 46, 36),   # Upper Hall
        (35, 6, 24, 46, 27),   # Drafting / Break Room
        (35, 6, 17, 43, 22),   # Quality & Records Lab (54 cells, 1 door)
    ]
    return finish(
        g,
        rooms,
        cond,
        (hx0, bz0, ox1, oz1),
        14,
        loot=('utility', 'utility', 'weapons', 'medical', 'food'),
    )
