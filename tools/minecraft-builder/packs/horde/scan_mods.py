"""Adds every modded block on this PC to the registry, so structures can use them. Only reads the jars.

py scan_mods.py "C:\\path\\to\\instance\\minecraft\\mods"  ->  mod_blocks.json
"""
import json, sys, zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parent


def states(doc):
    props = {}

    def add(k, v):
        for one in str(v).lower().split('|'):
            props.setdefault(k, set()).add(one)

    for key in doc.get('variants', {}):
        for pair in filter(None, key.split(',')):
            add(*pair.split('=', 1))
    for part in doc.get('multipart', []):
        when = part.get('when', {})
        for cond in when.get('OR', when.get('AND', [when])):
            for k, v in cond.items():
                add(k, v)
    return {k: '|'.join(sorted(v)) for k, v in props.items()}


def scan(mods):
    found = {}
    for jar in sorted(Path(mods).glob('*.jar')):
        try:
            with zipfile.ZipFile(jar) as z:
                for n in z.namelist():
                    p = n.split('/')
                    if len(p) >= 4 and p[0] == 'assets' and p[1] != 'minecraft' and p[2] == 'blockstates' and n.endswith('.json'):
                        name = f'{p[1]}:{"/".join(p[3:])[:-5]}'
                        try:
                            found[name] = states(json.loads(z.read(n).decode('utf-8-sig')))
                        except (ValueError, AttributeError, TypeError):
                            found[name] = {}
        except zipfile.BadZipFile:
            print('skipped (not a zip):', jar.name)
    return found


if __name__ == '__main__':
    if len(sys.argv) != 2 or not Path(sys.argv[1]).is_dir():
        sys.exit(__doc__)
    found = scan(sys.argv[1])
    (ROOT / 'mod_blocks.json').write_text(json.dumps(found, indent=0, sort_keys=True), encoding='utf-8')
    print(f'{len(found)} modded blocks from {len({n.split(":")[0] for n in found})} mods -> mod_blocks.json')
