"""Parkour routes and small puzzles with one good container at the end. Extra loot, on top of what a landmark has.

Add them just before finish(). Every one marks its container with g.prize(), so the loot rules never downgrade it.
Jump limits (sprinting): 3 blocks of gap on the level, 2 when landing one block higher. problems() checks each route
and that no walk leads to its end.
"""
import math
import perches
from kit import AIR, B, DIRS, turn

STEPS = ((0, 2), (3, 3), (6, 4), (10, 4), (13, 5))      # (blocks along, height of the feet): gaps of 2, 2, 3, 2
END = 16                                                # the last step is a ledge of 3 along, 3 wide


def clear(g, cells):
    """Empties a space and moves sleepers out of it."""
    cells = set(cells)
    for p in cells: g.set(*p, AIR)
    g.ents[:] = [e for e in g.ents if (int(e[0] // 1), int(e[1] // 1), int(e[2] // 1)) not in cells]


def line(a, b):
    """The columns a jump from a to b passes over."""
    n = max(abs(b[0] - a[0]), abs(b[2] - a[2]), 1)
    return [(round(a[0] + (b[0] - a[0]) * i / n), round(a[2] + (b[2] - a[2]) * i / n)) for i in range(n + 1)]


def route(g, steps, ledge, prize, at, facing='south', ledge_block='smooth_stone'):
    """A climb through the building. steps = [(x, y of the feet, z, block under them or None if it is there already)].
    ledge = (x0, z0, x1, z1) at the height of the last step, `at` = where the container stands on it.
    Whatever is in the way of a jump is cleared."""
    stands = [s[:3] for s in steps]
    top = stands[-1][1]
    for a, b in zip(stands, stands[1:]):
        y = max(a[1], b[1])
        clear(g, [(x, y + i, z) for x, z in line(a, b)[1:] for i in range(3) if (x, y + i, z) != (a[0], a[1] - 1, a[2])])
    x0, z0, x1, z1 = ledge
    clear(g, [(x, y, z) for x in range(x0, x1 + 1) for z in range(z0, z1 + 1) for y in range(top, top + 3)])
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1): g.set(x, top - 1, z, B(ledge_block))
    for x, y, z, block in steps:
        clear(g, [(x, y + i, z) for i in range(3)])
        if block: g.set(x, y - 1, z, B(block) if isinstance(block, str) else block)
    g.prize((at[0], top, at[1]), prize, facing)
    g.routes.append(stands)
    # vines near the route would be a way up beside it
    xs, zs = [s[0] for s in stands] + [x0, x1], [s[2] for s in stands] + [z0, z1]
    for p, b in list(g.cells.items()):
        if b[0] == 'minecraft:vine' and min(xs) - 4 <= p[0] <= max(xs) + 4 and min(zs) - 4 <= p[2] <= max(zs) + 4: g.set(*p, AIR)


def armory(g, door, wall_block, prize='gun_safe', at=None):
    """Turns a room of the building into a strong room. door = the (x, z) of a doorway in its south wall, on the ground
    floor; the lever is tucked between bookshelves on the wall beside it. The room must have no other way in."""
    x, z = door
    for y, half in ((1, 'lower'), (2, 'upper')):
        g.set(x, y, z, B('iron_door', facing='north', half=half, hinge='left', open='false', powered='false'))
    g.set(x - 1, 1, z, wall_block); g.set(x - 1, 2, z, wall_block); g.set(x + 1, 2, z, wall_block)
    g.set(x - 1, 1, z + 1, B('lever', face='wall', facing='south', powered='false'))  # powers the wall block next to the door
    g.set(x - 2, 1, z + 1, B('bookshelf')); g.set(x - 2, 2, z + 1, B('bookshelf')); g.set(x - 1, 2, z + 1, B('bookshelf'))
    g.set(x + 1, 2, z - 1, B('lever', face='wall', facing='north', powered='false'))  # and from inside, so nobody is shut in
    g.prize((at[0], 1, at[1]), prize, 'south')
    g.puzzles.append(('lever armory', (x, 1, z), (x - 1, 1, z + 1), (at[0], 1, at[1] + 1)))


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
        for p in r:
            if perches._open(g.get(p[0], p[1] - 1, p[2])) or not perches._open(g.get(*p)): bad.append(f'no foothold at {p}')
        for a, b in zip(r, r[1:]):
            up = b[1] - a[1]
            gap = math.hypot(max(abs(a[0] - b[0]) - 1, 0), max(abs(a[2] - b[2]) - 1, 0))
            if up > 1 or gap > (2.3 if up == 1 else 3): bad.append(f'jump {a} -> {b} too far')
            y0 = max(a[1], b[1])
            for x, z in line(a, b)[1:]:
                for y in range(y0, y0 + 3):
                    if not perches._open(g.get(x, y, z)): bad.append(f'no headroom at {(x, y, z)}')
    return bad
