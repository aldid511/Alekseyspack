#!/usr/bin/env python3
"""Writes the ruined cities into the mod: building templates, template pools, the structure and its placement.

python3 tools/structures/gen_city.py            run it after gen_town.py and gen_landmarks.py: cities reuse their buildings
python3 tools/structures/gen_city.py --list     only build and check

The designs are in tools/minecraft-builder/packs/horde/designs/city. The layout (street grid, zones around the den
tower) is CityStructure.java. A building that fails its check is drawn again with the next seed.
"""
import contextlib, glob, io, json, os, sys
from concurrent.futures import ProcessPoolExecutor
HERE = os.path.dirname(os.path.abspath(__file__))
BUILDER = os.path.join(HERE, '..', 'minecraft-builder', 'packs', 'horde')
sys.path[:0] = [os.path.join(BUILDER, 'designs', 'city'), os.path.join(BUILDER, 'designs')]
from towers import *
import bank_a, bank_b, bank_c, bank_d, streets, towers
from barn_with_silo import barn_with_silo
from corner_walkup import corner_walkup
from factory import factory
from low_office import low_office
from scrapyard import scrapyard
from small_warehouse import small_warehouse
from tank_yard import tank_yard
from truck_depot import truck_depot
sys.path.append(os.path.join(os.path.dirname(os.path.abspath(__file__)), 'town'))     # HERE is towers.py's by now
from gen_town import DATA, bad_blocks, dump

NS = 'alekseyshordes:'
BANKS = [bank_a.bank, bank_b.bank, bank_c.bank, bank_d.bank]
W = {'looted': 3, 'overgrown': 3, 'burnt': 1, 'collapsed': 2}     # condition: weight
SHAPES = {  # style: tiers for downtown, tiers for midtown
    'glass': ([((0, 14),), ((0, 9), (3, 6)), ((0, 11),)], [((0, 6),), ((0, 7),), ((0, 5),)]),
    'deco': ([((0, 7), (2, 4), (3, 3)), ((0, 10), (2, 5)), ((0, 9), (3, 3))], [((0, 6),), ((0, 5), (3, 2)), ((0, 7),)]),
    'hotel': ([((0, 12),), ((0, 10),)], [((0, 8),), ((0, 6),)]),
    'flats': ([((0, 11),), ((0, 9), (2, 3)), ((0, 10),)], [((0, 6),), ((0, 5),), ((0, 7),)]),
    'loft': ([], [((0, 5),), ((0, 4),)]),
}
GEAR = ['mast', 'tank', None]
# single designs: (pool, design, sleepers inside, outside). 'edge' rows stand in the outer zone only; *_blocks fill a whole block
EXTRA = (('mid', low_office, 6, 1), ('mid', corner_walkup, 5, 2), ('mid', small_warehouse, 4, 2),
         ('edge', scrapyard, 3, 3), ('edge', tank_yard, 3, 3), ('edge', barn_with_silo, 2, 2),
         ('mid_blocks', factory, 12, 6), ('mid_blocks', truck_depot, 10, 6))


def draw(fn, seed, guests, outside, kw):
    """The design with the first seed that passes its check, with its sleepers."""
    for s in range(seed, seed + 200, 7):
        g = fn(seed=s, **kw)
        with contextlib.redirect_stdout(io.StringIO()): ok = check(g) and getattr(g, 'sound', True)
        if ok:
            if g.rooms:         # about one room in ten is closed, every third of them with a metal door
                for i in range(max(1, min(6, len(g.rooms) // 10))):
                    if not (i % 3 == 1 and block_room(g, 'tool') or block_room(g, 'punch')): break
            sleepers(g, guests, kinds=(('walker', 9), ('runner', 1)), outside=outside)
            return g
    raise ValueError(f'{fn.__name__} {kw}: no seed passes the check')


def jobs():
    """(pool, template, weight, function, seed, sleepers inside, outside, arguments)"""
    out = []
    for style, both in SHAPES.items():
        for pool, shapes in zip(('core', 'mid'), both):
            for i, tiers in enumerate(shapes):
                conds = CONDS if i == 0 else CONDS[:2] if i == 1 else ('collapsed', 'burnt') if i == 2 else ()
                for j, c in enumerate(conds):
                    n = sum(t[1] for t in tiers)
                    out.append((pool, f'{style}_{pool}_{i + 1}_{c}', W[c], towers.tower, 31 * i + 5 * j + 1, 2 + n // 2, 1,
                                dict(style=style, tiers=tiers, cond=c, look=i + j, roofuse=GEAR[(i + j) % 3])))
    for i, c in enumerate(CONDS): out.append(('mid', f'garage_{c}', W[c] + 1, towers.garage, 1 + 9 * i, 5, 1, dict(cond=c, look=i, floors=4 + i % 2)))
    for i, fn in enumerate(BANKS):
        for c in ('looted', CONDS[1 + i % 3]): out.append(('mid', f'bank_{"abcd"[i]}_{c}', 1, fn, 1, 4, 1, dict(cond=c)))
    for i, c in enumerate(('looted', 'overgrown', 'collapsed')):
        out.append(('core_blocks', f'headquarters_{c}', 2, towers.tower, 8 + i, 14, 3, dict(style=('glass', 'deco', 'glass')[i], tiers=((0, 3), (8, 13 + i)), plot=(51, 51), cond=c, look=i, crates_every=2)))
    for i in range(2): out.append(('core_blocks', f'fallen_{i + 1}', 2, towers.fallen, 1 + 7 * i, 0, 6, dict(look=i)))
    for i in range(2): out.append(('mid_blocks', f'park_{i + 1}', 5, towers.park, 1 + 7 * i, 0, 6, {}))
    for pool, fn, inside, outside in EXTRA:
        for i, c in enumerate(CONDS):
            out.append((pool, f'{fn.__name__}_{c}', 1 if pool.endswith('blocks') else W[c], fn, 1 + 9 * i, inside, outside, dict(cond=c)))
    return out


def element(name, matching=False, ground=None):
    e = {'element_type': 'minecraft:single_pool_element', 'location': NS + name, 'projection': 'terrain_matching' if matching else 'rigid', 'processors': NS + 'town/street' if matching else 'minecraft:empty'}
    if ground: e.update(element_type=NS + 'grounded', ground=ground)
    return e


def existing(pool): return json.load(open(f'{DATA}/worldgen/template_pool/{pool}.json'))['elements']


def pools(P):
    """pool: [(weight, element)]"""
    out = {p: [(w, element('city/' + n)) for n, w, _ in es] for p, es in P.items() if p not in ('yard_core', 'yard_mid', 'road', 'crossing')}
    for p in ('yard_core', 'yard_mid', 'road', 'crossing'): out[p] = [(w, element('city/' + n, True)) for n, w, _ in P[p]]
    out['core_blocks'] += out['mid_blocks'][:1]
    for n, w in (('fire_station', 3), ('church', 3), ('gas_station', 3), ('motel', 2), ('diner', 2), ('radio_tower', 1)):   # landmarks that fit on one block
        out['mid_blocks'].append((w, existing('landmark/' + n)[0]['element']))
    out['mid'] += [(1, e['element']) for p in ('west_b', 'care') for e in existing('town/lots_' + p) if 'playground' not in e['element']['location']]
    out['outer'] = [(e['weight'], e['element']) for p in ('houses', 'houses', 'shops_a', 'shops_b', 'care', 'west_a', 'west_b', 'east_a', 'east_b') for e in existing('town/lots_' + p)]
    out['outer'] += out.pop('edge')
    out['outer'] += [(w, e) for w, e in out['mid'] if any(f'city/{f.__name__}_' in e['location'] for f in (corner_walkup, small_warehouse))]
    out['lamps'] = [(3, element('town/prop_lamp')), (2, element('town/prop_lamp_broken'))]
    return out


def main():
    J = jobs()
    with ProcessPoolExecutor() as ex: grids = list(ex.map(draw, *zip(*[(fn, s, n, o, kw) for _, _, _, fn, s, n, o, kw in J])))
    P = {}
    for (pool, name, w, *_), g in zip(J, grids): P.setdefault(pool, []).append((name, w, g))
    P['yard_core'] = [(f'yard_core_{s}', 1, yard(s, .8)) for s in (1, 2)]; P['yard_mid'] = [(f'yard_mid_{s}', 1, yard(s, .6)) for s in (3, 4)]
    P['road'] = [(f'road_{s}', 1, streets.road(53, seed=s, main=s % 2 == 0, props=0, crack=.72)) for s in (1, 2, 3, 4)]
    P['crossing'] = [(f'crossing_{s}', 1, streets.crossing(('',) * 4, s, False)) for s in (5, 6)]
    all_ = {n: g for es in P.values() for n, _, g in es}
    count = lambda n: len(guards.loot(all_[n].cells))
    for p, es in P.items(): print(p, len(es), 'templates;', 'crates', [count(n) for n, _, _ in es], 'sleepers', [len(g.ents) for _, _, g in es])
    bad = bad_blocks(all_)
    if bad: sys.exit(f'unknown blocks or states: {bad}')
    if '--list' in sys.argv: return P
    for f in glob.glob(f'{DATA}/structure/city/*.nbt') + glob.glob(f'{DATA}/worldgen/template_pool/city/*.json'): os.remove(f)
    for n, g in all_.items(): g.save(f'{DATA}/structure/city/{n}.nbt')
    for p, es in pools(P).items(): dump(f'worldgen/template_pool/city/{p}', {'fallback': 'minecraft:empty', 'elements': [{'weight': w, 'element': e} for w, e in es]})
    pool = lambda p: NS + 'city/' + p
    dump('worldgen/structure/city', {'type': NS + 'city', 'biomes': '#' + NS + 'has_city', 'step': 'surface_structures', 'spawn_overrides': {}, 'terrain_adaptation': 'beard_thin',
        'zones': [dict(until=2.0, rows=pool('core'), blocks=pool('core_blocks'), block_chance=.3, yard=pool('yard_core')),
                  dict(until=3.3, rows=pool('mid'), blocks=pool('mid_blocks'), block_chance=.3, yard=pool('yard_mid')),
                  dict(until=4.9, rows=pool('outer'), blocks=pool('mid_blocks'), block_chance=.08)],
        'streets': dict(road=pool('road'), crossing=pool('crossing'), props=NS + 'town/props', big_props=NS + 'town/props_big', lamps=pool('lamps'), signals=NS + 'town/signals')})
    # spacing and separation in chunks: a city about every 1,470 blocks, their middles at least 960 apart. A third have a den tower.
    dens = {'type': NS + 'den_spread', 'spacing': 92, 'separation': 60, 'salt': 77120481, 'min_distance': 750, 'towers': {'chance': 0.35, 'min_distance': 1500}}
    dump('worldgen/structure_set/dens', {'structures': [{'structure': NS + 'den_skyscraper', 'weight': 1}], 'placement': dens})
    dump('worldgen/structure_set/cities', {'structures': [{'structure': NS + 'city', 'weight': 1}], 'placement': {**dens, 'type': NS + 'around_dens'}})
    dump('tags/worldgen/biome/has_city', {'values': ['#' + NS + 'has_den', '#' + NS + 'has_town', 'minecraft:river', 'minecraft:beach']})
    print(len(all_), 'templates,', sum(os.path.getsize(f) for f in glob.glob(f'{DATA}/structure/city/*.nbt')) // 1024, 'KB')


if __name__ == '__main__': main()
