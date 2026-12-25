#!/usr/bin/env python3
"""Turns the pictures in raw/ into finished game files in out/, and checks them.

  python sheet.py          cut every picture in raw/, then check, then draw out/preview.png
  python sheet.py --check  only check

Needs Pillow (pip install pillow). Settings: step.json. Items: items.csv (sheet, cell, id, name, looks).
Cells are counted from the top left, row by row, starting at 1. raw/sheet1.png holds the items of sheet 1.
"""
import csv, json, os, sys
from PIL import Image, ImageDraw, ImageChops, ImageFilter, ImageMath

HERE = os.path.dirname(os.path.abspath(__file__))
CFG = json.load(open(os.path.join(HERE, "step.json"), encoding="utf-8"))
GRID, SIZE, MODE = CFG["grid"], CFG["size"], CFG["mode"]
OUTLINE = (23, 18, 15, 255)
P = lambda *a: os.path.join(HERE, *a)
ITEMS = list(csv.DictReader(open(P("items.csv"), encoding="utf-8")))


def magenta(r, g, b):
    """How much a pixel looks like the #FF00FF background, 0 to 255."""
    return max(0, min(255, min(r, b) - g))


def cut_out(cell):
    """Removes the magenta background and the pink edge it leaves on the item."""
    cell = cell.convert("RGB")
    r, g, b = cell.split()
    key = ImageChops.subtract(ImageChops.darker(r, b), g)
    alpha = key.point(lambda v: 255 if v < 40 else 0 if v > 170 else int(255 * (170 - v) / 130))
    near = alpha.point(lambda v: 255 if v < 250 else 0).filter(ImageFilter.MaxFilter(9))
    spill = ImageChops.multiply(key, near).point(lambda v: min(v, 200))
    # take the pink out again: what is left once that much background is removed from the mix
    left = ImageChops.invert(spill)
    r, g, b = (ImageMath.lambda_eval(lambda e: e["convert"](e["min"](e["c"] * 255 / e["k"], 255), "L"), c=c, k=left)
               for c in (ImageChops.subtract(r, spill), g, ImageChops.subtract(b, spill)))
    out = Image.merge("RGBA", (r, g, b, alpha))
    return drop_strays(out)


def clean_rim(im):
    """Without a dark outline a pink rim would show, so the rim takes the color of the item just inside it."""
    a = im.getchannel("A"); core = a.point(lambda v: 255 if v > 250 else 0).filter(ImageFilter.MinFilter(9))
    inner = im.convert("RGB").convert("RGBA"); inner.putalpha(core)
    rgb = im.convert("RGB")
    for reach in (24, 5):                          # thin drips find their color farther away, everything else close by
        soft = inner.convert("RGBa").filter(ImageFilter.GaussianBlur(reach)).convert("RGBA")
        near = soft.getchannel("A").point(lambda v: 255 if v > 6 else 0)
        rgb = Image.composite(soft.convert("RGB"), rgb, ImageChops.multiply(ImageChops.invert(core), near))
    out = rgb.convert("RGBA"); out.putalpha(a)
    return out


def drop_strays(im):
    """Removes bits of a neighbour that poke into this cell: small islands that touch the cell's edge."""
    n = 64
    s = im.getchannel("A").resize((n, n), Image.BOX).point(lambda v: 1 if v > 40 else 0)
    px, seen, isles = s.load(), {}, []
    for y in range(n):
        for x in range(n):
            if px[x, y] and (x, y) not in seen:
                stack, isle = [(x, y)], []
                seen[(x, y)] = 1
                while stack:
                    a, c = stack.pop(); isle.append((a, c))
                    for q in ((a + 1, c), (a - 1, c), (a, c + 1), (a, c - 1)):
                        if 0 <= q[0] < n and 0 <= q[1] < n and px[q] and q not in seen: seen[q] = 1; stack.append(q)
                isles.append(isle)
    if not isles: return im
    big = max(map(len, isles)); mask = Image.new("L", (n, n), 255)
    for isle in isles:
        edge = any(a in (0, n - 1) or c in (0, n - 1) for a, c in isle)
        if edge and len(isle) < big * .3:
            for q in isle: mask.putpixel(q, 0)
    im.putalpha(ImageChops.multiply(im.getchannel("A"), mask.resize(im.size, Image.NEAREST)))
    return im


def icon(cell, it):
    im = cut_out(cell)
    if not CFG.get("outline", True) and it["id"] not in CFG.get("keep_rim", []): im = clean_rim(im)
    box = im.getchannel("A").point(lambda v: 255 if v > 60 else 0).getbbox()
    if not box: return None
    im = im.crop(box)
    os.makedirs(P("out", "full"), exist_ok=True); im.save(P("out", "full", it["id"] + ".png"))      # full size, no background: keep these
    room = SIZE - 2; k = room / max(im.size)
    os.makedirs(P("out", "big"), exist_ok=True)
    big = im.copy(); big.thumbnail((256, 256), Image.LANCZOS); big.save(P("out", "big", it["id"] + ".png"))
    w, h = max(1, round(im.width * k)), max(1, round(im.height * k))
    pre = Image.new("RGBa", im.size); pre = im.convert("RGBa").resize((w, h), Image.BOX).convert("RGBA")
    a = pre.getchannel("A").point(lambda v: 255 if v > 110 else 0)
    if it["id"] in CFG.get("brighten", {}):        # dark items would vanish in a dark inventory slot
        lift = CFG["brighten"][it["id"]]; pa = pre.getchannel("A")
        pre = pre.convert("RGB").point(lambda v: min(255, int(255 * (v / 255) ** (1 / lift)))).convert("RGBA"); pre.putalpha(pa)
    rgb = pre.convert("RGB").filter(ImageFilter.UnsharpMask(1, 60, 0)).quantize(CFG.get("colors", 20), method=CFG.get("quantize", 0), dither=Image.Dither.NONE).convert("RGB")
    out = Image.new("RGBA", (SIZE, SIZE)); pos = ((SIZE - w) // 2, (SIZE - h) // 2)
    small = rgb.convert("RGBA"); small.putalpha(a); out.paste(small, pos)
    if not CFG.get("outline", True): return out
    al = out.getchannel("A"); ring = al.copy()
    for d in ((1, 0), (-1, 0), (0, 1), (0, -1)):
        ring = ImageChops.lighter(ring, ImageChops.offset(al, *d))
    base = Image.new("RGBA", (SIZE, SIZE)); base.paste(OUTLINE, (0, 0), ring); base.alpha_composite(out)
    return base


def tile(cell, it):
    """A fabric or wall sample: the middle of the cell, made to repeat without a seam."""
    m = int(cell.width * .12); c = cell.convert("RGB").crop((m, m, cell.width - m, cell.height - m))
    c = c.resize((c.width // 2 * 2,) * 2, Image.LANCZOS)
    s = c.width; shift = ImageChops.offset(c, s // 2, s // 2); mask = Image.new("L", (s, s), 0)
    # the shifted copy repeats cleanly at its edges; hide its middle cross with the original
    d = ImageDraw.Draw(mask); b = s // 7
    d.rectangle((s // 2 - b, b, s // 2 + b, s - b), fill=255); d.rectangle((b, s // 2 - b, s - b, s // 2 + b), fill=255)
    shift.paste(c, (0, 0), mask.filter(ImageFilter.GaussianBlur(b // 2)))
    os.makedirs(P("out", "full"), exist_ok=True); c.save(P("out", "full", it["id"] + ".png"))      # as drawn, not blended
    return shift.resize((SIZE, SIZE), Image.BOX).quantize(CFG.get("colors", 24), dither=Image.Dither.NONE).convert("RGBA")


def whole(cell, it):
    """Concept art and portraits: kept large. With "cutout" the background goes."""
    im = cut_out(cell) if CFG.get("cutout") else cell.convert("RGBA")
    im.thumbnail((SIZE, SIZE), Image.LANCZOS); return im


def cut():
    done = 0
    for n in sorted({i["sheet"] for i in ITEMS}, key=int):
        src = next((P("raw", f"sheet{n}.{e}") for e in ("png", "jpg", "jpeg", "webp") if os.path.exists(P("raw", f"sheet{n}.{e}"))), None)
        if not src: print(f"waiting for raw/sheet{n}.png"); continue
        im = Image.open(src).convert("RGB"); w, h = im.width / GRID, im.height / GRID
        for it in (i for i in ITEMS if i["sheet"] == n):
            r, c = divmod(int(it["cell"]) - 1, GRID)
            cell = im.crop((round(c * w), round(r * h), round((c + 1) * w), round((r + 1) * h)))
            res = {"icon": icon, "tile": tile, "whole": whole}[MODE](cell, it)
            if res is None: continue
            os.makedirs(P("out"), exist_ok=True); res.save(P("out", it["id"] + ".png")); done += 1
    print(f"cut {done} of {len(ITEMS)}")


def check():
    bad = []
    for it in ITEMS:
        f = P("out", it["id"] + ".png"); where = f'{it["id"]} (sheet {it["sheet"]}, cell {it["cell"]})'
        if not os.path.exists(f): bad.append(f"{where}: missing, or its cell is empty"); continue
        im = Image.open(f).convert("RGBA")
        if MODE != "whole" and im.size != (SIZE, SIZE): bad.append(f"{where}: is {im.size}, should be {SIZE}x{SIZE}")
        raw = im.tobytes(); px = [raw[k:k + 4] for k in range(0, len(raw), 4)]; solid = [p for p in px if p[3] > 100]
        if MODE == "icon":
            if len(solid) < SIZE * SIZE * .08: bad.append(f"{where}: almost nothing left after cutting, draw it bigger or bolder")
            if len(solid) > SIZE * SIZE * .97: bad.append(f"{where}: fills the whole cell, the background was not plain magenta")
        pink = sum(1 for p in solid if magenta(*p[:3]) > 90)
        if MODE != "tile" and pink > max(4, len(solid) * .03): bad.append(f"{where}: pink left on it")
    print("\n".join("PROBLEM  " + b for b in bad) or f"all {len(ITEMS)} files are fine"); return bad


def preview():
    show = [i for i in ITEMS if os.path.exists(P("out", i["id"] + ".png"))]
    if not show: return
    cell, cols = (300, 4) if MODE == "whole" else (144, 8)
    o = Image.new("RGB", (cols * cell, -(-len(show) // cols) * (cell + 18)), (58, 47, 43)); d = ImageDraw.Draw(o)
    for k, it in enumerate(show):
        im = Image.open(P("out", it["id"] + ".png")).convert("RGBA"); x, y = k % cols * cell, k // cols * (cell + 18)
        if MODE == "tile":
            t = Image.new("RGBA", (SIZE * 2, SIZE * 2)); [t.paste(im, (a * SIZE, b * SIZE)) for a in (0, 1) for b in (0, 1)]; im = t
        k2 = max(1, (cell - 12) // max(im.size)) if MODE != "whole" else (cell - 12) / max(im.size)
        im = im.resize((int(im.width * k2), int(im.height * k2)), Image.NEAREST if MODE != "whole" else Image.LANCZOS)
        o.paste(im, (x + (cell - im.width) // 2, y + (cell - im.height) // 2), im); d.text((x + 4, y + cell + 2), it["id"], fill=(230, 222, 200))
    o.save(P("out", "preview.png")); print("look at out/preview.png")


if __name__ == "__main__":
    if "--check" not in sys.argv: cut()
    problems = check(); preview(); sys.exit(1 if problems else 0)
