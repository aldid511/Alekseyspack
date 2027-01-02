# balancing.md: what a player should have at each tier

Read this before changing any recipe, loot table, mob stat, block HP, armor, gun, turret or medicine number.
It is the target, and the recipes follow it: `scripts/gen-balance-recipes.py` writes guns, ammo, magazines, turrets, armor, repair kits, refractories and the biggest warheads, and stops if one misses its price or gate. "Gaps" at the end lists what still disagrees.
Change a target here first, then change the pack to match, in the same pull request.

Status tags: **live** = in the code. **target** = decided here, not enforced by the pack. **assumed** = my estimate, tune after a playtest.

## 1. Rules that every number follows

1. **Tier = horde tier.** H0 to H5, then endless (E). Gear for tier N is craftable during the week *before* night N, and is enough to win night N. The first horde night is on day 21, at the end of week 3; weeks 1 to 3 are all H0.
2. **One tier behind is survivable, two is not.** One tier low costs walls and medicine. Two tiers low loses refractories.
3. **Turrets do about half the killing, players the other half.** A stocked fort with nobody in it should hold its outer wall for a while and then lose it. The turret settings in section 6 are tuned to this.
4. **Inner wall = this tier's block. Outer wall = last tier's block.** You upgrade by building inward, so old walls stay useful.
5. **Guns for hordes, melee for quiet looting.** Basic ammo can always be made by hand, so nobody is stuck without bullets. See "Melee" in section 2.
6. **Each tier has one gate material** (section 3). Every defining item of the tier needs it, and nothing from a later gate.
7. **Endless is limited by ammo automation**, not by raw resources. Mob count stops growing at week 9; HP does not.

## 2. The tier table

| | H0 | H1 | H2 | H3 | H4 | H5 | Endless |
|---|---|---|---|---|---|---|---|
| Week (live) | 1 to 3 (night in week 3) | 4 | 5, 6 | 7 | 8 | 9 | 10+ |
| Theme (live) | Shamblers | Rush | Acid rain, Bloat night | Heavies | Warband | Juggernaut | rotates |
| Mobs per base (live) | 40 | 80 | 150, 250 | 400 | 650 | 1,000 | 1,000 |
| Blighted among them (live) | 1 scout | 8% | 12% | 16% | 20% | 25% | 25% |
| Total mob HP (live, calculated) | 820 | 1,610 | 3,640, 6,040 | 12,900 | 27,100 | 48,100 | 48,100 x (1 + 0.10 per week) |
| Gate material | iron | iron + redstone, gold | Create brass | IE steel | Mekanism alloys | netherite + elite circuits | ultimate circuits, atomic alloy, nether star |
| Main gun | `glock_17`, `db_short` | `m9a4`, `m870`, `deagle` | `ump45`, `uzi`, `p90` | `ak47`, `m4a1`, `fn_fal` | `mk14`, `rpk`, `svd` | `pkm`, `m107`, `ai_awp` | `fn_evolys`, `minigun`, `m107`, `hm50b` |
| Ammo | 9mm, 12g | 9mm, 12g | 45acp, 9mm | 762x39, 556x45, 308 | 308, 762x39 | 762x54, 50bmg | 308, 50bmg |
| Armor | leather or iron | police gear | light carrier, `steel_plate` | plate carrier, `ceramic_plate` | heavy carrier, `composite_plate`, or riot suit | assault carrier, `heavy_plate`, or heavy riot suit | H5 |
| Turret | Scrap | Scrap | Brass | Steel | Advanced | Elite | Ultimate |
| Turret count | 3 | 4 | 6 | 8 | 10 | 12 | 16 |
| Turret guns | `glock_17` | `m9a4`, `m870` | `ump45`, `m1014` | `ak47`, `fn_fal` | `rpk`, `mk14` | `pkm`, `m107` | `fn_evolys`, `m107` |
| Outer wall (HP) | oak log (300) | cobblestone (400) | stone brick (800) | deepslate brick (1,000) | concrete (1,600) | IE iron sheetmetal (2,400) | IE steel sheetmetal (3,600) |
| Inner wall (HP) | cobblestone (400) | stone brick (800) | deepslate brick (1,000) | concrete (1,600) | IE iron sheetmetal (2,400) | IE steel sheetmetal (3,600) | IE steel sheetmetal, two thick (7,200) |
| Power | none | none | rotation, 64 rpm | IE, LV to MV | Mekanism, advanced cube | Mekanism, elite cube | Mekanism, ultimate cube |
| Home defence | Home Block | + R1 | + R2 | + R3 | + R4 | + R5 | + R6, R7 |
| Repair kit | Basic | Reinforced | Reinforced | Reinforced | Heavy | Heavy | Military |
| Food (own cooking; boxes hold cans) | bread, baked potato | cooked meat | cooked meat | golden carrot | golden carrot | golden carrot, golden apple | same |

All gun names are `tacz:` ids. Refractory blocks are `alekseyshordes:refractory_r1` to `_r7`.

### What you meet at each tier (live)
**Regular infected** are the normal zombies of the world and the bulk of a horde. They have no powers.

| Regular | From | HP | Damage | Share of a horde's regulars, H0 to H5 | What answers it |
|---|---|---|---|---|---|
| Walker | H0 | 20 | 3 | the rest | anything |
| Runner | H1 | 14 | 2 | 0, 20, 24, 22, 22, 24% | shotgun, or a blade |
| Screamer | H1 | 18 | 2 | 0, 2, 2, 3, 4, 4% | kill her before her scream: it calls every zombie within 64 blocks and wakes sleepers within 32 (less through walls). On a horde night the rest are coming anyway |
| Brute | H2 | 50 | 8 | 0, 0, 2, 10, 20, 20% | rifles: unlike the blighted one, bullets do 90% to it |

They get +25% HP, +15% damage and 1 armor per tier. On a horde night that starts one tier later for walkers and runners (20 HP at H0 and H1, 40 at H5), because so many come at once; above ground it starts at H1 (section 10). In endless they grow like the rest.

**The blighted** are the elite that leads each squad. They come on horde nights, as the scout of a scouting party, in den towers, and later in hot zones, not as ordinary world zombies. Which kinds they are follows the class shares in `director/NightPlan.java`. All shares are in the `zombie_mix` part of `config/alekseyshordes-world-walkers.toml`.

| Tier | New blighted | HP | Damage | What answers it |
|---|---|---|---|---|
| H0 | Scout (blighted walker) | 40 | 5 | focus fire |
| H1 | Stalker (blighted runner) | 30 | 3 | shotgun at the wall |
| H2 | Armored, Miner, Spitter, Bloater | 28, 20, 16, 20 | 5, 5, 3, 6 | kill miners first; shoot bloaters before they touch a wall |
| H3 | Brute, Screamer | 60, 30 | 12, 3 | rifles; brutes take only 30% from player bullets, so use explosives |
| H4 | Steed, Captain | 70, 80 | 9, 8 | machine guns, thick outer wall |
| H5 | Juggernaut (about 4 a night) | 400 | 25 | .50 cal, RPG |
| E | stats only | +10% per week, no cap | +4% per week, max +60% | resistance also +2% per week, max 60% |

**Blighted powers (built, not played; numbers assumed, `blighted_powers` in `config/alekseyshordes-world-walkers.toml`).** Scout: marks a player it keeps in sight 1.5 s, 10 s. Stalker: hisses, then leaps while not looked at. Screamer: 1.75 s breath, then 2 hearts through armor (never the last one, a wall stops it) and +8 stress; her zombies run faster for 8 s. Captain: 4 s warning, then two regulars become base-stat scouts or stalkers, at most 6 per captain. Bloater: blighted ground 15 s, +1 infection a second. Spitter and bloater acid eats 10% of a turret's health. Juggernaut: can't be slowed. A squad whose Blighted are all dead shares no breach plan and digs straight at the base.

**Horde size (live):** the count is the whole night. At most 100 of them are alive at once per base (`liveCap` in `config/alekseyshordes-director.toml`, or `/horde cap <n>` in game); the rest wait and move in as these die. So weeks 1 and 2 come all at once, and from week 3 the horde stays at the cap until its queue is empty. The night does not end before the last one is dead. The safety that ends it anyway needs 20 minutes without a single kill.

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

**Ruins are not mines (live):** metal, gold and redstone lamps or wire in structures are look-alikes that drop a few nuggets or nothing (`tools/minecraft-builder/packs/horde/scrap.py`); only one to three real blocks sit inside bank vaults as prizes. The builder warns when a building's blocks are worth over 120 ingots. Copper is not covered yet.

**Prices, in iron-equivalent per item (live):** the price of each material is the `ITEMS` table in the generator (assumed, machine time included).

| Item | H0 | H1 | H2 | H3 | H4 | H5 | E |
|---|---|---|---|---|---|---|---|
| One powered turret, no gun | 20 | 20 | 25 | 40 | 60 | 100 | 250 |
| One turret that needs nothing | | | 37 | 60 | 90 | | |
| One main gun | 12 to 18 | 22 to 39 | 45 to 78 | 82 to 143 | 150 to 238 | 300 to 520 | 600 to 1,040 |
| Full armor set (one set wears out; the budget covers two) | iron | 30 | 40 | 75 | 105 | 240 | none new |
| Refractory of the tier | | 22 | 38 | 122 | 164 | 284 | 426, 1,076 |
| Repair kit (H0 Basic, H1 to H3 Reinforced, H4 and H5 Heavy, E Military) | 4 | 23 | 23 | 23 | 36 | 36 | 148 |
| Magazine (level 1, 2, 3) | | | | 20 | 35 | 74 | |
| 100 rounds of the main ammo, by hand | 3 | 3 | 6 | 11 to 19 | 15 to 19 | 15, or 95 for .50 cal | same |
| 100 rounds on a Create line | | | 3 | 6 to 9 | 7 to 9 | 8, or 36 for .50 cal | same |

A gun's tier is `GearTuning.GUN_TIERS`, and its recipe uses that tier's gate item.

## 4. Weapons and ammo

- **Gun tier bonus (live):** a player's gun does +25% damage for every tier it is above the mob. Turret shots do not get this bonus.
- **Bullet flight (live):** every gun has its real muzzle speed, and its bullet slows and drops like the real cartridge (`tools/gunpack/ballistics.py`; bullet weights and drag in `CALIBERS`, gun speeds in `MUZZLE_MPS` of `gen_gunpack.py`). Damage follows the energy left, in steps of a tenth: full to about 25 blocks for 9mm, 70 for .45 (slow bullets lose little speed), 45 to 60 for rifles, 90 and up for .50 and .338. Shotguns: 125% to 5 blocks, 100% to 12, then down to 15% past 18, and each pellet passes through one zombie (`SHOTGUN_FALLOFF`, `SHOTGUN_PIERCE`; played 0.7.79). Assault rifles are set around the M4A1 (`AR_CHARACTER`).
- **Rounds one player fires on a night**, at 50% hits, doing half of the killing: H0 160, H1 250, H2 500 (week 6), H3 2,650, H4 2,700, H5 1,650 of .50 cal (or about 6,800 of `762x54`). Calculated from live mob HP, gun damage and bullet resistance, scaled up to the current counts; not measured with a player.
- **Rounds all turrets fire together in 5 minutes with no player** (measured from turret inventories on 0.7.54, with the old hordes of 15 to 140; H0 to H2 can be higher because those turrets also refill from their barrel): H0 850, H1 870, H2 1,340, H3 1,880, H4 2,340, H5 1,630, E 2,170. Estimate for a whole night now: H0 1,100, H1 1,000, H2 2,600, H3 4,700, H4 6,900, H5 5,800, E 7,700, which fits inside the turrets from H3 on.
- **Stock before a night (target): three times those numbers.** A miss-heavy player should not run dry.
- **Ammo chain (live):** every caliber can be made by hand at the gun smith table, at every tier, so nobody runs dry. A Create line makes it for about half the price: put one round of the caliber on the line as a pattern, deploy a copper sheet, gunpowder and an iron nugget (steel for rifle calibers), then press. The pattern round comes back with the batch. Every caliber has the same steps, so the pattern is what tells Create which ammo to make. 40mm and rockets have no line.
- **Attachments (target):** none at H0 and H1, a sight at H2, sight and muzzle at H3, level 1 magazine at H3, level 2 at H4, level 3 at H5. Only the magazines have tiered recipes.
- **Ammo types (live):** TaCZ's own ammo magazines, one craft each, in the extended magazine slot. Shotgun slug H1, hollow point H2 (+30% damage, half the armor piercing), FMJ H3 (armor piercing, one more zombie, -10% damage), incendiary H4, high explosive H5. Recipes: `kubejs/server_scripts/ammo_types.js`. Do not add TacZ: Caliber Ammo: it moves damage, armor piercing and range falloff from the gun to the round, which would cancel our per-gun values.
- **Melee (live, first guesses):** damage to zombies only, full swing, by the item's family and material. Wood, stone and gold count as H0, iron H1, diamond H3, netherite H5.

  | Family | Items | H0 | H1 | H3 | H5 | Heard within |
  |---|---|---|---|---|---|---|
  | Blade | swords, machete (H1), sword (H3), katana (H4) | 9 | 11 | 14 | 17 | 8 |
  | Club | pickaxes, shovels, wrenches, baseball bat, lead pipe (H0), nail bat, pipe wrench, crowbar (H1), police baton (H2) | 7 | 8 | 11 | 13 | 12 |
  | Heavy | axes, mace, fire axe (H2), sledgehammer (H3) | 14 | 16 | 21 | 25 | 20 |
  | Spear | hoes, trident, sharpened pole (H0), pitchfork (H1) | 7 | 8 | 11 | 13 | 8 |
  | Knife | Farmer's Delight knives, shiv, kitchen knife (H0), combat knife (H3) | 5 | 6 | 8 | 10 | 8 (3 on a quiet kill) |

  From behind, on a zombie that has noticed nobody (not horde night): three times the damage, and armor does not count. A knife kills outright (not brutes, captains or bosses; armored ones need a knife of their tier). Blades do 3/4 damage to armored zombies, heavy weapons ignore half their armor, pickaxes three quarters. A stronger item keeps its own damage. A silenced gun is heard at 3/8 of the range (24 blocks, not 64) and draws no new herd. Code: `melee/Melee.java`, `melee/GunNoise.java`.
  By aim (first guesses, not played): the table is a head hit. Torso 70%, arm 50%, leg 50%, checked for every zombie in the swing by the crosshair's height at its distance; arm means the crosshair is just beside the torso. Bare hands too. The share multiplies with the 3x from behind; a knife's outright kill ignores it. Bosses that are not zombies are unchanged. Numbers in `config/alekseyshordes-melee.toml`, code `melee/Aim.java`.
  Swings (our own since Better Combat left, first guesses, not played): a quick press is the table above. Holding the button (knife 0.4 s, blade and spear 0.6 s, club 0.7 s, heavy 1 s) does 1.5 times that; there are no jump crits with melee weapons. Most hit: knife 1, club and spear 2, blade and heavy 3. Reach: knife 2.7, club 3, blade 3.2, heavy 3.3, spear 4.3 blocks, spears also through bars and fences.
  Stuns (first guesses): club 0.5 s quick and 1.5 s held, heavy 0.6 and 1.7, held knife 0.3, held blade and spear 0.5; metal pipes, wrench and crowbar 25% longer, sledgehammer 30%. A stunned zombie stands still and loses the attack it had begun; then it is safe from stuns for 1.5 s. Brutes only by held blows, half as long; juggernauts and bosses never. All numbers: `config/alekseyshordes-melee.toml`.
- **Bayonets (live):** ranked bayonets are loot only: no recipe, fixed stats, found in weapon and military crates (8%), rifle cases and gun safes (15%). Rusted 7 damage from H1, Surplus 10 from H2, Tempered 14 from H3, Warden's 22 from H5 (rare). They fit the AR and AK families, `m870` and `m1897`. TaCZ's own M9 (6) and 6H3 (5) stay as they are. The gun tier bonus applies to them.
- **Explosives (live):** `m320` from H4, `rpg7` from H5. They are the answer to brutes and juggernauts and must stay expensive.
- **Frag grenade (live, first guess):** loot only, from H0. 45 damage within 3 blocks, down to 8 at 7, walls protect; players take half. Goes off 2.5 s after the throw and is heard 2.5 gunshots away. Breaks no blocks.
- **Landmine (live, first guess):** loot from H0, or 2 for 2 iron, 1 gunpowder and a stone pressure plate. Arms in 1.25 s, only hostile mobs set it off. Kills everything on its block and the four beside it (bosses take 40), 12 damage within 2.5 blocks. Hurts no player, breaks no blocks. Settings: `config/alekseyshordes-explosives.toml`.

## 5. Armor (live numbers)

Police and army gear of the Survival mod (`scripts/data/gear.csv`) replaced the military sets; old pieces in a world turn into the new one of their place and tier. First guesses, not playtested.

- **A hit lands on one body part** (head 10%, chest 30, stomach 18, arms 28, legs 14) and only what covers it counts. Layers multiply, up to 75%. Melee and shots (bullets, thrown things, blasts) have their own number.
- **Each tier a piece is behind the attacker costs it a quarter**, as before. The Gravewarden counts as tier 3.
- **Average over the body at the zombie's own tier** (calculated; the old sets stopped 42% at every tier):

| | H1 | H2 | H3 | H4 | H5 | Riot suit H4, H5 |
|---|---|---|---|---|---|---|
| Melee stopped | 34% | 37% | 41% | 47% | 50% | 73% |
| Shots stopped | 4% | 27% | 37% | 39% | 50% | 29%, more at H5 |
| Same, one tier behind | 26% | 28% | 32% | 36% | 38% | |
| Weight | 6 kg | 11 kg | 11 kg | 13 kg | 18 kg | 15 kg and 8% slower, 22 kg and 14% slower |

- **Plates** go into a carrier (light, plate, heavy, assault): right-click. They take 180 to 450 hits to the torso, then break and are swapped. Without one a carrier stops about half as much.
- **Bleeds and infection:** about 1 hit in 10 gets through on the torso at the own tier, 1 in 5 one tier behind.
- **Made at a crafting table** with the tier's gate material, prices as before: H1 29, H2 38, H3 86, H4 79, H5 265 iron for helmet, carrier, pants, boots and plate; riot suit 46, heavy riot suit 126 (`scripts/gen-balance-recipes.py`). H2 wears H1's boots, H4 wears H3's pants and boots. Armor tops and gloves are only found.

Vanilla-style armor keeps only 5% of its protection against zombies, so iron, diamond and netherite armor are for mining, not for horde night.
MekaSuit pieces (item tag `alekseyshordes:power_armor`) are good for H5; a full suit stops 42%.

### 5a. Clothes, backpacks and weight (first guesses, not playtested)

Numbers: `scripts/data/gear.csv`; to try one without a build, `config/alekseyssurvival-gear.json`, for example `{"hoodie": {"slots": 5}}` (server and players need the same file). Without clothes a player has the hotbar and one row (18 slots). A top opens 2 to 6 slots, pants 3 to 6, so a dressed player has 26 to 30 and never all 36. Rigs (8 cells) and backpacks (9 to 45) are extra room with their own grid.

| | H0 | H1 | H2 | H3 | H5 |
|---|---|---|---|---|---|
| Backpack, cells (rifle slots) | school bag 9 | daypack 18, duffel 24 (1), 5% slower | tourist pack 24 (1) | assault pack 30 (1) | field pack 45 (2) |

- **Clothes are found, not made.** Boxes hold them empty: about 1.4 pieces in a house of 6 containers (calculated). They replace leather armor in dressers and 7 in 10 of the junk gear. The two army packs only come from military crates and airdrops, from their tier on.
- **Protection is small:** 2 to 20% less damage and 8 to 50% fewer bleeds and infections on the part they cover; each tier the attacker is ahead costs a quarter of it. A worn-out piece keeps its slots and stops protecting. Horde nights still need armor.
- **Work bags are made**, prices in `scripts/gen-clothes.py`: tool bag (5 wool, 1 leather, 1 iron), ore bag (5 leather, 2 iron) and block bag (4 wool, 2 leather, 1 iron) at H0, builder's bag at H1 (block bag, 5 leather, 2 brass), electronics bag at H2 (tool bag, 2 brass, 2 copper, 2 electron tubes).
- **Weight:** worn pieces, rig, backpack and every gun count; hotbar and main rows don't. From 25 kg 7% slower, from 45 kg 20% slower and hungrier when sprinting, from 70 kg no sprinting. Never below a walk. Settings: `config/alekseyssurvival*.toml`, `[inventory]`.
- **Every item has a size and a weight:** `scripts/data/carry.csv`; to try one without a build, `config/alekseyssurvival-carry.json`, for example `{"tacz:uzi": {"size": "3x2", "kg": 3}}`. Guns weigh what their TaCZ file says (1 to 15.5 kg), an ingot 0.1 kg and its block nine times that. What no rule names is weighed by kind: a full stack 3 kg, of blocks 6 kg, a single thing 1.5 kg. `/survival weigh all` lists the whole pack.
- **Sizes count only in rigs, backpacks and work bags** (width x height): pistols 2x1, big ones and machine pistols 2x2, extended magazines 1x2, tools 1x2, swords, bats and axes 1x3, helmets, vests and plates 2x2, tops, pants and shoes 2x1, a medkit 2x1. A cell holds 99 pistol rounds but 50 rifle rounds or shells, so 100 of those take two. Hotbar, main rows and chests stay one thing per slot.
- **Long guns** only go in the hotbar or a rifle slot.
- **No endless storage:** filled bags and clothes with something in their pockets go into no other clothes, rig or backpack; empty clothes do. Setting: `fullClothesInClothes`.
- **Gloves** make searching 15 to 20% faster.

- **Bodies:** every killed mob leaves one; at most 60 in the world, older ones go first, each for 10 minutes. A player's own body and a Revenant's stay. 1 zombie in 10 wears clothes, about half have empty pockets (`scripts/gen-loot-tables.py`, pools `dead_*`). Kills by machines and mob farms drop items as before.
- **On the ground:** dropped clothes and bags keep what is in them; empty ones are gone after 20 minutes, filled ones after 7 game days near players. Loose items become a pile after 15 seconds (27 slots, 3 blocks around); a pile nobody dropped anything into is gone after 3 game days. Explosions drop no blocks. Settings: `config/alekseyssurvival*.toml`, `[world]`.

**Cloth strips:** right-click a piece of cloth clothing and rip it: 1 to 4 strips (column `strips` of the table), one less when more than half worn. Leather, helmets and armor don't rip. 2 strips = a bandage, 2 and a stick = a tourniquet, 1 and two sticks = a splint.

### 5b. Food and spirits (first guesses, not playtested)

- **Cans** are the common food in boxes: beans and soup 6 hunger, meat 8, peaches 4. Any tool or blade you carry opens one while you eat (3 s) and loses 1 durability.
- **A good meal motivates.** Food with 8 hunger or more gives 2 golden hearts for 4 minutes, with 14 or more 4 golden hearts for 6 minutes; half a heart fades every 30 seconds. Cans and the tag `plain_food` give none. Golden hearts never mend the body.

## 6. Turrets

| Turret | Tier | HP | Armor | Fire rate | Needs |
|---|---|---|---|---|---|
| Scrap | H0, H1 | 120 | 2 | x4.5 | nothing |
| Brass | H2 | 200 | 6 | x0.85 | a spinning small cogwheel beside it, 64 rpm for full fire rate |
| Modern | H2 | 200 | 6 | x0.85 | nothing: the choice for players who skip Create |
| Steel | H3 | 200 | 6 | x0.2 | power |
| Industrial | H3 | 300 | 10 | x0.2 | nothing |
| Basic | H3 | 200 | 6 | x0.2 | power: only a step towards Advanced |
| Advanced | H4 | 250 | 8 | x0.16 | power |
| Tactical | H4 | 220 | 8 | x0.16 | nothing |
| Elite | H5 | 300 | 10 | x0.1 | power |
| Ultimate | E | 400 | 14 | x0.1 | power |

**Settings (live, `config/tacz_turrets-server.toml`):** every turret shoots 40 blocks (60 with a sniper gun) and does 24% of its gun's damage. Fire rate is relative to the gun; 0.1 is the lowest the mod allows. Before, range was 48 to 96 blocks and damage 100%, and turrets alone killed the H2, H3, H5 and endless hordes within 40 seconds.

One horde night per tier on the section 11 forts, flat open world, **no player**, with the old hordes of 15 to 140 mobs (H0 to H3 on 0.7.54; H4, H5 and E with the sheetmetal walls):

| | H0 | H1 | H2 | H3 | H4 | H5 | E (week 10) |
|---|---|---|---|---|---|---|---|
| Horde killed after 2 minutes | 53% | 29% | 48% | 55% | 53% | 60% | 51% |
| Horde killed after 5 minutes | 73% | 60% | 83% | 83% | 90% | 96% | 91% |
| Home Block after 5 minutes (of 2,000) | 952 | 183 | 1,686 | 2,000 | 2,000 | 2,000 | 2,000 |

Turrets alone against the big hordes (current settings, live cap 100, first 2 minutes, GitHub test server, single runs):

| | H0 | H1 | H2 (week 5) | H3 | H4 | H5 |
|---|---|---|---|---|---|---|
| Killed | 23 of 40 | 25 of 80 | 82 of 150 | 110 of 400 | 92 of 650 | 121 of 1,000 |
| Old settings and horde, same 2 minutes | 8 of 15 | 10 of 35 | 26 of 55 | 44 of 80 | 58 of 110 | 84 of 140 |
| Whole horde at that rate, turrets alone | 3 min | 6 min | 4 min | 7 min | 14 min | 17 min |

- The first table used the turret settings before the big hordes: 12% damage, and x0.3, x0.24, x0.14 and x0.13 fire rate for H3, H4, H5 and E.
- These are single runs, so expect them to vary. Nights with a player in the fort are not measured yet.
- Modern, Industrial, Basic and Tactical were not tested. They copy the tested turret of their tier.
- **Player against turrets (calculated, not measured):** a player who fires half the time and hits half the time out-damaged a fort's turrets about 6 times at H0 and H1, 4 times at H2 and 2 times at H3. With 24% turret damage it is about 3, 2 and 1.5 times, and about even at H4 and H5. Turrets gain most at H0 to H2 because the gap is there.
- **Early headshots (first guess, not played):** `m1866` x2.5 (was x1.75), `p320` x2.25 (was x1.75), `glock_17` x2.25 (was x1.5); body damage unchanged. Calculated on a walker at H0: `m1866` 1 headshot within 12 blocks, 2 to 36; `p320` 1 within 20, 3 beyond; `glock_17` 2 within 18, 3 to 45.
- **On-tier guns feel right (played 2026-12-23):** Aleksey tested the `ump45` in week 5 (then week 3) and called it more balanced; the `ak74m`, a tier ahead, was too strong. So mob HP stays, and the tier bonus went from +50% to +25%. Body shots on a walker: `ump45` 3, `ak74m` 3 (10 damage a shot each; the rifle still pierces armor and one more zombie).
- A player's guns are not affected by these settings.
- A turret takes ammo and power **from the one block it stands on**. On a barrel it reloads itself; on an energy cube it is powered and lives on the 10 ammo stacks inside it.
- It uses 10 FE per shot and stores 10,000 FE. Powering a fort is cheap, so the cost belongs in the turret, not the generator.
- Turrets that need nothing cost about 1.5 times the powered turret of their tier.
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
| IE iron sheetmetal | 2,400 | 200 s | 40 s | 107 s | 32 s |
| Iron block | 3,200 | 267 s | 53 s | 142 s | 43 s |
| IE steel sheetmetal | 3,600 | 300 s | 60 s | 160 s | 48 s |
| Steel block | 4,800 | 400 s | 80 s | 213 s | 64 s |

Obsidian is 1,600 like concrete, because lava and water make it nearly free. IE sheetmetal costs one ingot a block, an iron block nine.
Refined obsidian is 8,000 and a netherite block 12,800: for the core of an endless base, not for a whole wall.
SecurityCraft's reinforced blocks can't be mined by players, but the horde breaks them: 1.5 times the HP of the vanilla block they copy, 1,600 for the rest.

(Per block. The juggernaut column assumes one hit a second.) Target: the outer wall holds its own tier's horde for 1 to 2 minutes with turrets firing, the inner wall for 3 or more.

## 8. Medicine

The list by tier is owned by the medicine work. The tier is when a player should be able to *make* it.

| Tier | Medicine (`alekseyssurvival:`; crates, field hospital and panacea are `alekseyshordes:`) |
|---|---|
| H0, H1 (by hand, from crops) | `herbal_salve`, `herbal_antibiotics`, `poppy_tea`, `cigarette`, `bandage`, `splint`, `tourniquet`, `antiseptic`, `painkillers` |
| H2 (Create) | `sterile_gauze`, `wound_gel`, `antibiotics`, `calming_drops`, `morphine`, `saline` |
| H3 (Create, medical alcohol, IE steel) | `plaster_cast`, `vodka`, `packaged_cigarette`, `medkit`, `surgical_kit`; `field_hospital` with `bandage_crate`, `antibiotic_crate`, `trauma_crate` |
| H4 (Mekanism) | `hemostatic_dressing`, `antiviral_injector`, `bone_knit_serum`; `stim_crate` shell |
| H5 | `combat_stim`, `panacea_injector`; `full_cure_crate` |

Recipes come from `scripts/gen-med-recipes.py`. What each medicine does is in `Med.java` of the Survival mod, and every number can be changed in `config/alekseyssurvival.toml`. Infection herbs: garlic and sage early, wolfsbane from H2. Stress: tobacco early, valerian from H2.

### Blight samples (built, not played; numbers assumed, `samples` in `config/alekseyshordes-hotzones.toml`)

The H4 and H5 injections (`antiviral_injector`, `bone_knit_serum`, `combat_stim`, and `panacea_injector` through them) each take a blight sample.

| Way | What it gives |
|---|---|
| Strong blighted of a hot zone | brute, spitter, screamer 25% of 1; captain 60% of 1; juggernaut 2 |
| Miniboss | 4 for each player who is there |
| Machine line (Mekanism reaction chamber) | 8 rotten flesh + 1000 mB water + 100 mB oxygen, 30 s → 1 blight culture; culture + 500 mB water + 500 mB oxygen, 3 min at about 200 J a tick more → 1 sample |
| Zombie flesh | 35% of 1 rotten flesh from any zombie, so about 4 samples' worth from 100 zombies |

2 Farmer's Delight organic compost + 2 samples = 1 `blight_fertilizer`, used on farmland: it stays tilled and wet, the field medicine crops (not the bred strains on crop sticks) live on it in the dark and grow 20% faster. The top herbs that need it come with the disease control campus, as does the nerve injector.

Staying up from about 14000 to 23000 adds 7 stress a minute (about 50 a night, the same as a night's sleep takes off), never past 100. It does not count on a horde night.

**Injuries outweigh stress.** Each injured part has an effect by how bad it is: lost in full, broken 0.75, badly hurt (under half its HP) 0.4. Lost leg: 40% slower; lost arm: 35% slower swings, 50% slower mining, the aim drifts 2 degrees; chest: hearts come back slower; stomach: up to 4 times as hungry; head: dizzy and dark. Two lost legs still walk at half speed: injuries never stop you. Painkillers stop the shaking and leave 35% of the slowdown. A heavy bleed takes 0.3 HP a second from its part, but never the last one.

**Heavy injuries** (config `heavyInjuries`). Zombies cause the first two from H3 on, and only with a heavy hit that gets through: a brute, captain, juggernaut or steed, or 9 HP or more. Bosses always can. Den zombies 0.4 of the chance.

| Injury | Cause | Effect | Treatment |
|---|---|---|---|
| Broken arm | heavy hit on an arm, 30% | 26% weaker and slower hits, slower mining, aim drifts (rifles more, pistols less), 35 pain | splint, cast, bone knit serum |
| Concussion | heavy hit to the head, 60%; a blast of 8 HP or more | 20 seconds of blur, dull hearing, sway | wait, or painkillers, poppy tea, morphine, stim |
| Acid burn | spitter spit, bloater burst | eats 6% of the armor's durability; 4 seconds (2 if covered) of 1.5 HP on the part and 0.75 on the hearts; then a burn for 5 minutes that hurts and stops the part healing | water washes acid off; antiseptic, salve, wound gel, medkit |
| Pain, 0 to 100 | lost part 45, break 35, acid 50, burn 20 | dark throbbing edges, up to 0.8 degrees of drift | painkillers, poppy tea, morphine hide it; it ebbs 2 a second once treated |

Spit and bursts no longer poison players: the acid does about the same damage to the hearts.

**Stress** below 100 only weakens the immune system (3/4 from 50, half from 75) and slows healing a little from 75. It falls by 0.5 a minute at rest, 4 sitting, 3 more near your own light. A cigarette or hot meal takes off 12 in 30 seconds, a packaged cigarette or vodka 24 in 60, double when sitting. The 4th cigarette or 3rd drink at once makes you ill; the body clears one every 5 minutes.

**Carry per player for one night (target):** bandages 4, 6, 8, 10, 12, 16 for H0 to H5; painkillers 2, 2, 4, 4, 6, 8; one infection cure from H1, two from H3; one medkit from H3, two from H4; one full-cure injector at H5, three in endless.

## 9. Gaps: where the pack disagrees today

1. **An H5 or endless fort still holds 5 minutes alone** in the open-field test. The horde now gets through both walls at endless and the outer wall at H4 and H5, but the turrets finish the rest. Judge it with a player before changing it.
2. **Ballistix's own turrets have no tier.** Their recipes are the mod's defaults.
3. **Sights, scopes, muzzles, grips and stocks are not gated.** They cost what TaCZ asks.
4. **The iron prices are estimates.** Check the weekly budget in section 3 after a real playthrough.
5. **Mekanism laser turrets** are decoration (section 6).
6. **The big hordes (40 to 1,000) are not balanced yet.** Turrets, walls, armor and prices were tuned for 15 to 140. Ammo for one night from H3 on, player and turrets together, now costs an estimated 550 to 1,000 iron even on a Create line, against a guns and ammo budget of 300 (H3), 600 (H4) and 1,250 (H5). Decide after playing: cheaper ammo, a bigger budget, or fewer mobs.
7. **Blighted horde mobs still drop iron and H1 police gear.** Each slot has a 25% chance of either. The regular ones, most of a horde, now carry as little as world zombies.
8. **The live cap (100 per base) is provisional** until it is tested in game.

## 10. Life between horde nights

The world follows the same tiers as the horde, one step behind the player's gear: each day should be survivable with what the row says, and going out should cost something. All numbers are **live** in `mob/WorldPlan.java`; the pace is **assumed** until it is played.

| Week | Tier | What a player has (assumed) | Walkers around you, day / night | Herd | Walker HP, damage | Not plain walkers (all regular infected) |
|---|---|---|---|---|---|---|
| 1, days 1 to 3 | H0 | wood, then stone or iron melee, leather, torches, bread | 3 / 8 | none | 20, 3 | none |
| 1, days 4 to 7 | H0 | first pistol or `db_short`, about 50 rounds, bandages, first cure | rising to 4 / 10 | 4 every 15 min | 20, 3 | none |
| 2 | H0 | Home Block placed, scouting party beaten, first walls | 4 / 10 to 4 / 12 | 4 every 15 min | 20, 3 | none |
| 3, horde on day 21 | H0 | walls, first turrets, about 160 rounds for the night | 4 / 12 to 5 / 14 | 4 every 15 min | 20, 3 | none |
| 4 | H1 | `m9a4` or `m870`, H1 armor, splints, salve | 5 / 14 to 7 / 20 | 6 every 10 min | 25, 3.5 | 11%: runner, screamer |
| 5 | H2 | `ump45` or `uzi`, H2 armor, gauze | 7 / 20 to 9 / 25 | 7 every 8 min | 30, 3.9 | 14%: also brute |
| 6 | H2 | same, plus stock | 9 / 25 to 11 / 30 | 8 every 7 min | 30, 3.9 | 14% |
| 7 | H3 | rifle, H3 armor, medkit | 11 / 30 to 13 / 35 | 10 every 6 min | 35, 4.4 | 18% |
| 8 | H4 | machine gun, H4 armor | 13 / 35 to 15 / 40 | 12 every 5 min | 40, 4.8 | 23% |
| 9 | H5 | H5 armor | 15 / 40 to 16 / 40 | 14 every 5 min | 45, 5.3 | 24% |
| 10+ | H5 | | 16 / 40 | 14 every 5 min | +10% and +4% per week | 24% |

- HP and damage are for the walker. No blighted walk the open world (`worldBlighted` in the config, 0%); caves have the full mix of a horde's regulars, one tier up from 36 blocks down and two from 71. `biomeWalkers` brings back the older biome looks.
- **Where:** natural ground (block tag `walker_ground`) with block light under 5, 32 to 72 blocks from every player. Never on a roof; in open country never on a floor somebody built.
- **Villages, towns and cities** (`mob/Districts.java`, **live**) are more crowded than open country, by day and night, and there zombies also walk the paved streets, out of your sight when they appear. Percent of the table's cap: roadside 130, trailer park 160, suburb 190, town and city outskirts 240, midtown 320, downtown 400, at most 70 around one player. Week 1 downtown is 12 to 16 by day and 32 to 40 by night. `townCrowdMultiplier` scales the extra. **Early nights are milder** everywhere (`mob/WorldPlan.java` `EARLY_NIGHT`): weeks 1 to 4 climb only 40, 40, 60 and 80% of the way from the day number to the night number, so open country is 3 / 5 in week 1, 4 / 6 in week 2, 4 / 9 in week 3 and 5 / 12 in week 4 (the table's night column shows the numbers before this). **In towns they stand in packs** of 3 to 6 in the streets.
- **Sleepers at the loot** (`tools/minecraft-builder/packs/horde/guards.py`): nearly every container has a sleeping zombie in its room, weapons usually two, one of them right beside it. They wake at 7 blocks, 3.5 if you sneak, 10 if you sprint, and from gunfire within 48 (less through walls, see Noise below). Food and tools are guarded from 4 to 6 steps away, so sneaking can work; weapons and medicine cost a fight.
- **Sleepers follow the week too:** they take the week's tier when they wake (one tier ahead at danger 3 places, section 12), with +25% HP and +15% damage per tier. Den towers keep their fixed tiers: regular infected on the low floors, more and more blighted towards the boss. They don't come back once killed.
- **Small places keep fewer sleepers** (`guards.SMALL_HOME`, `SMALL_LANDMARK`): a house, diner, gas station or autoshop with up to 3 key boxes keeps one sleeper per box plus one (at least 2); a landmark with up to 7 keeps two per box plus 6. Bigger places keep all. **Shops and public halls in towns** (`guards.SHOP`, `gen_town.SHOPS`) keep one sleeper per key box plus one, so most of the crowd is outside; homes and offices are where they are indoors.
- **Quiet after a fight:** each day and each night brings a player at most three times the cap in single walkers, so clearing an area pays off and turrets don't drain on an endless trickle.
- **The mix of the week:** right after a horde night 1% are the new tier, on the third day half, from the fifth day 99%, and on the last two days all of them.
- **Noise:** zombies within 48 blocks walk to a gunshot (72 for an explosion). Each wall or floor on the way takes 12 off, a closed door 6, a window 4 (half that for explosions), so a shot indoors reaches its own building and about one more. About 90 shots in a row draw a herd, at most once in 6 minutes. This is the price of using guns outside.
- **Horde night:** nothing spawns here while one runs.
- **Infection (live):** a bar that fills by 2 for a hit that gets through from a regular infected and by 5 from a blighted, from day 4 on (`regularHit`, `blightedHit` and `fromDay` in `config/alekseyssurvival.toml`; medicine in section 8).
- **What they carry:** only what is on the body: pockets and, 1 in 10, a piece of clothing (section 12, "The dead"). Ammo comes to about 0.05 stacks a kill, a find and not a supply.
- **Armor on them:** none until the first horde night, then 3% per slot and tier for iron and, from H2, police and army gear of the tier before (carriers without a plate). It drops at the vanilla rate, so it can't replace crafting.
- **Armor and guns against them** use the walker's own tier, like on a horde night.
- **Scouting parties** (`story/Opening.java`, **live**, **assumed**): the first Home Block and every refractory bring one: 6 to 8 regular zombies at H0 (refractories always 7), one more per tier, at the week's tier, about 66 to 84 blocks out. One of them is an outlined blighted scout. The first party can't take the Home Block below 25% health.
- Horde walkers are one HP step behind world walkers of the same tier, because they come in hundreds.

Try it with `/horde week <n>` and `/horde walkers` (today's numbers), `/horde walkers herd <size>` and `/horde walkers noise`. Everything scales with `countMultiplier` in `config/alekseyshordes-world-walkers.toml`.

## 11. See a tier in the game

`/function test_world:fort2_here_h0` to `_h5`, and `fort2_here_endless`, build a fort stocked to this table.
The keep's ground floor has two loadout lockers, one gun pair each, holding what one player carries for that tier's night: sections 2, 4 and 8. Main ammo stops at 14 stacks; the armory has the rest. `LOADOUTS`, `NIGHT_ROUNDS` and `CARRY` in the script must match those sections.
The locker (`alekseyshordes:loadout_locker`, 6 iron, an iron door, a chest and redstone, no tier) swaps everything you wear and carry with its contents on right-click.
`/function test_world:fort2_turrets_h0` to `_endless` swap only the turrets of a standing fort.
Both are generated by `tools/structures/fort2.py`. Its `TIERS` table must match section 2.
`/function test_world:fort_here` is the plain comparison fort for AI tests. Do not change it.
`/function test_world:tests` lists the one-command test areas (gun range, turret and wall lanes, armor, medical bay and more), generated by `tools/structures/testlab.py`.

## 12. Loot

Containers, pools and rolls are **live** in code; the worth of a trip is **calculated** with `tools/loot/report.sh`, which runs the game's own roller, and nothing here is playtested. Change pools in `scripts/gen-loot-tables.py`, then run the report and update the table.

**Rules**
1. **Loot is made things, not resources.** Boxes hold guns, ammo, attachments, medicine, armor, food and mod parts. Ores, ingots, coal, gunpowder and other raw resources come from mining and machines. Create's basic parts are common (tool chests, parts crates); electron tubes, precision mechanisms, steel components and circuits are rare and only from their H tier on. No Nether or End materials.
2. **Gear stays in the week's tier.** 65% of guns and armor are of the week's tier, 25% one below, 10% two below. A tier ahead only in danger 2 (4%) and danger 3 (10%), and that gun is 60 to 90% worn. Never ahead of H5. Materials, medicine and attachments follow the gates in sections 3, 4 and 8.
3. **Loot fits the place.** Every container has its own pool: food in kitchens, medicine in bathrooms and hospitals, guns in safes, rifle cases and military crates.
4. **Danger pays.** Danger 0 is homes and shops, 1 landmarks, 2 police, fire stations, field hospitals, supermarkets and crash sites, 3 military places, the big hospital, the power plant and den towers (structure tags `loot_danger_1` to `_3`). Each step gives 12% more stacks, 30% more chance for the extra finds, and more weight on uncommon (+30%), rare (+60%) and epic (+100%) items. More than 1,500 blocks from spawn counts one step higher, up to 2 (not on the Atlanta map, where the zone decides; section 12a).

5. **Nothing useless.** No rotten flesh, bottles, bowls, books, clocks or eggs (list `USELESS`, the generator refuses them). Leftover slots hold cloth strips, cigarettes, torches and bandages.
6. **Food is cans.** Only farms have fresh vegetables, only ration crates army meals. Calculated: one house 1.8 cans (5.9 foods before), 40 boxes of a town 13 (about 80 hunger), a ration crate 5 (18 before).
7. **Clothes fit the place** (below).

**Worth of a trip, in iron-equivalent (section 3 prices), with guns, rounds and medicine found**

**First weapon (H0 and H1):** ordinary boxes can hold a melee weapon (stone tools, a knife, now and then iron; `MELEE_ODDS` in `scripts/gen-loot-tables.py`). About half of all small buildings hold a weapon and 9 in 10 runs of three buildings find one (calculated; before: 1 in 3). 

**Junk gear** (`JUNK_ODDS`): ordinary boxes also hold beat-up starter guns (60 to 85% worn, so they jam; 4 to 12 rounds). Calculated per small building at H0: 0.35 guns and 1.25 pieces of clothing. Worn guns do full damage; less damage from wear needs a TaCZ damage hook, not built.

| Trip | H0 | H1 | H2 | H3 | H4 | H5 | E | Guns | Rounds, H0 / H3 / H5 | Medicine |
|---|---|---|---|---|---|---|---|---|---|---|
| One house, 6 containers | 9 | 10 | 12 | 13 | 17 | 18 | 20 | 0.05 | 6 / 14 / 15 | 3 |
| Whole town, 55 crates, danger 0 | 63 | 77 | 105 | 156 | 220 | 293 | 443 | 1.9 | 162 / 427 / 436 | 35 |
| Skyscraper, 18 boxes, danger 0 | 67 | 86 | 139 | 222 | 331 | 509 | 818 | 2.5 | 224 / 611 / 612 | 18 |
| Police station, 12, danger 2 | 35 | 54 | 108 | 190 | 291 | 488 | 854 | 2.2 | 191 / 513 / 518 | 18 |
| Bunker or checkpoint, 14, danger 3 | 73 | 121 | 239 | 444 | 803 | 1,413 | 2,409 | 3.6 | 396 / 996 / 935 | 22 |
| Airdrop | 22 | 40 | 75 | 140 | 245 | 467 | 827 | 1.5 | 54 / 145 / 133 | 2 |

**Military places** have pools of their own (`<place>-<container>` in `scripts/gen-loot-tables.py`), used inside the structures of tag `loot_site/<place>`; a container without one keeps its usual pool. Calculated per visit, one player; not placed or played yet.

| Place | Danger | Any gun %, H0 / H3 / H5 | Guns, H0 / H3 / H5 |
|---|---|---|---|
| street roadblock | 0 | 50 / 58 / 80 | 0.64 / 0.80 / 1.39 |
| tent camp | 0 | 6 / 24 / 24 | 0.06 / 0.26 / 0.26 |
| town checkpoint | 1 | 100 / 100 / 100 | 1.40 / 1.66 / 1.64 |
| street outpost | 2 | 85 / 87 / 87 | 1.60 / 1.62 / 1.60 |
| command post | 2 | 100 / 100 / 100 | 2.62 / 2.59 / 2.61 |
| city fob | 3 | 100 / 100 / 100 | 5.14 / 5.13 / 5.81 |

- **Places** (`PLACES` in `scripts/gen-loot-tables.py`): every building is one of army, police, prison, hospital, fire, school, work, office, farm, camp or home, by its template, its structure or its zone. A pool `<pool>-<place>` replaces the usual one there, so `clothes-hospital` is scrubs and sneakers, `clothes-work` hard hats and work boots, `clothes-police` police gear. Armor lies only with police, army and prison, from its H tier on.
- **Lockers and wardrobes:** part of the boxes stand as a locker (work places) or a wardrobe (homes) instead (`LOCKERS`). A locker gives 1 to 1.6 pieces, a house 1.25 in all. Old leather and chainmail is gone from the boxes.
- **The dead** (`dead_*` pools): 1 zombie in 10 wears one piece, of the place where it slept (or died, if it never slept); soldiers wear army things, miners work clothes. Pockets fit the place too, about half are empty. Zombies drop nothing else any more (no flesh, string or nuggets).
- **Den tower:** its chests are our containers now (ammo boxes, duffel bags, cabinets; an airdrop crate and a gun safe behind the boss).
- **Plain crates become themed ones:** in new land, most supply crates of a building turn into a container that fits their kind and the danger (`loot/LootVariety.java`): homes get dressers, fridges and trash piles, military places get military crates and ammo boxes. Towns hold about 28% food, 24% medical, 29% utility and 19% weapon crates. Change the shares there and in `tools/loot/Report.java` together.
- **No bad luck without end:** after 12 containers without a gun, each further one that can hold a gun adds 4% for one.
- **Ammo for your gun:** 35% of ammo stacks fit a gun the searcher carries, if this week or an earlier one has that ammo.
- **Week 1 ammo:** in calendar week 1 every stack of rounds found in a box is 70% of normal (loose rounds, the rounds beside a found gun, and junk gun rounds). From week 2 on stacks are full. `AMMO_BY_WEEK` in `scripts/gen-loot-tables.py`.
- **Groups:** each further player within 64 blocks adds 50% to a container when it is first opened, up to 2.5 times.
- **Random spots:** a building marks about twice as many places for loot as it fills, and every copy fills others (`loot/LootSpots.java`; the spots come from `tools/minecraft-builder/packs/horde/spots.py`).
- **Harder rooms, better loot** (`access.py`): a room is *run through*, *punch through* (boards, webs, glass: seconds by hand) or *needs a tool* (iron door, bars; about 25 seconds by hand). Open rooms keep all their usual loot. Every blocked room holds one box per 30 cells (1 to 3) that is never empty, with an extra find in it: behind boards 60% better melee (iron), 40% a junk gun, 50% worn clothes; behind metal 40% a pistol and 15% a gun of the week, 40% better melee, 20% armor. At most 3 rooms of a building count as metal, the rest as boards. No zombie sleeps in a room the script closed. The generator stops if such a room has no place for a box.
- **Who has them:** of the town buildings about 1 in 6 has a boarded room, 1 in 15 a metal door, 1 in 30 is a prepper's house (one closed room, two boxes if they fit, one zombie, nobody else) and 1 in 10 has loot but no zombies. City towers have up to 6 closed rooms.
- **How many:** one container per 40 walkable blocks indoors, all floors added up (one per 80 beyond the first 2,000), and one per 400 in the open. The crates a design has are its **key boxes** and keep their loot. The rest are **scraps**: ordinary furniture with a little that stacks, never gear, and no guard.
- **Skyscrapers** (city towers of 5 floors and up): one box per 130 walkable blocks, no scraps. Every box is a whole container with 1.6 times as much in it, and the higher it stands the likelier it is a gun or medical container (8% at the bottom, 53% at the top). A 14-floor tower has about 18 boxes.
- **Climbs and puzzles:** the box at the end is a military crate, rifle case, gun safe or ammo box with 1.6 times as much in it. In a building with a climb, the other gun crates are plain ammo boxes.
- **No floating boxes, no blocked doors:** a box needs a full floor under it and never stands right in front of a door.
- **New week:** after a horde night, a building somebody searched takes its containers away and deals 60% as many out on new spots, once it is loaded with no player within 40 blocks and no Home Block or refractory within 64 (`loot/LootBuildings.java`). Containers that players placed or stored something in stay, and a spot that was built on or lost its floor is skipped.
- **Restock:** containers outside buildings (caches), prizes of puzzles and those in the den tower fill again with 60% under the same limits. Containers players place never refill.
- **Gun safe:** 6 seconds beside it, and zombies within 32 blocks come to the noise.
- **In the wild:** one small cache in every 32 chunks of natural ground (camp 40%, picnic 20%, military load 20%, first aid 10%, cargo 10%).
- **Airdrops:** two a week from week 1 on, 4 and 2 days before the week ends (from week 3 on that is the horde night), in the morning, 150 to 300 blocks from a player. The place is announced, it smokes until searched, and a herd of the week's size waits there.

`config/alekseyshordes-loot.toml` scales amount, restock, group bonus, search speed, safe noise and airdrops. In the game: `/horde loot list <container> [tier] [danger]`, `/horde loot row`, `/horde loot open <radius>`, `/horde loot refill <radius>`, `/horde loot where <radius>`, `/horde loot newweek <radius>`, `/horde loot theme <radius> [danger]`, `/horde loot airdrop`.

## 12a. Zones of the Atlanta map

Where a building stands decides its loot (the danger above) and how many of its design's sleeping zombies are there (`sleep/ZoneSleepers.java`, **live**). "Empty" is the share of buildings with nobody inside; the count is per building on average. **Calculated** from the templates with `tools/worldgen/atlanta/zone_report.py`; what a server really holds and what it is worth in week 1: `/horde loot zone <radius>`, then `tools/loot/report.sh zones <log>` (the CI server test does both and checks ceilings). Not playtested.

| Zone | Loot danger | Zombies per building, design | Now | Empty |
|---|---|---|---|---|
| outskirts (lone places) | 0 | 8.2 | 3.4 | 30% |
| farm | 0 | 4.7 | 2.3 | 20% |
| village | 0 | 2.4 | 0.9 | 30% |
| town | 0 | 2.7 | 1.0 | 25% |
| suburb | 0 | 2.6 | 1.1 | 30% |
| homes (city) | 0 | 7.4 | 2.8 | 15% |
| shops | 0 | 4.6 | 1.0 | 30% |
| industry | 1 | 7.8 | 1.4 | 30% |
| offices | 1 | 5.6 | 2.5 | 10% |
| downtown | 2 | 5.3 | 1.9 | 10% |
| airport | 1 | 7.1 | 2.3 | 20% |
| landmarks | their own | 24.3 | 9.7 | none |
| army places | their own | 5.3 | 4.2 | none |

Preppers in closed rooms and the den tower keep their zombies. Zombies in the streets are unchanged (section 10): downtown 400% of open country, offices and army 320%, homes, shops and industry 240%, suburb 190%, village and farm 130%.

**Measured** on the CI server, one square of 112 x 112 per zone, week 1 (H0), 2026-12-28. "Weapon" is the chance one building holds a gun or melee weapon; its worth is rolled with the game's roller from the containers that stood there. Farm, outskirts and army are small samples (2 to 5 buildings).

| Zone | Buildings | Zombies each | Boxes each | Weapon % | Guns each | Worth each (iron, without medicine) |
|---|---|---|---|---|---|---|
| village | 14 | 1.1 | 4.4 | 66 | 0.4 | 6 |
| suburb | 13 | 1.0 | 5.6 | 83 | 0.6 | 7 |
| town | 19 | 0.7 | 3.2 | 56 | 0.3 | 4 |
| homes | 11 | 3.0 | 10.3 | 100 | 1.3 | 23 |
| offices | 20 | 1.9 | 6.8 | 100 | 2.3 | 40 |
| downtown | 23 | 1.2 | 5.4 | 100 | 1.5 | 35 |
| shops | 18 | 0.6 | 2.9 | 50 | 0.2 | 3 |
| industry | 17 | 0.2 | 3.2 | 92 | 0.6 | 9 |
| farm | 3 | 3.7 | 9.7 | 100 | 1.3 | 15 |
| outskirts | 2 | 0.0 | 5.0 | 92 | 1.2 | 10 |
| army | 5 | 4.4 | 6.8 | 95 | 0.8 | 12 |

A loaded 220 x 210 square of downtown held 232 sleepers (548 before) at 4 ms per tick, with no player there.

## 12b. Hot zones

Two are **live**: the office tower in Athens and a bunker in the south, at 1071 2633 (`hotzone/`, every number in `config/alekseyshordes-hotzones.toml`). First guesses, **not playtested**. A zone has a fixed number of zombies, and only some of them stand in the world at a time. Killing them is the only way to lower it.

| | Day 1 | Per day without a fight | Most |
|---|---|---|---|
| Radius | 126 blocks | +4 | 262 |
| Zombies in the streets | 90 (45 at once) | +5 | 240 |
| Zombies in the tower or bunker | 40 (20 at once) | +2 | 100 |

- **Border:** killing pulls it in, down to 60% of the radius. Healing pushes it out again.
- **Healing:** 5 minutes after the last player left, 3% of the full numbers a minute. Once the tower or bunker is empty, nothing heals or grows any more. The bunker zone is smaller: 114 blocks on day 1, 238 at most.
- **Who:** the calendar's H tier, mixed like a horde. Each street squad has a blighted leader, and 10 / 15 / 18 / 22 / 26 / 30% of the rest are blighted (H0 to H5).
- **Attacks:** every 90 seconds the closest 6 (+2 per tier) go for a player, more often as the zone weakens. The last 10 all come.
- A day with 10 kills or more does not count as growth.

## 12c. The portal and the first miniboss

Clearing a zone opens a portal before the tower's south door. Behind it waits the **Outrider**, an armored lancer on a dead horse. Numbers: `arena` and `outrider` in `config/alekseyshordes-hotzones.toml`. First guesses, **not playtested**.

| | |
|---|---|
| Health | 600, +35% per player after the first |
| Damage it takes | 20% while armored, 150% while stunned, at most 75 per hit before that |
| Charge | 14 damage, 1.6 s warning, 4 s between charges |
| Lance, up close | 8 damage |
| Stun from a pillar | 5 s |
| Below half health | 30% shorter warning, and a charge that hit no pillar is followed by a second |

- **Winning:** be seen, step behind a pillar during the warning, shoot while it is stunned. **Losing:** shooting its plates in the open, running away in a straight line, standing beside it.
- **Dying inside destroys everything you carried** (the Home Block is safe) and, once nobody alive is left in there, the fight starts over.
- **Reward:** an airdrop crate per player (4 at most) and 300 experience points.
