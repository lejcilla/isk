#!/usr/bin/env python3
"""Preview renders of the Cannibal (rest pose) without the game.

usage: preview.py <geo.json> <texture.png> <out.png> <view> [<view> ...]
view = name:yaw:pitch:ortho:tx,ty,tz[:bones]   e.g. left:-90:4:44:0,37,-64:head
bones: 'head' (head, jaw, eyes, neck down to the shoulders) or 'all' (default). The saddle, bags and the wing
membranes (drawn from their own texture in the game) are left out. Views are tiled in one row per 2.
"""
import json
import sys

from PIL import Image

sys.path.insert(0, __file__.rsplit('/', 1)[0])
import georender as gr  # noqa: E402

HIDDEN = ('Saddle', 'BagL', 'BagR')


def bone_set(geo, which):
    bones = geo['minecraft:geometry'][0]['bones']
    by = {b['name']: b for b in bones}

    def under(name, roots):
        while name:
            if name in roots:
                return True
            name = by[name].get('parent')
        return False

    out = set()
    for b in bones:
        n = b['name']
        if under(n, HIDDEN) or n.endswith('_membrane'):
            continue
        if which == 'head' and not under(n, ('Neck4', 'Neck2', 'Neck')):
            continue
        out.add(n)
    return out


def main():
    geo_p, tex_p, out_p = sys.argv[1:4]
    geo = json.load(open(geo_p))
    tex = Image.open(tex_p)
    ims = []
    for v in sys.argv[4:]:
        parts = v.split(':')
        name, yaw, pitch, ortho, tgt = parts[:5]
        which = parts[5] if len(parts) > 5 else 'all'
        q = gr.collect(geo, bone_set(geo, which))
        W, H = (900, 700)
        im = gr.render(q, tex, W, H, float(yaw), float(pitch), 600, [float(t) for t in tgt.split(',')],
                       ortho=float(ortho), bg=(0.55, 0.6, 0.66))
        ims.append(im)
    cols = 2 if len(ims) > 1 else 1
    rows = (len(ims) + cols - 1) // cols
    sheet = Image.new('RGB', (900 * cols, 700 * rows), (40, 40, 40))
    for i, im in enumerate(ims):
        sheet.paste(im, ((i % cols) * 900, (i // cols) * 700))
    sheet.save(out_p)


if __name__ == '__main__':
    main()
