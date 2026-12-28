"""Building kit for generated ruins: a grid with rotation, automatic connections, weathering, vehicles and .nbt output.

y = 0 is the ground surface layer (the block players stand on); basements use negative y.
Templates are placed without neighbour updates, so finish() works out pane, fence, wall and stair connections here.
"""
import json, math, os, random, sys
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
sys.path.append(os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'minecraft-builder', 'packs', 'horde'))
import nbtw, guards, perches, spots, scrap
from clutter import radius
from nbtw import Byte, Int, IntList, DoubleList

DATA_VERSION = 3955  # Minecraft 1.21.1
REPO = os.path.abspath(os.path.join(os.path.dirname(__file__), '../..'))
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
                d[key] = d[key].replace('left', '#').replace('right', 'left').replace('#', 'right')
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


def asleep(kind, yaw, tier='ruin'):
    return {'id': 'alekseyshordes:' + ('regular_' if kind in ('walker', 'runner', 'brute', 'screamer') else 'blighted_') + kind, 'PersistenceRequired': Byte(1), 'NoAI': Byte(1), 'Silent': Byte(1),
            'Rotation': [nbtw.Float(yaw), nbtw.Float(0)], 'Tags': ['den_sleeper', 'den_asleep', 'den_tier_' + tier, 'ah_landmark']}


class Kit:
    def __init__(self, name, seed=1):
        self.name = name
        self.prizes, self.routes, self.puzzles = set(), [], []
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

    def crate(self, x, y, z, kind):
        self.set(x, y, z, B('alekseyshordes:supply_crate', kind=kind), {'id': 'alekseyshordes:supply_crate'})

    def prize(self, p, name, facing='south'):
        """A container at the end of a jump or puzzle: always a good one, never downgraded."""
        self.place(p, name, facing)
        self.bent[tuple(p)] = {'id': 'alekseyshordes:supply_crate', 'Bonus': Int(1)}
        self.prizes.add(tuple(p))

    def place(self, p, name, facing):
        """A container from the loot system (perches.py)."""
        for q, i, props in perches.halves(p, name, facing):
            self.set(*q, B(i, **props), {'id': 'alekseyshordes:supply_crate'} if props.get('part') != 'right' else None)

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

    # ---- ruin
    def rubble(self, x, y, z, r, mats, h=2, dens=0.9):
        """A heap with a ragged round outline, highest in the middle."""
        r = radius(r)
        if not r: return
        for a in range(-r, r + 1):
            for c in range(-r, r + 1):
                d = math.hypot(a, c) + (self.noise(x + a, y, z + c, 2.0) - 0.5) * r * 0.9
                if d > r or self.rng.random() > dens: continue
                top = h * (1 - d / (r + 0.01))
                yy = y
                while not is_air(self.get(x + a, yy, z + c)) and yy < y + h: yy += 1
                for q in range(int(top)): self.set(x + a, yy + q, z + c, self.pick(mats))
                m = bid(self.pick(mats))
                sl = {'bricks': 'brick', 'stone_bricks': 'stone_brick', 'cobblestone': 'cobblestone', 'cracked_stone_bricks': 'stone_brick', 'tuff': 'tuff'}.get(m)
                if top - int(top) > 0.35 and self.supported(x + a, yy + int(top), z + c):
                    self.set(x + a, yy + int(top), z + c, B((sl or 'andesite') + '_slab', type='bottom'))

    def supported(self, x, y, z):
        return is_full(self.get(x, y - 1, z))

    @perches.damage
    def blast(self, x, y, z, r, keep=lambda x, y, z: False, rough=0.55):
        """Tears a ragged round hole. Returns what was removed."""
        out = []
        for (a, b, c), v in list(self.cells.items()):
            d = math.dist((a, b, c), (x, y, z)) + (self.noise(a, b, c, 2.2) - 0.5) * 2 * r * rough
            if d < r and not is_air(v) and not keep(a, b, c):
                out.append(v); self.set(a, b, c, AIR)
        return out

    @perches.damage
    def drop_floating(self):
        """Removes leftovers that no longer touch the ground through any neighbour."""
        solid = {p for p, b in self.cells.items() if not is_air(b)}
        lo = min(p[1] for p in solid)
        seen = {p for p in solid if p[1] <= max(0, lo)}
        todo = list(seen)
        while todo:
            x, y, z = todo.pop()
            for q in ((x + 1, y, z), (x - 1, y, z), (x, y + 1, z), (x, y - 1, z), (x, y, z + 1), (x, y, z - 1)):
                if q in solid and q not in seen:
                    seen.add(q); todo.append(q)
        for p in solid - seen: self.set(*p, AIR)
        return len(solid - seen)

    def vines(self, p=0.5, s=5.0, cut=0.6, box=None, length=6, skip=()):
        """Vines hang down outside walls in patches."""
        for (x, y, z), b in list(self.cells.items()):
            if y < 2 or not is_full(b) or bid(b) in skip or box and not (box[0] <= x <= box[3] and box[1] <= y <= box[4] and box[2] <= z <= box[5]): continue
            for d, (dx, dz) in DIRS.items():
                q = (x + dx, y, z + dz)
                if not is_air(self.get(*q)) or self.noise(*q, s) < cut or self.rng.random() > p: continue
                if not self.sky(q[0], y, q[2]): continue
                for h in range(self.rng.randint(1, length)):
                    if y - h < 1 or not is_air(self.get(q[0], y - h, q[2])) or bid(self.get(x, y - h, z)) in skip: break
                    if h and not is_full(self.get(x, y - h, z)) and self.rng.random() < 0.4: break
                    self.set(q[0], y - h, q[2], B('vine', **{OPP[d]: 'true'}))

    def sky(self, x, y, z, up=14):
        return all(is_air(self.get(x, y + i, z)) or bid(self.get(x, y + i, z)) == 'vine' for i in range(1, up))

    def shrub(self, x, y, z, r=1, leaf='oak_leaves', dens=0.8):
        for a in range(-r, r + 1):
            for c in range(-r, r + 1):
                for h in range(r + 1):
                    if a * a + c * c + h * h * 1.5 <= r * r + 0.6 and self.rng.random() < dens and is_air(self.get(x + a, y + h, z + c)) and (h or self.supported(x + a, y, z + c)):
                        self.set(x + a, y + h, z + c, B(leaf, persistent='true'))

    def tree(self, x, y, z, h=5, leaf='oak_leaves', log='oak_log', dead=False):
        for i in range(h): self.set(x, y + i, z, B(log, axis='y'))
        if dead:
            for i in range(2, h):
                if self.rng.random() < 0.55:
                    dx, dz = DIRS[self.rng.choice(ORDER)]
                    for q in range(1, self.rng.randint(2, 3)): self.set(x + dx * q, y + i, z + dz * q, B(log, axis='x' if dx else 'z'))
            return
        for a in range(-2, 3):
            for c in range(-2, 3):
                for b in range(h - 3, h + 2):
                    lim = 2.6 if b < h - 1 else 1.6
                    if math.hypot(a, c) <= lim - (0.4 if self.rng.random() < 0.3 else 0) and is_air(self.get(x + a, y + b, z + c)):
                        self.set(x + a, y + b, z + c, B(leaf, persistent='true'))

    def grow(self, p=0.12, on=('grass_block', 'dirt', 'coarse_dirt', 'podzol', 'rooted_dirt', 'moss_block'), s=5.0):
        """Weeds on open ground, denser in patches."""
        for (x, y, z), b in list(self.cells.items()):
            if bid(b) not in on or not is_air(self.get(x, y + 1, z)): continue
            n = self.noise(x, y, z, s)
            if self.rng.random() < p * (0.3 + 2.4 * n * n):
                r = self.rng.random()
                if bid(b) == 'coarse_dirt' and r < 0.4: self.set(x, y + 1, z, B('dead_bush'))
                elif r < 0.78: self.set(x, y + 1, z, B('short_grass'))
                elif r < 0.90: self.set(x, y + 1, z, B('fern'))
                elif is_air(self.get(x, y + 2, z)):
                    self.set(x, y + 1, z, B('tall_grass', half='lower')); self.set(x, y + 2, z, B('tall_grass', half='upper'))

    def pave(self, x0, z0, x1, z1, mat, worn, edge=0.0, y=0, s=5.0, cut=0.66, crack=None):
        """Ground: the base mix, then worn[0], worn[1]... towards the middle of each worn patch, and a ragged outline."""
        for x in range(x0, x1 + 1):
            for z in range(z0, z1 + 1):
                e = min(x - x0, x1 - x, z - z0, z1 - z)
                n = self.noise(x, 0, z, s)
                if edge and e < edge * 6 * (self.noise(x, 7, z, 4) - 0.2): continue
                deep = (n - cut) / (1 - cut) * len(worn) * 1.25 + self.rng.uniform(-.45, .45)
                if crack and abs(self.noise(x + 90, 0, z, 7) - 0.5) < crack: deep = max(deep, self.rng.uniform(0, 2.5))
                self.set(x, y, z, worn[min(int(deep), len(worn) - 1)] if deep > 0 and n > cut or crack and deep > 0.3 else self.pick(mat))

    def text(self, x, y, z, s, b, axis='x', gap=1, glyphs={}):
        """Pixel letters, 3 wide and 5 tall, read from the south (axis x) or the east (axis z, x fixed, going to -z)."""
        for ch in s:
            rows = glyphs[ch].split() if ch in glyphs else FONT.get(ch, ['000'] * 5)
            for r, row in enumerate(rows):
                for c, bit in enumerate(row):
                    if bit == '1': self.set(*((x + c, y + 4 - r, z) if axis == 'x' else (x, y + 4 - r, z - c)), self.pick(b))
            if axis == 'x': x += len(rows[0]) + gap
            else: z -= len(rows[0]) + gap

    def webs(self, box, p=0.25):
        for x in range(box[0], box[3] + 1):
            for y in range(box[1], box[4] + 1):
                for z in range(box[2], box[5] + 1):
                    if is_air(self.get(x, y, z)) and is_full(self.get(x, y + 1, z)):
                        n = sum(is_full(self.get(x + a, y, z + c)) for a, c in DIRS.values())
                        if n >= 2 and self.rng.random() < p: self.set(x, y, z, B('cobweb'))

    # ---- mobs
    def sleeper(self, x, y, z, kind='walker', tier='ruin'):
        """A zombie that stands asleep until it hears, sees or is hit by someone (sleep/Sleepers)."""
        self.ents.append((x + 0.5, y, z + 0.5, asleep(kind, self.rng.uniform(-180, 180), tier)))

    def sleepers(self, box, n, kinds=(('walker', 8), ('runner', 1)), indoor=False):
        """n sleepers on free floor inside a box."""
        pool = [k for k, w in kinds for _ in range(w)]
        spots = [(x, y, z) for x in range(box[0], box[3] + 1) for y in range(box[1], box[4] + 1) for z in range(box[2], box[5] + 1)
                 if self.standable(x, y, z) and not (indoor and self.sky(x, y, z))]
        self.rng.shuffle(spots)
        used = {(int(e[0] // 1), e[1], int(e[2] // 1)) for e in self.ents}
        for p in spots:
            if n <= 0: break
            if p in used: continue
            used.add(p); self.sleeper(*p, self.rng.choice(pool)); n -= 1

    def guard(self):
        """Every container gets a sleeper beside it (guards.py). Runs in finish()."""
        cell = lambda e: (math.floor(e[0]), math.floor(e[1]), math.floor(e[2]))
        idx = [i for i, e in enumerate(self.ents) if 'den_sleeper' in e[3].get('Tags', ())]
        moved, added = guards.post(self.cells, self.standable, [cell(self.ents[i]) for i in idx], self.name)
        for i, ((x, y, z), yaw) in moved.items():
            self.ents[idx[i]] = (x + 0.5, y, z + 0.5, {**self.ents[idx[i]][3], 'Rotation': [nbtw.Float(yaw), nbtw.Float(0)]})
        mix = [self.ents[i][3] for i in idx]
        for k, ((x, y, z), yaw) in enumerate(added):
            if mix: nbt = mix[k * 7 % len(mix)]
            else: nbt = asleep('walker', 0)
            self.ents.append((x + 0.5, y, z + 0.5, {**nbt, 'Rotation': [nbtw.Float(yaw), nbtw.Float(0)]}))
        idx = [i for i, e in enumerate(self.ents) if 'den_sleeper' in e[3].get('Tags', ())]
        keep = {idx[k] for k in guards.thin(self.cells, [cell(self.ents[i]) for i in idx], guards.SMALL_LANDMARK)}
        self.ents = [e for i, e in enumerate(self.ents) if i not in idx or i in keep]

    def standable(self, x, y, z):
        return (x, y - 1, z) in self.cells and is_full(self.get(x, y - 1, z)) and passable(self.get(x, y, z)) and passable(self.get(x, y + 1, z)) and bid(self.get(x, y, z)) != 'cobweb'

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
        perches.apply(self, self.place, lambda p: self.set(*p, AIR), self.name)
        self.guard()
        return self

    def unreachable(self):
        """Crates a player cannot walk, jump or climb to from outside. Closed iron doors count as walls."""
        def body(x, y, z):                      # can a body part be here?
            b = self.cells.get((x, y, z), AIR if y > 0 else B('dirt')); n = bid(b)
            if passable(b) or n in ('water', 'ladder', 'vine', 'scaffolding', 'cobweb', 'rail', 'wheat', 'carrots', 'potatoes') or n.endswith('_sign') or n.endswith('torch'): return True
            if n.endswith('_door'): return n != 'iron_door' or prop(b, 'open') == 'true'
            if n.endswith('trapdoor') or n.endswith('fence_gate'): return prop(b, 'open') == 'true' or 'iron' not in n
            return False
        climb = lambda x, y, z: bid(self.get(x, y, z)) in ('ladder', 'vine', 'scaffolding', 'water')
        tall = lambda x, y, z: bid(self.get(x, y, z)).endswith(('_fence', '_wall', 'iron_bars', '_pane'))
        fits = lambda x, y, z: body(x, y, z) and body(x, y + 1, z)
        lo, hi = self.bounds()
        lo, hi = (lo[0] - 1, lo[1], lo[2] - 1), (hi[0] + 1, hi[1] + 3, hi[2] + 1)
        start = (lo[0], 1, lo[2]); seen = {start}; todo = [start]
        while todo:
            x, y, z = todo.pop()
            nxt = []
            if climb(x, y, z) or climb(x, y - 1, z):
                nxt += [(x, y + 1, z), (x, y - 1, z)]
            if body(x, y - 1, z): nxt.append((x, y - 1, z))
            ground = not body(x, y - 1, z) or climb(x, y, z)
            for dx, dz in DIRS.values():
                nxt.append((x + dx, y, z + dz)) if ground or not body(x + dx, y - 1, z + dz) else None
                if ground and body(x, y + 2, z) and not body(x + dx, y, z + dz) and not tall(x + dx, y, z + dz): nxt.append((x + dx, y + 1, z + dz))
            for p in nxt:
                if p not in seen and all(lo[i] <= p[i] <= hi[i] for i in range(3)) and fits(*p): seen.add(p); todo.append(p)
        near = [(a, b, c) for a in range(-2, 3) for b in range(-2, 2) for c in range(-2, 3) if abs(a) + abs(c) <= 2]
        return [p for p, b in self.cells.items() if b[0].startswith('alekseyshordes:') and bid(b) in guards.CONTAINERS and dict(b[1]).get('part') != 'right' and p not in self.prizes and not any((p[0] + a, p[1] + b_, p[2] + c) in seen for a, b_, c in near)]

    def bounds(self):
        return tuple(min(p[i] for p in self.cells) for i in range(3)), tuple(max(p[i] for p in self.cells) for i in range(3))

    def problems(self):
        import view3d
        import puzzles
        return sorted({e for e in map(view3d.mesh.check, set(self.cells.values())) if e}) + puzzles.check(self)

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

    def preview(self, out, shots=None, keep=lambda x, y, z: True, margin=6):
        """Writes PNGs. Default: one view from the south-east and one from the north-west."""
        import view3d
        lo, hi = self.bounds()
        solid = [p for p, b in self.cells.items() if not is_air(b) and keep(*p)]
        lo = tuple(min(p[i] for p in solid) for i in range(3)); hi = tuple(max(p[i] for p in solid) + 1 for i in range(3))
        lo = (lo[0], max(lo[1], 0) if lo[1] < 0 and max(p[1] for p in solid) > 0 else lo[1], lo[2])
        shots = shots or [view3d.orbit(lo, hi, 35), view3d.orbit(lo, hi, 215)]
        for i, s in enumerate(shots):
            s.setdefault('out', f'{out}-{i}.png')
            if callable(s.get('make')): s.update(s.pop('make')(lo, hi))
        ents = [(x, y, z, float(n['Rotation'][0])) for x, y, z, n in self.ents if n['id'].startswith(('alekseyshordes:regular_', 'alekseyshordes:blighted_'))]
        view3d.shoot({p: b for p, b in self.cells.items()}, shots, ents, keep, 0 if margin else None, margin)
        return [s['out'] for s in shots]
