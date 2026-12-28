"""How hard is each room of a building to get into? Shared by every kit of the horde pack.

RUN    walk in through open ways and wooden doors
PUNCH  break something by hand in a few seconds first: boards, webs, barrels, a wooden trapdoor, glass
TOOL   a metal door, bars or a bricked-up doorway: needs a tool or explosives

A design closes a room with townkit.seal() (or g.seals in a landmark); metal doors and bars count by themselves, unless a
button or lever opens the door. spots.py puts a container that is never empty in every blocked room, and the game fills it
better the harder the room is to reach (LootSpots.java, letters b and k).
"""
import perches

RUN, PUNCH, TOOL = 0, 1, 2
LETTER = {PUNCH: 'b', TOOL: 'k'}
AIR = ('minecraft:air', ())
LEAST, LARGEST, PER_BOX, MOST = 4, 150, 30, 3     # cells: smaller holes are not rooms, larger areas are ordinary floor; one box per PER_BOX cells, at most MOST a room
BEST = 3            # rooms of one building that get the letter k; further metal doors (a row of cells) hold a b box
_SOFT = ('cobweb', 'barrel', 'bookshelf', 'hay_block', 'crafting_table', 'composter', 'glass', 'glass_pane')


def _name(b): return b[0].split(':')[-1]


def _soft(b):
    n = _name(b)
    return n in _SOFT or n.endswith(('_wool', 'stained_glass', 'stained_glass_pane')) or n.endswith('_trapdoor') and not n.startswith('iron')


def _metal(b): return _name(b) in ('iron_door', 'iron_trapdoor', 'iron_bars', 'chain')


def _worked(cells, p):
    """Does a button, lever or plate next to this metal door open it?"""
    x, y, z = p
    return any(_name(cells.get((x + a, y + b, z + c), AIR)).endswith(('_button', 'lever', '_plate')) for a in (-1, 0, 1) for b in (-1, 0, 1) for c in (-1, 0, 1))


def reached(cells, seals, level):
    """Cells a player can stand in who breaks nothing harder than this level."""
    door = lambda p, b: _name(b).endswith(('_door', 'iron_trapdoor')) and (not _metal(b) or _worked(cells, p))

    def gone(p, b):
        if p in seals: return seals[p] <= level
        return door(p, b) or level >= PUNCH and _soft(b) or level >= TOOL and _metal(b)
    wall = lambda p, b: p in seals or _name(b) == 'cobweb' and _name(cells.get((p[0], p[1] + 1, p[2]), AIR)) == 'cobweb'
    return perches._reach({p: AIR if gone(p, b) else ('minecraft:stone', ()) if wall(p, b) else b for p, b in cells.items()}, True)


def levels(cells, seals=None):
    """{cell a player can stand in: RUN, PUNCH or TOOL}. seals: {position: PUNCH or TOOL} of closed doorways."""
    out = {}
    for level in (RUN, PUNCH, TOOL):
        for p in reached(cells, seals or {}, level): out.setdefault(p, level)
    return out


def rooms(found, inside):
    """[(level, [cells])]: the blocked rooms, nearest level first. inside: cells under a roof with a floor below them."""
    left = {p for p in inside if found.get(p, RUN) != RUN}
    out = []
    while left:
        first = min(left); left.remove(first)
        group, level = [first], found[first]
        for x, y, z in group:
            for a, c in perches.SIDES.values():
                for b in (0, 1, -1):
                    q = (x + a, y + b, z + c)
                    if q in left and found[q] == level: left.remove(q); group.append(q)
        if LEAST <= len(group) <= LARGEST: out.append((level, sorted(group)))
    return sorted(out)


def seal(g, x, y, z, how='punch', facing='north'):
    """Closes a doorway one block wide and two high, y = its lower block. how: 'punch' = boards broken by hand, 'tool' = an iron door
    without a button. The room behind it always gets a good container. Works in every kit; call it for each column of a wide doorway."""
    if how not in ('punch', 'tool'): raise ValueError(f"seal: how must be 'punch' or 'tool', not {how!r}")
    for dy, half in enumerate(('lower', 'upper')):
        b = ('minecraft:iron_door', (('facing', facing), ('half', half), ('hinge', 'left'), ('open', 'false'), ('powered', 'false'))) if how == 'tool' else \
            ('minecraft:' + g.rng.choice(('spruce_planks', 'oak_planks', 'spruce_planks')), ())
        g.set(x, y + dy, z, b)
        if hasattr(g, 'role'): g.role[(x, y + dy, z)] = 'seal'
        g.seals[(x, y + dy, z)] = TOOL if how == 'tool' else PUNCH


def closed(g):
    """Rooms of the design nobody gets into, not even with a tool in the doorway: a mistake, not a blocked room."""
    found = levels(g.cells, getattr(g, 'seals', None))
    out = []
    for x0, y, z0, x1, z1 in getattr(g, 'rooms', None) or ():
        free = [p for p in ((x, y, z) for x in range(x0, x1 + 1) for z in range(z0, z1 + 1)) if perches._open(g.cells.get(p, AIR)) and perches._open(g.cells.get((p[0], y + 1, p[2]), AIR))]
        if len(free) >= LEAST and sum(p in found for p in free) < .3 * len(free): out.append((x0, y, z0, x1, z1))
    return out


def boxes(size): return max(1, min(MOST, round(size / PER_BOX)))
