#!/usr/bin/env python3
"""Sleeping zombies and containers per building in each zone of the Atlanta map, calculated from the templates and places.json:
as the designs have them, and after the zone rules of sleep/ZoneSleepers.java. What really stands on a server: /horde loot zone.

python3 tools/worldgen/atlanta/zone_report.py
"""
import collections, functools, json, os, re, sys
HERE = os.path.dirname(os.path.abspath(__file__)); sys.path.insert(0, HERE)
from nbt_top import read

MAIN = os.path.join(HERE, '../../../custom-mods/alekseyshordes/src/main')
DATA = MAIN + '/resources/data/alekseyshordes/'
RULES = {n: (float(q), float(k)) for n, q, k in re.findall(r'new Rule\("(\w+)", ([\d.]+), ([\d.]+)\)', open(MAIN + '/java/dev/aleksey/hordes/sleep/ZoneSleepers.java').read())}
CONTAINERS = set('supply_crate parts_crate ration_crate cooler kitchen_cabinet fridge tool_chest dresser wardrobe locker filing_cabinet duffel_bag trash_pile medical_chest medicine_cabinet ammo_box rifle_case military_crate ordnance_crate gun_safe'.split())
P = json.load(open(DATA + 'atlanta/places.json'))


@functools.lru_cache(None)
def template(name):
    """(sleepers, containers) of one template; containers = its own and those its loot spots hand out."""
    t = read(DATA + 'structure/' + name + '.nbt')
    boxes, spots = 0, None
    for b in t['blocks']:
        state = t['palette'][b['state']]
        block = state['Name'].split(':')[-1]
        if block in CONTAINERS and state.get('Properties', {}).get('part') != 'right': boxes += 1
        if block == 'loot_spot' and spots is None: spots = b['nbt']['Spot']
    if spots: boxes += sum(int(p.split('*')[1]) for p in spots['fills'].split(',') if p)
    return sum('den_asleep' in e['nbt'].get('Tags', []) for e in t.get('entities', [])), boxes


def zone(structure):
    if structure.startswith('military/'): return 'military'
    if structure.startswith('landmark_'): return 'landmark'
    name = structure.split('/')[-1]
    return name if name in RULES else 'outskirts'


total = collections.defaultdict(lambda: [0, 0, 0])
for f, s, *_ in P['builds']:
    stats = [template(n) for n in P['families'][f][2]]
    row = total[zone(P['structures'][s])]
    row[0] += 1
    for i in (0, 1): row[i + 1] += sum(q[i] for q in stats) / len(stats)
print(f'{"zone":10} {"buildings":>9} {"zombies before":>15} {"now":>5} {"empty":>6} {"boxes":>6}')
for name, (n, sleepers, boxes) in total.items():
    quiet, keep = RULES[name]
    print(f'{name:10} {n:9} {sleepers / n:15.1f} {sleepers / n * (1 - quiet) * keep:5.1f} {quiet:6.0%} {boxes / n:6.1f}')
