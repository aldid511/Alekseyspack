# Brief template

One agent gets the whole batch: this page filled in, `KIT.md` and `example.py`. Nothing else.
Opus at medium effort for landmarks and showpieces, Sonnet at high effort for ordinary buildings.
First check whether another seed, condition, size or style of an existing design does the job.

---

Design these buildings for a ruined zombie-apocalypse city, Minecraft 1.21.1. Read only `KIT.md` and `example.py` in `tools/minecraft-builder/packs/horde/designs`.
Write one file per building, `designs/city/<name>.py`, with `def <name>(cond='looted', seed=1)` that returns `finish(...)`.

Plot: 26 x 26. Crates: 2-5.

| Name | What it is | Storeys | Must have | Loot |
|---|---|---|---|---|
| fire_station | brick fire station, two engine bays | 2 | hose tower, FIRE sign, bunk room | utility, medical |

Test all of them together from `designs/`:
`python3 check.py city/a.py city/b.py --plot 26x26 --sheet /tmp/batch.png`
It must end with PASSED. Look at the sheet at most twice for the whole batch. Fix only what fails or looks wrong.
Write no other files, use no git and start no agents. End with one line per building: name, passed or failed.

---

Afterwards: add the function to the lists in `tools/structures/gen_city.py`, run that script, and add the measured tokens to the table in the builder's README.
