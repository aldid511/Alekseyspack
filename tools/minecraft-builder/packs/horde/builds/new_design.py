"""Tests your own designs and builds them. Usage: new_design.py                  writes output/new/prompt.txt to paste into an AI chat
       new_design.py my_shop.py       tests the file and writes .nbt files and preview.png to output/new"""
import subprocess, sys
from pathlib import Path
ROOT = Path(__file__).resolve().parents[1]
D, OUT = ROOT / 'designs', ROOT / 'output' / 'new'

PROMPT = """You design buildings for a ruined zombie-apocalypse city in Minecraft 1.21.1, as Python code for the kit described below.

MY IDEA: <write your building here, for example: a two-storey fire station with a hose tower and room for two engines>

Answer with one Python code block and nothing else: a complete file with one function `def <name>(cond='looted', seed=1)` that returns `finish(...)`.
Start with `from ruin import *` and import nothing else. Use only the functions in the reference, with exactly these arguments. Do not invent any.
If I paste an error message back, answer with the whole corrected file.

===== REFERENCE =====

{kit}
===== EXAMPLE: A COMPLETE, WORKING FILE =====

```python
{example}```
"""


def main():
    OUT.mkdir(parents=True, exist_ok=True)
    if len(sys.argv) < 2:
        read = lambda n: (D / n).read_text(encoding='utf-8')
        (OUT / 'prompt.txt').write_text(PROMPT.format(kit=read('KIT.md'), example=read('example.py')), encoding='utf-8')
        print('wrote', OUT / 'prompt.txt')
        return
    sys.exit(subprocess.call([sys.executable, str(D / 'check.py'), *sys.argv[1:], '--out', str(OUT), '--sheet', str(OUT / 'preview.png')]))


if __name__ == '__main__':
    main()
