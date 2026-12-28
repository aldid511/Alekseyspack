#!/usr/bin/env python3
"""Writes the ruined towns into the mod: building templates, streets, template pools, structures and structure sets.

python3 tools/structures/town/gen_town.py [--preview out.png [--structure town_main] [--seed 1]]

A building that fails check() (a crate or room nobody can reach) is drawn again with the next seed.
"""
import argparse, contextlib, glob, io, json, os, sys
from concurrent.futures import ProcessPoolExecutor
HERE = os.path.dirname(os.path.abspath(__file__))
sys.path[:0] = [HERE, os.path.dirname(HERE)]
from townkit import *
import civic, houses, more, shops, streets
from streets import NS, crossing, end, road

DATA = f'{HERE}/../../../custom-mods/alekseyshordes/src/main/resources/data/alekseyshordes'
CONDS = {'looted': 3, 'boarded': 2, 'burnt': 1, 'overgrown': 2}  # condition: weight in the pools
# extra colours, one more template per condition each
LOOKS = {
    'colonial': [{}, dict(wall='white_terracotta', roof='polished_blackstone_brick', shutter='spruce', kind='weapons')],
    'ranch': [{}, dict(wall='light_gray_terracotta', low='stone_bricks', roof='brick', alt='mud_brick', kind='utility', paint='red')],
    'bungalow': [{}, dict(wall='green_terracotta', other='brown_terracotta', roof='deepslate_tile', alt='cobbled_deepslate', trim='oak', kind='food', paint='white')],
    'suburban': [{}, dict(wall='light_blue_terracotta', other='light_gray_terracotta', low='bricks', roof='cobbled_deepslate', shutter='spruce', kind='medical', paint='blue')],
    'victorian': [{}, dict(wall='white_terracotta', other='pink_terracotta', kind='weapons')],
    'capecod': [{}, dict(wall='yellow_terracotta', other='smooth_sandstone', roof='deepslate_tile', alt='cobbled_deepslate', shutter='warped', kind='medical', paint='green')],
    'modern': [{}, dict(wall='gray_concrete', wood='stripped_oak_wood', kind='utility', paint='white')], 'cabin': [{}, dict(roof='spruce', kind='utility')], 'laststand': [{}], 'brownstones': [{}],
    'trailer': [{}, dict(wall='smooth_sandstone', stripe='orange_terracotta', kind='food', paint='white')],
}
# pool: buildings in it. The pools along the main street share nothing, so no town has the same shop twice.
LOTS = {
    'lots_hall': ['townhall', 'firehouse', 'square'], 'lots_shops_a': ['row_a', 'row_b'],
    'lots_care': ['clinic', 'cinema', 'library'], 'lots_shops_b': ['row_c', 'row_d'],
    'lots_east_a': ['diner', 'supermarket', 'stripmall'], 'lots_east_b': ['motel', 'motel', 'bowling', 'bowling', 'vacant', 'laststand'],
    'lots_west_a': ['gas', 'autoshop', 'storage'], 'lots_west_b': ['apartments', 'brownstones', 'playground'],
    'lots_houses': ['colonial', 'ranch', 'bungalow', 'suburban', 'victorian', 'capecod', 'colonial', 'ranch', 'bungalow', 'suburban', 'capecod', 'modern', 'modern', 'playground'],
    'lots_trailers': ['trailer', 'trailer', 'trailer', 'vacant', 'pocket'],
    'lots_lone': ['ranch', 'bungalow', 'capecod', 'trailer', 'cabin', 'cabin', 'laststand', 'diner', 'gas', 'storage'],
}
GUESTS = {'supermarket': 8, 'apartments': 8, 'motel': 6, 'townhall': 6, 'cinema': 6, 'clinic': 5, 'firehouse': 4, 'square': 0, 'trailer': 1, 'gas': 2, 'diner': 3, 'autoshop': 2,
          'library': 6, 'stripmall': 6, 'bowling': 6, 'brownstones': 7, 'laststand': 5, 'cabin': 1}


def lot(g):
    """Connector at the street edge of a lot, on the first free cell from the middle."""
    z = g.D - 1
    for x in sorted(range(g.W), key=lambda x: abs(x - g.W // 2)):
        if g.empty(x, 1, z) or g.role.get((x, 1, z)) in ('plant', 'mess'):
            if not g.empty(x, 2, z) and g.role.get((x, 2, z)) == 'plant': g.set(x, 2, z, AIR)
            g.jigsaw(x, 1, z, 'south', NS + 'lot', NS + 'lot_street', 'minecraft:empty')
            return g
    raise ValueError('no free cell at the street')


HOMES = ('colonial', 'ranch', 'bungalow', 'suburban', 'victorian', 'capecod', 'trailer', 'modern', 'cabin', 'brownstones')

SMALL = HOMES + ('diner', 'gas', 'autoshop')      # few sleepers (guards.SMALL_HOME)
# shops and public halls: half the guests and one sleeper per key box plus one; the crowd is in the streets instead
SHOPS = ('diner', 'gas', 'autoshop', 'supermarket', 'stripmall', 'row_a', 'row_b', 'row_c', 'row_d', 'bowling', 'cinema', 'library', 'storage')


def story(i, name):
    """What is special about the i-th building: a prepper's house, a room behind boards or a metal door, nobody home. Shares follow balancing.md section 12."""
    if name in ('pocket', 'vacant', 'playground', 'square'): return None
    if name in HOMES and i % 15 == 7: return 'prepper'
    return 'punch' if i % 5 in (0, 2) else 'tool' if i % 5 == 3 else 'empty' if i % 10 == 4 else None


def sound(fn, seed, guests, outside, what=None, **kw):
    """The building with the first seed that leaves every crate and room within reach."""
    for s in range(seed, seed + 400, 7):
        g = fn(seed=s, **kw)
        with contextlib.redirect_stdout(io.StringIO()): ok = check(g)
        if ok:
            closed = what == 'tool' and block_room(g, 'tool') or what in ('prepper', 'punch', 'tool') and block_room(g, 'punch')
            if what == 'prepper' and not closed: continue
            g.home = fn.__name__ in HOMES
            shop = fn.__name__ in SHOPS
            sleepers(g, guests // 2 if shop else guests, outside=0 if shop else outside,
                     small=guards.SHOP if shop else guards.SMALL_HOME if fn.__name__ in SMALL else None)
            if what == 'empty': g.ents = []
            if what == 'prepper':
                g.stash = 2
                if not owner(g, closed): continue
            g.what = what if closed or what == 'empty' else None
            return lot(g)
    raise ValueError(f'{fn.__name__} {kw}: no seed passes the check')


def buildings():
    """name: [(template, weight, grid)]"""
    jobs = []
    for fn in houses.HOUSES + more.MORE_HOUSES:
        for i, look in enumerate(LOOKS[fn.__name__]):
            for j, (c, w) in enumerate(CONDS.items()): jobs.append((f'{fn.__name__}_{c}_{i + 1}', w, fn, 11 * j + 97 * i + 1, 2, 1, dict(cond=c, **look)))
    for fn in [shops.row_a, shops.row_b, shops.row_c, shops.row_d] + civic.CIVIC + more.MORE_CIVIC:
        for j, (c, w) in enumerate(CONDS.items()): jobs.append((f'{fn.__name__}_{c}', w, fn, 11 * j + 1, 4, 2, dict(cond=c)))
    for fn in (streets.pocket, streets.vacant, streets.playground): jobs.append((fn.__name__, 4, fn, 61, 0, 2, {}))
    with ProcessPoolExecutor() as ex: runs = [ex.submit(sound, fn, seed, GUESTS.get(fn.__name__, n), yard, story(i, fn.__name__), **kw) for i, (_, _, fn, seed, n, yard, kw) in enumerate(jobs)]
    out = {}
    for (name, w, fn, *_), r in zip(jobs, runs): out.setdefault(fn.__name__, []).append((name, w, r.result()))
    return out


def roads():
    """pool: [(template, weight, grid)]"""
    P = {}
    def add(pool, name, w, make, n=2):
        for i in range(n): P.setdefault(pool, []).append((f'{name}_{i + 1}', w, make(20 * i + len(P))))
    main = lambda pools, nxt: lambda s: road(37, [18], pools, (nxt, nxt), seed=s, main=True, props=3)
    add('start_town', 'crossing_town', 1, lambda s: crossing(('side_1', 'main_east', 'side_1', 'main_west'), s))
    add('main_east', 'main_east', 1, main(('lots_hall', 'lots_shops_a'), 'main_east_out')); add('main_west', 'main_west', 1, main(('lots_care', 'lots_shops_b'), 'main_west_out'))
    add('main_east_out', 'main_east_out', 1, main(('lots_east_a', 'lots_east_b'), 'ends')); add('main_west_out', 'main_west_out', 1, main(('lots_west_a', 'lots_west_b'), 'ends'))
    add('side_1', 'side_1', 1, lambda s: road(25, ends=('side_2',) * 2, seed=s)); add('side_2', 'side_2', 1, lambda s: road(25, ends=('crossing_homes',) * 2, target='road_side', seed=s))
    add('crossing_homes', 'crossing_homes', 1, lambda s: crossing(('ends', 'homes', 'ends', 'homes'), s, False, ('road_side', 'road_home') * 2))
    add('homes', 'homes', 3, lambda s: road(29, [14], ('lots_houses',) * 2, ('homes_out',) * 2, seed=s), 3)
    add('homes_out', 'homes_out', 2, lambda s: road(29, [14], ('lots_houses',) * 2, seed=s))
    add('start_suburb', 'crossing_suburb', 1, lambda s: crossing(('homes',) * 4, s, False))
    add('start_trailers', 'crossing_trailers', 1, lambda s: crossing(('ends', 'trailers', 'ends', 'trailers'), s, False))
    add('trailers', 'trailers', 1, lambda s: road(25, [12], ('lots_trailers',) * 2, ('trailers_out',) * 2, seed=s, crack=.6)); add('trailers_out', 'trailers_out', 2, lambda s: road(25, [12], ('lots_trailers',) * 2, seed=s, crack=.55))
    add('start_roadside', 'roadside', 1, lambda s: road(29, [14], ('lots_lone', None), seed=s, crack=.6), 3)
    add('ends', 'end_barricade', 2, lambda s: end('barricade', s)); add('ends', 'end_crumble', 3, lambda s: end('crumble', s))
    for o in ('homes_out', 'trailers_out'): P[o] += [(n, 1, g) for n, _, g in P['ends']]
    return P


def pools():
    B_, P = buildings(), roads()
    for p, names in LOTS.items():
        P[p] = [(n, w * names.count(b), g) for b in dict.fromkeys(names) for n, w, g in B_[b]]
    for n, (p, w, g) in streets.props().items(): P.setdefault(p, []).append(('prop_' + n, w, g))
    P['props_crossing'] = [e for e in P['props_big'] if e[0] in ('prop_pile', 'prop_police')] + [(n, 1, g) for n, w, g in P['props'] if n in ('prop_rubble', 'prop_bodies', 'prop_barrier')]
    return P


EMPTY = {'props': 14, 'props_big': 5, 'props_crossing': 2}  # weight of "nothing here"
# structure: start pool, depth, reach, footprint radius for the ground check, allowed height difference
STRUCTURES = {'town_main': ('start_town', 7, 116, 60, 20), 'town_suburb': ('start_suburb', 5, 100, 48, 17), 'town_trailer_park': ('start_trailers', 5, 90, 36, 14), 'town_roadside': ('start_roadside', 3, 60, 20, 8)}
SETS = {'towns': dict(structures=[('town_main', 3), ('town_suburb', 2), ('town_trailer_park', 1)], spacing=28, separation=15, salt=64210983, min_distance=250),
        'homesteads': dict(structures=[('town_roadside', 1)], spacing=20, separation=10, salt=20417755, min_distance=100, avoid=[('towns', 11), ('cities', 11)])}
BIOMES = ['plains', 'sunflower_plains', 'snowy_plains', 'savanna', 'savanna_plateau', 'forest', 'flower_forest', 'birch_forest', 'old_growth_birch_forest', 'dark_forest', 'taiga', 'snowy_taiga',
          'meadow', 'cherry_grove', 'desert']
BLOCKS = '/tmp/mc/d/package/minecraft-data/data/pc/1.21.1/blocks.json'  # npm pack minecraft-data; optional


def bad_blocks(all_):
    if not os.path.exists(BLOCKS): print('no block list: ids and states not checked'); return []
    known = {b['name']: {s['name']: [str(v) for v in s.get('values', ('true', 'false'))] if s['type'] != 'bool' else ['true', 'false'] for s in b['states']} for b in json.load(open(BLOCKS))}
    bad = set()
    for n, g in all_.items():
        for b in set(g.cells.values()):
            ns, i = b[0].split(':')
            if ns != 'minecraft':
                if i not in guards.CONTAINERS and i != 'garden_crop': bad.add(b)
            elif i not in known or any(k not in known[i] or v not in known[i][k] for k, v in b[1]): bad.add(b)
    return sorted(map(str, bad))


def dump(path, obj):
    path = f'{DATA}/{path}.json'
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, 'w') as f: f.write(json.dumps(obj, indent=2) + '\n')


def write(P):
    all_ = {n: g for p in P.values() for n, _, g in p}
    bad = bad_blocks(all_)
    if bad: sys.exit(f'unknown blocks or states: {bad}')
    for f in glob.glob(f'{DATA}/structure/town/*.nbt') + glob.glob(f'{DATA}/worldgen/template_pool/town/*.json') + glob.glob(f'{DATA}/worldgen/structure/town_*.json'): os.remove(f)
    for n, g in all_.items(): g.save(f'{DATA}/structure/town/{n}.nbt')
    for p, es in P.items():
        ground = p.split('_')[0] in ('main', 'side', 'homes', 'trailers', 'ends') or p == 'start_roadside'
        els = [{'weight': w, 'element': {'element_type': 'minecraft:single_pool_element', 'location': NS + n, 'projection': 'terrain_matching' if ground else 'rigid',
                                         'processors': NS + 'street' if ground else 'minecraft:empty'}} for n, w, g in es]
        if p in EMPTY: els.append({'weight': EMPTY[p], 'element': {'element_type': 'minecraft:empty_pool_element'}})
        dump(f'worldgen/template_pool/town/{p}', {'fallback': NS + 'ends' if ground and p != 'ends' else 'minecraft:empty', 'elements': els})
    dump('worldgen/processor_list/town/street', {'processors': [{'processor_type': 'minecraft:rule', 'rules': [
        {'input_predicate': {'predicate_type': 'minecraft:always_true'}, 'location_predicate': {'predicate_type': 'minecraft:block_match', 'block': 'minecraft:water'}, 'output_state': {'Name': 'minecraft:spruce_planks'}}]}]})
    for s, (start, size, reach_, radius, slope) in STRUCTURES.items():
        dump(f'worldgen/structure/{s}', {'type': 'alekseyshordes:landmark', 'biomes': '#alekseyshordes:has_town', 'step': 'surface_structures', 'spawn_overrides': {}, 'terrain_adaptation': 'beard_thin',
                                         'start_pool': NS + start, 'radius': radius, 'max_slope': slope, 'size': size, 'reach': reach_})
    for n, s in SETS.items():
        dump(f'worldgen/structure_set/{n}', {'structures': [{'structure': f'alekseyshordes:{a}', 'weight': w} for a, w in s['structures']],
            'placement': {'type': 'alekseyshordes:den_spread', 'spacing': s['spacing'], 'separation': s['separation'], 'salt': s['salt'], 'min_distance': s['min_distance'],
                          'avoid': [{'other_set': f'alekseyshordes:{o}', 'chunk_count': c} for o, c in s.get('avoid', [('cities', 14)])]}})
    dump('tags/worldgen/structure/towns', {'values': [f'alekseyshordes:{s}' for s in STRUCTURES]})
    dump('tags/worldgen/biome/has_town', {'values': [f'minecraft:{b}' for b in BIOMES]})
    size = sum(os.path.getsize(f) for f in glob.glob(f'{DATA}/structure/town/*.nbt'))
    print(len(all_), 'templates,', len(P), 'pools,', size // 1024, 'KB,', sum(len(g.ents) for g in all_.values()), 'sleepers')


if __name__ == '__main__':
    ap = argparse.ArgumentParser()
    ap.add_argument('--preview'); ap.add_argument('--structure', default='town_main'); ap.add_argument('--seed', type=int, default=1)
    a = ap.parse_args()
    P = pools()
    if a.preview:
        import assemble
        assemble.preview(P, STRUCTURES[a.structure], EMPTY, a.seed, a.preview)
    else: write(P)
