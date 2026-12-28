#!/usr/bin/env python3
"""Draws the paper map of Atlanta once, so the game only has to show it: one dot per 8 blocks, north up.
Reads map.json, places.json and land.bin.gz; writes textures/gui/atlanta_map.png. gen_atlanta.py runs it at its end."""
import gzip, json, os, struct
import numpy as np
from PIL import Image

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '../../..'))
RES = os.path.join(ROOT, 'custom-mods/alekseyshordes/src/main/resources')
DATA = os.path.join(RES, 'data/alekseyshordes/atlanta')
OUT = os.path.join(RES, 'assets/alekseyshordes/textures/gui/atlanta_map.png')
SIZE, BLOCKS, WATER = 1024, 8, 3
# open, oak, pine, water, swamp, town, field
LAND = [0xC9BC8C, 0x93A06A, 0x7C8F62, 0x6F93A6, 0x8D9474, 0xB9AF98, 0xD8C77E]
ZONES = {'downtown': 0x6E6660, 'offices': 0x857C74, 'shops': 0xA98F6E, 'homes': 0xB39A86, 'suburb': 0xBFAE93,
         'industry': 0x8A7A6A, 'army': 0x6F7048, 'town': 0xB39A86, 'village': 0xBFAE93, 'airport': 0x9A968C,
         'base': 0x6F7048, 'prison': 0x8A8278, 'power_plant': 0x8A7A6A}
ROADSIDE, HIGHWAY, ROAD, PLACE, BASE_EDGE, BASE = 0x8D8474, 0x3A3430, 0x7A5A3A, 0x55463C, 0x3A2A10, 0xF2C037


def rgb(c):
    return np.array([c >> 16, c >> 8 & 255, c & 255], np.uint8)


def land():
    """The land's colours, shaded by its slope towards the south east."""
    raw = gzip.open(os.path.join(DATA, 'land.bin.gz')).read()
    n, cell, half = struct.unpack('>3i', raw[:12])
    high, low, cover = (np.frombuffer(raw, np.uint8, n * n, 12 + k * n * n).reshape(n, n) for k in range(3))
    diff = (high.astype(np.uint16) << 8 | low).astype(np.int16)
    height = np.cumsum(np.cumsum(diff, axis=0, dtype=np.int16), axis=1, dtype=np.int16) / 16.0  # [x][z]

    at = np.arange(SIZE) * BLOCKS - half + BLOCKS // 2

    def heights(shift):
        u = np.clip((at + shift + half) / cell, 0, n - 1)
        i = np.minimum(u.astype(int), n - 2)
        t = u - i
        weights = [0.5 * (-t + 2 * t ** 2 - t ** 3), 0.5 * (2 - 5 * t ** 2 + 3 * t ** 3),
                   0.5 * (t + 4 * t ** 2 - 3 * t ** 3), 0.5 * (-t ** 2 + t ** 3)]
        rows = sum(height[np.clip(i + k - 1, 0, n - 1)] * w[:, None] for k, w in enumerate(weights))
        return np.round(sum(rows[:, np.clip(i + k - 1, 0, n - 1)] * w for k, w in enumerate(weights)))

    near = np.clip(np.round((at + half) / cell).astype(int), 0, n - 1)
    kind = cover[np.ix_(near, near)]
    shade = np.where(kind == WATER, 1.0, np.clip(1 + (heights(BLOCKS) - heights(0)) * 0.035, 0.75, 1.2))
    colours = np.array([rgb(c) for c in LAND])[kind]
    return np.minimum(colours * shade[..., None], 255).astype(np.uint8).transpose(1, 0, 2), half  # [z][x]


def main():
    dots, half = land()

    def dot(v):
        return (v + half) // BLOCKS

    def rect(x0, z0, x1, z1, colour):
        """A rectangle of blocks, at least one dot."""
        a, b = dot(x0), dot(z0)
        dots[max(0, b):max(0, min(SIZE, max(b + 1, dot(z1)))), max(0, a):max(0, min(SIZE, max(a + 1, dot(x1))))] = rgb(colour)

    def square(x, z, reach, colour):
        rect(x - reach, z - reach, x + reach, z + reach, colour)

    places = json.load(open(os.path.join(DATA, 'places.json')))
    for kind, x0, z0, x1, z1 in places['areas']:
        if places['zones'][kind][0] in ZONES:
            rect(x0, z0, x1, z1, ZONES[places['zones'][kind][0]])
    for _, x0, z0, x1, z1 in places['streets']:
        rect(x0, z0, x1, z1, ROADSIDE)
    for family, _, x, z, turn in places['builds']:
        wide, deep = places['families'][family][:2]
        if turn % 2:
            wide, deep = deep, wide
        rect(x, z, x + wide, z + deep, PLACE)
    atlas = json.load(open(os.path.join(DATA, 'map.json')))
    for highway in (False, True):  # highways on top
        for road in atlas['roads']:
            if (road['kind'] == 'highway') != highway:
                continue
            for a, b in zip(road['points'], road['points'][1:]):
                for s in range(4):
                    x, z = (int(a[k] + s / 4 * (b[k] - a[k])) for k in (0, 1))
                    square(x, z, 12 if highway else 8, HIGHWAY if highway else ROAD)
    for x, z in (spot[:2] for spot in atlas['base_spots']):  # a little gold house
        def row(at, reach, colour):
            if 0 <= dot(at) < SIZE:
                dots[dot(at), max(0, dot(x - reach)):max(0, min(SIZE, dot(x + reach)))] = rgb(colour)
        for k in range(-12, 1):
            row(z + k * BLOCKS, (k + 13) * BLOCKS, BASE_EDGE)
        square(x, z + 40, 48, BASE_EDGE)
        for k in range(-10, 0):
            row(z + k * BLOCKS, (k + 11) * BLOCKS, BASE)
        square(x, z + 36, 36, BASE)
    os.makedirs(os.path.dirname(OUT), exist_ok=True)
    Image.fromarray(dots).save(OUT)
    print('paper map:', OUT, os.path.getsize(OUT), 'bytes')


if __name__ == '__main__':
    main()
