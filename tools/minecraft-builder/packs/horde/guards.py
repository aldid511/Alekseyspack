"""Puts sleeping zombies on guard at the loot. Shared by every kit of the horde pack (landmarks, towns, cities, builder).

A design only says how many zombies sleep where. post() then sees to it that no container is free to take: a zombie that
guards nothing moves over from the same floor, and only if there is none a new one is added. It draws from its own
random numbers, so the design around it stays the same block for block.

How close they stand decides how a room can be looted (sleep/Sleepers.java: a sneaking player wakes them from 3.5
blocks, a walking one from 7, a sprinting one from 10). Weapons have two guards, one right beside the crate: that takes a fight. Medicine has
one beside it. Food and tools have one across the room, so a player who sneaks can get away with them.
"""
import math, random

WEAPONS, MEDICAL, OTHER = 2, 1, 0
RINGS = {WEAPONS: ((1, 3), (2, 6)), MEDICAL: ((2, 4),), OTHER: ((4, 6),)}   # walking distance from the container, per guard
REACH = 6
# A small place keeps fewer sleepers, so the fight matches what is in it. keys = the containers its design places.
SMALL_HOME = (3, lambda keys: max(2, keys + 1))           # town houses and little shops: (at most this many keys, sleepers kept)
SHOP = (99, lambda keys: keys + 1)                        # shops of any size in towns
SMALL_LANDMARK = (7, lambda keys: 2 * keys + 6)           # checkpoint, church, gas station...; bigger places keep all
SPACE = 2           # two sleepers never stand closer than this
FETCH = 20          # a zombie is moved at most this far, and only on its own floor
VALUE = {'weapons': WEAPONS, 'medical': MEDICAL,
         'ammo_box': WEAPONS, 'rifle_case': WEAPONS, 'military_crate': WEAPONS, 'ordnance_crate': WEAPONS, 'gun_safe': WEAPONS,
         'medical_chest': MEDICAL, 'medicine_cabinet': MEDICAL}
CONTAINERS = {'supply_crate', 'parts_crate', 'ration_crate', 'cooler', 'kitchen_cabinet', 'fridge', 'tool_chest', 'dresser',
              'filing_cabinet', 'duffel_bag', 'trash_pile'} | (set(VALUE) - {'weapons', 'medical'})


def loot(cells):
    """{position: value} of every container in {position: (id, properties)}. Two-block containers count once."""
    out = {}
    for p, (name, props) in cells.items():
        i, props = name.split(':')[-1], dict(props)
        if name.startswith('alekseyshordes:') and i in CONTAINERS and props.get('part') != 'right':
            out[p] = VALUE.get(props.get('kind', i), OTHER)
    return out


def around(p, stand):
    """{cell: steps} of the floor within REACH steps of a container. Walls and closed doors end it, so it is the same room."""
    x, y, z = p
    todo = [(x + a, y + b, z + c) for a, c in ((1, 0), (-1, 0), (0, 1), (0, -1)) for b in (0, -1, 1)]
    seen = {q: 1 for q in todo if stand(*q)}
    todo = list(seen)
    for q in todo:
        if seen[q] >= REACH: continue
        for a, c in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            for b in (0, 1, -1):
                n = (q[0] + a, q[1] + b, q[2] + c)
                if n not in seen and stand(*n):
                    seen[n] = seen[q] + 1
                    todo.append(n)
    return seen


def post(cells, stand, sleepers, seed=1):
    """cells: the design's blocks. stand(x, y, z): is this a free floor cell? sleepers: the cells they sleep in now.
    Returns (moved, added): {index in sleepers: (cell, yaw)} and [(cell, yaw)]."""
    rng = random.Random(f'guards {seed} {len(cells)}')
    at, busy, moved, added = list(sleepers), set(), {}, []
    boxes = loot(cells)
    on_box = lambda c: cells.get((c[0], c[1] - 1, c[2]), ('',))[0].split(':')[-1] in CONTAINERS      # nobody sleeps on top of one
    for p in sorted(boxes, key=lambda p: (-boxes[p], p)):
        room = {c: d for c, d in around(p, stand).items() if not on_box(c)}
        here = sorted((room[c], i) for i, c in enumerate(at) if c in room)
        for near, far in RINGS[boxes[p]]:
            own = next((i for d, i in here if d <= far), None)      # one guard may watch several containers
            if own is not None:
                here = [h for h in here if h[1] != own]
                busy.add(own)
                continue
            taken = lambda c: any(abs(c[0] - o[0]) + abs(c[2] - o[2]) < SPACE and abs(c[1] - o[1]) < 2 for o in at)
            spots = sorted(c for c, d in room.items() if near <= d <= far and not taken(c)) or sorted(c for c in room if not taken(c))
            if not spots: break
            c = rng.choice(spots)
            yaw = round(math.degrees(math.atan2(-(c[0] - p[0]), c[2] - p[2])) / 45) * 45.0     # its back to the loot
            idle = [(abs(o[0] - c[0]) + abs(o[2] - c[2]), i) for i, o in enumerate(at) if i not in busy and abs(o[1] - c[1]) <= 1]
            idle = [t for t in idle if t[0] <= FETCH]
            if idle:
                i = min(idle)[1]
                at[i] = c
            else:
                i = len(at)
                at.append(c)
            busy.add(i)
            if i < len(sleepers): moved[i] = (c, yaw)
            else: added.append((c, yaw))
    return moved, added


def thin(cells, sleepers, small):
    """Indices of the sleepers a small place keeps: round by round each container, weapons first, takes its nearest.
    small = SMALL_HOME or SMALL_LANDMARK. Everything is kept in a place with more containers than that."""
    boxes = loot(cells)
    most, budget = small
    keys, left = len(boxes), list(range(len(sleepers)))
    if not keys or keys > most or len(left) <= budget(keys): return left
    far = lambda i, p: abs(sleepers[i][0] - p[0]) + abs(sleepers[i][2] - p[2]) + 4 * abs(sleepers[i][1] - p[1])
    order, kept = sorted(boxes, key=lambda p: (-boxes[p], p)), []
    while len(kept) < budget(keys):
        for p in order[:budget(keys) - len(kept)]:
            i = min(left, key=lambda i: (far(i, p), i))
            left.remove(i)
            kept.append(i)
    return sorted(kept)


def unguarded(cells, stand, sleepers):
    """Containers in a room with no sleeper near them, for reports and tests."""
    return [p for p in loot(cells) if (room := around(p, stand)) and not any(c in room for c in sleepers)]
