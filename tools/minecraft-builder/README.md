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
- Extra passes: `collapsed`, `sleepers` (how many; `guards.py` decides where), `stock_house`, `stock_shop`, `stock_clinic`, `stock_police`, `stock_military`, `stock_camp`, `stock_garage`.
- `guards.py`: every loot container gets a sleeping zombie beside it (two for weapons). It runs in `finish()` for every build, moves the design's own sleepers over first and adds more only where none is left. How close they stand per kind of loot is `RINGS`.
- `loot.py`: the new loot containers are written as plain supply crates until `RELEASED = True`. Set it once the mod version with them is in the pack.
- `scan_mods.py "<instance>\minecraft\mods"` adds every modded block on your PC to the registry. It only reads the jars.
- `items.py` turns `items.json` into KubeJS item scripts, recipes and placeholder textures (not tested in game). Put real art in `art\`. Items with special behaviour need mod code. Check `balancing.md` before adding recipes.
- The `.nbt` files are templates. The mod's own world generation settings for towns and landmarks are still written by the repo's generators.

## Asking Claude for changes

Name the pack and the file, for example "in packs\horde, add a fire station builder". That keeps the request small.
