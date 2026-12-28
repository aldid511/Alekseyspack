#!/usr/bin/env python3
"""Writes the army places into the mod: templates, template pools and structures alekseyshordes:military/<name>.

python3 tools/structures/gen_military.py [--sheet out.png]

The designs are in tools/minecraft-builder/packs/horde/designs/military and are drawn with that pack's kit.
<name>_v1.py is a second version of <name>. Nothing places them in the world yet: /place structure, or the map later.
Their loot pools are scripts/gen-loot-tables.py, by the tags loot_site/<name>.
"""
import collections, importlib.util, json, os, pathlib, shutil, sys
HERE = os.path.dirname(os.path.abspath(__file__))
PACK = os.path.join(HERE, '..', 'minecraft-builder', 'packs', 'horde')
sys.path.insert(0, PACK)                 # its kit.py, not the landmark one beside this file
import access, export_nbt, guards, loot, preview
loot.RELEASED = True                     # the real containers: the pools "<place>-<container>" only roll in those

DATA = os.path.join(HERE, '..', '..', 'custom-mods', 'alekseyshordes', 'src', 'main', 'resources', 'data', 'alekseyshordes')
# name: (design arguments per template, how far the ground is checked for slope)
PLACES = {'street_roadblock': ([(11,), (19,), (24,)], 8), 'tent_camp': ([()], 7), 'town_checkpoint': ([()], 9),
          'street_outpost': ([()], 9), 'command_post': ([()], 9), 'city_fob': ([()], 9)}


def draw(stem, args):
    spec = importlib.util.spec_from_file_location(stem, os.path.join(PACK, 'designs', 'military', stem + '.py'))
    m = importlib.util.module_from_spec(spec); spec.loader.exec_module(m)
    return getattr(m, stem.removesuffix('_v1'))(*args)


def dump(path, obj):
    path = f'{DATA}/{path}.json'
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, 'w') as f: f.write(json.dumps(obj, indent=2) + '\n')


def main():
    for d in ('structure/military', 'worldgen/template_pool/military', 'worldgen/structure/military'):
        shutil.rmtree(f'{DATA}/{d}', ignore_errors=True)
    registry, shown = export_nbt.Registry(), []
    for name, (runs, slope) in PLACES.items():
        stems = [s for s in (name, name + '_v1') if os.path.exists(os.path.join(PACK, 'designs', 'military', s + '.py'))]
        elements, radius = [], 0
        for stem in stems:
            for args in runs:
                label = '_'.join([stem, *map(str, args)])
                g = draw(stem, args)
                bad = registry.validate(g)
                seen = access.reached(g.cells, g.seals, access.TOOL)
                bad += [f'container at {p} cannot be reached' for p in guards.loot(g.cells)
                        if not any((p[0] + a, p[1] + b, p[2] + c) in seen for a in (-1, 0, 1) for b in (-1, 0, 1) for c in (-1, 0, 1))]
                if bad: sys.exit(f'{label}: {bad}')
                size, below = g.write(f'{DATA}/structure/military/{label}.nbt')
                radius = max(radius, max(size[0], size[2]) // 2)
                elements.append({'weight': 1, 'element': {'element_type': 'alekseyshordes:grounded', 'location': f'alekseyshordes:military/{label}',
                                 'projection': 'rigid', 'processors': 'minecraft:empty', 'ground': below + 1}})
                z = sum('den_sleeper' in e[3].get('Tags', ()) for e in g.ents)
                used = collections.Counter(n.split(':')[1] for n, _ in (g.cells[p] for p in guards.loot(g.cells)))
                print(f'{label:24} {size[0]:3}x{size[1]}x{size[2]:<3} {z:3} mobs {len(guards.loot(g.cells)):2} containers', dict(used))
                shown.append((label, g))
        dump(f'worldgen/template_pool/military/{name}', {'name': f'alekseyshordes:military/{name}', 'fallback': 'minecraft:empty', 'elements': elements})
        dump(f'worldgen/structure/military/{name}', {'type': 'alekseyshordes:landmark', 'biomes': '#alekseyshordes:has_landmark_any', 'step': 'surface_structures',
             'spawn_overrides': {}, 'terrain_adaptation': 'beard_thin', 'start_pool': f'alekseyshordes:military/{name}', 'radius': radius, 'max_slope': slope})
    if '--sheet' in sys.argv: preview.sheet(shown, pathlib.Path(sys.argv[sys.argv.index('--sheet') + 1]), a=6)


if __name__ == '__main__':
    main()
