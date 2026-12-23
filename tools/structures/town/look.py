"""Preview pictures: python3 look.py <module>:<function>[:cond[:seed]] ... -o out.png"""
import importlib, os, sys, tempfile
sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), '..'))
import mcrender as M


def views(g, name, tmp, cut=(5, None), size=(640, 500), extra=()):
    s = M.Scene(g.cells)
    jobs = [(s, f'{tmp}/{name}_a.png', dict(az=30, el=28, w=size[0], h=size[1])), (s, f'{tmp}/{name}_b.png', dict(az=205, el=35, w=size[0], h=size[1]))]
    for i, c in enumerate(cut):
        if c: jobs.append((M.Scene(g.cells, keep=lambda x, y, z, c=c: y < c), f'{tmp}/{name}_c{i}.png', dict(az=20, el=58, w=size[0], h=size[1])))
    return jobs


if __name__ == '__main__':
    out = sys.argv[sys.argv.index('-o') + 1] if '-o' in sys.argv else '/tmp/look.png'
    cut = [int(c) for c in sys.argv[sys.argv.index('-c') + 1].split(',')] if '-c' in sys.argv else [5]
    tmp, jobs = tempfile.mkdtemp(), []
    for i, a in enumerate(x for x in sys.argv[1:] if ':' in x):
        mod, fn, *r = a.split(':')
        g = getattr(importlib.import_module(mod), fn)(*(r[:1] or []), **({'seed': int(r[1])} if len(r) > 1 else {}))
        jobs += views(g, f'v{i}', tmp, cut)
    M.shoot(jobs)
    M.sheet([j[1] for j in jobs], out, cols=2 + len(cut))
