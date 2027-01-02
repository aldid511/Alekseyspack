"""The plan of the fixed map: 8,192 x 8,192 blocks around Atlanta, drawn from above. python3 picture.py out.png   Positions are blocks, x east, z south.

Every position in the game comes from here: gen_atlanta.py calls main() and takes what it returns. The order of the random draws (R) matters,
so add new random things at the end or with their own generator, or the whole map shifts."""
import math, random, sys
import numpy as np
from PIL import Image, ImageDraw, ImageFont
H, S = 4096, 4                      # half the map; blocks per pixel
M = 2 * H // S; R = random.Random(11); rng = np.random.default_rng(7)
P = lambda x, z: ((x + H) / S, (z + H) / S)

def noise(cell, octaves=3):
    out = np.zeros((M, M))
    for o in range(octaves):
        n = max(2, M // (cell >> o)); a = Image.fromarray((rng.random((n + 1, n + 1)) * 255).astype(np.uint8)).resize((M, M), Image.BICUBIC)
        out += np.asarray(a, float) / 255 / 2 ** o
    return (out - out.min()) / (out.max() - out.min())

def curve(pts, wiggle=0, step=24):
    """A smooth line through the points (Catmull-Rom), with some bends"""
    p = [pts[0]] + list(pts) + [pts[-1]]; out = []; ph = R.uniform(0, 6)
    for k in range(1, len(p) - 2):
        a, b, c, d = map(np.array, p[k - 1:k + 3]); n = max(4, int(np.hypot(*(c - b)) / step)); nv = np.array((-(c - b)[1], (c - b)[0])) / max(1, np.hypot(*(c - b)))
        for t in np.linspace(0, 1, n, endpoint=False):
            q = .5 * (2 * b + (c - a) * t + (2 * a - 5 * b + 4 * c - d) * t ** 2 + (3 * b - a - 3 * c + d) * t ** 3)
            out.append(tuple(q + nv * wiggle * math.sin(math.pi * t) * math.sin(t * n * step / 190 + ph)))
    return out + [tuple(pts[-1])]

CITY = {'Atlanta': (0, 0, 1300), 'Marietta': (-2500, -2350, 500), 'Athens': (3050, -1150, 500), 'Griffin': (500, 3300, 430)}
TOWN = {'Roswell': (650, -2750), 'Newnan': (-2550, 2450), 'Conyers': (2500, 1050), 'Villa Rica': (-3250, 150), 'Buford': (2550, -3150), 'Covington': (3300, 2700)}
VILLAGE = [(-1000, -3450), (-3500, -1250), (-1650, 3400), (1900, 2350), (1750, -2100), (-2050, 1150), (3650, 700), (2000, 3650), (-3600, 3500), (3700, -2500), (-1150, -2250)]
HIGHWAY = [[(-H, -3700), CITY['Marietta'][:2], (-1150, -1150), (-250, -350), (40, 40), (60, 700), (150, 1700), CITY['Griffin'][:2], (700, H)],
           [(-H, 500), TOWN['Villa Rica'], (-1400, 260), (0, 70), (1350, 280), TOWN['Conyers'], (3300, 1500), (H, 1750)],
           [(H, -3600), TOWN['Buford'], (1150, -1250), (300, -330), (40, 40)],
           [CITY['Athens'][:2], (1900, -950), (1150, -700)], [CITY['Athens'][:2], (H, -1300)]]
RING = [(1450 * math.cos(t) * 1.02, 1450 * math.sin(t)) for t in np.linspace(0, 2 * math.pi, 90)]
AIRPORT, BASE, PRISON, PLANT = (-760, 1960), (1250, 2850), (-2250, -650), (-1750, 2020)
C = {**{k: v[:2] for k, v in CITY.items()}, **TOWN}
COUNTRY = [[C['Marietta'], (-1150, -2250), C['Roswell'], (1750, -2100), C['Buford']], [C['Roswell'], (300, -2000), (100, -1450)], [C['Marietta'], (-3500, -1250), C['Villa Rica']],
           [C['Villa Rica'], (-3000, 1400), C['Newnan']], [C['Newnan'], (-1650, 3400), (-600, 3500), C['Griffin']], [C['Newnan'], (-2050, 1150), (-1350, 520)], [C['Griffin'], (2000, 3650), C['Covington']],
           [C['Covington'], (3000, 1900), C['Conyers']], [C['Conyers'], (3650, 700), (3500, -300), C['Athens']], [C['Athens'], (3700, -2500), C['Buford']], [C['Conyers'], (1900, 2350), BASE, C['Griffin']],
           [(-1000, -3450), (-1150, -2250)], [(-1000, -3450), (-900, -H)], [C['Newnan'], (-3600, 3500), (-H, 3650)], [C['Covington'], (H, 2900)], [C['Athens'], (1750, -2100)], [AIRPORT, (-560, 1700), (-420, 1390)], [AIRPORT, (-300, 2050), (160, 2000)], [PRISON, (-3500, -1250)], [PRISON, (-1450, -300)], [C['Newnan'], PLANT, (-1000, 1060)],
           [(1900, 2350), (1200, 1500), (950, 1100)], [C['Griffin'], (900, H)]]
RIVER = curve([(2300, -H), (1950, -3500), (1150, -3000), (150, -2250), (-1000, -1750), (-1750, -1100), (-2000, 100), (-1800, 1300), (-2150, 2050), (-2150, 3000), (-2700, H)], 130)
CREEK = [curve([(4096, 200), (3000, 250), (2350, 700), (1750, 1700), (2300, 2700), (2500, H)], 90), curve([(-H, -2300), (-3100, -1700), (-2000, -1300), (-1800, -1000)], 60)]
LAKE = (1950, -3480)
# hot zones: (place, radius, heart)
HOT = [((-520, -560), 200, 'T'), ((600, -470), 200, 'T'), ((640, 480), 200, 'T'), ((-560, 560), 200, 'B'), ((560, -930), 160, 'T'), ((1020, 60), 170, 'B'), ((-1020, 40), 170, 'T'), ((330, 980), 170, 'T'),
       ((-960, 880), 150, 'B'), (CITY['Marietta'][:2], 210, 'T'), (CITY['Athens'][:2], 210, 'T'), (BASE, 190, 'B'),
       ((1071, 2633), 190, 'B')]    # the last one: on the bunker the layout put in the woods there
START = {1: [(-1930, 1060), (1870, -2010), (1790, 2270), (-1040, -2140), (3540, 760), (-1540, 3300)], 2: [(-1230, -560), (1180, 700), (1130, -620), (-300, -1200)], 3: [(-830, 330), (330, -720), (270, 640), (-200, -760)], 4: [(-400, -60), (400, -60)]}

# military, in city blocks of 64 from the city's middle: forward base (2 x 2), outposts and command posts (1 each); checkpoints stand on the road into a town
ARMY = {'Atlanta': {'F': (-2, 17), 'O': [(-12, -13), (14, -10), (16, 8), (-16, 6), (6, -17)], 'C': [(2, -8), (-8, 2), (8, 3)]}, 'Marietta': {'O': [(3, 5)], 'C': [(-3, -3)]}, 'Athens': {'O': [(-4, 4)], 'C': [(4, -3)]}, 'Griffin': {'O': [(-4, -2)], 'C': [(2, 3)]}}
# good places for a base, kept free of everything within CLEAR blocks: (x, z), number
CLEAR = 150
BASES = [(2020, -2970), (-1560, 1040), (1860, 900), (-50, -2920), (-950, 3250), (2210, -1380), (-2660, -50), (2380, 1790)]
TAKE = [(930, 800), (790, 3480)]      # a building at the quiet edge of a city, to take over
# packs at fixed hot spots outside the hot zones
PACK = [(-60, -300), (250, 100), (-300, 250), (380, -260), (-150, 480), (-700, -200), (760, -150), (100, 830), (-330, -930), (860, 330), (-760, 240), (560, 760), (-420, 1040), (240, -1020), (-1180, -330), (1190, -200),
        (-2650, -2180), (-2330, -2480), (3200, -1020), (2900, -1300), (640, 3180), (400, 3440)] + [(x + 20, z + 20) for x, z in TOWN.values()] + [(-760, 1960), (-2250, -650), (-1750, 2020)]
CHECKPOINT = [(650, -2560), (-2420, 2320), (2420, 1250), (-3230, 350), (2760, -3070), (3270, 2560)]      # off the highways, so those stay open

ZC = {'downtown': (70, 84, 170), 'offices': (72, 140, 175), 'shops': (222, 150, 60), 'industry': (140, 84, 160), 'homes': (196, 88, 84), 'suburb': (128, 176, 96), 'park': (76, 140, 66), 'army': (112, 122, 50)}
ROOF = {'downtown': (188, 196, 222), 'offices': (190, 216, 226), 'shops': (246, 214, 160), 'industry': (206, 176, 214), 'homes': (238, 176, 166), 'suburb': (214, 220, 196), 'army': (226, 226, 150)}

def zone_of(i, j, r, phase, big):
    d = math.hypot(i, j) * 64; t = math.atan2(j, i); q = d / r
    edge = 1 + .09 * math.sin(3 * t + phase) + .06 * math.sin(5 * t + 2 * phase)
    if q > edge: return None
    n = R.random()
    off = min(abs((t - s + math.pi) % (2 * math.pi) - math.pi) for s in ((2.2, -.35) if big else (phase % 6.28,)))
    if d < (260 if big else 130): return 'downtown'
    if off < .26 and q > .33: return 'industry'
    if d + n * 70 < (480 if big else 210): return 'offices'
    if n < .035: return 'park'
    if (min(abs(i), abs(j), abs(i - j) / 1.2 if big else 9) < 1) and q < .95 or n > .965: return 'shops'
    return 'homes' if q + n * .12 < .66 else 'suburb'

def bypass(roads, name, side):
    """A half circle around a small city, from where the highway comes in to where it goes out, so nobody has to drive through"""
    cx, cz, r = CITY[name]; r *= 1.24; near = [q for h in roads for q in h if abs(math.hypot(q[0] - cx, q[1] - cz) - r) < 26]
    a = [math.atan2(z - cz, x - cx) for x, z in near]; a0 = a[0]; a1 = max(a, key=lambda t: abs(math.remainder(t - a0, 2 * math.pi)))
    turn = math.remainder(a1 - a0, 2 * math.pi); turn = turn if (turn > 0) == (side > 0) else turn - math.copysign(2 * math.pi, turn)
    return [near[a.index(a0)]] + [(cx + r * math.cos(a0 + turn * k / 60), cz + r * math.sin(a0 + turn * k / 60)) for k in range(1, 60)] + [near[a.index(a1)]]

def main(out):
    hill, tex, wood = noise(300, 4), noise(24, 2), noise(420, 3)
    img = np.empty((M, M, 3)); pine, oak, grass = np.array((58, 92, 50.)), np.array((84, 116, 56.)), np.array((134, 156, 84.))
    w = np.clip((wood - .42) * 5, 0, 1)[..., None]; img[:] = (pine * (1 - tex[..., None]) + oak * tex[..., None]) * w + grass * (1 - w)
    dz, dx = np.gradient(hill); img *= np.clip(1 + (dx + dz) * 22, .75, 1.25)[..., None]
    im = Image.fromarray(np.clip(img, 0, 255).astype(np.uint8)); d = ImageDraw.Draw(im); busy = Image.new('L', (M, M)); b = ImageDraw.Draw(busy)
    line = lambda pts, col, wd, dr=None: (dr or d).line([P(*q) for q in pts], fill=col, width=wd, joint='curve')
    main_, cr = [curve(h) for h in HIGHWAY], [curve(c, 70) for c in COUNTRY]
    hw = main_ + [bypass(main_, n, side) for n, side in (('Marietta', 1), ('Athens', 1), ('Griffin', 1))] + [RING]
    dist = lambda x, z, k=1.0: any(math.hypot(x - a, z - c) < r * k for a, c, r in CITY.values())
    # farms: fields on both sides of the country roads
    col = [(196, 176, 98), (168, 128, 82), (150, 92, 62), (150, 168, 84), (120, 142, 66), (206, 190, 128)]; farms = []; fields = 0; plots = []; zones = {}
    for road in cr:
        for k in range(8, len(road) - 8, 7):
            if R.random() > .62: continue
            (x0, z0), (x1, z1) = road[k], road[k + 3]; a = math.atan2(z1 - z0, x1 - x0)
            for side in (-1, 1):
                if R.random() < .3: continue
                W, D = R.choice((120, 150, 170)), R.choice((110, 150, 200)); u, v = (math.cos(a), math.sin(a)), (-math.sin(a) * side, math.cos(a) * side)
                q = [(x0 + u[0] * s * W / 2 + v[0] * t, z0 + u[1] * s * W / 2 + v[1] * t) for s, t in ((-1, 22), (1, 22), (1, 22 + D), (-1, 22 + D))]
                cx, cz = sum(p[0] for p in q) / 4, sum(p[1] for p in q) / 4
                if dist(cx, cz, 1.5) or any(math.hypot(cx - a_, cz - c_) < 300 for a_, c_ in list(TOWN.values()) + [AIRPORT, BASE, PRISON, PLANT]) or any(math.hypot(cx - a_, cz - c_) < 170 for a_, c_ in VILLAGE): continue
                if any(math.hypot(cx - a_, cz - c_) < CLEAR + 110 for a_, c_ in BASES): continue
                if max(abs(cx), abs(cz)) > H - 60 or any(math.hypot(cx - a_, cz - c_) < 130 for a_, c_ in RIVER[::3] + CREEK[0][::3]) or math.hypot(cx - LAKE[0], cz - LAKE[1]) < 480: continue
                c1 = R.choice(col); d.polygon([P(*p) for p in q], fill=c1, outline=(88, 92, 48)); b.polygon([P(*p) for p in q], fill=255); fields += 1; plots.append((q, col.index(c1)))
                for s in range(1, 8):   # plough lines
                    f = s / 8; e = [(q[0][0] + (q[3][0] - q[0][0]) * f, q[0][1] + (q[3][1] - q[0][1]) * f), (q[1][0] + (q[2][0] - q[1][0]) * f, q[1][1] + (q[2][1] - q[1][1]) * f)]; line(e, tuple(int(v * .88) for v in c1), 1)
                if R.random() < .38: farms.append((x0 + v[0] * 40, z0 + v[1] * 40))
    for r, wd in [(RIVER, 15)] + [(c, 6) for c in CREEK]: line(r, (58, 104, 150), wd); line(r, 255, wd + 24, b)
    x, z = P(*LAKE); d.ellipse((x - 100, z - 62, x + 88, z + 60), fill=(58, 104, 150)); d.ellipse((x - 20, z - 92, x + 70, z + 10), fill=(58, 104, 150)); b.ellipse((x - 100, z - 92, x + 88, z + 60), fill=255)
    for c in cr: line(c, (74, 66, 50), 6); line(c, (196, 178, 138), 3); line(c, 255, 14, b)
    # cities, one square per block of 64
    count = dict(blocks=0)
    for n, (cx, cz, r) in CITY.items():
        k = int(r / 64 * 1.3); ph = {'Atlanta': 1.1, 'Marietta': 2.6, 'Athens': 4.4, 'Griffin': 5.5}[n]
        for i in range(-k, k + 1):
            for j in range(-k, k + 1):
                z = zone_of(i, j, r, ph, n == 'Atlanta')
                if not z: continue
                arm = ARMY[n]; f = arm.get('F'); z = 'army' if (i, j) in arm['O'] + arm['C'] or f and 0 <= i - f[0] < 2 and 0 <= j - f[1] < 2 else z
                x0, y0 = P(cx + i * 64 - 32, cz + j * 64 - 32); d.rectangle((x0, y0, x0 + 16, y0 + 16), fill=(92, 92, 94)); d.rectangle((x0 + 2, y0 + 2, x0 + 14, y0 + 14), fill=ZC[z]); b.rectangle((x0, y0, x0 + 16, y0 + 16), fill=255); count['blocks'] += n == 'Atlanta'; zones.setdefault(n, []).append((i, j, z))
                if z != 'park':
                    g = R.choice((2, 2, 3)) if z == 'suburb' else 2; s = 12 / g
                    for a in range(g):
                        for c in range(2):
                            if R.random() < .93: d.rectangle((x0 + 3 + a * s, y0 + 3 + c * 6, x0 + 3 + a * s + s - 2, y0 + 3 + c * 6 + 3), fill=ROOF[z])
    def houses(cx, cz, n, rad, cols):
        for _ in range(n):
            t, q = R.uniform(0, 6.28), rad * math.sqrt(R.random()); x, y = P(cx + round(q * math.cos(t) / 32) * 32, cz + round(q * math.sin(t) / 32) * 32); d.rectangle((x - 3, y - 3, x + 3, y + 3), fill=R.choice(cols), outline=(60, 50, 44))
        x, y = P(cx, cz); b.ellipse((x - rad / S - 10, y - rad / S - 10, x + rad / S + 10, y + rad / S + 10), fill=255)
    for h in hw: line(h, (40, 40, 44), 12); line(h, (232, 196, 84), 8); line(h, (70, 70, 74), 2); line(h, 255, 18, b)
    for (cx, cz) in TOWN.values():
        for k in (-1, 0, 1): line([(cx - 190, cz + k * 75), (cx + 190, cz + k * 75)], (92, 92, 94), 4); line([(cx + k * 95, cz - 150), (cx + k * 95, cz + 150)], (92, 92, 94), 4)
        houses(cx, cz, 60, 200, [ROOF['suburb'], (246, 214, 160), (238, 176, 166), (222, 150, 60)])
    for v in VILLAGE: houses(*v, 16, 90, [(238, 226, 200), (214, 150, 120), (190, 196, 180)])
    for f in farms: houses(*f, 2, 16, [(176, 52, 44), (238, 226, 200)])
    # lone places beside the roads and in the woods
    lone = []; clear = lambda x, z: all(math.hypot(x - a, z - c) > CLEAR + 60 for a, c in BASES)
    for road in cr + hw[:3]:
        for k in range(20, len(road) - 20, 46):
            x, z = road[k][0] + R.choice((-34, 34)), road[k][1] + R.choice((-34, 34))
            if clear(x, z) and not dist(x, z, 1.15) and math.hypot(x, z) > 1550 and all(math.hypot(x - a, z - c) > 260 for a, c in list(TOWN.values()) + VILLAGE + lone): lone.append((x, z))
    for _ in range(4000):
        x, z = R.uniform(-H + 80, H - 80), R.uniform(-H + 80, H - 80); px, py = P(x, z)
        if len(lone) < 85 and clear(x, z) and not np.asarray(busy.crop((int(px) - 30, int(py) - 30, int(px) + 30, int(py) + 30))).any() and all(math.hypot(x - a, z - c) > 420 for a, c in lone): lone.append((x, z))
    for x, z in lone: px, py = P(x, z); d.rectangle((px - 5, py - 5, px + 5, py + 5), fill=(250, 246, 232), outline=(30, 26, 24), width=2); b.rectangle((px - 8, py - 8, px + 8, py + 8), fill=255)
    # airport, army base, prison, power plant
    def slab(at, w, h, fill): x, y = P(*at); d.rectangle((x - w / 2, y - h / 2, x + w / 2, y + h / 2), fill=fill, outline=(40, 40, 40), width=2); b.rectangle((x - w / 2, y - h / 2, x + w / 2, y + h / 2), fill=255); return x, y
    x, y = slab(AIRPORT, 170, 84, (150, 160, 118))
    for k in (-26, 22): d.rectangle((x - 80, y + k - 7, x + 80, y + k + 7), fill=(62, 62, 66)); [d.rectangle((x + t, y + k - 1, x + t + 7, y + k + 1), fill=(240, 240, 240)) for t in range(-72, 72, 14)]
    d.rectangle((x - 34, y - 13, x + 40, y + 5), fill=(206, 208, 214), outline=(40, 40, 40))
    for at, c in ((BASE, (128, 134, 92)), (PRISON, (168, 164, 156)), (PLANT, (176, 160, 176))):
        x, y = slab(at, 62, 50, c); [d.rectangle((x - 24 + 17 * k, y - 16 + 18 * m, x - 12 + 17 * k, y - 6 + 18 * m), fill=(226, 224, 214), outline=(50, 50, 50)) for k in range(3) for m in range(2)]
    # overlays
    lay = Image.new('RGBA', (M, M)); l = ImageDraw.Draw(lay)
    for (x, z), r, heart in HOT + [((0, 0), 260, 'X')]:
        px, py = P(x, z); q = r / S; l.ellipse((px - q, py - q, px + q, py + q), fill=(230, 20, 40, 62), outline=(255, 40, 60, 255), width=5)
    im = Image.alpha_composite(im.convert('RGBA'), lay).convert('RGB'); d = ImageDraw.Draw(im)
    F = lambda s: ImageFont.truetype('/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf', s)
    T = lambda x, z, s, size=34, c=(255, 255, 255): d.text(P(x, z), s, font=F(size), fill=c, anchor='mm', stroke_width=6, stroke_fill=(20, 20, 20))
    x, y = P(0, 0); d.regular_polygon((x, y, 17), 5, fill=(255, 40, 60), outline=(255, 255, 255))
    RED = (235, 30, 40); q = random.Random(4)
    def pack(x, y, n=6, rad=11):
        for _ in range(n): t, u = q.uniform(0, 6.28), rad * math.sqrt(q.random()); a, c = x + u * math.cos(t), y + u * math.sin(t); d.ellipse((a - 4, c - 4, a + 4, c + 4), fill=RED, outline=(50, 0, 0))
    def mil(x, y, r): d.regular_polygon((x, y, r), 4, rotation=45, fill=(74, 96, 40), outline=(20, 20, 20)); d.regular_polygon((x, y, r * .62), 4, rotation=45, fill=(222, 234, 150))
    def tents(x, y, r, name=None):      # an army camp: olive square with a tent on it
        d.rectangle((x - r, y - r, x + r, y + r), fill=(96, 108, 40), outline=(20, 20, 20), width=3); d.polygon([(x - r * .68, y + r * .55), (x, y - r * .6), (x + r * .68, y + r * .55)], fill=(236, 236, 170), outline=(30, 30, 20))
        if name: d.text((x, y + r + 16), name, font=F(24), fill=(236, 236, 170), anchor='mm', stroke_width=5, stroke_fill=(20, 20, 20))
    def home(x, y, n, take=False):
        c = (120, 220, 255) if not take else (255, 255, 255); d.polygon([(x - 25, y + 20), (x - 25, y - 5), (x, y - 28), (x + 25, y - 5), (x + 25, y + 20)], fill=c, outline=(20, 20, 20), width=5); d.text((x, y + 5), n, font=F(24), fill=(20, 20, 20), anchor='mm')
    lay = Image.new('RGBA', im.size); l = ImageDraw.Draw(lay)
    for k in (-H // 2, 0, H // 2):      # the 16 pieces of the map you find
        for u in range(-H, H, 96): l.line([P(k, u), P(k, u + 48)], fill=(255, 255, 255, 150), width=3); l.line([P(u, k), P(u + 48, k)], fill=(255, 255, 255, 150), width=3)
    for x, z in BASES: px, py = P(x, z); g = CLEAR / S; l.ellipse((px - g, py - g, px + g, py + g), fill=(120, 220, 255, 60), outline=(120, 220, 255, 255), width=4)
    im = Image.alpha_composite(im.convert('RGBA'), lay).convert('RGB'); d = ImageDraw.Draw(im)
    for i in range(4):
        for j in range(4): x, y = P(-H + i * H // 2, -H + j * H // 2); d.text((x + 14, y + 10), 'ABCD'[i] + str(j + 1), font=F(30), fill=(255, 255, 255), stroke_width=4, stroke_fill=(20, 20, 20))
    for p in PACK: pack(*P(*p))
    blocks = []         # where a highway enters the ring, and where it reaches the offices; one on each side of a small city
    for pts in main_:
        for (cx, cz), rs in [((0, 0), (1270, 640))] + [((v[0], v[1]), (v[2] * .98,)) for k, v in list(CITY.items())[1:]]:
            for r in rs:
                for a, c in zip(pts, pts[1:]):
                    da, dc = math.hypot(a[0] - cx, a[1] - cz), math.hypot(c[0] - cx, c[1] - cz)
                    if (da - r) * (dc - r) <= 0 and all(math.dist(a, q_) > 150 for q_ in blocks): blocks.append(a)
    for p in blocks + CHECKPOINT: mil(*P(*p), 16)
    for n, a in ARMY.items():
        cx, cz, _ = CITY[n]
        for i, j in a['O'] + a['C']: tents(*P(cx + i * 64, cz + j * 64), 14)
        if 'F' in a: tents(*P(cx + a['F'][0] * 64 + 32, cz + a['F'][1] * 64 + 32), 26, 'Forward base')
    W = {1: (150, 235, 110), 2: (255, 225, 80), 3: (255, 160, 60), 4: (255, 110, 90)}
    def spawn(x, y, n): d.ellipse((x - 23, y - 23, x + 23, y + 23), fill=W[n], outline=(20, 20, 20), width=5); d.text((x, y), '4+' if n == 4 else str(n), font=F(20 if n == 4 else 30), fill=(20, 20, 20), anchor='mm')
    for n, ps in START.items():
        for p in ps: spawn(*P(*p), n)
    for k, p in enumerate(BASES + TAKE): home(*P(*p), str(k + 1), p in TAKE)
    T(0, -1390, 'ATLANTA', 54)
    for n, (x, z, r) in list(CITY.items())[1:]: T(x, z + r + 120, n, 42)
    for n, (x, z) in TOWN.items(): T(x, z + 290, n, 30)
    for (x, z), n in ((AIRPORT, 'Airport'), (BASE, 'Army base'), (PRISON, 'Prison'), (PLANT, 'Power plant')): T(x, z + (250 if n == 'Airport' else -170 if n == 'Power plant' else 180), n, 30, (255, 236, 170))
    full = Image.new('RGB', (M, M + 300), (28, 30, 28)); full.paste(im, (0, 0)); d = ImageDraw.Draw(full); y0 = M + 55
    key = [('Spawn area, by week', lambda x, y: spawn(x, y, 1)), ('Good base spot, kept clear', lambda x, y: home(x, y, '1')), ('Building to take over', lambda x, y: home(x, y, '9', True)),
           ('Hot zone', lambda x, y: d.ellipse((x - 24, y - 24, x + 24, y + 24), fill=(110, 40, 46), outline=(255, 40, 60), width=5)), ('Zombie pack', lambda x, y: pack(x, y, 7, 16)), ('Beacon tower', lambda x, y: d.regular_polygon((x, y, 20), 5, fill=(255, 40, 60), outline=(255, 255, 255))),
           ('Outpost, command post', lambda x, y: tents(x, y, 17)), ('Roadblock, checkpoint', lambda x, y: mil(x, y, 22)), ('Edge of a map piece, A1 to D4', lambda x, y: [d.line((x - 26 + k, y, x - 14 + k, y), fill=(255, 255, 255), width=4) for k in (0, 20, 40)])]
    for k, (t, f) in enumerate(key): x, y = 60 + (k // 3) * 690, y0 + (k % 3) * 95; f(x, y); d.text((x + 46, y), t, font=F(30), fill=(240, 240, 235), anchor='lm')
    im = full
    allroad = [p for r in hw + cr for p in r]; near = lambda p, ps: round(min(math.dist(p, q_[:2]) for q_ in ps))
    print('roadblocks', len(blocks), 'checkpoints', len(CHECKPOINT)); [print('week 1 start', p, 'to a checkpoint', near(p, CHECKPOINT)) for p in START[1]]
    for k, p in enumerate(BASES + TAKE): print('base', k + 1, p, 'road', near(p, allroad), 'town or village', near(p, list(TOWN.values()) + VILLAGE + [v for v in CITY.values()]), 'hot zone', round(min(math.dist(p, h[0]) - h[1] for h in HOT)), 'water', near(p, RIVER + CREEK[0] + CREEK[1] + [LAKE]))
    if out: im.save(out)
    # numbers of the sketch
    for x, z in BASES: px, py = P(x, z); print('things on a base spot', int(np.asarray(busy.crop((int(px - CLEAR / S), int(py - CLEAR / S), int(px + CLEAR / S), int(py + CLEAR / S)))).any()), end=' ')
    B = np.asarray(busy) > 0; n = 64; g = B[:M // n * n, :M // n * n].reshape(M // n, n, M // n, n).any((1, 3)); G = B
    print('built or used', round(B.mean(), 3), '| 256 x 256 plots with nothing on them', round(1 - g.mean(), 3), (~g).sum(), 'of', g.size, '| fields', fields, 'farmhouses', len(farms), 'lone', len(lone), count)
    km = lambda rs: round(sum(math.dist(a, c) for r in rs for a, c in zip(r, r[1:]))); print('highway blocks', km(hw), 'country road blocks', km(cr))
    return dict(highways=main_, bypasses=hw[len(main_):-1], ring=RING, country=cr, fields=plots, farmhouses=farms, zones=zones, lone=lone, roadblocks=blocks, wood=wood, hill=hill)


if __name__ == '__main__': main(sys.argv[1])
