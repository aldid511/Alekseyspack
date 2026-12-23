"""Turns a structure grid into a textured mesh, using the vanilla block models and textures.

The art is not in this repo. Get it once with:
    mkdir -p /tmp/mc && cd /tmp/mc && npm i minecraft-assets minecraft-data three@0.160
Set MC_NPM if it lives somewhere else.
"""
import functools, json, math, os, random
import numpy as np
from PIL import Image

NPM = os.path.join(os.environ.get('MC_NPM', '/tmp/mc'), 'node_modules')
VER = '1.21.1'
ASSETS = f'{NPM}/minecraft-assets/minecraft-assets/data/{VER}'
DATA = f'{NPM}/minecraft-data/minecraft-data/data/pc/{VER}/blocks.json'
REPO = os.path.abspath(os.path.join(os.path.dirname(__file__), '../../..'))
MOD = f'{REPO}/custom-mods/alekseyshordes/src/main/resources/assets/alekseyshordes'

GRASS, LEAVES = (0.50, 0.66, 0.33), (0.38, 0.56, 0.24)
TINT = {'grass_block': GRASS, 'short_grass': GRASS, 'tall_grass': GRASS, 'fern': GRASS, 'large_fern': GRASS, 'vine': LEAVES,
        'oak_leaves': LEAVES, 'dark_oak_leaves': LEAVES, 'jungle_leaves': LEAVES, 'acacia_leaves': LEAVES, 'lily_pad': LEAVES,
        'birch_leaves': (0.50, 0.65, 0.33), 'spruce_leaves': (0.38, 0.60, 0.38), 'mangrove_leaves': LEAVES,
        'redstone_wire': (0.5, 0, 0), 'attached_melon_stem': LEAVES, 'melon_stem': LEAVES, 'pumpkin_stem': LEAVES}
DYE = {'white': (233, 236, 236), 'orange': (240, 118, 19), 'magenta': (189, 68, 179), 'light_blue': (58, 175, 217), 'yellow': (248, 197, 39),
       'lime': (112, 185, 25), 'pink': (237, 141, 172), 'gray': (62, 68, 71), 'light_gray': (142, 142, 134), 'cyan': (21, 137, 145),
       'purple': (121, 42, 172), 'blue': (53, 57, 157), 'brown': (114, 71, 40), 'green': (84, 109, 27), 'red': (161, 39, 34), 'black': (20, 21, 25)}


def load(name):
    with open(f'{ASSETS}/{name}.json') as f:
        return json.load(f)


@functools.cache
def states():
    return load('blocks_states')


@functools.cache
def models():
    return load('blocks_models')


@functools.cache
def blocks():
    """name -> {prop: (values, default)} for every vanilla block."""
    out = {}
    for b in json.load(open(DATA)):
        rest = b['defaultState'] - b['minStateId']
        props = {}
        for s in reversed(b['states']):
            vals = s.get('values') or ['true', 'false']
            if s['type'] == 'int' and 'values' not in s:
                vals = [str(i) for i in range(s['num_values'])]
            rest, i = divmod(rest, s['num_values'])
            props[s['name']] = ([str(v) for v in vals], str(vals[i]))
        out[b['name']] = props
    return out


def check(block):
    """Error text for a block id or property that the game does not know, or None."""
    ns, name = block[0].split(':')
    if ns == 'alekseyshordes':
        return None if os.path.exists(f'{MOD}/blockstates/{name}.json') else f'no such block {block[0]}'
    if ns != 'minecraft':
        return f'unchecked mod block {block[0]}'
    if name not in blocks():
        return f'no such block {block[0]}'
    for k, v in block[1]:
        if k not in blocks()[name]:
            return f'{name} has no property {k}'
        if v not in blocks()[name][k][0]:
            return f'{name} {k}={v}'
    return None


def clean(n):
    return n.split(':')[-1].removeprefix('block/')


@functools.cache
def model(name):
    if name.startswith('alekseyshordes:'):
        m = json.load(open(f'{MOD}/models/{name.split(":")[1]}.json'))
        parent = m.get('parent')
        m = {'textures': dict(m.get('textures', {})), 'elements': m.get('elements'), 'parent': parent}
    else:
        m = models().get(clean(name)) or {}
    tex, el = {}, None
    if m.get('parent') and not m['parent'].startswith('builtin'):
        p = model(m['parent'])
        tex, el = dict(p['textures']), p['elements']
    tex.update({k: v if isinstance(v, str) else v.get('sprite') for k, v in m.get('textures', {}).items()})
    return {'textures': tex, 'elements': m.get('elements') or el}


class Atlas:
    N = 48

    def __init__(self):
        self.img = Image.new('RGBA', (self.N * 16, self.N * 16))
        self.ids = {}

    def get(self, tex):
        if tex not in self.ids:
            i = len(self.ids)
            if isinstance(tex, tuple):
                im = Image.new('RGBA', (16, 16), tex)
                px = im.load()
                r = random.Random(str(tex))
                for x in range(16):
                    for y in range(16):
                        f = r.uniform(0.92, 1.05)
                        px[x, y] = tuple(min(255, int(c * f)) for c in tex[:3]) + (255,)
            else:
                path = (f'{MOD}/textures/{tex.split(":")[1]}.png' if tex.startswith('alekseyshordes:')
                        else f'{ASSETS}/blocks/{clean(tex)}.png')
                if not os.path.exists(path):
                    print('missing texture', tex)
                    im = Image.new('RGBA', (16, 16), (255, 0, 255, 255))
                else:
                    im = Image.open(path).convert('RGBA')
                    im = im.crop((0, 0, im.width, im.width)).resize((16, 16), Image.NEAREST)
            self.img.paste(im, (i % self.N * 16, i // self.N * 16))
            self.ids[tex] = i
        return self.ids[tex]


FACES = {  # normal, four corners as (x,y,z) picks from (from=0,to=1), in uv order TL, BL, BR, TR
    'down': ((0, -1, 0), ((0, 0, 1), (0, 0, 0), (1, 0, 0), (1, 0, 1))),
    'up': ((0, 1, 0), ((0, 1, 0), (0, 1, 1), (1, 1, 1), (1, 1, 0))),
    'north': ((0, 0, -1), ((1, 1, 0), (1, 0, 0), (0, 0, 0), (0, 1, 0))),
    'south': ((0, 0, 1), ((0, 1, 1), (0, 0, 1), (1, 0, 1), (1, 1, 1))),
    'west': ((-1, 0, 0), ((0, 1, 0), (0, 0, 0), (0, 0, 1), (0, 1, 1))),
    'east': ((1, 0, 0), ((1, 1, 1), (1, 0, 1), (1, 0, 0), (1, 1, 0))),
}


def rot(axis, deg):
    c, s = math.cos(math.radians(deg)), math.sin(math.radians(deg))
    return np.array({'x': [[1, 0, 0], [0, c, -s], [0, s, c]], 'y': [[c, 0, s], [0, 1, 0], [-s, 0, c]],
                     'z': [[c, -s, 0], [s, c, 0], [0, 0, 1]]}[axis])


def quads(m, rx=0, ry=0, uvlock=False):
    """[(corners 4x3 in 0..1, uv 4x2 in 0..16, texture, cull direction or None, tinted)]"""
    out = []
    R = rot('y', -ry) @ rot('x', -rx)
    for e in m['elements'] or []:
        f, t = np.array(e['from']) / 16, np.array(e['to']) / 16
        for d, face in e['faces'].items():
            n, pick = FACES[d]
            p = np.array([[t[i] if c[i] else f[i] for i in range(3)] for c in pick], float)
            uv = face.get('uv')
            if uv is None:
                a, b = f * 16, t * 16
                uv = {'down': (a[0], 16 - b[2], b[0], 16 - a[2]), 'up': (a[0], a[2], b[0], b[2]),
                      'north': (16 - b[0], 16 - b[1], 16 - a[0], 16 - a[1]), 'south': (a[0], 16 - b[1], b[0], 16 - a[1]),
                      'west': (a[2], 16 - b[1], b[2], 16 - a[1]), 'east': (16 - b[2], 16 - b[1], 16 - a[2], 16 - a[1])}[d]
            u0, v0, u1, v1 = uv
            q = [(u0, v0), (u0, v1), (u1, v1), (u1, v0)]
            k = face.get('rotation', 0) // 90
            q = [q[(i + k) % 4] for i in range(4)]
            r = e.get('rotation')
            if r:
                o = np.array(r['origin']) / 16
                p = p - o
                if r.get('rescale'):
                    s = 1 / math.cos(math.radians(r['angle']))
                    p = p * [1 if ax == r['axis'] else s for ax in 'xyz']
                p = p @ rot(r['axis'], r['angle']).T + o
            p = (p - 0.5) @ R.T + 0.5
            nn = R @ np.array(n)
            nn = tuple(int(round(v)) for v in nn)
            if uvlock and (rx or ry) and not r:
                q = [{(0, 1, 0): (c[0], c[2]), (0, -1, 0): (c[0], 1 - c[2]), (0, 0, 1): (c[0], 1 - c[1]), (0, 0, -1): (1 - c[0], 1 - c[1]),
                      (1, 0, 0): (1 - c[2], 1 - c[1]), (-1, 0, 0): (c[2], 1 - c[1])}[nn] for c in p]
                q = [(a * 16, b * 16) for a, b in q]
            tex = face['texture']
            while isinstance(tex, str) and tex.startswith('#'):
                tex = m['textures'].get(tex[1:], 'missing')
            out.append((p, np.array(q, float), tex, nn if 'cullface' in face else None, 'tintindex' in face))
    return out


def box(x0, y0, z0, x1, y1, z1, color):
    m = {'textures': {}, 'elements': [{'from': [x0, y0, z0], 'to': [x1, y1, z1], 'faces': {d: {'texture': color} for d in FACES}}]}
    return quads(m)


ANGLE = {'south': 0, 'west': 90, 'north': 180, 'east': 270}


def spin(qs, deg):
    R = rot('y', -deg)
    return [((p - 0.5) @ R.T + 0.5, uv, t, None, ti) for p, uv, t, _, ti in qs]


def special(name, p):
    """Blocks the game draws with code instead of a model."""
    if name.endswith('chest'):
        c = (150, 105, 45) if name != 'ender_chest' else (30, 45, 50)
        return spin(box(1, 0, 1, 15, 9, 15, c) + box(1, 9, 1, 15, 14, 15, tuple(int(v * .9) for v in c)) + box(7, 7, 15, 9, 11, 16, (190, 190, 190)), ANGLE[p['facing']])
    if name.endswith('_bed'):
        c = DYE[name[:-4]]
        q = box(0, 3, 0, 16, 9, 16, c) + box(0, 0, 0, 3, 3, 3, (130, 100, 60)) + box(13, 0, 0, 16, 3, 3, (130, 100, 60))
        if p['part'] == 'head':
            q += box(1, 9, 9, 15, 10, 15, (235, 235, 235))
        return spin(q, ANGLE[p['facing']])
    if name.endswith('_banner'):
        c = DYE[name.replace('_wall', '')[:-7]]
        if 'wall' in name:
            return spin(box(1, -12, 0, 15, 14, 1.5, c), ANGLE[p['facing']])
        return spin(box(7, 0, 7, 9, 30, 9, (130, 100, 60)) + box(1, 4, 9, 15, 29, 10, c), int(p['rotation']) * 22.5)
    if name.endswith('_sign'):
        if 'hanging' in name:
            q = box(1, 0, 7, 15, 10, 9, (165, 130, 80)) + box(2, 10, 7.5, 3, 16, 8.5, (60, 60, 70)) + box(13, 10, 7.5, 14, 16, 8.5, (60, 60, 70))
            return spin(q, ANGLE[p['facing']] if 'facing' in p else int(p['rotation']) * 22.5)
        if 'wall' in name:
            return spin(box(0, 4, 0, 16, 12, 1.5, (165, 130, 80)), ANGLE[p['facing']])
        return spin(box(0, 8, 7, 16, 16, 9, (165, 130, 80)) + box(7, 0, 7, 9, 8, 9, (110, 85, 50)), int(p['rotation']) * 22.5)
    if name.endswith('_skull') or name.endswith('_head'):
        c = (190, 190, 180) if 'skeleton' in name else (85, 125, 70)
        return spin(box(4, 0, 4, 12, 8, 12, c), ANGLE[p['facing']] if 'facing' in p else int(p['rotation']) * 22.5)
    if name in ('water', 'lava'):
        c = (45, 75, 130) if name == 'water' else (220, 110, 20)
        return box(0, 0, 0, 16, 14, 16, c)
    if name == 'decorated_pot':
        return box(1, 0, 1, 15, 16, 15, (140, 80, 60))
    return None


@functools.cache
def shape(block):
    ns, name = block[0].split(':')
    given = dict(block[1])
    if ns == 'minecraft':
        p = {k: v[1] for k, v in blocks().get(name, {}).items()}
        p.update(given)
        s = special(name, p)
        if s is not None:
            return s
        st = states().get(name)
    else:
        p = given
        f = f'{MOD}/blockstates/{name}.json'
        st = json.load(open(f)) if os.path.exists(f) else None
    if st is None:
        return box(0, 0, 0, 16, 16, 16, (200, 0, 200))
    picks = []
    if 'variants' in st:
        for key, v in st['variants'].items():
            if all(p.get(a) == b for a, b in (c.split('=') for c in key.split(',') if c)):
                picks.append(v)
                break
    else:
        def match(w):
            if 'OR' in w: return any(match(q) for q in w['OR'])
            if 'AND' in w: return all(match(q) for q in w['AND'])
            return all(p.get(a) in str(b).split('|') for a, b in w.items())
        picks = [q['apply'] for q in st['multipart'] if match(q.get('when', {}))]
    out = []
    for v in picks:
        v = v[0] if isinstance(v, list) else v
        out += quads(model(v['model']), v.get('x', 0), v.get('y', 0), v.get('uvlock', False))
    return out


@functools.cache
def full(block):
    """True for an opaque full cube (hides the faces behind it)."""
    n = clean(block[0])
    if any(w in n for w in ('glass', 'leaves', 'spawner', 'grate', 'ice', 'cobweb', 'slime', 'honey_block', 'trapdoor', 'door')):
        return False
    q = shape(block)
    lo = min((p.min() for p, *_ in q), default=1)
    solid = {d for p, _, _, d, _ in q if d and abs(p.max(0) - p.min(0)).prod() == 0 and sorted(p.max(0) - p.min(0))[1] > 0.99}
    return len(solid) == 6 and lo >= -0.01


ZOMBIE = [box(4, 0, 6, 8, 12, 10, (52, 58, 92)) + box(8, 0, 6, 12, 12, 10, (46, 52, 84)) + box(4, 12, 6, 12, 24, 10, (78, 92, 84))
          + box(1, 12, 6, 4, 24, 10, (92, 122, 74)) + box(12, 12, 6, 15, 24, 10, (92, 122, 74)) + box(4, 23, 7, 12, 31, 15, (98, 130, 78))]


def build(cells, entities=(), keep=lambda x, y, z: True, ground=None, margin=0, seed=1):
    """cells: {(x,y,z): (id, props)}. Returns dict of numpy arrays plus the atlas."""
    cells = {k: v for k, v in cells.items() if v[0] not in ('minecraft:air', 'minecraft:structure_void') and keep(*k)}
    if margin:
        xs = [k[0] for k in cells]; zs = [k[2] for k in cells]
        r = random.Random(seed)
        gb = ('minecraft:grass_block', ())
        for x in range(min(xs) - margin, max(xs) + margin + 1):
            for z in range(min(zs) - margin, max(zs) + margin + 1):
                if not (min(xs) <= x <= max(xs) and min(zs) <= z <= max(zs)) or not any((x, y, z) in cells for y in range(ground - 2, ground + 1)):
                    if keep(x, ground, z):
                        cells[(x, ground, z)] = gb
                        if r.random() < 0.06 and (x, ground + 1, z) not in cells:
                            cells[(x, ground + 1, z)] = ('minecraft:short_grass', ())
    at = Atlas()
    pos, uvs, col, nor = [], [], [], []
    opaque = {k for k, v in cells.items() if full(v)}
    T = 1 / at.N
    for (x, y, z), b in cells.items():
        name = clean(b[0])
        tint = TINT.get(name)
        glass = 'glass' in name
        for p, uv, tex, cull, tinted in shape(b):
            if cull:
                nb = (x + cull[0], y + cull[1], z + cull[2])
                if nb in opaque or ((glass or name in ('water',)) and cells.get(nb, ('',))[0] == b[0]):
                    continue
            i = at.get(tex)
            n = np.cross(p[1] - p[0], p[2] - p[0])
            n = n / (np.linalg.norm(n) or 1)
            base = np.array(tint if tint and tinted else (1, 1, 1), float)
            ao = [1.0] * 4
            if cull:
                a = [j for j in range(3) if cull[j] == 0]
                o = (x + cull[0], y + cull[1], z + cull[2])
                for vi in range(4):
                    s = [1 if p[vi][j] > 0.5 else -1 for j in a]
                    n1 = list(o); n1[a[0]] += s[0]
                    n2 = list(o); n2[a[1]] += s[1]
                    n3 = list(n1); n3[a[1]] += s[1]
                    k = (tuple(n1) in opaque) + (tuple(n2) in opaque)
                    k = 3 if k == 2 else k + (tuple(n3) in opaque)
                    ao[vi] = (1, 0.82, 0.66, 0.5)[k]
            e = 0.02
            tu, tv = i % at.N, i // at.N
            order = (0, 1, 2, 0, 2, 3) if ao[0] + ao[2] >= ao[1] + ao[3] else (1, 2, 3, 1, 3, 0)
            for vi in order:
                pos.append(p[vi] + (x, y, z))
                uu = min(max(uv[vi][0] / 16, 0), 1) * (1 - 2 * e) + e
                vv = min(max(uv[vi][1] / 16, 0), 1) * (1 - 2 * e) + e
                uvs.append(((tu + uu) * T, 1 - (tv + vv) * T))
                col.append(base * ao[vi])
                nor.append(n)
    for (x, y, z, yaw) in entities:
        if not keep(int(x), int(y), int(z)):
            continue
        for p, uv, tex, _, _ in spin(ZOMBIE[0], yaw):
            i = at.get(tex); tu, tv = i % at.N, i // at.N
            n = np.cross(p[1] - p[0], p[2] - p[0]); n = n / (np.linalg.norm(n) or 1)
            for vi in (0, 1, 2, 0, 2, 3):
                pos.append(p[vi] + (x - .5, y, z - .5)); uvs.append(((tu + .5) * T, 1 - (tv + .5) * T)); col.append((1, 1, 1)); nor.append(n)
    f = lambda a: np.array(a, np.float32)
    return dict(pos=f(pos), uv=f(uvs), col=f(col), nor=f(nor), atlas=at.img)
