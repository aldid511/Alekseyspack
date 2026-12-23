"""Textured 3D previews of generated structures: shoot(grid.cells, [shot, ...])."""
import json, math, os, subprocess, tempfile
import numpy as np
from PIL import Image
from . import mesh


def orbit(lo, hi, az=35, el=28, zoom=1.45, look=(0, 0, 0), w=1280, h=860, fov=30, **kw):
    """Camera outside the box lo..hi. az 0 looks north from the south side, 90 looks west from the east side."""
    lo, hi = np.array(lo, float), np.array(hi, float)
    c = (lo + hi) / 2 + look - np.array([0, 0.09 * float(np.linalg.norm(hi - lo)), 0])
    r = float(np.linalg.norm(hi - lo)) / 2
    d = r / math.sin(math.radians(fov / 2)) * 0.86 / zoom
    a, e = math.radians(az), math.radians(el)
    eye = c + d * np.array([math.sin(a) * math.cos(e), math.sin(e), math.cos(a) * math.cos(e)])
    return dict(eye=eye.tolist(), target=c.tolist(), radius=r * 1.25, w=w, h=h, fov=fov, **kw)


def inside(eye, target, w=1280, h=860, fov=70, radius=40, **kw):
    return dict(eye=list(eye), target=list(target), radius=radius, w=w, h=h, fov=fov, inside=True, **kw)


def shoot(cells, shots, entities=(), keep=lambda x, y, z: True, ground=None, margin=0):
    """Renders shots (dicts from orbit or inside, each with 'out')."""
    m = mesh.build(cells, entities, keep, ground, margin)
    with tempfile.TemporaryDirectory() as d:
        for k in ('pos', 'uv', 'col', 'nor'):
            m[k].tofile(f'{d}/{k}')
        m['atlas'].save(f'{d}/atlas', 'PNG')
        for s in shots:
            s['out'] = os.path.abspath(s['out'])
        json.dump(shots, open(f'{d}/shots.json', 'w'))
        subprocess.run(['node', os.path.join(os.path.dirname(__file__), 'shoot.js'), d], check=True)
