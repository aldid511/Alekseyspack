#!/usr/bin/env python3
"""Adds a full look at the server to scripts/ci/smoke.py for the "Stop hunt" workflow: if a stop takes over 40 s,
it prints the end of the console, what each thread uses, and every thread's stack, twice. Then it kills the server."""
import sys

LOOK = '''
def look(srv):
    def sh(cmd):
        try:
            r = subprocess.run(cmd, shell=True, capture_output=True, text=True, errors='replace', timeout=100)
            print(f'$ {cmd}\\n{r.stdout[-90000:]}{r.stderr[-3000:]}', flush=True)
        except subprocess.TimeoutExpired:
            print(f'$ {cmd}: no answer in 100 s', flush=True)
    for turn in (1, 2):
        print(f'== HUNG, look {turn}', flush=True)
        sh('ps -eo pid,ppid,stat,etimes,time,rss,args | grep -i java | cut -c1-200; free -m; df -h . | tail -1')
        sh('tail -c 6000 console.log')
        for pid in subprocess.run(['pgrep', 'java'], capture_output=True, text=True).stdout.split():
            sh(f'top -H -b -n 1 -p {pid} | head -30')
            sh(f'jstack -l {pid}')
            sh(f'jstat -gcutil {pid}')
            sh(f'kill -3 {pid}; sleep 5; tail -c 90000 console.log')
            sh(f'cat /proc/{pid}/io')
        time.sleep(20)
    os.killpg(srv.pid, signal.SIGKILL)
    os._exit(3)


def main():
'''
path = sys.argv[1]
text = open(path).read()
for old, new in (('\ndef main():\n', LOOK), ('srv.wait(30)', 'srv.wait(40)'),
                 ('        except subprocess.TimeoutExpired:\n            for when in (30, 90)', '        except subprocess.TimeoutExpired:\n            look(srv)\n            for when in (30, 90)')):
    assert text.count(old) == 1, old
    text = text.replace(old, new)
open(path, 'w').write(text)
