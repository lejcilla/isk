#!/usr/bin/env python3
"""Adds the clips of extra Bedrock animation files to the jar's Caraxes animation file.

usage: merge_anim.py <in.jar> <out.json> <extra.animation.json> [...]
Clips with the same name are replaced.
"""
import json
import sys
import zipfile

ENTRY = 'assets/caraxes/animations/caraxes_original.animation.json'


def main():
    jar, out, *extras = sys.argv[1:]
    with zipfile.ZipFile(jar) as z:
        data = json.loads(z.read(ENTRY))
    for path in extras:
        with open(path) as f:
            data['animations'].update(json.load(f)['animations'])
    with open(out, 'w') as f:
        json.dump(data, f, indent=1)


if __name__ == '__main__':
    main()
