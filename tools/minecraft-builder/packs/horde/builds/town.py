"""Builds town buildings (designs/town). Usage: town.py [name ...] [--cond looted] [--seed 1]  (no names: list them)."""
import argparse, sys
from pathlib import Path
ROOT = Path(__file__).resolve().parents[1]
sys.path[:0] = [str(ROOT), str(ROOT / 'designs' / 'town')]
import export_nbt, preview
from grid import Grid
import civic, houses, more, shops
import townkit

ALL = {f.__name__: f for f in houses.HOUSES + more.MORE_HOUSES + civic.CIVIC + more.MORE_CIVIC + [shops.row_a, shops.row_b, shops.row_c, shops.row_d]}


def to_grid(template, name):
    """The design kit's structure data as a builder Grid, for validation, preview and export."""
    g = Grid(name)
    pal = [(e['Name'], tuple(sorted(e.get('Properties', {}).items()))) for e in template['palette']]
    for e in template['blocks']:
        p = tuple(int(v) for v in e['pos'])
        g.cells[p] = pal[int(e['state'])]
        if 'nbt' in e:
            g.bent[p] = e['nbt']
    g.ents = [(*[float(v) for v in e['pos']], e['nbt']) for e in template['entities']]
    return g


def main():
    ap = argparse.ArgumentParser(description=__doc__)
    ap.add_argument('names', nargs='*', help='building names, or "all"')
    ap.add_argument('--cond', default='looted', choices=['looted', 'boarded', 'burnt', 'overgrown'])
    ap.add_argument('--seed', type=int, default=1)
    ap.add_argument('--out', default=str(ROOT / 'output' / 'town'))
    ap.add_argument('--no-preview', action='store_true')
    a = ap.parse_args()
    if not a.names:
        sys.exit(', '.join(ALL))
    reg, out = export_nbt.Registry(), Path(a.out)
    for name in (ALL if a.names == ['all'] else a.names):
        if name not in ALL:
            sys.exit(f'no building called {name}; run without arguments for the list')
        for seed in range(a.seed, a.seed + 400, 7):     # first seed where every crate and room can be reached
            design = ALL[name](cond=a.cond, seed=seed)
            if townkit.check(design):
                break
        else:
            sys.exit(f'{name}: no seed passes the reachability check')
        g = to_grid(design.template(), f'{name}_{a.cond}_{seed}')
        print('wrote', export_nbt.export(g, out, reg))
        if not a.no_preview:
            print('wrote', preview.sheet([(g.name, g)], out / f'{g.name}.png'))


if __name__ == '__main__':
    main()
