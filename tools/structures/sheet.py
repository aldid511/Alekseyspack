#!/usr/bin/env python3
"""Labelled preview sheet: python3 sheet.py out.png name[:azimuth[:zoom]] ..."""
import os, sys, tempfile
from concurrent.futures import ProcessPoolExecutor
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from PIL import Image, ImageDraw, ImageFont
from landmarks import SITES

W, H, FONT = 1000, 720, '/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf'


def tile(spec):
    import view3d
    name, az, zoom = (spec.split(':') + ['35', '1.12'])[:3] if spec.count(':') != 1 else (*spec.split(':'), '1.12')
    g = SITES[name]['make']()
    solid = [p for p, b in g.cells.items() if b[0] != 'minecraft:air' and p[1] >= 0]
    lo, hi = tuple(min(p[i] for p in solid) for i in range(3)), tuple(max(p[i] for p in solid) + 1 for i in range(3))
    out = f'{tempfile.gettempdir()}/tile-{name}.png'
    g.preview('', [dict(view3d.orbit(lo, hi, float(az), 27, float(zoom), w=W * 2, h=H * 2), out=out)])
    im = Image.open(out).convert('RGB').resize((W, H), Image.LANCZOS)
    d = ImageDraw.Draw(im); f = ImageFont.truetype(FONT, 30)
    t = SITES[name]['title']; w = d.textlength(t, f)
    d.rectangle((0, 0, w + 36, 54), fill=(24, 27, 32)); d.text((18, 9), t, (240, 240, 235), f)
    return im


if __name__ == '__main__':
    specs = sys.argv[2:]
    with ProcessPoolExecutor(3) as ex: ims = list(ex.map(tile, specs))
    s = Image.new('RGB', (W * 2 + 10, (H + 10) * ((len(ims) + 1) // 2) - 10), (24, 27, 32))
    for i, im in enumerate(ims): s.paste(im, (i % 2 * (W + 10), i // 2 * (H + 10)))
    s.save(sys.argv[1])
