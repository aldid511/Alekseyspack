#!/usr/bin/env python3
"""Icons of the Survival mod's own effects: Safe Light, Smoked Too Much, Drunk. Run from the repo root."""
import os
from PIL import Image

OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "custom-mods", "alekseyssurvival", "src", "main", "resources", "assets", "alekseyssurvival", "textures", "mob_effect")
COLORS = {".": (0, 0, 0, 0), "d": (40, 32, 26, 255), "y": (255, 214, 110, 255), "w": (255, 244, 200, 255), "o": (214, 138, 52, 255), "g": (120, 122, 118, 255),
          "s": (176, 178, 170, 200), "p": (226, 220, 204, 255), "r": (220, 84, 44, 255), "b": (150, 196, 206, 255), "v": (180, 138, 200, 255), "l": (96, 130, 142, 255)}
ICONS = {
    "safe_light": ["........y.........", "........y.........", "...y....y....y....", "....y.......y.....", ".......ddd........", "......doood.......", ".....ddddddd......", "......dywyd.......",
                   ".yyy..dwwwd..yyy..", "......dwwwd.......", "......dywyd.......", ".....ddddddd......", ".....doooood......", ".....ddddddd......", "...y.........y....", "..y...........y...", "..................", ".................."],
    "nicotine_sick": ["..................", "...........s......", "..........s.......", "...........s......", "............s.....", "...........s......", "..........s...s...", "...........s.s....",
                      "............s.s...", "...............s..", ".ddddddddddddd....", ".doooppppppprrd...", ".doooppppppprrd...", ".ddddddddddddd....", "...gg...gg........", "..gggg.gggg.......", "..................", ".................."],
    "drunk": ["..................", ".......ddd........", ".......dod........", ".......dbd....v...", ".......dbd...v.v..", ".......dbd....v...", "......dbbbd.......", ".....dbbbbbd......",
              ".v...dbwbbbd......", "v.v..dbwbbbd..v...", ".v...dpppppd.v.v..", ".....dpvvvpd..v...", ".....dpppppd......", ".....dlllbbd......", ".....dllllld......", ".....ddddddd......", "..................", ".................."],
}
for name, rows in ICONS.items():
    im = Image.new("RGBA", (18, 18))
    for y, row in enumerate(rows):
        for x, c in enumerate(row[:18]):
            im.putpixel((x, y), COLORS[c])
    im.save(os.path.join(OUT, name + ".png"))
