#!/usr/bin/env python3
"""Writes the FTB Quests book to config/ftbquests/quests. Edit the quests here, never the .snbt files.

Usage: python3 tools/quests/gen_quests.py
Tiers and gate materials follow balancing.md. scripts/ci/smoke.py checks every item id against the real pack.
"""
import hashlib
import json
import pathlib
import shutil

OUT = pathlib.Path(__file__).resolve().parents[2] / 'config/ftbquests/quests'
ADVANCEMENTS = OUT.parents[2] / 'custom-mods/alekseyshordes/src/main/resources/data/alekseyshordes/advancement'
MOD = 'alekseyshordes:'


# ---- task and reward helpers ------------------------------------------------------------------------------

def item(id, n=1): return {'type': 'item', 'item': {'count': 1, 'id': id}, 'count': Long(n)}
def adv(name, title): return {'type': 'advancement', 'advancement': MOD + name, 'criterion': '', '_title': title}
def kill(entity, n): return {'type': 'kill', 'entity': entity, 'value': Long(n)}
def dimension(id, title): return {'type': 'dimension', 'dimension': id, '_title': title}
def tick(title='I have read this'): return {'type': 'checkmark', '_title': title}
def night(n): return adv(f'milestone/night_{n}', f'Survive horde night {n}')
def gun(n): return adv(f'milestone/gun_h{n}', f'Hold an H{n} gun, or a better one')

def xp(n): return {'type': 'xp', 'xp': n}
def give(id, n=1): return {'type': 'item', 'item': {'count': 1, 'id': id}, 'count': n}
def crate(n=1): return give(MOD + 'supply_crate', n)
def kit(kind, n=1): return give(f'{MOD}{kind}_repair_kit', n)
def forceload(n):
    return {'type': 'command', 'command': f'/ftbchunks admin extra_force_load_chunks {{p}} add {n}', 'elevate_perms': True,
            'silent': True, '_title': f'{n} more force-loaded chunks'}


class Long(int):
    pass


# ---- the book ---------------------------------------------------------------------------------------------
# quest: (key, x, y, title, text, tasks, rewards, keys it follows[, icon])

BOOK = [
    ('survival', '1. Survival (H0)', 'minecraft:iron_sword', 'The first horde comes on the evening of day 21.', [
        ('start', 0, 0, 'Twenty-one days', [
            'The first horde comes on the evening of day 21, with or without a Home Block. After that one comes every seventh night, and each is bigger.',
            'It walks to your Home Block and breaks whatever is in the way. If the Home Block and every Refractory are lost, your team is out.',
            'The counter at the top of the screen shows how many days are left.'], [tick()], [give('minecraft:bread', 8), give('minecraft:torch', 16)], []),
        ('home', 2, 0, 'Put down your Home Block', [
            'This is the heart of your base. Place it where you can build walls on all sides.',
            'The first time you place it, a scouting party comes for it, so have a weapon ready. Every Refractory you place brings one too.',
            'From the first horde night on, a death without a placed Home Block is final.',
            'Mobs on a horde night appear at least 64 blocks away from it.'], [item(MOD + 'home_block')], [xp(50), kit('basic', 2)], ['start']),
        ('light', 2, 1.5, 'Keep the lights on', [
            'Zombies do not spawn on their own where block light is 5 or more, by day or by night.',
            'They do not burn in daylight, so an unlit yard stays dangerous at noon.',
            'Shooting is loud. Zombies come from 64 blocks away to look, and a long firefight draws a whole herd.'], [item('minecraft:torch', 64)], [xp(30)], ['start']),
        ('walls0', 4, 0, 'Walls first', [
            'Every block has its own health. Cobblestone has 400, oak logs have 300.',
            'Build the strong wall inside and the cheap wall outside.'], [item('minecraft:cobblestone', 256)], [xp(50), give('minecraft:oak_log', 32)], ['home']),
        ('repair0', 4, 1.5, 'Repair what they break', [
            'Damage to blocks stays until you repair it. Right-click a damaged block with a repair kit; it uses that block\'s own material.',
            'Crouch and right-click the air to open the kit.'], [item(MOD + 'basic_repair_kit')], [give('minecraft:iron_ingot', 8)], ['home']),
        ('gun1', 6, 0, 'Your first gun', [
            'Craft one at a gun workbench, or find one in a supply crate in a ruined house.',
            'Basic ammunition can always be made by hand.'], [gun(1)], [xp(80), crate()], ['walls0']),
        ('meds0', 6, 1.5, 'Patch yourself up', [
            'Cotton makes bandages. From day 4 a zombie bite can infect you, so carry a cure when you go looting: garlic, sage and honey, or two of each and a glass bottle, make herbal antibiotics. Each dose takes 25 off your infection.'], [item('alekseyssurvival:bandage', 4)], [give(MOD + 'cotton_seeds', 4), give(MOD + 'garlic_seeds', 4), give(MOD + 'yarrow_seeds', 2), give(MOD + 'sage_seeds', 4)], ['walls0']),
        ('night1', 8, 0, 'The first night', [
            'About 40 mobs come for each base. The night does not end until they are all dead, and nobody can sleep through it.'], [night(1)], [xp(200), crate(2), kit('basic', 4)], ['gun1'], 'minecraft:zombie_head'),
    ]),
    ('andesite', '2. Andesite (H1)', 'create:andesite_alloy', 'Runners, armored zombies and miners join the horde.', [
        ('alloy', 0, 0, 'Andesite alloy', ['Create starts here. Everything that turns is made of this.'], [item('create:andesite_alloy', 16)], [xp(50)], []),
        ('wheel', 2, 0, 'Something that spins', ['A water wheel gives free rotation for as long as the water runs.'], [item('create:water_wheel')], [give('create:shaft', 16), give('create:cogwheel', 8)], ['alloy']),
        ('press', 4, -.75, 'Press', ['Plates come from the press. You need a lot of them later.'], [item('create:mechanical_press')], [xp(60)], ['wheel']),
        ('mixer', 4, .75, 'Mixer', ['The mixer makes alloys and, later, gunpowder.'], [item('create:mechanical_mixer')], [xp(60)], ['wheel']),
        ('ores', 6, 1.5, 'No free ore', [
            'Create drills cannot break ore, and quarries do not run in the overworld.',
            'Until week 10, ore comes from your own pickaxe. Strip mining between Y 16 and Y 60 stays fairly safe; deep caves do not.'], [tick()], [give('minecraft:iron_pickaxe')], ['press']),
        ('r1', 6, 0, 'Refractory I', ['A Refractory is a second home. The horde goes for the nearest one, and you only lose when all of them fall.'], [item(MOD + 'refractory_r1')], [kit('reinforced', 2)], ['press']),
        ('bandoleer', 6, -1.5, 'Ammo Bandoleer', ['It holds five stacks of ammunition and refills your inventory as you shoot.'], [item(MOD + 'bandoleer')], [xp(60)], ['press']),
        ('night2', 8, 0, 'The rush', ['Kill the miners first: they dig through walls much faster than the others.'], [night(2)], [xp(300), crate(2), forceload(4)], ['r1'], 'minecraft:zombie_head'),
    ]),
    ('brass', '3. Brass (H2)', 'create:brass_ingot', 'Spitters shoot over walls and bloaters burst against them.', [
        ('brassingot', 0, 0, 'Brass', ['Copper and zinc in a heated mixer.'], [item('create:brass_ingot', 32)], [xp(80)], []),
        ('precision', 2, 0, 'Precision mechanism', ['Your first sequenced assembly. Ammunition lines use the same idea later.'], [item('create:precision_mechanism', 4)], [xp(120)], ['brassingot']),
        ('deployer', 4, 1.5, 'Hands for the machine', ['Deployers put items onto parts moving past. Automated cartridges need them.',
            'An ammo line costs half of hand-made ammo. Start it with one round of the caliber you want, deploy a copper sheet, gunpowder and a nugget (iron for pistols and shotguns, steel for rifles), then press.'], [item('create:deployer', 2)], [xp(80)], ['precision']),
        ('smg', 4, 0, 'An H2 gun', ['A gun does 25% more damage for each tier it is above the mob you hit.',
            'Hollow point magazines hit bare zombies harder but do badly against armor. Craft them at the gun smith table.'], [gun(2)], [xp(120), crate()], ['precision']),
        ('gunkit', 4, -1.5, 'Guns wear out', ['A worn gun jams. Keep a repair kit with you.'], [item(MOD + 'gun_repair_kit')], [xp(60)], ['precision']),
        ('r2', 6, 0, 'Refractory II', ['Put it far enough from the first that one breach does not reach both.'], [item(MOD + 'refractory_r2')], [kit('reinforced', 4)], ['smg']),
        ('night4', 8, 0, 'Acid and bloat', ['Shoot bloaters before they touch a wall, and keep turrets out of the spitters\' sight.'], [night(3), night(4)], [xp(500), crate(3), forceload(4)], ['r2'], 'minecraft:zombie_head'),
    ]),
    ('steel', '4. Steel (H3)', 'immersiveengineering:ingot_steel', 'Brutes break whole sections of wall.', [
        ('coke', 0, 0, 'Coke oven', ['Coal becomes coke, and coke becomes steel.'], [item('immersiveengineering:cokebrick', 27)], [xp(80)], []),
        ('blast', 2, 0, 'Blast furnace', ['Slow and hungry, so start it early in the week.'], [item('immersiveengineering:blastbrick', 27)], [xp(80)], ['coke']),
        ('steelingot', 4, 0, 'Steel', ['The gate to every H3 item.'], [item('immersiveengineering:ingot_steel', 32)], [xp(150)], ['blast']),
        ('parts', 6, -1.5, 'Steel components', ['Used in rifles, turrets and machines of this tier.'], [item('immersiveengineering:component_steel', 8)], [xp(100)], ['steelingot']),
        ('rifle', 6, 0, 'An H3 gun', ['Bullets do little to a brute\'s body. Aim for the head, or use a shotgun up close.',
            'FMJ magazines go through armor, and through one more zombie.'], [gun(3)], [xp(150), crate()], ['steelingot']),
        ('r3', 6, 1.5, 'Refractory III', ['By now the horde has 400 mobs per base. Spread them out.'], [item(MOD + 'refractory_r3')], [kit('reinforced', 6)], ['steelingot']),
        ('night5', 8, 0, 'Heavies', ['Screamers call others in. Take them down first.'], [night(5)], [xp(700), crate(3), forceload(4)], ['rifle', 'r3'], 'minecraft:zombie_head'),
    ]),
    ('towers', '5. Infested Towers', MOD + 'gravewarden_heart', 'Optional, except that a field hospital needs one cleared.', [
        ('findtower', 0, 0, 'A tower on the horizon', [
            'Half-built skyscrapers stand at least 1,500 blocks from the middle of the world. Every one is full of sleepers.',
            'Gunfire wakes them, floor by floor. There are rest rooms on floors 2, 4 and 6.'], [kill(MOD + 'blighted_walker', 25)], [xp(100)], []),
        ('warden', 2, 0, 'The Gravewarden', [
            'It waits near the top. Use the pillars, back away down the stairs, and shoot the glowing heart in its chest.'], [adv('den_cleared', 'Kill a Gravewarden')], [xp(600), crate(4)], ['findtower'], MOD + 'gravewarden_heart'),
        ('hospital', 4, 0, 'Field hospital', ['It treats everybody close to it, and runs on medicine crates.'], [item(MOD + 'field_hospital')], [xp(150)], ['warden']),
        ('threetowers', 4, 1.5, 'Three towers', ['Each one you clear makes the land around it quieter.'], [adv('milestone/den_3', 'Clear three towers')], [xp(1200), crate(6)], ['warden']),
        ('latetower', 6, 1.5, 'A tower at full strength', ['Tower mobs keep pace with the horde until week 9. Clear one when they are at their worst.'], [adv('milestone/den_h5', 'Clear a tower in week 9 or later')], [xp(2000), crate(8)], ['threetowers']),
    ]),
    ('heavy', '6. Heavy Industry (H4)', 'mekanism:alloy_infused', 'Captains lead the warband, and riders come on horses.', [
        ('infuser', 0, 0, 'Metallurgic infuser', ['The first Mekanism machine. It makes almost everything after it.'], [item('mekanism:metallurgic_infuser')], [xp(150)], []),
        ('infused', 2, -.75, 'Infused alloy', ['The gate to H4, together with the advanced circuit.'], [item('mekanism:alloy_infused', 16)], [xp(150)], ['infuser']),
        ('advcircuit', 2, .75, 'Advanced control circuit', ['Turrets and armor of this tier need these.'], [item('mekanism:advanced_control_circuit', 4)], [xp(150)], ['infuser']),
        ('cube', 4, 1.5, 'Stored power', ['A powered turret draws from the one block it stands on. Put it on an energy cube.'], [item('mekanism:basic_energy_cube')], [xp(100)], ['advcircuit']),
        ('cannon', 4, -1.5, 'Big cannons', ['A cannon on a mount hits a whole squad at once, and you aim it yourself.'], [item('createbigcannons:cannon_mount')], [xp(150)], ['infused']),
        ('mg', 4, 0, 'An H4 gun', ['Riders get off at your walls. Shoot the horse first and they arrive one at a time.',
            'Incendiary magazines set what they hit on fire. Brutes do not burn.'], [gun(4)], [xp(200), crate(2)], ['infused', 'advcircuit']),
        ('r4', 6, 0, 'Refractory IV', ['The outer wall should be concrete by now, and the inner one iron.'], [item(MOD + 'refractory_r4')], [kit('heavy', 3)], ['mg']),
        ('night6', 8, 0, 'The warband', ['Mobs near a captain are stronger. Find the captain.'], [night(6)], [xp(1000), crate(4), forceload(6)], ['r4'], 'minecraft:zombie_head'),
    ]),
    ('strategic', '7. Strategic Weapons (H5)', 'mekanism:elite_control_circuit', 'The last week of the campaign.', [
        ('netherite', 0, 0, 'Netherite', ['The nether is no safer than the overworld. Go in H4 armor or better.'], [item('minecraft:netherite_ingot', 4)], [xp(300)], []),
        ('elite', 2, 0, 'Elite control circuit', ['The gate to H5.'], [item('mekanism:elite_control_circuit', 4)], [xp(300)], ['netherite']),
        ('silo', 4, -1.5, 'Missile launcher', ['Missiles are for the crowd outside your walls. They do not care which blocks are yours.'], [item('ballistix:launcherplatformtier1'), item('ballistix:launchercontrolpaneltier1')], [xp(300)], ['elite']),
        ('fifty', 4, 0, 'An H5 gun', ['A juggernaut has 400 health and most bullets bounce off. A .50 does not.',
            'High explosive magazines are for crowds. Keep them away from your own walls.'], [gun(5)], [xp(300), crate(2)], ['elite']),
        ('r5', 4, 1.5, 'Refractory V', ['Two sheetmetal walls between it and the field: iron outside, steel inside.'], [item(MOD + 'refractory_r5')], [kit('heavy', 6)], ['elite']),
        ('night7', 6, 0, 'Juggernaut', ['1,000 mobs for each base, about fifteen of them juggernauts. Only some are alive at once: as you kill them, the rest move in. Win this and the campaign is over.'], [night(7)], [xp(3000), crate(8), forceload(10)], ['fifty', 'r5'], 'minecraft:wither_skeleton_skull'),
    ]),
    ('endless', '8. Endless', 'mekanism:ultimate_control_circuit', 'The horde stops growing in number and never stops growing in strength.', [
        ('lift', 0, 0, 'Mine Lift', [
            'It leads to a mining world: solid stone and ore, with no caves and no monsters.',
            'It is the only place where a quarry runs. It opens once week 9 is over.'], [item(MOD + 'mine_lift'), dimension(MOD + 'mining', 'Go down')], [xp(500)], []),
        ('quarry', 2, 0, 'Digital Miner', ['Set it up in the mining world and send the ore home.'], [item('mekanism:digital_miner')], [xp(500), forceload(10)], ['lift']),
        ('feast', 0, 1.5, 'Siege Feast', ['Twenty minutes of Resistance, Regeneration, Haste and Speed. Eat it at dusk.'], [item(MOD + 'siege_feast')], [xp(200)], []),
        ('r6', 2, 1.5, 'Refractories VI and VII', ['The strongest there are.'], [item(MOD + 'refractory_r6'), item(MOD + 'refractory_r7')], [kit('military', 6)], ['lift']),
        ('magazine', 4, 0, 'Endless Magazine', ['Carry it, and the gun in your hand never runs dry. Ammunition is the last thing that still limits you.'], [item(MOD + 'endless_magazine')], [xp(2000)], ['quarry']),
        ('night10', 4, 1.5, 'Horde night 10', ['That is week 12. Health goes up 10% every week, with no end. How far can you get?'], [night(10)], [xp(3000), crate(10)], ['r6'], 'minecraft:wither_skeleton_skull'),
    ]),
]


# ---- output -----------------------------------------------------------------------------------------------

def uid(*parts):
    """A stable id. FTB Quests reads it as a signed 64-bit number, so the top bit stays clear."""
    n = int.from_bytes(hashlib.sha256('/'.join(parts).encode()).digest()[:8], 'big') & 0x7FFFFFFFFFFFFFFF
    return f'{n:016X}'


def snbt(v, ind=0):
    pad, end = '\t' * (ind + 1), '\t' * ind
    if isinstance(v, bool): return 'true' if v else 'false'
    if isinstance(v, Long): return f'{int(v)}L'
    if isinstance(v, int): return str(v)
    if isinstance(v, float): return f'{v}d'
    if isinstance(v, str): return json.dumps(v, ensure_ascii=False)
    if isinstance(v, list):
        return '[' + ''.join(f'\n{pad}{snbt(x, ind + 1)}' for x in v) + (f'\n{end}]' if v else ']')
    return '{' + ''.join(f'\n{pad}{k if k.replace("_", "").isalnum() else json.dumps(k)}: {snbt(x, ind + 1)}' for k, x in v.items()) + f'\n{end}}}'


def main():
    lang, ids, count = {}, {}, 0
    if OUT.exists():
        shutil.rmtree(OUT)
    (OUT / 'chapters').mkdir(parents=True)
    (OUT / 'lang').mkdir()
    keys = [q[0] for c in BOOK for q in c[4]]
    assert len(keys) == len(set(keys)), 'quest keys must be unique'
    for order, (ckey, ctitle, cicon, csub, quests) in enumerate(BOOK):
        cid = uid('chapter', ckey)
        lang[f'chapter.{cid}.title'] = ctitle
        lang[f'chapter.{cid}.chapter_subtitle'] = [csub]
        out = []
        for q in quests:
            key, x, y, title, text, tasks, rewards, deps = q[:8]
            qid = uid('quest', key)
            lang[f'quest.{qid}.title'] = title
            lang[f'quest.{qid}.quest_desc'] = [line for t in text for line in (t, '')][:-1]
            entry = {'id': qid, 'x': float(x), 'y': float(y)}
            if len(q) > 8:
                entry['icon'] = {'id': q[8]}
                entry['size'] = 1.5
            if deps:
                assert all(d in keys for d in deps), (key, deps)
                entry['dependencies'] = [uid('quest', d) for d in deps]
            for t in tasks:
                if t['type'] == 'advancement':
                    assert (ADVANCEMENTS / (t['advancement'].removeprefix(MOD) + '.json')).exists(), t['advancement']
            for kind, things in (('tasks', tasks), ('rewards', rewards)):
                entry[kind] = []
                for i, t in enumerate(things):
                    tid = uid(kind, key, str(i))
                    if '_title' in t:
                        lang[f'{kind[:-1]}.{tid}.title'] = t['_title']
                    entry[kind].append({'id': tid} | {k: v for k, v in t.items() if k != '_title'})
            out.append(entry)
            count += 1
        chapter = {'id': cid, 'group': '', 'order_index': order, 'filename': ckey, 'icon': {'id': cicon},
                   'default_quest_shape': '', 'default_hide_dependency_lines': False, 'quests': out, 'quest_links': []}
        (OUT / 'chapters' / f'{ckey}.snbt').write_text(snbt(chapter) + '\n')
    data = {'version': 13, 'default_reward_team': False, 'default_consume_items': False, 'default_autoclaim_rewards': 'disabled',
            'default_quest_shape': 'circle', 'default_quest_disable_jei': False, 'emergency_items_cooldown': 300,
            'drop_loot_crates': False, 'disable_gui': False, 'grid_scale': 0.5, 'pause_game': False, 'lock_message': '',
            # flexible: a task counts even if the quests before it are not done, so nobody gets stuck
            'progression_mode': 'flexible', 'detection_delay': 20, 'show_lock_icons': True, 'drop_book_on_death': False,
            'fallback_locale': 'en_us', 'verify_on_load': False}
    (OUT / 'data.snbt').write_text(snbt(data) + '\n')
    (OUT / 'chapter_groups.snbt').write_text(snbt({'chapter_groups': []}) + '\n')
    (OUT / 'lang' / 'en_us.snbt').write_text(snbt(dict(sorted(lang.items()))) + '\n')
    print(f'{len(BOOK)} chapters, {count} quests')


main()
