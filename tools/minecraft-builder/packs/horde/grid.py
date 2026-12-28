"""Voxel grid every builder draws into: editing, rotation, automatic connections and .nbt output. Generic (no pack blocks).

y = 0 is the ground surface layer (the block players stand on); basements use negative y.
Templates are placed without neighbour updates, so finish() works out pane, fence, wall and stair connections here.
"""
import json, math, os, random, sys
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import nbtw, spots, scrap
from nbtw import Byte, Int, IntList, DoubleList

DATA_VERSION = 3955  # Minecraft 1.21.1
DIRS = {'north': (0, -1), 'east': (1, 0), 'south': (0, 1), 'west': (-1, 0)}
ORDER = ['north', 'east', 'south', 'west']
OPP = {'north': 'south', 'south': 'north', 'east': 'west', 'west': 'east'}


def B(name, **props):
    if ':' not in name:
        name = 'minecraft:' + name
    return (name, tuple(sorted((k, str(v).lower()) for k, v in props.items())))


AIR = B('air')


def bid(b):
    return b[0].split(':')[1]


def prop(b, k, default=None):
    return dict(b[1]).get(k, default)


def with_(b, **props):
    d = dict(b[1]); d.update({k: str(v).lower() for k, v in props.items()})
    return (b[0], tuple(sorted(d.items())))


def turn(d, k):
    return ORDER[(ORDER.index(d) + k) % 4] if d in ORDER else d


def rot_block(b, k, mirror=False):
    """Turns a block state clockwise by k quarter turns (after an optional east-west mirror)."""
    if not b[1] or (k % 4 == 0 and not mirror):
        return b
    d = dict(b[1])
    f = lambda s: turn({'east': 'west', 'west': 'east'}.get(s, s) if mirror else s, k)
    if 'facing' in d: d['facing'] = f(d['facing'])
    if d.get('axis') in ('x', 'z') and k % 2: d['axis'] = 'z' if d['axis'] == 'x' else 'x'
    if 'rotation' in d:
        r = int(d['rotation'])
        d['rotation'] = str(((16 - r if mirror else r) + 4 * k) % 16)
    if any(s in d for s in ORDER):
        old = {s: d.pop(s) for s in ORDER if s in d}
        d.update({f(s): v for s, v in old.items()})
    if mirror:
        for key in ('hinge', 'shape', 'type'):
            if key in d:
                d[key] = d[key].translate(str.maketrans('', '')) if False else (d[key].replace('left', '#').replace('right', 'left').replace('#', 'right'))
    if 'orientation' in d:
        a, c = d['orientation'].split('_'); d['orientation'] = f'{f(a)}_{f(c)}'
    return (b[0], tuple(sorted(d.items())))


FONT = {k: v.split() for k, v in {
    'A': '010 101 111 101 101', 'B': '110 101 110 101 110', 'C': '011 100 100 100 011', 'D': '110 101 101 101 110', 'E': '111 100 110 100 111', 'F': '111 100 110 100 100',
    'G': '011 100 101 101 011', 'H': '101 101 111 101 101', 'I': '1 1 1 1 1', 'K': '101 101 110 101 101', 'L': '100 100 100 100 111', 'M': '10001 11011 10101 10001 10001',
    'N': '1001 1101 1011 1001 1001', 'O': '111 101 101 101 111', 'P': '110 101 110 100 100', 'R': '110 101 110 101 101', 'S': '011 100 010 001 110', 'T': '111 010 010 010 010',
    'U': '101 101 101 101 111', 'V': '101 101 101 101 010', 'W': '10001 10001 10101 11011 10001', 'X': '101 101 010 101 101', 'Y': '101 101 010 010 010', 'Z': '111 001 010 100 111',
    '0': '111 101 101 101 111', '1': '01 11 01 01 01', '2': '110 001 010 100 111', '3': '110 001 010 001 110', '4': '101 101 111 001 001', '5': '111 100 110 001 110',
    '6': '011 100 111 101 111', '7': '111 001 010 010 010', '8': '111 101 111 101 111', '9': '111 101 111 001 110', ' ': '00 00 00 00 00', '+': '000 010 111 010 000', '-': '000 000 111 000 000', '!': '1 1 1 0 1'}.items()}


# ---------------------------------------------------------------- noise
class Noise:
    """Smooth value noise in 0..1. Used so damage and growth come in patches, not in even speckle."""
    def __init__(self, seed):
        self.seed = seed

    def _v(self, x, y, z):
        h = (x * 374761393 + y * 668265263 + z * 2147483647 + self.seed * 1274126177) & 0xffffffff
        h = ((h ^ (h >> 13)) * 1274126177) & 0xffffffff
        return ((h ^ (h >> 16)) & 0xffff) / 65535

    def __call__(self, x, y=0, z=0, s=6.0):
        x, y, z = x / s, y / s, z / s
        i, j, k = math.floor(x), math.floor(y), math.floor(z)
        u, v, w = (t * t * (3 - 2 * t) for t in (x - i, y - j, z - k))
        t = 0
        for a in (0, 1):
            for b in (0, 1):
                for c in (0, 1):
                    t += self._v(i + a, j + b, k + c) * (u if a else 1 - u) * (v if b else 1 - v) * (w if c else 1 - w)
        return t


# ---------------------------------------------------------------- what connects to what
NOT_FULL = ('slab', 'stairs', 'fence', 'wall', 'pane', 'bars', 'door', 'carpet', 'button', 'lever', 'torch', 'sign', 'banner', 'chest', 'chain', 'rail',
            'ladder', 'vine', 'grass', 'fern', 'bush', 'sapling', 'leaves', 'cobweb', 'scaffolding', 'lantern', 'rod', 'pot', 'head', 'skull', 'anvil', 'hopper',
            'cauldron', 'bed', 'campfire', 'candle', 'plate', 'air', 'water', 'lava', 'grindstone', 'stonecutter', 'lectern', 'brewing_stand', 'bell', 'roots', 'lichen',
            'poppy', 'dandelion', 'cornflower', 'daisy', 'bluet', 'allium', 'tulip', 'wire', 'tripwire', 'repeater', 'comparator', 'daylight', 'conduit',
            'farmland', 'path', 'crop', 'snow', 'bamboo', 'cake', 'egg', 'wheat', 'carrots', 'potatoes', 'beetroots', 'stem', 'kelp', 'dripstone', 'azalea', 'lily', 'composter', 'spawner', 'enchanting')
FULL_ANYWAY = ('grass_block', 'snow_block', 'waxed_copper_block', 'bedrock', 'melon', 'pumpkin', 'red_nether_bricks', 'muddy_mangrove_roots', 'dripstone_block', 'nether_wart_block',
               'warped_wart_block')


def is_full(b):
    n = bid(b)
    if n in FULL_ANYWAY: return True
    if n.endswith('_slab') and prop(b, 'type') == 'double': return True
    return not any(w in n for w in NOT_FULL)


def is_air(b):
    return b[0] == 'minecraft:air'


def passable(b):
    n = bid(b)
    return n in ('air', 'cobweb', 'short_grass', 'fern', 'tall_grass', 'vine', 'dead_bush', 'glow_lichen', 'redstone_wire', 'poppy', 'dandelion', 'large_fern') or 'carpet' in n or 'button' in n or 'plate' in n


class Grid:
    def __init__(self, name, seed=1):
        self.name = name
        self.cells, self.bent, self.ents = {}, {}, []
        self.beds = set()      # truck beds: loot may stand there (spots.py)
        self.seals = {}        # closed doorways: access.seal(g, x, y, z, 'punch' or 'tool', facing)
        self.rng = random.Random(seed)
        self.noise = Noise(seed * 7 + 3)

    # ---- basic editing
    def set(self, x, y, z, b, nbt=None):
        self.cells[(x, y, z)] = b
        self.bent.pop((x, y, z), None)
        if nbt: self.bent[(x, y, z)] = nbt

    def get(self, x, y, z):
        return self.cells.get((x, y, z), AIR)

    def pick(self, b):
        """b may be a block, a list of blocks, or a function of the rng."""
        return self.rng.choice(b) if isinstance(b, list) else b(self.rng) if callable(b) else b

    def fill(self, x0, y0, z0, x1, y1, z1, b, only_air=False):
        for x in range(min(x0, x1), max(x0, x1) + 1):
            for y in range(min(y0, y1), max(y0, y1) + 1):
                for z in range(min(z0, z1), max(z0, z1) + 1):
                    if not only_air or is_air(self.get(x, y, z)):
                        self.set(x, y, z, self.pick(b))

    def clear(self, x0, y0, z0, x1, y1, z1):
        self.fill(x0, y0, z0, x1, y1, z1, AIR)

    def walls(self, x0, y0, z0, x1, y1, z1, b):
        for x in range(x0, x1 + 1):
            for z in range(z0, z1 + 1):
                if x in (x0, x1) or z in (z0, z1):
                    for y in range(y0, y1 + 1):
                        self.set(x, y, z, self.pick(b))

    def swap(self, frm, to, p=1.0, box=None, s=None, cut=0.5):
        """Replaces blocks named in frm. With s, only in noise patches of that size where noise > cut."""
        frm = [frm] if isinstance(frm, str) else frm
        for (x, y, z), b in list(self.cells.items()):
            if bid(b) not in frm or box and not (box[0] <= x <= box[3] and box[1] <= y <= box[4] and box[2] <= z <= box[5]):
                continue
            if s and self.noise(x, y, z, s) < cut: continue
            if self.rng.random() < p:
                t = self.pick(to)
                self.set(x, y, z, (t[0], b[1]) if b[1] and not t[1] else t)

    def paste(self, other, x, y, z, k=0, mirror=False, only_air=False):
        """Copies another kit in, turned clockwise by k quarter turns around its own 0, 0."""
        for (a, b, c), v in other.cells.items():
            if mirror: a = -a
            for _ in range(k % 4): a, c = -c, a
            p = (x + a, y + b, z + c)
            if only_air and not is_air(self.get(*p)): continue
            self.set(*p, rot_block(v, k % 4, mirror))
        for (a, b, c), n in other.bent.items():
            if mirror: a = -a
            for _ in range(k % 4): a, c = -c, a
            self.bent[(x + a, y + b, z + c)] = n
        for a, b, c in other.beds:
            if mirror: a = -a
            for _ in range(k % 4): a, c = -c, a
            self.beds.add((x + a, y + b, z + c))

    # ---- fittings
    def door(self, x, y, z, facing, kind='iron_door', open=False, hinge='left'):
        for h, half in ((0, 'lower'), (1, 'upper')):
            self.set(x, y + h, z, B(kind, facing=facing, half=half, hinge=hinge, open=open, powered='false'))

    def garden_bed(self, x0, y, z0, x1, z1, frame=None, fill=.85):
        """A farm bed with the mod's crops: soil at y, plants at y + 1. frame = a block around it (a raised bed; y is then
        above the ground), None for a patch in the ground. The game picks one crop per bed by H tier when it loads."""
        for x in range(x0, x1 + 1):
            for z in range(z0, z1 + 1):
                if frame and (x in (x0, x1) or z in (z0, z1)):
                    self.set(x, y, z, frame)
                    continue
                self.set(x, y, z, B('farmland', moisture=7))
                self.set(x, y + 1, z, B('alekseyshordes:garden_crop') if self.rng.random() < fill else AIR)

    def bed(self, x, y, z, facing, color='white'):
        dx, dz = DIRS[facing]
        for part, a, c in (('foot', x, z), ('head', x + dx, z + dz)):
            self.set(a, y, c, B(color + '_bed', facing=facing, part=part, occupied='false'), {'id': 'minecraft:bed'})

    def sign(self, x, y, z, facing, lines, wood='spruce', color='black', glow=False):
        msg = [json.dumps({'text': t}) for t in (list(lines) + [''] * 4)[:4]]
        side = {'messages': msg, 'color': color, 'has_glowing_text': Byte(glow)}
        back = {'messages': [json.dumps({'text': ''})] * 4, 'color': 'black', 'has_glowing_text': Byte(0)}
        nbt = {'id': 'minecraft:sign', 'front_text': side, 'back_text': back, 'is_waxed': Byte(1)}
        if isinstance(facing, int): self.set(x, y, z, B(wood + '_sign', rotation=facing), nbt)
        else: self.set(x, y, z, B(wood + '_wall_sign', facing=facing), nbt)

    def barrel(self, x, y, z, facing='up'):
        self.set(x, y, z, B('barrel', facing=facing, open='false'))

    def stair(self, x, y, z, kind, facing, half='bottom'):
        self.set(x, y, z, B(kind + '_stairs', facing=facing, half=half))

    def slab(self, x, y, z, kind, type='bottom'):
        self.set(x, y, z, B(kind + '_slab', type=type))

    def text(self, x, y, z, s, b, axis='x', gap=1):
        """Pixel letters, 3 wide and 5 tall, read from the south (axis x) or the east (axis z, x fixed, going to -z)."""
        for ch in s:
            rows = FONT.get(ch, ['000'] * 5)
            for r, row in enumerate(rows):
                for c, bit in enumerate(row):
                    if bit == '1': self.set(*((x + c, y + 4 - r, z) if axis == 'x' else (x, y + 4 - r, z - c)), self.pick(b))
            if axis == 'x': x += len(rows[0]) + gap
            else: z -= len(rows[0]) + gap

    # ---- finish
    def sturdy(self, x, y, z, side):
        b = self.get(x, y, z)
        if bid(b).endswith('leaves'): return False
        if is_full(b): return True
        if bid(b).endswith('_stairs'): return prop(b, 'facing') == side
        return False

    def connect(self):
        c = self.cells
        for (x, y, z), b in list(c.items()):
            n = bid(b)
            pane, fence, wall = n.endswith('_pane') or n == 'iron_bars', n.endswith('_fence'), n.endswith('_wall') or n.endswith('_walls')
            if not (pane or fence or wall): continue
            d = {}
            for s, (dx, dz) in DIRS.items():
                q = (x + dx, y, z + dz); o = self.get(*q); m = bid(o)
                gate = m.endswith('_fence_gate') and prop(o, 'facing') in (turn(s, 1), turn(s, 3))
                ok = self.sturdy(*q, OPP[s])
                if pane: ok = ok or m.endswith('_pane') or m == 'iron_bars' or m.endswith('_wall') or m == 'glass' or m.endswith('_glass')
                if fence: ok = ok or gate or m.endswith('_fence') and (m == 'nether_brick_fence') == (n == 'nether_brick_fence')
                if wall: ok = ok or gate or m.endswith('_wall') or m.endswith('_pane') or m == 'iron_bars'
                d[s] = ok
            if wall:
                up = self.get(x, y + 1, z); au = bid(up)
                cover = is_full(up) or au.endswith('_slab') and prop(up, 'type') == 'bottom'
                line = d['north'] == d['south'] and d['east'] == d['west'] and d['north'] != d['east']
                post = not line or au.endswith('_wall') and prop(up, 'up', 'true') == 'true' or any(w in au for w in ('torch', 'lantern', 'fence', 'rod', 'bars'))
                self.cells[(x, y, z)] = with_(b, up=post, **{s: ('tall' if cover or au.endswith('_wall') else 'low') if v else 'none' for s, v in d.items()})
            else:
                self.cells[(x, y, z)] = with_(b, **d)
        for (x, y, z), b in list(c.items()):
            if bid(b).endswith('_stairs') and prop(b, 'shape') is None:
                self.cells[(x, y, z)] = with_(b, shape=self.stair_shape(x, y, z, b))

    def stair_shape(self, x, y, z, b):
        f, half = prop(b, 'facing'), prop(b, 'half', 'bottom')
        same = lambda o: bid(o).endswith('_stairs') and prop(o, 'half', 'bottom') == half

        def free(side):
            dx, dz = DIRS[side]; o = self.get(x + dx, y, z + dz)
            return not same(o) or prop(o, 'facing') != f
        dx, dz = DIRS[f]
        o = self.get(x + dx, y, z + dz)
        if same(o) and prop(o, 'facing') in (turn(f, 1), turn(f, 3)) and free(OPP[prop(o, 'facing')]):
            return 'outer_left' if prop(o, 'facing') == turn(f, 3) else 'outer_right'
        o = self.get(x - dx, y, z - dz)
        if same(o) and prop(o, 'facing') in (turn(f, 1), turn(f, 3)) and free(prop(o, 'facing')):
            return 'inner_left' if prop(o, 'facing') == turn(f, 3) else 'inner_right'
        return 'straight'

    def tidy(self):
        """Plants, vines and wall fittings that lost their support go away."""
        for (x, y, z), b in list(self.cells.items()):
            n = bid(b)
            under = self.get(x, y - 1, z)
            if n in ('short_grass', 'fern', 'dead_bush', 'poppy', 'dandelion', 'tall_grass', 'large_fern') and prop(b, 'half') != 'upper':
                if bid(under) not in ('grass_block', 'dirt', 'coarse_dirt', 'podzol', 'rooted_dirt', 'moss_block', 'farmland', 'mud'): self.set(x, y, z, AIR)
            elif 'half' in dict(b[1]) and prop(b, 'half') == 'upper' and bid(under) != n: self.set(x, y, z, AIR)
            elif n.endswith('_wall_sign') or n in ('ladder',) or n.endswith('_wall_banner') or n in ('wall_torch', 'redstone_wall_torch'):
                dx, dz = DIRS[prop(b, 'facing')]
                if is_air(self.get(x - dx, y, z - dz)): self.set(x, y, z, AIR)
            elif n.endswith('_carpet') and is_air(under): self.set(x, y, z, AIR)

    def finish(self, headroom=6):
        self.tidy()
        self.connect()
        # clear the air over the footprint, so hills and trees do not poke into the ruin
        top = max(y for (_, y, _), b in self.cells.items() if not is_air(b))
        cols = {(x, z) for (x, y, z), b in self.cells.items() if not is_air(b)}
        for x, z in cols:
            peak = max(y for y in range(-40, top + 1) if not is_air(self.get(x, y, z)))
            for y in range(1, min(top, max(peak + 3, headroom)) + 1):
                self.cells.setdefault((x, y, z), AIR)
        return self

    def bounds(self):
        return tuple(min(p[i] for p in self.cells) for i in range(3)), tuple(max(p[i] for p in self.cells) for i in range(3))

    def write(self, path, markers=()):
        """Writes the template. Returns (size, layers below the ground surface)."""
        lo, hi = self.bounds()
        cells, bent = spots.mark(self, lo, [hi[i] - lo[i] + 1 for i in range(3)])
        pal, idx, blocks = [], {}, []
        for (x, y, z), b in sorted(cells.items(), key=lambda kv: (kv[0][1], kv[0][2], kv[0][0])):
            if b not in idx:
                idx[b] = len(pal)
                e = {'Name': b[0]}
                if b[1]: e['Properties'] = dict(b[1])
                pal.append(e)
            e = {'state': Int(idx[b]), 'pos': IntList([x - lo[0], y - lo[1], z - lo[2]])}
            if (x, y, z) in bent: e['nbt'] = bent[(x, y, z)]
            blocks.append(e)
        ents = [{'pos': DoubleList([x - lo[0], float(y - lo[1]), z - lo[2]]), 'blockPos': IntList([math.floor(x) - lo[0], y - lo[1], math.floor(z) - lo[2]]), 'nbt': n}
                for x, y, z, n in self.ents]
        size = [hi[i] - lo[i] + 1 for i in range(3)]
        scrap.swap(pal, blocks, os.path.basename(path))
        os.makedirs(os.path.dirname(path), exist_ok=True)
        nbtw.write(path, {'DataVersion': Int(DATA_VERSION), 'size': IntList(size), 'palette': pal, 'blocks': blocks, 'entities': ents})
        return size, -lo[1]
