"""Puts every building on the fixed map: the city blocks by zone, towns, villages, farms, lone places, army places and the airport.

gen_atlanta.py calls place() after the roads are laid and before the land is made, so the land can be levelled under what stands alone.
Everything is worked out on a grid of single blocks (Free): a building is only placed where nothing else stands and no road runs.
The game picks one template out of a family by the world's seed, so the map is fixed and the condition of each house is not.

turn: where the front of the building looks: 0 south, 1 west, 2 north, 3 east. Result: data/alekseyshordes/atlanta/places.json, read by AtlantaPlaces.java.
python3 tools/worldgen/atlanta/layout.py picture.png x z radius      draws a part of the finished map from above, with the real buildings
"""
import collections, glob, gzip, json, math, os, random, re, struct, sys
import numpy as np
HERE = os.path.dirname(os.path.abspath(__file__)); sys.path.insert(0, HERE)
import picture as plan
DATA = os.path.join(HERE, '..', '..', '..', 'custom-mods', 'alekseyshordes', 'src', 'main', 'resources', 'data', 'alekseyshordes')
STRUCTURES = os.path.normpath(DATA + '/structure') + '/'
CELL, STREET = 64, 11
EDGE = 4300                             # the grid reaches this far from the middle
ROAD_GAP = {'highway': 4, 'country': 3}  # blocks between the pavement and a building


def template_size(path):
    b = gzip.open(path).read(); i = b.index(b'\x09\x00\x04size') + 7
    return struct.unpack('>3i', b[i + 5:i + 17])


def families():
    """name without its condition: ([templates], width, depth) of all buildings; templates of one family share the largest footprint"""
    used = set(re.findall(r'"location": "alekseyshordes:([^"]+)"', ''.join(open(f).read() for f in glob.glob(DATA + '/worldgen/template_pool/**/*.json', recursive=True))))
    out = collections.defaultdict(list)
    for f in sorted(glob.glob(STRUCTURES + '**/*.nbt', recursive=True)):
        n = f[len(STRUCTURES):-4]
        if n in used: out[re.sub(r'_(looted|boarded|burnt|overgrown|collapsed|v1|prepper).*$', '', n)].append((n, *template_size(f)[::2]))
    return {k: ([n for n, *_ in v], max(w for _, w, _ in v), max(d for *_, d in v)) for k, v in out.items()}


FAM = families()
def group(*kinds):
    """(families whose name starts like this, weight) for each kind"""
    out = []
    for k in kinds:
        k, w = k if isinstance(k, tuple) else (k, 1); m = [n for n in FAM if re.fullmatch(k + r'(_\d+|_[abcd])?', n)]
        if not m: raise SystemExit('no building named ' + k)
        out += [(n, w / len(m), k) for n in m]
    return out


HOUSES = ['town/' + h for h in ('colonial', 'ranch', 'bungalow', 'suburban', 'victorian', 'capecod', 'modern')]
ROWS = {    # what stands side by side in each zone
    'downtown': group(('city/glass_core', 3), ('city/deco_core', 3), ('city/hotel_core', 2), ('city/flats_core', 2), 'city/glass_mid', 'city/deco_mid', 'city/bank'),
    'offices': group(('city/glass_mid', 2), ('city/deco_mid', 2), 'city/hotel_mid', 'city/flats_mid', 'city/garage', 'city/bank', ('city/low_office', 2)),
    'shops': group(('town/row_a', 2), ('town/row_b', 2), ('town/row_c', 2), ('town/row_d', 2), 'town/stripmall', 'town/cinema', 'town/bowling', 'town/supermarket', 'town/clinic', 'town/diner', 'town/gas', 'town/motel', ('city/loft_mid', 2), 'city/bank', ('city/corner_walkup', 2)),
    'industry': group(('city/small_warehouse', 3), ('city/scrapyard', 2), ('city/tank_yard', 2), ('town/storage', 2), 'town/autoshop', ('city/loft_mid', 2), 'city/garage'),
    'homes': group(('town/apartments', 3), ('town/brownstones', 3), ('city/corner_walkup', 3), 'city/flats_mid', 'city/loft_mid', 'town/laststand', 'town/library', 'town/clinic', 'town/row_b', 'town/row_d', 'town/firehouse'),
    'suburb': group(*[(h, 3) for h in HOUSES], ('town/cabin', 1), ('town/playground', 1)),
    'town shops': group('town/row_a', 'town/row_b', 'town/row_c', 'town/row_d', 'town/diner', 'town/clinic', 'town/autoshop', 'town/gas', 'town/library', 'town/firehouse', 'town/cinema', 'town/stripmall', 'town/motel', 'town/brownstones', 'town/storage'),
    'town homes': group(*[(h, 3) for h in HOUSES], ('town/cabin', 2), ('town/trailer', 2), 'town/laststand', 'town/playground', 'town/vacant'),
    'scraps': group('town/vacant', 'town/playground', ('town/pocket', 2)), 'yard scraps': group('town/vacant', ('town/pocket', 3), ('town/prop_pile', 2)),
    'village': group(('town/cabin', 4), ('town/trailer', 2), ('town/ranch', 3), ('town/bungalow', 3), ('town/capecod', 2), ('town/colonial', 2), 'town/gas', 'town/diner', 'town/autoshop', 'town/vacant'),
}
BLOCKS = {  # what fills a whole block, and how many of a zone's blocks it takes
    'downtown': [('city/headquarters', .06), ('city/fallen', .05), ('city/park', .03)], 'offices': [('city/park', .05), ('city/headquarters', .012), ('city/fallen', .03)],
    'homes': [('city/park', .05)], 'shops': [('city/park', .03)], 'industry': [('city/factory', .2), ('city/truck_depot', .16)]}
# landmarks in a city: (name, zone, cells east, cells south, one for every so many blocks of the city)
BIG = [('power_plant', 'industry', 2, 2, 900), ('hospital', 'homes', 2, 2, 450), ('warehouse', 'industry', 2, 2, 250), ('train_wreck', 'industry', 2, 1, 500), ('school', 'homes', 2, 2, 500), ('school', 'suburb', 2, 2, 500),
       ('supermarket', 'shops', 2, 2, 400), ('supermarket', 'suburb', 2, 2, 600), ('police_station', 'homes', 2, 1, 400), ('carnival', 'suburb', 2, 2, 900), ('checkpoint', 'offices', 2, 1, 600), ('field_hospital', 'suburb', 2, 2, 700),
       ('fire_station', 'homes', 1, 1, 300), ('church', 'suburb', 1, 1, 220), ('church', 'homes', 1, 1, 400), ('gas_station', 'shops', 1, 1, 250), ('gas_station', 'suburb', 1, 1, 300), ('motel', 'shops', 1, 1, 400), ('diner', 'suburb', 1, 1, 250),
       ('water_tower', 'industry', 1, 1, 400), ('radio_tower', 'suburb', 1, 1, 900), ('helicopter', 'offices', 1, 1, 700)]
YARD = {'downtown': 'yard_core', 'offices': 'yard_mid', 'shops': 'yard_mid', 'industry': 'yard_mid'}      # paving between the buildings; elsewhere grass
# places that make sense alone: in the woods, and beside a road
WOODS = [('town/cabin', 12), ('landmark/survivor_camp', 4), ('landmark/helicopter', 1), ('landmark/radio_tower', 1), ('landmark/bunker', 2), ('military/tent_camp', 1)]
ROADSIDE = [('town/cabin', 5), ('town/trailer', 3), ('town/ranch', 2), ('town/bungalow', 2), ('landmark/gas_station', 2), ('landmark/diner', 2), ('landmark/motel', 1), ('landmark/church', 2), ('town/gas', 2), ('town/autoshop', 1), ('landmark/water_tower', 1), ('town/storage', 1)]


class Free:
    """What stands on every block: 0 nothing, 1 kept free of buildings (roads), 2 a building"""
    def __init__(s, roads):
        s.grid = np.zeros((2 * EDGE, 2 * EDGE), np.uint8)
        s.pave = np.zeros((2 * EDGE, 2 * EDGE), bool)          # the pavement itself
        for r in roads:
            half = {'highway': 11.5, 'country': 4.5}[r['kind']]
            for (x0, z0), (x1, z1) in zip(r['line'], r['line'][1:]):
                for t in (0, .25, .5, .75):
                    x, z = x0 + (x1 - x0) * t + EDGE, z0 + (z1 - z0) * t + EDGE; far = half + ROAD_GAP[r['kind']]; n = int(far) + 1; i, j = int(x), int(z)
                    if not (n < i < 2 * EDGE - n - 1 and n < j < 2 * EDGE - n - 1): continue
                    gx, gz = np.ogrid[i - n:i + n + 1, j - n:j + n + 1]; d = (gx + .5 - x) ** 2 + (gz + .5 - z) ** 2; w = np.s_[i - n:i + n + 1, j - n:j + n + 1]
                    s.grid[w] |= d < far ** 2; s.pave[w] |= d < half ** 2
    def at(s, x, z, w, d): return s.grid[x + EDGE:x + w + EDGE, z + EDGE:z + d + EDGE]
    def ok(s, x, z, w, d): return not s.at(x, z, w, d).any()
    def keep(s, x, z, w, d): s.at(x, z, w, d)[:] |= 1
    def road(s, x, z, w, d): return s.pave[x + EDGE:x + w + EDGE, z + EDGE:z + d + EDGE].any()


class Map:
    def __init__(s, roads):
        s.free = Free(roads); s.roads = roads; s.r = random.Random(77); s.builds = []; s.streets = []; s.areas = []; s.pads = []; s.done = collections.Counter(); s.missing = []
    # ---- one building
    def put(s, fam, x, z, turn, structure, pad=False):
        """Puts a building with its lowest corner at x, z. False if something is in the way."""
        w, d = s.size(fam, turn)
        if not s.free.ok(x, z, w, d): return False
        s.free.at(x, z, w, d)[:] = 2; s.builds.append((fam, structure, x, z, turn)); s.done[fam] += 1
        if pad: s.pads.append((x + w / 2, z + d / 2, w / 2 + 3, d / 2 + 3))
        return True
    def size(s, fam, turn): _, w, d = FAM[fam]; return (d, w) if turn % 2 else (w, d)
    def middle(s, fam, x, z, turn, structure, pad=False): w, d = s.size(fam, turn); return s.put(fam, round(x - w / 2), round(z - d / 2), turn, structure, pad)
    def landmark(s, fam): return fam if fam.startswith('military') else fam.replace('/', '_') if fam.startswith('landmark') else None
    def street(s, tile, x0, z0, x1, z1): s.streets.append((tile, x0, z0, x1, z1)); s.free.keep(x0, z0, x1 - x0, z1 - z0)
    def nearby(s, fam, x, z, structure, reach, turns=(0, 1, 2, 3), pad=False):
        """The free spot closest to x, z"""
        for q in range(0, reach, 4):
            for t in range(max(1, q // 2)):
                a = 2 * math.pi * t / max(1, q // 2)
                for turn in turns:
                    if s.middle(fam, x + q * math.cos(a), z + q * math.sin(a), turn, structure, pad): return True
        s.missing.append((fam, round(x), round(z))); return False
    # ---- a block with buildings along its streets
    def rows(s, x0, z0, x1, z1, zone, structure, sides=(2, 0, 3, 1), share=1., tries=24):
        """Buildings side by side along the given sides of a lot, each with its front to the street; of some tries the one that leaves least empty"""
        r = s.r; W, D = x1 - x0, z1 - z0; seen = collections.deque(maxlen=3); kinds = ROWS[zone]; weights = [k[1] for k in kinds]
        for side in sides:
            length, deep = (W, D) if side in (0, 2) else (D, W); best = (0, [])
            for _ in range(tries):
                at, row, last = 0, [], set(seen)
                while at + 9 <= length:
                    fam, _, kind = r.choices(kinds, weights)[0]; _, a, b = FAM[fam]
                    if kind in last and r.random() < .9 and not kind.startswith('city/') : at += r.random() < .3; continue
                    if b > deep or at + a > length: at += 1; continue
                    x, z, w, d = {2: (at, 0, a, b), 0: (at, D - b, a, b), 1: (0, at, b, a), 3: (W - b, at, b, a)}[side]
                    if s.free.ok(x0 + x, z0 + z, w, d): row.append((fam, x, z, a)); at += a; last = {kind} | set(list(last)[-2:])
                    else: at += 2
                full = sum(q[3] for q in row)
                if full > best[0]: best = full, row
                if full > length - 5: break
            full, row = best; whole = s.free.ok(*{2: (x0, z0, W, 21), 0: (x0, z1 - 21, W, 21), 1: (x0, z0, 21, D), 3: (x1 - 21, z0, 21, D)}[side]); gap = (length - full) // (len(row) + 1) if whole else 0; at = gap
            for fam, x, z, a in row:
                if whole: x, z = (at, z) if side in (0, 2) else (x, at); at += a + gap
                if r.random() < share and s.put(fam, x0 + x, z0 + z, side, structure): seen.append(fam)
    # ---- cities
    def city(s, name, cells):
        r = s.r; cx, cz, _ = plan.CITY[name]; zone = {(i, j): z for i, j, z in cells}; used = set(); total = len(zone); big = name == 'Atlanta'
        X, Z = (lambda i: cx + i * CELL - 32), (lambda j: cz + j * CELL - 32)
        merged = []; order = sorted(zone, key=lambda c: r.random())
        lot = lambda i, j, w, h: (X(i) + STREET, Z(j) + STREET, X(i + w), Z(j + h))
        if big:                         # the tower of the Gravewarden, as close to the middle as the highways allow
            w, d = FAM['den_skyscraper'][1:]; q = min(((x + w / 2) ** 2 + (z + d / 2) ** 2, x, z) for x in range(-200, 130) for z in range(-200, 130) if s.free.ok(x - 1, z - 1, w + 2, d + 2))
            s.put('den_skyscraper', q[1], q[2], 0, 'den_skyscraper')
        army = plan.ARMY[name]; f = army.get('F')
        if f:                           # the forward base: four blocks behind one fence
            cs = [(f[0] + a, f[1] + b) for a in (0, 1) for b in (0, 1)]; used |= set(cs); x0, z0, x1, z1 = lot(*f, 2, 2); merged.append((f, 2, 2)); fob = 'military/city_fob'
            s.middle(fob, (x0 + x1) / 2, z0 + 30, 2, fob)
            for k, (fam, x, z) in enumerate((('military/command_post', x0 + 25, z1 - 25), ('military/tent_camp', x1 - 16, z1 - 16), ('military/tent_camp', x1 - 45, z1 - 16), ('landmark/helicopter', x1 - 28, z1 - 45), ('military/tent_camp', x0 + 14, z0 + 16), ('military/tent_camp', x1 - 14, z0 + 16))): s.nearby(fam, x, z, s.landmark(fam), 24)
        for key, fam in (('O', 'military/street_outpost'), ('C', 'military/command_post')):
            for i, j in army[key]:
                used.add((i, j)); x0, z0, x1, z1 = lot(i, j, 1, 1); s.nearby(fam, (x0 + x1) / 2, (z0 + z1) / 2, fam, 90)
        for mark, want, w, h, every in BIG:
            fam = 'landmark/' + mark; n = max(1 if every <= 500 or name == 'Marietta' and every == 700 else 0, round(total / every)); spots = []
            for loose in (0, 1, 2):
                for i, j in order:
                    if n <= 0: break
                    for a, b in {(w, h), (h, w)}:
                        cs = [(i + p, j + q) for p in range(a) for q in range(b)]
                        if any(c not in zone or c in used for c in cs) or sum(zone[c] != want for c in cs) > loose or any(zone[c] == 'downtown' for c in cs) or any(math.dist((i, j), o) < 7 for o in spots): continue
                        x0, z0, x1, z1 = lot(i, j, a, b)
                        turn = next((t for t in (0, 3, 2, 1) if s.size(fam, t)[0] <= x1 - x0 and s.size(fam, t)[1] <= z1 - z0), None)
                        if turn is None: continue
                        p, q = s.size(fam, turn)
                        if s.put(fam, *{0: (x0 + (x1 - x0 - p) // 2, z1 - q), 2: (x0 + (x1 - x0 - p) // 2, z0), 1: (x0, z0 + (z1 - z0 - q) // 2), 3: (x1 - p, z0 + (z1 - z0 - q) // 2)}[turn], turn, s.landmark(fam)):
                            used |= set(cs); merged.append(((i, j), a, b)); spots.append((i, j)); n -= 1; s.rows(x0, z0, x1, z1, want if want != 'offices' else 'shops', 'atlanta/' + want); break
            if n > 0: s.missing.append((name, mark, n))
        for z, kinds in BLOCKS.items():
            here = [c for c in order if zone[c] == z and c not in used]
            for fam, share in kinds:
                n = round(len(here) * share + .3)
                fams = [k for k in FAM if re.fullmatch(fam + r'(_\d+)?', k)]
                for c in here:
                    if n and c not in used:
                        x0, z0, x1, z1 = lot(*c, 1, 1); k = r.choice(fams)
                        if s.middle(k, (x0 + x1) / 2, (z0 + z1) / 2, 0, 'atlanta/' + z): used.add(c); n -= 1
        inner = {}                      # streets swallowed by a landmark's lot
        for (i, j), w, h in merged:
            for a in range(w):
                for b in range(h): inner[i + a, j + b] = (a > 0, b > 0)
        for (i, j), z in sorted(zone.items()):
            x, y = X(i), Z(j); no_west, no_north = inner.get((i, j), (False, False))
            if z == 'park' and (i, j) not in used: used.add((i, j)); s.middle(r.choice(('city/park_1', 'city/park_2')), x + STREET + 26.5, y + STREET + 26.5, 0, 'atlanta/homes')
            s.areas.append((z if z != 'park' else 'homes', x, y, x + CELL, y + CELL, YARD.get(z, '')))
            tile = 'city'
            if not no_west: s.segment(tile, x, y + STREET, x + STREET, y + CELL)
            if not no_north: s.segment(tile, x + STREET, y, x + CELL, y + STREET)
            if not (no_west and no_north): s.segment('cross' if not no_west and not no_north else tile, x, y, x + STREET, y + STREET)
            # the far sides of the outermost blocks have no block of their own
            east, south = (i + 1, j) not in zone, (i, j + 1) not in zone
            if east: s.segment(tile, x + CELL, y + STREET, x + CELL + STREET, y + CELL); s.segment('cross', x + CELL, y, x + CELL + STREET, y + STREET)
            if south: s.segment(tile, x + STREET, y + CELL, x + CELL, y + CELL + STREET); s.segment('cross', x, y + CELL, x + STREET, y + CELL + STREET)
            if (i + 1, j + 1) not in zone: s.segment('cross', x + CELL, y + CELL, x + CELL + STREET, y + CELL + STREET)
        for (i, j), z in sorted(zone.items()):
            if (i, j) in used or z in ('army', 'park'): continue
            box = lot(i, j, 1, 1); cut = not s.free.ok(box[0], box[1], 53, 53); s.rows(*box, z, 'atlanta/' + z)
            if cut:                     # what a highway leaves of a block: smaller things, and cars on the paved ones
                s.rows(*box, {'downtown': 'offices', 'offices': 'shops', 'suburb': 'town homes'}.get(z, 'homes'), 'atlanta/' + z); s.rows(*box, 'yard scraps' if z in YARD else 'scraps', 'atlanta/' + z)
                if z in YARD: s.parking(*box, 'atlanta/' + z)
    def parking(s, x0, z0, x1, z1, structure):
        """Rows of cars where nothing else stands"""
        for z in range(z0 + 2, z1 - 9, 15):
            for x in range(x0 + 2, x1 - 5, 7):
                if s.r.random() < .4: s.put(f'town/prop_car_{s.r.randrange(12)}', x, z, s.r.choice((0, 2)), structure)
    def segment(s, tile, x0, z0, x1, z1):
        """A piece of street, unless a building stands across it or it is there already"""
        if (s.free.at(x0, z0, x1 - x0, z1 - z0) == 2).any() or (tile, x0, z0, x1, z1) in s.known: return
        s.known.add((tile, x0, z0, x1, z1)); s.street(tile, x0, z0, x1, z1)
    known = set()
    # ---- towns and villages
    def town(s, name, cx, cz):
        xs, zs = (-95, 0, 95), (-75, 0, 75); h = STREET // 2; X = (-190, *xs, 190); Z = (-150, *zs, 150)
        s.areas.append(('town', cx - 195, cz - 155, cx + 196, cz + 156, ''))
        check = min(plan.CHECKPOINT, key=lambda p: math.dist(p, (cx, cz)))
        for a in xs:
            for z0, z1 in zip(Z, Z[1:]): s.segment('main' if a == 0 else 'homes', cx + a - h, cz + z0 + (h + 1 if z0 > -150 else 0), cx + a + h + 1, cz + z1 - (h if z1 < 150 else 0))
        for b in zs:
            for x0, x1 in zip(X, X[1:]): s.segment('main' if b == 0 else 'homes', cx + x0 + (h + 1 if x0 > -190 else 0), cz + b - h, cx + x1 - (h if x1 < 190 else 0), cz + b + h + 1)
            for a in xs: s.segment('town_cross', cx + a - h, cz + b - h, cx + a + h + 1, cz + b + h + 1)
        s.nearby('military/town_checkpoint', *check, 'military/town_checkpoint', 80, pad=True)
        for fam, x, z in (('town/townhall', 45, -28), ('town/square', -45, -20), ('landmark/church', 60, 45), ('town/supermarket', -60, 30), ('town/firehouse', 40, 100)): s.nearby(fam, cx + x, cz + z, s.landmark(fam) or 'atlanta/town', 60, (0, 2))
        s.nearby('military/tent_camp', cx + (150 if check[0] < cx else -150), cz + (120 if check[1] < cz else -120), 'military/tent_camp', 60)
        blocks = [(a, b) for a in range(4) for b in range(4)]
        for a, b in sorted(blocks, key=lambda c: abs(c[0] - 1.5) + abs(c[1] - 1.5)):
            x0, x1, z0, z1 = cx + X[a] + (h + 1 if a else 0), cx + X[a + 1] - (h if a < 3 else 0), cz + Z[b] + (h + 1 if b else 0), cz + Z[b + 1] - (h if b < 3 else 0)
            middle = a in (1, 2) and b in (1, 2)
            sides = [q for q, there in ((2, b > 0), (0, b < 3), (3, a < 3), (1, a > 0)) if there]
            for kind in ('town shops', 'town homes', 'scraps') if middle else ('town homes', 'village', 'scraps'): s.rows(x0, z0, x1, z1, kind, 'atlanta/town', sides)
    def village(s, cx, cz):
        """One street across the road that runs through, with houses along both"""
        road, k = min(((r, k) for r in s.roads for k in range(len(r['line']))), key=lambda q: math.dist(q[0]['line'][q[1]], (cx, cz))); line = road['line']
        a, b = line[max(0, k - 5)], line[min(len(line) - 1, k + 5)]; along = abs(b[0] - a[0]) > abs(b[1] - a[1]); h = STREET // 2; L = 92
        s.areas.append(('village', cx - 100, cz - 100, cx + 101, cz + 101, ''))
        if along: s.segment('roadside', cx - h, cz - L, cx + h + 1, cz + L); lots = [((cx - h - 30, cz - L, cx - h, cz + L), 3), ((cx + h + 1, cz - L, cx + h + 31, cz + L), 1)]
        else: s.segment('roadside', cx - L, cz - h, cx + L, cz + h + 1); lots = [((cx - L, cz - h - 30, cx + L, cz - h), 0), ((cx - L, cz + h + 1, cx + L, cz + h + 31), 2)]
        for q, side in lots * 2: s.rows(*q, 'village', 'atlanta/village', (side,))
        for k2 in range(max(0, k - 15), min(len(line) - 1, k + 15), 2):
            for side in (-1, 1):
                if s.r.random() < .8: s.beside(road, k2, side, s.r.choices(ROWS['village'], [q[1] for q in ROWS['village']])[0][0], 'atlanta/village', 12)
    def beside(s, road, k, side, fam, structure, far=20, pad=False):
        """A building at a road, its front to it"""
        (x0, z0), (x1, z1) = road['line'][k], road['line'][min(k + 1, len(road['line']) - 1)]; n = math.hypot(x1 - x0, z1 - z0) or 1; vx, vz = -(z1 - z0) / n * side, (x1 - x0) / n * side
        turn = (1 if vx > 0 else 3) if abs(vx) > abs(vz) else (2 if vz > 0 else 0)          # it looks back at the road
        w, d = s.size(fam, turn)
        for out in range(8, 8 + 30 + far):
            q = out + (abs(vx) * w + abs(vz) * d) / 2 - 12
            if s.middle(fam, x0 + vx * q, z0 + vz * q, turn, structure, pad): return True
        return False
    # ---- outside
    def special(s):
        """The airport, the army base, the prison and the power plant"""
        x, z = plan.AIRPORT; s.areas.append(('airport', x - 340, z - 168, x + 340, z + 168, ''))
        s.nearby('landmark/airliner', x - 195, z - 26, 'landmark_airliner', 40, (0, 2), True)
        for dz in (-104, 88): s.segment('runway', x - 320, z + dz - 20, x + 320, z + dz + 20)
        for dx in (-250, 230): s.segment('taxiway', x + dx - 8, z - 84, x + dx + 8, z + 68)
        s.segment('taxiway', x - 242, z + 34, x + 222, z + 48)
        for fam, dx, dz, turn in (('landmark/supermarket', -20, -30, 0), ('landmark/warehouse', 60, -30, 0), ('landmark/warehouse', 130, -30, 0), ('landmark/warehouse', -100, -30, 0), ('landmark/radio_tower', -160, -30, 0), ('landmark/helicopter', 262, -40, 0),
                                  ('city/tank_yard', 200, -60, 0), ('city/garage', -300, -40, 2), ('city/garage', -300, -10, 0), ('city/low_office', -300, 24, 2), ('town/firehouse', 262, 10, 2), ('town/storage', 200, -20, 2)):
            s.nearby(fam, x + dx, z + dz, s.landmark(fam) or 'atlanta/airport', 60, (turn, (turn + 2) % 4), True)
        x, z = plan.BASE; s.areas.append(('base', x - 124, z - 100, x + 124, z + 100, ''))
        for fam, dx, dz in (('landmark/military_base', 0, 0), ('military/city_fob', -85, -10), ('military/command_post', 85, -20), ('military/tent_camp', -60, 65), ('military/tent_camp', -20, 65), ('military/tent_camp', 20, 65), ('landmark/helicopter', 70, 60), ('military/street_outpost', 0, -75), ('military/tent_camp', 60, -70), ('military/tent_camp', -60, -70)):
            s.nearby(fam, x + dx, z + dz, s.landmark(fam), 70, (0, 1, 2, 3), True)
        for at, first, more in ((plan.PRISON, 'landmark/prison', [('landmark/water_tower', 75, -20), ('town/storage', 75, 30), ('military/tent_camp', -75, 0)]), (plan.PLANT, 'landmark/power_plant', [('city/tank_yard', 70, -20), ('city/small_warehouse', 70, 20), ('town/storage', -75, 0), ('landmark/water_tower', -75, 40)])):
            x, z = at; s.areas.append((first.split('/')[1], x - 110, z - 90, x + 110, z + 90, ''))
            for fam, dx, dz in [(first, 0, 0)] + more: s.nearby(fam, x + dx, z + dz, s.landmark(fam) or 'atlanta/industry', 70, (0, 1, 2, 3), True)
    def farms(s, yards):
        """A house and a barn on every yard"""
        r = s.r; half = 26
        for n, (x, z) in enumerate(yards):
            x, z = round(x), round(z); s.areas.append(('farm', x - half, z - half, x + half, z + half, ''))
            s.pads.append((x, z, 38, 38))
            if n % 5 == 2 and s.nearby('landmark/farmstead', x, z, 'landmark_farmstead', 24): continue
            s.nearby('city/barn_with_silo', x + 13, z - 13, 'atlanta/farm', 40, r.sample(range(4), 4)); s.nearby(r.choice(('town/ranch', 'town/colonial', 'town/victorian', 'town/capecod', 'town/cabin')), x - 13, z + 12, 'atlanta/farm', 40, r.sample(range(4), 4))
    def lone(s, places):
        r = s.r; count = collections.Counter()
        for x, z in places:
            road, k = min(((q, k) for q in s.roads for k in range(0, len(q['line']), 3)), key=lambda q: math.dist(q[0]['line'][q[1]], (x, z))); near = math.dist(road['line'][k], (x, z)) < 60; kinds = ROADSIDE if near else WOODS
            kinds = [(f, w / (1 + 2 * count[f] * (w < 5))) for f, w in kinds]; fam = 'landmark/bunker' if not near and not count['landmark/bunker'] else r.choices([f for f, _ in kinds], [w for _, w in kinds])[0]
            if not near and math.hypot(x, z) > 3600 and not count['landmark/airliner']: fam = 'landmark/airliner'
            count[fam] += 1; structure = s.landmark(fam) or 'atlanta/lone'
            if near:
                l = road['line'][k]; m = road['line'][min(k + 1, len(road['line']) - 1)]; side = 1 if (m[0] - l[0]) * (z - l[1]) - (m[1] - l[1]) * (x - l[0]) > 0 else -1
                if s.beside(road, k, side, fam, structure, 30, True): continue
            s.nearby(fam, x, z, structure, 90, r.sample(range(4), 4), True)
        s.lonely = count
    def roadblocks(s, points):
        """Army posts on the highways, beside the lane that stays free (Wrecks.lane)"""
        for x, z in points:
            i, k = min(((i, k) for i, r in enumerate(s.roads) if r['kind'] == 'highway' for k in range(2, len(r['line']) - 2)), key=lambda q: math.dist(s.roads[q[0]]['line'][q[1]], (x, z))); l = s.roads[i]['line']
            dx, dz = l[k + 1] - l[k]; n = math.hypot(dx, dz); dx, dz = dx / n, dz / n; lane = wreck_lane(i, k * 8); turn = 1 if abs(dx) > abs(dz) else 0; big = -1 if lane > 0 else 1
            for fam, side in (('military/street_roadblock_11', big), ('town/prop_barrier', -big), ('town/prop_truck', -big)):
                w, d = s.size(fam, turn); wide = (abs(dz) * w + abs(dx) * d) / 2; long = (abs(dx) * w + abs(dz) * d) / 2; off = lane + side * (4 + wide); on = 0 if fam != 'town/prop_truck' else 9
                if fam.startswith('town') and abs(off) > 12.5: continue
                px, pz = l[k][0] - dz * off + dx * on, l[k][1] + dx * off + dz * on; x0, z0 = round(px - w / 2), round(pz - d / 2)
                if (s.free.at(x0, z0, w, d) == 2).any(): s.missing.append(('roadblock', x, z)); continue
                s.free.at(x0, z0, w, d)[:] = 2; s.builds.append((fam, 'military/street_roadblock', x0, z0, turn)); s.done[fam] += 1


def java_random(x, z, salt):
    """RoadPainter.random"""
    M = (1 << 64) - 1; h = ((x * 341873128712 + z * 132897987541) ^ salt * 0x9E3779B97F4A7C15) & M
    h = (h ^ h >> 30) * 0xBF58476D1CE4E5B9 & M; h = (h ^ h >> 27) * 0x94D049BB133111EB & M
    return ((h ^ h >> 31) >> 40) / (1 << 24)


def wreck_lane(index, along):
    """Wrecks.lane for a highway"""
    t = along / 110; k = int(t); f = t - k; a, b = java_random(index, k, 22), java_random(index, k + 1, 22)
    return (a + (b - a) * f * f * (3 - 2 * f) - .5) * 13


def place(got, roads):
    s = Map(roads); s.known = set()
    for x, z in plan.BASES: s.free.keep(x - 110, z - 110, 220, 220)
    for ps in plan.START.values():
        for x, z in ps: s.free.keep(x - 5, z - 5, 10, 10)
    s.roadblocks(got['roadblocks'])
    for n in plan.CITY: s.city(n, got['zones'][n])
    for n, (x, z) in plan.TOWN.items(): s.town(n, x, z)
    for x, z in plan.VILLAGE: s.village(x, z)
    s.special(); s.farms(got['farmhouses']); s.lone(got['lone'])
    return s


def save(s, path):
    fams = sorted({b[0] for b in s.builds}); structures = sorted({b[1] for b in s.builds}); tiles = sorted({t[0] for t in s.streets}); zones = sorted({(a[0], a[5]) for a in s.areas})
    c = lambda o: json.dumps(o, separators=(',', ':')); rows = lambda v: '[\n' + ',\n'.join(','.join(c(o) for o in v[k:k + 12]) for k in range(0, len(v), 12)) + ']'
    with open(path, 'w') as f:
        f.write('{\n"families":' + rows([[*FAM[k][1:], FAM[k][0]] for k in fams]) + ',\n"structures":' + c(structures) + ',\n"tiles":' + c(tiles) + ',\n"zones":' + c(zones)
                + ',\n"builds":' + rows([[fams.index(a), structures.index(b), x, z, t] for a, b, x, z, t in s.builds]) + ',\n"streets":' + rows([[tiles.index(t[0]), *t[1:]] for t in s.streets])
                + ',\n"areas":' + rows([[zones.index((a[0], a[5])), *a[1:5]] for a in s.areas]) + '\n}\n')


def draw(path, x, z, radius):
    """The finished map from above, read back from the files the game reads"""
    from PIL import Image
    sys.path.insert(0, os.path.join(HERE, '..', '..', 'minecraft-builder', 'packs', 'horde')); import preview, functools
    P, M = json.load(open(DATA + '/atlanta/places.json')), json.load(open(DATA + '/atlanta/map.json')); n = 2 * radius; img = np.zeros((n, n, 3), float); img[:] = (98, 140, 62); H = np.zeros((n, n), int)
    def box(x0, z0, x1, z1): return np.s_[max(0, z0 - z + radius):max(0, z1 - z + radius), max(0, x0 - x + radius):max(0, x1 - x + radius)]
    for a in P['areas']:
        if P['zones'][a[0]][1]: img[box(*a[1:])] = (112, 112, 110)
    gx, gz = np.meshgrid(np.arange(n) + x - radius + .5, np.arange(n) + z - radius + .5)
    for f in M['fields']:
        q = np.array(f['corners'], float); u, v = q[1] - q[0], q[3] - q[0]
        a, b = ((gx - q[0, 0]) * u[0] + (gz - q[0, 1]) * u[1]) / (u @ u), ((gx - q[0, 0]) * v[0] + (gz - q[0, 1]) * v[1]) / (v @ v); m = (a >= 0) & (a <= 1) & (b >= 0) & (b <= 1)
        img[m] = (150, 112, 80); img[m & ((np.minimum(a, 1 - a) * np.hypot(*u) < 1.5) | (np.minimum(b, 1 - b) * np.hypot(*v) < 1.5))] = (92, 66, 44)
    for t in P['streets']: img[box(*t[1:])] = (84, 84, 86)
    for r in reversed(M['roads']):
        half = r['width'] / 2
        for (a, b, _), (c, d, _) in zip(r['points'], r['points'][1:]):
            if max(abs(a - x), abs(b - z)) > radius + 20: continue
            w = box(int(min(a, c) - half - 1), int(min(b, d) - half - 1), int(max(a, c) + half + 2), int(max(b, d) + half + 2)); u = np.clip(((gx[w] - a) * (c - a) + (gz[w] - b) * (d - b)) / max(1e-6, (c - a) ** 2 + (d - b) ** 2), 0, 1)
            q = np.hypot(gx[w] - a - u * (c - a), gz[w] - b - u * (d - b)); img[w][q < half] = (62, 62, 66); img[w][q < .8] = (214, 180, 70)
    @functools.lru_cache(None)
    def top(name):
        import nbt_top; return nbt_top.top(STRUCTURES + name + '.nbt', preview.colour)
    for f, st, x0, z0, turn in P['builds']:
        w, d, names = P['families'][f]; name = names[(x0 * 31 + z0) % len(names)]
        if abs(x0 - x) > radius + 100 or abs(z0 - z) > radius + 100: continue
        C, Hh = top(name); C, Hh = np.rot90(C, -turn), np.rot90(Hh, -turn); a, b = x0 - x + radius, z0 - z + radius; dd, ww = Hh.shape; i0, j0, i1, j1 = max(0, b), max(0, a), min(n, b + dd), min(n, a + ww)
        if i0 >= i1 or j0 >= j1: continue
        C, Hh = C[i0 - b:i1 - b, j0 - a:j1 - a], Hh[i0 - b:i1 - b, j0 - a:j1 - a]; m = Hh >= 0; img[i0:i1, j0:j1][m] = C[m]; H[i0:i1, j0:j1][m] = Hh[m]
    f = np.ones((n, n)); f[1:, 1:] += np.clip(H[1:, 1:] - H[:-1, :-1], -4, 4) * .06
    for k in range(1, 9): f[k:, k:] = np.where(H[:-k, :-k] - H[k:, k:] > k * 2.2, np.minimum(f[k:, k:], .62), f[k:, k:])
    Image.fromarray(np.clip(img * f[..., None], 0, 255).astype(np.uint8)).save(path)


if __name__ == '__main__': draw(sys.argv[1], *map(int, sys.argv[2:5]))
