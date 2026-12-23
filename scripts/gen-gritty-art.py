#!/usr/bin/env python3
"""Hand-drawn-by-code 16x16 art in the pack's gritty look (desaturated, dark outlines, grime) for:
Bandoleer, Gun Repair Kit, vodka, cigarette, Field Hospital, Medicine Crate and crate shell, the six medicine crops (4 growth stages, produce, seeds),
the pack's own medicines, their parts and crates, the bred crop strains,
the four supply crates (by kind), the Home Block and the refractories R1-R7.
Run from the repo root: python3 scripts/gen-gritty-art.py   (idempotent, fixed seeds)
scripts/gen-med-crops.py and gen-placeholder-textures.py still make models/blockstates/placeholders but must not
overwrite these textures: they skip files that already exist. Delete a png and re-run to get its placeholder back.
"""
import json, os, random
from PIL import Image

A = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "custom-mods", "alekseyshordes", "src", "main", "resources", "assets", "alekseyshordes")
OUTLINE = "#17120f"

def rgb(c):
    if isinstance(c, str): c = c.lstrip("#"); return tuple(int(c[i:i + 2], 16) for i in (0, 2, 4)) + (255,)
    return tuple(c) + ((255,) if len(c) == 3 else ())

def shade(c, k):
    r, g, b, a = rgb(c); return (max(0, min(255, int(r * k))), max(0, min(255, int(g * k))), max(0, min(255, int(b * k))), a)

class Img:
    def __init__(self, seed, bg=None):
        self.im = Image.new("RGBA", (16, 16), rgb(bg) if bg else (0, 0, 0, 0)); self.r = random.Random(seed)
    def set(self, x, y, c):
        x, y = int(round(x)), int(round(y))
        if 0 <= x < 16 and 0 <= y < 16: self.im.putpixel((x, y), rgb(c))
    def get(self, x, y): return self.im.getpixel((x, y))
    def pick(self, pal): return self.r.choice(pal)
    def rect(self, x, y, w, h, pal):
        for j in range(h):
            for i in range(w): self.set(x + i, y + j, self.pick(pal) if isinstance(pal, list) else pal)
    def line(self, x0, y0, x1, y1, c):
        n = int(round(max(abs(x1 - x0), abs(y1 - y0), 1)))
        for i in range(n + 1): self.set(x0 + (x1 - x0) * i / n, y0 + (y1 - y0) * i / n, self.pick(c) if isinstance(c, list) else c)
    def ellipse(self, cx, cy, rx, ry, pal):
        for y in range(int(cy - ry - 1), int(cy + ry + 2)):
            for x in range(int(cx - rx - 1), int(cx + rx + 2)):
                if ((x - cx) / max(rx, .5)) ** 2 + ((y - cy) / max(ry, .5)) ** 2 <= 1.0: self.set(x, y, self.pick(pal) if isinstance(pal, list) else pal)
    def outline(self, c=OUTLINE):
        src = self.im.copy()
        for y in range(16):
            for x in range(16):
                if src.getpixel((x, y))[3] == 0 and any(0 <= x + dx < 16 and 0 <= y + dy < 16 and src.getpixel((x + dx, y + dy))[3] > 0 for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                    self.im.putpixel((x, y), rgb(c))
        return self
    def grime(self, n=6, c="#241d17"):
        for _ in range(n):
            x, y = self.r.randrange(16), self.r.randrange(16)
            if self.get(x, y)[3] > 0: self.set(x, y, c)
        return self
    def save(self, *p):
        path = os.path.join(A, *p); os.makedirs(os.path.dirname(path), exist_ok=True); self.im.save(path)

# ------------------------------------------------------------------ items
def bandoleer():
    g = Img(1); strap = ["#4a3b26", "#52422b", "#44361f"]
    g.line(2, 1, 13, 14, strap); g.line(3, 1, 14, 14, strap); g.line(2, 2, 13, 15, shade("#4a3b26", .8))
    for i, t in enumerate((0.15, 0.3, 0.45, 0.6, 0.75)):   # cartridges in loops
        x, y = 2 + 11 * t + 1, 1 + 13 * t
        g.rect(int(x) + 1, int(y) - 1, 1, 3, ["#b08a2e", "#c29a36"]); g.set(int(x) + 1, int(y) - 1, "#7a5a1e"); g.set(int(x) + 1, int(y) + 1, "#d6b24a")
    g.set(2, 1, "#8a8a86"); g.set(13, 14, "#8a8a86")
    return g.outline().grime(5)

def gun_repair_kit():
    g = Img(2); od = ["#4b5238", "#555c3e", "#444a32"]
    g.rect(2, 5, 12, 9, od); g.rect(2, 5, 12, 1, shade("#555c3e", 1.25)); g.rect(2, 13, 12, 1, shade("#444a32", .7))
    g.rect(6, 3, 4, 2, "#2a2a28"); g.rect(7, 4, 2, 1, "#3a3a38")                        # handle
    g.rect(7, 8, 2, 4, "#c8c0a0"); g.rect(5, 9, 6, 2, "#c8c0a0")                          # stencil cross
    g.set(3, 6, "#9a9a96"); g.set(12, 6, "#9a9a96"); g.set(3, 12, "#9a9a96"); g.set(12, 12, "#9a9a96")  # rivets
    g.rect(2, 8, 12, 1, "#8a2a1e") if False else None
    return g.outline().grime(7)

def vodka():
    g = Img(3); glass = ["#9fb4b0", "#a9bdb9", "#93a8a4"]
    g.rect(6, 1, 4, 2, "#8a1e1e"); g.rect(7, 3, 2, 3, glass)                               # cap, neck
    g.rect(5, 6, 6, 9, glass); g.rect(5, 6, 1, 9, shade("#a9bdb9", 1.2)); g.rect(10, 6, 1, 9, shade("#93a8a4", .75))
    g.rect(5, 9, 6, 4, ["#d8d0b0", "#cfc7a6"]); g.rect(5, 10, 6, 1, "#7a1818"); g.rect(7, 11, 2, 1, "#2a2420")  # label
    g.rect(6, 14, 4, 1, shade("#9fb4b0", .6))
    return g.outline().grime(3)

def cigarette():
    g = Img(4)
    g.line(3, 12, 12, 4, ["#e4dcc4", "#d8d0b6"]); g.line(3, 13, 12, 5, ["#cfc7ac", "#c4bca2"])
    g.line(3, 12, 5, 10, ["#b07a2e", "#a06a24"]); g.line(3, 13, 5, 11, "#8a5a1e")        # filter
    g.set(12, 4, "#e8641e"); g.set(13, 3, "#ff9a3a"); g.set(11, 5, "#5a4a3a")             # ember
    g.set(14, 1, "#6a6a68"); g.set(15, 0, "#4a4a48"); g.set(14, 2, "#555552")             # smoke
    return g.outline().grime(2)

# ------------------------------------------------------------------ crops
CROPS = {
    "cotton":          dict(leaf=["#4a6a32", "#527238", "#425f2c"], dry="#6a5a3a", tone="#f0eee6"),
    "yarrow":          dict(leaf=["#56703a", "#5f7a40", "#4d6634"], dry="#6a5a3a", tone="#ece6c0"),
    "aloe":            dict(leaf=["#3f6a4a", "#477452", "#385e42"], dry="#5a6a3a", tone="#8ac88a"),
    "garlic":          dict(leaf=["#58703a", "#617a40", "#4f6634"], dry="#8a7a3a", tone="#e8e0d0"),
    "medicinal_poppy": dict(leaf=["#4a6a58", "#527462", "#425f4e"], dry="#6a5a3a", tone="#b0262e"),
    "tobacco":         dict(leaf=["#4a6428", "#526e2e", "#425a22"], dry="#8a6a2e", tone="#8a6a34"),
}

def leafline(g, x0, y0, x1, y1, pal):
    g.line(x0, y0, x1, y1, pal); g.set((x0 + x1) / 2, (y0 + y1) / 2 + 1, pal[0] if isinstance(pal, list) else pal)

def stalk(g, x, top, col, sway=0):
    for y in range(15, top - 1, -1): g.set(x + sway * (15 - y) / max(1, 15 - top), y, col)

def crop(name, stage, seed):
    C, g = CROPS[name], Img(seed * 7 + stage); L, d = C["leaf"], C["dry"]
    if name == "cotton":
        h = (3, 7, 10, 12)[stage]; stalk(g, 8, 15 - h, d if stage == 3 else "#4a5a30")
        for i in range(2 + stage * 2):
            y = 14 - i * (h - 1) / (1 + stage * 2); s = 1 if i % 2 else -1
            leafline(g, 8, y, 8 + s * (2 + stage), y - 1 - (stage > 1), [shade(c, .8) for c in L] if stage == 3 else L)
        if stage == 2:
            for x, y in ((5, 6), (11, 6), (6, 9), (10, 9)): g.rect(x, y, 2, 2, ["#8aa060", "#94aa68"])
        if stage == 3:
            for x, y in ((4, 4), (10, 3), (5, 8), (10, 8), (7, 5)): g.ellipse(x + 1, y + 1, 1.6, 1.4, ["#f0eee6", "#e4e2d8", "#d8d6cc"]); g.set(x + 1, y + 2, "#a8a69c")
    elif name == "yarrow":
        h = (3, 7, 11, 12)[stage]; stalk(g, 8, 15 - h, "#5a6a3a")
        for i in range(1 + stage * 2):
            y = 14 - i * 1.6; s = 1 if i % 2 else -1; g.line(8, y, 8 + s * 2, y - 1, L); g.set(8 + s * 3, y - 1, L[0]); g.set(8 + s * 2, y - 2, L[1])
        if stage == 2:
            for x in (6, 8, 10): g.rect(x, 3 + (x % 3), 2, 2, ["#7a9a50", "#86a65a"])
        if stage == 3:
            for x in range(5, 12):
                for y in (2, 3, 4): g.set(x + (y % 2) * .4, y, g.pick(["#ece6c0", "#e0dab4", "#f2ecc8"]))
            g.set(7, 3, "#c8b060"); g.set(9, 3, "#c8b060")
    elif name == "aloe":
        n = (2, 4, 6, 7)[stage]; ln = (3, 5, 7, 8)[stage]
        for i in range(n):
            a = -0.9 + 1.8 * i / max(1, n - 1); x1, y1 = 8 + ln * a * 1.1, 14 - ln * (1 - abs(a) * 0.45)
            g.line(8, 15, x1, y1, L); g.line(8 + (1 if a > 0 else -1) * (stage > 1), 15, x1, y1 + 1, shade(L[0], .8))
            if stage > 0: g.set(x1 + (1 if a > 0 else -1), y1 + 1, "#c8c8a0")            # spike
        if stage == 3:
            g.line(8, 14, 8, 2, "#6a6a3a"); g.rect(7, 1, 3, 3, ["#c8541e", "#d86a28", "#b84a18"]); g.set(8, 0, "#e88a3a")
    elif name == "garlic":
        n = (3, 5, 6, 6)[stage]; ln = (4, 8, 11, 12)[stage]
        for i in range(n):
            a = -1 + 2 * i / (n - 1); col = ([L[0], L[1]] if stage < 3 else [L[0], "#8a8a3a", "#a09a42"])
            g.line(8 + a * 1.5, 15, 8 + a * (2 + stage * .8), 15 - ln + abs(a) * 1.5, col)
        if stage == 3:
            g.ellipse(8, 14, 2.6, 1.6, ["#e8e0d0", "#ddd5c4", "#d2cab8"]); g.set(6, 14, "#8a6a8a"); g.set(10, 14, "#7a5a7a"); g.set(8, 12, "#c8bea8")
    elif name == "medicinal_poppy":
        h = (3, 5, 10, 12)[stage]
        if stage == 0: g.line(8, 15, 8, 12, "#4a5a30"); g.line(8, 13, 6, 12, L); g.line(8, 13, 10, 12, L)
        if stage == 1:
            for s in (-1, 1): g.line(8, 15, 8 + s * 4, 12, L); g.line(8, 14, 8 + s * 3, 13, L)
            g.line(8, 15, 8, 11, L)
        if stage >= 2:
            stalk(g, 8, 15 - h, "#4a6a3a"); g.line(8, 14, 5, 12, L); g.line(8, 12, 11, 10, L)
            if stage == 2:
                for x, y in ((7, 3), (10, 5)): g.ellipse(x + 1, y + 1, 1, 1.5, ["#6a7a4a", "#5a6a3e"]); g.set(x + 1, y + 2, "#b0262e")
            else:
                for x, y in ((5, 3), (10, 4)):
                    g.ellipse(x + 1, y + 1, 2, 1.8, ["#b0262e", "#c03038", "#9a1e26"]); g.set(x + 1, y + 1, "#241616")
                g.ellipse(8, 3, 1.4, 1.5, ["#7a8a5a", "#6a7a4e"]); g.set(8, 1, "#5a6a3e")   # seed pod
    elif name == "tobacco":
        h = (3, 6, 12, 14)[stage]; stalk(g, 8, 15 - h, "#5a6a30")
        for i in range(1 + stage * 2 if stage else 2):
            y = 14 - i * (h - 2) / max(1, (1 + stage * 2 if stage else 2)); s = 1 if i % 2 else -1; w = 2 + (stage > 0) * 2
            g.ellipse(8 + s * w, y, w, 1.2 + (stage > 0) * .4, [shade(c, 1.1 if stage == 3 else 1) for c in [rgb(x)[:3] for x in L]] if stage == 3 else L)
            g.line(8, y + 1, 8 + s * w * 1.6, y, shade(L[0], .75))
        if stage == 3:
            for x, y in ((7, 1), (9, 2), (8, 0), (6, 3)): g.set(x, y, g.pick(["#c05a78", "#b04a68"]))
    return g

def produce(name, seed):
    C, g = CROPS[name], Img(seed * 11)
    if name == "cotton":
        for x, y in ((5, 6), (9, 5), (7, 9)): g.ellipse(x + 1, y + 1, 2.2, 2, ["#f0eee6", "#e4e2d8", "#d8d6cc"])
        g.line(4, 13, 11, 12, "#6a5a3a")
    elif name == "yarrow":
        for i in range(4): g.line(6 + i, 14, 5 + i * 2, 5, "#5a6a3a")
        for i in range(4): g.rect(3 + i * 2, 2 + i % 2, 3, 3, ["#ece6c0", "#e0dab4"])
    elif name == "aloe":
        g.line(4, 14, 10, 3, ["#3f6a4a", "#477452"]); g.line(5, 14, 11, 3, ["#477452", "#385e42"]); g.line(6, 14, 12, 4, "#385e42")
        g.line(5, 13, 8, 8, "#a8d8a0"); g.set(6, 14, "#c8c8a0"); g.set(9, 6, "#c8c8a0")
    elif name == "garlic":
        g.ellipse(8, 10, 4, 3.2, ["#e8e0d0", "#ddd5c4", "#d2cab8"]); g.line(8, 7, 8, 3, "#c8bea8"); g.line(5, 8, 6, 12, "#a89888"); g.line(11, 8, 10, 12, "#a89888"); g.set(8, 14, "#8a7a68")
    elif name == "medicinal_poppy":
        g.ellipse(8, 9, 3.2, 3.6, ["#7a8a5a", "#6a7a4e", "#86966a"]); g.rect(5, 4, 6, 2, ["#5a6a3e", "#6a7a4e"]); g.line(8, 13, 8, 15, "#4a6a3a"); g.set(7, 8, "#a8b888"); g.set(10, 11, "#3a4a2a")
    elif name == "tobacco":
        g.ellipse(8, 8, 3, 6, ["#8a6a34", "#7e5e2c", "#946f38"]); g.line(8, 2, 8, 14, "#5a4220"); g.line(8, 6, 5, 4, "#5a4220"); g.line(8, 9, 11, 7, "#5a4220"); g.line(8, 11, 5, 9, "#5a4220")
    return g.outline().grime(3)

def seeds(name, seed):
    C, g = CROPS[name], Img(seed * 13)
    g.ellipse(8, 10, 4.5, 4, ["#7a6a4a", "#86765a", "#6e5e40"]); g.rect(6, 3, 4, 3, ["#6e5e40", "#7a6a4a"]); g.line(6, 6, 10, 6, "#3a2e1e")   # sack with tie
    t = C["tone"]; g.rect(6, 9, 4, 3, "#c8c0a0"); g.rect(7, 10, 2, 1, t if name != "cotton" else "#8a8a86")                                      # tag in the crop colour
    for x, y in ((3, 14), (5, 15), (11, 14), (12, 12)): g.set(x, y, g.pick(["#3a2e1e", "#4a3a26"]))
    return g.outline().grime(3)

# ------------------------------------------------------------------ blocks
def steel_frame(g, base, rivet="#9a9a96"):
    g.rect(0, 0, 16, 16, base)
    for i in range(16):
        for p in ((i, 0), (0, i), (i, 15), (15, i)): g.set(*p, shade(base[0], .6))
        for p in ((i, 1), (1, i)): g.set(*p, shade(base[1], 1.2))
    for p in ((2, 2), (13, 2), (2, 13), (13, 13)): g.set(*p, rivet)

CONC = ["#6a6862", "#726f69", "#615f5a", "#78756e"]
def hazard(g, y, h=2, x0=0, x1=16):
    for x in range(x0, x1):
        for j in range(h): g.set(x, y + j, "#c8a020" if ((x + j) // 2) % 2 else "#1c1a18")

TIER_GLOW = {1: "#a8a8b0", 2: "#c8764a", 3: "#d8b43a", 4: "#48b8c0", 5: "#48b060", 6: "#9a7a8a", 7: "#a850e0"}
def refractory(t):
    side, top = Img(100 + t, CONC[0]), Img(200 + t, CONC[0])
    for g in (side, top):
        g.rect(0, 0, 16, 16, CONC); steel_frame(g, CONC, "#8a8a86")
        for _ in range(10): g.set(g.r.randrange(2, 14), g.r.randrange(2, 14), "#4a4843")
    glow = TIER_GLOW[t]
    side.rect(4, 3, 8, 7, "#1c1a18"); side.rect(5, 4, 6, 5, shade(glow, .45))
    for x in range(6, 10):
        for y in range(5, 8): side.set(x, y, side.pick([glow, shade(glow, 1.15), shade(glow, .85)]))
    for x in (4, 11): side.rect(x, 3, 1, 7, "#8a8a86")
    hazard(side, 11, 1)
    for i in range(t):                                   # tally scratches
        side.rect(3 + i * 2, 13, 1, 2, "#d0c8a8")
    top.rect(3, 3, 10, 10, "#2a2826"); top.rect(4, 4, 8, 8, shade(glow, .4))
    for x in range(5, 11):
        for y in range(5, 11):
            if abs(x - 7.5) + abs(y - 7.5) < 4: top.set(x, y, top.pick([glow, shade(glow, .9)]))
    return side, top

def home():
    side, top = Img(301, CONC[0]), Img(302, CONC[0])
    for g in (side, top):
        steel_frame(g, CONC, "#8a8a86")
        for _ in range(12): g.set(g.r.randrange(2, 14), g.r.randrange(2, 14), "#4a4843")
    side.rect(3, 3, 10, 4, "#1c1a18"); side.rect(4, 4, 8, 2, ["#e8b84a", "#f0c860"]); side.rect(7, 3, 1, 4, "#1c1a18")     # lit slit window
    side.rect(5, 8, 6, 6, ["#4a5238", "#555c3e"]); side.rect(5, 8, 6, 1, "#2a2e22"); side.set(10, 11, "#c8a020")           # steel door
    side.rect(1, 14, 14, 1, "#3a3a38"); hazard(side, 7, 1, 2, 14)
    top.rect(4, 4, 8, 8, "#3a3a38"); top.rect(5, 5, 6, 6, ["#4a5238", "#555c3e"]); top.rect(7, 7, 2, 2, "#e8b84a"); top.line(5, 5, 10, 10, "#2a2e22")
    return side, top

def supply_crate(kind, seed):
    wood = ["#6a5230", "#735a36", "#5f4a2a", "#7a603a"]
    band = dict(medical="#a02626", weapons="#c8641e", food="#5a7a38", utility="#c8a020")[kind]
    side, top, bot = Img(seed, wood[0]), Img(seed + 1, wood[0]), Img(seed + 2, wood[0])
    for g in (side, top, bot):
        g.rect(0, 0, 16, 16, wood)
        for y in (5, 10): g.rect(0, y, 16, 1, "#3a2c18")                 # plank seams
        g.rect(0, 0, 16, 1, "#2a2a28"); g.rect(0, 15, 16, 1, "#2a2a28"); g.rect(0, 0, 1, 16, "#2a2a28"); g.rect(15, 0, 1, 16, "#2a2a28")
        for p in ((1, 1), (14, 1), (1, 14), (14, 14)): g.set(*p, "#9a9a96")
    side.rect(1, 6, 14, 4, shade(band, .55)); side.rect(1, 7, 14, 2, band)
    g = side
    if kind == "medical": g.rect(7, 6, 2, 4, "#e8e0d0"); g.rect(6, 7, 4, 2, "#e8e0d0")
    if kind == "weapons":
        g.rect(7, 6, 2, 4, "#1c1a18"); g.rect(6, 7, 4, 2, "#1c1a18"); g.set(7, 7, band); g.set(8, 8, band)
    if kind == "food":
        for x in (5, 8, 11): g.rect(x, 7, 1, 2, "#e8e0d0")
    if kind == "utility":
        for x in range(3, 13, 2): g.rect(x, 7, 1, 2, "#1c1a18")
    top.rect(2, 2, 12, 12, shade(wood[0], .85)); top.rect(2, 7, 12, 2, band); top.rect(6, 6, 4, 4, "#3a3a38"); top.set(7, 7, "#9a9a96"); top.set(8, 8, "#9a9a96")
    return side, top, bot


# ------------------------------------------------------------------ field hospital and medicine crates
OD = ["#4b5238", "#555c3e", "#444a32", "#4f5640"]
def field_hospital():
    side, top, bot = Img(501, OD[0]), Img(502, OD[0]), Img(503, OD[0])
    for g in (side, top, bot):
        g.rect(0, 0, 16, 16, OD); steel_frame(g, OD, "#9a9a96")
        for _ in range(10): g.set(g.r.randrange(2, 14), g.r.randrange(2, 14), "#33382a")
    side.rect(3, 3, 10, 7, "#d8d2c0"); side.rect(3, 3, 10, 1, "#a8a290"); side.rect(3, 9, 10, 1, "#a8a290")     # white panel
    side.rect(7, 4, 2, 5, "#a02626"); side.rect(6, 5, 4, 3, "#a02626")                                          # red cross
    side.rect(3, 11, 10, 1, "#1c1a18"); hazard(side, 12, 1, 3, 13)                                              # vent slot, hazard line
    side.rect(3, 13, 10, 1, "#33382a")
    for x in (4, 6, 8, 10, 12): side.set(x, 11, "#4a4a46")
    top.rect(2, 2, 12, 12, "#d8d2c0"); top.rect(2, 2, 12, 1, "#a8a290"); top.rect(2, 13, 12, 1, "#a8a290")
    top.rect(7, 4, 2, 8, "#a02626"); top.rect(4, 7, 8, 2, "#a02626"); top.set(2, 2, "#8a8a86"); top.set(13, 13, "#8a8a86")
    for _ in range(8): top.set(top.r.randrange(3, 13), top.r.randrange(3, 13), "#b8b2a0")
    bot.rect(2, 2, 12, 12, "#33382a")
    return side, top, bot

def crate_shell():
    g = Img(511); sheet = ["#5a6040", "#636a46", "#52583a"]
    g.rect(2, 6, 12, 8, sheet); g.rect(2, 6, 12, 1, shade("#636a46", 1.3)); g.rect(3, 7, 10, 5, "#23261a")        # open top: dark hollow
    g.rect(3, 7, 10, 1, "#33382a"); g.rect(2, 13, 12, 1, shade("#52583a", .7))
    g.line(1, 5, 3, 2, ["#6a7048", "#5a6040"]); g.line(14, 5, 12, 2, ["#6a7048", "#5a6040"]); g.rect(3, 2, 10, 1, ["#6a7048", "#5a6040"])   # lid propped open
    g.set(3, 13, "#9a9a96"); g.set(12, 13, "#9a9a96"); g.rect(7, 4, 2, 1, "#2a2a28")
    return g.outline().grime(6)

def medicine_crate():
    g = Img(512); sheet = ["#555c3e", "#5d6444", "#4b5238"]
    g.rect(1, 4, 14, 10, sheet); g.rect(1, 4, 14, 1, shade("#5d6444", 1.3)); g.rect(1, 13, 14, 1, shade("#4b5238", .65))
    g.rect(1, 8, 14, 1, "#3a4030")                                                                                # lid seam
    g.rect(5, 9, 6, 4, "#d8d2c0"); g.rect(7, 9, 2, 4, "#a02626"); g.rect(6, 10, 4, 2, "#a02626")                     # label with red cross
    g.rect(7, 7, 2, 2, "#9a9a96"); g.set(7, 8, "#2a2a28")                                                         # latch
    g.rect(3, 5, 1, 2, "#2a2a28"); g.rect(12, 5, 1, 2, "#2a2a28")                                                    # carry straps
    g.set(2, 5, "#9a9a96"); g.set(13, 5, "#9a9a96"); g.set(2, 12, "#9a9a96"); g.set(13, 12, "#9a9a96")
    return g.outline().grime(6)

# ------------------------------------------------------------------ medicines, their parts and crates (med.HordeMed, field.MedCrate)
STEEL, PLASTIC, GLASS = ["#8a8f92", "#7c8184", "#989da0"], ["#c9d2d4", "#bcc6c8", "#d4dcde"], ["#9fb4b0", "#a9bdb9", "#93a8a4"]

def jar(fill, lid, seed):
    g = Img(seed); g.rect(4, 5, 8, 9, GLASS); g.rect(5, 7, 6, 6, fill); g.rect(4, 3, 8, 2, lid); g.rect(4, 5, 1, 9, shade("#a9bdb9", 1.2))
    return g.outline().grime(4)

def bowl(fill, seed):
    g = Img(seed); g.ellipse(8, 8, 5.5, 2.6, fill); g.rect(3, 9, 10, 2, ["#5a4028", "#644830"]); g.rect(4, 11, 8, 2, ["#4e3722", "#5a4028"]); g.rect(6, 13, 4, 1, "#3e2b1a")
    return g.outline().grime(4)

def bottle(fill, label, seed):
    g = Img(seed); g.rect(6, 1, 4, 2, ["#6a4a2a", "#5e4124"]); g.rect(7, 3, 2, 2, GLASS); g.rect(5, 5, 6, 9, GLASS); g.rect(6, 6, 4, 8, fill)
    g.rect(5, 8, 6, 3, ["#d8d0b0", "#cfc7a6"]); g.rect(6, 9, 4, 1, label)
    return g.outline().grime(4)

def gauze(wrap, mark, seed):
    g = Img(seed); g.rect(3, 4, 10, 9, wrap); g.rect(3, 4, 10, 1, shade(wrap[0], 1.15)); g.rect(3, 12, 10, 1, shade(wrap[0], .7))
    g.rect(2, 4, 1, 9, shade(wrap[0], .85)); g.rect(13, 4, 1, 9, shade(wrap[0], .85)); g.rect(7, 6, 2, 5, mark); g.rect(6, 7, 4, 3, mark)
    return g.outline().grime(5)

def cast():
    g = Img(608); g.rect(5, 2, 6, 10, ["#dcd8cc", "#d0ccc0", "#e4e0d6"]); g.rect(4, 11, 9, 3, ["#dcd8cc", "#d0ccc0"])
    for y in (4, 7, 10): g.line(5, y, 10, y - 1, "#b4b0a4")
    return g.outline().grime(6)

def injector(body, fluid, seed):
    """Drawn corner to corner: needle bottom left, plunger top right."""
    g = Img(seed); g.line(1, 14, 4, 11, "#b8bcbe")
    for o in (0, 1): g.line(4 + o, 10, 10 + o, 4, body); g.line(4, 10 + o, 10, 4 + o, body)
    g.line(6, 9, 9, 6, fluid); g.line(6, 10, 9, 7, fluid); g.line(11, 3, 13, 1, STEEL); g.line(12, 0, 15, 3, STEEL)
    return g.outline().grime(3)

def powder(pal, seed):
    g = Img(seed)
    for r, y in ((5.5, 12), (4, 10), (2.4, 8)): g.ellipse(8, y, r, 2, pal)
    return g.outline().grime(4)

def cig_pack():
    g = Img(620); g.rect(4, 5, 8, 9, ["#8a2a24", "#7e241f"]); g.rect(4, 8, 8, 3, ["#d8d0b0", "#cfc7a6"])
    for x in (5, 7, 9): g.rect(x, 2, 2, 3, ["#e4dcc4", "#d8d0b6"]); g.set(x, 2, "#b07a2e")
    return g.outline().grime(4)

def med_crate(sheet, mark, seed):
    g = Img(seed); g.rect(1, 4, 14, 10, sheet); g.rect(1, 4, 14, 1, shade(sheet[0], 1.3)); g.rect(1, 13, 14, 1, shade(sheet[0], .6)); g.rect(1, 7, 14, 1, shade(sheet[0], .5))
    g.rect(5, 8, 6, 5, "#d8d2c0"); g.rect(7, 8, 2, 5, mark); g.rect(6, 9, 4, 3, mark); g.rect(7, 6, 2, 2, "#9a9a96")
    return g.outline().grime(6)

def alloy_shell():
    g = Img(630); sheet = ["#5c4a72", "#66527e", "#524266"]
    g.rect(2, 6, 12, 8, sheet); g.rect(3, 7, 10, 5, "#1e1a26"); g.rect(2, 13, 12, 1, shade("#524266", .7)); g.rect(3, 2, 10, 1, sheet)
    g.line(1, 5, 3, 2, sheet); g.line(14, 5, 12, 2, sheet); g.set(3, 13, "#c9d2d4"); g.set(12, 13, "#c9d2d4")
    return g.outline().grime(5)

WOOD, OLIVE, ALLOY = ["#6a5030", "#745838", "#5e4628"], ["#555c3e", "#5d6444", "#4b5238"], ["#5c4a72", "#66527e", "#524266"]
MEDS = {
    "herbal_salve": lambda: bowl(["#7a9a50", "#86a65a", "#6c8a46"], 601), "herbal_antibiotics": lambda: jar(["#c89a3a", "#d4a848", "#b88a2e"], ["#6a4a2a", "#5e4124"], 602),
    "poppy_tea": lambda: bottle(["#8a4a30", "#7e4028"], "#b0262e", 603), "sterile_gauze": lambda: gauze(["#e4e2d8", "#d8d6cc"], "#a02626", 604),
    "wound_gel": lambda: jar(["#5aa088", "#66ac94"], ["#c9d2d4", "#bcc6c8"], 605), "plaster_cast": cast, "hemostatic_dressing": lambda: gauze(["#7e9aa4", "#8aa6b0"], "#a02626", 606),
    "antiviral_injector": lambda: injector(STEEL, "#6aa83a", 607), "bone_knit_serum": lambda: injector(STEEL, "#e4dcc4", 609), "combat_stim": lambda: injector(ALLOY, "#e8641e", 610),
    "syringe": lambda: injector(GLASS, "#d4dcde", 611), "auto_injector": lambda: injector(STEEL, "#3a3e40", 612), "unfinished_med": lambda: injector(["#6a665e", "#5e5a52"], "#4a463e", 613),
    "medical_alcohol": lambda: bottle(["#b8d0d8", "#c4dce4"], "#2a5a8a", 614), "antiviral_compound": lambda: powder(["#6aa83a", "#5c9432", "#78b648"], 615),
    "bone_compound": lambda: powder(["#e4dcc4", "#d4ccb4", "#c4bca4"], 616), "packaged_cigarette": cig_pack, "alloy_crate_shell": alloy_shell,
    "bandage_crate": lambda: med_crate(WOOD, "#a02626", 631), "antibiotic_crate": lambda: med_crate(OLIVE, "#4a8a2a", 632), "trauma_crate": lambda: med_crate(OLIVE, "#c8641e", 633),
    "stim_crate": lambda: med_crate(ALLOY, "#e8641e", 634), "full_cure_crate": lambda: med_crate(ALLOY, "#c8a02a", 635)}

# Bred strains look like the wild crop they come from, tinted: name -> (wild crop, red, green, blue multipliers)
STRAINS = {"long_staple_cotton": ("cotton", 1.0, .97, .85), "surgical_cotton": ("cotton", .82, .96, 1.08), "healing_yarrow": ("yarrow", 1.0, .72, .85),
           "regenerative_aloe": ("aloe", .7, 1.05, 1.25), "black_garlic": ("garlic", .42, .36, .4), "antiseptic_garlic": ("garlic", .75, 1.02, .95),
           "opiate_poppy": ("medicinal_poppy", .8, .75, 1.6), "cured_tobacco": ("tobacco", 1.35, .9, .6)}

def tint(g, mul):
    for y in range(16):
        for x in range(16):
            r, gr, b, a = g.get(x, y)
            if a and (r, gr, b, a) != rgb(OUTLINE): g.im.putpixel((x, y), tuple(min(255, int(c * m)) for c, m in zip((r, gr, b), mul)) + (a,))
    return g

def item_model(name):
    with open(os.path.join(A, "models", "item", name + ".json"), "w") as f:
        json.dump({"parent": "minecraft:item/generated", "textures": {"layer0": f"alekseyshordes:item/{name}"}}, f, indent=2)

def main():
    for name, fn in MEDS.items(): fn().save("textures", "item", name + ".png"); item_model(name)
    for name, (base, *mul) in STRAINS.items():
        i = list(CROPS).index(base) + 1
        for s in range(4): tint(crop(base, s, i), mul).save("textures", "block", f"{name}_s{s}.png")
        tint(produce(base, i), mul).save("textures", "item", f"{name}.png"); tint(seeds(base, i), mul).save("textures", "item", f"{name}_seeds.png")
    for n, fn in (("bandoleer", bandoleer), ("gun_repair_kit", gun_repair_kit), ("vodka", vodka), ("cigarette", cigarette)):
        fn().save("textures", "item", n + ".png")
    for i, name in enumerate(CROPS):
        for s in range(4): crop(name, s, i + 1).save("textures", "block", f"{name}_s{s}.png")
        produce(name, i + 1).save("textures", "item", f"{name}.png"); seeds(name, i + 1).save("textures", "item", f"{name}_seeds.png")
    s, t = home(); s.save("textures", "block", "home_block_side.png"); t.save("textures", "block", "home_block_top.png")
    for tier in range(1, 8):
        s, t = refractory(tier); s.save("textures", "block", f"refractory_r{tier}_side.png"); t.save("textures", "block", f"refractory_r{tier}_top.png")
    # supply crates: one model per kind (the item uses the utility one)
    for i, kind in enumerate(("medical", "weapons", "food", "utility")):
        s, t, b = supply_crate(kind, 400 + i * 3)
        s.save("textures", "block", f"supply_crate_{kind}_side.png"); t.save("textures", "block", f"supply_crate_{kind}_top.png"); b.save("textures", "block", f"supply_crate_{kind}_bottom.png")
        with open(os.path.join(A, "models", "block", f"supply_crate_{kind}.json"), "w") as f:
            json.dump({"parent": "minecraft:block/cube_bottom_top", "textures": {"top": f"alekseyshordes:block/supply_crate_{kind}_top", "side": f"alekseyshordes:block/supply_crate_{kind}_side", "bottom": f"alekseyshordes:block/supply_crate_{kind}_bottom"}}, f, indent=2)
    with open(os.path.join(A, "blockstates", "supply_crate.json"), "w") as f:
        json.dump({"variants": {f"kind={k}": {"model": f"alekseyshordes:block/supply_crate_{k}"} for k in ("medical", "weapons", "food", "utility")}}, f, indent=2)
    with open(os.path.join(A, "models", "block", "supply_crate.json"), "w") as f:
        json.dump({"parent": "alekseyshordes:block/supply_crate_utility"}, f, indent=2)
    s, t, b = field_hospital()
    s.save("textures", "block", "field_hospital_side.png"); t.save("textures", "block", "field_hospital_top.png"); b.save("textures", "block", "field_hospital_bottom.png")
    with open(os.path.join(A, "models", "block", "field_hospital.json"), "w") as f:
        json.dump({"parent": "minecraft:block/cube_bottom_top", "textures": {"top": "alekseyshordes:block/field_hospital_top", "side": "alekseyshordes:block/field_hospital_side", "bottom": "alekseyshordes:block/field_hospital_bottom"}}, f, indent=2)
    crate_shell().save("textures", "item", "crate_shell.png"); medicine_crate().save("textures", "item", "medicine_crate.png")
    with open(os.path.join(A, "models", "item", "gun_repair_kit.json"), "w") as f:
        json.dump({"parent": "minecraft:item/generated", "textures": {"layer0": "alekseyshordes:item/gun_repair_kit"}}, f, indent=2)

if __name__ == "__main__":
    main()
