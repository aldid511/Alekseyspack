#!/usr/bin/env python3
"""Models, drops, tags and names of the rusted ruin blocks (loot/ScrapBlocks.java).

python3 scripts/gen-scrap-blocks.py      needs the vanilla data once: npm i minecraft-assets in ~/.cache/mcrender

The block states are vanilla's own, so a rusted block looks exactly like the one it stands in for.
"""
import json, os

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'custom-mods', 'alekseyshordes', 'src', 'main', 'resources')
MC = os.path.expanduser('~/.cache/mcrender/node_modules/minecraft-assets/minecraft-assets/data/1.21.1')
NS = 'alekseyshordes'

IRON, GOLD = 'minecraft:iron_nugget', 'minecraft:gold_nugget'
# block: (vanilla block, name, drop, fewest, most, chance, tool tier, extra tags)
BLOCKS = {
    'rusted_iron_block': ('iron_block', 'Rusted Iron Block', IRON, 1, 3, 1, 'stone', []),
    'rusted_iron_bars': ('iron_bars', 'Rusted Iron Bars', IRON, 1, 1, .2, None, []),
    'rusted_iron_door': ('iron_door', 'Rusted Iron Door', IRON, 1, 2, 1, None, ['doors']),
    'rusted_iron_trapdoor': ('iron_trapdoor', 'Rusted Iron Trapdoor', IRON, 1, 2, 1, None, ['trapdoors']),
    'rusted_chain': ('chain', 'Rusted Chain', IRON, 1, 1, .2, None, []),
    'rusted_cauldron': ('cauldron', 'Rusted Cauldron', IRON, 1, 3, 1, None, []),
    'rusted_hopper': ('hopper', 'Rusted Hopper', IRON, 1, 3, 1, None, []),
    'rusted_anvil': ('anvil', 'Rusted Anvil', IRON, 2, 4, 1, None, []),
    'rusted_damaged_anvil': ('damaged_anvil', 'Damaged Rusted Anvil', IRON, 1, 3, 1, None, []),
    'spent_coal_block': ('coal_block', 'Spent Coal Block', 'minecraft:coal', 1, 1, 1, None, []),
    'tarnished_gold_block': ('gold_block', 'Tarnished Gold Block', GOLD, 1, 3, 1, 'iron', []),
    'tarnished_raw_gold_block': ('raw_gold_block', 'Tarnished Raw Gold Block', GOLD, 1, 3, 1, 'iron', []),
    # redstone is week 1's gate material: ruins give none
    'dead_redstone_lamp': ('redstone_lamp', 'Dead Redstone Lamp', None, 0, 0, 0, None, []),
    'dead_wire': ('redstone_wire', 'Dead Wire', None, 0, 0, 0, None, []),
}


def dump(path, obj):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, 'w') as f: f.write(json.dumps(obj, indent=2) + '\n')


def vanilla_states(vanilla):
    return json.load(open(f'{MC}/blocks_states.json'))[vanilla]


def states(block, vanilla):
    if block == 'rusted_cauldron':   # one block for both of vanilla's: level 0 is the empty one
        water = vanilla_states('water_cauldron')['variants']
        return {'variants': {'level=0': vanilla_states('cauldron')['variants'][''], **water}}
    out = vanilla_states(vanilla)
    if block == 'rusted_hopper':     # vanilla also has "enabled", which scenery has no use for
        out = {'variants': {k.replace('enabled=false,', '').replace('enabled=true,', ''): v for k, v in out['variants'].items()}}
    return out


def drop(block, item, lo, hi, chance):
    if not item: return {'type': 'minecraft:block', 'pools': []}
    entry = {'type': 'minecraft:item', 'name': item}
    if hi > lo: entry['functions'] = [{'function': 'minecraft:set_count', 'count': {'type': 'minecraft:uniform', 'min': lo, 'max': hi}}]
    when = [{'condition': 'minecraft:survives_explosion'}]
    if chance < 1: when.append({'condition': 'minecraft:random_chance', 'chance': chance})
    if block == 'rusted_iron_door':
        when.append({'condition': 'minecraft:block_state_property', 'block': f'{NS}:{block}', 'properties': {'half': 'lower'}})
    return {'type': 'minecraft:block', 'pools': [{'rolls': 1, 'entries': [entry], 'conditions': when}]}


def tag(name, ids):
    """Adds ids to a vanilla block tag, keeping what is already there."""
    path = f'{ROOT}/data/minecraft/tags/block/{name}.json'
    old = json.load(open(path))['values'] if os.path.exists(path) else []
    dump(path, {'values': old + [i for i in ids if i not in old]})


def main():
    lang_path = f'{ROOT}/assets/{NS}/lang/en_us.json'
    lang = json.load(open(lang_path, encoding='utf-8'))
    tags = {}
    for block, (vanilla, name, item, lo, hi, chance, tier, extra) in BLOCKS.items():
        dump(f'{ROOT}/assets/{NS}/blockstates/{block}.json', states(block, vanilla))
        dump(f'{ROOT}/data/{NS}/loot_table/blocks/{block}.json', drop(block, item, lo, hi, chance))
        lang[f'block.{NS}.{block}'] = name
        for t in ([] if block == 'dead_wire' else ['mineable/pickaxe']) + ([f'needs_{tier}_tool'] if tier else []) + extra:
            tags.setdefault(t, []).append(f'{NS}:{block}')
    for t, ids in tags.items(): tag(t, ids)
    with open(lang_path, 'w', encoding='utf-8') as f: f.write(json.dumps(lang, indent=2, ensure_ascii=False) + '\n')


if __name__ == '__main__':
    main()
