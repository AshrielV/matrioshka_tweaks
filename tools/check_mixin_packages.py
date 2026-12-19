#!/usr/bin/env python3
"""Fails if a mixin config's package (or a package under it) holds a class that isn't one of its
mixins. Mixin refuses to load such a class at runtime ("is in a defined mixin package ... and
cannot be referenced directly"), which crashed the server with 1.0.6."""
import glob
import json
import os
import sys

bad = []
for cfg in sorted(glob.glob('src/main/resources/*.mixins.json')):
    data = json.load(open(cfg))
    pkg = data['package']
    listed = set()
    for key in ('mixins', 'client', 'server'):
        listed.update(data.get(key, []))
    root = os.path.join('src/main/java', *pkg.split('.'))
    for path in glob.glob(os.path.join(root, '**', '*.java'), recursive=True):
        name = os.path.relpath(path, root)[:-5].replace(os.sep, '.')
        if name not in listed:
            bad.append(f'{cfg}: {pkg}.{name} is in the mixin package but is not a listed mixin')
for line in bad:
    print('::error::' + line)
sys.exit(1 if bad else 0)
