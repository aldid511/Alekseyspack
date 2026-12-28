#!/usr/bin/env python3
"""Checks the buildings of the Atlanta map (places.json): nothing overlaps, nothing stands on a road, every template and structure exists, and every place of the plan is there."""
import json, math, os, re, sys
import numpy as np
D = os.path.join(os.path.dirname(os.path.abspath(__file__)), '../../custom-mods/alekseyshordes/src/main/resources/data/alekseyshordes')
P, M = json.load(open(D + '/atlanta/places.json')), json.load(open(D + '/atlanta/map.json')); E = 4300; bad = []; grid = np.zeros((2 * E, 2 * E), bool); road = np.zeros_like(grid)
for r in M['roads']:
    half = r['width'] / 2; n = int(half) + 1
    for (a, b, _), (c, d, _) in zip(r['points'], r['points'][1:]):
        for t in (0, .5):
            x, z = a + (c - a) * t + E, b + (d - b) * t + E; i, j = int(x), int(z)
            if n < i < 2 * E - n - 1 and n < j < 2 * E - n - 1: u, v = np.ogrid[i - n:i + n + 1, j - n:j + n + 1]; road[i - n:i + n + 1, j - n:j + n + 1] |= (u + .5 - x) ** 2 + (v + .5 - z) ** 2 < half ** 2
centres = {}
for f, s, x, z, turn in P['builds']:
    w, d, names = P['families'][f]; w, d = (d, w) if turn % 2 else (w, d); at = np.s_[x + E:x + w + E, z + E:z + d + E]; name = P['structures'][s]
    if grid[at].any(): bad.append(f'{names[0]} at {x}, {z} stands on another building')
    if road[at].any() and name != 'military/street_roadblock': bad.append(f'{names[0]} at {x}, {z} stands on a road')
    grid[at] = True; centres.setdefault(name, []).append((x + w / 2, z + d / 2))
for _, _, names in P['families']: bad += [f'no template {n}' for n in names if not os.path.exists(f'{D}/structure/{n}.nbt')]
bad += [f'no structure {s}' for s in P['structures'] if not os.path.exists(f'{D}/worldgen/structure/{s}.json')]
near = lambda s, p, far: any(math.dist(p, c) < far for q, cs in centres.items() if re.fullmatch(s, q) for c in cs)
for what, s, ps, far in [('checkpoint', 'military/town_checkpoint', M['checkpoints'], 110), ('roadblock', 'military/street_roadblock', M['roadblocks'], 40), ('lone place', '.*', M['lone'], 110), ('farmhouse', 'atlanta/farm|landmark_farmstead', M['farmhouses'], 60),
                         ('village', 'atlanta/village', M['villages'], 110), ('town', 'atlanta/town', [(t['x'], t['z']) for t in M['towns']], 80), ('prison', 'landmark_prison', [M['places']['prison']], 100), ('power plant', 'landmark_power_plant', [M['places']['power_plant']], 100),
                         ('army base', 'landmark_military_base', [M['places']['army_base']], 100), ('airport', 'atlanta/airport', [M['places']['airport']], 320), ('tower', 'den_skyscraper', [M['places']['beacon']], 90)]:
    bad += [f'no {what} at {p}' for p in ps if not near(s, p, far)]
bad += [f'something stands on the base spot {x}, {z}' for x, z in M['base_spots'] if grid[x - 100 + E:x + 100 + E, z - 100 + E:z + 100 + E].any()]
# farm fields keep off every city, town and village: their land and their houses
lived = [a[1:] for a in P['areas'] if P['zones'][a[0]][0] not in ('farm', 'airport', 'base', 'prison', 'power_plant')]
for f, s, x, z, turn in P['builds']:
    w, d, _ = P['families'][f]; w, d = (d, w) if turn % 2 else (w, d)
    if P['structures'][s] in ('atlanta/town', 'atlanta/village'): lived.append([x, z, x + w, z + d])
B = np.array(lived, float)
for f in M['fields']:
    q = np.array(f['corners'], float); u, v = q[1] - q[0], q[3] - q[0]; p = q[0] + u * np.linspace(0, 1, int(np.hypot(*u) / 3) + 2)[:, None, None] + v * np.linspace(0, 1, int(np.hypot(*v) / 3) + 2)[None, :, None]
    lo, hi = q.min(0) - 30, q.max(0) + 30
    if any(np.hypot(np.maximum(np.maximum(a - p[..., 0], p[..., 0] - c), 0), np.maximum(np.maximum(b - p[..., 1], p[..., 1] - d), 0)).min() < 30 for a, b, c, d in B[(B[:, 0] < hi[0]) & (B[:, 2] > lo[0]) & (B[:, 1] < hi[1]) & (B[:, 3] > lo[1])]):
        bad.append(f"a field at {q.mean(0).round().astype(int).tolist()} crowds a city, town or village")
print(len(P['builds']), 'buildings,', len(P['streets']), 'pieces of street'); print('\n'.join(bad) or 'all places are fine'); sys.exit(bool(bad))
