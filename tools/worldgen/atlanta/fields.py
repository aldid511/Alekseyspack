"""Pulls the farm fields back from every city, town and village: a field is cut down to its biggest part that keeps GAP blocks of
open ground to their land and houses, and dropped if less than a plot of SIDE blocks is left. gen_atlanta.py uses clear().

python3 tools/worldgen/atlanta/fields.py      does the same to the committed map, and moves no road or building"""
import gzip, json, math, os, struct
import numpy as np
GAP, SIDE, STEP = 32, 56, 3
DATA = os.path.join(os.path.dirname(os.path.abspath(__file__)), '../../../custom-mods/alekseyshordes/src/main/resources/data/alekseyshordes/atlanta')
NOT_A_PLACE = {'farm', 'airport', 'base', 'prison', 'power_plant'}       # every other area is part of a city, town or village


def boxes(areas, builds):
    """areas: (zone, x0, z0, x1, z1); builds: (structure, x0, z0, x1, z1)"""
    return np.array([a[1:] for a in areas if a[0] not in NOT_A_PLACE] + [b[1:] for b in builds if b[0] in ('atlanta/town', 'atlanta/village')], float)


def biggest(free):
    """The largest all-true rectangle of a grid: (cells, i0, j0, i1, j1)"""
    best, tall = (0, 0, 0, 0, 0), np.zeros(free.shape[1], int)
    for i, row in enumerate(free):
        tall = (tall + 1) * row; open_ = []
        for j, h in enumerate(tall.tolist() + [0]):
            start = j
            while open_ and open_[-1][1] >= h:
                start, was = open_.pop(); best = max(best, (was * (j - start), i + 1 - was, start, i + 1, j))
            open_.append((start, h))
    return best


def cut(q, B):
    """The field's corners, cut back if it crowds a place; None if nothing worth a plot is left"""
    q = np.array(q, float); u, v = q[1] - q[0], q[3] - q[0]; n, m = math.ceil(np.hypot(*u) / STEP), math.ceil(np.hypot(*v) / STEP)
    lo, hi = q.min(0) - GAP, q.max(0) + GAP; near = B[(B[:, 0] < hi[0]) & (B[:, 2] > lo[0]) & (B[:, 1] < hi[1]) & (B[:, 3] > lo[1])]
    if not len(near): return q
    p = q[0] + u * ((np.arange(n) + .5) / n)[:, None, None] + v * ((np.arange(m) + .5) / m)[None, :, None]; free = np.ones((n, m), bool)
    for x0, z0, x1, z1 in near:
        free &= np.hypot(np.maximum(np.maximum(x0 - p[..., 0], p[..., 0] - x1), 0), np.maximum(np.maximum(z0 - p[..., 1], p[..., 1] - z1), 0)) >= GAP + STEP
    if free.all(): return q
    size, i0, j0, i1, j1 = biggest(free)
    if not size or min((i1 - i0) * np.hypot(*u) / n, (j1 - j0) * np.hypot(*v) / m) < SIDE: return None
    a = q[0] + u * i0 / n + v * j0 / m; du, dv = u * (i1 - i0) / n, v * (j1 - j0) / m
    return np.array((a, a + du, a + du + dv, a + dv))


def clear(farms, areas, builds):
    """gen_atlanta's farms, [[(corners, kind), ...], ...]"""
    B = boxes(areas, builds)
    out = [[(c, k) for q, k in farm for c in [cut(q, B)] if c is not None] for farm in farms]
    return [f for f in out if f]


def main():
    M, P = json.load(open(DATA + '/map.json')), json.load(open(DATA + '/places.json')); B = []
    for f, s, x, z, turn in P['builds']:
        w, d, _ = P['families'][f]; w, d = (d, w) if turn % 2 else (w, d); B.append((P['structures'][s], x, z, x + w, z + d))
    B = boxes([(P['zones'][a[0]][0], *a[1:]) for a in P['areas']], B)
    lines = open(DATA + '/map.json').read().split('\n'); i = lines.index('"fields":[') + 1; j = i + len(M['fields'])
    rows, gone, changed = [], [], []
    for f in M['fields']:
        c = cut(f['corners'], B)
        if c is None: gone.append(f); continue
        new = [[round(float(x)), round(float(z))] for x, z in c]
        if not np.allclose(c, f['corners']): changed.append(f); f = dict(f, corners=new)
        rows.append(json.dumps(f, separators=(',', ':')))
    end = lines[j - 1][lines[j - 1].index('}') + 1:]                     # '],' behind the last field
    lines[i:j] = [r + ',' for r in rows[:-1]] + [rows[-1] + end]
    open(DATA + '/map.json', 'w').write('\n'.join(lines)); print(f'{len(changed)} fields cut back, {len(gone)} dropped, {len(rows)} left')
    # the ground under what was taken away is no longer field (its height stays: level land to build on)
    raw = gzip.decompress(open(DATA + '/land.bin.gz', 'rb').read()); n, cell, half = struct.unpack('>iii', raw[:12]); cover = np.frombuffer(raw[-n * n:], np.uint8).reshape(n, n).copy()
    g = np.arange(n) * cell - half
    def inside(q):
        q = np.array(q, float); u, v = q[1] - q[0], q[3] - q[0]; lu, lv = np.hypot(*u), np.hypot(*v)
        lo, hi = np.searchsorted(g, q.min(0) - 16), np.searchsorted(g, q.max(0) + 16); X, Z = np.meshgrid(g[lo[0]:hi[0]] - q[0][0], g[lo[1]:hi[1]] - q[0][1], indexing='ij')
        a, b = (X * u[0] + Z * u[1]) / lu, (X * v[0] + Z * v[1]) / lv
        return np.s_[lo[0]:hi[0], lo[1]:hi[1]], np.hypot(np.maximum(np.maximum(-a, a - lu), 0), np.maximum(np.maximum(-b, b - lv), 0)) < 10
    TOWN, FIELD, OPEN = 5, 6, 0
    was = np.zeros((n, n), bool)
    for f in gone + changed: w, m = inside(f['corners']); was[w] |= m
    for r in rows: w, m = inside(json.loads(r.rstrip('],'))['corners']); was[w] &= ~m
    was &= cover == FIELD; town = np.zeros((n, n), bool); X, Z = np.meshgrid(g, g, indexing='ij')
    for c in M['cities']: town |= np.hypot(X - c['x'], Z - c['z']) < c['radius'] * 1.05
    for ps, r in (([(t['x'], t['z']) for t in M['towns']], 190), (M['villages'], 90)):
        for x, z in ps: town |= np.hypot(X - x, Z - z) < r * 1.05
    cover[was] = np.where(town[was], TOWN, OPEN)
    open(DATA + '/land.bin.gz', 'wb').write(gzip.compress(raw[:-n * n] + cover.tobytes(), 9, mtime=0)); print(int(was.sum()), 'cells of cover no longer field')


if __name__ == '__main__': main()
