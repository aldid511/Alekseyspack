#!/usr/bin/env python3
"""Three sample buildings, each as it is and with smaller props (props.py), to compare in the game.

python3 tools/minecraft-builder/packs/horde/builds/props_sample.py
Writes data/alekseyshordes/structure/sample/{warehouse,house,camp}_{before,after}.nbt. Not placed in any world.
"""
import json, os, subprocess, sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[5]
TOOLS = ROOT / 'tools'
BUILDER = TOOLS / 'minecraft-builder' / 'packs' / 'horde'
OUT = ROOT / 'custom-mods/alekseyshordes/src/main/resources/data/alekseyshordes/structure/sample'

# each building comes from its own generator, in its own process: the generators have modules of the same names
MAKE = {
    'warehouse': f"""
sys.path.insert(0, {str(TOOLS / 'structures')!r})
import gen_city
g = gen_city.draw(gen_city.small_warehouse, 1, 4, 2, dict(cond='looted'))
g.save(PATH)""",
    'house': f"""
sys.path.insert(0, {str(TOOLS / 'structures' / 'town')!r})
import houses
houses.ranch().save(PATH)""",
    'camp': f"""
sys.path.insert(0, {str(TOOLS / 'structures')!r})
import gen_military
gen_military.draw('tent_camp', ()).write(PATH)""",
}
# scrap.swap is what every template writer calls last; the props go in just before it
HOOK = f"""
import os, sys
sys.path.insert(0, {str(BUILDER)!r})
import props, scrap
if os.environ.get('CANVAS'):
    plain = scrap.swap
    def both(palette, blocks, name=''):
        print(name, props.swap(palette, blocks, name), 'blocks swapped')
        plain(palette, blocks, name)
    scrap.swap = both
PATH = sys.argv[1]
"""


def main():
    OUT.mkdir(parents=True, exist_ok=True)
    for name, code in MAKE.items():
        for after in (False, True):
            env = dict(os.environ, CANVAS='1' if after else '', PYTHONHASHSEED='0')
            path = str(OUT / f'{name}_{"after" if after else "before"}.nbt')
            subprocess.run([sys.executable, '-c', HOOK + code, path], check=True, env=env)


if __name__ == '__main__':
    main()
