# Tech pack quest book

The FTB Quests files in `packs/tech/config/ftbquests/quests/` are generated. Don't edit them by hand
(or in-game) and commit, because the next generate overwrites them.

1. Edit the chapters in `scripts/quests/book.py`, and the quest descriptions in `scripts/quests/text.py` (every quest needs one: a joke plus a hint, not step-by-step instructions; point to the mod's own guide for big builds).
2. Run `python3 scripts/gen-quests.py`.
3. Commit both (quest text lives in `lang/en_us.snbt`), then run `packwiz refresh` in `packs/tech` (the Sync mods action also does this).

Quest ids come from the chapter file name plus the quest key, so text and layout can change freely.
Renaming a key or a chapter file name gives the quest a new id and players lose progress on it.

`--ids <index.json>` checks every item id against a map of known ids and fails on unknown ones.

## Chapters
1. Stranded: Ex Deorum basics, sieve, crucibles, cobble generator
2. Sifting: meshes, ore chunks, diamonds, prosperity shards
3. Crop Sticks: inferium, crop sticks, analyzer, the crop tree up to diamond
4. Create
5. Chickens and Bees (side chapter)
6. Immersive Engineering: steel, power grid, multiblocks
7. Mekanism: 5x ore processing, Powah
8. Storage: backpacks, drawers, pipes, AE2
9. Getting Around: jetpacks, Angel Ring, Building Gadgets, MekaSuit
10. After the Wither: Wither, Dragon, Draconic Evolution, Chaos Guardian
11. Making Worlds: RFTools Dimensions, Extended Crafting, creative power

## Not done yet
- AStages gating (quests only guide for now; items are not locked).
- The recipe that makes the final Creative Energy Cell craftable (planned: Extended Crafting Ultimate table).
- Chicken and bee quests use checkmarks until their item ids are confirmed.

## Layout and art
- `scripts/quests/layout.py` places every quest by hand and sets each chapter's colour, subtitle and section labels.
- `scripts/quests/pixelart.py` draws the chapter banners and labels in a built-in 5x7 pixel font. The generator
  writes them to `packs/tech/kubejs/assets/alekseyspack/textures/quests/`, which KubeJS loads as a resource pack.
- To use your own picture instead, drop a PNG in that folder and add it to the chapter's images in the generator.

## Quest ids

FTB Quests 2101.1.x reads ids with `Long.parseLong(hex, 16)`, so an id starting with 8-F fails to parse and the quest silently gets a random id. Its title and description in `lang/en_us.snbt` then never match, and it shows as "Unnamed" (or the item's name). `gen-quests.py` keeps the top bit clear for this reason.

## Progression gates

`packs/tech/kubejs/server_scripts/progression.js` replaces the crafting recipe of each tier's first machine so it needs the tier before it:
Create (andesite alloy, brass, precision mechanism) -> Immersive Engineering (hammer, engineering blocks) -> Mekanism / Powah (Metallurgic Infuser, Steel Casing, Energizing Orb, Extended Crafting Crafting Core) -> AE2 (Inscriber) -> Draconic (Fusion Crafting Core) -> RFTools Dimensions (Dimension Builder).
If you move a quest, check it still comes after the tier its recipe needs.

## Coins and the shop (QuestShop)

Every quest pays QuestShop coins automatically: a base per chapter (`CHAPTER_COINS` in `scripts/quests/book.py`) times a shape bonus (diamond x3, gear x4, +1 for size 2+). Start quests and the welcome quest pay nothing. Give a quest `coins(n)` in its rewards to set the amount by hand.

Shop shelves live in `packs/tech/kubejs/data/alekseyspack/questshop/` (`shop_categories/*.json`, `shop_entries/*.json`). Only "Survival Basics" is open from the start. The others open via `unlock("<category>")` quest rewards:

| Shelf | Opened by |
|---|---|
| mob_drops | Infinite Rocks (cobblegen) |
| metals | Steel |
| nether | The Nether |
| the_end | The End |
| boss_drops | The Dragon |

Players open the shop with the sidebar button or `/hqs shop`. Mob coin drops are off (`config/questshop-common.toml`).
