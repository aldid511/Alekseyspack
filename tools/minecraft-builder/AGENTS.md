# minecraft-builder: rules for coding agents

Your job here is to design buildings for a ruined zombie-apocalypse town (Minecraft 1.21.1) as Python files.

Before designing, read:
1. `packs/horde/designs/KIT.md`: the whole kit and the quality rules. Do not read the kit's source.
2. `packs/horde/designs/city/bank_a.py` and the `colonial` function in `packs/horde/designs/town/houses.py`: the level of detail wanted. Match it. Do not copy their shapes, and do not import from `houses`.

For each building the user asks for:
1. Write one file, `packs/horde/my-designs/<name>.py`, with `def <name>(cond='looted', seed=1)` returning `finish(...)`. Start with `from ruin import *`; only `ruin` and `math` may be imported.
2. Run it from this folder:
   `.venv\Scripts\python packs\horde\builds\new_design.py packs\horde\my-designs\<name>.py`
3. Fix the file until it says PASSED and prints no WARNING. At most 5 runs; then stop and report what is left.
4. Open `packs/horde/output/new/preview.png`. Compare it with the quality rules, improve the weakest points once, and run the check again.

Edit nothing outside `packs/horde/my-designs/`. Do not touch other files there unless asked. Never read or edit `old-gemini/`.
Do one building at a time. End with one line per building: name, passed or failed, remaining warnings.
