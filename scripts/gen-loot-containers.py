#!/usr/bin/env python3
"""Models, block states, item models and 16x16 textures of the loot containers (block ids and sizes: loot/ContainerType.java).
Run from the repo root: python3 scripts/gen-loot-containers.py   (idempotent, fixed seeds)

Coordinates: l = pixels from the left as you stand in front of the container (0..16, or 0..32 for two-block ones), y up,
d = depth from the front face. The game model faces north. Pictures of a two-block container are cut into a left and right half.
"""
import json, os, random
from PIL import Image

A = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "custom-mods", "alekseyshordes", "src", "main", "resources", "assets", "alekseyshordes")
NS = "alekseyshordes:block/loot/"
DARK, EDGE = "#17120f", "#2a2a28"
OD = ["#4b5238", "#555c3e", "#444a32", "#4f5640"]
STEEL = ["#5a5e60", "#63676a", "#525658", "#6a6e70"]
GUNMETAL = ["#34383c", "#3a3e42", "#2f3336", "#3e4348"]
WHITE = ["#c9c6bb", "#d2cfc4", "#bfbbaf", "#d8d5ca"]
WOOD = ["#6a5230", "#735a36", "#5f4a2a", "#7a603a"]
PALE = ["#96794c", "#a08354", "#8a6e44", "#a88a5a"]
BROWN = ["#4a3424", "#523a28", "#432e20", "#5a402c"]
RED = ["#8a2622", "#942c26", "#7c201e", "#9c322a"]
TAN = ["#8a7a58", "#94835f", "#7e6f50", "#9a8a66"]
BLUE = ["#2f5a78", "#356484", "#294f6a", "#3a6c8c"]
BLACK = ["#1f1f22", "#26262a", "#1a1a1d", "#2c2c30"]
INNER = ["#1c1815", "#221d19", "#181411"]
CARD = ["#8c6a44", "#96734a", "#80603c"]


def rgb(c, k=1.0):
    c = c.lstrip("#")
    return tuple(max(0, min(255, int(int(c[i:i + 2], 16) * k))) for i in (0, 2, 4)) + (255,)


class Art:
    """A canvas in pixels; colours may be a palette."""
    def __init__(self, w, h, pal, seed):
        self.w, self.h, self.r = w, h, random.Random(seed)
        self.im = Image.new("RGBA", (w, h))
        self.rect(0, 0, w, h, pal)

    def rect(self, x, y, w, h, pal, k=1.0):
        for j in range(y, y + h):
            for i in range(x, x + w):
                if 0 <= i < self.w and 0 <= j < self.h:
                    self.im.putpixel((i, j), rgb(self.r.choice(pal) if isinstance(pal, list) else pal, k))
        return self

    def tone(self, x, y, w, h, k):
        for j in range(y, y + h):
            for i in range(x, x + w):
                if 0 <= i < self.w and 0 <= j < self.h:
                    p = self.im.getpixel((i, j)); self.im.putpixel((i, j), tuple(min(255, int(c * k)) for c in p[:3]) + (255,))
        return self

    def panel(self, x, y, w, h, up=1.22, down=.62):
        """Raised plate: light on top and left, dark below and right."""
        self.tone(x, y, w, 1, up); self.tone(x, y, 1, h, up); self.tone(x, y + h - 1, w, 1, down); self.tone(x + w - 1, y, 1, h, down)
        return self

    def grime(self, n, pal=("#2a211a", "#3b2c1e")):
        for _ in range(n): self.rect(self.r.randrange(self.w), self.r.randrange(self.h), 1, 1, self.r.choice(pal))
        return self

    def rust(self, n):
        for _ in range(n):
            x, y = self.r.randrange(self.w), self.r.randrange(self.h)
            self.rect(x, y, 1, self.r.choice((1, 2, 3)), ["#7a4424", "#6a3a1e", "#8a5028"])
        return self

    def dots(self, rows, x, y, c):
        for j, row in enumerate(rows):
            for i, ch in enumerate(row):
                if ch != ".": self.rect(x + i, y + j, 1, 1, c)
        return self


CROSS = [".##.", "####", "####", ".##."]
STAR = ["..#..", "#####", ".###.", ".#.#."]
BULLET = [".#.", "###", "###", "###"]
SKULL = [".###.", "#.#.#", "#####", ".#.#."]


class Model:
    def __init__(self, name, long=False):
        self.name, self.long, self.art, self.boxes = name, long, {}, []

    def paint(self, key, art):
        self.art[key] = art

    def box(self, l0, y0, d0, l1, y1, d1, tex, tilt=None, only=None):
        """tex: one key, or front/back/side/top/bottom/* keys. tilt = (degrees, y, d): lean around a line along the length."""
        self.boxes.append((l0, y0, d0, l1, y1, d1, {"*": tex} if isinstance(tex, str) else tex, tilt, only))

    def tub(self, l0, y0, d0, l1, y1, d1, wall, floor, tex):
        """An open box: floor and four thin walls, dark inside."""
        inside = dict(tex, top="inner")
        self.box(l0, y0, d0, l1, floor, d1, inside)
        rim = dict(tex, top=tex.get("rim", tex.get("*", "side")))
        self.box(l0, floor, d0, l1, y1, d0 + wall, dict(rim, back="inner"))
        self.box(l0, floor, d1 - wall, l1, y1, d1, dict(rim, front="inner"))
        self.box(l0, floor, d0 + wall, l0 + wall, y1, d1 - wall, rim)
        self.box(l1 - wall, floor, d0 + wall, l1, y1, d1 - wall, rim)

    def build(self, half):
        """Elements of one block of the model (half 0 = left, 1 = right)."""
        out, used = [], {}
        for l0, y0, d0, l1, y1, d1, tex, tilt, only in self.boxes:
            if self.long:
                l0, l1 = max(l0, 16 * half), min(l1, 16 * half + 16)
                if l0 >= l1: continue
            a, b = l0 - 16 * half, l1 - 16 * half
            x0, x1 = 16 - b, 16 - a
            def span(p, q):     # keep uvs inside the picture for boxes that stick out of the block
                s = 0
                while q + s > 16: s -= 16
                while p + s < 0: s += 16
                p, q = p + s, q + s
                return (p, q) if q <= 16 else (0, 16)
            u, v, w = span(a, b), span(16 - y1, 16 - y0), span(d0, d1)
            back = span(x0, x1)
            faces = {"north": ("front", [u[0], v[0], u[1], v[1]]), "south": ("back", [back[0], v[0], back[1], v[1]]),
                     "west": ("side", [w[0], v[0], w[1], v[1]]), "east": ("side", [w[1], v[0], w[0], v[1]]),
                     "up": ("top", [u[1], 16 - w[0], u[0], 16 - w[1]]), "down": ("bottom", [u[0], w[0], u[1], w[1]])}
            el = {"from": [x0, y0, d0], "to": [x1, y1, d1], "faces": {}}
            for face, (role, uv) in faces.items():
                if only and role not in only: continue
                key = tex.get(role, tex.get("*"))
                art = self.art.get(key) or SHARED[key]
                name = f"{self.name}_{key}" if key in self.art else f"shared_{key}"
                if art.w == 32: name += "_r" if half else "_l"
                slot = used.setdefault(name, name.removeprefix(self.name + "_"))
                el["faces"][face] = {"uv": uv, "texture": "#" + slot}
            if tilt: el["rotation"] = {"angle": tilt[0], "axis": "x", "origin": [8, tilt[1], tilt[2]]}
            out.append(el)
        tex = {slot: NS + name for name, slot in used.items()}
        tex["particle"] = tex[out[0]["faces"][next(iter(out[0]["faces"]))]["texture"][1:]]
        return {"parent": "minecraft:block/block", "textures": tex, "elements": out}

    def save_art(self):
        for key, art in self.art.items(): save_png(f"{self.name}_{key}", art)


def save_png(name, art):
    d = os.path.join(A, "textures", "block", "loot"); os.makedirs(d, exist_ok=True)
    if art.w == 32:
        art.im.crop((0, 0, 16, 16)).save(os.path.join(d, name + "_l.png")); art.im.crop((16, 0, 32, 16)).save(os.path.join(d, name + "_r.png"))
    else:
        art.im.save(os.path.join(d, name + ".png"))


SHARED = {"inner": Art(16, 16, INNER, 1), "steel": Art(16, 16, STEEL, 2).grime(8), "dark": Art(16, 16, BLACK, 3), "gunmetal": Art(16, 16, GUNMETAL, 4),
          "brass": Art(16, 16, ["#a8843a", "#b8944a", "#967430"], 5), "straw": Art(16, 16, ["#a08a4a", "#8a763e", "#b09a58"], 6),
          "paper": Art(16, 16, ["#c8c0a8", "#d4ccb4", "#bab29a"], 7), "cloth": Art(16, 16, ["#5a4a4a", "#66545a", "#4e4040"], 8),
          "white": Art(16, 16, WHITE, 9), "card": Art(16, 16, CARD, 10).grime(10), "red": Art(16, 16, RED, 11), "orange": Art(16, 16, ["#c8641e", "#b85a1a", "#d47028"], 12)}
MODELS = {}


def model(name, long=False):
    """Registers a painter that is called for the closed and the searched look."""
    def wrap(fn):
        pair = []
        for is_open in (False, True):
            m = Model(name, long); fn(m, is_open); pair.append(m)
        MODELS[name] = (long, *pair)
        return fn
    return wrap


# ---------------------------------------------------------------- military
def od_box(m, w, h, seed, mark, mark_at, latches, pal=OD, band=None):
    """Front, side and top of a painted metal or wooden case with a lid line, latches and a stencil."""
    f = Art(w, 16, pal, seed); top_y = 16 - h
    f.panel(0, top_y, w, h)
    f.rect(0, top_y + 3, w, 1, DARK)
    if band: f.rect(0, 16 - 4, w, 2, band)
    for x in latches: f.rect(x, top_y + 2, 2, 3, STEEL).rect(x, top_y + 5, 2, 1, DARK)
    f.dots(mark, mark_at, top_y + 5 if h > 9 else top_y + 4, "#d8d2b8")
    f.grime(w // 3).rust(w // 8)
    s = Art(16, 16, pal, seed + 1); s.panel(0, top_y, 16, h); s.rect(0, top_y + 3, 16, 1, DARK); s.rect(5, top_y + 5, 6, 1, DARK).rect(5, top_y + 6, 6, 1, STEEL); s.grime(5)
    t = Art(w, 16, pal, seed + 2)
    t.grime(w // 3)
    m.paint("front", f); m.paint("side", s); m.paint("top", t)
    return f, s, t


SKIN = {"front": "front", "back": "front", "side": "side", "top": "top", "bottom": "dark", "rim": "top"}


@model("military_crate", True)
def _(m, o):
    f, s, t = od_box(m, 32, 11, 100, STAR, 13, (5, 25))
    f.rect(19, 9, 4, 1, "#d8d2b8").rect(8, 9, 4, 1, "#d8d2b8")
    t.panel(1, 1, 30, 14); t.dots(STAR, 13, 6, "#d8d2b8"); t.rect(6, 1, 1, 14, DARK).rect(25, 1, 1, 14, DARK)
    if not o:
        m.box(1, 0, 1, 31, 8, 15, SKIN); m.box(.5, 8, .5, 31.5, 11, 15.5, SKIN)
    else:
        m.tub(1, 0, 1, 31, 8, 15, 1, 2, SKIN)
        m.box(.5, 8, 13, 31.5, 22, 15.5, {"*": "top", "front": "inner"}, (-22.5, 8, 15))
        m.box(4, 2, 3, 14, 4, 9, "straw"); m.box(18, 2, 6, 27, 3, 13, "straw")
    for l in (0, 31): m.box(l, 4, 5, l + 1, 6, 11, "dark")


@model("ordnance_crate", True)
def _(m, o):
    f, s, t = od_box(m, 32, 8, 110, SKULL, 13, (4, 26), TAN)
    f.rect(0, 13, 32, 2, ["#b8961e", "#a88618"])
    for x in range(0, 32, 4): f.rect(x, 13, 2, 2, BLACK)
    t.panel(1, 1, 30, 14)
    for y in (4, 8, 12): t.rect(1, y, 30, 1, "#5a4e36")
    t.dots(SKULL, 13, 6, "#8a1e1a")
    if not o:
        m.box(1, 0, 2, 31, 6, 14, SKIN); m.box(.5, 6, 1.5, 31.5, 8, 14.5, SKIN)
    else:
        m.tub(1, 0, 2, 31, 6, 14, 1, 1, SKIN)
        m.box(.5, 6, 12, 31.5, 18, 14, {"*": "top", "front": "inner"}, (-22.5, 6, 14))
        for d in (4, 7, 10): m.box(4, 1, d, 28, 2, d + 1, "straw")
        m.box(5, 2, 6.5, 18, 4, 8.5, "gunmetal")
    for l in (6, 24): m.box(l, 0, 1, l + 2, 6, 2, "dark")


@model("rifle_case", True)
def _(m, o):
    f = Art(32, 16, GUNMETAL, 120); f.panel(2, 11, 28, 5); f.rect(2, 13, 28, 1, DARK)
    for x in (6, 24): f.rect(x, 12, 2, 3, STEEL)
    f.rect(13, 12, 6, 1, DARK).rect(13, 14, 6, 1, "#55595e")
    s = Art(16, 16, GUNMETAL, 121); s.panel(3, 11, 10, 5); s.rect(3, 13, 10, 1, DARK)
    t = Art(32, 16, GUNMETAL, 122); t.panel(2, 3, 28, 10); t.panel(4, 5, 24, 6, .75, 1.25); t.grime(8, ("#55595e", "#1c1e20"))
    m.paint("front", f); m.paint("side", s); m.paint("top", t)
    foam = Art(32, 16, ["#26262a", "#2c2c30"], 123)
    foam.rect(5, 6, 22, 2, "#0f0f10").rect(8, 8, 3, 3, "#0f0f10").rect(17, 8, 2, 3, "#0f0f10")
    m.paint("foam", foam)
    if not o: m.box(2, 0, 3, 30, 5, 13, SKIN)
    else:
        m.box(2, 0, 3, 30, 3, 13, dict(SKIN, top="foam"))
        m.box(2, 3, 11, 30, 13, 13, {"*": "top", "front": "dark"}, (-22.5, 3, 13))
    m.box(13, 1, 2, 19, 2, 3, "dark")


@model("ammo_box")
def _(m, o):
    f = Art(16, 16, OD, 130); f.panel(3, 9, 10, 7); f.rect(3, 11, 10, 1, DARK); f.rect(4, 12, 8, 1, "#c8a83a"); f.dots(BULLET, 5, 13, "#c8a83a").dots(BULLET, 9, 13, "#c8a83a")
    s = Art(16, 16, OD, 131); s.panel(5, 9, 6, 7); s.rect(5, 11, 6, 1, DARK); s.rect(7, 10, 2, 4, STEEL)
    t = Art(16, 16, OD, 132); t.panel(3, 5, 10, 6)
    m.paint("front", f); m.paint("side", s); m.paint("top", t)
    if not o:
        m.box(3, 0, 5, 13, 5, 11, SKIN); m.box(2.5, 5, 4.5, 13.5, 7, 11.5, SKIN); m.box(5, 7, 7.5, 11, 8, 8.5, "steel")
    else:
        m.tub(3, 0, 5, 13, 5, 11, 1, 1, SKIN); m.box(1, 0, 4.5, 2.5, 11, 11.5, {"*": "top"})
        m.box(5, 1, 7, 7, 2, 9, "brass")
    m.box(13, 2, 7, 14, 4, 9, "steel")


@model("medical_chest")
def _(m, o):
    f = Art(16, 16, WHITE, 140); f.panel(1, 7, 14, 9); f.rect(1, 10, 14, 1, "#6a665c"); f.dots(CROSS, 6, 11, "#a02626"); f.rect(3, 9, 2, 3, STEEL).rect(11, 9, 2, 3, STEEL); f.grime(5, ("#8a7a60", "#6a2a22"))
    s = Art(16, 16, WHITE, 141); s.panel(3, 7, 10, 9); s.rect(3, 10, 10, 1, "#6a665c"); s.rect(6, 11, 4, 1, DARK); s.grime(4, ("#8a7a60",))
    t = Art(16, 16, WHITE, 142); t.panel(1, 3, 14, 10); t.rect(7, 4, 2, 8, "#a02626").rect(4, 7, 8, 2, "#a02626"); t.grime(5, ("#8a7a60", "#6a2a22"))
    m.paint("front", f); m.paint("side", s); m.paint("top", t)
    if not o: m.box(1, 0, 3, 15, 6, 13, SKIN); m.box(.5, 6, 2.5, 15.5, 9, 13.5, SKIN)
    else:
        m.tub(1, 0, 3, 15, 6, 13, 1, 1, SKIN); m.box(.5, 6, 11, 15.5, 17, 13.5, {"*": "top", "front": "white"}, (-22.5, 6, 13))
        m.box(3, 1, 5, 7, 2, 8, "paper")


@model("ration_crate")
def _(m, o):
    f = Art(16, 16, CARD, 150); f.panel(1, 8, 14, 8); f.rect(1, 11, 14, 1, "#5a4228"); f.dots(["###.", "#..#", "###."], 3, 12, "#2a3a1c"); f.rect(8, 12, 5, 1, "#2a3a1c").rect(8, 14, 4, 1, "#2a3a1c")
    s = Art(16, 16, CARD, 151); s.panel(1, 8, 14, 8); s.rect(7, 8, 2, 8, "#b8a478"); s.grime(4)
    t = Art(16, 16, CARD, 152); t.panel(1, 1, 14, 14); t.rect(1, 7, 14, 2, "#b8a478"); t.rect(3, 3, 5, 1, "#2a3a1c"); t.grime(6)
    m.paint("front", f); m.paint("side", s); m.paint("top", t)
    if not o: m.box(1, 0, 1, 15, 8, 15, SKIN)
    else:
        m.tub(1, 0, 1, 15, 8, 15, 1, 1, dict(SKIN, rim="card"))
        m.box(1, 8, -4, 15, 8.6, 1, "card"); m.box(1, 8, 15, 15, 8.6, 20, "card")
        m.box(3, 1, 4, 6, 3, 7, "steel"); m.box(9, 1, 9, 13, 2, 12, "paper")


@model("parts_crate", True)
def _(m, o):
    f = Art(32, 16, WOOD, 160)
    for y in (7, 10, 13): f.rect(0, y, 32, 1, "#3a2c18")
    for x in (1, 15, 29): f.rect(x, 4, 2, 12, PALE).tone(x + 1, 4, 1, 12, .75)
    f.rect(5, 8, 7, 1, DARK).rect(20, 8, 6, 1, DARK).rect(20, 11, 4, 1, DARK); f.rect(1, 4, 30, 1, PALE); f.grime(12)
    for x in (1, 15, 29): f.rect(x, 5, 1, 1, STEEL).rect(x, 14, 1, 1, STEEL)
    s = Art(16, 16, WOOD, 161)
    for y in (7, 10, 13): s.rect(0, y, 16, 1, "#3a2c18")
    s.rect(1, 4, 2, 12, PALE).rect(13, 4, 2, 12, PALE); s.grime(6)
    t = Art(32, 16, PALE, 162)
    for y in (4, 8, 12): t.rect(0, y, 32, 1, "#5a4628")
    for x in (3, 28): t.rect(x, 1, 1, 14, "#5a4628")
    t.grime(12)
    m.paint("front", f); m.paint("side", s); m.paint("top", t)
    if not o: m.box(1, 0, 1, 31, 11, 15, SKIN); m.box(.5, 11, .5, 31.5, 12, 15.5, SKIN)
    else:
        m.tub(1, 0, 1, 31, 11, 15, 1, 2, SKIN)
        m.box(2, 2, 2, 30, 4, 14, "straw"); m.box(6, 4, 5, 9, 6, 8, "steel")
        m.box(8, 0, -1, 31, 12, 0, {"*": "top"}, (22.5, 0, 0))


@model("airdrop_crate")
def _(m, o):
    f = Art(16, 16, OD, 170); f.panel(0, 0, 16, 16); f.rect(0, 5, 16, 1, DARK); f.rect(3, 0, 2, 16, ["#c8641e", "#b85a1a"]).rect(11, 0, 2, 16, ["#c8641e", "#b85a1a"]); f.dots(STAR, 6, 8, "#d8d2b8"); f.dots(["#"], 7, 12, "#d8d2b8"); f.grime(6)
    t = Art(16, 16, OD, 171); t.panel(0, 0, 16, 16); t.rect(3, 0, 2, 16, "#c8641e").rect(11, 0, 2, 16, "#c8641e").rect(0, 7, 16, 2, "#c8641e"); t.rect(7, 7, 2, 2, STEEL)
    m.paint("front", f); m.paint("top", t)
    skin = {"*": "front", "top": "top", "bottom": "dark", "rim": "top"}
    if not o:
        m.box(0, 0, 0, 16, 14, 16, skin); m.box(1, 14, 2, 9, 15.5, 12, "orange"); m.box(6, 14, 6, 15, 16, 15, "white")
    else:
        m.tub(0, 0, 0, 16, 11, 16, 1, 2, skin); m.box(2, 2, 3, 9, 4, 10, "straw"); m.box(3, 0, -8, 13, 1, -1, "orange"); m.box(9, 0, -6, 16, 2, 0, "white")


# ---------------------------------------------------------------- furniture and leftovers
@model("cooler")
def _(m, o):
    f = Art(16, 16, BLUE, 180); f.panel(1, 7, 14, 9); f.rect(1, 7, 14, 3, WHITE); f.rect(1, 10, 14, 1, "#1c3a4e"); f.rect(6, 9, 4, 2, "#a8a498"); f.grime(4)
    s = Art(16, 16, BLUE, 181); s.panel(3, 7, 9, 9); s.rect(3, 7, 9, 3, WHITE); s.rect(3, 10, 9, 1, "#1c3a4e"); s.rect(6, 12, 3, 1, "#1c3a4e")
    t = Art(16, 16, WHITE, 182); t.panel(1, 3, 14, 9); t.panel(3, 5, 10, 5, .85, 1.15); t.grime(4, ("#8a8474",))
    m.paint("front", f); m.paint("side", s); m.paint("top", t)
    if not o: m.box(1, 0, 3, 15, 6, 12, SKIN); m.box(.5, 6, 2.5, 15.5, 9, 12.5, SKIN)
    else:
        m.tub(1, 0, 3, 15, 6, 12, 1, 1, dict(SKIN, rim="white")); m.box(.5, 6, 10, 15.5, 15, 12.5, {"*": "top"}, (-22.5, 6, 12)); m.box(4, 1, 5, 6, 4, 7, "red")
    m.box(2, 5, 1.5, 14, 6, 2.5, "steel")


@model("kitchen_cabinet")
def _(m, o):
    f = Art(16, 16, PALE, 190); f.rect(0, 0, 16, 2, ["#6a6a66", "#74746e", "#60605c"]); f.rect(0, 15, 16, 1, DARK)
    for x in (1, 8): f.panel(x, 3, 7, 11, 1.2, .55); f.panel(x + 1, 5, 5, 7, .75, 1.15)
    f.rect(6, 7, 1, 3, STEEL).rect(9, 7, 1, 3, STEEL); f.grime(8)
    s = Art(16, 16, PALE, 191); s.rect(0, 0, 16, 2, "#6a6a66"); s.panel(0, 2, 16, 14); s.grime(5)
    t = Art(16, 16, ["#6a6a66", "#74746e", "#60605c", "#7c7c76"], 192); t.grime(6, ("#8a8a84", "#4a3a2a"))
    m.paint("front", f); m.paint("side", s); m.paint("top", t)
    if not o: m.box(0, 0, 1, 16, 14, 16, dict(SKIN, back="side")); m.box(0, 14, 0, 16, 16, 16, dict(SKIN, back="side"))
    else:
        skin = dict(SKIN, back="side")
        m.box(0, 0, 14, 16, 14, 16, dict(skin, front="inner")); m.box(0, 14, 0, 16, 16, 16, skin)
        m.box(0, 0, 1, 1, 14, 14, dict(skin)); m.box(15, 0, 1, 16, 14, 14, dict(skin)); m.box(1, 0, 1, 15, 2, 14, dict(skin, top="inner")); m.box(1, 8, 4, 15, 9, 14, "card")
        m.box(0, 2, -6, 1, 14, 1, {"*": "side"}); m.box(8, 2, .5, 15, 13, 1.2, {"*": "front"}); m.box(3, 9, 8, 5, 11, 10, "steel")


@model("fridge")
def _(m, o):
    f = Art(16, 16, WHITE, 200); f.panel(1, 0, 14, 16); f.rect(1, 5, 14, 1, "#6a665c"); f.rect(3, 2, 1, 2, STEEL).rect(3, 7, 1, 5, STEEL); f.rect(9, 8, 3, 3, "#d8c04a").rect(9, 9, 2, 1, "#8a7a30"); f.rust(6); f.grime(5, ("#8a8474",))
    s = Art(16, 16, WHITE, 201); s.panel(0, 0, 16, 16); s.rust(5).grime(6, ("#8a8474",))
    t = Art(16, 16, WHITE, 202); t.panel(1, 1, 14, 14); t.grime(9, ("#8a8474", "#6a5a44"))
    m.paint("front", f); m.paint("side", s); m.paint("top", t)
    if not o: m.box(1, 0, 3, 15, 16, 15, dict(SKIN, back="side")); m.box(1, 0, 1, 15, 10.5, 2.6, SKIN); m.box(1, 11, 1, 15, 16, 2.6, SKIN)
    else:
        skin = dict(SKIN, back="side")
        m.box(1, 0, 13, 15, 16, 15, dict(skin, front="inner")); m.box(1, 0, 3, 2, 16, 13, skin); m.box(14, 0, 3, 15, 16, 13, skin); m.box(2, 0, 3, 14, 2, 13, dict(skin, top="inner")); m.box(2, 10, 3, 14, 16, 13, dict(skin, bottom="inner"))
        m.box(2, 5, 4, 14, 5.5, 13, "steel"); m.box(1, 11, 1, 15, 16, 2.6, SKIN); m.box(13.4, 0, -11, 15, 10.5, 3, {"*": "side"}); m.box(4, 5.5, 8, 7, 7.5, 10, "red")


@model("medicine_cabinet")
def _(m, o):
    f = Art(16, 16, WHITE, 210); f.panel(2, 1, 12, 14); f.rect(3, 2, 10, 12, ["#8fa3aa", "#9ab0b6", "#849aa0"]); f.dots(["..#", ".#.", "#.."], 4, 3, "#c8d8dc").dots(["...#", "..#.", ".#..", "#..."], 8, 8, "#c8d8dc"); f.dots(CROSS, 6, 6, "#a02626"); f.rect(3, 12, 3, 1, "#4a3a30")
    s = Art(16, 16, WHITE, 211); s.panel(11, 1, 5, 14); s.rust(4)
    m.paint("front", f); m.paint("side", s)
    skin = {"front": "front", "*": "side"}
    if not o: m.box(2, 1, 11, 14, 15, 16, skin)
    else:
        m.box(2, 1, 15, 14, 15, 16, dict(skin, front="inner"))
        for a in ((2, 1, 11, 3, 15, 15), (13, 1, 11, 14, 15, 15), (3, 1, 11, 13, 2, 15), (3, 14, 11, 13, 15, 15), (3, 7, 12, 13, 8, 15)): m.box(*a, "white")
        m.box(2, 1, 1, 3, 15, 11, {"*": "white", "side": "front"}); m.box(5, 8, 13, 7, 10, 15, "orange")


@model("tool_chest")
def _(m, o):
    f = Art(16, 16, RED, 220); f.panel(0, 2, 16, 12)
    for y, h in ((3, 2), (6, 2), (9, 4)): f.panel(1, y, 14, h + 1, 1.25, .5); f.rect(4, y + 1, 8, 1, STEEL)
    f.rust(4).grime(6)
    s = Art(16, 16, RED, 221); s.panel(2, 2, 11, 12); s.rect(5, 4, 5, 1, STEEL); s.rust(4)
    t = Art(16, 16, RED, 222); t.panel(0, 2, 16, 12); t.rect(2, 4, 12, 8, BLACK); t.rect(4, 6, 5, 1, STEEL).rect(10, 7, 1, 4, "#a8843a"); t.grime(3)
    m.paint("front", f); m.paint("side", s); m.paint("top", t)
    m.box(.5, 2, 3, 15.5, 14, 14, SKIN)
    for l in (1, 13): m.box(l, 0, 4, l + 2, 2, 6, "dark"); m.box(l, 0, 11, l + 2, 2, 13, "dark")
    if o:
        m.box(1.5, 10, -3, 14.5, 13, 3, {"front": "front", "side": "red", "top": "inner", "*": "red"}); m.box(1.5, 3, -1, 14.5, 7, 3, {"front": "front", "side": "red", "top": "inner", "*": "red"}); m.box(4, 13, -2, 5, 13.5, 2, "steel")


@model("dresser", True)
def _(m, o):
    f = Art(32, 16, BROWN, 230); f.rect(0, 2, 32, 1, BROWN, 1.35); f.rect(0, 3, 32, 1, DARK)
    for x in (2, 17):
        for y in (4, 9): f.panel(x, y, 13, 5, 1.35, .55); f.rect(x + 5, y + 2, 3, 1, ["#a8843a", "#b8944a"])
    f.rect(0, 14, 32, 2, BROWN, .7); f.grime(10)
    s = Art(16, 16, BROWN, 231); s.panel(3, 2, 11, 14); s.rect(3, 9, 11, 1, BROWN, .7); s.grime(4)
    t = Art(32, 16, BROWN, 232); t.panel(1, 3, 30, 11)
    for y in (6, 10): t.rect(1, y, 30, 1, BROWN, .75)
    t.rect(6, 6, 4, 3, "#5a5248"); t.grime(8, ("#6a625a", "#2a1c12"))
    m.paint("front", f); m.paint("side", s); m.paint("top", t)
    m.box(1.5, 2, 3.5, 30.5, 13, 14, SKIN); m.box(1, 13, 3, 31, 14, 14.5, SKIN)
    for l in (2, 28): m.box(l, 0, 4, l + 2, 2, 6, "front"); m.box(l, 0, 11, l + 2, 2, 13, "front")
    if o:
        m.box(2, 7, -1, 15, 12, 4, {"front": "front", "top": "inner", "*": "side"}); m.box(17, 2, .5, 30, 7, 4, {"front": "front", "top": "inner", "*": "side"})
        m.box(4, 12, 0, 9, 13, 3, "cloth"); m.box(5, 8, -1.6, 8, 13, -1, "cloth"); m.box(20, 0, -5, 25, 1, -1, "cloth")


@model("filing_cabinet")
def _(m, o):
    f = Art(16, 16, STEEL, 240)
    for y in (0, 5, 10): f.panel(3, y, 10, 5 if y < 10 else 6, 1.25, .5); f.rect(6, y + 1, 4, 1, "#c8c0a8").rect(6, y + 3, 4, 1, DARK)
    f.rust(5)
    s = Art(16, 16, STEEL, 241); s.panel(2, 0, 12, 16); s.rust(5)
    t = Art(16, 16, STEEL, 242); t.panel(3, 2, 10, 12); t.grime(6)
    m.paint("front", f); m.paint("side", s); m.paint("top", t)
    m.box(3.5, 0, 2, 12.5, 16, 14, SKIN)
    if o:
        m.box(4, 11.5, -5, 12, 15.5, 2, {"front": "front", "top": "paper", "*": "steel"}); m.box(4, 1, -2, 12, 5.5, 2, {"front": "front", "top": "inner", "*": "steel"}); m.box(5, 0, -6, 9, .4, -3, "paper")


@model("gun_safe")
def _(m, o):
    f = Art(16, 16, GUNMETAL, 250); f.panel(1, 0, 14, 16); f.panel(3, 2, 10, 12, 1.4, .5); f.rect(4, 3, 8, 1, "#a8843a"); f.rect(6, 6, 3, 3, STEEL).rect(7, 7, 1, 1, DARK); f.rect(10, 6, 2, 1, STEEL).rect(10, 8, 2, 1, STEEL).rect(11, 6, 1, 4, STEEL); f.rust(3)
    s = Art(16, 16, GUNMETAL, 251); s.panel(1, 0, 14, 16); s.rust(3)
    t = Art(16, 16, GUNMETAL, 252); t.panel(1, 1, 14, 14); t.grime(6, ("#55595e",))
    m.paint("front", f); m.paint("side", s); m.paint("top", t)
    if not o: m.box(1, 0, 2, 15, 16, 15, dict(SKIN, back="side")); m.box(5, 7, 1, 8, 10, 2, "steel"); m.box(10, 6, 1, 11, 10, 2, "steel")
    else:
        skin = dict(SKIN, back="side")
        m.box(1, 0, 13, 15, 16, 15, dict(skin, front="cloth")); m.box(1, 0, 2, 3, 16, 13, dict(skin, side="side")); m.box(13, 0, 2, 15, 16, 13, skin); m.box(3, 0, 2, 13, 2, 13, dict(skin, top="inner")); m.box(3, 14, 2, 13, 16, 13, dict(skin, bottom="inner"))
        m.box(3, 10, 6, 13, 11, 13, "gunmetal"); m.box(1, 0, -10, 3, 16, 2, {"*": "side"}); m.box(6, 2, 10, 7, 9, 12, "dark")


@model("duffel_bag")
def _(m, o):
    f = Art(16, 16, OD, 260); f.panel(1, 9, 14, 7, 1.15, .6); f.rect(4, 9, 1, 7, "#2c2f20").rect(11, 9, 1, 7, "#2c2f20"); f.rect(6, 12, 4, 3, OD, .8); f.grime(6)
    s = Art(16, 16, OD, 261); s.panel(4, 9, 8, 7, 1.15, .6); s.rect(7, 11, 2, 1, "#2c2f20"); s.grime(4)
    t = Art(16, 16, OD, 262); t.panel(1, 4, 14, 8, 1.15, .7); t.rect(2, 7, 12, 1, DARK).rect(2, 8, 12, 1, STEEL); t.rect(4, 4, 1, 8, "#2c2f20").rect(11, 4, 1, 8, "#2c2f20"); t.grime(5)
    m.paint("front", f); m.paint("side", s); m.paint("top", t)
    if not o:
        m.box(1, 0, 4, 15, 5, 12, SKIN); m.box(1.5, 5, 5, 14.5, 7, 11, SKIN)
        m.box(5, 7, 6, 6, 9, 7, "dark"); m.box(10, 7, 6, 11, 9, 7, "dark"); m.box(5, 9, 6, 11, 9.8, 7, "dark")
    else:
        m.tub(1, 0, 4, 15, 4, 12, 1, 1, SKIN); m.box(0, 3, 2.5, 16, 4.2, 4.5, "side"); m.box(5, 1, 7, 9, 3, 10, "cloth"); m.box(10, 0, 0, 14, 1, 3, "cloth")


@model("trash_pile")
def _(m, o):
    b = Art(16, 16, BLACK, 270); b.tone(3, 3, 3, 1, 1.9).tone(9, 6, 4, 1, 1.9).tone(5, 11, 3, 1, 1.9).tone(12, 12, 2, 1, 1.7)
    c = Art(16, 16, CARD, 271); c.rect(0, 7, 16, 1, "#b8a478"); c.grime(14)
    m.paint("bag", b); m.paint("box", c)
    m.box(1, 0, 8, 8, 1, 15, "paper")
    m.box(9, 0, 2, 15, .6, 8, "card")
    if not o:
        m.box(1, 0, 5, 8, 5, 12, "bag"); m.box(2, 5, 6, 7, 6.5, 11, "bag"); m.box(4, 6.5, 8, 5, 7.5, 9, "bag")
        m.box(8, 0, 7, 15, 4, 14, "box"); m.box(9, 4, 9, 13, 6.5, 13, "bag"); m.box(10, .6, 2, 12, 2.6, 4, "red"); m.box(3, 0, 1, 6, 2, 4, "steel")
    else:
        m.box(1, 0, 6, 8, 2, 12, "bag"); m.box(9, 0, 8, 15, 2, 14, "box"); m.box(3, 0, 1, 6, 1, 4, "steel"); m.box(11, .6, 4, 13, 1.6, 5, "red")


@model("wardrobe")
def _(m, o):
    f = Art(16, 16, WOOD, 280); f.rect(0, 0, 16, 1, WOOD, 1.3); f.rect(0, 15, 16, 1, DARK)
    for x in (1, 8): f.panel(x, 1, 7, 14, 1.25, .55); f.panel(x + 1, 3, 5, 4, .78, 1.15); f.panel(x + 1, 8, 5, 6, .78, 1.15)
    f.rect(7, 7, 1, 2, "#b8944a").rect(8, 7, 1, 2, "#b8944a"); f.grime(8)
    s = Art(16, 16, WOOD, 281); s.panel(0, 0, 16, 16); s.grime(6)
    t = Art(16, 16, WOOD, 282); t.panel(1, 2, 14, 14); t.grime(8)
    m.paint("front", f); m.paint("side", s); m.paint("top", t)
    skin = dict(SKIN, back="side")
    if not o: m.box(1, 0, 3, 15, 16, 16, skin); m.box(1, 1, 2, 15, 15, 3, skin)
    else:
        m.box(1, 0, 14, 15, 16, 16, dict(skin, front="inner")); m.box(1, 0, 3, 2, 16, 14, skin); m.box(14, 0, 3, 15, 16, 14, skin); m.box(2, 0, 3, 14, 1, 14, dict(skin, top="inner")); m.box(2, 15, 3, 14, 16, 14, dict(skin, bottom="inner"))
        m.box(2, 13, 8, 14, 13.6, 8.6, "steel"); m.box(4, 5, 6, 5, 13, 11, "cloth"); m.box(9, 7, 6, 10, 13, 11, "white")
        m.box(0, 1, -4, 1, 15, 3, {"*": "side"}); m.box(15, 1, -4, 16, 15, 3, {"*": "side"})


@model("locker")
def _(m, o):
    pal = ["#4c5a60", "#536268", "#465358", "#5a6a70"]
    f = Art(16, 16, pal, 290)
    for x in (2, 8): f.panel(x, 0, 6, 16, 1.25, .5)
    for x in (3, 9):
        for y in (2, 4, 12): f.rect(x, y, 4, 1, DARK)
    f.rect(6, 7, 1, 2, STEEL).rect(12, 7, 1, 2, STEEL); f.rust(7).grime(5)
    s = Art(16, 16, pal, 291); s.panel(4, 0, 12, 16); s.rust(6)
    t = Art(16, 16, pal, 292); t.panel(2, 4, 12, 12); t.grime(6)
    m.paint("front", f); m.paint("side", s); m.paint("top", t)
    skin = dict(SKIN, back="side")
    if not o: m.box(2, 0, 4, 14, 16, 16, skin)
    else:
        m.box(2, 0, 14, 14, 16, 16, dict(skin, front="inner")); m.box(2, 0, 4, 3, 16, 14, skin); m.box(13, 0, 4, 14, 16, 14, skin); m.box(7.5, 1, 4, 8.5, 15, 14, skin)
        m.box(3, 0, 4, 13, 1, 14, dict(skin, top="inner")); m.box(3, 15, 4, 13, 16, 14, dict(skin, bottom="inner"))
        m.box(3, 11, 6, 7.5, 11.5, 14, "steel"); m.box(4, 4, 8, 6, 11, 12, "cloth"); m.box(1, 0, -1, 2, 16, 4, {"*": "side"}); m.box(8.5, 0, 3.4, 14, 16, 4, {"*": "front"})


# ---------------------------------------------------------------- output
TURN = {"north": 0, "east": 90, "south": 180, "west": 270}


def write(path, value):
    path = os.path.join(A, *path.split("/")); os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w") as f: json.dump(value, f, indent=1); f.write("\n")


def supply_crate_open():
    """The searched look of the four old crates: the same crate with an empty, dark top."""
    variants = {}
    for kind in ("medical", "weapons", "food", "utility"):
        old = f"alekseyshordes:block/supply_crate_{kind}"
        faces = {d: {"texture": "#side", "uv": [0, 0, 16, 16]} for d in ("north", "south", "east", "west")}
        els = [{"from": [0, 0, 0], "to": [16, 3, 16], "faces": {**{d: {"texture": "#side", "uv": [0, 13, 16, 16]} for d in faces}, "up": {"texture": "#inner"}, "down": {"texture": "#bottom"}}}]
        for a, b in (((0, 3, 0), (16, 13, 2)), ((0, 3, 14), (16, 13, 16)), ((0, 3, 2), (2, 13, 14)), ((14, 3, 2), (16, 13, 14))):
            els.append({"from": a, "to": b, "faces": {**{d: {"texture": "#side"} for d in faces}, "up": {"texture": "#top"}}})
        els.append({"from": [1, 0, -2], "to": [15, 14, -1], "rotation": {"angle": 22.5, "axis": "x", "origin": [8, 0, -1]},
                    "faces": {d: {"texture": "#top", "uv": [0, 0, 16, 16] if d in ("north", "south") else [0, 0, 1, 16]} for d in (*faces, "up", "down")}})
        write(f"models/block/supply_crate_{kind}_open.json", {"parent": "minecraft:block/block", "textures": {
            "top": old + "_top", "side": old + "_side", "bottom": old + "_bottom", "inner": NS + "shared_inner", "particle": old + "_side"}, "elements": els})
        variants[f"kind={kind},looted=false"] = {"model": old}
        variants[f"kind={kind},looted=true"] = {"model": old + "_open"}
    write("blockstates/supply_crate.json", {"variants": variants})


def main():
    for k, a in SHARED.items(): save_png("shared_" + k, a)
    for name, (long, closed, opened) in MODELS.items():
        closed.save_art(); opened.save_art()
        variants = {}
        for m, look in ((closed, ""), (opened, "_open")):
            for half, part in enumerate(("left", "right") if long else ("",)):
                model_id = f"loot/{name}{'_' + part if part else ''}{look}"
                write(f"models/block/{model_id}.json", m.build(half))
                for face, turn in TURN.items():
                    key = f"facing={face},looted={'true' if look else 'false'}" + (f",part={part}" if part else "")
                    variants[key] = {"model": "alekseyshordes:block/" + model_id, **({"y": turn} if turn else {})}
        write(f"blockstates/{name}.json", {"variants": variants})
        if long:    # both halves in one item
            left, right = closed.build(0), closed.build(1)
            tex = {"l_" + k: v for k, v in left["textures"].items()} | {"r_" + k: v for k, v in right["textures"].items()}
            els = []
            for pre, part, dx in (("l_", left, 8), ("r_", right, -8)):
                for e in part["elements"]:
                    e = json.loads(json.dumps(e))
                    e["from"][0] += dx; e["to"][0] += dx
                    for f in e["faces"].values(): f["texture"] = "#" + pre + f["texture"][1:]
                    els.append(e)
            show = {"gui": {"rotation": [30, 225, 0], "translation": [0, 0, 0], "scale": [.4, .4, .4]}, "ground": {"translation": [0, 3, 0], "scale": [.2, .2, .2]},
                    "fixed": {"scale": [.4, .4, .4]}, "thirdperson_righthand": {"rotation": [75, 45, 0], "translation": [0, 2.5, 0], "scale": [.3, .3, .3]},
                    "firstperson_righthand": {"rotation": [0, 45, 0], "scale": [.3, .3, .3]}}
            write(f"models/item/{name}.json", {"parent": "minecraft:block/block", "textures": tex | {"particle": tex["l_particle"]}, "elements": els, "display": show})
        else:
            write(f"models/item/{name}.json", {"parent": f"alekseyshordes:block/loot/{name}"})
    supply_crate_open()
    print(len(MODELS), "containers")


if __name__ == "__main__":
    main()
