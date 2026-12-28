"""Scrapyard (26x26): stacked car wrecks forming zombie kiting lanes, fence-and-chain scrap crane suspending a crushed car, 2-storey L-shaped corrugated metal shed with parts store & owner room, and perimeter fence with gap."""
import math
from ruin import *


def _st(mat, f, half='bottom'):
    return B(mat + '_stairs', facing=f, half=half, shape='straight')


def _slab(mat, typ='bottom'):
    return B(mat + '_slab', type=typ)


def _draw_text(g, text, x0, y_top, z, fg, bg=None, role='wall'):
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


def _car_wreck(g, x0, y0, z0, axis, color, rust_col='waxed_exposed_cut_copper', crushed=False):
    """Compact 5x3x2 car wreck oriented along 'x' (5 wide x 3 deep) or 'z' (3 wide x 5 deep)."""
    def put(lx, ly, lz, blk, role='furn'):
        if axis == 'x':
            g.set(x0 + lx, y0 + ly, z0 + lz, blk, role)
        else:
            g.set(x0 + lz, y0 + ly, z0 + lx, blk, role)

    # Wheels (4 corners on layer 0) & undercarriage
    for lx in (0, 4):
        for lz in (0, 2):
            if crushed and lx == 4 and lz == 2:
                put(lx, 0, lz, _slab('cobblestone', 'bottom'))
            else:
                put(lx, 0, lz, 'black_concrete')
    for lx in range(5):
        for lz in range(3):
            if (lx in (0, 4) and lz in (0, 2)):
                continue
            if lx in (0, 4) and lz == 1:
                put(lx, 0, lz, 'iron_bars' if lx == 0 else 'red_concrete')
            else:
                blk = rust_col if (lx + lz) % 3 == 0 else color
                put(lx, 0, lz, blk)
    # Upper cabin / hood / trunk (layer 1)
    for lx in range(5):
        for lz in range(3):
            if lx == 0:
                put(lx, 1, lz, _slab('waxed_exposed_cut_copper' if crushed else 'smooth_stone', 'bottom'))
            elif lx == 4:
                put(lx, 1, lz, _slab('waxed_weathered_cut_copper', 'bottom'))
            elif lx == 1:
                put(lx, 1, lz, 'glass_pane' if lz == 1 else color, 'glass' if lz == 1 else 'furn')
            elif lx == 2:
                if lz == 1:
                    put(lx, 1, lz, _slab('polished_deepslate', 'top') if crushed else color)
                else:
                    put(lx, 1, lz, 'glass_pane' if not crushed else AIR, 'glass')
            elif lx == 3:
                put(lx, 1, lz, rust_col if (crushed and lz == 1) else color)
    if not crushed:
        put(2, 2, 1, _slab('waxed_weathered_cut_copper', 'bottom'), 'trim')


def _build_ground(g, seed):
    dirt = mix(seed, 'coarse_dirt', ('gravel', .32), ('packed_mud', .22), ('cobblestone', .14), ('rooted_dirt', .10))
    lane = mix(seed + 1, 'gravel', ('cobblestone', .28), ('andesite', .22), ('coarse_dirt', .18))
    for x in range(26):
        for z in range(26):
            if z >= 24:
                g.set(x, 0, z, *sidewalk(g, x, z))
            elif z == 23 and (9 <= x <= 12 or 19 <= x <= 21):
                g.set(x, 0, z, lane(x, 0, z), 'ground')
            elif (9 <= x <= 10 and 14 <= z <= 23) or (16 <= x <= 17 and 12 <= z <= 22) or (2 <= x <= 3 and 15 <= z <= 22) or (4 <= x <= 22 and z in (15, 16, 21, 22)):
                g.set(x, 0, z, lane(x, 0, z), 'ground')
            else:
                g.set(x, 0, z, dirt(x, 0, z), 'ground')
    # Concrete threshold pads at Parts Store door (x=6..7, z=14..15) and rear shop door (x=13, z=11)
    for x in (6, 7):
        g.set(x, 0, 15, 'polished_andesite', 'ground')
    g.set(13, 0, 11, 'polished_andesite', 'ground')


def _build_fence_with_gap(g):
    """Scrapyard perimeter fence (x=1, x=24, z=1, z=23) with main south gate (x=9..12) and broken breach gap (x=19..21)."""
    def post(x, z):
        g.set(x, 1, z, 'cobblestone_wall', 'trim')
        g.set(x, 2, z, 'spruce_fence', 'trim')
        g.set(x, 3, z, 'iron_bars', 'trim')

    def panel(x, z):
        if (x + z) % 4 == 0:
            g.set(x, 1, z, 'waxed_weathered_cut_copper', 'trim')
            g.set(x, 2, z, 'spruce_fence', 'trim')
        else:
            g.set(x, 1, z, 'spruce_fence', 'trim')
            g.set(x, 2, z, 'iron_bars', 'trim')

    for x in range(1, 25):
        (post if (x - 1) % 4 == 0 else panel)(x, 1)
    for z in range(2, 24):
        (post if (z - 1) % 4 == 0 else panel)(1, z)
        (post if (z - 1) % 4 == 0 else panel)(24, z)
    # South fence at z=23: main gate x=9..12, broken gap x=19..21
    for x in range(2, 24):
        if 9 <= x <= 12:
            continue  # Main open gate
        if 19 <= x <= 21:
            continue  # Broken fence gap for kiting escape!
        if x in (8, 13):
            # Rusty steel gateposts with overhead sign/beam
            g.set(x, 1, 23, 'cobblestone', 'wall')
            g.set(x, 2, 23, 'dark_oak_log', 'wall')
            g.set(x, 3, 23, 'dark_oak_log', 'wall')
            g.set(x, 4, 23, 'cobblestone_wall', 'trim')
            g.set(x, 5, 23, B('lantern', hanging=False, waterlogged=False), 'trim')
        elif x in (18, 22):
            # Bent/damaged posts flanking the fence gap
            g.set(x, 1, 23, 'cobblestone_wall', 'trim')
            g.set(x, 2, 23, 'iron_bars', 'trim')
            g.set(x, 1, 22, _slab('spruce', 'bottom'), 'trim')
        else:
            (post if (x - 1) % 4 == 0 else panel)(x, 23)
    # Overhead gate lintel bar at y=4 across main gate (x=9..12, z=23)
    for x in range(9, 13):
        g.set(x, 4, 23, _slab('spruce', 'top'), 'trim')
    g.sign(8, 3, 24, 'south', ['OPEN', 'SCRAP', 'BUY/SELL', ''], 'spruce', 'yellow')


def _build_shed(g, cond, seed):
    """2-storey L-shaped corrugated metal shed: main block x=3..21, z=3..10 + Parts Store front wing x=3..11, z=10..14."""
    x0, z0, x1, z1 = 3, 3, 21, 10
    wx0, wz0, wx1, wz1 = 3, 10, 11, 14  # projecting Parts Store wing

    # Corrugated sheet-metal wall texture (vertical ribbing!)
    m_even = mix(seed + 10, 'waxed_exposed_cut_copper', ('waxed_weathered_cut_copper', .35), ('terracotta', .18))
    m_odd = mix(seed + 11, 'waxed_weathered_cut_copper', ('light_gray_concrete', .25), ('gray_concrete', .18))
    corrug = lambda x, y, z: m_even(x, y, z) if (x + z) % 2 == 0 else m_odd(x, y, z)
    base = mix(seed + 12, 'cobblestone', ('mossy_cobblestone', .24), ('cracked_stone_bricks', .2))
    flr = mix(seed + 13, 'polished_andesite', ('cobblestone', .25), ('smooth_stone', .2))
    iw = mix(seed + 14, 'spruce_planks', ('stripped_spruce_log', .25), ('oak_planks', .15))

    # --- Main 2-Storey Shed (x=3..21, z=3..10, floor y=0, 1st air y=1..4, 2nd floor y=5, 2nd air y=6..9, roof y=10) ---
    g.fill(x0, 0, z0, x1, 0, z1, flr, 'floor')
    g.walls(x0, 1, z0, x1, 1, z1, base, 'wall')
    g.walls(x0, 2, z0, x1, 4, z1, corrug, 'wall')
    g.fill(x0, 5, z0, x1, 5, z1, 'spruce_planks', 'floor')
    g.walls(x0, 5, z0, x1, 5, z1, 'dark_oak_planks', 'wall')
    g.walls(x0, 6, z0, x1, 9, z1, corrug, 'wall')
    g.fill(x0, 10, z0, x1, 10, z1, 'spruce_planks', 'roof')

    # Sloped pitch=1 cool dark slate corrugated gable roof (y=10..13, strong contrast against warm rusty walls!)
    g.roof(x0 - 1, z0 - 1, x1 + 1, z1 + 1, 10, 'x', 1, 'gable')
    g.build_roof('deepslate_tile', wall=corrug, footprint=[(x0, z0, x1, z1, 9)])

    # --- Projecting 1-Storey Parts Store Wing (x=3..11, z=10..14, air y=1..4, roof y=5..6) ---
    g.fill(wx0, 0, wz0, wx1, 0, wz1, flr, 'floor')
    g.walls(wx0, 1, wz0, wx1, 1, wz1, base, 'wall')
    g.walls(wx0, 2, wz0, wx1, 4, wz1, corrug, 'wall')
    g.fill(wx0, 5, wz0, wx1, 5, wz1, 'spruce_planks', 'roof')
    # Open interior wall between main shed and Parts Store wing (x=4..10, z=10, y=1..4)
    g.fill(wx0 + 1, 1, wz0, wx1 - 1, 4, wz0, AIR)
    # Sloped dark slate lean-to roof over Parts Store wing (y=5..6)
    for z in range(wz0 + 1, wz1 + 2):
        y_r = 6 if z <= wz0 + 2 else 5
        for x in range(wx0 - 1, wx1 + 2):
            g.set(x, y_r, z, _slab('deepslate_tile', 'bottom' if z % 2 == 0 else 'top'), 'roof')
            if y_r == 6 and z == wz0 + 2:
                g.set(x, 6, z, _st('deepslate_tile', 'north'), 'roof')

    # --- Deep 1-block-proud Timber & Stone Framing on ALL FOUR SIDES ---
    # North face (z=2): plinth, belt band, timber pilasters every 4 blocks, roof cornice
    for x in range(x0, x1 + 1):
        g.set(x, 1, z0 - 1, _st('cobblestone', 'south'), 'trim')
        g.set(x, 5, z0 - 1, _slab('spruce', 'bottom'), 'trim')
        g.set(x, 9, z0 - 1, _st('spruce', 'south', 'top'), 'trim')
    for x in (3, 7, 11, 15, 19, 21):
        g.fill(x, 1, z0 - 1, x, 9, z0 - 1, B('dark_oak_log', axis='y'), 'wall')
        g.set(x, 1, z0 - 1, 'cobblestone', 'wall')
    # West face (x=2): full length z=3..14!
    for z in range(z0, wz1 + 1):
        g.set(x0 - 1, 1, z, _st('cobblestone', 'east'), 'trim')
        g.set(x0 - 1, 5, z, _slab('spruce', 'bottom'), 'trim')
        if z <= z1:
            g.set(x0 - 1, 9, z, _st('spruce', 'east', 'top'), 'trim')
    for z in (3, 7, 10, 14):
        top_y = 9 if z <= z1 else 5
        g.fill(x0 - 1, 1, z, x0 - 1, top_y, z, B('dark_oak_log', axis='y'), 'wall')
        g.set(x0 - 1, 1, z, 'cobblestone', 'wall')
    # East face (x=22): full height z=3..10
    for z in range(z0, z1 + 1):
        g.set(x1 + 1, 1, z, _st('cobblestone', 'west'), 'trim')
        g.set(x1 + 1, 5, z, _slab('spruce', 'bottom'), 'trim')
        g.set(x1 + 1, 9, z, _st('spruce', 'west', 'top'), 'trim')
    for z in (3, 6, 10):
        g.fill(x1 + 1, 1, z, x1 + 1, 9, z, B('dark_oak_log', axis='y'), 'wall')
        g.set(x1 + 1, 1, z, 'cobblestone', 'wall')
    # South faces: Parts Store front (z=15) + East main block south (z=11)
    for x in range(wx0, wx1 + 1):
        if x not in (6, 7):
            g.set(x, 1, wz1 + 1, _st('cobblestone', 'north'), 'trim')
    for x in (3, 5, 8, 11):
        g.fill(x, 1, wz1 + 1, x, 5, wz1 + 1, B('dark_oak_log', axis='y'), 'wall')
        g.set(x, 1, wz1 + 1, 'cobblestone', 'wall')
    for x in range(wx1 + 1, x1 + 1):
        if x != 13:
            g.set(x, 1, z1 + 1, _st('cobblestone', 'north'), 'trim')
        g.set(x, 5, z1 + 1, _slab('spruce', 'bottom'), 'trim')
        g.set(x, 9, z1 + 1, _st('spruce', 'north', 'top'), 'trim')
    for x in (11, 15, 18, 21):
        g.fill(x, 1, z1 + 1, x, 9, z1 + 1, B('dark_oak_log', axis='y'), 'wall')
        g.set(x, 1, z1 + 1, 'cobblestone', 'wall')
    # East wall of Parts Store wing (x=12, z=11..14)
    for z in range(wz0 + 1, wz1 + 1):
        g.set(wx1 + 1, 1, z, _st('cobblestone', 'west'), 'trim')

    # Framed Parts Store front entrance (z=14, x=6..7) with corrugated awning & lantern
    g.fill(6, 1, wz1, 7, 2, wz1, AIR)
    g.door(6, 1, wz1, 'north', 'spruce', 'left', open=True)
    g.door(7, 1, wz1, 'north', 'spruce', 'right', open=False)
    for x in range(5, 9):
        g.set(x, 4, wz1 + 1, _slab('waxed_exposed_cut_copper', 'top'), 'trim')
        g.set(x, 4, wz1 + 2, _slab('spruce', 'bottom'), 'trim')
    for x in (5, 8):
        g.fill(x, 1, wz1 + 2, x, 3, wz1 + 2, 'spruce_fence', 'trim')
    g.set(6, 3, wz1 + 1, B('lantern', hanging=True, waterlogged=False), 'trim')
    g.sign(4, 3, wz1 + 1, 'south', ['', 'PARTS', 'STORE', ''], 'spruce', 'white')

    # Back yard exit door in main shed south wall (x=13, z=10)
    g.fill(13, 1, z1, 13, 2, z1, AIR)
    g.door(13, 1, z1, 'north', 'spruce', open=True)

    # Windows on all 4 sides with proud sills & heads
    # South Parts Store front
    g.window(4, 2, wz1, 1, 2, 'south', g.pick('ok', 'broken', 'bars'), sill='cobblestone_stairs', head='spruce_slab')
    g.window(9, 2, wz1, 2, 2, 'south', g.pick('ok', 'broken', 'bars'), sill='cobblestone_stairs', head='spruce_slab')
    # South Main Shed 1st & 2nd floors
    g.window(16, 2, z1, 2, 2, 'south', g.pick('ok', 'broken', 'bars'), sill='cobblestone_stairs', head='spruce_slab')
    for x in (5, 9, 13, 17):
        g.window(x, 7, z1, 2, 2, 'south', g.pick('ok', 'broken'), sill='spruce_stairs', head='spruce_slab')
    # North wall
    for x in (4, 8, 12, 16):
        g.window(x, 2, z0, 2, 2, 'north', g.pick('ok', 'broken', 'bars'), sill='cobblestone_stairs', head='spruce_slab')
        g.window(x, 7, z0, 2, 2, 'north', g.pick('ok', 'broken'), sill='spruce_stairs', head='spruce_slab')
    # West wall
    for z in (4, 8, 11):
        g.window(x0, 2, z, 2, 2, 'west', g.pick('ok', 'broken', 'bars'), sill='cobblestone_stairs', head='spruce_slab')
    for z in (4, 8):
        g.window(x0, 7, z, 2, 2, 'west', g.pick('ok', 'broken'), sill='spruce_stairs', head='spruce_slab')
    # East wall
    for z in (4, 7):
        g.window(x1, 2, z, 2, 2, 'east', g.pick('ok', 'broken', 'bars'), sill='cobblestone_stairs', head='spruce_slab')
        g.window(x1, 7, z, 2, 2, 'east', g.pick('ok', 'broken'), sill='spruce_stairs', head='spruce_slab')

    # Big Front Signboard on upper south roof edge: "SCRAP" (19 wide, x=3..21, y=10..14, z=11) with clean dark slate backing!
    g.fill(3, 10, z1, 21, 14, z1, 'deepslate_tiles', 'wall')
    g.fill(3, 10, z1 + 1, 21, 14, z1 + 1, 'polished_deepslate', 'wall')
    _draw_text(g, 'SCRAP', 3, 14, z1 + 1, 'yellow_concrete', 'black_concrete', 'wall')
    for x in range(3, 22):
        g.set(x, 15, z1 + 1, _slab('polished_andesite', 'bottom'), 'trim')
        g.set(x, 15, z1, _slab('polished_andesite', 'bottom'), 'trim')
    for x in (4, 12, 20):
        g.set(x, 15, z1 + 2, B('lantern', hanging=True, waterlogged=False), 'trim')

    # --- Interior Partitions & Stairs ---
    # Ground Floor:
    # 1. Wall separating Parts Backstock Cage (x=4..10, z=4..6) from Parts Store (z=8..13)
    g.fill(4, 1, 7, 10, 4, 7, iw, 'wall')
    g.fill(7, 1, 7, 7, 2, 7, AIR)  # Single 1-wide doorway (blocked-room eligible!)
    # 2. Wall separating Parts Store (x=4..10) from Center Stair Hall (x=12..15)
    g.fill(11, 1, 4, 11, 4, 9, iw, 'wall')
    g.fill(11, 1, 8, 11, 2, 9, AIR)  # Open 2-wide passage into stair hall
    # 3. Wall separating Center Stair Hall (x=12..15) from Owner's Office (x=17..20)
    g.fill(16, 1, 4, 16, 4, 9, iw, 'wall')
    g.fill(16, 1, 8, 16, 2, 8, AIR)  # Single 1-wide doorway (blocked-room eligible!)

    # Second Floor (y=6..9):
    # 1. Wall separating Owner's Room (x=4..10, z=4..9) from Upper Hall (x=12..15)
    g.fill(11, 6, 4, 11, 9, 9, iw, 'wall')
    g.fill(11, 6, 8, 11, 7, 8, AIR)  # Single 1-wide doorway (blocked-room eligible!)
    # 2. Wall separating Upper Hall (x=12..15) from Salvage Attic (x=17..20)
    g.fill(16, 6, 4, 16, 9, 9, iw, 'wall')
    g.fill(16, 6, 8, 16, 7, 8, AIR)  # Single 1-wide doorway (blocked-room eligible!)

    # Stairs along north wall of center hall (x=12..15, z=4..5, climbing east from y=1 to y=6)
    steps(g, 12, 4, 'east', 1, 5, 'spruce', width=2)
    protect(g, 11, 0, 3, 17, 9, 7)
    for x in range(12, 16):
        g.set(x, 6, 6, 'spruce_fence', 'core')

    # --- Furnishings (room() + bespoke scrapyard/parts-store pieces) ---
    # Parts Store (4..10, y=1, z=8..13)
    room(g, 'garage', 4, 1, 8, 10, 13)
    for x in (4, 5):
        g.counter(x, 1, 11, 'south', 'c')
    g.furn(4, 2, 11, B('lectern', facing='south', has_book=True))
    g.furn(9, 1, 13, 'anvil')
    g.furn(10, 1, 13, B('grindstone', face='floor', facing='north'))
    g.furn(10, 1, 12, B('barrel', facing='west', open=False))
    g.furn(10, 2, 12, B('barrel', facing='west', open=False))
    g.furn(4, 1, 9, 'black_concrete'); g.furn(4, 2, 9, 'black_concrete')  # spare tire stack

    # Side Room 1: Parts Backstock Cage (4..10, y=1, z=4..6, 21 cells, 1 door)
    room(g, 'storage', 4, 1, 4, 10, 6)
    g.furn(4, 1, 4, 'crafting_table')
    g.furn(5, 1, 4, B('blast_furnace', facing='south'))
    g.furn(10, 1, 4, B('anvil', facing='west'))

    # Center Stair Hall (12..15, y=1, z=7..9)
    g.furn(15, 1, 9, B('barrel', facing='west', open=False))
    g.furn(12, 1, 9, 'cauldron')
    g.furn(14, 1, 9, 'crafting_table')

    # Side Room 2: Owner's Cash Office (17..20, y=1, z=4..9, 24 cells, 1 door)
    room(g, 'study', 17, 1, 4, 20, 9)
    g.furn(19, 1, 5, 'dark_oak_planks'); g.furn(20, 1, 5, _slab('dark_oak', 'top'))
    g.seat(19, 1, 4, 'south', 'spruce')
    g.furn(20, 1, 9, 'polished_deepslate'); g.furn(20, 2, 9, 'polished_deepslate')  # cash safe

    # 2nd Floor: Owner's Room / Living Quarters (4..10, y=6, z=4..9, 42 cells, 1 door)
    room(g, 'bedroom', 4, 6, 4, 10, 9)
    g.furn(4, 6, 4, B('smoker', facing='east'))
    g.furn(4, 6, 5, 'cauldron')
    g.furn(5, 6, 9, 'crafting_table')
    g.table(7, 6, 6); g.seat(6, 6, 6, 'east', 'spruce')
    g.books(10, 6, 4, 'west', 2, 2)

    # 2nd Floor: Upper Hall (12..15, y=6, z=7..9)
    g.furn(12, 6, 9, B('barrel', facing='north', open=False))
    g.seat(14, 6, 9, 'north', 'spruce')
    g.table(13, 6, 9)

    # 2nd Floor: Salvage Attic / Spare Parts Loft (17..20, y=6, z=4..9, 24 cells, 1 door)
    room(g, 'storage', 17, 6, 4, 20, 9)
    g.furn(20, 6, 4, B('blast_furnace', facing='west'))
    g.furn(20, 6, 5, 'anvil')
    g.furn(20, 6, 9, 'black_concrete'); g.furn(20, 7, 9, 'black_concrete')


def _build_crane_and_wrecks(g):
    """Stacked car wrecks forming kiting lanes + towering fence-and-chain scrap crane clear of the SCRAP sign."""
    # --- Stacked Car Wrecks forming navigable 2-to-3-wide zombie kiting lanes ---
    # Stack 1 (SW yard: x=4..8, z=17..19) — bottom faded blue, top crushed rusty red
    _car_wreck(g, 4, 1, 17, 'x', 'light_blue_terracotta', crushed=False)
    _car_wreck(g, 4, 3, 17, 'x', 'red_terracotta', crushed=True)

    # Stack 2 (South-Center: x=11..15, z=19..21) — bottom ochre yellow, top green wreck
    _car_wreck(g, 11, 1, 19, 'x', 'yellow_terracotta', crushed=False)
    _car_wreck(g, 11, 3, 19, 'x', 'green_terracotta', crushed=True)

    # Stack 3 (East-Center, N-S: x=17..19, z=12..16) — bottom orange, top white/gray wreck
    _car_wreck(g, 17, 1, 12, 'z', 'orange_terracotta', crushed=False)
    _car_wreck(g, 17, 3, 12, 'z', 'light_gray_concrete', crushed=True)

    # --- Scrapyard Crane made of Fences and Chains (base at x=22..23, z=17..18, boom reaching WEST over central yard!) ---
    # Positioned south-east of the shed so it stands proudly in the yard WITHOUT blocking the SCRAP sign!
    g.fill(22, 1, 17, 23, 2, 18, 'polished_deepslate', 'trim')
    # Lattice mast built from contrasting oak/nether-brick fences & iron bars (y=3..15)
    for y in range(3, 15):
        g.set(22, y, 17, 'oak_fence' if y % 2 else 'nether_brick_fence', 'trim')
        g.set(23, y, 17, 'nether_brick_fence', 'trim')
        g.set(22, y, 18, 'nether_brick_fence', 'trim')
        g.set(23, y, 18, 'oak_fence' if y % 2 else 'nether_brick_fence', 'trim')
    # Ladder climbing up the crane mast (north side z=16)
    for y in range(1, 11):
        g.set(22, y, 16, B('ladder', facing='north'), 'core')
    protect(g, 21, 0, 16, 24, 15, 19)
    # Bright industrial yellow operator cab perched at y=10..12 (x=21..23, z=16..18)
    g.fill(21, 10, 16, 23, 10, 18, 'polished_deepslate', 'floor')
    g.set(21, 11, 16, 'yellow_concrete', 'trim')
    g.set(21, 11, 17, 'glass_pane', 'glass')
    g.set(21, 11, 18, 'yellow_concrete', 'trim')
    g.set(22, 11, 18, 'glass_pane', 'glass')
    g.set(23, 11, 18, 'yellow_concrete', 'trim')
    g.fill(21, 12, 16, 23, 12, 18, _slab('polished_andesite', 'bottom'), 'roof')
    g.set(22, 11, 17, B('lever', face='floor', facing='west', powered=True), 'trim')

    # Mast A-frame peak (y=15..17)
    g.set(22, 15, 17, 'oak_fence', 'trim')
    g.set(22, 16, 17, 'oak_fence', 'trim')
    g.set(22, 17, 17, 'yellow_concrete', 'trim')

    # Rear counterweight boom extending south-east (z=19..20, y=13..14)
    for z in (19, 20):
        g.set(22, 14, z, 'oak_fence', 'trim')
        g.set(23, 14, z, 'oak_fence', 'trim')
    g.fill(22, 12, 19, 23, 13, 20, 'polished_deepslate', 'trim')
    g.set(22, 15, 19, B('chain', axis='y'), 'trim')
    g.set(22, 16, 18, B('chain', axis='y'), 'trim')

    # Forward lattice jib boom reaching WEST over the kiting plaza from (21, 14, 17) to (12, 15, 17)!
    for bx in range(12, 22):
        by = 14 if bx >= 17 else 15
        g.set(bx, by, 17, 'oak_fence' if bx % 2 else 'nether_brick_fence', 'trim')
        g.set(bx, by, 16, 'oak_fence', 'trim')
        g.set(bx, by + 1, 17, 'iron_bars' if bx % 2 else 'oak_fence', 'trim')
    # Diagonal suspension guy-chains from mast peak (22, 17, 17) to boom tip (13, 16, 17)
    for gx, gy in ((21, 17), (20, 17), (19, 17), (18, 16), (17, 16), (16, 16), (15, 16), (14, 16), (13, 16)):
        g.set(gx, gy, 17, B('chain', axis='x'), 'trim')

    # Vertical hoist chain dropping from boom tip (13, 14, 17) down to suspended crushed car at y=5..7!
    for y in range(8, 15):
        g.set(13, y, 17, B('chain', axis='y'), 'trim')
    # Electromagnet disc at y=7
    for dx in (-1, 0, 1):
        for dz in (-1, 0, 1):
            g.set(13 + dx, 7, 17 + dz, 'polished_blackstone' if (dx == 0 or dz == 0) else _slab('polished_deepslate', 'top'), 'trim')
    # Suspended crushed bright-red car chassis hovering at y=5..6 (leaves y=1..4 = 4 blocks walkable underneath!)
    for dx in (-1, 0, 1):
        g.set(13 + dx, 6, 17, 'red_concrete', 'furn')
        g.set(13 + dx, 5, 16, 'yellow_concrete' if dx == 0 else 'black_concrete', 'furn')
        g.set(13 + dx, 5, 18, 'red_terracotta' if dx == 0 else 'black_concrete', 'furn')
    g.set(13, 5, 17, 'blast_furnace', 'furn')

    # --- Extra Yard Props (dumpster, tire piles, scrap barrels, weeds) ---
    dumpster(g, 2, 16, 'east')
    for z in (4, 5):
        g.furn(23, 1, z, 'black_concrete')
        g.furn(23, 2, z, 'black_concrete')
    g.furn(2, 1, 21, B('barrel', facing='up', open=False))
    g.furn(2, 1, 22, B('barrel', facing='up', open=True))
    g.furn(23, 1, 12, 'anvil')
    g.furn(23, 1, 13, B('barrel', facing='up', open=False))
    g.bush(2, 2)
    g.bush(23, 2)
    g.bush(3, 22)


def scrapyard(cond='looted', seed=1):
    g = Grid(26, 24, 26, seed)
    _build_ground(g, seed)
    _build_fence_with_gap(g)
    _build_shed(g, cond, seed)
    _build_crane_and_wrecks(g)

    rooms = [
        (4, 1, 8, 10, 13),   # Parts Store
        (4, 1, 4, 10, 6),    # Side Room 1: Parts Backstock Cage (21 cells, 1 door)
        (12, 1, 7, 15, 9),   # Center Stair Hall
        (17, 1, 4, 20, 9),   # Side Room 2: Owner's Cash Office (24 cells, 1 door)
        (4, 6, 4, 10, 9),    # 2nd Floor Side Room: Owner's Living Quarters (42 cells, 1 door)
        (12, 6, 7, 15, 9),   # 2nd Floor Upper Hall
        (17, 6, 4, 20, 9),   # 2nd Floor Side Room: Salvage Loft (24 cells, 1 door)
    ]
    return finish(g, rooms, cond, (3, 3, 21, 14), 10)
