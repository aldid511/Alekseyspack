"""Puts a town together on flat ground the way the game's jigsaw placement does, to look at whole streets without the game."""
import random
import mcrender
from townkit import *

# Rotation k: quarter turns clockwise seen from above. (x, z) offsets around the template's origin.
def rot(x, z, k): return [(x, z), (-z, x), (-x, -z), (z, -x)][k % 4]


def rot_state(b, k):
    if not k or not b[1]: return b
    p = dict(b[1]); q = dict(p)
    if p.get('facing') in RING: q['facing'] = cw(p['facing'], k)
    if p.get('axis') in ('x', 'z') and k % 2: q['axis'] = 'z' if p['axis'] == 'x' else 'x'
    if 'rotation' in p: q['rotation'] = str((int(p['rotation']) + 4 * k) % 16)
    if 'orientation' in p: a, t = p['orientation'].split('_'); q['orientation'] = f'{cw(a, k) if a in RING else a}_{cw(t, k) if t in RING else t}'
    for d in RING:
        if d in p: q[cw(d, k)] = p[d]
    if k % 2 and p.get('shape') in ('north_south', 'east_west'): q['shape'] = 'east_west' if p['shape'] == 'north_south' else 'north_south'
    return (b[0], tuple(sorted(q.items())))


class Piece:
    def __init__(self, name, g, k, x, y, z, depth):
        self.name, self.g, self.k, self.pos, self.depth, self.inner = name, g, k, (x, y, z), depth, []
        a = rot(g.W - 1, g.D - 1, k)
        self.top = max(y_ for _, y_, _ in g.template_cells)
        self.box = (x + min(0, a[0]), y, z + min(0, a[1]), x + max(0, a[0]), y + self.top, z + max(0, a[1]))

    def jigs(self):
        for p in self.g.jig:
            o = dict(self.g.get(*p)[1])['orientation'].split('_'); n = self.g.bent[p]; r = rot(p[0], p[2], self.k)
            f, t = (cw(d, self.k) if d in RING else d for d in o)
            yield (self.pos[0] + r[0], self.pos[1] + p[1], self.pos[2] + r[1]), f, t, n


def hit(a, b): return all(a[i] <= b[i + 3] and b[i] <= a[i + 3] for i in range(3))
def within(a, b): return all(a[i] >= b[i] and a[i + 3] <= b[i + 3] for i in range(3))


def assemble(P, structure, empty, seed=1):
    start, size, reach_, *_ = structure
    r = random.Random(seed)
    for es in P.values():
        for _, _, g in es:
            if not hasattr(g, 'template_cells'): g.template_cells = [tuple(b['pos']) for b in g.template()['blocks']]
    choose = lambda p: [e for e in sorted(P[p] + ([(None, empty[p], None)] if p in empty else []), key=lambda e: -r.random() ** (1 / e[1]))]
    n, _, g = choose(start)[0]
    first = Piece(n, g, r.randrange(4), 0, 0, 0, 0)
    out, queue = [first], [first]
    limit = (-reach_, -99, -reach_, reach_, 99, reach_)
    while queue:
        me = queue.pop(0)
        for (x, y, z), f, t, n in me.jigs():
            pool = n['pool'].split('/')[-1]
            if n['pool'] == 'minecraft:empty': continue
            step = DIRS.get(f, (0, 0)); tx, ty, tz = x + step[0], y + {'up': 1, 'down': -1}.get(f, 0), z + step[1]
            inner = all(a <= v <= b for a, v, b in zip(me.box[:3], (tx, ty, tz), me.box[3:]))
            taken = me.inner if inner else [p.box for p in out if not getattr(p, 'is_inner', False)]
            fits = None
            for name, _, c in choose(pool) + (choose('ends') if pool.split('_')[0] in ('main', 'side', 'homes', 'trailers') else []):
                if name is None: break
                ks = [0, 1, 2, 3]; r.shuffle(ks)
                for k in ks:
                    probe = Piece(name, c, k, 0, 0, 0, me.depth + 1)
                    js = list(probe.jigs()); r.shuffle(js)
                    for (a, b, d), cf, ct, cn in js:
                        if cn['name'] != n['target']: continue
                        if cf != ({'up': 'down', 'down': 'up'}.get(f) or opp(f)) or n['joint'] == 'aligned' and ct != t: continue
                        q = Piece(name, c, k, tx - a, ty - b, tz - d, me.depth + 1)
                        if (within(q.box, me.box) if inner else within(q.box, limit)) and not any(hit(q.box, o) for o in taken): fits = q; break
                    if fits: break
                if fits: break
            if not fits: continue
            fits.is_inner = inner
            if inner: me.inner.append(fits.box)
            out.append(fits)
            if fits.depth <= size: queue.append(fits)
    return out


def cells(pieces, margin=6):
    out = {}
    for p in pieces:
        for (x, y, z) in p.g.template_cells:
            b = p.g.get(x, y, z)
            if nm(b) == 'jigsaw':
                f = p.g.bent[(x, y, z)]['final_state']; n, _, s = f.partition('[')
                b = (n if ':' in n else 'minecraft:' + n, tuple(sorted(tuple(i.split('=')) for i in s[:-1].split(',')))) if s else (n if ':' in n else 'minecraft:' + n, ())
            a = rot(x, z, p.k)
            out[(p.pos[0] + a[0], p.pos[1] + y, p.pos[2] + a[1])] = rot_state(b, p.k)
    xs, zs = [c[0] for c in out], [c[2] for c in out]
    r = random.Random(4)
    for x in range(min(xs) - margin, max(xs) + margin + 1):
        for z in range(min(zs) - margin, max(zs) + margin + 1):
            if (x, 0, z) not in out:
                out[(x, 0, z)] = B('grass_block', snowy=False)
                if r.random() < .12: out[(x, 1, z)] = B('short_grass')
    return {p: b for p, b in out.items() if nm(b) != 'air'}


def preview(P, structure, empty, seed, path, **shot):
    ps = assemble(P, structure, empty, seed)
    print(len(ps), 'pieces,', sum(len(p.g.ents) for p in ps), 'sleepers,', sum(nm(b) == 'supply_crate' for p in ps for b in p.g.cells.values()), 'crates')
    print(sorted(p.name for p in ps if not p.name.startswith('prop_')))
    print('box', [f(p.box[i] for p in ps) for i, f in ((0, min), (2, min), (3, max), (5, max))])
    c = cells(ps)
    mcrender.shoot([(mcrender.Scene(c), path, {**dict(az=30, el=40, w=2000, h=1400), **shot})])
