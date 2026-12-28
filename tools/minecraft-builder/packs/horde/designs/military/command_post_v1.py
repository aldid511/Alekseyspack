"""Military command post on a city block (47x47, limit 53x53).
Two large command tents joined by a covered way, map tables, radios, tall radio mast with lamp,
two generators, sandbag perimeter, and one army truck.
"""
from kit import AIR, B, Kit
from parts import *
import loot


def _hazard_pillar(g, x, z, h=4):
    """Black-and-yellow striped military gate/corner post."""
    for y in range(1, h + 1):
        g.set(x, y, z, B('yellow_concrete') if y % 2 else B('black_concrete'))
    g.set(x, h + 1, z, B('smooth_stone_slab', type='bottom'))


def _large_command_tent(g, x0, z0, x1, z1, torn=0.14):
    """Build a 9-wide large green army command tent spanning (x0..x1, z0..z1) along z.
    Uses army green wool/terracotta with dark structural ribs, timber floor, hanging lamps,
    and open south doorway.
    """
    cx = (x0 + x1) // 2
    W = B('green_wool')
    R = B('green_terracotta')
    fl = [B('spruce_planks')] * 4 + [B('packed_mud')] * 2

    for z in range(z0, z1 + 1):
        rib = (z - z0) % 4 == 0
        for x in range(x0, x1 + 1):
            dx = abs(x - cx)
            g.set(x, 0, z, g.pick(fl))
            for y in range(1, 7):
                g.set(x, y, z, AIR)
            # Pitched canvas roof profile (9 wide -> dx in 0..4)
            ry = 3 if dx == 4 else 4 if dx == 3 else 5 if dx >= 1 else 6
            if rib or g.noise(x, 0, z, 3.2) > 0.08 + torn:
                g.set(x, ry, z, R if rib else W)
            # Side walls at dx == 4
            if dx == 4:
                for y in (1, 2):
                    if y == 2 and not rib and (z - z0) % 2 == 1:
                        g.set(x, y, z, B('gray_stained_glass_pane'))
                    else:
                        g.set(x, y, z, R if rib else W)
        # End gable walls (south z1 has wide 3-block doorway; north z0 is closed with smaller flap)
        if z in (z0, z1):
            for x in range(x0 + 1, x1):
                dx = abs(x - cx)
                lim = 3 if dx == 3 else 4 if dx >= 1 else 5
                for y in range(1, lim + 1):
                    if z == z1 and dx <= 1 and y <= 3:
                        continue  # wide south entrance
                    if z == z0 and dx == 0 and y <= 2:
                        continue  # rear escape flap
                    g.set(x, y, z, W)
        # Interior ridge pole & hanging lamps on ribs
        if rib and z0 < z < z1:
            g.set(cx, 5, z, B('spruce_fence'))
            g.set(cx, 4, z, B('lantern', hanging='true'))


def _covered_way(g, x0, x1, zc):
    """Canvas covered walkway connecting two tents along x (5 wide: zc-2..zc+2, interior zc-1..zc+1)."""
    W = B('green_wool')
    R = B('green_terracotta')
    fl = [B('spruce_planks')] * 4 + [B('packed_mud')]
    for x in range(x0, x1 + 1):
        rib = (x - x0) % 3 == 0
        for z in range(zc - 2, zc + 3):
            dz = abs(z - zc)
            g.set(x, 0, z, g.pick(fl))
            for y in range(1, 5):
                g.set(x, y, z, AIR)
            if dz == 2:
                g.set(x, 1, z, R if rib else W)
                g.set(x, 2, z, B('gray_stained_glass_pane') if not rib else R)
                g.set(x, 3, z, R if rib else W)
            elif dz == 1:
                g.set(x, 4, z, R if rib else W)
            else:
                g.set(x, 4, z, B('light_gray_wool') if not rib else R)
        if rib and x0 < x < x1:
            g.set(x, 3, zc, B('lantern', hanging='true'))

    # Open 3-wide connecting doorways into both tents at x0-1 and x1+1
    for ex in (x0 - 1, x1 + 1):
        for z in range(zc - 1, zc + 2):
            for y in (1, 2, 3):
                g.set(ex, y, z, AIR)


def _radio_mast(g, cx, cz, h=19):
    """Tall military lattice radio mast with black-and-yellow hazard bands, guy wires, and beacon lamp."""
    g.fill(cx - 2, 0, cz - 2, cx + 2, 0, cz + 2, B('smooth_stone'))
    # Heavy concrete base plinth
    for dx in (-1, 0, 1):
        for dz in (-1, 0, 1):
            g.set(cx + dx, 1, cz + dz, B('polished_deepslate'))
    # Lower 3x3 steel lattice (y=2..9)
    for y in range(2, 10):
        for dx, dz in ((-1, -1), (1, -1), (-1, 1), (1, 1)):
            g.set(cx + dx, y, cz + dz, B('iron_bars'))
        if y in (4, 8):
            for dx, dz in ((0, -1), (0, 1), (-1, 0), (1, 0)):
                g.set(cx + dx, y, cz + dz, B('iron_bars'))
        g.set(cx, y, cz, B('yellow_concrete') if y == 6 else B('polished_deepslate_wall'))
    # Upper slender mast (y=10..h-2) with black-and-yellow warning collars & crossbars
    for y in range(10, h - 1):
        if y in (12, 16):
            g.set(cx, y, cz, B('yellow_concrete'))
            for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                g.set(cx + dx, y, cz + dz, B('iron_bars'))
        elif y in (13, 17):
            g.set(cx, y, cz, B('black_concrete'))
        else:
            g.set(cx, y, cz, B('polished_deepslate_wall'))
    # Top lamp & aircraft warning beacon
    g.set(cx, h - 1, cz, B('ochre_froglight', axis='y'))
    g.set(cx, h, cz, B('red_stained_glass'))
    g.set(cx, h + 1, cz, B('iron_bars'))
    # Four corner anchor bollards
    for dx, dz in ((-2, -2), (2, -2), (-2, 2), (2, 2)):
        g.set(cx + dx, 1, cz + dz, B('polished_blackstone_wall'))


def _radio_bank(g, x, z0, z1, facing='east'):
    """Military radio console bank along z."""
    for z in range(z0, z1 + 1):
        g.set(x, 1, z, B('polished_deepslate') if z % 2 == 0 else B('iron_block'))
        if z % 2 == 0:
            g.set(x, 2, z, B('observer', facing=facing))
        else:
            g.set(x, 2, z, B('redstone_lamp', lit='false'))


def command_post():
    """Overrun army command post on a 47x47 city block."""
    g = Kit('command_post', 97)

    # 47x47 city block: x in -23..23, z in -23..23
    g.pave(-23, -23, 23, 23, WALK, WALK_WORN, s=5, cut=0.65)
    g.pave(-21, -21, 21, 21, YARD, SOIL, s=6, cut=0.54)
    g.pave(-16, -16, 16, 13, CONC, WALK_WORN, edge=0.6, s=5, cut=0.64)
    # Gravel/muddy vehicle apron from south gate to the east truck unloading bay
    g.pave(-4, 3, 17, 21, TRACK, TRACK_WORN, edge=0.55)

    # --- Two Large Command Tents Joined by a Covered Way (H-shape from above) ---
    # West Operations & Briefing Tent: x=-14..-6, z=-12..2
    _large_command_tent(g, -14, -12, -6, 2, torn=0.13)
    # East Comms & Quartermaster Tent: x=2..10, z=-12..2
    _large_command_tent(g, 2, -12, 10, 2, torn=0.16)
    # Covered Way joining them: x=-5..1, z=-7..-3 (interior z=-6..-4)
    _covered_way(g, -5, 1, -5)

    # Torn east escape flap on the East Tent
    for z in (-1, 0):
        for y in (1, 2):
            g.set(10, y, z, AIR)

    # --- West Tent Interior: Tactical Map Table, Command Radios, Gun Safe, Military Crate ---
    # Big tactical map table at x=-11..-9, z=-8..-4
    for x in (-11, -10, -9):
        for z in (-8, -7, -6, -5, -4):
            g.set(x, 1, z, B('spruce_slab', type='top'))
            if x == -10 and z in (-7, -6, -5):
                g.set(x, 2, z, B('red_carpet') if z == -6 else B('yellow_carpet'))
            elif (x + z) % 2 == 0:
                g.set(x, 2, z, B('green_carpet'))
            else:
                g.set(x, 2, z, B('gray_carpet'))
    g.set(-9, 2, -4, B('lantern', hanging='false'))
    # Briefing chairs around the map table
    for z in (-7, -5):
        g.stair(-12, 1, z, 'spruce', 'east')
        g.stair(-8, 1, z, 'spruce', 'west')

    # Command radio wall on NW inside
    _radio_bank(g, -13, -10, -8, 'east')
    desk(g, -8, 1, -11, 'south')
    g.barrel(-7, 1, -11)
    # Containers in West Tent: gun_safe + military_crate #1
    loot.container(g, -13, 1, -11, 'gun_safe', 'east')
    loot.container(g, -13, 1, -2, 'military_crate', 'east')  # 2 long: uses (-13,-2) & (-13,-1)

    # --- East Tent Interior: Comms Consoles, Second Map Desk, Cots, Meds, Military Crate #2 ---
    _radio_bank(g, 9, -11, -7, 'west')
    for z in (-10, -8):
        g.stair(7, 1, z, 'spruce', 'east')
    # Secondary comms/logistics table in center of East Tent
    for z in (-10, -9, -8):
        g.set(5, 1, z, B('spruce_slab', type='top'))
    g.set(5, 2, -9, B('yellow_carpet'))
    g.set(5, 2, -10, B('lantern', hanging='false'))
    # Officer cots & field medical station in south half
    g.bed(4, 1, -1, 'west', 'green')
    g.bed(4, 1, 1, 'west', 'green')
    g.set(8, 1, 1, B('cauldron'))
    g.set(9, 1, 1, B('smooth_quartz_slab', type='top'))
    g.set(9, 2, 1, B('brewing_stand', has_bottle_0='true', has_bottle_1='false', has_bottle_2='true'))
    # Containers in East Tent: medical_chest + military_crate #2
    loot.container(g, 8, 1, -1, 'medical_chest', 'west')
    loot.container(g, 4, 1, -11, 'military_crate', 'south')  # 2 long: uses (4,-11) & (3,-11)

    # --- Tall Radio Mast with Lamp (North-Center between the tents) ---
    _radio_mast(g, -2, -16, h=19)
    # Cable conduit from mast into the covered way
    for z in range(-14, -7):
        g.set(-2, 0, z, B('polished_deepslate'))

    # --- Two Generators & Fuel Bay (South-West Quadrant) ---
    g.fill(-17, 0, 5, -10, 0, 12, B('smooth_stone'))
    sandbags(g, line(-17, 12, -10, 12) + line(-17, 5, -17, 11), h=2)
    generator(g, -15, 7)
    generator(g, -15, 10)
    g.barrel(-11, 1, 10)
    g.barrel(-11, 1, 11)
    g.set(-12, 1, 11, B('red_concrete'))
    g.set(-12, 1, 10, B('red_concrete'))
    pallets(g, -12, 6, 2)

    # --- One Army Truck in East Unloading Bay ---
    # k=0 facing south: 5 wide x 13 long -> x=13..17, z=0..12
    g.paste(army_truck(91, cover=True, load=True, wreck=0.20), 15, 0, 6, 0)
    pallets(g, 13, -3, 2)
    g.barrel(16, 1, -2)
    g.barrel(16, 1, -3)
    g.barrel(16, 2, -2)
    # Staging crates & fuel cans near south-east exit ahead of truck
    pallets(g, 13, 15, 2)
    g.barrel(16, 1, 15)
    g.set(16, 1, 16, B('red_concrete'))

    # Field satellite dish relay beside the East Comms Tent
    g.set(12, 1, -10, B('polished_deepslate'))
    g.set(12, 2, -10, B('polished_deepslate_wall'))
    for dz in (-1, 0, 1):
        g.set(13, 3, -10 + dz, B('smooth_stone_slab', type='top'))
    g.set(12, 3, -10, B('iron_block'))
    g.set(14, 4, -10, B('iron_bars'))

    # --- Sandbag + Chainlink Perimeter (Distinct from Hesco Forts) ---
    # Chainlink outer ring at +-19 with South Gate (x=-4..4) and West Breach (z=-4..3)
    fence_pts = (
        line(-19, 19, -5, 19) +
        line(5, 19, 19, 19) +
        line(19, -19, 19, 18) +
        line(-19, -19, 18, -19) +
        line(-19, -18, -19, -5) +
        line(-19, 4, -19, 18)
    )
    chainlink(g, fence_pts, h=3, broken=0.14)
    # Inner sandbag breastwork backing the perimeter along intact flanks
    sandbags(g, line(-18, 18, -6, 18) + line(6, 18, 18, 18), h=2, gaps=0.1)
    sandbags(g, line(18, -18, 18, 17), h=2, gaps=0.12)
    sandbags(g, line(-18, -18, 17, -18), h=2, gaps=0.12)
    sandbags(g, line(-18, -17, -18, -6) + line(-18, 5, -18, 17), h=2, gaps=0.15)
    coil(g, line(-16, 20, -6, 20) + line(6, 20, 16, 20) + line(20, -16, 20, 16) + line(-16, -20, 16, -20))

    # --- South Main Gate & Forward Sandbag Gun Nest ---
    _hazard_pillar(g, -4, 19, 4)
    _hazard_pillar(g, 4, 19, 4)
    for x in range(-4, 5):
        g.set(x, 5, 19, B('yellow_concrete') if x % 2 == 0 else B('black_concrete'))
    g.sign(-1, 5, 20, 'south', ['COMMAND POST', 'HQ SECTOR 4', 'CLEARANCE RED'], glow=True)
    g.sign(1, 5, 20, 'south', ['QUARANTINE', 'AUTHORITY', 'NO CIVILIANS'], glow=True)

    jersey(g, -4, 15, 'x', 4)
    jersey(g, 2, 15, 'x', 4)

    # Central-south sandbag firing bunker guarding the HQ tents (open north for easy access)
    sandbags(g, line(-3, 10, 3, 10) + line(-3, 8, -3, 9) + line(3, 8, 3, 9), h=2)
    g.set(0, 1, 9, B('polished_deepslate_wall'))
    g.set(0, 2, 9, B('dispenser', facing='south'))
    loot.container(g, -2, 1, 8, 'ammo_box', 'north')

    # --- West Overrun Breach (x=-19, z=-4..3): Crashed Sedan & Fallen Sandbags ---
    g.rubble(-18, 1, -4, 2, [B('packed_mud'), B('mud_bricks'), B('coarse_dirt')], 2)
    g.rubble(-18, 1, 3, 2, [B('packed_mud'), B('mud_bricks'), B('coarse_dirt')], 2)
    g.swap(['grass_block', 'dirt', 'stone', 'andesite', 'light_gray_concrete'],
           [B('black_concrete_powder'), B('gray_concrete_powder'), B('coarse_dirt')],
           0.72, (-21, 0, -5, -15, 0, 4), 3, 0.45)
    g.paste(car('white', 0.55, 92, 'sedan'), -19, 0, -1, 3)  # crashed heading east through fence
    g.set(-16, 1, 1, B('skeleton_skull', rotation='3'))
    g.set(-17, 1, -3, B('skeleton_skull', rotation='10'))
    g.set(2, 1, 13, B('skeleton_skull', rotation='14'))

    # --- Floodlights, Perimeter Signs & Trees ---
    flood_light(g, -7, 8, 7)
    flood_light(g, 8, 8, 7)
    flood_light(g, 13, -14, 7)

    g.tree(-16, 1, -16, 4)
    g.tree(15, 1, -16, 5, dead=True)

    # Weathering
    g.vines(0.26, 5, 0.65)
    g.grow(0.14)
    # Keep upper radio mast & beacon clear of hanging vines
    for x in range(-4, 1):
        for z in range(-18, -13):
            for y in range(10, 22):
                b = g.cells.get((x, y, z))
                if b and b[0] == 'minecraft:vine':
                    g.set(x, y, z, AIR)

    # Zombies: 5 containers add ~4-5 auto guards; add 13 sleepers -> target 13-16 total (spec: 10-18)
    g.sleepers((-13, 1, -11, -7, 1, 1), 3, (('walker', 4), ('armored', 4)), indoor=True)
    g.sleepers((3, 1, -11, 9, 1, 1), 3, (('walker', 5), ('armored', 3)), indoor=True)
    g.sleepers((-16, 1, 3, 16, 1, 17), 5, (('walker', 5), ('armored', 2), ('runner', 2)))
    g.sleepers((-20, 1, -5, -14, 1, 4), 2, (('walker', 6), ('runner', 2)))
    return g.finish()
