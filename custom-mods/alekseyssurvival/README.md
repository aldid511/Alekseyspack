# Aleksey's Survival

Your body, without a treatment screen: hearts, seven body parts, bleeding, broken legs, lost parts, being knocked down, medicine, and the stress and infection bars. NeoForge 1.21.1, needs no other mod.

- Every number is in `config/alekseyssurvival.toml`.
- Other mods plug in through `SurvivalHooks` (what counts as light, armor tiers, waking a horde) and through tags: `alekseyssurvival:infects`, `infects_a_little`, `heavy_hitters` (entities), `seats` (blocks).
- Keys: X sits down, K shows your body.
- `/survival` holds the test commands; `/survival selftest` checks the whole body with a pretend player and works on an empty server.
- Recipes and loot for the medicines are not in this mod. In the horde pack, `scripts/gen-med-recipes.py` writes them.

Later pieces have marked places: acid, broken arms, concussion and pain (`body/Hits`, `Body.State`), the fog and the boss's voice (`Infection.add` with a cap), top herbs and the nerve injector (`med/Med`).
