# Horde night loop: design proposal (draft 1, 2026-12-16)

## What already exists (verified in the repo)
- Blood moon every 7 days: The Hordes mod, `config/hordes-common.toml` (hordeSpawnDays=7, spawnAmount 15, x1.05 growth, cap 160, no sleeping).
- Home Block + refractories R1-R7: `defense/` (health 2000 .. 28000, repair tags, `DefenseRegistry`, nearest-target lookup, loss -> spectator, login re-applies).
- Swarm AI, breach/siege goal heads for the nearest defense block, den sleepers, bosses, kits.
## What is missing (the actual "loop")
Nothing ties the pieces together: no tier, no night counter, no scaling per week, no warning/HUD, no "you survived" payoff.

## Proposed: `director/HordeDirector` (new package, one SavedData)
1. **Week counter** from world time (day / 7). Tier = H0..H5 for weeks 0-5, then ENDLESS (week 6+).
2. **Per-night plan** (computed at dusk of the blood-moon day): mob count, mix by tier (walker/runner/brute Blighted, ranged later, boss on tier milestones), health/damage multiplier that keeps growing in ENDLESS.
3. **Phases**: WARNING (a day before, chat + HUD countdown) -> NIGHT (hordes spawn around the nearest defense block of each team, swarm targets it) -> DAWN (all horde mobs burn off/despawn, survivors rewarded) -> CALM.
4. **Pressure on defenses only**: horde targets Home/refractory; lose = all of a team's defense blocks gone -> spectator (already built).
5. **Payoff**: dawn report in chat (kills, damage taken per defense block), a "Night Survived" reward crate by tier (ammo/repair mats). Hard stop for fallback: basic ammo stays hand-craftable.
6. **HUD**: extend the existing defense HUD with night number, tier, time-to-next, mobs left.
7. **Test commands** (OP): `/horde night start [tier]`, `/horde night end`, `/horde week <n>`, `/horde status`.
- The Hordes mod keeps doing spawning; the director only sets its multipliers/tier mix per night through config reload or our own spawner (open question below).

## Open questions for Aleksey
1. Spawn: keep using The Hordes mod's event (director only tunes it) or spawn our own Blighted horde from the director? Own spawner = full control of tier mix, less dependence on a third-party mod.
2. Dawn: do surviving mobs burn at sunrise, or stay and need cleanup?
3. Reward crate at dawn: yes/no?

## Test world "HordeFort" (new world: yes, `saves/HordeFort`)
- Small stone fort on flat ground, spawn point in the central room.
- Central room: Home Block, AE2 controller-less setup: creative energy cell, ME drive with creative storage cell (+ terminal) and ME Interface/IO bus fed by a chest. Contents: building blocks, TaCZ guns+ammo, Triage meds, repair mats, kits.
- **AE2 is NOT in `mods.txt` yet** -> adding `mr ae2` (needs the Sync mods Action, and a new launch of the pack). Cloud sessions cannot download jars, so the fort's AE2 contents must be verified via Remote Control on God_Shmit (creative cell contents are set through the Cell Workbench / item data that I can't confirm offline).
- Built by a datapack function (`/function test_world:fort`) + `tools/structures` script, like the den.

---
# Refinement (draft 2): numbers and decisions to confirm (planning only, nothing built)

## Tiers by week (first draft, tune in playtests)
| Week | Tier | Mobs at night (per team) | Mix | Extra |
|---|---|---|---|---|
| 1 | H0 | 15 | walkers | none |
| 2 | H1 | 30 | walkers, some runners | none |
| 3 | H2 | 50 | + brutes | guns near-required |
| 4 | H3 | 80 | + ranged | breach squads |
| 5 | H4 | 120 | + elite brutes | mini-boss escort |
| 6 | H5 | 160 | full mix | Gravewarden-class boss |
| 7+ | ENDLESS | 160 + 15%/week, no cap | full mix, +8% HP/dmg per week | boss every 3rd week |
Count scales with number of teams' defense blocks, not player count, so solo and groups both feel fair.

## Night timeline
- Day 6 dusk: WARNING (chat + HUD "Blood moon tomorrow").
- Day 7 dusk: horde spawns in waves (3 waves, 60 s apart) on a ring 40-70 blocks from each team's nearest defense block; cap 60 live mobs at once to protect the 16 ms tick budget, rest queue.
- Dawn: remaining horde mobs take burn damage over 30 s; report in chat.
- Reward: "Night Survived" crate scaled by tier (repair mats, basic ammo, one meds item). Optional.

## Rules to confirm
1. Team loses only when Home + all refractories are gone (already built).
2. Players away from base on blood-moon night: horde still goes for defense blocks, not the player; players far away are safe but get no reward.
3. Skip/test: `/horde week <n>`, `/horde night start|end`, `/horde status` (OP only).
4. Director state lives in one SavedData (week, phase, wave index, queued mobs).

## Build order once approved (small PRs, each its own branch)
1. Director skeleton + week/tier + commands + status HUD line.
2. Wave spawner (own spawner) + dawn burn + report.
3. Tier mixes and scaling numbers + reward crate.
4. HordeFort test world (needs AE2 synced, verified on God_Shmit).

## Questions for Aleksey (answer any, defaults in bold)
- Spawner: **own director**.
- Dawn: **mobs burn**; alternative they stay.
- Reward crate: **yes**.
- Week lengths: **7 days fixed**; alternative first week longer as grace.
- Endless scaling +15% count and +8% stats per week: **ok?**

---
# Update (draft 3): The Hordes is dropped, alekseyshordes does everything (planning only)

## Pack changes
- Remove `cf the-hordes` from `mods.txt` (done at the release step with Sync mods, not now). Delete `config/hordes-common.toml`; its numbers move into the director's own config (`alekseyshordes-common.toml`): days per week, base count, waves, live cap, scaling.
- Remove the `horde_data/scripts/zz_alekseyshordes.json` datapack hook and the `alekseyshordes:horde` spawn-table file once the director has its own mob table. Check `kubejs/server_scripts/hordes.js` and `enhanced-celestials` for dependencies on The Hordes before removal (enhanced-celestials may supply the blood-moon visuals; keep or replace, to decide).
- The director now also owns: blood moon schedule, sleeping rule (no sleeping on horde night), spawn positions, mob table. The build order in draft 2 stays, step 2 grows (own spawner is no longer optional).

## License check: The Hordes
- Author: smileycorp (GitHub: SmileycorpMC/The-Hordes). License: **LGPL-2.1** (CurseForge and Modrinth pages agree). Source is public.
- What that allows: reading the code and copying parts into our mod is legal IF the copied parts stay under LGPL-2.1 (or later), keep the original copyright notices, are marked as modified, and the LGPL text is shipped. Our own, separately written code can keep any license, but copied files become LGPL and their source must be offered.
- Our mod has no declared license today (none in `gradle.properties` or a LICENSE file). Mixing LGPL code in makes that question real. Not a lawyer's opinion, a practical reading.
- Project rule: no editing or redistributing third-party jars. Copying source with attribution is a different thing, but I would keep it minimal.

## What to reuse vs rewrite (proposal)
- **Rewrite (clean, our design):** the schedule, scaling, wave spawner, spawn-position search, tier tables. They are small and tied to our tiers, so copying saves little.
- **Maybe copy with attribution (only if a part is genuinely hard):** after reading the repo, any non-trivial helper such as spawn-point validation. Put it in its own file under `dev.aleksey.hordes.director.lgpl/`, keep its header, add `NOTICE-the-hordes.md` with author, link, license and what was changed.
- Decision before any copy: Aleksey picks a license for alekseyshordes (e.g. LGPL-2.1 for the whole mod makes copying simple, or keep all-rights-reserved and rewrite everything).
- I have not read the source yet (cloud session, planning only), so the "maybe copy" list is empty until we look at the repo.

---
# Update (draft 4): decisions
- `enhanced-celestials` STAYS (blood-moon visuals/events). The director must cooperate with it: check in the release step how its blood moon trigger is configured so the director's night and its moon do not drift apart.
- The Hordes: inspiration only, NO code copied. Study how it is structured (schedule, spawn table, scaling) and write ours clean. Because nothing is copied, LGPL does not reach our mod; no NOTICE file needed (a courtesy credit in docs is optional).

## Licensing options for alekseyshordes itself (only matters for people reading/forking our code; pack jars are not redistributed)
1. **All rights reserved (no license file):** default and most protective. Others cannot reuse code. Fine for a private/pack mod.
2. **MIT / Apache-2.0:** anyone may reuse, minimal strings. Pick if you want it shared freely. Apache adds a patent grant.
3. **LGPL-2.1 / LGPL-3.0:** others may use it as a library but must share changes to our files. Same family as The Hordes, common for mods.
4. **GPL-3.0:** strongest copyleft, any derived mod must be GPL too; can clash with mods that use other licenses.
5. **Source-available (e.g. CC BY-NC-SA):** readable and modifiable, no commercial use. Not OSI-open.
Constraints: it depends on third-party mods (TaCZ, Triage, GeckoLib). Check their licenses before choosing anything open; GeckoLib is MIT. Recommendation: 1 (no license file) for now, since we copy nothing and want to keep options open; switch to MIT later if you want to share. Not legal advice.

---
# Update (draft 5): license decided
- **alekseyshordes is MIT** (Aleksey, 2026-12-16). Build step for later: add `LICENSE` (MIT, copyright Aleksey) at `custom-mods/alekseyshordes/LICENSE`, set `mod_license=MIT` in `gradle.properties` and the mods.toml license field, and keep it in `.packwizignore` territory (dev-only, not shipped in players' folders). Done at the release step, not now.
- Reminder: MIT covers our code only. Bundled assets from others (GeckoLib is MIT, TaCZ/Triage are not bundled) keep their own licenses.

---
# Update (draft 6): Aleksey's answers (2026-12-16)
- **Spawner:** our own director spawns the hordes. 
- **Horde zombies are a different mob from vanilla zombies:** the director spawns only our Blighted types (walker/runner/brute, later ranged/elite), tagged `horde_night` so swarm/breach and the dawn burn can find them. Vanilla zombies are not part of the horde and keep vanilla behaviour. Check that nothing else (ambient spawns, zombie-variants mod) turns into horde mobs.
- **Dawn:** leftover horde zombies burn.
- **Reward:** NO reward crate. Surviving the night only sends a congratulation message ("week N survived") to the team; the dawn report (kills, damage per defense block) can go with it.
- **Weeks:** fixed 7 days.
- **Endless scaling (+15% count, +8% HP/damage per week, boss every 3rd week) and the tier table numbers:** unconfirmed defaults, tune in playtests.
- Drops from build order step 3: reward crate. Step 3 is now just tier mixes and scaling numbers.

---
# Update (draft 7): different mob composition every week
Roster unlock by tier (approved): H0 walker; H1 runner, armored, miner; H2 spitter; H3 brute, bloater, screamer; H4 captain; H5 juggernaut. A mob can appear from its tier onward.
Each week has a THEME that changes the mix, so no two weeks feel the same. Percent of the night's count (first draft, tune in playtests).

| Wk | Tier | Count | Theme | Composition |
|---|---|---|---|---|
| 1 | H0 | 15 | Shamblers | 100% walker |
| 2 | H1 | 30 | Rush | 45% walker, 40% runner, 15% armored |
| 3 | H1 | 40 | Diggers | 40% walker, 35% miner, 25% armored (tunnels under walls) |
| 4 | H2 | 55 | Acid rain | 35% walker, 25% runner, 25% spitter, 15% armored |
| 5 | H3 | 75 | Heavies | 30% walker, 30% brute, 20% bloater, 20% armored |
| 6 | H3 | 90 | Screaming night | 35% walker, 25% runner, 15% screamer, 15% brute, 10% spitter |
| 7 | H4 | 110 | Warband | 20% captain-led squads (1 captain + 8 walkers/runners), 30% brute, 20% spitter, 30% armored |
| 8 | H5 | 140 | Juggernaut | 1-2 juggernauts + 30% brute, 20% bloater, 20% miner, rest walker |
Weeks 1-8 are the campaign tiers' ramp (H0..H5 reached by wk 8; this replaces the earlier "H0..H5 = weeks 1-6" idea, to confirm).

## Endless (week 9+)
- Weeks cycle through the themes of weeks 2-8 in a seeded shuffled order (seed = world seed, so no repeats until the cycle ends), always with all roster mobs unlocked.
- Each cycle adds scaling: count +15%/week, stats +8%/week (unconfirmed), plus one modifier from a pool (fast night, double screamers, armored plating, fire-resistant...) so a repeated theme still differs.
- Warning message names the theme the day before ("Tomorrow: Diggers"), so players can prepare.
- Number of mob types per theme and caps: live cap 60 at once stays.

## Decisions to confirm
1. Tier speed: campaign over 8 weeks (above) or H0..H5 in 6 weeks as before.
2. Tell players the theme in the warning (default yes) or keep it a surprise.

- Theme warning DECIDED: sent the day before the night (Aleksey 2026-12-16), names the theme so players get one day to prep. Campaign length (6 vs 8 weeks) still open.

---
# Update (draft 8): 7-week campaign (UNCONFIRMED reading of "expand but not all the way") and the bloater
## 7-week table (replaces the 8-week table; H1 keeps two weeks, H3 folds into one)
| Wk | Tier | Count | Theme | Composition |
|---|---|---|---|---|
| 1 | H0 | 15 | Shamblers | 100% walker |
| 2 | H1 | 30 | Rush | 45% walker, 40% runner, 15% armored |
| 3 | H1 | 40 | Diggers | 40% walker, 35% miner, 25% armored |
| 4 | H2 | 55 | Acid rain | 35% walker, 25% runner, 25% spitter, 15% armored |
| 5 | H3 | 80 | Heavies | 25% walker, 25% brute, 15% bloater, 10% screamer, 15% armored, 10% runner |
| 6 | H4 | 110 | Warband | captain squads (1 captain + 8 walkers/runners) 20%, 25% brute, 20% spitter, 15% bloater, 20% armored |
| 7 | H5 | 140 | Juggernaut | 1-2 juggernauts, 25% brute, 15% bloater, 15% miner, 10% screamer, rest walker |
- "Screaming night" moves into the endless theme pool. Endless starts week 8 and cycles weeks 2-7 themes plus Screaming night.

## Bloater (proposed behaviour, from the sketch: big belly, glowing pustules, thin legs, bursts)
- Role: area denial and wall breaker, not a fighter. Slow (speed ~0.14), 40 HP, low melee (swings for 4).
- Walks to the nearest defense block / wall (uses the siege plan) and **bursts when it reaches it or dies**: a 4-block acid-spore cloud that deals block damage (through `BlockDamage`, about 150 to a Home Block at H3, scaled per week) and poisons/infects players inside for 6 s. Kill it at range, away from walls, to waste the burst.
- Pustules glow brighter as it nears the burst; a 1.5 s fizz telegraph before it pops, so players can run.
- Chain: bursting next to another bloater sets it off. Can be shot (TaCZ headshot not needed, belly is the weak point).
- Counter: ranged kills outside 5 blocks, or armored blocks/Triage antiseptics for the infection.
- Numbers are drafts for playtesting.

---
# Update (draft 9): H1 one week, H2 two weeks, bloater moves to H2 (Aleksey 2026-12-16)
Roster: H0 walker; H1 runner, armored, miner; **H2 spitter, bloater**; H3 brute, screamer; H4 captain; H5 juggernaut.
| Wk | Tier | Count | Theme | Composition |
|---|---|---|---|---|
| 1 | H0 | 15 | Shamblers | 100% walker |
| 2 | H1 | 35 | Rush and dig | 40% walker, 30% runner, 15% armored, 15% miner |
| 3 | H2 | 55 | Acid rain | 30% walker, 20% runner, 25% spitter, 15% armored, 10% miner |
| 4 | H2 | 65 | Bloat night | 30% walker, 25% bloater, 15% spitter, 20% armored, 10% miner |
| 5 | H3 | 80 | Heavies | 25% walker, 30% brute, 15% bloater, 10% screamer, 20% armored |
| 6 | H4 | 110 | Warband | captain squads 20%, 25% brute, 20% spitter, 15% bloater, 20% armored |
| 7 | H5 | 140 | Juggernaut | 1-2 juggernauts, 25% brute, 15% bloater, 15% miner, 10% screamer, rest walker |
Endless starts week 8, cycling themes of weeks 2-7 plus Screaming night.

---
# Update (draft 10): endless = tier drift, not flat scaling (Aleksey 2026-12-16)
Replaces the earlier "+15% count, +8% stats, random modifier" idea. Weeks 8+ keep each night's ROLE split fixed (melee / ranged / commanders / cavalry shares of the count stay as in the week's theme). Each endless week only moves units UP the tier ladder inside their role.

## Role ladders (draft)
| Role | Ladder, low to high |
|---|---|
| Melee line | walker > heavy (armored/brute) > juggernaut |
| Skirmish | runner > fast brute-runner (leaper) > ... (TBD) |
| Ranged | standing spitter/archer > horseback archer |
| Commanders | captain (count and share unchanged; tier only) |
| Cavalry | rider > armored rider > bigger groups > replaced by warbands |
| Warband | mounted corps: lancers whose charge hits 2 blocks deep (new) |

## Drift rule
- Endless week n (n = 1 for week 8): each unit rolls an upgrade of its role by ladder rungs = floor(n / 2) (so about one rung every two weeks), capped at the top rung. Examples: walkers become heavies by endless week 2, heavies become juggernauts by week 4, standing ranged become horseback by week 3, cavalry groups grow by +25% per rung and from week 6 are swapped for warbands.
- Themes (Rush, Acid rain, Bloat night, Heavies, Warband, Juggernaut, Screaming night) still rotate each week, the drift applies on top.
- No flat stat scaling. Only exception to decide: a small count growth (suggest +5% per endless week, cap by the 60-live limit) or none. Question 1 below.

## Warband = mounted corps
- Lancers on horses (new mounted mob, or a rider variant of the Blighted): charge in line, lance reach hits 2 blocks deep, knocking back players and damaging walls/blocks two layers deep. Squads of 6-10 behind a captain. Fits "Warband" week 6 as the first appearance, and becomes the cavalry upgrade in endless.
- Needs: mounted mob design (horse/undead steed), lance attack, and a charge path in swarm AI (they need open lanes, so walls and ditches blunt them). New work, to schedule after the roster. Big item.

## Questions
1. Small count growth in endless (+5%/week) or none?
2. Is "runner" a skirmish role with its own ladder, or part of melee?
3. Horse mobs: build a custom undead steed (more work, matches the Blighted look) or use vanilla horses (fast)? Default custom.

---
# Update (draft 11): no extra mobs, stats drift, cavalry ladder (Aleksey 2026-12-16)
- **Endless never adds mobs.** Count stays at the week-7 level (140 per night, 60 live at once) for performance. Answers Q1: none.
- **Runner = lowest cavalry tier** (answers Q2). Cavalry ladder: runner (on foot, fast) > rider on a vanilla horse > armored rider on an armored vanilla horse > Blighted steed with rider FUSED (one entity, both die together; reuse as one model/hitbox, avoids rider-horse AI bugs) > warband lancers on fused steeds (2-block-deep charge). Q3 answered: vanilla horses low tiers, custom Blighted steed for higher tiers.
- Reading to confirm: in weeks 2-7 runners stay on foot; mounting starts in endless (and in week 6 warband).

## Stat drift per endless week n (n = 1 at week 8). Draft numbers, tune in playtests
| Stat | Rule | Cap |
|---|---|---|
| HP | x(1 + 0.10 n) | none (n=10 gives x2) |
| Armor | +1 point per 2 weeks (on top of the unit's own) | none in our code; vanilla maths flatten above 20 points |
| Damage resistance | +2% per week, melee/bullet/explosion kinds eventually differ by mob | soft cap 90% (never immune) |
| Damage dealt | +4% per week | cap +60% (reached week 15), then flat |
| Speed | no change | |
Note: "uncapped" resistance would make mobs immune; I propose a 90% ceiling. Armor and HP are the real endless sink, ammo automation is the answer, matching the pack's endgame limit.
- Tier drift (draft 10) stays and now also does the work that count would: more heavies/juggernauts, more horseback ranged, bigger cavalry share through upgrades.

## Questions
1. 90% resistance ceiling and +60% damage cap: ok?
2. Fused Blighted steed from H3 (Heavies) or only in endless/warband? Default only from week 6 (Warband).

---
# Update (draft 12): caps (Aleksey 2026-12-16)
- **Damage resistance cap: 60%** (read from "60+"; replaces the 90% ceiling). +2% per week reaches it at endless week 30. HP never caps and carries the endless scaling.
- **Den zombies cap at the week-7 / H5 stats and composition** and never get endless drift or drift scaling. The director's endless multipliers apply only to `horde_night` mobs, not to den mobs (den sleepers/hunters, Gravewarden). Den tier still follows the current horde tier up to H5, then stays at H5.
- Damage cap +60% stays (assumed ok), fused steed first in week 6 stays.

---
# Update (draft 13): six classes (Aleksey 2026-12-16). Supersedes the per-mob % tables in drafts 9-11
Classes: **Soldier, Cavalry, Tank, Commander (utility), Ranged, Boss.** Each mob has exactly one class. The director plans a night by class shares, then picks the mob type per class by tier.

## Mob to class
| Class | Mobs (low to high) |
|---|---|
| Soldier | walker, armored, miner (digger specialist), heavy soldier (endless rung) |
| Cavalry | runner (lowest rung) > rider on vanilla horse > armored rider > Blighted fused steed rider > warband lancer (mounted corps, 2-block charge) |
| Tank | bloater (siege bomb), brute, juggernaut |
| Commander (utility) | captain (leads squads, buffs), screamer (alerts, rallies, speeds allies) |
| Ranged | spitter > archer > horseback archer (endless) |
| Boss | Gravewarden and later bosses |

## Class shares per week (count in brackets)
| Wk | Tier (count) | Soldier | Cavalry | Tank | Commander | Ranged | Notes |
|---|---|---|---|---|---|---|---|
| 1 | H0 (15) | 100% | | | | | walkers only |
| 2 | H1 (35) | 70% | 30% runners | | | | armored, miners in soldier |
| 3 | H2 (55) | 55% | 20% runners | | | 25% spitters | |
| 4 | H2 (65) | 45% | 15% (half runners, half vanilla riders; runners start fading) | 25% bloaters | | 15% spitters | |
| 5 | H3 (80) | 35% | 10% riders, no runners left | 35% brute+bloater | 10% screamers | 10% | |
| 6 | H4 (110) | 20% | 25% fused steed riders + first warband lancers | 25% | 15% captains+screamers | 15% | |
| 7 | H5 (140) | 20% | 25% | 30% incl 1-2 juggernauts | 10% | 15% | |
Runners fade out: gone by week 5, once riders exist. Boss class: only dens (and optionally a night boss at week 7: question 1).

## Endless (week 8+): shares stay as week 7, each class moves up ITS OWN ladder (one rung per two endless weeks), no mob count growth
| Class | Drift |
|---|---|
| Soldier | walker > armored > heavy soldier |
| Cavalry | rider > armored rider > fused steed > warband lancer (bigger groups per rung) |
| Tank | bloater/brute > juggernaut |
| Commander | captain tiers (more buff, bigger squads), screamers unchanged |
| Ranged | spitter/archer standing > horseback archer |
Stat drift per endless week: HP x(1+0.10 n) no cap; armor +1 per 2 weeks; damage resistance +2% (cap 60%); damage +4% (cap +60%). Den mobs cap at week 7 (draft 12).

## Questions
1. Does a Boss class mob join night hordes (suggest: a single boss on week 7 and every third endless week) or stay den-only?
2. You said walkers become heavies. I put "heavy soldier" as a Soldier rung so class shares stay fixed. Or do you want Tank share to grow instead?
3. Is bloater a Tank (my choice, siege tank) or Ranged/utility?

---
# Update (draft 14): Breacher class, bosses parked, no diggers (Aleksey 2026-12-16)
- **Boss class is out of night hordes** and parked until much later (after many rebalances). Dens keep their own boss. Draft 13 question 1 closed.
- **Soldier ladder:** walker > armored walker > **heavy soldier** (walkers upgrade to armored walkers, named heavy soldiers).
- **New class: Breacher (rare, 5-15% of a night).** Anti-structure specialists. Bloater = low-HP suicide bomber that hits structures hard (draft bomb values stay, HP lowered to ~20), multiple speeds (slow bloater now, faster later, mounted bloater much later). Miner: breaks blocks; upgrades to **driller** (rare). No "digger" mob or tunnelling theme yet: the "Diggers" theme is dropped.
- **Tank class** is now brute and juggernaut only (bloater moved out).
- Classes: Soldier, Cavalry, Tank, Commander (utility), Ranged, Breacher. Boss parked.

## Class shares per week (count)
| Wk | Tier (count) | Theme | Soldier | Cavalry | Tank | Commander | Ranged | Breacher |
|---|---|---|---|---|---|---|---|---|
| 1 | H0 (15) | Shamblers | 100% | | | | | |
| 2 | H1 (35) | Rush | 65% | 25% runners | | | | 10% miners |
| 3 | H2 (55) | Acid rain | 50% | 20% runners | | | 20% spitters | 10% (miners + first bloaters) |
| 4 | H2 (65) | Bloat night | 45% | 15% | | | 15% | 25% (bloaters, miners) |
| 5 | H3 (80) | Heavies | 35% | 10% riders | 25% brutes | 10% screamers | 12% | 8% |
| 6 | H4 (110) | Warband | 20% | 25% fused riders + first lancers | 20% | 15% | 12% | 8% |
| 7 | H5 (140) | Juggernaut | 20% | 25% | 25% (1-2 juggernauts) | 10% | 12% | 8% |
Week 4 Bloat night is the one night where breachers are common (25%), because it is the theme. Runners fade out by week 5 as riders arrive.

## Endless ladders, one rung per two endless weeks (shares stay as week 7)
| Class | Drift |
|---|---|
| Soldier | walker > armored > heavy soldier |
| Cavalry | rider > armored rider > fused steed > warband lancer |
| Tank | brute > juggernaut |
| Commander | captain tiers, bigger squads |
| Ranged | standing > horseback archer |
| Breacher | miner > driller; bloater faster variants, mounted bloater later |
Stats and caps unchanged (HP no cap; resistance cap 60%; damage cap +60%); den mobs cap at week 7.

## Questions
1. Week 4 Bloat night at 25% breachers: ok, or keep breachers under 15% always?
2. Mounted bloater: later, after cavalry exists (my default, endless).

---
# Update (draft 15): class shares APPROVED for first tests (Aleksey 2026-12-16)
Draft 14 class share table, including 25% breachers on week 4 Bloat night, is approved for first playtests. Shares per class get divided further (per mob type) after a few tests. No build until Aleksey says go.

---
# Update (draft 16): death-to-zombie, Bandoleer, ammo stacks, melee/combat research (Aleksey 2026-12-17). PLANNING ONLY
Nothing built. alekseyshordes owns all of this because The Hordes is dropped.

## 1. Die to a zombie = become a zombie holding your items (KEEP)
- Own implementation in alekseyshordes (`infection/` package): on player death where the killer is a horde/den zombie (or the player was infected, Triage antibiotics still cure), cancel item drop, spawn a "Revenant" Blighted zombie at the death spot carrying the whole inventory (main, armor, offhand, Curios if any) in its own NBT, name tag with player name. Killing it drops everything. Zombie-hit infection (chance per hit, timer, cure = antibiotics) also owned here; check how it interacts with Triage's own infection before building.
- Design questions: (a) does the Revenant despawn? Suggest never while items are inside, persist across chunk unload. (b) Does it hunt the base, or lurk where you died? (c) Stronger than a normal zombie by horde tier? (d) Safety: leave a compass/death marker in chat; protect against item loss on server crash (store in SavedData, not only in entity NBT). (e) Dying to a horde-night zombie inside base: Revenant spawns inside the walls, intended? (f) Gravestone-style mods would conflict; do not add one. (g) Keep-inventory gamerule off. (h) Team mate can recover for you; spectator-loss rule is separate.

## 2. Bandoleer (new item, ammo box)
- Right-click opens a 5-slot container (item-held inventory via data component, same pattern as a shulker-style container menu). Shift-click/hoppers do not apply (it is an item).
- Allowed contents: only `tacz:ammo` items (check by item, not tag, since all TaCZ ammo is one item with an AmmoId component). Optional: slot i accepts any caliber (default) vs one caliber per slot (more "bandolier"-like, less fiddly with inventory). Default: any caliber.
- TaCZ interaction: TaCZ reloads from the player inventory only. Options: (A) Bandoleer is plain storage, the gun still reloads only from main inventory (simple, clean, no TaCZ code touched); (B) while the Bandoleer is in a Curios/belt slot or hotbar, our mod exposes its ammo to TaCZ reload (needs a mixin or TaCZ's ammo-supply API; check TaCZ's `IAmmoBox`/ammo-box item interface, since TaCZ already has an ammo box concept; to verify via Remote Control on the jar). Recommend start with (A), then B if TaCZ's API allows.
- Capacity: 5 slots x doubled stacks (120) = 600 rounds of one caliber. Tier idea: T1 leather bandoleer (5 slots, craftable early), later upgrade tiers only if wanted (not now).
- Crafting: leather + string + iron nuggets, hand craftable (the fallback rule: basic ammo stays hand-craftable).
- Needs a placeholder texture + model now; final art via Gemini later.

## 3. Double ammo stack sizes
- TaCZ ammo is ONE item (`tacz:ammo`) whose stack size comes from the ammo definition (`stack_size`, default 60) in the gun pack index (UNVERIFIED from here; I could not reach TaCZ's field docs, confirm on the jar via Remote Control).
- Ways without touching a jar, best first:
  1. Own gun-pack override: ship `config/tacz/alekseyshorde_pack/` (pack data, not a mod jar) with re-declared ammo index entries (`stack_size` 120) for every ammo id. Needs the pack load order to override the default pack; verify.
  2. KubeJS `ItemEvents.modification` max stack size on `tacz:ammo` (may be ignored if TaCZ's item overrides `getMaxStackSize`; test).
  3. Own mod mixin on the ammo item (works regardless, but we maintain it across TaCZ updates).
- Related: TaczAttributeAdd (LGPL-3.0, NeoForge 1.21.1) is for gun stats only, not stacks.
- Ammo recipe yields may need to be re-looked at once stacks double.

## 4. Gameplay direction: looter shooter, melee secondary
- Guns are primary, melee is a backup, not a build. Consequence: avoid a mod that makes melee deeper than guns (souls-like).

## 5. Melee and combat mods on NeoForge 1.21.1 (research, from web pages seen 2026-12; verify versions on Modrinth before adding)
| Mod | What | License | Fit |
|---|---|---|---|
| Better Combat | Swing animations, real hit boxes, combos, sweeping rework. Fabric/Forge/NeoForge 1.21.1, data-driven weapon attributes | All Rights Reserved (free to use, we do not edit or redistribute the jar) | Light touch, melee feels good without a new system. Best fit for a gun-first pack. |
| Epic Fight | Souls-like combat overhaul, skills, new mob behavior; client AND server | GPL-3.0-or-later | Too big: changes player model, mob AI (could clash with our Swarm AI and GeckoLib Blighted models). Not recommended. |
| ReArm: Combat Overhaul | Rebalances weapons, armor, enchants, extensive config; NeoForge 1.21.1, updated recently | MIT | Option if we want stat/balance changes without animation changes. |
| Simply Swords | Many weapon types, loot-only unique weapons; 1.21.1 NeoForge unconfirmed | custom | Good for loot-only weapons, check NeoForge support. |
| Cortes Combat | NeoForge-only weapon/enchant/hunger overhaul, few users (0 stars) | GPL-3.0 | Risky, tiny project; skip. |
- Recommendation: **Better Combat** (+ weapon data we write for a handful of loot weapons) as the one combat mod. ReArm is the alternative if you want balance more than animation. Skip Epic Fight. Compatibility with TaCZ and Triage is untested; first test in a dev instance.

## 6. TaCZ bayonets (what I could and could not verify)
- Verified (guide page): pressing the melee key (V) does a gun melee strike or bayonet thrust, using the gun's `melee` reach and cooldown plus any bayonet attachment bonuses. 
- NOT verified: exact damage numbers, which attachment slot/ids, and the data fields. TaCZ docs were not reachable from the cloud session.
- From memory of TaCZ's data model, unconfirmed: gun data has a melee section (default melee, reach, cooldown), and bayonets are attachments or built-in gun data with their own melee values. Different bayonets with different stats would then be separate attachment definitions in a gun pack (data, not a jar edit), each its own item id with a rarity tag.
- Plan: via Remote Control on God_Shmit, read the TaCZ jar's default pack JSON for a bayonet-capable gun and a bayonet attachment, then confirm fields.
- Idea once confirmed: named loot-only bayonets (e.g. "Rusted", "Surplus", "Tempered", "Warden's") with fixed stats and rarity colour, found only in towns/dens (matches the no-random-rolls rule), crafted base bayonet at the workbench. Needs: our own gun pack with the attachment JSON, lang, textures, and loot tables (KubeJS or alekseyshordes). Ranks as a tooltip colour plus a `rarity` tag.

## Open questions for Aleksey
1. Revenant: persists until killed, hunts base or lurks at death spot?
2. Bandoleer: any caliber per slot (default), or one caliber per slot? Start as plain storage (A) or push for reload-from-bandoleer (B)?
3. Combat mod: Better Combat (recommended) or ReArm or none?
4. Bayonets: want a loot-only named set at 3-4 rarity ranks (after I verify the data fields)?

---
# Update (draft 17): TaCZ ammo-type addons (research, Aleksey 2026-12-17). PLANNING ONLY
Sources: mod pages read 2026-12; not tested with TaCZ 1.2.x in this pack. Verify versions before adding.

| Mod | What | 1.21.1 NeoForge | License | Notes |
|---|---|---|---|---|
| TacZ: Caliber Ammo (Tonywww2, repo Tacz-Ammo-Reload) | Ammo overhaul: damage, armor pen, headshot mult, recoil, velocity, pellets live ON the ammo. FMJ, JHP, AP, tracer, buckshot per caliber. 37 calibers, 207 variants, datapack-driven (no new items). Mixed magazines fire in load order. Gun Smith Table recipes per variant | Yes | All Rights Reserved | Best fit for progression: variants are data, so we can retune stats and recipes by datapack override and gate by tier. No HE seen. |
| DoxAmmo (TaCZ) (Doxa97) | FMJ, HP, AP, incendiary, shotgun pellets, custom magazines (ordered queue of rounds), bullet-resistant vests, per-body-part damage. Stats in hot-editable `ammo_config.json`. Needs DoxCore, DoxEffect, TACZ, GeckoLib | Yes (2.x) | Not stated (treat as ARR) | Per-part damage and armor overlap with Triage body system, likely conflict. Dependency chain is big. Skip unless we drop Triage-style limb tuning. |
| GunsmithLib Standard Ammo Library | Ammo variants incl built-in high explosive, poison/burn debuffs, homing, distance-scaling, "slicer" | Only 1.20.1 listed, NOT confirmed 1.21.1 | GPL-3.0 | Only source of HE found. Not usable for us unless a 1.21.1 build exists. |
| [TaCZ] Endless Ammo Refabricated | 52 extra calibers | NeoForge 21.1 but needs an unofficial TaCZ port | GPL-3.0 | Skip (different TaCZ build, caliber bloat). |
| TaczAttributeAdd | gun stat attributes | Yes | LGPL-3.0 | Stats only, not ammo. |

## How it fits (our pack)
- High explosive does not exist as a ready 1.21.1 mod; build our own HE ammo in alekseyshordes (explosion through our `BlockDamage` so it hurts structures; costly, late tier, Breacher/den counter). Needs TaCZ's ammo effect hook, to verify on the jar.
- Tier ladder idea (ammo chain, fits "endgame limit = ammo automation"): H0-H1 FMJ basic, H2 hollow point (more vs unarmored Soldier, weak vs armored/heavy), H3 armor piercing (needed vs armored/brute/juggernaut), H4 incendiary/tracer, H5 HE (rare, expensive, Breacher/structure use). Counter-play with our classes: HP vs armored soldiers, AP vs tanks, HE vs crowds and bosses.
- Basic ammo stays hand-craftable (fallback rule). Higher variants crafted via the Create sequenced-assembly chain, never loot-only, but rare components can come from town/den loot.
- Stack size doubling (draft 16) applies to variants too; with 200+ variants, the override pack must cover all of them, another reason to set it per caliber from our own pack.
- Bandoleer (draft 16) accepts all variants; mixed magazines are TaCZ-side, not ours.
- Recommendation: start with TacZ: Caliber Ammo, since it is data-driven and gives FMJ/JHP/AP with no new items; write our own small HE and incendiary variants as datapack/own-mod ammo. Skip DoxAmmo (overlaps Triage) and the 1.20-only libraries.
- Caveat: Caliber Ammo is ARR; fine to use and configure, never edit or redistribute the jar (project rule).
- Question: which variants do you want at launch (FMJ, hollow point, AP only, or add incendiary/HE from our own mod)?

---
# Update (draft 18): re-scope ammo research after Aleksey's screenshot (2026-12-17). PLANNING ONLY
Screenshot: base "TAC Zero Default Pack" already ships "Overpressure Recoil Shell" (shotgun shell attachment: + Recoil Propulsion, + Damage, + Vertical Recoil, - Hipfire/Aim Inaccuracy, + Knockback; "Press [Shift] to see the support guns"). So the draft 17 premise (special ammo needs an addon) is partly wrong.

## What TaCZ 1.2.0 itself adds (from the 1.2.0 changelog on Modrinth)
- **Ammo modification attachment** is a new attachment type: the Overpressure Recoil Shell is the example. It is an attachment (not a separate ammo variant): per-gun compatibility ("support guns" list), stat modifiers shown with +/- in the tooltip. Same modifier system as other attachments (damage, recoil, inaccuracy, knockback...), so it is data-driven and should be addable via our own gun pack (to verify).
- **Ammo storage:** Iron, Gold, Diamond Ammo Storage blocks (bigger capacities, upgrades, portable, quick transfer to and from ammo boxes) and TaCZ ammo boxes. **This overlaps our Bandoleer** (draft 16): see below.
- Ammo unloading (Alt+R), ammo counters on sights, new .300 BLK, JEI queries for compatible attachments/ammo.
- NOT in the changelog: any built-in FMJ/hollow point/AP/HE variants. I found no evidence the default pack has them; the default pack's full ammo and ammo-attachment list is UNVERIFIED (no jar access from the cloud). Read it via Remote Control on God_Shmit (list `data/tacz/index/ammo/*`, attachments of the ammo-mod type, and the supported-gun lists).

## Consequences for the plan
1. **Bandoleer vs TaCZ ammo box:** check what TaCZ's ammo box already does (hand-held, holds ammo, quick transfer). If it already holds ammo and reloads work from it, the Bandoleer may be redundant or better built as a re-skin/variant (5 slots, belt-slot item, our crafting tier) on TaCZ's own ammo-box API. Do not build until the ammo box is inspected.
2. **Ammo types by tier:** two layers now: (a) ammo-modification attachments already in TaCZ (Overpressure-style): tradeoff stats, applied to a gun, good for loot variants and tier gating; (b) true per-round variants (FMJ, hollow point, AP, HE) which TaCZ does not appear to ship, and where TacZ: Caliber Ammo (ARR, datapack-driven, 207 variants) still adds the value. We could instead write our own 3-4 variants as data in our gun pack and skip the addon (less dependency, full tier control, matches our ammo chain); Caliber Ammo is the shortcut if we want breadth fast.
3. **Our own additions (data in our gun pack, no jar edits):** ammo-mod attachments for the loot-only/ranked idea (like the bayonet idea in draft 16): e.g. hollow point shell, armor-piercing slug, incendiary, HE. Found while exploring, fixed stats, no random rolls.
4. Stack doubling still applies to the base ammo (verify `stack_size`).

## Next step when Aleksey says go (read-only, via Remote Control)
Open the TaCZ 1.2.x jar's default pack on God_Shmit and list: ammo ids and stack sizes, ammo-mod attachments with stats and support lists, ammo box item and its API, bayonet fields. Then decide: own variants vs Caliber Ammo vs nothing extra.

---
# Update (draft 19): 100–200m red-highlighted wave spawns, bright yellow blight pustules & dark glow, Horde HUD tab, and TaCZ 1.2.0 verification (Aleksey 2026-12-17). PLANNING ONLY

## 1. Wave Spawn Distance (100–200 blocks) & Red Directional Highlight
- **Spawn ring:** waves spawn **100–200 blocks** from each team's nearest defense block (replaces 40–70 blocks in draft 2).
- **Red highlight on spawn:** when a wave spawns, `horde_night` Blighted mobs highlight with a **red glowing outline** (`Glowing` effect/flag + `BlightedZombie.getTeamColor()` returning bright red `0xFF2222`, no Scoreboard team pollution needed) so defenders immediately see the direction each wave is coming from through darkness and terrain. Default proposal: 15–20 s directional highlight on wave spawn (or active while >50 blocks out) so the red outline marks incoming direction at range without washing out the mobs' emissive pustules and acid glow up close (to confirm).
- **Engine requirements for 100–200 block spawns:**
  1. `ModEntities`: raise `BlightedZombie` `.clientTrackingRange(8)` (128 blocks) to `.clientTrackingRange(14)` (**224 blocks**) so clients receive and render distant wave mobs, red outlines, and glowmasks across the entire 100–200 block ring.
  2. Despawn guard: `horde_night` mobs must set `PersistenceRequired` / `removeWhenFarAway = false` so vanilla's >128-block instant monster despawn never deletes incoming waves.
  3. Chunk ticking: spawn ring must stay within entity-ticking chunks (clamp to loaded ticking chunks, briefly ticket spawn-corridor chunks, or ensure pack/test-world `simulation-distance >= 13` = 208 blocks) so mobs at 160–200 blocks do not freeze.
  4. `Swarm` long-range march: extend `horde_night` tracking past `GROUP_RADIUS = 64` out to 224 blocks using budgeted ~24-block hop waypoints toward the target defense block, handing off to normal `FRONT` / `PACK` / `SIEGE` roles inside 64 blocks to stay under the 16 ms/tick budget.

## 2. Night Visibility: Bright Yellow Blight Pustules & Spitter/Bloater Emissives
- **Bright yellow pustules on ALL Blighted mobs:** in `tools/mob-models/lib.js` and `mobs.js`, shift `PAL.blightGlow` from dim orange (`#e8641e`) to **vivid bright blight-yellow** (`#ffe838` / `#ffd21f` / `#fff570`), expand `blightSpots` from single-pixel dots into multi-pixel glowing yellow pustule clusters, and ensure every Blighted unit (`walker`, `runner`, `armored`, `miner`, `spitter`, `brute`, `bloater`, `screamer`, `captain`, `juggernaut`) has unmistakable bright yellow fullbright pustules (`AutoGlowingGeoLayer` `*_glowmask.png`) visible from all angles in the dark.
- **Spitters & Bloaters glow extra bright in the dark:**
  - **Spitter:** fullbright emissive swollen throat sac, glowing split-jaw/mouth interior, glowing acid drip, glowing back pustules, plus bright yellow blight pustules.
  - **Bloater:** fullbright emissive 3x3x3 pustule bulbs (replacing mostly dark-brown bulbs with 2 glow pixels) + large glowing belly pustule clusters and seams that flare even brighter during the 1.5 s pre-burst fizz telegraph.

## 3. Tabbed HUD: `Defenses` Tab + `Horde` Tab
- Convert `DefenseHudOverlay` (`DefenseStatusPayload` / `HudState` + new `HordeStatusPayload`) into a **tabbed left-side HUD panel** (`Defenses` | `Horde`, toggleable via keybind, auto-badging on wave start or defense hit):
  - **`Defenses` tab:** existing Home Block and placed Refractory health bars + under-attack blink/banner.
  - **`Horde` tab:**
    - **Horde Tier & Week:** current **`H` tier** (`H0`–`H5`, or `ENDLESS +n`), Week number, and current Phase (`CALM`, `WARNING`, `HORDE NIGHT`, `DAWN`).
    - **Progress Bar:** visual progress bar tracking horde night / wave clear completion.
    - **Wave Counter:** `Wave X / Y` (e.g., `Wave 2 / 3`, plus next-wave timer between waves).
    - **Zombie Counter (per wave):** zombies remaining / total in the current wave (plus active/queued count when at the 60-live cap, and total night remaining).
    - **Additional Horde Info:** active or upcoming **Theme** (shown from `WARNING` onward), countdown to next Blood Moon during `CALM`/`WARNING`, compass direction of the latest spawned wave (`N`, `NE`, `E`, ...), and active endless stat-drift/modifier summary in Week 8+.

## 4. Verified TaCZ `1.2.0-hotfix2` Upstream Facts & Aleksey's Decisions
Inspected directly from upstream tag `MCModderAnchor/TACZ` `1.2.0-hotfix-neoforge-mc1.21.1` (matching `tacz-neoforge-1.21.1-1.2.0-hotfix2.jar`):
1. **Ammo variants — DECIDED: keep base TaCZ 1.2.0 as-is for now (no `TacZ: Caliber Ammo`).** Base `tacz_default_gun` already includes six `"type": "extended_mag"` ammo-modification attachments: `ammo_mod_fmj`, `ammo_mod_hp` (hollow point), `ammo_mod_i` (incendiary), `ammo_mod_he` (high explosive), `ammo_mod_slug`, and `ammo_mod_overpressure_recoil`.
2. **Ammo stack doubling — VERIFIED:** `AmmoItem.verifyComponentsAfterLoad` sets `DataComponents.MAX_STACK_SIZE` from `data/tacz/index/ammo/<caliber>.json` (`stack_size`, e.g., `9mm = 60`, `12g = 36` across 23 calibers), overwriting KubeJS `ItemEvents.modification`. Override via custom TaCZ gun pack or component hook.
3. **TaCZ built-in Ammo Boxes (`IAmmoBox`) — VERIFIED (Bandoleer decision pending Aleksey's call after explanation):**
   - Base TaCZ ships craftable **Iron (`Level 0`), Gold (`Level 1`), and Diamond (`Level 2`) Ammo Boxes** (`7 planks + 1 iron/gold/diamond`) holding `stack_size * AmmoBoxStackSize (default 3) * (Level + 1)` rounds of **one caliber** (3x / 6x / 9x stacks — i.e., 180 / 360 / 540 rounds of 9mm at default stacks, or 360 / 720 / 1,080 once stacks double).
   - Bundle-style cursor right-click deposits/withdraws ammo; `ModernKineticGunScriptAPI` **already reloads guns directly from any `IAmmoBox` in the player's inventory**; and TaCZ 1.2.0 adds **Iron / Gold / Diamond Ammo Storage blocks** (`216 / 432 / 864` stacks) for instant base refill/unload of ammo boxes.
4. **Revenant (death-to-zombie) — DECIDED:** **lurks at the death spot and never despawns** while holding the player's items (backed by `SavedData` for crash safety).
5. **Melee & Bayonets — DECIDED: YES.** Add **Better Combat** (`mr better-combat`) + 3–4 ranked loot-only named bayonets (*Rusted*, *Surplus*, *Tempered*, *Warden's*) in our custom TaCZ gun pack (`"type": "muzzle"` attachments using TaCZ's verified `"melee"` block: `distance`, `range_angle`, `cooldown`, `damage`, `knockback`, `prep`, `effects`).

## Remaining Quick Confirmations Before Build
1. **Bandoleer vs. TaCZ Ammo Boxes:** use TaCZ's built-in Iron/Gold/Diamond Ammo Boxes (+ Ammo Storage blocks), or still build a 5-slot multi-caliber Bandoleer implementing `IAmmoBox`?
2. **Red wave highlight duration:** ~15–20 s pulse on wave spawn (or active while >50 blocks out so yellow pustules/acid glow pop up close), or stay red all night?

---
# Update (draft 20): Bandoleer dropped, group march to compound edge, and 15s + last-20 red highlight (Aleksey 2026-12-17). PLANNING ONLY

## 1. Bandoleer Dropped
- **DECIDED:** Drop the custom Bandoleer item. We rely on TaCZ 1.2.0's built-in craftable **Iron / Gold / Diamond Ammo Boxes** (direct gun reload via `IAmmoBox`, bundle-style load/unload) paired with **Iron / Gold / Diamond Ammo Storage blocks** at base, plus our planned ammo stack-size doubling.

## 2. Red Wave Highlight Timing (DECIDED)
- **Wave arrival reveal:** Newly spawned wave mobs highlight in **bright red** (`Glowing` + red `BlightedZombie.getTeamColor() = 0xFF2222`) for the **first 15 seconds (`300 ticks`)** after each wave spawns at 100–200 blocks. After 15 s, the red outline turns off so dark silhouettes, bright yellow blight pustules, and glowing Spitters/Bloaters dominate mid/close-range night visibility.
- **End-of-night cleanup reveal:** Once all queued waves/spawns are out and the **last 20 remaining `horde_night` zombies** are left alive (`alive <= 20`), the **red highlight pops back on** for all remaining horde zombies until killed or burned at dawn so defenders can quickly track down stragglers.

## 3. Group Pathfinding Until Close to Base & Compound-Edge Detection
- **Current codebase state:** `DefenseRegistry` only stores point coordinates of placed `Home Block` and `Refractory` blocks (no explicit compound bounding box), **but** `BreachPathfinder.findSiege` already searches **backwards** (flood-filling outward from the interior target until it must break through an enclosing wall). The first step with non-empty `breaks` on that reversed route already identifies the **outer wall of a sealed compound**.
- **New `CompoundPerimeter` + Two-Stage Group March (`Swarm` / Director):**
  1. **Detecting the compound edge:** Group a team's nearby placed defense blocks (`Home Block` + `Refractories`) as the compound core, and run a cached perimeter probe (combining the outer hull of placed defense blocks + backward `BreachPathfinder` flood-fill / radial wall scan from the defense blocks along the wave's approach angle, invalidated only when nearby blocks break/place) to locate the **outer compound wall / perimeter point** facing the wave (falling back to the outermost defense block if built in the open with no walls).
  2. **Stage 1 — Long-Range Shared Group March (`100–200m` -> `~12–16 blocks outside compound edge`):** The wave computes **one shared corridor/waypoint chain** from its spawn sector to a staging point ~12–16 blocks outside the detected compound edge. All mobs in the wave follow that single shared group path with light lateral spacing (`Role.MARCH` / `PACK`, throttled AI every 20 ticks, zero per-mob A* searches across open ground).
  3. **Stage 2 — Close-In Compound Assault (`<= 12–16 blocks from compound edge`, or on wall contact / player sight):** Only once right outside the compound perimeter do mobs split into close-in combat roles — `SIEGE` / Breachers (Bloaters, Miners, Brutes) converging on the outer perimeter breach point, Spitters/Archers taking firing positions, and `FRONT` / `PACK` engaging defenders or pouring through breaches.

## Status: All Planning Questions Closed
Ready to execute in small PR waves when Aleksey says **go**.
