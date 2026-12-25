#!/usr/bin/env python3
"""Procedural den skyscraper (under construction) for the Gravewarden City test world.

Writes a vanilla structure template (.nbt) that `/place template` can drop into the city.
Run:  python3 tools/structures/den_skyscraper.py [--seed N] [--out path.nbt] [--preview dir]

Layout (local coords, y=0 is the street level, world y 71 in GravewardenCity):
  - 48x48 site with a 3-wide yard and plywood hoarding; tower 42x42 (x,z 3..44).
  - Floor 0 lobby (sealed front doors, loading dock east, collapsed wall west).
  - Floors 1-6 finished shell: dark offices / clinic / storage, sleepers, loot.
  - Floors 7-14 bare concrete slabs: open sides, pallets, rebar, exterior scaffold from floor 7.
  - Floors 15-19 steel skeleton: beams, plank walkways, gaps. 18-19 are 'chase' floors (boss headroom).
  - Floor 20 boss arena: reinforced deepslate shell (no windows), pillars, walls, machines, cement pallets.
  - Floors 21-22 skeleton above the arena (solid arena ceiling), roof 23 with a tower crane.
  - Stairs alternate between core A (NW) and core B (SE), so every floor must be crossed.
"""
import argparse, os, random, sys
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
sys.path.append(os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'minecraft-builder', 'packs', 'horde'))
import nbtw, scrap
from nbtw import Byte, Int, IntList, DoubleList

DATA_VERSION = 3955  # Minecraft 1.21.1

SITE = 48
T0, T1 = 3, 44                       # tower footprint, inclusive
COLS = [3, 13, 23, 33, 43]           # 2x2 column origins along each axis
# floor index -> (kind, height incl. slab)
FLOORS = ([('lobby', 7)] + [('shell', 5)] * 6 + [('slab', 5)] * 8 + [('skel', 5)] * 3 +
          [('chase', 6)] * 2 + [('boss', 9)] + [('above', 6)] * 2 + [('roof', 1)])
BOSS = next(i for i, f in enumerate(FLOORS) if f[0] == 'boss')
FY = []
_y = 0
for _k, _h in FLOORS:
    FY.append(_y); _y += _h
ROOF_Y = FY[-1]
CRANE_TOP = ROOF_Y + 30
SX, SY, SZ = 70, CRANE_TOP + 4, SITE

# Stair cores: A climbs +x along z 6..8, B climbs -x along z 39..41.
CORE_A = dict(x0=6, dx=1, z=(6, 8), zone=(5, 17, 5, 9))
CORE_B = dict(x0=41, dx=-1, z=(39, 41), zone=(30, 42, 38, 42))

AIR = ('minecraft:air', ())


def B(name, **props):
    if ':' not in name:
        name = 'minecraft:' + name
    return (name, tuple(sorted((k, str(v).lower()) for k, v in props.items())))


class Grid:
    def __init__(self):
        self.cells = {}        # (x,y,z) -> block key
        self.bent = {}         # (x,y,z) -> block entity nbt
        self.entities = []
        self.safe = []         # (y, x0, z0, x1, z1) rest rooms: no mobs inside

    def set(self, x, y, z, b, nbt=None):
        if 0 <= x < SX and 0 <= y < SY and 0 <= z < SZ:
            self.cells[(x, y, z)] = b
            if nbt is not None:
                self.bent[(x, y, z)] = nbt
            else:
                self.bent.pop((x, y, z), None)

    def get(self, x, y, z):
        return self.cells.get((x, y, z), AIR)

    def solid(self, x, y, z):
        return self.get(x, y, z)[0] not in ('minecraft:air', 'minecraft:cobweb')

    def fill(self, x0, y0, z0, x1, y1, z1, b):
        for x in range(min(x0, x1), max(x0, x1) + 1):
            for y in range(min(y0, y1), max(y0, y1) + 1):
                for z in range(min(z0, z1), max(z0, z1) + 1):
                    self.set(x, y, z, b)


# ---------------------------------------------------------------- palette
CONC = B('light_gray_concrete')
CONC_D = B('gray_concrete')
FLOOR_SHELL = B('smooth_stone')
STEEL = B('polished_deepslate')
REINF = B('reinforced_deepslate')
GLASS = B('glass_pane')
PLANK = B('spruce_planks')
DRYWALL = B('white_concrete')
HOARD = B('stripped_spruce_wood', axis='y')
RUBBLE = [B('cobblestone'), B('gravel'), B('andesite'), B('cobblestone_slab'), B('tuff')]
REBAR = B('iron_bars')
FENCE = B('spruce_fence')
WEB = B('cobweb')
CEMENT = B('light_gray_concrete_powder')
PALLET = B('spruce_slab', type='bottom')
BRICK = B('bricks')

LOOT_SHELL = ['minecraft:chests/simple_dungeon', 'minecraft:chests/abandoned_mineshaft',
              'minecraft:chests/village/village_toolsmith']
LOOT_STORE = 'minecraft:chests/village/village_weaponsmith'
LOOT_BOSS = 'minecraft:chests/ancient_city'


def in_zone(x, z, zone, pad=0):
    x0, x1, z0, z1 = zone
    return x0 - pad <= x <= x1 + pad and z0 - pad <= z <= z1 + pad


def in_cores(x, z, pad=0):
    return in_zone(x, z, CORE_A['zone'], pad) or in_zone(x, z, CORE_B['zone'], pad)


def is_col(x, z):
    return any(c <= x <= c + 1 for c in COLS) and any(c <= z <= c + 1 for c in COLS)


def on_edge(x, z):
    return x in (T0, T1) or z in (T0, T1)


def interior(x, z):
    return T0 < x < T1 and T0 < z < T1


# ---------------------------------------------------------------- pieces
def chest(g, x, y, z, table, rng, facing='south'):
    g.set(x, y, z, B('chest', facing=facing, type='single'),
          {'id': 'minecraft:chest', 'LootTable': table, 'LootTableSeed': nbtw.Long(rng.getrandbits(48))})


def pallet(g, x, y, z, h=2):
    """2x2 cement pallet: spruce slab base with concrete powder bags."""
    for dx in (0, 1):
        for dz in (0, 1):
            g.set(x + dx, y, z + dz, PALLET)
            for k in range(1, h + 1):
                g.set(x + dx, y + k, z + dz, CEMENT)


def rubble(g, x, y, z, r, rng):
    for dx in range(-r, r + 1):
        for dz in range(-r, r + 1):
            d = abs(dx) + abs(dz)
            if d <= r and rng.random() < 0.85:
                h = 1 if d > r // 2 else rng.choice([1, 2])
                for k in range(h):
                    if not g.solid(x + dx, y + k, z + dz):
                        g.set(x + dx, y + k, z + dz, rng.choice(RUBBLE[:3] + [RUBBLE[4]]) if k < h - 1 or h == 1 else RUBBLE[3])


def slab_floor(g, y, b, holes=0.0, rng=None):
    for x in range(T0, T1 + 1):
        for z in range(T0, T1 + 1):
            g.set(x, y, z, b)


def columns(g, y0, y1, b):
    for cx in COLS:
        for cz in COLS:
            g.fill(cx, y0, cz, cx + 1, y1, cz + 1, b)


def stairs(g, i, rng):
    """Stair flight from floor i to i+1; opens the upper slab over the run and rails the hole."""
    core = CORE_A if i % 2 == 0 else CORE_B
    yl, yu = FY[i], FY[i + 1]
    r = yu - yl
    za, zb = core['z']
    dx = core['dx']
    facing = 'east' if dx > 0 else 'west'
    xs = [core['x0'] + dx * k for k in range(r)]  # xs[k] = step k+1, last = landing (upper slab)
    for z in range(za, zb + 1):
        for k in range(1, r):
            x = xs[k - 1]
            g.set(x, yl + k, z, B('stone_brick_stairs', facing=facing, half='bottom'))
            for yy in range(yl + k + 1, yu + 1):  # headroom, opens the upper slab too
                g.set(x, yy, z, AIR)
            if k > 1:  # support under the flight
                g.set(x, yl + k - 1, z, B('stone_bricks'))
        g.set(xs[-1], yu, z, B('stone_bricks'))   # landing
        for yy in range(yu + 1, yu + 6):
            if (xs[-1], yy, z) not in () and yy < SY:
                g.set(xs[-1], yy, z, AIR)
    # rails around the opening on the upper floor (two long sides + far end)
    if FLOORS[i + 1][0] not in ('roof',) or True:
        lo, hi = min(xs[:-1]), max(xs[:-1])
        for x in range(lo - 1, hi + 1):
            for z in (za - 1, zb + 1):
                g.set(x, yu + 1, z, FENCE)
        end_x = xs[0] - dx
        for z in range(za - 1, zb + 2):
            g.set(end_x, yu + 1, z, FENCE)


def hoarding(g, rng):
    for x in range(SITE):
        for z in range(SITE):
            g.set(x, 0, z, rng.choice([B('coarse_dirt'), B('gravel'), B('packed_mud'), B('coarse_dirt')]))
            edge = x in (0, SITE - 1) or z in (0, SITE - 1)
            if edge:
                gate = (x == SITE - 1 and 17 <= z <= 25) or (x == 0 and 25 <= z <= 31) or (z == SITE - 1 and 20 <= x <= 27)
                for y in (1, 2, 3):
                    if gate:
                        continue
                    if (x + z) % 8 == 0:
                        g.set(x, y, z, HOARD)
                    else:
                        g.set(x, y, z, B('spruce_planks') if y < 3 else B('spruce_slab', type='bottom'))
    # broken hoarding panels
    for _ in range(10):
        x, z = rng.choice([(rng.randrange(SITE), 0), (rng.randrange(SITE), SITE - 1), (0, rng.randrange(SITE)), (SITE - 1, rng.randrange(SITE))])
        for y in (2, 3):
            g.set(x, y, z, AIR)
    # yard clutter
    for (x, z) in [(1, 1), (45, 1), (1, 45), (45, 45), (1, 10), (45, 36)]:
        pallet(g, x, 1, z, h=rng.choice([1, 2]))


def lobby(g, rng):
    y = FY[0]
    slab_floor(g, y, FLOOR_SHELL)
    h = FLOORS[0][1]
    yt = y + h - 1
    for x in range(T0, T1 + 1):
        for z in range(T0, T1 + 1):
            if not on_edge(x, z):
                continue
            for yy in range(y + 1, yt + 1):
                if yy in (y + 1, yt):
                    g.set(x, yy, z, CONC_D)
                else:
                    g.set(x, yy, z, GLASS if rng.random() > 0.3 else AIR)
    # sealed front (south face z=T1): planks + iron bars over the storefront, sandbags outside
    for x in range(16, 32):
        for yy in range(y + 1, yt):
            g.set(x, yy, T1, PLANK if (x + yy) % 3 else REBAR)
        g.set(x, y + 1, T1 + 1, B('mud_bricks'))
        if x % 2:
            g.set(x, y + 2, T1 + 1, B('mud_brick_slab', type='bottom'))
    # loading dock (east face x=T1): wide opening, dock lip, roller door half open
    for z in range(18, 25):
        for yy in range(y + 1, y + 5):
            g.set(T1, yy, z, AIR)
        g.set(T1, y + 5, z, B('iron_trapdoor', half='top', facing='west', open='false'))
        g.set(T1 + 1, y + 1, z, B('smooth_stone_slab', type='bottom'))
    # collapsed wall (west face x=T0): ragged hole with rubble spilling both ways
    for z in range(26, 32):
        top = y + 2 + rng.randrange(3) + (1 if 27 <= z <= 30 else 0)
        for yy in range(y + 1, min(top, yt) + 1):
            g.set(T0, yy, z, AIR)
    rubble(g, T0 + 2, y + 1, 28, 3, rng)
    rubble(g, T0 - 2, 1, 29, 2, rng)
    columns(g, y + 1, yt, CONC)
    # reception desk + dead elevators
    g.fill(20, y + 1, 34, 27, y + 1, 34, B('quartz_block'))
    g.fill(20, y + 2, 34, 27, y + 2, 34, B('quartz_slab', type='bottom'))
    for x in (19, 22, 25, 28):
        g.fill(x, y + 1, 21, x + 1, y + 3, 21, B('iron_block'))
        g.set(x, y + 1, 22, B('iron_door', facing='south', half='lower', hinge='left', open='false'))
        g.set(x, y + 2, 22, B('iron_door', facing='south', half='upper', hinge='left', open='false'))
    # turned over planters, rubble, cobwebs high up
    for _ in range(8):
        rubble(g, rng.randrange(8, 40), y + 1, rng.randrange(10, 40), rng.choice([1, 1, 2]), rng)
    corners_webs(g, y, h, rng, 0.35)


def corners_webs(g, y, h, rng, p):
    yt = y + h - 1
    for x in range(T0 + 1, T1):
        for z in range(T0 + 1, T1):
            if in_cores(x, z, 1):
                continue
            if not g.solid(x, yt, z) and g.solid(x, yt + 1, z):
                near = sum(g.solid(x + a, yt, z + b) for a, b in ((1, 0), (-1, 0), (0, 1), (0, -1)))
                if near >= 1 and rng.random() < p:
                    g.set(x, yt, z, WEB)


def bsp_rooms(rng, x0, z0, x1, z1, depth=0):
    """Split a rectangle into rooms; yields walls as (axis, pos, a0, a1, door)."""
    w, d = x1 - x0, z1 - z0
    if depth > 4 or (w < 12 and d < 12):
        return [], [(x0, z0, x1, z1)]
    if w >= d:
        p = rng.randint(x0 + 5, x1 - 5)
        door = rng.randint(z0 + 1, z1 - 3)
        walls = [('x', p, z0, z1, door)]
        a = bsp_rooms(rng, x0, z0, p, z1, depth + 1); b = bsp_rooms(rng, p, z0, x1, z1, depth + 1)
    else:
        p = rng.randint(z0 + 5, z1 - 5)
        door = rng.randint(x0 + 1, x1 - 3)
        walls = [('z', p, x0, x1, door)]
        a = bsp_rooms(rng, x0, z0, x1, p, depth + 1); b = bsp_rooms(rng, x0, p, x1, z1, depth + 1)
    return walls + a[0] + b[0], a[1] + b[1]


SAFE_FLOORS = (2, 4, 6)


def safe_room(g, i, rooms, rng):
    """Seal one room: every opening in its walls is planked up except one door.
    Pacing: the climb has places to stop, heal and reload."""
    y = FY[i]
    yt = y + FLOORS[i][1] - 1
    cands = [r for r in rooms if (r[2] - r[0]) * (r[3] - r[1]) >= 30 and not any(in_cores(x, z, 2) for x in range(r[0], r[2] + 1) for z in range(r[1], r[3] + 1))
             and r[0] > T0 and r[1] > T0 and r[2] < T1 and r[3] < T1]
    if not cands:
        return
    x0, z0, x1, z1 = rng.choice(cands)
    # perimeter = the wall lines at x0, x1, z0, z1; close every gap, remember them
    gaps = []
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            if not (x in (x0, x1) or z in (z0, z1)):
                continue
            if is_col(x, z):
                continue
            for yy in range(y + 1, yt + 1):
                if not g.solid(x, yy, z) or g.get(x, yy, z) == WEB:
                    if yy == y + 1:
                        gaps.append((x, z))
                    g.set(x, yy, z, PLANK if g.get(x, yy, z) != GLASS else GLASS)
    for x in range(x0 + 1, x1):          # clear inside, then a few comforts
        for z in range(z0 + 1, z1):
            for yy in range(y + 1, yt + 1):
                g.set(x, yy, z, AIR)
    doors = [(x, z) for (x, z) in gaps if not (x in (x0, x1) and z in (z0, z1))]
    if doors:
        dx, dz = doors[0]
        if dx in (x0, x1):
            facing, ix, iz = ('east' if dx == x0 else 'west'), (1 if dx == x0 else -1), 0
        else:
            facing, ix, iz = ('south' if dz == z0 else 'north'), 0, (1 if dz == z0 else -1)
        # a wooden door: unaware zombies stay out; hunters could break through, but they lose track of you
        # after a while behind closed walls and go back to their floor.
        g.set(dx, y + 1, dz, B('spruce_door', facing=facing, half='lower', hinge='left', open='false', powered='false'))
        g.set(dx, y + 2, dz, B('spruce_door', facing=facing, half='upper', hinge='left', open='false', powered='false'))
    g.set(x0 + 1, y + 1, z0 + 1, B('crafting_table'))
    g.set(x0 + 2, y + 1, z0 + 1, B('red_bed', facing='south', part='head'))
    g.set(x0 + 2, y + 1, z0 + 2, B('red_bed', facing='south', part='foot'))
    chest(g, x1 - 1, y + 1, z1 - 1, 'minecraft:chests/village/village_plains_house', rng, facing='north')
    g.set(x1 - 1, yt, z0 + 1, B('lantern', hanging='true'))
    g.safe.append((y, x0, z0, x1, z1))


def shell_floor(g, i, rng):
    y = FY[i]
    h = FLOORS[i][1]
    yt = y + h - 1
    theme = {1: 'office', 2: 'office', 3: 'clinic', 4: 'storage', 5: 'office', 6: 'apartments'}[i]
    slab_floor(g, y, FLOOR_SHELL)
    # facade
    for x in range(T0, T1 + 1):
        for z in range(T0, T1 + 1):
            if not on_edge(x, z):
                continue
            g.set(x, y + 1, z, CONC_D)
            g.set(x, yt, z, CONC_D)
            for yy in range(y + 2, yt):
                r = rng.random()
                g.set(x, yy, z, GLASS if r > 0.35 else (PLANK if r > 0.2 else AIR))
    columns(g, y + 1, yt, CONC)
    # rooms
    door_h = 3 if i >= 17 else 2
    walls, rooms = bsp_rooms(rng, T0 + 1, T0 + 1, T1 - 1, T1 - 1)
    for axis, p, a0, a1, door in walls:
        for a in range(a0, a1 + 1):
            x, z = (p, a) if axis == 'x' else (a, p)
            for yy in range(y + 1, yt + 1):
                gap = door <= a <= door + 1 and yy <= y + door_h
                g.set(x, yy, z, AIR if gap else DRYWALL)
    # clear the core zones (stairs + landings) - adds openings, never removes them
    for x in range(T0 + 1, T1):
        for z in range(T0 + 1, T1):
            if in_cores(x, z) and not is_col(x, z):
                for yy in range(y + 1, yt + 1):
                    g.set(x, yy, z, AIR)
    # rest room on every other shell floor: a sealed room with one door, no sleepers, a bed and supplies
    if i in SAFE_FLOORS:
        safe_room(g, i, rooms, rng)
    # furniture per room
    loot_done = False
    for (x0, z0, x1, z1) in rooms:
        cx, cz = (x0 + x1) // 2, (z0 + z1) // 2
        if in_cores(cx, cz, 2) or any(sy == y and sx0 == x0 and sz0 == z0 for (sy, sx0, sz0, _, _) in g.safe):
            continue
        if theme in ('office', 'apartments'):
            for x in range(x0 + 2, x1 - 1, 3):
                for z in range(z0 + 2, z1 - 1, 4):
                    if in_cores(x, z, 1) or rng.random() < 0.3:
                        continue
                    if theme == 'office':
                        g.set(x, y + 1, z, B('spruce_slab', type='top'))
                        g.set(x, y + 1, z + 1, B('oak_stairs', facing='north'))
                        if rng.random() < 0.3:
                            g.set(x, y + 2, z, B('flower_pot'))
                    else:
                        g.set(x, y + 1, z, B('red_bed', facing='south', part='head'))
                        g.set(x, y + 1, z - 1, B('red_bed', facing='south', part='foot'))
            g.set(x0 + 1, y + 1, z0 + 1, B('bookshelf') if theme == 'office' else B('barrel', facing='up'))
        elif theme == 'clinic':
            for x in range(x0 + 2, x1 - 1, 3):
                z = z0 + 2
                if not in_cores(x, z, 1) and z + 1 < z1:
                    g.set(x, y + 1, z, B('white_bed', facing='north', part='head'))
                    g.set(x, y + 1, z + 1, B('white_bed', facing='north', part='foot'))
            g.set(x1 - 1, y + 1, z1 - 1, B('cauldron'))
            g.set(x1 - 2, y + 1, z1 - 1, B('brewing_stand'))
            g.set(cx, y + 1, z1 - 1, B('red_carpet'))
        elif theme == 'storage':
            for x in range(x0 + 1, x1, 2):
                for z in range(z0 + 1, z1, 2):
                    if not in_cores(x, z, 1) and rng.random() < 0.35:
                        g.set(x, y + 1, z, B('barrel', facing='up'))
                        if rng.random() < 0.4:
                            g.set(x, y + 2, z, B('barrel', facing='up'))
        if not loot_done and not in_cores(x1 - 1, z0 + 1, 1) and rng.random() < 0.5:
            chest(g, x1 - 1, y + 1, z0 + 1, LOOT_STORE if theme == 'storage' else rng.choice(LOOT_SHELL), rng)
            loot_done = True
    # collapse: a couple of holes in the slab with rubble on the floor below
    for _ in range(rng.randint(0, 2)):
        hx, hz = rng.randrange(8, 38), rng.randrange(8, 38)
        if in_cores(hx, hz, 3):
            continue
        for x in range(hx, hx + 3):
            for z in range(hz, hz + 3):
                if not is_col(x, z):
                    g.set(x, y, z, AIR)
        rubble(g, hx + 1, FY[i - 1] + 1, hz + 1, 2, rng)
    corners_webs(g, y, h, rng, 0.25)


def slab_level(g, i, rng):
    y = FY[i]
    h = FLOORS[i][1]
    yt = y + h - 1
    slab_floor(g, y, CONC)
    columns(g, y + 1, yt, CONC)
    for x in range(T0, T1 + 1):
        for z in range(T0, T1 + 1):
            if not on_edge(x, z) or is_col(x, z):
                continue
            r = rng.random()
            if r < 0.10:
                g.set(x, y + 1, z, REBAR); g.set(x, y + 2, z, REBAR)
            elif r < 0.35:
                g.set(x, y + 1, z, FENCE)            # temporary guard rail
            elif r < 0.45 and i < 11:
                g.set(x, y + 1, z, BRICK)            # walls going up
                if rng.random() < 0.5:
                    g.set(x, y + 2, z, BRICK)
    # material: cement pallets, block stacks, a mixer
    for _ in range(rng.randint(4, 7)):
        px, pz = rng.randrange(6, 40), rng.randrange(6, 40)
        if not in_cores(px, pz, 2) and not is_col(px, pz) and not is_col(px + 1, pz + 1):
            pallet(g, px, y + 1, pz, h=rng.choice([1, 2]))
    for _ in range(rng.randint(2, 4)):
        px, pz = rng.randrange(6, 40), rng.randrange(6, 40)
        if not in_cores(px, pz, 2) and not is_col(px, pz):
            g.fill(px, y + 1, pz, px + 1, y + rng.choice([1, 2]), pz, rng.choice([B('stone_bricks'), B('bricks'), B('smooth_stone')]))
    for _ in range(rng.randint(1, 3)):
        rubble(g, rng.randrange(6, 40), y + 1, rng.randrange(6, 40), 1, rng)
    if rng.random() < 0.5:
        mx, mz = rng.randrange(8, 36), rng.randrange(8, 36)
        if not in_cores(mx, mz, 2):
            g.set(mx, y + 1, mz, B('cauldron')); g.set(mx, y + 2, mz, B('hopper', facing='down'))


def skeleton_level(g, i, rng, solid_frac=0.3, chase=False):
    y = FY[i]
    h = FLOORS[i][1]
    yt = y + h - 1
    # beams on column lines + perimeter
    for x in range(T0, T1 + 1):
        for z in range(T0, T1 + 1):
            on_line = any(c <= x <= c + 1 for c in COLS) or any(c <= z <= c + 1 for c in COLS)
            if on_line and (on_edge(x, z) or (x - T0) % 10 in (0, 1) or (z - T0) % 10 in (0, 1)):
                g.set(x, y, z, STEEL)
    # random poured slab patches (8x8 bays)
    for bx in range(4):
        for bz in range(4):
            if rng.random() < solid_frac:
                g.fill(T0 + bx * 10, y, T0 + bz * 10, T0 + bx * 10 + 11, y, T0 + bz * 10 + 11, CONC)
    # plank walkway: core A landing -> core B (L-shaped, 3 wide, chase floors 4 wide)
    wid = 4 if chase else 3
    zA = 6; xB = 37
    g.fill(5, y, zA, 42, y, zA + wid - 1, PLANK)
    g.fill(xB, y, zA, xB + wid - 1, y, 42, PLANK)
    g.fill(5, y, 38, 42, y, 42, PLANK)       # around core B
    g.fill(5, y, 5, 17, y, 10, PLANK)        # around core A
    columns(g, y + 1, yt, STEEL)
    # hanging chains + a few loose planks
    for _ in range(6):
        cx, cz = rng.randrange(6, 42), rng.randrange(6, 42)
        if not g.solid(cx, yt + 1, cz):
            continue
        for k in range(rng.randint(1, h - 2)):
            g.set(cx, yt - k, cz, B('chain', axis='y'))
    for _ in range(rng.randint(1, 3)):
        px, pz = rng.randrange(6, 40), rng.randrange(6, 40)
        if g.solid(px, y, pz) and g.solid(px + 1, y, pz + 1) and not in_cores(px, pz, 2):
            pallet(g, px, y + 1, pz, h=1)


def boss_floor(g, rng):
    i = BOSS
    y = FY[i]
    h = FLOORS[i][1]
    yt = y + h - 1
    slab_floor(g, y, CONC)
    # unbreakable windowless shell (keeps him unsnipeable)
    for x in range(T0, T1 + 1):
        for z in range(T0, T1 + 1):
            if on_edge(x, z):
                g.fill(x, y, z, x, yt + 1, z, REINF)
    # solid ceiling = next floor slab (set by the floor above); 3x3 pillars on an offset grid
    pillars = [(9, 17), (9, 29), (18, 12), (18, 34), (28, 12), (28, 34), (37, 21), (37, 29), (23, 23)]
    for (px, pz) in pillars:
        g.fill(px, y + 1, pz, px + 2, yt, pz + 2, B('stone_bricks'))
        g.set(px + 1, y + 1, pz + 1, B('cracked_stone_bricks'))
    # short concrete walls (2 thick, 3 high) for line-of-sight play
    walls = [((13, 21), (13, 26)), ((33, 15), (33, 19)), ((20, 30), (25, 30)), ((24, 15), (29, 15)), ((32, 28), (32, 33)), ((15, 36), (19, 36))]
    for (a, b) in walls:
        (x0, z0), (x1, z1) = a, b
        if x0 == x1:
            g.fill(x0, y + 1, z0, x0 + 1, y + 3, z1, CONC_D)
        else:
            g.fill(x0, y + 1, z0, x1, y + 3, z0 + 1, CONC_D)
    # machinery along the walls: generators, ducts, pipes
    for (mx, mz, ax) in [(5, 14, 'z'), (5, 30, 'z'), (40, 12, 'z'), (40, 32, 'z'), (20, 41, 'x'), (26, 41, 'x')]:
        L = 5
        for k in range(L):
            x, z = (mx, mz + k) if ax == 'z' else (mx + k, mz)
            g.fill(x, y + 1, z, x + (1 if ax == 'z' else 0), y + 2, z + (0 if ax == 'z' else 1), B('iron_block') if k % 2 else B('blast_furnace', facing='east'))
            g.set(x, y + 3, z, B('weathered_cut_copper'))
            g.set(x, yt, z, B('weathered_copper'))
    # duct run along the ceiling
    g.fill(6, yt, 24, 41, yt, 24, B('weathered_cut_copper'))
    # cement pallet stacks = boss ammo, spread over the floor
    spots = [(15, 9), (30, 9), (7, 24), (21, 19), (27, 26), (16, 31), (30, 38), (38, 25), (12, 39), (35, 7), (24, 36), (8, 9)]
    for (px, pz) in spots:
        if not any(g.solid(px + a, y + 1, pz + b) for a in (0, 1) for b in (0, 1)):
            pallet(g, px, y + 1, pz, h=2)
    # dim lanterns on chains
    for (lx, lz) in [(12, 12), (35, 12), (12, 35), (35, 35), (23, 18)]:
        g.set(lx, yt, lz, B('chain', axis='y'))
        g.set(lx, yt - 1, lz, B('lantern', hanging='true'))
    # dust vents to the floor below (iron grates)
    for (vx, vz) in [(10, 22), (36, 18), (22, 38), (30, 30)]:
        g.fill(vx, y, vz, vx + 1, y, vz + 1, REBAR)
    # trophy loot behind the boss's spot
    chest(g, 24, y + 1, 26, LOOT_BOSS, rng, facing='south')
    chest(g, 23, y + 1, 26, LOOT_BOSS, rng, facing='south')


def arena_ceiling(g, rng):
    """Floor above the boss: solid slab (the arena ceiling) with vents, then skeleton above."""
    i = BOSS + 1
    y = FY[i]
    slab_floor(g, y, CONC)
    for (vx, vz) in [(16, 16), (31, 31), (16, 31)]:
        g.fill(vx, y, vz, vx + 1, y, vz + 1, REBAR)
    # open skeleton above: columns, guard rails on the edge, pallets
    h = FLOORS[i][1]
    columns(g, y + 1, y + h - 1, STEEL)
    for x in range(T0, T1 + 1):
        for z in range(T0, T1 + 1):
            if on_edge(x, z) and not is_col(x, z) and rng.random() < 0.5:
                g.set(x, y + 1, z, FENCE)
    for (px, pz) in [(10, 30), (30, 12), (34, 26)]:
        pallet(g, px, y + 1, pz, 1)


def roof_and_crane(g, rng):
    y = ROOF_Y
    slab_floor(g, y, CONC)
    for x in range(T0, T1 + 1):
        for z in range(T0, T1 + 1):
            if on_edge(x, z):
                g.set(x, y + 1, z, FENCE)
    Y = B('yellow_concrete')
    mx0, mz0 = 24, 20         # 4x4 mast, clear of both stair cores
    top = CRANE_TOP
    for yy in range(y + 1, top + 1):
        for a in range(4):
            for b in range(4):
                corner = a in (0, 3) and b in (0, 3)
                face = a in (0, 3) or b in (0, 3)
                if corner or (face and (yy - y) % 4 == 0):
                    g.set(mx0 + a, yy, mz0 + b, Y)
                elif face and (yy - y) % 4 == 2 and (a + b) % 3 == 0:
                    g.set(mx0 + a, yy, mz0 + b, Y)
        g.set(mx0 + 1, yy, mz0 + 1, B('ladder', facing='south'))
    # slewing unit + cab
    g.fill(mx0 - 1, top, mz0 - 1, mx0 + 4, top, mz0 + 4, Y)
    g.fill(mx0 + 4, top + 1, mz0 + 3, mx0 + 6, top + 3, mz0 + 5, B('light_gray_stained_glass'))
    g.fill(mx0 + 4, top + 1, mz0 + 3, mx0 + 6, top + 1, mz0 + 5, Y)
    # jib east (+x) out over the street, counter jib west with counterweights
    jz = mz0 + 1
    for x in range(mx0 + 4, SX):
        g.set(x, top + 1, jz, Y); g.set(x, top + 1, jz + 1, Y)
        if (x - mx0) % 3 == 0:
            g.set(x, top + 2, jz, Y); g.set(x, top + 2, jz + 1, Y)
        g.set(x, top + 3, jz, Y) if (x - mx0) % 3 == 1 else None
    for x in range(mx0 - 12, mx0):
        g.set(x, top + 1, jz, Y); g.set(x, top + 1, jz + 1, Y)
    g.fill(mx0 - 12, top - 2, jz - 1, mx0 - 9, top, jz + 2, CONC_D)
    # apex + tie line
    g.fill(mx0 + 1, top + 1, mz0 + 1, mx0 + 2, top + 3, mz0 + 2, Y)
    # trolley + hook with a pallet dangling over the street
    hx = SX - 8
    for yy in range(top - 22, top + 1):
        g.set(hx, yy, jz, B('chain', axis='y'))
    pallet(g, hx, top - 25, jz, 2)
    g.fill(hx, top - 26, jz, hx + 1, top - 26, jz + 1, PALLET)


def exterior_scaffold(g, rng):
    """Scaffold tower on the north face from floor 7 up to the last slab floor (second route)."""
    start = next(i for i, f in enumerate(FLOORS) if f[0] == 'slab')
    end = next(i for i, f in enumerate(FLOORS) if f[0] == 'skel')
    y0, y1 = FY[start], FY[end] + 1
    for x in (19, 20):
        for z in (1, 2):
            g.set(x, y0 - 1, z, STEEL)        # bracket bolted to the facade
            for yy in range(y0, y1 + 1):
                g.set(x, yy, z, B('scaffolding', bottom='false', distance=0, waterlogged='false'))
    g.fill(19, y0 - 1, 1, 20, y0 - 1, 2, STEEL)
    g.set(19, y0 - 1, 3, STEEL); g.set(20, y0 - 1, 3, STEEL)


# ---------------------------------------------------------------- mobs
# The den roster, split by height: the easy part low in the tower, armoured units near the boss.
ROSTER = {
    # Regular infected fill the low floors, the Blighted hold the upper ones near the boss.
    'low': [('alekseyshordes:regular_walker', 54), ('alekseyshordes:regular_runner', 6), ('alekseyshordes:blighted_armored', 3)],
    'mid': [('alekseyshordes:regular_walker', 25), ('alekseyshordes:regular_runner', 18), ('alekseyshordes:regular_brute', 5),
            ('alekseyshordes:regular_screamer', 2), ('alekseyshordes:blighted_runner', 6), ('alekseyshordes:blighted_armored', 8),
            ('alekseyshordes:blighted_spitter', 5)],
    'high': [('alekseyshordes:regular_walker', 8), ('alekseyshordes:regular_runner', 8), ('alekseyshordes:regular_brute', 6),
             ('alekseyshordes:blighted_brute', 10), ('alekseyshordes:blighted_runner', 8), ('alekseyshordes:blighted_armored', 9),
             ('alekseyshordes:blighted_spitter', 5), ('alekseyshordes:blighted_screamer', 3), ('alekseyshordes:blighted_captain', 1)],
    'yard': [('alekseyshordes:regular_walker', 27), ('alekseyshordes:regular_runner', 6), ('alekseyshordes:blighted_steed', 1)],
}
FLOOR_BAND = {'lobby': 'low', 'shell': 'low', 'slab': 'mid', 'skel': 'high', 'chase': 'high', 'above': 'high'}
NO_HELMET = {'spider', 'cave_spider', 'creeper', 'zombie_horse', 'skeleton_horse'}


def mob_nbt(rng, band):
    pool = [k for k, w in ROSTER[band] for _ in range(w)]
    spec = rng.choice(pool)
    kind, _, armor = spec.partition('@')
    mount, _, rider = kind.partition('+')
    tags = ['den_sleeper', 'den_skyscraper', 'den_asleep', 'den_tier_' + ('low' if band == 'yard' else band)]
    # Asleep = NoAI + Silent; the Hordes mod poses them and wakes them on noise, proximity or damage.
    nbt = {'id': mount if ':' in mount else 'minecraft:' + mount, 'PersistenceRequired': Byte(1), 'NoAI': Byte(1), 'Silent': Byte(1),
           'Rotation': [nbtw.Float(rng.uniform(-180, 180)), nbtw.Float(0.0)]}
    if rider:  # templates cannot hold passengers: the mod mounts the rider on first load
        tags.append('den_rider_' + rider)
        if armor:
            tags.append('den_armor_' + armor)
        if mount == 'skeleton_horse':
            nbt['Tame'] = Byte(1)
    elif armor:
        nbt['ArmorItems'] = [{'id': f'minecraft:{armor}_{p}', 'count': Int(1)} for p in ('boots', 'leggings', 'chestplate', 'helmet')]
    elif mount not in NO_HELMET and not mount.startswith('alekseyshordes:'):  # Blighted are not sun-sensitive
        helm = rng.choice(['leather', 'chainmail', 'iron'] if band != 'high' else ['chainmail', 'iron'])
        nbt['ArmorItems'] = [{}, {}, {}, {'id': f'minecraft:{helm}_helmet', 'count': Int(1)}]  # no sunburn on open floors
    if mount == 'skeleton' and not rider:
        nbt['HandItems'] = [{'id': 'minecraft:bow', 'count': Int(1)}, {}]
    if 'ArmorItems' in nbt:
        nbt['ArmorDropChances'] = [nbtw.Float(0.0)] * 4
    nbt['Tags'] = tags
    return nbt


def stand_spots(g, i):
    y = FY[i] + 1
    h = FLOORS[i][1] - 1
    out = []
    for x in range(T0 + 1, T1):
        for z in range(T0 + 1, T1):
            if in_cores(x, z, 1) or any(sy + 1 == y and sx0 <= x <= sx1 and sz0 <= z <= sz1 for (sy, sx0, sz0, sx1, sz1) in g.safe):
                continue
            if g.solid(x, y - 1, z) and not g.solid(x, y, z) and not g.solid(x, y + 1, z) \
                    and g.get(x, y - 1, z)[0] not in ('minecraft:spruce_fence', 'minecraft:iron_bars', 'minecraft:spruce_slab'):
                out.append((x, y, z))
    return out


def cover_score(g, x, y, z):
    """How 'around the corner' a spot is: walls next to it (corners, door jambs, pillar sides)."""
    n = 0
    for a, b in ((1, 0), (-1, 0), (0, 1), (0, -1)):
        if g.solid(x + a, y, z + b) and g.solid(x + a, y + 1, z + b):
            n += 1
    diag = sum(g.solid(x + a, y + 1, z + b) for a, b in ((1, 1), (1, -1), (-1, 1), (-1, -1)))
    return n * 2 + (1 if diag and n else 0)


def place_mobs(g, rng):
    # dense: the climb is a fight through hordes. Clusters hide next to walls, door jambs and pillars.
    plan = {'lobby': 30, 'shell': 30, 'slab': 14, 'skel': 9, 'chase': 18, 'above': 5}
    total = 0
    for i, (kind, _) in enumerate(FLOORS):
        n = plan.get(kind, 0)
        if not n:
            continue
        spots = stand_spots(g, i)
        free = set(spots)
        corners = [s for s in spots if cover_score(g, *s) >= 2]
        rng.shuffle(corners)
        chosen = []
        for seed in corners:
            if len(chosen) >= n:
                break
            if seed not in free or any(abs(seed[0] - c[0]) + abs(seed[2] - c[2]) < 4 for c in chosen[-12:]):
                continue
            group = [seed]
            for _ in range(rng.randint(1, 4)):
                bx, by, bz = rng.choice(group)
                c = (bx + rng.choice((-1, 0, 1)), by, bz + rng.choice((-1, 0, 1)))
                if c in free and c not in group:
                    group.append(c)
            for c in group:
                free.discard(c)
            chosen.extend(group)
        chosen = chosen[:n]
        for (x, y, z) in chosen:
            g.entities.append({'pos': DoubleList([x + 0.5, float(y), z + 0.5]), 'blockPos': IntList([x, y, z]), 'nbt': mob_nbt(rng, FLOOR_BAND[kind])})
        total += len(chosen)
    # yard sleepers along the hoarding and the tower base
    for _ in range(24):
        x, z = rng.choice([(rng.randrange(1, 47), rng.choice([1, 2, 45, 46])), (rng.choice([1, 2, 45, 46]), rng.randrange(1, 47))])
        if not g.solid(x, 1, z) and not g.solid(x, 2, z):
            g.entities.append({'pos': DoubleList([x + 0.5, 1.0, z + 0.5]), 'blockPos': IntList([x, 1, z]), 'nbt': mob_nbt(rng, 'yard')})
            total += 1
    return total


# ---------------------------------------------------------------- build + write
def build(seed):
    rng = random.Random(seed)
    g = Grid()
    # clear the whole site column so the city building that was there is gone
    for x in range(SITE):
        for z in range(SITE):
            for y in range(SY):
                g.cells[(x, y, z)] = AIR
    hoarding(g, rng)
    for i, (kind, h) in enumerate(FLOORS):
        if kind == 'lobby':
            lobby(g, rng)
        elif kind == 'shell':
            shell_floor(g, i, rng)
        elif kind == 'slab':
            slab_level(g, i, rng)
        elif kind == 'skel':
            skeleton_level(g, i, rng, solid_frac=0.35)
        elif kind == 'chase':
            skeleton_level(g, i, rng, solid_frac=0.7, chase=True)
        elif kind == 'boss':
            boss_floor(g, rng)
        elif kind == 'above':
            if i == BOSS + 1:
                arena_ceiling(g, rng)
            else:
                skeleton_level(g, i, rng, solid_frac=0.25, chase=True)
        elif kind == 'roof':
            roof_and_crane(g, rng)
    exterior_scaffold(g, rng)
    for i in range(len(FLOORS) - 1):
        stairs(g, i, rng)
    n = place_mobs(g, rng)
    return g, n


def boss_spot(g):
    y = FY[BOSS] + 1
    best = None
    for x in range(T0 + 3, T1 - 2):
        for z in range(T0 + 3, T1 - 2):
            if in_cores(x, z, 2):
                continue
            if all(not g.solid(x + a, y + k, z + b) for a in (-1, 0, 1) for b in (-1, 0, 1) for k in range(5)):
                d = (x - 23.5) ** 2 + (z - 23.5) ** 2
                if best is None or d < best[0]:
                    best = (d, x, z)
    return best[1], y, best[2]


def marker(g, x, y, z, tag):
    g.entities.append({'pos': DoubleList([x + 0.5, float(y), z + 0.5]), 'blockPos': IntList([x, y, z]),
                       'nbt': {'id': 'minecraft:marker', 'Tags': [tag]}})


def write_nbt(g, path):
    palette, index = [], {}
    blocks = []
    for (x, y, z), b in sorted(g.cells.items(), key=lambda kv: (kv[0][1], kv[0][2], kv[0][0])):
        if b not in index:
            index[b] = len(palette)
            e = {'Name': b[0]}
            if b[1]:
                e['Properties'] = {k: v for k, v in b[1]}
            palette.append(e)
        ent = {'state': Int(index[b]), 'pos': IntList([x, y, z])}
        if (x, y, z) in g.bent:
            ent['nbt'] = g.bent[(x, y, z)]
        blocks.append(ent)
    scrap.swap(palette, blocks, os.path.basename(path))
    root = {'DataVersion': Int(DATA_VERSION), 'size': IntList([SX, SY, SZ]), 'palette': palette,
            'blocks': blocks, 'entities': g.entities}
    os.makedirs(os.path.dirname(path), exist_ok=True)
    nbtw.write(path, root)
    return len(palette), len(blocks)


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument('--seed', type=int, default=1337)
    here = os.path.dirname(os.path.abspath(__file__))
    repo = os.path.dirname(os.path.dirname(here))
    ap.add_argument('--out', default=os.path.join(repo, 'saves/GravewardenCity/datapacks/test_world/data/test_world/structure/den_skyscraper.nbt'))
    ap.add_argument('--mod-out', default=os.path.join(repo, 'custom-mods/alekseyshordes/src/main/resources/data/alekseyshordes/structure/den_skyscraper.nbt'))
    ap.add_argument('--preview', default=None, help='directory for preview PNGs')
    a = ap.parse_args()
    g, mobs = build(a.seed)
    pal, nb = write_nbt(g, a.out)
    # The mod's copy generates in the world. Markers tell the mod where to spawn the boss and how big the arena is
    # (the test world summons its own boss, so its template has none).
    bx, by, bz = boss_spot(g)
    marker(g, bx, by, bz, 'ah_den_core')
    marker(g, T0, FY[BOSS], T0, 'ah_den_corner')
    marker(g, T1, FY[BOSS], T1, 'ah_den_corner')
    write_nbt(g, a.mod_out)
    print(f'size {SX}x{SY}x{SZ}, {nb} blocks, {pal} palette entries, {mobs} mobs, boss floor y={FY[BOSS]} (h {FLOORS[BOSS][1]}), roof y={ROOF_Y}')
    bx, by, bz = boss_spot(g)
    print(f'boss spot (local): {bx} {by} {bz}')
    if a.preview:
        import render
        render.render_all(g, a.preview, SX, SY, SZ, FY, BOSS)


if __name__ == '__main__':
    main()
