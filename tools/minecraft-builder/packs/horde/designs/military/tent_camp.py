"""Small military aid and sleeping tent camp on a 26x26 town lot (front to south)."""
from kit import AIR, B, Kit
from parts import *
import loot


def _gate_post(g, x, z, h=4):
    """Black-and-yellow striped military gate post with clean stone cap."""
    for y in range(1, h + 1):
        g.set(x, y, z, B('yellow_concrete') if y % 2 else B('black_concrete'))
    g.set(x, h + 1, z, B('smooth_stone_slab', type='bottom'))


def _aid_cross_on_roof(g, cx, cz):
    """Paint a crisp 5x5 red wool cross onto the white aid tent roof so it reads from above."""
    for dx in range(-2, 3):
        for dz in range(-2, 3):
            if dx == 0 or dz == 0:
                x, z = cx + dx, cz + dz
                for y in range(7, 2, -1):
                    b = g.cells.get((x, y, z))
                    if b and 'wool' in b[0]:
                        g.set(x, y, z, B('red_wool'))
                        break


def tent_camp():
    """Aid and sleeping camp on a town lot (25x25), front to the south. Open and loopable."""
    g = Kit('tent_camp', 53)

    # Pave whole 25x25 footprint (-12..12) so nothing spills over 26x26
    g.pave(-12, -12, 12, 12, YARD, SOIL, s=6, cut=0.55)
    # South sidewalk along the front lot boundary
    for x in range(-12, 13):
        g.set(x, 0, 12, g.pick(WALK) if g.noise(x, 0, 12, 4) < 0.65 else g.pick(WALK_WORN))
    # Worn dirt paths: south entrance + central loop courtyard around the cooking fire
    g.pave(-3, 3, 3, 11, TRACK, TRACK_WORN, edge=0.5)
    g.pave(-3, -5, 8, 6, TRACK, TRACK_WORN, edge=0.6)

    # --- Perimeter chainlink fence (at +-11) with TWO wide gaps ---
    # Gap 1: South entrance gate (x=-3..3 at z=11, 7 blocks wide)
    # Gap 2: East breach where the dead broke in (z=-4..1 at x=11, 6 blocks wide)
    fence_pts = (
        line(-11, 11, -5, 11) +      # south-west
        line(5, 11, 11, 11) +        # south-east
        line(-11, -11, -11, 10) +    # west
        line(-10, -11, 11, -11) +    # north
        line(11, -10, 11, -5) +      # east-north
        line(11, 2, 11, 10)          # east-south
    )
    chainlink(g, fence_pts, h=3, broken=0.12)

    # Clean black-and-yellow gate posts at south entrance
    _gate_post(g, -4, 11, 4)
    _gate_post(g, 4, 11, 4)

    # Quarantine camp notice board just east of the south entrance
    for x in (6, 7):
        g.set(x, 1, 10, B('spruce_fence'))
        g.set(x, 2, 10, B('spruce_fence'))
        g.set(x, 3, 10, B('yellow_concrete'))
        g.set(x, 4, 10, B('black_concrete') if x == 6 else B('yellow_concrete'))
    g.sign(6, 3, 11, 'south', ['CAMP ALDER', 'AID & REST', 'QUARANTINE', 'ZONE 4'], glow=True)
    g.sign(7, 3, 11, 'south', ['REPORT ALL', 'BITES AT', 'WHITE TENT'], glow=False)

    # Low sandbag wing guarding the south-west front (leaves wide open loop behind)
    sandbags(g, line(-8, 9, -5, 9), h=2)

    # --- Three Army Tents (spaced cleanly with 2-3 block running loops around EVERY tent) ---
    # Paste orientation reminder for army_tent:
    #   k=0: doorway at (x0,z0) opens SOUTH (+z), body spans x: x0-3..x0+3, z: z0-L+1..z0
    #   k=3: doorway at (x0,z0) opens EAST  (+x), body spans x: x0-L+1..x0, z: z0-3..z0+3
    fl_aid = [B('birch_planks')] * 4 + [B('spruce_planks'), B('packed_mud')]
    fl_army = [B('spruce_planks')] * 3 + [B('packed_mud')] * 2

    # Tent 1: White Aid Tent (north-west, opens EAST k=3)
    # Doorway at (-2, -5), L=6 -> spans x=-7..-2, z=-8..-2
    # Leaves x=-10..-8 (3-block alley west), z=-10..-9 (2-block alley north), x=-1..0 (2-block alley to Tent 2)
    g.paste(army_tent(6, 101, color='white', torn=0.10, floor=fl_aid), -2, 0, -5, 3)
    _aid_cross_on_roof(g, -5, -5)
    # Torn escape gap in north wall so player can run straight through
    for x in (-6, -5):
        for y in (1, 2):
            g.set(x, y, -8, AIR)
    # Cots, medical washbasin, brewing stand, medical_chest inside aid tent
    g.bed(-6, 1, -3, 'west', 'white')
    g.bed(-6, 1, -7, 'west', 'light_gray')
    g.set(-3, 1, -7, B('cauldron'))
    g.set(-4, 1, -7, B('smooth_quartz_slab', type='top'))
    g.set(-4, 2, -7, B('brewing_stand', has_bottle_0='true', has_bottle_1='false', has_bottle_2='true'))
    loot.container(g, -4, 1, -3, 'medical_chest', 'north')

    # Tent 2: Green Sleeping Tent (north-east, opens SOUTH k=0)
    # Doorway at (4, -2), L=7 -> spans x=1..7, z=-8..-2
    # Leaves z=-10..-9 (2-block alley north), x=8..10 (3-block open ground east to breach)
    g.paste(army_tent(7, 102, color='green', torn=0.22, floor=fl_army), 4, 0, -2, 0)
    # Torn flank on east wall facing the breach
    for z in (-6, -5):
        for y in (1, 2):
            g.set(7, y, z, AIR)
    # Soldier cots + duffel_bag inside sleeping tent
    g.bed(2, 1, -7, 'north', 'green')
    g.bed(6, 1, -7, 'north', 'green')
    g.bed(2, 1, -4, 'west', 'gray')
    loot.container(g, 5, 1, -4, 'duffel_bag', 'west')

    # Tent 3: Green Supply / Mess Tent (south-west, opens EAST k=3)
    # Doorway at (-3, 4), L=6 -> spans x=-8..-3, z=1..7
    # Leaves z=-1..0 (2-block alley between Tent 1 and Tent 3), x=-10..-9 (west), z=8..10 (south)
    g.paste(army_tent(6, 103, color='green', torn=0.16, floor=fl_army), -3, 0, 4, 3)
    # Torn south escape gap
    for x in (-6, -5):
        for y in (1, 2):
            g.set(x, y, 7, AIR)
    # Supply barrels, workbench, ration_crate inside Tent 3
    g.barrel(-7, 1, 2)
    g.barrel(-7, 1, 3)
    g.barrel(-7, 2, 2)
    g.set(-4, 1, 2, B('crafting_table'))
    loot.container(g, -5, 1, 5, 'ration_crate', 'north')

    # --- Central Cooking Spot & Open Courtyard (x=1..7, z=1..7) ---
    # Stone-ringed fire pit at (4, 1, 4) with solid timber crossbar & hanging pot/lantern
    g.set(4, 0, 4, B('coarse_dirt'))
    g.set(4, 1, 4, B('campfire', lit='false', signal_fire='false', facing='north', waterlogged='false'))
    for dx, dz in ((-1, 0), (1, 0), (0, -1), (0, 1)):
        g.slab(4 + dx, 1, 4 + dz, 'cobblestone', 'bottom')
    for sx in (2, 6):
        g.set(sx, 1, 4, B('spruce_fence'))
        g.set(sx, 2, 4, B('spruce_fence'))
        g.set(sx, 3, 4, B('spruce_fence'))
    for sx in (2, 3, 4, 5, 6):
        g.set(sx, 4, 4, B('spruce_slab', type='bottom'))
    g.set(4, 3, 4, B('chain', axis='y'))
    g.set(4, 2, 4, B('lantern', hanging='true'))

    # Log benches north/south of the fire
    for x in (3, 4, 5):
        g.set(x, 1, 6, B('spruce_log', axis='x'))
    for z in (2, 3):
        g.set(1, 1, z, B('spruce_log', axis='z'))

    # Supply barrels, pallets, fuel cans, floodlight & generator
    pallets(g, 7, 7, 2)
    g.barrel(9, 1, 7)
    g.barrel(9, 1, 8)
    g.barrel(9, 2, 7)
    g.set(8, 1, 9, B('red_concrete'))
    g.set(9, 1, 9, B('green_concrete'))
    flood_light(g, 0, 8, 5)
    generator(g, -9, 9)

    # --- East Breach storytelling (z=-4..1, x=8..11) ---
    g.swap(['grass_block', 'dirt', 'coarse_dirt'], [B('coarse_dirt'), B('packed_mud'), B('gray_concrete_powder')],
           0.75, (8, 0, -4, 11, 0, 2), 3, 0.4)
    coil(g, [(10, -4), (10, 2)])
    g.set(9, 1, -2, B('skeleton_skull', rotation='4'))
    g.set(10, 1, 0, B('skeleton_skull', rotation='12'))
    g.set(9, 1, 1, B('green_carpet'))
    g.set(8, 1, -3, B('white_carpet'))
    g.barrel(10, 1, -3)

    # Overgrown tree in NW corner (clear of Tent 1 at x=-7..-2)
    g.tree(-9, 1, -9, 4)

    # Weathering
    g.vines(0.25, 5, 0.65)
    g.grow(0.18)

    # Zombies: 3 containers add guards; place 3 sleepers -> target 4-6 total (spec: 3-7)
    g.sleepers((-7, 1, -6, 8, 1, 7), 3, (('walker', 6), ('armored', 1), ('runner', 1)))
    return g.finish()
