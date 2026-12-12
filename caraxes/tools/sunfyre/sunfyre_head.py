#!/usr/bin/env python3
"""Sunfyre's head: the original model and skin, with new horns, block teeth and a blue eye.

usage: sunfyre_head.py <original.geo.json> <original.png> <out_dir>

Everything else stays exactly as in the original. Only the head changes, in the same Minecraft style as the rest
of the dragon: plain boxes, one texture pixel per model unit, colours from the original texture.

- Horns (after the fan art): the original's short horns lying flat on the head go. Each side gets a long pale
  horn that rises from the back of the skull, up and back over the neck, curving up toward its tip (three
  stepped boxes), a smaller horn under it, and two spikes fanning back from the cheek.
- Teeth: the original flat tooth strips go. Block teeth line the lips instead, the upper ones hanging over
  the lower jaw and the lower ones standing up beside the snout, so they show with the mouth shut.
- Eye: the same two pixels, the grey-teal iris made blue.
"""
import json
import math
import os
import sys

import numpy as np
from PIL import Image

sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'cannibal'))
import cannibal_build as cb  # noqa: E402  (box and texel helpers)

cb.RES = 1
cb.TEX = 1024

# original cubes that go: drogon2 0-12 are the old horns, drogon2 23-26 and jaw 4-7 the flat tooth strips
DROP = {'drogon2': set(range(0, 13)) | {23, 24, 25, 26}, 'jaw': {4, 5, 6, 7}}

# ---------------------------------------------------------------- horns
# a horn: root (x on the left side, y, z), splay out from straight back (deg), and its stepped segments:
# (elevation above level (deg), length, width across, height)
HORNS = [
    # the long horn from the back of the skull, curving up toward the tip
    dict(root=(2.7, 39.3, -73.0), splay=11.0, segs=[(31, 7.0, 2.0, 3.0), (41, 6.0, 1.5, 2.0), (52, 5.0, 1.0, 1.0)]),
    # the smaller horn under it
    dict(root=(3.5, 37.9, -72.0), splay=22.0, segs=[(16, 5.0, 1.5, 2.0), (24, 4.0, 1.0, 1.0)]),
    # two spikes fanning back from the cheek
    dict(root=(3.6, 36.4, -71.0), splay=30.0, segs=[(-2, 4.0, 1.0, 1.0)]),
    dict(root=(3.6, 35.2, -71.0), splay=26.0, segs=[(-20, 3.0, 1.0, 1.0)]),
]
OVERLAP = 0.6       # each segment starts this far back inside the one before (no gaps at the bends)

# ---------------------------------------------------------------- teeth
# (z of the tooth's centre, x of its outer face, length showing, upper?)
LIP_Y = 34.65       # where the upper and lower jaws meet (mouth shut)
TOOTH_W = 0.6
TOOTH_ROOT = 0.3    # how far a tooth reaches into its own jaw
SNOUT_X = 2.25      # half width of the snout and the front of the lower jaw
SKULL_X = 4.0       # half width of the skull and the back of the lower jaw
TEETH = (
    [(-83.7, SNOUT_X, 1.8, True), (-82.2, SNOUT_X, 1.3, True), (-80.7, SNOUT_X, 1.3, True),
     (-79.2, SNOUT_X, 1.2, True), (-76.9, SKULL_X, 1.3, True), (-75.2, SKULL_X, 1.2, True),
     (-73.6, SKULL_X, 1.0, True)]
    + [(-83.0, SNOUT_X, 1.4, False), (-81.5, SNOUT_X, 1.1, False), (-80.0, SNOUT_X, 1.1, False),
       (-78.6, SNOUT_X, 1.0, False), (-76.1, SKULL_X, 1.1, False), (-74.4, SKULL_X, 1.0, False)]
)
TOOTH_OUT = 0.35    # how far a tooth stands out past the side of the other jaw

# ---------------------------------------------------------------- colours
EYE_IRIS_OLD = (122, 167, 166)
EYE_IRIS = (74, 150, 228)
EYE_PUPIL_OLD = (29, 44, 44)
EYE_PUPIL = (22, 30, 52)
TOOTH = np.array((236, 230, 206.0))
TOOTH_DK = np.array((206, 196, 164.0))
CREAM = np.array((238, 228, 190.0))


def horn_boxes(side):
    """The boxes of every horn on one side (+1 left, -1 right), with the horn axis (root, direction) for paint."""
    out = []
    for h in HORNS:
        P = np.array(h['root'], float) * [side, 1, 1]
        s = math.radians(h['splay'])
        total = sum(seg[1] for seg in h['segs'])
        done = 0.0
        for k, (elev, L, w, hgt) in enumerate(h['segs']):
            e = math.radians(elev)
            d = np.array([side * math.sin(s) * math.cos(e), math.sin(e), math.cos(s) * math.cos(e)])
            n, _, d = cb.frame_from(d)
            b = np.cross(n, d)
            if k:
                P = P - d * OVERLAP
            c = P + d * L / 2
            box = cb.obox(c, np.column_stack([b, n, d]), (w, hgt, L),
                          dict(kind='horn', rho=1, p0=P.tolist(), d=d.tolist(), L=L, t0=done / total,
                               t1=(done + L) / total))
            out.append(box)
            P = P + d * L
            done += L
    return out


def tooth_boxes(side):
    """Block teeth on one side: upper ones hang over the lower jaw's side, lower ones stand beside the snout."""
    out = []
    for z, x_out, show, upper in TEETH:
        xc = side * (x_out + TOOTH_OUT - TOOTH_W / 2)
        L = show + TOOTH_ROOT
        if upper:
            y0 = LIP_Y + TOOTH_ROOT - L
            root = LIP_Y + TOOTH_ROOT
        else:
            y0 = LIP_Y - TOOTH_ROOT
            root = y0
        box = {
            'origin': [round(xc - TOOTH_W / 2, 4), round(y0, 4), round(z - TOOTH_W / 2, 4)],
            'size': [TOOTH_W, round(L, 4), TOOTH_W],
            '_paint': dict(kind='tooth', rho=1, root_y=root, L=L),
            '_bone': 'drogon2' if upper else 'jaw',
        }
        out.append(box)
    return out


class Packer:
    """Shelf packer inside free rectangles of the texture."""

    def __init__(self, rects):
        self.rects = list(rects)
        self.i = 0
        self.x = self.y = self.row = 0
        self._start()

    def _start(self):
        x0, y0, _, _ = self.rects[self.i]
        self.x, self.y, self.row = x0, y0, 0

    def take(self, w, h):
        while True:
            x0, y0, x1, y1 = self.rects[self.i]
            if self.x + w > x1:
                self.x, self.y, self.row = x0, self.y + self.row + 1, 0
            if self.y + h <= y1 and self.x + w <= x1:
                p = (self.x, self.y)
                self.x += w + 1
                self.row = max(self.row, h)
                return p
            self.i += 1
            if self.i >= len(self.rects):
                raise RuntimeError('texture full')
            self._start()


def used_mask(geo, alpha):
    """Texture pixels that any cube's face uses or that hold paint."""
    m = alpha > 0
    for b in geo['bones']:
        for c in b.get('cubes', []):
            uv = c.get('uv')
            if isinstance(uv, dict):
                for f in uv.values():
                    x, y = f['uv']
                    w, h = f['uv_size']
                    x0, x1 = sorted((x, x + w))
                    y0, y1 = sorted((y, y + h))
                    m[int(math.floor(y0)):int(math.ceil(y1)) + 1, int(math.floor(x0)):int(math.ceil(x1)) + 1] = True
            elif isinstance(uv, list):
                sx, sy, sz = (math.ceil(v) for v in c['size'])
                x, y = uv
                m[int(y):int(y + sz + sy) + 1, int(x):int(x + 2 * sz + 2 * sx) + 1] = True
    return m


def free_areas(used, cell=16):
    """Free rectangles (x0, y0, x1, y1) of the texture: runs of unused 16 px cells, biggest first."""
    H, W = used.shape
    out = []
    for gy in range(0, H, cell):
        band = used[gy:gy + cell]
        free = [not band[:, gx:gx + cell].any() for gx in range(0, W, cell)]
        gx = 0
        while gx < len(free):
            if free[gx]:
                g0 = gx
                while gx < len(free) and free[gx]:
                    gx += 1
                if gx - g0 >= 3:
                    out.append((g0 * cell + 1, gy + 1, gx * cell - 1, gy + cell - 1))
            else:
                gx += 1
    out.sort(key=lambda r: -(r[2] - r[0]))
    return out


def horn_palette(img):
    """The original horns' pale pixels (the beige of the old horn boxes)."""
    reg = img[675:712, 565:655].reshape(-1, 4).astype(float)
    reg = reg[reg[:, 3] > 0][:, :3]
    r, g, b = reg.T
    keep = (abs(r - g) < 30) & (b > 90) & (b < g) & (r < 245)
    return reg[keep]


def paint_box(img, c, rng, pal):
    p = c['_paint']
    for X, Y, pos, n in cb.box_texels(c, 1024, 1):
        if p['kind'] == 'horn':
            # along the horn: darker, warmer at the root, paler cream at the tip
            t = np.clip((pos - p['p0']) @ np.array(p['d']) / p['L'], 0, 1)
            t = p['t0'] + (p['t1'] - p['t0']) * t
            pick = pal[rng.integers(0, len(pal), len(t))]
            col = pick * (0.92 + 0.1 * t)[:, None]
            col = col + (CREAM - col) * (0.3 + 0.4 * t)[:, None]
        else:
            # a tooth: ivory, a shade darker at the root
            t = np.clip(abs(pos[:, 1] - p['root_y']) / p['L'], 0, 1)
            col = TOOTH_DK + (TOOTH - TOOTH_DK) * np.clip(t * 1.6, 0, 1)[:, None]
            col = col * (1 + rng.normal(0, 0.025, len(t)))[:, None]
        img[Y, X, :3] = np.clip(col, 0, 255).round()
        img[Y, X, 3] = 255


def recolour_eyes(img, geo):
    eye = [b for b in geo['bones'] if b['name'] == 'drogon'][0]['cubes'][0]
    for f in eye['uv'].values():
        x, y = f['uv']
        w, h = f['uv_size']
        x0, x1 = sorted((x, x + w))
        y0, y1 = sorted((y, y + h))
        reg = img[y0:y1, x0:x1]
        for old, new in ((EYE_IRIS_OLD, EYE_IRIS), (EYE_PUPIL_OLD, EYE_PUPIL)):
            m = (reg[..., 3] > 0) & np.all(reg[..., :3] == old, axis=-1)
            reg[m, :3] = new


def main():
    src_geo, src_png, out = sys.argv[1:4]
    os.makedirs(out, exist_ok=True)
    g = json.load(open(src_geo))
    geo = g['minecraft:geometry'][0]
    by = {b['name']: b for b in geo['bones']}
    img = np.asarray(Image.open(src_png).convert('RGBA')).copy()
    pal = horn_palette(img)

    # free texture space: before the old cubes go (their pixels stay, unused)
    used = used_mask(geo, img[..., 3])
    rects = free_areas(used)

    for bone, idx in DROP.items():
        by[bone]['cubes'] = [c for i, c in enumerate(by[bone]['cubes']) if i not in idx]

    new = []
    for side in (1, -1):
        for c in horn_boxes(side):
            c['_bone'] = 'drogon2'
            new.append(c)
        new.extend(tooth_boxes(side))

    cb.assign_face_uvs(new, Packer(rects))
    rng = np.random.default_rng(7)
    for c in new:
        paint_box(img, c, rng, pal)
    recolour_eyes(img, geo)

    for c in new:
        bone = c.pop('_bone')
        c.pop('_paint')
        by[bone]['cubes'].append(c)

    json.dump(g, open(os.path.join(out, 'sunfyre.geo.json'), 'w'), indent=1)
    Image.fromarray(img).save(os.path.join(out, 'sunfyre.png'))
    print(f'removed {sum(len(v) for v in DROP.values())} old cubes, added {len(new)}')


if __name__ == '__main__':
    main()
