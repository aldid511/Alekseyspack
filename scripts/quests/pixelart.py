"""Tiny pixel-art renderer for quest book banners and labels (no fonts or outside art needed).

Text uses a built-in 5x7 bitmap font. Images are drawn at 1 pixel per "texel" and scaled up with
nearest-neighbour, so they stay crisp in game.
"""
from PIL import Image

# 5x7 glyphs, one string per row, '#' = filled.
FONT = {
    "A": [".###.", "#...#", "#...#", "#####", "#...#", "#...#", "#...#"],
    "B": ["####.", "#...#", "#...#", "####.", "#...#", "#...#", "####."],
    "C": [".###.", "#...#", "#....", "#....", "#....", "#...#", ".###."],
    "D": ["####.", "#...#", "#...#", "#...#", "#...#", "#...#", "####."],
    "E": ["#####", "#....", "#....", "####.", "#....", "#....", "#####"],
    "F": ["#####", "#....", "#....", "####.", "#....", "#....", "#...."],
    "G": [".###.", "#...#", "#....", "#.###", "#...#", "#...#", ".####"],
    "H": ["#...#", "#...#", "#...#", "#####", "#...#", "#...#", "#...#"],
    "I": ["###", ".#.", ".#.", ".#.", ".#.", ".#.", "###"],
    "J": ["..###", "...#.", "...#.", "...#.", "...#.", "#..#.", ".##.."],
    "K": ["#...#", "#..#.", "#.#..", "##...", "#.#..", "#..#.", "#...#"],
    "L": ["#....", "#....", "#....", "#....", "#....", "#....", "#####"],
    "M": ["#...#", "##.##", "#.#.#", "#.#.#", "#...#", "#...#", "#...#"],
    "N": ["#...#", "#...#", "##..#", "#.#.#", "#..##", "#...#", "#...#"],
    "O": [".###.", "#...#", "#...#", "#...#", "#...#", "#...#", ".###."],
    "P": ["####.", "#...#", "#...#", "####.", "#....", "#....", "#...."],
    "Q": [".###.", "#...#", "#...#", "#...#", "#.#.#", "#..#.", ".##.#"],
    "R": ["####.", "#...#", "#...#", "####.", "#.#..", "#..#.", "#...#"],
    "S": [".####", "#....", "#....", ".###.", "....#", "....#", "####."],
    "T": ["#####", "..#..", "..#..", "..#..", "..#..", "..#..", "..#.."],
    "U": ["#...#", "#...#", "#...#", "#...#", "#...#", "#...#", ".###."],
    "V": ["#...#", "#...#", "#...#", "#...#", "#...#", ".#.#.", "..#.."],
    "W": ["#...#", "#...#", "#...#", "#.#.#", "#.#.#", "#.#.#", ".#.#."],
    "X": ["#...#", "#...#", ".#.#.", "..#..", ".#.#.", "#...#", "#...#"],
    "Y": ["#...#", "#...#", ".#.#.", "..#..", "..#..", "..#..", "..#.."],
    "Z": ["#####", "....#", "...#.", "..#..", ".#...", "#....", "#####"],
    "0": [".###.", "#...#", "#..##", "#.#.#", "##..#", "#...#", ".###."],
    "1": [".#.", "##.", ".#.", ".#.", ".#.", ".#.", "###"],
    "2": [".###.", "#...#", "....#", "...#.", "..#..", ".#...", "#####"],
    "3": ["####.", "....#", "....#", ".###.", "....#", "....#", "####."],
    "4": ["...#.", "..##.", ".#.#.", "#..#.", "#####", "...#.", "...#."],
    "5": ["#####", "#....", "####.", "....#", "....#", "#...#", ".###."],
    "6": [".###.", "#....", "#....", "####.", "#...#", "#...#", ".###."],
    "7": ["#####", "....#", "...#.", "..#..", ".#...", ".#...", ".#..."],
    "8": [".###.", "#...#", "#...#", ".###.", "#...#", "#...#", ".###."],
    "9": [".###.", "#...#", "#...#", ".####", "....#", "....#", ".###."],
    ".": [".", ".", ".", ".", ".", ".", "#"],
    ":": [".", "#", ".", ".", ".", "#", "."],
    "'": ["#", "#", ".", ".", ".", ".", "."],
    "-": ["....", "....", "....", "####", "....", "....", "...."],
    "+": [".....", "..#..", "..#..", "#####", "..#..", "..#..", "....."],
    "&": [".##..", "#..#.", "#.#..", ".#...", "#.#.#", "#..#.", ".##.#"],
    " ": ["...", "...", "...", "...", "...", "...", "..."],
}


def hexrgb(h, a=255):
    h = h.lstrip("#")
    return (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), a)


def mix(c1, c2, t):
    return tuple(round(a + (b - a) * t) for a, b in zip(c1, c2))


def text_width(text):
    return sum(len(FONT[ch][0]) + 1 for ch in text) - 1


def draw_text(img, x, y, text, color, shadow=None):
    px = img.load()
    for ch in text:
        glyph = FONT[ch]
        for gy, row in enumerate(glyph):
            for gx, cell in enumerate(row):
                if cell == "#":
                    if shadow:
                        px[x + gx + 1, y + gy + 1] = shadow
                    px[x + gx, y + gy] = color
        x += len(glyph[0]) + 1


def banner(title, color, subtitle="", scale=6):
    """Chapter title plate: bevelled frame in the chapter colour, light text with a drop shadow."""
    title = title.upper()
    subtitle = subtitle.upper()
    base = hexrgb(color)
    dark = mix(base, (0, 0, 0, 255), 0.55)
    light = mix(base, (255, 255, 255, 255), 0.45)
    text_w = max(text_width(title), text_width(subtitle) if subtitle else 0)
    w = text_w + 16
    h = 7 + 10 + (9 if subtitle else 0)
    img = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    px = img.load()
    for y in range(h):
        for x in range(w):
            edge = x in (0, w - 1) or y in (0, h - 1)
            corner = (x in (0, w - 1)) and (y in (0, h - 1))
            if corner:
                continue
            if edge:
                px[x, y] = dark
            elif x == 1 or y == 1:
                px[x, y] = light
            elif x == w - 2 or y == h - 2:
                px[x, y] = mix(base, (0, 0, 0, 255), 0.3)
            else:
                # vertical gradient, darker at the bottom
                px[x, y] = mix(base, dark, (y / h) * 0.6)
    tx = (w - text_width(title)) // 2
    draw_text(img, tx, 5, title, (255, 250, 235, 255), shadow=dark)
    if subtitle:
        sx = (w - text_width(subtitle)) // 2
        draw_text(img, sx, 15, subtitle, light, shadow=dark)
    return img.resize((w * scale, h * scale), Image.NEAREST)


def label(text, color, scale=6):
    """Small section label: text on a thin underline, transparent background."""
    text = text.upper()
    base = hexrgb(color)
    w = text_width(text) + 2
    h = 11
    img = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    draw_text(img, 0, 0, text, mix(base, (255, 255, 255, 255), 0.35), shadow=mix(base, (0, 0, 0, 255), 0.7))
    px = img.load()
    for x in range(w):
        px[x, 9] = base
        if x % 2 == 0:
            px[x, 10] = mix(base, (0, 0, 0, 255), 0.5)
    return img.resize((w * scale, h * scale), Image.NEAREST)
