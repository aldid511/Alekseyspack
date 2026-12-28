"""How much loose litter and rubble lies in every building of the pack. Rerun the generators after a change.

1 = as it was until 0.7.77, .5 = half, 0 = none. Furniture, wrecks and collapsed parts are not clutter and stay.
"""
import math

CLUTTER = .5


def radius(r):
    """A rubble heap covers CLUTTER times its old area."""
    return max(1, round(r * math.sqrt(CLUTTER))) if CLUTTER else 0
