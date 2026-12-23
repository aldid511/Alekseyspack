#!/usr/bin/env python3
"""Starts the server in the current folder, checks our content over RCON, prints the results, exits 1 on a failure."""
import glob, re, socket, struct, subprocess, sys, time, zipfile

FAILED = []


def check(name, ok, detail=''):
    print(('PASS ' if ok else 'FAIL ') + name + (': ' + detail.strip()[:300] if detail else ''), flush=True)
    if not ok:
        FAILED.append(name)


class Rcon:
    def __init__(self):
        self.s = socket.create_connection(('127.0.0.1', 25575), 30)
        self.s.settimeout(180)
        self.send(3, 'smoke')

    def _read(self, n):
        b = b''
        while len(b) < n:
            c = self.s.recv(n - len(b))
            if not c:
                raise ConnectionError('server closed')
            b += c
        return b

    def send(self, kind, text):
        body = struct.pack('<ii', 1, kind) + text.encode() + b'\0\0'
        self.s.sendall(struct.pack('<i', len(body)) + body)
        n = struct.unpack('<i', self._read(4))[0]
        return self._read(n)[8:-2].decode('utf8', 'replace')

    def __call__(self, cmd):
        out = self.send(2, cmd)
        print(f'> {cmd}\n  {out[:400]}', flush=True)
        return out


def number(text):
    m = re.search(r'(-?\d+)', text)
    return int(m[1]) if m else 0


def count(rc, selector, where=''):
    out = rc(f'execute {where} if entity {selector}')
    m = re.search(r'ount: (\d+)', out)
    return int(m[1]) if m else 0


def main():
    print('== block and item ids with "turret" in the mod jars')
    for jar in sorted(glob.glob('mods/*.jar')):
        with zipfile.ZipFile(jar) as z:
            ids = sorted({f'{m[1]}:{m[2]}' for n in z.namelist() if (m := re.fullmatch(r'assets/([^/]+)/blockstates/(.*turret.*)\.json', n))})
        if ids:
            print(jar, ids)
    log = open('console.log', 'w')
    srv = subprocess.Popen(['bash', 'run.sh', 'nogui'], stdout=log, stderr=subprocess.STDOUT, stdin=subprocess.PIPE)
    start = time.time()
    while 'RCON running' not in open('console.log', errors='replace').read():
        if srv.poll() is not None or time.time() - start > 600:
            print(open('console.log', errors='replace').read()[-6000:])
            sys.exit('the server did not start')
        time.sleep(3)
    print(f'server up after {time.time() - start:.0f} s')
    rc = Rcon()
    try:
        run(rc)
    finally:
        try:
            rc('stop')
        except Exception:
            pass
        try:
            srv.wait(90)
        except subprocess.TimeoutExpired:
            srv.kill()
    text = open('console.log', errors='replace').read()
    bad = [l for l in text.splitlines() if 'alekseyshordes' in l.lower() and re.search(r'/ERROR\]|Exception|Couldn.t parse|Failed to', l)]
    print('\n'.join(bad[:40]))
    check('no errors that name our mod in the log', not bad, f'{len(bad)} lines')
    sys.exit(1 if FAILED else 0)


def run(rc):
    # den tower
    out = rc('locate structure alekseyshordes:den_skyscraper')
    m = re.search(r'\[(-?\d+), [^,]+, (-?\d+)\]', out)
    check('a den tower exists in the world', bool(m), out)
    if m:
        x, z = int(m[1]), int(m[2])
        check('it is at least 1,500 blocks from 0, 0', (x * x + z * z) ** .5 >= 1480, f'{x} {z}')
        rc(f'forceload add {x - 80} {z - 80} {x + 80} {z + 80}')
        for _ in range(30):
            time.sleep(4)
            if count(rc, '@e[type=marker,tag=ah_den_corner]') >= 2:
                break
        check('boss marker', count(rc, '@e[type=marker,tag=ah_den_core]') == 1)
        check('arena corner markers', count(rc, '@e[type=marker,tag=ah_den_corner]') == 2)
        n = count(rc, '@e[tag=den_sleeper]')
        check('den mobs', n > 300, str(n))
        rc('data get entity @e[type=marker,tag=ah_den_core,limit=1] Pos')
        rc(f'forceload remove {x - 80} {z - 80} {x + 80} {z + 80}')
    # mining dimension
    rc('execute in alekseyshordes:mining run forceload add 0 0 31 31')
    time.sleep(8)
    ores = {}
    for ore in ('minecraft:iron_ore', 'minecraft:coal_ore', 'create:zinc_ore', 'mekanism:osmium_ore'):
        ores[ore] = 0 if 'No blocks' in (o := rc(f'execute in alekseyshordes:mining run fill 0 1 0 31 30 31 minecraft:stone replace {ore}')) else number(o)
    check('vanilla ore in the mining dimension', ores['minecraft:iron_ore'] > 0, str(ores))
    check('modded ore in the mining dimension', ores['create:zinc_ore'] + ores['mekanism:osmium_ore'] > 0, str(ores))
    # mobs of every stage
    rc('forceload add -16 -16 15 15')
    time.sleep(5)
    for week in (1, 4, 5, 7, 10, 14, 20):
        out = rc(f'execute positioned 0 300 0 run horde squad {week}')
        check(f'week {week} squad', 'Spawned 10' in out, out)
    check('riders sit on horses', count(rc, '@e[type=minecraft:zombie_horse,tag=ah_mount]') > 0)
    rc('horde clear')
    # every turret block: break it, repair it, compare
    names = set()
    for jar in glob.glob('mods/*.jar'):
        with zipfile.ZipFile(jar) as zf:
            names |= {f'{m[1]}:{m[2]}' for n in zf.namelist() if (m := re.fullmatch(r'assets/([^/]+)/blockstates/(.*turret.*)\.json', n))}
    for b in sorted(names - {'alekseyshordes:turret_wreck'}):
        out = rc(f'setblock 8 250 8 {b}')
        if 'Changed' not in out:
            continue
        time.sleep(.3)
        before = rc('data get block 8 250 8')
        if 'not a block entity' in before:
            print('  no block entity, breaks like any block')
            rc('setblock 8 250 8 air')
            continue
        broke = rc('horde hitblock 8 250 8 100000')
        wreck = 'passed' in rc('execute if block 8 250 8 alekseyshordes:turret_wreck')
        rc('horde fixturret 8 250 8')
        after = 'passed' in rc(f'execute if block 8 250 8 {b}')
        check(f'{b} breaks to a wreck and comes back', wreck and after, broke)
        rc('setblock 8 250 8 air')
    for item in ('miners_stew', 'endless_magazine', 'mine_lift', 'bandoleer'):
        check(f'recipe {item}', 'Unknown' not in rc(f'recipe give @a alekseyshordes:{item}'))


main()
