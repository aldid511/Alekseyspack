"""Truck depot (53x53): 3-bay repair hall with sunken inspection pits, 2-storey dispatch office with driver rest room, diesel fuel island, block-built parked & wrecked trucks, and chain-link perimeter fence with gate."""
import math
from ruin import *


def _st(mat, f, half='bottom'):
    return B(mat + '_stairs', facing=f, half=half, shape='straight')


def _slab(mat, typ='bottom'):
    return B(mat + '_slab', type=typ)


def _draw_text(g, text, x0, y_top, z, fg, bg=None, role='wall'):
    """Draw FONT text facing south at z, returning total width used."""
    cx = x0
    for ch in text:
        if ch == ' ':
            if bg is not None:
                for r in range(5):
                    g.set(cx, y_top - r, z, bg, role)
                    g.set(cx + 1, y_top - r, z, bg, role)
            cx += 2
            continue
        rows = FONT[ch]
        w = len(rows[0])
        for r, row in enumerate(rows):
            for c, bit in enumerate(row):
                if bit == '1':
                    g.set(cx + c, y_top - r, z, fg, role)
                elif bg is not None:
                    g.set(cx + c, y_top - r, z, bg, role)
        if bg is not None:
            for r in range(5):
                g.set(cx + w, y_top - r, z, bg, role)
        cx += w + 1
    return cx - x0 - 1


def _text_width(text):
    w = 0
    for ch in text:
        w += 2 if ch == ' ' else len(FONT[ch][0]) + 1
    return max(0, w - 1)


def _build_semi_south(g, x0, y0, z_rear, cab_col, trailer_col, stripe_col='yellow_concrete', wrecked=False, open_rear=True):
    """Build a 4-wide x 16-long semi-truck facing south: trailer z_rear..z_rear+9, cab z_rear+10..z_rear+15."""
    x1 = x0 + 3
    zt0, zt1 = z_rear, z_rear + 9
    for z in (zt0 + 1, zt0 + 2, zt0 + 3):
        if not (wrecked and z == zt0 + 2):
            for x in (x0, x1):
                g.set(x, y0, z, 'black_concrete', 'furn')
                side = 'west' if x == x0 else 'east'
                nx = x + (-1 if x == x0 else 1)
                if g.empty(nx, y0, z):
                    g.set(nx, y0, z, B('stone_button', face='wall', facing=side, powered=False), 'trim')
        g.fill(x0 + 1, y0, z, x1 - 1, y0, z, 'deepslate_tiles', 'furn')
    for x in (x0, x1):
        g.set(x, y0, zt1 - 1, 'deepslate_brick_wall', 'furn')
    g.fill(x0, y0 + 1, zt0, x1, y0 + 1, zt1, 'spruce_planks', 'floor')
    for z in range(zt0, zt1 + 1):
        for x in (x0, x1):
            g.set(x, y0 + 1, z, 'polished_deepslate' if z % 2 else 'gray_concrete', 'furn')
    for z in range(zt0, zt1 + 1):
        for y in (y0 + 2, y0 + 3):
            for x in (x0, x1):
                if wrecked and (z in (zt0 + 4, zt0 + 5) and y == y0 + 3):
                    g.set(x, y, z, 'iron_bars' if x == x0 else AIR, 'trim')
                else:
                    blk = stripe_col if (y == y0 + 2 and z in (zt0 + 1, zt0 + 2, zt1 - 2, zt1 - 1)) else trailer_col
                    if wrecked and (x + y + z) % 5 == 0:
                        blk = g.pick('waxed_exposed_cut_copper', 'gray_concrete', 'terracotta')
                    g.set(x, y, z, blk, 'furn')
        if z == zt1:
            g.fill(x0 + 1, y0 + 2, z, x1 - 1, y0 + 3, z, trailer_col, 'furn')
        for x in range(x0, x1 + 1):
            if wrecked and z in (zt0 + 4, zt0 + 5) and x in (x0 + 1, x0 + 2):
                g.set(x, y0 + 4, z, _slab('waxed_exposed_cut_copper', 'bottom'), 'roof')
            else:
                g.set(x, y0 + 4, z, _slab('smooth_stone', 'bottom') if not wrecked else _slab('polished_andesite', 'bottom'), 'roof')
    g.furn(x0 + 1, y0 + 2, zt1 - 2, B('barrel', facing='up', open=False))
    g.furn(x0 + 2, y0 + 2, zt1 - 2, B('barrel', facing='north', open=True))
    g.furn(x0 + 1, y0 + 2, zt1 - 4, 'oak_planks')
    if open_rear:
        for y in (y0 + 2, y0 + 3):
            g.set(x0, y, zt0 - 1, B('iron_trapdoor', facing='west', half='bottom', open=True, powered=False), 'trim')
            g.set(x1, y, zt0 - 1, B('iron_trapdoor', facing='east', half='bottom', open=True, powered=False), 'trim')
    else:
        g.fill(x0 + 1, y0 + 2, zt0, x1 - 1, y0 + 3, zt0, 'light_gray_concrete', 'furn')
    g.set(x0, y0 + 1, zt0, 'red_concrete', 'furn')
    g.set(x1, y0 + 1, zt0, 'red_concrete', 'furn')

    # Tractor Cab (offset +2 east if wrecked/jackknifed)
    cx0 = x0 + (2 if wrecked else 0)
    cx1 = cx0 + 3
    zc0 = zt1 + 1
    zc1 = zc0 + 5
    g.fill(cx0 + 1, y0, zc0, cx1 - 1, y0, zc1 - 1, 'polished_deepslate', 'furn')
    for z in (zc0, zc1 - 1):
        for x in (cx0, cx1):
            if wrecked and z == zc1 - 1 and x == cx1:
                g.set(x, y0, z, 'cobblestone_slab', 'furn')
            else:
                g.set(x, y0, z, 'black_concrete', 'furn')
    for x in (cx0, cx1):
        g.set(x, y0, zc0 + 1, 'light_gray_concrete', 'furn')
        g.set(x, y0, zc0 + 2, 'light_gray_concrete', 'furn')
    body = lambda: g.pick('red_terracotta', 'gray_concrete', cab_col) if wrecked else cab_col
    for z in range(zc0 + 1, zc0 + 4):
        for x in range(cx0, cx1 + 1):
            g.set(x, y0 + 1, z, body(), 'furn')
            if z == zc0 + 1:
                g.set(x, y0 + 2, z, body(), 'furn')
                g.set(x, y0 + 3, z, body(), 'furn')
            elif z == zc0 + 2:
                if x in (cx0, cx1):
                    g.set(x, y0 + 2, z, 'glass_pane' if not wrecked else AIR, 'glass')
                    g.set(x, y0 + 3, z, body(), 'furn')
                else:
                    g.set(x, y0 + 3, z, _slab('polished_andesite', 'top'), 'roof')
            elif z == zc0 + 3:
                if x in (cx0, cx1):
                    g.set(x, y0 + 2, z, body(), 'furn')
                    g.set(x, y0 + 3, z, body(), 'furn')
                else:
                    g.set(x, y0 + 2, z, 'light_blue_stained_glass' if not wrecked else 'glass_pane', 'glass')
                    g.set(x, y0 + 3, z, _slab('smooth_stone', 'bottom'), 'roof')
    for x in range(cx0, cx1 + 1):
        g.set(x, y0 + 3, zc0 + 1, cab_col if not wrecked else 'red_terracotta', 'furn')
        g.set(x, y0 + 3, zc0 + 2, cab_col if not wrecked else 'gray_concrete', 'furn')
        if not wrecked:
            g.set(x, y0 + 4, zc0 + 1, _st('polished_andesite', 'north'), 'roof')
    for x in (cx0, cx1):
        g.set(x, y0 + 1, zc0, 'iron_bars', 'trim')
        g.set(x, y0 + 2, zc0, 'iron_bars', 'trim')
        g.set(x, y0 + 3, zc0, 'iron_bars', 'trim')
        if not wrecked:
            g.set(x, y0 + 4, zc0, B('chain', axis='y'), 'trim')
    for z in (zc0 + 4, zc0 + 5):
        for x in range(cx0, cx1 + 1):
            if z == zc0 + 4:
                g.set(x, y0 + 1, z, body() if not (wrecked and x == cx0 + 1) else 'blast_furnace', 'furn')
                g.set(x, y0 + 2, z, _slab('smooth_stone' if not wrecked else 'waxed_exposed_cut_copper', 'bottom'), 'furn')
            else:
                g.set(x, y0, z, _slab('polished_andesite', 'top'), 'furn')
                if x in (cx0, cx1):
                    g.set(x, y0 + 1, z, 'yellow_stained_glass' if not wrecked else 'gray_concrete', 'furn')
                else:
                    g.set(x, y0 + 1, z, 'iron_bars', 'trim')
    if wrecked:
        g.set(cx0 + 1, y0 + 2, zc0 + 4, B('iron_trapdoor', facing='south', half='bottom', open=True, powered=False), 'trim')
        g.set(cx0 + 2, y0 + 1, zc0 + 4, 'coal_block', 'furn')


def _build_box_truck_west(g, x_front, y0, z0, cab_col, box_col):
    """Build a 3-wide x 10-long box delivery truck facing west (x_front .. x_front + 9, z0 .. z0 + 2)."""
    z1 = z0 + 2
    for z in range(z0, z1 + 1):
        g.set(x_front, y0, z, _slab('polished_andesite', 'top'), 'furn')
        g.set(x_front, y0 + 1, z, 'iron_bars' if z == z0 + 1 else 'yellow_stained_glass', 'furn')
        g.set(x_front + 1, y0 + 1, z, cab_col, 'furn')
        g.set(x_front + 1, y0 + 2, z, 'light_blue_stained_glass' if z == z0 + 1 else cab_col, 'glass' if z == z0 + 1 else 'furn')
        g.set(x_front + 2, y0 + 1, z, cab_col, 'furn')
        g.set(x_front + 2, y0 + 2, z, cab_col if z == z0 + 1 else 'glass_pane', 'furn' if z == z0 + 1 else 'glass')
        g.set(x_front + 1, y0 + 3, z, _slab('smooth_stone', 'bottom'), 'roof')
        g.set(x_front + 2, y0 + 3, z, _slab('smooth_stone', 'bottom'), 'roof')
    for z in (z0, z1):
        g.set(x_front + 1, y0, z, 'black_concrete', 'furn')
        g.set(x_front + 7, y0, z, 'black_concrete', 'furn')
    g.fill(x_front + 2, y0, z0 + 1, x_front + 8, y0, z0 + 1, 'polished_deepslate', 'furn')
    g.fill(x_front + 3, y0 + 1, z0, x_front + 9, y0 + 1, z1, 'spruce_planks', 'floor')
    for x in range(x_front + 3, x_front + 10):
        for y in (y0 + 2, y0 + 3):
            for z in (z0, z1):
                blk = 'cyan_concrete' if (y == y0 + 2 and x in (x_front + 4, x_front + 5, x_front + 7, x_front + 8)) else box_col
                g.set(x, y, z, blk, 'furn')
        for z in range(z0, z1 + 1):
            g.set(x, y0 + 4, z, _slab('smooth_stone', 'bottom'), 'roof')
    g.fill(x_front + 3, y0 + 2, z0 + 1, x_front + 3, y0 + 3, z0 + 1, box_col, 'furn')
    g.set(x_front + 9, y0 + 3, z0 + 1, _slab('polished_andesite', 'top'), 'furn')
    g.furn(x_front + 5, y0 + 2, z0 + 1, B('barrel', facing='up', open=False))
    g.furn(x_front + 6, y0 + 2, z0 + 1, 'oak_planks')


def _build_bay_truck(g, x0, y_floor, z0):
    """Half-dismantled truck cab parked over Bay 1 inspection pit (4 wide: x0..x0+3, z0..z0+6, facing south)."""
    x1 = x0 + 3
    for z in (z0 + 1, z0 + 5):
        for x in (x0, x1):
            g.set(x, y_floor, z, 'black_concrete' if z == z0 + 1 else 'anvil', 'furn')
    for z in range(z0, z0 + 7):
        g.set(x0, y_floor + 1, z, 'polished_deepslate', 'furn')
        g.set(x1, y_floor + 1, z, 'polished_deepslate', 'furn')
    cab = 'orange_terracotta'
    for z in (z0 + 1, z0 + 2, z0 + 3):
        for x in range(x0, x1 + 1):
            if z == z0 + 2 and x in (x0 + 1, x0 + 2):
                continue
            g.set(x, y_floor + 1, z, cab, 'furn')
            if z == z0 + 1:
                g.set(x, y_floor + 2, z, cab, 'furn')
                g.set(x, y_floor + 3, z, cab, 'furn')
            elif z == z0 + 2:
                g.set(x, y_floor + 2, z, 'glass_pane' if x in (x0, x1) else AIR, 'glass')
                g.set(x, y_floor + 3, z, cab if x in (x0, x1) else _slab('smooth_stone', 'top'), 'furn')
            else:
                g.set(x, y_floor + 2, z, cab if x in (x0, x1) else 'light_blue_stained_glass', 'furn' if x in (x0, x1) else 'glass')
                g.set(x, y_floor + 3, z, cab if x in (x0, x1) else _slab('smooth_stone', 'bottom'), 'furn')
    g.set(x0 + 1, y_floor + 1, z0 + 4, 'blast_furnace', 'furn')
    g.set(x0 + 2, y_floor + 1, z0 + 4, 'observer', 'furn')
    g.set(x0 + 1, y_floor + 2, z0 + 5, B('iron_trapdoor', facing='north', half='top', open=True, powered=False), 'trim')
    g.set(x0 + 2, y_floor + 2, z0 + 5, B('iron_trapdoor', facing='north', half='top', open=True, powered=False), 'trim')
    for x in range(x0, x1 + 1):
        g.set(x, y_floor + 1, z0 + 6, 'iron_bars' if x in (x0 + 1, x0 + 2) else 'yellow_stained_glass', 'furn')


def _build_ground(g, seed):
    asphalt = mix(seed, 'gray_concrete', ('black_concrete', .22), ('andesite', .16), ('gravel', .08))
    apron = mix(seed + 1, 'light_gray_concrete', ('smooth_stone', .28), ('andesite', .12))
    verge = mix(seed + 2, 'grass_block', ('coarse_dirt', .28), ('gravel', .18))
    for x in range(53):
        for z in range(53):
            if z >= 50:
                g.set(x, 0, z, *sidewalk(g, x, z))
            elif x == 0 or x == 52 or z == 0:
                g.set(x, 0, z, verge(x, 0, z), 'ground')
            elif z == 49:
                if 18 <= x <= 30:
                    g.set(x, 0, z, apron(x, 0, z), 'ground')
                else:
                    g.set(x, 0, z, 'stone_bricks' if x % 2 else 'polished_andesite', 'ground')
            elif (4 <= x <= 35 and 26 <= z <= 30) or (33 <= x <= 48 and 29 <= z <= 45):
                g.set(x, 0, z, apron(x, 0, z), 'ground')
            else:
                g.set(x, 0, z, asphalt(x, 0, z), 'ground')
    # Concrete path from main gate to dispatch office front door
    for x in range(24, 43):
        for z in (31, 32):
            g.set(x, 0, z, 'smooth_stone' if (x + z) % 2 else 'polished_andesite', 'ground')
    # Dashed yellow lane markings from gate toward repair bays
    for z in range(33, 48, 3):
        g.set(24, 0, z, 'yellow_concrete', 'ground')
        g.set(24, 0, z + 1, 'yellow_concrete', 'ground')
    for x0, x1 in ((2, 4), (47, 50)):
        for x in range(x0, x1 + 1):
            for z in (47, 48):
                g.set(x, 0, z, B('grass_block', snowy=False), 'ground')


def _build_fence_and_gate(g):
    """Chain-link perimeter fence (x=1, x=51, z=1, z=49) with wide sliding south gate (x=18..30)."""
    def post(x, z):
        g.set(x, 1, z, 'deepslate_brick_wall', 'trim')
        g.set(x, 2, z, 'deepslate_brick_wall', 'trim')
        g.set(x, 3, z, 'iron_bars', 'trim')

    def panel(x, z):
        g.set(x, 1, z, 'iron_bars', 'trim')
        g.set(x, 2, z, 'iron_bars', 'trim')

    for x in range(1, 52):
        (post if (x - 1) % 5 == 0 else panel)(x, 1)
    for z in range(2, 50):
        (post if (z - 1) % 5 == 0 else panel)(1, z)
        (post if (z - 1) % 5 == 0 else panel)(51, z)
    for x in range(2, 51):
        if 18 <= x <= 30:
            continue
        if x in (17, 31):
            g.set(x, 1, 49, 'polished_deepslate', 'wall')
            g.set(x, 2, 49, 'yellow_concrete', 'wall')
            g.set(x, 3, 49, 'black_concrete', 'wall')
            g.set(x, 4, 49, 'polished_deepslate', 'wall')
            g.set(x, 5, 49, B('lantern', hanging=False, waterlogged=False), 'trim')
        else:
            (post if (x - 1) % 5 == 0 else panel)(x, 49)
    # Rolled-back sliding gate leaf on west side of entry (x=12..18, z=48)
    for x in range(12, 19):
        g.set(x, 1, 48, 'iron_bars', 'trim')
        g.set(x, 2, 48, 'iron_bars', 'trim')
        g.set(x, 3, 48, _slab('polished_deepslate', 'bottom'), 'trim')
    # Small security check-in booth beside east gate pillar (x=32..34, z=46..48)
    g.fill(32, 1, 46, 34, 3, 48, 'light_gray_concrete', 'wall')
    g.fill(33, 1, 47, 33, 2, 47, AIR)
    g.set(32, 2, 47, 'glass_pane', 'glass')
    g.set(33, 2, 48, 'glass_pane', 'glass')
    g.set(33, 1, 46, AIR); g.set(33, 2, 46, AIR)
    g.fill(31, 4, 45, 35, 4, 49, _slab('polished_deepslate', 'bottom'), 'roof')
    g.sign(31, 3, 48, 'west', ['GATE 1', 'CHECK IN', 'AT OFFICE', ''], 'spruce', 'yellow')


def _build_repair_hall(g, cond, seed):
    """Tall industrial 3-bay truck repair hall (x=4..35, z=4..26), floor y=1, pits y=0, roof y=10, parapet y=11..12."""
    x0, z0, x1, z1 = 4, 4, 35, 26
    wall = mix(seed + 10, 'light_gray_concrete', ('smooth_stone', .24), ('andesite', .16), ('gray_concrete', .08))
    base = mix(seed + 11, 'deepslate_bricks', ('polished_deepslate', .35), ('cracked_deepslate_bricks', .15))
    flr = mix(seed + 12, 'polished_andesite', ('smooth_stone', .3), ('stone', .15))

    g.fill(x0, 0, z0, x1, 0, z1, 'deepslate_tiles', 'floor')
    g.fill(x0, 1, z0, x1, 1, z1, flr, 'floor')
    for bx0, bx1 in ((6, 12), (16, 22), (26, 32)):
        for x in range(bx0, bx1 + 1):
            g.set(x, 1, z1 + 1, _slab('smooth_stone', 'bottom'), 'floor')

    # Exterior walls y=2..10, roof deck y=10, parapet y=11..12
    g.walls(x0, 2, z0, x1, 2, z1, base, 'wall')
    g.walls(x0, 3, z0, x1, 9, z1, wall, 'wall')
    g.walls(x0, 7, z0, x1, 7, z1, lambda x, y, z: 'yellow_concrete' if (x + z) % 2 else 'black_concrete', 'trim')
    g.walls(x0, 10, z0, x1, 10, z1, 'polished_deepslate', 'wall')
    g.fill(x0 + 1, 10, z0 + 1, x1 - 1, 10, z1 - 1, mix(seed + 13, 'gray_concrete', ('smooth_stone', .3), ('andesite', .2)), 'roof')
    g.walls(x0, 11, z0, x1, 11, z1, 'deepslate_bricks', 'wall')
    for x in range(x0, x1 + 1):
        for z in (z0, z1):
            g.set(x, 12, z, _slab('polished_andesite', 'bottom'), 'trim')
    for z in range(z0, z1 + 1):
        for x in (x0, x1):
            g.set(x, 12, z, _slab('polished_andesite', 'bottom'), 'trim')

    # --- Deep 1-block-proud relief on North (z=3), West (x=3), and South (z=27) up to y=12 ---
    # 1. Continuous base plinth (y=1..2), belt course (y=7), cornice (y=10..11) on North (z=3) and West (x=3)
    for x in range(x0 - 1, x1 + 1):
        g.set(x, 1, z0 - 1, 'deepslate_bricks', 'wall')
        g.set(x, 2, z0 - 1, _st('deepslate_brick', 'south'), 'trim')
        g.set(x, 7, z0 - 1, _slab('polished_andesite', 'bottom'), 'trim')
        g.set(x, 10, z0 - 1, _st('polished_andesite', 'south', 'top'), 'trim')
        g.set(x, 11, z0 - 1, _slab('deepslate_brick', 'bottom'), 'trim')
    for z in range(z0, z1 + 2):
        g.set(x0 - 1, 1, z, 'deepslate_bricks', 'wall')
        g.set(x0 - 1, 2, z, _st('deepslate_brick', 'east'), 'trim')
        g.set(x0 - 1, 7, z, _slab('polished_andesite', 'bottom'), 'trim')
        g.set(x0 - 1, 10, z, _st('polished_andesite', 'east', 'top'), 'trim')
        g.set(x0 - 1, 11, z, _slab('deepslate_brick', 'bottom'), 'trim')
    # 2. Proud full-height piers every 4-5 blocks on North (z=3), West (x=3), and South (z=27)
    for x in (4, 8, 12, 16, 20, 24, 28, 32, 35):
        g.fill(x, 1, z0 - 1, x, 11, z0 - 1, 'gray_concrete', 'wall')
        g.fill(x, 1, z0 - 1, x, 2, z0 - 1, 'polished_deepslate', 'wall')
        g.set(x, 7, z0 - 1, 'yellow_concrete', 'trim')
        g.set(x, 12, z0 - 1, _slab('polished_andesite', 'bottom'), 'trim')
    for z in (4, 8, 12, 16, 20, 24, 26):
        g.fill(x0 - 1, 1, z, x0 - 1, 11, z, 'gray_concrete', 'wall')
        g.fill(x0 - 1, 1, z, x0 - 1, 2, z, 'polished_deepslate', 'wall')
        g.set(x0 - 1, 7, z, 'yellow_concrete', 'trim')
        g.set(x0 - 1, 12, z, _slab('polished_andesite', 'bottom'), 'trim')
    for x in (4, 5, 13, 14, 15, 23, 24, 25, 33, 34):
        if x in (4, 14, 24, 34):
            g.fill(x, 1, z1 + 1, x, 11, z1 + 1, 'polished_deepslate' if x in (4, 34) else 'gray_concrete', 'wall')
            g.set(x, 2, z1 + 1, 'yellow_concrete', 'trim')
            g.set(x, 7, z1 + 1, 'yellow_concrete', 'trim')
            g.set(x, 12, z1 + 1, _slab('polished_andesite', 'bottom'), 'trim')
        else:
            g.set(x, 1, z1 + 1, 'yellow_concrete', 'trim')
            g.set(x, 2, z1 + 1, 'black_concrete', 'trim')
            g.fill(x, 7, z1 + 1, x, 10, z1 + 1, 'deepslate_bricks', 'wall')
    # Proud bay drip canopy (z=27..28) & full south cornice (y=10..11, z=27)
    for x in range(x0, x1):
        if g.empty(x, 7, z1 + 1):
            g.set(x, 7, z1 + 1, _slab('deepslate_brick', 'top'), 'trim')
        if g.empty(x, 10, z1 + 1):
            g.set(x, 10, z1 + 1, _st('polished_andesite', 'north', 'top'), 'trim')
        if g.empty(x, 11, z1 + 1):
            g.set(x, 11, z1 + 1, _slab('deepslate_brick', 'bottom'), 'trim')
        if 6 <= x <= 12 or 16 <= x <= 22 or 26 <= x <= 32:
            g.set(x, 7, z1 + 2, _slab('polished_deepslate', 'bottom'), 'trim')

    # Three wide open repair bays along south facade (z=26)
    for i, (bx0, bx1) in enumerate(((6, 12), (16, 22), (26, 32))):
        g.fill(bx0, 2, z1, bx1, 6, z1, AIR)
        for x in range(bx0, bx1 + 1):
            g.set(x, 6, z1, _slab('polished_andesite', 'top'), 'trim')
            if i == 1:
                g.set(x, 5, z1, B('iron_trapdoor', half='top', facing='south', open=False, powered=False) if x % 2 else _slab('smooth_stone', 'top'), 'trim')
        g.sign((bx0 + bx1) // 2, 8, z1 + 1, 'south', ['', f'BAY {i + 1}', 'HEIGHT 4M', ''], 'spruce', 'yellow')

    # Roller doors left half down (bay 1) and nearly down (bay 3), with a red and white drip bar in front of every bay
    for bx0, bx1, low in ((6, 12, 5), (26, 32, 4)):
        for x in range(bx0, bx1 + 1):
            for y in range(low, 7):
                g.set(x, y, z1, 'light_gray_concrete' if y % 2 else 'iron_block', 'trim')
    for bx0, bx1 in ((6, 12), (16, 22), (26, 32)):
        for x in range(bx0, bx1 + 1):
            g.set(x, 7, z1 + 2, 'red_concrete' if x % 2 else 'white_concrete', 'trim')

    # Three sunken inspection pits (y=0 pit floor, y=1 open channel, stairs at north end)
    for px0 in (8, 18, 28):
        px1 = px0 + 1
        pz0, pz1 = 14, 22
        g.fill(px0, 1, pz0, px1, 1, pz1, AIR)
        g.fill(px0, 0, pz0, px1, 0, pz1, 'polished_deepslate', 'floor')
        g.set(px0, 0, pz0 + 4, B('iron_trapdoor', half='bottom', facing='north', open=False, powered=False), 'floor')
        g.set(px1, 0, pz0 + 2, 'sea_lantern', 'core')
        g.set(px0, 0, pz0 + 6, 'sea_lantern', 'core')
        g.set(px0, 1, pz0, _st('stone_brick', 'north'), 'floor')
        g.set(px1, 1, pz0, _st('stone_brick', 'north'), 'floor')
        for z in range(pz0, pz1 + 1):
            g.set(px0 - 1, 1, z, 'yellow_concrete' if z % 2 == 0 else 'polished_andesite', 'floor')
            g.set(px1 + 1, 1, z, 'yellow_concrete' if z % 2 == 0 else 'polished_andesite', 'floor')

    # TWO tiers of factory windows on West (x=4) and North (z=4) with proud sills & lintel hoods!
    for z in (5, 9, 13, 17, 21):
        g.window(x0, 4, z, 2, 2, 'west', g.pick('ok', 'broken', 'bars'), sill='polished_andesite_stairs', head='deepslate_brick_slab')
        g.window(x0, 8, z, 2, 1, 'west', g.pick('ok', 'broken', 'bars'), sill='polished_andesite_stairs', head='deepslate_brick_slab')
        for dz in (0, 1):
            g.set(x0 - 1, 3, z + dz, _st('polished_andesite', 'east', 'top'), 'trim')
            g.set(x0 - 1, 6, z + dz, _slab('deepslate_brick', 'bottom'), 'trim')
            g.set(x0 - 1, 9, z + dz, _slab('deepslate_brick', 'bottom'), 'trim')
    for x in (5, 9, 13, 17, 21, 25, 29, 33):
        w = 2
        g.window(x, 4, z0, w, 2, 'north', g.pick('ok', 'broken', 'bars'), sill='polished_andesite_stairs', head='deepslate_brick_slab')
        g.window(x, 8, z0, w, 1, 'north', g.pick('ok', 'broken', 'bars'), sill='polished_andesite_stairs', head='deepslate_brick_slab')
        for dx in range(w):
            g.set(x + dx, 3, z0 - 1, _st('polished_andesite', 'south', 'top'), 'trim')
            g.set(x + dx, 6, z0 - 1, _slab('deepslate_brick', 'bottom'), 'trim')
            g.set(x + dx, 9, z0 - 1, _slab('deepslate_brick', 'bottom'), 'trim')

    # Raised Clerestory Monitor on repair hall roof (y=11..13) + roof equipment
    mx0, mz0, mx1, mz1 = 9, 11, 30, 18
    g.fill(mx0 + 1, 10, mz0 + 1, mx1 - 1, 10, mz1 - 1, AIR)
    g.walls(mx0, 11, mz0, mx1, 12, mz1, 'deepslate_bricks', 'wall')
    for x in range(mx0 + 2, mx1 - 1, 3):
        g.window(x, 11, mz0, 2, 1, 'north', g.pick('ok', 'broken'))
        g.window(x, 11, mz1, 2, 1, 'south', g.pick('ok', 'broken'))
    g.fill(mx0, 13, mz0, mx1, 13, mz1, _slab('waxed_oxidized_cut_copper', 'bottom'), 'roof')
    for sx in (6, 16, 26):
        g.set(sx, 11, 6, 'gray_concrete', 'trim')
        g.set(sx, 12, 6, 'iron_bars', 'trim')
        g.set(sx, 13, 6, _slab('polished_andesite', 'bottom'), 'trim')
    g.fill(5, 11, 20, 7, 12, 22, 'light_gray_concrete', 'trim')
    for x in range(5, 8):
        for z in range(20, 23):
            g.set(x, 13, z, B('iron_trapdoor', half='bottom', facing='north', open=False, powered=False), 'trim')
    for x in range(8, 16):
        g.set(x, 11, 21, _slab('polished_andesite', 'bottom'), 'trim')

    # Big Front Signboard on south parapet (z=26..27, proud + solid rear backing): "DEPOT"
    sign_txt = 'DEPOT'
    sw = _text_width(sign_txt)
    sx0 = (x0 + x1 - sw) // 2
    g.fill(sx0 - 2, 11, z1, sx0 + sw + 2, 16, z1, 'deepslate_bricks', 'wall')
    g.fill(sx0 - 2, 11, z1 + 1, sx0 + sw + 2, 17, z1 + 1, 'polished_deepslate', 'wall')
    _draw_text(g, sign_txt, sx0, 16, z1 + 1, 'yellow_concrete', 'black_concrete', 'wall')
    for x in range(sx0 - 2, sx0 + sw + 3):
        g.set(x, 17, z1 + 1, _slab('polished_andesite', 'bottom'), 'trim')
        g.set(x, 17, z1, _slab('polished_andesite', 'bottom'), 'trim')
        if x in (sx0 - 1, sx0 + sw // 2, sx0 + sw + 1):
            g.set(x, 17, z1 + 2, B('lantern', hanging=True, waterlogged=False), 'trim')

    # Overhead gantry crane beam inside hall at y=9
    for x in range(x0 + 1, x1):
        g.set(x, 9, 17, 'yellow_concrete', 'trim')
        g.set(x, 9, 18, 'black_concrete', 'trim')
    for y in (5, 6, 7, 8):
        g.set(9, y, 17, B('chain', axis='y'), 'trim')
    g.set(9, 4, 17, B('grindstone', face='ceiling', facing='south'), 'trim')

    # Two closed-off Side Rooms in back corners of repair hall (blocked-room eligible!)
    # Side Room A: Tool Crib (x=5..10, z=5..9, 30 cells, 1 door at z=10, x=7..8)
    g.fill(11, 2, 5, 11, 5, 10, 'stone_bricks', 'wall')
    g.fill(5, 2, 10, 11, 5, 10, 'stone_bricks', 'wall')
    g.fill(5, 6, 5, 11, 6, 10, 'polished_andesite', 'floor')
    g.fill(7, 2, 10, 8, 3, 10, AIR)
    room(g, 'storage', 5, 2, 5, 10, 9)
    g.furn(5, 2, 5, 'anvil')
    g.furn(10, 2, 5, 'crafting_table')
    g.furn(10, 2, 6, 'smithing_table')

    # Side Room B: Compressor & Oil Room (x=29..34, z=5..9, 30 cells, 1 door at z=10, x=31)
    g.fill(28, 2, 5, 28, 5, 10, 'stone_bricks', 'wall')
    g.fill(28, 2, 10, 34, 5, 10, 'stone_bricks', 'wall')
    g.fill(28, 6, 5, 34, 6, 10, 'polished_andesite', 'floor')
    g.fill(31, 2, 10, 31, 3, 10, AIR)
    room(g, 'garage', 29, 2, 5, 34, 9)
    g.furn(33, 2, 5, B('blast_furnace', facing='south'))
    g.furn(34, 2, 5, 'cauldron')
    g.furn(34, 2, 6, B('barrel', facing='west', open=False))

    # --- Rich Repair Hall Workshop Furnishings ---
    # North central mechanic workshop (x=12..27, z=5..10)
    room(g, 'garage', 12, 2, 5, 27, 9)
    for x in (13, 14, 15, 23, 24, 25):
        g.furn(x, 2, 5, g.pick('crafting_table', B('barrel', facing='south', open=False), 'smithing_table', B('blast_furnace', facing='south')))
        if x in (13, 25):
            g.furn(x, 3, 5, B('barrel', facing='south', open=False))
    for x in (17, 18, 20, 21):
        g.furn(x, 2, 5, 'black_concrete')
        g.furn(x, 3, 5, 'black_concrete')
    g.furn(16, 2, 5, B('anvil', facing='east'))
    g.furn(22, 2, 5, B('grindstone', face='floor', facing='south'))

    # Two full 2-wide mechanic service islands between Bays 1/2 (x=13..14) and Bays 2/3 (x=23..24), leaving 3+ wide lanes around all 3 pits!
    for ix in (13, 23):
        for z in (12, 13, 14, 16, 17, 18, 20, 21, 22):
            g.furn(ix, 2, z, g.pick('red_concrete', 'crafting_table', B('barrel', facing='up', open=False), 'smithing_table'))
            g.furn(ix + 1, 2, z, g.pick(B('barrel', facing='east', open=False), 'cauldron', 'black_concrete', 'anvil'))
            if z in (12, 16, 20):
                g.furn(ix, 3, z, B('iron_trapdoor', half='bottom', facing='north', open=False, powered=False))
                g.furn(ix + 1, 3, z, B('barrel', facing='up', open=False))
            elif z in (13, 21):
                g.furn(ix, 3, z, 'observer')
        g.furn(ix, 2, 15, B('blast_furnace', facing='west'))
        g.furn(ix + 1, 2, 15, B('grindstone', face='floor', facing='east'))
        g.furn(ix, 2, 19, 'black_concrete'); g.furn(ix, 3, 19, 'black_concrete')
        g.furn(ix + 1, 2, 19, 'black_concrete')

    # Back-of-bay diagnostic & parts stations along z=11..12 (keeping doorways at x=7..8 and x=31 wide open!)
    for x in (16, 17, 19, 20, 21, 26, 27, 29):
        g.furn(x, 2, 11, g.pick(B('barrel', facing='south', open=False), 'crafting_table', 'red_concrete', 'cauldron'))
        if x in (16, 21, 26):
            g.furn(x, 3, 11, B('barrel', facing='south', open=False))

    # West interior wall (x=5, z=12..24): shelving, spare tires, air compressor, tool cabinets
    for z in (12, 13, 14, 16, 17, 19, 20, 21, 23, 24):
        g.furn(5, 2, z, g.pick(B('barrel', facing='east', open=False), 'red_concrete', 'crafting_table', 'black_concrete'))
        if z in (12, 13, 19, 20, 23):
            g.furn(5, 3, z, B('barrel', facing='east', open=False) if z < 15 else 'black_concrete')
    g.furn(5, 2, 15, B('blast_furnace', facing='east'))
    g.furn(5, 2, 18, B('grindstone', face='floor', facing='east'))

    # East interior wall (x=34, z=11..18 — leaving z=19..25 clear for dispatch doorway at z=21..22!)
    for z in (11, 12, 13, 15, 16, 17, 18):
        g.furn(34, 2, z, g.pick(B('barrel', facing='west', open=False), 'crafting_table', 'cauldron', 'red_concrete'))
        if z in (11, 12, 16, 17):
            g.furn(34, 3, z, B('barrel', facing='west', open=False))
    g.furn(34, 2, 14, 'anvil')

    # Steel ladder up to catwalk on top of Tool Crib (x=12, z=6)
    for y in range(2, 7):
        g.set(12, y, 6, B('ladder', facing='east'), 'core')
    protect(g, 11, 1, 5, 13, 7, 7)
    for x in range(5, 12):
        g.set(x, 7, 10, 'iron_bars', 'trim')
    for z in range(5, 10):
        g.set(11, 7, z, 'iron_bars', 'trim')
    g.furn(6, 7, 6, B('barrel', facing='south', open=False))
    g.furn(7, 7, 6, B('barrel', facing='up', open=True))

    # Half-dismantled cab-over truck over Bay 1 pit (z=15..21)
    _build_bay_truck(g, 7, 2, 15)


def _build_dispatch_office(g, cond, seed):
    """2-storey brick dispatch office & driver rest wing (x=35..48, z=11..26) with projecting front entrance bay (x=37..46, z=26..29)."""
    x0, z0, x1, z1 = 35, 11, 48, 26
    brick = mix(seed + 20, 'bricks', ('terracotta', .22), ('granite', .14), ('mud_bricks', .08))
    base = mix(seed + 21, 'stone_bricks', ('andesite', .22), ('cracked_stone_bricks', .12))
    iw = mix(seed + 22, 'white_terracotta', ('calcite', .18))

    # Main dispatch wing footprint (x=35..48, z=11..26)
    g.fill(x0, 0, z0, x1, 0, z1, 'stone_bricks', 'floor')
    g.fill(x0, 1, z0, x1, 1, z1, lambda x, y, z: 'polished_diorite' if (x + z) % 2 else 'polished_andesite', 'floor')
    g.walls(x0, 2, z0, x1, 2, z1, base, 'wall')
    g.walls(x0, 3, z0, x1, 5, z1, brick, 'wall')
    g.fill(x0, 6, z0, x1, 6, z1, 'spruce_planks', 'floor')
    g.walls(x0, 6, z0, x1, 6, z1, 'smooth_stone', 'wall')
    g.walls(x0, 7, z0, x1, 10, z1, brick, 'wall')
    g.fill(x0, 11, z0, x1, 11, z1, mix(seed + 23, 'smooth_stone', ('andesite', .25), ('gray_concrete', .15)), 'roof')
    g.walls(x0, 11, z0, x1, 11, z1, 'polished_andesite', 'wall')
    g.walls(x0, 12, z0, x1, 12, z1, brick, 'wall')
    for x in range(x0, x1 + 1):
        for z in (z0, z1):
            g.set(x, 13, z, _slab('smooth_stone', 'bottom'), 'trim')
    for z in range(z0, z1 + 1):
        for x in (x0, x1):
            g.set(x, 13, z, _slab('smooth_stone', 'bottom'), 'trim')

    # Projecting 2-storey South Entrance & Control Bay (x=37..46, z=26..29) — adds strong L/T front depth!
    bx0, bz0, bx1, bz1 = 37, 26, 46, 29
    g.fill(bx0, 0, bz0, bx1, 0, bz1, 'stone_bricks', 'floor')
    g.fill(bx0, 1, bz0, bx1, 1, bz1, lambda x, y, z: 'polished_diorite' if (x + z) % 2 else 'polished_andesite', 'floor')
    g.walls(bx0, 2, bz0, bx1, 2, bz1, base, 'wall')
    g.walls(bx0, 3, bz0, bx1, 5, bz1, brick, 'wall')
    g.fill(bx0, 6, bz0, bx1, 6, bz1, 'spruce_planks', 'floor')
    g.walls(bx0, 6, bz0, bx1, 6, bz1, 'smooth_stone', 'wall')
    g.walls(bx0, 7, bz0, bx1, 10, bz1, brick, 'wall')
    g.fill(bx0, 11, bz0, bx1, 11, bz1, 'smooth_stone', 'roof')
    g.walls(bx0, 11, bz0, bx1, 11, bz1, 'polished_andesite', 'wall')
    g.walls(bx0, 12, bz0, bx1, 12, bz1, brick, 'wall')
    for x in range(bx0, bx1 + 1):
        g.set(x, 13, bz1, _slab('smooth_stone', 'bottom'), 'trim')
    for z in range(bz0, bz1 + 1):
        for x in (bx0, bx1):
            g.set(x, 13, z, _slab('smooth_stone', 'bottom'), 'trim')
    # Open the interior between main lobby and projecting bay on both floors
    g.fill(bx0 + 1, 2, bz0, bx1 - 1, 5, bz0, AIR)
    g.fill(bx0 + 1, 7, bz0, bx1 - 1, 10, bz0, AIR)

    # --- Deep 1-block-proud relief on East (x=49), North (z=10), and South (z=27 & z=30) ---
    for z in range(z0, z1 + 1):
        g.set(x1 + 1, 1, z, 'deepslate_bricks', 'wall')
        g.set(x1 + 1, 2, z, _st('stone_brick', 'west'), 'trim')
        g.set(x1 + 1, 6, z, _slab('smooth_stone', 'bottom'), 'trim')
        g.set(x1 + 1, 11, z, _st('stone_brick', 'west', 'top'), 'trim')
    for x in range(x0, x1 + 1):
        g.set(x, 1, z0 - 1, 'deepslate_bricks', 'wall')
        g.set(x, 2, z0 - 1, _st('stone_brick', 'south'), 'trim')
        g.set(x, 6, z0 - 1, _slab('smooth_stone', 'bottom'), 'trim')
        g.set(x, 11, z0 - 1, _st('stone_brick', 'south', 'top'), 'trim')
    for x in range(bx0, bx1 + 1):
        if not (40 <= x <= 43):
            g.set(x, 1, bz1 + 1, 'deepslate_bricks', 'wall')
            g.set(x, 2, bz1 + 1, _st('stone_brick', 'north'), 'trim')
        g.set(x, 6, bz1 + 1, _slab('smooth_stone', 'bottom'), 'trim')
        g.set(x, 11, bz1 + 1, _st('stone_brick', 'north', 'top'), 'trim')
    # Proud pilasters every 4 blocks
    for z in (11, 15, 19, 23, 26):
        g.fill(x1 + 1, 1, z, x1 + 1, 12, z, 'polished_andesite', 'wall')
        g.fill(x1 + 1, 1, z, x1 + 1, 2, z, 'deepslate_bricks', 'wall')
        g.set(x1 + 1, 6, z, 'smooth_stone', 'wall')
        g.set(x1 + 1, 13, z, _slab('smooth_stone', 'bottom'), 'trim')
    for x in (35, 39, 43, 48):
        g.fill(x, 1, z0 - 1, x, 12, z0 - 1, 'polished_andesite', 'wall')
        g.fill(x, 1, z0 - 1, x, 2, z0 - 1, 'deepslate_bricks', 'wall')
        g.set(x, 6, z0 - 1, 'smooth_stone', 'wall')
        g.set(x, 13, z0 - 1, _slab('smooth_stone', 'bottom'), 'trim')
    for x in (bx0, bx1):
        g.fill(x, 1, bz1 + 1, x, 12, bz1 + 1, 'polished_andesite', 'wall')
        g.fill(x, 1, bz1 + 1, x, 2, bz1 + 1, 'deepslate_bricks', 'wall')
        g.set(x, 6, bz1 + 1, 'smooth_stone', 'wall')
        g.set(x, 13, bz1 + 1, _slab('smooth_stone', 'bottom'), 'trim')

    # Framed South Entrance Porch on the projecting bay (z=29, x=41..42)
    g.fill(41, 2, bz1, 42, 3, bz1, AIR)
    g.door(41, 2, bz1, 'north', 'dark_oak', 'left', open=True)
    g.door(42, 2, bz1, 'north', 'dark_oak', 'right', open=False)
    for x in range(40, 44):
        g.set(x, 1, bz1 + 1, 'polished_andesite', 'floor')
        g.set(x, 1, bz1 + 2, _st('stone_brick', 'north'), 'floor')
        g.set(x, 5, bz1 + 1, _slab('polished_deepslate', 'top'), 'trim')
        g.set(x, 5, bz1 + 2, 'yellow_concrete' if x % 2 else 'black_concrete', 'trim')
    for x in (40, 43):
        g.fill(x, 2, bz1 + 2, x, 4, bz1 + 2, 'iron_bars', 'trim')
    g.set(41, 4, bz1 + 1, B('lantern', hanging=True, waterlogged=False), 'trim')
    g.sign(39, 4, bz1 + 1, 'south', ['', 'DISPATCH', 'DRIVERS IN', ''], 'dark_oak', 'white')

    # Windows on all exposed faces with proud exterior sills & lintel hoods
    for x in (38, 44):
        g.window(x, 3, bz1, 2, 2, 'south', g.pick('ok', 'broken'), sill='stone_brick_stairs', head='smooth_stone_slab')
    for x, w in ((38, 2), (41, 2), (44, 2)):
        g.window(x, 8, bz1, w, 2, 'south', g.pick('ok', 'broken'), sill='stone_brick_stairs', head='smooth_stone_slab')
        for dx in range(w):
            g.set(x + dx, 7, bz1 + 1, _st('stone_brick', 'north', 'top'), 'trim')
            g.set(x + dx, 10, bz1 + 1, _slab('smooth_stone', 'bottom'), 'trim')
    for z in (12, 16, 20, 24):
        g.window(x1, 3, z, 2, 2, 'east', g.pick('ok', 'broken', 'boarded'), sill='stone_brick_stairs', head='smooth_stone_slab')
        g.window(x1, 8, z, 2, 2, 'east', g.pick('ok', 'broken'), sill='stone_brick_stairs', head='smooth_stone_slab')
        for dz in (0, 1):
            g.set(x1 + 1, 7, z + dz, _st('stone_brick', 'west', 'top'), 'trim')
            g.set(x1 + 1, 10, z + dz, _slab('smooth_stone', 'bottom'), 'trim')
    for x in (36, 44):
        g.window(x, 3, z0, 2, 2, 'north', g.pick('ok', 'broken'), sill='stone_brick_stairs', head='smooth_stone_slab')
        g.window(x, 8, z0, 2, 2, 'north', g.pick('ok', 'broken'), sill='stone_brick_stairs', head='smooth_stone_slab')
        for dx in (0, 1):
            g.set(x + dx, 7, z0 - 1, _st('stone_brick', 'south', 'top'), 'trim')
            g.set(x + dx, 10, z0 - 1, _slab('smooth_stone', 'bottom'), 'trim')
    g.window(bx0, 3, 27, 2, 2, 'west', g.pick('ok', 'broken'), sill='stone_brick_stairs', head='smooth_stone_slab')
    g.window(bx0, 8, 27, 2, 2, 'west', g.pick('ok', 'broken'), sill='stone_brick_stairs', head='smooth_stone_slab')
    g.window(bx1, 3, 27, 2, 2, 'east', g.pick('ok', 'broken'), sill='stone_brick_stairs', head='smooth_stone_slab')
    g.window(bx1, 8, 27, 2, 2, 'east', g.pick('ok', 'broken'), sill='stone_brick_stairs', head='smooth_stone_slab')

    # Interior doorway connecting Dispatch Lobby straight into Repair Hall (x=35, z=21..22)
    g.fill(x0, 2, 21, x0, 3, 22, AIR)
    # 2nd-floor doorway out onto Repair Hall roof (x=35, z=16, stepping up to y=10 roof via slab/stairs)
    g.fill(x0, 7, 16, x0, 8, 16, AIR)
    g.door(x0, 7, 16, 'west', 'spruce', open=True)
    g.set(x0 - 1, 10, 16, _slab('polished_andesite', 'bottom'), 'floor')
    g.set(x0 - 1, 8, 16, _st('stone_brick', 'west'), 'floor')
    g.set(x0 - 1, 9, 16, _st('stone_brick', 'west'), 'floor')

    # Interior partitions (both floors): south lobby z=20..28, north rooms z=12..18
    for y_lo, y_hi in ((2, 5), (7, 10)):
        g.fill(36, y_lo, 19, 47, y_hi, 19, iw, 'wall')
        g.fill(42, y_lo, 12, 42, y_hi, 18, iw, 'wall')
        g.fill(38, y_lo, 19, 39, y_lo + 1, 19, AIR)  # West side room doorway (2 wide)
        g.fill(45, y_lo, 19, 45, y_lo + 1, 19, AIR)  # East side room doorway (1 wide)

    # Stairs along East wall of lobby (x=46..47, z=25 -> north, y=2..6)
    steps(g, 46, 25, 'north', 2, 5, 'stone_brick', width=2)
    protect(g, 45, 1, 20, 48, 9, 26)
    for z in range(21, 26):
        g.set(45, 7, z, 'iron_bars', 'core')

    # Ground Floor Furnishings
    for x in range(38, 42):
        g.counter(x, 2, 24, 'south', 'c' if x != 40 else 'd')
    g.furn(39, 3, 24, B('lectern', facing='south', has_book=True))
    g.seat(38, 2, 23, 'south', 'spruce')
    g.seat(40, 2, 23, 'south', 'spruce')
    for z in (26, 27):
        g.seat(38, 2, z, 'east', 'dark_oak')
    g.furn(45, 2, 28, 'quartz_block')
    g.furn(45, 3, 28, 'light_blue_stained_glass')
    g.rug(39, 2, 25, 44, 27, 'gray')
    # Drivers' lockers and dispatch files along the north wall, a parts shelf and waiting bench on the west side
    for x in (40, 41, 42, 43):
        g.furn(x, 2, 20, B('barrel', facing='south', open=False) if x % 2 else 'cartography_table')
        g.furn(x, 3, 20, B('barrel', facing='south', open=x == 43))
    g.furn(36, 2, 20, 'composter'); g.furn(36, 3, 20, B('lantern', hanging=False, waterlogged=False))
    for z in (23, 24, 25):
        g.seat(36, 2, z, 'east', 'spruce')
    g.table(44, 2, 22)
    g.seat(43, 2, 22, 'east', 'spruce')
    room(g, 'lounge', 38, 2, 25, 45, 28)

    # Side Room C: Driver Rest Room (36..41, z=12..18, 6x7 = 42 cells)
    room(g, 'bedroom', 36, 2, 12, 41, 18)
    g.furn(36, 2, 12, 'red_wool'); g.furn(36, 2, 13, 'white_wool')
    g.furn(36, 4, 12, _slab('spruce', 'bottom')); g.furn(36, 4, 13, _slab('spruce', 'bottom'))
    g.furn(41, 2, 12, B('smoker', facing='west'))
    g.furn(41, 2, 13, 'cauldron')
    g.furn(41, 2, 14, B('barrel', facing='west', open=False))
    g.table(39, 2, 15)
    g.seat(38, 2, 15, 'east', 'spruce')
    g.seat(40, 2, 15, 'west', 'spruce')

    # Side Room D: Driver Washroom & Lockers (43..47, z=12..18, 5x7 = 35 cells)
    room(g, 'bath', 43, 2, 12, 47, 18)
    for z in (12, 13, 14):
        g.furn(47, 2, z, 'cauldron')
    for z in (15, 16):
        g.furn(43, 2, z, B('barrel', facing='east', open=False))
        g.furn(43, 3, z, B('barrel', facing='east', open=False))

    # Second Floor Furnishings
    room(g, 'study', 36, 7, 20, 44, 25)
    for x in range(38, 46):
        g.furn(x, 7, 28, _slab('smooth_stone', 'top'))
        if x in (39, 43):
            g.furn(x, 8, 28, 'black_stained_glass')
        elif x == 41:
            g.furn(x, 8, 28, B('lectern', facing='north', has_book=True))
    g.seat(39, 7, 27, 'south', 'dark_oak')
    g.seat(43, 7, 27, 'south', 'dark_oak')
    g.books(36, 7, 21, 'east', 3, 2)

    # Side Room E: Manager's Office (36..41, z=12..18, 42 cells)
    room(g, 'study', 36, 7, 12, 41, 18)
    g.furn(37, 7, 13, 'dark_oak_planks'); g.furn(38, 7, 13, _slab('dark_oak', 'top')); g.furn(39, 7, 13, 'dark_oak_planks')
    g.seat(38, 7, 12, 'south', 'dark_oak')
    g.furn(41, 7, 12, 'polished_deepslate')
    g.furn(41, 8, 12, 'polished_deepslate')
    g.books(36, 7, 15, 'east', 3, 2)

    # Side Room F: Records & Parts Storage (43..47, z=12..18, 35 cells)
    room(g, 'storage', 43, 7, 12, 47, 18)
    for z in (12, 14, 16):
        g.furn(47, 7, z, B('barrel', facing='west', open=False))
        g.furn(47, 8, z, B('barrel', facing='west', open=False))
    g.furn(43, 7, 12, 'chiseled_bookshelf')

    # Rooftop Equipment on Dispatch Office
    g.set(46, 12, 14, 'polished_deepslate', 'trim')
    for y in range(13, 18):
        g.set(46, y, 14, 'iron_bars', 'trim')
    g.set(46, 18, 14, B('lightning_rod', facing='up', powered=False, waterlogged=False), 'trim')
    g.fill(37, 12, 14, 39, 13, 16, 'light_gray_concrete', 'trim')
    for x in range(37, 40):
        for z in range(14, 17):
            g.set(x, 14, z, B('iron_trapdoor', half='bottom', facing='north', open=False, powered=False), 'trim')


def _build_fuel_island_and_tank(g):
    """Diesel fuel pump island (x=32..48, z=35..44) and rear bulk diesel storage tank (x=37..48, z=4..8)."""
    g.fill(35, 1, 38, 45, 1, 40, 'polished_andesite', 'floor')
    for x in (35, 45):
        for z in (38, 40):
            g.set(x, 2, z, 'yellow_concrete', 'trim')
    for cx in (36, 44):
        g.set(cx, 2, 39, 'yellow_concrete', 'wall')
        g.fill(cx, 3, 39, cx, 6, 39, 'polished_deepslate', 'wall')
    for px in (39, 41):
        g.set(px, 2, 39, 'red_concrete', 'furn')
        g.set(px, 3, 39, 'black_concrete', 'furn')
        g.set(px, 4, 39, _slab('smooth_stone', 'bottom'), 'trim')
        g.set(px, 3, 38, B('lever', face='wall', facing='north', powered=False), 'trim')
        g.set(px, 3, 40, B('lever', face='wall', facing='south', powered=False), 'trim')
    g.fill(32, 7, 35, 48, 7, 44, 'smooth_stone', 'roof')
    g.walls(32, 7, 35, 48, 7, 44, 'red_concrete', 'wall')
    g.walls(32, 8, 35, 48, 8, 44, 'yellow_concrete', 'trim')
    g.fill(33, 8, 36, 47, 8, 43, _slab('polished_deepslate', 'bottom'), 'roof')
    for lx in (35, 40, 45):
        for lz in (37, 42):
            g.set(lx, 7, lz, 'sea_lantern', 'trim')
    fw = _text_width('FUEL')
    fx0 = 32 + (17 - fw) // 2
    g.fill(fx0 - 1, 7, 43, fx0 + fw + 1, 11, 43, 'polished_deepslate', 'wall')
    g.fill(fx0 - 1, 7, 44, fx0 + fw + 1, 11, 44, 'red_concrete', 'wall')
    _draw_text(g, 'FUEL', fx0, 11, 44, 'white_concrete', 'red_concrete', 'wall')
    for x in range(fx0 - 1, fx0 + fw + 2):
        g.set(x, 12, 44, _slab('polished_andesite', 'bottom'), 'trim')
        g.set(x, 12, 43, _slab('polished_andesite', 'bottom'), 'trim')

    # Bulk Above-Ground Diesel Tank behind Dispatch Office (x=37..48, z=4..8)
    g.walls(37, 1, 4, 48, 1, 8, 'stone_brick_wall', 'trim')
    for x in (39, 43, 46):
        g.fill(x, 1, 5, x, 1, 7, 'polished_deepslate', 'wall')
    for x in range(38, 48):
        g.fill(x, 2, 5, x, 3, 7, 'light_gray_concrete', 'wall')
        g.set(x, 4, 6, 'light_gray_concrete', 'wall')
        g.set(x, 4, 5, _slab('smooth_stone', 'bottom'), 'trim')
        g.set(x, 4, 7, _slab('smooth_stone', 'bottom'), 'trim')
    g.set(43, 5, 6, 'yellow_concrete', 'trim')
    for y in range(1, 5):
        g.set(43, y, 8, B('ladder', facing='south'), 'trim')


def _build_yard_props(g):
    """Trucks, staff car, dumpsters, yard lights, tire stacks, pallets, trees."""
    _build_semi_south(g, 5, 1, 30, cab_col='blue_concrete', trailer_col='white_concrete', stripe_col='blue_concrete', wrecked=False, open_rear=True)
    _build_semi_south(g, 13, 1, 30, cab_col='red_concrete', trailer_col='orange_terracotta', stripe_col='white_terracotta', wrecked=True, open_rear=True)
    _build_box_truck_west(g, 35, 1, 41, cab_col='cyan_concrete', box_col='white_concrete')
    car(g, 45, 1, 47, 'west', 'pickup', 'tan', 'rust')

    for lx, lz in ((3, 29), (3, 44), (49, 32), (30, 33)):
        g.set(lx, 1, lz, 'polished_deepslate', 'wall')
        g.fill(lx, 2, lz, lx, 6, lz, 'deepslate_brick_wall', 'trim')
        g.set(lx, 7, lz, 'polished_andesite', 'trim')
        g.set(lx, 6, lz + (1 if lz < 35 else -1), B('lantern', hanging=True, waterlogged=False), 'trim')

    dumpster(g, 3, 27, 'east')
    dumpster(g, 49, 10, 'west')
    for x in (3, 4):
        g.furn(x, 1, 46, 'black_concrete')
        g.furn(x, 2, 46, 'black_concrete')
    for x in (48, 49):
        g.furn(x, 1, 46, B('barrel', facing='up', open=False))
    g.tree(3, 47)
    g.bush(49, 47)
    g.bush(3, 2)


def truck_depot(cond='looted', seed=1):
    g = Grid(53, 26, 53, seed)
    _build_ground(g, seed)
    _build_fence_and_gate(g)
    _build_repair_hall(g, cond, seed)
    _build_dispatch_office(g, cond, seed)
    _build_fuel_island_and_tank(g)
    _build_yard_props(g)

    rooms = [
        (5, 2, 11, 34, 25),   # Repair hall main floor
        (12, 2, 5, 27, 10),   # North mechanic workshop bay
        (5, 2, 5, 10, 9),     # Side Room A: Tool Crib (30 cells, 1 door)
        (29, 2, 5, 34, 9),    # Side Room B: Compressor & Oil Room (30 cells, 1 door)
        (36, 2, 20, 45, 25),  # Dispatch Reception Lobby
        (36, 2, 12, 41, 18),  # Side Room C: Driver Rest Room (42 cells, 1 door)
        (43, 2, 12, 47, 18),  # Side Room D: Driver Washroom & Lockers (35 cells, 1 door)
        (36, 7, 20, 44, 25),  # 2nd Floor Traffic Control / Dispatch
        (36, 7, 12, 41, 18),  # Side Room E: Manager's Office (42 cells, 1 door)
        (43, 7, 12, 47, 18),  # Side Room F: Records & Parts Storage (35 cells, 1 door)
    ]
    return finish(g, rooms, cond, (4, 4, 48, 26), 12, loot=('weapons', 'medical', 'food', 'utility', 'utility', 'weapons'))
