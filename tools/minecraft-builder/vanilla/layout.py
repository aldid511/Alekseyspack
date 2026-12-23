"""Snaps several structures onto one grid. Convention: every structure is built facing south (+z)."""
from grid import Grid, rot_block

TURNS = {'south': 0, 'west': 1, 'north': 2, 'east': 3}


def footprint(g):
    lo, hi = g.bounds()
    return lo, hi, hi[0] - lo[0] + 1, hi[2] - lo[2] + 1


def rotated(g, facing):
    """A copy of g turned so its front looks towards `facing`."""
    out = Grid(g.name)
    k = TURNS[facing]
    out.paste(g, 0, 0, 0, k)
    for x, y, z, nbt in g.ents:
        a, c = x - 0.5, z - 0.5
        for _ in range(k):
            a, c = -c, a
        yaw = float(nbt.get('Rotation', [0])[0]) + 90 * k
        turned = dict(nbt)
        if 'Rotation' in turned:
            turned['Rotation'] = [type(nbt['Rotation'][0])(yaw), nbt['Rotation'][1]]
        out.ents.append((a + 0.5, y, c + 0.5, turned))
    return out


class Slots:
    """Equal square slots: slots.place(house, col, row, facing='north')."""
    def __init__(self, size, gap=2, name='layout'):
        self.size, self.gap, self.grid = size, gap, Grid(name)

    def origin(self, col, row):
        step = self.size + self.gap
        return col * step, row * step

    def place(self, g, col, row, facing='south', y=0):
        r = rotated(g, facing)
        lo, hi, w, d = footprint(r)
        if w > self.size or d > self.size:
            raise ValueError(f'{g.name} is {w}x{d}, slot is {self.size}x{self.size}')
        x0, z0 = self.origin(col, row)
        dx, dz = x0 + (self.size - w) // 2 - lo[0], z0 + (self.size - d) // 2 - lo[2]
        self.grid.paste(r, dx, y, dz)
        self.grid.ents += [(x + dx, ey + y, z + dz, n) for x, ey, z, n in r.ents]
        return self


def street(buildings, size, road='gray_concrete', width=5):
    """Two rows of buildings facing each other across a road."""
    from grid import B
    per_row = (len(buildings) + 1) // 2
    s = Slots(size, gap=1, name='street')
    s.gap = 1
    step = size + 1
    for i, g in enumerate(buildings):
        row, col = i % 2, i // 2
        r = rotated(g, 'south' if row == 0 else 'north')
        lo, hi, w, d = footprint(r)
        dx = col * step + (size - w) // 2 - lo[0]
        dz = -1 - hi[2] if row == 0 else width - lo[2]
        s.grid.paste(r, dx, 0, dz)
        s.grid.ents += [(x + dx, y, z + dz, n) for x, y, z, n in r.ents]
    s.grid.fill(0, 0, 0, per_row * step - 2, 0, width - 1, B(road))
    return s.grid
