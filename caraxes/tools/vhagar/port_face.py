#!/usr/bin/env python3
"""Put the Queen of Dragons face back on Vhagar's head.

The head (drogon2) and lower jaw (jaw) cubes are the source model's Head and Lowerjaw cubes, one for one (see
build_geo.py), so each of their faces takes the source texture's pixel art for the same face, sampled nearest so the
art keeps its blocky pixels. The source uses box UV (and mirror on a few planes), our geometry per-face UV; the face
regions, the mirror swap and the flipped down face follow BedrockModelLoader exactly. Alpha is copied too, so the
cut-out teeth and crest spikes stay cut out.

The colours are the source's own (the Queen of Dragons' olive-brown), not retinted. The eye plates get the source
eye itself: a 3 x 2 pixel eye (slit pupil, orange, one hot highlight) with closed lids to match.

Run it after paint_body.py, on its output:
usage: port_face.py <vhagar.geo.json> <layout.json> <source geo.json> <source texture.png> <in.png> <out.png>
"""
import json
import math
import sys

import numpy as np
from PIL import Image

PAIRS = {'drogon2': 'Head', 'jaw': 'Lowerjaw'}
EYE_SRC = [('Head', 4, 'east', 15, 3), ('Head', 12, 'west', 25, 3)]   # source face + (u, v) of the 3 x 2 eye
LID = np.array([[0x46, 0x3c, 0x2e], [0x1c, 0x14, 0x10]], dtype=float)   # closed eye: lid row over a lash row
SOCKET = np.array([0x2b, 0x20, 0x1c], dtype=float)


def box_rect(cube, face):
    """(u, v, w, h, flip_v) of a face in a box-UV cube, as BedrockModelLoader lays it out."""
    u, v = cube['uv']
    fx, fy, fz = (math.floor(s) for s in cube['size'])
    return {
        'west': (u + fz + fx, v + fz, fz, fy, False),
        'east': (u, v + fz, fz, fy, False),
        'north': (u + fz, v + fz, fx, fy, False),
        'south': (u + fz + fx + fz, v + fz, fx, fy, False),
        'up': (u + fz, v, fx, fz, False),
        'down': (u + fz + fx, v, fx, fz, True),
    }[face]


def source_face(cube, face):
    """Source region and orientation for our (unmirrored, per-face UV) face of a source cube.

    A mirrored source cube draws its west side with the east region and vice versa, and its u runs the other way."""
    mirror = bool(cube.get('mirror'))
    if mirror and face in ('east', 'west'):
        face = 'west' if face == 'east' else 'east'
    u, v, w, h, flip_v = box_rect(cube, face)
    return u, v, w, h, mirror, flip_v


def sample(src, u, v, w, h, flip_u, flip_v, rw, rh):
    fu = (np.arange(rw) + 0.5) / rw
    fv = (np.arange(rh) + 0.5) / rh
    if flip_u:
        fu = 1.0 - fu
    if flip_v:
        fv = 1.0 - fv
    xs = np.clip(np.floor(u + fu * w).astype(int), int(u), int(u + w) - 1)
    ys = np.clip(np.floor(v + fv * h).astype(int), int(v), int(v + h) - 1)
    return src[ys[:, None], xs[None, :]]


def bleed(img, x, y, w, h):
    """Copy a rect's edge texels one texel outwards so filtering never pulls in a neighbour's colour."""
    if x > 0:
        img[y:y + h, x - 1] = img[y:y + h, x]
    if x + w < img.shape[1]:
        img[y:y + h, x + w] = img[y:y + h, x + w - 1]
    if y > 0:
        img[y - 1, max(0, x - 1):x + w + 1] = img[y, max(0, x - 1):x + w + 1]
    if y + h < img.shape[0]:
        img[y + h, max(0, x - 1):x + w + 1] = img[y + h - 1, max(0, x - 1):x + w + 1]


def main():
    geo_path, layout_path, src_geo_path, src_tex_path, in_png, out_png = sys.argv[1:7]
    geo = {b['name']: b for b in json.load(open(geo_path))['minecraft:geometry'][0]['bones']}
    src_geo = {b['name']: b for b in json.load(open(src_geo_path))['minecraft:geometry'][0]['bones']}
    layout = json.load(open(layout_path))['rects']
    src = np.asarray(Image.open(src_tex_path).convert('RGBA')).astype(float)
    img = np.asarray(Image.open(in_png).convert('RGBA')).astype(float).copy()
    src_rgb = src[..., :3]
    src_a = np.where(src[..., 3] >= 128, 255.0, 0.0)
    rect_of = {(r['bone'], r['cube'], r['face']): r['rect'] for r in layout}

    done = 0
    for (bone, ci, face), (x, y, w, h) in rect_of.items():
        if bone not in PAIRS:
            continue
        sc = src_geo[PAIRS[bone]]['cubes'][ci]
        su, sv, sw, sh, flip_u, flip_v = source_face(sc, face)
        if sw <= 0 or sh <= 0:
            continue
        img[y:y + h, x:x + w, :3] = sample(src_rgb, su, sv, sw, sh, flip_u, flip_v, w, h)
        img[y:y + h, x:x + w, 3] = sample(src_a, su, sv, sw, sh, flip_u, flip_v, w, h)
        done += 1

    # the eye plates carry the eye, so the eye painted on the head under them is filled with the socket colour (else it
    # peeks out around the closed lids' edges)
    for src_bone, src_ci, src_face, eu, ev in EYE_SRC:
        x, y, w, h = rect_of[('drogon2', src_ci, src_face)]
        _, _, sw, sh, _, _ = source_face(src_geo[src_bone]['cubes'][src_ci], src_face)
        x0, x1 = x + int(math.floor(eu / sw * w)), x + int(math.ceil((eu + 3) / sw * w))
        y0, y1 = y + int(math.floor(ev / sh * h)), y + int(math.ceil((ev + 2) / sh * h))
        img[y0:y1, x0:x1, :3] = SOCKET

    # eye plates: open = the source eye, closed = lids; their rims are socket-dark
    for bone in ('open_eyes', 'closed_eyes'):
        for k, cube in enumerate(geo[bone]['cubes']):
            src_bone, src_ci, src_face, eu, ev = EYE_SRC[k]
            outer = 'east' if cube['origin'][0] < 0 else 'west'
            for face in ('north', 'south', 'east', 'west', 'up', 'down'):
                key = (bone, k, face)
                if key not in rect_of:
                    continue
                x, y, w, h = rect_of[key]
                if face != outer:
                    img[y:y + h, x:x + w, :3] = SOCKET
                elif bone == 'open_eyes':
                    fu, fv, fw, fh, _, _ = source_face(src_geo[src_bone]['cubes'][src_ci], src_face)
                    img[y:y + h, x:x + w, :3] = sample(src[..., :3], fu + eu, fv + ev, 3, 2, False, False, w, h)
                else:
                    rows = np.minimum((np.arange(h) + 0.5) / h * 2, 1).astype(int)
                    img[y:y + h, x:x + w, :3] = LID[rows][:, None, :]
                img[y:y + h, x:x + w, 3] = 255.0

    for (bone, ci, face), (x, y, w, h) in rect_of.items():
        if bone in PAIRS or bone in ('open_eyes', 'closed_eyes'):
            bleed(img, x, y, w, h)
    Image.fromarray(np.clip(img, 0, 255).astype(np.uint8), 'RGBA').save(out_png)
    print(out_png, 'faces', done)


if __name__ == '__main__':
    main()
