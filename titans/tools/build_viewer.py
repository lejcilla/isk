#!/usr/bin/env python3
"""Inline the dragon geometry, animations and textures into the standalone 3D preview page.

usage: build_viewer.py <resources dir> <out.html>
"""
import base64
import json
import os
import sys

SHOW = ['standing', 'walking', 'flying', 'gliding', 'hovering', 'flying_up', 'diving', 'takeoff', 'landing',
        'sitting', 'sleeping', 'roar', 'dracarys']


def data_uri(path):
    return 'data:image/png;base64,' + base64.b64encode(open(path, 'rb').read()).decode()


def main():
    res, out = sys.argv[1:3]
    a = os.path.join(res, 'assets', 'titans')
    geo = json.load(open(os.path.join(a, 'geo', 'black_dragon.geo.json')))['minecraft:geometry'][0]
    anims = json.load(open(os.path.join(a, 'animations', 'black_dragon.animation.json')))['animations']
    anims = {k: anims[k] for name in SHOW for k in anims if k.endswith('.' + name)}
    tdir = os.path.join(a, 'textures', 'entity')
    page = open(os.path.join(os.path.dirname(__file__), 'viewer_template.html')).read()
    page = page.replace('/*GEO*/null', json.dumps(geo, separators=(',', ':')))
    page = page.replace('/*ANIMS*/null', json.dumps(anims, separators=(',', ':')))
    page = page.replace('/*TEX*/null', json.dumps(data_uri(os.path.join(tdir, 'black_dragon.png'))))
    page = page.replace('/*EYES*/null', json.dumps(data_uri(os.path.join(tdir, 'black_dragon_eyes.png'))))
    open(out, 'w').write(page)
    print(out, len(page) // 1024, 'KB')


if __name__ == '__main__':
    main()
