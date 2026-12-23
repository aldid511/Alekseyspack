"""Checks a batch of designs and draws one sheet. Usage: python check.py file.py [file.py ...] [--plot 26x26] [--crates 2-5] [--sheet out.png]
Every function in a file that takes cond and seed is a design. Each must work in all four conditions with one of 6 seeds.
A broken file is reported by name and the others are still checked."""
import argparse, ast, contextlib, importlib.util, inspect, io, re, sys, traceback
from pathlib import Path
HERE = Path(__file__).resolve().parent
sys.path[:0] = [str(HERE.parent), str(HERE.parent / 'builds'), str(HERE), str(HERE / 'city'), str(HERE / 'town')]
import export_nbt, preview
import townkit
from town import to_grid
from towers import CONDS


class Broken(Exception):
    pass


LINES, SOURCE = {}, [None]          # block -> line of the design file that first placed it
_set = townkit.Grid.set


def _tracked_set(self, x, y, z, b, role=None, nbt=None):
    block = townkit.B(b) if isinstance(b, str) else b
    if block not in LINES:
        f = sys._getframe(1)
        while f and f.f_code.co_filename != SOURCE[0]: f = f.f_back
        if f: LINES[block] = f.f_lineno
    _set(self, x, y, z, b, role, nbt)


townkit.Grid.set = _tracked_set


def designs(path):
    try:
        source = path.read_text(encoding='utf-8-sig')
        tree = ast.parse(source)
    except SyntaxError as e:
        cut = (e.lineno or 0) >= len(source.rstrip().splitlines()) - 1
        raise Broken(f'line {e.lineno}: {e.msg}: {(e.text or "").strip()}' + ('  (the file ends here, so the answer was probably cut off)' if cut else ''))
    except (OSError, UnicodeError) as e:
        raise Broken(str(e))
    for node in ast.walk(tree):      # a design only draws; nothing else belongs in it
        names = [a.name for a in node.names] if isinstance(node, ast.Import) else [node.module] if isinstance(node, ast.ImportFrom) else []
        if set(names) - {'ruin', 'towers', 'math'}: raise Broken(f'line {node.lineno}: imports {", ".join(map(str, names))}; a design may only use the kit')
        if isinstance(node, ast.Name) and node.id in ('open', 'exec', 'eval', 'compile', '__import__', 'os', 'sys', 'getattr', 'globals', '__builtins__') and isinstance(node.ctx, ast.Load) \
                or isinstance(node, ast.Attribute) and node.attr.startswith('__'):
            raise Broken(f'line {node.lineno}: a design may not touch files or the system')
    SOURCE[0] = str(path)
    spec = importlib.util.spec_from_file_location(path.stem, path); m = importlib.util.module_from_spec(spec)
    try:
        exec(compile(tree, str(path), 'exec'), m.__dict__)
    except Exception as e:
        raise Broken(explain(e, path))
    found = [(n, f) for n, f in vars(m).items() if inspect.isfunction(f) and f.__module__ == path.stem and list(inspect.signature(f).parameters)[:2] == ['cond', 'seed']]
    if not found: raise Broken("no design found: it needs a function like def name(cond='looted', seed=1)")
    return found


def explain(e, path):
    """The design file's line that led to an error, in words an AI chat can act on."""
    lines = [f for f in traceback.extract_tb(e.__traceback__) if f.filename == str(path)]
    where = f'line {lines[-1].lineno}: `{lines[-1].line}`: ' if lines else ''
    return f'{where}{type(e).__name__}: {e}'


def readable(said):
    out = []
    for part in said.split("'"):
        room = re.match(r'room \((.*)\) only (\d+)/(\d+) reachable', part)
        if room: out.append(f'room (x0, y, z0, x1, z1) = ({room[1]}) cannot be walked into ({room[2]} of {room[3]} cells): add a 2-high doorway, or stairs with protect()')
        elif part.startswith('crate '): out.append(f'the {part} cannot be reached: open a way into its room')
    return out or ([said] if said else [])


def problems(g, reg, plot, crates, cond):
    out, said = [], io.StringIO()
    for block in set(g.cells.values()):
        error = reg.check(block)
        if error: out.append((f'line {LINES[block]}: ' if block in LINES else '') + error)
    out.sort()
    with contextlib.redirect_stdout(said): ok = townkit.check(g)
    if not ok:
        text = said.getvalue().strip()
        out += readable(text[text.find('['):text.rfind(']') + 1] if '[' in text else text) or [text]
    if not getattr(g, 'sound', True): out.append('too many rooms cannot be walked into')
    if plot and (g.W, g.D) != plot: out.append(f'plot is {g.W}x{g.D}')
    n = sum(townkit.nm(b) == 'supply_crate' for b in g.cells.values())
    if not (1 if cond == 'collapsed' else crates[0]) <= n <= crates[1]: out.append(f'{n} crates, needs {crates[0]} to {crates[1]}')
    return out


def check_design(name, fn, path, a, reg, items):
    """Returns {problem: [conditions]}."""
    wrong = {}
    for cond in CONDS:
        first = None
        for seed in range(1, 7):
            LINES.clear()
            try:
                g = fn(cond=cond, seed=seed)
                bad = problems(g, reg, a.plot, a.crates, cond)
            except Exception as e:
                g, bad = None, [explain(e, path)]
            first = first or bad
            if not bad or g is None: break
        print(name, cond, f'FAILED: {"; ".join(first)}' if bad else f'ok (seed {seed}, {len(g.rooms)} rooms)')
        for p in (first if bad else []): wrong.setdefault(p, []).append(cond)
        if g is None: continue
        try:
            if a.out and not bad: export_nbt.export(to_grid(g.template(), f'{name}_{cond}'), a.out, reg)
            if cond in ('looted', 'collapsed'): items.append((f'{name} {cond}' + ('  FAILED' if bad else ''), to_grid(g.template(), name)))
        except Exception as e:
            wrong.setdefault(explain(e, path), []).append(cond)
    return wrong


def main():
    ap = argparse.ArgumentParser(description=__doc__)
    ap.add_argument('files', nargs='+', type=Path)
    ap.add_argument('--plot', type=lambda s: tuple(map(int, s.split('x'))))
    ap.add_argument('--crates', type=lambda s: tuple(map(int, s.split('-'))), default=(2, 5))
    ap.add_argument('--sheet', type=Path)
    ap.add_argument('--out', type=Path, help='also write an .nbt per design and condition here')
    a = ap.parse_args()
    reg, passed, failed, items, seen = export_nbt.Registry(), [], {}, [], {}
    for path in a.files:
        path = path.resolve()
        try:
            found = designs(path)
        except Broken as e:
            print(f'{path.name} BROKEN: {e}')
            failed[path.name] = [str(e)]
            continue
        for name, fn in found:
            if name in seen: print(f'note: {name} is in both {seen[name]} and {path.name}; the later one wins')
            seen[name] = path.name
            wrong = check_design(name, fn, path, a, reg, items)
            if wrong: failed.setdefault(path.name, []).extend(f'{name} ({", ".join(c)}): {p}' for p, c in wrong.items())
            else: passed.append(name)
    if a.sheet and items:
        try: print('drew', preview.sheet(items, a.sheet))
        except Exception as e: print(f'could not draw the preview: {e}')
    print(f'\npassed ({len(passed)}): {", ".join(passed) or "none"}')
    for file, lines in failed.items():
        print(f'\n--- paste into Gemini for {file} ---\nYour file {file} failed. Fix these and send the whole file again:')
        for line in lines: print('-', line)
    print('\nFAILED' if failed or not passed else '\nPASSED')
    sys.exit(bool(failed or not passed))


if __name__ == '__main__':
    main()
