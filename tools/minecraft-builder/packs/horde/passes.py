"""Ruin passes of the horde pack. Importing this adds them to weathering.PASSES."""
from grid import AIR, B, bid, is_air
from weathering import Ruin, blocks, weather
import loot


class _Brush(Ruin):
    """Runs the Ruin brushes on any grid."""
    def __init__(self, g, rng, noise):
        self.g, self.rng, self.noise = g, rng, noise
        self.cells, self.set, self.get, self.pick = g.cells, g.set, g.get, g.pick


@weather
def collapsed(g, rng, noise):
    """A bite or two out of the upper storey, with rubble underneath."""
    k = _Brush(g, rng, noise)
    lo, hi = g.bounds()
    solid = [p for p, b in blocks(g) if p[1] >= max(3, hi[1] - 3)]
    for p in rng.sample(solid, min(2, len(solid))):
        gone = k.blast(*p, rng.uniform(2.5, 4.5))
        if gone:
            k.rubble(p[0], 1, p[2], 3, [B('cobblestone'), B('gravel'), B('andesite')], h=2)
    k.drop_floating()


@weather
def sleepers(g, rng, noise):
    """About one sleeping zombie per 40 indoor floor cells. finish() then puts them on guard at the loot (guards.py)."""
    free = [(x, y, z) for x, y, z, _ in loot.spots(g) if is_air(g.get(x, y + 1, z))]
    rng.shuffle(free)
    for x, y, z in free[:max(1, len(free) // 40)]:
        g.rng = rng
        g.sleeper(x, y, z, rng.choice(['walker'] * 8 + ['runner']))


def stocked(kind):
    def run(g, rng, noise):
        for p, b in blocks(g):
            if bid(b) in ('chest', 'barrel'):
                g.set(*p, AIR)
        loot.stock(g, kind, max(3, len(loot.spots(g)) // 25), rng)
    run.__name__ = 'stock_' + kind
    run.__doc__ = f'Loot containers for a {kind} along the inside walls.'
    return weather(run)


for _kind in loot.SETS:
    stocked(_kind)
