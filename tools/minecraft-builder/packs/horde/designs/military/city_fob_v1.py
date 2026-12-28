"""Main quarter of an overrun military Forward Operating Base (51x51, limit 53x53).
Hesco wall with south gate & east breach, two towers (one via optional crate/catwalk climb),
command tent, barracks tents, white aid tent, motor pool (tank + army truck + humvee),
inner-walled ammo dump, and small helipad.
"""
from kit import AIR, B, Kit
from parts import *
import loot


def _hazard_pillar(g, x, z, h=5):
    """Black-and-yellow striped military gate pillar."""
    for y in range(1, h + 1):
        g.set(x, y, z, B('yellow_concrete') if y % 2 else B('black_concrete'))


def _fob_tower(g, cx, cz, h=8, ladder_side='east', parkour_entry=False):
    """7x7 FOB watch tower with deepslate footings, timber/iron frame, sandbag parapet,
    corrugated roof, and radio antenna.
    If parkour_entry=True, ladder starts at mid-deck (y=4) on the west face for the optional climb.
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

    # Elevated firing deck (7x7 at y=h)
    for dx in range(-3, 4):
        for dz in range(-3, 4):
            g.set(cx + dx, h, cz + dz, B('spruce_planks') if (dx + dz) % 2 else B('dark_oak_planks'))
            if max(abs(dx), abs(dz)) == 3:
                if abs(dx) == 3 and abs(dz) == 3:
                    g.set(cx + dx, h + 1, cz + dz, B('yellow_concrete'))
                    g.set(cx + dx, h + 2, cz + dz, B('black_concrete'))
                else:
                    g.set(cx + dx, h + 1, cz + dz, B('mud_bricks') if (dx + dz) % 2 else B('packed_mud'))
                    if (dx + dz) % 2 == 0:
                        g.slab(cx + dx, h + 2, cz + dz, 'mud_brick', 'bottom')

    # Corrugated roof + antenna mast
    for dx in range(-3, 4):
        for dz in range(-3, 4):
            if g.rng.random() < 0.94:
                g.slab(cx + dx, h + 4, cz + dz, 'deepslate_tile', 'bottom')
    for y in range(h + 5, h + 10):
        g.set(cx, y, cz, B('iron_bars'))
    g.set(cx, h + 10, cz, B('redstone_torch', lit='false'))
    g.set(cx, h + 3, cz, B('lantern', hanging='true'))

    if not parkour_entry:
        # Standard full-height ground ladder on the north face facing courtyard
        g.set(cx + 1, 3, cz - 2, AIR)
        g.set(cx, 3, cz - 2, AIR)
        for y in range(1, h + 1):
            g.set(cx + 1, y, cz - 2, B('stripped_spruce_log', axis='y'))
            g.set(cx + 1, y, cz - 1, B('ladder', facing='south'))
        for y in (h + 1, h + 2):
            g.set(cx + 1, y, cz - 1, AIR)
            g.set(cx, y, cz - 1, AIR)
            g.set(cx + 1, y, cz, AIR)
    else:
        # Parkour entry: mid-level landing at y=4 on the west edge (cx-3, cz-2..cz-1),
        # with upper ladder climbing y=5..h onto the deck!
        for dz in (-2, -1, 0):
            g.set(cx - 3, 4, cz + dz, B('spruce_planks'))
        # Clear west iron-bar brace & air space on the mid-deck landing
        for dz in (-2, -1, 0):
            for y in (5, 6):
                g.set(cx - 3, y, cz + dz, AIR)
                g.set(cx - 2, y, cz + dz, AIR)
        # Upper ladder starts at y=5 on top of the y=4 mid-deck, backed by timber column
        for y in range(5, h + 1):
            g.set(cx - 2, y, cz - 1, B('stripped_spruce_log', axis='y'))
            g.set(cx - 3, y, cz - 1, B('ladder', facing='west'))
        # Clear sandbag parapet right at ladder exit so player steps straight onto deck
        for y in (h + 1, h + 2):
            g.set(cx - 3, y, cz - 1, AIR)
            g.set(cx - 2, y, cz - 1, AIR)
            g.set(cx - 1, y, cz - 1, AIR)


def _command_tent_fob(g, x0, z0, x1, z1):
    """9-wide x 12-long FOB command tent opening south, with tactical map table & radio rack."""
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
            ry = 3 if dx == 4 else 4 if dx == 3 else 5 if dx >= 1 else 6
            if rib or g.noise(x, 0, z, 3.2) > 0.20:
                g.set(x, ry, z, R if rib else W)
            if dx == 4:
                for y in (1, 2):
                    g.set(x, y, z, B('gray_stained_glass_pane') if y == 2 and not rib and z % 2 else (R if rib else W))
        if z in (z0, z1):
            for x in range(x0 + 1, x1):
                dx = abs(x - cx)
                lim = 3 if dx == 3 else 4 if dx >= 1 else 5
                for y in range(1, lim + 1):
                    if z == z1 and dx <= 1 and y <= 3:
                        continue
                    g.set(x, y, z, W)
        if rib and z0 < z < z1:
            g.set(cx, 5, z, B('spruce_fence'))
            g.set(cx, 4, z, B('lantern', hanging='true'))

    # Map table in center
    for x in (cx - 1, cx, cx + 1):
        for z in (z0 + 4, z0 + 5, z0 + 6):
            g.set(x, 1, z, B('spruce_slab', type='top'))
            g.set(x, 2, z, B('red_carpet') if (x == cx and z == z0 + 5) else B('green_carpet'))
    # Radio rack along west interior wall
    for z in (z0 + 3, z0 + 4, z0 + 5, z0 + 6):
        g.set(x0 + 1, 1, z, B('polished_deepslate') if z % 2 == 0 else B('iron_block'))
        g.set(x0 + 1, 2, z, B('observer', facing='east') if z % 2 == 0 else B('redstone_lamp', lit='false'))
    # Torn east escape flap
    for z in (z1 - 4, z1 - 3):
        for y in (1, 2):
            g.set(x1, y, z, AIR)


def _aid_cross_on_roof(g, cx, cz):
    """Paint a crisp 5x5 red wool cross onto the white aid tent roof."""
    for dx in range(-2, 3):
        for dz in range(-2, 3):
            if dx == 0 or dz == 0:
                x, z = cx + dx, cz + dz
                for y in range(7, 2, -1):
                    b = g.cells.get((x, y, z))
                    if b and 'wool' in b[0]:
                        g.set(x, y, z, B('red_wool'))
                        break


def _helipad(g, cx, cz):
    """Small military helipad (radius 5.3) with crisp white 'H', hazard edge, and beacon lights."""
    import math
    for dx in range(-5, 6):
        for dz in range(-5, 6):
            dist = math.hypot(dx, dz)
            if dist <= 5.4:
                x, z = cx + dx, cz + dz
                H = (abs(dx) == 2 and abs(dz) <= 2) or (dz == 0 and abs(dx) <= 2)
                ring = 4.5 < dist <= 5.4
                if H:
                    blk = B('white_concrete')
                elif ring:
                    blk = B('yellow_concrete') if (dx + dz) % 2 == 0 else B('black_concrete')
                else:
                    blk = g.pick(ASPHALT) if g.noise(x, 0, z, 4) < 0.7 else B('gray_concrete_powder')
                g.set(x, 0, z, blk)
                g.set(x, 1, z, AIR)
    # Four corner landing beacons
    for dx, dz in ((-5, 0), (5, 0), (0, -5), (0, 5)):
        g.set(cx + dx, 1, cz + dz, B('redstone_torch', lit='false'))
    # Windsock pole on SE edge of helipad
    for y in range(1, 5):
        g.set(cx + 6, y, cz + 4, B('spruce_fence'))
    g.set(cx + 6, 5, cz + 4, B('orange_wool'))
    g.set(cx + 5, 5, cz + 4, B('white_wool'))


def city_fob():
    """Main quarter of an overrun military FOB (51x51). High-risk, high-reward stronghold."""
    g = Kit('city_fob', 113)

    # 51x51 city block: x in -25..25, z in -25..25
    g.pave(-25, -25, 25, 25, WALK, WALK_WORN, s=5, cut=0.65)
    g.pave(-23, -23, 23, 23, YARD, SOIL, s=6, cut=0.52)
    g.pave(-20, -20, 20, 20, CONC, WALK_WORN, edge=0.35, s=5, cut=0.62)
    # Main internal asphalt/track roads
    g.pave(-3, -6, 3, 24, ASPHALT, ASPHALT_WORN, s=5, cut=0.66, crack=0.03)
    g.pave(-19, 3, 22, 8, TRACK, TRACK_WORN, edge=0.6)

    # --- Outer Hesco Fortress Wall (x=-22..22, z=-22..22, 2 thick, height 3) ---
    hesco(g, -22, 21, 18, 2, 3)    # South-West: x=-22..-5
    hesco(g, 5, 21, 18, 2, 3)      # South-East: x=5..22
    hesco(g, -22, -22, 2, 43, 3)   # West: x=-22..-21
    hesco(g, -20, -22, 43, 2, 3)   # North: z=-22..-21
    hesco(g, 21, -20, 2, 22, 3)    # East-North: z=-20..1
    hesco(g, 21, 10, 2, 11, 3)     # East-South: z=10..20 (breach is z=2..9!)

    # Razor wire around intact outer hesco flanks
    coil(g, line(-23, -19, -23, 19) + line(-19, -23, 19, -23) +
         line(23, -19, 23, 0) + line(23, 11, 23, 19) +
         line(-19, 23, -6, 23) + line(6, 23, 19, 23))

    # --- South Main Gate (x=-4..4, z=21..22) ---
    _hazard_pillar(g, -4, 22, 5)
    _hazard_pillar(g, 4, 22, 5)
    for x in range(-4, 5):
        g.set(x, 6, 22, B('yellow_concrete') if x % 2 == 0 else B('black_concrete'))
        g.set(x, 6, 21, B('polished_deepslate_slab', type='top'))
    g.sign(-1, 6, 23, 'south', ['FOB REDLINE', 'QUARANTINE HQ', 'ZONE 4'], glow=True)
    g.sign(1, 6, 23, 'south', ['LETHAL FORCE', 'AUTHORISED', 'TURN BACK'], glow=True)
    # Gate chicane
    jersey(g, -3, 18, 'x', 4)
    jersey(g, 1, 15, 'x', 3)

    # --- East Wall Breach (x=21..22, z=2..9): Rammed Wreck, Scorched Rubble & Fallback Line ---
    g.rubble(21, 1, 2, 2, [B('sandstone'), B('packed_mud'), B('mud_bricks'), B('coarse_dirt')], 2)
    g.rubble(21, 1, 9, 2, [B('sandstone'), B('packed_mud'), B('mud_bricks'), B('coarse_dirt')], 2)
    g.rubble(18, 1, 4, 1, [B('sandstone'), B('mud_bricks')], 1)
    g.rubble(23, 1, 3, 1, [B('sandstone'), B('packed_mud')], 1)
    g.rubble(23, 1, 7, 1, [B('sandstone'), B('packed_mud')], 1)
    g.swap(['stone', 'andesite', 'light_gray_concrete', 'grass_block', 'dirt', 'gravel'],
           [B('black_concrete_powder'), B('gray_concrete_powder'), B('coarse_dirt'), B('coal_block')],
           0.76, (15, 0, 1, 24, 0, 10), 3.2, 0.48)
    g.paste(car('red', 0.56, 115, 'van'), 21, 0, 5, 1)  # crashed red van jammed through breach
    # Fallback sandbag defense arc inside the breach
    sandbags(g, line(15, 2, 15, 8), h=2, gaps=0.18)
    g.set(14, 1, 4, B('polished_deepslate_wall'))
    g.set(14, 2, 4, B('dispenser', facing='east'))
    loot.container(g, 14, 1, 6, 'ammo_box', 'west')
    g.set(17, 1, 7, B('campfire', lit='false', signal_fire='false', facing='north', waterlogged='false'))
    g.set(16, 1, 3, B('skeleton_skull', rotation='5'))
    g.set(18, 1, 8, B('skeleton_skull', rotation='12'))

    # --- TWO Watch Towers ---
    # Tower 1 (SW, standard ladder): centered at (-16, 16) -> x=-19..-13, z=13..19
    _fob_tower(g, -16, 16, h=8, parkour_entry=False)
    loot.container(g, -17, 9, 17, 'rifle_case', 'north')  # right is east (-16, 9, 17), clear

    # Tower 2 (NE, OPTIONAL CLIMB via crate/container parkour -> mid-deck -> upper ladder):
    # Centered at (16, -16) -> x=13..19, z=-19..-13
    _fob_tower(g, 16, -16, h=8, parkour_entry=True)
    loot.container(g, 16, 9, -17, 'rifle_case', 'south')  # right is west (15, 9, -17), clear

    # Optional Parkour Climb up to Tower 2's west mid-deck (at x=13, y=4, z=-17):
    # Shipping container at x=7..11, y=1..3, z=-19..-17 + stepped supply pallets + Hesco step
    g.fill(7, 1, -19, 11, 3, -17, B('green_terracotta'))
    for x in range(7, 12):
        g.set(x, 3, -17, B('yellow_concrete') if x % 2 else B('green_terracotta'))
    # Stepped crate climb from west side onto the shipping container roof (y=1 -> y=2 -> y=3 -> y=4)
    g.set(5, 1, -18, B('yellow_concrete'))              # bright visual cue for the optional climb
    g.set(6, 1, -18, B('oak_planks'))
    g.set(6, 2, -18, B('barrel', facing='up', open='false'))  # step 2 (y=2) -> steps onto container y=3 at (7,3,-18)
    g.set(12, 1, -18, B('packed_mud'))
    g.set(12, 2, -18, B('mud_bricks'))
    g.set(12, 3, -18, B('packed_mud'))
    g.set(12, 4, -18, B('mud_bricks'))  # step 4 (y=4) -> steps directly onto tower mid-deck (13,4,-18)!
    g.set(13, 5, -16, B('lantern', hanging='false'))    # mid-deck climb beacon (off the step path)

    # --- Inner-Walled Ammo Dump (NW Quadrant: x=-20..-8, z=-20..-7) ---
    # Inner Hesco blast wall on south (z=-7) and east (x=-8), with a single guarded entry at x=-11..-9, z=-7
    hesco(g, -20, -7, 9, 1, 2)    # south inner wall x=-20..-12
    hesco(g, -8, -20, 1, 14, 2)   # east inner wall z=-20..-7
    # Hazard stripes & danger signs flanking the ammo dump entrance
    for x in (-12, -8):
        g.set(x, 3, -7, B('yellow_concrete'))
    g.sign(-12, 2, -6, 'south', ['DANGER', 'EXPLOSIVES', 'AMMO DUMP'], glow=True)
    g.sign(-8, 2, -6, 'south', ['NO SMOKING', 'NO OPEN', 'FLAME'], glow=True)
    # Sheltered concrete munitions bunker inside the NW corner (x=-19..-13, z=-19..-14, open south)
    g.fill(-19, 1, -19, -13, 3, -19, B('polished_deepslate'))
    g.fill(-19, 1, -19, -19, 3, -14, B('polished_deepslate'))
    g.fill(-13, 1, -19, -13, 3, -14, B('polished_deepslate'))
    g.fill(-19, 4, -19, -13, 4, -14, B('smooth_stone_slab', type='bottom'))
    # Hazard eave trim & sandbag blast reinforcement on top of ammo bunker roof
    for x in range(-19, -12):
        g.set(x, 4, -14, B('yellow_concrete') if x % 2 == 0 else B('black_concrete'))
    for x in range(-18, -13):
        g.set(x, 5, -18, B('mud_bricks') if x % 2 == 0 else B('packed_mud'))
        g.set(x, 5, -15, B('mud_brick_slab', type='bottom'))
    g.set(-16, 5, -17, B('iron_trapdoor', facing='south', half='bottom', open='false', powered='false', waterlogged='false'))
    # Stacked TNT & munition crates inside the ammo dump
    g.set(-18, 1, -18, B('tnt'))
    g.set(-17, 1, -18, B('tnt'))
    g.set(-18, 2, -18, B('tnt'))
    g.set(-14, 1, -18, B('red_concrete'))
    g.barrel(-14, 1, -17)
    pallets(g, -18, -11, 2)
    g.set(-10, 1, -18, B('tnt'))
    g.set(-10, 1, -17, B('red_concrete'))
    # Ammo dump containers: 2 ordnance_crate + 1 ammo_box
    loot.container(g, -16, 1, -16, 'ordnance_crate', 'south')  # uses (-16,-16) & (-17,-16)
    loot.container(g, -10, 1, -15, 'ordnance_crate', 'south')  # uses (-10,-15) & (-11,-15)
    loot.container(g, -10, 1, -11, 'ammo_box', 'west')

    # --- Command Tent (North-Center: x=-5..3, z=-19..-8) + Radio Mast ---
    _command_tent_fob(g, -5, -19, 3, -8)
    loot.container(g, -4, 1, -18, 'gun_safe', 'east')
    loot.container(g, 1, 1, -17, 'military_crate', 'south')  # uses (1,-17) & (0,-17)
    # Tall comms mast just east of command tent at (4, -19)
    for y in range(1, 17):
        g.set(4, y, -19, B('yellow_concrete') if y in (6, 12) else B('polished_deepslate_wall') if y < 10 else B('iron_bars'))
    g.set(4, 17, -19, B('ochre_froglight', axis='y'))
    g.set(4, 18, -19, B('red_stained_glass'))

    # --- Barracks Tents (2 Green Tents) & White Aid Tent ---
    fl_army = [B('spruce_planks')] * 3 + [B('packed_mud')] * 2
    fl_aid = [B('birch_planks')] * 4 + [B('spruce_planks'), B('packed_mud')]

    # Barracks Tent 1: opens WEST (k=1) at (5, -7), L=7 -> spans x=5..11, z=-10..-4
    g.paste(army_tent(7, 97, color='green', torn=0.15, floor=fl_army), 5, 0, -7, 1)
    g.bed(7, 1, -9, 'west', 'green')
    g.bed(7, 1, -5, 'west', 'green')
    g.bed(10, 1, -5, 'east', 'green')
    loot.container(g, 10, 1, -9, 'ration_crate', 'south')

    # Barracks Tent 2: opens SOUTH (k=0) at (16, -5), L=7 -> spans x=13..19, z=-11..-5
    g.paste(army_tent(7, 98, color='green', torn=0.22, floor=fl_army), 16, 0, -5, 0)
    g.bed(14, 1, -7, 'north', 'green')
    g.bed(18, 1, -7, 'north', 'green')
    loot.container(g, 16, 1, -10, 'military_crate', 'south')  # uses (16,-10) & (15,-10)

    # White Aid Tent (Medevac beside Helipad): opens WEST (k=1) at (5, 2), L=7 -> spans x=5..11, z=-1..5
    g.paste(army_tent(7, 99, color='white', torn=0.14, floor=fl_aid), 5, 0, 2, 1)
    _aid_cross_on_roof(g, 8, 2)
    # Torn south medevac flap facing the helipad
    for x in (7, 8):
        for y in (1, 2):
            g.set(x, y, 5, AIR)
    g.bed(7, 1, 0, 'west', 'white')
    g.bed(7, 1, 4, 'west', 'light_gray')
    g.set(10, 1, 4, B('cauldron'))
    g.set(10, 1, 3, B('smooth_quartz_slab', type='top'))
    g.set(10, 2, 3, B('brewing_stand', has_bottle_0='true', has_bottle_1='false', has_bottle_2='true'))
    loot.container(g, 10, 1, 0, 'medical_chest', 'south')

    # --- Small Helipad (South-East Quadrant, centered at 12, 14) ---
    _helipad(g, 12, 14)

    # --- Motor Pool (West Flank: Tank, Army Truck, Humvee) ---
    # Tank facing south (k=0): 7 wide x 11 long + gun -> x=-18..-12, z=-3..9
    g.paste(tank(95, wreck=0.18), -15, 0, 2, 0)
    # Army Truck facing south (k=0): 5 wide x 13 long -> x=-10..-6, z=-4..8
    g.paste(army_truck(96, cover=True, load=True, wreck=0.22), -8, 0, 2, 0)
    # Humvee guarding south-west motor pool exit (k=3 facing east): 9 long x=-12..-4, 5 wide z=13..17
    g.paste(humvee(94, gun=True, wreck=0.18), -8, 0, 15, 3)

    # Motor pool crates, generators & fuel
    generator(g, -19, 10)
    generator(g, -5, -6)
    g.barrel(-19, 1, -4)
    g.barrel(-19, 1, -3)
    g.set(-19, 1, -2, B('red_concrete'))
    loot.container(g, -16, 1, 11, 'military_crate', 'south')  # uses (-16,11) & (-17,11) in clear motor pool bay
    loot.container(g, -11, 1, 10, 'ammo_box', 'south')

    # --- Floodlights & Final Fall Storytelling ---
    flood_light(g, -4, 10, 7)
    flood_light(g, 4, 8, 7)
    flood_light(g, 12, -2, 7)
    flood_light(g, -6, -6, 7)

    g.set(-2, 1, 14, B('skeleton_skull', rotation='2'))
    g.set(1, 1, -3, B('skeleton_skull', rotation='8'))
    g.set(-12, 1, 12, B('skeleton_skull', rotation='14'))

    # Weathering
    g.vines(0.22, 5, 0.66)
    g.grow(0.12)
    # Keep comms mast beacon and tower roofs free of floating/weird vines
    for x in range(2, 7):
        for z in range(-21, -16):
            for y in range(8, 21):
                b = g.cells.get((x, y, z))
                if b and b[0] == 'minecraft:vine':
                    g.set(x, y, z, AIR)

    # Zombies: 13 containers add ~10-13 auto guards; add 21 sleepers -> target 31-35 total (spec: 25-40)
    g.sleepers((-4, 1, -18, 2, 1, -9), 3, (('walker', 4), ('armored', 4)), indoor=True)
    g.sleepers((6, 1, -9, 18, 1, -5), 3, (('walker', 5), ('armored', 3)), indoor=True)
    g.sleepers((6, 1, 0, 10, 1, 4), 2, (('walker', 6), ('bloater', 1)), indoor=True)
    g.sleepers((-19, 1, -5, -5, 1, 18), 4, (('walker', 5), ('armored', 3), ('runner', 1)))
    g.sleepers((-4, 1, -5, 14, 1, 19), 5, (('walker', 5), ('armored', 2), ('runner', 2), ('brute', 1)))
    g.sleepers((14, 1, 1, 22, 1, 10), 4, (('walker', 5), ('runner', 3), ('armored', 1)))
    return g.finish()
