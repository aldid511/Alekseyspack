"""Loot containers (ids and placing rules of the loot system). Loot rolls when opened, so never write items."""
from grid import B, DIRS, ORDER, turn

# The new containers are not in the released mod yet. While False they are written as the old supply crate,
# which every mod version has. Set True once the loot release is in the pack.
RELEASED = False
NBT = {'id': 'alekseyshordes:supply_crate'}
TWO_LONG = ('rifle_case', 'military_crate', 'ordnance_crate', 'parts_crate', 'dresser')
KIND = {'ammo_box': 'weapons', 'rifle_case': 'weapons', 'military_crate': 'weapons', 'ordnance_crate': 'weapons', 'gun_safe': 'weapons',
        'medical_chest': 'medical', 'medicine_cabinet': 'medical', 'ration_crate': 'food', 'cooler': 'food', 'kitchen_cabinet': 'food', 'fridge': 'food'}
# what belongs in which kind of building
SETS = {
    'house': ['kitchen_cabinet', 'fridge', 'medicine_cabinet', 'dresser', 'trash_pile'],
    'shop': ['parts_crate', 'ration_crate', 'filing_cabinet', 'trash_pile'],
    'clinic': ['medical_chest', 'medical_chest', 'medicine_cabinet', 'filing_cabinet'],
    'police': ['gun_safe', 'ammo_box', 'filing_cabinet', 'duffel_bag'],
    'military': ['military_crate', 'ammo_box', 'medical_chest', 'ration_crate', 'ordnance_crate'],
    'camp': ['duffel_bag', 'ration_crate', 'cooler', 'medical_chest'],
    'garage': ['tool_chest', 'parts_crate', 'cooler', 'trash_pile'],
}


def container(g, x, y, z, name, facing='south'):
    """One container looking towards facing. Two-long ones get their right half automatically."""
    if not RELEASED:
        g.set(x, y, z, B('alekseyshordes:supply_crate', kind=KIND.get(name, 'utility')), NBT)
        return
    wall = name == 'medicine_cabinet'
    props = dict(facing=facing, looted='false')
    if name in TWO_LONG:
        dx, dz = DIRS[turn(facing, 3)]
        g.set(x, y, z, B('alekseyshordes:' + name, part='left', **props), NBT)
        g.set(x + dx, y, z + dz, B('alekseyshordes:' + name, part='right', **props))
    else:
        g.set(x, y + (1 if wall else 0), z, B('alekseyshordes:' + name, **props), NBT)


def spots(g):
    """Indoor floor cells with a wall behind and free space in front: (x, y, z, facing)."""
    from grid import bid, is_air, is_full
    out = []
    for (x, y, z), b in g.cells.items():
        if not is_air(b) or not is_full(g.get(x, y - 1, z)) or all(is_air(g.get(x, y + i, z)) for i in range(1, 8)):
            continue
        for f in ORDER:
            dx, dz = DIRS[f]
            if is_full(g.get(x - dx, y, z - dz)) and (x + dx, y, z + dz) in g.cells and is_air(g.get(x + dx, y, z + dz)) \
                    and 'door' not in bid(g.get(x + dx, y, z + dz)):
                out.append((x, y, z, f))
                break
    return out


def stock(g, kind, count, rng):
    """Places up to `count` containers from SETS[kind] on free wall spots."""
    free = spots(g)
    rng.shuffle(free)
    taken = []
    for x, y, z, f in free:
        if len(taken) >= count:
            break
        if any(abs(x - a) + abs(z - c) < 3 and y == b for a, b, c in taken):
            continue
        name = SETS[kind][len(taken) % len(SETS[kind])]
        if name in TWO_LONG:
            dx, dz = DIRS[turn(f, 3)]
            if (x + dx, y, z + dz, f) not in free:
                name = 'trash_pile'
        container(g, x, y, z, name, f)
        taken.append((x, y, z))
    return len(taken)
