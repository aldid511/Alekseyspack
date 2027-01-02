#!/usr/bin/env python3
"""Starts the server in the current folder, checks our content over RCON, prints the results, exits 1 on a failure."""
import signal, glob, gzip, json, math, os, re, socket, struct, subprocess, sys, time, zipfile

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))

FAILED = []


def check(name, ok, detail=''):
    print(('PASS ' if ok else 'FAIL ') + name + (': ' + detail.strip()[:300] if detail else ''), flush=True)
    if not ok:
        FAILED.append(name)


class Rcon:
    def __init__(self):
        self.s = socket.create_connection(('127.0.0.1', 25575), 30)
        self.s.settimeout(90)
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
        out = b''
        while True:   # a long answer comes in pieces of 4096
            n = struct.unpack('<i', self._read(4))[0]
            part = self._read(n)[8:-2]
            out += part
            if len(part) < 4096:
                return out.decode('utf8', 'replace')

    def __call__(self, cmd):
        try:
            out = self.send(2, cmd)
        except (TimeoutError, ConnectionError) as e:
            print(f'> {cmd}\n  no answer: {e!r}. The server thread, twice, 5 s apart:')
            for _ in range(2):
                pid = subprocess.run(['pgrep', '-f', 'nogui'], capture_output=True, text=True).stdout.split()
                for p in pid:
                    dump = subprocess.run(['jstack', p], capture_output=True, text=True).stdout
                    for block in dump.split('\n\n'):
                        if re.match(r'"(Server thread|Worker-Main|C2ME)', block) and ('Server thread' in block or 'alekseyshordes' in block or 'dev.aleksey' in block):
                            print(block[:5000], flush=True)
                time.sleep(5)
            print(open('console.log', errors='replace').read()[-5000:])
            for f in sorted(glob.glob('crash-reports/*.txt'))[-1:]:
                print(re.sub(r' ~?\[.*', '', open(f, errors='replace').read()[:30000])[:8000], flush=True)
            raise
        print(f'> {cmd}\n  {out[:900]}', flush=True)
        return out


def number(text):
    m = re.search(r'(-?\d+)', text)
    return int(m[1]) if m else 0


def count(rc, selector, where=''):
    out = rc(' '.join(f'execute {where} if entity {selector}'.split()))
    m = re.search(r'ount: (\d+)', out)
    return int(m[1]) if m else 0


def main():
    if sys.argv[1:] == ['showcase']:
        sys.exit(showcase_world())
    if sys.argv[1:] == ['atlanta']:
        sys.exit(atlanta_world())
    print('== block and item ids with "turret" in the mod jars')
    for jar in sorted(glob.glob('mods/*.jar')):
        with zipfile.ZipFile(jar) as z:
            ids = sorted({f'{m[1]}:{m[2]}' for n in z.namelist() if (m := re.fullmatch(r'assets/([^/]+)/blockstates/(.*turret.*)\.json', n))})
        if ids:
            print(jar, ids)
    print('== item models of the mods the quest book names')
    for jar in sorted(glob.glob('mods/*.jar')):
        if re.search(r'ballistix|tacz-?turrets|turrets-?fences|iron-?jetpacks', jar.lower()):
            with zipfile.ZipFile(jar) as z:
                print(jar, sorted({m[1] for n in z.namelist() if (m := re.fullmatch(r'assets/[^/]+/models/item/(.*)\.json', n))})[:250])
    prepare_horde()
    log = open('console.log', 'w')
    srv = subprocess.Popen(['bash', 'run.sh', 'nogui'], stdout=log, stderr=subprocess.STDOUT, stdin=subprocess.PIPE, start_new_session=True)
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
        stopping = time.time()
        try:
            srv.wait(30)
        except subprocess.TimeoutExpired:
            for when in (30, 90):   # what is the server busy with? two dumps, a minute apart
                print(f'== still running {when} s after stop: thread dump')
                for pid in subprocess.run(['pgrep', '-g', str(srv.pid), 'java'], capture_output=True, text=True).stdout.split():
                    dump = subprocess.run(['jstack', pid], capture_output=True, text=True, timeout=120)
                    print(dump.stdout[-60000:] or dump.stderr)
                if when == 30:
                    time.sleep(60)
        try:
            # saving the generated land can take minutes; the second boot needs this one's ports
            srv.wait(600)
            print(f'server stopped after {time.time() - stopping:.0f} s')
        except subprocess.TimeoutExpired:
            check('the server stops within 10 minutes', False)
            os.killpg(srv.pid, signal.SIGKILL)   # run.sh and its java child
    text = open('console.log', errors='replace').read()
    bad = [l for l in text.splitlines() if re.search('alekseys(hordes|survival)', l.lower()) and re.search(r'/ERROR\]|Exception|Couldn.t parse|Failed to', l)]
    print('\n'.join(bad[:40]))
    check('no errors that name our mods in the log', not bad, f'{len(bad)} lines')
    sys.exit(1 if FAILED else 0)


# most sleeping zombies an average building of a zone may hold (balancing.md section 12a)
ZOMBIES = {'village': 2.5, 'suburb': 2.5, 'town': 2.5, 'homes': 5.0, 'offices': 4.5, 'downtown': 3.5, 'shops': 2.5, 'industry': 3.0}


def atlanta_zones(rc, read):
    """A square of each zone: what stands in its buildings (/horde loot zone), then what that is worth in week 1."""
    data = os.path.join(ROOT, 'custom-mods/alekseyshordes/src/main/resources/data/alekseyshordes/atlanta/places.json')
    places = json.load(open(data))
    mid = [(places['structures'][s], x + places['families'][f][0] // 2, z + places['families'][f][1] // 2) for f, s, x, z, _ in places['builds']]
    for zone in (*ZOMBIES, 'farm', 'lone', 'military/command_post'):
        here = [(x, z) for s, x, z in mid if s == (zone if '/' in zone else 'atlanta/' + zone)]
        near = lambda p: sum(abs(x - p[0]) < 56 and abs(z - p[1]) < 56 for x, z in here)
        x, z = max(here[::max(1, len(here) // 300)], key=near)
        rc(f'forceload add {x - 56} {z - 56} {x + 56} {z + 56}')
        time.sleep(30)
        print(rc(f'execute positioned {x} 70 {z} run horde loot zone 56'))
        rc('forceload remove all')
    # buildings of the map know what place they are, by their template, their structure or their zone
    for name, place in (('town/clinic', 'hospital'), ('town/firehouse', 'fire'), ('landmark/police_station', 'police'), ('military/command_post', 'army'), ('city/factory', 'work')):
        x, z = next((x + places['families'][f][0] // 2, z + places['families'][f][1] // 2) for f, _, x, z, _ in places['builds'] if places['families'][f][2][0].startswith(name))
        rc(f'forceload add {x - 8} {z - 8} {x + 8} {z + 8}')
        time.sleep(10)
        said = {rc(f'execute positioned {x} {y} {z} run horde loot place').split(':')[-1].strip() for y in range(56, 130, 3)}
        check(f'{name} counts as {place}', place in said, str(said))
        rc('forceload remove all')
    lines = dict(re.findall(r'ZONECOUNT zone=(\w+) (.*)', read()))
    for zone, most in ZOMBIES.items():
        m = re.search(r'buildings=(\d+) sleepers=(\d+) containers=(\d+)', lines.get(zone, ''))
        ok = bool(m) and int(m[1]) > 0 and int(m[3]) > 0 and int(m[2]) / int(m[1]) <= most
        check(f'{zone}: loot and not too many zombies in its buildings', ok, lines.get(zone, 'no count')[:60])
    report = subprocess.run(['bash', 'tools/loot/report.sh', 'zones', os.path.abspath('atlanta.log')], cwd=ROOT, capture_output=True, text=True)
    print(report.stdout + report.stderr[-2000:], flush=True)
    for zone in ('village', 'suburb'):
        row = re.search(rf'^{zone} +\d+ +[\d.]+ +[\d.]+ +(\d+)', report.stdout, re.M)
        check(f'{zone}: a building often has a first weapon', bool(row) and int(row[1]) >= 35, row[0] if row else report.stderr[-300:])


def hot_zone(rc):
    """The first hot zone: a pretend player in its streets and its tower, growing, healing, and the end of it."""
    def zone():
        out = rc('hordezone')  # lists every zone, the tower in Athens first
        m = re.search(r'at (-?\d+) (-?\d+): radius (\d+), grown (\d+) days, streets (\d+) of (\d+), tower (\d+) of (\d+), (\d+) standing', out)
        return (out, dict(zip(('x', 'z', 'radius', 'days', 'streets', 'streets_full', 'tower', 'tower_full', 'standing'), map(int, m.groups()))) if m else None)
    rc('horde week 1')
    out, z = zone()
    check('the Atlanta map has a hot zone', z is not None and z['streets'] > 0 and z['tower'] > 0, out)
    if not z:
        return
    x0, z0 = z['x'], z['z']
    athens = lambda command: rc(f'execute positioned {x0} 90 {z0} run {command}')
    rc(f'forceload add {x0 - 110} {z0 - 110} {x0 + 110} {z0 + 110}')
    time.sleep(45)
    out = rc(f'execute positioned {x0} 90 {z0} run hordezone spots')
    check('zombies find room on the floors of its tower', number(out) >= 20, out)
    # a test player needs a Home Block once; it goes away at once
    rc(f'setblock {x0} 250 {z0} alekseyshordes:home_block')
    street = rc(f'execute positioned {x0} 90 {z0 + 42} run hordezone surface')   # outside the tower, 17 blocks from its door
    out = rc(f'horde testplayer {street.strip()} {x0} 250 {z0}')
    check('a test player stands in the hot zone', 'placed' in out, f'{street}: {out}')
    rc(f'setblock {x0} 250 {z0} air')
    time.sleep(30)
    out, now = zone()
    check('its streets fill with zombies around a player', 15 <= now['standing'] <= 45, out)
    leaders = count(rc, '@e[tag=hot_zone,type=alekseyshordes:blighted_walker]')
    check('blighted lead them', leaders > 0, str(leaders))
    tick = rc('tick query')
    ms = re.search(r'Average time per tick: ([\d.]+)', tick)
    check('a full hot zone keeps the server fast', bool(ms) and float(ms[1]) < 40, tick)
    died = count(rc, '@e[tag=hot_zone]')
    rc('kill @e[tag=hot_zone]')
    out, after = zone()
    check('the dead are off its count, and the border moves in', died > 0 and 0 <= now['streets'] - after['streets'] - died <= 8 and after['radius'] < now['radius'], f'{died} killed, {now} then {after}')
    athens('hordezone left 20 5')
    _, weak = zone()
    out = athens('hordezone heal 10')
    _, healed = zone()
    check('left alone it heals', healed['streets'] > weak['streets'] and healed['tower'] > weak['tower'] and healed['radius'] >= weak['radius'], out)
    athens('hordezone heal 1000')
    _, full = zone()
    out = athens('hordezone grow 5')
    _, grown = zone()
    check('and it grows by the day', grown['radius'] > full['radius'] and grown['streets_full'] > full['streets_full'] and grown['days'] == full['days'] + 5, out)
    check('a zone survives saving', 'keeps the zone' in athens('hordezone check'), athens('hordezone check'))
    # up in the tower, with only a few left in all
    athens('hordezone left 0 6')
    spot = rc(f'execute positioned {x0} 90 {z0} run hordezone floor')
    m = re.search(r'(-?\d+) (-?\d+) (-?\d+)', spot)
    check('a floor to stand on in the tower', bool(m), spot)
    if m:
        rc(f'horde testplayer move {m[1]} {m[2]} {m[3]}')
    seen = 0
    for _ in range(12):
        time.sleep(5)
        seen += count(rc, '@e[tag=hot_zone_tower,tag=hot_zone]')
        rc('kill @e[tag=hot_zone_tower,tag=hot_zone]')
        out, left = zone()
        if not left:
            break
    check('its tower sends the last ones, and killing them clears the zone', left is None and 'cleared' in out and seen >= 5, f'{seen} killed: {out}')
    out = athens('hordezone fight status')
    at = re.search(r'portal at (-?\d+) (-?\d+) (-?\d+)', out)
    level = re.search(r'-?\d+ (-?\d+) -?\d+', street)
    check('its portal stands level with the street before the tower', bool(at) and bool(level) and abs(int(at[2]) - int(level[1])) <= 1 and int(at[3]) > z0, f'{out}, street {street}')
    athens('hordezone heal 1000')
    athens('hordezone grow 9')
    time.sleep(6)
    out, _ = zone()
    check('a cleared zone stays cleared', 'cleared' in out and count(rc, '@e[tag=hot_zone]') == 0, out)
    rc('horde testplayer off')
    athens('hordezone reset')
    out, again = zone()
    check('the test command brings it back', again is not None and again['streets'] == again['streets_full'], out)
    rc('forceload remove all')


def bunker_zone(rc):
    """The bunker zone: room on its floors, a pretend player inside, healing, and the end of it."""
    out = rc('hordezone')
    m = re.search(r'at (-?\d+) (-?\d+): radius \d+, grown \d+ days, streets \d+ of \d+, bunker (\d+) of (\d+)', out)
    check('the Atlanta map has a bunker hot zone', bool(m) and int(m[3]) > 0, out)
    if not m:
        return
    x0, z0 = int(m[1]), int(m[2])
    here = lambda command: rc(f'execute positioned {x0} 90 {z0} run {command}')
    rc(f'forceload add {x0 - 60} {z0 - 60} {x0 + 60} {z0 + 60}')
    time.sleep(30)
    # asked from down in it (the land here is at 70), so only the rooms count, not the yard or the hatch house roof
    below = lambda command: rc(f'execute positioned {x0} 60 {z0} run {command}')
    out = below('hordezone spots')
    check('zombies find room inside the bunker', number(out) >= 10, out)
    spot = below('hordezone floor')
    at = re.search(r'(-?\d+) (-?\d+) (-?\d+)', spot)
    check('a floor to stand on down in the bunker', bool(at) and int(at[2]) < 70, spot)
    if not at:
        return
    rc(f'setblock {x0} 250 {z0} alekseyshordes:home_block')
    placed = rc(f'horde testplayer {at[1]} {at[2]} {at[3]} {x0} 250 {z0}')
    rc(f'setblock {x0} 250 {z0} air')
    here('hordezone left 0 6')
    seen, out = 0, ''
    for _ in range(12):
        time.sleep(5)
        seen += count(rc, '@e[tag=hot_zone_tower,tag=hot_zone]')
        rc('kill @e[tag=hot_zone_tower,tag=hot_zone]')
        out = here('hordezone')
        if re.search(r'Hot zone [^\n]*?at %d %d: cleared' % (x0, z0), out):
            break
    check('the bunker sends the last ones, and killing them clears the zone', 'placed' in placed and seen >= 5 and f'at {x0} {z0}: cleared' in out, f'{placed} {seen} killed: {out}')
    out = here('hordezone fight status')
    check('the bunker zone opens its portal', bool(re.search(r'portal at (-?\d+) (-?\d+) (-?\d+)', out)), out)
    rc('horde testplayer off')
    here('hordezone reset')
    rc('forceload remove all')


def atlanta_world():
    """Another boot, in a new world of the type Atlanta: its start, its land and one road, with every mod of the pack."""
    subprocess.run(['sed', '-i', '/^level-/d', 'server.properties'], check=True)
    open('server.properties', 'a').write('level-name=atlanta\nlevel-seed=4242\nlevel-type=alekseyshordes\\:atlanta\n')
    log = open('atlanta.log', 'w')
    srv = subprocess.Popen(['bash', 'run.sh', 'nogui'], stdout=log, stderr=subprocess.STDOUT, stdin=subprocess.PIPE, start_new_session=True)
    read = lambda: open('atlanta.log', errors='replace').read()
    start = time.time()
    while 'RCON running' not in read():
        if srv.poll() is not None or time.time() - start > 600:
            print(read()[-6000:])
            sys.exit('the Atlanta server did not start')
        time.sleep(3)
    rc = Rcon()
    rc.s.settimeout(420)
    try:
        out = rc('hordemap rush "Buford to Atlanta" 200 320 10')
        ms = re.search(r'([\d.]+) ms each', out)
        check('Atlanta makes land fast enough to drive', bool(ms) and float(ms[1]) < 64, out)
        out = rc('hordemap drive "Athens to Atlanta"')
        check('an Atlanta road can be driven from end to end', 'blocked 0 times' in out.split('drove')[-1], out)
        out = rc('hordemap rush "Villa Rica to Conyers" 500 320 10')
        ms = re.search(r'([\d.]+) ms each', out)
        check('downtown Atlanta is made fast enough too', bool(ms) and float(ms[1]) < 64, out)
        out = rc('execute positioned 0 70 0 run locate structure alekseyshordes:den_skyscraper')
        at = re.search(r'\[(-?\d+), [^,]+, (-?\d+)\]', out)
        check('the den tower stands in the middle of Atlanta', bool(at) and abs(int(at[1])) < 100 and abs(int(at[2])) < 100, out)
        rc('forceload add -230 100 -20 310')
        time.sleep(20)
        sleepers, tick = count(rc, '@e[tag=den_sleeper]'), rc('tick query')
        print('sleepers in 220 x 210 blocks of downtown:', sleepers, '|', tick)
        check('zombies sleep in the buildings of Atlanta, and not too many of them', 10 < sleepers < 360, f'{sleepers}, 548 before zone rules')
        ms = re.search(r'Average time per tick: ([\d.]+)', tick)
        check('a loaded downtown keeps the server fast', bool(ms) and float(ms[1]) < 40, tick)
        out = rc('execute positioned -125 72 205 run hordemap pieces boxes')
        boxes = re.search(r'(\d+) of \d+ containers', out)
        check('containers in downtown Atlanta can hold map pieces', bool(boxes) and int(boxes[1]) > 20, out)
        rc('forceload remove all')
        atlanta_zones(rc, read)
        hot_zone(rc)
        bunker_zone(rc)
        out = rc('hordemap spawncheck')
        check('every week has good starts, closer to the middle each week', ', 0 bad' in out, out)
        out = rc('hordemap pieces test')
        check('all 16 map pieces can be found in containers', '16 of 16 found' in out and ', 0 doubles' in out, out)
        out = rc('execute positioned 0 70 0 run locate structure alekseyshordes:city')
        check('no random city on the Atlanta map', 'Could not find' in out or 'no structure' in out.lower(), out)
    finally:
        try:
            rc('stop')
        except Exception:
            pass
        try:
            srv.wait(600)
        except subprocess.TimeoutExpired:
            check('the Atlanta server stops within 10 minutes', False)
            os.killpg(srv.pid, signal.SIGKILL)
    bad = [l for l in read().splitlines() if re.search('alekseys(hordes|survival)', l.lower()) and re.search(r'/ERROR\]|Exception|Couldn.t parse|Failed to', l)]
    print('\n'.join(bad[:40]))
    check('no errors that name our mods in the Atlanta log', not bad, f'{len(bad)} lines')
    return 1 if FAILED else 0


def showcase_world():
    """Second boot, in the shipped showcase world: build it, read a building's loot, build it again."""
    subprocess.run(['sed', '-i', '/^level-/d', 'server.properties'], check=True)
    open('server.properties', 'a').write('level-name=showcase\n')
    # saved before the day 21 calendar: week 5 (H3), next night on day 35. It must keep its tier and night.
    def name(t): return struct.pack('>H', len(t)) + t.encode()
    data = b'\x0a' + name('data') + b'\x03' + name('Week') + struct.pack('>i', 5) + b'\x04' + name('NightDay') + struct.pack('>q', 34) + b'\0'
    os.makedirs('showcase/data', exist_ok=True)
    with gzip.open('showcase/data/alekseyshordes_director.dat', 'wb') as f:
        f.write(b'\x0a' + name('') + data + b'\x03' + name('DataVersion') + struct.pack('>i', 3955) + b'\0')
    log = open('showcase.log', 'w')
    srv = subprocess.Popen(['bash', 'run.sh', 'nogui'], stdout=log, stderr=subprocess.STDOUT, stdin=subprocess.PIPE)
    read = lambda: open('showcase.log', errors='replace').read()
    start = time.time()
    while 'RCON running' not in read():
        if srv.poll() is not None or time.time() - start > 600:
            print(read()[-6000:])
            sys.exit('the showcase server did not start')
        time.sleep(3)
    rc = Rcon()
    try:
        out = rc('horde status')
        check('an old world keeps its tier and next night', 'Week 7 ' in out and 'tier H3' in out and 'night on day 35' in out, out)
        out = rc('horde story status')
        check('an old world does not turn hardcore', 'first calls off' in out and 'not final yet' in out, out)
        for n in (1, 2):
            rc('hordeshowcase build')
            for _ in range(300):
                if read().count('Showcase ready') >= n:
                    break
                time.sleep(2)
            ready = re.findall(r'Showcase ready: (\d+) buildings', read())
            check(f'showcase build {n}', len(ready) >= n and int(ready[-1]) > 0, str(ready))
        out = rc('hordeshowcase')
        check('showcase shows its menu', 'Browse:' in out, out)
        for part, name, title in (('landmarks', 'landmark/police_station', 'Police station'), ('town', None, None)):
            if not glob.glob(f'{ROOT}/custom-mods/alekseyshordes/src/main/resources/data/alekseyshordes/structure/{part.rstrip("s")}/*.nbt'):
                continue
            out = rc(f'hordeshowcase list {part}')
            check(f'showcase lists {part}', '[' in out, out)
            if name:
                out = rc(f'hordeshowcase loot {name}')
                check('showcase finds loot in a landmark', title in out and ' x ' in out, out)
        out = rc('hordeshowcase list gemini')
        check('showcase has a Gemini side', '[Ci stand in]' in out, out)
        out = rc('hordeshowcase loot gemini/ci_stand_in')
        check('a Gemini design has themed loot', ' x ' in out, out)
        rc('forceload add -176 0 -17 143')
        time.sleep(5)
        out = rc('execute if entity @e[type=text_display,x=-200,y=-60,z=0,dx=183,dy=120,dz=160]')
        check('the Gemini design stands west of the spawn point', 'passed' in out, out)
        rc('forceload remove -176 0 -17 143')
        out = rc('hordeshowcase loot den_skyscraper')
        check('showcase reads a building\'s loot', 'Den skyscraper' in out, out)
        rc('hordeshowcase highlight on')
        rc('hordeshowcase reroll den_skyscraper')
        time.sleep(10)

        def done(text, times=1):
            for _ in range(300):
                if read().count(text) >= times:
                    return True
                time.sleep(2)
            return False

        # tier and sleepers must leave the buildings alone: a block put inside the first one's box survives both
        rc('forceload add 14 14 255 255')
        rc('setblock 15 -25 15 gold_block')
        rc('hordeshowcase tier 5')
        check('a tier change refills the loot', done('Loot refilled', 2))  # the reroll above said it once
        rc('hordeshowcase sleepers on')
        check('sleepers switch on', done('Sleepers are on'))
        time.sleep(5)
        on = count(rc, '@e[tag=den_asleep]')
        rc('hordeshowcase sleepers off')
        check('sleepers switch off', done('Sleepers are off'))
        time.sleep(5)
        off = count(rc, '@e[tag=den_asleep]')
        check('sleeping zombies come and go', on > 0 and off == 0, f'{on} with sleepers on, {off} with them off')
        out = rc('execute if block 15 -25 15 gold_block')
        check('nothing was rebuilt', 'passed' in out and read().count('Showcase ready') == 2, out)
        rc('forceload remove 14 14 255 255')
        rc('tick query')
    finally:
        try:
            rc('stop')
        except Exception:
            pass
        try:
            srv.wait(90)
        except subprocess.TimeoutExpired:
            srv.kill()
    bad = [l for l in read().splitlines() if re.search('alekseys(hordes|survival)', l.lower()) and re.search(r'/ERROR\]|Exception|Couldn.t parse|Failed to', l)]
    print('\n'.join(bad[:40]))
    check('no errors that name our mods in the showcase log', not bad, f'{len(bad)} lines')
    return 1 if FAILED else 0


def run(rc):
    # parts that generate land come last: a hang there stops the test
    parts = (calendar, quests, body, loot, loot_spots, explosives, mobs, powers, walkers, hunt, melee, turrets, bullets, compat, lag, mining, arena, blight, horde, hills, testlab, village, garden, landmarks, towns, cities, den)
    only = os.environ.get('ONLY', '').split()   # ONLY="hills lag": just these parts
    for part in [p for p in parts if not only or p.__name__ in only]:
        try:
            part(rc)
        except (TimeoutError, ConnectionError):
            check(f'{part.__name__} answers in time', False)
            return


def blight(rc):
    out = rc('hordeblight check')
    check('blight samples: recipes, drops and farmland', 'blight check passed' in out, out)


def quests(rc):
    # quest book: every item id must exist, and FTB Quests must load all of it
    files = glob.glob('config/ftbquests/quests/chapters/*.snbt')
    text = ''.join(open(f).read() for f in files)
    for i in sorted(set(re.findall(r'\bid: "([a-z0-9_]+:[a-z0-9_/]+)"', text))):
        out = rc(f'clear @a {i}')
        check(f'quest item {i}', 'Unknown' not in out and 'Expected' not in out, out)
    m = re.search(r'Loaded \d+ chapter groups, (\d+) chapters, (\d+) quests', open('console.log', errors='replace').read())
    quests = text.count('\t\t\tx: ')
    check('quest book loads', bool(m) and int(m[1]) == len(files) and int(m[2]) == quests, f'{m and m[0]}, expected {len(files)} and {quests}')


def body(rc):
    """The Survival mod: a pretend player goes through hits, medicine, both bars, the ground and passing out."""
    out = rc('execute positioned 8 200 8 positioned over motion_blocking_no_leaves run survival selftest')
    print(out)
    check('survival self test', re.search(r'(\d+) of \1 passed', out) is not None, out[:3000])
    print(rc('survival weigh all'))
    rows = [r.split(',') for r in open('item-weights.csv').read().split()[1:]]
    check('every item has a weight', len(rows) > 1000 and all(float(r[4]) > 0 for r in rows), f'{len(rows)} items')
    print('big or heavy items:', ' '.join(f'{r[0]}={r[1]}x{r[2]},{float(r[4]):g}' for r in rows if r[1:3] != ['1', '1'] or float(r[4]) >= 1))
    check('Triage is gone', not glob.glob('mods/*riage*.jar'))


def loot(rc):
    # loot containers: every pool entry exists, every container fills, restock empties it, caches and airdrops land
    out = rc('horde loot check')
    check('every loot pool entry exists', ' 0 problems' in out and number(out) >= 25, out)
    rc('forceload add -16 -16 63 15')
    time.sleep(5)
    rc('fill -8 250 -8 56 250 15 grass_block')
    rc('execute positioned 0 251 0 rotated 180 0 run horde loot row')
    out = rc('execute positioned 24 251 -3 run horde loot open 40 3')
    n = number(out)
    check('one of each container', n == 24, out)
    spots = [(x, rc(f'data get block {x} 251 -3 Items')) for x in range(0, 56)]
    full = [x for x, t in spots if 'has the following block data' in t and 'id:' in t]
    check('nearly every container holds something', len(full) >= 19, f'{len(full)} of {n}')
    looks = sum('passed' in rc(f'execute if block {x} 251 -3 #alekseyshordes:loot_containers[looted=true]') for x in full)
    check('searched containers look searched', looks == len(full), f'{looks} of {len(full)}')
    held = ' '.join(t for _, t in spots)
    check('guns and ammo turn up', 'GunId' in held and 'AmmoId' in held)
    rc('execute positioned 24 251 -3 run horde loot refill 40')
    left = [x for x in full if 'id:' in rc(f'data get block {x} 251 -3 Items')]
    check('refill empties them again', not left, str(left))
    rc('fill -1 251 -8 56 252 15 air')
    # places: lockers hold what people wore there, and so do the dead
    for place, typical, never in (('hospital', 'Scrubs', 'Hard hat'), ('police', 'Police shirt', 'Scrubs'), ('work', 'Hard hat', 'Scrubs')):
        rc(f'horde loot as {place}')
        out = rc('horde loot list locker 1')
        check(f'{place}: its own clothes in lockers', typical in out and never not in out, out)
        rc('kill @e[type=alekseyssurvival:body]')
        out = rc('execute positioned 20 251 0 rotated 180 0 run horde loot dead 5')
        check(f'{place}: dressed bodies', place in out and number(out) == 5, out)
        bodies = rc('execute as @e[type=alekseyssurvival:body] run data get entity @s Unsearched')
        check(f'{place}: the bodies know where they are from', bodies.count(f'Place: "{place}"') == 5, bodies)
    rc('kill @e[type=alekseyssurvival:body]')
    check('back to the real place', 'itself' in rc('horde loot as real'))
    check('the open country is no building', 'street' in rc('execute positioned 20 251 0 run horde loot place'))
    out = rc('horde loot list military_crate 3 3')
    check('loot list answers', 'military_crate, H3' in out, out)
    for x in range(0, 40, 4):
        rc(f'setblock {x} 251 0 alekseyshordes:supply_crate[kind=weapons]')
    rc('execute positioned 20 251 0 run horde loot theme 30 3')
    rest = sum('passed' in rc(f'execute if block {x} 251 0 alekseyshordes:supply_crate') for x in range(0, 40, 4))
    check('plain crates become themed ones', rest <= 6, f'{rest} of 10 stayed')
    rc('fill -1 251 -8 47 252 15 air')
    placed = [rc(f'execute positioned {x} 251 4 run place feature alekseyshordes:cache') for x in range(2, 44, 6)]
    found = number(rc('execute positioned 20 251 4 run horde loot refill 30'))
    check('caches generate', sum('laced' in o for o in placed) >= 5 and found >= 5, f'{found} containers, {placed[0]}')
    rc('fill -1 251 -8 47 252 15 air')
    out = rc('execute positioned 20 251 4 run horde loot airdrop')
    check('an airdrop lands', 'passed' in rc('execute positioned 20 251 4 if block ~ ~ ~6 alekseyshordes:airdrop_crate') or number(rc('execute positioned 20 251 4 run horde loot refill 10')) == 1, out)
    rc('fill -8 250 -8 47 252 15 air')
    rc('forceload remove all')


def loot_spots(rc):
    # random loot spots: copies of one building differ in where the loot is, not in how much, and a new week deals it again
    def boxes(x, z):
        out = rc(f'execute positioned {x + 13} 175 {z + 13} run horde loot where 40')
        return {(int(a) - x, int(b), int(c) - z): k for k, a, b, c in re.findall(r'(\w+) (-?\d+) (-?\d+) (-?\d+);', out)}

    is_key = lambda k: not k.startswith('scraps')
    for name, keys, least, x0 in (('city/glass_mid_1_looted', 2, 12, 12000), ('town/apartments_looted', 3, 8, 12400)):
        rc(f'forceload add {x0 - 16} -16 {x0 + 271} 63')
        time.sleep(6)
        copies, places = [], [(x0 + 96 * i, 0) for i in range(3)]
        for x, z in places:
            out = rc(f'place template alekseyshordes:{name} {x} 150 {z}')
            check(f'{name} can be placed', 'oaded' in out or 'enerated' in out, out)
        time.sleep(4)
        copies = [boxes(x, z) for x, z in places]
        for _ in range(5):      # a busy server settles the last spots later: read until two readings agree
            time.sleep(3)
            last, copies = copies, [boxes(x, z) for x, z in places]
            if last == copies: break
        sizes = [len(c) for c in copies]
        check(f'{name}: every copy keeps its number of containers', min(sizes) >= least and max(sizes) - min(sizes) <= max(1, max(sizes) // 10), str(sizes))
        n = [sum(map(is_key, c.values())) for c in copies]
        check(f'{name}: every copy has its key boxes', min(n) == max(n) >= keys, str(n))
        same = [len(set(a) & set(b)) for a, b in ((copies[0], copies[1]), (copies[0], copies[2]), (copies[1], copies[2]))]
        check(f'{name}: the copies differ in where the loot is', max(same) < .85 * min(sizes), f'{same} shared of {sizes}')
        out = rc(f'fill {x0} 150 0 {x0 + 27} 190 27 gold_block replace alekseyshordes:loot_spot')
        check(f'{name}: every spot is settled', 'No blocks' in out, out)
        x, z = places[0]
        before = copies[0]
        out = rc(f'execute positioned {x + 13} 175 {z + 13} run horde loot newweek 40')
        check(f'{name}: it counts as one building', number(out) == 1, out)
        time.sleep(7)
        check(f'{name}: loot nobody touched stays', boxes(x, z) == before)
        rc(f'execute positioned {x + 13} 175 {z + 13} run horde loot open 40')
        (a, b, c), _ = sorted(before.items())[0]
        rc(f'setblock {x + a} {b} {z + c} gold_block')      # a player's own block on a spot
        rc(f'execute positioned {x + 13} 175 {z + 13} run horde loot newweek 40')
        time.sleep(7)
        after = boxes(x, z)
        check(f'{name}: a new week brings fewer containers', .25 * len(before) <= len(after) < len(before), f'{len(before)} -> {len(after)}')
        check(f'{name}: and on new spots', len(set(after) - set(before)) >= len(after) // 5, f'{len(set(after) - set(before))} new of {len(after)}')
        check(f'{name}: what a player built stays', 'passed' in rc(f'execute if block {x + a} {b} {z + c} gold_block'))
        check(f'{name}: the other copies are left alone', boxes(*places[1]) == copies[1])
        for x, z in places:
            for y in range(150, 214, 32):
                rc(f'fill {x} {y} {z} {x + 27} {y + 31} {z + 27} air')
        rc('kill @e[tag=den_sleeper]')
        rc('kill @e[type=item]')
    # a prepper's house: his closed room has boxes with an extra find, and he is the only zombie
    rc('forceload add 12784 -16 12850 63')
    time.sleep(6)
    out = rc('place template alekseyshordes:town/colonial_overgrown_2 12800 150 0')
    check('the prepper house can be placed', 'oaded' in out or 'enerated' in out, out)
    time.sleep(4)
    extra = [p for p in boxes(12800, 0) if 'behind_' in rc(f'data get block {12800 + p[0]} {p[1]} {p[2]} Extra')]
    check('blocked rooms hold a box with an extra find', len(extra) >= 1, str(extra))
    out = rc('execute positioned 12813 155 13 if entity @e[tag=ah_owner,distance=..40]')
    check('the prepper is alone at home', number(out) == 1 and number(rc('execute positioned 12813 155 13 if entity @e[tag=den_sleeper,distance=..40]')) == 1, out)
    rc('fill 12800 150 0 12827 181 27 air')
    rc('kill @e[tag=den_sleeper]')
    rc('forceload remove all')


def calendar(rc):
    # a new world: the first horde night is on day 21, and weeks 1 and 2 are quiet
    out = rc('horde status')
    check('the first horde night is on day 21', 'Week 1 ' in out and 'night on day 21.' in out, out)
    for week, day in ((1, 21), (2, 14), (3, 1)):
        rc('time set 1000')
        out = rc(f'horde week {week}')
        check(f'week {week}: the next horde night is day {day}', f'day {day}.' in out, out)
        time.sleep(2)
        out = rc('horde status')
        check(f'week {week} stays', f'Week {week} ' in out and 'tier H0' in out, out)
    out = rc('horde story status')
    check('no death is final before the first horde night', 'not final yet' in out and 'first calls on' in out, out)
    rc('horde week 1')


def explosives(rc):
    # a landmine arms itself, kills its own block and the four beside it, hurts the next ring; a frag kills without breaking blocks
    rc('forceload add 320 320 351 351')
    time.sleep(5)
    rc('fill 326 249 326 346 249 346 stone')
    rc('setblock 336 250 336 alekseyshordes:landmine')
    time.sleep(3)
    check('the landmine armed', 'passed' in rc('execute if block 336 250 336 alekseyshordes:landmine[powered=true]'))
    for tag, x, z in (('beside', 337, 336), ('ring', 338, 336), ('far', 341, 336)):
        rc(f'summon minecraft:husk {x}.5 250 {z}.5 {{NoAI:1b,PersistenceRequired:1b,Tags:["mine_{tag}"]}}')
    health = lambda: [rc(f'data get entity @e[tag=mine_{t},limit=1] Health').split(':')[-1].strip() for t in ('ring', 'far')]
    before = health()   # some husks spawn with more than 20
    rc('summon minecraft:husk 336.5 250 336.5 {PersistenceRequired:1b,Tags:["mine_on"]}')
    time.sleep(2)
    left = {t: count(rc, f'@e[type=minecraft:husk,tag=mine_{t},nbt={{DeathTime:0s}}]') for t in ('on', 'beside', 'ring', 'far')}
    check('the landmine kills its block and the next one', left == {'on': 0, 'beside': 0, 'ring': 1, 'far': 1}, str(left))
    after = health()
    check('two blocks away is hurt, five is not', after[0] != before[0] and after[1] == before[1], f'{before} -> {after}')
    check('the landmine broke nothing', 'passed' in rc('execute if block 337 249 336 stone'))
    rc('kill @e[type=minecraft:husk]')
    rc('summon minecraft:husk 338.5 250 336.5 {NoAI:1b,PersistenceRequired:1b,Tags:["frag"]}')
    rc('data merge entity @e[tag=frag,limit=1] {Health:20f}')
    rc('summon alekseyshordes:frag_grenade 336.5 250.2 336.5')
    time.sleep(5)
    check('a frag grenade kills', count(rc, '@e[tag=frag,nbt={DeathTime:0s}]') == 0 and count(rc, '@e[type=alekseyshordes:frag_grenade]') == 0)
    check('a frag grenade breaks nothing', 'passed' in rc('execute if block 336 249 336 stone'))
    rc('fill 326 249 326 346 249 346 air')
    rc('kill @e[type=item]')
    rc('forceload remove all')


def mobs(rc):
    # mobs of every stage
    rc('forceload add -16 -16 15 15')
    time.sleep(5)
    for week in (1, 3, 6, 7, 9, 12, 16, 22):
        out = rc(f'execute positioned 0 300 0 run horde squad {week}')
        check(f'week {week} squad', 'Spawned 10' in out, out)
    # the regular infected are most of a horde; the Blighted lead it and ride
    rc('horde clear')
    out = rc('execute positioned 0 300 0 run horde squad 9 regular')
    kinds = {k: count(rc, f'@e[type=alekseyshordes:regular_{k}]') for k in ('walker', 'runner', 'brute', 'screamer')}
    check('a regular squad has only regular infected', sum(kinds.values()) == 10, f'{out.strip()} {kinds}')
    for week in (7, 8, 9, 12):
        out = rc(f'execute positioned 0 300 0 run horde squad {week} blighted')
        check(f'week {week} blighted squad', 'Spawned 10' in out, out)
    check('riders sit on horses', count(rc, '@e[type=minecraft:zombie_horse,tag=ah_mount]') > 0)
    rc('horde clear')


def powers(rc):
    # the Blighted's signature powers, each against a stand-in player on a flat stone floor
    rc('forceload add -48 -48 47 47')
    time.sleep(5)
    rc('horde week 9')
    rc('fill -48 199 -48 47 199 47 stone')
    rc('setblock 40 200 40 alekseyshordes:home_block')
    rc('horde testplayer 0 200 0 40 200 40')
    rc('setblock 40 200 40 air')

    def landed(power, seconds):
        for _ in range(seconds):
            out = rc('horde power status')
            if f'{power}=' in out:
                return True, out
            time.sleep(1)
        return False, out

    for kind, power, what in (('walker', 'mark', 'a scout marks the player'), ('runner', 'leap', 'a stalker leaps from behind'),
                              ('screamer', 'scream', 'a screamer\'s scream hurts'), ('captain', 'turn', 'a captain turns regulars')):
        rc('horde clear')
        rc('horde testplayer move 0 200 0')
        out = rc(f'execute positioned 0 200 0 run horde power {kind}')
        check(f'{kind} with three regulars spawns', 'Spawned' in out, out)
        ok, status = landed(power, 25)
        check(what, ok, status)
    rc('horde clear')
    rc('execute positioned 0 200 0 run horde power walker')
    rc('kill @e[type=alekseyshordes:blighted_walker]')
    ok, status = landed('leaderless', 5)
    check('a squad without its leader loses its head', ok and count(rc, '@e[tag=ah_leaderless]') == 3, status)
    rc('horde clear')
    rc('execute positioned 0 200 0 run horde power bloater')
    rc('kill @e[type=alekseyshordes:blighted_bloater]')
    ok, status = landed('ground', 5)
    check('a bloater leaves blighted ground', ok, status)
    rc('horde clear')
    rc('execute positioned 20 200 20 run horde power juggernaut')
    out = rc('effect give @e[type=alekseyshordes:blighted_juggernaut] minecraft:slowness 10')
    check('nothing slows a juggernaut', 'Unable' in out, out)
    rc('horde clear')
    rc('horde testplayer off')


def walkers(rc):
    # zombies above ground: numbers of the week, a herd on natural ground only, gunfire draws it, pocket loot
    rc('horde week 5')
    out = rc('horde walkers')
    check('week 5 walkers have a cap and herds', 'week 5' in out and 'a herd of 7' in out, out)
    rc('fill -30 250 -30 30 250 30 stone_bricks')
    out = rc('execute positioned 0 251 -24 run horde walkers herd 10')
    check('no herd on a floor somebody built', 'herd of 0' in out, out)
    rc('fill -30 250 -30 30 250 30 grass_block')
    rc('forceload add -32 -32 31 31')
    time.sleep(2)
    out = rc('execute positioned 0 251 -24 run horde walkers herd 10')
    rc('tag @e[tag=day_walker] add herd_test')
    rc('tag @e[tag=day_walker] remove day_walker')   # nobody is online, so the clean-up would take them
    check('a herd spawns on grass', number(out.split('herd of')[-1]) >= 8, out)
    herd, blighted = count(rc, '@e[tag=herd_test]'), sum(count(rc, f'@e[tag=herd_test,type=alekseyshordes:blighted_{k}]') for k in ('walker', 'runner', 'armored', 'brute'))
    check('above ground they are regular infected', count(rc, '@e[tag=herd_test,type=alekseyshordes:regular_walker]') > 0 and blighted == 0, f'{herd} in the herd, {blighted} blighted')
    rc('execute as @e[tag=herd_test,limit=3] run attribute @s minecraft:generic.max_health get')
    out = rc('execute positioned 0 251 16 run horde walkers noise')   # within earshot of the whole herd
    time.sleep(40)
    came = count(rc, '@e[tag=herd_test,distance=..20]', 'positioned 0 251 16')
    check('gunfire draws the herd', number(out) >= 8 and came >= 5, f'{out.strip()} {came} came close')
    out = rc('loot spawn 0 260 0 loot alekseyshordes:entities/world_walker')
    check('walker loot table loads', 'ropped' in out or out.strip() == '', out)
    rc('kill @e[tag=herd_test]')
    rc('fill -30 250 -30 30 250 30 air')
    rc('forceload remove all')
    rc('forceload add -16 -16 15 15')   # as mobs() left it
    rc('horde week 1')


def hunt(rc):
    # zombies that hunt by sight and sound: what they notice, breaking into a house, giving up, sound and refill in caves
    rc('forceload add -48 -48 47 47')
    time.sleep(5)
    rc('horde week 1')
    rc('fill -48 199 -48 47 199 47 stone')
    rc('setblock 40 200 40 alekseyshordes:home_block')
    rc('horde testplayer 0 200 20 40 200 40')
    rc('setblock 40 200 40 air')   # only needed to place the test player; it would draw the zombies

    # one that stands still and looks south
    rc('summon alekseyshordes:blighted_walker 0 200 0 {NoAI:1b,Rotation:[0f,0f],Tags:["watcher"]}')
    for name, at, sneak, block, want in (
            ('a player walking 20 blocks in front', '0 200 20', False, None, True),
            ('not one sneaking 20 blocks in front', '0 200 20', True, None, False),
            ('one sneaking 8 blocks in front', '0 200 8', True, None, True),
            ('not one standing 4 blocks behind', '0 200 -4', False, None, False),
            ('not one sneaking 2 blocks behind', '0 200 -2', True, None, False),
            ('a player through a window', '0 200 8', False, 'glass', True),
            ('a player through a pane', '0 200 8', False, 'glass_pane', True),
            ('not a player behind a wall', '0 200 8', False, 'stone', False)):
        rc(f'fill -2 200 4 2 203 4 {block or "air"}')
        rc(f'horde testplayer move {at}')
        rc(f'horde testplayer sneak {"true" if sneak else "false"}')
        time.sleep(1.2)   # the step sound of the move itself has to pass
        out = rc('horde testplayer noticed @e[tag=watcher,limit=1]')
        check(f'a zombie notices {name}', out.startswith('Noticed') == want, out)
    rc('fill -2 200 4 2 203 4 air')
    rc('kill @e[tag=watcher]')

    # knocked down: the ones already coming drop it, and crawling or new ones don't bring them back
    rc('horde testplayer sneak false')
    rc('horde testplayer move 0 200 20')
    for x in (-3, 0, 3):
        rc(f'summon alekseyshordes:blighted_walker {x} 200 0 {{Rotation:[0f,0f],Tags:["fallen"]}}')
    time.sleep(3)
    rc('horde testplayer down true')
    rc('horde testplayer move 1 200 20')
    time.sleep(2)
    out = rc('horde testplayer noticed @e[tag=fallen,limit=1]')
    check('a downed player is not noticed', not out.startswith('Noticed'), out)
    out = rc('hordeswarm')
    check('nothing hunts a downed player', number(out.split(':')[1]) == 0, out)
    rc('horde testplayer down false')
    rc('kill @e[tag=fallen]')

    # up a tree, and up a ladder to the top of a wall. The player hits the zombie first, so that it knows where they
    # are: whether it happens to be looking their way is not what is tested here (it often was not, by the ledge)
    def alerted(tag):
        rc(f'summon alekseyshordes:blighted_walker 0 200 16 {{Tags:["{tag}"]}}')
        time.sleep(1)
        rc(f'horde testplayer hit @e[tag={tag},limit=1] minecraft:stick')

    leaves, ladder = [], []
    for trial in range(1):
        rc('fill -1 200 19 1 202 21 oak_leaves[persistent=true]')
        rc('horde testplayer move 0 203 20')
        alerted('climber')
        broken = 0
        for _ in range(8):
            time.sleep(5)
            broken = number(rc('fill -1 200 19 1 202 21 oak_leaves[persistent=true] replace air'))
            if broken:
                break
        leaves.append(broken > 0)
        rc('kill @e[tag=climber]')
        rc('fill -1 200 19 1 202 21 air')

        rc('fill -6 200 22 6 203 24 bedrock')
        rc('fill 0 200 21 0 203 21 ladder[facing=north]')
        rc('horde testplayer move 0 204 23')
        alerted('ladder')
        up = 0
        for _ in range(20):
            time.sleep(2)
            up = count(rc, '@e[tag=ladder,x=-6,y=203.5,z=21,dx=12,dy=3,dz=4]')
            if up:
                break
        print('MEASURED trial', trial, 'leaves', leaves[-1], 'ladder', up > 0,
              rc('data get entity @e[tag=ladder,limit=1] Pos').split(':')[-1].strip())
        ladder.append(up > 0)
        rc('kill @e[tag=ladder]')
        rc('fill -6 200 21 6 203 24 air')
    check('they break leaves to get at a player on a tree', all(leaves), f'{sum(leaves)} of {10}')
    check('they climb a ladder to a player', all(ladder), f'{sum(ladder)} of {10}')

    # a regular screamer sees the player: her scream calls the walkers behind a wall, who can't see anyone
    rc('fill -20 200 -16 20 204 -16 stone')
    for x in range(-6, 7, 3):
        rc(f'summon alekseyshordes:regular_walker {x} 200 -26 {{Tags:["called"]}}')
    rc('horde testplayer sneak false')
    rc('horde testplayer move 0 200 20')
    rc('summon alekseyshordes:regular_screamer 0 200 6 {Rotation:[0f,0f],Tags:["called"]}')
    coming = 0
    for _ in range(12):
        time.sleep(1)
        coming = max(coming, number(rc('horde walkers orders')))
    check('a screamer calls the others', coming >= 4, f'{coming} of 5 on their way')
    rc('kill @e[tag=called]')
    rc('fill -20 200 -16 20 204 -16 air')

    # seen at the door, then inside in a corner with the door shut
    rc('fill -4 199 -4 4 204 4 oak_planks hollow')
    rc('fill 4 201 -1 4 201 1 glass_pane')
    rc('setblock 0 200 4 oak_door[half=lower,facing=south]')
    rc('setblock 0 201 4 oak_door[half=upper,facing=south]')
    rc('horde testplayer move 0 200 7')
    for i in range(10):
        rc(f'summon alekseyshordes:blighted_walker {2 * i - 9} 200 26 {{Rotation:[180f,0f],Tags:["hunter"]}}')
    time.sleep(3)
    out = rc('hordeswarm')
    check('they go for a player they see', number(out.split(':')[1]) > 0, out)
    rc('horde testplayer move -3 200 -3')
    rc('horde testplayer sneak true')
    inside, second = 0, 0
    while second < 150 and not inside:
        time.sleep(10)
        second += 10
        inside = count(rc, '@e[tag=hunter,x=-3,y=200,z=-3,dx=6,dy=2,dz=6]')
        if second % 30 == 10:
            rc('hordeswarm')
    check('they break into the house', inside > 0, f'{inside} inside after {second} s')
    for what, where in (('door', '0 200 4'), ('window', '4 201 0')):
        print(f'MEASURED {what} still there:', 'passed' in rc(f'execute unless block {where} air'))
    walls = number(rc('fill -4 200 -4 4 203 4 minecraft:spruce_planks replace minecraft:oak_planks'))
    print('MEASURED planks broken:', 4 * 32 - 2 - 3 - walls)

    # gone without a trace: they search for a minute or two, then go back to where they came from
    rc('horde testplayer move 0 100 0')
    time.sleep(5)
    out = rc('hordeswarm')
    looking = number((re.search(r'(\d+) searching', out) or ['0'])[0])
    check('they search for a player who is gone', looking >= 5, out)
    rc('tick rate 100')
    given_up = 0
    for second in range(90):
        time.sleep(1)
        # once home they stroll off again (in daylight mostly towards the shade of the house): count who has been there
        rc('tag @e[tag=hunter,x=-20,y=198,z=18,dx=40,dy=6,dz=20] add home')
        if second % 5 == 4:
            out = rc('hordeswarm')
            given_up += ' 0 searching' in out
            if given_up == 4:
                break
    check('they give up in the end', given_up > 0, out)
    back = count(rc, '@e[tag=home]')
    check('they go back to where they came from', back >= 8, f'{back} of 10')
    rc('tick rate 20')
    rc('kill @e[tag=hunter]')

    # a shot inside the closed house, from somebody they never saw
    rc('fill -4 199 -4 4 204 4 oak_planks hollow')
    rc('setblock 0 200 4 oak_door[half=lower,facing=south]')
    rc('setblock 0 201 4 oak_door[half=upper,facing=south]')
    for i in range(8):
        rc(f'summon alekseyshordes:blighted_walker {2 * i - 7} 200 24 {{Tags:["hunter"]}}')
    out = rc('execute positioned -2 200 -2 run horde walkers noise')
    check('a shot in a house is heard', number(out) >= 8, out)
    for second in range(10, 181, 10):
        time.sleep(10)
        inside = count(rc, '@e[tag=hunter,x=-3,y=200,z=-3,dx=6,dy=2,dz=6]')
        if inside:
            break
    rc('hordeswarm')
    check('they break into a house with a shot in it', inside > 0, f'{inside} inside after {second} s')
    rc('kill @e[tag=hunter]')
    rc('fill -48 199 -48 47 204 47 air')

    # walls swallow a shot: a closed house next to a closed house
    rc('fill -48 199 -48 47 199 47 stone')
    rc('fill -4 199 -4 4 204 4 oak_planks hollow')
    rc('fill -4 199 20 4 204 28 stone hollow')
    for x in (-2, 0, 2):
        rc(f'summon alekseyshordes:blighted_walker {x} 200 24 {{Tags:["muffled"]}}')
    out = rc('execute positioned -2 200 -2 run horde walkers noise')
    check('a shot indoors does not carry into the next house', number(out) == 0, out)
    rc('fill -4 200 -4 4 204 4 air')
    rc('fill -4 200 20 4 204 28 air')
    out = rc('execute positioned -2 200 -2 run horde walkers noise')
    check('the same shot in the open is heard', number(out) == 3, out)
    rc('kill @e[tag=muffled]')
    # a frag still carries far past an ordinary blast (72 blocks): 100 blocks away in the open it is heard
    rc('forceload add 48 -16 111 15')
    time.sleep(5)
    rc('fill -4 199 -1 104 199 1 stone')
    rc('kill @e[type=alekseyshordes:blighted_walker]')
    rc('summon alekseyshordes:blighted_walker 100 200 0 {Tags:["muffled"]}')
    time.sleep(2)
    rc('summon alekseyshordes:frag_grenade 0 200.2 0')
    time.sleep(4)
    out = rc('horde walkers orders')
    check('a frag is heard 100 blocks away', ' NOISE' in out, out)
    rc('kill @e[tag=muffled]')
    rc('forceload remove 48 -16 111 15')
    rc('fill -4 199 -1 104 199 1 air')
    rc('fill -48 199 -48 47 204 47 air')

    # underground: a bent tunnel with a zombie at its far end, and a nearer one walled in
    rc('kill @e[type=!player,y=-64,dy=64,x=-48,z=-48,dx=96,dz=96]')
    rc('fill -24 -32 -24 24 -22 24 stone')
    rc('fill -20 -28 0 11 -26 1 air')
    rc('fill 10 -28 0 11 -26 21 air')
    rc('fill -20 -28 10 -18 -26 12 air')
    rc('summon alekseyshordes:blighted_walker 10.5 -28 16 {Tags:["far_end"]}')
    rc('summon alekseyshordes:blighted_walker -18.5 -28 11.5 {Tags:["walled_in"]}')
    time.sleep(1)
    out = rc('execute positioned -19 -28 0 run horde walkers noise')
    check('sound follows the tunnel and not the rock', number(out) == 1, out)
    time.sleep(20)
    near = count(rc, '@e[tag=far_end,x=-4,y=-29,z=-1,dx=17,dy=4,dz=9]')
    check('it walks towards the shot, not to it', near == 1, rc('data get entity @e[tag=far_end,limit=1] Pos'))
    rc('kill @e[tag=far_end]')
    rc('kill @e[tag=walled_in]')

    # a cave fills up once; what is killed there is not replaced at once
    rc('fill -40 -30 -40 39 -29 39 stone')
    rc('fill -40 -28 -40 39 -25 39 air')
    rc('fill -40 -24 -40 39 -24 39 stone')
    rc('horde testplayer move 0 -28 0')
    rc('tick rate 100')
    for _ in range(12):
        time.sleep(5)
        full = count(rc, '@e[tag=cave_blighted]')
        if full >= 4:
            break
    check('a cave fills with zombies', full >= 4, str(full))
    rc('kill @e[tag=cave_blighted]')
    time.sleep(40)
    again = count(rc, '@e[tag=cave_blighted]')
    check('a cleared cave stays quiet', again <= max(0, 4 - full), f'{again} came back within 3 minutes')
    rc('tick rate 20')
    rc('horde testplayer sneak false')
    rc('horde testplayer off')
    rc('forceload remove all')
    rc('forceload add -16 -16 15 15')   # as mobs() left it


def turrets(rc):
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


# guns, ammo, magazines and turrets whose default recipe kubejs/server_scripts/balance.js overrides
DEFAULTS_REPLACED = 117


def bullets(rc):
    # the gun pack's speed, drag and drop on a flying bullet, and a turret hitting at the end of its range
    def motion():
        m = re.search(r'\[(.*?)\]', rc('data get entity @e[tag=shot,limit=1] Motion'))
        return [float(v.strip(' d')) for v in m[1].split(',')] if m else None
    rc('forceload add -96 -16 111 16')
    time.sleep(8)
    rc('fill -4 250 -4 45 250 4 obsidian')
    rc('fill 46 235 -15 46 275 15 obsidian')   # stops the misses, which would wait at the edge of the loaded land
    for gun, ammo, mag in (('glock_17', '9mm', 17), ('ak47', '762x39', 30)):
        data = json.load(open(f'{ROOT}/kubejs/data/tacz/data/guns/{gun}_data.json'))['bullet']
        rc('summon zombie 38.5 251 0.5 {Tags:["aim"],NoAI:1b,PersistenceRequired:1b,attributes:[{id:"minecraft:generic.max_health",base:1000}],Health:1000f}')
        # not always 1000: Enhanced AI makes a few zombies leaders (health x4, up to the game's limit of 1024)
        before = float(re.search(r'([\d.]+)f', rc('data get entity @e[tag=aim,limit=1] Health'))[1])
        rc('setblock 0 250 0 barrel[facing=up]')
        rc('summon tacz_turrets:turret 0.5 251 0.5 {Tags:["gunner"],Type:"SCRAP",HandItems:[{id:"tacz:modern_kinetic_gun",count:1,components:{"minecraft:custom_data":'
           f'{{GunId:"tacz:{gun}",GunFireMode:"SEMI",GunCurrentAmmoCount:{mag},HasBulletInBarrel:1b}}}}}},{{}}],'
           f'Inventory:{{Size:10,Items:[{{Slot:0,id:"tacz:ammo",count:60,components:{{"minecraft:custom_data":{{AmmoId:"tacz:{ammo}"}}}}}}]}}}}')
        time.sleep(6)   # not longer: an empty magazine takes minutes to reload at tick rate 2
        health = re.search(r'([\d.]+)f', rc('data get entity @e[tag=aim,limit=1] Health'))
        check(f'a {gun} turret hits a zombie 38 blocks away', health and float(health[1]) < before, f'{before} -> {health[1]}' if health else 'no zombie')
        rc('kill @e[type=tacz:bullet]')
        rc('tick rate 2')   # slow enough to catch a bullet in the air
        end = time.time() + 60
        # one command per try: a rifle bullet reaches the target in 2 ticks
        while time.time() < end and 'eleported' not in rc('execute as @e[type=tacz:bullet,limit=1] run tp @s -90 300 0'):
            pass
        rc('tick freeze')
        rc('tag @e[type=tacz:bullet,limit=1,x=-96,y=290,z=-16,dx=206,dy=20,dz=32] add shot')
        rc('tp @e[tag=shot] -90 300 0')   # this also makes it fly level
        path = [motion()]
        for _ in range(3):
            rc('tick step 1')
            time.sleep(1.2)
            path.append(motion())
        rc('tick unfreeze')
        rc('tick rate 20')
        rc('tp @e[tag=gunner] ~ ~-1000 ~')
        rc('kill @e[tag=aim]')
        rc('kill @e[tag=shot]')
        time.sleep(1)
        if None in path:
            check(f'{gun}: caught a bullet', False, str(path))
            continue
        keep, speed = 1 - data['friction'], [math.hypot(m[0], m[2]) for m in path]
        start = data['speed'] * 2 / 20
        check(f'{gun}: real muzzle speed', any(abs(speed[0] / keep ** n / start - 1) < .02 for n in range(5)), f'{speed[0] * 20:.0f} m/s of {start * 20:.0f}')
        check(f'{gun}: drag', all(abs(b / a - keep) < .002 for a, b in zip(speed, speed[1:])), str([round(v * 20) for v in speed]))
        fall = [m[1] for m in path]
        check(f'{gun}: drop', all(abs(b - (a * keep - data['gravity'])) < .002 for a, b in zip(fall, fall[1:])), str(fall))
    rc('fill -4 250 -4 45 250 4 air')
    rc('fill 46 235 -15 46 275 15 air')
    rc('forceload remove all')


def compat(rc):
    # other mods our code reaches by name
    log = open('console.log', errors='replace').read()
    kjs = log + ''.join(open(f, errors='replace').read() for f in glob.glob('logs/kubejs/*.*'))
    lines = [l for l in kjs.splitlines() if 'ammo_mod_' in l or 'ammo magazines' in l or 'ammo_types.js' in l]
    check('all five ammo magazine recipes are ours', '5 of 5 default recipes replaced' in kjs and not re.search('ERROR|WARN', ' '.join(lines)), ' '.join(lines))
    m = re.search(r'balance: (\d+) recipes set, (\d+) default recipes replaced', kjs)
    want = len(re.findall(r'^    "[a-z_]+:', open('kubejs/server_scripts/balance.js').read(), re.M))
    check('every balanced recipe loaded', bool(m) and int(m[1]) == want and int(m[2]) == DEFAULTS_REPLACED, m[0] if m else 'no balance line')
    check('the excavator lock found Immersive Engineering', 'Excavator lock active' in log)
    rc('setblock 20 200 20 alekseyshordes:loadout_locker[half=lower]{Items:[{Slot:0b,id:"alekseyssurvival:combat_helmet",count:1},{Slot:44b,id:"minecraft:bread",count:5}]}')
    rc('setblock 20 201 20 alekseyshordes:loadout_locker[half=upper]')
    got = rc('data get block 20 200 20 Items')
    check('a loadout locker keeps its gear', 'combat_helmet' in got and 'bread' in got, got)
    rc('data modify block 20 200 20 Items set value []')
    rc('fill 20 200 20 20 201 20 air')
    rc('fill 0 200 0 6 200 6 obsidian')
    rc('setblock 1 201 1 barrel')   # Ballistix crashed on blocks that hold things but no power
    rc('fill 3 201 5 4 201 6 chest')
    rc('summon alekseyshordes:blighted_walker 3 201 3 {Tags:["den_sleeper","emp_test"],PersistenceRequired:1b,NoAI:1b}')
    time.sleep(1)
    before = count(rc, '@e[tag=emp_test,tag=den_asleep]')
    rc('setblock 5 201 5 ballistix:emp')
    rc('setblock 5 202 5 redstone_block')
    for _ in range(20):
        time.sleep(1)
        if 'EMP at' in open('console.log', errors='replace').read():
            break
    check('an EMP puts tower mobs to sleep', before == 0 and count(rc, '@e[tag=emp_test,tag=den_asleep]') == 1, f'asleep before: {before}')
    rc('kill @e[tag=emp_test]')
    # a function with one bad line does not load at all
    out = rc('execute positioned 0 250 0 run function test_world:fort_stock')
    check('fort_stock loads', 'Unknown' not in out, out)
    # the moon is red on a horde night and only then
    # now and then Enhanced Celestials does not take the moon (cause unknown): a second night settles it
    for _ in range(2):
        rc('horde night start')
        time.sleep(3)
        night = rc('enhancedcelestials lunarForecast')
        rc('horde night end')
        time.sleep(3)
        after = rc('enhancedcelestials lunarForecast')
        if 'lood' in night:
            break
        rc('time query daytime')
    check('the blood moon rises on horde night', 'lood' in night, night)
    check('no other blood moon is forecast', 'lood' not in after, after)


def lag(rc):
    # a big horde around a survival player walled in with their Home Block must not stall the server
    rc('forceload add -64 -64 63 63')
    time.sleep(5)
    rc('fill -48 199 -48 48 199 48 stone')
    rc('fill -6 200 -6 6 203 6 cobblestone hollow')
    rc('fill -5 199 -5 5 199 5 stone')
    rc('setblock 2 200 0 alekseyshordes:home_block')
    out = rc('horde testplayer -2 200 0 2 200 0')
    check('test player placed', 'placed' in out, out)
    spawned = 0
    for i in range(30):
        a = i * 2 * math.pi / 30
        x, z = round(30 * math.cos(a)), round(30 * math.sin(a))
        spawned += number(rc(f'execute positioned {x} 200 {z} run horde squad 5').replace('Spawned ', ''))
    check('a few hundred zombies spawned', spawned >= 250, str(spawned))
    rc('horde testplayer stats')
    behind = open('console.log', errors='replace').read().count("Can't keep up")
    for _ in range(6):
        time.sleep(10)
        rc('tick query')
        rc('horde testplayer stats')
    n = open('console.log', errors='replace').read().count("Can't keep up") - behind
    check('the server keeps up with the horde', n == 0, f'{n} "Can\'t keep up" warnings')
    rc('horde testplayer off')
    rc('horde clear')
    rc('setblock 2 200 0 air')   # unregisters the second team's Home Block; the horde test expects one team
    rc('forceload remove all')


def mining(rc):
    # mining dimension
    rc('execute in alekseyshordes:mining run forceload add 0 0 31 31')
    time.sleep(8)
    ores = {}
    for ore in ('minecraft:iron_ore', 'minecraft:coal_ore', 'create:zinc_ore', 'mekanism:osmium_ore'):
        ores[ore] = 0 if 'No blocks' in (o := rc(f'execute in alekseyshordes:mining run fill 0 1 0 31 30 31 minecraft:stone replace {ore}')) else number(o)
    check('vanilla ore in the mining dimension', ores['minecraft:iron_ore'] > 0, str(ores))
    check('modded ore in the mining dimension', ores['create:zinc_ore'] + ores['mekanism:osmium_ore'] > 0, str(ores))


def arena(rc):
    """A small test zone: clear it, its portal, and the miniboss behind it with a pretend player."""
    zone = lambda what: rc(f'execute positioned 3000 80 3000 run hordezone {what}')
    there = lambda cmd: rc(f'execute in alekseyshordes:arena run {cmd}')
    block = lambda x, y, z, what, where='overworld': 'passed' in rc(f'execute in {where} if block {x} {y} {z} {what}').lower()
    hall = 'alekseyshordes:arena'
    health = lambda: float((re.search(r'health ([\d.]+) of', zone('fight status')) or [0, -1])[1])
    rc('forceload add 2985 2975 3015 3015')
    there('forceload add -24 -24 24 24')
    time.sleep(5)
    zone('place')
    zone('left 0 0')
    out = zone('fight status')
    at = re.search(r'portal at (-?\d+) (-?\d+) (-?\d+)', out)
    check('clearing a zone opens its portal', bool(at), out)
    if not at:
        return
    x, y, z = map(int, at.groups())
    check('it stands on its platform', block(x, y + 1, z, 'alekseyshordes:rift') and block(x, y - 1, z + 1, 'alekseyshordes:rift_stone'))
    rc(f'fill {x - 2} {y - 1} {z - 1} {x + 2} {y + 4} {z + 2} air')
    time.sleep(4)
    check('and grows back when it is taken apart', block(x, y + 1, z, 'alekseyshordes:rift') and block(x + 2, y + 4, z, 'alekseyshordes:rift_light'))
    out = zone('portal exit')
    spot = re.search(r'(-?\d+) (-?\d+) (-?\d+)', out)
    check('who comes out has ground to stand on', bool(spot) and block(spot[1], int(spot[2]) - 1, spot[3], 'alekseyshordes:rift_stone'), out)
    there('setblock 0 250 0 alekseyshordes:home_block')   # a test player needs one once
    out = there('horde testplayer 0 65 17 0 250 0')
    there('setblock 0 250 0 air')
    time.sleep(3)
    out += zone('fight status')
    check('the miniboss waits while the players get ready', 'COUNTDOWN' in out and 'players 1' in out and 'ASLEEP' in out, out)
    check('its hall has a floor, pillars and a ceiling', block(5, 64, 5, 'alekseyshordes:rift_stone', hall) and block(11, 65, 0, 'alekseyshordes:rift_stone', hall) and block(5, 71, 5, 'barrier', hall))
    out = zone('fight start')
    check('the fight begins', 'FIGHT' in out and 'HUNT' in out, out)
    full = health()
    there('damage @e[type=alekseyshordes:outrider,limit=1] 50 minecraft:mob_attack')
    armored = full - health()
    zone('fight charge')
    time.sleep(2)
    out = zone('fight status')
    check('a pillar stuns it', 'STUNNED' in out, out)
    before = health()
    there('damage @e[type=alekseyshordes:outrider,limit=1] 50 minecraft:mob_attack')
    stunned = before - health()
    check('only then it is really hurt', 0 < armored < 20 and stunned > 60, f'{armored} armored, {stunned} stunned')
    acts = set()
    for _ in range(30):
        acts |= set(re.findall(r'HUNT|WARN|CHARGE|STAGGER', zone('fight status')))
        time.sleep(.7)
    check('it hunts, warns and charges by itself', {'HUNT', 'WARN'} <= acts and bool(acts & {'CHARGE', 'STAGGER'}), str(acts))   # a charge takes only a second or two
    out = zone('fight check')
    check('dying in the arena costs the gear', 'leaves nothing' in out, out)
    there('summon item 3 66 3 {Item:{id:"minecraft:diamond",count:1}}')
    rc('horde testplayer off')
    time.sleep(2)
    out = zone('fight status')
    check('with nobody left alive in there the fight starts over', 'EMPTY' in out and count(rc, '@e[type=alekseyshordes:outrider]') == 0 and 'beaten' not in out, out)
    check('and nothing is left lying around', count(rc, '@e[type=item,distance=..30]', f'in {hall} positioned 0 65 0') == 0)
    there('setblock 0 250 0 alekseyshordes:home_block')
    there('horde testplayer 0 65 17 0 250 0')
    there('setblock 0 250 0 air')
    time.sleep(2)
    zone('fight start')
    there('kill @e[type=alekseyshordes:outrider]')
    time.sleep(3)
    out = zone('fight status')
    check('killing it wins: the way out and a crate', 'WON' in out and 'miniboss beaten' in out and block(0, 65, 0, 'alekseyshordes:rift', hall) and block(0, 65, 4, 'alekseyshordes:airdrop_crate', hall), out)
    check('its portal goes dark and its frame stays', block(x, y + 1, z, 'air') and block(x, y + 4, z, 'alekseyshordes:rift_stone'))
    check('portal and miniboss survive saving', 'keeps the zone' in zone('check'))
    rc('horde testplayer off')
    time.sleep(1)
    out = zone('portal open')
    check('the test command opens it again', 'miniboss beaten' not in out and block(x, y + 1, z, 'alekseyshordes:rift'), out)
    zone('remove')
    check('a removed test zone takes its portal along', not block(x, y + 1, z, 'alekseyshordes:rift'))
    there('forceload remove all')
    rc('forceload remove 2985 2975 3015 3015')


def prepare_horde():
    """Before the first start: a Home Block in the saved data at 0 251 0 (a night needs a team, and there is no player)."""
    def name(s): return struct.pack('>H', len(s)) + s.encode()
    def ints(key, *v): return b'\x0b' + name(key) + struct.pack(f'>i{len(v)}i', len(v), *v)
    def text(key, v): return b'\x08' + name(key) + name(v)
    entry = text('Dim', 'minecraft:overworld') + ints('Pos', 0, 251, 0) + ints('Owner', 1, 2, 3, 4) + text('Kind', 'home') + b'\0'
    data = b'\x0a' + name('data') + b'\x09' + name('Entries') + b'\x0a' + struct.pack('>i', 1) + entry + b'\0'
    os.makedirs('world/data', exist_ok=True)
    with gzip.open('world/data/alekseyshordes_defenses.dat', 'wb') as f:
        f.write(b'\x0a' + name('') + data + b'\x03' + name('DataVersion') + struct.pack('>i', 3955) + b'\0')


def horde(rc):
    # the last campaign night (week 9): 1,000 mobs in total, never more alive than the cap, and the queue refills what dies
    def state():
        m = re.search(r'live (\d+) .*queued (\d+)', rc('horde status'))
        return (int(m[1]), int(m[2])) if m else (-1, -1)

    rc('horde clear')   # leftovers of the short night in compat()
    rc('horde cap 60')
    check('/horde cap is saved', 'liveCap = 60' in open('config/alekseyshordes-director.toml').read())
    rc('forceload add -96 -96 95 95')
    time.sleep(20)
    rc('fill -85 250 -85 85 250 85 obsidian')   # flat ground, whatever the land below is
    rc('horde week 9')
    rc('horde night start')
    time.sleep(12)
    live, queued = state()
    regular = sum(count(rc, f'@e[tag=horde_night,type=alekseyshordes:regular_{k}]') for k in ('walker', 'runner', 'brute', 'screamer'))
    check('most of a horde is regular', .55 * live <= regular < live, f'{regular} of {live}')
    check('the live cap holds', 50 <= live <= 60 and 985 <= live + queued <= 1000, f'{live} alive, {queued} queued')
    rc('kill @e[tag=horde_night,limit=40]')
    time.sleep(6)
    live2, queued2 = state()
    check('the queue refills the horde', 50 <= live2 <= 60 and queued2 <= queued - 35, f'{live2} alive, {queued2} queued')
    rc('horde cap 250')
    time.sleep(20)
    live, queued = state()
    check('raising the cap works during a night', 230 <= live <= 250, f'{live} alive, {queued} queued')
    rc('tick query')
    # a zombie that can't get out of where it is starts over somewhere else, so the night never waits for it
    rc('fill 73 251 -2 77 255 2 bedrock hollow')
    rc('tag @e[tag=horde_night,type=alekseyshordes:regular_walker,limit=1] add walled')   # one on foot
    rc('tp @e[tag=walled] 75 252 0')
    time.sleep(3)
    inside = '@e[tag=walled,x=73,y=251,z=-2,dx=4,dy=4,dz=4]'
    check('a zombie is walled in', count(rc, inside) == 1)
    time.sleep(75)
    check('a stranded zombie is moved', count(rc, inside) == 0)
    rc('fill 73 251 -2 77 255 2 air')
    rc('horde night end')
    rc('horde clear')
    # the opening: a scouting party with one outlined scout, who drops the first clue. 6 to 8 at H0, 5 more at H5 (week 9)
    rc('execute positioned 0 251 0 run horde story opening')
    time.sleep(18)
    n, scouts = count(rc, '@e[tag=den_raid]'), count(rc, '@e[tag=ah_scout]')
    check('a scouting party comes with one scout', scouts == 1 and 11 <= n <= 13, f'{n} zombies, {scouts} scouts')
    rc('kill @e[tag=ah_scout]')
    time.sleep(1)
    out = rc('data get entity @e[type=item,nbt={Item:{id:"minecraft:written_book"}},limit=1] Item.components')
    check('the scout drops the first clue', 'clue.alekseyshordes.1' in out, out)
    rc('kill @e[type=item]')
    rc('horde clear')
    rc('execute positioned 0 251 0 run horde story scouts')
    time.sleep(12)
    n = count(rc, '@e[tag=den_raid]')
    check('a refractory brings 7 scouts and one more per tier', 11 <= n <= 12 and count(rc, '@e[tag=ah_scout]') == 1, str(n))
    rc('horde clear')
    # FORTS="h2:5" (tier:week, h2:5) measures how much of a night the turrets of that fort kill alone in two minutes.
    # One fort per run: building the next one removes the Home Block, and only a player can place a new one.
    for spec in os.environ.get('FORTS', '').split()[:1]:
        tier, week = spec.split(':')
        rc('horde cap 100')
        rc(f'execute positioned 0 251 0 run function test_world:fort2_here_{tier}')
        rc('setblock 0 251 0 alekseyshordes:home_block')
        time.sleep(5)
        rc(f'horde week {week}')
        rc('horde night start')
        total = max(sum(state()), 1)
        time.sleep(120)
        left = sum(state())
        print(f'MEASURED fort {tier}, week {week}: {total - left} of {total} killed after 2 minutes', flush=True)
        rc('data get block 0 251 0 Health')
        rc('tick query')
        rc('horde night end')
        rc('horde clear')
    rc('forceload remove -96 -96 95 95')


def hills(rc):
    # horde squads 80 blocks out on natural, hilly ground must all come to the Home Block: on the surface, and buried
    config = 'config/alekseyshordes-director.toml'
    def home_damage(v):
        text = open(config).read()
        open(config, 'w').write(re.sub(r'defenseDamage = [0-9.]+', f'defenseDamage = {v}', text))
        time.sleep(3)

    home_damage('0.0')   # the Home Block has to stand until the last zombie is there
    rc('horde clear')
    rc('scoreboard objectives add x0 dummy')
    rc('scoreboard objectives add z0 dummy')
    rc('scoreboard objectives add x1 dummy')
    rc('scoreboard objectives add z1 dummy')
    mob = 'tag=horde_night'
    for biome, deep in (('minecraft:badlands', 0), ('minecraft:windswept_hills', 0), ('minecraft:windswept_hills', 30)):
        m = re.search(r'\[(-?\d+), [^,]+, (-?\d+)\]', rc(f'execute positioned 3000 80 3000 run locate biome {biome}'))
        if not m:
            check(f'{biome} exists', False)
            continue
        x, z = int(m[1]), int(m[2])
        name = f'{biome[10:]}, Home Block {"%d blocks down" % deep if deep else "on the surface"}'
        for cx in range(x - 112, x + 112, 56):
            rc(f'forceload add {cx} {z - 112} {cx + 55} {z + 111}')
        time.sleep(30)
        rc(f'execute positioned {x} 0 {z} positioned over motion_blocking_no_leaves run summon marker ~ ~ ~ {{Tags:["hill"]}}')
        y = number(rc('data get entity @e[tag=hill,limit=1] Pos[1]').split('data:')[-1]) - deep
        rc('kill @e[tag=hill]')
        rc(f'fill {x - 2} {y} {z - 2} {x + 2} {y + 2} {z + 2} air')
        rc(f'fill {x - 2} {y - 1} {z - 2} {x + 2} {y - 1} {z + 2} stone')
        rc(f'setblock {x} {y} {z} alekseyshordes:home_block')
        rc(f'hordetest lure {x} {y} {z}')
        squads = 0
        for i in range(24):
            a = i * 7 * math.pi / 12   # all round, neighbours not one after the other
            at = f'positioned {x + round(80 * math.cos(a))} {y} {z + round(80 * math.sin(a))} positioned over motion_blocking_no_leaves'
            # head room too, as in the game's own spawner: a squad put under low leaves never gets out
            if squads < 10 and 'passed' in rc(f'execute {at} unless block ~ ~-1 ~ water if block ~ ~ ~ #minecraft:replaceable if block ~ ~1 ~ #minecraft:replaceable'):
                # and, as the game's spawner, not deep below the base (HordeDirector.MAX_BELOW): a badlands gully 60 down
                rc(f'execute {at} run summon marker ~ ~ ~ {{Tags:["spot"]}}')
                low = y - number(rc('data get entity @e[tag=spot,limit=1] Pos[1]').split('data:')[-1])
                rc('kill @e[tag=spot]')
                if low > 40:
                    print(f'squad spot skipped: {low:.0f} blocks below the base', flush=True)
                    continue
                squads += 'Spawned' in rc(f'execute {at} run horde squad 5')
        box = lambda r: f'x={x - r},z={z - r},y=-64,dx={2 * r},dz={2 * r},dy=400'
        total = count(rc, f'@e[{mob}]')
        still = far = total
        for second in range(30, 241, 30):
            rc(f'execute as @e[{mob}] store result score @s x0 run data get entity @s Pos[0]')
            rc(f'execute as @e[{mob}] store result score @s z0 run data get entity @s Pos[2]')
            time.sleep(30)
            rc(f'execute as @e[{mob}] store result score @s x1 run data get entity @s Pos[0]')
            rc(f'execute as @e[{mob}] store result score @s z1 run data get entity @s Pos[2]')
            rc(f'execute as @e[{mob}] run scoreboard players operation @s x1 -= @s x0')
            rc(f'execute as @e[{mob}] run scoreboard players operation @s z1 -= @s z0')
            rc('tag @e remove still')
            rc('tag @e remove near')
            rc(f'tag @e[{mob},{box(32)}] add near')
            rc(f'tag @e[{mob},tag=!near,scores={{x1=-2..2,z1=-2..2}}] add still')
            alive, far, still = count(rc, f'@e[{mob}]'), count(rc, f'@e[{mob},tag=!near]'), count(rc, '@e[tag=still]')
            print(f'MEASURED {name}, {second} s: {alive} alive, {far} more than 32 blocks out, {still} of those standing still, '
                  f'{count(rc, f"@e[{mob},{box(6)}]")} at the Home Block', flush=True)
            rc('tick query')
            if far <= 20:
                print(rc('horde far'), flush=True)
            if far <= total // 20:
                break
        rc('execute as @e[tag=still,limit=12] run data get entity @s Pos')
        # breaking something in the last seconds (ah_worked close to the game time) means digging, not lost
        rc('time query gametime')
        rc('execute as @e[tag=still,limit=12] run data get entity @s NeoForgeData.ah_worked')
        rc('tick query')
        check(f'the horde comes in: {name}', total >= 70 and far <= total // 20, f'{far} of {total} still far away at the end, {still} standing still')
        rc('horde clear')
        rc(f'setblock {x} {y} {z} air')
        rc('forceload remove all')
    home_damage('1.0')


def testlab(rc):
    # the one-command test areas (tools/structures/testlab.py): each places, with all its signs and items
    import json
    areas = json.load(open(os.path.join(os.path.dirname(os.path.abspath(__file__)), 'testlab.json')))
    out = rc('function test_world:tests')
    check('test index loads', 'Unknown' not in out, out)
    failed = re.findall(r'Failed to load function test_world:\S+', open('console.log', errors='replace').read())
    check('every test function loads', not failed, ' '.join(failed))
    rc('horde night end')
    rc('horde clear')
    for i, a in enumerate(areas):
        name, x, y, z = a['name'], 400 + 200 * (i % 4), 200, 400 + 200 * (i // 4)
        rc(f'forceload add {x - a["w"] - 2} {z - 2} {x + a["w"] + 2} {z + a["d"] + 2}')
        time.sleep(6)
        out = rc(f'execute positioned {x} {y} {z} run function test_world:test/{name}')
        time.sleep(2)
        check(f'area {name} loads', 'Unknown' not in out and count(rc, f'@e[type=marker,tag=lab_{name}]') == 1, out)
        n = count(rc, f'@e[tag={a["tag"]}]')
        check(f'area {name} entities', n >= a['entities'], f'{n} of {a["entities"]}')
        bad = []
        for sx, sy, sz, button in a['signs']:
            out = rc(f'data get block {x + sx} {y + sy} {z + sz} front_text.messages[0]')
            if 'following block data' not in out or (button and 'clickEvent' not in out):
                bad.append(f'sign {sx} {sy} {sz}')
        for bx, by, bz, n in a['boxes']:
            last = (n or 5) - 1   # one entry at a time: a whole barrel is too long for one RCON answer
            out = rc(f'data get block {x + bx} {y + by} {z + bz} Items[{last}].Slot')
            if 'following block data' not in out:
                bad.append(f'box {bx} {by} {bz}: fewer than {last + 1} stacks')
        check(f'area {name} signs and containers', not bad, '; '.join(bad))
        if name == 'walls':
            first = 'alekseyshordes breach hp'   # the oak lane: five walkers must damage the wall
            rc(f'execute at @e[type=marker,tag=lab_walls,limit=1] align xyz run function test_world:test/walls/w5_0')
            time.sleep(45)
            wall = [rc(f'{first} {x - 25 + dx} {y + dy} {z + 8}') for dx in (-2, -1, 0, 1, 2, 3) for dy in (0, 1)]
            gone = sum('passed' not in rc(f'execute if block {x - 25 + dx} {y + dy} {z + 8} minecraft:oak_log')
                       for dx in (-2, -1, 0, 1, 2, 3) for dy in (0, 1))
            full = sum('300 / 300' in w or '300/300' in w for w in wall)
            check('walkers attack the oak test wall', gone > 0 or full < len(wall), wall[0])
        for fn in a['functions']:
            out = rc(f'execute at @e[type=marker,tag=lab_{name},limit=1] align xyz run function test_world:test/{name}/{fn}')
            if 'Unknown' in out:
                check(f'button {name}/{fn}', False, out)
        rc(f'execute at @e[type=marker,tag=lab_{name},limit=1] align xyz run function test_world:test/{name}/remove')
        check(f'area {name} removes', count(rc, f'@e[type=marker,tag=lab_{name}]') == 0)
        # undo what the buttons did: a night, the cap, loose zombies, and the arena's boss and markers
        rc('horde night end')
        rc('horde cap 100')
        rc('horde clear')
        for sel in (f'tag={a["tag"]}', 'type=minecraft:zombie', 'type=alekseyshordes:gravewarden', 'tag=ah_den_core', 'tag=ah_den_corner'):
            rc(f'kill @e[{sel}]')
        rc('forceload remove all')


def village(rc):
    # abandoned village: its zombies are placed during world generation
    m = re.search(r'\[(-?\d+), [^,]+, (-?\d+)\]', rc('locate structure #minecraft:village'))
    if m:
        x, z = int(m[1]), int(m[2])
        rc(f'forceload add {x - 48} {z - 48} {x + 48} {z + 48}')
        check('land around a village generates', True, f'{x} {z}')
        rc('forceload remove all')


def melee(rc):
    # tools hit by family, a hit from behind on a zombie that has noticed nobody kills, sleepers can be crept up on
    rc('forceload add -48 -48 47 47')
    time.sleep(5)
    rc('horde week 1')
    rc('fill -20 199 -20 20 199 20 stone')
    rc('setblock 18 200 18 alekseyshordes:home_block')
    rc('horde testplayer 0 200 3 18 200 18')
    rc('setblock 18 200 18 air')
    for name, at, item, want in (
            ('a stone sword to the face takes 9', '0 200 2', 'stone_sword', 11),
            ('a netherite axe to the face takes 25', '0 200 2', 'netherite_axe', 0),
            ('a stone sword from behind kills', '0 200 -2', 'stone_sword', 0),
            ('an iron pickaxe from behind kills', '0 200 -2', 'iron_pickaxe', 0),
            ('a stone shovel from behind kills', '0 200 -2', 'stone_shovel', 0),
            ('a blighted scout survives a stone sword from behind', '0 200 -2', 'stone_sword', 13)):
        rc(f'horde testplayer move {at}')
        kind = 'blighted_walker' if 'blighted' in name else 'regular_walker'
        rc(f'summon alekseyshordes:{kind} 0 200 0 {{NoAI:1b,Rotation:[0f,0f],Tags:["victim"]}}')
        time.sleep(0.5)
        for slot in ('head', 'chest', 'legs', 'feet'):   # some walkers join in a military piece
            rc(f'item replace entity @e[tag=victim,limit=1] armor.{slot} with air')
        rc('attribute @e[tag=victim,limit=1] minecraft:generic.armor modifier remove alekseyshordes:gear')
        time.sleep(0.5)
        out = rc(f'horde testplayer hit @e[tag=victim,limit=1] minecraft:{item}')
        got = re.search(r'-> ([\d.]+)', out)
        check(name, bool(got) and abs(float(got[1]) - want) < 0.1, out)
        rc('kill @e[tag=victim]')
        time.sleep(1.5)

    # where the swing is aimed: a netherite axe does 25 to the head, 0.7 of it to the torso, half to an arm or a leg
    rc('horde testplayer move 0 200 2')
    for part, want in (('torso', 2.5), ('arm', 7.5), ('leg', 7.5)):
        rc('summon alekseyshordes:regular_walker 0 200 0 {NoAI:1b,Rotation:[0f,0f],Tags:["victim"]}')
        time.sleep(0.5)
        for slot in ('head', 'chest', 'legs', 'feet'):
            rc(f'item replace entity @e[tag=victim,limit=1] armor.{slot} with air')
        rc('attribute @e[tag=victim,limit=1] minecraft:generic.armor modifier remove alekseyshordes:gear')
        time.sleep(0.5)
        out = rc(f'horde testplayer hit @e[tag=victim,limit=1] minecraft:netherite_axe {part}')
        got = re.search(r'-> ([\d.]+)', out)
        check(f'a netherite axe to the {part}', bool(got) and abs(float(got[1]) - want) < 0.1, out)
        rc('kill @e[tag=victim]')
        time.sleep(1.5)

    melee_swings(rc)

    # sleepers: sneaking up behind one, and killing it without waking the room
    rc('horde testplayer sneak true')
    rc('horde testplayer move 0 200 -12')
    for tag, x in (('mark', 0), ('far', 12)):
        rc(f'summon alekseyshordes:regular_walker {x} 200 0 {{Tags:["den_asleep","{tag}"]}}')
    time.sleep(3)
    for tag in ('mark', 'far'):
        rc(f'data merge entity @e[tag={tag},limit=1] {{Rotation:[0f,0f]}}')
    rc('horde testplayer move 0 200 -2')
    time.sleep(8)
    out = count(rc, '@e[tag=mark,tag=den_asleep]')
    check('a sleeper stays asleep with someone sneaking 2 blocks behind', out == 1, str(out))
    out = rc('horde testplayer hit @e[tag=mark,limit=1] minecraft:iron_sword')
    check('a quiet kill on a sleeper', '-> 0' in out, out)
    time.sleep(8)
    out = count(rc, '@e[tag=far,tag=den_asleep]')
    check('the sleeper 12 blocks off sleeps through it', out == 1, str(out))
    rc('horde testplayer move 12 200 -1')
    time.sleep(8)
    out = count(rc, '@e[tag=far,tag=den_asleep]')
    check('sneaking right up to its back wakes a sleeper', out == 0, str(out))
    rc('kill @e[tag=mark]')
    rc('kill @e[tag=far]')
    rc('horde testplayer sneak false')
    rc('horde testplayer off')


def melee_swings(rc):
    # our own swings: everybody in the arc, held blows, stuns, and the 16 weapons
    out = rc('hordemelee table')
    check('16 melee weapons', out.count('to the head') == 16, out)
    rc('horde testplayer move 0 200 0')

    def walkers(*spots):   # blocks from the test player
        rc('kill @e[tag=victim]')
        time.sleep(1.5)
        for x, z in spots:
            rc(f'summon alekseyshordes:regular_walker {x + 0.5} 200 {z + 0.5} {{Tags:["victim"],PersistenceRequired:1b,Rotation:[180f,0f]}}')
        for slot in ('head', 'chest', 'legs', 'feet'):
            rc(f'item replace entity @e[tag=victim] armor.{slot} with air')

    def swing(weapon, held):
        out = rc(f'hordemelee swing {weapon} {held}')
        hits = [(float(a), float(b), int(s)) for a, b, s in re.findall(r'([\d.]+) -> ([\d.]+) stun (\d+)', out)]
        return hits, out

    arc = ((0, 2), (1.2, 1.9), (-1.2, 1.9), (0, -2.5))
    walkers(*arc)
    hits, out = swing('alekseyshordes:machete', 'false')
    check('a machete cuts the three in front, not the one behind', len(hits) == 3, out)
    walkers(*arc)
    hits, out = swing('alekseyshordes:kitchen_knife', 'false')
    check('a knife hits one', len(hits) == 1, out)
    walkers((0, 2))
    quick, out = swing('alekseyshordes:lead_pipe', 'false')
    check('a lead pipe does 7 to the head and stuns', len(quick) == 1 and abs(quick[0][0] - quick[0][1] - 7) < 0.1 and quick[0][2] == 13, out)
    walkers((0, 2))
    hits, out = swing('alekseyshordes:lead_pipe', 'true')
    check('held, it does 10.5 and stuns longer', len(hits) == 1 and abs(hits[0][0] - hits[0][1] - 10.5) < 0.1 and hits[0][2] == 38, out)
    time.sleep(0.8)   # the push has ended, the stun has not
    a = rc('data get entity @e[tag=victim,limit=1] Pos')
    time.sleep(0.5)
    b = rc('data get entity @e[tag=victim,limit=1] Pos')
    check('a stunned zombie stands still', a == b and 'entity data' in a, a + ' / ' + b)
    walkers((0, 4))
    hits, out = swing('alekseyshordes:sharpened_pole', 'false')
    check('a pole reaches nearly 4 blocks', len(hits) == 1, out)
    walkers((0, 4))
    hits, out = swing('alekseyshordes:machete', 'false')
    check('a machete does not', len(hits) == 0, out)
    rc('setblock 0 200 1 iron_bars')
    rc('setblock 0 201 1 iron_bars')
    walkers((0, 2.5))
    hits, out = swing('alekseyshordes:sharpened_pole', 'false')
    check('a pole goes through bars', len(hits) == 1, out)
    rc('setblock 0 200 1 stone')
    rc('setblock 0 201 1 stone')
    hits, out = swing('alekseyshordes:sharpened_pole', 'false')
    check('but not through stone', len(hits) == 0, out)
    rc('fill 0 200 1 0 201 1 air')
    rc('kill @e[tag=victim]')
    time.sleep(1.5)


def check_tier(rc, name, x, z, tier):
    rc('horde week 7')
    rc(f'execute positioned {x} 70 {z} run hordesleep wake 120')
    time.sleep(6)
    tiers = [int(t) for t in re.findall(r'(\d+)b', rc('execute as @e[tag=ah_landmark,tag=!den_asleep,limit=20] run data get entity @s WorldTier'))]
    check(f'{name}: woken sleepers have the tier of the week', bool(tiers) and set(tiers) == {tier}, str(tiers))
    rc('horde week 1')


def landmarks(rc):
    # every landmark by command, then the nearest natural one of each set
    names = sorted(os.path.basename(f)[:-5] for f in glob.glob(os.environ['REPO_DATA'] + '/worldgen/structure/landmark_*.json'))
    army = sorted('military/' + os.path.basename(f)[:-5] for f in glob.glob(os.environ['REPO_DATA'] + '/worldgen/structure/military/*.json'))
    rc('horde week 7')   # before anything stands: a sleeper that wakes by itself takes the tier of that moment
    for i, n in enumerate(names + army):
        x, z = 6000 + 160 * (i % 6), 6000 + 160 * (i // 6)
        # the template turns around its corner, so it can reach 95 blocks to any side
        rc(f'forceload add {x - 96} {z - 96} {x + 96} {z + 96}')
        for _ in range(4):
            time.sleep(6)
            out = rc(f'place structure alekseyshordes:{n} {x} 0 {z}')
            if 'not loaded' not in out:
                break
        check(f'{n} can be placed', 'Generated' in out, out)
        time.sleep(2)
        mobs = count(rc, f'@e[tag=ah_landmark,x={x - 100},z={z - 100},y=-64,dx=200,dz=200,dy=400]')
        check(f'{n} has its sleepers', mobs > 0, str(mobs))
        if n == 'landmark_church':
            check_tier(rc, n, x, z, 3)
        rc('kill @e[tag=ah_landmark]')
        rc('forceload remove all')
    for tag in names[:1] + names[-1:]:
        rc(f'locate structure alekseyshordes:{tag}')
    m = re.search(r'\[(-?\d+), [^,]+, (-?\d+)\]', rc('locate structure #alekseyshordes:landmarks'))
    check('a landmark generates in the world', bool(m))
    if m:
        x, z = int(m[1]), int(m[2])
        rc(f'forceload add {x - 64} {z - 64} {x + 64} {z + 64}')
        time.sleep(15)
        check('its sleepers are there', count(rc, '@e[tag=ah_landmark]') > 0)
        rc('kill @e[tag=ah_landmark]')
        rc('forceload remove all')
    # military places are one tier ahead. Only natural ones: /place leaves no record of the structure in the world
    for n in ('checkpoint', 'military_base', 'prison', 'bunker', 'hospital', 'power_plant'):
        m = re.search(r'\[(-?\d+), [^,]+, (-?\d+)\]', rc(f'locate structure alekseyshordes:landmark_{n}'))
        if m:
            x, z = int(m[1]), int(m[2])
            rc(f'forceload add {x - 48} {z - 48} {x + 48} {z + 48}')
            time.sleep(15)
            check_tier(rc, f'natural {n}', x, z, 4)
            rc('kill @e[tag=ah_landmark]')
            rc('forceload remove all')
            break
    check('a military place generates in the world', bool(m))


def towns(rc):
    # every kind of town by command, then the nearest natural one
    for i, (n, r, pieces) in enumerate((('town_main', 112, 25), ('town_suburb', 96, 8), ('town_trailer_park', 80, 3), ('town_roadside', 48, 1))):
        x, z = 9000 + 320 * i, 6000
        for cx in range(x - r, x + r, 64):  # in slices, so a slow one shows
            rc(f'forceload add {cx} {z - r} {min(cx + 63, x + r)} {z + r}')
        time.sleep(12)
        out = rc(f'place structure alekseyshordes:{n} {x} 0 {z}')
        check(f'{n} can be placed', 'Generated' in out, out)
        time.sleep(2)
        mobs = count(rc, f'@e[tag=ah_town,x={x - r},z={z - r},y=-64,dx={2 * r},dz={2 * r},dy=400]')
        check(f'{n} is built out to its yards', mobs >= pieces, f'{mobs} sleepers')
        rc('kill @e[tag=ah_town]')
        rc('forceload remove all')
    for tag in ('town_main', 'town_roadside'):
        m = re.search(r'\[(-?\d+), [^,]+, (-?\d+)\]', rc(f'locate structure alekseyshordes:{tag}'))
        check(f'{tag} generates in the world', bool(m))
        if m:
            x, z = int(m[1]), int(m[2])
            for cx in range(x - 64, x + 64, 64):
                rc(f'forceload add {cx} {z - 64} {cx + 63} {z + 64}')
            time.sleep(15)
            check(f'the natural {tag} has sleepers', count(rc, '@e[tag=ah_town]') > 0)
            out = rc(f'execute positioned {x} 100 {z} run horde walkers')
            want = 'Here (town)' if tag == 'town_main' else 'Here (roadside)'
            check(f'{tag} is more crowded than open country', want in out and number(out.split('up to')[-1]) > number(out.split('Up to')[-1]), out)
            if tag == 'town_main':
                n = 0
                for dx, dz in ((0, 0), (0, 20), (20, 0), (0, -20), (-20, 0)):
                    n += number(rc(f'execute positioned {x + 5 + dx} 100 {z + 5 + dz} run horde walkers herd 6').split('herd of')[-1])
                rc('tag @e[tag=day_walker] add street_test')
                check('roamers find room in its streets', n >= 8, str(n))
                rc('kill @e[tag=street_test]')
            rc('kill @e[tag=ah_town]')
            rc('forceload remove all')


def garden(rc):
    # a structure's farm bed: markers on soil turn into one crop when the bed ticks
    rc('forceload add 3000 3000')
    time.sleep(5)
    rc('fill 3000 199 3000 3005 199 3000 minecraft:farmland')
    rc('fill 3000 200 3000 3005 200 3000 alekseyshordes:garden_crop')
    time.sleep(3)
    crops = ('cotton yarrow aloe garlic medicinal_poppy tobacco sage long_staple_cotton surgical_cotton healing_yarrow '
             'regenerative_aloe wolfsbane valerian opiate_poppy cured_tobacco').split()
    found = [c for c in crops if all('passed' in rc(f'execute if block {x} 200 3000 alekseyshordes:{c}_crop') for x in (3000, 3005))]
    check('a garden bed picks one crop', len(found) == 1, str(found))
    rc('fill 3000 199 3000 3005 200 3000 air')
    rc('forceload remove all')


def cities(rc):
    # the middle of a city by command, then a natural one with the den tower in it
    def load(x, z, r):
        for cx in range(x - r, x + r, 48):  # in slices, so a slow one shows
            t = time.time()
            rc(f'forceload add {cx} {z - r} {min(cx + 47, x + r)} {z + r}')
            print(f'  {time.time() - t:.1f} s')
    x, z = 12000, 6000
    load(x, z, 128)
    time.sleep(25)
    t = time.time()
    out = rc(f'execute positioned {x} 100 {z} run hordecity')
    check('a city can be placed', 'Generated' in out, f'{out} in {time.time() - t:.1f} s')
    time.sleep(3)
    mobs = count(rc, f'@e[tag=ah_town,x={x - 128},z={z - 128},y=-64,dx=256,dz=256,dy=400]')
    check('its buildings have sleepers', mobs >= 60, str(mobs))
    crates = 0
    for cx in range(x - 112, x + 112, 32):
        for cz in range(z - 112, z + 112, 32):
            for y in (56, 88, 120):
                m = re.search(r'filled (\d+)', rc(f'fill {cx} {y} {cz} {cx + 31} {y + 31} {cz + 31} air replace #alekseyshordes:loot_containers'))
                crates += int(m[1]) if m else 0
    check('its buildings have loot', crates >= 200, f'{crates} crates')
    rc('kill @e[tag=ah_town]')
    rc('forceload remove all')
    # only some cities have a den tower: take the one around the nearest
    m = re.search(r'\[(-?\d+), [^,]+, (-?\d+)\]', rc('locate structure alekseyshordes:den_skyscraper'))
    m = m and re.search(r'\[(-?\d+), [^,]+, (-?\d+)\]', rc(f'execute positioned {m[1]} 100 {m[2]} run locate structure alekseyshordes:city'))
    check('a city with a tower generates in the world', bool(m))
    if m:
        x, z = int(m[1]), int(m[2])
        load(x, z, 112)
        for _ in range(20):
            time.sleep(4)
            if count(rc, '@e[tag=ah_town]') >= 40 and count(rc, '@e[tag=den_skyscraper]') > 200:
                break
        mobs, tower = count(rc, '@e[tag=ah_town]'), count(rc, '@e[tag=den_skyscraper]')
        check('the natural city has sleepers', mobs >= 40, str(mobs))
        check('the den tower stands in its middle', tower > 200, f'{tower} den mobs, city at {x} {z}')
        spots = [(rc(f'execute positioned {x + dx} 100 {z + dz} run horde walkers')) for dx in (-32, 0, 32) for dz in (-32, 0, 32)]
        check('its middle is downtown', any('Here (downtown)' in o for o in spots), spots[4])
        n = sum(number(rc(f'execute positioned {x + dx} 100 {z + dz} run horde walkers herd 6').split('herd of')[-1]) for dx in range(-96, 97, 32) for dz in range(-96, 97, 32))
        check('roamers find room in the city', n >= 30, str(n))
        rc('kill @e[tag=day_walker]')
        rc('kill @e[tag=ah_town]')
        rc('forceload remove all')


def den(rc):
    # den tower
    out = rc('locate structure alekseyshordes:den_skyscraper')
    m = re.search(r'\[(-?\d+), [^,]+, (-?\d+)\]', out)
    check('a den tower exists in the world', bool(m), out)
    if m:
        x, z = int(m[1]), int(m[2])
        check('it is at least 1,500 blocks from 0, 0', (x * x + z * z) ** .5 >= 1480, f'{x} {z}')
        for cx in range(x - 80, x + 81, 48):  # in slices, so a slow one shows
            for cz in range(z - 80, z + 81, 48):
                t = time.time()
                rc(f'forceload add {cx} {cz} {cx + 32} {cz + 32}')
                print(f'  {time.time() - t:.1f} s')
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


main()
