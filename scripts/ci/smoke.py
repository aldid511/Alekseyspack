#!/usr/bin/env python3
"""Stop test (throwaway branch, never merged): five times start, generate new land, stop. Dumps threads if a stop takes over 30 s."""
import os, shutil, signal, socket, struct, subprocess, sys, time

CYCLES = 5


def rcon():
    s = socket.create_connection(('127.0.0.1', 25575), 30)
    s.settimeout(300)

    def read(n):
        b = b''
        while len(b) < n:
            c = s.recv(n - len(b))
            if not c:
                raise ConnectionError('server closed')
            b += c
        return b

    def send(cmd, kind=2):
        body = struct.pack('<ii', 1, kind) + cmd.encode() + b'\0\0'
        s.sendall(struct.pack('<i', len(body)) + body)
        out = read(struct.unpack('<i', read(4))[0])[8:-2].decode('utf8', 'replace')
        if kind == 2:
            print(f'> {cmd}: {out[:200]}', flush=True)
        return out

    send('smoke', 3)
    return send


def main():
    if sys.argv[1:] == ['showcase']:
        return 0
    os.makedirs('stoplogs', exist_ok=True)
    hung = 0
    for n in range(1, CYCLES + 1):
        print(f'== cycle {n}', flush=True)
        name = f'stoplogs/cycle{n}.log'
        srv = subprocess.Popen(['bash', 'run.sh', 'nogui'], stdout=open(name, 'w'), stderr=subprocess.STDOUT,
                               stdin=subprocess.DEVNULL, start_new_session=True)
        for _ in range(600):
            if 'Done (' in open(name, errors='replace').read():
                break
            assert srv.poll() is None, open(name, errors='replace').read()[-5000:]
            time.sleep(1)
        rc = rcon()
        for i in range(4):   # four new 15x15 chunk areas, far enough apart to meet cities and towns
            x, z = n * 3000 + (i % 2) * 1500, (i // 2) * 1500
            rc(f'forceload add {x} {z} {x + 239} {z + 239}')
            time.sleep(25)
        if n % 2 == 0:       # every other stop comes while chunks are still generating
            rc(f'forceload add {n * 3000} -3000 {n * 3000 + 239} -2761')
        start = time.time()
        rc('stop')
        for limit, dump in ((30, True), (90, True), (600, False)):
            try:
                srv.wait(max(1, start + limit - time.time()))
                break
            except subprocess.TimeoutExpired:
                if dump:
                    print(f'== cycle {n}: still running {limit} s after stop, thread dump', flush=True)
                    for pid in subprocess.run(['pgrep', '-g', str(srv.pid), 'java'], capture_output=True, text=True).stdout.split():
                        out = subprocess.run(['jstack', pid], capture_output=True, text=True, timeout=120).stdout
                        open(f'stoplogs/cycle{n}-dump{limit}.txt', 'w').write(out)
                        print(out[-60000:])
        took = time.time() - start
        if srv.poll() is None:
            os.killpg(srv.pid, signal.SIGKILL)
        hung += took > 30
        print(f'RESULT cycle {n}: stop took {took:.0f} s', flush=True)
        tail = open(name, errors='replace').read()
        print(tail[tail.rfind('Stopping the server') - 200:][-3000:], flush=True)
    print(f'RESULT {hung} of {CYCLES} stops took over 30 s')
    return 1 if hung else 0


sys.exit(main())
