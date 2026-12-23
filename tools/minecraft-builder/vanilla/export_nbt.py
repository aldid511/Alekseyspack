"""Validates every block against block_registry.json, then writes the structure."""
import difflib, json, shutil
from pathlib import Path

HERE = Path(__file__).resolve().parent


class Registry:
    def __init__(self, path=HERE / 'block_registry.json'):
        data = json.loads(Path(path).read_text(encoding='utf-8'))
        self.data_version = data['data_version']
        self.blocks = dict(data['blocks'])
        self.loose = set(data.get('loose_properties', []))      # namespaces whose property lists may be incomplete
        extra = Path(path).with_name('mod_blocks.json')         # written by a pack's scan_mods.py
        if extra.exists():
            for name, props in json.loads(extra.read_text(encoding='utf-8')).items():
                self.blocks.setdefault(name, props)
                self.loose.add(name.split(':')[0])

    def check(self, block):
        name, props = block
        if name not in self.blocks:
            near = difflib.get_close_matches(name, self.blocks, 3)
            return f'unknown block {name}' + (f' (did you mean {", ".join(near)}?)' if near else '')
        known = self.blocks[name]
        if name.split(':')[0] in self.loose:
            return None
        for k, v in props:
            if k not in known:
                return f'{name} has no property {k!r}'
            if v not in known[k].split('|'):
                return f'{name}: {k}={v} is not one of {known[k]}'
        return None

    def validate(self, grid):
        return sorted({e for e in map(self.check, set(grid.cells.values())) if e})


def to_nbt(grid, path):
    return grid.write(str(path))


def to_schem(grid, path):
    raise NotImplementedError('.schem export is not written yet: add it here')


def to_region(grid, path):
    raise NotImplementedError('.mca injection is not written yet: add it here')


EXPORTERS = {'nbt': to_nbt, 'schem': to_schem, 'mca': to_region}


def export(grid, outdir, registry=None, fmt='nbt', name=None):
    """Raises ValueError listing every bad block; writes nothing in that case."""
    bad = (registry or Registry()).validate(grid)
    if bad:
        raise ValueError(f'{grid.name}: ' + '; '.join(bad))
    path = Path(outdir) / f'{name or grid.name}.{fmt}'
    path.parent.mkdir(parents=True, exist_ok=True)
    EXPORTERS[fmt](grid, path)
    return path


def datapack(files, outdir, namespace='builder', spacing=24, separation=10):
    """files: exported .nbt paths. Copies datapack_template and adds pool, structure and set files for each."""
    out, tpl = Path(outdir), HERE / 'datapack_template'
    out.mkdir(parents=True, exist_ok=True)
    shutil.copy(tpl / 'pack.mcmeta', out / 'pack.mcmeta')
    data = out / 'data' / namespace
    skeleton = tpl / 'data' / '__NAMESPACE__'
    for i, f in enumerate(files):
        name = Path(f).stem
        (data / 'structure').mkdir(parents=True, exist_ok=True)
        shutil.copy(f, data / 'structure' / f'{name}.nbt')
        for t in (skeleton / 'worldgen').rglob('__NAME__.json'):
            text = t.read_text(encoding='utf-8')
            for k, v in (('__NAMESPACE__', namespace), ('__NAME__', name), ('__SPACING__', spacing), ('__SEPARATION__', separation), ('__SALT__', 1000003 + i * 7919)):
                text = text.replace(k, str(v))
            dest = data / t.relative_to(skeleton).parent / f'{name}.json'
            dest.parent.mkdir(parents=True, exist_ok=True)
            dest.write_text(text, encoding='utf-8')
    return out
