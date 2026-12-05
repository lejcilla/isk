#!/usr/bin/env python3
"""Render Vhagar's head at the reference picture's scale, eye on the picture's eye, and compose
[reference | model | overlay]. The overlay ghosts the skull, draws each right-side horn in its own
flat colour and the horn axes measured on the picture in yellow.

usage: compare.py <geo.json> <tex.png> <ref.png> <out.png> [px_per_unit] [eye_x,eye_y] [yaw] [pitch]
px_per_unit and eye are in reference-image pixels. The model is shown in its in-game rest pose.
"""
import json
import math
import sys

import numpy as np
from PIL import Image, ImageDraw

sys.path.insert(0, __file__.rsplit('/', 1)[0])
import georender as gr  # noqa: E402
import vhagar_horns as vh  # noqa: E402

# Bedrock head-frame position of the right eye (painted on the brow block)
EYE_LOCAL = (-14.6, 151.0, -333.0)
# horn axes measured on the reference picture (root, tip), original-image pixels:
# H4, H2, H3, H5, H1, H6, H7, H8
REF_AXES = [((318, 175), (295, 127)), ((298, 160), (222, 49)), ((287, 157), (241, 107)),
            ((265, 160), (203, 118)), ((240, 160), (73, 75)), ((245, 195), (145, 164)),
            ((255, 225), (95, 228)), ((245, 248), (185, 264))]


def main():
    a = sys.argv[1:]
    geo = json.load(open(a[0]))
    tex = Image.open(a[1])
    ref = Image.open(a[2]).convert('RGB')
    out = a[3]
    ppu = float(a[4]) if len(a) > 4 else 2.05
    ex, ey = (float(v) for v in a[5].split(',')) if len(a) > 5 else (293, 210)
    yaw = float(a[6]) if len(a) > 6 else 90
    pitch = float(a[7]) if len(a) > 7 else 0
    S = 3
    W, H = ref.width * S, ref.height * S
    bones = geo['minecraft:geometry'][0]['bones']
    M = gr.bone_transforms(bones)['Head']
    eye = M[:3, :3] @ gr.jpt(EYE_LOCAL) + M[:3, 3]
    sc = ppu * S
    # camera basis (same as georender.render)
    cy, sy = math.cos(math.radians(yaw)), math.sin(math.radians(yaw))
    cp, sp = math.cos(math.radians(pitch)), math.sin(math.radians(pitch))
    fwd = np.array([-sy * cp, -sp, -cy * cp])
    right = np.cross(fwd, [0, 1, 0])
    right /= np.linalg.norm(right)
    up = np.cross(right, fwd)
    # target so that the eye projects to (ex, ey)
    dx = (ex * S - W / 2) / sc
    dy = (H / 2 - ey * S) / sc
    target = eye - right * dx - up * dy
    view = {'Head', 'Lowerjaw', 'Neck', 'Neck2', 'Neck3'} | {b['name'] for b in bones if b.get('parent') == 'Head'}
    q = gr.collect(geo, view)
    im = gr.render(q, tex, W, H, yaw, pitch, 2000, target, ortho=H / sc, bg=(0.12, 0.10, 0.10))
    im = im.resize((ref.width * 2, ref.height * 2), Image.LANCZOS)
    r2 = ref.resize((ref.width * 2, ref.height * 2), Image.LANCZOS)
    # overlay: skull ghosted, horns in flat colours, measured reference horn axes in yellow
    palette = [(255, 0, 255), (0, 255, 255), (255, 128, 0), (0, 255, 0), (255, 0, 0), (80, 120, 255),
               (255, 255, 255), (255, 200, 200), (160, 255, 160), (160, 160, 255), (255, 255, 120)]
    # horn boxes per horn: from the builder's map file (next to the geo, <geo>.map.json or map.json)
    import os
    mp = next((m for m in (a[0].replace('.geo.json', '.map.json'), os.path.join(os.path.dirname(a[0]), 'map.json'))
               if os.path.exists(m)), None)
    names = [h[0] for h in vh.HORNS]
    tags = {}
    for bone, idx, horn, side in (json.load(open(mp)) if mp else []):
        if side < 0:
            tags[(bone, idx)] = tuple(c / 255 for c in palette[names.index(horn) % len(palette)])
    all_bones = [b['name'] for b in bones]
    qh = [x for x in gr.collect(geo, set(all_bones), tags) if x[2] is not None]
    qs = gr.collect(geo, view)
    key = (0.0, 0.0, 1.0)
    hs = gr.render(qh, tex, W, H, yaw, pitch, 2000, target, ortho=H / sc, bg=key)
    ss = gr.render(qs, tex, W, H, yaw, pitch, 2000, target, ortho=H / sc, bg=key)
    hs = np.asarray(hs.resize(r2.size, Image.NEAREST)).astype(float)
    ss = np.asarray(ss.resize(r2.size, Image.NEAREST)).astype(float)
    base = np.asarray(r2).astype(float)
    kb = np.array(key) * 255
    smask = (np.abs(ss - kb).sum(-1) > 30)[..., None]
    hmask = (np.abs(hs - kb).sum(-1) > 30)[..., None]
    ov = np.where(smask, base * 0.6 + ss * 0.4, base)
    ov = np.where(hmask, hs * 0.8 + base * 0.2, ov)
    ov = Image.fromarray(ov.astype(np.uint8))
    d = ImageDraw.Draw(ov)
    for (x0, y0), (x1, y1) in REF_AXES:
        d.line([(x0 * 2, y0 * 2), (x1 * 2, y1 * 2)], fill=(255, 255, 0), width=2)
    d.ellipse([ex * 2 - 4, ey * 2 - 4, ex * 2 + 4, ey * 2 + 4], outline=(255, 255, 0))
    sheet = Image.new('RGB', (r2.width * 3 + 20, r2.height), (255, 255, 255))
    sheet.paste(r2, (0, 0))
    sheet.paste(im, (r2.width + 10, 0))
    sheet.paste(ov, (2 * r2.width + 20, 0))
    sheet.save(out)
    ov.save(out.replace('.png', '_overlay.png'))
    im.save(out.replace('.png', '_model.png'))


if __name__ == '__main__':
    main()
