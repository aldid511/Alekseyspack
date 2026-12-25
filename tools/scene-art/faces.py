"""Cuts the boss's portraits out of their magenta backgrounds into the /scene textures.
python3 tools/scene-art/faces.py   (needs pillow and numpy; the pictures in src/ are Aleksey's, made in Gemini)"""
from pathlib import Path
import numpy as np
from PIL import Image, ImageFilter

SRC = Path(__file__).parent / 'src'
OUT = Path(__file__).parents[2] / 'custom-mods/alekseyshordes/src/main/resources/assets/alekseyshordes/textures/gui/scene'
NAMES = ['neutral', 'speaking', 'laughing', 'dying']
W, H = 640, 700
OUTLINE = (233, 225, 200)


def cut(path):
    """Unmixes magenta: the more red and blue stand above green, the more background shows through."""
    c = np.asarray(Image.open(path).convert('RGB'), dtype=np.float32) / 255
    spill = np.clip(np.minimum(c[..., 0], c[..., 2]) - c[..., 1], 0, 1)
    a = np.clip((1 - spill - 0.07) / 0.9, 0, 1)
    fg = c.copy()
    fg[..., 0] = (c[..., 0] - (1 - a)) / np.maximum(a, 0.05)
    fg[..., 2] = (c[..., 2] - (1 - a)) / np.maximum(a, 0.05)
    fg[..., 1] = c[..., 1] / np.maximum(a, 0.05)
    fg = np.clip(fg, 0, 1)
    # no pink left on thin edges: blue may not stand above green there
    edge = a < 0.98
    fg[..., 2] = np.where(edge, np.minimum(fg[..., 2], fg[..., 1]), fg[..., 2])
    return Image.fromarray((np.dstack([fg, a]) * 255 + 0.5).astype(np.uint8), 'RGBA')


def main():
    cuts = {n: cut(SRC / f'gatekeeper-{n}.jpg') for n in NAMES}
    # one crop for all four, so switching faces never makes him jump
    boxes = [im.getchannel('A').point(lambda v: 255 if v > 40 else 0).getbbox() for im in cuts.values()]
    left, top = min(b[0] for b in boxes), min(b[1] for b in boxes)
    right, bottom = max(b[2] for b in boxes), max(b[3] for b in boxes)
    bottom -= int((bottom - top) * 0.06)  # the hanging tags go behind the box
    scale = min((W - 16) / (right - left), (H - 8) / (bottom - top))
    size = (round((right - left) * scale), round((bottom - top) * scale))
    for name, im in cuts.items():
        # premultiplied while shrinking, so the clear background's color cannot bleed into the edge
        small = im.crop((left, top, right, bottom)).convert('RGBa').resize(size, Image.LANCZOS).convert('RGBA')
        face = Image.new('RGBA', (W, H))
        face.paste(small, ((W - size[0]) // 2, H - size[1]))
        # the cream sticker edge of the mock-ups, round him only: bright pixels are flame and get none
        px = np.asarray(face)
        body = (px[..., 3] > 235) & (px[..., :3].max(axis=-1) < 150)
        solid = Image.fromarray((body * 255).astype(np.uint8)).filter(ImageFilter.MaxFilter(5)).filter(ImageFilter.MinFilter(5))
        ring = solid.filter(ImageFilter.MaxFilter(7)).filter(ImageFilter.GaussianBlur(0.8))
        flame = (px[..., 3] > 0) & (px[..., :3].max(axis=-1) >= 150) & ~(np.asarray(solid) > 0)
        ring = Image.fromarray(np.where(flame, 0, np.asarray(ring)).astype(np.uint8))
        out = Image.new('RGBA', (W, H), OUTLINE + (0,))
        out.putalpha(ring)
        out.alpha_composite(face)
        out.save(OUT / f'face_{name}.png', optimize=True)
        (OUT / f'face_{name}.png.mcmeta').write_text('{"texture":{"blur":true,"clamp":true}}\n')
        print(name, size)


if __name__ == '__main__':
    main()
