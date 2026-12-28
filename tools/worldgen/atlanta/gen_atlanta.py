#!/usr/bin/env python3
"""Writes the fixed Atlanta map into the mod: the land, the rivers, what grows where, every road with its height, and every position.

python3 tools/worldgen/atlanta/gen_atlanta.py [preview.png]        then: python3 scripts/ci/check_roads.py

Positions come from picture.py (the plan Aleksey approved). This script makes the land for them and lays the roads on it:
hills are cut, dips are filled and rivers get bridges, so that no road rises more than SLOPE. Output, read by dev.aleksey.hordes.atlanta.AtlantaMap:
data/alekseyshordes/atlanta/map.json (places and roads), places.json (every building and street, see layout.py) and land.bin.gz (height and cover, one value every CELL blocks).
"""
import gzip, heapq, json, math, os, struct, sys
import numpy as np
HERE = os.path.dirname(os.path.abspath(__file__)); sys.path.insert(0, HERE)
import gen_paper
import layout
import fields
import picture as plan
OUT = os.path.join(HERE, '..', '..', '..', 'custom-mods', 'alekseyshordes', 'src', 'main', 'resources', 'data', 'alekseyshordes', 'atlanta')

CELL, HALF = 8, 4608                    # the drawn map is 4,096 to each side; the land goes a bit further and is mirrored beyond
N = 2 * HALF // CELL + 1
WATER = 63                              # first free height above the water
CITY = 72                               # first free height in the cities, like in the older cities
STEP = 8                                # blocks between two points of a road
SLOPE = 0.1                             # blocks up per block along; in half steps this stays under 1 in 8
WIDTH = {'highway': 23, 'country': 9}   # paved width with shoulders
RIVER, CREEK = 30, 9                    # half widths
DECK = {'river': 69, 'creek': 67}       # lowest first free height of a bridge
OPEN, OAK, PINE, WET, SWAMP, TOWN, FIELD = range(7)       # cover
YARD = 26                               # half the width of the ground kept free for a farmhouse and its barn
FARMS = (1, 2, 4, 4, 4, 6, 6)           # plots per farm, drawn at random; fewer where there is no room

ax = np.arange(N) * CELL - HALF
X, Z = np.meshgrid(ax, ax, indexing='ij')             # first index east, second south


def spread(img):
    """A noise of picture.py (one value per 4 blocks, [z, x]) on our grid, mirrored outside the drawn map"""
    k = (ax + plan.H) / plan.S; m = plan.M - 1; k = np.abs(k); k = np.where(k > m, 2 * m - k, k); a = np.floor(k).astype(int).clip(0, m - 1); f = k - a
    v = img.T; row = v[a] * (1 - f[:, None]) + v[a + 1] * f[:, None]
    return row[:, a] * (1 - f) + row[:, a + 1] * f


def distance(points, reach):
    """Distance of every grid point to a line given by close points, exact up to reach"""
    out = np.full((N, N), float(reach)); w = int(reach / CELL) + 1
    for x, z in points:
        i, j = int((x + HALF) / CELL), int((z + HALF) / CELL); i0, i1, j0, j1 = max(0, i - w), min(N, i + w + 1), max(0, j - w), min(N, j + w + 1)
        if i0 < i1 and j0 < j1: np.minimum(out[i0:i1, j0:j1], np.hypot(X[i0:i1, j0:j1] - x, Z[i0:i1, j0:j1] - z), out=out[i0:i1, j0:j1])
    return out


def resample(line, step=STEP):
    p = np.array(line, float); keep = np.r_[True, np.hypot(*np.diff(p, axis=0).T) > .01]; p = p[keep]
    s = np.r_[0, np.cumsum(np.hypot(*np.diff(p, axis=0).T))]; t = np.linspace(0, s[-1], max(2, round(s[-1] / step) + 1))
    return np.c_[np.interp(t, s, p[:, 0]), np.interp(t, s, p[:, 1])]


def beyond(line):
    """Rivers run on past the edge of the drawn map"""
    a, b = np.array(line[0]), np.array(line[1]); y, z = np.array(line[-2]), np.array(line[-1]); far = lambda p, q: p + (p - q) / np.hypot(*(p - q)) * 700
    edge = lambda p: max(abs(p[0]), abs(p[1])) > plan.H - 5
    return ([tuple(far(a, b))] if edge(a) else []) + list(line) + ([tuple(far(z, y))] if edge(z) else [])


def smooth(t): t = np.clip(t, 0, 1); return t * t * (3 - 2 * t)


def lake(x, z):
    """Blocks to the shore of the lake, negative on the water: the two ovals of the picture"""
    out = 1e9
    for x0, z0, x1, z1 in ((-400, -248, 352, 240), (-80, -368, 280, 40)):
        cx, cz, a, b = plan.LAKE[0] + (x0 + x1) / 2, plan.LAKE[1] + (z0 + z1) / 2, (x1 - x0) / 2, (z1 - z0) / 2
        q = np.hypot((x - cx) / a, (z - cz) / b); out = np.minimum(out, (q - 1) * min(a, b))
    return out


def at(grid, p):
    """Grid values at positions"""
    u = (np.asarray(p, float) + HALF) / CELL; i = np.floor(u).astype(int).clip(0, N - 2); f = u - i; a, b = i[:, 0], i[:, 1]; g, h = f[:, 0], f[:, 1]
    return (grid[a, b] * (1 - g) + grid[a + 1, b] * g) * (1 - h) + (grid[a, b + 1] * (1 - g) + grid[a + 1, b + 1] * g) * h


def inside(q):
    """Blocks from the edge of a rectangle (its corners) at every grid point, 0 inside, 999 far away"""
    q = np.array(q, float); lo, hi = ((q.min(0) - 90 + HALF) // CELL).astype(int).clip(0, N), ((q.max(0) + 98 + HALF) // CELL).astype(int).clip(0, N); w = np.s_[lo[0]:hi[0], lo[1]:hi[1]]; out = np.full((N, N), 999.); u, v = q[1] - q[0], q[3] - q[0]; lu, lv = np.hypot(*u), np.hypot(*v)
    a, b = ((X[w] - q[0][0]) * u[0] + (Z[w] - q[0][1]) * u[1]) / lu, ((X[w] - q[0][0]) * v[0] + (Z[w] - q[0][1]) * v[1]) / lv
    out[w] = np.hypot(np.maximum(np.maximum(-a, a - lu), 0), np.maximum(np.maximum(-b, b - lv), 0)); return out


def make_farms(got, shore, road):
    """The fields of the picture, each grown into a farm of several plots side by side where the land is free. [[(corners, kind), ...], ...]"""
    r = __import__('random').Random(31); taken = (shore < 30) | (road < 17) | (np.maximum(abs(X), abs(Z)) > plan.H - 60)
    def keep(x, z, d): taken[np.hypot(X - x, Z - z) < d] = True
    for x, z, d in plan.CITY.values(): keep(x, z, d * 1.3)
    for ps, d in ((plan.TOWN.values(), 260), (plan.VILLAGE, 130), (plan.BASES, plan.CLEAR + 20), ((plan.AIRPORT,), 420), ((plan.BASE, plan.PRISON, plan.PLANT), 200), (got['lone'], 34)):
        for x, z in ps: keep(x, z, d)
    def plot(q, far):
        d = inside(q); m = d <= 0
        if m.sum() < 60 or (taken & m).sum() > far * m.sum(): return False
        taken[d < 5] = True; return True
    kind = lambda k: 1 if r.random() < .7 else k            # most of it is tilled and dry
    farms = [[(np.array(q, float), kind(k))] for q, k in got['fields'] if plot(q, .12)]
    for farm in farms:
        q = farm[0][0]; u, v = q[1] - q[0], q[3] - q[0]; u, v = u * (1 + 5 / np.hypot(*u)), v * (1 + 5 / np.hypot(*v)); want = r.choice(FARMS); s = r.choice((1, -1))
        for a, b in ((0, 1), (s, 0), (s, 1), (-s, 0), (-s, 1), (0, 2), (s, 2), (-s, 2)):
            if len(farm) < want and plot(q + a * u + b * v, .03): farm.append((q + a * u + b * v, kind(r.randrange(6))))
    return farms


def make_land(got, roads, places):
    pads = places.pads
    hill, wood = spread(got['hill']), spread(got['wood'])
    rng = np.random.default_rng(21); from PIL import Image
    def noise(blocks):
        n = 2 * HALF // blocks + 2; return np.asarray(Image.fromarray((rng.random((n, n)) * 255).astype(np.uint8)).resize((N, N), Image.BICUBIC), float) / 255
    # water first: farms and hills keep away from it
    river = distance(resample(beyond(plan.RIVER)), 360) - RIVER; creek = np.minimum(*[distance(resample(beyond(c)), 360) for c in plan.CREEK]) - CREEK; pond = lake(X, Z)
    shore = np.minimum(np.minimum(river, creek), pond); road = distance(np.concatenate([r['line'] for r in roads]), 320); farms = make_farms(got, shore, road)
    farms = fields.clear(farms, [a[:5] for a in places.areas], [(s, x, z, x + places.size(f, t)[0], z + places.size(f, t)[1]) for f, s, x, z, t in places.builds])
    # wide flat land, and between it groups of real hills; along the roads they are lower, so no road needs a canyon
    up = smooth((noise(1150) * .6 + hill * .5 - .52) / .16); rough = .55 * noise(420) + .35 * noise(200) + .1 * noise(90)
    land = 70 + 7 * np.clip((hill - .36) / .64, 0, 1) + 1.2 * (noise(48) - .5) + up * (10 + 62 * np.clip(rough - .3, 0, 1)) * (.3 + .7 * smooth(road / 280))
    # places stand on level ground; outside the cities at the height the land has there
    flat = [(x, z, r * 1.2, 260, CITY) for x, z, r in plan.CITY.values()]
    flat += [(x, z, 230, 140, 0) for x, z in plan.TOWN.values()] + [(x, z, 125, 90, 0) for x, z in plan.VILLAGE] + [(x, z, plan.CLEAR, 100, 0) for x, z in plan.BASES]
    flat += [(*plan.AIRPORT, 380, 160, 0), (*plan.BASE, 170, 100, 0), (*plan.PRISON, 170, 100, 0), (*plan.PLANT, 170, 100, 0)]
    base = land.copy(); total, share, most = np.zeros((N, N)), np.zeros((N, N)), np.zeros((N, N))
    ground = [(np.hypot(X - x, Z - z) - r, edge, y) for x, z, r, edge, y in flat] + [(np.min([inside(q) for q, _ in farm], axis=0) - 6, 70, 0) for farm in farms]
    corners = lambda x, z, w, d: [(x - w, z - d), (x + w, z - d), (x + w, z + d), (x - w, z + d)]
    ground += [(inside(corners(*p)), 44, 0) for p in pads]          # one level spot under everything that stands alone
    for d, edge, y in ground:           # the closest place decides, the others only soften the way there
        i, j = np.nonzero(d < edge); c = np.s_[i.min():i.max() + 1, j.min():j.max() + 1]
        w = smooth(1 - d[c] / edge); y = y or max(70, round(float(base[d <= 0].mean()))); k = w / (1.002 - w); total[c] += k * y; share[c] += k; most[c] = np.maximum(most[c], w)
    m = most; land = land * (1 - m) + np.where(share > 0, total / np.maximum(share, 1e-9), 0) * m
    # water: a bed, and banks that climb to the land
    bed = np.minimum(np.minimum(WATER - np.clip(-river * .4, 0, 9), WATER - np.clip(-creek * .5, 0, 3.5)), WATER - np.clip(-pond * .16, 0, 13))
    land = np.where(shore < 0, bed, np.minimum(np.maximum(land, WATER + 1), WATER + .3 + (shore * .2 + (shore / 34) ** 2) * (.45 + 1.1 * noise(200))))      # steep here, gentle there
    edge = smooth((np.maximum(abs(X), abs(Z)) - plan.H + 700) / 600)        # the woods close in toward the end of the map
    kind = np.where(noise(520) > .5, PINE, OAK); cover = np.where(wood + .08 * (noise(40) - .5) + .7 * edge + .3 * up > .5, kind, OPEN)
    cover[(shore < 60) & (cover == OPEN) & (noise(170) > .4)] = OAK          # trees along the banks
    cover[(np.minimum(creek, pond) < 60) & (land < 68) & (noise(300) > .55)] = SWAMP
    for x, z, r, *_ in flat: cover[np.hypot(X - x, Z - z) < r] = OPEN
    for x, z, r in list(plan.CITY.values()) + [(x, z, 190) for x, z in plan.TOWN.values()] + [(x, z, 90) for x, z in plan.VILLAGE]: cover[np.hypot(X - x, Z - z) < r * 1.05] = TOWN
    for farm in farms:
        for q, _ in farm: cover[inside(q) < 10] = FIELD
    for p in pads: near = inside(corners(*p)) < 7; cover[near & np.isin(cover, (OAK, PINE, SWAMP))] = OPEN
    cover[shore < 1] = WET
    return land, cover, dict(river=river, creek=creek, pond=pond, shore=shore), farms


def crossings(a, b):
    """Where two lines cross: (index and share in a, index and share in b, point)"""
    out = []; p, r = a[:-1], np.diff(a, axis=0); q, s = b[:-1], np.diff(b, axis=0)
    for i in range(len(p)):
        d = q - p[i]; den = r[i, 0] * s[:, 1] - r[i, 1] * s[:, 0]; den = np.where(abs(den) < 1e-9, 1e-9, den)
        t = (d[:, 0] * s[:, 1] - d[:, 1] * s[:, 0]) / den; u = (d[:, 0] * r[i, 1] - d[:, 1] * r[i, 0]) / den
        for j in np.nonzero((t >= 0) & (t < 1) & (u >= 0) & (u < 1))[0]: out.append((i, float(t[j]), int(j), float(u[j]), p[i] + r[i] * t[j]))
    return out


def make_roads(got):
    """All roads as lines; country roads end at the highway around or through a city, where the streets take over"""
    names = ['Marietta to Griffin', 'Villa Rica to Conyers', 'Buford to Atlanta', 'Athens to Atlanta', 'Athens to the east']
    roads = [dict(name=n, kind='highway', line=resample(h)) for n, h in zip(names, got['highways'])]
    roads += [dict(name=f'{n} bypass', kind='highway', line=resample(h)) for n, h in zip(('Marietta', 'Athens', 'Griffin'), got['bypasses'])]
    ring = list(got['ring']); roads.append(dict(name='Atlanta ring', kind='highway', line=resample(ring)))
    fast = list(roads); where = {tuple(map(float, v)): k for k, v in list(plan.TOWN.items()) + [(k, v[:2]) for k, v in plan.CITY.items()] + [('the airport', plan.AIRPORT), ('the prison', plan.PRISON), ('the power plant', plan.PLANT), ('the army base', plan.BASE)]}
    label = lambda p: where.get(tuple(map(float, p)), f'{round(p[0])}, {round(p[1])}')
    for k, (pts, line) in enumerate(zip(plan.COUNTRY, got['country'])):
        line = resample(line)
        for cx, cz, r in plan.CITY.values():
            for end in (0, 1):
                if math.hypot(line[-1][0] - cx, line[-1][1] - cz) < 60:
                    cut = [c for f in fast for c in crossings(line, f['line']) if math.hypot(c[4][0] - cx, c[4][1] - cz) < r * 1.35]
                    if cut: c = min(cut, key=lambda c: c[0] + c[1]); line = np.r_[line[:c[0] + 1], [c[4]]]
                line = line[::-1]
        roads.append(dict(name=f'{label(pts[0])} to {label(pts[-1])}', kind='country', line=line))
    # an end that stops just short of another road is joined to it
    named = [np.array(p[:2], float) for p in list(plan.CITY.values()) + list(plan.TOWN.values()) + plan.VILLAGE + [plan.AIRPORT, plan.BASE, plan.PRISON, plan.PLANT]]
    for r in roads:
        for end in (0, -1):
            p = r['line'][end]
            if max(abs(p)) > plan.H - 5: continue
            others = np.concatenate([o['line'] for o in roads if o is not r]); d = np.hypot(*(others - p).T); k = int(d.argmin())
            if .01 < d[k] < 130 and not any(np.hypot(*(p - q)) < 5 for q in named): r['line'] = resample(np.r_[[others[k]], r['line']] if end == 0 else np.r_[r['line'], [others[k]]])
            elif d[k] >= 130 and np.hypot(*(r['line'][0] - r['line'][-1])) > 1: print('open end:', r['name'], p.round(), 'next road', round(d[k]))
    return roads


def level(roads, land, water):
    """Gives every road its height: the land, evened out, then the closest line that is nowhere steeper than SLOPE. Roads that touch count as one."""
    start = np.cumsum([0] + [len(r['line']) for r in roads]); P = np.concatenate([r['line'] for r in roads]); own = np.repeat(np.arange(len(roads)), np.diff(start))
    raw, wide = at(land, P), np.array([WIDTH[roads[o]['kind']] / 2 for o in own]); want = raw.copy()
    shore, river = at(water['shore'], P), np.minimum(at(water['river'], P), at(water['pond'], P))
    low = np.where(river < 4, DECK['river'], np.where(shore < 4, DECK['creek'], 0.))
    for k, r in enumerate(roads):
        a, b = start[k], start[k + 1]; s = {'highway': 7, 'country': 3}[r['kind']]; g = np.exp(-.5 * (np.arange(-3 * s, 3 * s + 1) / s) ** 2); v = np.maximum(raw[a:b], WATER + 4)
        want[a:b] = np.convolve(np.pad(v, 3 * s, mode='edge'), g / g.sum(), 'valid')
    near = [[] for _ in P]
    for k in range(len(P)):
        if k + 1 < len(P) and own[k + 1] == own[k]: d = np.hypot(*(P[k + 1] - P[k])); near[k].append((k + 1, d)); near[k + 1].append((k, d))
        d = np.hypot(*(P - P[k]).T)
        for j in np.nonzero((d < wide + wide[k] + 10) & ((own != own[k]) | (abs(np.arange(len(P)) - k) > 20)))[0]: near[k].append((int(j), max(0, d[j] - 1)))
    def cone(v, sign):
        """Lowest line above (sign -1) or highest below (1) all values that is not steeper than SLOPE"""
        best = v * sign; heap = [(b, k) for k, b in enumerate(best)]; heapq.heapify(heap)
        while heap:
            b, k = heapq.heappop(heap)
            if b > best[k]: continue
            for j, d in near[k]:
                c = b + d * SLOPE
                if c < best[j] - 1e-9: best[j] = c; heapq.heappush(heap, (c, j))
        return best * sign
    h = (cone(want, 1) + cone(want, -1)) / 2; h = np.maximum(h, cone(low, -1))
    # bridges are level: over the water the road keeps the height of its higher end
    flat = np.full(len(P), np.nan); wet = shore < 4
    for a, b in spans(wet):
        a, b = max(a - 2, start[own[a]]), min(b + 2, start[own[a] + 1] - 1); flat[a:b + 1] = np.round(h[a:b + 1].max())
    lift = lambda: cone(np.where(np.isnan(flat), -1e6, flat), -1)
    h = np.maximum(h, lift()); h = np.minimum(h, np.maximum(cone(np.where(np.isnan(flat), 1e6, flat), 1), lift()))
    bridge = wet.copy()
    for side in (1, -1):                # a bridge reaches to where the land is nearly as high as its deck
        order = range(len(P)) if side == 1 else range(len(P) - 1, -1, -1); run = 0
        for k in order:
            if wet[k]: run = 14
            elif run and 0 <= k - side < len(P) and own[k - side] == own[k] and raw[k] < h[k] - 1.2: bridge[k] = True; run -= 1
            else: run = 0
    for k, r in enumerate(roads):
        a, b = start[k], start[k + 1]; r['h'], r['bridge'], r['raw'] = h[a:b], bridge[a:b], raw[a:b]
    return near, own


def spans(flags):
    out = []; k = 0
    while k < len(flags):
        if flags[k]:
            a = k
            while k + 1 < len(flags) and flags[k + 1]: k += 1
            out.append([a, k])
        k += 1
    return out


def main():
    got = plan.main(None); roads = make_roads(got); places = layout.place(got, roads); land, cover, water, farms = make_land(got, roads, places); level(roads, land, water)
    os.makedirs(OUT, exist_ok=True); layout.save(places, OUT + '/places.json'); print(len(places.builds), 'buildings,', len(places.streets), 'pieces of street, no room for', places.missing)
    v = np.round(land * 16).astype(np.int64); d = np.diff(v, axis=1, prepend=0); d = np.diff(d, axis=0, prepend=0) % 65536     # neighbours are alike: small numbers pack well
    raw = struct.pack('>iii', N, CELL, HALF) + (d >> 8).astype(np.uint8).tobytes() + (d & 255).astype(np.uint8).tobytes() + cover.astype(np.uint8).tobytes()
    with open(OUT + '/land.bin.gz', 'wb') as f: f.write(gzip.compress(raw, 9, mtime=0))
    xz = lambda ps: [[round(float(x)), round(float(z))] for x, z in ps]
    doc = {
        'half': plan.H,
        'cities': [dict(name=k, x=v[0], z=v[1], radius=v[2], ground=CITY, blocks=[[i, j, z] for i, j, z in got['zones'][k]]) for k, v in plan.CITY.items()],
        'towns': [dict(name=k, x=v[0], z=v[1]) for k, v in plan.TOWN.items()], 'villages': xz(plan.VILLAGE),
        'places': {'airport': list(plan.AIRPORT), 'army_base': list(plan.BASE), 'prison': list(plan.PRISON), 'power_plant': list(plan.PLANT), 'beacon': [0, 0]},
        'hot_zones': [dict(x=p[0], z=p[1], radius=r, heart={'T': 'tower', 'B': 'bunker'}[k]) for p, r, k in plan.HOT], 'starts': {str(k): xz(v) for k, v in plan.START.items()},
        'army': {k: {'forward_base': [list(a['F'])] if 'F' in a else [], 'outposts': [list(q) for q in a['O']], 'command_posts': [list(q) for q in a['C']]} for k, a in plan.ARMY.items()},
        'base_spots': xz(plan.BASES), 'take_over': xz(plan.TAKE), 'packs': xz(plan.PACK), 'checkpoints': xz(plan.CHECKPOINT), 'roadblocks': xz(got['roadblocks']),
        'lone': xz(got['lone']), 'farmhouses': xz(got['farmhouses']), 'yard': YARD, 'fields': [dict(farm=n, kind=k, corners=xz(q)) for n, farm in enumerate(farms) for q, k in farm],
        'roads': [dict(name=r['name'], kind=r['kind'], width=WIDTH[r['kind']], bridges=spans(r['bridge']),
                       points=[[round(float(x), 1), round(float(z), 1), round(float(y), 2)] for (x, z), y in zip(r['line'], r['h'])]) for r in roads]}
    with open(OUT + '/map.json', 'w') as f:       # one line per thing
        rows = []
        for k, v in doc.items():
            c = lambda o: json.dumps(o, separators=(',', ':'))
            rows.append(f'"{k}":' + ('[\n' + ',\n'.join(c(o) for o in v) + ']' if isinstance(v, list) else c(v)))
        f.write('{\n' + ',\n'.join(rows) + '\n}\n')
    gen_paper.main()   # the picture the game shows for /map
    q = np.percentile(land[(abs(X) < 4096) & (abs(Z) < 4096)], (1, 5, 25, 50, 75, 95, 99, 100)).round(1); print('land heights 1/5/25/50/75/95/99/100%', q.tolist())
    print('cover', {n: round(float((cover == k).mean()), 3) for k, n in enumerate(('open', 'oak', 'pine', 'water', 'swamp', 'town', 'field'))})
    size = [sum(np.hypot(*(q[1] - q[0])) * np.hypot(*(q[3] - q[0])) for q, _ in f) for f in farms]; before = [np.hypot(*np.subtract(q[1], q[0])) * np.hypot(*np.subtract(q[3], q[0])) for q, _ in got['fields']]
    print(f"farms {len(farms)}, plots {sum(map(len, farms))}, {sum(len(f) >= 4 for f in farms)} farms of 4 plots or more, {sum(size) / sum(before):.1f} times the farmland of the picture, the largest {max(size):.0f} blocks")
    k = 8; n = N // k * k; blocks = lambda g: g[:n, :n].reshape(n // k, k, n // k, k).swapaxes(1, 2).reshape(-1, k * k); here = blocks((np.maximum(abs(X), abs(Z)) < plan.H).astype(int)).all(1)
    level_ = (np.ptp(blocks(land), axis=1) <= 4) & here; free = level_ & np.isin(blocks(cover), (OPEN, FIELD)).all(1)
    print(f'plots of 64 x 64: within 4 blocks of level {level_.sum() / here.sum():.0%}, also without woods, water or town {free.sum() / here.sum():.0%} ({free.sum()}); land above 95: {float((land > 95).mean()):.0%}')
    print('base spots, highest minus lowest', [int(np.ptp(np.round(land[np.hypot(X - x, Z - z) < plan.CLEAR]))) for x, z in plan.BASES])
    print('roads', len(roads), 'points', sum(len(r['h']) for r in roads), 'bridges', sum(len(spans(r['bridge'])) for r in roads))
    for r in roads:
        cut = r['h'] - r['raw']; b = [round(float((y - x + 1) * STEP)) for x, y in spans(r['bridge'])]
        print(f"  {r['name']:34} {r['kind']:8} {len(r['h']) * STEP:6} long, height {r['h'].min():.0f} to {r['h'].max():.0f}, deepest cut {-cut.min():.1f}, highest fill {np.where(r['bridge'], 0, cut).max():.1f}, bridges {b}")
    if len(sys.argv) > 1: preview(sys.argv[1], land, cover, roads)


def preview(path, land, cover, roads):
    from PIL import Image, ImageDraw
    col = np.array([(134, 156, 84), (84, 116, 56), (58, 92, 50), (58, 104, 150), (92, 110, 80), (150, 150, 146), (196, 176, 98)], float)[cover]; gx, gz = np.gradient(land)
    im = Image.fromarray((col * np.clip(1 + (gx + gz) * .35, .6, 1.4)[..., None]).clip(0, 255).astype(np.uint8).transpose(1, 0, 2)); d = ImageDraw.Draw(im); P = lambda p: ((p[0] + HALF) / CELL, (p[1] + HALF) / CELL)
    for r in reversed(roads):
        d.line([P(p) for p in r['line']], fill=(232, 196, 84) if r['kind'] == 'highway' else (120, 96, 66), width=3 if r['kind'] == 'highway' else 2)
        for a, b in spans(r['bridge']): d.line([P(p) for p in r['line'][a:b + 1]], fill=(255, 0, 60), width=4)
    im.save(path)


if __name__ == '__main__': main()
