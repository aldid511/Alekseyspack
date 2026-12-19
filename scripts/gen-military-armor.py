#!/usr/bin/env python3
"""Generates the military armor art (H1-H5): item icons, worn armor layers, item models and lang names.

Outputs under custom-mods/alekseyshordes/src/main/resources/assets/alekseyshordes/:
  textures/item/military_h<N>_<piece>.png          16x16 icons
  textures/models/armor/military_h<N>_layer_1.png  64x32 (helmet, chestplate, boots)
  textures/models/armor/military_h<N>_layer_2.png  64x32 (leggings)
  models/item/military_h<N>_<piece>.json
and merges the item names into lang/en_us.json. Run: python3 scripts/gen-military-armor.py
"""
import json, os, random
from PIL import Image

ROOT = os.path.join(os.path.dirname(__file__), "..", "custom-mods", "alekseyshordes", "src", "main", "resources", "assets", "alekseyshordes")
PIECES = ["helmet", "chestplate", "leggings", "boots"]

# base cloth, plate metal, trim, accent
TIERS = {
    1: dict(name="Field", base=["#4f5238", "#555a3c", "#494c33", "#5b6040"], plate=["#6b6a52", "#74735a"], trim="#2b2a20", acc="#8a7a4a"),
    2: dict(name="Tactical", base=["#8a7a5a", "#93835f", "#807152", "#9a8a66"], plate=["#5a5f66", "#62686f", "#535860"], trim="#3a3226", acc="#b08a2e"),
    3: dict(name="Kevlar", base=["#3a3d42", "#404348", "#34373b", "#45484d"], plate=["#59606a", "#626a74", "#50565f"], trim="#1a1b1e", acc="#8a8f96"),
    4: dict(name="Composite", base=["#1f2124", "#25272b", "#1a1c1f", "#2a2c30"], plate=["#3c4046", "#444950", "#363a3f"], trim="#0d0e10", acc="#c8641e"),
    5: dict(name="Riot", base=["#2c2f33", "#33373c", "#282b2f", "#383c41"], plate=["#4a4f56", "#53585f", "#43484e"], trim="#151618", acc="#ff5a1e"),
}

def hexrgb(h):
    h = h.lstrip("#"); return tuple(int(h[i:i + 2], 16) for i in (0, 2, 4)) + (255,)

class Tex:
    def __init__(self, w, h, seed):
        self.im = Image.new("RGBA", (w, h), (0, 0, 0, 0)); self.r = random.Random(seed)
    def px(self, x, y, c):
        if 0 <= x < self.im.width and 0 <= y < self.im.height: self.im.putpixel((x, y), hexrgb(c) if isinstance(c, str) else c)
    def noise(self, x, y, w, h, pal):
        for j in range(h):
            for i in range(w): self.px(x + i, y + j, self.r.choice(pal))
    def rect(self, x, y, w, h, c):
        for j in range(h):
            for i in range(w): self.px(x + i, y + j, c)

def shade(c, k):
    r, g, b, _ = hexrgb(c); return "#%02x%02x%02x" % (min(255, int(r * k)), min(255, int(g * k)), min(255, int(b * k)))

def layer1(t, T):
    b, p, tr, ac = T["base"], T["plate"], T["trim"], T["acc"]
    # head region 0..32 x 0..16: all six faces
    t.noise(0, 0, 32, 16, b)
    t.noise(8, 0, 8, 8, p)                         # top plate
    t.rect(0, 8, 32, 2, tr)                        # brow band all around
    t.rect(8, 8, 8, 1, shade(p[0], 0.8))
    t.rect(9, 11, 6, 2, tr)                        # visor slit (front face 8..16 x 8..16)
    for x in (9, 14): t.px(x, 11, ac)
    t.noise(8, 13, 8, 3, p)                        # chin guard
    t.noise(0, 13, 8, 3, p); t.noise(16, 13, 8, 3, p)
    t.noise(24, 8, 8, 8, b); t.rect(24, 8, 8, 2, tr)
    # body 16..40 x 16..32 (front 20..28 x 20..32, back 32..40)
    t.noise(16, 16, 24, 16, b)
    t.noise(20, 20, 8, 7, p); t.rect(20, 20, 8, 1, shade(p[0], 1.2))   # chest plate
    t.rect(23, 20, 2, 7, shade(p[0], 0.75))                              # plate seam
    t.rect(20, 27, 8, 1, tr); t.px(23, 27, ac); t.px(24, 27, ac)         # belt + buckle
    for x in (21, 26): t.rect(x, 21, 1, 6, tr)                           # straps
    t.noise(32, 20, 8, 7, p)                                             # back plate
    t.rect(16, 28, 24, 1, tr)
    # arms 40..56 x 16..32: shoulder pad on the top rows, sleeve below, cuff at the bottom
    t.noise(40, 16, 16, 16, b)
    t.noise(40, 20, 16, 4, p); t.rect(40, 24, 16, 1, tr)
    t.rect(40, 30, 16, 2, tr)
    for x in (41, 45, 49, 53): t.px(x, 22, ac)
    # legs/boots 0..16 x 16..32: cuff, upper, boot bottom rows
    t.noise(0, 16, 16, 16, b)
    t.rect(0, 26, 16, 6, shade(tr, 1.4)); t.noise(0, 26, 16, 4, [shade(tr, 1.8), shade(tr, 1.5)])
    t.rect(0, 30, 16, 2, "#101010")                                       # sole
    t.rect(0, 26, 16, 1, p[0])                                            # boot cuff

def layer2(t, T):
    b, p, tr, ac = T["base"], T["plate"], T["trim"], T["acc"]
    # leggings: body 16..40 belt area, legs 0..16
    t.noise(16, 16, 24, 16, b)
    t.rect(16, 16, 24, 2, tr)
    t.rect(20, 17, 8, 1, ac)
    t.noise(0, 16, 16, 16, b)
    t.rect(0, 16, 16, 2, tr)
    t.noise(0, 24, 16, 4, p); t.rect(0, 23, 16, 1, tr)                    # knee pads
    for x in (2, 6, 10, 14): t.px(x, 26, ac)
    t.rect(0, 30, 16, 2, tr)
    t.rect(4, 20, 1, 4, tr); t.rect(11, 20, 1, 4, tr)                     # seams

# 16x16 icons from ascii masks: '#' = cloth/body, 'p' plate, 't' trim, 'a' accent, '.' empty
ICONS = {
"helmet": ["................", "................", ".....tttttt.....", "....tppppppt....", "...tppppppppt...", "..tpppppppppt...",
           "..tppppppppppt..", "..tppppppppppt..", "..tpppppppppt...", "..ttttttttttt...", "..t#tt....tt#t..", "..t#t......t#t..",
           "..t##t....t##t..", "..tttt....tttt..", "................", "................"],
"chestplate": ["................", "..tt........tt..", ".tpptt....ttppt.", ".tpp#tttttt#ppt.", ".t###t####t###t.", ".t###tpppptt###t",
               "..t##tpppptt##t.", "..t##tppppt#t#t.", "...tt#tpptt#tt..", "....t#tttt##t...", "....t##aa###t...", "....t#tttt##t...",
               "....t##tt###t...", "....t#t..t##t...", ".....ttt..ttt...", "................"],
"leggings": ["................", "...tttttttttt...", "..t##########t..", "..t#t#aa##t##t..", "..t##t####t###t.", "..t###t##t####t.",
             "..t###t..t###t..", "..t###t..t###t..", "..tpppt..tpppt..", "..tpppt..tpppt..", "..t###t..t###t..", "..t###t..t###t..",
             "..t###t..t###t..", "..t###t..t###t..", "..tttt....tttt..", "................"],
"boots": ["................", "................", "................", "................", "................", "..tttt....tttt..",
          "..t##t....t##t..", "..t##t....t##t..", "..tppt....tppt..", ".t####t..t####t.", ".t####t..t####t.", "tt#####t.t#####t",
          "t#######t#######", "tttttttttttttttt", "................", "................"],
}

def icon(piece, T, seed):
    t = Tex(16, 16, seed)
    for y, row in enumerate(ICONS[piece]):
        for x, ch in enumerate(row):
            if ch == "#": t.px(x, y, t.r.choice(T["base"]))
            elif ch == "p": t.px(x, y, t.r.choice(T["plate"]))
            elif ch == "t": t.px(x, y, T["trim"])
            elif ch == "a": t.px(x, y, T["acc"])
    # light edge on the top-left, shadow bottom-right for a bit of depth
    src = t.im.copy()
    for y in range(16):
        for x in range(16):
            if src.getpixel((x, y))[3] and (x == 0 or src.getpixel((x - 1, y))[3] == 0 or y == 0 or src.getpixel((x, y - 1))[3] == 0):
                r, g, b, a = src.getpixel((x, y)); t.im.putpixel((x, y), (min(255, int(r * 1.25)), min(255, int(g * 1.25)), min(255, int(b * 1.25)), a))
    return t.im

def main():
    os.makedirs(f"{ROOT}/textures/item", exist_ok=True); os.makedirs(f"{ROOT}/textures/models/armor", exist_ok=True)
    lang_p = f"{ROOT}/lang/en_us.json"; lang = json.load(open(lang_p))
    for n, T in TIERS.items():
        a = Tex(64, 32, n * 10 + 1); layer1(a, T); a.im.save(f"{ROOT}/textures/models/armor/military_h{n}_layer_1.png")
        b = Tex(64, 32, n * 10 + 2); layer2(b, T); b.im.save(f"{ROOT}/textures/models/armor/military_h{n}_layer_2.png")
        for i, piece in enumerate(PIECES):
            icon(piece, T, n * 10 + 3 + i).save(f"{ROOT}/textures/item/military_h{n}_{piece}.png")
            json.dump({"parent": "minecraft:item/generated", "textures": {"layer0": f"alekseyshordes:item/military_h{n}_{piece}"}},
                      open(f"{ROOT}/models/item/military_h{n}_{piece}.json", "w"), indent=2)
            lang[f"item.alekseyshordes.military_h{n}_{piece}"] = f"H{n} {T['name']} {piece.capitalize()}"
    json.dump(lang, open(lang_p, "w"), indent=2, ensure_ascii=False); open(lang_p, "a").write("\n")

if __name__ == "__main__":
    main()
