#!/usr/bin/env python3
"""Sunfyre's head: the original model and skin, with a slimmer, longer head, new horns, needle teeth, a pink
crest, a blue eye and a slimmer neck.

usage: sunfyre_head.py <original.geo.json> <original.png> <out_dir>

Everything else stays exactly as in the original. Only the head and neck change, in the same Minecraft style as
the rest of the dragon: plain boxes, one texture pixel per model unit, colours from the original texture.

- Shape (after the Syrax's head): the original's two wide boxes become three stepped blocks, slimmer and four
  units longer: a cranium behind, a narrower, lower muzzle and a narrower, lower nose in front. The lower jaw
  steps in under them the same way. Brow ridges overhang the eyes. Each block wears part of the original face
  it replaces, so the skin is the original's.
- Neck: slimmer toward the head (the original's was thicker than the head behind it), its fins moved with it.
- Horns (after the fan art): the original's short horns lying flat on the head go. Each side gets a long pale
  horn that rises from the back of the skull, up and back over the neck, curving up toward its tip (three
  stepped boxes), a smaller horn under it, and two spikes fanning back from the cheek.
- Teeth (after the Cannibal's and Sheepstealer's): the original flat tooth strips go. Curved needles of two or
  three stepped boxes line both lips, standing just outside the other jaw so they show with the mouth shut;
  some lean out crooked. Incisors stand at the front, and an inner row on each jaw fills the open mouth.
- Crest (the pink fin behind the head, after the fan art): the original flat fin on Neck4 goes. Seven gold
  spines rake back from behind the horns, each two stepped boxes, with pink webbing between them in one plane
  down the middle, its top edge scalloped between the spine tips. The webbing has two texture pixels per unit.
- Eye: the same two pixels, the grey-teal iris made blue, on the cranium's side.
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

# original cubes that go: drogon2 0-12 and 18-20 are the old horns, drogon2 21-22 and jaw 0 and 3 the old
# skull, snout and jaw (the stepped blocks replace them), drogon2 23-26 and jaw 4-7 the flat tooth strips and
# Neck4 2 the old fin behind the head (the crest replaces it)
DROP = {'drogon2': set(range(0, 13)) | {18, 19, 20, 21, 22, 23, 24, 25, 26}, 'jaw': {0, 3, 4, 5, 6, 7},
        'Neck4': {2}}

# ---------------------------------------------------------------- the head's shape
# Stepped blocks, slimmer and longer than the original's two (after the Syrax's head). Each block wears part of
# the original face it replaces, one pixel per unit, so the skin is the original's.
LIP_Y = 34.65       # where the upper and lower jaws meet (mouth shut)
NECK_FRONT = -68.94
STEPS = (-83.5, -76.5)   # where the blocks step in, front to back
# the upper head (on drogon2), from the lip up: (half width, top, front z, back z, original cube for the skin)
UPPER = [(2.0, 37.6, -88.5, -83.5, 21), (2.5, 38.4, -83.5, -76.5, 21), (3.5, 39.65, -76.5, NECK_FRONT, 22)]
# the lower jaw (on jaw), from the lip down: (half width, bottom, front z, back z, original cube for the skin)
LOWER = [(2.0, 32.85, -88.2, -83.5, 3), (2.5, 32.65, -83.5, -76.5, 3), (3.5, 32.65, -76.5, -71.94, 0)]
THROAT = 13         # drogon2's block under the back of the skull, narrowed to the cranium
# brow ridges over the eyes, skinned from the skull's top edge: (centre x, half width, bottom, top, front, back)
BROW = (2.85, 0.65, 39.65, 40.45, -77.1, -73.2)
# the eye overlay (drogon), round the cranium, and which pixel column and row of each of the original overlay's
# faces it starts at (so the eye row stays, the pupil at the front)
EYE_BOX = dict(origin=[-3.55, 34.65, -76.55], size=[7.1, 5.0, 8.0])
EYE_KEEP = {'east': (1, 1), 'west': (0, 1), 'north': (0, 1), 'south': (0, 1), 'up': (0, 0), 'down': (0, 0)}
# planes round the jaw hinge that stood just inside or outside the old skull: moved in with the narrower head
INWARD = {('drogon2', 14): 0.5, ('drogon2', 15): 0.5, ('drogon2', 16): 0.5, ('drogon2', 17): 0.5,
          ('jaw', 1): 0.5, ('jaw', 2): 0.5}
# the cheek plates on the jaw (filling the side of the mouth when it opens), lower and further back, so that
# opening the mouth does not swing them out of the narrower cranium: (bone, cube): (height, how far back)
CHEEK_PLATES = {('jaw', 8): (4.4, 0.5), ('jaw', 9): (4.4, 0.5)}

# ---------------------------------------------------------------- the neck
# Slimmer, tapering to the head: the original's was much thicker than the head behind it (9 by 10 behind a head
# 8 by 7.5). Now the top piece is about the head's own size. (bone, cube, half width, bottom, top), head first.
NECK = [('Neck4', 1, 3.7, 31.9, 39.7), ('Neck2', 0, 4.4, 30.9, 40.7), ('Neck', 1, 5.2, 29.6, 42.2)]
# the fins along its top and bottom move with it: (bone, fin cube, the box it sits on, top or bottom)
NECK_FINS = [('Neck2', 1, 0, 'top'), ('Neck', 2, 1, 'top'), ('Neck4', 0, 1, 'bottom'), ('Neck2', 2, 0, 'bottom'),
             ('Neck', 0, 1, 'bottom')]

# ---------------------------------------------------------------- horns
# a horn: root (x on the left side, y, z), splay out from straight back (deg), and its stepped segments:
# (elevation above level (deg), length, width across, height)
HORNS = [
    # the long horn from the back of the skull, curving up toward the tip
    dict(root=(2.4, 38.8, -73.0), splay=11.0, segs=[(31, 7.0, 2.0, 3.0), (41, 6.0, 1.5, 2.0), (52, 5.0, 1.0, 1.0)]),
    # the smaller horn under it
    dict(root=(3.1, 37.4, -72.0), splay=22.0, segs=[(16, 5.0, 1.5, 2.0), (24, 4.0, 1.0, 1.0)]),
    # two spikes fanning back from the cheek
    dict(root=(3.1, 36.2, -71.0), splay=30.0, segs=[(-2, 4.0, 1.0, 1.0)]),
    dict(root=(3.1, 35.1, -71.0), splay=26.0, segs=[(-20, 3.0, 1.0, 1.0)]),
]
OVERLAP = 0.6       # each segment starts this far back inside the one before (no gaps at the bends)

# ---------------------------------------------------------------- teeth
# Teeth after the Cannibal's and Sheepstealer's: curved needles of two or three stepped boxes, each narrower than the
# one before, curving back toward the throat. The outer rows stand just outside the other jaw's side, so they show
# with the mouth shut: the upper ones hang over the lower jaw, the lower ones stand beside the snout, interleaved.
# Some lean out crooked at their own angles. Small incisors stand at the front of the snout and the chin, and an
# inner row on each jaw fills the open mouth. Each outer row as (z, length showing), left side.
TOOTH_OUT = 0.3     # how far a tooth's outer face stands out past the side of the other jaw
TOOTH_ROOT = 0.35   # how deep in its own jaw a tooth's root starts
STEP_CLEAR = 0.45   # no outer tooth closer than this to a step between two blocks


def tooth_rows():
    """The outer rows, (z, length showing) front to back. The upper teeth: a fang at the front, then long and short
    in turn, shorter toward the back, a canine just behind the muzzle. The lower teeth stand between them."""
    n, z0, z1 = 17, -88.0, -72.2
    up = []
    for i in range(n):
        f = i / (n - 1)
        z = z0 + (z1 - z0) * f
        for st in STEPS:
            if abs(z - st) < STEP_CLEAR:
                z = st - STEP_CLEAR if z < st else st + STEP_CLEAR
        L = 2.0 if i == 0 else (1.55 if i % 2 == 0 else 1.05) * (1 - 0.25 * f)
        up.append([round(z, 2), round(L, 2)])
    behind = [t for t in up if t[0] > STEPS[1]]
    behind[0][1] = max(behind[0][1], 1.6)
    low = []
    for a, b in zip(up, up[1:]):
        z = (a[0] + b[0]) / 2
        if min(abs(z - st) for st in STEPS) < STEP_CLEAR:
            continue
        k = len(low)
        f = (z - z0) / (z1 - z0)
        L = 1.6 if k == 0 else (1.3 if k % 2 == 0 else 0.95) * (1 - 0.25 * f)
        low.append((round(z, 2), round(L, 2)))
    return [tuple(t) for t in up], low


TEETH_UP, TEETH_LOW = tooth_rows()
# crooked teeth (not mirrored): (side, row 0 upper / 1 lower, index):
# (lean out (deg), rake toward the throat (+) or the nose (-) (deg), length factor, tip curl (deg))
CROOKED = {
    (1, 0, 2): (24, -12, 1.2, 12), (1, 0, 6): (30, 8, 1.1, 14), (1, 0, 10): (22, -6, 1.25, 16),
    (1, 0, 14): (28, 12, 1.1, 10), (1, 1, 3): (26, -10, 1.2, 12), (1, 1, 9): (32, 6, 1.15, 14),
    (-1, 0, 3): (26, 10, 1.15, 14), (-1, 0, 7): (21, -8, 1.25, 12), (-1, 0, 12): (30, 4, 1.1, 16),
    (-1, 1, 1): (24, -14, 1.1, 10), (-1, 1, 6): (29, 10, 1.2, 12), (-1, 1, 11): (25, -4, 1.15, 14),
}
CROOKED_ROOT = 0.5
# inner rows, one per block: (bone, inset from the jaw's side, z from, z to, count, length from, length to)
TEETH_IN = [('drogon2', 0.6, -87.6, -84.2, 4, 0.9, 0.85), ('drogon2', 0.6, -82.9, -77.1, 6, 0.95, 0.8),
            ('drogon2', 0.6, -75.9, -72.9, 4, 0.85, 0.75),
            ('jaw', 0.6, -87.3, -84.2, 3, 0.8, 0.75), ('jaw', 0.6, -82.7, -77.3, 5, 0.85, 0.7),
            ('jaw', 0.6, -75.8, -73.2, 3, 0.8, 0.65)]
# incisors at the front: (x, length showing, upper?)
TEETH_FRONT = [(0.5, 1.05, True), (-0.5, 1.0, True), (1.3, 1.2, True), (-1.3, 1.25, True),
               (0.0, 0.9, False), (0.85, 0.85, False), (-0.85, 0.95, False)]

# ---------------------------------------------------------------- the crest
# The pink crest behind the head (the original fin on Neck4 goes): gold spines raked back, each two stepped
# boxes, with pink webbing between them in one plane down the middle, its top edge scalloped between the spine
# tips. (z of the root, length, rake back from upright (deg)), front to back.
CREST = [(-70.2, 8.5, 38), (-66.8, 11.0, 41), (-63.4, 10.8, 44), (-60.0, 9.6, 46), (-56.6, 8.0, 48),
         (-53.2, 6.2, 50), (-49.8, 4.2, 52)]
CREST_SAG = 0.09            # how deep the edge scallops between two spine tips (times the shorter spine)
CREST_TIP = 0.35            # how far a spine's tip stands out of the webbing
SKULL_TOP = UPPER[-1][1]
NECK_TOP = NECK[0][4]
SPINE_W = (0.8, 0.5)        # the spines' two boxes: thickness
SPINE_SPLIT = 0.6           # the first box's share of the length
CREST_RHO = 2               # the webbing's texture pixels per model unit (twice the hide's, for its scallops)

# ---------------------------------------------------------------- colours
EYE_IRIS_OLD = (122, 167, 166)
EYE_IRIS = (74, 150, 228)
EYE_PUPIL_OLD = (29, 44, 44)
EYE_PUPIL = (22, 30, 52)
TOOTH_RAMP = [(0.0, (206, 192, 152)), (0.45, (234, 228, 204)), (1.0, (252, 250, 242))]
CREAM = np.array((238, 228, 190.0))
# the crest, from the original fin's own colours
SPINE_RAMP = [(0.0, (185, 128, 80)), (0.35, (194, 151, 98)), (0.75, (204, 170, 103)), (1.0, (232, 206, 146))]
WEB_RAMP = [(0.0, (216, 166, 114)), (0.22, (220, 149, 121)), (0.5, (225, 135, 130)), (0.78, (220, 124, 133)),
            (1.0, (209, 93, 106))]
WEB_RAY = np.array((209, 93, 106.0))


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


def reshape_head(by):
    """The stepped blocks (bone, cube) for the old skull, snout and jaw; moves and narrows what stays round them.
    Works on the original cube indices: call before the old cubes go."""
    d2, jaw = by['drogon2']['cubes'], by['jaw']['cubes']
    out = []
    for half, top, front, back, k in UPPER:
        out.append(('drogon2', block(d2[k], -half, half, LIP_Y, top, front, back)))
    for half, bottom, front, back, k in LOWER:
        out.append(('jaw', block(jaw[k], -half, half, bottom, LIP_Y, front, back)))
    cx, hw, y0, y1, z0, z1 = BROW
    for side in (1, -1):
        out.append(('drogon2', block(d2[22], side * cx - hw, side * cx + hw, y0, y1, z0, z1, anchor=(0.5, 0.0))))
    # the throat, narrowed to the cranium
    t = d2[THROAT]
    half = UPPER[-1][0]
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
    # the eye overlay round the cranium
    eye = by['drogon']['cubes'][0]
    src = json.loads(json.dumps(eye))
    eye.update(origin=list(EYE_BOX['origin']), size=list(EYE_BOX['size']),
               uv=reskin(src, EYE_BOX['size'], keep=EYE_KEEP))
    return out


def reshape_neck(by):
    moved = {}
    for bone, k, half, bottom, top in NECK:
        c = by[bone]['cubes'][k]
        src = json.loads(json.dumps(c))
        moved[bone] = {'bottom': bottom - c['origin'][1], 'top': top - (c['origin'][1] + c['size'][1])}
        c['origin'] = [-half, bottom, c['origin'][2]]
        c['size'] = [2 * half, round(top - bottom, 4), c['size'][2]]
        c['uv'] = reskin(src, c['size'])
    for bone, k, _, edge in NECK_FINS:
        c = by[bone]['cubes'][k]
        dy = moved[bone][edge]
        c['origin'][1] = round(c['origin'][1] + dy, 5)
        c['pivot'][1] = round(c['pivot'][1] + dy, 5)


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


def jaw_x(z):
    """Half width of the head at z (the upper and lower blocks step in together)."""
    for half, _, front, back, _ in UPPER:
        if z < back:
            return half
    return UPPER[-1][0]


def needle(bone, root, d0, d1, L, W, th):
    nseg = 3 if L > 1.4 else 2
    out = []
    for bn, box in cb.tooth_boxes(bone, root, d0, d1, L, W, th, nseg=nseg):
        box['_paint']['rho'] = 1
        box['_bone'] = bn
        out.append(box)
    return out


def teeth(side):
    """Every tooth of one side (+1 left, -1 right); the incisors when side is 0."""
    out = []
    if side == 0:
        for x, L, upper in TEETH_FRONT:
            sgn, bone, front = (-1, 'drogon2', UPPER[0][2]) if upper else (1, 'jaw', LOWER[0][2])
            root = (x, LIP_Y - sgn * TOOTH_ROOT, front + 0.1)
            out += needle(bone, root, (0.0, sgn, -0.3), (0.0, sgn, 0.05), L + TOOTH_ROOT, 0.38, 0.38)
        return out
    for row, (teeth_row, sgn, bone) in enumerate(((TEETH_UP, -1, 'drogon2'), (TEETH_LOW, 1, 'jaw'))):
        for i, (z, L) in enumerate(teeth_row):
            W = 0.34 + 0.1 * L
            th = max(0.3, 0.85 * W)
            x = side * (jaw_x(z) + TOOTH_OUT - th / 2)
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
            x = side * (jaw_x(z) - inset)
            out += needle(bone, (x, LIP_Y - sgn * 0.25, z), (-side * 0.12, sgn, 0.15), (-side * 0.2, sgn, 0.45),
                          L + 0.25, W, max(0.26, 0.85 * W))
    return out


def crest_base(z):
    return (SKULL_TOP if z < NECK_FRONT else NECK_TOP) - 0.45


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
    # the top edge: through just under each spine tip, sagging in a scallop between two tips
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
    inside = (z >= front) & (z <= back) & (y <= edge) & (y >= base)
    v = np.clip((y - base) / np.maximum(edge - base, 0.5), 0, 1)
    col = cb.ramp(WEB_RAMP, v)
    # a ray down the middle of each panel and shading along the spines
    for i in range(len(spines) - 1):
        za = along(spines[i], y)
        zb = along(spines[i + 1], y)
        mid = (za + zb) / 2
        near_ray = np.abs(z - mid) < 0.5 / CREST_RHO + 0.02
        col[near_ray & (v > 0.12)] = col[near_ray & (v > 0.12)] * 0.6 + WEB_RAY * 0.4
        near_sp = (np.abs(z - za) < 0.6) | (np.abs(z - zb) < 0.6)
        col[near_sp] = col[near_sp] * 0.94
    rim = inside & (edge - y < 1.0 / CREST_RHO + 0.02)
    col[rim] = col[rim] * 0.75 + WEB_RAY * 0.25
    col = col * (1 + rng.normal(0, 0.025, len(z)))[:, None]
    return col, inside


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
        elif p['kind'] == 'spine':
            t = np.clip((pos - p['p0']) @ np.array(p['d']) / p['L'], 0, 1)
            t = p['t0'] + (p['t1'] - p['t0']) * t
            col = cb.ramp(SPINE_RAMP, t) * (1 + rng.normal(0, 0.04, len(t)))[:, None]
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

    blocks = reshape_head(by)
    reshape_neck(by)
    for bone, idx in DROP.items():
        by[bone]['cubes'] = [c for i, c in enumerate(by[bone]['cubes']) if i not in idx]
    for bone, c in blocks:
        by[bone]['cubes'].append(c)

    new = []
    for side in (1, -1):
        for c in horn_boxes(side):
            c['_bone'] = 'drogon2'
            new.append(c)
        new.extend(teeth(side))
    new.extend(teeth(0))
    new.extend(crest_boxes())

    new.sort(key=lambda c: c['_paint']['kind'] != 'web')      # the big webbing faces first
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
    print(f'removed {sum(len(v) for v in DROP.values())} old cubes, added {len(blocks)} blocks and {len(new)} '
          f'horn, tooth and crest boxes')


if __name__ == '__main__':
    main()
