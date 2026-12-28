"""Corrugated metal small warehouse: two roll-up freight doors with loading dock,
tall walkable pallet shelf rows, mezzanine offices with steel stairs, and a chain-link valuables cage."""
from ruin import *
import math


def st(mat, f, half='bottom'):
    return B(mat + '_stairs', facing=f, half=half, shape='straight')


def _build_sign(g, text, x_center, y_top, z, fg, bg):
    total = sum(len(FONT[ch][0]) for ch in text) + len(text) - 1
    x0 = x_center - total // 2
    g.fill(x0, y_top - 5, z, x0 + total - 1, y_top, z, bg, 'wall')
    cx = x0
    for ch in text:
        for r, row in enumerate(FONT[ch]):
            for c, bit in enumerate(row):
                if bit == '1':
                    g.set(cx + c, y_top - r, z, fg, 'wall')
        cx += len(FONT[ch][0]) + 1


def _build_pallet_rack(g, x, z0, z1, facing='east'):
    """5-block-tall industrial warehouse shelving row with uprights and loaded cargo."""
    for z in range(z0, z1 + 1):
        is_post = (z == z0) or (z == z1) or ((z - z0) % 3 == 0)
        if is_post:
            g.fill(x, 1, z, x, 5, z, 'deepslate_bricks', 'furn')
        else:
            # Ground-level pallet cargo (y=1)
            g.furn(x, 1, z, g.pick(
                B('barrel', facing=facing, open=False),
                'oak_planks',
                'stripped_spruce_wood',
                'hay_block',
            ))
            # Mid shelf deck (y=2) and cargo (y=3)
            g.furn(x, 2, z, B('spruce_slab', type='top'))
            g.furn(x, 3, z, g.pick(
                B('barrel', facing='up', open=False),
                'oak_planks',
                'iron_block',
                'stripped_oak_wood',
            ))
            # Upper shelf deck (y=4) and cargo (y=5)
            g.furn(x, 4, z, B('spruce_slab', type='top'))
            if g.rng.random() < .82:
                g.furn(x, 5, z, g.pick(
                    B('barrel', facing='up', open=False),
                    'stripped_spruce_wood',
                    'oak_planks',
                ))


def small_warehouse(cond='looted', seed=1):
    g = Grid(26, 20, 26, seed)

    # ---- 1. Ground & Yard (3+ materials: sidewalk, asphalt truck apron, walkway, grass verges) ----
    apron = mix(seed + 10, 'gray_concrete', ('andesite', .28), ('gravel', .14), ('cobblestone', .12))
    walk = mix(seed + 11, 'stone_bricks', ('polished_andesite', .35), ('cracked_stone_bricks', .15))
    for x in range(26):
        for z in range(26):
            g.set(x, 0, z, *sidewalk(g, x, z))
    # Truck apron in front of loading dock (z=17..24, x=2..17)
    for x in range(2, 18):
        for z in range(17, 25):
            g.set(x, 0, z, apron(x, 0, z), 'ground')
    # Side yard strip on east north of vestibule
    for x in range(22, 25):
        for z in range(2, 16):
            g.set(x, 0, z, apron(x, 0, z), 'ground')
    # Concrete walkway to Receiving entrance
    for x in range(18, 24):
        for z in range(21, 25):
            g.set(x, 0, z, walk(x, 0, z), 'ground')
    # Grassy verges on west and far east edges
    for z in range(2, 24):
        g.set(1, 0, z, B('grass_block', snowy=False), 'ground')
    for z in range(2, 16):
        g.set(24, 0, z, B('grass_block', snowy=False), 'ground')
    # Yellow loading-zone markings on apron
    for z in (20, 21):
        g.set(3, 0, z, 'yellow_concrete', 'ground')
        g.set(9, 0, z, 'yellow_concrete', 'ground')
        g.set(15, 0, z, 'yellow_concrete', 'ground')

    # ---- Palettes (cool corrugated galvanized steel + slate-teal accent, distinct from brick factory) ----
    base_wall = mix(seed + 1, 'polished_andesite', ('stone_bricks', .24), ('andesite', .14))
    metal_a = mix(seed + 2, 'light_gray_concrete', ('smooth_stone', .30), ('iron_block', .12))
    metal_b = mix(seed + 3, 'smooth_stone', ('light_gray_concrete', .25), ('andesite', .15))
    floor_slab = mix(seed + 4, 'polished_andesite', ('smooth_stone', .35), ('andesite', .18))
    stripe = mix(seed + 5, 'cyan_terracotta', ('gray_concrete', .18))
    inner_wall = mix(seed + 6, 'white_terracotta', ('light_gray_concrete', .22))

    def corrugated(x, y, z):
        if y in (5, 10):
            return stripe(x, y, z)
        return metal_a(x, y, z) if (x + z) % 2 == 0 else metal_b(x, y, z)

    # ---- 2. Main Corrugated Warehouse Hall (x=2..21, z=2..16, walls y=1..12, low gable roof y=12..16) ----
    hx0, hz0, hx1, hz1 = 2, 2, 21, 16
    g.fill(hx0, 0, hz0, hx1, 0, hz1, floor_slab, 'floor')
    # Safety aisle floor stripe along central drive lane
    for z in range(5, 15):
        g.set(11, 0, z, 'yellow_concrete', 'floor')
    # Concrete base course y=1..2, ribbed corrugated metal walls y=3..11, steel eave band y=12
    g.walls(hx0, 1, hz0, hx1, 2, hz1, base_wall, 'wall')
    g.walls(hx0, 3, hz0, hx1, 11, hz1, corrugated, 'wall')
    g.walls(hx0, 12, hz0, hx1, 12, hz1, 'gray_concrete', 'wall')

    # Low-slope standing-seam corrugated metal gable roof (ridge along Z at x=11..12, y=16, eaves at x=2,21 y=12)
    # Rise = 4 blocks (< wall height 12)
    for x in range(hx0, hx1 + 1):
        dist = min(abs(x - 11), abs(x - 12))  # 0 at ridge (11,12), up to 9 at eaves (2,21)
        ry = 16 - (dist // 2)  # dist 0,1->16, 2,3->15, 4,5->14, 6,7->13, 8,9->12
        for z in range(hz0, hz1 + 1):
            # Fill north & south gable end triangles up to roof
            if z in (hz0, hz1):
                if ry > 12:
                    g.fill(x, 12, z, x, ry - 1, z, corrugated, 'wall')
                g.set(x, ry, z, 'gray_concrete', 'roof')
            else:
                # Standing-seam corrugated metal roof + translucent skylight strips over aisles
                is_skylight = (x in (5, 8) and 5 <= z <= 11)
                if is_skylight:
                    g.set(x, ry, z, 'light_gray_stained_glass', 'glass')
                else:
                    if dist > 0:
                        g.set(x, ry - 1, z, 'deepslate_tiles', 'roof')
                    seam = 'polished_andesite_slab' if z % 3 == 0 else 'deepslate_tile_slab'
                    if dist <= 1:
                        g.set(x, ry, z, 'deepslate_tiles', 'roof')
                        g.set(x, ry + 1, z, B('smooth_stone_slab', type='bottom'), 'roof')
                    else:
                        g.set(x, ry, z, B(seam, type='bottom' if dist % 2 == 1 else 'top'), 'roof')
    # Rooftop steel turbine exhaust vents along ridge
    for vz in (5, 9, 13):
        g.set(11, 17, vz, 'iron_block', 'trim')
        g.set(12, 17, vz, 'iron_block', 'trim')
        g.set(11, 18, vz, B('iron_trapdoor', half='bottom', facing='north', open=False, powered=False), 'trim')
        g.set(12, 18, vz, B('iron_trapdoor', half='bottom', facing='north', open=False, powered=False), 'trim')
    # Exposed interior steel roof beams at y=11
    for z in (5, 9, 13):
        g.fill(hx0 + 1, 11, z, hx1 - 1, 11, z, 'gray_concrete', 'ceil')

    # Proud steel I-beam piers, mid-wall girt band & cornice on all 4 sides of Main Hall
    for z in (2, 7, 12, 16):
        # West wall piers (x=1)
        g.fill(1, 1, z, 1, 2, z, 'polished_deepslate', 'wall')
        g.fill(1, 3, z, 1, 11, z, 'gray_concrete', 'wall')
        g.set(1, 12, z, 'polished_andesite', 'wall')
        # East wall piers (x=22)
        if z < 16:
            g.fill(22, 1, z, 22, 2, z, 'polished_deepslate', 'wall')
            g.fill(22, 3, z, 22, 11, z, 'gray_concrete', 'wall')
            g.set(22, 12, z, 'polished_andesite', 'wall')
    for x in (2, 7, 12, 17, 21):
        # North wall piers (z=1) - full height, never overwritten by fence!
        g.fill(x, 1, 1, x, 2, 1, 'polished_deepslate', 'wall')
        g.fill(x, 3, 1, x, 11, 1, 'gray_concrete', 'wall')
        g.set(x, 12, 1, 'polished_andesite', 'wall')
    # Proud horizontal girt band (y=6) & cornice slabs (y=12) on west, east, north, south
    for z in range(hz0, hz1 + 1):
        if g.empty(1, 6, z):
            g.set(1, 6, z, B('polished_andesite_slab', type='top'), 'trim')
        if g.empty(1, 12, z):
            g.set(1, 12, z, B('deepslate_brick_slab', type='top'), 'trim')
        if z < 16:
            if g.empty(22, 6, z):
                g.set(22, 6, z, B('polished_andesite_slab', type='top'), 'trim')
            if g.empty(22, 12, z):
                g.set(22, 12, z, B('deepslate_brick_slab', type='top'), 'trim')
    for x in range(hx0, hx1 + 1):
        # North wall proud girt band & cornice + base curb
        if g.empty(x, 6, 1):
            g.set(x, 6, 1, B('polished_andesite_slab', type='top'), 'trim')
        if g.empty(x, 12, 1):
            g.set(x, 12, 1, B('deepslate_brick_slab', type='top'), 'trim')
        # South wall proud cornice strictly ABOVE the CARGO sign (y=12)
        if g.empty(x, 12, 17):
            g.set(x, 12, 17, B('deepslate_brick_slab', type='top'), 'trim')
    # North wall electrical conduit box & exhaust hood for extra rear-wall relief
    g.fill(9, 2, 1, 10, 4, 1, 'iron_block', 'trim')
    g.set(9, 5, 1, B('polished_andesite_slab', type='bottom'), 'trim')
    g.set(10, 5, 1, B('polished_andesite_slab', type='bottom'), 'trim')

    # High clerestory & mezzanine windows on west, north, and east walls
    for z in (4, 9, 13):
        g.window(hx0, 7, z, 2, 2, 'west', g.pick('broken', 'ok'), sill='polished_andesite', head='gray_concrete')
    for x in (4, 9, 14, 18):
        g.window(x, 7, hz0, 2, 2, 'north', g.pick('broken', 'ok'), sill='polished_andesite', head='gray_concrete')
    for z in (4, 8, 13):
        g.window(hx1, 7, z, 2, 2, 'east', g.pick('broken', 'ok'), sill='polished_andesite', head='gray_concrete')
    # Lower barred windows on east & north walls for Tool Room, Cage Room, and Warehouse daylight
    g.window(hx1, 2, 4, 2, 2, 'east', 'bars', sill='polished_andesite', head='gray_concrete')
    g.window(hx1, 2, 9, 2, 2, 'east', 'bars', sill='polished_andesite', head='gray_concrete')
    g.window(4, 3, hz0, 2, 2, 'north', 'bars', sill='polished_andesite', head='gray_concrete')
    g.window(18, 3, hz0, 2, 2, 'north', 'bars', sill='polished_andesite', head='gray_concrete')

    # Big CARGO sign across unobstructed upper south facade (y=7..11, centered at x=11, x=2..20)
    g.fill(hx0, 7, hz1, hx1, 11, hz1, 'cyan_terracotta', 'wall')
    _build_sign(g, 'CARGO', 11, 11, hz1, 'white_concrete', 'cyan_terracotta')
    # Signboard bottom trim ledge at y=6
    for x in range(2, 22):
        if g.empty(x, 6, 17):
            g.set(x, 6, 17, B('polished_andesite_slab', type='top'), 'trim')

    # ---- 3. Two Roll-Up Doors + Raised Loading Dock (x=3..16, z=17..19) ----
    # Raised dock platform at y=1
    g.fill(3, 1, 17, 16, 1, 19, 'smooth_stone', 'floor')
    g.fill(3, 1, 19, 16, 1, 19, lambda x, y, z: B('yellow_concrete' if x % 2 else 'black_concrete'), 'trim')
    # Dock bumpers at z=20
    for x in (4, 7, 10, 13):
        g.set(x, 1, 20, 'black_concrete', 'trim')
    # Concrete steps down from dock on west end (x=2)
    for z in (17, 18, 19):
        g.set(2, 1, z, st('polished_andesite', 'east'), 'floor')
    # Two roll-up freight doors cut into south wall z=16 (4 wide x 4 tall)
    for bx in (4, 10):
        g.fill(bx, 1, hz1, bx + 3, 3, hz1, AIR)
        # Partially rolled corrugated shutter at y=4..5
        g.fill(bx, 4, hz1, bx + 3, 4, hz1, 'iron_block', 'door')
        g.fill(bx, 5, hz1, bx + 3, 5, hz1, 'light_gray_concrete', 'door')
        # Steel jambs
        g.fill(bx - 1, 1, hz1, bx - 1, 5, hz1, 'deepslate_bricks', 'wall')
        g.fill(bx + 4, 1, hz1, bx + 4, 5, hz1, 'deepslate_bricks', 'wall')
        # Interior concrete ramp slabs stepping down from y=1 dock to y=0 warehouse floor
        g.fill(bx, 1, hz1 - 1, bx + 3, 1, hz1 - 1, B('smooth_stone_slab', type='bottom'), 'floor')
    # Cantilevered corrugated dock canopy at y=6
    g.fill(3, 6, 17, 16, 6, 19, B('deepslate_tile_slab', type='bottom'), 'roof')
    g.fill(3, 6, 20, 16, 6, 20, B('polished_andesite_slab', type='top'), 'trim')
    for x in (3, 9, 16):
        g.fill(x, 2, 19, x, 5, 19, 'deepslate_brick_wall', 'wall')
    for x in (5, 12):
        g.set(x, 5, 18, B('lantern', hanging=True, waterlogged=False), 'trim')
    # Dockside cargo crates & barrels (clear of bay door paths)
    g.furn(8, 2, 17, B('barrel', facing='up', open=False))
    g.furn(9, 2, 17, 'oak_planks')
    g.furn(15, 2, 17, B('barrel', facing='up', open=False))
    g.furn(15, 2, 18, 'stripped_spruce_wood')
    g.furn(15, 3, 17, B('barrel', facing='up', open=False))

    # ---- 4. Front-East Receiving Vestibule (1-storey L-wing: x=17..23, z=16..20) ----
    vx0, vz0, vx1, vz1 = 17, 16, 23, 20
    g.fill(vx0 + 1, 0, vz0 + 1, vx1 - 1, 0, vz1 - 1, floor_slab, 'floor')
    g.fill(vx0, 1, vz1, vx1, 2, vz1, base_wall, 'wall')
    g.fill(vx0, 3, vz1, vx1, 4, vz1, corrugated, 'wall')
    g.fill(vx0, 5, vz1, vx1, 5, vz1, 'cyan_terracotta', 'wall')
    g.fill(vx1, 1, vz0, vx1, 2, vz1, base_wall, 'wall')
    g.fill(vx1, 3, vz0, vx1, 4, vz1, corrugated, 'wall')
    g.fill(vx1, 5, vz0, vx1, 5, vz1, 'cyan_terracotta', 'wall')
    g.fill(vx0, 1, vz0 + 1, vx0, 5, vz1, base_wall, 'wall')
    # Roof & parapet of Vestibule (y=5 roof, y=6 parapet + HVAC unit)
    g.fill(vx0, 5, vz0 + 1, vx1, 5, vz1, 'smooth_stone', 'roof')
    g.walls(vx0, 6, vz0 + 1, vx1, 6, vz1, 'gray_concrete', 'wall')
    g.fill(19, 6, 18, 20, 6, 18, 'light_gray_concrete', 'trim')
    g.fill(19, 7, 18, 20, 7, 18, B('iron_trapdoor', half='bottom', facing='north', open=False, powered=False), 'trim')
    # Clean proud trim on Vestibule corners (no extra clutter pillars at x=24)
    for cx, cz in ((17, 21), (23, 21)):
        g.fill(cx, 1, cz, cx, 5, cz, 'polished_andesite', 'wall')
    for x in range(vx0, vx1 + 1):
        if g.empty(x, 5, vz1 + 1):
            g.set(x, 5, vz1 + 1, B('deepslate_brick_slab', type='top'), 'trim')
    for z in range(vz0, vz1 + 1):
        if g.empty(vx1 + 1, 5, z):
            g.set(vx1 + 1, 5, z, B('deepslate_brick_slab', type='top'), 'trim')
    # Framed exterior personnel door on south wall (z=20, x=20)
    g.fill(20, 1, vz1, 20, 2, vz1, AIR)
    g.door(20, 1, vz1, 'north', 'iron' if False else 'dark_oak', open=True)
    g.fill(19, 4, vz1 + 1, 21, 4, vz1 + 1, B('deepslate_brick_slab', type='top'), 'trim')
    g.set(20, 3, vz1 + 1, B('lantern', hanging=True, waterlogged=False), 'trim')
    g.sign(19, 2, vz1 + 1, 'south', ['', 'RECEIVING', 'OFFICE', ''], 'spruce', 'white')
    # Vestibule windows
    g.window(vx1, 2, 17, 2, 2, 'east', g.pick('broken', 'ok'), sill='polished_andesite', head='gray_concrete')
    g.window(18, 2, vz1, 1, 2, 'south', g.pick('broken', 'ok'), sill='polished_andesite', head='gray_concrete')
    # Interior doorway connecting Vestibule to Main Warehouse Floor (z=16, x=18..19)
    g.fill(18, 1, hz1, 19, 2, hz1, AIR)
    g.fill(17, 1, hz1, 17, 3, hz1, 'deepslate_bricks', 'wall')
    g.fill(20, 1, hz1, 20, 3, hz1, 'deepslate_bricks', 'wall')

    # ---- 5. Interior Layout: Cage Room, Tool Room, Mezzanine & Stairs ----
    # Mezzanine slab at y=5 covering east half (x=14..20, z=3..15) + balcony overhang (x=13, z=5..15)
    g.fill(14, 5, 3, 20, 5, 15, 'polished_deepslate', 'floor')
    g.fill(13, 5, 5, 13, 5, 15, 'polished_deepslate', 'floor')
    # Support steel columns under mezzanine front edge
    for sz in (8, 13, 15):
        g.fill(13, 1, sz, 13, 4, sz, 'deepslate_brick_wall', 'wall')
    # Mezzanine balcony safety railing (iron_bars along x=13, z=5..15)
    for sz in range(5, 16):
        g.set(13, 6, sz, 'iron_bars', 'core')

    # Steel Stairs along north wall (z=3..4) climbing EAST from x=10 to x=14 (y=1..5 -> landing at x=15, y=6)
    steps(g, 10, 3, 'east', 1, 5, 'polished_deepslate', width=2)
    protect(g, 9, 0, 2, 16, 9, 5)
    # Handrail along south side of stairs (z=5)
    for sx, sy in ((10, 2), (11, 3), (12, 4), (13, 5)):
        g.set(sx, sy, 5, 'iron_bars', 'trim')

    # --- Ground Floor: Cage Room for Valuables (x=15..20, z=3..7, 30 cells) ---
    # Solid wall under stair top at x=14, z=3..4
    g.fill(14, 1, 3, 14, 4, 4, 'deepslate_bricks', 'wall')
    # Chain-link cage wall along x=14, z=5..8 (concrete curb y=1, iron_bars y=2..4)
    g.fill(14, 1, 5, 14, 1, 8, 'polished_andesite', 'wall')
    g.fill(14, 2, 5, 14, 4, 8, 'iron_bars', 'wall')
    # Solid steel jambs & lintel flanking the cage iron_door at x=14, z=6
    g.fill(14, 1, 5, 14, 4, 5, 'deepslate_bricks', 'core')
    g.fill(14, 1, 7, 14, 4, 7, 'deepslate_bricks', 'core')
    g.fill(14, 3, 6, 14, 4, 6, 'deepslate_bricks', 'core')
    g.fill(14, 1, 6, 14, 2, 6, AIR)
    g.door(14, 1, 6, 'east', 'iron', open=False)
    # Stone buttons on BOTH sides of the cage jamb so the iron door can open!
    g.set(13, 2, 5, B('stone_button', face='wall', facing='west', powered=False), 'core')
    g.set(15, 2, 5, B('stone_button', face='wall', facing='east', powered=False), 'core')
    protect(g, 13, 1, 5, 15, 4, 7)
    # Solid divider wall at z=8 separating Cage Room (z=3..7) from Tool Room (z=9..12)
    g.fill(14, 1, 8, 20, 4, 8, inner_wall, 'wall')
    g.set(14, 1, 8, 'deepslate_bricks', 'wall')

    # --- Ground Floor: Tool & Parts Lockup (x=15..20, z=9..12, 24 cells — Blocked Room Candidate #1!) ---
    g.fill(14, 1, 9, 14, 4, 13, inner_wall, 'wall')
    g.fill(14, 1, 13, 20, 4, 13, inner_wall, 'wall')
    # ONE open doorway 2 wide x 2 high at x=14, z=10..11 (wall at z=9, 12; lintel at y=3..4)
    g.fill(14, 1, 10, 14, 2, 11, AIR)

    # --- Mezzanine Level (y=6..10): Manager's Office & Records Room ---
    # Wall along x=16 separating Mezzanine Balcony (x=14..15) from Offices (x=17..20)
    g.fill(16, 6, 3, 16, 9, 15, inner_wall, 'wall')
    # Partition wall at z=9 separating Manager's Office (z=3..8) from Records/Break Room (z=10..15)
    g.fill(17, 6, 9, 20, 9, 9, inner_wall, 'wall')
    # Manager's Office (x=17..20, z=3..8, 24 cells — Blocked Room Candidate #2!): ONE doorway at x=16, z=5..6
    g.fill(16, 6, 5, 16, 7, 6, AIR)
    # Interior observation window from Manager's Office overlooking warehouse floor
    g.set(16, 7, 3, 'glass_pane', 'glass')
    g.set(16, 7, 4, 'glass_pane', 'glass')
    g.set(16, 8, 3, 'glass_pane', 'glass')
    g.set(16, 8, 4, 'glass_pane', 'glass')
    # Records & Break Room (x=17..20, z=10..15, 24 cells — Blocked Room Candidate #3!): ONE doorway at x=16, z=12..13
    g.fill(16, 6, 12, 16, 7, 13, AIR)
    g.set(16, 7, 10, 'glass_pane', 'glass')
    g.set(16, 8, 10, 'glass_pane', 'glass')

    # ---- 6. Interior Furnishing ----
    # Main Warehouse Floor: THREE tall walkable pallet shelf rows (x=3, x=6, x=9; z=5..11)
    # 2-block-wide aisles at x=4..5, x=7..8, x=10..12, and z=12..15!
    _build_pallet_rack(g, 3, 5, 11, 'east')
    _build_pallet_rack(g, 6, 5, 11, 'east')
    _build_pallet_rack(g, 9, 5, 11, 'west')
    # Forklift / pallet jack & packing bench in north-west corner (z=3, x=3..7)
    room(g, 'storage', 3, 1, 3, 7, 4)
    g.furn(4, 1, 3, 'crafting_table')
    g.furn(5, 1, 3, 'smithing_table')
    g.furn(8, 1, 3, B('barrel', facing='south', open=False))
    # Packing station along south-east warehouse wall (z=15, x=14..16)
    g.furn(14, 1, 15, 'crafting_table')
    g.furn(15, 1, 15, B('barrel', facing='north', open=False))
    g.furn(16, 1, 15, 'stonecutter')

    # Cage Room for Valuables (x=15..20, z=3..7)
    room(g, 'storage', 15, 1, 3, 20, 7)
    # Heavy steel lockbox / valuables safe in north-east corner
    g.fill(19, 1, 3, 20, 2, 4, 'deepslate_bricks', 'furn')
    g.furn(19, 2, 4, 'iron_block')
    g.furn(18, 2, 4, B('lever', face='wall', facing='west', powered=False))
    g.furn(17, 1, 3, 'waxed_cut_copper')
    g.furn(16, 1, 3, B('anvil', facing='south'))
    g.furn(20, 1, 6, B('barrel', facing='west', open=False))
    g.furn(20, 2, 6, B('barrel', facing='west', open=False))
    g.sign(15, 2, 3, 'south', ['HIGH VALUE', 'AUTHORIZED', 'ONLY', ''], 'spruce', 'white')

    # Tool & Parts Lockup (x=15..20, z=9..12)
    room(g, 'garage', 15, 1, 9, 20, 12)
    g.furn(19, 1, 9, 'smithing_table')
    g.furn(20, 1, 9, B('grindstone', face='floor', facing='west'))
    g.furn(20, 1, 12, 'blast_furnace')
    g.furn(17, 1, 12, B('barrel', facing='north', open=False))

    # Receiving Vestibule (x=18..22, z=17..19)
    room(g, 'hall', 18, 1, 17, 22, 19)
    g.counter(22, 1, 17, 'west', 'cs')
    g.furn(22, 1, 19, B('barrel', facing='west', open=False))
    g.seat(18, 1, 19, 'east', 'spruce')
    g.furn(18, 1, 18, 'crafting_table')

    # Mezzanine Balcony (x=14..15, z=3..15) - dispatch counter, filing barrels & bench along wall (x=14 stays clear!)
    g.rug(14, 6, 5, 14, 14, 'gray')
    for z in (7, 8, 9, 10):
        g.furn(15, 6, z, 'dark_oak_planks' if z in (8, 9) else B('barrel', facing='west', open=False))
    g.furn(15, 7, 8, B('lantern', hanging=False, waterlogged=False))
    g.furn(15, 7, 10, B('barrel', facing='west', open=False))
    g.furn(14, 6, 15, B('barrel', facing='north', open=False))
    g.furn(15, 6, 15, 'crafting_table')
    g.furn(15, 6, 14, 'cartography_table')
    g.furn(15, 6, 3, B('barrel', facing='south', open=False))

    # Mezzanine Manager's Office (x=17..20, z=3..8)
    room(g, 'study', 17, 6, 3, 20, 8)
    g.furn(18, 6, 3, 'dark_oak_planks')
    g.furn(19, 6, 3, 'dark_oak_planks')
    g.furn(18, 7, 3, B('lantern', hanging=False, waterlogged=False))
    g.seat(19, 6, 4, 'north', 'dark_oak')
    g.books(20, 6, 7, 'west', 1, 3)

    # Mezzanine Records & Break Room (x=17..20, z=10..15)
    room(g, 'lounge', 17, 6, 10, 20, 15)
    g.books(20, 6, 10, 'west', 2, 3)
    g.table(18, 6, 14)
    g.seat(19, 6, 14, 'west', 'spruce')
    g.furn(20, 6, 15, 'smoker')

    # ---- 7. Yard Props (delivery van, dumpster, fence, stacked pallets, trees, bushes) ----
    # Delivery van parked parallel along the loading dock apron
    car(g, 5, 1, 23, 'east', 'van', 'white', 'rust')
    # Industrial dumpster in the east service yard
    dumpster(g, 23, 6, 'west')
    # Security fence along east service yard only (keeping north wall piers clear!)
    g.fence_line(24, 2, 24, 15, 'iron_bars')
    # Stacked outdoor shipping pallets in east service yard
    for z in (11, 12, 13):
        g.furn(23, 1, z, g.pick(B('barrel', facing='up', open=False), 'oak_planks', 'stripped_spruce_wood'))
    g.furn(23, 2, 12, B('barrel', facing='up', open=False))
    # Trees (kept clear of the front Vestibule view), bushes & concrete bollards by entry
    g.tree(1, 22)
    g.tree(24, 2)
    for tx, tz in ((1, 4), (1, 14), (24, 22), (16, 23)):
        g.bush(tx, tz)
    g.set(18, 1, 22, 'deepslate_brick_wall', 'trim')
    g.set(22, 1, 22, 'deepslate_brick_wall', 'trim')

    # ---- 8. Rooms List & Finish ----
    rooms = [
        (3, 1, 3, 13, 15),     # Main Warehouse Hall (tall shelf rows + aisles)
        (15, 1, 3, 20, 7),     # Cage Room for Valuables (30 cells, iron door + buttons)
        (15, 1, 9, 20, 12),    # Tool & Parts Lockup (24 cells, 1 door)
        (18, 1, 17, 22, 19),   # Receiving Vestibule (15 cells)
        (14, 6, 3, 15, 15),    # Mezzanine Balcony
        (17, 6, 3, 20, 8),     # Mezzanine Manager's Office (24 cells, 1 door)
        (17, 6, 10, 20, 15),   # Mezzanine Records & Break Room (24 cells, 1 door)
    ]
    return finish(
        g,
        rooms,
        cond,
        (hx0, hz0, vx1, vz1),
        12,
        loot=('utility', 'weapons', 'food', 'medical'),
    )
