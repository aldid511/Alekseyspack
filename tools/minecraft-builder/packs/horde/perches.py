"""Climb for it: high platforms that only a ladder reaches always hold a good gun or ammo container.
Shared by every kit of the horde pack (landmarks, towns, cities, builder), and run before guards.py so the new
container gets its sleeper.

A perch is floor at least HIGH blocks up that a player gets to by ladder or scaffolding and not by walking and jumping.
So upper floors and attics with stairs are left alone. Unless the room is wrecked, each perch holds a gun or ammo
container, and the game upgrades it (loot/LootSpots.java).
Vines do not count as a way up, the ruin pass hangs them everywhere.

Wrecked rooms pay less: where damage took half or more of the roof and walls around a container, a gun or military
container becomes an ordinary one, and some are gone. A perch built open (a lookout) is not wrecked, and a yard crate
never had a roof, so both keep theirs. The damage steps are marked @damage so that we know what they took.
"""
import functools, random
from guards import loot

HIGH, CHANCE, MOST = 5, 1, 3        # MOST per structure, highest first
CLIMB = ('ladder', 'scaffolding')
SIDES = {'north': (0, -1), 'east': (1, 0), 'south': (0, 1), 'west': (-1, 0)}
ORDINARY = 'duffel_bag'
TWO_LONG = ('rifle_case', 'military_crate', 'ordnance_crate', 'parts_crate', 'dresser')
_OPEN = ('air', 'ladder', 'vine', 'scaffolding', 'cobweb', 'water', 'short_grass', 'tall_grass', 'fern', 'large_fern', 'dead_bush', 'poppy', 'dandelion', 'rail', 'powered_rail', 'lever', 'redstone_wire')


def _name(b):
    return b[0].split(':')[-1]


def _open(b):
    n = _name(b)
    if n in _OPEN or n.endswith(('_sign', 'torch', '_carpet', '_button', '_banner')): return True
    if n.endswith(('_door', 'trapdoor', 'fence_gate')): return not n.startswith('iron') or dict(b[1]).get('open') in ('true', True)
    return False


def _low(b):
    n = _name(b)
    return n.endswith('_slab') and dict(b[1]).get('type', 'bottom') == 'bottom' or n.endswith('_bed')


def _thin(b):
    """Small things on a floor that nobody has to go around."""
    n = _name(b)
    return n in ('cobweb', 'dandelion', 'poppy', 'oxeye_daisy', 'azure_bluet', 'redstone_wire', 'lever', 'tripwire_hook', 'jigsaw') or \
        n.endswith(('_plate', 'coral_fan', 'candle', 'lichen', 'rail', 'sapling', 'fern', 'grass', 'bush', 'vine')) and not n.startswith('potted')


def _reach(cells, climbing):
    """Cells a player's feet can be in, coming in from outside the structure."""
    lo = [min(p[i] for p in cells) - 1 for i in range(3)]
    hi = [max(p[i] for p in cells) + 1 for i in range(3)]
    hi[1] += 3
    get = lambda x, y, z: cells.get((x, y, z)) or (('air', ()) if y > 0 else ('dirt', ()))
    body = lambda x, y, z: _open(b := get(x, y, z)) or _thin(b)
    low = lambda x, y, z: _low(get(x, y, z))        # half a block high: feet are in this cell, and it carries
    climb = lambda x, y, z: climbing and _name(get(x, y, z)) in CLIMB
    tall = lambda x, y, z: _name(get(x, y, z)).endswith(('_fence', '_wall', 'iron_bars', '_pane'))
    start = (lo[0], 1, lo[2])
    seen, todo = {start}, [start]
    while todo:
        x, y, z = todo.pop()
        nxt = [(x, y - 1, z)] if not low(x, y, z) and (body(x, y - 1, z) or low(x, y - 1, z)) else []
        if climb(x, y, z) or climb(x, y - 1, z): nxt += [(x, y + 1, z), (x, y - 1, z)]
        ground = not body(x, y - 1, z) or climb(x, y, z) or low(x, y, z)
        for dx, dz in SIDES.values():
            if ground or not body(x + dx, y - 1, z + dz): nxt.append((x + dx, y, z + dz))
            if ground and body(x, y + 2, z) and not body(x + dx, y, z + dz) and not tall(x + dx, y, z + dz): nxt.append((x + dx, y + 1, z + dz))
        for p in nxt:
            if p not in seen and all(lo[i] <= p[i] <= hi[i] for i in range(3)) and (body(*p) or low(*p)) and body(p[0], p[1] + 1, p[2]):
                seen.add(p); todo.append(p)
    return seen


def damage(step):
    """Marks a damage step (a method or function whose first argument is the design): records the cells it opened."""
    @functools.wraps(step)
    def run(g, *a, **k):
        solid = [p for p, b in g.cells.items() if not _open(b)]
        out = step(g, *a, **k)
        if not hasattr(g, 'lost'): g.lost = set()
        g.lost.update(p for p in solid if p not in g.cells or _open(g.cells[p]))
        if step.__name__ == 'collapse': g.collapsed = True
        return out
    return run


def wrecked(cells, lost, p):
    """Did damage take at least half of what closed this spot in: the roof over the 3x3 around it and the four walls?"""
    x, y, z = p
    solid = lambda q: q in cells and not _open(cells[q])
    stands = gone = 0
    lines = [[(x + i, y + k, z + j) for k in range(2, 8)] for i in (-1, 0, 1) for j in (-1, 0, 1)]
    lines += [[(x + dx * d, y + 1, z + dz * d) for d in range(1, 6)] for dx, dz in SIDES.values()]
    for line in lines:
        if any(solid(q) for q in line): stands += 1
        elif any(q in lost for q in line): gone += 1
    return gone > 0 and gone >= stands


def platforms(cells):
    """Each perch as the list of its floor cells, the highest first."""
    if not any(_name(b) in CLIMB for b in cells.values()): return []
    floor = lambda p: (b := cells.get((p[0], p[1] - 1, p[2]))) and not _open(b)
    left = {p for p in _reach(cells, True) - _reach(cells, False) if p[1] >= HIGH and _open(cells.get(p, ('air', ()))) and floor(p) and _name(cells.get(p, ('air', ()))) not in CLIMB}
    out = []
    while left:
        group = [left.pop()]
        for x, y, z in group:
            for dx, dz in SIDES.values():
                for dy in (-1, 0, 1):
                    n = (x + dx, y + dy, z + dz)
                    if n in left: left.remove(n); group.append(n)
        if len(group) >= 3: out.append(sorted(group))
    return sorted(out, key=lambda g: (-max(p[1] for p in g), -len(g), g[0]))


def _free(cells, group, rng, avoid=()):
    """(cell, facing) for a new container: on a full block, against something if possible, away from the ladder."""
    flat = lambda p: _name(cells.get((p[0], p[1] - 1, p[2]), ('air', ()))).endswith(('_slab', '_stairs', '_fence', '_wall', 'bars', 'glass_pane'))
    ladders = [p for p, b in cells.items() if _name(b) in CLIMB]
    here, out = set(group), []
    for p in group:
        x, y, z = p
        if (p[0], p[2]) in avoid or _name(cells.get(p, ('air', ()))) != 'air' or flat(p) or any(abs(x - a) + abs(z - c) <= 1 and abs(y - b) <= 1 for a, b, c in ladders):
            continue
        for f, (dx, dz) in SIDES.items():
            if (x + dx, y, z + dz) not in here: continue
            backed = (b := cells.get((x - dx, y, z - dz))) is not None and not _open(b)
            far = min(abs(x - a) + abs(z - c) for a, b, c in ladders)
            out.append(((backed, min(far, 4), rng.random()), p, f))
    return max(out)[1:] if out else None


def stock(cells, place, drop, seed, lost=(), avoid=()):
    """cells: the design's blocks {position: (id, properties)}. place(position, container name, facing) writes one.
    Returns [(position, name)] of what it placed; name None for a perch that kept its own ordinary loot."""
    done = []
    for group in platforms(cells)[:MOST]:
        top = group[0]
        rng = random.Random(f'perch {seed} {top}')
        near = {(x + a, y + d, z + b) for x, y, z in group for d in (0, 1) for a, b in ((0, 0), *SIDES.values())}       # a container is no floor
        here = [p for p in loot(cells) if p in near]
        armed = rng.random() < CHANCE and not wrecked(cells, lost, top)
        name = rng.choice(['ammo_box', 'ammo_box', 'rifle_case']) if armed else ORDINARY
        if here:
            if not armed: continue
            here.sort(key=lambda q: -loot(cells)[q])
            p, f, name = here[0], 'south', 'ammo_box'
            f = next((s for s, (dx, dz) in SIDES.items() if (p[0] + dx, p[1], p[2] + dz) in group), f)
            props = dict(cells[p][1])
            if 'part' in props:
                dx, dz = SIDES[list(SIDES)[(list(SIDES).index(props['facing']) + 3) % 4]]
                drop((p[0] + dx, p[1], p[2] + dz))
        else:
            spot = _free(cells, group, rng, avoid)
            if not spot: continue
            p, f = spot
            if name in TWO_LONG:                    # two blocks long: the right half needs the same floor
                dx, dz = SIDES[list(SIDES)[(list(SIDES).index(f) + 3) % 4]]
                q = (p[0] + dx, p[1], p[2] + dz)
                if q not in group or _name(cells.get(q, ('air', ()))) != 'air': name = 'ammo_box'
        place(p, name, f)
        done.append((p, name))
    return done


def demote(cells, lost, place, drop, seed, keep=()):
    """In wrecked rooms, gun and military containers turn ordinary; one in four is gone. Returns (changed, dropped)."""
    changed, dropped = [], []
    for p, value in sorted(loot(cells).items()):
        if value != 2 or p in keep or not wrecked(cells, lost, p): continue
        name, props = _name(cells[p]), dict(cells[p][1])
        if 'part' in props:                         # take the right half with it
            dx, dz = SIDES[list(SIDES)[(list(SIDES).index(props['facing']) + 3) % 4]]
            drop((p[0] + dx, p[1], p[2] + dz))
        if random.Random(f'wreck {seed} {p}').random() < .25:
            drop(p); dropped.append(p)
        else:
            place(p, 'supply_crate:utility' if name == 'supply_crate' else ORDINARY, props.get('facing', 'south'))
            changed.append(p)
    return changed, dropped


def apply(g, place, drop, seed):
    """Both rules on a finished design, before the guards are posted."""
    lost = getattr(g, 'lost', set())
    # no prizes up high in a house's attic, or in a building that came down
    g.perched = [] if getattr(g, 'home', False) or getattr(g, 'collapsed', False) else stock(g.cells, place, drop, seed, lost, {(p[0], p[2]) for r in getattr(g, 'routes', ()) for p in r})
    g.demoted, g.dropped = demote(g.cells, lost, place, drop, seed, getattr(g, 'prizes', ()))


def block(name, facing):
    """(id, properties) of the block place() should write; both halves for two-long containers come from halves()."""
    if name.startswith('supply_crate:'): return 'alekseyshordes:supply_crate', {'kind': name.split(':')[1]}
    return 'alekseyshordes:' + name, dict(facing=facing, looted='false')


def halves(p, name, facing):
    """[(position, id, properties)] to set for one container."""
    i, props = block(name, facing)
    if name not in TWO_LONG: return [(p, i, props)]
    dx, dz = SIDES[list(SIDES)[(list(SIDES).index(facing) + 3) % 4]]
    return [(p, i, dict(props, part='left')), ((p[0] + dx, p[1], p[2] + dz), i, dict(props, part='right'))]
