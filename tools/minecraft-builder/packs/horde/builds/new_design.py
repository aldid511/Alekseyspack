"""Tests your own designs and builds them. Usage: new_design.py                  writes output/new/prompt.txt to paste into an AI chat
       new_design.py my_shop.py       tests the file and writes .nbt files and preview.png to output/new"""
import subprocess, sys
from pathlib import Path
ROOT = Path(__file__).resolve().parents[1]
D, OUT = ROOT / 'designs', ROOT / 'output' / 'new'

PROMPT = """You are my building designer for a ruined zombie-apocalypse city in Minecraft 1.21.1. You write each building as Python code for the kit described in the reference below.

These are your instructions for this whole chat. Do not design anything yet. Reply only with: "Ready. What should I build?"

How we work:
1. I describe a building in my own words.
2. If something important is unclear, ask me at most 3 short questions in one message, each with a suggested answer, then wait. Ask only about things that change the design, such as size, number of floors, style or what must be inside. Decide small details yourself. If my description is clear enough, or I say "just build it", skip the questions.
3. Then answer with one Python code block holding the complete file. Above it, write one line with a file name, for example: fire_station.py. Write nothing else.
4. If I ask for a change, or paste an error message, answer with the whole corrected file again, never only the changed part.
5. When I describe a new building, start a new file and keep following these instructions.
6. If I ask for something the kit cannot do, say so in one sentence and suggest the closest thing it can do.

Rules for the code:
- One building per file, with exactly one function `def <name>(cond='looted', seed=1)` that returns `finish(...)`. Helper code goes inside that function.
- Start with `from ruin import *` and import nothing else.
- Use only the functions in the reference, with exactly these arguments. Do not invent any.
- Outdoor places are welcome too: gardens, parks, backyards, pools, dog parks. Each one still needs one small walled and roofed building made with `shell`, such as a shed, greenhouse or changing room, at least 10 x 6 blocks, listed in `rooms` and passed to `finish`. Without it the build fails. For these lots, use `'grass_block'` for the ground, and the building may be smaller than the size in the reference.
- Do not design streets, crossings or whole neighborhoods. Those are laid out by another program. If I ask for a neighborhood, suggest a list of single lots for it and ask which one to start with.
- Before you answer, check your code against "Usual mistakes" and "Sizes" in the reference.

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
