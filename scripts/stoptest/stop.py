#!/usr/bin/env python3
"""Run by the "Stop test" workflow in a server folder: makes new land, stops at once, and reports where the time goes.
Round 1 stops while the land is still being written. Round 2 first waits for the disk to go quiet."""
import glob, os, re, socket, struct, subprocess, sys, time


def rcon(cmd):
    with socket.create_connection(('127.0.0.1', 25575), 300) as s:
        f = s.makefile('rb')
        for kind, text in ((3, 'smoke'), (2, cmd)):
            data = struct.pack('<ii', 1, kind) + text.encode() + b'\0\0'
            s.sendall(struct.pack('<i', len(data)) + data)
            out = f.read(struct.unpack('<i', f.read(4))[0])
    return out[8:-2].decode('utf8', 'replace')


def disk():
    """chunks and MB in the overworld's region files, by kind"""
    out = []
    for kind in ('region', 'entities', 'poi'):
        n = size = big = 0
        for p in glob.glob(f'world/{kind}/*.mca'):
            head = open(p, 'rb').read(4096)
            sectors = [head[i + 3] for i in range(0, len(head) - 3, 4)]
            n += sum(s > 0 for s in sectors); size += sum(sectors) * 4; big = max([big] + sectors)
        out.append(f'{kind} {n} chunks {size // 1024} MB largest {big * 4} KB')
    return ', '.join(out)


def written(pid): return {k: int(v) for k, v in re.findall(r'(\w+): (\d+)', open(f'/proc/{pid}/io').read())}


def saver(pid):
    """What the thread that writes chunks is doing"""
    stack = subprocess.run(['jstack', str(pid)], capture_output=True, text=True).stdout
    out = []
    for t in stack.split('\n\n'):
        if 'IOWorker' in t and 'IO-Worker' in t:
            out.append(' < '.join(re.findall(r'at (?:[\w$]+\.)*([\w$]+\.[\w$<>]+)\(', t)[:4]))
        if '"Server thread"' in t: out.append('SERVER ' + ' < '.join([m for m in re.findall(r'at (?:[\w$]+\.)*([\w$]+\.[\w$<>]+)\(', t) if not m.startswith(('Unsafe', 'LockSupport', 'CompletableFuture', 'ForkJoin'))][:3]))
    return out


print(subprocess.run('dd if=/dev/zero of=ddtest bs=16k count=300 oflag=dsync 2>&1 | tail -1; rm ddtest; nproc; df -h . | tail -1', shell=True, capture_output=True, text=True).stdout)
for n in (1, 2):
    log = f'stop{n}.log'
    srv = subprocess.Popen(['bash', 'run.sh', 'nogui'], stdout=open(log, 'w'), stderr=subprocess.STDOUT, stdin=subprocess.DEVNULL)
    while 'Done (' not in open(log, errors='replace').read():
        assert srv.poll() is None, open(log, errors='replace').read()[-3000:]
        time.sleep(1)
    pid = int(subprocess.run(['pgrep', '-n', 'java'], capture_output=True, text=True).stdout)
    time.sleep(3)
    print(f'== round {n}: at start: {disk()}', flush=True)
    t0 = time.time()
    for i in range(4):
        x, z = n * 3000 + (i % 2) * 1500, (i // 2) * 1500
        rcon(f'forceload add {x} {z} {x + 239} {z + 239}')
        for _ in range(120):    # until the last corner is there
            if 'passed' in rcon(f'execute if loaded {x + 239} 64 {z + 239}') and 'passed' in rcon(f'execute if loaded {x} 64 {z + 239}'): break
            time.sleep(1)
    print(f'made land in {time.time() - t0:.0f} s: {disk()}; {written(pid)["wchar"] >> 20} MB written', flush=True)
    if n == 2:
        t, last, quiet = time.time(), -1, 0
        while quiet < 5 and time.time() - t < 240:
            now = written(pid)['wchar']
            quiet = quiet + 1 if now - last < 100_000 else 0
            last = now
            time.sleep(1)
        print(f'disk quiet after {time.time() - t - 5:.0f} s: {disk()}; {last >> 20} MB written', flush=True)
    t, before = time.time(), written(pid)
    rcon('stop')
    while srv.poll() is None and time.time() - t < 400:
        if time.time() - t > 4:
            print(f'  {time.time() - t:.0f} s', saver(pid), flush=True)
            try: last = written(pid); print('   ', (last['wchar'] - before['wchar']) >> 20, 'MB in', last['syscw'] - before['syscw'], 'writes', flush=True)
            except OSError: pass
        time.sleep(3)
    print(f'RESULT round {n}: stop took {time.time() - t:.0f} s: {disk()}', flush=True)
    text = open(log, errors='replace').read()
    print(text[text.rfind('Stopping server') - 80:][:2500], flush=True)
    if srv.poll() is None: subprocess.run(['pkill', '-9', 'java'])
