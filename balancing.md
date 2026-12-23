# balancing.md: what a player should have at each tier

Read this before changing any recipe, loot table, mob stat, block HP, armor, gun, turret or medicine number.
It is the target. Recipes have **not** been moved to it yet; "Gaps" at the end lists where the pack disagrees today.
Change a target here first, then change the pack to match, in the same pull request.

Status tags: **live** = already in the code on 0.7.50. **target** = decided here, not in the recipes yet. **assumed** = my estimate, tune after a playtest.

## 1. Rules that every number follows

1. **Tier = horde tier.** H0 to H5, then endless (E). Gear for tier N is craftable during the week *before* night N, and is enough to win night N.
2. **One tier behind is survivable, two is not.** One tier low costs walls and medicine. Two tiers low loses refractories.
3. **Turrets do about half the killing, players the other half.** A stocked fort with nobody in it should hold its outer wall for a while and then lose it. The turret settings in section 6 are tuned to this.
4. **Inner wall = this tier's block. Outer wall = last tier's block.** You upgrade by building inward, so old walls stay useful.
5. **Guns first.** Melee is the backup. Basic ammo can always be made by hand, so nobody is stuck without bullets.
6. **Each tier has one gate material** (section 3). Every defining item of the tier needs it, and nothing from a later gate.
7. **Endless is limited by ammo automation**, not by raw resources. Mob count stops growing at week 7; HP does not.

## 2. The tier table

| | H0 | H1 | H2 | H3 | H4 | H5 | Endless |
|---|---|---|---|---|---|---|---|
| Week (live) | 1 | 2 | 3, 4 | 5 | 6 | 7 | 8+ |
| Theme (live) | Shamblers | Rush | Acid rain, Bloat night | Heavies | Warband | Juggernaut | rotates |
| Mobs per base (live) | 15 | 35 | 55, 65 | 80 | 110 | 140 | 140 |
| Total mob HP (live) | 360 | 810 | 1,190, 1,410 | 2,580 | 5,020 | 7,170 | 7,170 x (1 + 0.10 per week) |
| Gate material | iron | iron + redstone, gold | Create brass | IE steel | Mekanism alloys | netherite + elite circuits | ultimate circuits, atomic alloy, nether star |
| Main gun | `glock_17`, `db_short` | `m9a4`, `m870`, `deagle` | `ump45`, `uzi`, `p90` | `ak47`, `m4a1`, `fn_fal` | `mk14`, `rpk`, `svd` | `pkm`, `m107`, `ai_awp` | `fn_evolys`, `minigun`, `m107`, `hm50b` |
| Ammo | 9mm, 12g | 9mm, 12g | 45acp, 9mm | 762x39, 556x45, 308 | 308, 762x39 | 762x54, 50bmg | 308, 50bmg |
| Armor | leather or iron | `military_h1` | `military_h2` | `military_h3` | `military_h4` | `military_h5` | `military_h5` |
| Turret | Scrap | Scrap | Brass | Steel | Advanced | Elite | Ultimate |
| Turret count | 3 | 4 | 6 | 8 | 10 | 12 | 16 |
| Turret guns | `glock_17` | `m9a4`, `m870` | `ump45`, `m1014` | `ak47`, `fn_fal` | `rpk`, `mk14` | `pkm`, `m107` | `fn_evolys`, `m107` |
| Outer wall (HP) | oak log (300) | cobblestone (400) | stone brick (800) | deepslate brick (1,000) | concrete (1,600) | iron block (3,200) | obsidian (6,400) |
| Inner wall (HP) | cobblestone (400) | stone brick (800) | deepslate brick (1,000) | concrete (1,600) | iron block (3,200) | obsidian (6,400) | obsidian, two thick (12,800) |
| Power | none | none | rotation, 64 rpm | IE, LV to MV | Mekanism, advanced cube | Mekanism, elite cube | Mekanism, ultimate cube |
| Home defence | Home Block | + R1 | + R2 | + R3 | + R4 | + R5 | + R6, R7 |
| Repair kit | Basic | Reinforced | Reinforced | Reinforced | Heavy | Heavy | Military |
| Food | bread, baked potato | cooked meat | cooked meat | golden carrot | golden carrot | golden carrot, golden apple | same |

All gun names are `tacz:` ids. Refractory blocks are `alekseyshordes:refractory_r1` to `_r7`.

### What you meet at each tier (live)
| Tier | New mob | HP | Damage | What answers it |
|---|---|---|---|---|
| H0 | Walker | 24 | 4 | anything |
| H1 | Runner, Armored, Miner | 18, 28, 20 | 2, 5, 5 | shotgun at the wall; kill miners first |
| H2 | Spitter, Bloater | 16, 20 | 3, 6 | range: shoot bloaters before they touch a wall |
| H3 | Brute, Screamer | 60, 30 | 12, 3 | rifles; brutes take only 30% from player bullets, so use explosives |
| H4 | Steed, Captain | 70, 80 | 9, 8 | machine guns, thick outer wall |
| H5 | Juggernaut (1 to 3) | 400 | 25 | .50 cal, RPG |
| E | stats only | +10% per week, no cap | +4% per week, max +60% | resistance also +2% per week, max 60% |

## 3. Gate materials and weekly budget

| Tier | Gate item (must be in every defining recipe) | Must not need | Iron a player has that week (assumed) |
|---|---|---|---|
| H0 | iron ingot, copper ingot | redstone, gold, diamond | 150 |
| H1 | redstone, gold | Create parts, diamond | 300 |
| H2 | brass, `create:precision_mechanism` | steel, diamond | 600 |
| H3 | IE steel, `immersiveengineering:component_steel` | Mekanism parts, netherite | 1,200 |
| H4 | `mekanism:alloy_infused`, `mekanism:advanced_control_circuit` | netherite | 2,400 |
| H5 | netherite ingot, `mekanism:elite_control_circuit` | nether star | 5,000 |
| E | `mekanism:ultimate_control_circuit`, `mekanism:alloy_atomic`, nether star | | automated |

A week is 7 days of 20 minutes, so about 140 minutes of play. Split the week's budget roughly like this:
walls 30%, turrets 25%, guns and ammo 25%, armor 10%, medicine and the rest 10%.

**Cost targets, in iron-equivalent per item (target):**

| Item | H0 | H1 | H2 | H3 | H4 | H5 | E |
|---|---|---|---|---|---|---|---|
| One turret, no gun | 20 | 20 | 25 | 40 | 60 | 100 | 250 |
| One main gun | 16 | 30 | 60 | 110 | 200 | 400 | 800 |
| Full armor set | 24 | 30 | 60 | 120 | 240 | 500 | none new |
| One night of ammo, one player | 10 | 20 | 30 | 90 | 150 | 300 | automated |

## 4. Weapons and ammo

- **Gun tier bonus (live):** a player's gun does +50% damage for every tier it is above the mob. Turret shots do not get this bonus.
- **Rounds one player fires on a night**, at 50% hits, doing half of the killing: H0 60, H1 110, H2 130, H3 530, H4 460, H5 230 of .50 cal (or about 950 of `762x54`). Calculated from live mob HP, gun damage and bullet resistance.
- **Rounds all turrets fire together in 5 minutes with no player** (measured from turret inventories, 0.7.54; H0 to H2 can be higher because those turrets also refill from their barrel): H0 850, H1 870, H2 1,340, H3 1,880, H4 2,340, H5 1,630, E 2,170.
- **Stock before a night (target): three times those numbers.** A miss-heavy player should not run dry.
- **Ammo chain (target):** H0 and H1 by hand; H2 pressed in Create; H3 onward sequenced assembly; endless fully automated.
- **Attachments (target):** none at H0 and H1, a sight at H2, sight and muzzle at H3, extended magazine at H4, level 3 magazine at H5.
- **Ammo types (live):** TaCZ's own ammo magazines, one craft each, in the extended magazine slot. Shotgun slug H1, hollow point H2 (+30% damage, half the armor piercing), FMJ H3 (armor piercing, one more zombie, -10% damage), incendiary H4, high explosive H5. Recipes: `kubejs/server_scripts/ammo_types.js`. Do not add TacZ: Caliber Ammo: it moves damage, armor piercing and range falloff from the gun to the round, which would cancel our per-gun values.
- **Bayonets (live):** melee is the backup, so ranked bayonets are loot only: no recipe, fixed stats, weapon crates (8% each). Rusted 7 damage from H1, Surplus 10 from H2, Tempered 14 from H3, Warden's 22 from H5 (rare). They fit the AR and AK families, `m870` and `m1897`. TaCZ's own M9 (6) and 6H3 (5) stay as they are. The gun tier bonus applies to them.
- **Explosives (target):** `m320` from H4, `rpg7` from H5. They are the answer to brutes and juggernauts and must stay expensive.

## 5. Armor (live numbers)

A full matching military set stops 42% of a zombie hit. Each tier the set is behind costs a quarter of that: 31.5%, then 21%, then 10.5%, then nothing.
Vanilla-style armor keeps only 5% of its protection against zombies, so iron, diamond and netherite armor are for mining, not for horde night.

## 6. Turrets

| Turret | Tier | HP | Armor | Fire rate | Needs |
|---|---|---|---|---|---|
| Scrap | H0, H1 | 120 | 2 | x4.5 | nothing |
| Brass | H2 | 200 | 6 | x0.85 | a spinning small cogwheel beside it, 64 rpm for full fire rate |
| Modern | H2 | 200 | 6 | x0.85 | nothing: the choice for players who skip Create |
| Steel | H3 | 200 | 6 | x0.3 | power |
| Industrial | H3 | 300 | 10 | x0.3 | nothing |
| Basic | H3 | 200 | 6 | x0.3 | power: only a step towards Advanced |
| Advanced | H4 | 250 | 8 | x0.24 | power |
| Tactical | H4 | 220 | 8 | x0.24 | nothing |
| Elite | H5 | 300 | 10 | x0.14 | power |
| Ultimate | E | 400 | 14 | x0.13 | power |

**Settings (live, `config/tacz_turrets-server.toml`):** every turret shoots 40 blocks (60 with a sniper gun) and does 12% of its gun's damage. Fire rate is relative to the gun. Before, range was 48 to 96 blocks and damage 100%, and turrets alone killed the H2, H3, H5 and endless hordes within 40 seconds.

One horde night per tier on the section 10 forts, 0.7.54, flat open world, **no player**:

| | H0 | H1 | H2 | H3 | H4 | H5 | E (week 8) |
|---|---|---|---|---|---|---|---|
| Horde killed after 2 minutes | 53% | 29% | 48% | 55% | 51% | 53% | 46% |
| Horde killed after 5 minutes | 73% | 60% | 83% | 83% | 88% | 94% | 90% |
| Home Block after 5 minutes (of 2,000) | 952 | 183 | 1,686 | 2,000 | lost | 2,000 | 2,000 |

- These are single runs, so expect them to vary. Nights with a player in the fort are not measured yet.
- Modern, Industrial, Basic and Tactical were not tested. They copy the tested turret of their tier.
- A player's guns are not affected by these settings.
- A turret takes ammo and power **from the one block it stands on**. On a barrel it reloads itself; on an energy cube it is powered and lives on the 10 ammo stacks inside it.
- It uses 10 FE per shot and stores 10,000 FE. Powering a fort is cheap, so the cost belongs in the turret, not the generator.
- Turrets that need nothing must cost about 1.5 times the powered turret of their tier.
- Mekanism laser turrets (`mekanism_turrets:*_laser_turret`) do 1 to 4 damage every 1.5 to 2.5 seconds. They are decoration and are not part of any tier until retuned.

## 7. Walls and breach time

A mob hits a wall for 3 x its attack damage (live), a normal mob once a second, a brute every 1.6 seconds and also the blocks around.

| Block | HP | One walker | Five walkers | One brute | One juggernaut |
|---|---|---|---|---|---|
| Oak log | 300 | 25 s | 5 s | 13 s | |
| Cobblestone | 400 | 33 s | 7 s | 18 s | |
| Stone brick | 800 | 67 s | 13 s | 36 s | |
| Deepslate brick | 1,000 | 83 s | 17 s | 44 s | 13 s |
| Concrete | 1,600 | 133 s | 27 s | 71 s | 21 s |
| Iron block | 3,200 | 267 s | 53 s | 142 s | 43 s |
| Obsidian | 6,400 | 533 s | 107 s | 284 s | 85 s |

(Per block. The juggernaut column assumes one hit a second.) Target: the outer wall holds its own tier's horde for 1 to 2 minutes with turrets firing, the inner wall for 3 or more.

## 8. Medicine

The list by tier is owned by the medicine work. The tier is when a player should be able to *make* it.

| Tier | Medicine (`alekseyshordes:` unless marked) |
|---|---|
| H0, H1 (by hand, from crops) | `herbal_salve`, `herbal_antibiotics`, `poppy_tea`, `cigarette`, `triage:bandage`, `triage:splint`, `triage:tourniquet`, `triage:antiseptic`, `triage:painkillers` |
| H2 (Create) | `sterile_gauze`, `wound_gel`, `triage:antibiotics`, `triage:morphine`, `triage:saline` |
| H3 (Create, medical alcohol, IE steel) | `plaster_cast`, `vodka`, `packaged_cigarette`, `triage:medkit`, `triage:surgical_kit`; `field_hospital` with `bandage_crate`, `antibiotic_crate`, `trauma_crate` |
| H4 (Mekanism) | `hemostatic_dressing`, `antiviral_injector`, `bone_knit_serum`; `stim_crate` shell |
| H5 | `combat_stim`, `panacea_injector`; `full_cure_crate` |

Recipes come from `scripts/gen-med-recipes.py`.

**Carry per player for one night (target):** bandages 4, 6, 8, 10, 12, 16 for H0 to H5; painkillers 2, 2, 4, 4, 6, 8; one infection cure from H1, two from H3; one medkit from H3, two from H4; one full-cure injector at H5, three in endless.

## 9. Gaps: where the pack disagrees today

Use this as the work list when the recipes are balanced.

1. **At H5 and endless a fort still holds 5 minutes alone.** Few mobs get through the iron and obsidian walls in that time. Check this again once those walls have a real cost (gap 3).
2. **SecurityCraft reinforced blocks cannot be broken by the horde at all.** A cheap reinforced wall beats every night. Give them block HP, or remove the recipe that makes them.
3. **Obsidian is nearly free** (lava and water) but has 6,400 HP. It needs a cost, or lower HP, before H5 walls mean anything.
4. **Modded wall blocks are too weak:** IE steel block and Mekanism steel block 500, IE concrete 200. Target: steel 4,000, IE concrete 1,600. IE reinforced concrete is 2,000 and is fine at H3.
5. **Modern, Industrial and Tactical turrets use vanilla materials only.** Tactical beats Steel for 72 iron, 16 gold, 8 lapis and 4 diamonds. Move them to H2, H3 and H4 and add the gate item.
6. **Military armor has no recipe.**
7. **TaCZ guns are iron-only up to H3.** An `ak47` is 38 iron, 6 lapis and 10 logs, craftable on day 1. An `ump45` (H2) costs more iron than the `ak47` (H3).
8. **Dev kits and crates disagree with the gun tiers:** kit 2 hands out an `ak47` (H3) and kit 3 a `p90` (H2); H2 crates drop a `p90` and H3 crates an `ak47`, which is right.
9. **Vanilla and power armor (MekaSuit) are 95% pierced.** Decide whether endless power armor should count as `military_h5`.
10. **Heavy repair kits need obsidian and diamond, Military ones netherite.** That fits H4 and endless; keep it when costs move.

## 10. See a tier in the game

`/function test_world:fort2_here_h0` to `_h5`, and `fort2_here_endless`, build a fort stocked to this table.
`/function test_world:fort2_turrets_h0` to `_endless` swap only the turrets of a standing fort.
Both are generated by `tools/structures/fort2.py`. Its `TIERS` table must match section 2.
`/function test_world:fort_here` is the plain comparison fort for AI tests. Do not change it.
