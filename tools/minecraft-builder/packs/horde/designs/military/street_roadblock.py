"""Military street roadblock across a north-south road (widths 11, 19, 24)."""
from kit import AIR, B, Kit
from parts import *
import loot


def _hazard_post(g, x, z, h=2):
    """Black-and-yellow quarantine bollard."""
    for y in range(1, h + 1):
        g.set(x, y, z, B('yellow_concrete') if y % 2 else B('black_concrete'))


def _warning_board(g, x, z, facing='south', lines_l=None, lines_r=None):
    """2-wide black-and-yellow military quarantine warning board on timber posts.
    Occupies (x, z) and (x+1, z); signs mount on z+1 (south) or z-1 (north).
    """
    if lines_l is None:
        lines_l = ['QUARANTINE', 'ZONE 4-B', 'STOP ENGINE', 'STAY IN CAR']
    for dx in (0, 1):
        g.set(x + dx, 1, z, B('spruce_fence'))
        g.set(x + dx, 2, z, B('spruce_fence'))
        g.set(x + dx, 3, z, B('yellow_concrete'))
        g.set(x + dx, 4, z, B('black_concrete') if dx == 0 else B('yellow_concrete'))
    dz = 1 if facing == 'south' else -1
    g.sign(x, 3, z + dz, facing, lines_l, glow=True)
    if lines_r:
        g.sign(x + 1, 3, z + dz, facing, lines_r, glow=False)


def _road_markings(g, x0, x1, z0, z1, width):
    """North-south road markings: flush curbs, lane lines, and yellow-black stop bar."""
    for z in range(z0, z1 + 1):
        for ex in (x0, x1):
            g.set(ex, 0, z, g.pick(WALK) if g.noise(ex, 0, z, 4) < 0.65 else B('gravel'))

    if width <= 13:
        # 2-lane street: dashed yellow centerline at x=0
        for z in range(z0 + 1, z1):
            if (z - z0) % 5 < 3 and g.rng.random() < 0.88:
                g.set(0, 0, z, B('yellow_concrete'))
    elif width <= 20:
        # Avenue: double yellow center + white lane dashes
        for z in range(z0 + 1, z1):
            if g.rng.random() < 0.85:
                g.set(-1, 0, z, B('yellow_concrete'))
                g.set(1, 0, z, B('yellow_concrete'))
            if (z - z0) % 5 < 3 and g.rng.random() < 0.85:
                g.set(-5, 0, z, B('white_concrete'))
                g.set(5, 0, z, B('white_concrete'))
    else:
        # Highway (24 wide): double yellow median + 4-lane white dashes
        for z in range(z0 + 1, z1):
            if g.rng.random() < 0.88:
                g.set(-1, 0, z, B('yellow_concrete'))
                g.set(0, 0, z, B('yellow_concrete'))
            if (z - z0) % 5 < 3 and g.rng.random() < 0.85:
                for lx in (-6, 5):
                    g.set(lx, 0, z, B('white_concrete'))

    # Faded black-and-yellow military stop stripe across south approach
    for x in range(x0 + 1, x1):
        if g.rng.random() < 0.85:
            g.set(x, 0, z1 - 1, B('yellow_concrete') if x % 2 == 0 else B('black_concrete'))


def _gun_mount(g, x, z, facing='south'):
    """Tripod-mounted heavy gun behind sandbags."""
    g.set(x, 1, z, B('polished_deepslate_wall'))
    g.set(x, 2, z, B('dispenser', facing=facing))


def street_roadblock(width=11):
    """Army zigzag roadblock across a north-south road. Fully open and loopable."""
    g = Kit('street_roadblock', 41 + width)

    x0 = -(width // 2)
    x1 = x0 + width - 1
    z0, z1 = -9, 9  # 19 blocks along the road (limit 20)

    g.pave(x0, z0, x1, z1, ASPHALT, ASPHALT_WORN, s=5, cut=0.66, crack=0.035)
    _road_markings(g, x0, x1, z0, z1, width)

    if width <= 13:
        # Street (11 wide, x in -5..5)
        # Humvee parked north-west (x=-4..0, z=-8..0), loopable on all 4 sides (x=-5, x=1..5, z=-9, z=1..9)
        g.paste(humvee(13, gun=True, wreck=0.16), -2, 0, -4, 0)

        # Zigzag row 1 (south-west): jersey barriers at z=5 (x=-4..-1)
        jersey(g, -4, 5, 'x', 4)
        _hazard_post(g, -1, 5, 2)
        coil(g, [(-4, 6), (-3, 6)])

        # Zigzag row 2 (east firing nest): sandbags at z=0 (x=2..4) and x=4 (z=-1..-3)
        # Wide diagonal corridor through z=1..4, plus open lanes at x=1 and x=5
        sandbags(g, [(2, 0), (3, 0), (4, 0), (4, -1), (4, -2), (4, -3)], h=2)
        _gun_mount(g, 3, -1, 'south')

        # Flood light + ammo/fuel barrels at north-east
        flood_light(g, 4, -7, 5)
        g.barrel(3, 1, -7)
        g.set(3, 1, -8, B('red_concrete'))

        # 2-wide quarantine warning board on south-east shoulder (x=3..4, z=6, sign on z=7)
        _warning_board(g, 3, 6, 'south',
                       ['QUARANTINE', 'ZONE 4-B', 'STOP ENGINE', 'STAY IN CAR'],
                       ['USE OF LETHAL', 'FORCE', 'AUTHORISED'])

        # Loot containers (all open, no roof, loopable)
        loot.container(g, 2, 1, -3, 'military_crate', 'north')
        loot.container(g, 2, 1, -2, 'ammo_box', 'west')
        loot.container(g, -2, 1, 3, 'duffel_bag', 'north')

        # Signs of the fall: scorched approach, spent fire, skull
        g.swap(['gray_concrete', 'gray_concrete_powder'], B('black_concrete_powder'), 0.7, (0, 0, 2, 4, 0, 5), 3, 0.45)
        g.set(1, 1, 4, B('skeleton_skull', rotation='5'))
        g.set(-3, 1, 2, B('campfire', lit='false', signal_fire='false', facing='north', waterlogged='false'))

        g.sleepers((-4, 1, 2, 4, 1, 8), 2, (('walker', 5), ('armored', 2)))

    elif width <= 20:
        # Avenue (19 wide, x in -9..9)
        g.paste(humvee(17, gun=True, wreck=0.16), -4, 0, -3, 0)     # x=-6..-2, z=-7..1
        g.paste(car('white', 0.52, 22, 'sedan'), 6, 0, 3, 2)        # x=5..7, z=0..6, fully loopable

        # Zigzag row 1 (south-west): jersey barriers at z=5 (x=-8..-3) + hazard bollard
        jersey(g, -8, 5, 'x', 6)
        _hazard_post(g, -2, 5, 2)
        coil(g, [(-8, 6), (-7, 6), (-6, 6)])

        # Zigzag row 2 (center-east sandbag firing nest + east jersey wing)
        sandbags(g, line(0, -1, 3, -1) + line(3, -2, 3, -4), h=2)
        _gun_mount(g, 2, -2, 'south')
        jersey(g, 5, -4, 'x', 3)  # x=5..7, leaves x=4 and x=8..9 open

        # Flood light, generator, pallets, barrels behind north line
        flood_light(g, 7, -7, 6)
        generator(g, 4, -7)
        pallets(g, 0, -7, 2)
        g.barrel(-8, 1, -6)
        g.barrel(-8, 1, -5)
        g.set(-8, 1, -7, B('red_concrete'))

        # Quarantine warning boards flanking south approach
        _warning_board(g, 6, 7, 'south',
                       ['QUARANTINE', 'ZONE 4-B', 'STOP ENGINE', 'NO ENTRY'],
                       ['INSPECTION', 'LANE CLOSED', 'TURN BACK'])
        _warning_board(g, -8, 7, 'south',
                       ['HALT', 'LETHAL FORCE', 'AUTHORISED', 'BY ORDER'])

        # Containers (all open, loopable)
        loot.container(g, 0, 1, -3, 'military_crate', 'north')
        loot.container(g, 2, 1, -3, 'ammo_box', 'north')
        loot.container(g, -5, 1, 3, 'duffel_bag', 'north')

        # Signs of the fall: scorched road by stalled car, skulls
        g.swap(['gray_concrete', 'gray_concrete_powder'], B('black_concrete_powder'), 0.72, (3, 0, 0, 8, 0, 6), 3, 0.45)
        g.set(3, 1, 3, B('skeleton_skull', rotation='11'))
        g.set(-1, 1, 1, B('skeleton_skull', rotation='3'))

        g.sleepers((-8, 1, 2, 8, 1, 8), 2, (('walker', 5), ('armored', 2), ('runner', 1)))

    else:
        # Highway (24 wide, x in -12..11)
        g.paste(humvee(29, gun=True, wreck=0.18), -3, 0, -3, 0)     # x=-5..-1, z=-7..1
        g.paste(car('red', 0.85, 31, 'sedan'), 7, 0, 3, 2)          # burnt sedan x=6..8, z=0..6
        g.paste(car('blue', 0.38, 32, 'pickup'), -9, 0, -3, 0)      # pickup x=-10..-8, z=-6..0 (2-block gap to humvee & curb!)

        # Zigzag row 1 (south-west jersey line with central breach)
        jersey(g, -11, 5, 'x', 4)   # -11..-8
        jersey(g, -5, 5, 'x', 4)    # -5..-2
        _hazard_post(g, -1, 5, 2)
        coil(g, [(-11, 6), (-10, 6), (-4, 6), (-3, 6)])

        # Zigzag row 2 (center-east sandbag nest + far-east sandbag flank + north-east jersey wing)
        sandbags(g, line(1, -1, 4, -1) + line(4, -2, 4, -4), h=2)
        _gun_mount(g, 3, -2, 'south')
        sandbags(g, line(7, -4, 10, -4) + line(10, -5, 10, -6), h=2, gaps=0.15)
        jersey(g, 0, -6, 'x', 3)

        # Flood lights, generator, pallets, barrels
        flood_light(g, 9, -8, 6)
        flood_light(g, -7, -8, 5)
        generator(g, 6, -8)
        pallets(g, 2, -8, 2)
        g.barrel(-1, 1, -8)
        g.set(-2, 1, -8, B('red_concrete'))

        # Quarantine warning boards flanking highway approach
        _warning_board(g, 9, 7, 'south',
                       ['QUARANTINE', 'ZONE 4-B', 'HIGHWAY', 'CLOSED'],
                       ['NO PASSAGE', 'SOUTHBOUND', 'OR NORTH'])
        _warning_board(g, -11, 7, 'south',
                       ['HALT', 'LETHAL FORCE', 'AUTHORISED', 'BY ORDER'])

        # Containers (all open, loopable)
        loot.container(g, 1, 1, -3, 'military_crate', 'north')
        loot.container(g, 3, 1, -3, 'ammo_box', 'north')
        loot.container(g, -4, 1, 3, 'duffel_bag', 'north')

        # Signs of the fall: burnt patch under wrecked sedan, spent campfire, skulls
        g.swap(['gray_concrete', 'gray_concrete_powder'], [B('black_concrete_powder'), B('coal_block')],
               0.8, (5, 0, 0, 10, 0, 6), 3.2, 0.45)
        g.set(5, 1, 5, B('campfire', lit='false', signal_fire='false', facing='north', waterlogged='false'))
        g.set(5, 1, 1, B('skeleton_skull', rotation='7'))
        g.set(-6, 1, 5, B('skeleton_skull', rotation='13'))
        g.set(0, 1, 1, B('skeleton_skull', rotation='2'))

        g.sleepers((-10, 1, 2, 10, 1, 8), 2, (('walker', 5), ('armored', 2), ('runner', 1)))

    # Keep overgrowth very light on paved road so it reads as weeds in cracks, not lawn
    g.grow(0.03)
    return g.finish()
