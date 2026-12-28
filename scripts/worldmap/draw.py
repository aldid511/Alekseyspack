#!/usr/bin/env python3
"""Run by run.sh: waits for the server, has it draw its maps over RCON and prints numbers and pictures."""
import base64, os, re, socket, struct, subprocess, sys, time
seed, log, run = sys.argv[1:4]
DIR = {}


def rcon(cmd, wait=600):
    with socket.create_connection(('localhost', 25575), wait) as s:
        f = s.makefile('rb')
        for kind, text in ((3, 'smoke'), (2, cmd)):
            data = struct.pack('<ii', 7, kind) + text.encode() + b'\0\0'
            s.sendall(struct.pack('<i', len(data)) + data)
            answer = f.read(struct.unpack('<i', f.read(4))[0])
    return answer[8:-2].decode('utf-8', 'replace')


def do(cmd):
    t = time.time()
    try: out = rcon(cmd, 480)
    except TimeoutError:        # show what the server is busy with, then give up
        for pid in subprocess.run(['pgrep', '-f', 'neoforge'], capture_output=True, text=True).stdout.split():
            stack = subprocess.run(['jstack', pid], capture_output=True, text=True).stdout
            for t in stack.split('\n\n'):
                if '"Server thread"' in t or 'RUNNABLE' in t and '"Worker-Main' in t: print(t[:3500], flush=True)
        print(''.join(open(log, errors='replace').readlines()[-30:]))
        os._exit(1)
    print(f'[{seed}] /{cmd} ({time.time() - t:.1f} s)\n{out}', flush=True)
    return out


def picture(name):
    path = f'{run}/{name}.png'
    if not os.path.exists(path): return print('no picture', name)
    print(f'PNG {seed}-{name}\n' + base64.encodebytes(open(path, 'rb').read()).decode() + 'PNG end', flush=True)
    os.remove(path)


for _ in range(300):
    text = open(log, errors='replace').read()
    if 'RCON running' in text: break
    if 'BUILD FAILED' in text or 'Crash report' in text: sys.exit('the server did not start')
    time.sleep(1)
else: sys.exit('the server did not start in time')
time.sleep(3)
def built(name, x, z, radius):
    do(f'execute positioned {x} 100 {z} run hordemap built {radius}')
    os.rename(f'{run}/hordemap-built.png', f'{run}/{name}.png'); picture(name)


if seed.startswith('roads-'):
    drove = do(f'hordemap drive "{seed[6:].replace("-", "/")}"')
    try: rcon('stop', 10)
    except Exception: pass
    sys.exit(0 if 'blocked 0 times' in drove.split('drove')[-1] else 1)
PLACES = {'town': [('conyers', 2500, 1050, 230), ('village', 1900, 2350, 110), ('airport', -760, 1960, 345), ('farm', None, None, 90)], 'griffin': [('griffin', 500, 3300, 480)], 'marietta': [('marietta', -2500, -2350, 500)],
          'downtown': [('downtown', 0, 0, 480)], 'outside': [('base', 1250, 2850, 130), ('prison', -2250, -650, 120), ('plant', -1750, 2020, 120), ('buford', 2550, -3150, 220), ('industry', 850, -500, 300)]}
if seed.startswith('places-'):          # what stands on the fixed map, from above
    for name, x, z, r in PLACES[seed[7:]]:
        if x is None: x, z = __import__('json').load(open(os.path.join(os.path.dirname(os.path.abspath(__file__)), '../../custom-mods/alekseyshordes/src/main/resources/data/alekseyshordes/atlanta/map.json')))['farmhouses'][0]
        built(name, x, z, r)
    try: rcon('stop', 10)
    except Exception: pass
    sys.exit(0)
if seed == 'atlanta':
    do('execute positioned 0 100 0 run hordemap land 4600'); picture('hordemap-land')
    do('hordemap rush "Marietta to Griffin" 60 320 10')      # fresh land, before anything else is made
    do('hordemap rush "Marietta to Griffin" 900 320 10')
    built('bridge', -1400, -1374, 200)
    built('junction', 130, 1450, 160)
    built('fields', 1470, 3390, 250)
    do('locate structure #minecraft:mineshaft')
    drove = do('hordemap drive "Marietta to Griffin"')
    try: rcon('stop', 10)
    except Exception: pass
    sys.exit(0 if 'blocked 0 times' in drove.split('drove')[-1] else 1)
do('execute positioned 0 100 0 run hordemap land 2500')
picture('hordemap-land')
if seed == '777':       # one whole city, from above
    m = re.search(r'\[(-?\d+), [^,]+, (-?\d+)\]', do('locate structure alekseyshordes:city'))
    if m:
        do(f'execute positioned {m[1]} 100 {m[2]} run hordemap built 400')
        os.rename(f'{run}/hordemap-built.png', f'{run}/city.png'); picture('city')
if seed == '4242':      # /hordecity in wild land: the mountains nearest to 0, 0
    m = re.search(r'\[(-?\d+), [^,]+, (-?\d+)\]', do('locate biome #minecraft:is_mountain'))
    if m:
        do(f'execute positioned {m[1]} 100 {m[2]} run hordemap built 200')
        os.rename(f'{run}/hordemap-built.png', f'{run}/before.png'); picture('before')
        do(f'forceload add {int(m[1]) - 127} {int(m[2]) - 127} {int(m[1]) + 127} {int(m[2]) + 127}'); time.sleep(3)
        do(f'execute positioned {m[1]} 100 {m[2]} run hordecity')
        do(f'execute positioned {m[1]} 100 {m[2]} run hordemap built 200')
        os.rename(f'{run}/hordemap-built.png', f'{run}/after.png'); picture('after')
try: rcon('stop', 10)
except Exception: pass
