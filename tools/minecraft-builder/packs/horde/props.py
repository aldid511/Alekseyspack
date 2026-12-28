"""Smaller props in place of chunky stand-in blocks, chosen by what surrounds each block.

swap(palette, blocks) works on a finished template, like scrap.swap, so every generator and design can use it.
Props come from EmbellishCraft (MIT) and Create: Design n' Decor (MIT). Blocks with data (loot, spots, sleepers)
and the block under one are never touched. The choice is made from the position, so a rebuild gives the same file.
Not hooked into the generators yet: builds/props_sample.py runs it on three sample buildings.
"""
import zlib
from nbtw import Int

E, D = 'embellishcraft:', 'dndecor:'
AIR = ('minecraft:air', {})
SIDES = {'north': (0, 0, -1), 'south': (0, 0, 1), 'west': (-1, 0, 0), 'east': (1, 0, 0)}
OPPOSITE = {'north': 'south', 'south': 'north', 'east': 'west', 'west': 'east'}
CARGO = ('minecraft:barrel', 'minecraft:oak_planks', 'minecraft:stripped_spruce_wood', 'minecraft:stripped_oak_wood',
         'minecraft:hay_block', 'minecraft:iron_block')
CRATES = ('oak_wooden_crate', 'spruce_wooden_crate', 'dark_oak_wooden_crate')
CHAIR_WOOD = ('oak', 'spruce', 'birch', 'dark_oak')
LAMPS = ('brown', 'green', 'gray', 'white')


def _roll(p, salt=''):
    return zlib.crc32(f'{p}{salt}'.encode()) % 100


def _pick(p, options):
    return options[_roll(p, 'pick') % len(options)]


def _add(p, d, n=1):
    return p[0] + d[0] * n, p[1] + d[1] * n, p[2] + d[2] * n


class _Scene:
    def __init__(self, palette, blocks):
        self.cells, self.data = {}, {}
        for b in blocks:
            pos = tuple(int(v) for v in b['pos'])
            e = palette[int(b['state'])]
            self.cells[pos] = (e['Name'], dict(e.get('Properties', {})))
            if 'nbt' in b:
                self.data[pos] = b['nbt']

    def get(self, p):
        return self.cells.get(p, AIR)

    def name(self, p):
        return self.get(p)[0]

    def air(self, p):
        return self.name(p) == 'minecraft:air'

    def fixed(self, p):
        """Has data, or something with data stands on it."""
        return p in self.data or _add(p, (0, 1, 0)) in self.data or self.name(_add(p, (0, 1, 0))).endswith('loot_spot')

    def roofed(self, p):
        return any(not self.air((p[0], p[1] + i, p[2])) for i in range(1, 12))

    def deck(self, p):
        name, props = self.get(p)
        return name == 'minecraft:spruce_slab' and props.get('type') == 'top' or name == D + 'iron_catwalk'


def _stair(s, p):
    name, props = s.get(p)
    if name.endswith('_stairs') and props.get('half') == 'bottom' and props.get('shape') == 'straight':
        return props['facing']


def _sofas(s, put):
    """A row of stairs between two open trapdoor arms is a sofa; a lone stair indoors with room around it is a chair."""
    done = set()
    for p in sorted(s.cells):
        back = _stair(s, p)
        if not back or p in done or s.fixed(p) or not s.air(_add(p, (0, 1, 0))):
            continue
        along = (1, 0, 0) if back in ('north', 'south') else (0, 0, 1)
        row = [p]
        while _stair(s, _add(row[-1], along)) == back:
            row.append(_add(row[-1], along))
        done.update(row)
        ends = [_add(row[0], along, -1), _add(row[-1], along)]
        arms = [e for e in ends if s.name(e).endswith('_trapdoor') and s.get(e)[1].get('open') == 'true']
        if arms and len(row) >= 2:
            left = _add((0, 0, 0), SIDES[back], 1)            # the sitter's left is left of the way they look
            look = SIDES[OPPOSITE[back]]
            sitter_left = (look[2], 0, -look[0])
            colour = _pick(row[0], ('brown', 'gray', 'green'))
            for q in row:
                put(q, E + colour + '_couch', facing=back, shape='straight', waterlogged='false',
                    left_end=str(_add(q, sitter_left) not in row).lower(), right_end=str(_add(q, sitter_left, -1) not in row).lower())
            for a in arms:
                put(a, *AIR[:1])
        elif len(row) == 1 and s.roofed(p) and not s.air(_add(p, (0, -1, 0))) \
                and all(not s.name(_add(p, d)).endswith('_stairs') for d in SIDES.values()):
            put(p, E + _pick(p, CHAIR_WOOD) + '_chair', facing=OPPOSITE[back], waterlogged='false')


def swap(palette, blocks, name=''):
    s = _Scene(palette, blocks)
    new = {}

    def put(p, block, **props):
        new[p] = (block, props)

    _sofas(s, put)
    for p in sorted(s.cells):
        block, props = s.get(p)
        if p in new or s.fixed(p):
            continue
        below, above = _add(p, (0, -1, 0)), _add(p, (0, 1, 0))
        on_shelf = s.deck(below) or s.deck(above)
        if block == 'minecraft:iron_block' and not on_shelf:
            if s.name(above) == 'minecraft:iron_trapdoor' and not s.roofed(above):      # roof vent
                put(p, E + 'air_duct')
                put(above, E + 'vent_air_duct', facing='up')
            elif p[1] > 1 and s.air(below) and any(s.name(_add(p, d)) == block for d in SIDES.values()):   # half rolled shutter
                put(p, E + 'gray_corrugated_metal_plate')
            else:
                put(p, E + 'air_duct')
        elif block in CARGO:
            if 'axis' in props and props['axis'] != 'y':
                continue
            stacked = not s.air(below)
            open_top = s.air(above)
            # only loose cargo: a plank in a wall or a floor has neighbours above it or on most sides
            sides = sum(not s.air(_add(p, d)) for d in SIDES.values())
            if not stacked or (not on_shelf and block != 'minecraft:barrel' and (sides > 2 or p[1] < 1 or not open_top)):
                continue
            r = _roll(p)
            if on_shelf and open_top and r < 30:
                put(p, *AIR[:1])                      # gaps on the top shelves
            elif block == 'minecraft:barrel' and r >= 75:
                continue                              # a few barrels stay, so no stack is all one thing
            else:
                put(p, E + _pick(p, CRATES))
        elif block == 'minecraft:spruce_slab' and props.get('type') == 'top' and (s.name(below) in CARGO or s.name(above) in CARGO):
            put(p, D + 'iron_catwalk', layer='8', waterlogged='false')
        elif block == 'minecraft:deepslate_tile_slab' and props.get('type') == 'bottom' and s.air(below) and s.air(above) \
                and s.air(_add(p, (0, -2, 0))):
            put(p, D + 'iron_catwalk', layer='1', waterlogged='false')
        elif block == 'minecraft:deepslate_bricks':
            # a rack post: a column next to shelf boards becomes a thin steel upright
            column = [(p[0], y, p[2]) for y in range(p[1] - 4, p[1] + 5) if s.name((p[0], y, p[2])) == block]
            walls = sum(s.name(_add(p, d)) == block for d in SIDES.values())
            if walls == 0 and any(s.deck(_add(q, d)) for q in column for d in SIDES.values()):
                put(p, 'alekseyshordes:rusted_iron_bars', north='false', south='false', east='false', west='false', waterlogged='false')
        elif block == 'minecraft:gray_concrete' and p[1] > 1 and s.air(below) and s.air(above):
            for axis, d in (('x', (1, 0, 0)), ('z', (0, 0, 1))):
                if s.name(_add(p, d)) == block or s.name(_add(p, d, -1)) == block:
                    put(p, E + 'bolted_steel_beam' if _roll(p) < 20 else E + 'steel_beam', axis=axis)
                    break
        elif block == 'minecraft:ladder':
            put(p, E + 'rusty_wall_ladder', **props)
        elif block.endswith('_fence'):
            top = s.name(above)
            wood = block.split(':')[1][:-len('_fence')]
            if top.endswith('_pressure_plate') or top == 'minecraft:redstone_lamp':
                put(p, E + (wood if wood in CHAIR_WOOD else 'oak') + '_table', table_north='true', table_south='true',
                    table_east='true', table_west='true', waterlogged='false')
                if top == 'minecraft:redstone_lamp':
                    put(above, E + _pick(p, LAMPS) + '_table_lamp', lit='false')
                else:
                    put(above, *AIR[:1])

    if not new:
        return 0
    index = {(e['Name'], tuple(sorted(e.get('Properties', {}).items()))): i for i, e in enumerate(palette)}
    for b in blocks:
        p = tuple(int(v) for v in b['pos'])
        if p not in new:
            continue
        block, props = new[p]
        key = block, tuple(sorted(props.items()))
        if key not in index:
            index[key] = len(palette)
            palette.append({'Name': block, **({'Properties': props} if props else {})})
        b['state'] = Int(index[key])
    return len(new)
