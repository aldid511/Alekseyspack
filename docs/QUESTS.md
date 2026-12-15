# Tech pack quest book

The FTB Quests files in `packs/tech/config/ftbquests/quests/` are generated. Don't edit them by hand
(or in-game) and commit, because the next generate overwrites them.

1. Edit the chapters in `scripts/quests/book.py`.
2. Run `python3 scripts/gen-quests.py`.
3. Commit both, then run `packwiz refresh` in `packs/tech` (the Sync mods action also does this).

Quest ids come from the chapter file name plus the quest key, so text and layout can change freely.
Renaming a key or a chapter file name gives the quest a new id and players lose progress on it.

`--ids <index.json>` checks every item id against a map of known ids and fails on unknown ones.

## Chapters
1. Island Life: Ex Deorum basics, sieve, crucibles, cobble generator
2. Ores from Dust: meshes, ore chunks, diamonds, prosperity shards
3. Mystical Breeding: inferium, crop sticks, analyzer, the crop tree up to diamond
4. Create: First Machines
5. Chickens and Bees (side chapter)
6. Immersive Engineering: steel, power grid, multiblocks
7. Mekanism and Power: 5x ore processing, Powah
8. Storage and Logistics: backpacks, drawers, pipes, AE2
9. Flight and Building: jetpacks, Angel Ring, Building Gadgets, MekaSuit
10. Beyond the Wither: Wither, Dragon, Draconic Evolution, Chaos Guardian
11. New Worlds: RFTools Dimensions, Extended Crafting, creative power

## Not done yet
- AStages gating (quests only guide for now; items are not locked).
- The recipe that makes the final Creative Energy Cell craftable (planned: Extended Crafting Ultimate table).
- Chicken and bee quests use checkmarks until their item ids are confirmed.

## Layout and art
- `scripts/quests/layout.py` places every quest by hand and sets each chapter's colour, subtitle and section labels.
- `scripts/quests/pixelart.py` draws the chapter banners and labels in a built-in 5x7 pixel font. The generator
  writes them to `packs/tech/kubejs/assets/alekseyspack/textures/quests/`, which KubeJS loads as a resource pack.
- To use your own picture instead, drop a PNG in that folder and add it to the chapter's images in the generator.
