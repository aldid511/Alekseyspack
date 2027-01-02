# AGENTS.md — Alekseyspack: Horde

Canonical engineering & orchestration guide for AI coding agents (Antigravity, Orchestrator, `/swarm`, subagents, and Claude Code via `CLAUDE.md`).

> **Balance:** read [`balancing.md`](balancing.md) before touching any recipe, loot, mob stat, block HP, armor, gun, turret or medicine number. It says what a player should have at each tier (H0-H5, endless); the pack is balanced to it, not the other way round.

## 1. Stack & Pinned Versions
- **Minecraft:** `1.21.1` (do **not** migrate to `26.x`; core Horde mods — TaCZ & TaCZ Turrets, Create, Immersive Engineering, Electrodynamics/Ballistix, Mekanism, EnhancedAI — are anchored on `1.21.1` NeoForge).
- **Mod Loader:** NeoForge `21.1.268` (pinned in `pack.toml` and `custom-mods/alekseyshordes/gradle.properties`).
- **Java / Build:** Java `21`, Gradle `8.14.3`, `net.neoforged.moddev` `2.0.150`, GeckoLib `4.9.6`.
- **Pack Manager:** `packwiz` (`pack.toml` and `index.toml` live at the **repository root**).
- **Sibling Repo:** The Skyblock progression & Prestige modpack lives separately in [`aldid511/Alekseyspack-Tech`](https://github.com/aldid511/Alekseyspack-Tech).

## 2. Architecture of `custom-mods/alekseyshordes` (`dev.aleksey.hordes`)
- **`swarm/` + `mixin/MobMixin.java`:** Group AI (`Swarm.onLevelTick` twice/sec) throttling 300+ mobs under 16 ms/tick. Ranks mobs into `FRONT` (48 nearest in sight), `PACK` (steered crowd / budgeted routes), `SIEGE` (shared wall breach plan), `SEARCH` (last-known spot out of sight, 20 s lose-track), and `IDLE`. See [`docs/SWARM.md`](docs/SWARM.md).
- **`breach/`:** Custom block HP (`BlockHealth`, `BlockDamage`), budgeted breach A* (`BreachPathfinder`, `RouteCache`), and `BreachGoal`.
- **`sleep/` (`Sleepers`, `DenRoamGoal`, `DenCombat`):** Skyscraper den zombie lifecycle (`ASLEEP` → `WAKING` → `ROAMING` / `SHUFFLING` → `HUNTING` ↔ `DORMANT`, capped at 40 active mobs). `Sleepers.isInactive` keeps non-hunting den mobs out of `Swarm`; `Sleepers.spot` hands spotted players to `SwarmMob.ah$setSeen`, and `Swarm.loseTrack` calls `Sleepers.lostTrack` to return lost hunters to corner-lurking (`ROAMING`).
- **`mob/` (`BlightedZombie` + `BlightedKind`: GeckoLib walker/runner/brute zombies with telegraphed attacks and den sleep-pose animations; `GravewardenEntity`, `CementPalletEntity`, `ArenaBounds`):** Animated GeckoLib skyscraper boss (weak-point TaCZ bullet hits, pallet throws, dust fog, charge, wall-unstuck smash, 40% HP rage scream that tags den mobs `den_alert`).
- **`atlanta/`:** the fixed Atlanta map as a world type (`alekseyshordes:atlanta`): `AtlantaMap` (the one source for where everything is: land, roads, fields, and `data` with cities, towns, starts, army places and so on), `AtlantaGenerator` (vanilla's caves and ores under our land), `RoadPainter`, `FieldPainter`, `Woods` (extra trees), `TilledSoil` (farmland that stays tilled), `Wrecks` (always leaves a lane free), `RoadTest` (`/hordemap drive`). `AtlantaPlaces` starts every building as a real structure (zones are `atlanta/<zone>`, landmarks and army places keep their own ids), `StreetPainter` and `StreetProps` make the streets. It is the default world type; land made by chance is `alekseyshordes:random_land`, which most CI tests use.
- **`hotzone/`:** the real hot zones. `HotZone` is one zone's numbers (size, zombies left, growth, healing, cleared), `HotZones` saves them and makes the ones in the config from the map, `HotZoneFight` puts their zombies in the world, `HotZoneView` tells each player's game what to show (`client/hotzone/HotZoneFx` draws it). `HotZoneClearedEvent` opens the portal: `hotzone/arena/` has the portal (`Portals`), the hall behind it (`ArenaRoom`, dimension `alekseyshordes:arena`, one hall per zone at x = (id + 1) * 512), who is inside and how the fight stands (`Arenas`) and the miniboss (`OutriderEntity`). Commands: `/hordezone`; `/hotzone` is only the look.
- **`survival/BodyHooks`:** what this mod tells the Survival mod (light, armor and zombie tiers, the nearest horde).
- **`melee/`:** our own swings, no library: `client/SwingClient` (attack button), `Swings` (server), `Reach` (who is hit), `Melee` (damage by part, tier, from behind), `Stun`, `client/SwingAnim` (poses). Check with `/hordemelee`.
- **`defense/` + `repair/` + `hud/` + `kit/`:** Home Block & Refractory tiers R1–R7, defense HUD panel, repair kits, and T1–T5 combat dev kits (`/hordekit`).

- **`custom-mods/alekseyssurvival/` (`dev.aleksey.survival`):** the player's body: hearts, clothes, backpacks and the inventory (`gear/`, `inv/`, `client/GearScreen`), seven parts, bleeding, medicine (`med/Med` is the table), stress, infection, knocked down, passing out; bodies, dropped clothes and debris piles (`world/`). Knows nothing about Hordes; Hordes depends on it and its Gradle build builds both jars. Numbers: `SurvivalConfig`. Check with `/survival selftest` (the smoke test runs it). Medicine recipes: `scripts/gen-med-recipes.py`.
- **`custom-mods/commandmenu/`:** separate standalone mod, the in-game command GUI (`/menu`, F6). The pack's tabs are `config/commandmenu/*.json`; **add every new test or admin command there**, or in the `commandmenu.json` of the mod it belongs to, with a codeword and description. Format: its `README.md`.

## 3. Generated Files — NEVER Edit by Hand

| Generated Output (DO NOT HAND-EDIT) | Source of Truth to Edit | Regenerate Command |
|---|---|---|
| `saves/GravewardenCity/datapacks/test_world/data/test_world/structure/den_skyscraper.nbt` | `tools/structures/den_skyscraper.py` | `python3 tools/structures/den_skyscraper.py` |
| `custom-mods/alekseyshordes/src/main/resources/assets/alekseyshordes/{geo,animations,textures}/entity/{gravewarden,blighted_*}*` | `tools/mob-models/{mobs.js,lib.js,gen_anims.py,gen_blighted.py,export.js}` | See [`tools/mob-models/README.md`](tools/mob-models/README.md) |
| `custom-mods/alekseyshordes/src/main/resources/assets/alekseyshordes/textures/block/*.png` | `scripts/gen-placeholder-textures.py` | `python3 scripts/gen-placeholder-textures.py` |
| `custom-mods/alekseyshordes/.../data/alekseyshordes/structure/town/**`, `worldgen/template_pool/town/**`, `worldgen/structure/town_*`, structure sets `towns` and `homesteads` | `tools/structures/town/*.py` | `python3 tools/structures/town/gen_town.py` |
| `config/ftbquests/quests/**` | `tools/quests/gen_quests.py` | `python3 tools/quests/gen_quests.py` |
| `custom-mods/alekseyshordes/src/main/resources/data/test_world/function/fort2_*.mcfunction` | `tools/structures/fort2.py` (its `TIERS` follow `balancing.md`) | `python3 tools/structures/fort2.py` |
| `custom-mods/alekseyshordes/src/main/resources/data/test_world/function/{tests.mcfunction,test/**}`, `scripts/ci/testlab.json` | `tools/structures/testlab.py` (uses `fort2.py` loadouts) | `python3 tools/structures/testlab.py` |
| `kubejs/server_scripts/balance.js`; `custom-mods/alekseyshordes/.../recipe/{*_repair_kit,refractory_*,field_hospital and the armor pieces}.json` (not `gun_repair_kit`) | `scripts/gen-balance-recipes.py` (prices and gates follow `balancing.md`) | `python3 scripts/gen-balance-recipes.py` |
| `custom-mods/alekseyshordes/.../recipe/*` for medicine | `scripts/gen-med-recipes.py` | `python3 scripts/gen-med-recipes.py` |
| Rusted ruin blocks: their block states, `loot_table/blocks/`, block tags and names | `scripts/gen-scrap-blocks.py` | `python3 scripts/gen-scrap-blocks.py` |
| `custom-mods/alekseyshordes/.../structure/city/*.nbt`, `worldgen/template_pool/city/**`, `worldgen/structure/city.json`, `worldgen/structure_set/cities.json` | `tools/minecraft-builder/packs/horde/designs/city/*.py` (designs), `tools/structures/gen_city.py` (pools, zones) | `python3 tools/structures/gen_city.py` |
| `custom-mods/alekseyshordes/.../structure/military/*.nbt`, `worldgen/template_pool/military/**`, `worldgen/structure/military/**` | `tools/minecraft-builder/packs/horde/designs/military/*.py` | `python3 tools/structures/gen_military.py` |
| Shape of the overworld (sea, flatness, rivers), vanilla village spacing, surface lava lakes: `data/minecraft/worldgen/{density_function/overworld,structure_set/villages,placed_feature}`, `data/alekseyshordes/worldgen/density_function/**` | `tools/worldgen/gen_terrain.py`; level ground under cities: `landmark/CityGround.java` | `python3 tools/worldgen/gen_terrain.py`, then look at the "World map" workflow (`scripts/worldmap`) |
| The Atlanta map `data/alekseyshordes/atlanta/{map.json,places.json,land.bin.gz}` | positions: `tools/worldgen/atlanta/picture.py`; which building stands where, streets: `layout.py` next to it; land and road heights: `tools/worldgen/atlanta/gen_atlanta.py`; its caves and world preset: `gen_terrain.py` | `python3 tools/worldgen/atlanta/gen_atlanta.py`, then `python3 scripts/ci/check_roads.py` and `check_places.py` |
| The paper map `assets/alekseyshordes/textures/gui/atlanta_map.png` | `tools/worldgen/atlanta/gen_paper.py` (reads the map data above) | `python3 tools/worldgen/atlanta/gen_paper.py` (`gen_atlanta.py` runs it too) |
| Loot containers, which building is which place, clothes by place: `models/block/loot/**`, `textures/block/loot/**`, their block states and item models, `supply_crate*_open`; loot pools `data/alekseyshordes/scavenge/**` | `scripts/gen-loot-containers.py`; `scripts/gen-loot-tables.py`; where loot can stand: `tools/minecraft-builder/packs/horde/spots.py` (runs in every structure generator) | run the script; `tools/loot/report.sh` prints what the pools are worth |
| Clothes, armor, plates, backpacks and work bags: `custom-mods/alekseyssurvival/.../data/alekseyssurvival/gear.json`, `textures/{item,clothes}`, item models, lang, `recipe/`, `tags/item/bag/`, `data_maps/item/carry.json` | numbers: `scripts/data/gear.csv` (columns in `scripts/gear.py`; also read by the loot, recipe, fort and test lab scripts), `gear/WorkBag.java`; looks, recipes, bag contents, weights: `scripts/gen-clothes.py` (fabrics in `scripts/data/fabrics`) | `python3 scripts/gen-clothes.py` |
| Size and weight of every item: `custom-mods/alekseyssurvival/.../data/alekseyssurvival/carry.json` | `scripts/data/carry.csv`; guns: `weight` in `kubejs/data/tacz/data/guns` | `python3 scripts/gen-carry.py` |
| Debris piles: `block/pile_*` models and the `pile` block state in the Survival mod | `scripts/gen-piles.py`; what decides the look: `world/PileEntity.java` | `python3 scripts/gen-piles.py` |
| Canned food: icons, models, names, item menu words, `plain_food` tag | `scripts/gen-cans.py`; numbers: `food/Foods.java` in the Survival mod | `python3 scripts/gen-cans.py` |
| Medicine crop assets, `data/alekseyshordes/agricraft/**`; medicine and crate item art | `scripts/gen-med-crops.py`; `scripts/gen-gritty-art.py` | run the script |
| Melee weapons: icons, models, names, recipes, enchantment tags | rows in `melee/Weapon.java`, recipes in `scripts/gen-melee.py`; numbers: `config/alekseyshordes-melee.toml` | `python3 scripts/gen-melee.py` |
| `index.toml` & `pack.toml` `[index] hash` | `.packwizignore` + tracked pack files | `packwiz refresh` + `preserve.py` |

## 4. Multi-Agent Orchestration & `/swarm` Partitioning
When splitting tasks across parallel workers (`/swarm`, `/teamwork`, or background subagents), assign **non-overlapping file ownership**:

| Worker Role | Owned Paths | Must NOT Touch |
|---|---|---|
| `@swarm-breach` | `custom-mods/alekseyshordes/.../{swarm,breach,mixin}/**`, `docs/SWARM.md` | `gradle.properties` (`mod_version`), `index.toml`, `pack.toml` |
| `@den-sleepers` | `custom-mods/alekseyshordes/.../sleep/**`, `client/SleepRender.java` | `gradle.properties`, `index.toml`, `pack.toml` |
| `@boss-models` | `custom-mods/alekseyshordes/.../mob/**`, `tools/mob-models/**` | `gradle.properties`, `index.toml`, `pack.toml` |
| `@kits-meds-defense` | `custom-mods/alekseyshordes/.../{kit,defense,repair,hud,survival}/**`, `custom-mods/alekseyssurvival/**` | `gradle.properties`, `index.toml`, `pack.toml` |
| `@structures-worlds` | `tools/structures/**`, `saves/*/datapacks/**`, `docs/TESTWORLDS.md` | `index.toml`, `pack.toml` |
| `@configs-kubejs` | `kubejs/**`, `defaultconfigs/**`, `mods.txt` | `index.toml`, `pack.toml` |
| `@verifier` | Compiles Gradle mod, runs structure/model generators, runs `packwiz refresh` + `preserve.py`, bumps `mod_version` once | Feature logic unless fixing a reported build/index failure |

### Conflict-Free Versioning Rules
1. **Always compile locally before committing/PRing:** Never push uncompiled Java changes. Run `(cd custom-mods/alekseyshordes && ./gradlew build)` locally.
2. **Defer `packwiz refresh` and `mod_version` bumps to the final integration/verifier step:** Parallel workers touching `index.toml`, `pack.toml`, or `mod_version` will collide. Let `@verifier` (or the final commit before PR) run generators + `packwiz refresh` once.
3. **Server config and test-world flags:** `config/tacz_turrets-server.toml` is the only copy. NeoForge reads server configs from `config/` for every world unless the world has its own file in `serverconfig/`, so never add it to `defaultconfigs/` or a shipped save. After `packwiz refresh`, enforce `preserve = true` on both test worlds:
   ```bash
   packwiz refresh
   python3 scripts/test-worlds/preserve.py index.toml "saves/HordeTest/"
   python3 scripts/test-worlds/preserve.py index.toml "saves/GravewardenCity/"
   packwiz refresh
   ```
4. **Keep `.packwizignore` strict:** Repo-level dev files (`AGENTS.md`, `CLAUDE.md`, `GEMINI.md`, `balancing.md`, `.agents/**`, `custom-mods/**`, `scripts/**`, `tools/**`, `docs/**`) must stay in `.packwizignore` so they never leak into players' `.minecraft/` folders via `index.toml`.

## 5. Verification Checklist Before Opening/Merging a PR
```bash
# 1. Compile Aleksey's Hordes (if custom-mods/ changed)
(cd custom-mods/alekseyshordes && ./gradlew build)

# 2. Re-run structure generator (if tools/structures/ changed)
python3 tools/structures/den_skyscraper.py

# 3. Refresh Packwiz index and preserve test world entries
packwiz refresh
python3 scripts/test-worlds/preserve.py index.toml "saves/HordeTest/"
python3 scripts/test-worlds/preserve.py index.toml "saves/GravewardenCity/"
packwiz refresh

# 4. Sanity-check index.toml contains zero dev/agent paths
! grep -E '^(file = ")(custom-mods|scripts|tools|docs|\.agents|\.github|AGENTS|CLAUDE|GEMINI|balancing|mods\.txt)' index.toml
```
