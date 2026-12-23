"""Example 2: a flat-roofed corner shop with a lettered sign."""
import random, sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import pipeline, shapes
from grid import B, Grid


def build(seed):
    """Shop: width, colour and sign vary with the seed."""
    r = random.Random(seed)
    g = Grid('shop', seed)
    word = r.choice(['SHOP', 'CAFE', 'BOOKS'])
    w = r.choice([19, 21])
    x1, z1 = w - 1, 8
    colour = r.choice(['red', 'blue', 'green'])
    shapes.foundation(g, 0, 0, x1, z1, B('stone_bricks'), depth=1)
    shapes.floor(g, 1, 1, x1 - 1, z1 - 1, B('smooth_stone'))
    shapes.walls(g, 0, 0, x1, z1, 1, 4, B('bricks'), corner=B('stone_bricks'))
    for x in range(2, x1 - 1):
        for y in (1, 2, 3):
            g.set(x, y, z1, B('glass_pane'))
    shapes.doorway(g, w // 2, 1, z1, 'south', 'oak_door')
    for x in range(1, x1):
        g.stair(x, 4, z1 + 1, 'stone_brick', 'north', 'top')
    shapes.flat_roof(g, 0, 0, x1, z1, 5, B('smooth_stone'), parapet=B('stone_brick_wall'))
    width = sum(4 for _ in word) - 1 + 2 * word.count('M')
    shapes.sign_letters(g, (w - width) // 2, 7, z1, word, B('white_concrete'), back=B(colour + '_concrete'))
    for x in range(3, x1 - 2, 4):
        g.fill(x, 1, 2, x, 2, 5, B('bookshelf'))
    return g


if __name__ == '__main__':
    pipeline.run(build)
