"""Everything after the clean building: damage, loot and plants for a city lot. Designs call finish(); do not write this by hand."""
from towers import *

LOOT = ('utility', 'food', 'medical', 'weapons')


def protect(g, x0, y0, z0, x1, y1, z1):
    """Damage never cuts this box. Use it for stairs and vaults."""
    for p in g.cells:
        if x0 <= p[0] <= x1 and y0 <= p[1] <= y1 and z0 <= p[2] <= z1 and g.role.get(p) in ('wall', 'floor', 'trim', 'ceil'): g.role[p] = 'core'


def finish(g, rooms, cond, box, top, loot=LOOT, hits=2):
    """box = outside walls (x0, z0, x1, z1), top = roof height, loot = one crate per kind, each in its own room."""
    x0, z0, x1, z1 = box
    if cond == 'collapsed' and rooms: collapse(g, max(5, top * .4), top * 1.05, g.seed)
    for _ in range(hits + (cond == 'burnt') if rooms else 0):
        side, y, r = g.rng.choice(RING), g.rng.randint(min(4, top), max(4, top - 1)), g.rng.uniform(2, 3.6)
        if side in ('north', 'south'): x, z = g.rng.randint(x0 + 3, x1 - 3), z0 if side == 'north' else z1
        else: x, z = x0 if side == 'west' else x1, g.rng.randint(z0 + 3, z1 - 3)
        if cond == 'burnt': burn(g, x, y, z, r * 2.2)
        hole(g, x, y, z, r, edge=B('mossy_cobblestone') if cond == 'overgrown' else None)
    drop_loose(g)
    g.rooms = usable(g, rooms, cond)
    order = g.rooms[:]; g.rng.shuffle(order)
    loot = loot[:2] if cond == 'collapsed' else loot
    if rooms: crates(g, loot, order)
    else:                                   # an outdoor lot: crates on open ground, away from each other
        seen = reach(g)
        open_ = [(x, z) for x, z in free_spots(g, x0, 1, z0, x1, z1) if (x, 1, z) in seen]
        for i, kind in enumerate(loot):
            part = [s for s in open_ if g.empty(s[0], 1, s[1]) and i * (x1 - x0 + 1) <= (s[0] - x0) * len(loot) < (i + 1) * (x1 - x0 + 1)]
            if part: x, z = g.rng.choice(part); g.crate(x, 1, z, kind)
    vines(g, {'overgrown': .5, 'burnt': .15}.get(cond, .25))
    if cond == 'overgrown': moss(g, .5)
    for i, r in enumerate(g.rooms):
        litter(g, *r, .06); cobwebs(g, r[0], r[1], r[2], r[3], r[1] + 2, r[4], .02)
        spots = free_spots(g, *r)
        if i % 4 == 1 and spots:
            x, z = g.rng.choice(spots); g.body(x, r[1], z, g.pick(*RING)); g.blood(x, r[1], z, 5)
    g.plants(.8 if cond == 'overgrown' else .4)
    g.connect()
    return g
