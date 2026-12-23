"""Geometry helpers. y = 0 is the ground surface layer; buildings usually face south (+z)."""
from grid import AIR, B, DIRS, ORDER, turn


def floor(g, x0, z0, x1, z1, block, y=0):
    g.fill(x0, y, z0, x1, y, z1, block)


def foundation(g, x0, z0, x1, z1, block, depth=2, y=0, lip=None):
    """Solid footing under a building, with an optional one-block ledge around it."""
    g.fill(x0, y - depth, z0, x1, y, z1, block)
    if lip:
        for x in range(x0 - 1, x1 + 2):
            for z, f in ((z0 - 1, 'south'), (z1 + 1, 'north')):
                g.stair(x, y, z, lip, f)
        for z in range(z0, z1 + 1):
            g.stair(x0 - 1, y, z, lip, 'east')
            g.stair(x1 + 1, y, z, lip, 'west')


def walls(g, x0, z0, x1, z1, y0, height, block, corner=None):
    """Hollow rectangle of walls, optionally with corner posts."""
    g.walls(x0, y0, z0, x1, y0 + height - 1, z1, block)
    g.fill(x0 + 1, y0, z0 + 1, x1 - 1, y0 + height - 1, z1 - 1, AIR)
    if corner:
        for x in (x0, x1):
            for z in (z0, z1):
                g.fill(x, y0, z, x, y0 + height - 1, z, corner)


def window(g, x, y, z, facing, width=1, height=2, glass='glass_pane', sill=None, lintel=None, recess=True):
    """Window in a wall whose outside is `facing`. (x, y, z) is the lower left cell seen from outside.

    recess=True sets the glass one block into the building, so the wall throws a shadow.
    sill / lintel: stair kind (for example 'spruce') placed just outside, below and above.
    """
    ox, oz = DIRS[facing]
    rx, rz = DIRS[turn(facing, 3)]                     # to the right, as seen from outside
    for i in range(width):
        for h in range(height):
            a, c = x + rx * i, z + rz * i
            if recess:
                g.set(a, y + h, c, AIR)
                g.set(a - ox, y + h, c - oz, B(glass))
            else:
                g.set(a, y + h, c, B(glass))
        if sill:
            g.stair(x + rx * i + ox, y - 1, z + rz * i + oz, sill, turn(facing, 2), 'top')
        if lintel:
            g.stair(x + rx * i + ox, y + height, z + rz * i + oz, lintel, turn(facing, 2))


def doorway(g, x, y, z, facing, kind='oak_door', step=None):
    """Two-high door in a wall whose outside is `facing`."""
    g.door(x, y, z, turn(facing, 2), kind)
    if step:
        ox, oz = DIRS[facing]
        g.stair(x + ox, y - 1, z + oz, step, turn(facing, 2))


def flat_roof(g, x0, z0, x1, z1, y, block, parapet=None, eave=None):
    """Deck at height y. parapet: a block ringing the top. eave: stair kind overhanging by one."""
    g.fill(x0, y, z0, x1, y, z1, block)
    if parapet:
        g.walls(x0, y + 1, z0, x1, y + 1, z1, parapet)
    if eave:
        for x in range(x0 - 1, x1 + 2):
            g.stair(x, y, z0 - 1, eave, 'south', 'top')
            g.stair(x, y, z1 + 1, eave, 'north', 'top')
        for z in range(z0, z1 + 1):
            g.stair(x0 - 1, y, z, eave, 'east', 'top')
            g.stair(x1 + 1, y, z, eave, 'west', 'top')


def gable_roof(g, x0, z0, x1, z1, y, stair, gable=None, axis='x', overhang=1, ridge=None):
    """Pitched roof over the walls (x0..x1, z0..z1), starting at height y.

    stair: stair/slab family ('spruce', 'brick', 'deepslate_tile'). axis: direction of the ridge.
    gable: block that closes the two triangular ends. Returns the ridge height.
    """
    if axis == 'x':
        put = lambda u, h, v: (u, h, v)
        u0, u1, v0, v1, up, down = x0, x1, z0, z1, 'south', 'north'
    else:
        put = lambda u, h, v: (v, h, u)
        u0, u1, v0, v1, up, down = z0, z1, x0, x1, 'east', 'west'
    a, b, h = v0 - overhang, v1 + overhang, y
    while a < b:
        for u in range(u0 - overhang, u1 + overhang + 1):
            g.stair(*put(u, h, a), stair, up)
            g.stair(*put(u, h, b), stair, down)
        if gable:
            for v in range(max(a + 1, v0), min(b - 1, v1) + 1):
                g.set(*put(u0, h, v), gable)
                g.set(*put(u1, h, v), gable)
        a, b, h = a + 1, b - 1, h + 1
    if a == b:
        for u in range(u0 - overhang, u1 + overhang + 1):
            g.slab(*put(u, h, a), ridge or stair)
    return h


def sign_letters(g, x, y, z, text, block, axis='x', back=None):
    """Big 3x5 pixel lettering (A-Z 0-9 + - !), optionally on a backing board one block behind."""
    from grid import FONT
    width = sum(len(FONT.get(c, ['000'])[0]) + 1 for c in text) - 1
    if back:
        if axis == 'x':
            g.fill(x - 1, y - 1, z - 1, x + width, y + 5, z - 1, back)
        else:
            g.fill(x - 1, y - 1, z + 1, x - 1, y + 5, z - width, back)
    g.text(x, y, z, text, block, axis=axis)
    return width
