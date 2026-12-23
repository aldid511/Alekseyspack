#!/usr/bin/env python3
"""Writes every landmark template and its worldgen files into the mod.

python3 tools/structures/gen_landmarks.py [--only name ...] [--preview dir]
"""
import argparse, glob, json, os, sys
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from kit import REPO, bid
from landmarks import SITES

DATA = f'{REPO}/custom-mods/alekseyshordes/src/main/resources/data/alekseyshordes'
OPEN = ['plains', 'sunflower_plains', 'snowy_plains', 'savanna', 'savanna_plateau', 'forest', 'flower_forest', 'birch_forest', 'old_growth_birch_forest', 'dark_forest',
        'taiga', 'snowy_taiga', 'meadow', 'cherry_grove']
ANY = OPEN + ['jungle', 'sparse_jungle', 'bamboo_jungle', 'old_growth_pine_taiga', 'old_growth_spruce_taiga', 'windswept_forest', 'grove']
# spacing and separation in chunks; none closer to 0, 0 than min_distance blocks
SETS = {'small': dict(name='landmarks', spacing=20, separation=9, salt=51820417, min_distance=300, avoid=[('landmarks_large', 9), ('dens', 24), ('towns', 11), ('homesteads', 5)]),
        'large': dict(name='landmarks_large', spacing=44, separation=22, salt=90311762, min_distance=700, avoid=[('dens', 24), ('towns', 11), ('homesteads', 5)])}


def dump(path, obj):
    path = f'{DATA}/{path}.json'
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, 'w') as f: f.write(json.dumps(obj, indent=2) + '\n')


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument('--only', nargs='*')
    ap.add_argument('--preview')
    a = ap.parse_args()
    grounds, radius = {}, {}
    for name, s in SITES.items():
        path = f'worldgen/template_pool/landmark/{name}'
        if a.only and name not in a.only:
            grounds[name] = json.load(open(f'{DATA}/{path}.json'))['elements'][0]['element']['ground']
            radius[name] = json.load(open(f'{DATA}/worldgen/structure/landmark_{name}.json'))['radius']
            continue
        g = s['make']()
        bad = g.problems()
        if bad: sys.exit(f'{name}: {bad}')
        size, below = g.write(f'{DATA}/structure/landmark/{name}.nbt')
        grounds[name], radius[name] = below + 1, max(size[0], size[2]) // 2
        crates = sum('supply_crate' in bid(b) for b in g.cells.values())
        print(f'{name:16} {size[0]:3}x{size[1]}x{size[2]:<3} {len(g.ents):3} mobs {crates:2} crates, {below} below ground')
        if a.preview: g.preview(f'{a.preview}/{name}')
    if not a.only:
        for f in glob.glob(f'{DATA}/structure/landmark/*.nbt'):
            if os.path.basename(f)[:-4] not in SITES: os.remove(f)
        for f in glob.glob(f'{DATA}/worldgen/template_pool/landmark/*.json') + glob.glob(f'{DATA}/worldgen/structure/landmark_*.json'): os.remove(f)
    for name, s in SITES.items():
        dump(f'worldgen/template_pool/landmark/{name}', {'name': f'alekseyshordes:landmark/{name}', 'fallback': 'minecraft:empty', 'elements': [{'weight': 1, 'element': {
            'element_type': 'alekseyshordes:grounded', 'location': f'alekseyshordes:landmark/{name}', 'projection': 'rigid', 'processors': 'minecraft:empty', 'ground': grounds[name]}}]})
        dump(f'worldgen/structure/landmark_{name}', {'type': 'alekseyshordes:landmark', 'biomes': f'#alekseyshordes:has_landmark_{s["biomes"]}', 'step': 'surface_structures', 'spawn_overrides': {},
            'terrain_adaptation': 'beard_thin', 'start_pool': f'alekseyshordes:landmark/{name}', 'radius': radius[name], 'max_slope': 7 if s['size'] == 'small' else 9})
    for size, p in SETS.items():
        dump(f'worldgen/structure_set/{p["name"]}', {'structures': [{'structure': f'alekseyshordes:landmark_{n}', 'weight': s['weight']} for n, s in SITES.items() if s['size'] == size],
            'placement': {'type': 'alekseyshordes:den_spread', 'spacing': p['spacing'], 'separation': p['separation'], 'salt': p['salt'], 'min_distance': p['min_distance'],
                          'avoid': [{'other_set': f'alekseyshordes:{o}', 'chunk_count': n} for o, n in p['avoid']]}})
    dump('tags/worldgen/structure/landmarks', {'values': [f'alekseyshordes:landmark_{n}' for n in SITES]})
    for t, v in (('open', OPEN), ('any', ANY)): dump(f'tags/worldgen/biome/has_landmark_{t}', {'values': [f'minecraft:{b}' for b in v]})


if __name__ == '__main__':
    main()
