"""The horde pack's grid: the generic Grid and Ruin brushes plus zombies and loot."""
from grid import *                     # noqa: F401,F403
from grid import FONT, Grid, AIR, B, DIRS, bid, is_full, passable, prop   # noqa: F401
from weathering import Ruin
from nbtw import Byte, Float
import math
import guards, perches


def asleep(kind, yaw, tier='ruin'):
    return {'id': 'alekseyshordes:' + ('regular_' if kind in ('walker', 'runner', 'brute', 'screamer') else 'blighted_') + kind, 'PersistenceRequired': Byte(1), 'NoAI': Byte(1), 'Silent': Byte(1),
            'Rotation': [Float(yaw), Float(0)], 'Tags': ['den_sleeper', 'den_asleep', 'den_tier_' + tier, 'ah_landmark']}


class Kit(Grid, Ruin):
    def crate(self, x, y, z, kind):
        self.set(x, y, z, B('alekseyshordes:supply_crate', kind=kind), {'id': 'alekseyshordes:supply_crate'})

    def sleeper(self, x, y, z, kind='walker', tier='ruin'):
        """A zombie that stands asleep until it hears, sees or is hit by someone."""
        self.ents.append((x + 0.5, y, z + 0.5, asleep(kind, self.rng.uniform(-180, 180), tier)))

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

    def place(self, p, name, facing):
        for q, i, props in perches.halves(p, name, facing):
            self.set(*q, B(i, **props), {'id': 'alekseyshordes:supply_crate'} if props.get('part') != 'right' else None)

    def guard(self):
        """Every container gets a sleeper beside it (guards.py). Runs in finish()."""
        cell = lambda e: (math.floor(e[0]), math.floor(e[1]), math.floor(e[2]))
        idx = [i for i, e in enumerate(self.ents) if 'den_sleeper' in e[3].get('Tags', ())]
        moved, added = guards.post(self.cells, self.standable, [cell(self.ents[i]) for i in idx], self.name)
        for i, ((x, y, z), yaw) in moved.items():
            self.ents[idx[i]] = (x + 0.5, y, z + 0.5, {**self.ents[idx[i]][3], 'Rotation': [Float(yaw), Float(0)]})
        mix = [self.ents[i][3] for i in idx]
        for k, ((x, y, z), yaw) in enumerate(added):
            if mix: nbt = mix[k * 7 % len(mix)]
            else: nbt = asleep('walker', 0)
            self.ents.append((x + 0.5, y, z + 0.5, {**nbt, 'Rotation': [Float(yaw), Float(0)]}))

    def standable(self, x, y, z):
        return (x, y - 1, z) in self.cells and is_full(self.get(x, y - 1, z)) and passable(self.get(x, y, z)) and passable(self.get(x, y + 1, z)) and bid(self.get(x, y, z)) != 'cobweb'

    def finish(self, headroom=6):
        super().finish(headroom)
        perches.apply(self, self.place, lambda p: self.set(*p, AIR), self.name)
        self.guard()
        return self
