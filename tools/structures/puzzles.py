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


def parkour(g, x, z, way, mats, prize):
    """Broken piers going towards `way`, starting beside (x, z). mats = blocks from the bottom up, repeated."""
    dx, dz = DIRS[way]; sx, sz = DIRS[turn(way, 1)]
    at = lambda a, b, y: (x + dx * a + sx * b, y, z + dz * a + sz * b)
    clear(g, [at(a, b, y) for a in range(-1, END) for b in (-1, 0, 1) for y in range(1, 9)])
    for a, h in STEPS:
        for q, w in ([(a + i, b) for i in range(END - a) for b in (-1, 0, 1)] if (a, h) == STEPS[-1] else [(a, 0)]):
            for y in range(1, h):
                if (q, w) in ((a, 0), (END - 1, -1), (END - 1, 1)) or y == h - 1: g.set(*at(q, w, y), mats[(y - 1) % len(mats)])
    name, face = prize, turn(way, 2)
    g.prize(at(END - 1, 0, STEPS[-1][1]), name, face)
    g.routes.append([at(a, 0, h) for a, h in STEPS])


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
