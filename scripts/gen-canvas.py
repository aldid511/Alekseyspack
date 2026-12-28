#!/usr/bin/env python3
"""Block states, models and textures of the army tent canvas (scenery/CanvasBlock.java). Run after changing it."""
import json, random
from pathlib import Path
from PIL import Image

ASSETS = Path(__file__).resolve().parent.parent / 'custom-mods/alekseyshordes/src/main/resources/assets/alekseyshordes'
TURN = {'north': 0, 'east': 90, 'south': 180, 'west': 270}
COLOURS = {'': (86, 92, 58), 'white_': (196, 192, 176)}
ALL = {f: {'texture': '#cloth'} for f in ('up', 'down', 'north', 'south', 'east', 'west')}
SHAPES = {
    'wall': {'from': [0, 0, 0], 'to': [16, 16, 1.5]},
    'top': {'from': [0, 14.5, 0], 'to': [16, 16, 16]},
    # a flat sheet tipped 45 degrees: it runs from the low south edge to the high north edge
    'slope': {'from': [0, 7.5, 0], 'to': [16, 8.5, 16], 'rotation': {'origin': [8, 8, 8], 'axis': 'x', 'angle': 45, 'rescale': True}},
}


def dump(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, indent=2) + '\n')


def cloth(colour, seed):
    rng = random.Random(seed)
    img = Image.new('RGB', (16, 16))
    for x in range(16):
        for y in range(16):
            d = rng.randint(-5, 5) + (4 if (x + y) % 2 else -2)          # weave
            if x == 0: d -= 16                                          # seam between two widths
            if x == 1 and y % 3 == 0: d += 14                           # stitches
            img.putpixel((x, y), tuple(max(0, min(255, c + d)) for c in colour))
    return img


for i, (prefix, colour) in enumerate(COLOURS.items()):
    tex = f'alekseyshordes:block/{prefix}canvas'
    (ASSETS / 'textures/block').mkdir(parents=True, exist_ok=True)
    cloth(colour, 7 + i).save(ASSETS / f'textures/block/{prefix}canvas.png')
    for kind, element in SHAPES.items():
        name = f'{prefix}canvas_{kind}'
        dump(ASSETS / f'models/block/{name}.json', {'ambientocclusion': False, 'textures': {'cloth': tex, 'particle': tex}, 'elements': [{**element, 'faces': ALL}]})
        dump(ASSETS / f'blockstates/{name}.json', {'variants': {f'facing={f}': {'model': f'alekseyshordes:block/{name}', **({'y': y} if y else {})} for f, y in TURN.items()}})
