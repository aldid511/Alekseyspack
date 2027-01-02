#!/usr/bin/env python3
"""Decides what the server smoke test has to run for a branch, and splits it into parallel jobs.

The rule: every changed file (against main) maps to nothing, to some parts of smoke.py, or to everything.
A file no rule knows means everything, so a version bump, pack.toml, index.toml or mods/ always gets the full test.

Usage: plan.py [--base origin/main] [--only "hills lag"] [--full]   prints matrix=... for $GITHUB_OUTPUT
       plan.py --test
"""
import json, math, os, re, subprocess, sys

HERE = os.path.dirname(os.path.abspath(__file__))
FULL = None
MAX_JOBS = 4
# minutes per part, measured on run 51741048781 (2026-12-25). Only used to balance the jobs: a part that is
# missing here still runs.
MINUTES = dict(quests=.5, loot=.3, loot_spots=1, mobs=.2, powers=1.5, walkers=.7, hunt=4.2, melee=.8, turrets=.1, bullets=1, compat=.3,
               lag=1.1, mining=.2, arena=1, blight=.1, horde=2.3, hills=6.4, testlab=3, village=.1, garden=.2, landmarks=5.5, towns=2,
               cities=1.1, den=.1, showcase=3, atlanta=7)

R = 'custom-mods/alekseyshordes/src/main/'
DATA = R + 'resources/data/alekseyshordes/'
JAVA = R + 'java/dev/aleksey/hordes/'
# first match wins; () = no server test
RULES = [
    (r'.*\.md$', ()),
    (r'(docs|tools)/', ()),
    (r'scripts/(?!ci/)', ()),                       # generators: what they write is committed and has its own rule
    (r'saves/(?!HordeShowcase/)', ()),
    (r'\.github/(?!workflows/smoke\.yml$)', ()),
    (r'(custom-mods/commandmenu|config/commandmenu)/', ()),
    (R + r'resources/assets/alekseyshordes/(textures|models|geo|animations|sounds)/', ()),
    (r'config/ftbquests/', ('quests',)),
    (JAVA + r'explosive/', ('explosives',)),
    (JAVA + r'melee/', ('melee', 'mobs')),
    (JAVA + r'client/', ('quests',)),               # must compile, and the server must still boot
    (JAVA + r'(swarm|breach)/', ('walkers', 'hunt', 'melee', 'lag', 'horde', 'hills', 'testlab')),
    (DATA + r'(structure/landmark/|worldgen/structure/landmark_)', ('landmarks', 'showcase')),
    (DATA + r'(structure|worldgen/template_pool|worldgen/structure)/military', ('landmarks', 'loot_spots')),
    (DATA + r'(structure|worldgen/template_pool|worldgen/structure)/town', ('towns', 'loot_spots', 'showcase')),
    (DATA + r'(structure/city/|worldgen/template_pool/city/|worldgen/structure/city\.json)', ('cities', 'den', 'loot_spots')),
    (JAVA + r'atlanta/', ('atlanta',)),
    (JAVA + r'blight/', ('blight',)),
    (JAVA + r'hotzone/', ('atlanta', 'arena')),
    (DATA + r'(atlanta/|worldgen/structure/atlanta/|worldgen/world_preset/|worldgen/density_function/overworld/atlanta_)', ('atlanta',)),
    (DATA + r'scavenge/', ('loot', 'loot_spots', 'showcase')),
    (r'tacz/', ('bullets', 'turrets', 'compat', 'testlab')),
    (R + r'resources/data/test_world/|scripts/ci/testlab\.json', ('testlab', 'compat')),
]


def all_parts():
    """Read from smoke.py, so a part added there is picked up without touching this file."""
    text = open(os.path.join(HERE, 'smoke.py')).read()
    found = re.search(r'^    parts = \(([^)]*)\)', text, re.M)
    return [p.strip() for p in found[1].split(',') if p.strip()] + ['showcase', 'atlanta']


def pick(files):
    """The parts these changed files need, or FULL."""
    parts = set()
    for f in files:
        rule = next((p for pattern, p in RULES if re.match(pattern, f)), FULL)
        if rule is FULL:
            print(f'full test because of {f}', file=sys.stderr)
            return FULL
        parts.update(rule)
    return parts


def split(parts):
    """Longest part first into the job with the least to do."""
    jobs = [[0, []] for _ in range(max(1, min(MAX_JOBS, math.ceil(sum(MINUTES.get(p, 2) for p in parts) / 6))))]
    for p in sorted(parts, key=lambda p: -MINUTES.get(p, 2)):
        job = min(jobs, key=lambda j: j[0])
        job[0] += MINUTES.get(p, 2)
        job[1].append(p)
    return [' '.join(j[1]) for j in jobs if j[1]]


def test():
    every = all_parts()
    assert {'quests', 'hills', 'den', 'showcase'} <= set(every), every
    assert sorted(' '.join(split(every)).split()) == sorted(every), 'a full run must cover every part once'
    for _, parts in RULES:
        assert set(parts) <= set(every), f'no such part in smoke.py: {set(parts) - set(every)}'
    assert pick(['docs/a.md', 'tools/x.py', 'balancing.md']) == set()
    assert pick([JAVA + 'swarm/Swarm.java']) >= {'hills', 'hunt'}
    for f in ('pack.toml', 'index.toml', 'mods/a.pw.toml', 'custom-mods/alekseyshordes/gradle.properties',
              'scripts/ci/smoke.py', 'kubejs/server_scripts/balance.js', JAVA + 'mixin/MobMixin.java'):
        assert pick(['docs/a.md', f]) is FULL, f
    print('plan.py: ok')


def main(argv):
    if '--test' in argv:
        return test()
    opt = lambda name: argv[argv.index(name) + 1] if name in argv else ''
    if opt('--only').strip():
        jobs = [' '.join(opt('--only').split())]
    else:
        parts = FULL
        if '--full' not in argv:
            diff = subprocess.run(['git', 'diff', '--name-only', '--no-renames', opt('--base') + '...HEAD'], capture_output=True, text=True)
            if diff.returncode == 0:
                parts = pick(diff.stdout.split('\n')[:-1])
        every = all_parts()
        jobs = split(every if parts is FULL else [p for p in every if p in parts])
    for job in jobs:
        print(f'job: {job}', file=sys.stderr)
    print('matrix=' + json.dumps([{'job': i + 1, 'only': only} for i, only in enumerate(jobs)]))


if __name__ == '__main__':
    main(sys.argv[1:])
