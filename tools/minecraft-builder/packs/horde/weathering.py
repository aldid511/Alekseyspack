"""Optional post-processing. Nothing here runs unless a builder or --passes asks for it.

Two parts:
  Ruin     brush methods (rubble, blast, vines, trees...) a pack can mix into its own Grid subclass.
  PASSES   whole-build effects by name: apply(grid, ['overgrown', 'burnt'], seed). Add your own with @weather.
"""
import math, random
import perches
from clutter import radius
from grid import AIR, B, DIRS, OPP, ORDER, Noise, bid, is_air, is_full


class Ruin:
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
                    if y - h < 1 or not is_air(self.get(q[0], y - h, q[2])): break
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

    def webs(self, box, p=0.25):
        for x in range(box[0], box[3] + 1):
            for y in range(box[1], box[4] + 1):
                for z in range(box[2], box[5] + 1):
                    if is_air(self.get(x, y, z)) and is_full(self.get(x, y + 1, z)):
                        n = sum(is_full(self.get(x + a, y, z + c)) for a, c in DIRS.values())
                        if n >= 2 and self.rng.random() < p: self.set(x, y, z, B('cobweb'))


PASSES = {}
CONTAINERS = ('chest', 'trapped_chest', 'barrel')


def weather(fn):
    PASSES[fn.__name__] = fn
    return fn


def apply(g, names, seed=1):
    for i, n in enumerate(names):
        if n not in PASSES:
            raise ValueError(f'unknown pass {n!r}; choose from {", ".join(PASSES)}')
        PASSES[n](g, random.Random(seed * 1009 + i), Noise(seed * 31 + i))
    return g


def blocks(g):
    return [(p, b) for p, b in g.cells.items() if not is_air(b)]


@weather
def overgrown(g, rng, noise):
    """Moss and cracks in patches, vines down outside walls, weeds on soil."""
    moss = {'cobblestone': 'mossy_cobblestone', 'stone_bricks': 'mossy_stone_bricks', 'cobblestone_stairs': 'mossy_cobblestone_stairs',
            'stone_brick_stairs': 'mossy_stone_brick_stairs', 'cobblestone_slab': 'mossy_cobblestone_slab', 'stone_brick_slab': 'mossy_stone_brick_slab'}
    for p, b in blocks(g):
        if bid(b) in moss and noise(*p, 4) > 0.45:
            g.set(*p, ('minecraft:' + moss[bid(b)], b[1]))
    for (x, y, z), b in blocks(g):
        if bid(b) == 'grass_block' and is_air(g.get(x, y + 1, z)) and rng.random() < 0.25:
            g.set(x, y + 1, z, B(rng.choice(['short_grass', 'short_grass', 'fern'])))
        if y < 2 or not is_full(b):
            continue
        for d, (dx, dz) in DIRS.items():
            if noise(x + dx, y, z + dz, 5) < 0.62 or rng.random() > 0.5:
                continue
            for h in range(rng.randint(1, 5)):
                if y - h < 1 or (x + dx, y - h, z + dz) in g.cells and not is_air(g.get(x + dx, y - h, z + dz)):
                    break
                g.set(x + dx, y - h, z + dz, B('vine', **{OPP[d]: 'true'}))


@weather
def burnt(g, rng, noise):
    """Charred patches; wood and glass in them burn away."""
    char = [B('blackstone'), B('coal_block'), B('black_concrete_powder'), B('gray_concrete_powder')]
    wood = ('planks', 'log', 'wood', 'wool')
    for p, b in blocks(g):
        n, heat = bid(b), noise(*p, 5)
        if heat < 0.52:
            continue
        if 'glass' in n or n.endswith(('_door', '_carpet', '_leaves', '_bed')) or (any(w in n for w in wood) and rng.random() < (heat - 0.5) * 2):
            g.set(*p, AIR)
        elif is_full(b) and rng.random() < 0.7:
            g.set(*p, rng.choice(char))


@weather
def boarded_up(g, rng, noise):
    """Planks over most windows. A window is glass at eye height or higher."""
    for p, b in blocks(g):
        if 'glass' in bid(b) and p[1] > 0 and noise(*p, 2.5) > 0.4:
            g.set(*p, B('spruce_planks' if rng.random() < 0.7 else 'oak_planks'))


@weather
def looted(g, rng, noise):
    """Containers emptied or gone, broken glass, doors left open or missing."""
    for p, b in blocks(g):
        n = bid(b)
        if n in CONTAINERS:
            g.bent.pop(p, None)
            if rng.random() < 0.35:
                g.set(*p, AIR)
        elif 'glass' in n and rng.random() < 0.3:
            g.set(*p, AIR)
        elif n.endswith('_door') and dict(b[1]).get('half') == 'lower':
            x, y, z = p
            gone = rng.random() < 0.35
            for q in (p, (x, y + 1, z)):
                d = g.get(*q)
                if bid(d) == n:
                    g.set(*q, AIR if gone else (d[0], tuple(sorted({**dict(d[1]), 'open': 'true'}.items()))))
