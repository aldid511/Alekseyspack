#!/usr/bin/env python3
"""Placeholder 16x16 block textures for the Aleksey's Hordes mod.

Run from the repo root: python3 scripts/gen-placeholder-textures.py
Final art will replace these later; keep the file names the same.
"""
import random
from pathlib import Path
from PIL import Image

OUT = Path("custom-mods/alekseyshordes/src/main/resources/assets/alekseyshordes/textures/block")
TIERS = {  # tier: (core colour, glow colour)
    1: ((150, 150, 160), (210, 210, 220)),   # iron
    2: ((190, 110, 70), (235, 160, 110)),    # copper
    3: ((220, 180, 50), (255, 230, 120)),    # gold
    4: ((60, 200, 210), (160, 245, 250)),    # diamond
    5: ((40, 180, 80), (130, 240, 150)),     # emerald
    6: ((80, 60, 70), (150, 110, 130)),      # netherite
    7: ((150, 60, 220), (220, 150, 255)),    # nether star
}


def shade(c, amount):
    return tuple(max(0, min(255, v + amount)) for v in c)


def noisy_fill(img, box, base, spread, rng):
    x0, y0, x1, y1 = box
    for x in range(x0, x1):
        for y in range(y0, y1):
            img.putpixel((x, y), shade(base, rng.randint(-spread, spread)) + (255,))


def frame(img, base, rng):
    """Dark riveted steel border, 2 px wide, with rivets in the corners."""
    noisy_fill(img, (0, 0, 16, 16), base, 6, rng)
    for i in range(16):
        for p in ((i, 0), (0, i), (i, 15), (15, i)):
            img.putpixel(p, shade(base, -30) + (255,))
    for p in ((2, 2), (13, 2), (2, 13), (13, 13)):
        img.putpixel(p, shade(base, 45) + (255,))


def refractory(tier, rng):
    core, glow = TIERS[tier]
    steel = (70, 72, 78)
    side = Image.new("RGBA", (16, 16))
    frame(side, steel, rng)
    # Core window
    noisy_fill(side, (4, 3, 12, 11), core, 12, rng)
    for x in range(6, 10):
        for y in range(5, 9):
            side.putpixel((x, y), shade(glow, rng.randint(-10, 10)) + (255,))
    # Tier pips along the bottom
    start = 8 - tier
    for i in range(tier):
        side.putpixel((start + i * 2 + (1 if tier % 2 == 0 else 0), 13), glow + (255,))
    top = Image.new("RGBA", (16, 16))
    frame(top, steel, rng)
    for x in range(3, 13):
        for y in range(3, 13):
            d = abs(x - 7.5) + abs(y - 7.5)
            if d < 5.5:
                top.putpixel((x, y), shade(glow if d < 2.5 else core, rng.randint(-10, 10)) + (255,))
    return side, top


def home(rng):
    wood, stone, roof, light = (120, 85, 50), (110, 110, 105), (150, 45, 40), (255, 215, 120)
    side = Image.new("RGBA", (16, 16))
    frame(side, stone, rng)
    # Little house: roof triangle, walls, lit window, door
    for y in range(3, 8):
        half = y - 3
        for x in range(8 - half - 1, 8 + half + 1):
            side.putpixel((x, y), shade(roof, rng.randint(-10, 10)) + (255,))
    noisy_fill(side, (4, 8, 12, 14), wood, 10, rng)
    for p in ((5, 9), (6, 9), (5, 10), (6, 10)):
        side.putpixel(p, light + (255,))
    noisy_fill(side, (9, 10, 11, 14), shade(wood, -40), 5, rng)
    top = Image.new("RGBA", (16, 16))
    frame(top, stone, rng)
    noisy_fill(top, (4, 4, 12, 12), wood, 10, rng)
    noisy_fill(top, (6, 6, 10, 10), light, 15, rng)
    return side, top


def locker(rng):
    """Two-high olive steel locker: vents above, handle in the middle, a tier-neutral label plate."""
    paint = (84, 96, 78)
    def panel():
        img = Image.new("RGBA", (16, 16))
        noisy_fill(img, (0, 0, 16, 16), paint, 4, rng)
        return img
    side, top = panel(), panel()
    for i in range(16):
        side.putpixel((0, i), shade(paint, -28) + (255,)); side.putpixel((15, i), shade(paint, -28) + (255,))
        for p in ((i, 0), (0, i), (i, 15), (15, i)):
            top.putpixel(p, shade(paint, -28) + (255,))
    fronts = {}
    for half in ("upper", "lower"):
        img = panel()
        edge = 0 if half == "upper" else 15
        for i in range(16):
            for p in ((0, i), (15, i), (i, edge)):
                img.putpixel(p, shade(paint, -40) + (255,))
        for y in range(1 if half == "upper" else 0, 16 if half == "upper" else 15):
            img.putpixel((1, y), shade(paint, 18) + (255,)); img.putpixel((14, y), shade(paint, -20) + (255,))
        for y in ((3, 5, 7) if half == "upper" else (9, 11, 13)):    # vents
            for x in range(4, 12):
                img.putpixel((x, y), shade(paint, -52) + (255,)); img.putpixel((x, y + 1), shade(paint, 14) + (255,))
        if half == "upper":
            noisy_fill(img, (5, 10, 11, 13), (196, 186, 150), 6, rng)  # label
            for x in (6, 7, 9):
                img.putpixel((x, 11), (70, 60, 45, 255))
        for y in range(13, 16) if half == "upper" else range(0, 4):  # handle across the seam
            img.putpixel((12, y), (176, 178, 184, 255)); img.putpixel((13, y), (52, 54, 58, 255))
        fronts[half] = img
    return side, top, fronts


def keep(img, path):
    """Placeholders only fill gaps: real art from scripts/gen-gritty-art.py is never overwritten."""
    if not path.exists():
        img.save(path)


def rift(rng):
    """Hot zone portals and arenas: black stone with a few green veins, a lamp of it, and the see-through rift."""
    stone, light, hole = (Image.new("RGBA", (16, 16)) for _ in range(3))
    noisy_fill(stone, (0, 0, 16, 16), (34, 38, 36), 6, rng)
    for i in range(16):
        stone.putpixel((i, 15), (18, 20, 19, 255)); stone.putpixel((15, i), (18, 20, 19, 255))
    for x, y in ((3, 4), (4, 5), (4, 6), (5, 7), (11, 10), (10, 11), (10, 12)):
        stone.putpixel((x, y), (48, 104, 58, 255))
    noisy_fill(light, (0, 0, 16, 16), (34, 38, 36), 6, rng)
    noisy_fill(light, (2, 2, 14, 14), (110, 225, 120), 14, rng)
    noisy_fill(light, (5, 5, 11, 11), (205, 255, 200), 10, rng)
    for x in range(16):
        for y in range(16):
            wave = (x * 3 + y * 5 + (x * y) % 7) % 16
            hole.putpixel((x, y), (40 + wave * 4, 150 + wave * 6, 70 + wave * 5, 150 + wave * 4))
    return stone, light, hole


def outrider():
    """The first miniboss wears the steed's skin, darker and colder, with a green glow. Later: Antigravity."""
    folder = OUT.parent / "entity"
    for name, tint in (("", (0.55, 0.62, 0.60)), ("_glowmask", (0.35, 1.0, 0.45))):
        img = Image.open(folder / f"blighted_steed{name}.png").convert("RGBA")
        for x in range(img.width):
            for y in range(img.height):
                r, g, b, a = img.getpixel((x, y))
                if name:
                    r = g = b = max(r, g, b)
                img.putpixel((x, y), tuple(int(v * t) for v, t in zip((r, g, b), tint)) + (a,))
        keep(img, folder / f"outrider{name}.png")


def blight(rng):
    """Blight fertilized farmland, and the sack of fertilizer that makes it."""
    top = Image.new("RGBA", (16, 16))
    for x in range(16):
        for y in range(16):
            base = (30, 22, 20) if x in (1, 5, 9, 13) else shade((48, 34, 30), rng.randint(-16, 16))
            top.putpixel((x, y), base + (255,))
    for _ in range(14):
        top.putpixel((rng.randrange(16), rng.randrange(16)), (110, 220, 90, 255))
    bag = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for x in range(3, 13):
        for y in range(5, 15):
            if not (x in (3, 12) and y in (5, 14)):
                bag.putpixel((x, y), shade((140, 112, 72), rng.randint(-10, 10)) + (255,))
    for x in range(5, 11):
        bag.putpixel((x, 4), (48, 34, 30, 255))
    for x, y in ((6, 3), (7, 3), (9, 3), (6, 9), (7, 10), (8, 9), (9, 10), (8, 11)):
        bag.putpixel((x, y), (110, 220, 90, 255))
    keep(top, OUT / "blight_farmland_top.png")
    keep(bag, OUT.parent / "item" / "blight_fertilizer.png")


def main():
    OUT.mkdir(parents=True, exist_ok=True)
    outrider()
    blight(random.Random(24))
    for img, name in zip(rift(random.Random(23)), ("rift_stone", "rift_light", "rift")):
        keep(img, OUT / f"{name}.png")
    rng = random.Random(511)
    s, t = home(rng)
    keep(s, OUT / "home_block_side.png")
    keep(t, OUT / "home_block_top.png")
    for tier in TIERS:
        s, t = refractory(tier, rng)
        keep(s, OUT / f"refractory_r{tier}_side.png")
        keep(t, OUT / f"refractory_r{tier}_top.png")
    s, t, fronts = locker(rng)
    keep(s, OUT / "loadout_locker_side.png")
    keep(t, OUT / "loadout_locker_top.png")
    for half, img in fronts.items():
        keep(img, OUT / f"loadout_locker_front_{half}.png")
    print("wrote", len(list(OUT.glob("*.png"))), "textures to", OUT)


if __name__ == "__main__":
    main()
