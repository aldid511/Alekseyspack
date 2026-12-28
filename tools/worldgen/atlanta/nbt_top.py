"""A building template seen from above: (colours, heights), height -1 where nothing stands."""
import gzip, struct
import numpy as np


def read(path):
    b = gzip.open(path).read(); p = [0]
    def u(c): v = struct.unpack_from('>' + c, b, p[0])[0]; p[0] += struct.calcsize(c); return v
    def text(): n = u('H'); p[0] += n; return b[p[0] - n:p[0]].decode('utf8', 'replace')
    def load(t):
        if t == 8: return text()
        if t == 9: k = u('b'); return [load(k) for _ in range(u('i'))]
        if t == 10:
            d = {}
            while (k := u('b')): n = text(); d[n] = load(k)
            return d
        if t in (7, 11, 12): n = u('i'); p[0] += n * {7: 1, 11: 4, 12: 8}[t]; return None
        return u({1: 'b', 2: 'h', 3: 'i', 4: 'q', 5: 'f', 6: 'd'}[t])
    u('b'); text(); return load(10)


def top(path, colour):
    t = read(path); w, _, d = t['size']; names = [q['Name'] for q in t['palette']]
    skip = [n.split(':')[1] in ('air', 'cave_air', 'structure_void', 'jigsaw', 'light', 'barrier', 'short_grass', 'tall_grass', 'fern') or 'loot_spot' in n for n in names]; col = [colour(n)[:3] for n in names]
    C = np.zeros((d, w, 3), np.uint8); H = np.full((d, w), -1, int)
    for b in t['blocks']:
        (x, y, z), s = b['pos'], b['state']
        if not skip[s] and y > H[z, x]: H[z, x] = y; C[z, x] = col[s]
    return C, H
