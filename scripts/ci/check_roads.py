#!/usr/bin/env python3
"""Walks every road of the Atlanta map in its data, without the game: slopes, bridges, and whether everything is connected. python3 scripts/ci/check_roads.py
The game's own check on real blocks is /hordemap drive all."""
import json, math, os, sys
import numpy as np
DATA = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', '..', 'custom-mods/alekseyshordes/src/main/resources/data/alekseyshordes/atlanta/map.json')


def main():
    m = json.load(open(DATA)); roads = m['roads']; bad = []
    P = [np.array(r['points']) for r in roads]
    for r, p in zip(roads, P):
        # height every block, in half blocks like AtlantaMap.halves
        d = np.r_[0, np.cumsum(np.hypot(*np.diff(p[:, :2], axis=0).T))]; h = np.interp(np.arange(0, d[-1]), d, p[:, 2]); f = h % 1; h = np.floor(h) + np.where(f < .3, 0, np.where(f <= .7, .5, 1))
        if len(h) > 8 and (rise := abs(h[8:] - h[:-8]).max()) > 1: bad.append(f"{r['name']}: rises {rise} in 8 blocks")
        if (step := abs(np.diff(h)).max()) > .5: bad.append(f"{r['name']}: a step of {step}")
        if max(np.diff(d)) > 9: bad.append(f"{r['name']}: points {max(np.diff(d)):.1f} apart")
        for a, b in r['bridges']:
            if p[a:b + 1, 2].min() < 66: bad.append(f"{r['name']}: bridge only at {p[a:b + 1, 2].min()}")
    # roads that touch, and whether they meet at one height
    group = list(range(len(roads)))
    def root(k):
        while group[k] != k: k = group[k]
        return k
    for i in range(len(roads)):
        for j in range(i):
            wide = (roads[i]['width'] + roads[j]['width']) / 2
            d = np.hypot(P[i][:, None, 0] - P[j][None, :, 0], P[i][:, None, 1] - P[j][None, :, 1]); a, b = np.nonzero(d < wide)
            if not len(a): continue
            group[root(i)] = root(j); gap = (abs(P[i][a, 2] - P[j][b, 2]) - d[a, b] * .1).max()        # side by side they may differ as much as a slope across would
            if gap > .6: bad.append(f"{roads[i]['name']} meets {roads[j]['name']} {gap:.1f} blocks higher or lower")
    parts = {}
    for k in range(len(roads)): parts.setdefault(root(k), []).append(roads[k]['name'])
    if len(parts) > 1: bad.append(f'{len(parts)} separate road networks: {[v for v in parts.values()]}')
    every = np.concatenate(P)
    for kind, name, x, z in [('city', c['name'], c['x'], c['z']) for c in m['cities']] + [('town', c['name'], c['x'], c['z']) for c in m['towns']] + \
            [('village', f'village {x}, {z}', x, z) for x, z in m['villages']] + [('place', k, *v) for k, v in m['places'].items()]:
        far = np.hypot(every[:, 0] - x, every[:, 1] - z).min(); limit = 60 if kind != 'city' else next(c['radius'] for c in m['cities'] if c['name'] == name)
        if far > limit: bad.append(f'{name}: the next road is {far:.0f} blocks away')
    # dead ends inside the map
    for r, p in zip(roads, P):
        for e in (p[0], p[-1]):
            if max(abs(e[0]), abs(e[1])) > m['half'] - 5 or np.hypot(*(p[0] - p[-1])[:2]) < 1: continue
            others = np.concatenate([q for q in P if q is not p]); named = [(c['x'], c['z']) for c in m['cities'] + m['towns']] + m['villages'] + list(m['places'].values())
            if np.hypot(others[:, 0] - e[0], others[:, 1] - e[1]).min() > 16 and min(math.dist(e[:2], q) for q in named) > 60: bad.append(f"{r['name']} ends nowhere at {e[:2]}")
    total = sum(np.hypot(*np.diff(p[:, :2], axis=0).T).sum() for p in P)
    print(f'{len(roads)} roads, {total:.0f} blocks, {sum(len(r["bridges"]) for r in roads)} bridges, {len(parts)} network'); print('\n'.join(bad) or 'all roads are fine'); return 1 if bad else 0


if __name__ == '__main__': sys.exit(main())
