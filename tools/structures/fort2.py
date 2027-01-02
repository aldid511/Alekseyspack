#!/usr/bin/env python3
"""Detailed, tiered test fort. Writes the test_world:fort2_* functions (see balancing.md section 2 for the tiers).

  /function test_world:fort2_here_<tier>      build the fort around you, stocked for that tier
  /function test_world:fort2_turrets_<tier>   swap only the turrets of the nearest standing fort
Tiers: h0 h1 h2 h3 h4 h5 endless.   Run:  python3 tools/structures/fort2.py [--preview out.png]

Layout (x east, z south, y=0 is where you stand, the Home Block goes at 0,0,0):
  outer wall 49x49 with walkway, corner towers and a south gatehouse
  outer yard: medicine farm (west), workshop (east), power yard (north), barracks and storage (south)
  inner wall 27x27 with a north gate, so the way in is never straight
  inner yard: medbay (west), armory (east), kitchen, well, firing range
  keep 11x11, two floors: Home Block, supplies and two loadout lockers below, bunks and command above, turrets on the roof
"""
import argparse, json, os, re, shutil, sys

sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', '..', 'scripts'))
import gear

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', '..')
OUT = os.path.join(ROOT, 'custom-mods/alekseyshordes/src/main/resources/data/test_world/function')
AMMO_INDEX = os.path.join(ROOT, 'kubejs/data/tacz/index/ammo')

R, M, K = 24, 13, 5          # half sizes of the outer wall, inner wall and keep
WALL_H, INNER_H = 5, 6       # wall heights in blocks

# Turret spots in the order they are filled: (x, y the turret stands at, z, direction of the brass cogwheel).
# Every spot is on the outer face of its wall, so the turret can shoot straight down at the wall's foot.
SPOTS = [(R, 8, R, (-1, 0)), (-R, 8, -R, (1, 0)), (-R, 8, R, (1, 0)), (R, 8, -R, (-1, 0)),
         (0, 6, R, (1, 0)), (0, 6, -R, (1, 0)), (R, 6, 0, (0, 1)), (-R, 6, 0, (0, 1)),
         (M, 7, M, (-1, 0)), (-M, 7, -M, (1, 0)), (-M, 7, M, (1, 0)), (M, 7, -M, (-1, 0)),
         (K, 10, K, (-1, 0)), (-K, 10, -K, (1, 0)), (-K, 10, K, (1, 0)), (K, 10, -K, (-1, 0))]
MIDWALL = range(4, 8)        # indexes of the spots that carry the tier's second gun on H1 and H2
BACKROW = range(8, 16)       # inner wall and keep: long guns from H3 on

# gun id -> (ammo id, fire mode, magazine)
GUNS = {'glock_17': ('9mm', 'SEMI', 17), 'm9a4': ('9mm', 'SEMI', 17), 'm870': ('12g', 'SEMI', 5),
        'deagle': ('50ae', 'SEMI', 7), 'db_short': ('12g', 'SEMI', 2), 'ump45': ('45acp', 'AUTO', 25),
        'uzi': ('9mm', 'AUTO', 20), 'p90': ('57x28', 'AUTO', 50), 'm1014': ('12g', 'SEMI', 6),
        'ak47': ('762x39', 'AUTO', 30), 'm4a1': ('556x45', 'AUTO', 30), 'fn_fal': ('308', 'SEMI', 20),
        'mk14': ('308', 'SEMI', 10), 'rpk': ('762x39', 'AUTO', 40), 'svd': ('762x54', 'SEMI', 10),
        'pkm': ('762x54', 'AUTO', 75), 'm107': ('50bmg', 'SEMI', 10), 'ai_awp': ('338', 'SEMI', 5),
        'fn_evolys': ('308', 'AUTO', 75), 'hm50b': ('50bmg', 'SEMI', 10), 'rpg7': ('rpg_rocket', 'SEMI', 1),
        'm320': ('40mm', 'SEMI', 1)}


# Attachments the tiers use, by the guns that take them (TaCZ's allow_attachments tags).
RIFLES = {'ump45', 'uzi', 'p90', 'ak47', 'm4a1', 'fn_fal', 'mk14', 'rpk', 'svd', 'pkm', 'fn_evolys'}
ATTACH_FITS = {'sight_t2': RIFLES | {'deagle', 'm1014', 'm107'}, 'muzzle_brake_cyclone_d2': RIFLES,
               'scope_acog_ta31': RIFLES | {'m107'},
               'extended_mag_1': {'ak47', 'm4a1', 'fn_fal', 'mk14', 'rpk', 'pkm', 'fn_evolys'},
               'scope_standard_8x': {'p90', 'fn_fal', 'mk14', 'rpk', 'svd', 'm107', 'fn_evolys'}}


def tier(**kw):
    return kw


# One row per tier. balancing.md section 2 must say the same.
TIERS = {
    'h0': tier(n=0, label='H0', outer='oak_log', inner='cobblestone', trim='stripped_oak_log', room='oak_planks',
               door='oak_door', floor='coarse_dirt', yard='dirt_path', light='torch', turret='SCRAP', count=3,
               gun='glock_17', gun2='glock_17', guns=['glock_17', 'db_short'], armor=0,
               kit='basic', refractory=[], attach=[],
               food=[('minecraft:bread', 32), ('minecraft:baked_potato', 32)],
               meds=[('alekseyssurvival:bandage', 8), ('alekseyssurvival:painkillers', 4), ('alekseyssurvival:splint', 4),
                     ('alekseyssurvival:antiseptic', 4)]),
    'h1': tier(n=1, label='H1', outer='cobblestone', inner='stone_bricks', trim='oak_log', room='oak_planks',
               door='iron_door', floor='coarse_dirt', yard='gravel', light='lantern', turret='SCRAP', count=4,
               gun='m9a4', gun2='m870', guns=['m9a4', 'm870', 'deagle'], armor=1,
               kit='reinforced', refractory=[1], attach=[],
               food=[('minecraft:cooked_beef', 64), ('minecraft:bread', 32)],
               meds=[('alekseyssurvival:bandage', 12), ('alekseyssurvival:painkillers', 4), ('alekseyssurvival:splint', 6),
                     ('alekseyssurvival:antiseptic', 6), ('alekseyssurvival:tourniquet', 4), ('alekseyssurvival:herbal_salve', 4),
                     ('alekseyssurvival:herbal_antibiotics', 2), ('alekseyssurvival:poppy_tea', 2), ('alekseyssurvival:cigarette', 4)]),
    'h2': tier(n=2, label='H2', outer='stone_bricks', inner='deepslate_bricks', trim='spruce_log', room='spruce_planks',
               door='iron_door', floor='gravel', yard='stone', light='lantern', turret='BRASS', count=6,
               gun='ump45', gun2='m1014', guns=['ump45', 'uzi', 'p90'], armor=2,
               kit='reinforced', refractory=[1, 2], attach=['SCOPE=sight_t2'],
               food=[('minecraft:cooked_beef', 64), ('minecraft:cooked_porkchop', 64)],
               meds=[('alekseyssurvival:sterile_gauze', 12), ('alekseyssurvival:bandage', 8), ('alekseyssurvival:painkillers', 8),
                     ('alekseyssurvival:splint', 6), ('alekseyssurvival:tourniquet', 6), ('alekseyssurvival:wound_gel', 4),
                     ('alekseyssurvival:antibiotics', 2), ('alekseyssurvival:morphine', 2), ('alekseyssurvival:saline', 2),
                     ('alekseyssurvival:cigarette', 4)]),
    'h3': tier(n=3, label='H3', outer='deepslate_bricks', inner='gray_concrete', trim='polished_deepslate',
               room='light_gray_concrete', door='iron_door', floor='gravel', yard='smooth_stone', light='sea_lantern',
               turret='STEEL', count=8, gun='ak47', gun2='fn_fal', guns=['ak47', 'm4a1', 'fn_fal'],
               armor=3, kit='reinforced', refractory=[1, 2, 3],
               attach=['SCOPE=sight_t2', 'MUZZLE=muzzle_brake_cyclone_d2'],
               food=[('minecraft:golden_carrot', 64), ('minecraft:cooked_beef', 64)],
               meds=[('alekseyssurvival:sterile_gauze', 20), ('alekseyssurvival:painkillers', 8), ('alekseyssurvival:plaster_cast', 4),
                     ('alekseyssurvival:tourniquet', 8), ('alekseyssurvival:wound_gel', 6), ('alekseyssurvival:antibiotics', 4),
                     ('alekseyssurvival:morphine', 4), ('alekseyssurvival:saline', 4), ('alekseyssurvival:medkit', 2),
                     ('alekseyssurvival:surgical_kit', 1), ('alekseyssurvival:calming_drops', 2), ('alekseyssurvival:vodka', 2), ('alekseyshordes:bandage_crate', 2),
                     ('alekseyshordes:antibiotic_crate', 2), ('alekseyshordes:trauma_crate', 2)]),
    'h4': tier(n=4, label='H4', outer='gray_concrete', inner='immersiveengineering:sheetmetal_iron', trim='polished_andesite',
               room='white_concrete', door='iron_door', floor='andesite', yard='smooth_stone', light='sea_lantern',
               turret='ADVANCED', count=10, gun='rpk', gun2='mk14', guns=['mk14', 'rpk', 'svd', 'm320'],
               armor=4, kit='heavy', refractory=[1, 2, 3, 4],
               attach=['SCOPE=scope_acog_ta31', 'EXTENDED_MAG=extended_mag_1'],
               food=[('minecraft:golden_carrot', 64), ('minecraft:golden_carrot', 64)],
               meds=[('alekseyssurvival:hemostatic_dressing', 16), ('alekseyssurvival:sterile_gauze', 12), ('alekseyssurvival:painkillers', 12),
                     ('alekseyssurvival:bone_knit_serum', 4), ('alekseyssurvival:antiviral_injector', 4), ('alekseyssurvival:morphine', 6),
                     ('alekseyssurvival:saline', 6), ('alekseyssurvival:medkit', 4), ('alekseyssurvival:surgical_kit', 2),
                     ('alekseyssurvival:calming_drops', 4), ('alekseyssurvival:vodka', 2), ('alekseyshordes:bandage_crate', 4), ('alekseyshordes:antibiotic_crate', 4),
                     ('alekseyshordes:trauma_crate', 4)]),
    'h5': tier(n=5, label='H5', outer='immersiveengineering:sheetmetal_iron', inner='immersiveengineering:sheetmetal_steel', trim='polished_blackstone',
               room='white_concrete', door='iron_door', floor='andesite', yard='polished_andesite', light='sea_lantern',
               turret='ELITE', count=12, gun='pkm', gun2='m107', guns=['pkm', 'm107', 'ai_awp', 'rpg7'],
               armor=5, kit='heavy', refractory=[1, 2, 3, 4, 5],
               attach=['SCOPE=scope_standard_8x'],
               food=[('minecraft:golden_carrot', 64), ('minecraft:golden_apple', 16)],
               meds=[('alekseyssurvival:hemostatic_dressing', 24), ('alekseyssurvival:painkillers', 16), ('alekseyssurvival:bone_knit_serum', 6),
                     ('alekseyssurvival:antiviral_injector', 6), ('alekseyssurvival:morphine', 8), ('alekseyssurvival:saline', 8),
                     ('alekseyssurvival:medkit', 4), ('alekseyssurvival:surgical_kit', 2), ('alekseyssurvival:combat_stim', 4),
                     ('alekseyshordes:panacea_injector', 2), ('alekseyshordes:trauma_crate', 4), ('alekseyshordes:stim_crate', 2),
                     ('alekseyshordes:full_cure_crate', 2)]),
    'endless': tier(n=6, label='Endless', outer='immersiveengineering:sheetmetal_steel', inner='immersiveengineering:sheetmetal_steel', thick=True, trim='polished_blackstone',
                    room='white_concrete', door='iron_door', floor='polished_andesite', yard='polished_deepslate',
                    light='sea_lantern', turret='ULTIMATE', count=16, gun='fn_evolys', gun2='m107',
                    guns=['fn_evolys', 'hm50b', 'm107', 'rpg7'], armor=5, kit='military',
                    refractory=[1, 2, 3, 4, 5, 6, 7], attach=['SCOPE=scope_standard_8x'],
                    food=[('minecraft:golden_carrot', 64), ('minecraft:golden_apple', 32)],
                    meds=[('alekseyssurvival:hemostatic_dressing', 36), ('alekseyssurvival:painkillers', 24), ('alekseyssurvival:bone_knit_serum', 9),
                     ('alekseyssurvival:antiviral_injector', 9), ('alekseyssurvival:morphine', 12), ('alekseyssurvival:saline', 12),
                     ('alekseyssurvival:medkit', 6), ('alekseyssurvival:surgical_kit', 3), ('alekseyssurvival:combat_stim', 6),
                     ('alekseyshordes:panacea_injector', 6), ('alekseyshordes:trauma_crate', 8), ('alekseyshordes:stim_crate', 4),
                     ('alekseyshordes:full_cure_crate', 4)]),
}


# Two loadout lockers in the keep, one gun pair each: (carried first, carried second).
LOADOUTS = {'h0': [('glock_17', 'db_short'), ('db_short', 'glock_17')], 'h1': [('m9a4', 'm870'), ('m870', 'deagle')],
            'h2': [('ump45', 'm1014'), ('p90', 'uzi')], 'h3': [('ak47', 'fn_fal'), ('m4a1', 'p90')],
            'h4': [('rpk', 'm320'), ('mk14', 'svd')], 'h5': [('pkm', 'rpg7'), ('m107', 'pkm')],
            'endless': [('fn_evolys', 'rpg7'), ('m107', 'fn_evolys')]}
NIGHT_ROUNDS = [160, 250, 500, 2650, 2700, 1650, 1650]      # what one player fires in a night: balancing.md section 4
GUN_NAMES = {'glock_17': 'Glock 17', 'db_short': 'Double barrel', 'm9a4': 'M9A4', 'm870': 'M870', 'ump45': 'UMP45', 'p90': 'P90',
             'ak47': 'AKM', 'm4a1': 'M4A1', 'rpk': 'RPK', 'mk14': 'MK14', 'pkm': 'PKM', 'm107': 'M107', 'fn_evolys': 'FN Evolys'}
MAX_AMMO = 14                                               # stacks of main ammo in a loadout; the armory holds the rest
# What one player carries for one night: balancing.md section 8. One entry per tier.
CARRY = [('bandage', [4, 6, 8, 10, 12, 16, 16]), ('painkiller', [2, 2, 4, 4, 6, 8, 8]), ('cure', [0, 1, 1, 2, 2, 2, 2]),
         ('medkit', [0, 0, 0, 1, 2, 2, 2]), ('bone', [2] * 7), ('tourniquet', [0, 2, 2, 2, 2, 2, 2]),
         ('panacea', [0, 0, 0, 0, 0, 1, 3]), ('stim', [0, 0, 0, 0, 0, 2, 2])]
MEDS = {'bandage': ['alekseyssurvival:bandage'] * 2 + ['alekseyssurvival:sterile_gauze'] * 2 + ['alekseyssurvival:hemostatic_dressing'] * 3,
        'painkiller': ['alekseyssurvival:painkillers'] * 7,
        'cure': ['alekseyssurvival:herbal_antibiotics'] * 2 + ['alekseyssurvival:antibiotics'] * 2 + ['alekseyssurvival:antiviral_injector'] * 3,
        'medkit': ['alekseyssurvival:medkit'] * 7,
        'bone': ['alekseyssurvival:splint'] * 3 + ['alekseyssurvival:plaster_cast'] + ['alekseyssurvival:bone_knit_serum'] * 3,
        'tourniquet': ['alekseyssurvival:tourniquet'] * 7, 'panacea': ['alekseyshordes:panacea_injector'] * 7,
        'stim': ['alekseyssurvival:combat_stim'] * 7}


# ---------------------------------------------------------------- items
def stack_size(ammo):
    p = os.path.join(AMMO_INDEX, ammo + '.json')
    if not os.path.exists(p):
        return 1
    return int(re.search(r'"stack_size"\s*:\s*(\d+)', open(p).read()).group(1))   # the files carry comments


def item(spec, count=1, slot=None):
    s = '' if slot is None else 'Slot:%db,' % slot
    if isinstance(spec, tuple):
        return '{%sid:"%s",count:%d,components:{"%s":%s}}' % (s, spec[0], count, spec[2] if len(spec) > 2 else 'minecraft:custom_data', spec[1])
    return '{%sid:"%s",count:%d}' % (s, spec, count)


def armor(tier):
    """Helmet, body, pants and boots of a tier (scripts/data/gear.csv), the carrier with its plate; iron before the first horde night."""
    if not tier:
        return ['minecraft:iron_' + p for p in ('helmet', 'chestplate', 'leggings', 'boots')]
    out = []
    for place in ('head', 'body', 'pants', 'shoes'):
        g = gear.best(place, tier)
        spec = 'alekseyssurvival:' + g['id']
        if g['plate']:
            spec = (spec, '[{slot:0,item:{id:"alekseyssurvival:%s",count:1}}]' % gear.best('plate', tier)['id'], 'alekseyssurvival:plate')
        out.append(spec)
    return out


def gun(gid, attach=()):
    ammo, mode, mag = GUNS[gid]
    att = ''.join(',Attachment%s:{id:"tacz:attachment",count:1,components:{"minecraft:custom_data":{AttachmentId:"tacz:%s"}}}'
                  % tuple(a.split('=')) for a in attach if gid in ATTACH_FITS[a.split('=')[1]])
    return ('tacz:modern_kinetic_gun', '{GunId:"tacz:%s",GunFireMode:"%s",GunCurrentAmmoCount:%d,HasBulletInBarrel:1b%s}'
            % (gid, mode, mag, att))


def ammo(aid):
    return ('tacz:ammo', '{AmmoId:"tacz:%s"}' % aid)


def container(stacks):
    assert len(stacks) <= 27, len(stacks)
    return '{Items:[%s]}' % ','.join(item(s, n, i) for i, (s, n) in enumerate(stacks))


def bandoleer(stacks):
    """A bandoleer with these stacks (at most five) inside."""
    assert len(stacks) <= 5
    box = ','.join('{slot:%d,item:%s}' % (i, item(s, n)) for i, (s, n) in enumerate(stacks))
    return '{%%sid:"alekseyshordes:bandoleer",count:1,components:{"minecraft:container":[%s]}}' % box


def loadout(name, t, main, second):
    """Contents of a loadout locker. Its slots follow the player's screen (LockerBlockEntity): armor 0-3, offhand 4,
    main inventory 9-35, hotbar 36-44."""
    n = t['n']
    slots = {i: item(a, 1, i) for i, a in enumerate(armor(t['armor']))}
    slots[4] = item('minecraft:shield', 1, 4)
    meds = {k: (MEDS[k][n], c[n]) for k, c in CARRY if c[n]}
    sword = 'minecraft:%s_sword' % ('iron' if n < 3 else 'diamond' if n < 5 else 'netherite')
    hotbar = [(gun(main, t['attach']), 1), (gun(second, t['attach']), 1), (sword, 1),
              ('alekseyshordes:%s_repair_kit' % t['kit'], 1), meds.pop('bandage'), meds.pop('painkiller'),
              meds.pop('panacea', None) or meds.pop('medkit', None) or meds.pop('cure', None) or meds.pop('bone'),
              ('minecraft:' + t['outer'] if ':' not in t['outer'] else t['outer'], 64), t['food'][0]]
    a, b = GUNS[main][0], GUNS[second][0]
    stacks = ammo_stacks(a, min(MAX_AMMO, -(-NIGHT_ROUNDS[n] // stack_size(a))))
    bag = []
    if n:                                                   # the bandoleer keeps one loose stack topped up
        inside = min(5, len(stacks) - 1)
        slots[9] = bandoleer(stacks[:inside]) % 'Slot:9b,'
        stacks = stacks[inside:]
    if b != a:
        stacks += ammo_stacks(b, 2)
    bag += stacks + list(meds.values())
    if n:
        bag.append(('alekseyshordes:gun_repair_kit', 4))
    for i, (s, c) in enumerate(bag):
        slots[10 + i] = item(s, c, 10 + i)
    assert len(bag) <= 26, (name, len(bag))
    for i, (s, c) in enumerate(hotbar):
        slots[36 + i] = item(s, c, 36 + i)
    return '{CustomName:\'"%s loadout: %s"\',Items:[%s]}' % (t['label'], GUN_NAMES[main], ','.join(slots[i] for i in sorted(slots)))


def ammo_stacks(aid, n):
    return [(ammo(aid), stack_size(aid))] * n


for _name, _t in TIERS.items():
    _t['name'] = _name


# ---------------------------------------------------------------- building
class Fort:
    def __init__(self):
        self.cmds, self.grid = [], {}

    def c(self, s):
        self.cmds.append(s)

    @staticmethod
    def rel(*p):
        return ' '.join('~%d' % v if v else '~' for v in p)

    def fill(self, x0, y0, z0, x1, y1, z1, block, mode=''):
        x0, x1 = sorted((x0, x1)); y0, y1 = sorted((y0, y1)); z0, z1 = sorted((z0, z1))
        assert (x1 - x0 + 1) * (y1 - y0 + 1) * (z1 - z0 + 1) <= 32768
        self.c('fill %s %s %s%s' % (self.rel(x0, y0, z0), self.rel(x1, y1, z1), block, ' ' + mode if mode else ''))
        for x in range(x0, x1 + 1):
            for y in range(y0, y1 + 1):
                for z in range(z0, z1 + 1):
                    self.grid[x, y, z] = block

    def put(self, x, y, z, block, nbt=''):
        self.c('setblock %s %s%s' % (self.rel(x, y, z), block, nbt))
        self.grid[x, y, z] = block

    def ring(self, r, y0, y1, block):
        self.fill(-r, y0, -r, r, y1, -r, block); self.fill(-r, y0, r, r, y1, r, block)
        self.fill(-r, y0, -r, -r, y1, r, block); self.fill(r, y0, -r, r, y1, r, block)

    def light(self, t, x, y, z):
        self.put(x, y, z, t['light'])

    def room(self, t, x0, z0, x1, z1, h, door, facing):
        """Roofed room with corner posts, windows, lights and a two-high doorway."""
        self.fill(x0, 0, z0, x1, h - 1, z1, t['room']); self.fill(x0 + 1, 0, z0 + 1, x1 - 1, h - 1, z1 - 1, 'air')
        for x in (x0, x1):
            for z in (z0, z1):
                self.fill(x, 0, z, x, h - 1, z, t['trim'])
        self.fill(x0, h, z0, x1, h, z1, 'spruce_slab[type=bottom]')
        for z in range(z0 + 2, z1 - 1, 2):
            for x in (x0, x1):
                self.put(x, 1, z, 'glass_pane[north=true,south=true]')
        self.fill(x0 + 1, -1, z0 + 1, x1 - 1, -1, z1 - 1, 'spruce_planks')
        self.fill(door[0], 0, door[1], door[0], 1, door[1], 'air')
        for z in (z0 + 1, z1 - 1):
            self.put((x0 + x1) // 2, h - 1, z, 'lantern[hanging=true]')


def doors(f, t, z, facing, inside):
    """Double door in the wall at z, with buttons on both sides for each leaf."""
    for x, hinge in ((-1, 'left' if facing == 'north' else 'right'), (0, 'right' if facing == 'north' else 'left')):
        for y, half in ((0, 'lower'), (1, 'upper')):
            f.put(x, y, z, '%s[facing=%s,half=%s,hinge=%s]' % (t['door'], facing, half, hinge))
    if t['door'] == 'iron_door':
        for x in (-2, 1):
            for side in (inside, -inside):
                f.put(x, 1, z + side, 'stone_button[face=wall,facing=%s]' % ('north' if side < 0 else 'south'))


def walls(f, t):
    o, i, tr = t['outer'], t['inner'], t['trim']
    # outer wall, battlements, walkway with posts
    f.ring(R, 0, WALL_H - 1, o)
    for v in range(-R, R + 1, 2):
        for a, b in ((v, R), (v, -R), (R, v), (-R, v)):
            f.put(a, WALL_H, b, o)
    f.ring(R - 1, WALL_H - 2, WALL_H - 2, 'spruce_slab[type=top]')
    f.ring(R - 2, WALL_H - 2, WALL_H - 2, 'spruce_slab[type=top]')
    for v in range(-18, 19, 6):
        for a, b in ((v, R - 2), (v, -R + 2), (R - 2, v), (-R + 2, v)):
            f.fill(a, 0, b, a, WALL_H - 3, b, 'spruce_fence')
            f.light(t, a, WALL_H - 1, b)
    for s in (-1, 1):                                       # ladders up to the walkway
        f.fill(s * (R - 1), 0, 9, s * (R - 1), WALL_H - 2, 9, 'ladder[facing=%s]' % ('west' if s > 0 else 'east'))
        f.fill(9, 0, s * (R - 1), 9, WALL_H - 2, s * (R - 1), 'ladder[facing=%s]' % ('north' if s > 0 else 'south'))
    # corner towers: hollow 5x5, ladder inside, open deck
    for sx in (-1, 1):
        for sz in (-1, 1):
            x0, x1, z0, z1 = sx * (R - 4), sx * R, sz * (R - 4), sz * R
            f.fill(x0, 0, z0, x1, 6, z1, o)
            f.fill(sx * (R - 3), 0, sz * (R - 3), sx * (R - 1), 5, sz * (R - 1), 'air')
            for x in (x0, x1):
                for z in (z0, z1):
                    f.fill(x, 0, z, x, 7, z, tr)
            f.fill(sx * (R - 4), 0, sz * (R - 2), sx * (R - 4), 1, sz * (R - 2), 'air')     # way in from the yard
            f.fill(sx * (R - 2), WALL_H - 1, sz * (R - 4), sx * (R - 2), WALL_H, sz * (R - 4), 'air')  # onto the walkway
            f.fill(sx * (R - 3), 0, sz * (R - 3), sx * (R - 3), 6, sz * (R - 3),
                   'ladder[facing=%s]' % ('east' if sx > 0 else 'west'))
            f.put(sx * (R - 2), 5, sz * (R - 2), 'lantern[hanging=true]')
            f.light(t, sx * (R - 4), 8, sz * (R - 4))
    # south gatehouse
    f.fill(-3, 0, R - 1, 3, WALL_H, R + 1, tr); f.fill(-1, 0, R - 1, 0, 2, R + 1, 'air')
    f.fill(-2, 0, R - 1, 1, 2, R - 1, 'air')
    f.put(-1, 2, R, tr); f.put(0, 2, R, tr)
    doors(f, t, R, 'north', -1)
    for x in (-3, 3):
        f.light(t, x, WALL_H + 1, R + 1)
    # inner wall, north gate
    f.ring(M, 0, INNER_H - 1, i)
    if t.get('thick'):
        f.ring(M - 1, 0, INNER_H - 1, i)
    for v in range(-M, M + 1, 2):
        for a, b in ((v, M), (v, -M), (M, v), (-M, v)):
            f.put(a, INNER_H, b, i)
    for sx in (-1, 1):
        for sz in (-1, 1):
            f.fill(sx * M, 0, sz * M, sx * M, INNER_H, sz * M, tr)
    f.fill(-1, 0, -M, 0, 1, -M + 1, 'air')
    doors(f, t, -M, 'south', 1)
    if t.get('thick'):                                      # the buttons need air in the second layer
        f.fill(-2, 0, -M + 1, 1, 1, -M + 1, 'air')
        for x in (-2, 1):
            f.put(x, 1, -M + 1, 'stone_button[face=wall,facing=south]')
    for x in (-3, 2):
        f.light(t, x, INNER_H + 1 if x % 2 else INNER_H, -M)
    # obstacles outside the wall, open in front of the gate
    ob = 'immersiveengineering:razor_wire' if t['n'] >= 3 else 'mob_grinding_utils:spikes' if t['n'] == 2 else \
        'oak_fence' if t['n'] == 1 else None
    if ob:
        for v in range(-R - 3, R + 4, 1 if t['n'] >= 3 else 2):
            for a, b, ax in ((v, R + 3, 'x'), (v, -R - 3, 'x'), (R + 3, v, 'z'), (-R - 3, v, 'z')):
                if b == R + 3 and abs(a) <= 3:
                    continue
                f.put(a, 0, b, ob + ('[facing=%s]' % ('north' if ax == 'x' else 'east') if t['n'] >= 3 else ''))


def farm(f, t):
    """Medicine and food farm, west yard."""
    f.fill(-21, 0, -10, -15, 0, 10, 'spruce_fence'); f.fill(-20, 0, -9, -16, 0, 9, 'air')
    f.fill(-20, -1, -9, -16, -1, 9, 'farmland[moisture=7]'); f.fill(-18, -1, -9, -18, -1, 9, 'water')
    f.put(-15, 0, 0, 'spruce_fence_gate[facing=east]')
    crops = ['alekseyshordes:%s_crop[age=7]' % c for c in ('cotton', 'aloe', 'yarrow', 'garlic', 'medicinal_poppy', 'tobacco', 'sage')]
    crops += ['carrots[age=7]', 'potatoes[age=7]', 'wheat[age=7]']
    for i, c in enumerate(crops):
        z = -9 + 2 * i
        for x in (-20, -17):
            f.fill(x, 0, z, x + 1 if x < -18 else -16, 0, z + 1, c)
    f.put(-14, 0, 9, 'composter')
    for z in (-10, 10):
        f.put(-18, 1, z, 'lantern' if t['n'] else 'torch')


MACHINES = [   # (tier it appears, block)
    (0, 'crafting_table'), (0, 'furnace[facing=west]'), (0, 'anvil[facing=north]'), (0, 'tacz:gun_smith_table[facing=west]'),
    (1, 'blast_furnace[facing=west]'), (1, 'smithing_table'), (1, 'grindstone[face=floor,facing=west]'),
    (2, 'create:andesite_casing'), (2, 'create:brass_casing'), (2, 'create:depot'), (2, 'create:basin'),
    (3, 'immersiveengineering:craftingtable'), (3, 'immersiveengineering:light_engineering'), (3, 'immersiveengineering:radiator'),
    (4, 'mekanism:metallurgic_infuser[facing=west]'), (4, 'mekanism:enrichment_chamber[facing=west]'),
    (4, 'mekanism:energized_smelter[facing=west]')]


def workshop(f, t):
    """Open shed, east yard."""
    for x in (15, 20):
        for z in (-10, -3, 4, 10):
            f.fill(x, 0, z, x, 2, z, t['trim'])
    f.fill(15, 3, -10, 20, 3, 10, 'spruce_slab[type=bottom]'); f.fill(15, -1, -10, 20, -1, 10, t['yard'] if t['yard'] != 'dirt_path' else 'spruce_planks')
    f.fill(21, 0, -10, 21, 2, 10, t['room'])
    z = -9
    for n, b in MACHINES:
        if n <= t['n']:
            f.put(20, 0, z, b); z += 1
    if t['n'] >= 2:
        f.put(17, 0, -8, 'create:depot'); f.put(17, 2, -8, 'create:mechanical_press[facing=east]')
        f.put(17, 0, -5, 'create:basin'); f.put(17, 2, -5, 'create:mechanical_mixer')
    for z in (-7, 0, 7):
        f.put(17, 2, z, 'lantern[hanging=true]')


def power(f, t):
    """Power yard, north. The machines show the tier; the turrets run on creative sources under each one."""
    f.fill(-10, -1, -21, 10, -1, -15, 'stone' if t['n'] < 3 else 'smooth_stone')
    n = t['n']
    if n < 2:                       # fuel store
        f.fill(-8, 0, -20, -5, 1, -18, 'coal_block'); f.fill(5, 0, -20, 8, 1, -18, 'oak_log[axis=x]')
        f.fill(-1, 0, -20, 1, 0, -19, 'barrel[facing=up]')
    if n >= 2:
        f.fill(-9, -1, -20, -5, -1, -17, 'water')
        for x in (-8, -6):
            f.put(x, 0, -18, 'create:water_wheel[facing=east]')
        f.put(-7, 0, -18, 'create:shaft[axis=x]')
    if n >= 3:
        cap = 'immersiveengineering:capacitor_%s' % ('lv' if n == 3 else 'mv' if n == 4 else 'hv')
        f.fill(4, 0, -20, 8, 1, -19, 'immersiveengineering:generator'); f.fill(4, 0, -17, 8, 0, -17, cap)
    if n >= 4:
        cube = 'mekanism:%s_energy_cube[facing=north]' % {4: 'advanced', 5: 'elite', 6: 'ultimate'}[n]
        cable = 'mekanism:%s_universal_cable' % {4: 'advanced', 5: 'elite', 6: 'ultimate'}[n]
        f.fill(-3, 0, -20, 3, 0, -20, cube); f.fill(-3, 0, -19, 3, 0, -19, cable)
        f.fill(-3, 0, -17, 3, 0, -17, 'mekanismgenerators:solar_generator[facing=north]')
    for x in (-10, 10):
        f.fill(x, 0, -21, x, 2, -21, 'spruce_fence'); f.light(t, x, 3, -21)


def south_yard(f, t):
    """Barracks (west of the gate road) and storage (east)."""
    f.room(t, -12, 15, -4, 20, 3, (-4, 17), 'east')
    for i, x in enumerate((-11, -9, -7)):
        f.put(x, 0, 16, 'red_bed[facing=south,part=foot]'); f.put(x, 0, 17, 'red_bed[facing=south,part=head]')
        f.put(x + 1, 0, 16, 'barrel[facing=up]')
        f.put(x, 0, 19, 'spruce_trapdoor[facing=north,half=top]')
    f.room(t, 4, 15, 12, 20, 3, (4, 17), 'west')
    building = [(t['outer'], 64)] * 9 + [(t['inner'], 64)] * 9 + [('spruce_planks', 64)] * 3 + [('ladder', 64), ('iron_door', 16),
                ('torch', 64), ('iron_ingot', 64), ('iron_bars', 64), ('iron_bars', 64)]
    building = [('minecraft:' + b, n) for b, n in building]
    for x in (6, 8, 10):
        f.put(x, 0, 19, 'barrel[facing=up]', container(building))
        f.put(x, 0, 16, 'barrel[facing=up]', container(building))


def medbay(f, t):
    f.room(t, -12 if not t.get('thick') else -11, -4, -7, 4, 3, (-7, 0), 'east')
    x = -11 if not t.get('thick') else -10
    f.fill(x, -1, -3, -8, -1, 3, 'white_concrete')
    for z in (-3, 3):
        f.put(x, 0, z, 'white_bed[facing=east,part=foot]'); f.put(x + 1, 0, z, 'white_bed[facing=east,part=head]')
    f.put(x, 0, -1, 'alekseyshordes:field_hospital')
    f.put(x, 0, 1, 'chest[facing=east]', container(t['meds']))
    f.put(-8, 0, -2, 'brewing_stand')
    if t['n'] >= 3:
        f.put(-8, 0, 2, 'alekseyshordes:field_hospital')


def armory(f, t):
    x1 = 12 if not t.get('thick') else 11
    f.room(t, 7, -4, x1, 4, 3, (7, 0), 'west')
    f.fill(8, -1, -3, x1 - 1, -1, 3, 'polished_deepslate')
    guns = [(gun(g, t['attach']), 1) for g in t['guns'] for _ in (0, 1)]
    worn = [(a, 1) for a in armor(t['armor']) for _ in (0, 1)]
    f.put(x1 - 1, 0, -1, 'chest[facing=west]',
          container(guns + worn + [('alekseyshordes:bandoleer', 1)] * 2 + [('alekseyshordes:gun_repair_kit', 8)]))
    kinds = list(dict.fromkeys(GUNS[g][0] for g in t['guns']))
    per = 24 // len(kinds)
    f.put(x1 - 1, 0, 1, 'barrel[facing=up]', container([s for a in kinds for s in ammo_stacks(a, per)]))
    tk = list(dict.fromkeys(GUNS[g][0] for g in (t['gun'], t['gun2'])))
    f.put(x1 - 1, 0, 2, 'barrel[facing=up]', container([s for a in tk for s in ammo_stacks(a, 24 // len(tk))]))
    # the horde comes in waves for a long night: spare ammo on top, first gun and turrets
    f.put(x1 - 1, 1, 1, 'barrel[facing=west]', container(ammo_stacks(kinds[0], 27)))
    f.put(x1 - 1, 1, 2, 'barrel[facing=west]', container(ammo_stacks(tk[0], 27)))
    f.put(x1 - 1, 0, -3, 'smithing_table')
    for z, g in ((-2, t['guns'][0]), (2, t['guns'][1])):
        f.c('summon armor_stand ~8.5 ~ ~%s {Tags:["fort2"],ShowArms:1b,Rotation:[%df,0f],HandItems:[%s,{}],ArmorItems:[%s]}' % (
            z + .5, 0 if z < 0 else 180, item(gun(g)),
            ','.join(item(a) for a in reversed(armor(t['armor'])))))


def inner_yard(f, t):
    # kitchen NE
    f.put(9, 0, -9, 'farmersdelight:stove[facing=south]'); f.put(9, 1, -9, 'farmersdelight:cooking_pot[facing=south]')
    f.put(10, 0, -9, 'farmersdelight:cutting_board[facing=south]')
    f.put(8, 0, -9, 'smoker[facing=south]')
    f.put(7, 0, -9, 'chest[facing=south]', container(t['food'] + [('minecraft:water_bucket', 1), ('minecraft:milk_bucket', 1)]))
    # well NW
    f.fill(-10, 0, -10, -8, 0, -8, 'stone_brick_wall'); f.put(-9, 0, -9, 'water_cauldron[level=3]')
    f.fill(-9, -1, -9, -9, -1, -9, 'stone')
    # firing range SW, fire and benches SE
    f.fill(-10, 0, 10, -7, 1, 10, 'hay_block'); f.put(-9, 1, 9, 'target'); f.put(-7, 1, 9, 'target')
    f.fill(-9, 0, 9, -9, 0, 9, 'hay_block'); f.fill(-7, 0, 9, -7, 0, 9, 'hay_block')
    f.put(9, 0, 9, 'campfire')
    for x, z, d in ((7, 9, 'west'), (11, 9, 'east'), (9, 7, 'north'), (9, 11, 'south')):
        f.put(x, 0, z, 'spruce_stairs[facing=%s]' % d)
    for x in (-6, 6):
        for z in (-11, 11):
            f.put(x, 0, z, 'spruce_fence'); f.light(t, x, 1, z)


def keep(f, t):
    i, tr = t['inner'], t['trim']
    f.fill(-K, 0, -K, K, 7, K, i); f.fill(-K + 1, 0, -K + 1, K - 1, 7, K - 1, 'air')
    f.fill(-K + 1, -1, -K + 1, K - 1, -1, K - 1, 'polished_deepslate'); f.put(0, -1, 0, 'gold_block')
    f.fill(-K + 1, 3, -K + 1, K - 1, 3, K - 1, 'spruce_planks'); f.fill(-K, 8, -K, K, 8, K, tr)
    for x in (-K, K):
        for z in (-K, K):
            f.fill(x, 0, z, x, 8, z, tr)
    for v in range(-3, 4, 2):                               # battlements and upper arrow slits
        for a, b in ((v, K), (v, -K), (K, v), (-K, v)):
            f.put(a, 9, b, i)
            if abs(v) == 3:
                f.put(a, 5, b, 'iron_bars[%s]' % ('east=true,west=true' if abs(b) == K else 'north=true,south=true'))
    f.put(0, 0, K, '%s[facing=north,half=lower]' % t['door']); f.put(0, 1, K, '%s[facing=north,half=upper]' % t['door'])
    if t['door'] == 'iron_door':
        f.put(1, 1, K - 1, 'stone_button[face=wall,facing=north]'); f.put(1, 1, K + 1, 'stone_button[face=wall,facing=south]')
    f.fill(-4, 0, -4, -4, 8, -4, 'ladder[facing=east]')     # ladder to the roof
    f.fill(-4, 9, -4, -4, 9, -4, 'spruce_trapdoor[facing=east,half=bottom]')
    for x, z in ((3, -3), (-3, 3), (3, 3)):                 # lamps, both floors
        f.put(x, 2, z, 'sea_lantern'); f.put(x, 7, z, 'sea_lantern')
    # ground floor: supplies around the Home Block
    refr = [('alekseyshordes:refractory_r%d' % r, 1) for r in t['refractory']]
    kit = t['kit']
    f.put(4, 0, 0, 'chest[facing=west]', container(refr + [('alekseyshordes:%s_repair_kit' % kit, 1)] * 3 + [
        ('minecraft:iron_pickaxe' if t['n'] < 3 else 'minecraft:diamond_pickaxe', 1), ('minecraft:iron_axe', 1),
        ('minecraft:iron_shovel', 1), ('minecraft:shield', 1), ('minecraft:iron_bars', 64), ('minecraft:torch', 64)]))
    f.put(4, 0, 2, 'chest[facing=west]', container(t['food'] + t['meds'][:4]))
    for x, (main, second) in zip((-2, 2), LOADOUTS[t['name']]):   # loadout lockers on the north wall
        for y, half in ((0, 'lower'), (1, 'upper')):
            f.put(x, y, -4, 'alekseyshordes:loadout_locker[facing=south,half=%s]' % half,
                  loadout(t['name'], t, main, second) if y == 0 else '')
    f.put(-4, 0, 0, 'crafting_table'); f.put(-4, 0, 1, 'furnace[facing=east]'); f.put(-4, 0, 2, 'anvil[facing=north]')
    f.put(4, 0, -2, 'chest[facing=west]', container([s for g in t['guns'][:2] for s in ammo_stacks(GUNS[g][0], 6)]))
    # upper floor: bunks and command post
    for z in (-3, 0, 3):
        f.put(3, 4, z, 'blue_bed[facing=east,part=foot]'); f.put(4, 4, z, 'blue_bed[facing=east,part=head]')
    f.put(-3, 4, 0, 'cartography_table'); f.put(-3, 4, 1, 'lectern[facing=east]'); f.put(-4, 4, 3, 'bookshelf')
    f.put(-4, 5, 3, 'bookshelf'); f.put(0, 4, -4, 'chest[facing=south]')
    f.put(0, 9, 0, 'bell[attachment=floor,facing=north]')


# ---------------------------------------------------------------- turrets
CUBE = ('{energy_containers:[{container:0b,stored:9223372036854775807L}],'
        'component_config:{config0:[I;4,4,4,4,4,4],eject0:1b}}')   # 4 = output on every side


def turrets(f, t):
    """Clears every spot, then puts the tier's turrets on them: gun loaded, 10 stacks inside, supply block below."""
    f.c('# old turrets leave the world first: a turret that spawns inside a dying one breaks off')
    f.c('execute as @e[type=tacz_turrets:turret,tag=fort2,distance=..60] run tp @s ~ ~-1000 ~')
    f.c('kill @e[type=tacz_turrets:turret,tag=fort2,distance=500..]')
    hp = {'SCRAP': 120, 'BRASS': 200, 'STEEL': 200, 'ADVANCED': 250, 'ELITE': 300, 'ULTIMATE': 400}[t['turret']]
    for i, (x, y, z, (cx, cz)) in enumerate(SPOTS):
        used = i < t['count']
        wall = t['trim'] if i in (0, 1, 2, 3) or i > 7 else t['outer']
        f.put(x + cx, y, z + cz, 'air'); f.put(x, y, z, 'air')
        f.put(x + cx, y - 1, z + cz, wall)
        if not used:
            f.put(x, y - 1, z, wall)
            continue
        second = i in BACKROW if t['n'] >= 4 else i in MIDWALL if t['n'] == 2 else i in (4, 5, 6, 7) and i % 2 == 0 if t['n'] == 3 \
            else i in (2, 3) if t['n'] == 1 else False
        g = t['gun2'] if second else t['gun']
        a, _, _ = GUNS[g]
        if t['turret'] in ('SCRAP', 'BRASS'):
            f.put(x, y - 1, z, 'barrel[facing=up]', container(ammo_stacks(a, 27)))
        elif t['turret'] == 'STEEL':
            f.put(x, y - 1, z, 'immersiveengineering:capacitor_creative')
        else:
            f.put(x, y - 1, z, 'mekanism:creative_energy_cube[facing=north]', CUBE)
        if t['turret'] == 'BRASS':
            f.put(x + cx, y - 1, z + cz, 'create:creative_motor[facing=up]', '{ScrollValue:64}')
            f.put(x + cx, y, z + cz, 'create:cogwheel[axis=y]')
        inv = ','.join(item(s, n, k) .replace('Slot:%db' % k, 'Slot:%d' % k) for k, (s, n) in enumerate(ammo_stacks(a, 10)))
        f.c('summon tacz_turrets:turret ~%s ~%d ~%s {Tags:["fort2"],Type:"%s",attributes:[{id:"minecraft:generic.max_health",base:%d}],'
            'Health:%df,HandItems:[%s,{}],Inventory:{Size:10,Items:[%s]}}' % (x + .5, y, z + .5, t['turret'], hp, hp, item(gun(g)), inv))
    f.c('# the player who runs this owns the turrets, so they can be opened and never shoot that player')
    f.c('execute as @e[type=tacz_turrets:turret,tag=fort2,distance=..60] run data modify entity @s Owner set from entity @p UUID')


def build(t):
    f = Fort()
    f.c('execute as @e[tag=fort2,type=!tacz_turrets:turret,distance=..60] run kill @s')
    for y in (0, 10):
        f.fill(-R - 3, y, -R - 3, R + 3, min(y + 9, 13), R + 3, 'air')
    f.fill(-R - 3, -2, -R - 3, R + 3, -2, R + 3, 'dirt')
    f.fill(-R - 3, -1, -R - 3, R + 3, -1, R + 3, 'grass_block')
    f.fill(-R, -1, -R, R, -1, R, t['floor']); f.fill(-M, -1, -M, M, -1, M, 'stone_bricks')
    f.fill(-1, -1, M + 1, 0, -1, R + 3, t['yard'])          # gate road, then around to the north gate
    f.ring(M + 1, -1, -1, t['yard'])
    walls(f, t); farm(f, t); workshop(f, t); power(f, t); south_yard(f, t)
    medbay(f, t); armory(f, t); inner_yard(f, t); keep(f, t); turrets(f, t)
    f.c('kill @e[type=item,distance=..45]')
    f.c('summon marker ~.5 ~ ~.5 {Tags:["fort2","fort2_center"]}')
    return f


HEAD = '# Generated by tools/structures/fort2.py. Do not edit by hand.\n'


def write(path, lines):
    path = os.path.join(OUT, path + '.mcfunction')
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, 'w', newline='\n') as fh:
        fh.write(HEAD + '\n'.join(lines) + '\n')


def tell(text, color='green'):
    return 'tellraw @s ' + json.dumps({'text': text, 'color': color})


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument('--preview', help='also write an isometric picture of the forts')
    args = ap.parse_args()
    shutil.rmtree(os.path.join(OUT, 'fort2'), ignore_errors=True)
    forts = {}
    for name, t in TIERS.items():
        f = forts[name] = build(t)
        write('fort2/build_' + name, f.cmds)
        write('fort2_here_' + name, [
            'execute align xyz run function test_world:fort2/build_' + name,
            'setworldspawn ~ ~ ~', 'spawnpoint @s ~ ~ ~', 'give @s alekseyshordes:home_block',
            tell('%s fort built: %d %s turrets, stocked. Put your Home Block on the gold block, then /horde night start.'
                 % (t['label'], t['count'], t['turret'].title()))])
        g = Fort(); turrets(g, t)
        write('fort2/turrets_' + name, g.cmds)
        write('fort2_turrets_' + name, [
            'execute unless entity @e[type=marker,tag=fort2_center,distance=..60] run ' + tell('No tiered fort here. Build one with /function test_world:fort2_here_' + name, 'red'),
            'execute at @e[type=marker,tag=fort2_center,distance=..60,limit=1,sort=nearest] align xyz run function test_world:fort2/turrets_' + name])
    if args.preview:
        import fort2_preview
        fort2_preview.render(forts, TIERS, args.preview)
    print('wrote', ', '.join('%s (%d commands)' % (n, len(f.cmds)) for n, f in forts.items()))


if __name__ == '__main__':
    main()
