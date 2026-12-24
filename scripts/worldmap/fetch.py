#!/usr/bin/env python3
"""Saves the pictures from a "World map" log. fetch.py log.txt out-dir"""
import base64, re, sys
name, rows = None, []
for line in open(sys.argv[1], errors='replace'):
    line = re.sub(r'^\S+Z ', '', line.rstrip('\n'))
    if line == 'PNG end':
        open(f'{sys.argv[2]}/{name}.png', 'wb').write(base64.b64decode(''.join(rows)))
        name, rows = None, []
    elif line.startswith('PNG '): name = line[4:].replace('/', '_')
    elif name: rows.append(line)
    elif 'hordemap' in line or line.startswith('['): print(line[:1500])
