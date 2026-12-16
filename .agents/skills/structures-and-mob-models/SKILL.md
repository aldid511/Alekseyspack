---
name: structures-and-mob-models
description: >-
  Use this skill when editing or regenerating procedural structures (the 24-floor
  Gravewarden den skyscraper NBT), Lost Cities test-world configs, or procedural
  GeckoLib 3D mob models and animations.
---

# Procedural Structures & Mob Models Runbook

Buildings and custom boss models in **Alekseyspack: Horde** are generated from code — never hand-edited in binary `.nbt` or `.geo.json` files.

## 1. Gravewarden Den Skyscraper (`tools/structures/den_skyscraper.py`)

1. Edit constants (`FLOORS`, `COLS`, stair cores, sleeper bands) or floor builders in `tools/structures/den_skyscraper.py`.
2. Regenerate `saves/GravewardenCity/datapacks/test_world/data/test_world/structure/den_skyscraper.nbt` (and optional floor-plan preview PNGs):
   ```bash
   python3 tools/structures/den_skyscraper.py --preview /tmp/den-preview
   ```
3. In-game test commands inside `GravewardenCity`:
   - `/function test_world:den` — places the skyscraper at `x -16..31, z 16..63`, moves the Gravewarden to the floor 20 arena (`5.5 176 39.5`), and sets assault spawn to the loading dock (`36 72 40`).
   - `/function test_world:den_sleep` — resets sleeper clusters for another run without regenerating the world.
   - `/function test_world:assault` — fresh T5 combat kit restart.

## 2. Procedural GeckoLib Mob Models (`tools/mob-models/`)

1. Edit blocky cuboid geometry and seeded procedural pixel textures in `tools/mob-models/mobs.js` / `lib.js`, and animations in `tools/mob-models/gen_anims.py`.
2. Export GeckoLib assets:
   ```bash
   cd tools/mob-models
   npm install
   mkdir -p exp
   node export.js gravewarden exp
   python3 gen_anims.py exp/gravewarden.animation.json
   ```
3. Copy `exp/gravewarden.geo.json`, `exp/gravewarden.png`, `exp/gravewarden_glowmask.png`, and `exp/gravewarden.animation.json` into `custom-mods/alekseyshordes/src/main/resources/assets/alekseyshordes/{geo,animations,textures}/entity/` and run `./gradlew build` in `custom-mods/alekseyshordes`.

## 3. Refresh Packwiz Index & Preserve Test Worlds

```bash
packwiz refresh
python3 scripts/test-worlds/preserve.py index.toml "saves/HordeTest/"
python3 scripts/test-worlds/preserve.py index.toml "saves/GravewardenCity/"
packwiz refresh
```
