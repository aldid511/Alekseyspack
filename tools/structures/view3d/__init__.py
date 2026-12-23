"""Textured 3D previews of generated structures: shoot(grid.cells, [shot, ...])."""
import json, math, os, subprocess, tempfile
import numpy as np
from PIL import Image
from . import mesh


def orbit(lo, hi, az=35, el=28, zoom=1.0, look=(0, 0, 0), w=1280, h=860, fov=30, **kw):
    """Camera outside the box lo..hi, as close as it can be with the whole box in frame (zoom 1).
    az 0 looks north from the south side, 90 looks west from the east side."""
    lo, hi = np.array(lo, float), np.array(hi, float)
    c = (lo + hi) / 2 + look
    a, e = math.radians(az), math.radians(el)
    f = np.array([math.sin(a) * math.cos(e), math.sin(e), math.cos(a) * math.cos(e)])
    right = np.array([math.cos(a), 0, -math.sin(a)]); up = np.cross(f, right)
    corners = np.array([[(lo, hi)[i][0], (lo, hi)[j][1], (lo, hi)[k][2]] for i in (0, 1) for j in (0, 1) for k in (0, 1)])
    ty = math.tan(math.radians(fov / 2)); tx = ty * w / h
    for _ in range(12):  # centre the box in the frame, then back off until it fits
        q = corners - c
        d = max(max(abs(v @ right) / tx, abs(v @ up) / ty) + v @ f for v in q) * 1.02
        s = [((v @ right) / (d - v @ f), (v @ up) / (d - v @ f)) for v in q]
        c = c + right * d * (max(x for x, _ in s) + min(x for x, _ in s)) / 2 + up * d * (max(y for _, y in s) + min(y for _, y in s)) / 2
    r = float(np.linalg.norm(hi - lo)) / 2
    return dict(eye=(c + f * d / zoom).tolist(), target=c.tolist(), radius=r * 1.25, w=w, h=h, fov=fov, **kw)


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
