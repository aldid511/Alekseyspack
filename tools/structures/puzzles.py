"""Parkour routes and small puzzles with one good container at the end. Extra loot, on top of what a landmark has.

Add them just before finish(). Every one marks its container with g.prize(), so the loot rules never downgrade it.
Jump limits (sprinting): 3 blocks of gap on the level, 2 when landing one block higher. problems() checks each route
and that no walk leads to its end.
"""
import perches
from kit import AIR, B, DIRS, turn

STEPS = ((0, 2), (3, 3), (6, 4), (10, 4), (13, 5))      # (blocks along, height of the feet): gaps of 2, 2, 3, 2
END = 16                                                # the last step is a ledge of 3 along, 3 wide


def clear(g, cells):
    """Empties a space and moves sleepers out of it."""
    cells = set(cells)
    for p in cells: g.set(*p, AIR)
    g.ents[:] = [e for e in g.ents if (int(e[0] // 1), int(e[1] // 1), int(e[2] // 1)) not in cells]


def parkour(g, x, z, way, style, prize):
    """A broken way up going towards `way`, starting beside (x, z). style = what it is built from (STYLES).

    Every style keeps the same footholds. Whatever else it adds stays below y 3, so it is no short cut."""
    dx, dz = DIRS[way]; sx, sz = DIRS[turn(way, 1)]
    at = lambda a, b, y: (x + dx * a + sx * b, y, z + dz * a + sz * b)
    clear(g, [at(a, b, y) for a in range(-1, END) for b in (-2, -1, 0, 1, 2) for y in range(1, 9)])
    def put(a, b, y, blk):
        g.set(*at(a, b, y), B(blk) if isinstance(blk, str) else blk)
    STYLES[style](g, put, way)
    g.prize(at(END - 1, 0, STEPS[-1][1]), prize, turn(way, 2))
    g.routes.append([at(a, 0, h) for a, h in STEPS])


LEDGE = [(a, b) for a in (13, 14, 15) for b in (-1, 0, 1)]
CORNERS = [(a, b) for a in (13, 15) for b in (-1, 1)]


def pipes(g, put, way):
    """Power plant: a transformer, cut off vent pipes and a catwalk."""
    pipe, lagged = 'waxed_cut_copper', 'waxed_weathered_cut_copper'
    for b in (-1, 0, 1): put(0, b, 1, 'iron_block')                                  # transformer
    for b in (-1, 1): put(0, b, 2, B('lightning_rod', facing='up', powered='false'))
    for a, h in STEPS[1:-1]:                                                          # vent pipes with a flange on top
        for y in range(1, h): put(a, 0, y, pipe if y < h - 1 else lagged)
        for b, f in ((-1, 'south'), (1, 'north')):
            put(a, b, h - 1, B('waxed_copper_trapdoor', half='top', facing=_side(way, f), open='false', powered='false', waterlogged='false'))
    for a in range(1, 13): put(a, -2, 1, lagged if a % 4 == 0 else pipe)              # the main along the ground
    for a, b in CORNERS:
        for y in (1, 2, 3): put(a, b, y, pipe)
    for a, b in LEDGE: put(a, b, 4, 'polished_deepslate')
    for b in (-1, 0, 1): put(15, b, 5, 'iron_bars')


def tier(g, put, way):
    """Prison: what is left of an upper tier of cells."""
    for a, h in STEPS[:-1]:
        for b in (-1, 0, 1): put(a, b, h - 1, 'smooth_stone' if b == 0 else 'stone_bricks')
        for b in (-1, 1):
            for y in range(1, h - 1): put(a, b, y, 'iron_bars')                       # cell fronts holding it up
        if h > 2: put(a, -1, h, 'iron_bars')                                          # rail
    for a in range(0, 13):                                                            # the cells' back wall, knocked down
        put(a, -2, 1, 'cracked_stone_bricks' if a % 3 else 'stone_bricks')
        if a % 3 == 0: put(a, -2, 2, 'iron_bars')
    for a in (2, 8): put(a, 1, 1, B('polished_blackstone_slab', type='bottom'))      # bunks
    for a, b in CORNERS:
        for y in (1, 2, 3): put(a, b, y, 'stone_bricks')
    for a in (13, 15): put(a, 0, 3, 'iron_bars')
    for a, b in LEDGE: put(a, b, 4, 'smooth_stone')
    for b in (-1, 0, 1): put(15, b, 5, 'iron_bars')


def floors(g, put, way):
    """Hospital: plates of a fallen floor, hung up on their columns, with a duct still on top."""
    for a, h in STEPS[:-1]:
        for b in (-1, 0, 1): put(a, b, h - 1, 'smooth_stone' if b == 0 else 'light_gray_concrete')
        for y in range(1, h - 1): put(a, 0, y, 'quartz_pillar')
        for b in (-1, 1):
            if h > 2: put(a, b, h - 2, 'iron_bars')                                   # bent rebar
    for a, b in ((1, 1), (2, -1), (4, 0), (5, 1), (8, -1), (9, 1), (11, 0), (12, -1)):
        put(a, b, 1, B('smooth_stone_slab', type='bottom') if (a + b) % 2 else B('gravel'))
    for a, b in CORNERS:
        for y in (1, 2, 3): put(a, b, y, 'quartz_pillar')
    for a, b in LEDGE: put(a, b, 4, 'white_concrete' if b == 0 else 'light_gray_concrete')
    for a in (13, 14, 15):
        put(a, -1, 5, B('smooth_stone_slab', type='bottom'))                          # ceiling duct


def racks(g, put, way):
    """Warehouse: pallet racking, shelf by shelf, up to a loft under the rafters."""
    for a, h in STEPS[:-1]:
        for b in (-1, 0, 1): put(a, b, h - 1, 'spruce_planks' if b == 0 else 'stripped_spruce_wood')
        for b in (-1, 1):
            for y in range(1, h - 1): put(a, b, y, 'iron_bars')                       # uprights
        if h > 2: put(a, 0, 1, B('barrel', facing='up', open='false'))                # stock on the bottom shelf
    for a in (1, 2, 4, 5, 8, 11, 12): put(a, -2, 1, B('barrel', facing='up', open='false') if a % 2 else B('hay_block', axis='x'))
    for a, b in CORNERS:
        for y in (1, 2, 3): put(a, b, y, B('stripped_spruce_log', axis='y'))
    for a, b in LEDGE: put(a, b, 4, 'spruce_planks')
    for b in (-1, 0, 1):
        for y in (5, 6, 7): put(15, b, y, B('spruce_fence') if b else B('stripped_spruce_log', axis='y'))
        put(15, b, 8, B('stripped_spruce_log', axis='x' if way in ('north', 'south') else 'z'))


def containers(g, put, way):
    """Train wreck: shipping containers stood in stacks, ends towards you."""
    for n, (a, h) in enumerate(STEPS[:-1]):
        for b in (-1, 0, 1):
            for y in range(1, h):
                colour = ('red', 'blue', 'green', 'orange')[(n + (y - 1) // 2) % 4]
                put(a, b, y, colour + ('_terracotta' if b == 0 else '_concrete'))
    for a, b in LEDGE:
        put(a, b, 4, 'red_concrete')
        put(a, b, 3, 'red_terracotta' if b else 'red_concrete')
    for a, b in CORNERS:
        for y in (1, 2): put(a, b, y, 'blue_concrete')


def _side(way, f):
    """A trapdoor beside the route, hinged against it."""
    return turn(way, {'south': 3, 'north': 1}[f])


STYLES = dict(pipes=pipes, tier=tier, floors=floors, racks=racks, containers=containers)


def armory(g, x, z, prize='military_crate', wall='polished_deepslate'):
    """A locked strong room, door to the south. The lever is round the corner on the west side. x, z = its south-west corner."""
    clear(g, [(x + a, y, z - b) for a in range(-2, 7) for b in range(-2, 6) for y in range(1, 6)])
    W = B(wall)
    for a in range(5):
        for b in range(5):
            g.set(x + a, 0, z - b, W); g.set(x + a, 4, z - b, W)
            for y in (1, 2, 3):
                if a in (0, 4) or b in (0, 4): g.set(x + a, y, z - b, W)
    for y, half in ((1, 'lower'), (2, 'upper')):
        g.set(x + 1, y, z, B('iron_door', facing='north', half=half, hinge='left', open='false', powered='false'))
    g.set(x - 1, 1, z, B('lever', face='wall', facing='west', powered='false'))     # powers the corner block, which is next to the door
    g.set(x + 2, 2, z - 1, B('lever', face='wall', facing='north', powered='false'))   # and from inside, so nobody is shut in
    g.prize((x + 2, 1, z - 3), prize, 'south')
    g.sign(x + 2, 2, z + 1, 'south', ['ARMORY', 'LOCKED'])
    g.puzzles.append(('lever armory', (x + 1, 1, z), (x - 1, 1, z), (x + 2, 1, z - 2)))


def sump(g, x, z, prize='rifle_case', wall='stone_bricks'):
    """A store whose doorway caved in. The only way in is to dive under its south wall from the pool in front."""
    W = B(wall)
    clear(g, [(x + a, y, z + b) for a in range(-1, 6) for b in range(-1, 8) for y in range(1, 6)])
    for a in range(5):
        for b in range(5):
            g.set(x + a, 0, z + b, W); g.set(x + a, 4, z + b, W)
            for y in (1, 2, 3):
                if a in (0, 4) or b in (0, 4): g.set(x + a, y, z + b, W)
    for a, y in ((1, 1), (2, 1), (2, 2), (3, 1), (1, 2)):                     # rubble where the door was
        g.set(x + a, y, z + 5, B('cobblestone'))
    water = {(x + 2, y, z + b) for y in (-2, -1, 0) for b in (3, 6)} | {(x + 2, -2, z + b) for b in (4, 5)}
    for p in water:
        for d in ((1, 0, 0), (-1, 0, 0), (0, 0, 1), (0, 0, -1), (0, -1, 0)) + (((0, 1, 0),) if p[1] < 0 else ()):
            q = tuple(p[i] + d[i] for i in range(3))
            if q not in water: g.set(*q, W)
    for p in water: g.set(*p, B('water', level='0'))
    g.prize((x + 1, 1, z + 1), prize, 'south')
    g.puzzles.append(('flooded passage', (x + 2, 0, z + 6), (x + 2, 0, z + 3), None))


def check(g):
    """What is wrong with the routes of a design."""
    bad = []
    reach = perches._reach(g.cells, True) if g.routes else set()
    for r in g.routes:
        if r[0] not in reach: bad.append(f'route start {r[0]} cannot be reached')
        if r[-1] in reach: bad.append(f'route end {r[-1]} can be walked to')
        for a, b in zip(r, r[1:]):
            gap, up = max(abs(a[0] - b[0]), abs(a[2] - b[2])) - 1, b[1] - a[1]
            if up > 1 or gap > (2 if up == 1 else 3): bad.append(f'jump {a} -> {b} too far')
            n = gap + 1
            for i in range(n + 1):
                x, z = a[0] + (b[0] - a[0]) * i // n, a[2] + (b[2] - a[2]) * i // n
                for y in range(max(a[1], b[1]), max(a[1], b[1]) + 3):
                    if not perches._open(g.get(x, y, z)): bad.append(f'no headroom at {(x, y, z)}')
    return bad
