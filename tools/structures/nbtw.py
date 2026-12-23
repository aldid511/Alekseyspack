"""Tiny NBT writer (big-endian, gzip) for vanilla structure templates. No dependencies."""
import gzip, struct

class Byte(int): pass
class Short(int): pass
class Int(int): pass
class Long(int): pass
class Float(float): pass
class Double(float): pass
class IntList(list): pass      # TAG_List of TAG_Int
class DoubleList(list): pass   # TAG_List of TAG_Double

def _tag_id(v):
    if isinstance(v, Byte): return 1
    if isinstance(v, Short): return 2
    if isinstance(v, Long): return 4
    if isinstance(v, (Int, bool)) or (isinstance(v, int)): return 3
    if isinstance(v, Float): return 5
    if isinstance(v, (Double, float)): return 6
    if isinstance(v, str): return 8
    if isinstance(v, list): return 9
    if isinstance(v, dict): return 10
    raise TypeError(type(v))

def _payload(out, v):
    t = _tag_id(v)
    if t == 1: out.append(struct.pack('>b', int(v)))
    elif t == 2: out.append(struct.pack('>h', int(v)))
    elif t == 3: out.append(struct.pack('>i', int(v)))
    elif t == 4: out.append(struct.pack('>q', int(v)))
    elif t == 5: out.append(struct.pack('>f', float(v)))
    elif t == 6: out.append(struct.pack('>d', float(v)))
    elif t == 8:
        b = v.encode('utf-8'); out.append(struct.pack('>H', len(b))); out.append(b)
    elif t == 9:
        if isinstance(v, IntList): et = 3
        elif isinstance(v, DoubleList): et = 6
        else: et = _tag_id(v[0]) if v else 0
        out.append(struct.pack('>bi', et, len(v)))
        for e in v:
            if et == 3: out.append(struct.pack('>i', int(e)))
            elif et == 6: out.append(struct.pack('>d', float(e)))
            else: _payload(out, e)
    elif t == 10:
        for k, e in v.items():
            out.append(struct.pack('>b', _tag_id(e)))
            kb = k.encode('utf-8'); out.append(struct.pack('>H', len(kb))); out.append(kb)
            _payload(out, e)
        out.append(b'\x00')

def write(path, root):
    out = [b'\x0a\x00\x00']
    _payload(out, root)
    with open(path, 'wb') as f:
        f.write(gzip.compress(b''.join(out), 9, mtime=0))  # no time stamp: the same build gives the same file
