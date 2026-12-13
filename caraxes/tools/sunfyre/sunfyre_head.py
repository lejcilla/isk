#!/usr/bin/env python3
"""Sunfyre after the fan art: the original model, recoloured (sunfyre_colours.py), with a smooth, slim head of
one-unit blocks, a crown of curved horns, needle teeth, a pink crest and blinking amber eyes; and, from
sunfyre_body.py, a rounded neck, body and whip of a tail ending in a big pink spade. Blocks are a unit across (a
Minecraft pixel) and textures one pixel per unit, plain colours without extra mottling.

usage: sunfyre_head.py <original.geo.json> <original.png> <original_wing_membrane.png> <out_dir>

The wings keep the original's shape, and so do the legs, only stronger (sunfyre_body.strengthen_legs). Everything
new is in the same Minecraft style as the rest of the dragon: plain boxes and pixel textures. The head is big for
his body: drawn at the size it first had, then made HEAD_SCALE times bigger, still of one-unit blocks.

- Shape (after the fan art's sleek, fishy head): the original's two wide boxes go. The new head is a sculpt of
  one-unit blocks, stepped like any Minecraft model: rounded
  sections, a long snout tapering to a blunt, rounded nose, brow ridges over the eyes, the lower jaw rounded
  under it. Its skin is the original head's, laid over the new shape at one texture pixel per unit (one per
  voxel face), with nostrils on the nose.
- Eyes: blocky, a dark pupil in front of an amber iris, each a one-unit square plate on the side of the head.
  The plates are on bone 'drogon' and 0.95 units tall in the game, so it hides them to blink (and while he
  sleeps), which leaves the skin under them: a shut eye.
- Neck, body and tail: see sunfyre_body.py. The neck is ten units longer, so the head and everything on it
  moves forward by that much (body.stretch_neck).
- Horns (after the fan art: a crown): the original's short horns lying flat on the head go. Each side gets a
  long pale horn rising from the back of the skull, sweeping back, then up, its tip curving in toward the other
  horn's; a smaller crescent outside it; and two spikes fanning back from the cheek. All are chains of a few
  chunky boxes, ringed, cream toward the tips.
- Teeth (after the Cannibal's and Sheepstealer's): the original flat tooth strips go. Curved needles of two or
  three stepped boxes line both lips, standing just outside the other jaw so they show with the mouth shut;
  some lean out crooked. Incisors stand at the front, and an inner row on each jaw fills the open mouth.
- Crest (the pink fin behind the head, after the fan art): the original flat fin on Neck4 goes. Seven gold
  spines rake back from behind the horns, each two stepped boxes, with pink webbing filling the space between
  them in one plane down the middle, its top edge straight from tip to tip.

The texture is packed anew (Packer, assign_uvs): every drawn face of every box gets its own place, first fit
(the spade's underside shares its top's, mirrored).
"""
import functools
import json
import math
import os
import sys

import numpy as np
from PIL import Image

sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'cannibal'))
import cannibal_build as cb  # noqa: E402  (box and texel helpers)
import sunfyre_colours as sc  # noqa: E402  (the fan art's colours)
import sunfyre_body as body  # noqa: E402  (the neck, body and tail)

gr = cb.gr
cb.RES = 1
cb.TEX = 1024

# original cubes that go: drogon2 0-12 and 18-20 are the old horns, drogon2 21-22 and jaw 0 and 3 the old
# skull, snout and jaw (the voxel head replaces them), drogon2 23-26 and jaw 4-7 the flat tooth strips, drogon 0
# the old eye overlay (the eye plates replace it), Neck4 2 the old fin behind the head (the crest replaces it), and
# drogon2 14 and 16 and jaw 1 and 2, slanting plates by the jaw hinge that hung below the slimmer jaw (bits under
# the throat)
DROP = {'drogon2': set(range(0, 13)) | {14, 16, 18, 19, 20, 21, 22, 23, 24, 25, 26}, 'jaw': {0, 1, 2, 3, 4, 5, 6, 7},
        'drogon': {0}, 'Neck4': {2}}

# ---------------------------------------------------------------- the head's shape
# A sculpt of one-unit blocks. Each section across the head is a rounded shape (a superellipse: x^n + y^n <= 1,
# rounder as n falls toward 2), the upper head's standing on the lip line, the jaw's hanging from it. Along the
# head the sizes run through smooth tables, front to back.
G = 1.0             # the voxel: a unit (a Minecraft pixel)
HEAD_RHO = 1        # texture pixels per unit on the head (one per voxel face): Minecraft's own resolution
LIP_Y = 34.65       # where the upper and lower jaws meet (mouth shut)
NECK_FRONT = Z_BACK = -68.94
# The head is drawn below at the size it first had, and everything on it made HEAD_SCALE times bigger about the back
# of the head on the lip line (the neck's front, which matches it): still of one-unit blocks, only more of them.
HEAD_SCALE = 1.3


def hz(z):
    """Where a z on the head (as first drawn) is on the bigger head."""
    return Z_BACK + (z - Z_BACK) * HEAD_SCALE


def hy(y):
    return LIP_Y + (y - LIP_Y) * HEAD_SCALE


def htable(pts, size=True):
    """A table along the head (as first drawn), on the bigger head: its sizes too unless size is False."""
    return cb._table([(hz(z), v * (HEAD_SCALE if size else 1.0)) for z, v in pts])


def hcount(n):
    return int(round(n * HEAD_SCALE))


Z_FRONT = Z_BACK - round(19.5 * HEAD_SCALE / G) * G   # the nose
JAW_FRONT = Z_FRONT + G         # the chin: the nose overhangs it a little
JAW_BACK = hz(-71.94)
# the upper head: height over the lip; half width at the lip; roundness
HEAD_H = htable([(-88.44, 1.4), (-88.0, 2.15), (-87.4, 2.65), (-86.5, 2.95), (-84.5, 3.3), (-82.0, 3.6),
                 (-80.0, 3.85), (-78.0, 4.25), (-76.5, 4.7), (-75.2, 5.0), (-73.5, 5.15), (-71.5, 5.1),
                 (-68.94, 5.05)])
HEAD_W = htable([(-88.44, 1.0), (-88.0, 1.6), (-87.4, 1.95), (-86.5, 2.1), (-84.0, 2.3), (-81.0, 2.55),
                 (-78.5, 2.85), (-76.5, 3.15), (-74.0, 3.4), (-71.5, 3.6), (-68.94, 3.65)])
HEAD_N = htable([(-88.44, 2.4), (-84.0, 2.9), (-76.0, 3.2), (-68.94, 3.4)], size=False)
# the lower jaw: depth under the lip (its half width at the lip is the upper head's); roundness
JAW_H = htable([(-87.94, 1.2), (-87.3, 1.55), (-86.0, 1.7), (-82.0, 1.8), (-77.0, 1.95), (-74.0, 2.05),
                (-71.94, 2.1)])
JAW_N = 2.6
# brow ridges over the eyes: an ellipsoid each side (left centre, radii)
BROW = ((2.45 * HEAD_SCALE, hy(39.0), hz(-75.6)), tuple(r * HEAD_SCALE for r in (1.05, 0.75, 2.4)))
# the eyes: pupil in front, iris behind it, one unit square each, on the side of the head (flattened under them),
# on the voxels' slices and rows
_EYE = Z_FRONT + round((hz(-75.94) - Z_FRONT) / G) * G
EYE_Z = (_EYE - G, _EYE, _EYE + G)
EYE_ROWS = (int((hy(37.15) - LIP_Y) / G),)  # voxel rows over the lip
EYE_H = 0.913                       # the game hides cubes on bone 'drogon' 0.9 - 1.0 tall (times the dragon's
                                    # scale, 1.04) to blink: 0.95 in the middle
NOSTRILS = ((0.75 * HEAD_SCALE, hz(-87.45)), 0.4 * HEAD_SCALE)  # (x, z) of the left one on the nose, radius
THROAT = 13         # drogon2's block under the back of the skull, narrowed to the head
# planes round the jaw hinge that stood just inside or outside the old skull: moved in with the narrower head
INWARD = {k: 0.5 * HEAD_SCALE for k in (('drogon2', 15), ('drogon2', 17), ('jaw', 8), ('jaw', 9))}
# the cheek plates on the jaw (filling the side of the mouth when it opens), lower, further back and further in
# (above), so that opening the mouth does not swing them out of the rounded head: (bone, cube): (height, how
# far back)
CHEEK_PLATES = {('jaw', 8): (4.0 * HEAD_SCALE, 0.5 * HEAD_SCALE), ('jaw', 9): (4.0 * HEAD_SCALE, 0.5 * HEAD_SCALE)}
# the original head, for its skin: its z range maps onto the new head's
OLD_FRONT, OLD_STEP = -84.44, -77.94    # the old snout's front; where it met the skull
OLD_SNOUT, OLD_SKULL = (2.25, 3.5), (4.0, 5.5)     # half width, height over the lip
OLD_JAW_DEPTH = 2.0
SKIN_JITTER = 0.0   # how far (texture pixels) each new texel's sample wanders (none: plain pixels)
SKIN_GREY = 0.31    # old head pixels this grey-olive (saturation under this, red hardly over green) were the
                    # shade where the old horns sat: gold now
NOSTRIL = np.array((70, 44, 28.0))

# ---------------------------------------------------------------- horns
# A crown (after the fan art): a horn is a chain of small boxes from its root (left side), its direction turning
# smoothly through the given ones (out, up, back), tapering from its root's width and height to its tip's. The
# main horn sweeps back, rises, and curves its tip in toward the other's; a smaller crescent stands outside it;
# two spikes fan back from the cheek.
HORNS_AS_DRAWN = [
    dict(root=(2.2, 39.0, -72.5), length=14.5, n=6, w=(2.2, 0.9), h=(2.3, 0.9),
         dirs=[(0.45, 0.6, 0.85), (0.32, 0.85, 0.6), (0.15, 1.0, 0.35), (0.0, 1.0, 0.12), (-0.2, 1.0, -0.05),
               (-0.42, 0.9, -0.15)]),
    dict(root=(3.0, 37.8, -72.0), length=7.8, n=4, w=(1.6, 0.8), h=(1.7, 0.8),
         dirs=[(0.7, 0.35, 0.7), (0.5, 0.7, 0.55), (0.25, 1.0, 0.3), (0.0, 1.0, 0.0)]),
    dict(root=(3.0, 36.2, -71.0), length=4.6, n=2, w=(1.1, 0.8), h=(1.1, 0.8),
         dirs=[(0.55, 0.0, 0.85), (0.5, 0.3, 0.8)]),
    dict(root=(3.0, 35.1, -71.0), length=3.8, n=2, w=(1.0, 0.8), h=(1.0, 0.8),
         dirs=[(0.5, -0.3, 0.85), (0.45, -0.1, 0.9)]),
]
HORNS = [dict(h, root=(h['root'][0] * HEAD_SCALE, hy(h['root'][1]), hz(h['root'][2])), length=h['length'] * HEAD_SCALE,
              w=tuple(v * HEAD_SCALE for v in h['w']), h=tuple(v * HEAD_SCALE for v in h['h']))
         for h in HORNS_AS_DRAWN]
OVERLAP = 0.3       # each segment starts this far back inside the one before (no gaps at the bends)
HORN_RHO = 1
HORN_RING = 3.0     # a darker ring round the horn every this many units

# ---------------------------------------------------------------- teeth
# Teeth after the Cannibal's and Sheepstealer's: curved needles of two or three stepped boxes, each narrower than the
# one before, curving back toward the throat. The outer rows stand just outside the other jaw's side, so they show
# with the mouth shut: the upper ones hang over the lower jaw, the lower ones stand beside the snout, interleaved.
# Some lean out crooked at their own angles. Small incisors stand at the front of the snout and the chin, and an
# inner row on each jaw fills the open mouth.
TOOTH_OUT = 0.3     # how far a tooth's outer face stands out past the side of the other jaw
TOOTH_ROOT = 0.35   # how deep in its own jaw a tooth's root starts
STEP_CLEAR = 0.3    # no outer tooth closer than this to a step in the lip's width
CANINE_Z = hz(-76.5)    # the first upper tooth behind this is a canine
N_TEETH = hcount(17)    # the upper outer row, each side
# crooked teeth (not mirrored): (side, row 0 upper / 1 lower, index):
# (lean out (deg), rake toward the throat (+) or the nose (-) (deg), length factor, tip curl (deg))
CROOKED = {(side, row, hcount(i)): v for (side, row, i), v in {
    (1, 0, 2): (24, -12, 1.2, 12), (1, 0, 6): (30, 8, 1.1, 14), (1, 0, 10): (22, -6, 1.25, 16),
    (1, 0, 14): (28, 12, 1.1, 10), (1, 1, 3): (26, -10, 1.2, 12), (1, 1, 9): (32, 6, 1.15, 14),
    (-1, 0, 3): (26, 10, 1.15, 14), (-1, 0, 7): (21, -8, 1.25, 12), (-1, 0, 12): (30, 4, 1.1, 16),
    (-1, 1, 1): (24, -14, 1.1, 10), (-1, 1, 6): (29, 10, 1.2, 12), (-1, 1, 11): (25, -4, 1.15, 14),
}.items()}
CROOKED_ROOT = 0.5
# inner rows: (bone, inset from the lip's side, z from, z to, count, length from, length to)
TEETH_IN = [(bone, inset * HEAD_SCALE, hz(za), hz(zb), hcount(n), la * HEAD_SCALE, lb * HEAD_SCALE)
            for bone, inset, za, zb, n, la, lb in (('drogon2', 0.6, -87.6, -72.9, 14, 0.9, 0.75),
                                                   ('jaw', 0.6, -87.2, -73.2, 11, 0.85, 0.65))]
# incisors at the front: (x, length showing, upper?)
TEETH_FRONT = [(x * HEAD_SCALE, L * HEAD_SCALE, up) for x, L, up in (
    (0.5, 1.05, True), (-0.5, 1.0, True), (1.25, 1.2, True), (-1.25, 1.25, True),
    (0.0, 0.9, False), (0.8, 0.85, False), (-0.8, 0.95, False))]

# ---------------------------------------------------------------- the crest
# The pink crest behind the head (the original fin on Neck4 goes): gold spines raked back, each two stepped
# boxes, with pink webbing filling the space between them in one plane down the middle, its top edge straight
# from tip to tip. (z of the root, length, rake back from upright (deg)), front to back.
CREST = [(z, L * HEAD_SCALE, rake) for z, L, rake in (
    (-70.2, 8.5, 38), (-66.8, 11.0, 41), (-63.4, 10.8, 44), (-60.0, 9.6, 46), (-56.6, 8.0, 48), (-53.2, 6.2, 50),
    (-49.8, 4.2, 52))]     # spines as long as the head is big
CREST_SAG = 0.0             # how deep the edge scallops between two spine tips (times the shorter spine): none
CREST_TIP = -0.3            # how far a spine's tip stands out of the webbing (under 0: the webbing covers it)
SPINE_W = (1.0, 0.8)        # the spines' two boxes: thickness
SPINE_SPLIT = 0.6           # the first box's share of the length
CREST_RHO = 1               # the webbing's texture pixels per model unit

# ---------------------------------------------------------------- colours
EYE_IRIS = (238, 150, 22)     # amber
EYE_PUPIL = (46, 22, 8)
TOOTH_RAMP = [(0.0, (206, 192, 152)), (0.45, (234, 228, 204)), (1.0, (252, 250, 242))]
# the crest: gold spines, the webbing peach gold at its root and rose pink above (sunfyre_colours)
SPINE_RAMP = sc.SPINE
WEB_RAMP = [(0.0, (240, 184, 114)), (0.22, (238, 162, 128)), (0.5, (232, 144, 130)), (0.78, (228, 134, 128)),
            (1.0, (220, 120, 118))]


FACE_AXES = {'north': (0, 1), 'south': (0, 1), 'east': (2, 1), 'west': (2, 1), 'up': (0, 2), 'down': (0, 2)}


def sub_uv(f, m, mv, off=None, anchor=(0.5, 0.5)):
    """Part of face f's pixels, m by mv of them (no more than it has): at pixel offset off along the face, or
    placed by anchor (0 at the face's start, 1 at its end). Keeps the face's orientation."""
    (x, y), (w, h) = f['uv'], f['uv_size']
    n, nv = int(round(abs(w))), int(round(abs(h)))
    m, mv = max(1, min(n, m)), max(1, min(nv, mv))
    a, b = off if off is not None else (round((n - m) * anchor[0]), round((nv - mv) * anchor[1]))
    su, sv = (1 if w >= 0 else -1), (1 if h >= 0 else -1)
    return {'uv': [x + su * a, y + sv * b], 'uv_size': [su * m, sv * mv]}


def reskin(src, size, keep=None, anchor=(0.5, 0.5)):
    """Face UVs for a box of this size, cut from cube src's faces: one pixel per unit."""
    out = {}
    for k, f in src['uv'].items():
        i, j = FACE_AXES[k]
        out[k] = sub_uv(f, int(round(size[i])), int(round(size[j])), keep[k] if keep else None, anchor)
    return out


def block(src, x0, x1, y0, y1, z0, z1, anchor=(0.5, 0.5)):
    size = [x1 - x0, y1 - y0, z1 - z0]
    return {'origin': [round(x0, 4), round(y0, 4), round(z0, 4)], 'size': [round(v, 4) for v in size],
            'uv': reskin(src, size, anchor=anchor)}


def needle(bone, root, d0, d1, L, W, th):
    nseg = 3 if L > 1.4 else 2
    out = []
    for bn, box in cb.tooth_boxes(bone, root, d0, d1, L, W, th, nseg=nseg):
        box['_paint']['rho'] = 1
        box['_bone'] = bn
        out.append(box)
    return out


def crest_spines():
    """(root, direction, length, tip) of each spine, front to back."""
    out = []
    for z, L, rake in CREST:
        r = math.radians(rake)
        d = np.array([0.0, math.cos(r), math.sin(r)])
        root = np.array([0.0, crest_base(z), z])
        out.append((root, d, L, root + d * L))
    return out


def crest_boxes():
    """The spines (two stepped boxes each) and the webbing plane, all on Neck4."""
    out = []
    spines = crest_spines()
    for k, (root, d, L, tip) in enumerate(spines):
        L1 = SPINE_SPLIT * L + 0.5
        L2 = L - L1 + 0.5 + 0.3
        r2 = math.radians(CREST[k][2] + 7)
        d2 = np.array([0.0, math.cos(r2), math.sin(r2)])
        p = root - d * 0.5
        for (dd, ln, w, t0, t1) in ((d, L1, SPINE_W[0], 0.0, SPINE_SPLIT), (d2, L2, SPINE_W[1], SPINE_SPLIT, 1.0)):
            n, _, dd = cb.frame_from(dd, up=(1, 0, 0))
            b = np.cross(n, dd)
            box = cb.obox(p + dd * ln / 2, np.column_stack([b, n, dd]), (w, w, ln),
                          dict(kind='spine', rho=1, p0=p.tolist(), d=dd.tolist(), L=ln, t0=t0, t1=t1))
            box['_bone'] = 'Neck4'
            out.append(box)
            p = p + dd * (ln - 0.3)
    z0 = spines[0][0][2] - 0.3
    z1 = max(s[3][2] for s in spines) + 0.3
    y0 = min(crest_base(s[0][2]) for s in spines) - 0.1
    y1 = max(s[3][1] for s in spines)
    out.append({'origin': [0.0, round(y0, 4), round(z0, 4)], 'size': [0.0, round(y1 - y0, 4), round(z1 - z0, 4)],
                '_paint': dict(kind='web', rho=CREST_RHO), '_bone': 'Neck4'})
    return out


def web_texels(pos, rng):
    """Colour and coverage of the crest's webbing at points pos (k, 3)."""
    spines = crest_spines()
    y, z = pos[:, 1], pos[:, 2]
    tips = np.array([s[3] for s in spines])
    # the top edge: through each spine tip (a scallop between two tips if CREST_SAG)
    edge = np.full(len(z), -1e9)
    for i in range(len(spines) - 1):
        za, ya = tips[i][2], tips[i][1]
        zb, yb = tips[i + 1][2], tips[i + 1][1]
        s = (z - za) / (zb - za)
        m = (s >= 0) & (s <= 1)
        sag = CREST_SAG * min(spines[i][2], spines[i + 1][2])
        edge[m] = (ya + (yb - ya) * s[m]) - CREST_TIP - sag * np.sin(np.pi * s[m])
    edge[z < tips[0][2]] = tips[0][1] - CREST_TIP
    # between the first and the last spine (each running from its root up to its tip)
    def along(sp, y):
        root, d = sp[0], sp[1]
        return root[2] + (y - root[1]) * d[2] / d[1]
    front = along(spines[0], y)
    back = along(spines[-1], y)
    base = np.array([crest_base(v) for v in z]) - 0.3
    # a pixel is webbing when any of it is inside (no notches at the edge or along the spines)
    h = 0.45 / CREST_RHO
    inside = (z >= front - h) & (z <= back + h) & (y <= edge + h) & (y >= base - h)
    v = np.clip((y - base) / np.maximum(edge - base, 0.5), 0, 1)
    col = cb.ramp(WEB_RAMP, v)
    return col, inside


class Packer:
    """Shelf packer inside free rectangles of the texture: each rectangle keeps its own shelves, and a face goes in
    the first rectangle with room for it (pack the tallest faces first)."""

    def __init__(self, rects):
        self.rects = [list(r) for r in rects]
        # per rectangle: open shelves [y, height, next x]; next free y
        self.shelves = [[] for _ in rects]
        self.top = [r[1] for r in rects]

    def take(self, w, h, gap=1):
        for i, (x0, y0, x1, y1) in enumerate(self.rects):
            if w > x1 - x0 or h > y1 - y0:
                continue
            for sh in self.shelves[i]:
                if h <= sh[1] and sh[2] + w <= x1:
                    p = (sh[2], sh[0])
                    sh[2] += w + gap
                    return p
            if self.top[i] + h <= y1:
                sh = [self.top[i], h, x0 + w + gap]
                self.shelves[i].append(sh)
                self.top[i] += h + gap
                return (x0, sh[0])
        raise RuntimeError('texture full')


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
    """Free rectangles (x0, y0, x1, y1) of the texture: runs of unused 16 px cells, the same runs in consecutive
    bands merged into one taller rectangle; biggest first."""
    H, W = used.shape
    runs = []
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
                    runs.append([g0 * cell + 1, gy + 1, gx * cell - 1, gy + cell - 1])
            else:
                gx += 1
    merged = []
    for r in runs:
        for m in merged:
            if m[0] == r[0] and m[2] == r[2] and m[3] + 2 == r[1]:
                m[3] = r[3]
                break
        else:
            merged.append(r)
    merged.sort(key=lambda r: -(r[2] - r[0]) * (r[3] - r[1]))
    return [tuple(r) for r in merged]


# ======================================================================== the head's voxels

@functools.lru_cache(maxsize=None)
def grid():
    """The left half of the head in voxels: (upper, jaw), boolean arrays [slice k (front to back), row j (out from
    the lip: up for the upper head, down for the jaw), column i (out from the middle)]."""
    nk = int(round((Z_BACK - Z_FRONT) / G))
    zc = Z_FRONT + (np.arange(nk) + 0.5) * G
    yc = (np.arange(12) + 0.5) * G
    xc = (np.arange(10) + 0.5) * G
    up = np.zeros((nk, len(yc), len(xc)), bool)
    jaw = np.zeros((nk, 6, len(xc)), bool)
    (bx, by, bz), (rx, ry, rz) = BROW
    for k, z in enumerate(zc):
        H, W, n = HEAD_H(z), HEAD_W(z), HEAD_N(z)
        w = W * np.clip(1 - np.clip(yc / H, 0, 1) ** n, 0, None) ** (1 / n)
        w[yc >= H] = -1
        up[k] = xc[None, :] <= w[:, None]
        q = ((xc[None, :] - bx) / rx) ** 2 + ((LIP_Y + yc[:, None] - by) / ry) ** 2 + ((z - bz) / rz) ** 2
        up[k] |= q <= 1
        if JAW_FRONT < z < JAW_BACK:
            Hj = JAW_H(z)
            yj = yc[:jaw.shape[1]]
            w = W * np.clip(1 - np.clip(yj / Hj, 0, 1) ** JAW_N, 0, None) ** (1 / JAW_N)
            w[yj >= Hj] = -1
            jaw[k] = xc[None, :] <= w[:, None]
            jaw[k, 0] = up[k, 0]            # the lips meet: the same width
    # flat under the eye, for its plates
    for j in EYE_ROWS:
        ks = eye_slices()
        wmax = max(int(up[k, j].sum()) for k in ks)
        for k in ks:
            up[k, j, :wmax] = True
    up.setflags(write=False)
    jaw.setflags(write=False)
    return up, jaw


def eye_slices():
    return [k for k in range(int(round((Z_BACK - Z_FRONT) / G)))
            if EYE_Z[0] < Z_FRONT + (k + 0.5) * G < EYE_Z[2]]


def slice_of(z):
    return int(np.clip(math.floor((z - Z_FRONT) / G), 0, int(round((Z_BACK - Z_FRONT) / G)) - 1))


def lip_half(z, span=0.0):
    """Half width of the lips (where the jaws meet) at z: the narrowest over z +- span."""
    up, _ = grid()
    ks = range(slice_of(z - span), slice_of(z + span) + 1)
    return min(int(up[k, 0].sum()) for k in ks) * G


def lip_steps():
    """z of every step in the lips' width."""
    up, _ = grid()
    w = up[:, 0].sum(1)
    return [Z_FRONT + k * G for k in range(1, len(w)) if w[k] != w[k - 1]]


def head_top(z):
    """Top of the head down its middle at z."""
    up, _ = grid()
    return LIP_Y + int(up[slice_of(z), :, 0].sum()) * G


def greedy(vox):
    """Boxes covering the voxels, (k0, k1, j0, j1, i0, i1) half open: grown across first, then along, then out."""
    v = np.array(vox)
    nk, nj, ni = v.shape
    out = []
    for j in range(nj):
        for k in range(nk):
            for i in range(ni):
                if not v[k, j, i]:
                    continue
                i1 = i
                while i1 < ni and v[k, j, i1]:
                    i1 += 1
                k1 = k + 1
                while k1 < nk and v[k1, j, i:i1].all():
                    k1 += 1
                j1 = j + 1
                while j1 < nj and v[k:k1, j1, i:i1].all():
                    j1 += 1
                v[k:k1, j:j1, i:i1] = False
                out.append((k, k1, j, j1, i, i1))
    return out


def plain_box(x0, x1, y0, y1, z0, z1, paint):
    return {'origin': [round(x0, 4), round(y0, 4), round(z0, 4)],
            'size': [round(x1 - x0, 4), round(y1 - y0, 4), round(z1 - z0, 4)], '_paint': paint}


def head_boxes():
    """The voxel head's boxes, (bone, cube): a box against the middle spans both sides, the rest are mirrored."""
    up, jaw = grid()
    out = []
    for vox, bone, part, sgn in ((up, 'drogon2', 'upper', 1), (jaw, 'jaw', 'jaw', -1)):
        for k0, k1, j0, j1, i0, i1 in greedy(vox):
            z0, z1 = Z_FRONT + k0 * G, Z_FRONT + k1 * G
            ya, yb = LIP_Y + sgn * j0 * G, LIP_Y + sgn * j1 * G
            y0, y1 = min(ya, yb), max(ya, yb)
            paint = dict(kind='head', part=part, rho=HEAD_RHO)
            if i0 == 0:
                out.append((bone, plain_box(-i1 * G, i1 * G, y0, y1, z0, z1, paint)))
            else:
                out.append((bone, plain_box(i0 * G, i1 * G, y0, y1, z0, z1, paint)))
                out.append((bone, plain_box(-i1 * G, -i0 * G, y0, y1, z0, z1, dict(paint))))
    return out


def eye_boxes():
    """The eye plates on bone 'drogon', each side: the pupil in front, the iris behind it."""
    up, _ = grid()
    x = max(int(up[k, j].sum()) for k in eye_slices() for j in EYE_ROWS) * G
    y0 = LIP_Y + EYE_ROWS[0] * G + (1.0 - EYE_H) / 2
    out = []
    for side in (1, -1):
        for (z0, z1), col in (((EYE_Z[0], EYE_Z[1]), EYE_PUPIL), ((EYE_Z[1], EYE_Z[2]), EYE_IRIS)):
            xa, xb = sorted((side * (x - 0.02), side * (x + 0.08)))
            c = plain_box(xa, xb, y0, y0 + EYE_H, z0, z1, dict(kind='eye', col=col, rho=HEAD_RHO))
            c['_bone'] = 'drogon'
            out.append(c)
    return out


def scale_head(geo, by):
    """The original's pieces on the head (all of drogon2's bones below it: the throat, the planes round the jaw
    hinge, the cheek plates, the tongue) and those bones' pivots (the jaw's hinge, the eyes'), HEAD_SCALE times
    as big about the back of the head, as the new head is. A box laid out on the texture by its size (the tongue)
    keeps its size, moving with its middle. Call before reshape_head."""
    a = np.array([0.0, LIP_Y, Z_BACK])

    def at(p):
        return [round(float(v), 5) for v in a + (np.array(p, float) - a) * HEAD_SCALE]

    for n in body.descendants(geo, 'drogon2'):
        b = by[n]
        if n != 'drogon2':
            b['pivot'] = at(b['pivot'])
        for c in b.get('cubes', []):
            o, sz = np.array(c['origin'], float), np.array(c['size'], float)
            if isinstance(c.get('uv'), list):
                c['origin'] = [round(float(v), 5) for v in np.array(at(o + sz / 2)) - sz / 2]
            else:
                c['origin'] = at(o)
                c['size'] = [round(float(v) * HEAD_SCALE, 5) for v in sz]
            if c.get('pivot'):
                c['pivot'] = at(c['pivot'])


def reshape_head(by):
    """Narrows what stays round the old head to the new one. Works on the original cube indices: call before the
    old cubes go."""
    d2 = by['drogon2']['cubes']
    t = d2[THROAT]
    half = lip_half(JAW_BACK + 0.5, 0.5)
    t.update(block(t, -half, half, t['origin'][1], t['origin'][1] + t['size'][1], t['origin'][2],
                   t['origin'][2] + t['size'][2]))
    for (bone, k), d in INWARD.items():
        c = by[bone]['cubes'][k]
        s = -1 if c['origin'][0] + c['size'][0] / 2 > 0 else 1
        c['origin'][0] = round(c['origin'][0] + s * d, 5)
        c['pivot'][0] = round(c['pivot'][0] + s * d, 5)
    for (bone, k), (h, dz) in CHEEK_PLATES.items():
        c = by[bone]['cubes'][k]
        c['size'][1] = h
        c['origin'][2] = round(c['origin'][2] + dz, 5)
        c['pivot'][2] = round(c['pivot'][2] + dz, 5)


# ======================================================================== the head's skin

class OldSkin:
    """The original head's faces, to lay its skin over the new head."""

    def __init__(self, img, d2, jaw):
        self.img = img[..., :3].astype(float)
        self.faces = {}
        for name, c in (('snout', d2[21]), ('skull', d2[22]), ('chin', jaw[3]), ('jaw', jaw[0])):
            for f, uv in c['uv'].items():
                (P, UV), = gr.cube_quads(dict(c, uv={f: uv}), 1024, 1024)
                self.faces[name, f] = (P * [-1, 1, 1], UV * 1024)
                # the grey shade where the old horns sat: the face's own gold instead
                UV = UV * 1024
                (x0, y0), (x1, y1) = np.floor(UV.min(0)).astype(int), np.ceil(UV.max(0)).astype(int)
                reg = self.img[y0:y1, x0:x1]
                sat = (reg.max(-1) - reg.min(-1)) / np.maximum(reg.max(-1), 1)
                grey = (sat < SKIN_GREY) & (reg[..., 0] - reg[..., 1] < 16)
                if grey.any() and (~grey).any():
                    gold = reg[~grey]
                    pick = np.random.default_rng(x0 * 1031 + y0).integers(0, len(gold), grey.sum())
                    reg[grey] = gold[pick]

    def side_face(self, name, sign):
        for f in ('east', 'west'):
            P, _ = self.faces[name, f]
            if P[0, 0] * sign > 0:
                return f

    def sample(self, name, face, pts, rng):
        """Colours of face `face` of old cube `name` at points pts (k, 3) on its plane (model space)."""
        P, UV = self.faces[name, face]
        e1, e3 = P[1] - P[0], P[3] - P[0]
        s = np.clip((pts - P[0]) @ e1 / (e1 @ e1), 0, 1)
        t = np.clip((pts - P[0]) @ e3 / (e3 @ e3), 0, 1)
        uv = UV[0] + s[:, None] * (UV[1] - UV[0]) + t[:, None] * (UV[3] - UV[0])
        uv = uv + rng.uniform(-SKIN_JITTER, SKIN_JITTER, uv.shape)
        lo, hi = UV.min(0) + 0.5, UV.max(0) - 0.5
        uv = np.clip(uv, lo, np.maximum(hi, lo)) - 0.5
        x0 = np.floor(uv[:, 0]).astype(int)
        y0 = np.floor(uv[:, 1]).astype(int)
        fx, fy = (uv[:, 0] - x0)[:, None], (uv[:, 1] - y0)[:, None]
        x1 = np.minimum(x0 + 1, int(round(UV[:, 0].max())) - 1)
        y1 = np.minimum(y0 + 1, int(round(UV[:, 1].max())) - 1)
        im = self.img
        return ((1 - fx) * (1 - fy) * im[y0, x0] + fx * (1 - fy) * im[y0, x1] + (1 - fx) * fy * im[y1, x0]
                + fx * fy * im[y1, x1])


def old_z(z):
    return Z_BACK + (z - Z_BACK) * (Z_BACK - OLD_FRONT) / (Z_BACK - Z_FRONT)


def head_texels(skin, pos, nrm, part, rng):
    """The colour of the voxel head's skin at points pos (k, 3) with face normals nrm."""
    x, y, z = pos.T
    zo = old_z(z)
    front = zo < OLD_STEP
    W = np.array([HEAD_W(v) for v in z])
    col = np.zeros((len(z), 3))
    if part == 'upper':
        H = np.array([HEAD_H(v) for v in z])
        dy = y - LIP_Y
        mouth = (nrm[:, 1] < -0.5) & (dy < 0.01)
        tip = (nrm[:, 2] < -0.5) & (z < Z_FRONT + 0.75)
    else:
        H = np.array([JAW_H(np.clip(v, JAW_FRONT, JAW_BACK)) for v in z])
        dy = LIP_Y - y
        mouth = (nrm[:, 1] > 0.5) & (dy < 0.01)
        tip = (nrm[:, 2] < -0.5) & (z < JAW_FRONT + 0.75)
    ang = np.degrees(np.arctan2(dy / H, np.abs(x) / W))
    top = (ang > (50 if part == 'upper' else 55)) & ~mouth & ~tip
    if part == 'upper':
        # the brows wear the side's skin
        (bx, by, bz), (rx, ry, rz) = BROW
        top &= ((np.abs(x) - bx) / (rx + 0.3)) ** 2 + ((y - by) / (ry + 0.3)) ** 2 + ((z - bz) / (rz + 0.3)) ** 2 > 1
    side = ~mouth & ~tip & ~top
    names = ('snout', 'skull') if part == 'upper' else ('chin', 'jaw')
    for name, m_old in ((names[0], front), (names[1], ~front)):
        ow, oh = (OLD_SNOUT if name in ('snout', 'chin') else OLD_SKULL)
        if part == 'jaw':
            oh = OLD_JAW_DEPTH
        s = -1 if part == 'jaw' else 1
        # mouth: the old palate (upper) or mouth floor (jaw)
        m = m_old & mouth
        if m.any():
            p = np.column_stack([x[m] * ow / W[m], np.full(m.sum(), LIP_Y), zo[m]])
            col[m] = skin.sample(name, 'down' if part == 'upper' else 'up', p, rng)
        m = m_old & top
        if m.any():
            p = np.column_stack([x[m] * ow / W[m], np.full(m.sum(), LIP_Y + s * oh), zo[m]])
            col[m] = skin.sample(name, 'up' if part == 'upper' else 'down', p, rng)
        for sign in (1, -1):
            m = m_old & side & (np.sign(x) == sign)
            if m.any():
                p = np.column_stack([np.full(m.sum(), sign * ow), LIP_Y + s * np.clip(dy[m] / H[m], 0, 1) * oh,
                                     zo[m]])
                col[m] = skin.sample(name, skin.side_face(name, sign), p, rng)
    m = tip
    if m.any():
        name = names[0]
        ow, oh = OLD_SNOUT if part == 'upper' else (OLD_SNOUT[0], OLD_JAW_DEPTH)
        s = -1 if part == 'jaw' else 1
        p = np.column_stack([x[m] * ow / W[m], LIP_Y + s * np.clip(dy[m] / H[m], 0, 1) * oh, zo[m]])
        col[m] = skin.sample(name, 'north', p, rng)
    if part == 'upper':
        (nx, nz), r = NOSTRILS
        near = (np.hypot(np.abs(x) - nx, z - nz) < r) & (nrm[:, 1] > 0.5)
        col[near] = col[near] * 0.35 + NOSTRIL * 0.65
    return col


# ======================================================================== horns

def horn_dir(h, u):
    """A horn's direction at u (0 root, 1 tip): through its given directions in turn."""
    D = np.array([np.array(d, float) / np.linalg.norm(d) for d in h['dirs']])
    f = u * (len(D) - 1)
    i = min(int(f), len(D) - 2)
    d = D[i] + (D[i + 1] - D[i]) * (f - i)
    return d / np.linalg.norm(d)


def horn_boxes(side):
    """The boxes of every horn on one side (+1 left, -1 right), with the horn axis (root, direction) for paint."""
    out = []
    for h in HORNS:
        P = np.array(h['root'], float) * [side, 1, 1]
        n_seg, total = h['n'], h['length']
        L = total / n_seg
        for k in range(n_seg):
            u = (k + 0.5) / n_seg
            d = horn_dir(h, u) * [side, 1, 1]
            n, _, d = cb.frame_from(d)
            b = np.cross(n, d)
            if k:
                P = P - d * OVERLAP
            Lk = L + (OVERLAP if k else 0.0)
            w = h['w'][0] + (h['w'][1] - h['w'][0]) * k / (n_seg - 1)
            hgt = h['h'][0] + (h['h'][1] - h['h'][0]) * k / (n_seg - 1)
            c = P + d * Lk / 2
            box = cb.obox(c, np.column_stack([b, n, d]), (w, hgt, Lk),
                          dict(kind='horn', rho=HORN_RHO, p0=P.tolist(), d=d.tolist(), L=Lk, t0=k / n_seg,
                               t1=(k + 1) / n_seg, total=total))
            box['_bone'] = 'drogon2'
            out.append(box)
            P = P + d * Lk
    return out


# ======================================================================== teeth

def jaw_x(z, w=0.5):
    """Half width of the lips under a tooth w wide at z."""
    return lip_half(z, w / 2)


def clear_of_steps(z):
    steps = lip_steps()
    if all(abs(z - s) >= STEP_CLEAR for s in steps):
        return z
    for d in np.arange(0.05, 0.55, 0.05):
        for c in (z - d, z + d):
            if all(abs(c - s) >= STEP_CLEAR for s in steps):
                return float(c)
    return z


def tooth_rows():
    """The outer rows, (z, length showing) front to back. The upper teeth: a fang at the front, then long and short
    in turn, shorter toward the back, a canine behind the muzzle. The lower teeth stand between them."""
    n, z0, z1 = N_TEETH, Z_FRONT + 0.55, hz(-72.2)
    up = []
    for i in range(n):
        f = i / (n - 1)
        z = clear_of_steps(z0 + (z1 - z0) * f)
        L = (2.0 if i == 0 else (1.55 if i % 2 == 0 else 1.05) * (1 - 0.25 * f)) * HEAD_SCALE
        up.append([round(z, 2), round(L, 2)])
    behind = [t for t in up if t[0] > CANINE_Z]
    behind[0][1] = max(behind[0][1], 1.6 * HEAD_SCALE)
    low = []
    steps = lip_steps()
    for a, b in zip(up, up[1:]):
        z = (a[0] + b[0]) / 2
        if min(abs(z - st) for st in steps) < STEP_CLEAR or z < JAW_FRONT + 0.4 or z > JAW_BACK - 0.5:
            continue
        k = len(low)
        f = (z - z0) / (z1 - z0)
        L = (1.6 if k == 0 else (1.3 if k % 2 == 0 else 0.95) * (1 - 0.25 * f)) * HEAD_SCALE
        low.append((round(z, 2), round(L, 2)))
    return [tuple(t) for t in up], low


def front_of(x, upper):
    """z of the front of the lips where they are wider than x (an incisor's place)."""
    up, jaw = grid()
    vox = up if upper else jaw
    for k in range(vox.shape[0]):
        if vox[k, 0].sum() * G >= abs(x) + 0.25:
            return Z_FRONT + k * G
    return Z_FRONT


def teeth(side):
    """Every tooth of one side (+1 left, -1 right); the incisors when side is 0."""
    out = []
    if side == 0:
        for x, L, upper in TEETH_FRONT:
            sgn, bone = (-1, 'drogon2') if upper else (1, 'jaw')
            root = (x, LIP_Y - sgn * TOOTH_ROOT, front_of(x, upper) + 0.1)
            out += needle(bone, root, (0.0, sgn, -0.3), (0.0, sgn, 0.05), L + TOOTH_ROOT, 0.38, 0.38)
        return out
    teeth_up, teeth_low = tooth_rows()
    for row, (teeth_row, sgn, bone) in enumerate(((teeth_up, -1, 'drogon2'), (teeth_low, 1, 'jaw'))):
        for i, (z, L) in enumerate(teeth_row):
            W = 0.34 + 0.1 * L
            th = max(0.3, 0.85 * W)
            x = side * (jaw_x(z, W) + TOOTH_OUT - th / 2)
            bent = CROOKED.get((side, row, i))
            if bent is None:
                out += needle(bone, (x, LIP_Y - sgn * TOOTH_ROOT, z), (-side * 0.04, sgn, 0.0),
                              (-side * 0.08, sgn, 0.32), L + TOOTH_ROOT, W, th)
                continue
            lean, rake, grow, curl = (math.radians(v) if k != 2 else v for k, v in enumerate(bent))
            d0 = np.array([side * math.sin(lean) * math.cos(rake), sgn * math.cos(lean) * math.cos(rake),
                           math.sin(rake)])
            d1 = d0 * math.cos(curl) + np.array([side * 0.25, 0.0, 1.0]) / math.hypot(0.25, 1.0) * math.sin(curl)
            out += needle(bone, (x, LIP_Y - sgn * CROOKED_ROOT, z), d0, d1, L * grow + CROOKED_ROOT,
                          W * 1.25, th * 1.2)
    for bone, inset, za, zb, n, La, Lb in TEETH_IN:
        sgn = -1 if bone == 'drogon2' else 1
        for k in range(n):
            f = k / (n - 1)
            z = za + (zb - za) * f
            L = La + (Lb - La) * f
            W = 0.3 + 0.08 * L
            x = side * (jaw_x(z, W) - inset)
            out += needle(bone, (x, LIP_Y - sgn * 0.25, z), (-side * 0.12, sgn, 0.15), (-side * 0.2, sgn, 0.45),
                          L + 0.25, W, max(0.26, 0.85 * W))
    return out


# ======================================================================== the crest

def crest_base(z):
    # behind the head, on the new neck (which is in the stretched model's places: the crest moves with the head)
    return (head_top(z) if z < NECK_FRONT else body.top(z - body.DELTA)) - 0.45


# ======================================================================== the wings

# The original's second rod on each wing's last finger (wing10 cube 0) points back from the wrist past the
# membrane's trailing edge, a stick out of the wing. The membrane follows the finger's longest rod (cube 1), and the
# wings' fold takes its angle from this one, so it stays, with no faces: drawn nowhere.
WING_RODS = (('leftwing10', 0), ('rightwing10', 0))


def hide_wing_rods(by):
    for bone, k in WING_RODS:
        c = by[bone]['cubes'][k]
        assert max(c['size']) < max(max(o['size']) for o in by[bone]['cubes']), 'not the longest rod'
        c['uv'] = {}


# ======================================================================== painting

def paint_box(img, c, rng, skin, hide):
    p = c['_paint']
    for X, Y, pos, n in cb.box_texels(c, 1024, 1):
        if p['kind'] == 'body':
            col = hide.texels(pos, np.tile(n, (len(X), 1)), rng)
        elif p['kind'] == 'spade':
            col, inside = body.spade_texels(pos, rng)
            img[Y, X, :3] = np.clip(col, 0, 255).round()
            img[Y, X, 3] = np.where(inside, 255, 0)
            continue
        elif p['kind'] == 'head':
            col = head_texels(skin, pos, np.tile(n, (len(X), 1)), p['part'], rng)
        elif p['kind'] == 'eye':
            col = np.tile(np.array(p['col'], float), (len(X), 1))
        elif p['kind'] == 'horn':
            # along the horn: ivory, warmer at the root, paler at the tip, ringed
            a = np.clip((pos - p['p0']) @ np.array(p['d']) / p['L'], 0, 1)
            t = p['t0'] + (p['t1'] - p['t0']) * a
            col = cb.ramp(sc.IVORY, 0.2 + 0.75 * t)
            ring = ((t * p['total']) % HORN_RING) < 1.0 / HORN_RHO
            col[ring] *= 0.88
        elif p['kind'] == 'spine':
            t = np.clip((pos - p['p0']) @ np.array(p['d']) / p['L'], 0, 1)
            t = p['t0'] + (p['t1'] - p['t0']) * t
            col = cb.ramp(SPINE_RAMP, t)
        elif p['kind'] == 'web':
            col, inside = web_texels(pos, rng)
            img[Y, X, :3] = np.clip(col, 0, 255).round()
            img[Y, X, 3] = np.where(inside, 255, 0)
            continue
        else:
            # a needle tooth: cream at the root, white at the tip
            t = np.full(len(X), (p['t0'] + p['t1']) / 2)
            col = cb.ramp(TOOTH_RAMP, t) * (1 + rng.normal(0, 0.02, len(t)))[:, None]
        img[Y, X, :3] = np.clip(col, 0, 255).round()
        img[Y, X, 3] = 255


def assign_uvs(cubes, packer):
    """Per-face UVs for every new box at its paint's rho, only for the faces it draws ('_faces', else all six):
    tallest faces first, so the packer's shelves waste little."""
    faces = []
    for c in cubes:
        rho = c['_paint'].get('rho', 2)
        sx, sy, sz = c['size']
        dims = {'north': (sx, sy), 'south': (sx, sy), 'east': (sz, sy), 'west': (sz, sy), 'up': (sx, sz),
                'down': (sx, sz)}
        c['uv'] = {}
        for f in c.get('_faces', cb.FACES):
            a, b = dims[f]
            w = max(1, int(math.ceil(a * rho - 0.25)))
            h = max(1, int(math.ceil(b * rho - 0.25)))
            faces.append((h, w, c, f))
    faces.sort(key=lambda t: (-t[0], -t[1]))
    for h, w, c, f in faces:
        x, y = packer.take(w, h, c['_paint'].get('gap', 1))
        c['uv'][f] = {'uv': [x, y], 'uv_size': [w, h]}
    for c in cubes:
        if c['_paint'].get('share'):
            # a flat plane whose underside shows the same pixels as its top (read upside down, so they line up)
            (x, y), (w, h) = c['uv']['up']['uv'], c['uv']['up']['uv_size']
            c['uv']['down'] = {'uv': [x, y + h], 'uv_size': [w, -h]}
        c['uv'] = {f: c['uv'][f] for f in cb.FACES if f in c['uv']}


def main():
    src_geo, src_png, src_mem, out = sys.argv[1:5]
    os.makedirs(out, exist_ok=True)
    g = json.load(open(src_geo))
    geo = g['minecraft:geometry'][0]
    by = {b['name']: b for b in geo['bones']}
    img = np.asarray(Image.open(src_png).convert('RGBA')).copy()
    # the fan art's colours first, so the new head's and body's skin (sampled from the old boxes) is in them too
    n = sc.recolour(img, geo)
    mem = np.asarray(Image.open(src_mem).convert('RGBA')).copy()
    sc.recolour_membrane(mem)
    skin = OldSkin(img, by['drogon2']['cubes'], by['jaw']['cubes'])
    hide = body.Hide(img, by)

    # free texture space: before the old cubes go (their pixels stay, unused)
    used = used_mask(geo, img[..., 3])
    rects = free_areas(used)

    scale_head(geo, by)
    reshape_head(by)
    hide_wing_rods(by)
    body.add_bones(geo)
    body.strengthen_legs(geo)
    by = {b['name']: b for b in geo['bones']}
    drop = {k: set(v) for k, v in DROP.items()}
    for bone, idx in body.DROP.items():
        drop.setdefault(bone, set()).update(idx)
    for bone, idx in drop.items():
        by[bone]['cubes'] = [c for i, c in enumerate(by[bone]['cubes']) if i not in idx]

    # the head and all on it, in the original's places (moved forward with the longer neck below)
    new = []
    for bone, c in head_boxes():
        c['_bone'] = bone
        new.append(c)
    n_head = len(new)
    new.extend(eye_boxes())
    for side in (1, -1):
        new.extend(horn_boxes(side))
        new.extend(teeth(side))
    new.extend(teeth(0))
    crest = crest_boxes()
    new.extend(crest)
    n_front = len(new)
    # the neck, body and tail, in the stretched model's places
    for bone, c in body.body_boxes() + body.spike_boxes() + body.spade_boxes():
        c['_bone'] = bone
        new.append(c)

    assign_uvs(new, Packer(rects))
    rng = np.random.default_rng(7)
    for c in new:
        paint_box(img, c, rng, skin, hide)

    for c in new[:n_front]:
        by[c.pop('_bone')]['cubes'].append(c)
    body.stretch_neck(geo, crest)
    for c in new[n_front:]:
        by[c.pop('_bone')]['cubes'].append(c)
    for c in new:
        c.pop('_paint')
        c.pop('_faces', None)

    json.dump(g, open(os.path.join(out, 'sunfyre.geo.json'), 'w'), indent=1)
    # see-through pixels black: the game adds the skin on top of itself in the sun (its shine), and would add theirs
    img[img[..., 3] == 0] = 0
    Image.fromarray(img).save(os.path.join(out, 'sunfyre.png'))
    Image.fromarray(mem).save(os.path.join(out, 'sunfyre_wing_membrane.png'))
    print(f"recoloured {n['gold']} gold, {n['belly']} belly and {n['pink']} pink texels")
    print(f'removed {sum(len(v) for v in drop.values())} old cubes, added {n_head} head boxes, '
          f'{n_front - n_head} eye, horn, tooth and crest boxes and {len(new) - n_front} neck, body and tail boxes; '
          f'{sum(len(b.get("cubes", [])) for b in geo["bones"])} cubes in all')


if __name__ == '__main__':
    main()
