#!/usr/bin/env python3
"""Canned food of the Survival mod (food/Foods.java): icons, item models, names, the plain_food tag, and the icon of Motivated.
Run from the repo root: python3 scripts/gen-cans.py   (idempotent)"""
import json, os, random
from PIL import Image

R = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "custom-mods", "alekseyssurvival", "src", "main", "resources")
A = os.path.join(R, "assets", "alekseyssurvival")
# label color, stripe color, small picture on the label
CANS = {"canned_beans": ((122, 52, 40), (196, 170, 110), (92, 44, 26)), "canned_soup": ((168, 150, 112), (140, 50, 40), (176, 84, 40)),
        "canned_meat": ((58, 74, 92), (176, 160, 120), (150, 78, 70)), "canned_peaches": ((176, 120, 52), (222, 206, 160), (226, 158, 66))}


def can(seed, label, stripe, food):
    im, rnd = Image.new("RGBA", (32, 32)), random.Random(seed)

    def put(x, y, c, k=1.0):
        k *= 1 + rnd.uniform(-.06, .06)
        im.putpixel((x, y), tuple(max(0, min(255, int(v * k))) for v in c) + (255,))
    steel, dark = (150, 152, 150), (28, 24, 22)
    half = lambda y: 9 if 5 < y < 27 else 8
    for y in range(3, 30):
        for x in range(16 - half(y), 16 + half(y)):
            t = (x - 16 + .5) / half(y)
            light = 1.12 - .62 * abs(t + .35) ** 1.5                   # lit from the left
            lid = ((x - 15.5) / 8.5) ** 2 + ((y - 6) / 2.6) ** 2 <= 1
            if y < 6 and not lid: continue
            if y > 26 and ((x - 15.5) / 8.5) ** 2 + ((y - 26.5) / 2.6) ** 2 > 1: continue
            c = steel
            if lid: light = 1.15 if ((x - 15.5) / 6.5) ** 2 + ((y - 6) / 1.7) ** 2 > 1 else .85
            elif 10 <= y <= 24:
                c = stripe if y in (11, 23) else label
                if ((x - 14.5) / 4.6) ** 2 + ((y - 17) / 3.6) ** 2 <= 1: c = food if ((x - 14.5) / 3.4) ** 2 + ((y - 17) / 2.5) ** 2 <= 1 else stripe
            put(x, y, c, light)
    for _ in range(16):                                                # rust and dirt
        x, y = rnd.randrange(8, 24), rnd.randrange(7, 28)
        if im.getpixel((x, y))[3]: put(x, y, (96, 62, 38), rnd.uniform(.6, 1))
    src = im.copy()
    for y in range(32):
        for x in range(32):
            if not src.getpixel((x, y))[3] and any(0 <= x + i < 32 and 0 <= y + j < 32 and src.getpixel((x + i, y + j))[3] for i, j in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                im.putpixel((x, y), dark + (255,))
    return im


def write(path, obj):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w") as f: f.write(json.dumps(obj, indent=2, ensure_ascii=False) + "\n")


lang = json.load(open(f"{A}/lang/en_us.json"))
for i, (name, look) in enumerate(CANS.items()):
    can(i, *look).save(f"{A}/textures/item/{name}.png")
    write(f"{A}/models/item/{name}.json", {"parent": "minecraft:item/generated", "textures": {"layer0": f"alekseyssurvival:item/{name}"}})
    lang[f"item.alekseyssurvival.{name}"] = name.replace("_", " ").capitalize()
lang.update({
    "tooltip.alekseyssurvival.can": "Any tool or blade you carry opens it.",
    "message.alekseyssurvival.use.no_opener": "You need something to open it with: any tool or blade.",
    "message.alekseyssurvival.use.full": "You are not hungry.",
    "effect.alekseyssurvival.motivated": "Motivated",
    "menu.alekseyssurvival.eat": "Eat", "menu.alekseyssurvival.drink": "Drink", "menu.alekseyssurvival.use": "Use", "menu.alekseyssurvival.open_can": "Open and eat",
    "menu.alekseyssurvival.wear": "Put on", "menu.alekseyssurvival.take_off": "Take off", "menu.alekseyssurvival.open_bag": "Open bag",
    "menu.alekseyssurvival.move": "Hotbar / rows", "menu.alekseyssurvival.store": "Put in", "menu.alekseyssurvival.take": "Take", "menu.alekseyssurvival.stow": "To rig or backpack",
    "menu.alekseyssurvival.to_inventory": "To inventory", "menu.alekseyssurvival.half": "Take half", "menu.alekseyssurvival.drop": "Drop"})
write(f"{A}/lang/en_us.json", lang)
# filling, but nothing to cheer you up
write(f"{R}/data/alekseyssurvival/tags/item/plain_food.json", {"values": ["minecraft:rotten_flesh", "minecraft:dried_kelp"]})

heart = Image.new("RGBA", (18, 18))
rows = ["..XXX...XXX..", ".XoooX.XoooX.", "XowooooooooaX", "XowooooooooaX", "XooooooooooaX", ".XooooooooaX.", "..XooooooaX..", "...XooooaX...", "....XooaX....", ".....XaX.....", "......X......"]
colors = {"X": (60, 38, 12, 255), "o": (232, 181, 58, 255), "a": (186, 128, 34, 255), "w": (255, 236, 170, 255)}
for y, row in enumerate(rows):
    for x, c in enumerate(row):
        if c != ".": heart.putpixel((x + 2, y + 4), colors[c])
heart.save(f"{A}/textures/mob_effect/motivated.png")
print(len(CANS), "cans")
