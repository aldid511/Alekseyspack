"""Ruins hold scrap, not metal: stripping a building must never beat looting it (balancing.md section 3).

Every template writer calls swap() just before writing, so generators and Gemini designs are covered alike. The
rusted blocks look like the vanilla ones and drop a few nuggets (mod: loot/ScrapBlocks.java). A design that wants a
real block as a prize, inside a bank vault, names it alekseyshordes:prize_<block>.
"""
NS = 'alekseyshordes:'
RUSTED = {'iron_block': 'rusted_iron_block', 'iron_bars': 'rusted_iron_bars', 'iron_door': 'rusted_iron_door',
          'iron_trapdoor': 'rusted_iron_trapdoor', 'chain': 'rusted_chain', 'cauldron': 'rusted_cauldron',
          'water_cauldron': 'rusted_cauldron', 'hopper': 'rusted_hopper', 'anvil': 'rusted_anvil',
          'chipped_anvil': 'rusted_damaged_anvil', 'damaged_anvil': 'rusted_damaged_anvil',
          'coal_block': 'spent_coal_block', 'gold_block': 'tarnished_gold_block',
          'raw_gold_block': 'tarnished_raw_gold_block', 'redstone_lamp': 'dead_redstone_lamp', 'redstone_wire': 'dead_wire'}
# What one block is worth in ingots: (as vanilla, as scrap on average). Gold counts double.
IRON = {'iron_block': (9, 2 / 9), 'iron_bars': (.4, .2 / 9), 'iron_door': (2, 1.5 / 18), 'iron_trapdoor': (4, 1.5 / 9),
        'chain': (1.2, .2 / 9), 'cauldron': (7, 2 / 9), 'hopper': (5, 2 / 9), 'anvil': (31, 3 / 9),
        'damaged_anvil': (31, 2 / 9), 'gold_block': (18, 4 / 9), 'raw_gold_block': (18, 4 / 9)}
LIMIT = 120  # a building worth more than this draws a warning; a week 1 player has 300 iron in all


def worth(palette, blocks):
    """Ingots a player gets by breaking every block of an already swapped template."""
    value = []
    for e in palette:
        ns, name = e['Name'].split(':')
        real = IRON.get(name, (0, 0))[0] if ns == 'minecraft' else 0
        scrap = next((IRON[v][1] for v, r in RUSTED.items() if ns + ':' == NS and r == name and v in IRON), 0)
        value.append(real or scrap)
    return sum(value[int(b['state'])] for b in blocks)


def swap(palette, blocks, name=''):
    """Renames the palette entries in place; warns when what is left is worth too much."""
    for e in palette:
        ns, block = e['Name'].split(':')
        if ns + ':' == NS and block.startswith('prize_'):
            e['Name'] = 'minecraft:' + block[len('prize_'):]
        elif ns == 'minecraft' and block in RUSTED:
            e['Name'] = NS + RUSTED[block]
            props = e.get('Properties', {})
            if block == 'cauldron': e['Properties'] = {'level': '0'}
            if block == 'hopper': props.pop('enabled', None)
            if block == 'redstone_wire': props.pop('power', None)
    total = worth(palette, blocks)
    if total > LIMIT:
        print(f'WARNING: {name}: its blocks are worth {total:.0f} ingots, over the limit of {LIMIT}')
