"""The horde pack's grid: the generic Grid and Ruin brushes plus zombies and loot."""
from grid import *                     # noqa: F401,F403
from grid import FONT, Grid, AIR, B, DIRS, bid, is_full, passable, prop   # noqa: F401
from weathering import Ruin
from nbtw import Byte, Float


class Kit(Grid, Ruin):
    def crate(self, x, y, z, kind):
        self.set(x, y, z, B('alekseyshordes:supply_crate', kind=kind), {'id': 'alekseyshordes:supply_crate'})

    def sleeper(self, x, y, z, kind='walker', tier='ruin'):
        """A zombie that stands asleep until it hears, sees or is hit by someone."""
        yaw = self.rng.uniform(-180, 180)
        self.ents.append((x + 0.5, y, z + 0.5, {'id': 'alekseyshordes:blighted_' + kind, 'PersistenceRequired': Byte(1), 'NoAI': Byte(1), 'Silent': Byte(1),
                          'Rotation': [Float(yaw), Float(0)], 'Tags': ['den_sleeper', 'den_asleep', 'den_tier_' + tier, 'ah_landmark']}))

    def sleepers(self, box, n, kinds=(('walker', 8), ('runner', 1)), indoor=False):
        """n sleepers on free floor inside a box (x0, y0, z0, x1, y1, z1)."""
        pool = [k for k, w in kinds for _ in range(w)]
        spots = [(x, y, z) for x in range(box[0], box[3] + 1) for y in range(box[1], box[4] + 1) for z in range(box[2], box[5] + 1)
                 if self.standable(x, y, z) and not (indoor and self.sky(x, y, z))]
        self.rng.shuffle(spots)
        used = {(int(e[0] // 1), e[1], int(e[2] // 1)) for e in self.ents}
        for p in spots:
            if n <= 0:
                break
            if p not in used:
                used.add(p)
                self.sleeper(*p, self.rng.choice(pool))
                n -= 1

    def standable(self, x, y, z):
        return (x, y - 1, z) in self.cells and is_full(self.get(x, y - 1, z)) and passable(self.get(x, y, z)) and passable(self.get(x, y + 1, z)) and bid(self.get(x, y, z)) != 'cobweb'
