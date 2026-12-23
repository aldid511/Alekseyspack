"""Checks a batch of designs and draws one sheet. Usage: python check.py file.py [file.py ...] [--plot 26x26] [--crates 2-5] [--sheet out.png]
Every function in a file that takes cond and seed is a design. Each must work in all four conditions with one of 6 seeds."""
import argparse, ast, contextlib, importlib.util, inspect, io, sys
from pathlib import Path
HERE = Path(__file__).resolve().parent
sys.path[:0] = [str(HERE.parent), str(HERE.parent / 'builds'), str(HERE), str(HERE / 'city'), str(HERE / 'town')]
import export_nbt, preview
import townkit
from town import to_grid
from towers import CONDS


def designs(path):
    for node in ast.walk(ast.parse(path.read_text(encoding='utf-8'))):      # a design only draws; nothing else belongs in it
        names = [a.name for a in node.names] if isinstance(node, ast.Import) else [node.module] if isinstance(node, ast.ImportFrom) else []
        if set(names) - {'ruin', 'towers', 'math'}: sys.exit(f'{path.name} imports {", ".join(map(str, names))}: a design may only use the kit')
        if isinstance(node, ast.Name) and node.id in ('open', 'exec', 'eval', 'compile', '__import__', 'os', 'sys', 'getattr', 'globals', '__builtins__') or isinstance(node, ast.Attribute) and node.attr.startswith('__'):
            sys.exit(f'{path.name} line {node.lineno}: a design may not touch files or the system')
    spec = importlib.util.spec_from_file_location(path.stem, path); m = importlib.util.module_from_spec(spec); spec.loader.exec_module(m)
    return [(n, f) for n, f in vars(m).items() if inspect.isfunction(f) and f.__module__ == path.stem and list(inspect.signature(f).parameters)[:2] == ['cond', 'seed']]


def problems(g, reg, plot, crates, cond):
    out, said = reg.validate(g), io.StringIO()
    with contextlib.redirect_stdout(said): ok = townkit.check(g)
    if not ok: out.append(said.getvalue().strip())
    if not getattr(g, 'sound', True): out.append('too many rooms cannot be walked into')
    if plot and (g.W, g.D) != plot: out.append(f'plot is {g.W}x{g.D}')
    n = sum(townkit.nm(b) == 'supply_crate' for b in g.cells.values())
    if not (1 if cond == 'collapsed' else crates[0]) <= n <= crates[1]: out.append(f'{n} crates')
    if not g.rooms: out.append('g.rooms is empty')
    return out


def main():
    ap = argparse.ArgumentParser(description=__doc__)
    ap.add_argument('files', nargs='+', type=Path)
    ap.add_argument('--plot', type=lambda s: tuple(map(int, s.split('x'))))
    ap.add_argument('--crates', type=lambda s: tuple(map(int, s.split('-'))), default=(2, 5))
    ap.add_argument('--sheet', type=Path)
    ap.add_argument('--out', type=Path, help='also write an .nbt per design and condition here')
    a = ap.parse_args()
    reg, failed, items = export_nbt.Registry(), 0, []
    for path in a.files:
        for name, fn in designs(path):
            for cond in CONDS:
                first = None
                for seed in range(1, 7):
                    g = fn(cond=cond, seed=seed); bad = problems(g, reg, a.plot, a.crates, cond)
                    first = first or bad
                    if not bad: break
                failed += bool(bad)
                print(name, cond, f'FAILED: {first}' if bad else f'ok (seed {seed}, {len(g.rooms)} rooms)')
                if a.out and not bad: export_nbt.export(to_grid(g.template(), f'{name}_{cond}'), a.out, reg)
                if cond in ('looted', 'collapsed'): items.append((f'{name} {cond}', to_grid(g.template(), name)))
    if a.sheet: print('drew', preview.sheet(items, a.sheet))
    print('FAILED' if failed or not items else 'PASSED')
    sys.exit(bool(failed or not items))


if __name__ == '__main__':
    main()
