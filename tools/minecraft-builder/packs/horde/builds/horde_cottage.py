"""A generic house turned into a horde ruin: containers, decay and sleepers added by passes."""
import sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import passes, pipeline        # noqa: E401,F401  (passes registers the horde passes)
from grid import B
from kit import Kit
import shapes


def build(seed):
    """Survivor house."""
    g = Kit('horde_house', seed)
    r = g.rng
    w, d = r.choice([11, 13]), r.choice([9, 11])
    x1, z1 = w - 1, d - 1
    wall = r.choice(['bricks', 'white_terracotta', 'light_gray_concrete'])
    shapes.foundation(g, 0, 0, x1, z1, B('stone_bricks'), depth=1)
    shapes.floor(g, 1, 1, x1 - 1, z1 - 1, B('spruce_planks'))
    shapes.walls(g, 0, 0, x1, z1, 1, 4, B(wall), corner=B('stripped_spruce_log', axis='y'))
    shapes.doorway(g, w // 2, 1, z1, 'south', 'spruce_door', step='stone_brick')
    for x in (2, x1 - 2):
        shapes.window(g, x, 2, z1, 'south', sill='spruce')
        shapes.window(g, x, 2, 0, 'north')
    shapes.gable_roof(g, 0, 0, x1, z1, 5, r.choice(['deepslate_tile', 'brick', 'spruce']), gable=B(wall))
    return g


if __name__ == '__main__':
    pipeline.run(build, passes=('stock_house', 'sleepers', 'boarded_up', 'overgrown'))
