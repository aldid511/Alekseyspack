"""Dug-in military street outpost filling a city block (45x45, limit 53x53)."""
from kit import AIR, B, Kit
from parts import *
import loot


def _hazard_pillar(g, x, z, h=5):
    """Black-and-yellow striped outpost gate pillar."""
    for y in range(1, h + 1):
        g.set(x, y, z, B('yellow_concrete') if y % 2 else B('black_concrete'))


def _outpost_tower(g, cx, cz, h=8):
    """Custom 7x7 military watch tower with deepslate footings, timber/iron frame,
    sandbagged firing deck, corrugated roof overhang, radio mast, and interior ladder
    climbing cleanly onto the deck from the south-east courtyard side.
    """
    g.fill(cx - 3, 0, cz - 3, cx + 3, 0, cz + 3, B('polished_andesite'))
    for dx in (-2, 2):
        for dz in (-2, 2):
            for y in (1, 2):
                g.set(cx + dx, y, cz + dz, B('polished_deepslate'))
            for y in range(3, h + 4):
                g.set(cx + dx, y, cz + dz, B('stripped_spruce_log', axis='y'))

    for y in (3, 6):
        for i in (-1, 0, 1):
            g.set(cx + i, y, cz - 2, B('iron_bars'))
            g.set(cx + i, y, cz + 2, B('iron_bars'))
            g.set(cx - 2, y, cz + i, B('iron_bars'))
            g.set(cx + 2, y, cz + i, B('iron_bars'))

    # Ground-level sandbag bunker walls on exposed west & north legs
    sandbags(g, line(cx - 3, cz - 3, cx + 2, cz - 3) + line(cx - 3, cz - 2, cx - 3, cz + 2), h=2)
    g.barrel(cx - 2, 1, cz - 1)
    g.barrel(cx - 2, 1, cz)

    # Elevated firing deck (7x7 at y=h) with sandbag parapet + hazard corner caps
    for dx in range(-3, 4):
        for dz in range(-3, 4):
            g.set(cx + dx, h, cz + dz, B('spruce_planks') if (dx + dz) % 2 else B('dark_oak_planks'))
            if max(abs(dx), abs(dz)) == 3:
                corner = abs(dx) == 3 and abs(dz) == 3
                if corner:
                    g.set(cx + dx, h + 1, cz + dz, B('yellow_concrete'))
                    g.set(cx + dx, h + 2, cz + dz, B('black_concrete'))
                else:
                    g.set(cx + dx, h + 1, cz + dz, B('mud_bricks') if (dx + dz) % 2 else B('packed_mud'))
                    if (dx + dz) % 2 == 0:
                        g.slab(cx + dx, h + 2, cz + dz, 'mud_brick', 'bottom')

    # Overhanging corrugated roof (y=h+4) + spotlight + radio antenna mast
    for dx in range(-3, 4):
        for dz in range(-3, 4):
            if g.rng.random() < 0.94:
                g.slab(cx + dx, h + 4, cz + dz, 'deepslate_tile', 'bottom')
    for y in range(h + 5, h + 10):
        g.set(cx - 2, y, cz - 2, B('iron_bars'))
    g.set(cx - 2, h + 10, cz - 2, B('redstone_torch', lit='false'))
    g.set(cx, h + 3, cz, B('lantern', hanging='true'))

    # Spotting gun mount on the SE corner of the deck facing the gate/breach
    g.set(cx + 2, h + 1, cz + 2, B('polished_deepslate_wall'))
    g.set(cx + 2, h + 2, cz + 2, B('dispenser', facing='east'))

    # Solid timber ladder shaft on south face (stripped_spruce_log matches frame)
    g.set(cx + 1, 3, cz + 2, AIR)
    g.set(cx, 3, cz + 2, AIR)
    for y in range(1, h + 1):
        g.set(cx + 1, y, cz + 2, B('stripped_spruce_log', axis='y'))
        g.set(cx + 1, y, cz + 1, B('ladder', facing='north'))
    for y in (h + 1, h + 2):
        g.set(cx + 1, y, cz + 1, AIR)
        g.set(cx, y, cz + 1, AIR)
        g.set(cx + 1, y, cz, AIR)


def _gun_nest(g, cx, cz):
    """Elevated sandbagged heavy gun emplacement with solid timber-slat camo canopy."""
    g.fill(cx - 3, 1, cz - 3, cx + 3, 1, cz + 3, B('smooth_stone'))
    g.fill(cx - 2, 1, cz - 2, cx + 2, 1, cz + 2, B('spruce_planks'))
    for dz in (-1, 0, 1):
        g.stair(cx - 4, 1, cz + dz, 'stone_brick', 'east')
    for dx in (-1, 0, 1):
        g.stair(cx + dx, 1, cz - 4, 'stone_brick', 'south')

    # Curved 2-high sandbag parapet on south and east firing arcs (y=2..3)
    pts = line(cx - 3, cz + 3, cx + 3, cz + 3) + line(cx + 3, cz - 3, cx + 3, cz + 2)
    for x, z in pts:
        g.set(x, 2, z, B('mud_bricks') if (x + z) % 2 else B('packed_mud'))
        if (x + z) % 3 != 0:
            g.set(x, 3, z, B('packed_mud') if (x + z) % 2 else B('mud_brick_slab', type='bottom'))

    # Two mounted heavy guns covering south gate & east breach
    g.set(cx + 1, 2, cz + 2, B('polished_deepslate_wall'))
    g.set(cx + 1, 3, cz + 2, B('dispenser', facing='south'))
    g.set(cx + 2, 2, cz, B('polished_deepslate_wall'))
    g.set(cx + 2, 3, cz, B('dispenser', facing='east'))

    # Solid timber corner posts + overhead camo-netted slat ribs (zero floating carpets!)
    for dx, dz in ((-3, -3), (3, -3), (3, 3), (-3, 3)):
        for y in (2, 3, 4):
            g.set(cx + dx, y, cz + dz, B('spruce_fence'))
    # Perimeter eaves beams + two crossbeams at y=4, draped with supported moss/green carpets at y=5
    for dx in range(-3, 4):
        for dz in (-3, -1, 1, 3):
            if dx == -3 and dz == -1:
                continue  # ragged tear in the camo tarp
            g.set(cx + dx, 4, cz + dz, B('spruce_slab', type='top'))
            g.set(cx + dx, 5, cz + dz, B('moss_carpet') if (dx + dz) % 2 else B('green_carpet'))
    for dz in (-2, 0, 2):
        for dx in (-3, 3):
            g.set(cx + dx, 4, cz + dz, B('spruce_slab', type='top'))
            g.set(cx + dx, 5, cz + dz, B('green_carpet'))

    g.barrel(cx - 2, 2, cz + 2)
    g.set(cx - 1, 2, cz + 2, B('red_concrete'))


def street_outpost():
    """Dug-in army city-block strongpoint (45x45). One gate, one breach, watch tower, gun nest, supply tent."""
    g = Kit('street_outpost', 83)

    # 45x45 city block footprint: x in -22..22, z in -22..22
    g.pave(-22, -22, 22, 22, WALK, WALK_WORN, s=5, cut=0.65)
    g.pave(-19, -19, 19, 19, YARD, SOIL, s=6, cut=0.52)
    g.pave(-15, -15, 15, 15, CONC, WALK_WORN, edge=0.5, s=5, cut=0.62)
    g.pave(-5, -2, 4, 21, TRACK, TRACK_WORN, edge=0.55)
    g.pave(-12, -4, 6, 6, TRACK, TRACK_WORN, edge=0.7)

    # --- Perimeter Hesco Wall (x=-17..17, z=-17..17, thickness 2, height 3) ---
    hesco(g, -17, 16, 13, 2, 3)   # SW: x=-17..-5
    hesco(g, 5, 16, 13, 2, 3)     # SE: x=5..17
    hesco(g, -17, -17, 2, 33, 3)  # W
    hesco(g, -15, -17, 33, 2, 3)  # N
    hesco(g, 16, -15, 2, 9, 3)    # NE: z=-15..-7
    hesco(g, 16, 2, 2, 14, 3)     # SE: z=2..15

    # Razor wire apron outside intact hesco faces
    coil(g, line(-18, -14, -18, 14) + line(-14, -18, 14, -18) + line(18, 4, 18, 14) + line(-14, 18, -6, 18) + line(6, 18, 14, 18))

    # --- South Gate: Black-and-Yellow Military Gantry & Chicane ---
    _hazard_pillar(g, -4, 17, 5)
    _hazard_pillar(g, 4, 17, 5)
    for x in range(-4, 5):
        g.set(x, 6, 17, B('yellow_concrete') if x % 2 == 0 else B('black_concrete'))
        g.set(x, 6, 16, B('polished_deepslate_slab', type='top'))
    g.sign(-1, 6, 18, 'south', ['OUTPOST CEDAR', 'QUARANTINE', 'ZONE 4-B'], glow=True)
    g.sign(1, 6, 18, 'south', ['RESTRICTED', 'LETHAL FORCE', 'AUTHORISED'], glow=True)
    jersey(g, -3, 13, 'x', 4)
    jersey(g, 1, 10, 'x', 4)

    # --- East Wall Breach (x=16..17, z=-6..1): Rammed Blue Pickup & Hesco Rubble ---
    g.rubble(16, 1, -5, 2, [B('sandstone'), B('packed_mud'), B('mud_bricks'), B('coarse_dirt')], 2)
    g.rubble(16, 1, 1, 2, [B('sandstone'), B('packed_mud'), B('mud_bricks'), B('coarse_dirt')], 2)
    g.rubble(14, 1, -4, 1, [B('sandstone'), B('mud_bricks')], 1)
    g.swap(['stone', 'andesite', 'light_gray_concrete', 'grass_block', 'dirt'],
           [B('black_concrete_powder'), B('gray_concrete_powder'), B('coarse_dirt'), B('coal_block')],
           0.75, (11, 0, -7, 20, 0, 3), 3.2, 0.48)
    # Wrecked blue pickup rammed through the east breach (wreck=0.55 keeps recognizable truck shape)
    g.paste(car('blue', 0.55, 82, 'pickup'), 16, 0, -2, 1)
    sandbags(g, line(9, -5, 9, 1), h=2, gaps=0.2)
    g.set(12, 1, -5, B('campfire', lit='false', signal_fire='false', facing='north', waterlogged='false'))
    g.set(11, 1, -2, B('skeleton_skull', rotation='4'))
    g.set(13, 1, 1, B('skeleton_skull', rotation='11'))
    g.set(18, 1, -5, B('skeleton_skull', rotation='1'))

    # --- Custom Watch Tower (North-West Quadrant, centered at -10, -10) ---
    _outpost_tower(g, -10, -10, h=8)
    loot.container(g, -10, 9, -11, 'rifle_case', 'south')

    # --- Elevated Sandbagged Gun Nest (South-East Quadrant, centered at 9, 9) ---
    _gun_nest(g, 9, 9)
    loot.container(g, 8, 2, 10, 'ammo_box', 'north')

    # --- Supply Tent (North-East Quadrant, opens WEST k=1) ---
    fl_tent = [B('spruce_planks')] * 3 + [B('packed_mud')] * 2
    g.paste(army_tent(11, 83, color='green', torn=0.20, floor=fl_tent), 1, 0, -10, 1)
    for x in (6, 7):
        for y in (1, 2):
            g.set(x, y, -7, AIR)
    g.barrel(9, 1, -12)
    g.barrel(10, 1, -12)
    g.barrel(10, 2, -12)
    g.set(4, 1, -12, B('crafting_table'))
    g.bed(3, 1, -8, 'west', 'green')
    loot.container(g, 7, 1, -11, 'military_crate', 'south')
    loot.container(g, 8, 1, -8, 'ration_crate', 'north')

    # --- Courtyard Army Truck, Generators, Floodlights & Props ---
    g.paste(army_truck(84, cover=True, load=True, wreck=0.22), -11, 0, 3, 0)

    # Central power/comms pad
    g.fill(-3, 0, -4, 1, 0, 0, B('smooth_stone'))
    generator(g, -3, -3)
    generator(g, -3, -1)
    desk(g, 0, 1, -3, 'west')
    pallets(g, -2, 2, 2)
    g.barrel(1, 1, -1)
    g.set(1, 1, 0, B('red_concrete'))

    flood_light(g, -5, 7, 7)
    flood_light(g, 3, -3, 7)
    flood_light(g, 13, 13, 6)

    # Outer street-corner warning sign & skull near south-west sidewalk
    for dx in (0, 1):
        g.set(-10 + dx, 1, 19, B('spruce_fence'))
        g.set(-10 + dx, 2, 19, B('spruce_fence'))
        g.set(-10 + dx, 3, 19, B('yellow_concrete'))
        g.set(-10 + dx, 4, 19, B('black_concrete') if dx == 0 else B('yellow_concrete'))
    g.sign(-10, 3, 20, 'south', ['QUARANTINE', 'OUTPOST CEDAR', 'STAY BACK'], glow=True)
    g.sign(-9, 3, 20, 'south', ['CURFEW 1800', 'NO CIVILIANS', 'BEYOND LINE'], glow=False)
    g.set(-2, 1, 16, B('skeleton_skull', rotation='9'))

    g.vines(0.28, 5, 0.65)
    g.grow(0.14)

    # Zombies: 4 containers add ~3-4 auto guards; add 7 sleepers -> target 10-12 total (spec: 8-14)
    g.sleepers((-14, 1, -14, 14, 1, 14), 5, (('walker', 5), ('armored', 3), ('runner', 1)))
    g.sleepers((10, 1, -7, 19, 1, 3), 2, (('walker', 5), ('runner', 2)))
    return g.finish()
