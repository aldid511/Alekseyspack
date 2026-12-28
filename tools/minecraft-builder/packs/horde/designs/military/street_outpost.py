"""Dug-in military street outpost filling a 45x45 city block, streets on all four sides."""
from kit import AIR, B, DIRS, Kit
from parts import *
import access
import loot


def _hazard_post(g, x, z, h=2):
    """Black-and-yellow quarantine bollard."""
    for y in range(1, h + 1):
        g.set(x, y, z, B('yellow_concrete') if y % 2 else B('black_concrete'))


def _gun_mount(g, x, z, facing='east'):
    """Tripod-mounted heavy gun behind sandbags."""
    g.set(x, 1, z, B('polished_deepslate_wall'))
    g.set(x, 2, z, B('dispenser', facing=facing))


def _tank_trap(g, cx, cz):
    """Czech-hedgehog-style steel/deepslate barrier."""
    for y in (1, 2):
        g.set(cx, y, cz, B('polished_deepslate_wall'))
    for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)):
        g.set(cx + dx, 1, cz + dz, B('polished_deepslate_wall'))


def _south_warning_board(g, x, z, lines_l, lines_r=None):
    """2-wide black-and-yellow quarantine warning board facing south (+z)."""
    for dx in (0, 1):
        g.set(x + dx, 1, z, B('spruce_fence'))
        g.set(x + dx, 2, z, B('spruce_fence'))
        g.set(x + dx, 3, z, B('yellow_concrete'))
        g.set(x + dx, 4, z, B('black_concrete') if dx == 0 else B('yellow_concrete'))
    g.sign(x, 3, z + 1, 'south', lines_l, glow=True)
    if lines_r:
        g.sign(x + 1, 3, z + 1, 'south', lines_r, glow=False)


def _watch_tower(g, cx, cz, h=8):
    """5x5 timber watch tower with sandbagged 7x7 deck, solid ladder shaft, roof & radio mast."""
    r = g.rng
    log = B('stripped_spruce_log', axis='y')

    # Four sturdy corner posts from ground up to roof
    for y in range(1, h + 4):
        for a in (-2, 2):
            for c in (-2, 2):
                g.set(cx + a, y, cz + c, log)

    # Cross-bracing at y=2 and y=5; leave open walk-through gaps at y=2 on east and north
    for y in (2, 5):
        for i in (-1, 0, 1):
            g.set(cx + i, y, cz + 2, B('spruce_fence'))
            g.set(cx - 2, y, cz + i, B('spruce_fence'))
            if y != 2:
                g.set(cx + i, y, cz - 2, B('spruce_fence'))
                g.set(cx + 2, y, cz + i, B('spruce_fence'))

    # Ground-level ammo barrels tucked into the NW tower base (ladder approach stays clear)
    g.barrel(cx - 1, 1, cz - 1)
    g.set(cx - 1, 1, cz, B('packed_mud'))

    # 7x7 observation deck at y=h with sandbag parapet and weathered deepslate roof
    for a in range(-3, 4):
        for c in range(-3, 4):
            g.set(cx + a, h, cz + c, B('spruce_planks') if r.random() < 0.92 else B('spruce_slab', type='top'))
            if max(abs(a), abs(c)) == 3:
                g.set(cx + a, h + 1, cz + c,
                      B('mud_bricks') if (a + c) % 2 or abs(a) == abs(c) else B('packed_mud'))
                if r.random() < 0.35:
                    g.slab(cx + a, h + 2, cz + c, 'mud_brick')
            if r.random() < 0.94:
                g.slab(cx + a, h + 4, cz + c, 'deepslate_tile')

    # Clear deck interior (y=h+1..h+3) so player moves freely around corner posts
    for a in range(-2, 3):
        for c in range(-2, 3):
            if abs(a) == 2 and abs(c) == 2:
                continue
            for y in range(h + 1, h + 4):
                g.set(cx + a, y, cz + c, AIR)

    # Solid plank backing on south edge (z = cz+2) with ladder directly north of it facing north
    for y in range(1, h + 1):
        g.set(cx, y, cz + 2, B('spruce_planks'))
        g.set(cx, y, cz + 1, B('ladder', facing='north'))
    # Ensure headroom above top ladder rung on deck
    for y in range(h + 1, h + 4):
        g.set(cx, y, cz + 1, AIR)

    # Radio mast on NW corner of roof + corner spotlight + hanging lantern under SE deck
    for y in range(h + 5, h + 9):
        g.set(cx - 2, y, cz - 2, B('iron_bars'))
    g.set(cx - 2, h + 9, cz - 2, B('lightning_rod', facing='up', powered='false'))
    g.set(cx + 2, h + 3, cz + 2, B('redstone_lamp', lit='false'))
    g.set(cx + 3, h - 1, cz + 3, B('lantern', hanging='true'))

    # Best container: rifle_case on the north side of the deck (between NW and NE corner posts)
    loot.container(g, cx, h + 1, cz - 2, 'rifle_case', 'south')
    # Small ammo barrel tucked beside the east parapet
    g.barrel(cx + 2, h + 1, cz)


def _armory_bunker(g):
    """Fortified concrete corner armory (x=-16..-10, z=9..15), doorway on east wall at (-10, 1, 12)."""
    g.fill(-16, 0, 9, -10, 0, 15, B('polished_andesite'))
    g.walls(-16, 1, 9, -10, 4, 15, B('light_gray_concrete'))
    # Olive-green military band at y=3 around exterior
    for x in range(-16, -9):
        for z in (9, 15):
            g.set(x, 3, z, B('green_terracotta'))
    for z in range(9, 16):
        for x in (-16, -10):
            g.set(x, 3, z, B('green_terracotta'))

    # Clear 5x5 interior (x=-15..-11, z=10..14)
    g.fill(-15, 1, 10, -11, 4, 14, AIR)
    # Reinforced flat concrete roof + sandbag parapet rim + roof vent unit
    g.fill(-16, 5, 9, -10, 5, 15, B('smooth_stone'))
    for x in range(-16, -9):
        for z in (9, 15):
            g.set(x, 6, z, B('mud_bricks') if (x + z) % 2 else B('packed_mud'))
    for z in range(10, 15):
        for x in (-16, -10):
            g.set(x, 6, z, B('mud_bricks') if (x + z) % 2 else B('packed_mud'))
    g.fill(-15, 6, 13, -14, 6, 14, B('iron_block'))
    g.fill(-15, 7, 13, -14, 7, 14, B('smooth_stone_slab', type='bottom'))

    # 1-wide x 2-high doorway on east wall (-10, 1..2, 12) with black-and-yellow lintel at y=3
    g.set(-10, 1, 12, AIR)
    g.set(-10, 2, 12, AIR)
    g.set(-10, 3, 11, B('yellow_concrete'))
    g.set(-10, 3, 12, B('black_concrete'))
    g.set(-10, 3, 13, B('yellow_concrete'))
    g.sign(-9, 2, 11, 'east', ['ARMOURY', 'LOCKED', 'TOOL REQ'], glow=True)

    # Interior props along west/north walls (keeps entry cells -11..-12, z=12 and center wide open)
    desk(g, -15, 1, 10, 'south')
    g.set(-14, 1, 10, B('polished_deepslate'))
    g.set(-14, 2, 10, B('black_concrete'))
    g.set(-13, 1, 10, B('polished_deepslate'))
    g.set(-13, 2, 10, B('sea_lantern'))
    # Weapon rack along west wall
    for z in (13, 14):
        g.set(-15, 1, z, B('polished_deepslate'))
        g.set(-15, 2, z, B('iron_trapdoor', facing='east', half='bottom', open='true',
                              powered='false', waterlogged='false'))
    g.barrel(-14, 1, 14)


def street_outpost():
    """Dug-in army strongpoint filling a 45x45 city block, streets on all four sides."""
    g = Kit('street_outpost', 91)
    r = g.rng

    # Whole 45x45 footprint paved: x in -22..22, z in -22..22
    g.pave(-22, -22, 22, 22, YARD, SOIL, s=7, cut=0.56)

    # City sidewalks framing all four sides (2 blocks wide: |x| in 21..22 or |z| in 21..22)
    for x in range(-22, 23):
        for z in (-22, -21, 21, 22):
            g.set(x, 0, z, g.pick(WALK) if g.noise(x, 0, z, 4) < 0.7 else g.pick(WALK_WORN))
    for z in range(-20, 21):
        for x in (-22, -21, 21, 22):
            g.set(x, 0, z, g.pick(WALK) if g.noise(x, 0, z, 4) < 0.7 else g.pick(WALK_WORN))

    # Worn central vehicle yard & muddy track loops inside compound + breach track
    g.pave(-14, -15, 15, 15, TRACK, TRACK_WORN, edge=0.65, s=6, cut=0.58)
    g.pave(-4, 13, 4, 22, ASPHALT, ASPHALT_WORN, s=5, cut=0.68, crack=0.035)
    # Black-and-yellow stop bar at south gate threshold (z=19)
    for x in range(-3, 4):
        if r.random() < 0.9:
            g.set(x, 0, 19, B('yellow_concrete') if x % 2 == 0 else B('black_concrete'))

    # --- Hesco Perimeter Wall (x=-18..18, z=-18..18, 2 thick, 3 tall) ---
    # ONE gate on the south (x=-3..3) and ONE breach on the east (z=-5..2)
    hesco(g, -18, -18, 37, 2, 3)   # North wall (x=-18..18, z=-18..-17)
    hesco(g, -18, -16, 2, 35, 3)   # West wall (x=-18..-17, z=-16..18)
    hesco(g, -16, 17, 12, 2, 3)    # South-west wall (x=-16..-5, z=17..18)
    hesco(g, 5, 17, 14, 2, 3)      # South-east wall (x=5..18, z=17..18)
    hesco(g, 17, -16, 2, 11, 3)    # East-north wall (x=17..18, z=-16..-6)
    hesco(g, 17, 3, 2, 14, 3)      # East-south wall (x=17..18, z=3..16)

    # Jagged blown-out taper on the east breach edges so it doesn't look cleanly sawed
    for x in (17, 18):
        g.set(x, 3, -6, AIR)
        g.set(x, 3, 3, AIR)
    g.set(17, 2, -6, AIR)
    g.set(17, 2, 3, AIR)
    g.set(18, 1, -5, B('sandstone'))
    g.set(18, 1, 2, B('packed_mud'))

    # Iron-bar anti-climb crest along outer top of intact hesco walls (y=4)
    crest_pts = (
        line(-18, -18, 18, -18) +
        line(-18, -17, -18, 18) +
        line(-17, 18, -5, 18) +
        line(5, 18, 18, 18) +
        line(18, -17, 18, -7) +
        line(18, 4, 18, 17)
    )
    for i, (x, z) in enumerate(crest_pts):
        if r.random() < 0.85:
            g.set(x, 4, z, B('iron_bars'))
        if i % 7 == 0:
            g.set(x, 4, z, B('andesite_wall'))

    # Outer razor-wire apron along intact perimeter (leaves outer sidewalks at +-21..22 clear!)
    wire_pts = (
        line(-19, -19, 19, -19) +
        line(-19, -18, -19, 19) +
        line(-18, 19, -7, 19) +
        line(11, 19, 19, 19) +
        line(19, -18, 19, -7) +
        line(19, 4, 19, 18)
    )
    coil(g, wire_pts)

    # --- Timber firing step (banquette) along inside of west Hesco wall (x=-16..-15, z=-5..6) ---
    # Lets defenders shoot over the 3-high west wall and anchors the west yard
    for z in range(-4, 6):
        g.set(-16, 1, z, B('spruce_planks'))
        g.set(-15, 1, z, B('spruce_planks') if z % 2 == 0 else B('spruce_slab', type='top'))
    g.stair(-16, 1, -5, 'spruce', 'south')
    g.stair(-15, 1, -5, 'spruce', 'south')
    g.stair(-16, 1, 6, 'spruce', 'north')
    g.stair(-15, 1, 6, 'spruce', 'north')
    # Sandbag firing cover & supply crates tucked beside the firing step
    sandbags(g, line(-13, 0, -13, 3) + line(-14, 3, -14, 3), h=1)
    g.barrel(-14, 1, 1)
    g.barrel(-14, 1, 2)
    g.set(-13, 1, -2, B('red_concrete'))

    # --- South Main Gate with Black-and-Yellow Overhead Gantry (x=-4..4, z=17..18) ---
    for gx in (-4, 4):
        for gz in (17, 18):
            for y in range(1, 6):
                g.set(gx, y, gz, B('yellow_concrete') if y % 2 else B('black_concrete'))
            g.set(gx, 6, gz, B('smooth_stone_slab', type='bottom'))
    for x in range(-3, 4):
        g.set(x, 5, 18, B('yellow_concrete') if x % 2 == 0 else B('black_concrete'))
        g.set(x, 6, 18, B('smooth_stone_slab', type='bottom'))
    # Gate signs mounted on solid gantry & pillar blocks
    g.sign(-1, 5, 19, 'south', ['OUTPOST BRIAR', 'SECTOR 4-D', 'QUARANTINE'], glow=True)
    g.sign(1, 5, 19, 'south', ['AUTHORISED', 'PERSONNEL', 'ONLY'], glow=True)
    g.sign(-4, 3, 19, 'south', ['HALT', 'LETHAL FORCE', 'AUTHORISED'], glow=False)
    # Snapped boom gate on east pillar (leaves x=-3..1 wide open)
    g.set(3, 1, 17, B('red_concrete'))
    g.set(3, 2, 17, B('polished_blackstone_wall'))
    g.set(2, 2, 17, B('white_concrete'))
    g.set(1, 1, 16, B('red_concrete'))
    # Gate entrance chicane (wide drive-through lanes)
    jersey(g, -3, 14, 'x', 3)
    _hazard_post(g, 0, 14, 2)
    # Roadside warning board east of the south gate (spaced clearly away from the gate gantry)
    _south_warning_board(g, 8, 19,
                         ['QUARANTINE', 'STRONGPOINT', 'DO NOT', 'APPROACH'],
                         ['CURFEW IN', 'EFFECT', 'SHOOT ON SIGHT'])

    # --- East Hesco Breach (x=17..18, z=-5..2) ---
    # Burnt civilian van rammed straight through the wall (k=1 faces west, spans x=14..20, z=-1..1)
    # Leaves z=-5..-2 (4 blocks wide!) completely clear as a walkable breach lane
    g.paste(car('gray', 0.90, 92, 'van'), 17, 0, 0, 1)
    # Blasted hesco rubble piled cleanly at breach flanks (off the z=-4..-2 walkway)
    g.rubble(17, 1, 2, 2, [B('sandstone'), B('packed_mud'), B('smooth_sandstone')], 2)
    g.rubble(17, 1, -6, 2, [B('sandstone'), B('packed_mud'), B('smooth_sandstone')], 2)
    # Scorched blast crater & breach debris
    g.swap(['grass_block', 'dirt', 'coarse_dirt', 'gravel', 'packed_mud'],
           [B('black_concrete_powder'), B('coal_block'), B('gray_concrete_powder')],
           0.78, (12, 0, -5, 20, 0, 3), 3.2, 0.45)
    g.set(14, 1, -3, B('skeleton_skull', rotation='4'))
    g.set(12, 1, 1, B('skeleton_skull', rotation='11'))
    g.set(15, 1, -5, B('campfire', lit='false', signal_fire='false', facing='north', waterlogged='false'))

    # --- NW Quadrant: Watch Tower with rifle_case on top ---
    _watch_tower(g, -11, -11, h=8)

    # --- SW Quadrant: Fortified Concrete Armory (sealed with tool door before finish) ---
    _armory_bunker(g)

    # --- NE Quadrant: Green Supply Tent ---
    # k=1 opens WEST at (3, 0, -11), L=10 -> spans x=3..12, z=-14..-8
    # Leaves 2-wide walkway north (z=-16..-15) and 4-wide walkway east (x=13..16)
    fl_army = [B('spruce_planks')] * 3 + [B('packed_mud')] * 2
    g.paste(army_tent(10, 95, color='green', torn=0.20, floor=fl_army), 3, 0, -11, 1)
    # Torn 2-wide escape gash in the south wall
    for x in (7, 8):
        for y in (1, 2):
            g.set(x, y, -8, AIR)
    # Supply tent interior: barrels, workbench, cots, ration_crate
    g.barrel(11, 1, -13)
    g.barrel(11, 1, -12)
    g.barrel(11, 2, -13)
    g.set(8, 1, -13, B('crafting_table'))
    g.bed(5, 1, -13, 'north', 'green')
    g.bed(10, 1, -9, 'south', 'green')
    loot.container(g, 6, 1, -9, 'ration_crate', 'north')

    # --- Central-East: Sandbagged Heavy Gun Nest covering both breach and gate ---
    sandbags(g, line(9, 2, 9, 8) + line(5, 8, 8, 8) + line(6, 2, 8, 2), h=2, gaps=0.08)
    _gun_mount(g, 8, 4, 'east')
    _gun_mount(g, 7, 7, 'south')
    loot.container(g, 6, 1, 3, 'ammo_box', 'south')
    g.barrel(8, 1, 6)
    g.set(10, 1, 5, B('skeleton_skull', rotation='7'))

    # --- SE Hesco Corner: Covered Generator, Fuel & Munitions Revetment ---
    sandbags(g, line(9, 12, 9, 16) + line(10, 12, 10, 12), h=2)
    generator(g, 14, 14)
    flood_light(g, 9, 11, 6)
    pallets(g, 11, 14, 2)
    g.set(16, 1, 12, B('red_concrete'))
    g.set(16, 1, 13, B('red_concrete'))
    g.barrel(16, 1, 11)
    # Open-sided corrugated steel canopy over the generator & fuel rack (x=13..16, z=12..16)
    for cx, cz in ((13, 12), (16, 12), (13, 16), (16, 16)):
        for y in (1, 2, 3):
            if (cx, cz) != (16, 12):  # avoid replacing fuel drum at (16,1,12)
                g.set(cx, y, cz, B('iron_bars'))
            elif y > 1:
                g.set(cx, y, cz, B('iron_bars'))
    for x in range(13, 17):
        for z in range(12, 17):
            if r.random() < 0.9:
                g.set(x, 4, z, B('polished_deepslate_slab', type='bottom'))
    # Supply crates tucked inside the SE revetment
    g.barrel(12, 1, 12)
    g.set(11, 1, 12, B('green_terracotta'))

    # --- Central Courtyard & North Command Post ---
    # Army truck parked in west-central yard facing south toward the main gate (x=-6..-2, z=-5..7)
    g.paste(army_truck(96, cover=True, load=True, wreck=0.25), -4, 0, 1, 0)

    # North-central tactical map table, field radio & spent firepit (between tower & tent)
    g.fill(-4, 1, -14, -2, 1, -13, B('dark_oak_planks'))
    for x in range(-4, -1):
        for z in (-14, -13):
            g.set(x, 2, z, B(r.choice(['green_carpet', 'lime_carpet', 'light_blue_carpet', 'red_carpet'])))
    g.set(-3, 1, -10, B('campfire', lit='false', signal_fire='false', facing='north', waterlogged='false'))
    g.set(-1, 1, -10, B('spruce_log', axis='z'))
    flood_light(g, -6, -15, 6)
    flood_light(g, -6, 12, 6)

    # Exterior corner streetlamps facing outward over the city sidewalks, plus tank traps
    lamp_post(g, -21, 20, 'south', 6)
    lamp_post(g, 21, 20, 'south', 6, broken=True)
    lamp_post(g, -21, -20, 'north', 6)
    lamp_post(g, 21, -20, 'north', 6)
    _tank_trap(g, -11, 20)
    _tank_trap(g, 14, 20)
    g.set(1, 1, 11, B('skeleton_skull', rotation='2'))
    g.set(-8, 1, 2, B('skeleton_skull', rotation='14'))

    # Weathering
    g.vines(0.24, 5, 0.66)
    g.grow(0.08)

    # Seal the SW armory doorway AFTER all damage/weathering and BEFORE g.finish()
    access.seal(g, -10, 1, 12, 'tool', 'east')

    # Zombies: 4 explicit + 1 sealed room containers add ~4-5 guards; add 7 sleepers -> target 11-12 (spec: 8-14)
    g.sleepers((-9, 1, -6, 14, 1, 14), 4, (('walker', 5), ('armored', 3), ('runner', 1)))
    g.sleepers((12, 1, -6, 20, 1, 4), 2, (('walker', 5), ('armored', 2), ('brute', 1)))
    g.sleepers((4, 1, -13, 11, 1, -9), 1, (('walker', 4), ('armored', 2)), indoor=True)

    return g.finish()
