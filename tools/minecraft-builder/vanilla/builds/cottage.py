"""Example 1: a small cottage with a gabled roof."""
import random, sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import pipeline, shapes
from grid import B, Grid


def build(seed):
    """Cottage: size and materials vary with the seed."""
    r = random.Random(seed)
    g = Grid('cottage', seed)
    w, d = r.choice([9, 11, 13]), r.choice([7, 9])
    wall, roof, frame = r.choice([('oak_planks', 'spruce', 'spruce_log'), ('white_terracotta', 'brick', 'dark_oak_log'), ('bricks', 'deepslate_tile', 'stripped_spruce_log')])
    x1, z1 = w - 1, d - 1
    shapes.foundation(g, 0, 0, x1, z1, B('cobblestone'), depth=1)
    shapes.floor(g, 1, 1, x1 - 1, z1 - 1, B('spruce_planks'))
    shapes.walls(g, 0, 0, x1, z1, 1, 4, B(wall), corner=B(frame, axis='y'))
    shapes.doorway(g, w // 2, 1, z1, 'south', 'spruce_door', step='cobblestone')
    for x in (2, x1 - 2):
        shapes.window(g, x, 2, z1, 'south', sill='spruce')
        shapes.window(g, x, 2, 0, 'north', sill='spruce')
    shapes.window(g, x1, 2, d // 2, 'east', recess=False)
    shapes.window(g, 0, 2, d // 2, 'west', recess=False)
    shapes.gable_roof(g, 0, 0, x1, z1, 5, roof, gable=B(wall))
    g.barrel(1, 1, 1)
    g.set(x1 - 1, 1, 1, B('chest', facing='south', type='single', waterlogged='false'))
    g.bed(1, 1, 3, 'south', r.choice(['red', 'white', 'blue']))
    return g


if __name__ == '__main__':
    pipeline.run(build)
