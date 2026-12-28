"""Military town street checkpoint: east-west street near south edge with open inspection lot."""
from kit import AIR, B, Kit
from parts import *
import loot


def _hazard_post(g, x, z, h=2):
    """Black-and-yellow quarantine bollard."""
    for y in range(1, h + 1):
        g.set(x, y, z, B('yellow_concrete') if y % 2 else B('black_concrete'))


def _gun_mount(g, x, z, facing='east'):
    """Tripod-mounted heavy gun behind sandbags."""
    g.set(x, 1, z, B('polished_deepslate_wall'))
    g.set(x, 2, z, B('dispenser', facing=facing))


def _east_warning_board(g, x, z, lines_n, lines_s=None):
    """Quarantine warning board facing east (+x). 2-wide along z if lines_s given, else 1-wide."""
    spans = (0, 1) if lines_s else (0,)
    for dz in spans:
        g.set(x, 1, z + dz, B('spruce_fence'))
        g.set(x, 2, z + dz, B('spruce_fence'))
        g.set(x, 3, z + dz, B('yellow_concrete'))
        g.set(x, 4, z + dz, B('black_concrete') if dz == 0 else B('yellow_concrete'))
    g.sign(x + 1, 3, z, 'east', lines_n, glow=True)
    if lines_s:
        g.sign(x + 1, 3, z + 1, 'east', lines_s, glow=False)


def _south_warning_board(g, x, z, lines_l, lines_r=None):
    """2-wide quarantine warning board running along x (x and x+1), signs facing south (+z)."""
    for dx in (0, 1):
        g.set(x + dx, 1, z, B('spruce_fence'))
        g.set(x + dx, 2, z, B('spruce_fence'))
        g.set(x + dx, 3, z, B('yellow_concrete'))
        g.set(x + dx, 4, z, B('black_concrete') if dx == 0 else B('yellow_concrete'))
    g.sign(x, 3, z + 1, 'south', lines_l, glow=True)
    if lines_r:
        g.sign(x + 1, 3, z + 1, 'south', lines_r, glow=False)


def _aid_cross_on_roof(g, cx, cz):
    """Paint a crisp 5x5 red wool cross onto the white inspection tent roof."""
    for dx in range(-2, 3):
        for dz in range(-2, 3):
            if dx == 0 or dz == 0:
                x, z = cx + dx, cz + dz
                for y in range(7, 2, -1):
                    b = g.cells.get((x, y, z))
                    if b and 'wool' in b[0]:
                        g.set(x, y, z, B('red_wool'))
                        break


def _guard_booth(g, r):
    """Pass-through military guard booth on the north curb (x=-7..-3, z=-1..2).
    Doors on BOTH west (x=-7) and north (z=-1) so it is never a dead end.
    """
    g.fill(-7, 0, -1, -3, 0, 2, B('smooth_stone'))
    g.walls(-7, 1, -1, -3, 3, 2, B('light_gray_concrete'))
    # Olive-green military band around top of walls, hazard header stripe on south street face
    for x in range(-7, -2):
        g.set(x, 3, -1, B('green_terracotta'))
        g.set(x, 3, 2, B('yellow_concrete') if x % 2 == 0 else B('black_concrete'))
    for z in (0, 1):
        g.set(-7, 3, z, B('green_terracotta'))
        g.set(-3, 3, z, B('green_terracotta'))
    # Overhanging flat concrete slab roof + small roof AC/vent and radio aerial
    g.fill(-8, 4, -2, -2, 4, 3, B('smooth_stone_slab', type='bottom'))
    g.fill(-7, 4, -1, -3, 4, 2, B('smooth_stone'))
    g.set(-6, 5, 0, B('polished_deepslate_slab', type='bottom'))
    g.set(-5, 5, 0, B('iron_block'))
    for y in (5, 6, 7):
        g.set(-3, y, -1, B('iron_bars'))
    g.set(-3, 8, -1, B('lightning_rod', facing='up', powered='false'))
    # Clear interior (x=-6..-4, z=0..1)
    g.fill(-6, 1, 0, -4, 3, 1, AIR)
    # Windows overlooking the street (south z=2) and east approach (x=-3)
    for x in (-6, -5, -4):
        g.set(x, 2, 2, B('gray_stained_glass_pane') if r.random() < 0.6 else AIR)
    for z in (0, 1):
        g.set(-3, 2, z, B('gray_stained_glass_pane') if r.random() < 0.5 else AIR)
    # Two wide-open doorways: west (x=-7, z=0..1) and north (x=-5..-4, z=-1)
    for z in (0, 1):
        g.set(-7, 1, z, AIR)
        g.set(-7, 2, z, AIR)
    for x in (-5, -4):
        g.set(x, 1, -1, AIR)
        g.set(x, 2, -1, AIR)
    # Minimal interior counter along east wall so pass-through stays 2 wide
    g.set(-4, 1, 1, B('spruce_slab', type='top'))
    # Warning sign mounted on east facade facing oncoming cars
    g.sign(-2, 2, 1, 'east', ['HALT', 'KEEP HANDS', 'VISIBLE'], glow=True)


def town_checkpoint():
    """Town street checkpoint (39x29). Fully open, loopable, week-1 runnable."""
    g = Kit('town_checkpoint', 71)
    r = g.rng

    # Whole 39x29 footprint paved: x in -19..19, z in -14..14
    g.pave(-19, -14, 19, 14, YARD, SOIL, s=6, cut=0.55)

    # East-west street, 11 wide (z=2..12, centerline z=7) near the south edge
    g.pave(-19, 2, 19, 12, ASPHALT, ASPHALT_WORN, s=5, cut=0.68, crack=0.035)
    for x in range(-19, 20):
        for z in (2, 12):
            g.set(x, 0, z, g.pick(WALK) if g.noise(x, 0, z, 4) < 0.65 else B('gravel'))
        # South sidewalk along z=13
        g.set(x, 0, 13, g.pick(WALK) if g.noise(x, 0, 13, 4) < 0.7 else g.pick(WALK_WORN))
    lane_marks(g, -18, 18, 7, color='yellow', dash=(4, 3))

    # Worn dirt/gravel inspection yard & driveway apron on the north lot
    g.pave(-15, -11, 15, 1, TRACK, TRACK_WORN, edge=0.75, s=6, cut=0.58)
    g.pave(-6, -12, 11, -3, TRACK, YARD, edge=0.5, s=5, cut=0.55)

    # Faded black-and-yellow military stop stripe across the street at x=-1
    for z in range(3, 12):
        if r.random() < 0.88:
            g.set(-1, 0, z, B('yellow_concrete') if z % 2 == 0 else B('black_concrete'))

    # --- Guard booth & boom gates across the street (x=-7..-3) ---
    _guard_booth(g, r)

    # Low concrete traffic divider island at x=-3, z=7 (clean, low-profile)
    g.set(-4, 1, 7, B('smooth_stone_slab', type='bottom'))
    g.set(-3, 1, 7, B('yellow_concrete'))
    g.set(-2, 1, 7, B('smooth_stone_slab', type='bottom'))

    # North lane boom gate (x=-3, z=3..5): lowered and snapped, leaving z=6 clear
    g.set(-3, 1, 3, B('red_concrete'))
    g.set(-3, 2, 3, B('polished_blackstone_wall'))
    g.set(-3, 2, 4, B('white_concrete'))
    g.set(-3, 2, 5, B('red_concrete'))
    # Snapped tip lying on asphalt east of the gate
    g.set(-1, 1, 4, B('white_concrete'))
    g.set(0, 1, 4, B('red_concrete'))

    # South lane boom gate (x=-3, z=12): raised upright so south lane stays open
    g.set(-3, 1, 12, B('red_concrete'))
    g.set(-3, 2, 12, B('polished_blackstone_wall'))
    for k in range(5):
        g.set(-3, 3 + k, 12, B('red_concrete' if k % 2 == 0 else 'white_concrete'))

    # Clean, well-spaced street chicane on east approach (no noisy bollard clutter)
    jersey(g, 1, 9, 'z', 3)    # south lane chicane at x=1, z=9..11 (z=6..8 wide open)
    jersey(g, 5, 3, 'z', 3)    # north lane chicane at x=5, z=3..5 (z=6..8 wide open)
    coil(g, [(2, 11), (3, 11)])

    # --- Sandbag firing nests (both wide open from behind) ---
    # Nest 1: South-west street flank facing east (x=-10..-6, z=9..12)
    sandbags(g, line(-6, 9, -6, 12) + line(-10, 12, -7, 12), h=2)
    _gun_mount(g, -7, 10, 'east')
    loot.container(g, -9, 1, 11, 'ammo_box', 'north')

    # Nest 2: North-east checkpoint apron facing east/south (x=0..4, z=-3..0)
    sandbags(g, line(4, -3, 4, 0) + line(0, 0, 3, 0), h=2, gaps=0.12)
    _gun_mount(g, 3, -1, 'east')
    # military_crate is 2 wide: placed at (1, 1, -2) facing north -> (0, 1, -2) & (2, 1, -2) both clear!
    loot.container(g, 1, 1, -2, 'military_crate', 'north')

    # --- Vehicles: Army humvee on west flank + civilian queue & inspection bay ---
    # Humvee parked on west street (k=3 faces east, spans x=-18..-10, z=3..7)
    g.paste(humvee(75, gun=True, wreck=0.20), -14, 0, 5, 3)

    # Queue Car 1: Burnt-out gray sedan crashed in south lane (k=1 faces west, spans x=6..12, z=9..11)
    g.paste(car('gray', 0.88, 76, 'sedan'), 9, 0, 10, 1)
    # Scorched road under and around the burnt sedan
    g.swap(['gray_concrete', 'gray_concrete_powder'], [B('black_concrete_powder'), B('coal_block')],
           0.8, (5, 0, 8, 13, 0, 12), 3.0, 0.45)

    # Queue Car 2: White station wagon stalled in north lane (k=1 faces west, spans x=10..16, z=4..6)
    g.paste(car('white', 0.28, 77, 'wagon'), 13, 0, 5, 1)

    # Queue Car 3: Yellow pickup pulled onto NE inspection bay (k=1 faces west, spans x=8..14, z=-3..-1)
    g.paste(car('yellow', 0.34, 78, 'pickup'), 11, 0, -2, 1)
    # Abandoned civilian luggage & duffel_bag beside the pulled-over pickup
    loot.container(g, 10, 1, -5, 'duffel_bag', 'south')
    g.barrel(12, 1, -5)
    g.set(13, 1, -5, B('brown_wool'))

    # --- White Inspection Tent on the NW open ground ---
    # k=0 opens SOUTH at (-11, 0, -4), L=8 -> spans x=-14..-8, z=-11..-4
    # Leaves wide running alleys all around: west (-19..-15), north (-14..-12), east (-7..18), south (-3..1)
    fl_insp = [B('birch_planks')] * 4 + [B('spruce_planks'), B('packed_mud')]
    g.paste(army_tent(8, 81, color='white', torn=0.15, floor=fl_insp), -11, 0, -4, 0)
    _aid_cross_on_roof(g, -11, -8)
    # Torn 2-wide escape gash in the north back wall so the tent is never a dead end
    for x in (-12, -11):
        for y in (1, 2):
            g.set(x, y, -11, AIR)
    # Inspection tent interior: triage table, washbasin, cot, medical_chest (center aisle x=-12..-11 clear)
    g.bed(-13, 1, -6, 'west', 'white')
    g.set(-13, 1, -9, B('cauldron'))
    g.set(-13, 1, -8, B('smooth_quartz_slab', type='top'))
    g.set(-13, 2, -8, B('brewing_stand', has_bottle_0='true', has_bottle_1='false', has_bottle_2='true'))
    loot.container(g, -9, 1, -8, 'medical_chest', 'west')

    # --- Open kiting courtyard & support props ---
    flood_light(g, -5, -10, 6)
    flood_light(g, 6, 1, 6)
    generator(g, -3, -11)
    pallets(g, 0, -10, 2)
    g.barrel(-1, 1, -11)
    g.set(-2, 1, -11, B('red_concrete'))
    lamp_post(g, -15, 13, 'north', 6)
    lamp_post(g, 11, 13, 'north', 6, broken=True)

    # Quarantine notice board facing south into the open lot
    _south_warning_board(g, -17, -3,
                         ['CHECKPOINT', 'CEDAR 4-C', 'BITE CHECK', 'REQUIRED'],
                         ['LEAVE BAGS', 'AT TABLE', 'WAIT TURN'])

    # Roadside quarantine warning boards framing BOTH shoulders of the east street approach
    _east_warning_board(g, 17, 13,
                        ['QUARANTINE', 'ZONE 4-C', 'STOP ENGINE', 'STAY IN CAR'])
    _east_warning_board(g, 17, 1,
                        ['USE OF LETHAL', 'FORCE', 'AUTHORISED'])

    # --- Broken back perimeter chainlink fence with wide 7-block breach (x=2..8) ---
    fence_pts = (
        line(-18, -13, -18, -5) +     # west lot wing (leaves z=-4..1 open)
        line(-17, -13, 1, -13) +      # north-west fence
        line(9, -13, 18, -13) +       # north-east fence (breach at x=2..8)
        line(18, -12, 18, -5)         # east lot wing (leaves z=-4..1 open)
    )
    chainlink(g, fence_pts, h=3, broken=0.14)
    # Breach storytelling at north fence (x=2..8, z=-13..-10)
    g.swap(['grass_block', 'dirt', 'coarse_dirt'], [B('coarse_dirt'), B('packed_mud'), B('gray_concrete_powder')],
           0.72, (2, 0, -14, 8, 0, -10), 3.0, 0.42)
    coil(g, [(1, -12), (9, -12)])
    g.set(4, 1, -12, B('skeleton_skull', rotation='6'))
    g.set(6, 1, -11, B('green_carpet'))
    g.set(7, 1, -12, B('white_carpet'))

    # --- Signs of the fall across the street & yard ---
    g.set(6, 1, 8, B('skeleton_skull', rotation='11'))
    g.set(-1, 1, 9, B('skeleton_skull', rotation='3'))
    g.set(-8, 1, 2, B('campfire', lit='false', signal_fire='false', facing='north', waterlogged='false'))
    g.tree(-17, 1, -11, 5)
    g.tree(16, 1, -11, 4)

    # Weathering: light growth so the paved street reads cleanly as cracked asphalt, not lawn
    g.vines(0.25, 5, 0.65)
    g.grow(0.06)

    # Zombies: 4 containers auto-place ~3-4 guards; add 4 sleepers -> target 7-8 total (spec: 6-10)
    g.sleepers((3, 1, 3, 17, 1, 11), 2, (('walker', 6), ('armored', 1), ('runner', 1)))
    g.sleepers((-6, 1, -11, 14, 1, -3), 2, (('walker', 5), ('armored', 2)))

    return g.finish()
