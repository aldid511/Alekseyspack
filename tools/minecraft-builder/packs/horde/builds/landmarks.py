"""Builds the landmark designs (designs/landmarks). Usage: landmarks.py [name ...]  (no names: list them)."""
import argparse, sys
from pathlib import Path
ROOT = Path(__file__).resolve().parents[1]
sys.path[:0] = [str(ROOT), str(ROOT / 'designs')]
import export_nbt, preview
from landmarks import SITES

ap = argparse.ArgumentParser(description=__doc__)
ap.add_argument('names', nargs='*', help='design names, or "all"')
ap.add_argument('--out', default=str(ROOT / 'output' / 'landmarks'))
ap.add_argument('--no-preview', action='store_true')
a = ap.parse_args()
if not a.names:
    sys.exit('\n'.join(f'{n:20} {s["title"]}' for n, s in SITES.items()))
reg, out, failed = export_nbt.Registry(), Path(a.out), []
for name in (SITES if a.names == ['all'] else a.names):
    if name not in SITES:
        sys.exit(f'no design called {name}; run without arguments for the list')
    try:
        g = SITES[name]['make']()                # already finished: connected and weathered
        print('wrote', export_nbt.export(g, out, reg, name=name))
        if not a.no_preview:
            print('wrote', preview.sheet([(SITES[name]['title'], g)], out / f'{name}.png', a=6))
    except ValueError as e:
        failed.append(name)
        print('FAILED', e)
sys.exit(1 if failed else 0)
