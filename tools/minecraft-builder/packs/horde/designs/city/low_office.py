"""Three-storey corporate office block: glass vestibule lobby, open cubicle floors, two small offices and a server room per floor, stairwell to flat roof with HVAC units."""
from ruin import *
import math


def _st(mat, facing, half='bottom'):
    return B(mat + '_stairs', facing=facing, half=half, shape='straight')


def _cubicle(g, x, y, z, chair_f='north', desk_side='south'):
    """Build a compact office cubicle desk with low dividers, chair, and workstation."""
    g.furn(x, y, z, B('birch_slab', type='top'))
    g.furn(x, y + 1, z, B('heavy_weighted_pressure_plate', power=0))
    if chair_f == 'north':
        g.seat(x, y, z + 1, 'north', 'dark_oak')
    elif chair_f == 'south':
        g.seat(x, y, z - 1, 'south', 'dark_oak')
    elif chair_f == 'east':
        g.seat(x - 1, y, z, 'east', 'dark_oak')
    elif chair_f == 'west':
        g.seat(x + 1, y, z, 'west', 'dark_oak')


def _server_room(g, x0, y, z0, x1, z1):
    """Furnish a server room with raised dark floor and blinking server racks along walls."""
    g.fill(x0, y - 1, z0, x1, y - 1, z1, 'polished_deepslate', 'floor')
    room(g, 'storage', x0, y, z0, x1, z1)
    # Clear interior then build crisp server racks along north & east walls
    g.fill(x0, y, z0, x1, y + 2, z1, AIR)
    for x in (x0 + 1, x0 + 3, x1):
        g.furn(x, y, z0, 'polished_blackstone')
        g.furn(x, y + 1, z0, B('observer', facing='south', powered=False))
        g.furn(x, y + 2, z0, 'black_concrete')
    for z in (z0 + 1, z1):
        g.furn(x1, y, z, 'polished_blackstone')
        g.furn(x1, y + 1, z, 'redstone_lamp' if z == z0 + 1 else B('observer', facing='west', powered=False))
        g.furn(x1, y + 2, z, 'black_concrete')
    g.furn(x0 + 2, y, z1, B('barrel', facing='north', open=False))
    g.furn(x0 + 3, y, z1, B('smooth_stone_slab', type='top'))
    g.furn(x0 + 3, y + 1, z1, B('lever', face='floor', facing='north', powered=True))
    g.set(x0 + 2, y + 2, z0 + 2, B('lantern', hanging=True, waterlogged=False), 'trim')


def _small_office(g, x0, y, z0, x1, z1, seed_off=0):
    """Furnish a private corporate office with executive desk, chairs, shelves, and carpet."""
    room(g, 'study', x0, y, z0, x1, z1)
    g.rug(x0 + 1, y, z0 + 1, x1 - 1, z1 - 1, 'light_blue' if seed_off % 2 == 0 else 'light_gray')
    # Executive desk along east wall
    g.furn(x1, y, z0 + 1, B('dark_oak_slab', type='top'))
    g.furn(x1, y, z0 + 2, B('dark_oak_slab', type='top'))
    g.furn(x1, y + 1, z0 + 1, B('heavy_weighted_pressure_plate', power=0))
    g.seat(x1 - 1, y, z0 + 1, 'east', 'dark_oak')
    # Filing cabinet & bookshelf on north/south edge
    g.furn(x0 + 1, y, z0, 'chiseled_bookshelf')
    g.furn(x0 + 2, y, z0, B('barrel', facing='south', open=False))
    g.furn(x1, y, z1, 'potted_fern')


def _hvac_unit(g, x0, y, z0, w, d):
    """Build a commercial rooftop air conditioning / chiller unit with grilles and ducting."""
    for x in range(x0, x0 + w):
        for z in range(z0, z0 + d):
            g.set(x, y, z, 'polished_andesite', 'trim')
            g.set(x, y + 1, z, 'iron_bars' if (x in (x0, x0 + w - 1) or z == z0) else 'light_gray_concrete', 'trim')
            g.set(x, y + 2, z, B('iron_trapdoor', facing='north', half='bottom', open=False, powered=False), 'trim')


def low_office(cond='looted', seed=1):
    g = Grid(26, 26, 26, seed)

    # 1. Yard & Plaza Ground (4+ materials: sidewalk, plaza pavers, planters, parking strip)
    plaza = mix(seed + 10, 'polished_andesite', ('stone_bricks', .25), ('smooth_stone', .2), size=3)
    for x in range(26):
        for z in range(26):
            if z >= 22 or x in (0, 25) or z == 0:
                g.set(x, 0, z, *sidewalk(g, x, z))
            elif 8 <= x <= 17 and 19 <= z <= 22:
                g.set(x, 0, z, plaza(x, 0, z), 'ground')
            else:
                g.set(x, 0, z, B('stone_bricks' if (x + z) % 3 == 0 else 'andesite'), 'ground')
    # Entry walk from front sidewalk to vestibule doors
    for x in range(11, 15):
        for z in range(20, 26):
            g.set(x, 0, z, B('polished_diorite' if (x + z) % 2 else 'polished_andesite'), 'ground')

    # 2. Main 3-storey Office Shell (x=3..22, z=3..19) + projecting front lobby vestibule (x=8..17, z=20..21)
    x0, z0, x1, z1 = 3, 3, 22, 19
    wall_mat = mix(seed + 1, 'light_gray_concrete', ('polished_diorite', .24), ('calcite', .16), size=4)
    f0, f1, f2, top = shell(g, x0, z0, x1, z1, 0, wall_mat, floors=3,
                            corner='gray_concrete', floor='smooth_stone', h=3, band='polished_deepslate')
    # Base plinth in polished deepslate
    g.walls(x0, 1, z0, x1, 1, z1, 'polished_deepslate', 'wall')
    # Checkered corporate lobby floor on ground level
    g.fill(x0 + 1, 0, z0 + 1, x1 - 1, 0, z1 - 1,
           lambda x, y, z: B('polished_diorite' if (x + z) % 2 else 'polished_andesite'), 'floor')
    # Carpeted upper office floors
    for fy in (f1, f2):
        g.fill(x0 + 1, fy, z0 + 1, x1 - 1, fy, z1 - 1, 'smooth_stone', 'floor')
    # Dark tar-and-gravel commercial flat roof surface
    roof_tar = mix(seed + 15, 'gray_concrete', ('andesite', .22), ('gravel', .18), size=3)
    g.fill(x0 + 1, top, z0 + 1, x1 - 1, top, z1 - 1, roof_tar, 'roof')

    # Proud structural piers on all 4 sides (1 block proud, every 4-5 blocks)
    for x in (3, 8, 13, 17, 22):
        g.fill(x, 1, z0 - 1, x, top, z0 - 1, 'gray_concrete', 'wall')
        g.set(x, 1, z0 - 1, 'polished_deepslate', 'wall')
        if x not in (8, 13, 17):
            g.fill(x, 1, z1 + 1, x, top, z1 + 1, 'gray_concrete', 'wall')
            g.set(x, 1, z1 + 1, 'polished_deepslate', 'wall')
        else:
            # Upper-floor piers above the glass vestibule roof
            g.fill(x, f1, z1 + 1, x, top, z1 + 1, 'gray_concrete', 'wall')
    for z in (3, 7, 11, 15, 19):
        for px in (x0 - 1, x1 + 1):
            g.fill(px, 1, z, px, top, z, 'gray_concrete', 'wall')
            g.set(px, 1, z, 'polished_deepslate', 'wall')

    # Proud floor bands & cornice ledges on all 4 sides
    for y in (f1, f2, top):
        for x in range(x0, x1 + 1):
            if g.empty(x, y, z0 - 1):
                g.set(x, y, z0 - 1, B('smooth_stone_slab', type='top'), 'trim')
            if g.empty(x, y, z1 + 1) and (y > f1 or x < 8 or x > 17):
                g.set(x, y, z1 + 1, B('smooth_stone_slab', type='top'), 'trim')
        for z in range(z0, z1 + 1):
            if g.empty(x0 - 1, y, z):
                g.set(x0 - 1, y, z, B('smooth_stone_slab', type='top'), 'trim')
            if g.empty(x1 + 1, y, z):
                g.set(x1 + 1, y, z, B('smooth_stone_slab', type='top'), 'trim')

    # Projecting 1-storey Glass Lobby Vestibule & Cantilevered Canopy (x=8..17, z=20..21)
    g.fill(8, 0, 20, 17, 0, 21, lambda x, y, z: B('polished_diorite' if (x + z) % 2 else 'polished_andesite'), 'floor')
    g.fill(8, 1, 20, 17, 3, 21, AIR)
    g.fill(8, 4, 20, 17, 4, 21, 'polished_deepslate', 'roof')
    for x in (8, 17):
        g.fill(x, 1, 20, x, 3, 21, wall_mat, 'wall')
        g.set(x, 1, 20, 'polished_deepslate', 'wall')
        g.set(x, 1, 21, 'polished_deepslate', 'wall')
        g.window(x, 2, 20, 1, 2, 'west' if x == 8 else 'east', g.pick('ok', 'broken'), sill='polished_deepslate')
    # Glass front of vestibule (z=21)
    g.fill(9, 1, 21, 16, 3, 21, 'gray_concrete', 'wall')
    g.window(9, 2, 21, 2, 2, 'south', g.pick('ok', 'broken'), sill='polished_deepslate')
    g.window(14, 2, 21, 2, 2, 'south', g.pick('ok', 'broken'), sill='polished_deepslate')
    # Wide double entrance doors at x=12..13, z=21 + open archway into lobby at z=19
    g.fill(12, 1, 21, 13, 2, 21, AIR)
    g.door(12, 1, 21, 'north', 'dark_oak', 'left', open=True)
    g.door(13, 1, 21, 'north', 'dark_oak', 'right', open=True)
    g.fill(10, 1, z1, 15, 3, z1, AIR)
    # Canopy overhang at z=22 supported by quartz pillars
    g.fill(8, 4, 22, 17, 4, 22, B('smooth_stone_slab', type='top'), 'trim')
    for x in (8, 11, 14, 17):
        g.fill(x, 1, 22, x, 3, 22, B('quartz_pillar', axis='y'), 'wall')
        g.set(x, 4, 22, 'polished_deepslate', 'trim')
    g.set(12, 3, 22, B('lantern', hanging=True, waterlogged=False), 'trim')
    g.set(13, 3, 22, B('lantern', hanging=True, waterlogged=False), 'trim')
    # Railing along vestibule roof terrace
    for x in range(8, 18):
        g.set(x, 5, 21, 'iron_bars', 'trim')
    for z in (20, 21):
        g.set(8, 5, z, 'iron_bars', 'trim')
        g.set(17, 5, z, 'iron_bars', 'trim')

    # Ribbon office windows on all four sides with sills & heads
    for fy in (f0, f1, f2):
        # South front windows (skip lobby arch on f0)
        for wx, ww in ((4, 3), (9, 3), (14, 2), (18, 3)):
            if fy == f0 and wx in (9, 14):
                continue
            g.window(wx, fy + 2, z1, ww, 2, 'south', g.pick('ok', 'broken', 'ok'),
                     sill='polished_andesite', head='smooth_stone')
        # North back windows
        for wx, ww in ((4, 3), (9, 3), (14, 2), (18, 3)):
            if wx == 4 and fy > f0:
                continue  # stairwell solid corner
            g.window(wx, fy + 2, z0, ww, 2, 'north', g.pick('ok', 'broken'),
                     sill='polished_andesite', head='smooth_stone')
        # West & East ribbon windows
        for wz in (4, 8, 12, 16):
            if wz in (4, 8):
                # stairwell slit on west, full office window on east
                g.window(x0, fy + 2, wz + 1, 1, 2, 'west', 'ok', sill='polished_andesite')
            else:
                g.window(x0, fy + 2, wz, 2, 2, 'west', g.pick('ok', 'broken'),
                         sill='polished_andesite', head='smooth_stone')
            g.window(x1, fy + 2, wz, 2, 2, 'east', g.pick('ok', 'broken', 'boarded'),
                     sill='polished_andesite', head='smooth_stone')

    # 3. Flat Roof Parapet, Rooftop Stair Bulkhead, Big 'PLAZA' Sign, and Air Conditioners
    g.walls(x0, top + 1, z0, x1, top + 1, z1, wall_mat, 'wall')
    for x in range(x0, x1 + 1):
        g.set(x, top + 2, z0, B('smooth_stone_slab', type='bottom'), 'trim')
    for z in range(z0, z1 + 1):
        g.set(x0, top + 2, z, B('smooth_stone_slab', type='bottom'), 'trim')
        g.set(x1, top + 2, z, B('smooth_stone_slab', type='bottom'), 'trim')

    # Big FONT sign 'CORP' centered on front parapet with solid backing wall so letters never reverse in back view
    g.fill(x0, top + 1, z1, x1, top + 5, z1, 'polished_deepslate', 'wall')
    g.fill(x0, top + 1, z1 - 1, x1, top + 5, z1 - 1, 'light_gray_concrete', 'wall')
    g.fill(x0, top + 6, z1 - 1, x1, top + 6, z1, B('smooth_stone_slab', type='bottom'), 'trim')
    sx = 5
    for ch in 'CORP':
        for r, row in enumerate(FONT[ch]):
            for c, bit in enumerate(row):
                if bit == '1':
                    g.set(sx + c, top + 5 - r, z1, 'smooth_quartz', 'wall')
        sx += len(FONT[ch][0]) + 1

    # Rooftop Stair Bulkhead (x=3..8, z=3..10, walls y=13..15, roof y=16)
    g.walls(3, top + 1, 3, 8, top + 3, 10, wall_mat, 'wall')
    g.fill(3, top + 4, 3, 8, top + 4, 10, 'polished_deepslate', 'roof')
    g.fill(3, top + 5, 3, 8, top + 5, 10, B('smooth_stone_slab', type='bottom'), 'trim')
    g.fill(4, top + 1, 4, 7, top + 3, 9, AIR)
    # Door from stairwell onto the flat roof
    g.fill(8, top + 1, 5, 8, top + 2, 5, AIR)
    g.door(8, top + 1, 5, 'east', 'dark_oak', open=True)
    # Communications mast on bulkhead roof
    g.fill(4, top + 5, 4, 4, top + 7, 4, 'iron_bars', 'trim')
    g.set(4, top + 8, 4, B('lightning_rod', facing='up', powered=False, waterlogged=False), 'trim')

    # Commercial Air Conditioners (HVAC units) + Ductwork on flat roof (y = top + 1 = 13)
    _hvac_unit(g, 11, top + 1, 5, 4, 3)
    _hvac_unit(g, 17, top + 1, 5, 4, 3)
    _hvac_unit(g, 14, top + 1, 12, 4, 3)
    # Insulated rooftop ducts & copper chiller lines connecting HVAC units to roof risers
    g.fill(15, top + 1, 6, 16, top + 1, 6, 'waxed_copper_block', 'trim')
    g.fill(12, top + 1, 8, 12, top + 1, 13, 'smooth_stone', 'trim')
    g.fill(13, top + 1, 13, 13, top + 1, 13, 'waxed_copper_block', 'trim')
    # Roof vent exhausts
    for vx, vz in ((10, 15), (20, 15)):
        g.set(vx, top + 1, vz, 'polished_andesite', 'trim')
        g.set(vx, top + 2, vz, B('iron_trapdoor', facing='north', half='bottom', open=False, powered=False), 'trim')

    # 4. Continuous Switchback Stairwell (x=4..7, z=4..10) from Floor 1 -> 2 -> 3 -> Roof
    iw = mix(seed + 5, 'light_gray_concrete', ('calcite', .2), size=3)
    for fy in (f0, f1, f2):
        # Enclose stairwell on east (x=8) and south (z=11)
        g.fill(8, fy + 1, 4, 8, fy + 3, 10, iw, 'wall')
        g.fill(4, fy + 1, 11, 8, fy + 3, 11, iw, 'wall')
    # Stair flights:
    # Floor 1 -> Floor 2: north at x=4..5, z=9..6
    steps(g, 4, 9, 'north', 1, 4, 'polished_andesite', width=2)
    # Floor 2 -> Floor 3: south at x=6..7, z=6..9
    steps(g, 6, 6, 'south', 5, 4, 'polished_andesite', width=2)
    # Floor 3 -> Roof: north at x=4..5, z=9..6
    steps(g, 4, 9, 'north', 9, 4, 'polished_andesite', width=2)

    # Stairwell landings & safety railings + doorways onto each floor
    # Floor 1 entry into stairwell from lobby/hall (south wall x=4..5, z=11)
    g.fill(4, 1, 11, 5, 2, 11, AIR)
    # Floor 2 exit from north landing (east wall x=8, z=4..5)
    g.fill(8, 5, 4, 8, 6, 5, AIR)
    g.door(8, 5, 4, 'east', 'birch', open=True)
    # Floor 3 exit from south landing (east wall x=8, z=10)
    g.fill(8, 9, 10, 8, 10, 10, AIR)
    g.door(8, 9, 10, 'east', 'birch', open=True)
    # Ensure landings at Floor 2 (z=4..5) and Floor 3 (z=10) and Roof (z=4..5) are solid
    g.fill(4, 4, 4, 7, 4, 5, 'smooth_stone', 'core')
    g.fill(4, 8, 10, 7, 8, 10, 'smooth_stone', 'core')
    g.fill(4, 12, 4, 7, 12, 5, 'smooth_stone', 'core')
    # Protect entire stairwell core
    protect(g, 3, 0, 3, 8, 16, 11)

    # 5. Interior Partitions & Furnishings on all 3 Storeys
    # East wing on EVERY floor: Server Room (z=4..7), Small Office A (z=9..12), Small Office B (z=14..18)
    rooms = []
    for fl_idx, fy in enumerate((f0, f1, f2)):
        ay = fy + 1
        # Corridor wall at x=16, cross walls at z=8 and z=13
        g.fill(16, ay, 4, 16, ay + 2, 18, iw, 'wall')
        g.fill(17, ay, 8, 21, ay + 2, 8, iw, 'wall')
        g.fill(17, ay, 13, 21, ay + 2, 13, iw, 'wall')
        # Single doorways (1 wide x 2 high, wall on both sides, lintel above) -> 9 Blocked-Room candidates!
        for dz, opn in ((5, True), (10, True), (16, False)):
            g.fill(16, ay, dz, 16, ay + 1, dz, AIR)
            g.door(16, ay, dz, 'east', 'birch', open=opn)

        # Furnish the 3 east-wing rooms on this floor
        _server_room(g, 17, ay, 4, 21, 7)
        _small_office(g, 17, ay, 9, 21, 12, seed_off=fl_idx)
        _small_office(g, 17, ay, 14, 21, 18, seed_off=fl_idx + 1)

        # Clear 2 cells inside every east-wing doorway
        for dz in (5, 10, 16):
            g.fill(15, ay, dz, 15, ay + 1, dz, AIR)
            g.fill(17, ay, dz, 18, ay + 1, dz, AIR)

        rooms.extend([
            (17, ay, 4, 21, 7),    # Server room (20 cells)
            (17, ay, 9, 21, 12),   # Small office A (20 cells)
            (17, ay, 14, 21, 18),  # Small office B (25 cells)
        ])

    # Floor 1 Main Area: Corporate Lobby (z=12..18) + Open Cubicles (x=9..15, z=4..11)
    # Reception desk facing the front entrance
    for x in range(10, 15):
        g.furn(x, 1, 15, 'quartz_bricks' if x in (10, 14) else 'dark_oak_planks')
        g.furn(x, 2, 15, B('smooth_stone_slab', type='bottom'))
    g.furn(12, 2, 15, B('stonecutter', facing='south'))
    g.seat(12, 1, 14, 'south', 'dark_oak')
    g.sign(12, 1, 16, 'south', ['', 'RECEPTION', 'SIGN IN', ''], 'dark_oak', 'white')
    # Lobby waiting lounge along west wall (x=4..6, z=14..18)
    g.rug(5, 1, 15, 7, 17, 'blue')
    for z in (14, 15, 16):
        g.seat(4, 1, z, 'east', 'dark_oak')
    g.table(6, 1, 15)
    g.furn(4, 1, 18, 'potted_azalea_bush')
    g.furn(15, 1, 18, 'potted_azalea_bush')
    # Ground floor cubicle row (x=10..13, z=5..10) leaving 2-wide aisle at x=14..15
    g.fill(10, 1, 7, 13, 1, 7, 'light_gray_wool', 'furn')
    g.fill(10, 2, 7, 13, 2, 7, 'light_gray_stained_glass_pane', 'furn')
    for cx in (10, 12):
        _cubicle(g, cx, 1, 6, chair_f='south')
        _cubicle(g, cx, 1, 8, chair_f='north')
    g.furn(10, 1, 4, 'chiseled_bookshelf')
    g.furn(11, 1, 4, B('barrel', facing='south', open=False))
    # Clear front doors & stairwell approach
    g.fill(11, 1, 16, 14, 2, 20, AIR)
    g.fill(4, 1, 12, 6, 2, 13, AIR)
    rooms.extend([
        (4, 1, 12, 15, 18),  # Lobby
        (9, 1, 4, 15, 11),   # Ground cubicle bullpen
    ])

    # Floor 2 & Floor 3 Open Office Floors with Cubicles + Break / Copy Nook
    for fy in (f1, f2):
        ay = fy + 1
        # Two cubicle banks in open floor (x=10..13, z=6..15), leaving 2-wide walkways all around
        for div_z in (7, 13):
            g.fill(10, ay, div_z, 13, ay, div_z, 'light_gray_wool', 'furn')
            g.fill(10, ay + 1, div_z, 13, ay + 1, div_z, 'light_gray_stained_glass_pane', 'furn')
            for cx in (10, 12):
                _cubicle(g, cx, ay, div_z - 1, chair_f='south')
                _cubicle(g, cx, ay, div_z + 1, chair_f='north')
        # Shared printer/copier & filing along south wall
        g.furn(10, ay, 18, 'smooth_stone')
        g.furn(10, ay + 1, 18, B('iron_trapdoor', facing='north', half='bottom', open=False, powered=False))
        g.furn(11, ay, 18, 'chiseled_bookshelf')
        g.furn(12, ay, 18, B('barrel', facing='north', open=False))
        # Break nook in SW corner (x=4..7, z=13..18)
        room(g, 'kitchenette', 4, ay, 13, 7, 18)
        g.furn(4, ay, 18, 'cauldron')
        g.furn(5, ay, 18, 'quartz_block')
        g.furn(5, ay + 1, 18, 'light_blue_stained_glass')  # water cooler
        g.furn(6, ay, 18, 'crafting_table')
        g.furn(6, ay + 1, 18, 'brewing_stand')  # coffee maker
        # Overhead office lights
        for lx, lz in ((11, 5), (11, 11), (11, 16), (6, 15)):
            g.set(lx, ay + 2, lz, B('lantern', hanging=True, waterlogged=False), 'trim')
        # Ensure stairwell doorways are clear
        g.fill(9, ay, 4, 10, ay + 1, 5, AIR)
        g.fill(9, ay, 9, 10, ay + 1, 11, AIR)
        rooms.extend([
            (9, ay, 4, 15, 18),   # Open cubicle floor
            (4, ay, 12, 8, 18),   # Break & copy lounge
        ])

    # 6. Exterior Landscaping, Directory Sign, Planters, Benches, Car, Dumpster
    # Raised landscaped planters framing the entrance plaza (kept at z=20 so z=21 stays clear of the car)
    for px0, px1 in ((3, 6), (19, 22)):
        for x in range(px0, px1 + 1):
            g.set(x, 0, 20, B('grass_block', snowy=False), 'ground')
            if x in (px0, px1):
                g.set(x, 1, 20, B('stone_brick_slab', type='bottom'), 'trim')
            else:
                g.bush(x, 20)
    # Street trees on back/side edges
    g.tree(1, 21)
    g.bush(1, 10)
    g.bush(24, 14)
    # Corporate directory sign by front doors
    g.sign(10, 2, 22, 'south', ['PEACHTREE', 'CORP', 'SUITES', '100 - 300'], 'dark_oak', 'white')
    # Park benches along front plaza
    g.seat(5, 1, 23, 'north', 'dark_oak')
    g.seat(6, 1, 23, 'north', 'dark_oak')
    # Parked sedan in front-right parking bay (x=18..24, z=22..24)
    car(g, 18, 1, 23, 'east', 'sedan', 'blue', 'rust')
    # Service dumpster at back alley
    dumpster(g, 13, 1, 'south')

    return finish(g, rooms, cond, (x0, z0, x1, z1), top, loot=('utility', 'medical', 'food'))
