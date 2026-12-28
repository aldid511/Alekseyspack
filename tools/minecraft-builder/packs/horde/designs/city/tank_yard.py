"""Fuel tank yard: three round tanks of different heights in a concrete bund, elevated catwalk with ladders, pipes, and a two-storey pump house."""
from ruin import *
import math


def _st(mat, facing, half='bottom'):
    return B(mat + '_stairs', facing=facing, half=half, shape='straight')


def _tank(g, cx, cz, r, h, body, band_y, band_mat, cap_mat='smooth_stone'):
    """Build a vertical cylindrical fuel tank with ribs, hazard band, top deck, railings, and vent."""
    x0, x1 = int(math.floor(cx - r)) - 1, int(math.ceil(cx + r)) + 1
    z0, z1 = int(math.floor(cz - r)) - 1, int(math.ceil(cz + r)) + 1
    shell_cells = []
    inner_cells = []
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            d = math.hypot(x - cx, z - cz)
            if d <= r:
                # check if on outer perimeter of the disk
                on_edge = any(math.hypot(x + dx - cx, z + dz - cz) > r for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)))
                if on_edge:
                    shell_cells.append((x, z))
                else:
                    inner_cells.append((x, z))
    # concrete plinth + tank walls + top deck
    for x, z in shell_cells + inner_cells:
        g.set(x, 1, z, 'polished_deepslate', 'core')
    for x, z in shell_cells:
        for y in range(2, h + 1):
            if y in (band_y, band_y + 1):
                b = band_mat
            elif y in (2, h):
                b = 'gray_concrete'
            else:
                b = body(x, y, z) if callable(body) else body
            g.set(x, y, z, b, 'wall')
        g.set(x, h + 1, z, 'iron_bars', 'trim')
    for x, z in inner_cells:
        g.set(x, h, z, cap_mat, 'core')
    # central pressure-relief hatch and vent stack
    ix, iz = int(round(cx)), int(round(cz))
    g.set(ix, h + 1, iz, 'polished_andesite', 'trim')
    g.set(ix, h + 2, iz, B('lightning_rod', facing='up', powered=False, waterlogged=False), 'trim')
    if r >= 3.2:
        for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            if (ix + dx, iz + dz) in inner_cells:
                g.set(ix + dx, h + 1, iz + dz, B('smooth_stone_slab', type='bottom'), 'trim')
    return shell_cells, inner_cells


def _pipe_h(g, x0, z0, x1, z1, y, mat='waxed_copper_block', support=False):
    """Run an axis-aligned pipe segment at height y, optionally with ground supports."""
    sx = 1 if x1 >= x0 else -1
    sz = 1 if z1 >= z0 else -1
    if x0 == x1:
        for z in range(z0, z1 + sz, sz):
            g.set(x0, y, z, mat, 'trim')
            if support and y > 1 and (z - z0) % 3 == 0:
                for sy in range(1, y):
                    if g.empty(x0, sy, z):
                        g.set(x0, sy, z, 'stone_brick_wall', 'trim')
    else:
        for x in range(x0, x1 + sx, sx):
            g.set(x, y, z0, mat, 'trim')
            if support and y > 1 and (x - x0) % 3 == 0:
                for sy in range(1, y):
                    if g.empty(x, sy, z0):
                        g.set(x, sy, z0, 'stone_brick_wall', 'trim')


def _ladder(g, x, z, y0, y1, facing):
    """Place a protected climbable ladder and ensure the entry above is clear."""
    for y in range(y0, y1 + 1):
        g.set(x, y, z, B('ladder', facing=facing, waterlogged=False), 'core')
    protect(g, x, y0, z, x, y1 + 2, z)


def tank_yard(cond='looted', seed=1):
    g = Grid(26, 24, 26, seed)

    # 1. Yard ground: sidewalk at front, asphalt apron, gravel/concrete inside bund
    asphalt = mix(seed + 10, 'gray_concrete', ('andesite', .22), ('gravel', .14), size=4)
    bund_floor = mix(seed + 11, 'stone', ('gravel', .28), ('cobblestone', .18), ('coarse_dirt', .12), size=3)
    for x in range(26):
        for z in range(26):
            if z >= 23 or x in (0, 25) or z == 0:
                g.set(x, 0, z, *sidewalk(g, x, z))
            elif (2 <= x <= 23 and 1 <= z <= 12) or (2 <= x <= 10 and 12 <= z <= 19):
                g.set(x, 0, z, bund_floor(x, 0, z), 'ground')
            else:
                g.set(x, 0, z, asphalt(x, 0, z), 'ground')
    # Concrete path from front sidewalk to pump house entrance
    for x in range(12, 17):
        for z in range(21, 25):
            g.set(x, 0, z, B('smooth_stone' if (x + z) % 2 else 'polished_andesite'), 'ground')
    # Small weeded gravel strips at east edge
    for z in range(14, 22):
        g.set(24, 0, z, B('coarse_dirt' if z % 2 else 'gravel'), 'ground')

    # 2. Low containment bund wall wrapping the three fuel tanks (L-shaped yard)
    bund_wall = mix(seed + 12, 'stone_bricks', ('cracked_stone_bricks', .22), ('andesite', .14), size=3)
    bund_runs = [
        (2, 1, 23, 1),    # north bund
        (2, 1, 2, 19),    # west bund
        (23, 1, 23, 13),  # east bund
        (2, 19, 10, 19),  # south bund
    ]
    for bx0, bz0, bx1, bz1 in bund_runs:
        g.fill(bx0, 1, bz0, bx1, 1, bz1, 'polished_deepslate', 'wall')
        g.fill(bx0, 2, bz0, bx1, 2, bz1, bund_wall, 'wall')
        g.fill(bx0, 3, bz0, bx1, 3, bz1, B('smooth_stone_slab', type='bottom'), 'trim')
    # Hazard yellow/black stripes along front bund wall and corners
    for x in range(3, 10):
        g.set(x, 2, 19, 'yellow_concrete' if x % 2 else 'black_concrete', 'wall')
    for x, z in ((2, 1), (23, 1), (2, 19), (23, 13)):
        g.fill(x, 1, z, x, 3, z, 'polished_andesite', 'wall')
    # Step-over stile across the south bund wall at x=5..6 so players can enter cleanly
    for x in (5, 6):
        g.set(x, 2, 19, 'polished_andesite', 'core')
        g.set(x, 3, 19, AIR)
        g.set(x, 1, 20, _st('stone_brick', 'north'), 'core')
        g.set(x, 1, 18, _st('stone_brick', 'south'), 'core')
        g.set(x, 2, 20, AIR)
        g.set(x, 2, 18, AIR)
    protect(g, 5, 0, 18, 6, 4, 20)

    # 3. Three round fuel tanks of different heights & diameters (h=15, 12, 10)
    steel_a = mix(seed + 20, 'light_gray_concrete', ('white_concrete', .14), ('polished_andesite', .08), size=3)
    steel_c = mix(seed + 21, 'white_concrete', ('light_gray_concrete', .22), ('polished_diorite', .1), size=3)
    steel_b = mix(seed + 22, 'waxed_weathered_cut_copper', ('waxed_exposed_cut_copper', .25), ('light_gray_concrete', .15), size=3)

    # Tank A (Tallest, NW): 8x8 diameter (x=4..11, z=3..10), height 15
    _tank(g, 7.5, 6.5, 3.9, 15, steel_a, band_y=8, band_mat='orange_terracotta')
    # Tank C (Medium, NE): 7x7 diameter (x=15..21, z=3..9), height 12
    _tank(g, 18.0, 6.0, 3.3, 12, steel_c, band_y=7, band_mat='cyan_terracotta')
    # Tank B (Shorter day tank, SW): 5x5 diameter (x=4..8, z=13..17), height 10
    _tank(g, 6.0, 15.0, 2.4, 10, steel_b, band_y=6, band_mat='yellow_concrete')

    # 4. Two-storey Pump House (x=10..23, z=13..21) + north manifold bay (x=10..15, z=11..13)
    px0, pz0, px1, pz1 = 10, 13, 23, 21
    brick = mix(seed + 1, 'red_terracotta', ('bricks', .32), ('terracotta', .16), size=4)
    f0, f1, top = shell(g, px0, pz0, px1, pz1, 0, brick, floors=2,
                        corner='polished_andesite', floor='polished_andesite', h=3, band='smooth_stone')
    # Base course in deepslate bricks
    g.walls(px0, 1, pz0, px1, 1, pz1, 'deepslate_bricks', 'wall')
    # Relief piers 1 block proud on all four sides
    for x in (10, 14, 19, 23):
        g.fill(x, 1, pz1 + 1, x, top, pz1 + 1, 'polished_andesite', 'wall')
        g.set(x, 1, pz1 + 1, 'polished_deepslate', 'wall')
        g.set(x, f1, pz1 + 1, 'smooth_stone', 'trim')
        g.set(x, top, pz1 + 1, 'smooth_stone', 'trim')
    for x in (10, 15, 19, 23):
        g.fill(x, 1, pz0 - 1, x, top, pz0 - 1, 'polished_andesite', 'wall')
        g.set(x, 1, pz0 - 1, 'polished_deepslate', 'wall')
    for z in (13, 17, 21):
        g.fill(px1 + 1, 1, z, px1 + 1, top, z, 'polished_andesite', 'wall')
        g.set(px1 + 1, 1, z, 'polished_deepslate', 'wall')
        g.fill(px0 - 1, 1, z, px0 - 1, top, z, 'polished_andesite', 'wall')
        g.set(px0 - 1, 1, z, 'polished_deepslate', 'wall')
    # Proud floor band & cornice ledges on all 4 sides
    for y in (f1, top):
        for x in range(px0, px1 + 1):
            if g.empty(x, y, pz1 + 1):
                g.set(x, y, pz1 + 1, B('smooth_stone_slab', type='top'), 'trim')
            if g.empty(x, y, pz0 - 1):
                g.set(x, y, pz0 - 1, B('smooth_stone_slab', type='top'), 'trim')
        for z in range(pz0, pz1 + 1):
            if g.empty(px1 + 1, y, z):
                g.set(px1 + 1, y, z, B('smooth_stone_slab', type='top'), 'trim')
            if g.empty(px0 - 1, y, z):
                g.set(px0 - 1, y, z, B('smooth_stone_slab', type='top'), 'trim')

    # Dark industrial tar-and-gravel roof surface
    roof_mat = mix(seed + 15, 'gray_concrete', ('andesite', .25), ('gravel', .18), size=3)
    g.fill(px0 + 1, top, pz0 + 1, px1 - 1, top, pz1 - 1, roof_mat, 'roof')
    # Parapet on roof (y = top + 1 = 9) + big FONT sign 'FUEL' on front with solid rear backing
    g.walls(px0, top + 1, pz0, px1, top + 1, pz1, brick, 'wall')
    for x in range(px0, px1 + 1):
        g.set(x, top + 2, pz0, B('smooth_stone_slab', type='bottom'), 'trim')
    for z in range(pz0, pz1 + 1):
        g.set(px0, top + 2, z, B('smooth_stone_slab', type='bottom'), 'trim')
        g.set(px1, top + 2, z, B('smooth_stone_slab', type='bottom'), 'trim')
    # Sign backing spans x=9..23 (z=21 front letters, z=20 solid rear panel so letters don't reverse in back view)
    g.fill(9, 1, pz1, 9, top + 1, pz1, 'polished_andesite', 'wall')
    g.fill(9, top + 1, pz1, 23, top + 5, pz1, 'gray_concrete', 'wall')
    g.fill(10, top + 1, pz1 - 1, 23, top + 5, pz1 - 1, 'polished_andesite', 'wall')
    g.set(9, top, pz1 - 1, B('polished_andesite_slab', type='top'), 'trim')
    g.fill(9, top + 1, pz1 - 1, 9, top + 5, pz1 - 1, 'polished_andesite', 'wall')
    g.fill(9, top + 6, pz1 - 1, 23, top + 6, pz1, B('smooth_stone_slab', type='bottom'), 'trim')
    sx = 9
    for ch in 'FUEL':
        for r, row in enumerate(FONT[ch]):
            for c, bit in enumerate(row):
                if bit == '1':
                    g.set(sx + c, top + 5 - r, pz1, 'yellow_concrete', 'wall')
        sx += len(FONT[ch][0]) + 1

    # Flat roof equipment on Pump House (y = top + 1 = 9)
    # Industrial exhaust box + flue stacks + floodlight mast
    g.fill(19, top + 1, 15, 21, top + 2, 17, 'light_gray_concrete', 'trim')
    for x in range(19, 22):
        for z in range(15, 18):
            g.set(x, top + 3, z, B('iron_trapdoor', facing='north', half='bottom', open=False, powered=False), 'trim')
    g.fill(12, top + 1, 15, 12, top + 3, 15, 'polished_andesite', 'trim')
    g.set(12, top + 4, 15, 'cauldron', 'trim')
    g.fill(15, top + 1, 15, 15, top + 2, 15, 'waxed_oxidized_cut_copper', 'trim')
    g.set(15, top + 3, 15, B('lightning_rod', facing='up', powered=False, waterlogged=False), 'trim')

    # Front entrance framed with steel canopy & columns (x=12..16, z=21..23)
    g.fill(13, 1, pz1, 15, 2, pz1, AIR)
    g.door(13, 1, pz1, 'north', 'dark_oak', 'left', open=True)
    g.door(14, 1, pz1, 'north', 'dark_oak', 'right', open=False)
    g.set(15, 1, pz1, 'polished_andesite', 'wall')
    g.set(15, 2, pz1, 'polished_andesite', 'wall')
    # Canopy over front doors
    for x in range(11, 18):
        g.set(x, 4, pz1 + 1, 'gray_concrete', 'trim')
        g.set(x, 4, pz1 + 2, B('smooth_stone_slab', type='top'), 'trim')
        g.set(x, 5, pz1 + 2, B('yellow_concrete' if x % 2 else 'black_concrete'), 'trim')
    for x in (11, 17):
        g.fill(x, 1, pz1 + 2, x, 4, pz1 + 2, 'iron_bars', 'trim')
        g.set(x, 1, pz1 + 2, 'polished_deepslate', 'trim')
    g.set(14, 3, pz1 + 1, B('lantern', hanging=True, waterlogged=False), 'trim')

    # Windows on all four sides with sills and heads
    for x in (11, 16, 20):
        g.window(x, f0 + 2, pz1, 2 if x != 11 else 1, 2, 'south', g.pick('ok', 'broken'),
                 sill='smooth_stone', head='polished_andesite')
    for x in (11, 15, 20):
        g.window(x, f1 + 2, pz1, 2, 2, 'south', g.pick('ok', 'broken', 'boarded'),
                 sill='smooth_stone', head='polished_andesite')
    # North windows overlooking tanks (f1 control room panorama + f0 pump window)
    g.window(16, f0 + 2, pz0, 2, 2, 'north', g.pick('ok', 'broken'), sill='smooth_stone', head='polished_andesite')
    g.window(20, f0 + 2, pz0, 2, 2, 'north', 'bars', sill='smooth_stone', head='polished_andesite')
    for x in (11, 16, 20):
        g.window(x, f1 + 2, pz0, 2, 2, 'north', g.pick('ok', 'broken'), sill='smooth_stone', head='polished_andesite')
    # East windows
    for z in (14, 18):
        g.window(px1, f0 + 2, z, 2, 2, 'east', g.pick('ok', 'broken'), sill='smooth_stone', head='polished_andesite')
        g.window(px1, f1 + 2, z, 2, 2, 'east', g.pick('ok', 'broken'), sill='smooth_stone', head='polished_andesite')
    # West windows overlooking Tank B
    g.window(px0, f1 + 2, 14, 2, 2, 'west', g.pick('ok', 'broken'), sill='smooth_stone', head='polished_andesite')
    g.window(px0, f1 + 2, 18, 2, 2, 'west', g.pick('ok', 'broken'), sill='smooth_stone', head='polished_andesite')

    # Yard door from Pump Hall into Tank Bund (north wall x=13, z=13)
    g.fill(13, 1, pz0, 13, 2, pz0, AIR)
    g.door(13, 1, pz0, 'north', 'spruce', open=True)
    # 2nd floor Control Room door out onto elevated steel catwalk (north wall x=13, y=5, z=13)
    g.fill(13, f1 + 1, pz0, 13, f1 + 2, pz0, AIR)
    g.door(13, f1 + 1, pz0, 'north', 'spruce', open=True)

    # 5. Elevated Steel Catwalk (deck at y=4, walkable air at y=5..6, rails at y=5) + Ladders
    cat_cells = set()
    # Main spine north from Control Room door (x=12..14, z=7..12)
    for x in (12, 13, 14):
        for z in range(7, 13):
            cat_cells.add((x, z))
    # Branch west toward Tank A and Tank B (x=8..12, z=11..12)
    for x in range(8, 13):
        for z in (11, 12):
            cat_cells.add((x, z))
    # Branch south alongside Tank B (x=8..9, z=13..15)
    for x in (8, 9):
        for z in range(13, 16):
            cat_cells.add((x, z))
    # Remove any cell overlapping Tank A/B/C bodies
    for x, z in list(cat_cells):
        if (math.hypot(x - 7.5, z - 6.5) <= 3.9 or
                math.hypot(x - 18.0, z - 6.0) <= 3.3 or
                math.hypot(x - 6.0, z - 15.0) <= 2.4):
            cat_cells.discard((x, z))

    for x, z in cat_cells:
        g.set(x, 4, z, 'polished_andesite', 'core')
        g.set(x, 5, z, AIR)
        g.set(x, 6, z, AIR)
    # Catwalk support columns down to ground
    for x, z in ((12, 7), (14, 7), (12, 10), (14, 10), (9, 11), (9, 15)):
        if (x, z) in cat_cells:
            for y in range(1, 4):
                g.set(x, y, z, 'andesite_wall', 'core')
    # Handrails around open catwalk edges
    for x, z in cat_cells:
        for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            nx, nz = x + dx, z + dz
            if (nx, nz) not in cat_cells and g.empty(nx, 5, nz) and not (nx == 13 and nz == 13):
                # put railing on outer edge of catwalk cell only where it won't block doorways or ladders
                pass
    # Explicit perimeter iron bar rails on catwalk so walkways stay 2-wide and clear
    for z in (7, 8, 9, 10):
        if g.empty(12, 5, z):
            pass
    for x in range(8, 12):
        g.set(x, 5, 11, 'iron_bars', 'trim')
    g.set(14, 5, 11, 'iron_bars', 'trim')
    g.set(14, 5, 12, 'iron_bars', 'trim')
    for x in (12, 13, 14):
        g.set(x, 5, 6, 'iron_bars', 'trim')
    protect(g, 8, 4, 7, 14, 6, 15)

    # Ladders:
    # (a) Ground to catwalk on south side of catwalk at (11, 12) -> attach to (11, 11) facing south?
    # Better: column at (11, 11) y=1..4, ladder at (11, 12) facing south? Wait: (11,12) is catwalk deck at y=4!
    # Put ladder on north face of Pump House at (11, 12) climbing y=1..4 onto catwalk at y=5!
    # Wait: if (11, 12) has solid block at (11, 13) (pump house wall), ladder at (11, 12) facing 'north' climbs y=1..4,
    # and we clear (11, 4, 12) -> player steps from ladder top at y=4 onto catwalk at (12, 4, 12)!
    g.set(11, 4, 12, AIR)
    g.set(11, 5, 12, AIR)
    _ladder(g, 11, 12, 1, 4, 'north')
    # (b) Catwalk to Tank A top (y=15, walkable y=16): Tank A wall is at (11, 7), ladder at (12, 7) facing 'east'
    g.set(11, 16, 7, AIR)  # opening in Tank A top rail
    _ladder(g, 12, 7, 5, 15, 'east')
    # (c) Catwalk to Tank C top (y=12, walkable y=13): Tank C wall is at (15, 7), ladder at (14, 7) facing 'west'
    g.set(15, 13, 7, AIR)  # opening in Tank C top rail
    _ladder(g, 14, 7, 5, 12, 'west')
    # (d) Catwalk to Tank B top (y=10, walkable y=11): Tank B wall is at (8, 15), ladder at (9, 15) facing 'east'
    g.set(8, 11, 15, AIR)  # opening in Tank B top rail
    _ladder(g, 9, 15, 5, 10, 'east')

    # Upper high-level catwalk bridge (y=10) connecting Tank B top (z=13) to Tank A ladder/mid-deck (z=10)
    for z in (11, 12):
        g.set(7, 10, z, 'polished_andesite', 'core')
        g.set(6, 10, z, 'polished_andesite', 'core')
        g.set(5, 11, z, 'iron_bars', 'trim')
        g.set(8, 11, z, 'iron_bars', 'trim')
    g.set(6, 11, 13, AIR)
    g.set(7, 11, 13, AIR)
    # Ladder from upper bridge (7, 11) up Tank A south face to Tank A top (y=15)
    g.set(7, 16, 10, AIR)
    _ladder(g, 7, 11, 11, 15, 'south')
    protect(g, 6, 10, 11, 7, 16, 13)

    # 6. Fuel pipes, manifolds, and valves connecting all three tanks to the Pump House
    # Ground suction pipes (y=2) into Pump House north wall (z=12..13)
    _pipe_h(g, 11, 9, 15, 9, 2, 'waxed_copper_block', support=True)
    _pipe_h(g, 15, 9, 15, 13, 2, 'waxed_copper_block', support=True)
    _pipe_h(g, 18, 9, 18, 13, 2, 'waxed_exposed_cut_copper', support=True)
    _pipe_h(g, 8, 14, 10, 14, 2, 'waxed_oxidized_cut_copper', support=True)
    # Valve handles on pipes
    for vx, vz in ((15, 11), (18, 11), (9, 14)):
        g.set(vx, 3, vz, B('lever', face='floor', facing='north', powered=False), 'trim')
    # Overhead vapor-recovery pipe bridge connecting Tank A (11, 5) to Tank C (15, 5) at y=11, plus drop into Pump House
    _pipe_h(g, 11, 5, 15, 5, 11, 'waxed_copper_block', support=False)
    for y in range(11, 13):
        g.set(15, y, 5, 'waxed_copper_block', 'trim')
    # Overhead pipe run from Tank B (8, 14) over catwalk into Pump House upper manifold (10, 14) at y=7
    _pipe_h(g, 8, 14, 10, 14, 7, 'waxed_copper_block', support=False)

    # 7. Interior Walls, Stairs, and Furnishings of the Pump House
    iw = mix(seed + 5, 'light_gray_terracotta', ('smooth_stone', .25), size=3)
    # Dividing wall at x=17 on both floors, and east split wall at z=17 on both floors
    for fy in (f0, f1):
        g.fill(17, fy + 1, 14, 17, fy + 3, 20, iw, 'wall')
        g.fill(18, fy + 1, 17, 22, fy + 3, 17, iw, 'wall')
        # Blocked-room doorways (1 wide x 2 high, wall on both sides, lintel above)
        g.fill(17, fy + 1, 15, 17, fy + 2, 15, AIR)
        g.door(17, fy + 1, 15, 'east', 'spruce', open=True)
        g.fill(17, fy + 1, 19, 17, fy + 2, 19, AIR)
        g.door(17, fy + 1, 19, 'east', 'spruce', open=False)

    # Interior stairs in Pump Hall: climb north at x=11..12 from z=18 to z=15
    steps(g, 11, 18, 'north', 1, 4, 'polished_andesite', width=2)
    for z in (16, 17, 18):
        g.set(13, f1 + 1, z, 'iron_bars', 'core')
    protect(g, 11, 0, 14, 13, 7, 19)

    # Ground floor Pump Hall (x=11..16, z=14..20)
    # Fuel pump skids placed against walls while keeping 2-wide clear walkways to all doors
    g.furn(16, 1, 14, B('blast_furnace', facing='west', lit=False))
    g.furn(16, 2, 14, 'waxed_copper_block')
    g.furn(16, 1, 17, B('blast_furnace', facing='west', lit=False))
    g.furn(16, 2, 17, 'waxed_copper_block')
    g.furn(15, 1, 17, 'iron_block')
    g.furn(15, 2, 17, B('lever', face='floor', facing='north', powered=True))
    g.furn(11, 1, 20, 'crafting_table')
    g.furn(16, 1, 20, B('barrel', facing='north', open=False))
    g.set(14, 3, 17, B('lantern', hanging=True, waterlogged=False), 'trim')

    # Ground floor NE: Tool Room (x=18..22, z=14..16, 15 cells - Blocked Room #1)
    room(g, 'garage', 18, 1, 14, 22, 16)
    g.fill(18, 1, 14, 20, 2, 16, AIR)  # keep clear walkable floor & doorway approach
    g.furn(22, 1, 14, B('anvil', facing='west'))
    g.furn(21, 1, 14, 'crafting_table')
    g.furn(22, 1, 16, B('barrel', facing='west', open=False))
    g.furn(22, 1, 15, B('grindstone', face='floor', facing='west'))

    # Ground floor SE: Valve & Electrical Room (x=18..22, z=18..20, 15 cells - Blocked Room #2)
    room(g, 'storage', 18, 1, 18, 22, 20)
    g.fill(18, 1, 18, 20, 2, 20, AIR)  # keep clear walkable floor & doorway approach
    g.furn(22, 1, 18, 'waxed_copper_block')
    g.furn(22, 2, 18, 'redstone_lamp')
    g.furn(21, 1, 20, B('blast_furnace', facing='north', lit=False))
    g.furn(22, 1, 20, B('barrel', facing='west', open=True))

    # Second floor Control Room (x=11..16, z=14..20)
    room(g, 'study', 11, 5, 14, 16, 20)
    # Clear stairwell & catwalk door approaches after room()
    g.fill(11, 5, 14, 13, 6, 15, AIR)
    g.fill(13, 5, 14, 14, 6, 15, AIR)
    g.fill(15, 5, 14, 16, 6, 16, AIR)
    # Control console facing south/west along south wall
    for x in (11, 12, 13, 14):
        g.furn(x, 5, 20, B('smooth_stone_slab', type='top'))
    g.furn(12, 6, 20, B('stonecutter', facing='north'))
    g.furn(14, 6, 20, B('lever', face='floor', facing='north', powered=False))
    g.seat(12, 5, 19, 'south', 'dark_oak')
    g.seat(14, 5, 19, 'south', 'dark_oak')
    g.set(14, 7, 17, B('lantern', hanging=True, waterlogged=False), 'trim')

    # Second floor NE: Supervisor Office (x=18..22, z=14..16, 15 cells - Blocked Room #3)
    room(g, 'study', 18, 5, 14, 22, 16)
    g.furn(21, 5, 14, B('dark_oak_slab', type='top'))
    g.seat(21, 5, 15, 'north', 'dark_oak')
    g.furn(22, 5, 16, 'chiseled_bookshelf')

    # Second floor SE: Hazmat / Sample Closet (x=18..22, z=18..20, 15 cells - Blocked Room #4)
    room(g, 'storage', 18, 5, 18, 22, 20)
    g.furn(22, 5, 18, 'cauldron')
    g.furn(21, 5, 20, B('barrel', facing='north', open=False))
    g.furn(22, 5, 20, 'iron_block')
    g.furn(22, 6, 20, 'brewing_stand')

    # Ensure 2 free cells inside every doorway
    for dx, dy, dz in ((13, 1, 20), (14, 1, 20), (13, 1, 19), (14, 1, 19),
                       (13, 1, 14), (13, 1, 15), (16, 1, 15), (18, 1, 15), (19, 1, 15),
                       (16, 1, 19), (18, 1, 19), (19, 1, 19),
                       (16, 5, 15), (18, 5, 15), (19, 5, 15),
                       (16, 5, 19), (18, 5, 19), (19, 5, 19)):
        g.fill(dx, dy, dz, dx, dy + 1, dz, AIR)

    # 8. Warning Signs & Yard Props
    # Warning signs on front bund wall, pump house entrance, and tanks
    g.sign(3, 2, 20, 'south', ['DANGER', 'FLAMMABLE', 'NO SMOKING', 'FUEL TANKS'], 'oak', 'yellow')
    g.sign(8, 2, 20, 'south', ['WARNING', 'HIGH PRESSURE', 'LINES', 'KEEP OUT'], 'oak', 'red')
    g.sign(16, 2, 22, 'south', ['PUMP HOUSE', 'AUTHORIZED', 'STAFF ONLY', ''], 'birch', 'black')
    g.sign(12, 6, 12, 'north', ['CATWALK', 'TANK 01-03', 'HARD HATS', 'REQUIRED'], 'oak', 'yellow')

    # Yard utility pickup truck parked cleanly in front-left loading area (x=2..8, z=21..23)
    car(g, 2, 1, 22, 'east', 'pickup', 'white', 'rust')

    # Perimeter hazard bollards, fence posts, dumpster, floodlight pole, and edge bushes
    for x in (19, 21, 23):
        g.set(x, 1, 23, 'polished_blackstone_wall', 'trim')
    g.fence_line(19, 23, 23, 23, 'iron_bars')
    # Yard floodlight pole at front-right corner (23, 23)
    g.fill(23, 1, 23, 23, 5, 23, 'andesite_wall', 'trim')
    g.set(23, 6, 23, B('lantern', hanging=False, waterlogged=False), 'trim')
    # Industrial dumpster on east service lane
    dumpster(g, 24, 15, 'west')
    # Scrub bushes outside the perimeter corners
    g.bush(1, 2)
    g.bush(1, 10)
    g.bush(24, 3)

    # Rooms list: Pump Hall, Tool Room, Valve Room, Control Room, Supervisor Office, Hazmat Closet
    rooms = [
        (11, 1, 14, 16, 20),
        (18, 1, 14, 22, 16),
        (18, 1, 18, 22, 20),
        (11, 5, 14, 16, 20),
        (18, 5, 14, 22, 16),
        (18, 5, 18, 22, 20),
    ]
    return finish(g, rooms, cond, (2, 1, 23, 21), top, loot=('utility', 'weapons', 'food'))
