"""Military town street checkpoint (40x30 limit) across an east-west street near the south edge."""
from kit import AIR, B, Kit
from parts import *
import loot


def _hazard_pillar(g, x, z, h=3):
    """Black-and-yellow striped military post."""
    for y in range(1, h + 1):
        g.set(x, y, z, B('yellow_concrete') if y % 2 else B('black_concrete'))
    g.set(x, h + 1, z, B('smooth_stone_slab', type='bottom'))


def _warning_board(g, x, z, facing='east', lines_a=None, lines_b=None):
    """2-wide black-and-yellow quarantine sign board along north-south axis (z, z+1) facing east/west."""
    if lines_a is None:
        lines_a = ['CHECKPOINT', 'OAK / QZ-4', 'STOP ENGINE', 'OPEN TRUNK']
    for dz in (0, 1):
        g.set(x, 1, z + dz, B('spruce_fence'))
        g.set(x, 2, z + dz, B('spruce_fence'))
        g.set(x, 3, z + dz, B('yellow_concrete'))
        g.set(x, 4, z + dz, B('black_concrete') if dz == 0 else B('yellow_concrete'))
    dx = 1 if facing == 'east' else -1
    g.sign(x + dx, 3, z, facing, lines_a, glow=True)
    if lines_b:
        g.sign(x + dx, 3, z + 1, facing, lines_b, glow=False)


def _gun_mount(g, x, z, facing='east'):
    """Tripod-mounted heavy gun behind sandbags."""
    g.set(x, 1, z, B('polished_deepslate_wall'))
    g.set(x, 2, z, B('dispenser', facing=facing))


def town_checkpoint():
    """Overrun town street checkpoint (39x29). Open north ground, multiple exits, no dead ends."""
    g = Kit('town_checkpoint', 67)
    r = g.rng

    # Whole footprint 39x29: x in -19..19, z in -14..14
    g.pave(-19, -14, 19, 14, YARD, SOIL, s=6, cut=0.55)

    # Open dirt/gravel inspection apron & tire-track pull-off on the north lot
    g.pave(-14, -10, 14, 1, TRACK, TRACK_WORN, edge=0.72)

    # 11-wide east-west street near the south edge: z in 3..13 (11 blocks wide)
    g.pave(-19, 3, 19, 13, ASPHALT, ASPHALT_WORN, s=5, cut=0.68, crack=0.035)
    # Flush sidewalks along north (z=2) and south (z=14) edges of the street
    for x in range(-19, 20):
        for sz in (2, 14):
            g.set(x, 0, sz, g.pick(WALK) if g.noise(x, 0, sz, 4) < 0.65 else g.pick(WALK_WORN))

    # Yellow dashed centerline along the middle of the 11-wide street (z=8)
    lane_marks(g, -18, 18, 8, color='yellow', dash=(4, 3))

    # Black-and-yellow military stop stripes across the street at x=1 and x=-6
    for z in range(3, 14):
        if r.random() < 0.85:
            g.set(1, 0, z, B('yellow_concrete') if z % 2 else B('black_concrete'))
        if r.random() < 0.72:
            g.set(-6, 0, z, B('yellow_concrete') if z % 2 else B('black_concrete'))

    # --- Guard Booth on the north curb edge (x=-4..-1, z=0..3) with pass-through doors ---
    g.fill(-4, 0, 0, -1, 0, 3, B('smooth_stone'))
    g.walls(-4, 1, 0, -1, 3, 3, B('green_terracotta'))
    g.fill(-3, 1, 1, -2, 3, 2, AIR)
    # Clean steel-trimmed overhanging canopy extending over the north lane (so boom gates stay crisp)
    g.fill(-5, 4, -1, 0, 4, 6, B('smooth_stone_slab', type='bottom'))
    for x in range(-5, 1):
        g.set(x, 4, 6, B('polished_deepslate_slab', type='bottom'))
        g.set(x, 4, -1, B('polished_deepslate_slab', type='bottom'))
    # Canopy support pillar on road divider edge (leaves full walking clearance around it)
    for y in (1, 2, 3):
        g.set(-4, y, 6, B('polished_deepslate_wall'))
    # Two opposite pass-through doorways (west and north) -> zero dead end
    for y in (1, 2):
        g.set(-4, y, 1, AIR)
        g.set(-2, y, 0, AIR)
    # Broken observation windows facing the street (south) and approaching cars (east)
    for x in (-3, -2):
        g.set(x, 2, 3, B('glass_pane') if x == -3 else AIR)
    for z in (1, 2):
        g.set(-1, 2, z, B('glass_pane') if z == 1 else AIR)
    g.set(-2, 1, 2, B('spruce_slab', type='top'))
    g.set(-3, 3, 1, B('lantern', hanging='true'))

    # --- Boom Gates across the street at x=0 (red mechanical housings + crisp striped arms) ---
    # Westbound lane boom (z=3..7): lowered & snapped, leaving z=7 open
    g.set(0, 1, 3, B('red_concrete'))
    g.set(0, 2, 3, B('polished_blackstone_wall'))
    for k, z in enumerate((4, 5, 6)):
        g.set(0, 2, z, B('yellow_concrete') if k % 2 == 0 else B('black_concrete'))
    g.set(1, 1, 7, B('yellow_concrete'))  # snapped tip lying on asphalt
    g.set(2, 1, 7, B('black_concrete'))

    # Eastbound lane boom (z=9..13): raised vertically, leaving south lane wide open
    g.set(0, 1, 13, B('red_concrete'))
    g.set(0, 2, 13, B('polished_blackstone_wall'))
    for k in range(4):
        g.set(0, 3 + k, 13, B('yellow_concrete') if k % 2 == 0 else B('black_concrete'))

    # Short Hesco bastion on south curb flanking the raised boom
    hesco(g, -4, 13, 3, 2, 2)

    # Staggered jersey barrier chicane on the west military side of the road
    jersey(g, -9, 3, 'z', 3)    # z=3..5
    jersey(g, -9, 10, 'z', 3)   # z=10..12
    coil(g, [(-8, 12), (-7, 12)])

    # Military Humvee parked west of the chicane facing east (k=3 -> x=-18..-10, z=7..11)
    g.paste(humvee(61, gun=True, wreck=0.16), -14, 0, 9, 3)

    # --- Queue of Abandoned Cars on the East Approach (heading west k=1) ---
    # Car 1: white sedan stopped at the boom gate (x=3..9, z=4..6)
    g.paste(car('white', 0.25, 71, 'sedan'), 6, 0, 5, 1)
    # Car 2: scorched red wagon behind it (wreck=0.52 keeps red silhouette distinct on dark asphalt)
    g.paste(car('red', 0.52, 72, 'wagon'), 15, 0, 5, 1)
    # Car 3: blue pickup swerved in eastbound lane (x=8..14, z=10..12)
    g.paste(car('blue', 0.35, 73, 'pickup'), 11, 0, 11, 1)
    # Car 4: yellow sedan pulled off into the north inspection bay beside the tent (x=4..10, z=-4..-2)
    g.paste(car('yellow', 0.28, 74, 'sedan'), 7, 0, -3, 1)

    # Field inspection table & luggage beside the pulled-over yellow car
    for x in (6, 7):
        g.set(x, 1, -6, B('spruce_slab', type='top'))
    g.set(6, 2, -6, B('lantern', hanging='false'))
    g.set(5, 1, -6, B('brown_wool'))
    g.set(8, 1, -6, B('orange_wool'))
    g.barrel(9, 1, -6)
    g.set(9, 1, -1, B('white_carpet'))

    # --- Inspection Tent on the North-West Open Ground ---
    # Opens south (k=0) toward the inspection bay; doorway at (-6, -4), L=8 -> x=-9..-3, z=-11..-4
    fl_tent = [B('spruce_planks')] * 3 + [B('packed_mud')] * 2
    g.paste(army_tent(8, 75, color='green', torn=0.16, floor=fl_tent), -6, 0, -4, 0)
    # Wide torn pass-through openings on north back wall & east flank -> zero dead ends
    for x in (-7, -6, -5):
        for y in (1, 2):
            g.set(x, y, -11, AIR)
    for z in (-8, -7):
        for y in (1, 2):
            g.set(-3, y, z, AIR)
    desk(g, -8, 1, -9, 'east')
    g.barrel(-8, 1, -5)
    g.set(-4, 1, -5, B('cauldron'))
    loot.container(g, -8, 1, -7, 'medical_chest', 'east')
    loot.container(g, -4, 1, -9, 'duffel_bag', 'west')

    # --- Two Open-Backed Sandbag Firing Nests ---
    sandbags(g, line(-16, 0, -12, 0) + line(-12, -3, -12, -1), h=2)
    _gun_mount(g, -13, -1, 'south')
    loot.container(g, -15, 1, -2, 'ammo_box', 'north')

    sandbags(g, line(11, -6, 15, -6) + line(15, -9, 15, -7), h=2)
    _gun_mount(g, 14, -7, 'south')
    pallets(g, 11, -11, 2)
    g.barrel(14, 1, -11)
    g.set(15, 1, -11, B('red_concrete'))
    loot.container(g, 12, 1, -8, 'military_crate', 'north')

    # --- Partial Perimeter Fence with Wide Open Exits (North, East, West) ---
    chainlink(g, line(-18, -13, -8, -13) + line(-18, -12, -18, -5), h=3, broken=0.18)
    chainlink(g, line(8, -13, 18, -13) + line(18, -12, 18, -5), h=3, broken=0.20)
    _hazard_pillar(g, -7, -13, 3)
    _hazard_pillar(g, 7, -13, 3)

    # --- Floodlights, Generator, Quarantine Warning Boards & Fall Storytelling ---
    flood_light(g, 2, -2, 6)
    flood_light(g, -11, -7, 6)
    generator(g, -12, -10)

    _warning_board(g, 17, 0, 'east',
                   ['CHECKPOINT', 'OAK / QZ-4', 'STOP ENGINE', 'INSPECTION'],
                   ['OPEN TRUNK', 'SHOW ARMS', 'NO BITERS'])
    _warning_board(g, -17, -2, 'west',
                   ['LEAVING', 'ZONE 4-B', 'CHECKPOINT', 'OAK'])

    # Scorched road beside the burnt red wagon + skulls + dead fire
    g.swap(['gray_concrete', 'gray_concrete_powder'], [B('black_concrete_powder'), B('coal_block')],
           0.75, (11, 0, 3, 18, 0, 8), 3.2, 0.48)
    g.set(12, 1, 7, B('campfire', lit='false', signal_fire='false', facing='north', waterlogged='false'))
    g.set(3, 1, 8, B('skeleton_skull', rotation='6'))
    g.set(13, 1, 8, B('skeleton_skull', rotation='11'))
    g.set(-5, 1, 8, B('skeleton_skull', rotation='2'))

    # Scrub tree in NW corner, dead tree in NE corner
    g.tree(-16, 1, -11, 4)
    g.tree(16, 1, -11, 4, dead=True)

    # Weathering
    g.vines(0.26, 5, 0.65)
    g.grow(0.14)

    # Zombies: 4 containers add ~3-4 auto guards; add 5 sleepers -> target 7-9 total (spec: 6-10)
    g.sleepers((2, 1, 3, 17, 1, 13), 3, (('walker', 6), ('runner', 1)))
    g.sleepers((-16, 1, -10, 12, 1, 1), 2, (('walker', 5), ('armored', 2)))
    return g.finish()
