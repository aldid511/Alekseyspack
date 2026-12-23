#!/usr/bin/env python3
"""16x16 art for the meals, the Endless Magazine and the Mine Lift, in the same look as gen-gritty-art.py.
Run from the repo root: python3 scripts/gen-endgame-art.py"""
import importlib.util, os
spec = importlib.util.spec_from_file_location("gritty", os.path.join(os.path.dirname(os.path.abspath(__file__)), "gen-gritty-art.py"))
G = importlib.util.module_from_spec(spec); spec.loader.exec_module(G)
Img, shade = G.Img, G.shade

def bowl(seed, broth, bits):
    g = Img(seed); wood = ["#5a4028", "#644a30", "#523a24"]
    g.ellipse(7.5, 9, 6, 4.5, wood); g.rect(0, 0, 16, 7, (0, 0, 0, 0)); g.ellipse(7.5, 7, 6, 2, broth)
    for x, y, c in bits: g.rect(x, y, 2, 1, c)
    g.rect(5, 13, 6, 1, shade("#523a24", .7))
    return g.outline().grime(4)

def miners_stew(): return bowl(701, ["#7a4a22", "#6e421e"], [(4, 6, "#c8782a"), (8, 7, "#d8b878"), (10, 6, "#e0a030"), (6, 8, "#5a2a18")])
def siege_feast():
    g = bowl(702, ["#8a5226", "#7c4820"], [(3, 7, "#d8b040"), (11, 7, "#a03020")])
    g.ellipse(7, 5, 3, 2.5, ["#a8642c", "#b87034"]); g.line(9, 3, 12, 1, "#d8d0b8"); g.set(12, 1, "#eee6cc")
    return g.outline()

def sentry_rations():
    g = Img(703); od = ["#59603f", "#636a47", "#50573a"]
    g.rect(2, 4, 12, 9, od); g.rect(2, 4, 12, 1, shade("#636a47", 1.3)); g.rect(2, 12, 12, 1, shade("#50573a", .7))
    g.rect(4, 6, 8, 4, ["#cfc7a6", "#d8d0b0"]); g.rect(5, 7, 6, 1, "#3a3024"); g.rect(5, 9, 4, 1, "#3a3024")
    return g.outline().grime(6)

def field_kit_meal():
    g = Img(704); tin = ["#8e9290", "#9a9e9c", "#838785"]
    g.ellipse(7.5, 5, 5, 2, shade("#9a9e9c", 1.2)); g.rect(3, 5, 10, 8, tin); g.ellipse(7.5, 13, 5, 1.4, shade("#838785", .75))
    g.rect(3, 7, 10, 4, ["#8a3a24", "#94422a"]); g.rect(6, 8, 4, 2, "#d8c890"); g.line(6, 4, 9, 3, "#3a3a38")
    return g.outline().grime(5)

def endless_magazine():
    g = Img(705); steel = ["#2c2a30", "#343138", "#262429"]
    for i in range(12): g.rect(5 + i // 5, 2 + i, 6, 1, steel)
    for i in (3, 6, 9): g.rect(6 + i // 5, 2 + i, 4, 1, ["#e07a24", "#f09a3a"])
    g.rect(5, 1, 5, 1, "#c29a36"); g.set(5, 1, "#8a5a1e"); g.set(12, 13, "#e07a24")
    return g.outline("#120d14")

def lift():
    side = Img(706, "#4c4a46")
    side.rect(0, 0, 16, 16, ["#4c4a46", "#524f4b", "#47443f"]); side.rect(2, 2, 12, 12, ["#1c1a18", "#211e1b"])
    for x in (4, 8, 11): side.rect(x, 2, 1, 12, "#6e6a62")
    for x in range(0, 16, 4): side.rect(x, 0, 2, 1, "#c09020"); side.rect(x, 15, 2, 1, "#c09020")
    side.grime(14)
    top = Img(707, "#4c4a46")
    top.rect(0, 0, 16, 16, ["#4c4a46", "#524f4b", "#47443f"])
    for k in range(-16, 16, 6): top.line(k, 0, k + 15, 15, "#3a3733")
    top.rect(6, 4, 4, 5, "#e08a2a"); top.rect(5, 8, 6, 1, "#e08a2a"); top.rect(6, 9, 4, 1, "#e08a2a"); top.rect(7, 10, 2, 1, "#e08a2a")
    top.grime(14)
    return side, top

for fn in (miners_stew, siege_feast, sentry_rations, field_kit_meal, endless_magazine):
    fn().save("textures", "item", fn.__name__ + ".png")
s, t = lift(); s.save("textures", "block", "mine_lift_side.png"); t.save("textures", "block", "mine_lift_top.png")
