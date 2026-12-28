"""Building kit for the ruined town: a grid with roles, roofs, windows, furniture, cars and decay.

A lot has its street side at the south (highest z). y=0 is the ground layer, y=1 the first block above it.
Every cell can carry a role ('wall', 'roof', 'glass', 'floor', 'furn', 'ground'), which the decay passes use.
"""
import math, os, random, sys

sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), '..'))
sys.path += [os.path.join(os.path.dirname(os.path.abspath(__file__)), p) for p in ('../..', '../../minecraft-builder/packs/horde')]
import nbtw, access, guards, perches, spots, scrap
from access import seal
from clutter import CLUTTER
from nbtw import Int, IntList, DoubleList, Byte

DATA_VERSION = 3955  # Minecraft 1.21.1
DIRS = {'north': (0, -1), 'east': (1, 0), 'south': (0, 1), 'west': (-1, 0)}
RING = ['north', 'east', 'south', 'west']
AIR = ('minecraft:air', ())


def B(name, **props):
    if ':' not in name: name = 'minecraft:' + name
    return (name, tuple(sorted((k, str(v).lower()) for k, v in props.items())))


def cw(f, n=1): return RING[(RING.index(f) + n) % 4]
def opp(f): return cw(f, 2)
def nm(b): return b[0].split(':')[1]
def with_(b, **p): return B(b[0], **{**dict(b[1]), **p})


class Noise:
    """Smooth value noise, 0..1."""
    def __init__(self, seed, size=4.0):
        self.seed, self.size = seed, size

    def _h(self, x, y, z):
        h = (x * 374761393 + y * 668265263 + z * 2147483647 + self.seed * 1274126177) & 0xffffffff
        h = ((h ^ (h >> 13)) * 1274126177) & 0xffffffff
        return ((h ^ (h >> 16)) & 0xffff) / 65535

    def __call__(self, x, y=0, z=0):
        x, y, z = x / self.size, y / self.size, z / self.size
        i, j, k = math.floor(x), math.floor(y), math.floor(z)
        f = [t * t * (3 - 2 * t) for t in (x - i, y - j, z - k)]
        v = 0
        for a in (0, 1):
            for b in (0, 1):
                for c in (0, 1):
                    v += self._h(i + a, j + b, k + c) * (f[0] if a else 1 - f[0]) * (f[1] if b else 1 - f[1]) * (f[2] if c else 1 - f[2])
        return v


SOFT = ('air', 'glass', 'fence', '_wall', 'pane', 'bars', 'stairs', 'slab', 'door', 'carpet', 'button', 'plate', 'torch', 'lantern',
        'vine', 'grass', 'fern', 'bush', 'flower', 'web', 'sign', 'banner', 'head', 'skull', 'bed', 'candle', 'chain', 'rail', 'ladder',
        'leaves', 'sapling', 'lever', 'wire', 'hook', 'cauldron', 'hopper', 'anvil', 'campfire', 'chest', 'pot', 'rod', 'roots', 'lichen',
        'poppy', 'dandelion', 'bell', 'stand', 'grindstone', 'stonecutter', 'lectern', 'enchanting', 'jigsaw', 'water', 'path', 'snow',
        'coral', 'bamboo', 'cane', 'mushroom', 'azalea', 'farmland', 'wheat', 'crop', 'scaffolding', 'cake', 'composter', 'petals', 'daisy',
        'bluet', 'tulip', 'orchid', 'cornflower', 'peony', 'lilac', 'amethyst_cluster', 'conduit', 'candle', 'frogspawn', 'tripwire')
HARD = ('bookshelf', 'grass_block', 'bamboo_block', 'bamboo_planks', 'bamboo_mosaic', 'snow_block', 'mushroom_block', 'mushroom_stem', 'bedrock',
        'potted_x', 'spruce_wood')


def solid(b):
    """True for a full cube that fences, panes and walls connect to."""
    n = nm(b)
    if n in HARD or n.startswith('chiseled') or n.endswith('_planks'): return True
    if n.endswith('_slab') and dict(b[1]).get('type') == 'double': return True
    return not any(s in n for s in SOFT)


class Grid:
    def __init__(self, w, h, d, seed=0):
        self.W, self.H, self.D = w, h, d
        self.cells, self.role, self.bent = {}, {}, {}
        self.seals = {}        # {cell: access.PUNCH or access.TOOL}: closed doorways, see seal()
        self.blocked = set()   # floor cells of the rooms behind them
        self.rng = random.Random(seed)
        self.seed = seed
        self.roofs = []
        self.keep = set()      # cells that decay must not touch (jigsaws, crates, signs)
        self.jig = []
        self.beds = set()      # truck beds: loot may stand there (spots.py)
        self.ents = []
        self.loose = False     # True for props without their own ground layer
        self.rooms = []        # (x0, y, z0, x1, z1), y = first air layer

    # ---- basics
    def set(self, x, y, z, b, role=None, nbt=None):
        if not (0 <= x < self.W and 0 <= y < self.H and 0 <= z < self.D): return
        if isinstance(b, str): b = B(b)
        p = (x, y, z)
        self.cells[p] = b
        self.bent.pop(p, None)
        if nbt: self.bent[p] = nbt
        if role: self.role[p] = role
        else: self.role.pop(p, None)

    def get(self, x, y, z): return self.cells.get((x, y, z), B('stone') if self.loose and y == 0 else AIR)
    def empty(self, x, y, z): return nm(self.get(x, y, z)) == 'air'

    def fill(self, x0, y0, z0, x1, y1, z1, b, role=None):
        for x in range(min(x0, x1), max(x0, x1) + 1):
            for y in range(min(y0, y1), max(y0, y1) + 1):
                for z in range(min(z0, z1), max(z0, z1) + 1):
                    self.set(x, y, z, b(x, y, z) if callable(b) else b, role)

    def walls(self, x0, y0, z0, x1, y1, z1, b, role='wall'):
        for y in range(y0, y1 + 1):
            for x in range(x0, x1 + 1):
                for z in range(z0, z1 + 1):
                    if x in (x0, x1) or z in (z0, z1): self.set(x, y, z, b(x, y, z) if callable(b) else b, role)

    def pick(self, *bs):
        return self.rng.choice(bs)

    # ---- roofs: every prism adds to one height field, so wings and dormers join cleanly
    def roof(self, x0, z0, x1, z1, y, axis='x', pitch=2, kind='gable'):
        """Eave rectangle (overhang included). y = height of the lowest roof block. pitch 2 = stairs, 1 = slabs."""
        self.roofs.append((x0, z0, x1, z1, y, axis, pitch, kind))

    def _roof_at(self, r, x, z):
        x0, z0, x1, z1, y, axis, pitch, kind = r
        if not (x0 <= x <= x1 and z0 <= z <= z1): return None
        sides = {'west': x - x0, 'east': x1 - x, 'north': z - z0, 'south': z1 - z}
        if kind == 'gable': use = ('north', 'south') if axis == 'x' else ('west', 'east')
        elif kind == 'hip': use = RING
        else: use = (kind,)  # shed: name of the low side
        low = min(use, key=lambda s: sides[s])
        d = sides[low]
        ridge = sum(1 for s in use if sides[s] == d) > 1 and opp(low) in use and sides[opp(low)] == d
        return y * 2 + d * pitch + (1 if pitch == 1 else 2 if not ridge else 1), d, low, ridge, r

    def roof_cell(self, x, z):
        best = None
        for r in self.roofs:
            c = self._roof_at(r, x, z)
            if c and (best is None or c[0] > best[0]): best = c
        return best

    def build_roof(self, mat, wall=None, footprint=(), under=None):
        """mat: material stem such as 'deepslate_tile' (stairs and slab). wall: block for gable ends above `footprint` rects
        (x0, z0, x1, z1, top y of the wall)."""
        stairs, slab = mat + '_stairs', mat + '_slab'
        top = {}
        for x in range(self.W):
            for z in range(self.D):
                c = self.roof_cell(x, z)
                if not c: continue
                h, d, low, ridge, r = c
                y, pitch = r[4], r[6]
                if pitch == 2:
                    yy = y + d
                    self.set(x, yy, z, B(slab, type='bottom') if ridge else B(stairs, facing=opp(low), half='bottom', shape='straight'), 'roof')
                else:
                    yy = y + d // 2
                    self.set(x, yy, z, B(slab, type='double' if d % 2 else 'bottom'), 'roof')
                top[(x, z)] = yy
        for (x0, z0, x1, z1, wy) in footprint:
            for x in range(x0, x1 + 1):
                for z in range(z0, z1 + 1):
                    if (x in (x0, x1) or z in (z0, z1)) and (x, z) in top:
                        for y in range(wy + 1, top[(x, z)]):
                            if self.empty(x, y, z): self.set(x, y, z, wall(x, y, z) if callable(wall) else wall, 'wall')
        self.top = top
        return top

    # ---- openings
    def ledge(self, block, side, half):
        """A sill or lintel given by name: stairs and slabs get the right shape, full blocks stay as they are."""
        if not isinstance(block, str): return block
        name = block.split(':')[-1]
        if name.endswith('_stairs') or name in ('oak', 'spruce', 'birch', 'dark_oak', 'brick', 'stone_brick', 'deepslate_brick', 'deepslate_tile', 'quartz_block'):
            name = name if name.endswith('_stairs') else name.replace('_block', '') + '_stairs'
            return B(name, facing=opp(side), half=half, shape='straight')
        if name.endswith('_slab'): return B(name, type=half)
        if name.endswith('_trapdoor'): return B(name, facing=side, half=half, open=False)
        return B(name)

    def door(self, x, y, z, f, mat='oak', hinge='left', open=False):
        """f = the way you walk when you go in."""
        mat = mat.removesuffix('_door')
        for h, yy in (('lower', y), ('upper', y + 1)):
            self.set(x, yy, z, B(mat + '_door', facing=f, half=h, hinge=hinge, open=open, powered=False), 'door')

    def window(self, x, y, z, w, h, side, state='ok', shutters=None, sill=None, glass='glass_pane', head=None):
        """Window in the wall on `side` of the house. (x, z) = its lowest corner; runs along the wall. side = outward direction.
        state: ok, broken, boarded, bars."""
        dx, dz = (1, 0) if side in ('north', 'south') else (0, 1)
        ox, oz = DIRS[side]
        if shutters: shutters = shutters.removesuffix('_trapdoor')
        for i in range(w):
            for j in range(h):
                p = (x + dx * i, y + j, z + dz * i)
                b, role = B(glass), 'glass'
                if state == 'broken' and self.rng.random() < .55: b, role = AIR, None
                if state == 'boarded':
                    b = self.rng.choice([B('spruce_slab', type='bottom'), B('spruce_slab', type='top'), B('spruce_planks'), B('oak_planks'),
                                         B('spruce_trapdoor', facing=side, half='bottom', open=True)])
                    role = 'board'
                if state == 'bars': b = B('iron_bars')
                self.set(*p, b, role)
            if sill:
                q = (x + dx * i + ox, y - 1, z + dz * i + oz)
                if self.empty(*q): self.set(*q, self.ledge(sill, side, 'top'), 'trim')
            if head:
                q = (x + dx * i + ox, y + h, z + dz * i + oz)
                if self.empty(*q): self.set(*q, self.ledge(head, side, 'bottom'), 'trim')
        if shutters:
            for i in (-1, w):
                for j in range(h):
                    q = (x + dx * i + ox, y + j, z + dz * i + oz)
                    if self.empty(*q) and not (state != 'ok' and self.rng.random() < .3):
                        self.set(*q, B(shutters + '_trapdoor', facing=side, half='bottom', open=True), 'trim')

    # ---- furniture. f = the direction the piece faces (into the room)
    def at(self, x, z, f, right=0, fwd=0):
        r, d = DIRS[cw(f, 3)], DIRS[f]
        return x + r[0] * right + d[0] * fwd, z + r[1] * right + d[1] * fwd

    def furn(self, x, y, z, b, nbt=None):
        self.set(x, y, z, b, 'furn', nbt)

    def seat(self, x, y, z, f, mat='oak'):
        mat = mat.removesuffix('_stairs').removesuffix('_slab').removesuffix('_planks')
        self.furn(x, y, z, B(mat + '_stairs', facing=opp(f), half='bottom', shape='straight'))

    def sofa(self, x, y, z, f, n=3, mat='andesite', arms='spruce'):
        """x, z = the middle of the seat row; armrests at both ends."""
        a = -(n // 2)
        for i in range(n):
            px, pz = self.at(x, z, f, a + i)
            self.seat(px, y, pz, f, mat)
        for i, s in ((a - 1, 1), (a + n, 3)):
            px, pz = self.at(x, z, f, i)
            if self.empty(px, y, pz):
                self.furn(px, y, pz, B(arms + '_trapdoor', facing=cw(f, 1 if i < 0 else 3), half='bottom', open=True))

    def table(self, x, y, z, mat='spruce', cloth=None):
        self.furn(x, y, z, B(mat + '_fence'))
        self.furn(x, y + 1, z, B(cloth + '_carpet') if cloth else B(mat + '_pressure_plate'))

    def bed(self, x, y, z, f, color='red'):
        """x, z = the pillow end; f = from pillow to foot."""
        px, pz = self.at(x, z, f, 0, 1)
        self.furn(x, y, z, B(color + '_bed', facing=opp(f), part='head', occupied=False))
        self.furn(px, y, pz, B(color + '_bed', facing=opp(f), part='foot', occupied=False))

    def counter(self, x, y, z, f, items, top='smooth_quartz', upper='spruce'):
        """Kitchen row going right from (x, z). Letters: c cabinet, d drawers, s sink, o oven, f fridge, . gap; upper cabinets above."""
        for i, k in enumerate(items):
            px, pz = self.at(x, z, f, i)
            if k == '.': continue
            if k == 'f':
                self.furn(px, y, pz, B('white_concrete'))
                self.furn(px, y + 1, pz, B('white_concrete'))
                fx, fz = self.at(px, pz, f, 0, 1)
                self.furn(fx, y + 1, fz, B('iron_trapdoor', facing=f, half='bottom', open=True, powered=False))
                self.furn(fx, y, fz, B('iron_trapdoor', facing=f, half='bottom', open=True, powered=False))
                continue
            self.furn(px, y, pz, {'c': B(top), 'd': B('barrel', facing=f, open=False), 's': B('water_cauldron', level=1) if self.rng.random() < .4 else B('cauldron'),
                                  'o': B('smoker', facing=f, lit=False)}[k])
            if k == 's':
                self.furn(px, y + 1, pz, B('tripwire_hook', facing=f, attached=False, powered=False))
            elif upper and k != 'o':
                self.furn(px, y + 2, pz, B(upper + '_trapdoor', facing=f, half='top', open=True) if self.rng.random() < .15
                          else B(upper + '_stairs', facing=opp(f), half='top', shape='straight'))
            elif k == 'o':
                self.furn(px, y + 2, pz, B('iron_trapdoor', facing=f, half='top', open=False, powered=False))

    def toilet(self, x, y, z, f):
        self.furn(x, y, z, B('quartz_stairs', facing=opp(f), half='bottom', shape='straight'))
        bx, bz = self.at(x, z, f, 0, -1)
        if self.empty(x, y + 1, z): self.furn(x, y + 1, z, B('stone_button', face='wall', facing=f, powered=False) if solid(self.get(bx, y + 1, bz)) else AIR)

    def sink(self, x, y, z, f):
        self.furn(x, y, z, B('cauldron'))
        self.furn(x, y + 1, z, B('tripwire_hook', facing=f, attached=False, powered=False))

    def tv(self, x, y, z, f, w=3, mat='dark_oak'):
        for i in range(w):
            px, pz = self.at(x, z, f, i - w // 2)
            self.furn(px, y, pz, B(mat + '_slab', type='top') if i != w // 2 else B('barrel', facing=f, open=False))
            self.furn(px, y + 1, pz, B('black_stained_glass_pane'))

    def books(self, x, y, z, f, w=2, h=3):
        for i in range(w):
            for j in range(h):
                px, pz = self.at(x, z, f, i)
                slots = {f'slot_{k}_occupied': self.rng.random() < .5 for k in range(6)}
                self.furn(px, y + j, pz, B('bookshelf') if self.rng.random() < .45 else B('chiseled_bookshelf', facing=f, **slots))

    def lamp(self, x, y, z, mat='spruce'):
        self.furn(x, y, z, B(mat + '_fence'))
        self.furn(x, y + 1, z, B('redstone_lamp', lit=False))

    def rug(self, x0, y, z0, x1, z1, color, border=None):
        for x in range(x0, x1 + 1):
            for z in range(z0, z1 + 1):
                if self.empty(x, y, z) and self.rng.random() > .06:
                    e = border and (x in (x0, x1) or z in (z0, z1))
                    self.furn(x, y, z, B((border if e else color) + '_carpet'))

    def crate(self, x, y, z, kind):
        self.set(x, y, z, B('alekseyshordes:supply_crate', kind=kind), 'crate')
        self.keep.add((x, y, z))

    def sign(self, x, y, z, f, lines, mat='oak', color='black', glow=False, standing=False, hanging=False):
        lines = (list(lines) + ['', '', '', ''])[:4]
        txt = {'messages': ['"%s"' % l.replace('\\', '\\\\').replace('"', '\\"') for l in lines], 'color': color, 'has_glowing_text': Byte(glow)}
        blank = {'messages': ['""'] * 4, 'color': 'black', 'has_glowing_text': Byte(0)}
        if standing: b = B(mat + '_sign', rotation=RING.index(f) * 4 + 8 & 15)
        elif hanging: b = B(mat + '_wall_hanging_sign', facing=f)
        else: b = B(mat + '_wall_sign', facing=f)
        self.set(x, y, z, b, 'sign', {'id': 'minecraft:hanging_sign' if hanging else 'minecraft:sign', 'front_text': txt, 'back_text': blank, 'is_waxed': Byte(1)})
        self.keep.add((x, y, z))

    def blood(self, x, y, z, n=5):
        """A smear of dark red dust from (x, z) outwards."""
        for _ in range(n):
            if self.empty(x, y, z) and solid(self.get(x, y - 1, z)):
                self.set(x, y, z, B('redstone_wire', power=0, **{d: self.rng.choice(['side', 'side', 'none']) for d in RING}), 'mess')
            d = DIRS[self.rng.choice(RING)]
            x, z = x + d[0], z + d[1]

    def body(self, x, y, z, f='south'):
        self.set(x, y, z, B('skeleton_skull', rotation=self.rng.randrange(16), powered=False), 'mess')
        px, pz = self.at(x, z, f, 0, 1)
        if self.empty(px, y, pz): self.set(px, y, pz, B('redstone_wire', power=0, north='side', south='side', east='side', west='side'), 'mess')

    # ---- nature and yards
    def ground(self, kind='grass', x0=0, z0=0, x1=None, z1=None):
        n = Noise(self.seed + 5, 5)
        for x in range(x0, (self.W - 1 if x1 is None else x1) + 1):
            for z in range(z0, (self.D - 1 if z1 is None else z1) + 1):
                v = n(x, 0, z) + self.rng.uniform(-.08, .08)
                self.set(x, 0, z, B('coarse_dirt') if v > .74 else B('podzol', snowy=False) if v > .69 else B('grass_block', snowy=False), 'ground')

    def garden_bed(self, x0, y, z0, x1, z1, frame=None, fill=.85):
        """A farm bed with the mod's crops: soil at y, plants at y + 1. frame = a block around it (a raised bed; y is then
        above the ground), None for a patch in the ground. The game picks one crop per bed by H tier when it loads."""
        for x in range(x0, x1 + 1):
            for z in range(z0, z1 + 1):
                if frame and (x in (x0, x1) or z in (z0, z1)):
                    self.set(x, y, z, frame, 'trim')
                    continue
                self.set(x, y, z, B('farmland', moisture=7), 'core')
                self.set(x, y + 1, z, B('alekseyshordes:garden_crop') if self.rng.random() < fill else AIR, 'plant')

    def plants(self, density=.3, x0=0, z0=0, x1=None, z1=None):
        """Tall grass, weeds and bushes on open grass."""
        n = Noise(self.seed + 9, 4)
        for x in range(x0, (self.W - 1 if x1 is None else x1) + 1):
            for z in range(z0, (self.D - 1 if z1 is None else z1) + 1):
                g = nm(self.get(x, 0, z))
                if not self.empty(x, 1, z) or self.role.get((x, 0, z)) != 'ground' or g not in ('grass_block', 'coarse_dirt', 'podzol', 'dirt', 'moss_block'): continue
                if (x, 1, z) in self.keep: continue
                r = self.rng.random() / max(.01, density) / (.4 + 1.2 * n(x, 0, z))
                if g == 'coarse_dirt':
                    if r < .25: self.set(x, 1, z, B('dead_bush'), 'plant')
                elif r < .12 and self.empty(x, 2, z):
                    k = self.rng.choice(['tall_grass', 'tall_grass', 'large_fern'])
                    self.set(x, 1, z, B(k, half='lower'), 'plant'); self.set(x, 2, z, B(k, half='upper'), 'plant')
                elif r < .8: self.set(x, 1, z, B('short_grass'), 'plant')
                elif r < .9: self.set(x, 1, z, B('fern'), 'plant')
                elif r < .94: self.set(x, 1, z, B(self.rng.choice(['dandelion', 'oxeye_daisy', 'azure_bluet', 'poppy'])), 'plant')

    def bush(self, x, z, y=1, kind='oak', h=1):
        for j in range(h): self.set(x, y + j, z, B(kind + '_leaves', persistent=True, distance=7, waterlogged=False), 'plant')

    def tree(self, x, z, h=6, r=2, wood='oak', dead=False, y=1):
        """Rounded yard tree with a few branches."""
        for j in range(h): self.set(x, y + j, z, B(wood + '_log', axis='y'), 'tree')
        for _ in range(3 if dead else 2):
            d = self.rng.choice(RING)
            j = self.rng.randint(h // 2, h - 1)
            for i in range(1, 2 + (h > 6 or dead)):
                q = (x + DIRS[d][0] * i, y + j + (i > 1), z + DIRS[d][1] * i)
                if self.empty(*q): self.set(*q, B(wood + '_log', axis='x' if DIRS[d][0] else 'z'), 'tree')
        if dead: return
        for a in range(-r - 1, r + 2):
            for b in range(-r - 1, r + 2):
                for j in range(-2, r + 1):
                    v = (a * a + b * b) / (r + .4) ** 2 + (j * j) / (r * .85) ** 2 + self.rng.uniform(-.15, .25)
                    q = (x + a, y + h - 1 + j, z + b)
                    if v < 1.05 and self.empty(*q):
                        self.set(*q, B(wood + '_leaves', persistent=True, distance=7, waterlogged=False), 'tree')

    def fence_line(self, x0, z0, x1, z1, b='oak_fence', gaps=.08, y=1, post=None):
        n = max(abs(x1 - x0), abs(z1 - z0))
        for i in range(n + 1):
            x, z = x0 + (x1 - x0) * i // max(n, 1), z0 + (z1 - z0) * i // max(n, 1)
            if not self.empty(x, y, z) and self.role.get((x, y, z)) != 'plant': continue
            if self.rng.random() < gaps: continue
            self.set(x, y, z, B(b) if isinstance(b, str) else b, 'fence')
            if post and i % 4 == 0: self.set(x, y + 1, z, post, 'fence')

    # ---- jigsaws
    def jigsaw(self, x, y, z, facing, name, target, pool, final='minecraft:air', joint='aligned', top='north'):
        """`top` matters for connectors facing up or down: with joint 'aligned' both tops end up on the same side."""
        o = f'{facing}_{top}' if facing in ('up', 'down') else facing + '_up'
        self.set(x, y, z, B('jigsaw', orientation=o), 'jigsaw',
                 {'id': 'minecraft:jigsaw', 'name': name, 'target': target, 'pool': pool, 'final_state': final, 'joint': joint,
                  'selection_priority': Int(0), 'placement_priority': Int(0)})
        self.keep.add((x, y, z))
        self.jig.append((x, y, z))

    # ---- finish: neighbour-dependent states
    def connect(self):
        c = self.cells
        for (x, y, z), b in list(c.items()):
            n, p = nm(b), dict(b[1])
            side = {d: c.get((x + v[0], y, z + v[1]), AIR) for d, v in DIRS.items()}
            if n.endswith('_fence') or n.endswith('_pane') or n == 'iron_bars':
                fam = lambda o: (nm(o).endswith('_fence') and (n == 'nether_brick_fence') == (nm(o) == 'nether_brick_fence')) if n.endswith('_fence') \
                    else nm(o).endswith('_pane') or nm(o) == 'iron_bars' or nm(o).endswith('_wall')
                for d, o in side.items():
                    gate = nm(o).endswith('fence_gate') and n.endswith('_fence') and dict(o[1])['facing'] in (cw(d), cw(d, 3))
                    p[d] = bool(fam(o) or solid(o) or gate or (nm(o).endswith('_stairs') and dict(o[1]).get('facing') == opp(d)))
                p['waterlogged'] = False
                c[(x, y, z)] = B(b[0], **p)
            elif n.endswith('_wall') and 'coral' not in n:
                up = c.get((x, y + 1, z), AIR)
                for d, o in side.items():
                    k = nm(o).endswith('_wall') or nm(o).endswith('_pane') or nm(o) == 'iron_bars' or solid(o)
                    p[d] = ('tall' if solid(up) or nm(up).endswith('_wall') else 'low') if k else 'none'
                line = [d for d in RING if p[d] != 'none']
                p['up'] = not (len(line) == 2 and opp(line[0]) == line[1]) or nm(up) != 'air'
                p['waterlogged'] = False
                c[(x, y, z)] = B(b[0], **p)
        for (x, y, z), b in list(c.items()):
            if not nm(b).endswith('_stairs'): continue
            p = dict(b[1])
            f, h = p['facing'], p.get('half', 'bottom')
            def st(d):
                o = c.get((x + DIRS[d][0], y, z + DIRS[d][1]), AIR)
                q = dict(o[1])
                return q['facing'] if nm(o).endswith('_stairs') and q.get('half', 'bottom') == h else None
            shape = 'straight'
            a, k = st(f), st(opp(f))
            if a and a not in (f, opp(f)) and st(opp(a)) != f: shape = 'outer_left' if a == cw(f, 3) else 'outer_right'
            elif k and k not in (f, opp(f)) and st(k) != f: shape = 'inner_left' if k == cw(f, 3) else 'inner_right'
            c[(x, y, z)] = B(b[0], **{**p, 'half': h, 'shape': shape, 'waterlogged': False})
        # things that need a floor or a wall fall off when decay took it
        for (x, y, z), b in sorted(c.items(), key=lambda i: i[0][1]):
            n = nm(b)
            under = self.get(x, y - 1, z)
            hold = solid(under) or (nm(under).endswith(('_slab', '_stairs')) and dict(under[1]).get('type', dict(under[1]).get('half')) == 'top') or nm(under) == 'farmland'
            if n.endswith('_carpet') and nm(under) == 'air': c[(x, y, z)] = AIR
            elif n == 'redstone_wire' and not hold: c[(x, y, z)] = AIR
            elif n in ('short_grass', 'fern', 'dead_bush', 'dandelion', 'poppy', 'oxeye_daisy', 'azure_bluet') and \
                    nm(under) not in ('grass_block', 'dirt', 'coarse_dirt', 'podzol', 'moss_block', 'rooted_dirt', 'farmland'): c[(x, y, z)] = AIR
            elif (n.endswith(('_pressure_plate', '_candle')) or n == 'candle') and not (hold or nm(under).endswith(('_fence', '_wall'))): c[(x, y, z)] = AIR
            elif n in ('tall_grass', 'large_fern') and dict(b[1])['half'] == 'upper' and nm(under) != n: c[(x, y, z)] = AIR
            elif n.endswith('_door') and dict(b[1])['half'] == 'upper' and not nm(under).endswith('_door'): c[(x, y, z)] = AIR
            elif n.endswith(('_wall_sign', '_button', '_wall_torch', 'tripwire_hook', 'ladder', '_wall_banner')) and dict(b[1]).get('face', 'wall') == 'wall':
                d = DIRS[opp(dict(b[1])['facing'])]
                o = c.get((x + d[0], y, z + d[1]), AIR)
                if not solid(o) and not (nm(o).endswith(('_stairs', '_wall', '_fence', '_slab')) and 'sign' in n): c[(x, y, z)] = AIR
            elif n == 'vine':
                p = {d: v for d, v in b[1]}
                ok = {d: p.get(d) == 'true' and solid(c.get((x + DIRS[d][0], y, z + DIRS[d][1]), AIR)) for d in RING}
                above = c.get((x, y + 1, z), AIR)
                if nm(above) == 'vine': ok = {d: ok[d] or (p.get(d) == 'true' and dict(above[1]).get(d) == 'true') for d in RING}
                c[(x, y, z)] = B('vine', up=False, **ok) if any(ok.values()) else AIR
        for p in list(self.bent):
            if nm(c.get(p, AIR)) == 'air': self.bent.pop(p)
        # halves without their partner
        for (x, y, z), b in list(c.items()):
            n = nm(b)
            if n.endswith('_bed'):
                p = dict(b[1])
                d = DIRS[p['facing'] if p['part'] == 'foot' else opp(p['facing'])]
                if not nm(c.get((x + d[0], y, z + d[1]), AIR)).endswith('_bed'): c[(x, y, z)] = AIR
            elif n in ('tall_grass', 'large_fern') and dict(b[1])['half'] == 'lower' and nm(c.get((x, y + 1, z), AIR)) != n: c[(x, y, z)] = B('short_grass')
            elif n.endswith('_door') and dict(b[1])['half'] == 'lower' and not nm(c.get((x, y + 1, z), AIR)).endswith('_door'): c[(x, y, z)] = AIR

    def template(self, clear=6, marked=True):
        """NBT root. Air is written over the whole lot up to `clear`, and above that under and inside the building.
        marked: crates become random loot spots, as the game needs them; without, they are drawn where the design has them."""
        cells, bent = dict(self.cells), self.bent
        hi = {}
        for (x, y, z), b in cells.items():
            if nm(b) != 'air': hi[(x, z)] = max(hi.get((x, z), 0), y)
        for x in range(self.W):
            for z in range(self.D):
                for y in range(1, min(self.H, max(clear, hi.get((x, z), 0)) + 1)): cells.setdefault((x, y, z), AIR)
        top = max(y for (x, y, z) in cells) + 1
        if marked:
            found, bent = spots.mark(self, (0, 0, 0), [self.W, top, self.D])
            cells.update(found)
        pal, blocks = {}, []
        for (x, y, z), b in sorted(cells.items(), key=lambda i: (i[0][1], i[0][2], i[0][0])):
            i = pal.setdefault(b, len(pal))
            e = {'pos': IntList([x, y, z]), 'state': Int(i)}
            if (x, y, z) in bent: e['nbt'] = bent[(x, y, z)]
            blocks.append(e)
        palette = [{'Name': n, 'Properties': dict(p)} if p else {'Name': n} for n, p in pal]
        return {'DataVersion': Int(DATA_VERSION), 'size': IntList([self.W, top, self.D]), 'palette': palette, 'blocks': blocks,
                'entities': [{'pos': DoubleList([x + .5, y, z + .5]), 'blockPos': IntList([x, y, z]), 'nbt': e} for (x, y, z), e in self.ents]}

    def save(self, path):
        os.makedirs(os.path.dirname(path), exist_ok=True)
        t = self.template()
        scrap.swap(t['palette'], t['blocks'], os.path.basename(path))
        nbtw.write(path, t)


# -------------------------------------------------------------------------------------------------- materials
def mix(seed, main, *others, size=3.0):
    """Wall material with weathered patches: others = (block, share)."""
    n, r = Noise(seed, size), random.Random(seed)
    main = B(main) if isinstance(main, str) else main
    others = [((B(b) if isinstance(b, str) else b), s) for b, s in others]
    def f(x, y, z):
        v = n(x, y, z) * .75 + r.random() * .25
        lim = .5
        for b, s in others:
            if .5 - s / 2 < v < .5 + s / 2 and r.random() < .75 and s: return b
            if r.random() < s * .5: return b
        return main
    return f


def dirty(base, seed, low, y0=2, share=.5):
    """Dirt creeping up the lowest wall rows."""
    r = random.Random(seed)
    low = B(low) if isinstance(low, str) else low
    return lambda x, y, z: low if y <= y0 + 1 and r.random() < share / (1 + 2 * (y - y0)) else base(x, y, z)


# -------------------------------------------------------------------------------------------------- decay
BURNT = {'planks': 'dark_oak_planks', 'log': 'stripped_dark_oak_log'}


def broken_windows(g, share):
    for p, r in list(g.role.items()):
        if r == 'glass' and g.rng.random() < share: g.set(*p, AIR)


@perches.damage
def hole(g, cx, cy, cz, r, rubble=True, roles=('wall', 'roof', 'glass', 'floor', 'furn', 'trim', 'ceil', 'board', 'door'), edge=None, floor_y=1):
    """Tears a rough ball out of the building and drops part of it as rubble."""
    n = Noise(g.seed + int(cx * 7 + cz * 13), 2.5)
    fell = []
    for (x, y, z) in list(g.cells):
        if y <= floor_y or (x, y, z) in g.keep or g.role.get((x, y, z)) not in roles: continue
        d = math.dist((x, y, z), (cx, cy, cz)) / r + (n(x, y, z) - .5) * .9
        if d < 1 and g.role[(x, y, z)] == 'roof' and (x % 3 == 0 or z % 4 == 0 and d > .6) and d > .35 and nm(g.cells[(x, y, z)]).endswith('_stairs'):
            g.set(x, y, z, (B('spruce_stairs')[0], g.cells[(x, y, z)][1]), 'roof')  # bare rafter
        elif d < 1:
            fell.append(g.cells[(x, y, z)])
            g.set(x, y, z, AIR)
        elif d < 1.25 and edge and g.role.get((x, y, z)) in ('wall', 'roof') and solid(g.cells[(x, y, z)]) and g.rng.random() < .6:
            g.set(x, y, z, edge, g.role[(x, y, z)])
    if not rubble: return
    fell = [b for b in fell if nm(b).endswith(('_stairs', '_slab', 'planks', 'bricks', 'concrete', 'terracotta')) or 'log' in nm(b)] or [B('cobblestone')]
    for _ in range(int(r * r * 1.6 * CLUTTER)):
        a, k = g.rng.uniform(0, 6.3), g.rng.random() ** .6 * r * 1.15
        x, z = round(cx + math.cos(a) * k), round(cz + math.sin(a) * k)
        y = next((yy for yy in range(int(cy) + 1, 0, -1) if not g.empty(x, yy - 1, z) and g.empty(x, yy, z)), None)
        if y is None or (x, y, z) in g.keep or not (0 <= x < g.W and 0 <= z < g.D): continue
        b = g.rng.choice(fell)
        if nm(b).endswith('_stairs'): b = with_(b, facing=g.rng.choice(RING), half='bottom')
        elif nm(b).endswith('_slab'): b = with_(b, type='bottom')
        if solid(g.get(x, y - 1, z)): g.set(x, y, z, b, 'mess')


@perches.damage
def burn(g, cx, cy, cz, r):
    """Chars everything near a point, more the closer it is."""
    n = Noise(g.seed + 77, 3)
    char = [B('blackstone'), B('blackstone'), B('polished_blackstone_bricks'), B('cracked_polished_blackstone_bricks'), B('basalt', axis='y'), B('deepslate', axis='y')]
    for p in list(g.cells):
        role = g.role.get(p)
        if p in g.keep or nm(g.cells[p]) == 'air': continue
        d = math.dist(p, (cx, cy, cz)) / r + (n(*p) - .5) * 1.1
        if d > 1: continue
        b = g.cells[p]
        k = nm(b)
        if role in ('wall', 'floor', 'ceil') and solid(b):
            if d < .62 or g.rng.random() < (1 - d) * 1.3: g.set(*p, B('dark_oak_planks') if 'planks' in k and (d > .6 or g.rng.random() < .3) else g.rng.choice(char), role)
        elif role == 'roof':
            fam = 'polished_blackstone' if g.rng.random() < .5 else 'blackstone'
            g.set(*p, (B(fam + ('_stairs' if k.endswith('_stairs') else '_slab'))[0], b[1]), role)
        elif role in ('furn', 'trim', 'glass', 'board') and g.rng.random() < .75: g.set(*p, AIR)
        elif role == 'ground' and p[1] == 0 and g.rng.random() < .7: g.set(*p, B(g.rng.choice(['coarse_dirt', 'coarse_dirt', 'gravel', 'blackstone'])), 'ground')
        elif role in ('plant', 'tree') and 'leaves' in k or role == 'plant': g.set(*p, AIR)


def age_roof(g, alt, share=.12, lost=.015):
    """Patches of other shingles, and a few missing ones."""
    n = Noise(g.seed + 51, 3)
    for p, role in list(g.role.items()):
        if role != 'roof': continue
        k = nm(g.cells[p])
        if g.rng.random() < lost: g.set(*p, AIR)
        elif n(*p) < share * 2.2 and g.rng.random() < .6 and k.endswith(('_stairs', '_slab')):
            g.set(*p, (B(alt + k[k.rindex('_'):])[0], g.cells[p][1]), 'roof')


def inside(g, x, y, z):
    return any(a <= x <= c and b <= z <= d for a, _, b, c, d in g.rooms)


def vines(g, share, sides=RING, minrun=2):
    """Creepers hanging down the walls, starting where noise says so."""
    n = Noise(g.seed + 31, 3.5)
    for (x, y, z), role in list(g.role.items()):
        if role not in ('wall', 'roof') or not solid(g.get(x, y, z)): continue
        for d in sides:
            q = (x + DIRS[d][0], y, z + DIRS[d][1])
            if not g.empty(*q) or n(*q) > share or g.rng.random() > .5 or inside(g, *q): continue
            if y < 2: continue
            for k in range(g.rng.randint(minrun, minrun + 4)):
                if q[1] - k < 1 or not g.empty(q[0], q[1] - k, q[2]): break
                g.set(q[0], q[1] - k, q[2], B('vine', up=False, **{e: e == opp(d) for e in RING}), 'vine')


def moss(g, share, tops=True):
    """Moss and leaves settling on roofs and the ground round the walls."""
    n = Noise(g.seed + 41, 3)
    for (x, y, z), role in list(g.role.items()):
        if role == 'roof' and g.empty(x, y + 1, z) and nm(g.get(x, y, z)).endswith('_slab') is False and n(x, y, z) < share * .7 and solid(g.get(x, y, z)):
            g.set(x, y + 1, z, B('moss_carpet'), 'plant')


def cobwebs(g, x0, y0, z0, x1, y1, z1, share=.03):
    """Webs in the upper corners of rooms."""
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            for y in range(y0, y1 + 1):
                if g.empty(x, y, z) and not g.empty(x, y + 1, z):
                    t = sum(solid(g.get(x + a, y, z + b)) for a, b in DIRS.values())
                    if g.rng.random() < share * (6 if t >= 2 else 1 if t else 0): g.set(x, y, z, B('cobweb'), 'mess')


def litter(g, x0, y, z0, x1, z1, share=.06, kinds=None):
    """Loose debris on a floor."""
    share *= CLUTTER       # clutter.py
    kinds = kinds or [B('brown_carpet'), B('light_gray_carpet'), B('cobblestone_slab', type='bottom'), B('spruce_slab', type='bottom'),
                      B('oak_pressure_plate', powered=False), B('dead_brain_coral_fan', waterlogged=False), B('gray_carpet')]
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            if g.empty(x, y, z) and solid(g.get(x, y - 1, z)) and g.rng.random() < share: g.set(x, y, z, g.rng.choice(kinds), 'mess')


# -------------------------------------------------------------------------------------------------- cars
PAINT = {'red': ('red_concrete', 'red_nether_brick'), 'blue': ('warped_planks', 'warped'), 'white': ('white_concrete', 'smooth_quartz'),
         'gray': ('polished_deepslate', 'polished_deepslate'), 'silver': ('polished_andesite', 'polished_andesite'), 'green': ('dark_prismarine', 'dark_prismarine'),
         'tan': ('smooth_sandstone', 'smooth_sandstone'), 'yellow': ('yellow_concrete', 'bamboo_mosaic'), 'black': ('black_concrete', 'polished_blackstone'),
         'rust': ('brown_terracotta', 'mud_brick'), 'burnt': ('blackstone', 'blackstone')}


# -------------------------------------------------------------------------------------------------- shells
def shell(g, x0, z0, x1, z1, y, wall, floors=2, corner=None, floor='oak_planks', base='stone_bricks', h=3, ceil='smooth_quartz', band=None):
    """Walls, floors and ceilings. y = level of the lowest floor block. Returns the y of each floor block; the last entry is the top ceiling."""
    levels = []
    for i in range(floors):
        fy = y + i * (h + 1)
        levels.append(fy)
        g.fill(x0, fy, z0, x1, fy, z1, floor, 'floor')
        g.walls(x0, fy + 1, z0, x1, fy + h, z1, wall)
        g.fill(x0 + 1, fy + 1, z0 + 1, x1 - 1, fy + h, z1 - 1, AIR)
        if i: g.walls(x0, fy, z0, x1, fy, z1, band or wall)
    for yy in range(1, y + 1):
        g.walls(x0, yy, z0, x1, yy, z1, base)
        if yy < y: g.fill(x0 + 1, yy, z0 + 1, x1 - 1, yy, z1 - 1, B('dirt'), 'floor')
    top = y + floors * (h + 1)
    g.fill(x0, top, z0, x1, top, z1, ceil, 'ceil')
    g.walls(x0, top, z0, x1, top, z1, band or wall)
    if corner:
        for x in (x0, x1):
            for z in (z0, z1): g.fill(x, y + 1, z, x, top, z, corner, 'wall')
    return levels + [top]


def steps(g, x, z, f, y, n=4, mat='oak', width=1, open_above=True, fill=None):
    """Flight of n steps going up towards f. (x, z) = first step, y = its level. Opens the floor above and clears headroom."""
    side = DIRS[cw(f)]
    for i in range(n):
        for w in range(width):
            px, pz = x + DIRS[f][0] * i + side[0] * w, z + DIRS[f][1] * i + side[1] * w
            for yy in range(y + i + 1, y + i + 4 if open_above else y + i + 3): g.set(px, yy, pz, AIR)
            g.set(px, y + i, pz, B(mat + '_stairs', facing=f, half='bottom', shape='straight'), 'floor')
            if fill:
                for yy in range(y, y + i): g.set(px, yy, pz, fill, 'floor')
            elif i: g.set(px, y + i - 1, pz, B(mat + '_stairs', facing=opp(f), half='top', shape='straight'), 'floor')


def chimney(g, x, z, y0, y1, mat='bricks', cap='brick_wall', w=1, d=1):
    g.fill(x, y0, z, x + w - 1, y1, z + d - 1, mat, 'chimney')
    for a in range(w):
        for b in range(d): g.set(x + a, y1 + 1, z + b, B(cap), 'chimney')


HUBS = ('polished_blackstone_button', 'stone_button')


def car(g, x, y, z, f, kind='sedan', paint='red', state='rust', role='car'):
    """Parks a car. (x, z) = middle of its rear bumper, f = where it points. Kinds: sedan 7, suv 7, pickup 7, van 7, police 7 long; 3 wide.
    state: ok, rust, wreck, burnt."""
    r = g.rng
    if state == 'burnt': paint = 'burnt'
    full, fam = PAINT[paint]
    rust = Noise(r.randrange(9999), 2)
    def put(a, b, h, blk):
        px, pz = g.at(x, z, f, a, b)
        g.set(px, y + h, pz, blk if isinstance(blk, tuple) else B(blk), role)
    def body(a, b, h):
        amt = {'ok': .05, 'rust': .3, 'wreck': .36, 'burnt': 0}[state]
        px, pz = g.at(x, z, f, a, b)
        c = full if rust(px, h, pz) > amt else r.choice(['brown_terracotta', 'brown_terracotta', 'packed_mud'])
        put(a, b, h, c)
    def stair(a, b, h, face, half='bottom', fm=None): put(a, b, h, B((fm or fam) + '_stairs', facing=face, half=half, shape='straight'))
    def slab(a, b, h, t='bottom'):
        fm = fam if state == 'burnt' or r.random() > {'ok': .02, 'rust': .14, 'wreck': .2}[state] else r.choice(['mud_brick', 'granite'])
        put(a, b, h, B(fm + '_slab', type=t))
    back = opp(f)
    glass = lambda a, b, h: put(a, b, h, AIR if state == 'burnt' or r.random() < {'ok': .05, 'rust': .3, 'wreck': .6}.get(state, 1) else B('gray_stained_glass'))
    for b in range(7):
        for a in (-1, 0, 1):
            if b in (1, 5) and a:
                if state in ('wreck', 'burnt') and r.random() < .35: put(a, b, 0, B('stone_brick_slab', type='bottom') if r.random() < .5 else B('polished_blackstone_wall')); continue
                put(a, b, 0, 'black_concrete')
                px, pz = g.at(x, z, f, a * 2, b)
                if g.empty(px, y, pz): g.set(px, y, pz, B('stone_button', face='wall', facing=cw(f, 3) if a > 0 else cw(f), powered=False), role)
            else: body(a, b, 0)
    for a in (-1, 1):  # lamps
        for b, k in ((7, 'birch_button'), (-1, 'crimson_button')):
            px, pz = g.at(x, z, f, a, b)
            if g.empty(px, y, pz) and state != 'burnt' and r.random() < .8: g.set(px, y, pz, B(k, face='wall', facing=f if b > 0 else back, powered=False), role)
    dark = 'polished_blackstone' if state != 'burnt' else 'blackstone'
    engine = state in ('wreck', 'burnt') and r.random() < .6
    for a in (-1, 0, 1):
        for b in (5, 6):
            if engine and a == 0 and b == 5: put(a, b, 1, B('stonecutter', facing=f)); continue
            slab(a, b, 1)
        if state == 'burnt' and r.random() < .6: put(a, 4, 1, B('iron_bars'))
        elif state == 'wreck' and r.random() < .3: slab(a, 4, 1)
        else: stair(a, 4, 1, back, fm=dark)
        if kind in ('sedan', 'police'):
            slab(a, 0, 1)
            stair(a, 1, 1, f, fm=dark)
            for b in (2, 3):
                if a: glass(a, b, 1)
                else: put(a, b, 1, B('spruce_stairs', facing=back, half='bottom', shape='straight'))
                slab(a, b, 2)
        elif kind == 'suv':
            stair(a, 0, 1, f, fm=dark)
            for b in (1, 2, 3):
                if a: glass(a, b, 1) if b != 1 else body(a, b, 1)
                else: put(a, b, 1, B('spruce_stairs', facing=back, half='bottom', shape='straight') if b > 1 else AIR)
                slab(a, b, 2)
        elif kind == 'pickup':
            for b in (0, 1, 2):
                if a: put(a, b, 1, B('dark_oak_trapdoor', facing=cw(f, 3) if a > 0 else cw(f), half='bottom', open=True, powered=False) if state != 'burnt' else B('iron_bars'))
                elif r.random() < .4: put(a, b, 1, r.choice([B('barrel', facing='up', open=False), B('hay_block', axis='y'), B('spruce_slab', type='bottom')]))
            glass(a, 3, 1) if a else put(a, 3, 1, B('spruce_stairs', facing=back, half='bottom', shape='straight'))
            slab(a, 3, 2)
        elif kind == 'van':
            for b in (0, 1, 2, 3):
                if a or b == 0: (glass if b == 3 else body)(a, b, 1) if b != 0 else body(a, b, 1)
                slab(a, b, 2)
    if kind == 'police':
        put(-1, 3, 3, B('red_stained_glass_pane')); put(1, 3, 3, B('blue_stained_glass_pane')); put(0, 3, 3, B('iron_trapdoor', facing=f, half='bottom', open=False, powered=False))
        for b in (2, 3):
            for a in (-1, 1): put(a, b, 0, 'white_concrete')
    if state in ('rust', 'wreck') and r.random() < .6:  # a door left open
        s = r.choice((-1, 1))
        px, pz = g.at(x, z, f, s * 2, 3)
        if g.empty(px, y, pz): g.set(px, y, pz, B('iron_trapdoor', facing=back, half='bottom', open=True, powered=False), role)


# -------------------------------------------------------------------------------------------------- rooms
def _pieces(g, y):
    """name: (width along the wall, depth, height, builder(x, z, f)). (x, z) = left end, seen from the room."""
    P = lambda x, z, f, a, b=0: g.at(x, z, f, a, b)
    r = g.rng
    def bed2(x, z, f):
        c = r.choice(['red', 'blue', 'green', 'gray', 'brown', 'cyan', 'white'])
        for a in (1, 2): g.bed(*_xyz(P(x, z, f, a), y), f, c)
        g.furn(*_xyz(P(x, z, f, 0), y), B('barrel', facing=f, open=False)); g.furn(*_xyz(P(x, z, f, 0), y + 1), B('candle', candles=1, lit=False, waterlogged=False))
        g.furn(*_xyz(P(x, z, f, 3), y), B('barrel', facing=f, open=r.random() < .5))
    def bed1(x, z, f):
        g.bed(*_xyz(P(x, z, f, 0), y), f, r.choice(['light_blue', 'pink', 'lime', 'orange', 'yellow', 'purple']))
        g.furn(*_xyz(P(x, z, f, 1), y), B('barrel', facing=f, open=False))
    def tub(x, z, f):
        for a in (0, 1): g.furn(*_xyz(P(x, z, f, a), y), B('water_cauldron', level=r.randint(1, 2)) if r.random() < .5 else B('cauldron'))
    def desk(x, z, f):
        for a in (0, 1): g.furn(*_xyz(P(x, z, f, a), y), B('spruce_slab', type='top'))
        px, pz = P(x, z, f, 0); g.furn(px, y + 1, pz, B('gray_stained_glass_pane') if r.random() < .6 else B('candle', candles=2, lit=False, waterlogged=False))
        px, pz = P(x, z, f, 1, 1); g.seat(px, y, pz, opp(f), 'dark_oak')
    def shelf(x, z, f, w=2, things=('barrel', 'barrel', 'chiseled_bookshelf', 'air', 'decorated_pot', 'composter')):
        for a in range(w):
            for h in range(2 if r.random() < .5 else 3):
                k = r.choice(things)
                px, pz = P(x, z, f, a)
                if k == 'air': break
                g.furn(px, y + h, pz, B(k, facing=f, open=r.random() < .4) if k == 'barrel' else B(k, facing=f) if k in ('chiseled_bookshelf', 'decorated_pot') else B(k))
    def sofa(n):
        def fn(x, z, f):
            m = r.choice(['mangrove', 'andesite', 'warped', 'dark_oak', 'polished_andesite', 'red_nether_brick', 'sandstone'])
            g.sofa(*_xyz(P(x, z, f, 1 + n // 2), y), f, n, m, 'dark_oak')
        return fn
    def row(items, upper='birch', top='smooth_quartz'):
        return lambda x, z, f: g.counter(x, y, z, f, items, top, upper)
    def bench(x, z, f):
        for a, k in enumerate(('crafting_table', 'smithing_table', 'barrel')):
            g.furn(*_xyz(P(x, z, f, a), y), B(k, facing=f, open=False) if k == 'barrel' else B(k))
        px, pz = P(x, z, f, 1); g.furn(px, y + 2, pz, B('tripwire_hook', facing=f, attached=False, powered=False))
    def one(b): return lambda x, z, f: g.furn(x, y, z, b(f) if callable(b) else b)
    def wardrobe(x, z, f):
        for a in (0, 1):
            px, pz = P(x, z, f, a)
            for h in (0, 1): g.furn(px, y + h, pz, B('dark_oak_planks') if h else B('barrel', facing=f, open=False))
            qx, qz = P(x, z, f, a, 1)
        g.furn(*_xyz(P(x, z, f, 0), y + 2), B('dark_oak_slab', type='bottom')); g.furn(*_xyz(P(x, z, f, 1), y + 2), B('dark_oak_slab', type='bottom'))
    return {'bed2': (4, 2, 1, bed2), 'bed1': (2, 2, 1, bed1), 'tub': (2, 1, 1, tub), 'desk': (2, 2, 2, desk), 'shelf': (2, 1, 3, shelf),
            'sofa3': (5, 1, 1, sofa(3)), 'sofa2': (4, 1, 1, sofa(2)), 'chair': (1, 1, 1, lambda x, z, f: g.seat(x, y, z, f, r.choice(['mangrove', 'warped', 'dark_oak']))),
            'tv': (3, 1, 2, lambda x, z, f: g.tv(*_xyz(P(x, z, f, 1), y), f, 3)), 'books': (2, 1, 3, lambda x, z, f: g.books(x, y, z, f, 2, 3)),
            'lamp': (1, 1, 2, lambda x, z, f: g.lamp(x, y, z)), 'kitchen5': (5, 1, 3, row('fdsoc')), 'kitchen4': (4, 1, 3, row('fsoc')), 'kitchen3': (3, 1, 3, row('sof')),
            'counter2': (2, 1, 3, row('cd')), 'toilet': (1, 1, 2, lambda x, z, f: g.toilet(x, y, z, f)), 'sink': (1, 1, 2, lambda x, z, f: g.sink(x, y, z, f)),
            'dresser': (2, 1, 1, lambda x, z, f: [g.furn(*_xyz(P(x, z, f, a), y), B('barrel', facing=f, open=r.random() < .3)) for a in (0, 1)]),
            'wardrobe': (2, 1, 3, wardrobe), 'bench': (3, 1, 3, bench), 'anvil': (1, 1, 1, one(lambda f: B('damaged_anvil', facing=cw(f)))),
            'barrel': (1, 1, 1, one(lambda f: B('barrel', facing='up', open=False))), 'washer': (2, 1, 1, lambda x, z, f: [g.furn(*_xyz(P(x, z, f, a), y), B(k, facing=f, lit=False)) for a, k in enumerate(('blast_furnace', 'smoker'))]),
            'fireplace': (3, 1, 3, lambda x, z, f: _fireplace(g, x, y, z, f)), 'pot': (1, 1, 1, one(B('potted_dead_bush'))), 'clock': (1, 1, 2, lambda x, z, f: (g.furn(x, y, z, B('stripped_dark_oak_log', axis='y')), g.furn(x, y + 1, z, B('dark_oak_slab', type='bottom'))))}


def _xyz(p, y): return p[0], y, p[1]


def _fireplace(g, x, y, z, f):
    for a in range(3):
        px, pz = g.at(x, z, f, a)
        for h in range(3): g.furn(px, y + h, pz, B('campfire', lit=False, facing=f, signal_fire=False, waterlogged=False) if a == 1 and h == 0 else B('bricks') if not (a == 1 and h == 1) else B('iron_bars'))


ROOMS = {'living': (['sofa3', 'tv', 'books', 'lamp', 'chair', 'sofa2', 'pot', 'clock'], 'rug'), 'lounge': (['fireplace', 'sofa2', 'chair', 'books', 'lamp', 'clock', 'chair'], 'rug'),
         'kitchen': (['kitchen5', 'kitchen4', 'counter2', 'barrel', 'pot'], 'table'), 'kitchenette': (['kitchen4', 'kitchen3', 'barrel'], 'table'),
         'bedroom': (['bed2', 'wardrobe', 'dresser', 'lamp', 'books', 'chair'], 'rug'), 'kids': (['bed1', 'bed1', 'desk', 'books', 'dresser'], 'rug'),
         'bath': (['toilet', 'tub', 'sink', 'pot'], None), 'study': (['desk', 'books', 'books', 'lamp', 'chair'], 'rug'), 'storage': (['shelf', 'shelf', 'shelf', 'barrel', 'washer', 'shelf'], None),
         'garage': (['bench', 'shelf', 'anvil', 'barrel', 'shelf', 'washer'], None), 'hall': (['clock', 'pot', 'dresser'], None), 'dining': (['dresser', 'clock', 'lamp', 'pot'], 'dining')}


def room(g, kind, x0, y, z0, x1, z1, seed=None):
    """Furnishes a room (interior cells x0..x1, z0..z1, first air layer y). Pieces stand against the walls and leave doorways free."""
    r = g.rng
    P = _pieces(g, y)
    taken = set()
    for x in range(x0, x1 + 1):  # doorways: keep two cells free in front of every opening
        for z in range(z0, z1 + 1):
            for d, v in DIRS.items():
                a, b = x + v[0], z + v[1]
                if x0 <= a <= x1 and z0 <= b <= z1: continue
                k = nm(g.get(a, y, b))
                if (k == 'air' or 'door' in k and 'trap' not in k) and not solid(g.get(a, y + 1, b)):
                    taken |= {(x, z), (x - v[0], z - v[1])}
            if not g.empty(x, y, z) or g.empty(x, y - 1, z): taken.add((x, z))
    items, centre = ROOMS[kind]
    first = items[:2]
    for it in first + r.sample(items[2:], len(items) - 2):
        w, dep, h, fn = P[it]
        opts = []
        for f in RING:
            v = DIRS[f]
            for x in range(x0, x1 + 1):
                for z in range(z0, z1 + 1):
                    if x0 <= x - v[0] <= x1 and z0 <= z - v[1] <= z1: continue  # not at the wall behind
                    cells = [g.at(x, z, f, a, b) for a in range(w) for b in range(dep)]
                    if any(c in taken or not (x0 <= c[0] <= x1 and z0 <= c[1] <= z1) or not g.empty(c[0], y, c[1]) for c in cells): continue
                    back = [g.at(x, z, f, a, -1) for a in range(w)]
                    if not all(solid(g.get(bx, y, bz)) for bx, bz in back): continue
                    glass = sum(1 for bx, bz in back if h > 1 and not solid(g.get(bx, y + 1, bz)))
                    front = [g.at(x, z, f, a, dep) for a in range(w)]
                    tight = sum(1 for c in front if c in taken or not (x0 <= c[0] <= x1 and z0 <= c[1] <= z1))
                    corner = 0 if any(not (x0 <= c[0] <= x1 and z0 <= c[1] <= z1) for c in (g.at(x, z, f, -1), g.at(x, z, f, w))) else .6
                    opts.append((glass * 2 + tight * 1.5 + corner + r.random(), x, z, f, cells, front))
        if not opts: continue
        s, x, z, f, cells, front = min(opts)
        if s > 5: continue
        fn(x, z, f)
        taken |= set(cells)
        if it in ('bed2', 'tv', 'kitchen5', 'kitchen4', 'kitchen3'): taken |= {c for c in front}
    cx, cz = (x0 + x1) // 2, (z0 + z1) // 2
    free = lambda x, z: g.empty(x, y, z) and not g.empty(x, y - 1, z)
    if centre == 'table' and x1 - x0 >= 2 and z1 - z0 >= 2 and free(cx, cz):
        g.table(cx, y, cz, 'birch')
        for f in r.sample(RING, 3):
            px, pz = g.at(cx, cz, f, 0, 1)
            if free(px, pz) and (px, pz) not in taken: g.seat(px, y, pz, opp(f), 'birch')
    elif centre == 'dining':
        along = x1 - x0 >= z1 - z0
        for i in (-1, 0, 1):
            px, pz = (cx + i, cz) if along else (cx, cz + i)
            if free(px, pz): g.furn(px, y, pz, B('dark_oak_slab', type='top'))
            for s in ('north', 'south') if along else ('west', 'east'):
                qx, qz = px + DIRS[s][0], pz + DIRS[s][1]
                if free(qx, qz) and (qx, qz) not in taken and r.random() < .85: g.seat(qx, y, qz, opp(s), 'dark_oak')
        if g.empty(cx, y + 1, cz): g.furn(cx, y + 1, cz, B('candle', candles=3, lit=False, waterlogged=False))
    elif centre == 'rug' and x1 - x0 >= 2 and z1 - z0 >= 2:
        c = r.choice([('red', 'brown'), ('light_gray', 'gray'), ('cyan', 'blue'), ('orange', 'brown'), ('green', 'brown')])
        g.rug(max(x0, cx - 1), y, max(z0, cz - 1), min(x1, cx + 2), min(z1, cz + 1), c[0], c[1])


def free_spots(g, x0, y, z0, x1, z1):
    return [(x, z) for x in range(x0, x1 + 1) for z in range(z0, z1 + 1)
            if (g.empty(x, y, z) or nm(g.get(x, y, z)).endswith('_carpet')) and solid(g.get(x, y - 1, z)) and g.empty(x, y + 1, z)]


def crates(g, kinds, rooms):
    """One supply crate per kind, each in its own room, standing at a wall."""
    rooms = list(rooms)
    for i, k in enumerate(kinds):
        a = rooms[i % len(rooms)]
        sp = free_spots(g, *a)
        if not sp: continue
        def score(s):
            t = [solid(g.get(s[0] + v[0], a[1], s[1] + v[1])) for v in DIRS.values()]
            gap = any(nm(g.get(s[0] + v[0], a[1], s[1] + v[1])).endswith('_door') or not g.empty(s[0], a[1], s[1]) for v in DIRS.values())
            return (sum(t) == 0) * 2 + (sum(t) > 2) * 1 + gap + g.rng.random()
        s = min(sp, key=score)
        g.crate(s[0], a[1], s[1], k)


def sleepers(g, n, kinds=(('walker', 8), ('runner', 1)), outside=0):
    """n sleeping zombies on free floor in the rooms, and some between the wrecks in the yard. Then every crate gets its guard."""
    pool = [k for k, w in kinds for _ in range(w)]
    def spots(rooms): return [(x, r[1], z) for r in rooms for x, z in free_spots(g, r[0], r[1], r[2], r[3], r[4]) if nm(g.get(x, r[1] - 1, z)) != 'glass']
    used = set()
    for many, where in ((n, spots(g.rooms)), (outside, [p for p in spots([(1, 1, 1, g.W - 2, g.D - 2)]) if not inside(g, *p)])):
        g.rng.shuffle(where)
        for p in where:
            if many <= 0: break
            if any(abs(p[0] - q[0]) + abs(p[2] - q[2]) < 3 and p[1] == q[1] for q in used): continue
            used.add(p); many -= 1
            g.ents.append((p, asleep(g.rng.choice(pool), g.rng.randrange(8) * 45.0)))
    stand = lambda x, y, z: (g.empty(x, y, z) or nm(g.get(x, y, z)).endswith('_carpet')) and g.empty(x, y + 1, z) and solid(g.get(x, y - 1, z)) and nm(g.get(x, y - 1, z)) != 'glass'
    def place(p, name, facing):
        for q, i, props in perches.halves(p, name, facing): g.set(*q, B(i, **props), 'crate'); g.keep.add(q)
    perches.apply(g, place, lambda p: g.set(*p, AIR), g.seed)
    moved, added = guards.post(g.cells, stand, [p for p, _ in g.ents], g.seed)
    for i, (p, yaw) in moved.items(): g.ents[i] = (p, {**g.ents[i][1], 'Rotation': [nbtw.Float(yaw), nbtw.Float(0)]})
    g.ents += [(p, asleep(pool[(p[0] * 7 + p[2]) % len(pool)], yaw)) for p, yaw in added]
    g.ents = [e for e in g.ents if e[0] not in g.blocked]        # nobody waits behind a closed door, except its owner()


def asleep(kind, yaw):
    return {'id': 'alekseyshordes:' + ('regular_' if kind in ('walker', 'runner', 'brute', 'screamer') else 'blighted_') + kind, 'PersistenceRequired': Byte(1), 'NoAI': Byte(1), 'Silent': Byte(1),
            'Rotation': [nbtw.Float(yaw), nbtw.Float(0)], 'Tags': ['den_sleeper', 'den_asleep', 'den_tier_ruin', 'ah_town']}


# -------------------------------------------------------------------------------------------------- blocked rooms
def doorways(g, cells):
    """[([(x, y, z), ...], facing)]: places one or two blocks wide and two high between two walls, among these cells."""
    out = []
    shut = lambda x, y, z: solid(g.get(x, y, z)) and solid(g.get(x, y + 1, z))
    def free(x, y, z):
        if g.empty(x, y + 2, z) or not solid(g.get(x, y - 1, z)) or 'stairs' in nm(g.get(x, y - 1, z)): return False
        return all(g.empty(x, y + d, z) or nm(g.get(x, y + d, z)).endswith(('_door', '_carpet')) for d in (0, 1))
    for x, y, z in cells:
        if not free(x, y, z): continue
        for a, c, f in ((1, 0, 'north'), (0, 1, 'east')):
            if not shut(x - a, y, z - c): continue
            if shut(x + a, y, z + c): out.append(([(x, y, z)], f)); break
            if free(x + a, y, z + c) and shut(x + 2 * a, y, z + 2 * c): out.append(([(x, y, z), (x + a, y, z + c)], f)); break
    return out


def block_room(g, how):
    """Closes one doorway that is the only way into a room of 6 to 90 cells. Nothing else gets harder to reach. Returns the room's cells or None."""
    inside, _ = spots.floor(g.cells, g.seals)
    before = access.reached(g.cells, g.seals, access.RUN) & inside
    want = access.TOOL if how == 'tool' else access.PUNCH
    order = doorways(g, sorted(before))
    random.Random(f'{how} {g.seed} {len(g.seals)}').shuffle(order)
    for columns, f in order[:30]:
        cells, seals, roles = dict(g.cells), dict(g.seals), dict(g.role)
        for c in columns: seal(g, *c, how, f)
        room = [p for p in before - access.reached(g.cells, g.seals, access.RUN) if p not in g.seals]
        if 6 <= len(room) <= 90 and max(p[1] for p in room) - min(p[1] for p in room) <= 2:
            after = access.levels(g.cells, g.seals)
            if all(after.get(p) == want for p in room) and not spots.plan(g)[2].get('bare'):
                g.blocked |= set(room)
                return sorted(room)
        g.cells, g.seals, g.role = cells, seals, roles
    return None


def owner(g, room):
    """The prepper: one zombie, alone in his closed room. The game never moves him to another box (tag ah_owner)."""
    free = [p for p in room if g.empty(*p) and g.empty(p[0], p[1] + 1, p[2]) and solid(g.get(p[0], p[1] - 1, p[2]))]
    if not free: return False
    e = asleep('walker', g.rng.randrange(8) * 45.0); e['Tags'] = e['Tags'] + ['ah_owner']
    g.ents = [(g.rng.choice(free), e)]
    return True


# -------------------------------------------------------------------------------------------------- checks
def reach(g):
    """Cells a player can stand in, walking and jumping one block, from the street edge. Doors, webs and boards count as passable."""
    def height(b):
        """Top of the block's collision, 0 = open."""
        n, p = nm(b), dict(b[1])
        if n == 'air' or n.endswith(('_door', '_sign', '_button', '_carpet', '_plate', '_banner', 'vine', 'grass', 'fern', 'candle', 'fence_gate', 'torch', 'sapling', 'coral_fan', '_rail', 'lichen')) or \
                n in ('redstone_wire', 'cobweb', 'dead_bush', 'dandelion', 'poppy', 'oxeye_daisy', 'azure_bluet', 'jigsaw', 'ladder', 'tripwire_hook', 'lever', 'rail'): return 0
        if n.endswith('_slab') and p.get('type') == 'bottom' or n.endswith('_bed'): return .5
        if n.endswith('_trapdoor'): return 0 if p.get('open') == 'true' else (.2 if p.get('half') == 'bottom' else 1)
        if n.endswith(('_fence', '_wall')): return 1.5
        return 1
    H = {p: 0 if p in g.seals else height(b) for p, b in g.cells.items()}
    h = lambda x, y, z: H.get((x, y, z), 0) if y > 0 else 1
    ok = lambda x, y, z: 0 <= x < g.W and 0 <= z < g.D and h(x, y, z) <= .5 and h(x, y + 1, z) == 0 and (h(x, y - 1, z) >= .5 and h(x, y - 1, z) <= 1 or nm(g.get(x, y, z)) == 'ladder' or h(x, y, z) == .5)
    todo = [(x, 1, z) for x in range(g.W) for z in (g.D - 1, 0) if ok(x, 1, z)] + [(x, 1, z) for z in range(g.D) for x in (0, g.W - 1) if ok(x, 1, z)]
    seen = set(todo)
    while todo:
        x, y, z = todo.pop()
        nx = [(x + a, z + b) for a, b in DIRS.values()]
        for a, b in nx:
            for dy in (0, 1, -1, -2, -3):
                q = (a, y + dy, b)
                if q in seen or not ok(*q): continue
                if dy == 1 and h(x, y + 2, z): continue
                if dy < 0 and any(h(a, yy, b) for yy in range(y + dy + 1, y + 2)): continue
                seen.add(q); todo.append(q)
        for dy in (1, -1):
            q = (x, y + dy, z)
            if q not in seen and (nm(g.get(*q)) == 'ladder' or nm(g.get(x, y, z)) == 'ladder' or 'trapdoor' in nm(g.get(*q)) or 'trapdoor' in nm(g.get(x, y, z))) and (h(x, y + dy + 1, z) == 0 or 'trapdoor' in nm(g.get(x, y + dy + 1, z))): seen.add(q); todo.append(q)
    return seen


def check(g, name=''):
    """Prints problems: crates nobody can get to, unreachable room shares."""
    seen, bad = reach(g), []
    for p, b in g.cells.items():
        if nm(b) == 'supply_crate' and not any((p[0] + a, p[1] + dy, p[2] + c) in seen for a, c in DIRS.values() for dy in (0, 1, -1)): bad.append(f'crate {p}')
    for x0, y, z0, x1, z1 in g.rooms:
        n = [(x, y, z) in seen for x in range(x0, x1 + 1) for z in range(z0, z1 + 1) if g.empty(x, y, z)]
        if n and sum(n) / len(n) < .45: bad.append(f'room {(x0, y, z0, x1, z1)} only {sum(n)}/{len(n)} reachable')
    print(name, 'OK' if not bad else bad, sum(nm(b) == 'supply_crate' for b in g.cells.values()), 'crates')
    return not bad


def asphalt(g, x, z, crack=.7):
    """One cell of old asphalt: smooth dark patches, worn spots, weeds breaking through."""
    n = Noise(g.seed + 61, 6)(x, 0, z)
    m = Noise(g.seed + 62, 2.2)(x, 0, z)
    r = g.rng.random()
    if m > crack + .12: return B('grass_block', snowy=False), 'ground'
    if m > crack + .05: return B('coarse_dirt'), 'ground'
    if m > crack and r < .7: return B(g.rng.choice(['tuff', 'cobbled_deepslate', 'andesite'])), 'path'
    if r < .03: return B('tuff'), 'path'
    return (B('cyan_terracotta') if n > .55 else B('gray_concrete')), 'path'


def sidewalk(g, x, z, crack=.74):
    m = Noise(g.seed + 63, 2.4)(x, 0, z)
    if m > crack + .08: return B('grass_block', snowy=False), 'ground'
    if m > crack: return B(g.rng.choice(['andesite', 'cobblestone', 'gravel'])), 'path'
    return B('polished_andesite' if (x + z) % 7 == 0 else 'smooth_stone'), 'path'
