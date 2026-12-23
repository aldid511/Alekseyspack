"""The command line every builder shares. A builder file is one function plus `run(build)`."""
import argparse, sys
from pathlib import Path

import export_nbt, preview, weathering

HERE = Path(__file__).resolve().parent


def run(build, passes=(), registry=None):
    """build(seed) -> Grid."""
    ap = argparse.ArgumentParser(description=(build.__doc__ or '').strip())
    ap.add_argument('--seed', type=int, default=1, help='first seed')
    ap.add_argument('--variants', type=int, default=1, help='how many, one seed each')
    ap.add_argument('--passes', default=','.join(passes), help=f'comma list of: {", ".join(weathering.PASSES)} (empty for none)')
    ap.add_argument('--out', default=str(HERE / 'output'))
    ap.add_argument('--datapack', metavar='NAMESPACE', help='also write a ready datapack to <out>/datapack')
    ap.add_argument('--no-preview', action='store_true')
    a = ap.parse_args()
    reg = registry or export_nbt.Registry()
    wanted = [p for p in a.passes.split(',') if p]
    out, items, files = Path(a.out), [], []
    for seed in range(a.seed, a.seed + a.variants):
        g = build(seed)
        weathering.apply(g, wanted, seed)
        g.finish(headroom=0)
        name = g.name if a.variants == 1 and a.seed == 1 else f'{g.name}_{seed}'
        try:
            files.append(export_nbt.export(g, out, reg, name=name))
        except ValueError as e:
            sys.exit(f'not exported: {e}')
        lo, hi = g.bounds()
        size = 'x'.join(str(hi[i] - lo[i] + 1) for i in range(3))
        print(f'wrote {files[-1]}  ({size})')
        items.append((f'{name}  {size}  {" ".join(wanted)}', g))
    if not a.no_preview:
        first = files[0].stem
        print(f'wrote {preview.sheet(items, out / f"{first}.png")}')
    if a.datapack:
        print(f'wrote {export_nbt.datapack(files, out / "datapack", a.datapack)}')
