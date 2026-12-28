"""Military command post on a city block (45x45, front to south)."""
from kit import AIR, B, DIRS, Kit
from parts import *
import access
import loot


def _gate_post(g, x, z, h=4):
    """Black-and-yellow striped military gate post with stone cap."""
    for y in range(1, h + 1):
        g.set(x, y, z, B('yellow_concrete') if y % 2 else B('black_concrete'))
    g.set(x, h + 1, z, B('smooth_stone_slab', type='bottom'))


def _warning_board(g, x, z, facing='south', lines_l=None, lines_r=None):
    """2-wide black-and-yellow quarantine warning board on timber posts."""
    for dx in (0, 1):
        g.set(x + dx, 1, z, B('spruce_fence'))
        g.set(x + dx, 2, z, B('spruce_fence'))
        g.set(x + dx, 3, z, B('yellow_concrete'))
        g.set(x + dx, 4, z, B('black_concrete') if dx == 0 else B('yellow_concrete'))
    dz = 1 if facing == 'south' else -1
    if lines_l:
        g.sign(x, 3, z + dz, facing, lines_l, glow=True)
    if lines_r:
        g.sign(x + 1, 3, z + dz, facing, lines_r, glow=False)


def _large_command_tent(g, cx, z0, z1, seed, floor_mats, torn=0.08,
                        open_east_z=None, open_west_z=None,
                        open_south=True, open_north=False):
    """Build a large 9-wide (cx-4..cx+4) green command tent spanning z0..z1.
    Includes wooden plank floor, tall arched olive canvas roof with structural ribs,
    side windows, hanging lamps, and wide side openings for the covered way.
    """
    r = g.rng
    G = [B('green_wool')] * 4 + [B('green_terracotta')] * 2
    RIB = B('gray_terracotta')
    WALL_WIN = B('gray_stained_glass_pane')

    for z in range(z0, z1 + 1):
        rib = (z - z0) % 4 == 0
        for dx in range(-4, 5):
            x = cx + dx
            g.set(x, 0, z, g.pick(floor_mats))
            for y in range(1, 7):
                g.set(x, y, z, AIR)
            # Arched roof profile: y=3 at +-4, y=4 at +-3, y=5 at +-2, y=6 at -1..1
            ry = 3 if abs(dx) == 4 else 4 if abs(dx) == 3 else 5 if abs(dx) == 2 else 6
            if rib or g.noise(x + seed * 7, 0, z, 3.2) > 0.08 + torn:
                g.set(x, ry, z, RIB if rib else g.pick(G))
            # Side walls at dx == +-4 (y=1..2)
            if abs(dx) == 4:
                in_east_gap = (dx == 4 and open_east_z is not None and open_east_z[0] <= z <= open_east_z[1])
                in_west_gap = (dx == -4 and open_west_z is not None and open_west_z[0] <= z <= open_west_z[1])
                if not in_east_gap and not in_west_gap:
                    for y in (1, 2):
                        if y == 2 and not rib and (z - z0) % 2 == 1:
                            g.set(x, y, z, WALL_WIN)
                        else:
                            g.set(x, y, z, RIB if rib else g.pick(G))
            # End walls at z0 (north) and z1 (south)
            if z in (z0, z1) and abs(dx) <= 3:
                lim = 3 if abs(dx) == 3 else 4 if abs(dx) == 2 else 5
                is_door = False
                if z == z1 and open_south and abs(dx) <= 1:
                    is_door = True
                if z == z0 and open_north and abs(dx) <= 1:
                    is_door = True
                for y in range(1, lim + 1):
                    if is_door and y <= 3:
                        continue
                    g.set(x, y, z, RIB if abs(dx) == 2 and y <= 3 else g.pick(G))
        if rib and z0 < z < z1:
            g.set(cx, 5, z, B('chain', axis='y'))
            g.set(cx, 4, z, B('lantern', hanging='true') if r.random() < 0.5 else B('redstone_lamp', lit='false'))


def _covered_way(g, x0, x1, z0, z1, floor_mats):
    """Covered green canvas corridor joining the two command tents."""
    G = [B('green_wool')] * 3 + [B('green_terracotta')]
    RIB = B('light_gray_terracotta')
    for x in range(x0, x1 + 1):
        rib = (x - x0) % 3 == 0
        for z in range(z0, z1 + 1):
            g.set(x, 0, z, g.pick(floor_mats))
            for y in range(1, 6):
                g.set(x, y, z, AIR)
            dz = abs(z - (z0 + z1) // 2)
            if z in (z0, z1):
                g.set(x, 1, z, B('spruce_fence') if not rib else B('stripped_spruce_log', axis='y'))
                g.set(x, 2, z, B('gray_stained_glass_pane') if not rib else B('stripped_spruce_log', axis='y'))
                g.set(x, 3, z, RIB if rib else g.pick(G))
            else:
                ry = 4 if dz == 1 else 5
                g.set(x, ry, z, RIB if rib else g.pick(G))
    mx, mz = (x0 + x1) // 2, (z0 + z1) // 2
    for lx in (mx - 3, mx + 3):
        g.set(lx, 4, mz, B('chain', axis='y'))
        g.set(lx, 3, mz, B('lantern', hanging='true'))


def _comms_mast(g, x, z, h=17):
    """Tall lattice radio mast on a concrete footing with red aircraft warning lamp at the top."""
    g.fill(x - 1, 0, z - 1, x + 1, 0, z + 1, B('smooth_stone'))
    g.fill(x - 1, 1, z - 1, x + 1, 1, z + 1, B('polished_andesite_slab', type='bottom'))
    g.set(x, 1, z, B('polished_deepslate'))
    g.set(x, 2, z, B('polished_deepslate'))
    for dx, dz in ((-1, 0), (1, 0), (0, -1), (0, 1)):
        g.set(x + dx, 1, z + dz, B('polished_deepslate_wall'))
        g.set(x + dx, 2, z + dz, B('iron_bars'))
    for y in range(3, h):
        g.set(x, y, z, B('andesite_wall') if y < 8 else B('iron_bars'))
        if y in (8, 12):
            for dx, dz in ((-1, 0), (1, 0), (0, -1), (0, 1)):
                g.set(x + dx, y, z + dz, B('iron_bars'))
        if y == 14:
            for dx in (-2, -1, 1, 2):
                g.set(x + dx, y, z, B('iron_bars'))
            for dz in (-2, -1, 1, 2):
                g.set(x, y, z + dz, B('iron_bars'))
            g.set(x + 2, y + 1, z, B('lightning_rod', facing='up', powered='false'))
            g.set(x - 2, y + 1, z, B('lightning_rod', facing='up', powered='false'))
    g.set(x, h, z, B('ochre_froglight', axis='y'))
    for dx, dz in ((-1, 0), (1, 0), (0, -1), (0, 1)):
        g.set(x + dx, h, z + dz, B('red_stained_glass_pane'))
    g.set(x, h + 1, z, B('red_stained_glass'))
    g.set(x, h + 2, z, B('lightning_rod', facing='up', powered='false'))


def _radio_station(g, x, z, facing='south'):
    """Field radio desk with transmitter blocks and antenna."""
    desk(g, x, 1, z, facing, 'polished_andesite')
    g.set(x, 2, z, B('observer', facing=facing, powered='false'))
    g.set(x + 1, 1, z, B('note_block'))
    g.set(x + 1, 2, z, B('lightning_rod', facing='up', powered='false'))


def command_post():
    """Overrun military command post on a 45x45 city block, front to the south."""
    g = Kit('command_post', 73)

    # --- Ground: 45x45 city block (-22..22) ---
    g.pave(-22, -22, 22, 22, WALK, WALK_WORN, s=5, cut=0.65, crack=0.03)
    g.pave(-20, -20, 20, 20, YARD, SOIL, edge=0.4, s=6, cut=0.58)
    g.pave(-15, 7, 15, 19, ASPHALT, ASPHALT_WORN, s=5, cut=0.66, crack=0.035)
    g.pave(-5, 19, 5, 22, ASPHALT, ASPHALT_WORN, s=5, cut=0.68, crack=0.035)
    g.pave(-11, -18, 11, -9, CONC, WALK_WORN, edge=0.2, s=5, cut=0.72)
    for x in range(-4, 5):
        g.set(x, 0, 21, B('yellow_concrete') if x % 2 == 0 else B('black_concrete'))

    # --- Perimeter: Hesco bastions + Chainlink fence at +-19 ---
    # South gate opening at x=-4..4, z=19; East breach at x=19, z=7..13
    hesco(g, -19, -19, 5, 2, 2)
    hesco(g, -19, -17, 2, 4, 2)
    hesco(g, 15, -19, 5, 2, 2)
    hesco(g, 18, -17, 2, 4, 2)
    hesco(g, -19, 18, 6, 2, 2)
    hesco(g, -19, 14, 2, 4, 2)
    hesco(g, 14, 18, 6, 2, 2)
    hesco(g, 18, 14, 2, 4, 2)

    fence_pts = (
        line(-14, -19, 14, -19) +     # north
        line(-19, -13, -19, 13) +     # west
        line(19, -13, 19, 5) +        # east north of breach
        line(-13, 19, -6, 19) +       # south-west
        line(6, 19, 13, 19)           # south-east
    )
    chainlink(g, fence_pts, h=3, broken=0.10)
    coil(g, line(-13, -20, 13, -20)[::2] + line(-20, -12, -20, 12)[::2])

    # South gate posts, boom bar & quarantine warning signs
    _gate_post(g, -5, 19, 4)
    _gate_post(g, 5, 19, 4)
    for x in range(-4, 0):
        g.set(x, 2, 19, B('red_concrete') if x % 2 == 0 else B('white_concrete'))
    _warning_board(g, 7, 19, 'south',
                   ['SECTOR 4 HQ', 'COMMAND POST', 'QUARANTINE', 'ZONE ATL-4'],
                   ['AUTHORIZED', 'ARMY STAFF', 'ONLY'])
    _warning_board(g, -9, 19, 'south',
                   ['HALT', 'ID REQUIRED', 'LETHAL FORCE', 'AUTHORISED'])

    # --- Two Large Command Tents joined by a Covered Way (crisp H-plan!) ---
    fl_cmd = [B('spruce_planks')] * 4 + [B('oak_planks'), B('packed_mud')]

    # West Tent (Operations & Map Room): cx=-11, x=-15..-7, z=-8..6 (9 wide x 15 long)
    _large_command_tent(g, -11, -8, 6, seed=11, floor_mats=fl_cmd, torn=0.07,
                        open_east_z=(-3, 1), open_south=True, open_north=True)

    # East Tent (Comms, Radios & Aid): cx=11, x=7..15, z=-8..6 (9 wide x 15 long)
    _large_command_tent(g, 11, -8, 6, seed=22, floor_mats=fl_cmd, torn=0.13,
                        open_west_z=(-3, 1), open_south=True, open_north=True)

    # Covered Way joining the two tents: x=-6..6, z=-3..1 (13 wide x 5 deep!)
    _covered_way(g, -6, 6, -3, 1, fl_cmd)

    # Roof-mounted whip antennas on East Comms Tent so it reads distinctly from above
    for z in (-6, -2, 3):
        g.set(11, 7, z, B('iron_bars'))
        g.set(11, 8, z, B('lightning_rod', facing='up', powered='false'))

    # --- West Tent Interior: Strategic Map Table, Briefing Wall, Loot ---
    # Map Table 1 (Strategic Atlanta Sector Map, 3x5 at x=-12..-10, z=-4..0)
    g.fill(-12, 1, -4, -10, 1, 0, B('dark_oak_planks'))
    map1 = [
        ['green_carpet', 'gray_carpet', 'lime_carpet'],
        ['gray_carpet', 'red_carpet', 'gray_carpet'],
        ['red_carpet', 'yellow_carpet', 'light_blue_carpet'],
        ['lime_carpet', 'gray_carpet', 'light_blue_carpet'],
        ['green_carpet', 'gray_carpet', 'green_carpet'],
    ]
    for iz, row in enumerate(map1):
        for ix, col in enumerate(row):
            g.set(-12 + ix, 2, -4 + iz, B(col))
    g.stair(-11, 1, 1, 'dark_oak', 'north')
    g.stair(-11, 1, -5, 'dark_oak', 'south')
    g.stair(-13, 1, -2, 'dark_oak', 'east')

    # Tactical status wall at north-west corner
    for x in (-14, -13, -12):
        g.set(x, 1, -7, B('polished_deepslate'))
        g.set(x, 2, -7, B('black_concrete'))
        g.set(x, 3, -7, B('light_blue_stained_glass') if x == -13 else B('black_concrete'))
    g.sign(-13, 2, -6, 'south', ['LINE PEACHTREE', 'STATUS: LOST', 'FALLBACK:', 'FOB SOUTH'], glow=True)

    # Secondary planning desk & weapons crates in West Tent
    desk(g, -14, 1, 4, 'east', 'spruce')
    g.set(-14, 2, 4, B('lantern', hanging='false'))
    loot.container(g, -14, 1, -3, 'military_crate', 'east')   # occupies (-14,-3) & (-14,-2)
    loot.container(g, -8, 1, -6, 'ammo_box', 'south')

    # --- East Tent Interior: Radio Banks, Tactical Dispatch Map Table, Aid Corner ---
    _radio_station(g, 8, -7, 'south')
    _radio_station(g, 12, -7, 'south')

    # Map Table 2 (Tactical Comms & Evac Route Map, 3x3 at x=10..12, z=-2..0)
    g.fill(10, 1, -2, 12, 1, 0, B('dark_oak_planks'))
    map2 = [
        ['light_gray_carpet', 'yellow_carpet', 'green_carpet'],
        ['red_carpet', 'gray_carpet', 'light_blue_carpet'],
        ['green_carpet', 'red_carpet', 'lime_carpet'],
    ]
    for iz, row in enumerate(map2):
        for ix, col in enumerate(row):
            g.set(10 + ix, 2, -2 + iz, B(col))
    g.set(12, 2, -2, B('observer', facing='west', powered='false'))
    g.stair(11, 1, 1, 'spruce', 'north')

    # Field aid corner (south-east of East Tent) + medical_chest
    g.bed(14, 1, 4, 'west', 'white')
    g.set(14, 1, 2, B('cauldron'))
    g.set(13, 1, 2, B('smooth_quartz_slab', type='top'))
    g.set(13, 2, 2, B('brewing_stand', has_bottle_0='true', has_bottle_1='false', has_bottle_2='true'))
    loot.container(g, 8, 1, 4, 'medical_chest', 'north')

    # Torn east flank of East Tent
    for z in (1, 2, 3):
        for y in (1, 2):
            g.set(15, y, z, AIR)

    # --- Sealed Armory / Crypto Container (Blocked Room with gun_safe!) ---
    # Solid steel-green command bunker at north-east pad: x=8..14, z=-17..-12 (7x6)
    g.fill(8, 0, -17, 14, 0, -12, B('polished_andesite'))
    g.walls(8, 1, -17, 14, 4, -12, [B('green_terracotta')] * 4 + [B('gray_terracotta')])
    g.fill(9, 1, -16, 13, 3, -13, AIR)
    g.fill(8, 4, -17, 14, 4, -12, B('smooth_stone'))
    g.fill(8, 5, -17, 14, 5, -12, B('smooth_stone_slab', type='bottom'))
    for x in (10, 11, 12):
        g.set(x, 3, -12, B('yellow_concrete') if x % 2 == 0 else B('black_concrete'))
    g.set(11, 1, -12, AIR)
    g.set(11, 2, -12, AIR)
    g.sign(10, 2, -11, 'south', ['ARMORY &', 'CIPHER VAULT', 'LOCKED'], glow=True)
    g.set(9, 1, -16, B('observer', facing='south', powered='false'))
    g.set(9, 2, -16, B('redstone_lamp', lit='false'))
    g.set(13, 1, -16, B('barrel', facing='up', open='false'))
    g.set(11, 3, -15, B('lantern', hanging='true'))
    loot.container(g, 11, 1, -16, 'gun_safe', 'south')

    # --- Tall Radio Mast with Lamp & Two Generators (North Equipment Pad) ---
    _comms_mast(g, 0, -12, h=17)

    # Two generators west of the mast with copper power conduits and fuel drums
    generator(g, -9, -15)
    generator(g, -9, -11)
    g.set(-14, 1, -15, B('red_concrete'))
    g.set(-14, 1, -14, B('red_concrete'))
    g.set(-14, 2, -15, B('red_concrete'))
    g.barrel(-14, 1, -12)
    g.barrel(-14, 1, -11)
    for x in range(-6, 0):
        g.set(x, 0, -12, B('waxed_cut_copper'))
    for z in range(-11, -3):
        g.set(0, 0, z, B('waxed_cut_copper'))

    # --- South Courtyard: Army Truck, Sandbag Defenses, Supply Crates ---
    # Army truck parked across south-west apron (k=3 -> faces east, 13 long x 5 wide)
    g.paste(army_truck(19, cover=True, load=True, wreck=0.18), -6, 0, 12, 3)

    # Sandbag defenses:
    # 1) South-east firing nest guarding the gate with tripod gun
    sandbags(g, line(5, 14, 10, 14) + line(10, 11, 10, 13), h=2)
    g.set(8, 1, 12, B('polished_deepslate_wall'))
    g.set(8, 2, 12, B('dispenser', facing='south'))
    loot.container(g, 6, 1, 11, 'military_crate', 'north')   # occupies (6,11) & (7,11)

    # 2) North-west sandbag berm shielding the generators
    sandbags(g, line(-14, -17, -4, -17), h=2, gaps=0.1)
    # 3) Sandbag flank west of south gate & central courtyard cover
    sandbags(g, line(-13, 16, -8, 16), h=2, gaps=0.1)
    sandbags(g, line(-2, 4, 2, 4), h=2, gaps=0.12)

    # Supply pallets, barrels & flood lights
    pallets(g, 3, -15, 2)
    pallets(g, -16, 10, 2)
    flood_light(g, -4, 7, 6)
    flood_light(g, 4, 7, 6)
    flood_light(g, -3, -16, 6)
    lamp_post(g, -17, 21, 'north', 5)
    lamp_post(g, 17, 21, 'north', 5, broken=True)

    # --- East Breach (x=19, z=6..13) & Signs of the Fall ---
    # Burnt civilian pickup crashed straight through the east fence (kept cleanly inside x<=22!)
    g.paste(car('red', 0.88, 37, 'pickup'), 17, 0, 10, 1)
    g.swap(['grass_block', 'dirt', 'coarse_dirt', 'gray_concrete', 'stone', 'light_gray_concrete'],
           [B('black_concrete_powder'), B('coal_block'), B('gray_concrete_powder')],
           0.78, (13, 0, 6, 22, 0, 14), 3.2, 0.45)
    g.rubble(18, 1, 7, 2, [B('sandstone'), B('cobblestone'), B('packed_mud')], 1)
    coil(g, [(18, 5), (18, 13), (17, 13)])
    g.set(15, 1, 12, B('campfire', lit='false', signal_fire='false', facing='north', waterlogged='false'))
    g.set(14, 1, 8, B('skeleton_skull', rotation='4'))
    g.set(12, 1, 12, B('skeleton_skull', rotation='11'))
    g.set(-2, 1, 16, B('skeleton_skull', rotation='2'))
    g.set(0, 1, -1, B('skeleton_skull', rotation='14'))

    # Street trees on outer corners of city block
    g.tree(-18, 1, -17, 5)
    g.tree(18, 1, -17, 4)

    # Weathering
    g.vines(0.28, 5, 0.64, skip=('green_terracotta', 'smooth_sandstone'))
    g.webs((-14, 1, -7, 14, 4, 5), 0.12)
    g.grow(0.14)

    # Seal the command armory/crypto vault doorway AFTER damage and BEFORE finish
    access.seal(g, 11, 1, -12, 'tool', 'south')

    # Zombies: 5 containers add guards; place 13 sleepers -> target 13-16 total (spec 10-18)
    g.sleepers((-14, 1, -7, -8, 1, 5), 4, (('walker', 4), ('armored', 3)), indoor=True)
    g.sleepers((8, 1, -7, 14, 1, 5), 4, (('walker', 4), ('armored', 3), ('runner', 1)), indoor=True)
    g.sleepers((-15, 1, 8, 16, 1, 17), 5, (('walker', 5), ('armored', 2), ('runner', 1)), indoor=False)

    return g.finish()
