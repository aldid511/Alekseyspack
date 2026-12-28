"""Main quarter of an overrun military forward operating base (53x53, front to south)."""
import math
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


def _watch_tower(g, x, z, h=7, ladder='north', roof='full'):
    """5x5 timber watch tower with a 7x7 sandbagged deck and unbroken ladder climb.
    roof='full' gives a weathered pitched timber/slate cap;
    roof='partial' gives a battle-torn half-canopy so the sniper post & loot read from above.
    """
    L = B('stripped_spruce_log', axis='y')
    opp = {'south': 'north', 'north': 'south', 'east': 'west', 'west': 'east'}[ladder]
    dx, dz = DIRS[ladder]

    # 4 corner timber legs
    top_post = h + 4 if roof != 'none' else h + 2
    for y in range(1, top_post):
        for a in (-2, 2):
            for c in (-2, 2):
                g.set(x + a, y, z + c, L)

    # Cross-bracing (skip y=2 on entry sides so player walks freely underneath)
    for y in range(3, h - 1, 3):
        for i in (-1, 0, 1):
            for s in (-2, 2):
                g.set(x + i, y, z + s, B('spruce_fence'))
                g.set(x + s, y, z + i, B('spruce_fence'))

    # 7x7 deck at y=h, sandbag parapet at y=h+1
    for a in range(-3, 4):
        for c in range(-3, 4):
            g.set(x + a, h, z + c, B('spruce_planks'))
            for cy in range(h + 1, h + 5):
                g.set(x + a, cy, z + c, AIR)
            if max(abs(a), abs(c)) == 3:
                g.set(x + a, h + 1, z + c, B('mud_bricks') if (a + c) % 2 or abs(a) == abs(c) else B('packed_mud'))
                if g.rng.random() < 0.28 and abs(a) != abs(c):
                    g.slab(x + a, h + 2, z + c, 'mud_brick')

    # Re-assert corner posts on deck
    for a in (-2, 2):
        for c in (-2, 2):
            for y in range(h + 1, top_post):
                g.set(x + a, y, z + c, L)

    # Roof styling
    if roof == 'full':
        for a in range(-3, 4):
            for c in range(-3, 4):
                if abs(a) <= 1 and abs(c) <= 1:
                    g.set(x + a, h + 4, z + c, B('spruce_planks'))
                    g.slab(x + a, h + 5, z + c, 'deepslate_tile')
                elif g.rng.random() < 0.92:
                    g.slab(x + a, h + 4, z + c, 'deepslate_tile')
        g.set(x, h + 3, z, B('lantern', hanging='true'))
    elif roof == 'partial':
        # Half-torn olive camo tarp / corrugated canopy over the north half only
        # Leaves south half of deck open so the rifle_case & sniper mount are visible from above!
        for a in range(-3, 4):
            for c in range(-3, 0):
                if g.rng.random() < 0.85:
                    g.slab(x + a, h + 4, z + c, 'spruce' if (a + c) % 2 == 0 else 'deepslate_tile')
        # Light beam across south posts
        for a in (-2, -1, 0, 1, 2):
            g.set(x + a, h + 4, z + 2, B('spruce_fence'))
        g.set(x, h + 3, z - 2, B('lantern', hanging='true'))

    # Solid ladder spine at (sx, y, sz) with ladder rungs on inner face (sx-dx, y, sz-dz)
    sx, sz = x + dx * 2, z + dz * 2
    for y in range(1, h + 1):
        g.set(sx, y, sz, B('spruce_planks'))
        g.set(sx - dx, y, sz - dz, B('ladder', facing=opp))
    for y in (h + 1, h + 2):
        g.set(sx - dx, y, sz - dz, AIR)
        g.set(x, y, z, AIR)


def _command_tent(g, x0, x1, z0, z1, floor_mats):
    """Custom 8-wide x 12-long olive green FOB command tent with arched ribbed roof."""
    G = [B('green_wool')] * 4 + [B('green_terracotta')] * 2
    RIB = B('gray_terracotta')
    cx = (x0 + x1) / 2.0

    for z in range(z0, z1 + 1):
        rib = (z - z0) % 4 == 0
        for x in range(x0, x1 + 1):
            g.set(x, 0, z, g.pick(floor_mats))
            for y in range(1, 7):
                g.set(x, y, z, AIR)
            d = abs(x - cx)
            ry = 3 if d >= 3.2 else 4 if d >= 2.2 else 5 if d >= 1.2 else 6
            if rib or g.noise(x + 31, 0, z, 3.2) > 0.14:
                g.set(x, ry, z, RIB if rib else g.pick(G))
            if x in (x0, x1):
                for y in (1, 2):
                    if y == 2 and not rib and (z - z0) % 2 == 1:
                        g.set(x, y, z, B('gray_stained_glass_pane'))
                    else:
                        g.set(x, y, z, RIB if rib else g.pick(G))
            if z in (z0, z1) and x0 < x < x1:
                lim = 3 if d >= 2.2 else 4 if d >= 1.2 else 5
                is_south_door = (z == z1 and d <= 1.1)
                is_north_gap = (z == z0 and d <= 0.6)
                for y in range(1, lim + 1):
                    if (is_south_door and y <= 3) or (is_north_gap and y <= 2):
                        continue
                    g.set(x, y, z, g.pick(G))
        if rib and z0 < z < z1:
            mx = int(round(cx))
            g.set(mx, 5, z, B('chain', axis='y'))
            g.set(mx, 4, z, B('lantern', hanging='true'))

    # Yellow-black HQ lintel above south command tent doorway
    for x in range(int(cx) - 1, int(cx) + 3):
        g.set(x, 4, z1, B('yellow_concrete') if x % 2 == 0 else B('black_concrete'))

    # Roof comms whip antennas
    for z in (z0 + 2, z1 - 3):
        g.set(int(round(cx)), 7, z, B('iron_bars'))
        g.set(int(round(cx)), 8, z, B('lightning_rod', facing='up', powered='false'))


def _hesco_line(g, pts, h=3, wire=True, r=None):
    """Draw a rugged Hesco barrier wall with iron-bar wire and occasional bastion posts."""
    mats = [B('sandstone')] * 4 + [B('smooth_sandstone'), B('packed_mud')]
    for i, (x, z) in enumerate(pts):
        for y in range(1, h + 1):
            g.set(x, y, z, g.pick(mats))
        if wire:
            if i % 6 == 0:
                g.set(x, h + 1, z, B('andesite_wall'))
            elif r is None or r.random() < 0.88:
                g.set(x, h + 1, z, B('iron_bars'))


def city_fob():
    """Main quarter of an overrun forward operating base (53x53, front to south)."""
    g = Kit('city_fob', 107)
    r = g.rng

    # --- Ground: crisp modular 53x53 city-block FOB quarter (-26..26) ---
    g.pave(-26, -26, 26, 26, YARD, SOIL, edge=0.0, s=7, cut=0.56)
    # Outer city sidewalk rim along the south front (-26..26, z=26)
    for x in range(-26, 27):
        g.set(x, 0, 26, g.pick(WALK) if g.noise(x, 0, 26, 4) < 0.65 else g.pick(WALK_WORN))
    # Main asphalt entry road from south gate (z=26) up to command plaza (z=-9)
    g.pave(-4, -9, 3, 26, ASPHALT, ASPHALT_WORN, s=5, cut=0.68, crack=0.03)
    # Cross-base concrete east-west avenue (z=-9..-7) connecting ammo dump, command, helipad
    g.pave(-22, -9, 22, -7, CONC, WALK_WORN, edge=0.15, s=6, cut=0.72)
    # Motor pool concrete apron (SW/West)
    g.pave(-23, -6, -6, 15, CONC, WALK_WORN, edge=0.2, s=6, cut=0.7)
    # Ammo dump concrete pad (NW)
    g.pave(-23, -23, -9, -11, CONC, WALK_WORN, edge=0.1, s=5, cut=0.72)
    # East service track behind tents toward the breach
    g.pave(14, -6, 23, 15, TRACK, TRACK_WORN, edge=0.4, s=5, cut=0.6)

    # Yellow-black military stop stripe at south entrance
    for x in range(-4, 4):
        g.set(x, 0, 25, B('yellow_concrete') if x % 2 == 0 else B('black_concrete'))

    # --- Outer Perimeter: Hesco Wall at +-24 with South Gate & East Breach ---
    # South gate open at x=-4..3, z=24; East breach open at x=24, z=1..8
    _hesco_line(g, line(-24, -24, 24, -24), h=3, wire=True, r=r)           # north wall
    _hesco_line(g, line(-24, -23, -24, 23), h=3, wire=True, r=r)           # west wall
    _hesco_line(g, line(24, -23, 24, 0), h=3, wire=True, r=r)              # east wall north of breach
    _hesco_line(g, line(24, 9, 24, 23), h=3, wire=True, r=r)               # east wall south of breach
    _hesco_line(g, line(-24, 24, -6, 24), h=3, wire=True, r=r)             # south-west wall
    _hesco_line(g, line(5, 24, 24, 24), h=3, wire=True, r=r)               # south-east wall

    # Thickened Hesco corner bastions & south gate flanks
    for bx, bz in ((-24, -24), (23, -24), (-24, 23), (23, 23)):
        hesco(g, bx, bz, 2, 2, 3)
    hesco(g, -8, 23, 3, 2, 3)
    hesco(g, 5, 23, 3, 2, 3)

    # South Gate: black-and-yellow gate posts, boom gate, guard booth, FOB signage
    _gate_post(g, -5, 24, 4)
    _gate_post(g, 4, 24, 4)
    for x in (-4, -3, -2):
        g.set(x, 2, 24, B('red_concrete') if x % 2 == 0 else B('white_concrete'))
    for y in range(2, 7):
        g.set(4, y, 23, B('red_concrete') if y % 2 == 0 else B('white_concrete'))
    _warning_board(g, 7, 25, 'south',
                   ['FOB PEACHTREE', 'QUARANTINE HQ', 'GATE SOUTH', 'STOP ENGINE'],
                   ['LETHAL FORCE', 'AUTHORISED', 'BY COMMAND'])
    _warning_board(g, -10, 25, 'south',
                   ['RESTRICTED', 'MILITARY BASE', 'NO CIVILIANS', 'BEYOND LINE'])

    # Concrete gate guard booth just inside SW of gate (-9..-6, 19..22)
    g.walls(-9, 1, 19, -6, 3, 22, B('smooth_stone'))
    g.fill(-8, 1, 20, -7, 3, 21, AIR)
    g.fill(-9, 4, 19, -6, 4, 22, B('smooth_stone_slab', type='bottom'))
    g.set(-6, 1, 20, AIR); g.set(-6, 2, 20, AIR)
    g.set(-7, 2, 22, B('glass_pane'))
    g.set(-8, 2, 19, B('glass_pane'))
    loot.container(g, -8, 1, 21, 'ammo_box', 'east')

    # --- Two Guard Towers (SW full roof, SE battle-torn partial roof = optional climb!) ---
    _watch_tower(g, -20, 19, h=7, ladder='north', roof='full')
    loot.container(g, -21, 8, 20, 'ammo_box', 'north')

    # SE Watch Tower at (19, 19), h=8, ladder on north face -> OPTIONAL CLIMB ending at rifle_case!
    _watch_tower(g, 19, 19, h=8, ladder='north', roof='partial')
    loot.container(g, 18, 9, 21, 'rifle_case', 'north')
    g.set(21, 9, 19, B('polished_deepslate_wall'))
    g.set(21, 10, 19, B('dispenser', facing='east'))
    # Yellow-black climb marker post by ladder base
    _gate_post(g, 17, 16, 2)
    g.sign(18, 2, 16, 'north', ['TOWER EAST', 'SNIPER POST', 'CLIMB UP'], glow=True)

    # --- NW Quadrant: Ammo Dump behind its own inner Hesco blast wall ---
    _hesco_line(g, line(-8, -23, -8, -10), h=3, wire=True, r=r)
    _hesco_line(g, line(-23, -10, -17, -10), h=3, wire=True, r=r)
    _hesco_line(g, line(-13, -10, -9, -10), h=3, wire=True, r=r)
    _gate_post(g, -17, -10, 3)
    _gate_post(g, -13, -10, 3)
    _warning_board(g, -12, -9, 'south',
                   ['AMMO DUMP', 'HIGH EXPLOSIVE', 'NO SMOKING', 'AUTH ONLY'])

    sandbags(g, line(-16, -21, -16, -15), h=2)
    for x in (-22, -18, -14, -10):
        for z in (-22, -18):
            for y in (1, 2, 3):
                g.set(x, y, z, B('spruce_fence'))
    g.fill(-22, 4, -22, -18, 4, -18, B('polished_tuff_slab', type='bottom'))
    g.fill(-14, 4, -22, -10, 4, -18, B('polished_tuff_slab', type='bottom'))

    loot.container(g, -21, 1, -21, 'ordnance_crate', 'east')
    loot.container(g, -11, 1, -21, 'ordnance_crate', 'south')
    loot.container(g, -21, 1, -14, 'rifle_case', 'east')
    loot.container(g, -11, 1, -14, 'ammo_box', 'west')
    pallets(g, -19, -16, 2)
    pallets(g, -12, -17, 2)
    g.set(-22, 1, -12, B('red_concrete'))
    g.set(-22, 1, -11, B('red_concrete'))

    # --- North-Center: Command Tent + Sealed Command Safe Room ---
    fl_cmd = [B('spruce_planks')] * 4 + [B('oak_planks'), B('packed_mud')]
    _command_tent(g, -6, 1, -22, -11, fl_cmd)

    g.fill(-4, 1, -18, -2, 1, -16, B('dark_oak_planks'))
    cmd_map = [
        ['green_carpet', 'gray_carpet', 'light_blue_carpet'],
        ['gray_carpet', 'red_carpet', 'yellow_carpet'],
        ['lime_carpet', 'gray_carpet', 'green_carpet'],
    ]
    for iz, row in enumerate(cmd_map):
        for ix, col in enumerate(row):
            g.set(-4 + ix, 2, -18 + iz, B(col))
    g.stair(-3, 1, -15, 'dark_oak', 'north')
    desk(g, -5, 1, -21, 'south', 'polished_andesite')
    g.set(-5, 2, -21, B('observer', facing='south', powered='false'))
    g.set(-4, 1, -21, B('note_block'))
    g.set(-4, 2, -21, B('lightning_rod', facing='up', powered='false'))
    g.sign(-1, 2, -21, 'south', ['FOB PEACHTREE', 'ALL SECTORS', 'RED ALERT', 'EVAC DELAYED'], glow=True)
    loot.container(g, -5, 1, -14, 'military_crate', 'east')

    # Sealed Command Safe Room (Blocked Room holding gun_safe!) at x=2..7, z=-22..-17
    g.fill(2, 0, -22, 7, 0, -17, B('polished_andesite'))
    g.walls(2, 1, -22, 7, 4, -17, [B('green_terracotta')] * 4 + [B('gray_terracotta')])
    g.fill(3, 1, -21, 6, 3, -18, AIR)
    g.fill(2, 4, -22, 7, 4, -17, B('smooth_stone'))
    g.fill(2, 5, -22, 7, 5, -17, B('smooth_stone_slab', type='bottom'))
    for x in (3, 4, 5):
        g.set(x, 3, -17, B('yellow_concrete') if x % 2 == 0 else B('black_concrete'))
    g.set(4, 1, -17, AIR)
    g.set(4, 2, -17, AIR)
    g.sign(3, 2, -16, 'south', ['CMD VAULT', 'ARMORY SAFE', 'LOCKED'], glow=True)
    g.set(6, 1, -21, B('observer', facing='south', powered='false'))
    g.set(4, 3, -19, B('lantern', hanging='true'))
    loot.container(g, 4, 1, -21, 'gun_safe', 'south')

    # Roof comms aerial with warning beacon on Command Vault roof
    for y in range(6, 12):
        g.set(6, y, -21, B('iron_bars'))
    g.set(6, 12, -21, B('red_stained_glass'))
    g.set(6, 13, -21, B('lightning_rod', facing='up', powered='false'))

    generator(g, 3, -14)

    # --- NE Quadrant: Small Helipad (centered at 16, -16, radius 5.5) ---
    for dx in range(-6, 7):
        for dz in range(-6, 7):
            d = math.hypot(dx, dz)
            if d <= 5.6:
                x, z = 16 + dx, -16 + dz
                is_H = (abs(dx) == 2 and abs(dz) <= 3) or (dz == 0 and abs(dx) <= 2)
                is_ring = 4.4 < d <= 5.2
                if is_H or is_ring:
                    g.set(x, 0, z, B('white_concrete'))
                else:
                    g.set(x, 0, z, g.pick(ASPHALT) if g.noise(x, 0, z, 4) < 0.7 else B('gray_concrete_powder'))
                g.set(x, 1, z, AIR)
    for bx, bz in ((11, -21), (21, -21), (11, -11), (21, -11)):
        g.set(bx, 1, bz, B('redstone_torch', lit='false'))
    for y in range(1, 7):
        g.set(9, y, -22, B('spruce_fence'))
    g.set(10, 6, -22, B('orange_wool'))
    g.set(11, 6, -22, B('white_wool'))
    g.set(12, 6, -22, B('orange_wool'))

    # --- SW / West Motor Pool: Tank, Army Truck, Humvee & Fuel/Repair Bay ---
    g.paste(tank(5, wreck=0.14), -18, 0, 1, 0)
    g.paste(army_truck(11, cover=True, load=True, wreck=0.20), -10, 0, 1, 0)
    g.paste(humvee(9, gun=True, wreck=0.22), -10, 0, 12, 3)

    g.set(-22, 1, 12, B('red_concrete'))
    g.set(-22, 1, 13, B('red_concrete'))
    g.set(-22, 2, 12, B('red_concrete'))
    g.barrel(-21, 1, 12)
    g.barrel(-21, 1, 13)
    g.set(-20, 1, 12, B('anvil', facing='north'))
    generator(g, -18, 12)
    loot.container(g, -16, 1, 13, 'military_crate', 'north')

    # --- East-Central Tent Row: White Aid Tent + Two Green Barracks Tents ---
    fl_aid = [B('birch_planks')] * 4 + [B('spruce_planks'), B('packed_mud')]
    fl_army = [B('spruce_planks')] * 3 + [B('packed_mud')] * 2

    # White Aid Tent (L=8, k=1 opens west at (6,-4) -> x=6..13, z=-7..-1)
    g.paste(army_tent(8, 201, color='white', torn=0.08, floor=fl_aid), 6, 0, -4, 1)
    _aid_cross_on_roof(g, 10, -4)
    for z in (-5, -4):
        for y in (1, 2):
            g.set(13, y, z, AIR)
    g.bed(11, 1, -2, 'east', 'white')
    g.bed(8, 1, -2, 'west', 'light_gray')
    g.set(8, 1, -6, B('cauldron'))
    g.set(9, 1, -6, B('smooth_quartz_slab', type='top'))
    g.set(9, 2, -6, B('brewing_stand', has_bottle_0='true', has_bottle_1='false', has_bottle_2='true'))
    loot.container(g, 11, 1, -6, 'medical_chest', 'south')

    # Green Barracks Tent 1 (L=8, k=1 opens west at (6,4) -> x=6..13, z=1..7)
    g.paste(army_tent(8, 202, color='green', torn=0.22, floor=fl_army), 6, 0, 4, 1)
    for z in (3, 4, 5):
        for y in (1, 2):
            g.set(13, y, z, AIR)
    g.bed(8, 1, 2, 'west', 'green')
    g.bed(8, 1, 6, 'west', 'green')
    g.bed(11, 1, 6, 'east', 'gray')
    loot.container(g, 11, 1, 2, 'military_crate', 'south')

    # Green Barracks & Mess Tent 2 (L=8, k=1 opens west at (6,13) -> x=6..13, z=10..16)
    g.paste(army_tent(8, 203, color='green', torn=0.14, floor=fl_army), 6, 0, 13, 1)
    for z in (12, 13):
        for y in (1, 2):
            g.set(13, y, z, AIR)
    g.bed(8, 1, 15, 'west', 'green')
    g.bed(11, 1, 15, 'east', 'green')
    g.set(8, 1, 11, B('crafting_table'))
    g.barrel(9, 1, 11)
    loot.container(g, 11, 1, 11, 'ration_crate', 'south')

    # --- Central Avenue Features: Flagpole, Sandbag MG Nest, Flood Lights ---
    for y in range(1, 13):
        g.set(-1, y, -10, B('andesite_wall'))
    g.fill(0, 10, -10, 3, 12, -10, B('red_wool'))
    g.fill(0, 11, -10, 2, 11, -10, B('white_wool'))
    g.fill(0, 12, -10, 1, 12, -10, B('blue_wool'))
    g.set(3, 10, -10, AIR)

    sandbags(g, line(-1, 15, 1, 15) + [(-2, 14), (2, 14)], h=2)
    g.set(0, 1, 14, B('polished_deepslate_wall'))
    g.set(0, 2, 14, B('dispenser', facing='south'))
    loot.container(g, 0, 1, 13, 'ammo_box', 'north')

    flood_light(g, -5, 16, 6)
    flood_light(g, 5, 18, 6)
    flood_light(g, 7, -10, 6)
    flood_light(g, -6, -9, 6)
    pallets(g, 10, 19, 2)
    pallets(g, -13, 21, 2)

    # --- East Breach (x=24, z=1..8) & Burnt-Out Army Truck ---
    # Wrecked Army Truck 2 charred black/coal in the east service yard facing the breach
    g.paste(army_truck(23, cover=False, load=False, wreck=0.82), 18, 0, 2, 0)
    # Char the wrecked truck's body and bed so it reads unmistakably as burnt-out
    g.swap(['green_terracotta', 'spruce_planks', 'spruce_slab', 'dark_oak_planks', 'gray_terracotta'],
           [B('black_terracotta'), B('coal_block'), B('gray_concrete_powder')],
           0.72, (15, 1, -5, 21, 5, 9), 3.0, 0.45)
    # Rubble, heavy scorch marks, smoking embers, fallen wire, skulls spilling through the breach
    g.rubble(23, 1, 4, 3, [B('sandstone'), B('smooth_sandstone'), B('packed_mud')], 2)
    g.rubble(24, 1, 6, 2, [B('sandstone'), B('packed_mud')], 1)
    g.swap(['grass_block', 'dirt', 'coarse_dirt', 'packed_mud', 'gravel'],
           [B('black_concrete_powder'), B('coal_block'), B('gray_concrete_powder')],
           0.82, (15, 0, -3, 26, 0, 11), 3.4, 0.42)
    sandbags(g, line(15, 3, 15, 6), h=2, gaps=0.25)
    coil(g, [(22, 0), (23, 0), (22, 9), (23, 9)])
    g.set(20, 0, 6, B('magma_block'))
    g.set(20, 1, 6, B('campfire', lit='true', signal_fire='true', facing='north', waterlogged='false'))
    g.set(22, 1, 2, B('skeleton_skull', rotation='4'))
    g.set(15, 1, 8, B('skeleton_skull', rotation='11'))
    g.set(1, 1, 19, B('skeleton_skull', rotation='2'))
    g.set(-5, 1, 9, B('skeleton_skull', rotation='9'))
    g.set(-14, 1, -13, B('skeleton_skull', rotation='13'))

    # Weathering
    g.vines(0.28, 5, 0.65, skip=('green_terracotta', 'smooth_sandstone'))
    g.webs((-5, 1, -21, 0, 4, -12), 0.14)
    g.webs((7, 1, 1, 12, 3, 16), 0.14)
    g.grow(0.14)

    # Seal the Command Vault doorway AFTER damage and BEFORE finish
    access.seal(g, 4, 1, -17, 'tool', 'south')

    # Zombies: 15 containers add guards; place 25 sleepers -> target ~32-36 (spec 25-40)
    g.sleepers((-22, 1, -22, -9, 1, -11), 4, (('walker', 3), ('armored', 4)), indoor=False)
    g.sleepers((-5, 1, -21, 0, 1, -12), 3, (('walker', 3), ('armored', 4)), indoor=True)
    g.sleepers((7, 1, -7, 12, 1, 16), 6, (('walker', 5), ('armored', 2), ('bloater', 1)), indoor=True)
    g.sleepers((-22, 1, -6, -6, 1, 14), 6, (('walker', 4), ('armored', 3), ('runner', 1)), indoor=False)
    g.sleepers((-4, 1, -8, 22, 1, 22), 6, (('walker', 5), ('armored', 2), ('runner', 1), ('brute', 1)), indoor=False)

    return g.finish()
