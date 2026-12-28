"""Random loot spots. Shared by every kit of the horde pack (landmarks, towns, cities, builder); runs when a template is
written, so a design does nothing for it.

A design places its few key crates as always. Here every crate becomes one of many spots where loot can stand, and the
game (loot/LootSpots.java) picks the filled ones when the building first loads, differently for every copy.

How many are filled follows the walkable floor a player can get to, all floors added up: one container per INDOOR cells
under a roof (half as many beyond BIG) and one per OUTDOOR cells in the open; g.loot_share scales the first. The design's own crates are the key boxes and keep their loot. The
rest are scraps: ordinary containers with a little stackable stuff (pools scraps_*). SPARE spots exist per container.

Fixed, never rolled: prizes at the end of a jump or puzzle. A high perch always holds something, see perches.py.
"""
import random
import access
import perches
from guards import CONTAINERS, VALUE, loot
from nbtw import Int, IntList
from perches import SIDES, TWO_LONG, _name, _open

INDOOR, OUTDOOR, SPARE = 40, 400, 2
TOWER = 130     # indoor cells per container in a skyscraper: few boxes, each worth opening
BIG = 2000      # indoor cells beyond this count half: the big towers have enough at that
AIR = ('minecraft:air', ())
MARKER = ('alekseyshordes:loot_spot', (('facing', 'north'),))
# ordinary containers by kind of place; g.place picks one, g.home (houses) and the default are 'home' and 'work'
SCRAPS = {
    'home': ['dresser', 'kitchen_cabinet', 'trash_pile', 'dresser', 'fridge', 'medicine_cabinet', 'kitchen_cabinet', 'trash_pile'],
    'office': ['filing_cabinet', 'filing_cabinet', 'trash_pile', 'filing_cabinet', 'cooler', 'dresser', 'trash_pile', 'tool_chest'],
    'work': ['tool_chest', 'trash_pile', 'filing_cabinet', 'cooler', 'trash_pile', 'dresser'],
    'clinic': ['medicine_cabinet', 'filing_cabinet', 'trash_pile', 'medicine_cabinet', 'dresser', 'filing_cabinet'],
}
CLINICS = ('hospital', 'clinic', 'pharmacy', 'vet')
# the other boxes of a skyscraper: whole containers, not scraps, and better the higher they stand (LootSpots.java)
TOWER_BOXES = {
    'home': ['dresser', 'kitchen_cabinet', 'duffel_bag', 'medicine_cabinet', 'fridge', 'tool_chest'],
    'office': ['filing_cabinet', 'tool_chest', 'duffel_bag', 'cooler', 'medical_chest', 'parts_crate'],
}
# gun boxes that become a plain ammo box in a building with a climb or a puzzle: the best box is at the end of that
GOOD_GUNS = ('weapons', 'military_crate', 'gun_safe', 'rifle_case', 'ordnance_crate')
_NOT_FLAT = ('stairs', 'fence', 'wall', 'pane', 'bars', 'door', 'gate', 'leaves', 'farmland', 'path', 'bed', 'chest', 'campfire', 'cauldron', 'hopper', 'composter',
             'lantern', 'chain', 'rod', 'pot', 'head', 'skull', 'anvil', 'candle', 'water', 'lava', 'grindstone', 'stonecutter', 'lectern', 'brewing_stand', 'bell', 'cactus',
             'cake', 'glass', 'detector', 'conduit', 'snow', 'magma_block', 'enchanting_table', 'log', 'jigsaw',
             # litter lying on a floor: a box on top of it would float
             'plate', 'fan', 'coral', 'bush', 'flower', 'daisy', 'bluet', 'dandelion', 'poppy', 'tulip', 'short_grass', 'tall_grass', 'fern', 'mushroom',
             'sapling', 'dripstone', 'hook', 'wire')


def _flat(b):
    """A full top face to stand a box on."""
    n = _name(b)
    if n in CONTAINERS or b[0].startswith('alekseyshordes:') or _open(b): return False
    if n.endswith('_slab'): return dict(b[1]).get('type') in ('top', 'double')
    return not any(n.endswith(s) or n.endswith(s + 's') for s in _NOT_FLAT)


def _way(b):
    n = _name(b)
    return n.endswith(('stairs', 'door', 'fence_gate')) or n in perches.CLIMB


def _ring_ok(free, x, y, z):
    """Does the floor around this cell stay in one piece when a box stands on it?"""
    ring = [(1, 0), (1, 1), (0, 1), (-1, 1), (-1, 0), (-1, -1), (0, -1), (1, -1)]
    on = [(x + a, y, z + b) in free for a, b in ring]
    parts = sum(on[i] and not on[i - 1] and (i % 2 == 0 or on[(i + 1) % 8]) for i in range(8))
    return parts <= 1 or all(on)


def floor(cells, seals=()):
    """({cell under a roof}, {cell in the open}): the floor a player can get to, breaking locked doors if need be."""
    opened = {p: AIR if _name(b).endswith('door') or p in seals else b for p, b in cells.items()}
    reach = perches._reach(opened, True)
    top = {}
    for (x, y, z), b in cells.items():
        if not _open(b) and not _name(b).endswith(('leaves', '_log')): top[(x, z)] = max(top.get((x, z), -99), y)
    get = lambda p: cells.get(p) or (AIR if p[1] > 0 else ('minecraft:dirt', ()))
    inside, outside = set(), set()
    for p in reach:
        x, y, z = p
        if (x, z) in top and not _open(get((x, y - 1, z))): (inside if top[(x, z)] > y + 1 else outside).add(p)
    return inside, outside


def plan(g):
    """(spots {position: kind letter}, fills [container or crate kind], report). Kinds: LootSpots.java."""
    cells = g.cells
    if any(b[0] == MARKER[0] for b in cells.values()): return {}, [], {}
    seed = getattr(g, 'name', None) or g.seed
    rng = random.Random(f'spots {seed} {len(cells)}')
    lost, prizes, beds = getattr(g, 'lost', set()), set(getattr(g, 'prizes', ())), getattr(g, 'beds', set())
    perched = {tuple(p) for p, _ in getattr(g, 'perched', None) or ()}
    seals = getattr(g, 'seals', None) or {}
    inside, outside = floor(cells, seals)
    blocked = access.rooms(access.levels(cells, seals), inside)       # rooms a player has to break into: each holds something good
    get = lambda p: cells.get(p) or (AIR if p[1] > 0 else ('minecraft:dirt', ()))

    def letter(p):
        k = 't' if p in beds else 'r' if any(not _open(b := get((p[0], y, p[2]))) and not _name(b).endswith('leaves') for y in range(p[1] + 2, p[1] + 21)) else 'o'
        if k == 'r' and top(p): k = 's'
        return k.upper() if perches.wrecked(cells, lost, p) else k

    def top(p):
        """On a table or shelf: at least three sides of the block below are open floor."""
        x, y, z = p
        return sum((x + a, y - 1, z + b) in inside for a, b in SIDES.values()) >= 2 and _open(get((x, y + 1, z)))

    spots, fills = {}, []
    for p in sorted(loot(cells)):
        if p in prizes: continue
        if p in perched: spots[p] = 'h'; continue
        spots[p] = letter(p)
        name, props = _name(cells[p]), dict(cells[p][1])
        fills.append(props['kind'] if name == 'supply_crate' else name)
    shut = {p for _, room in blocked for p in room}
    for p in [p for p in spots if p in shut and spots[p] != 'h']: del spots[p]        # its key box moves to the open part
    keys = len(spots)
    if not keys and not blocked and not beds and not getattr(g, 'rooms', None): return {}, [], {}     # roads, wrecks, rubble

    # ---- where else a box could stand
    routes = {(x + a, z + b) for r in getattr(g, 'routes', ()) for x, _, z in r for a in range(-2, 3) for b in range(-2, 3)}
    asleep = {(int(e[0][0]), int(e[0][1]), int(e[0][2])) if isinstance(e[0], tuple) else (int(e[0] // 1), int(e[1] // 1), int(e[2] // 1)) for e in g.ents}
    inside = inside - shut
    walk = inside | outside | shut
    height = max(y for _, y, _ in cells)
    far = lambda p: all(abs(p[0] - q[0]) + abs(p[1] - q[1]) + abs(p[2] - q[2]) > 5 for q in prizes)

    def fits(p):
        x, y, z = p
        if y > height or _name(get(p)) not in (('air',) if p in inside or p in beds else ('air', 'short_grass', 'fern', 'dead_bush')) or not _open(get((x, y + 1, z))) or not _flat(get((x, y - 1, z))) or p in asleep or (x, z) in routes: return False
        if not far(p): return False
        around = [get((x + a, y + d, z + b)) for a, b in SIDES.values() for d in (-1, 0)]
        if any(_way(b) for b in around): return False
        return True
    found = {'r': [], 'o': [], 's': [], 't': [], 'open': []}
    for p in sorted(walk | set(beds)):
        if p in shut or not fits(p): continue
        x, y, z = p
        sides = [_open(get((x + a, y, z + b))) for a, b in SIDES.values()]
        if p in beds: found['t'].append(p); continue
        if top(p): found['s'].append(p); continue
        if not any(not s and _name(get((x + a, y, z + b))) not in CONTAINERS for s, (a, b) in zip(sides, SIDES.values())):
            if p in outside: found['open'].append(p)
            continue
        if not any((x + a, y, z + b) in walk for a, b in SIDES.values()) or not _ring_ok(walk, x, y, z): continue
        found['r' if p in inside else 'o'].append(p)

    sure = set()
    best = bare = 0
    for level, room in sorted(blocked, key=lambda r: (-r[0], -len(r[1]), r[1])):
        best += level == access.TOOL
        kind = access.LETTER[level if best <= access.BEST else access.PUNCH]
        near = lambda p: sum(not _open(get((p[0] + a, p[1], p[2] + b))) for a, b in SIDES.values())       # against a wall
        can = sorted((p for p in room if fits(p) and _ring_ok(walk, *p)), key=lambda p: (-min(near(p), 2), rng.random())) or [p for p in room if fits(p)]
        for p in can:
            if sum(q in sure for q in room) >= max(access.boxes(len(room)), getattr(g, 'stash', 0)): break
            if any(abs(p[0] - q[0]) + abs(p[2] - q[2]) < 2 and abs(p[1] - q[1]) < 2 for q in sure): continue
            spots[p] = kind; sure.add(p)
        bare += not any(p in sure for p in room) and any(abs(p[0] - q[0]) + abs(p[2] - q[2]) <= 1 and p[1] == q[1] for p in room for q in seals)
    # ---- how many
    tower = getattr(g, 'tower', False)
    want = {'in': round((min(len(inside), BIG) + max(0, len(inside) - BIG) / 2) * getattr(g, 'loot_share', 1) / (TOWER if tower else INDOOR)), 'out': round(len(outside) / OUTDOOR)}
    if not tower and (prizes or perched):
        fills = ['ammo_box' if f in GOOD_GUNS else f for f in fills]
    have_out = sum(k in 'oO' for k in spots.values())
    scraps_in = max(0, want['in'] - (keys - have_out)) if found['r'] or found['s'] else 0
    scraps_out = max(0, want['out'] - have_out)
    kinds = SCRAPS[getattr(g, 'place_kind', None) or ('home' if getattr(g, 'home', False) else 'clinic' if any(c in str(seed) for c in CLINICS) else 'work')]
    if tower: kinds = TOWER_BOXES['home' if getattr(g, 'place_kind', None) == 'home' else 'office']

    def add(pool, n, least=2):
        """Spreads n more spots over the pool, away from each other. Returns how many found room."""
        gap = lambda p, q: abs(p[0] - q[0]) + abs(p[2] - q[2]) + 3 * abs(p[1] - q[1])
        dist = {p: min([12] + [gap(p, q) for q in spots]) + rng.random() * 6 for p in pool if p not in spots}
        done = 0
        while done < n and dist:
            p = max(dist, key=lambda q: (dist[q], q))
            del dist[p]
            if any(abs(p[0] - q[0]) + abs(p[2] - q[2]) < least and abs(p[1] - q[1]) < 2 for q in spots): continue
            spots[p] = letter(p) if p in beds or p in inside else 'o'
            done += 1
            for q in dist: dist[q] = min(dist[q], gap(p, q) + rng.random() * 6)
        return done
    scraps_in = min(scraps_in, len(found['r']) + len(found['s']))
    n_in, n_out = (keys - have_out + scraps_in) * SPARE - (keys - have_out), (have_out + scraps_out) * SPARE - have_out
    got = add(found['t'], min(8, 3 * len(_groups(beds)))) if found['t'] else 0
    s = add(found['s'], max(0, n_in - got) // 4)
    r = add(found['r'], max(0, n_in - got - s))
    if r < n_in - got - s: s += add(found['s'], n_in - got - s - r)
    n_out += max(0, n_in - got - s - r)
    o = add(found['o'], n_out)
    if o < n_out: add(found['open'], n_out - o)     # a lawn or a street: nothing to lean on
    # never more than half of the spots, so that there is something to roll
    room = max(0, (len(spots) - len((perched | sure) & set(spots))) * 2 // 3 - len(fills))
    n = min(room, scraps_in + scraps_out)
    names = [kinds[i % len(kinds)] for i in range(n)]
    return spots, fills + [('+' if tower else '-') + k for k in names], dict(area=len(inside), open=len(outside), key=keys, scraps=n, spots=len(spots), blocked=len(blocked), sure=len(sure), bare=bare, truck=sum(k in 'tT' for k in spots.values()))


def _groups(cells):
    """Connected groups of cells: one per truck."""
    left, out = set(cells), []
    while left:
        group = [left.pop()]
        for x, y, z in group:
            for a, b in SIDES.values():
                if (x + a, y, z + b) in left: left.remove((x + a, y, z + b)); group.append((x + a, y, z + b))
        out.append(group)
    return out


def clear_doors(g):
    """Nothing stands right in front of or behind a door: no box, and no slab or other thing on the floor."""
    for p, b in list(g.cells.items()):
        if not _name(b).endswith('_door') or dict(b[1]).get('half') != 'lower': continue
        dx, dz = SIDES[dict(b[1])['facing']]
        for s in (1, -1):
            for h in (0, 1):
                q = (p[0] + dx * s, p[1] + h, p[2] + dz * s)
                o = g.cells.get(q)
                if not o: continue
                n, props = _name(o), dict(o[1])
                under = g.cells.get((q[0], q[1] - 1, q[2]))
                box = n in CONTAINERS
                litter = (n.endswith('_slab') and props.get('type') == 'bottom' or n.endswith(('_skull', '_head')) or n in ('barrel', 'crafting_table', 'composter', 'cauldron')) and not (under and _open(under))
                if not box and not litter: continue
                if box and 'part' in props:     # both halves go
                    ex, ez = SIDES[list(SIDES)[(list(SIDES).index(props['facing']) + (1 if props['part'] == 'left' else 3)) % 4]]
                    other = (q[0] - ex, q[1], q[2] - ez)
                    g.cells[other] = AIR; g.bent.pop(other, None)
                g.cells[q] = AIR; g.bent.pop(q, None)


def mark(g, origin, size):
    """(cells, block entity data) with every spot written as a marker. origin = the template's lowest corner."""
    clear_doors(g)
    spots, fills, g.loot_report = plan(g)
    if g.loot_report.get('bare'): raise ValueError(f"{g.loot_report['bare']} blocked room(s) without a free place for a box: open them or clear the floor")
    cells, bent = dict(g.cells), dict(g.bent)
    if not spots: return cells, bent
    order = sorted(spots)
    count = {}
    for f in fills: count[f] = count.get(f, 0) + 1
    shared = dict(kinds=''.join(spots[p] for p in order), fills=','.join(f'{f}*{n}' for f, n in sorted(count.items())), size=IntList(size),
                  top=Int(max(p[1] for p in order) - origin[1]))
    for i, p in enumerate(order):
        name, props = _name(cells.get(p, AIR)), dict(cells.get(p, AIR)[1])
        if name in TWO_LONG and 'part' in props:
            dx, dz = SIDES[list(SIDES)[(list(SIDES).index(props['facing']) + 3) % 4]]
            cells[(p[0] + dx, p[1], p[2] + dz)] = AIR; bent.pop((p[0] + dx, p[1], p[2] + dz), None)
        cells[p] = MARKER
        bent[p] = {'id': 'alekseyshordes:loot_spot', 'Spot': {'i': Int(i), 'at': IntList([p[k] - origin[k] for k in range(3)]), **shared}}
    return cells, bent
