"""Isometric voxel preview of a Grid (PIL). Exterior view + cutaway."""
import os
from PIL import Image, ImageDraw

COLORS = {
    'light_gray_concrete': (155, 155, 148), 'gray_concrete': (90, 92, 96), 'smooth_stone': (165, 165, 165),
    'polished_deepslate': (62, 62, 68), 'reinforced_deepslate': (48, 52, 50), 'glass_pane': (175, 210, 225),
    'spruce_planks': (115, 85, 50), 'white_concrete': (215, 218, 220), 'stripped_spruce_wood': (120, 95, 60),
    'iron_bars': (120, 122, 125), 'spruce_fence': (100, 75, 45), 'cobweb': (230, 230, 230),
    'light_gray_concrete_powder': (180, 180, 172), 'spruce_slab': (110, 82, 48), 'bricks': (150, 80, 65),
    'yellow_concrete': (240, 175, 25), 'stone_bricks': (122, 122, 122), 'stone_brick_stairs': (122, 122, 122),
    'coarse_dirt': (110, 80, 58), 'gravel': (130, 125, 122), 'packed_mud': (140, 105, 80),
    'iron_block': (210, 210, 210), 'weathered_cut_copper': (100, 150, 120), 'weathered_copper': (100, 150, 120),
    'blast_furnace': (95, 95, 95), 'chain': (60, 60, 70), 'scaffolding': (200, 170, 90),
    'cobblestone': (115, 115, 115), 'andesite': (135, 135, 135), 'tuff': (105, 105, 95),
}


def col(name):
    n = name.split(':')[1]
    return COLORS.get(n, (140, 120, 110))


def shade(c, f):
    return tuple(max(0, min(255, int(v * f))) for v in c)


def render(g, path, SX, SY, SZ, keep=lambda x, y, z: True, a=6, title=None):
    b = a // 2
    c = a
    W = (SX + SZ) * a + 40
    H = (SX + SZ) * b + SY * c + 40
    img = Image.new('RGB', (W, H), (28, 30, 36))
    d = ImageDraw.Draw(img)
    ox = SZ * a + 20
    oy = SY * c + 20
    cells = {k: v for k, v in g.cells.items() if v[0] != 'minecraft:air' and keep(*k)}

    def vis(x, y, z):
        return (x, y, z) in cells

    order = sorted(cells.keys(), key=lambda k: (k[0] + k[2], k[1]))
    for (x, y, z) in order:
        if vis(x + 1, y, z) and vis(x, y + 1, z) and vis(x, y, z + 1):
            continue
        cc = col(cells[(x, y, z)][0])
        sx = ox + (x - z) * a
        sy = oy + (x + z) * b - y * c
        top = [(sx, sy), (sx + a, sy + b), (sx, sy + 2 * b), (sx - a, sy + b)]
        left = [(sx - a, sy + b), (sx, sy + 2 * b), (sx, sy + 2 * b + c), (sx - a, sy + b + c)]
        right = [(sx, sy + 2 * b), (sx + a, sy + b), (sx + a, sy + b + c), (sx, sy + 2 * b + c)]
        d.polygon(left, fill=shade(cc, 0.72))
        d.polygon(right, fill=shade(cc, 0.86))
        d.polygon(top, fill=cc)
    from PIL import ImageChops
    bg = Image.new('RGB', img.size, (28, 30, 36))
    bbox = ImageChops.difference(img, bg).getbbox()
    if bbox:
        img = img.crop((max(0, bbox[0] - 10), max(0, bbox[1] - 10), min(W, bbox[2] + 10), min(H, bbox[3] + 10)))
    if title:
        canvas = Image.new('RGB', (img.width, img.height + 24), (28, 30, 36))
        canvas.paste(img, (0, 24))
        ImageDraw.Draw(canvas).text((10, 6), title, fill=(230, 230, 230))
        img = canvas
    img.save(path)


def render_all(g, outdir, SX, SY, SZ, FY, BOSS):
    os.makedirs(outdir, exist_ok=True)
    render(g, os.path.join(outdir, 'den-exterior.png'), SX, SY, SZ, a=5, title='Den skyscraper - exterior (from south-east)')
    render(g, os.path.join(outdir, 'den-cutaway.png'), SX, SY, SZ, keep=lambda x, y, z: not (x > 24 and z > 24) and x < 48,
           a=5, title='Den skyscraper - cutaway (south-east quarter removed)')
    # boss floor alone, larger
    y0, y1 = FY[BOSS], FY[BOSS + 1] - 1
    render(g, os.path.join(outdir, 'den-boss-floor.png'), SX, SY, SZ,
           keep=lambda x, y, z: y0 <= y <= y1 and x < 48 and not (y > y0 + 3 and (x == 44 or z == 44)), a=10,
           title='Boss floor (front walls cut down)')
