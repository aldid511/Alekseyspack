"""Textured preview renderer: draws block grids with the real 1.21.1 block models, textures, shadows and corner shading.

    import mcrender
    scene = mcrender.Scene(cells)                      # {(x, y, z): (name, ((prop, value), ...))}
    mcrender.shoot([(scene, 'out.png', dict(az=35, el=30))])

`cells` uses the same keys as Grid.cells in den_skyscraper.py. az = compass direction the camera stands in (0 = south,
90 = east), el = height angle. keep=lambda x, y, z: ... on Scene cuts the building open.

Needs once (nothing from it is committed or shipped):
    mkdir -p ~/.cache/mcrender && cd ~/.cache/mcrender && npm i minecraft-assets three --ignore-scripts
and Playwright's Chromium.
"""
import glob, http.server, json, math, os, struct, subprocess, tempfile, threading
from functools import lru_cache
from PIL import Image

CACHE = os.environ.get('MCRENDER_CACHE', os.path.expanduser('~/.cache/mcrender'))
MC = CACHE + '/node_modules/minecraft-assets/minecraft-assets/data/1.21.1/'
HERE = os.path.dirname(os.path.abspath(__file__))
MODTEX = os.path.join(HERE, '../../custom-mods/alekseyshordes/src/main/resources/assets/alekseyshordes/textures/block/')

STATES = json.load(open(MC + 'blocks_states.json'))
MODELS = json.load(open(MC + 'blocks_models.json'))
DIRS = {'down': (0, -1, 0), 'up': (0, 1, 0), 'north': (0, 0, -1), 'south': (0, 0, 1), 'west': (-1, 0, 0), 'east': (1, 0, 0)}
NAME = {v: k for k, v in DIRS.items()}
GRASS, FOLIAGE = (0x8a, 0xa8, 0x55), (0x6d, 0x96, 0x38)
TINT = {'spruce_leaves': (0x61, 0x99, 0x61), 'birch_leaves': (0x80, 0xa7, 0x55), 'water': (0x3f, 0x76, 0xe4),
        'cherry_leaves': (255, 255, 255), 'azalea_leaves': (255, 255, 255), 'flowering_azalea_leaves': (255, 255, 255), 'lily_pad': (0x20, 0x80, 0x30), 'redstone_wire': (0x90, 0, 0)}
DYES = 'white orange magenta light_blue yellow lime pink gray light_gray cyan purple blue brown green red black'.split()


def strip(n):
    return n.split(':')[-1].removeprefix('block/')


@lru_cache(None)
def model(name):
    m = MODELS.get(strip(name)) or {}
    tex, el = {}, None
    if 'parent' in m:
        tex, el = model(m['parent'])
        tex = dict(tex)
    tex.update(m.get('textures', {}))
    return tex, m.get('elements', el)


def rot(p, axis, deg, o=(8, 8, 8)):
    a = math.radians(deg)
    c, s = math.cos(a), math.sin(a)
    x, y, z = (p[i] - o[i] for i in range(3))
    if axis == 'x': y, z = y * c - z * s, y * s + z * c
    elif axis == 'y': x, z = x * c + z * s, -x * s + z * c
    else: x, y = x * c - y * s, x * s + y * c
    return (x + o[0], y + o[1], z + o[2])


def corners(d, f, t):
    """Corners in texture order: top left, bottom left, bottom right, top right, seen from outside."""
    (x0, y0, z0), (x1, y1, z1) = f, t
    return {'north': [(x1, y1, z0), (x1, y0, z0), (x0, y0, z0), (x0, y1, z0)],
            'south': [(x0, y1, z1), (x0, y0, z1), (x1, y0, z1), (x1, y1, z1)],
            'west': [(x0, y1, z0), (x0, y0, z0), (x0, y0, z1), (x0, y1, z1)],
            'east': [(x1, y1, z1), (x1, y0, z1), (x1, y0, z0), (x1, y1, z0)],
            'up': [(x0, y1, z0), (x0, y1, z1), (x1, y1, z1), (x1, y1, z0)],
            'down': [(x0, y0, z1), (x0, y0, z0), (x1, y0, z0), (x1, y0, z1)]}[d]


def world_uv(d, p):
    x, y, z = p
    return {'north': (16 - x, 16 - y), 'south': (x, 16 - y), 'west': (z, 16 - y), 'east': (16 - z, 16 - y),
            'up': (x, z), 'down': (x, 16 - z)}[d]


def near(v):
    return max(DIRS, key=lambda d: sum(a * b for a, b in zip(DIRS[d], v)))


def box(f, t, tex, tint=None, rx=0, ry=0, uvs=None, faces=None):
    """Quads of one box. tex: name or {dir: name}."""
    out = []
    for d in DIRS:
        if faces and d not in faces: continue
        n = tex if isinstance(tex, str) else tex.get(d, tex.get('*'))
        if not n: continue
        cs = corners(d, f, t)
        uv = uvs[d] if uvs else [world_uv(d, p) for p in cs]
        ps = [rot(rot(p, 'x', -rx), 'y', -ry) for p in cs]
        nd = rot(rot(tuple(c + 8 for c in DIRS[d]), 'x', -rx), 'y', -ry)
        out.append((ps, uv, n, tint, None, near(tuple(c - 8 for c in nd))))
    return out


FACE_Y = {'south': 0, 'west': 90, 'north': 180, 'east': 270}


def ent_uv(u, v, w, h, d, size=64):
    """Uvs of a model box in an entity texture (chest style), scaled to 16."""
    k = 16 / size
    def r(a, b, c, e, flip=False):
        a, b, c, e = a * k, b * k, c * k, e * k
        return [(a, e), (a, b), (c, b), (c, e)] if flip else [(a, b), (a, e), (c, e), (c, b)]
    return {'up': r(u + d, v, u + d + w, v + d), 'down': r(u + d + w, v, u + d + 2 * w, v + d),
            'west': r(u, v + d, u + d, v + d + h, True), 'south': r(u + d, v + d, u + d + w, v + d + h, True),
            'east': r(u + d + w, v + d, u + 2 * d + w, v + d + h, True), 'north': r(u + 2 * d + w, v + d, u + 2 * d + 2 * w, v + d + h, True)}


def special(n, p):
    """Blocks that the game draws with block entities, and our own mod's blocks."""
    ry = FACE_Y.get(p.get('facing'), 0)
    if n == 'supply_crate':
        k = 'supply_crate_' + p.get('kind', 'utility')
        return box((0, 0, 0), (16, 16, 16), {'*': 'mod:' + k + '_side', 'up': 'mod:' + k + '_top', 'down': 'mod:' + k + '_bottom'})
    if n in ('chest', 'trapped_chest', 'ender_chest'):
        t = 'ent:chest/' + {'chest': 'normal', 'trapped_chest': 'trapped', 'ender_chest': 'ender'}[n]
        low, lid = ent_uv(0, 19, 14, 10, 14), ent_uv(0, 0, 14, 5, 14)
        lid['up'] = lid['down']  # the texture stores the lid upside down
        return (box((1, 0, 1), (15, 10, 15), t, ry=ry, uvs=low) + box((1, 9, 1), (15, 14, 15), t, ry=ry, uvs=lid)
                + box((7, 7, 15), (9, 11, 16), 'iron_block', ry=ry))
    if n.endswith('_bed'):
        c = n[:-4]
        q = box((0, 3, 0), (16, 9, 16), {'*': c + '_wool', 'down': 'oak_planks'}, ry=ry)
        legs = [(0, 13), (13, 13)] if p.get('part') == 'head' else [(0, 0), (13, 0)]
        if p.get('part') == 'head':
            q += box((1, 9, 8), (15, 10.5, 15), 'white_wool', ry=ry)
            q += box((0, 0, 15.2), (16, 9.2, 16), 'oak_planks', ry=ry)
        for x, z in legs: q += box((x, 0, z), (x + 3, 3, z + 3), 'oak_planks', ry=ry)
        return q
    if n.endswith('_wall_sign'):
        return box((0, 4.5, 0), (16, 12.5, 1.6), n[:-10] + '_planks', ry=ry)
    if n.endswith('_wall_hanging_sign'):
        return box((1, 0, 7), (15, 10, 9), 'stripped_' + n[:-18] + '_log', ry=ry) + box((0, 14, 6), (16, 16, 10), n[:-18] + '_planks', ry=ry)
    if n.endswith('_hanging_sign'):
        return box((1, 0, 7), (15, 10, 9), 'stripped_' + n[:-13] + '_log', ry=int(p.get('rotation', 0)) * 22.5)
    if n.endswith('_sign'):
        r = int(p.get('rotation', 0)) * 22.5
        return box((0, 9, 7.2), (16, 17, 8.8), n[:-5] + '_planks', ry=r) + box((7.2, 0, 7.2), (8.8, 9, 8.8), n[:-5] + '_planks', ry=r)
    if n.endswith('_wall_banner'):
        return box((1, -14, .5), (15, 14, 1.5), n[:-12] + '_wool', ry=ry)
    if n.endswith('_banner'):
        r = int(p.get('rotation', 0)) * 22.5
        return box((1, 1, 8.5), (15, 28, 9.5), n[:-7] + '_wool', ry=r) + box((7.3, 0, 7.3), (8.7, 28, 8.7), 'oak_planks', ry=r)
    if n.endswith('_head') or n.endswith('_skull'):
        t = 'ent:skeleton/skeleton' if n.startswith('skeleton') else 'ent:zombie/zombie'
        size = 64
        uv = ent_uv(0, 0, 8, 8, 8)
        if 'skeleton' in t: uv = {d: [(a, b * 2) for a, b in v] for d, v in uv.items()}
        if 'wall' in n: return box((4, 4, 0), (12, 12, 8), t, ry=ry, uvs=uv)
        return box((4, 0, 4), (12, 8, 12), t, ry=int(p.get('rotation', 0)) * 22.5, uvs=uv)
    if n.endswith('shulker_box'):
        return box((0, 0, 0), (16, 16, 16), n)
    if n == 'decorated_pot':
        return box((1, 0, 1), (15, 16, 15), 'terracotta') + box((4, 16, 4), (12, 19, 12), 'terracotta')
    if n in ('water', 'lava'):
        lv = 14 if p.get('level', '0') == '0' else 8
        return box((0, 0, 0), (16, lv, 16), n + '_still', TINT.get(n), faces=('up',))
    return None


@lru_cache(None)
def quads(key):
    name, props = key[0], dict(key[1]) if len(key) > 1 and key[1] else {}
    n = strip(name)
    props = {k: str(v).lower() for k, v in props.items()}
    sp = special(n, props)
    if sp is not None: return sp
    st = STATES.get(n)
    if not st:
        print('mcrender: no model for', name)
        return box((0, 0, 0), (16, 16, 16), 'magenta_concrete')
    def match(cond):
        return all(props.get(k, 'false' if 'true' in v or 'false' in v else None) in str(v).split('|') for k, v in cond.items())
    apply = []
    if 'variants' in st:
        best = None
        for k, v in st['variants'].items():
            c = dict(x.split('=') for x in k.split(',') if x)
            if all(props.get(a, b) == b for a, b in c.items()):
                best = v
                break
        if best: apply = [best]
    else:
        for part in st['multipart']:
            w = part.get('when')
            ok = w is None or (any(all(match({k: str(v)}) for k, v in o.items()) for o in w['OR']) if 'OR' in w
                               else all(match(o) for o in w['AND']) if 'AND' in w else match({k: str(v) for k, v in w.items()}))
            if ok: apply.append(part['apply'])
    out = []
    for a in apply:
        a = a[0] if isinstance(a, list) else a
        tex, els = model(a['model'])
        rx, ry = a.get('x', 0), a.get('y', 0)
        for e in els or []:
            for d, f in e['faces'].items():
                t = f['texture']
                while t.startswith('#'): t = tex.get(t[1:], 'missing')
                cs = corners(d, e['from'], e['to'])
                if 'uv' in f:
                    u0, v0, u1, v1 = f['uv']
                    uv = [(u0, v0), (u0, v1), (u1, v1), (u1, v0)]
                else:
                    uv = [world_uv(d, p) for p in cs]
                k = f.get('rotation', 0) // 90
                uv = uv[k:] + uv[:k]
                if 'rotation' in e:
                    r = e['rotation']
                    cs = [rot(p, r['axis'], r['angle'], r['origin']) for p in cs]
                    if r.get('rescale'):
                        s = 1 / math.cos(math.radians(r['angle']))
                        i = {'x': 0, 'y': 1, 'z': 2}[r['axis']]
                        cs = [tuple(v if j == i else (v - r['origin'][j]) * s + r['origin'][j] for j, v in enumerate(p)) for p in cs]
                ps = [rot(rot(p, 'x', -rx), 'y', -ry) for p in cs]
                turn = lambda dd: near(tuple(c - 8 for c in rot(rot(tuple(c + 8 for c in DIRS[dd]), 'x', -rx), 'y', -ry)))
                nd = turn(d)
                if a.get('uvlock') and 'rotation' not in e: uv = [world_uv(nd, p) for p in ps]
                tint = None
                if 'tintindex' in f and n != 'stonecutter':
                    tint = TINT.get(n, FOLIAGE if 'leaves' in n or 'vine' in n else GRASS)
                out.append((ps, uv, strip(t), tint, turn(f['cullface']) if 'cullface' in f else None, nd))
    return out


CLEAR = ('glass', 'leaves', 'ice', 'grate', 'spawner', 'slime', 'honey', 'scaffolding', 'beacon', 'chorus')


@lru_cache(None)
def opaque(key):
    n = strip(key[0])
    if n == 'supply_crate' or n.endswith('shulker_box'): return True
    if any(c in n for c in CLEAR) or special(n, dict(key[1]) if len(key) > 1 and key[1] else {}) is not None: return False
    qs = quads(key)
    full = {q[4] for q in qs if q[4] and all(min(abs(c), abs(c - 16)) < .01 for p in q[0] for c in p)}
    return len(full) == 6


class Scene:
    def __init__(self, cells, keep=None, title=None):
        self.cells = {k: v for k, v in cells.items() if strip(v[0]) not in ('air', 'cave_air', 'structure_void', 'jigsaw', 'barrier', 'light')
                      and (keep is None or keep(*k))}
        self.title = title

    def build(self, atlas):
        c = self.cells
        solid = {k for k, v in c.items() if opaque(v)}
        pos, uvs, col, nor = [], [], [], []
        for (x, y, z), key in c.items():
            glass = 'glass' in key[0]
            for ps, uv, tex, tint, cull, nd in quads(key):
                if cull:
                    o = DIRS[cull]
                    q = (x + o[0], y + o[1], z + o[2])
                    if q in solid or (glass and c.get(q, ('',))[0] == key[0] and 'pane' not in key[0]): continue
                u0, v0, tw = atlas.slot(tex)
                ox, oy, oz = DIRS[nd]
                tr, tg, tb = (v / 255 for v in tint) if tint else (1, 1, 1)
                cross = not cull and nd not in ('up', 'down') and any(abs(ps[0][i] - ps[2][i]) > .01 for i in (0, 2)) and ps[0][0] != ps[2][0] and ps[0][2] != ps[2][2]
                vs = []
                for (px, py, pz), (u, v) in zip(ps, uv):
                    ao = 1.0
                    if not cross:
                        # corner shading: look at the three cells around this vertex on the face's side
                        wx, wy, wz = x + px / 16, y + py / 16, z + pz / 16
                        hit = 0
                        for a in (-.25, .25):
                            for b in (-.25, .25):
                                s = (wx + ox * .3, wy + a, wz + b) if ox else (wx + a, wy + oy * .3, wz + b) if oy else (wx + a, wy + b, wz + oz * .3)
                                if tuple(map(math.floor, s)) in solid: hit += 1
                        ao = 1 - .19 * min(hit, 3)
                    u, v = min(max(u, .02), 15.98), min(max(v, .02), 15.98)
                    vs.append(((x + px / 16, y + py / 16, z + pz / 16), (u0 + u * tw / 16, v0 + v * tw / 16), (tr * ao, tg * ao, tb * ao)))
                order = (0, 1, 2, 0, 2, 3) if vs[0][2][1] + vs[2][2][1] >= vs[1][2][1] + vs[3][2][1] else (1, 2, 3, 1, 3, 0)
                (ax, ay, az), (bx, by, bz), (cx, cy, cz) = vs[0][0], vs[1][0], vs[2][0]
                nn = (0, 1, 0) if cross else ((by - ay) * (cz - az) - (bz - az) * (cy - ay), (bz - az) * (cx - ax) - (bx - ax) * (cz - az), (bx - ax) * (cy - ay) - (by - ay) * (cx - ax))
                for i in order:
                    pos += vs[i][0]; uvs += vs[i][1]; col += vs[i][2]; nor += nn
        return pos, uvs, col, nor


class Atlas:
    N = 64

    def __init__(self):
        self.img = Image.new('RGBA', (self.N * 16 * 2, self.N * 16), (0, 0, 0, 0))
        self.small, self.big, self.n64 = {}, {}, 0

    def slot(self, tex):
        W, H = self.img.size
        if tex.startswith('ent:'):
            if tex not in self.big:
                im = Image.open(MC + 'entity/' + tex[4:] + '.png').convert('RGBA')
                i = len(self.big)
                at = (W - 64 * (i % 4 + 1), H - 64 * (i // 4 + 1))
                self.img.paste(im.crop((0, 0, 64, 64)), at)
                self.big[tex] = (at[0] / W, at[1] / H, 64)
            u, v, s = self.big[tex]
            return _Slot(u, v, s, W, H)
        if tex not in self.small:
            path = MODTEX + tex[4:] + '.png' if tex.startswith('mod:') else MC + 'blocks/' + tex + '.png'
            try:
                im = Image.open(path).convert('RGBA')
            except FileNotFoundError:
                print('mcrender: no texture', tex)
                im = Image.new('RGBA', (16, 16), (255, 0, 255, 255))
            w = im.width
            im = im.crop((0, 0, w, w)).resize((16, 16), Image.NEAREST)
            i = len(self.small)
            at = (i % self.N * 16, i // self.N * 16)
            self.img.paste(im, at)
            self.small[tex] = (at[0] / W, at[1] / H, 16)
        u, v, s = self.small[tex]
        return _Slot(u, v, s, W, H)


def _Slot(u, v, s, W, H):
    # the atlas is twice as wide as tall: u and v scale differently, so hand back v in u units and fix it on the page
    return u * W, v * H, s


PAGE = r'''<!doctype html><body style="margin:0"><script type="importmap">{"imports":{"three":"/three/three.module.js"}}</script>
<script type="module">
import * as T from 'three';
const r=new T.WebGLRenderer({antialias:true,preserveDrawingBuffer:true});document.body.append(r.domElement);
r.shadowMap.enabled=true;r.shadowMap.type=T.PCFSoftShadowMap;r.outputColorSpace=T.SRGBColorSpace;
let atlas,geos={};
window.setup=async()=>{atlas=await new T.TextureLoader().loadAsync('/atlas.png');atlas.magFilter=atlas.minFilter=T.NearestFilter;atlas.generateMipmaps=false;atlas.flipY=false;atlas.colorSpace=T.SRGBColorSpace;};
window.shot=async(o)=>{
 if(!geos[o.geo]){for(const k in geos){geos[k].dispose();delete geos[k];}
  const b=await(await fetch('/'+o.geo)).arrayBuffer();const n=new Uint32Array(b,0,1)[0];const g=new T.BufferGeometry();
  g.setAttribute('position',new T.BufferAttribute(new Float32Array(b,4,n*3),3));
  g.setAttribute('uv',new T.BufferAttribute(new Float32Array(b,4+n*12,n*2),2));
  g.setAttribute('color',new T.BufferAttribute(new Float32Array(b,4+n*20,n*3),3));
  g.setAttribute('normal',new T.BufferAttribute(new Float32Array(b,4+n*32,n*3),3));g.normalizeNormals();g.computeBoundingBox();geos[o.geo]=g;}
 const g=geos[o.geo],s=new T.Scene();s.background=new T.Color(o.sky);
 const m=new T.MeshLambertMaterial({map:atlas,vertexColors:true,alphaTest:.3,side:T.FrontSide,shadowSide:T.DoubleSide});
 const me=new T.Mesh(g,m);me.castShadow=me.receiveShadow=true;s.add(me);
 const bb=g.boundingBox,c=o.at?new T.Vector3(...o.at):bb.getCenter(new T.Vector3()),R=bb.getSize(new T.Vector3()).length()/2;
 s.add(new T.HemisphereLight(0xdfe9ff,0x8a7f70,o.amb));
 const sun=new T.DirectionalLight(0xfff0d8,o.sun);const sa=o.sunaz*Math.PI/180,se=o.sunel*Math.PI/180;const bc=bb.getCenter(new T.Vector3());
 sun.position.set(bc.x+Math.sin(sa)*Math.cos(se)*R*2,bc.y+Math.sin(se)*R*2,bc.z+Math.cos(sa)*Math.cos(se)*R*2);sun.target.position.copy(bc);
 sun.castShadow=true;sun.shadow.mapSize.set(4096,4096);Object.assign(sun.shadow.camera,{left:-R,right:R,top:R,bottom:-R,near:.1,far:R*4});sun.shadow.bias=-.0004;sun.shadow.normalBias=.04;s.add(sun,sun.target);
 r.setPixelRatio(1);r.setSize(o.w,o.h);
 const a=o.az*Math.PI/180,e=o.el*Math.PI/180,dir=new T.Vector3(Math.sin(a)*Math.cos(e),Math.sin(e),Math.cos(a)*Math.cos(e));
 let cam;
 if(o.eye){cam=new T.PerspectiveCamera(o.fov||70,o.w/o.h,.05,2000);cam.position.set(...o.eye);cam.lookAt(c);}
 else{cam=new T.OrthographicCamera(-1,1,1,-1,.1,R*8);cam.position.copy(c).addScaledVector(dir,R*3);cam.lookAt(c);cam.updateMatrixWorld();
  let x=[1e9,-1e9],y=[1e9,-1e9];const P=g.attributes.position,v=new T.Vector3();
  for(let i=0;i<P.count;i+=3){v.fromBufferAttribute(P,i).applyMatrix4(cam.matrixWorldInverse);x=[Math.min(x[0],v.x),Math.max(x[1],v.x)];y=[Math.min(y[0],v.y),Math.max(y[1],v.y)];}
  let hw=(x[1]-x[0])/2*1.03/(o.zoom||1),hh=(y[1]-y[0])/2*1.03/(o.zoom||1),cx=o.at?0:(x[0]+x[1])/2,cy=o.at?0:(y[0]+y[1])/2;const as=o.w/o.h;if(hw/hh<as)hw=hh*as;else hh=hw/as;
  Object.assign(cam,{left:cx-hw,right:cx+hw,top:cy+hh,bottom:cy-hh});}
 cam.updateProjectionMatrix();if(o.fog)s.fog=new T.Fog(o.sky,o.fog*.3,o.fog);
 r.render(s,cam);return r.domElement.toDataURL('image/png');};
window.ready=1;
</script>'''

NODE = r'''const {chromium}=require('playwright'),fs=require('fs');(async()=>{const [,,url,jobs]=process.argv;
const b=await chromium.launch({args:['--use-gl=angle','--use-angle=swiftshader','--enable-unsafe-swiftshader','--ignore-gpu-blocklist']});
const p=await b.newPage();p.on('console',m=>{if(m.type()=='error')console.log(m.text())});p.on('pageerror',e=>console.log(''+e));p.setDefaultTimeout(600000);
await p.goto(url);await p.waitForFunction('window.ready');await p.evaluate('setup()');
for(const j of JSON.parse(fs.readFileSync(jobs))){const d=await p.evaluate(o=>shot(o),j);fs.writeFileSync(j.out,Buffer.from(d.split(',')[1],'base64'));}
await b.close();})()'''


def shoot(jobs):
    """jobs: [(Scene, png path, options)]. Options: az, el, w, h, zoom, at, eye (perspective from a point), fov, sky, sun, amb."""
    import array
    tmp = tempfile.mkdtemp(prefix='mcrender')
    atlas, ids, todo = Atlas(), {}, []
    for scene, out, opt in jobs:
        if id(scene) not in ids:
            ids[id(scene)] = f'geo{len(ids)}'
            pos, uv, col, nor = scene.build(atlas)
            W, H = atlas.img.size
            uv = [v / (W if i % 2 == 0 else H) for i, v in enumerate(uv)]
            with open(f'{tmp}/{ids[id(scene)]}', 'wb') as f:
                f.write(struct.pack('<I', len(pos) // 3))
                for a in (pos, uv, [max(c, 0) ** 2.2 for c in col], nor): array.array('f', a).tofile(f)
        o = dict(az=35, el=30, w=900, h=700, sky='#b9c4cc', sun=3.0, amb=2.5, sunaz=60, sunel=48)
        o.update(opt)
        ss = o.pop('ss', 2)
        size = (o['w'], o['h'])
        o.update(w=size[0] * ss, h=size[1] * ss, geo=ids[id(scene)], out=os.path.abspath(out))
        todo.append((o, size, scene.title))
    atlas.img.save(tmp + '/atlas.png')
    open(tmp + '/index.html', 'w').write(PAGE)
    json.dump([o for o, _, _ in todo], open(tmp + '/jobs.json', 'w'))
    open(tmp + '/shoot.js', 'w').write(NODE)
    if not os.path.exists(tmp + '/three'): os.symlink(CACHE + '/node_modules/three/build', tmp + '/three')

    class H(http.server.SimpleHTTPRequestHandler):
        def __init__(self, *a): super().__init__(*a, directory=tmp)
        def log_message(self, *a): pass
    srv = http.server.ThreadingHTTPServer(('127.0.0.1', 0), H)
    threading.Thread(target=srv.serve_forever, daemon=True).start()
    r = subprocess.run(['node', tmp + '/shoot.js', f'http://127.0.0.1:{srv.server_port}/index.html', tmp + '/jobs.json'],
                       capture_output=True, text=True)
    srv.shutdown()
    if r.returncode or r.stdout.strip(): print('mcrender:', r.stdout[-2000:], r.stderr[-2000:])
    for o, size, title in todo:
        im = Image.open(o['out']).convert('RGB').resize(size, Image.LANCZOS)
        im.save(o['out'])
    subprocess.run(['rm', '-rf', tmp])


def sheet(paths, out, cols=2, labels=None, title=None, pad=8):
    """Joins pictures into one sheet with a label above each."""
    from PIL import ImageDraw, ImageFont
    try:
        F = ImageFont.truetype('DejaVuSans-Bold.ttf', 20)
    except OSError:
        F = ImageFont.load_default(20)
    ims = [Image.open(p) for p in paths]
    w, h = max(i.width for i in ims), max(i.height for i in ims)
    rows = -(-len(ims) // cols)
    top = 44 if title else 0
    S = Image.new('RGB', (cols * (w + pad) + pad, rows * (h + 34 + pad) + pad + top), (24, 26, 30))
    d = ImageDraw.Draw(S)
    if title: d.text((pad + 4, 12), title, fill=(255, 220, 150), font=F)
    for i, im in enumerate(ims):
        x, y = pad + i % cols * (w + pad), top + pad + i // cols * (h + 34 + pad)
        if labels: d.text((x + 4, y + 5), labels[i], fill=(235, 235, 235), font=F)
        S.paste(im, (x, y + 34))
    S.save(out)
