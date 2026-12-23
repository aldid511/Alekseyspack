# Kit reference

All a designer needs. Do not read the kit's source. Start a file with `from ruin import *` and copy the shape of `example.py`.

**Rules:** x runs east, z runs south, the front is the highest z. y = 0 is the ground layer, y = 1 the first block above it. Facings are `'north' 'east' 'south' 'west'`. A block is a name (`'stone_bricks'`), a state (`B('oak_slab', type='top')`), a function `f(x, y, z)` or `AIR`. All ranges include both ends. `g.rng` is the only random source.

| Need | Call |
|---|---|
| New lot | `g = Grid(width, height, depth, seed)` |
| Pavement, one cell | `g.set(x, 0, z, *sidewalk(g, x, z))` |
| One block, a box, four walls | `g.set(x, y, z, b, role)`, `g.fill(x0, y0, z0, x1, y1, z1, b, role)`, `g.walls(...same...)` |
| Look, choose | `g.get(x, y, z)`, `g.empty(x, y, z)`, `g.pick(a, b, ...)` |
| Worn wall material | `mix(seed, 'bricks', ('granite', .2), ('andesite', .1))` |
| Walls, floors, ceilings | `shell(g, x0, z0, x1, z1, 0, wall, floors=2, corner=, floor=, h=3, band=)` returns the y of each floor, last one = roof |
| Window | `g.window(x, y, z, w, h, side, state)`, state `ok broken boarded bars`; optional `sill=`, `head=`, `shutters=` |
| Door | `g.door(x, y, z, facing, mat, hinge, open=True)`; for an open doorway fill 2 high with `AIR` |
| Stairs | `steps(g, x, z, facing, y, n, mat, width=2)`: n = storey height (h + 1); cuts the floor above |
| Sloped roof | `g.roof(x0, z0, x1, z1, y, axis, pitch, kind)`, then `g.build_roof('deepslate_tile', wall, footprint=[(x0, z0, x1, z1, y)])` |
| Furnish a room | `room(g, kind, x0, y, z0, x1, z1)`: living lounge kitchen kitchenette bedroom kids bath study storage garage hall dining |
| Single pieces | `g.furn(x, y, z, b)`, `g.seat(x, y, z, f)`, `g.table(x, y, z)`, `g.books(x, y, z, f, w, h)`, `g.counter(x, y, z, f, 'cdsof')`, `g.rug(x0, y, z0, x1, z1, colour)` |
| Text | big: `FONT['A']` (5 rows, 3 wide, `'1'` = filled); small: `g.sign(x, y, z, f, [lines], mat, colour)` |
| Outside | `car(g, x, 1, z, f, kind, paint, state)`, `dumpster(g, x, z, f)`, `g.tree(x, z)`, `g.bush(x, z)`, `g.fence_line(x0, z0, x1, z1, b)` |
| Must stay whole | `protect(g, x0, y0, z0, x1, y1, z1)` for stairs and vaults |
| Finish, always last | `return finish(g, rooms, cond, (x0, z0, x1, z1), top, loot=(...))` |

**Facings:** windows take the outward side. A door's facing is the way you walk going in. Furniture faces into the room. Stairs climb towards their facing. A car points towards its facing, (x, z) is its rear middle, it is 7 long and 3 wide.

**Values:** car kinds `sedan suv pickup van police`; paints `red blue white gray silver green tan yellow black`; states `ok rust wreck burnt`; roof axis `'x'` or `'z'` (the ridge), pitch 2 steep or 1 flat, kind `gable hip`; `FONT` has capitals without J and Q, digits, `+`, `-` and `!`, most are 3 wide: use `len(FONT[ch][0])`.

**Sizes:** plot 26 x 26, building 16 to 20 wide, 1 cell free at every edge, storeys 4 high (3 air, 1 floor). Vanilla Minecraft 1.21.1 blocks only.

**Roles** decide what damage can break: `wall roof glass floor furn trim ceil board door`. `core` never breaks.

**`rooms`** is a list of `(x0, y, z0, x1, z1)`, y = first air layer.

An outdoor lot (garden, playground, car park) may pass an empty list; `finish` then only adds loot, plants and litter.

**`finish`** adds the damage for `cond` (`looted overgrown burnt collapsed`), one supply crate per loot kind (`weapons medical food utility`), vines, plants, litter and skeletons. Do not write any of that yourself. Sleeping zombies are added later by the repo's generator, so never add them.

**Loot rules (done by the script):** a high spot only a ladder reaches usually gets a gun or ammo container (not in houses or collapsed buildings), and a container in a room whose roof and walls were blown away is downgraded.

**Climbs and puzzles:** a landmark should have an optional jump or climb with one good reward where it fits, more often the more dangerous the place is (`loot_danger_3` most, `_2` some, `_1` rarely). This loot is extra (`tools/structures/puzzles.py`).

**What makes it look good:** at least two wall materials, piers or cornices one block proud of the wall, a clear roof shape, a sign that says what it is. Not a plain box.

**Usual mistakes:** furniture blocking a doorway, stairs without `protect`, a room missing from `rooms`, signs or lamps left hanging in the air, a `facing` on a block that has none (slabs and full blocks such as `smooth_stone`; `sill=` and `head=` take any block name and are shaped for you), a long answer cut off in the middle of a line.
