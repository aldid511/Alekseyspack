"""Isometric PNG contact sheets from Grids. Pillow only (NumPy for cropping). Flat colours, rough block shapes."""
import math
import numpy as np
from PIL import Image, ImageDraw, ImageFont

from grid import Grid, bid, is_air
from layout import rotated

BG = (30, 32, 38)
DYES = {'white': (222, 226, 227), 'light_gray': (150, 150, 142), 'gray': (72, 76, 80), 'black': (25, 27, 30), 'brown': (110, 72, 44),
        'red': (158, 45, 38), 'orange': (222, 108, 20), 'yellow': (238, 188, 38), 'lime': (108, 180, 30), 'green': (84, 104, 40),
        'cyan': (30, 124, 140), 'light_blue': (58, 170, 214), 'blue': (50, 60, 150), 'purple': (112, 40, 160), 'magenta': (176, 60, 166), 'pink': (232, 140, 170)}
# first substring that matches wins, so longer names come first
MATERIALS = [('farmland', (112, 76, 48)), ('composter', (130, 100, 60)), ('cauldron', (80, 80, 86)), ('wheat', (214, 180, 70)), ('carrots', (222, 130, 40)), ('potatoes', (130, 170, 70)), ('beetroots', (150, 60, 60)), ('_crop', (90, 190, 70)), ('leaves', (62, 104, 40)), ('vine', (56, 96, 34)), ('dark_oak', (70, 45, 22)), ('spruce', (112, 82, 48)), ('birch', (196, 176, 118)), ('jungle', (160, 115, 80)), ('acacia', (170, 92, 50)),
             ('mangrove', (118, 54, 48)), ('cherry', (226, 178, 172)), ('bamboo', (196, 172, 80)), ('crimson', (100, 48, 70)), ('warped', (44, 104, 100)),
             ('oak', (162, 130, 78)), ('deepslate', (66, 66, 72)), ('blackstone', (44, 38, 46)), ('mud_brick', (138, 104, 80)), ('nether_brick', (52, 26, 30)),
             ('brick', (150, 82, 64)), ('sandstone', (214, 200, 150)), ('quartz', (232, 228, 220)), ('smooth_stone', (164, 164, 164)),
             ('mossy', (104, 122, 90)), ('andesite', (134, 134, 134)), ('diorite', (188, 188, 188)), ('granite', (150, 104, 86)), ('cobble', (118, 118, 118)),
             ('stone', (124, 124, 124)), ('tuff', (106, 108, 98)), ('copper', (176, 108, 80)), ('iron', (198, 200, 202)), ('coal', (22, 22, 24)),
             ('grass_block', (98, 144, 58)), ('dirt', (132, 96, 66)), ('podzol', (108, 76, 40)), ('mud', (64, 60, 64)), ('gravel', (130, 124, 122)),
             ('sand', (218, 206, 160)), ('water', (50, 90, 190)), ('lava', (230, 110, 20)), ('grass', (104, 150, 62)), ('fern', (90, 134, 56)), ('glass', (172, 212, 226)), ('terracotta', (152, 94, 68)), ('cobweb', (232, 232, 232)), ('hay', (188, 154, 30)), ('bookshelf', (150, 116, 72)),
             ('torch', (255, 200, 80)), ('lantern', (240, 180, 90)), ('barrel', (128, 94, 52)), ('chest', (160, 112, 40)), ('furnace', (96, 96, 96))]
OVERRIDES = {}                       # pack colours: {'mymod:block': (r, g, b)}
BOXES = {}                           # pack shapes: {'mymod:block': lambda props: [(x0, y0, z0, x1, y1, z1)]}


def colour(name):
    if name in OVERRIDES:
        return OVERRIDES[name]
    n = name.split(':')[1]
    for dye, c in sorted(DYES.items(), key=lambda kv: -len(kv[0])):
        if n.startswith(dye + '_'):
            return tuple(int(v * 0.72 + 40) for v in c) if 'terracotta' in n else c
    for key, c in MATERIALS:
        if key in n:
            return c
    return (148, 112, 140)           # unknown: mauve, so it stands out


def boxes(block):
    """Parts of a block as boxes inside the unit cube."""
    name, props = block[0], dict(block[1])
    n = name.split(':')[1]
    if name in BOXES:
        return BOXES[name](props)
    if n.endswith('_slab'):
        t = props.get('type', 'bottom')
        return [(0, 0, 0, 1, 1, 1) if t == 'double' else (0, .5, 0, 1, 1, 1) if t == 'top' else (0, 0, 0, 1, .5, 1)]
    if n.endswith('_stairs'):
        top = props.get('half') == 'top'
        f = props.get('facing', 'north')
        step = {'north': (0, 0, 1, .5), 'south': (0, .5, 1, 1), 'west': (0, 0, .5, 1), 'east': (.5, 0, 1, 1)}[f]
        lo, hi = ((0, .5), (.5, 1)) if not top else ((.5, 1), (0, .5))
        return [(0, lo[0], 0, 1, lo[1], 1), (step[0], hi[0], step[1], step[2], hi[1], step[3])]
    if n in ('wheat', 'carrots', 'potatoes', 'beetroots') or n.endswith('_crop'):      # two crossed rows of stalks
        return [(.1, 0, .42, .9, .6, .58), (.42, 0, .1, .58, .6, .9)]
    thin = n.endswith(('_pane', '_fence', '_wall')) or n == 'iron_bars'
    if thin:
        w = .06 if n.endswith('_pane') or n == 'iron_bars' else .14 if n.endswith('_fence') else .25
        arms = {'north': (.5 - w, 0, .5 + w, .5), 'south': (.5 - w, .5, .5 + w, 1), 'west': (0, .5 - w, .5, .5 + w), 'east': (.5, .5 - w, 1, .5 + w)}
        out = [(.5 - w, 0, .5 - w, .5 + w, 1, .5 + w)]
        out += [(a, 0, b, c, 1, d) for k, (a, b, c, d) in arms.items() if props.get(k, 'false') not in ('false', 'none')]
        return out
    if n.endswith('_door') or n.endswith('_trapdoor') or n.endswith('_wall_sign') or n == 'ladder':
        if n.endswith('_trapdoor') and props.get('open') != 'true':
            return [(0, .82, 0, 1, 1, 1) if props.get('half') == 'top' else (0, 0, 0, 1, .18, 1)]
        f = props.get('facing', 'north')
        flat = {'north': (0, .82, 1, 1), 'south': (0, 0, 1, .18), 'west': (.82, 0, 1, 1), 'east': (0, 0, .18, 1)}[f]
        y0, y1 = (.3, .75) if n.endswith('_sign') else (0, 1)
        return [(flat[0], y0, flat[1], flat[2], y1, flat[3])]
    if n.endswith(('_carpet', '_pressure_plate', 'snow')):
        return [(0, 0, 0, 1, .08, 1)]
    if n.endswith('_bed'):
        return [(0, 0, 0, 1, .56, 1)]
    if n.endswith(('torch', '_rod', '_button')) or n in ('chain', 'short_grass', 'fern', 'dead_bush', 'poppy', 'dandelion', 'cobweb', 'tall_grass'):
        return [(.35, 0, .35, .65, .55, .65)]
    if n == 'vine':
        return [b for k, b in (('north', (0, 0, 0, 1, 1, .06)), ('south', (0, 0, .94, 1, 1, 1)), ('west', (0, 0, 0, .06, 1, 1)), ('east', (.94, 0, 0, 1, 1, 1)))
                if props.get(k) == 'true']
    return [(0, 0, 0, 1, 1, 1)]


def render(g, a=8, keep=None):
    """One view from the south-east. a: half block width in pixels."""
    cells = {p: b for p, b in g.cells.items() if not is_air(b) and (keep is None or keep(*p))}
    if not cells:
        return Image.new('RGB', (40, 40), BG)
    pts = np.array(list(cells))
    lo, hi = pts.min(0), pts.max(0) + 1
    w, h = hi[0] - lo[0], hi[2] - lo[2]
    W = int((w + h) * a + 2 * a)
    H = int((w + h) * a / 2 + (hi[1] - lo[1]) * a + 2 * a)
    img = Image.new('RGB', (W, H), BG)
    d = ImageDraw.Draw(img)
    ox, oy = h * a + a, (hi[1] - lo[1]) * a + a

    def pt(x, y, z):
        x, y, z = x - lo[0], y - lo[1], z - lo[2]
        return (ox + (x - z) * a, oy + (x + z) * a / 2 - y * a)

    full = {p for p, b in cells.items() if boxes(b) == [(0, 0, 0, 1, 1, 1)] and 'glass' not in b[0]}
    for (x, y, z) in sorted(cells, key=lambda p: (p[0] + p[1] + p[2], p[1])):
        if (x + 1, y, z) in full and (x, y + 1, z) in full and (x, y, z + 1) in full:
            continue
        b = cells[(x, y, z)]
        base = colour(b[0])
        v = 1 + (((x * 73 + y * 179 + z * 283) % 7) - 3) * 0.012          # slight speckle so flat walls read
        shade = lambda f: tuple(max(0, min(255, int(c * f * v))) for c in base)
        for x0, y0, z0, x1, y1, z1 in sorted(boxes(b), key=lambda q: (q[1], q[0] + q[2])):
            X0, Y0, Z0, X1, Y1, Z1 = x + x0, y + y0, z + z0, x + x1, y + y1, z + z1
            d.polygon([pt(X0, Y0, Z1), pt(X1, Y0, Z1), pt(X1, Y1, Z1), pt(X0, Y1, Z1)], fill=shade(.68))
            d.polygon([pt(X1, Y0, Z0), pt(X1, Y0, Z1), pt(X1, Y1, Z1), pt(X1, Y1, Z0)], fill=shade(.84))
            d.polygon([pt(X0, Y1, Z0), pt(X1, Y1, Z0), pt(X1, Y1, Z1), pt(X0, Y1, Z1)], fill=shade(1.0))
    return img


def views(g, a=8):
    """Front (south-east), back (north-west) and a cut-open view with the upper half removed."""
    lo, hi = g.bounds()
    cut = max(1, min(3, hi[1] // 2))
    return [render(g, a), render(rotated(g, 'north'), a), render(g, a, keep=lambda x, y, z: y <= cut)]


def sheet(items, path, width=1800, a=8):
    """items: [(label, grid)]. One row per item: front, back, cut-open. Scales down to fit `width`."""
    font = ImageFont.load_default(16)
    rows = []
    for label, g in items:
        ims = views(g, a)
        row = Image.new('RGB', (sum(i.width for i in ims) + 20, max(i.height for i in ims) + 30), BG)
        ImageDraw.Draw(row).text((10, 6), label, fill=(232, 232, 232), font=font)
        x = 0
        for im in ims:
            row.paste(im, (x, 30))
            x += im.width + 10
        if row.width > width:
            row = row.resize((width, math.ceil(row.height * width / row.width)), Image.LANCZOS)
        rows.append(row)
    out = Image.new('RGB', (max(r.width for r in rows), sum(r.height + 8 for r in rows)), BG)
    y = 0
    for r in rows:
        out.paste(r, (0, y))
        y += r.height + 8
    path.parent.mkdir(parents=True, exist_ok=True)
    out.save(path)
    return path


# horde pack colours for the mod's blocks
for _id, _c in {'supply_crate': (170, 130, 60), 'military_crate': (90, 100, 50), 'ammo_box': (100, 110, 60), 'rifle_case': (60, 64, 50), 'ordnance_crate': (130, 70, 40),
                'medical_chest': (230, 230, 230), 'medicine_cabinet': (225, 235, 235), 'fridge': (210, 215, 220), 'trash_pile': (90, 80, 70)}.items():
    OVERRIDES['alekseyshordes:' + _id] = _c
