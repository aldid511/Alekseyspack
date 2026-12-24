# minecraft-builder

Python structure builder for Minecraft 1.21.1. It writes `.nbt` structure templates and preview PNGs on your own PC, so a new variation costs no AI tokens.

## Setup (once, inside this folder)

    py -m venv .venv
    .venv\Scripts\python -m pip install -r requirements.txt

## Build

    .venv\Scripts\python vanilla\builds\cottage.py
    .venv\Scripts\python vanilla\builds\cottage.py --seed 5 --variants 6
    .venv\Scripts\python vanilla\builds\shop.py --passes overgrown,burnt
    .venv\Scripts\python vanilla\builds\cottage.py --datapack mypack

Output goes to that pack's `output\`. The preview shows front, back and a cut-open view (flat colours, rough shapes).
`--datapack name` also writes `output\datapack\`: copy it into a world's `datapacks` folder, then `/place structure name:cottage`.
The datapack uses any overworld biome and random spacing; edit the JSON for anything fancier.

## A new pack

Copy `vanilla\` to `packs\<name>\` (delete its `output\` files). Then edit only the copy:
`block_registry.json` (add mod blocks), `preview.py` `OVERRIDES` (their colours), new passes and builders.

## Files in a pack

| File | What it does |
|---|---|
| `grid.py` | the block grid: fill, paste, rotate, connections, `.nbt` writing |
| `shapes.py` | walls, recessed windows, doors, flat and gable roofs, floors, foundations, lettering |
| `weathering.py` | optional passes: `overgrown`, `burnt`, `boarded_up`, `looted`; brushes for rubble, blasts, trees |
| `layout.py` | rotate and snap structures into slots or along a street |
| `export_nbt.py` | checks every block against `block_registry.json`, exports, fills the datapack template; `.schem`/`.mca` hooks |
| `preview.py` | isometric contact sheets |
| `pipeline.py` | the shared command line |

## A builder

A file in `builds\` with `def build(seed): ... return grid` and `pipeline.run(build)`. Copy `cottage.py`.
Build facing south (+z); y = 0 is the ground layer.

## packs\horde

    .venv\Scripts\python packs\horde\builds\horde_cottage.py --variants 4
    .venv\Scripts\python packs\horde\builds\landmarks.py
    .venv\Scripts\python packs\horde\builds\landmarks.py gas_station
    .venv\Scripts\python packs\horde\builds\town.py colonial --cond burnt --seed 3

- `landmarks.py` (26 sites) and `town.py` (30 buildings) run the designs in `designs\`, copied from the repo on 2026-12-23. Run without a name to list them.
- `designs\city\` holds the city buildings (`towers.py` makes most of them from a few adjustable styles). The repo's `tools/structures/gen_city.py` turns them into the mod's templates and city layout.
- Extra passes: `collapsed`, `sleepers`, `stock_house`, `stock_shop`, `stock_clinic`, `stock_police`, `stock_military`, `stock_camp`, `stock_garage`.
- `spots.py`: turns the crates of a finished design into random loot spots (many places, some filled, by walkable floor area). Runs by itself when a template is written.
- `loot.py`: the new loot containers are written as plain supply crates until `RELEASED = True`. Set it once the mod version with them is in the pack.
- `scan_mods.py "<instance>\minecraft\mods"` adds every modded block on your PC to the registry. It only reads the jars.
- `items.py` turns `items.json` into KubeJS item scripts, recipes and placeholder textures (not tested in game). Put real art in `art\`. Items with special behaviour need mod code. Check `balancing.md` before adding recipes.
- The `.nbt` files are templates. The mod's own world generation settings for towns and landmarks are still written by the repo's generators.

## Asking Claude for changes

Name the pack and the file, for example "in packs\horde, add a fire station builder". That keeps the request small.

### Designing with a free AI chat (Gemini or any other)

    .venv\Scripts\python packs\horde\builds\new_design.py
    .venv\Scripts\python packs\horde\builds\new_design.py packs\horde\my-designs\my_shop.py

1. The first command writes `packs\horde\output\new\prompt.txt`. Paste all of it into a new chat. It answers "Ready. What should I build?", then you describe your buildings one after another.
2. Save the code it answers with as `my_shop.py` in `packs\horde\my-designs` (each pack has its own folder; updates never touch it) and run the second command. It ends with PASSED and leaves a preview and `.nbt` files in the same folder.
3. If it fails, paste the last lines back into the chat. If it cannot fix them in two tries, ask Claude.

To see one in the Horde Showcase world, its `.nbt` files go into the mod under `custom-mods/alekseyshordes/src/main/resources/data/alekseyshordes/structure/gemini/`. That folder is Gemini's side of the showcase (west of spawn); everything outside it counts as ours. Put only Gemini-made designs there.

Designs may only use the kit: the check refuses files that import anything else or touch files. Zombies are added later, when the building goes into the mod.

### Designing new structures

1. Try a variation of an existing design first (seed, condition, size, style). It costs almost nothing.
2. Fill in `designs\BRIEF.md` with several buildings at once and give it to one agent with `designs\KIT.md` and `designs\example.py`, nothing else.
3. Opus at medium effort for landmarks and showpieces, Sonnet at high effort for ordinary buildings (Aleksey's choice, 2026-12-23).
4. `designs\check.py` tests the whole batch and draws one sheet. `finish()` in `ruin.py` adds damage, loot and plants.
5. Keep the look of the current downtown, and write the measured tokens here.

| Date | Batch | Model | Tokens per design |
|---|---|---|---|
| 2026-12-23 | 1 bank, reading the whole kit | Sonnet high | 126,000 |
| 2026-12-23 | 1 bank, reading the whole kit | Opus medium | 124,000 |
