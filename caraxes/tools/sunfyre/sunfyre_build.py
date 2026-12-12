#!/usr/bin/env python3
"""Rebuild Sunfyre (caraxes:sunfyre) in the blocky style of the Cannibal and Sheepstealer, after the fan art: a
golden dragon that shines, rose-pink wings with glowing golden veins, long pale horns swept back, a pink frill
on the cheeks and along the neck, a toothy grin, blocky blue eyes, and a tail that ends in a pink leaf.

usage: sunfyre_build.py <orig.geo.json> <orig.png> <membrane_layout.json> <out_dir>

writes into <out_dir>: sunfyre.geo.json, sunfyre.png (2048 x 2048), sunfyre_glow.png, sunfyre_wing_membrane.png
(1024 x 1024) and sunfyre_wing_membrane_glow.png

membrane_layout.json is the wing membrane's layout in texture space (tools/preview/LayoutDump.java with the
SUNFYRE profile, whose outline is SunfyreWings.java): the veins are grown on it.

Like cannibal_build.py (whose helpers it borrows) the geometry keeps texture_width/height 1024 and the texture is
stored at twice that size; dropped boxes free their texture, the new boxes get per-face UVs and are painted texel
by texel from where they sit. Model space: Bedrock units, front = -z, up = +y, the dragon's left = +x; everything
is built on the left side and mirrored.

What it does
  * the head (drogon2, jaw): a new head on the shared skeleton's, longer and finer than the Cannibal's: a loft of
    short segments with bevels, the brow high over a blocky blue eye, the nose sloping down to a blunt tip that
    overhangs a shorter lower jaw. The upper jaw is wider than the lower: the lower lip is set in, and in that
    groove both rows of teeth show with the mouth shut (the upper ones hanging, the lower ones standing between
    them), so he grins. The jaw hinges at the back of the mouth
  * horns: the great horns (long, pale, swept back and up from the back of the skull), a shorter pair below them,
    brow blades, a frill of pink blades fanning back from each cheek, small spikes under the jaw and on the nose
  * the eye: a thin plate on the eye bone (drogon) painted as a few big blue pixels with a dark pupil, glowing;
    the game hides that bone to blink (Eyes.OVERLAY)
  * the neck: a rounded loft of boxes covered in rows of gold scale plates (cannibal_build's neck on Sunfyre's
    longer neck) with a crest of pink blades along the top
  * the torso: blocky, built of blocks (TORSO_VOX) like pixel art in three dimensions; wider than the membrane's
    root line all along the flank, so no gap shows between the body and the wings
  * the tail: square segments stepping down in size to the tip, with golden spikes along the top, ending in a
    leaf of pink blades (the art's frond) round a golden midrib
  * paints him gold all over: bright gold scales with lighter centres and darker gaps, a paler belly with
    plates, sparkling glints; the horns ivory, the frills gold to rose to pale pink, the teeth and claws ivory,
    the inside of the mouth pink. A glow texture makes the whole hide shine a little (the eyes fully)
  * the wing membranes: rose pink, peach-gold toward the arm and the fingers, deeper rose at the trailing edge,
    golden veins that glow (a glow texture of their own); the outline comes from SunfyreWings.java
"""
import json
import math
import os
import sys

import numpy as np
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, '..', 'cannibal'))
import cannibal_build as cb  # noqa: E402
import georender as gr  # noqa: E402

RES, TEX, CAP_STEP = cb.RES, cb.TEX, cb.CAP_STEP
obox, bed_matrix, frame_from, mirror_x, bevel = cb.obox, cb.bed_matrix, cb.frame_from, cb.mirror_x, cb.bevel
corner_depth, _table, _seg = cb.corner_depth, cb._table, cb._seg
smooth, mix, fbm, worley, noise3, ramp, mc_shade = cb.smooth, cb.mix, cb.fbm, cb.worley, cb.noise3, cb.ramp, cb.mc_shade

# old cubes to drop: the whole head, eye shell, neck, torso, tail (all rebuilt) and the fin planes
DROP = {
    'drogon2': set(range(27)), 'jaw': set(range(10)), 'drogon': {0},
    'Neck': {0, 1, 2}, 'Neck2': {0, 1, 2}, 'Neck4': {0, 1, 2},
    'drogon3': {0, 1}, 'Lowerbody': {0},
    'Tail': {0}, 'Tail2': {0}, 'Tail3': {0}, 'Tail4': {0}, 'Tail5': {0, 1},
}


# ======================================================================== head

LIP_UP, LIP_LOW = 34.65, 34.67           # bottom of the upper jaw, top of the lower jaw (the original's lip line)
SNOUT = -85.2                            # tip of the nose
JAW_FRONT = -84.4                        # the lower jaw is shorter: the nose overhangs it
JAW_BACK = -64.0
JAW_HINGE = (0.0, 34.4, -63.8)           # the lower jaw opens about the back of the mouth
JAW_SET_IN = 0.45                        # the lower lip is this much narrower than the upper (the teeth's groove)

HEAD_W = _table([(-85.2, 0.9), (-84.6, 1.3), (-83.8, 1.6), (-82.0, 1.85), (-79.0, 2.1), (-76.0, 2.4), (-73.0, 2.75),
                 (-70.0, 3.15), (-67.0, 3.5), (-64.0, 3.75), (-60.0, 3.85)])
HEAD_OUT = _table([(-85.2, 0.1), (-83.0, 0.25), (-78.0, 0.4), (-73.0, 0.55), (-69.0, 0.75), (-66.0, 0.9),
                   (-63.0, 0.95), (-60.0, 0.85)])
HEAD_TOP = _table([(-85.2, 36.7), (-84.6, 37.4), (-83.8, 37.8), (-82.0, 38.1), (-79.0, 38.4), (-76.0, 38.8),
                   (-73.0, 39.4), (-71.0, 40.2), (-69.0, 41.0), (-67.0, 41.6), (-64.5, 41.9), (-62.0, 41.6),
                   (-60.0, 40.9)])
BAND_Z = _table([(-85.2, 0.8), (-83.5, 1.1), (-81.0, 1.3), (-60.0, 1.3)])
HEAD_BEVEL = _table([(-85.2, 0.6), (-84.5, 0.9), (-83.5, 1.2), (-82.0, 1.45), (-78.0, 1.7), (-74.0, 1.8),
                     (-70.0, 1.65), (-67.0, 1.4), (-64.0, 1.5), (-60.0, 1.6)])
HEAD_INSET = _table([(-85.2, 0.1), (-83.5, 0.28), (-78.0, 0.35), (-72.0, 0.4), (-68.0, 0.25), (-64.0, 0.35),
                     (-60.0, 0.35)])
HEAD_TOPW = _table([(-85.2, 0.34), (-80.0, 0.38), (-74.0, 0.44), (-68.0, 0.52), (-60.0, 0.6)])
KEEL_H = _table([(-85.2, 0.15), (-83.0, 0.3), (-79.0, 0.4), (-75.0, 0.5), (-71.0, 0.6), (-68.0, 0.75),
                 (-64.0, 0.85), (-60.0, 0.7)])
JAW_OUT = _table([(-84.4, 0.25), (-82.0, 0.32), (-76.0, 0.38), (-70.0, 0.42), (JAW_BACK, 0.4)])
JAW_BOT = _table([(-84.4, 32.45), (-83.8, 32.0), (-82.5, 31.6), (-80.0, 31.2), (-77.0, 30.85), (-73.0, 30.5),
                  (-69.0, 30.1), (JAW_BACK, 29.7)])
JAW_BAND_Z = _table([(-84.4, 33.55), (-82.5, 33.2), (-80.0, 33.0), (JAW_BACK, 32.95)])
JAW_BEVEL = _table([(-84.4, 0.4), (-83.5, 0.6), (-81.0, 0.8), (-76.0, 0.95), (JAW_BACK, 1.0)])
JAW_BW = 0.5

HEAD_EDGES = [-85.2, -84.75, -84.2, -83.55, -82.8, -81.9, -80.8, -79.6, -78.3, -77.0, -75.7, -74.4, -73.0, -71.4,
              -68.6, -67.0, -65.3, -63.5, -61.7, -60.0]
JAW_EDGES = [JAW_FRONT, -84.0, -83.4, -82.7, -81.9, -80.9, -79.7, -78.4, -77.0, -75.6, -74.1, -72.6, -71.0, -69.4,
             -67.7, -65.9, JAW_BACK]
EYE_Z = -70.0


def head_section(z):
    z0, z1 = _seg(HEAD_EDGES, z)
    m = (z0 + z1) / 2
    W = HEAD_W(m)
    hw = W + HEAD_OUT(m)
    yt = HEAD_TOP(m)
    band = LIP_UP + BAND_Z(m)
    yhi = max(yt - HEAD_BEVEL(m), band + 0.24)
    hu = hw - HEAD_INSET(m)
    if abs(hu - W) < 0.05:
        hu = W + 0.05
    return dict(W=W, hw=hw, band=band, ymid=band + 0.42 * max(yhi - band, 0.0), hu=hu, yhi=yhi, yt=yt,
                tw=HEAD_TOPW(m) * hu, keel=yt + KEEL_H(m), kw=0.45 + 0.018 * (m - SNOUT), z0=z0, z1=z1)


def jaw_section(z):
    z0, z1 = _seg(JAW_EDGES, z)
    m = (z0 + z1) / 2
    W = min(head_section(q)['W'] for q in np.linspace(z0, z1, 9)) - JAW_SET_IN
    hw = W + JAW_SET_IN + JAW_OUT(m) - 0.3
    yb = JAW_BOT(m)
    return dict(W=W, hw=hw, ylo=yb + JAW_BEVEL(m), yb=yb, bw=JAW_BW * hw, jb=JAW_BAND_Z(m), z0=z0, z1=z1)


_e = head_section(EYE_Z)
EYE = (_e['hu'] + 0.05, 0.5 * (_e['ymid'] - 0.3 + _e['yhi']) + 0.05, EYE_Z)
NOSTRIL = None


def head_boxes():
    """Every box of the new head: (bone, cube)."""
    global NOSTRIL
    out = []
    skin = dict(kind='skin', part='skull', rho=4, rho_ns=2)

    def both(bone, c):
        out.append((bone, c))
        out.append((bone, mirror_x(c)))

    for z0, z1 in zip(HEAD_EDGES, HEAD_EDGES[1:]):
        s = head_section((z0 + z1) / 2)
        W, hw, band, yhi, yt, tw = s['W'], s['hw'], s['band'], s['yhi'], s['yt'], s['tw']
        ym, hu = s['ymid'], s['hu']
        lay = [(W, LIP_UP, band + 0.35, 'palate'), (hw, band, ym, 'skull'), (hu, ym - 0.3, yhi, 'skull'),
               (tw, yhi - 0.4, yt, 'skull'), (s['kw'], yt - 0.35, s['keel'], 'skull')]
        for j, (a, y0, y1, part) in enumerate(lay):
            c = (0.0, (y0 + y1) / 2, (z0 + z1) / 2 + CAP_STEP * j)
            out.append(('drogon2', obox(c, np.eye(3), [2 * a, y1 - y0, z1 - z0], dict(skin, part=part))))
        sh = CAP_STEP * 5
        both('drogon2', bevel((hu, yhi), (tw, yt), z0 + sh, z1 + sh, corner_depth(hu, yhi, tw, yt), dict(skin)))
        both('drogon2', bevel((hw, ym), (hu, ym + 0.42), z0 + sh + CAP_STEP, z1 + sh + CAP_STEP, 0.5, dict(skin)))
        both('drogon2', bevel((W, band - 0.3), (hw, band), z0 + sh + 2 * CAP_STEP, z1 + sh + 2 * CAP_STEP, 0.45,
                              dict(skin)))
    # the blunt tip of the nose hooks down over the front of the lower jaw
    out.append(('drogon2', obox((0.0, LIP_UP + 0.2, SNOUT + 0.38), bed_matrix((-14, 0, 0)), [1.6, 1.6, 0.7],
                                dict(skin))))
    # the throat behind the lower jaw (its front is the back of the open mouth)
    out.append(('drogon2', obox((0.0, (29.8 + LIP_UP + 0.5) / 2, (JAW_BACK - 0.3 - 59.5) / 2), np.eye(3),
                                [2 * 3.55, LIP_UP + 0.5 - 29.8, JAW_BACK - 0.3 + 59.5 + 0.6],
                                dict(skin, part='throat'))))

    def add(centre, size, rot, part='skull', bone='drogon2'):
        c = obox(centre, bed_matrix(rot), size, dict(skin, part=part))
        both(bone, c)
        return c

    e = head_section(EYE_Z)
    # a brow over the eye (a ridge and a hump behind it), a cheek ridge under it
    add((e['hu'] + 0.22, e['yhi'] + 0.18, EYE_Z - 0.3), (1.25, 1.05, 5.4), (-6, 8, -14))
    add((e['hu'] - 0.3, e['yhi'] + 0.75, EYE_Z + 1.5), (1.35, 1.15, 3.8), (-10, 10, -30))
    add((e['hw'] - 0.1, EYE[1] - 1.25, EYE_Z + 0.2), (0.95, 0.9, 5.8), (-4, 5, 8))
    # the brow runs on toward the nose, lower
    f = head_section(-74.8)
    add((0.5 * (f['hu'] + f['tw']) + 0.3, 0.5 * (f['yhi'] + f['yt']) + 0.22, -74.8), (0.9, 0.8, 4.0), (-11, 5, -35))
    # cheeks behind the corner of the mouth
    c = head_section(-66.0)
    add((c['hw'] + 0.1, LIP_UP + 2.2, -66.0), (1.25, 2.0, 5.0), (0, 7, 16))
    add((c['hw'] + 0.04, LIP_UP + 2.4, -65.6), (1.15, 1.8, 5.4), (-5, 4, -14))
    # jowls low on the back of the lower jaw
    for z0, z1 in ((-73.6, -69.4), (-69.8, -65.0)):
        a, b = jaw_section(z0 + 0.3), jaw_section(z1 - 0.3)
        y0, y1 = 0.5 * (a['yb'] + b['yb']) + 0.35, 0.5 * (a['jb'] + b['jb'])
        add((0.5 * (a['hw'] + b['hw']) + 0.02, (y0 + y1) / 2, 0.5 * (z0 + z1)), (0.8, y1 - y0, z1 - z0),
            (0, math.degrees(math.atan2(b['hw'] - a['hw'], z1 - z0)), -12), part='jaw', bone='jaw')
    # the back of the skull the great horns grow from, the jaw hinge with the cheek frill, the second horns' boss
    add((1.6, 40.6, -61.4), (3.2, 3.4, 5.6), (-8, 0, 0))
    add((3.75, 35.6, -61.7), (2.3, 5.2, 5.6), (0, 4, 0))
    add((3.85, 36.0, -61.2), (1.7, 4.0, 4.6), (8, 6, 22))
    add((3.75, 39.25, -62.9), (1.1, 1.2, 2.2), (0, 10, 0))
    # nostril: a raised rim on the upper bevel near the tip of the nose
    s = head_section(-83.0)
    pa, pb = np.array([s['hu'], s['yhi']]), np.array([s['tw'], s['yt']])
    p = pa + (pb - pa) * 0.3
    dd = (pb - pa) / np.linalg.norm(pb - pa)
    nn = np.array([-dd[1], dd[0]]) if dd[1] < 0 else np.array([dd[1], -dd[0]])
    NOSTRIL = (float(p[0] + nn[0] * 0.1), float(p[1] + nn[1] * 0.1), -83.0)
    both('drogon2', bevel(p - dd * 0.45 + nn * 0.14, p + dd * 0.45 + nn * 0.14, -83.6, -82.4, 0.5,
                          dict(skin, part='skull')))

    # ---- lower jaw
    for z0, z1 in zip(JAW_EDGES, JAW_EDGES[1:]):
        s = jaw_section((z0 + z1) / 2)
        W, hw, ylo, yb, bw, jb = s['W'], s['hw'], s['ylo'], s['yb'], s['bw'], s['jb']
        lay = [(W, jb - 0.35, LIP_LOW, 'jawfloor'), (hw, ylo, jb, 'jaw'), (bw, yb, ylo + 0.4, 'jaw')]
        for j, (a, y0, y1, part) in enumerate(lay):
            c = (0.0, (y0 + y1) / 2, (z0 + z1) / 2 + CAP_STEP * j)
            out.append(('jaw', obox(c, np.eye(3), [2 * a, y1 - y0, z1 - z0], dict(skin, part=part))))
        sh = CAP_STEP * 3
        both('jaw', bevel((hw, ylo), (bw, yb), z0 + sh, z1 + sh, 0.7, dict(skin, part='jaw')))
        both('jaw', bevel((W + 0.02, jb + 0.22), (hw, jb), z0 + sh + CAP_STEP, z1 + sh + CAP_STEP, 0.4,
                          dict(skin, part='jaw')))
    return out


def eye_boxes():
    out = []
    c = obox((EYE[0] + 0.04, EYE[1], EYE[2]), np.eye(3), [0.08, 1.5, 2.6], dict(kind='eye', side=1, rho=10))
    out.append(('drogon', c))
    m = mirror_x(c)
    m['_paint'] = dict(c['_paint'], side=-1)
    out.append(('drogon', m))
    return out


# Teeth: the upper row hangs from inside the upper lip, the lower row stands on the lower jaw, both in the groove
# of the set-in lower lip, interleaved, so they show with the mouth shut. (z, visible length) per tooth, left side
TEETH_UP = [(-83.7, 1.05), (-82.6, 1.85), (-81.3, 1.2), (-80.0, 1.5), (-78.7, 1.15), (-77.4, 1.45), (-76.1, 1.1),
            (-74.8, 1.4), (-73.5, 1.05), (-72.2, 1.3), (-70.9, 1.0), (-69.6, 1.2), (-68.3, 0.95), (-67.0, 1.05),
            (-65.8, 0.85)]
TEETH_LOW = [(-83.2, 0.8), (-81.95, 1.05), (-80.65, 0.85), (-79.35, 1.1), (-78.05, 0.85), (-76.75, 1.05),
             (-75.45, 0.8), (-74.15, 1.0), (-72.85, 0.8), (-71.55, 0.95), (-70.25, 0.75), (-68.95, 0.9),
             (-67.65, 0.7), (-66.4, 0.75)]


def fang_boxes(side):
    out = []
    for z, L in TEETH_UP:
        W = 0.46 + 0.12 * L
        th = 0.36 + 0.04 * L
        wl = min(jaw_section(z - W / 2)['W'], jaw_section(z + W / 2)['W'], jaw_section(z)['W'])
        x = side * (wl + 0.05 + th / 2)
        lean = 0.1 if L > 1.6 else 0.0
        out += cb.tooth_boxes('drogon2', (x, LIP_UP + 0.3, z), (side * lean, -1, 0), (side * lean, -1, 0.28),
                              L + 0.3, W, th)
    for z, L in TEETH_LOW:
        W = 0.42 + 0.12 * L
        th = 0.34 + 0.04 * L
        s = jaw_section(z)
        x = side * (s['W'] + 0.05 + th / 2)
        out += cb.tooth_boxes('jaw', (x, s['jb'] - 0.25, z), (0, 1, 0), (0, 1, 0.25), L + 0.25, W, th)
    return out


# ======================================================================== horns and spikes

HORNS = [
    # the great horns: long and pale, from the back corners of the skull, swept back and up, a little apart
    dict(name='H', bone='drogon2', ramp='horn', rolls=(0, 45), rho=6, seg=3.0, turn=20, flare=1.0,
         root=(2.7, 41.2, -63.0),
         model=[(2.7, 41.2, -63.0), (3.3, 42.5, -60.2), (3.9, 43.8, -57.4), (4.5, 45.0, -54.6), (5.0, 46.2, -51.9),
                (5.4, 47.5, -49.6)],
         wu=[(0.0, 1.5), (0.3, 1.3), (0.6, 0.95), (0.85, 0.5), (1.0, 0.1)]),
    # the second horns: shorter, below and beside the great horns
    dict(name='H2', bone='drogon2', ramp='horn', rolls=(0, 45), rho=5, seg=2.2, turn=20, flare=0.9,
         root=(3.6, 39.2, -62.4),
         model=[(3.6, 39.2, -62.4), (4.3, 39.8, -59.6), (5.0, 40.5, -56.8), (5.5, 41.3, -54.4)],
         wu=[(0.0, 1.1), (0.5, 0.75), (1.0, 0.08)]),
]
SPIKES = []


def add_spike(bone, root, d, L, W, ramp_name, curve, blade=0.0, lite=False):
    SPIKES.append(dict(bone=bone, root=tuple(map(float, root)), dir=tuple(map(float, d)), length=L, w=W,
                       ramp=ramp_name, curve=curve, mirror=abs(root[0]) > 1e-6, blade=blade, lite=lite))


def head_spikes():
    # the cheek frill: pink blades fanning back from the jaw hinge (pictures 1 and 3)
    for y, z, L, dy, W in ((37.6, -62.0, 4.2, 0.5, 0.9), (36.6, -62.5, 5.3, 0.25, 1.0), (35.6, -62.8, 6.0, 0.02, 1.05),
                           (34.6, -62.9, 5.6, -0.22, 1.0), (33.6, -62.7, 4.6, -0.48, 0.9),
                           (32.6, -62.3, 3.5, -0.75, 0.8)):
        add_spike('drogon2', (4.55, y, z), (0.5, dy, 1.0), L, W, 'frill', 12, 0.6)
    # brow blades: small and pale, along the brow from over the eye back toward the great horn
    for z, L, W in ((-71.8, 0.7, 0.34), (-70.3, 0.9, 0.38), (-68.8, 1.1, 0.42), (-67.3, 1.35, 0.46),
                    (-65.8, 1.6, 0.5)):
        s = head_section(z)
        xx = 0.5 * (s['hu'] + s['tw']) + 0.12
        y = s['yhi'] + (s['yt'] - s['yhi']) * (s['hu'] - xx) / (s['hu'] - s['tw']) + 0.15
        a = math.radians(55)
        sp = math.radians(28)
        add_spike('drogon2', (xx, y, z), (math.sin(sp) * math.cos(a), math.cos(sp) * math.cos(a), math.sin(a)),
                  L, W, 'horn', 10, 0.3)
    # small spikes on the ridge of the nose
    for z, L, W in ((-81.8, 0.55, 0.36), (-79.9, 0.7, 0.4), (-78.0, 0.85, 0.44), (-76.1, 0.95, 0.46)):
        a = math.radians(30)
        add_spike('drogon2', (0.0, head_section(z)['keel'] - 0.25, z), (0.0, math.cos(a), math.sin(a)), L, W,
                  'gspike', 25, 0.5)
    # a fringe of small pink spikes under the back of the lower jaw (picture 3)
    for z, L in ((-73.0, 1.1), (-70.6, 1.5), (-68.2, 1.9), (-65.8, 2.2)):
        s = jaw_section(z)
        a = math.radians(35)
        add_spike('jaw', (0.75 * s['bw'], s['yb'] + 0.3, z), (0.25, -math.cos(a), math.sin(a)), L, 0.55, 'frill',
                  -14, 0.6)


def body_spikes():
    """A crest of pink blades along the top of the neck (tall behind the head: picture 1's fin), small golden
    spikes along the hips and down the tail. None on the back, where he is ridden."""
    z = -58.6
    k = 0
    while z < -15.0:
        hw, yb, yt = neck_profile(z)
        f = (z + 58.6) / 43.6
        L = 5.6 - 3.4 * f ** 0.7 + (0.3 if k % 2 else -0.2)
        a = math.radians(40 - 12 * f)
        add_spike(neck_bone(z), (0.0, yt + 0.2, z), (0.0, math.cos(a), math.sin(a)), L, 1.7 - 0.5 * f, 'frill', 16,
                  0.65)
        z += 2.35
        k += 1
    for z in (17.0, 20.6, 24.2, 27.8, 31.4, 35.0):
        add_spike('Lowerbody', (0.0, torso_top(z) - 0.3, z), (0.0, 0.8, 0.6), 1.7, 1.0, 'gspike', 18, 0.5)
    z = 39.0
    while z < 194.0:
        cy, hw, hh = tail_section(z)
        f = (z - 39.0) / 155.0
        add_spike(tail_bone(z), (0.0, cy + hh - 0.25, z), (0.0, 0.75, 0.66), 2.0 - 1.1 * f, 1.05 - 0.55 * f,
                  'gspike', 18, 0.5, lite=True)
        z += 4.6 - 1.4 * f


# ======================================================================== neck (cannibal_build's, on Sunfyre's neck)

NECK_Z0, NECK_Z1 = -61.6, -12.6           # inside the back of the skull .. inside the chest
NECK_JOINTS = (-49.94389, -31.94389)      # Neck4 | Neck2 | Neck (set from the geometry in main)


def neck_bone(z):
    return 'Neck4' if z < NECK_JOINTS[0] else ('Neck2' if z < NECK_JOINTS[1] else 'Neck')


def neck_profile(z):
    """(half width, bottom, top) at z: slender behind the head, deepening and widening into the chest."""
    s = min(1.0, max(0.0, (z - NECK_Z0) / (NECK_Z1 - NECK_Z0)))
    hw, yb, yt = 3.6 + 2.6 * s ** 1.6, 31.6 - 5.6 * s ** 1.6, 40.1 + 2.0 * s ** 1.2
    g = float(smooth(NECK_Z0, NECK_Z0 + 5.0, z))
    return 3.7 + (hw - 3.7) * g, 31.4 + (yb - 31.4) * g, 40.3 + (yt - 40.3) * g


def neck_boxes(rng):
    cb.NECK_Z0, cb.NECK_Z1, cb.NECK_JOINTS = NECK_Z0, NECK_Z1, NECK_JOINTS
    cb.neck_profile = neck_profile
    cb.NECK_EDGES = cb.neck_edges()
    out = cb.neck_core()
    for side in (1, -1):
        out += cb.neck_plates(side, rng)
    return out


# ======================================================================== torso (blocky)

TORSO_VOX = (1.0, 1.0, 2.2)
TORSO_Y0 = 14.0
TORSO_Z0 = -17.6
TORSO_SLICES = 25                         # to 37.4, inside the root of the tail
TORSO_MIN_HW = 2.5
TORSO_JOINT = 13.2                        # chest (drogon3) in front, hips (Lowerbody) behind
TORSO_LAP = 1.0
TORSO_FILL_IN = 0.15
TORSO_TOP = _table([(-17.6, 37.0), (-15.0, 40.5), (-12.0, 42.0), (-8.0, 42.8), (-2.0, 43.0), (4.0, 42.9),
                    (10.0, 42.6), (16.0, 42.2), (22.0, 41.8), (28.0, 41.2), (32.0, 40.6), (37.4, 40.2)])
TORSO_BOT = _table([(-17.6, 26.0), (-16.0, 22.5), (-14.0, 20.0), (-12.0, 18.6), (-8.0, 17.6), (-4.0, 17.4),
                    (0.0, 17.8), (4.0, 18.8), (8.0, 20.4), (12.0, 22.2), (16.0, 23.6), (20.0, 24.6), (24.0, 25.6),
                    (28.0, 27.0), (32.0, 29.0), (37.4, 31.2)])
TORSO_W = _table([(-17.6, 7.0), (-16.0, 8.6), (-14.0, 9.8), (-12.0, 10.6), (-9.0, 11.2), (-5.0, 11.4),
                  (-1.0, 11.2), (3.0, 10.9), (7.0, 10.4), (11.0, 10.0), (14.0, 9.8), (17.0, 10.0), (21.0, 10.4),
                  (25.0, 10.2), (29.0, 9.0), (33.0, 7.4), (37.4, 6.0)])
TORSO_ROUND = (3.2, 2.3)


def torso_halfwidth(z, y):
    yt, yb, hw = TORSO_TOP(z), TORSO_BOT(z), TORSO_W(z)
    if y > yt or y < yb:
        return 0.0
    ym = yb + 0.46 * (yt - yb)
    t, p = ((y - ym) / (yt - ym), TORSO_ROUND[0]) if y >= ym else ((ym - y) / (ym - yb), TORSO_ROUND[1])
    return hw * max(0.0, 1.0 - t ** p) ** (1.0 / p)


def torso_grid():
    vx, vy, vz = TORSO_VOX
    rows = [(TORSO_Y0 + vy * i, TORSO_Y0 + vy * (i + 1)) for i in range(int(round((46.0 - TORSO_Y0) / vy)))]
    slices = [(round(TORSO_Z0 + vz * k, 4), round(TORSO_Z0 + vz * (k + 1), 4)) for k in range(TORSO_SLICES)]
    grid = []
    for y0, y1 in rows:
        line = []
        for z0, z1 in slices:
            h = torso_halfwidth((z0 + z1) / 2, (y0 + y1) / 2)
            h = vx / 2 + vx * round((h - vx / 2) / vx) if h >= vx / 2 else 0.0
            line.append(h if h >= TORSO_MIN_HW else 0.0)
        grid.append(line)
    return rows, slices, grid


_TG = None


def torso_top(z):
    global _TG
    if _TG is None:
        _TG = torso_grid()
    rows, slices, grid = _TG
    k = int(np.clip(math.floor((z - TORSO_Z0) / TORSO_VOX[2]), 0, len(slices) - 1))
    return max(y1 for (y0, y1), line in zip(rows, grid) if line[k] > 0)


def torso_boxes():
    """The torso in blocks (see cannibal 0.22.15's torso_boxes): runs of slices with the same half width per row,
    rows with the same run merged into one box, never across TORSO_JOINT; a filler behind the joint that shows
    only when the body bends."""
    rows, slices, grid = torso_grid()
    skin = dict(kind='skin', part='torso', rho=4)
    joint = min(range(len(slices) + 1), key=lambda k: abs(TORSO_Z0 + TORSO_VOX[2] * k - TORSO_JOINT))
    runs = {}
    for i, line in enumerate(grid):
        k = 0
        while k < len(slices):
            h = line[k]
            e = k + 1
            while e < len(slices) and line[e] == h and e != joint:
                e += 1
            if h > 0:
                runs.setdefault((k, e, h), []).append(i)
            k = e
    out = []
    for (k, e, h), ris in sorted(runs.items()):
        groups = [[ris[0]]]
        for i in ris[1:]:
            if i == groups[-1][-1] + 1:
                groups[-1].append(i)
            else:
                groups.append([i])
        for g in groups:
            y0, y1 = rows[g[0]][0], rows[g[-1]][1]
            z0, z1 = slices[k][0], slices[e - 1][1]
            bone = 'drogon3' if k < joint else 'Lowerbody'
            out.append((bone, obox((0.0, (y0 + y1) / 2, (z0 + z1) / 2), np.eye(3), [2 * h, y1 - y0, z1 - z0],
                                   dict(skin))))
    fin = TORSO_FILL_IN
    col = [min(line[joint - 1], line[joint]) for line in grid]
    i = 0
    while i < len(rows):
        if col[i] <= 0:
            i += 1
            continue
        j = i
        while j + 1 < len(rows) and col[j + 1] == col[i]:
            j += 1
        below = col[i - 1] if i > 0 else 0.0
        above = col[j + 1] if j + 1 < len(rows) else 0.0
        y0 = rows[i][0] + (-fin if below >= col[i] else fin)
        y1 = rows[j][1] + (fin if above >= col[i] else -fin)
        z0, z1 = TORSO_JOINT - TORSO_LAP, TORSO_JOINT + 2 * fin
        out.append(('Lowerbody', obox((0.0, (y0 + y1) / 2, (z0 + z1) / 2), np.eye(3),
                                      [2 * (col[i] - fin), y1 - y0, z1 - z0], dict(skin))))
        i = j + 1
    # faces lying wholly against or inside other blocks never show: hardly any texture for them
    ext = [(np.array(c['origin']), np.array(c['origin']) + np.array(c['size'])) for _, c in out]
    g = np.linspace(0.04, 0.96, 6)
    for k, (bone, c) in enumerate(out):
        lo, hi = ext[k]
        hidden = {}
        for f, ax, sgn in (('east', 0, -1), ('west', 0, 1), ('down', 1, -1), ('up', 1, 1), ('north', 2, -1),
                           ('south', 2, 1)):
            o1, o2 = [q for q in range(3) if q != ax]
            P = np.zeros((36, 3))
            P[:, o1] = np.repeat(lo[o1] + g * (hi[o1] - lo[o1]), 6)
            P[:, o2] = np.tile(lo[o2] + g * (hi[o2] - lo[o2]), 6)
            P[:, ax] = (hi[ax] if sgn > 0 else lo[ax]) + 0.05 * sgn
            inside = np.zeros(36, bool)
            for m, (l2, h2) in enumerate(ext):
                if m != k:
                    inside |= np.all((P > l2 - 1e-6) & (P < h2 + 1e-6), axis=1)
            if inside.all():
                hidden[f] = 0.25
        if hidden:
            c['_paint']['face_rho'] = hidden
    return out


# ======================================================================== tail

TAIL_BONES = [('Tail', 34.6, 68.6), ('Tail2', 68.6, 101.6), ('Tail3', 101.6, 140.6), ('Tail4', 140.6, 177.66),
              ('Tail5', 177.66, 199.0)]
TAIL_HW = _table([(34.6, 6.0), (50.0, 5.3), (68.6, 4.5), (85.0, 3.95), (101.6, 3.45), (120.0, 3.0), (140.6, 2.6),
                  (160.0, 2.25), (177.7, 1.95), (190.0, 1.65), (199.0, 1.4)])
TAIL_CY = _table([(34.6, 35.4), (68.6, 34.9), (101.6, 34.7), (140.6, 35.0), (177.7, 35.0), (199.0, 35.1)])
TAIL_SEG = 4.3


def tail_bone(z):
    for name, z0, z1 in TAIL_BONES:
        if z < z1:
            return name
    return 'Tail5'


def tail_section(z):
    hw = TAIL_HW(z)
    return TAIL_CY(z), hw, 0.95 * hw


def tail_boxes():
    """Square segments stepping down to the tip: per segment a wide box and a narrower, taller one (a blocky
    octagon), each reaching a little into the next segment, all on the tail bone that holds it."""
    out = []
    skin = dict(kind='skin', part='tail', rho=4, rho_ns=1)
    for bone, z0, z1 in TAIL_BONES:
        n = max(1, int(round((z1 - z0) / TAIL_SEG)))
        E = np.linspace(z0, z1, n + 1)
        for a, b in zip(E[:-1], E[1:]):
            cy, hw, hh = tail_section((a + b) / 2)
            for j, (w, h) in enumerate(((hw, 0.72 * hh), (0.72 * hw, hh))):
                za, zb = a + CAP_STEP * j, b + 0.3 + CAP_STEP * j
                out.append((bone, obox((0.0, cy, (za + zb) / 2), np.eye(3), [2 * w, 2 * h, zb - za], dict(skin))))
    return out


# the leaf at the end of the tail (pictures 1 and 5): a golden midrib (horn F) with blades on both sides, raked
# back toward the tip, out to a leaf's outline; neighbouring blades tilted alternately up and down a little so their
# faces never lie in one plane
FROND_Z0, FROND_Z1 = 195.5, 224.0
FROND_CY = 35.1
FROND_W = 6.4                             # the leaf's greatest half width
FROND_BLADES = 15


def frond_halfwidth(z):
    t = np.clip((z - FROND_Z0) / (FROND_Z1 - FROND_Z0), 0, 1)
    return FROND_W * math.sin(math.pi * t ** 0.75) ** 0.8


HORNS.append(dict(name='F', bone='Tail5', ramp='gold', rolls=(0, 45), rho=5, seg=2.5, turn=20, flare=0,
                  center=True, root=(0.0, FROND_CY, 193.0),
                  model=[(0.0, FROND_CY, 193.0), (0.0, FROND_CY + 0.1, 200.0), (0.0, FROND_CY + 0.35, 208.0),
                         (0.0, FROND_CY + 0.7, 216.0), (0.0, FROND_CY + 1.1, 224.5)],
                  wu=[(0.0, 2.8), (0.25, 2.2), (0.6, 1.4), (0.85, 0.7), (1.0, 0.12)]))


def frond_boxes():
    out = []
    k = 0
    for side in (1, -1):
        for i in range(FROND_BLADES):
            f = i / (FROND_BLADES - 1)
            zr = FROND_Z0 + 0.8 + f * 24.5
            ang = math.radians(58 - 34 * f)
            # length so the tip lands on the leaf's outline
            L = 0.5
            while L < 12:
                zt = zr + L * math.cos(ang)
                if L * math.sin(ang) >= frond_halfwidth(zt) - 0.2 or zt > FROND_Z1:
                    break
                L += 0.05
            if L < 0.8:
                continue
            tilt = math.radians((6 if (i + (side > 0)) % 2 else -6) + 4)
            d = np.array([side * math.sin(ang) * math.cos(tilt), math.sin(tilt), math.cos(ang) * math.cos(tilt)])
            root = np.array([side * 0.3, FROND_CY + 0.25 * f, zr])
            nseg = 3
            for s in range(nseg):
                t0, t1 = s / nseg, (s + 1) / nseg
                w = (2.6 - 1.0 * f) * (1 - 0.5 * (t0 + t1) / 2)
                a_pt = root + d * L * t0 - d * (0.15 if s else 0.0)
                b_pt = root + d * L * t1
                c = (a_pt + b_pt) / 2
                # the blade lies flat: broad along the leaf (in its plane), thin across it
                n_up = np.array([0.0, 1.0, 0.0]) - d * d[1]
                n_up /= np.linalg.norm(n_up)
                broad = np.cross(n_up, d)
                axes = np.column_stack([broad, n_up, d])
                if np.linalg.det(axes) < 0:
                    axes[:, 0] *= -1
                out.append(('Tail5', obox(c, axes, [w, 0.22 + 0.02 * (k % 3), np.linalg.norm(b_pt - a_pt)],
                                          dict(kind='horn', horn=f'B{k}', side=side, ramp='frill', rho=5, w0=1.0,
                                               length=L, axis_root=root.tolist(), t0=t0, t1=t1,
                                               seg_n=n_up.tolist(), seg_b=broad.tolist(), seg_c=c.tolist(),
                                               seg_d=d.tolist(), root_blend=0.0, flat=True))))
            k += 1
    return out


# ======================================================================== UVs

FACES = cb.FACES


def assign_face_uvs(cubes, packer):
    """Per-face UVs for every new box at its paint's rho (texture px per model unit); geo units = px / RES. All
    faces packed together, tallest first."""
    faces = []
    for c in cubes:
        rho = c['_paint'].get('rho', 2)
        rho_ns = c['_paint'].get('rho_ns', rho)
        sx, sy, sz = c['size']
        dims = {'north': (sx, sy), 'south': (sx, sy), 'east': (sz, sy), 'west': (sz, sy), 'up': (sx, sz),
                'down': (sx, sz)}
        c['uv'] = {}
        for f in FACES:
            a, b = dims[f]
            r = rho_ns if f in ('north', 'south') else rho
            r = c['_paint'].get('face_rho', {}).get(f, r)
            w = max(1, int(math.ceil(a * r - 0.25)))
            h = max(1, int(math.ceil(b * r - 0.25)))
            faces.append((h, w, len(faces), c, f))
    for h, w, _, c, f in sorted(faces, key=lambda e: (-e[0], -e[1], e[2])):
        x, y = packer.take(w, h)
        c['uv'][f] = {'uv': [x / RES, y / RES], 'uv_size': [w / RES, h / RES]}
    for c in cubes:
        c['uv'] = {f: c['uv'][f] for f in FACES}


# ======================================================================== painting

GOLD = np.array((236, 180, 52.0))
GOLD_HI = np.array((255, 226, 114.0))
GOLD_DK = np.array((170, 110, 22.0))
DORSAL = np.array((226, 150, 34.0))
BELLY = np.array((252, 226, 158.0))
SHEEN = np.array((255, 251, 218.0))
RAMPS = {   # root -> tip
    'horn': [(0.0, (214, 160, 52)), (0.15, (228, 194, 118)), (0.4, (240, 224, 178)), (0.75, (246, 238, 210)),
             (1.0, (252, 248, 232))],
    'frill': [(0.0, (226, 164, 50)), (0.28, (240, 152, 106)), (0.6, (238, 124, 138)), (1.0, (252, 206, 214))],
    'gold': [(0.0, (218, 154, 36)), (0.5, (242, 194, 74)), (1.0, (255, 228, 138))],
    'gspike': [(0.0, (218, 154, 36)), (0.55, (248, 206, 98)), (0.85, (253, 226, 154)), (1.0, (246, 176, 166))],
}
TOOTH = [(0.0, (234, 224, 194)), (0.4, (247, 242, 226)), (1.0, (255, 253, 247))]
CLAW = np.array((240, 232, 206.0))
MOUTH = np.array((188, 70, 82.0))
MOUTH_DK = np.array((104, 28, 40.0))
GUM = np.array((222, 112, 120.0))
TONGUE = np.array((214, 96, 110.0))
GLOW_SKIN = 0.3          # how much of the hide's colour glows (he shines a little even in the dark)
GLOW_HORN = 0.08
GLINT_GLOW = 0.6
HEAD_PARTS = ('head', 'skull', 'jaw', 'palate', 'jawfloor', 'throat')


def skin_colour(pos, nrm, part='body'):
    """Bright gold scales: lighter domed centres, darker gaps, a deeper gold along the back, a pale belly with
    plates across it. pos, nrm: (k,3) model space."""
    pos = np.atleast_2d(pos)
    nrm = np.atleast_2d(nrm)
    ny = nrm[:, 1]
    scale = 0.8 if part in HEAD_PARTS else (1.0 if part in ('neck', 'belly') else (1.1 if part == 'tail' else 1.3))
    d1, d2 = worley(pos, scale, 21)
    edge = smooth(0.0, 0.22, d2 - d1)
    bump = 1 - smooth(0.0, 0.8, d1)
    patch = fbm(pos, 14.0, 3)
    col = mix(GOLD, GOLD_HI, 0.55 * bump * (0.55 + 0.6 * patch))
    col = mix(GOLD_DK, col, 0.5 + 0.5 * edge)
    col = mix(col, DORSAL, 0.4 * smooth(0.3, 0.9, ny) * smooth(0.35, 0.75, fbm(pos, 10.0, 8)))
    belly = smooth(-0.3, -0.9, ny)
    plates = 0.5 + 0.5 * np.cos(pos[:, 2] * 2 * math.pi / 1.9)
    bcol = mix(BELLY * 0.86, BELLY, smooth(0.15, 0.6, plates))
    col = mix(col, bcol, belly * 0.85)
    return col * (0.93 + 0.14 * fbm(pos, 5.0, 11))[:, None]


def glints(pos):
    """0..1: sparkles on the centres of some scales, the gold catching the light."""
    d1, _ = worley(pos, 0.9, 77)
    h = noise3(pos, 0.5, 91)
    return smooth(0.72, 0.84, h) * (1 - smooth(0.12, 0.32, d1))


def shine(col, pos, glow_k=GLOW_SKIN):
    """The hide's colour with its glints, and its glow (RGBA)."""
    g = glints(pos)
    col = mix(col, SHEEN, 0.85 * g)
    gl = np.zeros((len(pos), 4))
    gl[:, :3] = np.clip(col * glow_k + SHEEN * GLINT_GLOW * g[:, None], 0, 255)
    gl[:, 3] = 255
    return col, gl


def paint_horn_texels(info, pos, n_face, along_t, rng):
    t = along_t
    if info['kind'] == 'tooth':
        return ramp(TOOTH, t) * (1 + rng.normal(0, 0.02, len(t)))[:, None]
    col = ramp(RAMPS[info['ramp']], t)
    if info.get('flat'):
        # a frond blade: lighter down its middle (a quill), the tip a shade paler
        v = pos - np.array(info['seg_c'])
        u = np.abs(v @ np.array(info['seg_b']))
        quill = 1 - smooth(0.05, 0.25, u)
        return mix(col, np.array((255, 232, 170.0)), 0.45 * quill) * (0.95 + 0.1 * fbm(pos * 3, 2.0, 17))[:, None]
    c = np.array(info['seg_c'])
    nn = np.array(info['seg_n'])
    bb = np.array(info['seg_b'])
    v = pos - c
    ang = np.arctan2(v @ bb, v @ nn)
    s_units = t * info['length']
    ring = 0.5 + 0.5 * np.cos(s_units * 2 * math.pi / 0.62 + 0.6 * np.sin(ang * 2))
    ring_w = 0.1 * (1 - smooth(0.15, 0.6, t))
    gro = 0.5 + 0.5 * np.cos(ang * 9 + 1.7 * np.sin(s_units * 0.9 + info['side']) + 3.0 * fbm(pos, 3.0, 5))
    gro_w = 0.08 * smooth(0.05, 0.3, t)
    wear = fbm(pos * 3.0, 2.0, 17)
    f = (1 - ring_w * (1 - ring)) * (1 - gro_w * (1 - gro)) * (0.95 + 0.1 * wear)
    col = col * f[:, None]
    tb = info.get('root_blend')
    if tb is None:
        tb = min(0.35, 1.3 * info['w0'] / max(info['length'], 1e-6))
    wskin = 1 - smooth(0.1 * tb, tb, t) if tb > 0 else np.zeros_like(t)
    col = mix(col, skin_colour(pos, np.repeat(n_face[None], len(t), 0), 'skull'), wskin)
    return col * (1 + rng.normal(0, 0.015, len(t)))[:, None]


def paint_scale_texels(info, pos, n_face):
    """A gold scale plate: a domed, rounded scale with a lighter keel and rim, darker gaps at its corners; belly
    plates smooth and pale with a seam in front."""
    k = len(pos)
    base = skin_colour(pos, np.repeat(n_face[None], k, 0), info['part'])
    if float(n_face @ np.array(info['seg_n'])) < 0.6:
        return base * 0.75
    v = pos - np.array(info['seg_c'])
    u = np.abs(v @ np.array(info['seg_b'])) / (info['w'] / 2)
    s = (v @ np.array(info['seg_d'])) / (info['l'] / 2)
    grain = fbm(pos * 2.0, 1.0, 41)
    if info['part'] == 'belly':
        col = mix(base, BELLY, 0.5 + 0.25 * grain)
        col = col * (1 - 0.3 * smooth(-0.55, -0.95, s))[:, None]
        col = col * (1 - 0.18 * smooth(0.8, 1.0, u))[:, None]
        return col
    ua = (v @ np.array(info['seg_b'])) / (info['w'] / 2)
    up = float(np.array(info['seg_b'])[1]) * ua
    so = (s - 0.12) / 0.95
    r = (np.abs(ua) ** 2.4 + np.abs(so) ** 2.4) ** (1 / 2.4)
    body = 1 - smooth(0.8, 0.97, r)
    keel = (1 - smooth(0.0, 0.3, u)) * smooth(-0.4, 0.4, s) * (1 - smooth(0.7, 0.9, r))
    dome = np.clip(1 - r ** 2, 0, 1) * (0.55 + 0.45 * np.clip(up * 1.4, -1, 1))
    rim = smooth(0.62, 0.74, r) * (1 - smooth(0.76, 0.84, r)) * smooth(0.1, 0.6, so)
    col = mix(base, GOLD_HI * 1.04, np.clip(0.45 * keel + 0.4 * dome + 0.3 * rim + 0.12 * (grain - 0.5), 0, 1))
    return mix(GOLD_DK * 0.85, col, 0.2 + 0.8 * body)


def mouth_texels(pos, n, part):
    """Inside of the mouth: a pink palate and floor with ridges across them, a dark throat, pink gums along the
    lips (the lower lip's groove, where the teeth stand, is all gum)."""
    k = len(pos)
    ridge = 0.5 + 0.5 * np.cos(pos[:, 2] * 2 * math.pi / 0.85 + 2.0 * fbm(pos * 1.5, 1.0, 51))
    if part == 'palate' and n[1] < -0.7 and pos[:, 2].mean() > JAW_FRONT or part == 'jawfloor' and n[1] > 0.7:
        sec = head_section if part == 'palate' else jaw_section
        W = np.array([sec(z)['W'] for z in pos[:, 2]])
        edge = smooth(0.55, 0.1, W - np.abs(pos[:, 0]))
        deep = smooth(-76.0, -66.0, pos[:, 2])
        col = mix(MOUTH_DK, MOUTH, (0.5 + 0.4 * ridge) * (1 - 0.55 * deep))
        return mix(col, GUM, 0.7 * edge)
    if part == 'throat' and n[2] < -0.7:
        # the back of the open mouth, inside the lips; below and beside it the throat's skin
        r = np.hypot(pos[:, 0] / 3.0, (pos[:, 1] - 32.9) / 2.0)
        inner = mix(np.array((40.0, 8, 12)), MOUTH_DK, smooth(0.2, 0.9, r) * (0.7 + 0.3 * ridge))
        skin = skin_colour(pos, np.repeat(n[None], k, 0), 'throat')
        return mix(inner, skin, smooth(0.95, 1.05, r))
    if part == 'jawfloor' and abs(n[0]) > 0.7:
        return mix(GUM * 0.78, GUM, smooth(32.8, 34.4, pos[:, 1])) * (0.92 + 0.1 * ridge)[:, None]
    if part == 'palate' and abs(n[0]) > 0.7:
        gum = smooth(LIP_UP + 0.42, LIP_UP + 0.12, pos[:, 1])
        if not gum.any():
            return None
        base = skin_colour(pos, np.repeat(n[None], k, 0), 'head')
        return mix(base, mix(MOUTH_DK, GUM, 0.55 + 0.3 * ridge), gum)
    return None


def nostril_dark(pos, col):
    if NOSTRIL is None:
        return col
    q = pos.copy()
    q[:, 0] = np.abs(q[:, 0])
    r = np.linalg.norm((q - np.array(NOSTRIL)) / [1.0, 1.0, 1.5], axis=1)
    return mix(col, np.array((92.0, 50, 14)), smooth(0.45, 0.2, r))


# the eye, Minecraft style: a few big square pixels (EYE_BLOCK texels each) of blue with a dark pupil, front
# (toward the snout) to back, top row first. B bright, G blue, D dark blue, P the pupil
EYE_LAYOUT = ('DBPG', 'DGPD')
EYE_BLOCK = 5
EYE_COLOURS = {'B': (168, 228, 255), 'G': (64, 150, 240), 'D': (28, 78, 176), 'P': (10, 14, 34)}


def paint_eye_box(img, glow, c):
    info = c['_paint']
    side = info['side']

    def index(v):
        u = np.unique(np.round(v, 4))
        step = float(np.min(np.diff(u))) if len(u) > 1 else 1.0
        return np.round((v - v.min()) / step).astype(int), len(u)

    for X, Y, pos, n in cb.box_texels(c, 1024, RES):
        if n[0] * side < 0.9:
            img[Y, X, 3] = 0
            continue
        iz, nz_ = index(pos[:, 2])
        iy, ny_ = index(pos[:, 1])
        iy = ny_ - 1 - iy
        rows, cols = len(EYE_LAYOUT), len(EYE_LAYOUT[0])
        bz = np.floor_divide(iz - (nz_ - cols * EYE_BLOCK) // 2, EYE_BLOCK)
        by = np.floor_divide(iy - (ny_ - rows * EYE_BLOCK) // 2, EYE_BLOCK)
        inside = (bz >= 0) & (bz < cols) & (by >= 0) & (by < rows)
        col = np.zeros((len(X), 3))
        key = np.array([EYE_LAYOUT[r][q] if ok else ' ' for r, q, ok in zip(by, bz, inside)])
        for k, rgb in EYE_COLOURS.items():
            col[key == k] = rgb
        img[Y, X, :3] = col
        img[Y, X, 3] = np.where(inside, 255, 0)
        gl = np.zeros((len(X), 4))
        lit = inside & (key != 'P')
        gl[lit, :3] = col[lit]
        gl[lit, 3] = 255
        glow[Y, X] = np.maximum(glow[Y, X], gl)


def paint_new(img, glow, cubes, rng):
    for c in cubes:
        info = c['_paint']
        if info['kind'] == 'eye':
            paint_eye_box(img, glow, c)
            continue
        for X, Y, pos, n in cb.box_texels(c, 1024, RES):
            gl = None
            if info['kind'] == 'skin':
                part = info.get('part', 'skull')
                col = mouth_texels(pos, n, part)
                if col is None:
                    col = skin_colour(pos, np.repeat(n[None], len(X), 0), part)
                    if part in ('skull', 'palate'):
                        col = nostril_dark(pos, col)
                    col, gl = shine(col, pos)
            elif info['kind'] == 'scale':
                col, gl = shine(paint_scale_texels(info, pos, n), pos)
            else:
                d = np.array(info.get('seg_d', [0, 0, 1]))
                cc = np.array(info.get('seg_c', pos.mean(0)))
                if info['kind'] == 'flare':
                    t = np.zeros(len(X))
                else:
                    sl = (pos - cc) @ d
                    half = c['size'][2] / 2
                    t = info['t0'] + (info['t1'] - info['t0']) * np.clip((sl + half) / (2 * half), 0, 1)
                col = paint_horn_texels(info, pos, n, t, rng)
                if info['kind'] in ('horn', 'tooth') and not info.get('flat'):
                    v = pos - cc
                    radial = v - np.outer(v @ d, d)
                    rl = np.linalg.norm(radial, axis=1, keepdims=True)
                    radial = np.where(rl > 1e-6, radial / np.maximum(rl, 1e-6), n)
                    f = np.clip((mc_shade(radial) / mc_shade(n[None])[0]) ** 0.5, 0.75, 1.3)
                    col = col * f[:, None]
                if info['kind'] != 'tooth':
                    gl = np.zeros((len(X), 4))
                    gl[:, :3] = np.clip(col * (GLOW_HORN if info.get('ramp') == 'horn' else GLOW_SKIN), 0, 255)
                    gl[:, 3] = 255
            img[Y, X, :3] = np.clip(col, 0, 255)
            img[Y, X, 3] = 255
            if gl is not None:
                glow[Y, X] = gl


# ---------------------------------------------------------------- old boxes (legs, claws, wing bones, tongue)

def old_part(bone, c):
    if bone.endswith('_membrane') or bone in SADDLE_BONES:
        return None
    if bone.startswith('tongue'):
        return 'tongue'
    if bone[:-1] in ('Legright', 'Legleft') and bone[-1] in '5678':
        return 'claw' if min(c['size']) == 0 else 'toe'
    if bone in ('leftwing14', 'rightwing14'):
        return 'claw' if min(c['size']) == 0 else 'wingarm'
    if bone.startswith(('rightwing', 'leftwing')):
        return 'wingarm'
    if bone.startswith(('Legright', 'Legleft')):
        return 'leg'
    return None


SADDLE_BONES = set()


def repaint_old(geo, big, orig_big, glow):
    """Repaint the kept old boxes from their 3D position: the legs and wing bones gold, the claws ivory (their
    cut-out shape kept), the tongue pink."""
    g = geo['minecraft:geometry'][0]
    W = gr.bone_transforms(g['bones'])
    o = orig_big.astype(float)
    for bn in g['bones']:
        M = W[bn['name']]
        for c in bn.get('cubes', []):
            if '_paint' in c:
                continue
            part = old_part(bn['name'], c)
            if part is None:
                continue
            Rc = np.eye(4)
            if c.get('rotation'):
                p = gr.jpt(c.get('pivot', [0, 0, 0]))
                R = gr.bed_rot(c['rotation'])
                Rc[:3, :3] = R
                Rc[:3, 3] = p - R @ p
            T = M @ Rc
            for P, UV in gr.cube_quads(c, 1024, 1024):
                Pw = (T[:3, :3] @ P.T).T + T[:3, 3]
                ua, va = UV[0] * TEX
                w, h = (UV[1][0] - UV[0][0]) * TEX, (UV[3][1] - UV[0][1]) * TEX
                if abs(w) < 0.5 or abs(h) < 0.5:
                    continue
                x0, x1 = sorted((ua, ua + w))
                y0, y1 = sorted((va, va + h))
                xs = np.arange(max(0, int(round(x0))), min(TEX, int(round(x1))))
                ys = np.arange(max(0, int(round(y0))), min(TEX, int(round(y1))))
                if not len(xs) or not len(ys):
                    continue
                X, Y = np.meshgrid(xs, ys)
                s = (X + 0.5 - ua) / w
                t = (Y + 0.5 - va) / h
                pos = ((1 - s)[..., None] * (1 - t)[..., None] * Pw[0] + s[..., None] * (1 - t)[..., None] * Pw[1]
                       + s[..., None] * t[..., None] * Pw[2] + (1 - s)[..., None] * t[..., None] * Pw[3])
                pos = pos.reshape(-1, 3) * [-1, 1, 1]
                X, Y = X.ravel(), Y.ravel()
                n = np.cross(Pw[1] - Pw[0], Pw[3] - Pw[0])
                if np.linalg.norm(n) < 1e-9:
                    continue
                n = n / np.linalg.norm(n) * [-1, 1, 1]
                al = o[Y, X, 3]
                lum = (0.299 * o[Y, X, 0] + 0.587 * o[Y, X, 1] + 0.114 * o[Y, X, 2]) / 255.0
                N = np.repeat(n[None], len(X), 0)
                gl = None
                if part == 'claw':
                    col = CLAW[None] * (0.86 + 0.2 * lum)[:, None]
                elif part == 'tongue':
                    col = TONGUE[None] * (0.8 + 0.4 * lum)[:, None]
                else:
                    col = skin_colour(pos, N, 'body' if part != 'wingarm' else 'neck')
                    if part == 'wingarm':
                        col = mix(col, GOLD_HI, 0.25)
                    col, gl = shine(col, pos)
                big[Y, X, :3] = np.clip(col, 0, 255)
                big[Y, X, 3] = al if part == 'claw' else 255
                if gl is not None:
                    gl[:, 3] = np.where(big[Y, X, 3] > 0, 255, 0)
                    glow[Y, X] = gl


# ======================================================================== wing membranes

# the veins: grown by space colonisation on the membrane layout (from cannibal_build 0.22.15)
MEMBRANE_TEX = 1024         # the membrane texture's size (the wing is about 1000 px across)
VEIN_LIFT = 6.0             # how much lighter a vein's crest is than the leather (levels of 255)
VEIN_RELIEF = 5.0           # light and shade across its flanks (levels)
VEIN_SOFT = 2.4             # how blurred the thickest vein is (px at 1024; the tips: 0.6)
VEIN_FADE = 0.6             # the faintest a vein gets where it fades along its length (1: never fades)
VEIN_ATTR = 0.018           # mean spacing of the points that draw the veins out (more: fewer, longer veins)
VEIN_REACH = 0.008          # a point is reached (and stops drawing) this near a vein
VEIN_ROOTS = (0.04, 0.12)   # random gaps between the veins' roots along a bone
VEIN_STEP = 0.004           # growth step (texture units)
VEIN_PRUNE = 0.04           # twigs shorter than this are cut
VEIN_TAPER = 0.22           # a vein is full width this far (of vein) from its farthest tip


def wing_veins(layout, N, seed=9):
    """Height (N x N, 0..1) of the veins under the membrane, and its slope toward the light (for the relief)."""
    from scipy import ndimage
    from scipy.spatial import cKDTree
    from PIL import ImageDraw
    rng = np.random.default_rng(seed)
    pts = lambda a: np.array(a, float).reshape(-1, 2)
    fingers = [pts(layout[i]) for i in range(4)]
    arm, flank, trail = pts(layout[4]), pts(layout[5]), pts(layout[6])
    edges = [pts(layout[7 + i]) for i in range(3)]

    def near_end(line, p):
        return line if np.linalg.norm(line[0] - p) < np.linalg.norm(line[-1] - p) else line[::-1]

    def near_on(P, line):
        best = np.full(len(P), np.inf)
        q = np.zeros_like(P)
        for a, b in zip(line[:-1], line[1:]):
            ab = b - a
            t = np.clip(((P - a) @ ab) / max(ab @ ab, 1e-12), 0, 1)
            c = a + t[:, None] * ab
            d = np.linalg.norm(P - c, axis=1)
            m = d < best
            best = np.where(m, d, best)
            q[m] = c[m]
        return best, q

    # the panels (outline, trailing edge, wrist) and the bones the veins leave (line, share of places used)
    panels, bones = [], []
    for i in range(3):
        e = near_end(edges[i], fingers[i][1])
        panels.append((np.vstack([fingers[i][0], e, fingers[i + 1][0]]), e, fingers[i][0]))
        bones.append([(np.vstack([fingers[i][0], e[0]]), 1.0), (np.vstack([fingers[i + 1][0], e[-1]]), 0.55)])
    a = near_end(arm, fingers[3][0])
    f = near_end(flank, a[-1])
    t = near_end(trail, f[-1])
    panels.append((np.vstack([a, f, t]), t, None))
    bones.append([(a, 1.0), (np.vstack([fingers[3][0], t[-1]]), 0.4)])
    R = 2048
    pid = Image.new('L', (R, R), 255)
    draw = ImageDraw.Draw(pid)
    for k, (poly, _, _) in enumerate(panels):
        draw.polygon([tuple(x) for x in poly * R], fill=k)
    PID = np.array(pid)
    INSIDE = [ndimage.distance_transform_edt(PID == k) / R for k in range(4)]

    def look(img, P):
        return img[np.clip((P[:, 1] * R).astype(int), 0, R - 1), np.clip((P[:, 0] * R).astype(int), 0, R - 1)]

    def flow(P, k):
        """the way the veins lean: out toward the trailing edge (in a finger panel, also away from the wrist)"""
        _, q = near_on(P, panels[k][1])
        v = q - P
        v /= np.linalg.norm(v, axis=1, keepdims=True) + 1e-9
        if panels[k][2] is not None:
            r = P - panels[k][2]
            v = 0.45 * v + 0.55 * r / (np.linalg.norm(r, axis=1, keepdims=True) + 1e-9)
        return v / (np.linalg.norm(v, axis=1, keepdims=True) + 1e-9)

    # scattered points (clear of the panel's sides and of its trailing edge), and roots at random along the bones
    nodes, parent, npan, ndir, A, AK = [], [], [], [], [], []
    for k, (poly, trailing, _) in enumerate(panels):
        lo, hi = poly.min(0), poly.max(0)
        P = lo + rng.uniform(0, 1, (int((hi - lo).prod() / VEIN_ATTR ** 2 * 1.3), 2)) * (hi - lo)
        P = P[(look(PID, P) == k) & (look(INSIDE[k], P) > 0.006)]
        P = P[near_on(P, trailing)[0] > 0.018]
        A.append(P)
        AK.append(np.full(len(P), k))
        cen = poly.mean(0)
        for line, share in bones[k]:
            cum = np.concatenate([[0], np.cumsum(np.linalg.norm(np.diff(line, axis=0), axis=1))])
            s = rng.uniform(0.02, 0.06)
            while s < cum[-1] - 0.05:
                if rng.uniform() < share:
                    j = min(max(np.searchsorted(cum, s) - 1, 0), len(line) - 2)
                    p = line[j] + (s - cum[j]) / (cum[j + 1] - cum[j]) * (line[j + 1] - line[j])
                    d = (line[j + 1] - line[j]) / np.linalg.norm(line[j + 1] - line[j])
                    n = np.array([-d[1], d[0]])
                    n = n if (cen - p) @ n >= 0 else -n
                    nodes.append(p + n * 0.002)
                    parent.append(-1)
                    npan.append(k)
                    ndir.append(n)
                s += rng.uniform(*VEIN_ROOTS)
    A, AK = np.vstack(A), np.concatenate(AK)
    # grow: every point draws the nearest vein of its panel a step toward it, until all are reached. A point its
    # vein cannot get nearer to (the step it asks for is one the vein has taken already) is given up.
    last = {}
    for _ in range(1500):
        if not len(A):
            break
        NP, NK = np.array(nodes), np.array(npan)
        pull, who = {}, {}
        for k in range(4):
            sel, nsel = np.where(AK == k)[0], np.where(NK == k)[0]
            if len(sel) and len(nsel):
                d, j = cKDTree(NP[nsel]).query(A[sel])
                for ai, dd, jj in zip(sel, d, j):
                    pull.setdefault(nsel[jj], []).append((A[ai] - NP[nsel[jj]]) / max(dd, 1e-9))
                    who.setdefault(nsel[jj], []).append(ai)
        grew, stuck = 0, []
        for i, vs in pull.items():
            v = np.mean(vs, 0)
            v = v / (np.linalg.norm(v) + 1e-9) + 0.25 * flow(NP[i][None], npan[i])[0] + 0.5 * ndir[i]
            v /= np.linalg.norm(v) + 1e-9
            p = NP[i] + v * VEIN_STEP
            if i in last and np.linalg.norm(last[i] - p) < 1e-9:
                stuck += who[i]
            elif look(PID, p[None])[0] == npan[i]:
                last[i] = p
                nodes.append(p)
                parent.append(i)
                npan.append(npan[i])
                ndir.append(v)
                grew += 1
        if not grew:
            break
        keep = cKDTree(np.array(nodes)).query(A)[0] > VEIN_REACH
        keep[stuck] = False
        A, AK = A[keep], AK[keep]
    n = len(nodes)
    NP = np.array(nodes)
    kids = [[] for _ in range(n)]
    for i, pa in enumerate(parent):
        if pa >= 0:
            kids[pa].append(i)
    alive = np.ones(n, bool)
    for i in range(n):                  # cut the short twigs
        if kids[i] or parent[i] < 0:
            continue
        chain, j = [i], parent[i]
        while j >= 0 and len(kids[j]) == 1 and parent[j] >= 0:
            chain.append(j)
            j = parent[j]
        if j >= 0 and len(kids[j]) > 1 and len(chain) * VEIN_STEP < VEIN_PRUNE:
            alive[chain] = False
            kids[j].remove(chain[-1])
    down = np.zeros(n)                  # the length of vein beyond each point, to its farthest tip
    for i in range(n - 1, -1, -1):
        down[i] = max((down[c] + VEIN_STEP for c in kids[i]), default=0.0)
    w = np.clip(down / VEIN_TAPER, 0, 1) ** 0.7
    for _ in range(4):                  # smooth out the growth steps
        Q = NP.copy()
        for i in range(n):
            if parent[i] >= 0 and len(kids[i]) == 1:
                Q[i] = 0.25 * NP[parent[i]] + 0.5 * NP[i] + 0.25 * NP[kids[i][0]]
        NP = Q
    # the relief: a soft ridge along each vein, wider and higher where it is thick
    H = np.zeros((N, N))
    sc = N / 1024.0
    for i in range(n):
        if parent[i] < 0 or not alive[i]:
            continue
        sig = (0.6 + VEIN_SOFT * w[i]) * sc
        P0, P1 = NP[parent[i]] * N, NP[i] * N
        lo = np.clip(np.floor(np.minimum(P0, P1) - 3 * sig - 1).astype(int), 0, N - 1)
        hi = np.clip(np.ceil(np.maximum(P0, P1) + 3 * sig + 1).astype(int), 0, N - 1)
        ys, xs = np.mgrid[lo[1]:hi[1] + 1, lo[0]:hi[0] + 1]
        X = np.stack([xs + 0.5, ys + 0.5], -1)
        ab = P1 - P0
        tt = np.clip(((X - P0) @ ab) / max(ab @ ab, 1e-9), 0, 1)
        dd = np.linalg.norm(X - (P0 + tt[..., None] * ab), axis=-1)
        sub = H[lo[1]:hi[1] + 1, lo[0]:hi[0] + 1]
        np.maximum(sub, w[i] ** 0.7 * np.exp(-0.5 * (dd / sig) ** 2), out=sub)
    g = ndimage.zoom(ndimage.gaussian_filter(rng.normal(0, 1, (N // 16, N // 16)), 2.5), 16, order=1)
    g = (g - g.min()) / (g.max() - g.min())
    H = ndimage.gaussian_filter(H * (VEIN_FADE + (1 - VEIN_FADE) * g), 0.7 * sc)
    gy, gx = np.gradient(H)
    return H, -(gx * 0.45 + gy * 0.9) * 2.5 / sc       # lit from the leading edge


PEACH = np.array((252, 204, 128.0))       # near the arm and the fingers: the sun through the thin skin
ROSE = np.array((238, 144, 152.0))
DEEP_ROSE = np.array((214, 100, 132.0))   # toward the trailing edge
SUNLIT = np.array((255, 220, 160.0))      # sunlit blotches
VEIN = np.array((255, 228, 142.0))
VEIN_GLOW = np.array((255, 196, 86.0))


def membrane_fields(layout, N):
    """Distance (texture units) of every texel from the wing's bones (fingers and arm) and from its trailing edges."""
    from scipy import ndimage
    from PIL import ImageDraw
    pts = lambda a: [tuple(p) for p in np.array(a, float).reshape(-1, 2) * N]
    bones = Image.new('L', (N, N), 0)
    d = ImageDraw.Draw(bones)
    for i in range(5):
        d.line(pts(layout[i]), fill=255, width=3)
    edges = Image.new('L', (N, N), 0)
    d = ImageDraw.Draw(edges)
    for i in (6, 7, 8, 9):
        d.line(pts(layout[i]), fill=255, width=3)
    db = ndimage.distance_transform_edt(np.array(bones) == 0) / N
    de = ndimage.distance_transform_edt(np.array(edges) == 0) / N
    return db, de


def paint_membrane(N, layout, seed=3):
    """The membranes (picture 4): rose pink, peach-gold near the arm and the fingers where the sun shines through,
    a deeper rose along the trailing edge, sunlit blotches, golden veins. Returns (texture, glow)."""
    from scipy import ndimage
    rng = np.random.default_rng(seed)
    db, de = membrane_fields(layout, N)
    col = mix(PEACH, ROSE, smooth(0.0, 0.1, db))
    col = mix(col, DEEP_ROSE, 0.6 * smooth(0.07, 0.0, de))
    blot = ndimage.gaussian_filter(rng.normal(0, 1, (N, N)), 14)
    blot = (blot - blot.mean()) / blot.std()
    col = mix(col, SUNLIT, 0.35 * smooth(0.6, 1.8, blot))
    grain = ndimage.gaussian_filter(rng.normal(0, 1.0, (N, N)), 0.7) * 2.5
    H, light = wing_veins(layout, N)
    hv = np.clip(H * 1.4, 0, 1)
    col = mix(col, VEIN, 0.85 * hv) + (grain + VEIN_RELIEF * light)[..., None]
    out = np.zeros((N, N, 4))
    out[..., :3] = np.clip(col, 0, 255)
    out[..., 3] = 255
    gl = np.zeros((N, N, 4))
    gl[..., :3] = np.clip(VEIN_GLOW[None, None] * (0.65 * hv)[..., None] + col * 0.04, 0, 255)
    gl[..., 3] = 255
    return (Image.fromarray(np.round(out).astype(np.uint8), 'RGBA'),
            Image.fromarray(np.round(gl).astype(np.uint8), 'RGBA'))


# ======================================================================== the kept boxes

STRUT_STUB = 4.0


def fix_original(by):
    # the tongue lies flat on the floor of the jaw, the fork just behind the front teeth (cannibal_build)
    for name, origin in (('tongue', [-1, LIP_LOW + 0.12, -78.2]), ('tongue2', [-1.5, LIP_LOW + 0.18, -81.6])):
        t = by[name]
        t['rotation'] = [0, 0, 0]
        c = t['cubes'][0]
        c['origin'] = origin
        c.pop('rotation', None)
        c.pop('pivot', None)
    # the lower jaw opens about the back of the mouth
    by['jaw']['pivot'] = list(JAW_HINGE)
    for side in ('left', 'right'):
        for bn in ('wing9', 'wing13'):
            by[side + bn]['cubes'][0]['inflate'] = 0.03
    # the wing's spare strut is no finger of the membrane: cut to a stub at the hand (cannibal_build)
    for side, s in (('left', 1), ('right', -1)):
        c = by[side + 'wing10']['cubes'][0]
        assert c['size'][0] == 98 and abs(c['rotation'][1]) == 100
        if s < 0:
            c['origin'][0] += c['size'][0] - STRUT_STUB
        for face in ('north', 'south', 'up', 'down'):
            u = c['uv'][face]['uv_size']
            u[0] = math.copysign(STRUT_STUB, u[0])
        c['size'][0] = STRUT_STUB


def rect_of(UV):
    u0, u1 = sorted((UV[:, 0].min() * TEX, UV[:, 0].max() * TEX))
    v0, v1 = sorted((UV[:, 1].min() * TEX, UV[:, 1].max() * TEX))
    return max(0, int(math.floor(v0))), int(math.ceil(v1)), max(0, int(math.floor(u0))), int(math.ceil(u1))


# ======================================================================== main

def main():
    global NECK_JOINTS
    gin, tin, lin, out_dir = sys.argv[1:5]
    os.makedirs(out_dir, exist_ok=True)
    geo = json.load(open(gin))
    g = geo['minecraft:geometry'][0]
    bones = g['bones']
    by = {b['name']: b for b in bones}
    NECK_JOINTS = (by['Neck4']['pivot'][2], by['Neck2']['pivot'][2])
    roots = {'Saddle', 'SaddleNeck', 'SaddleLB', 'SaddleTail', 'BagL', 'BagR'}
    grown = True
    while grown:
        grown = False
        for b in bones:
            if b.get('parent') in roots and b['name'] not in roots:
                roots.add(b['name'])
                grown = True
    SADDLE_BONES.update(roots)
    fix_original(by)
    removed = 0
    for bn, idx in DROP.items():
        cubes = by[bn].get('cubes', [])
        assert max(idx) < len(cubes), bn
        by[bn]['cubes'] = [c for i, c in enumerate(cubes) if i not in idx]
        removed += len(cubes) - len(by[bn]['cubes'])
    SPIKES.clear()
    head_spikes()
    body_spikes()
    new = []
    new += head_boxes()
    new += eye_boxes()
    for side in (1, -1):
        for spec in HORNS:
            if spec.get('center') and side < 0:
                continue
            for c in cb.build_horn(spec, side):
                new.append((spec['bone'], c))
        new += fang_boxes(side)
    new += neck_boxes(np.random.default_rng(11))
    new += torso_boxes()
    new += tail_boxes()
    new += frond_boxes()
    k = 0
    for sp in SPIKES:
        for side in ((1, -1) if sp['mirror'] else (1,)):
            for c in cb.build_spike(sp, side, k):
                new.append((sp['bone'], c))
            k += 1
    # texture: the kept boxes keep their places (and, but for the ones repainted, their pixels); everything else
    # is free for the new boxes
    orig = Image.open(tin).convert('RGBA')
    assert orig.size == (1024, 1024)
    big0 = np.asarray(orig.resize((TEX, TEX), Image.NEAREST)).copy()
    big = np.zeros_like(big0)
    used = np.zeros((TEX, TEX), bool)
    for bn in bones:
        for c in bn.get('cubes', []):
            for _, UV in gr.cube_quads(c, 1024, 1024):
                y0, y1, x0, x1 = rect_of(UV)
                used[y0:y1, x0:x1] = True
                big[y0:y1, x0:x1] = big0[y0:y1, x0:x1]
    glow = np.zeros_like(big)
    repaint_old(geo, big, big0, glow)
    packer = cb.Packer(cb.free_areas(used))
    cubes = [c for _, c in new]
    assign_face_uvs(cubes, packer)
    paint_new(big, glow, cubes, np.random.default_rng(7))
    for bone, c in new:
        c.pop('_paint')
        by[bone].setdefault('cubes', []).append(c)
    out = out_dir.rstrip('/') + '/'
    json.dump(geo, open(out + 'sunfyre.geo.json', 'w'), separators=(',', ':'))
    Image.fromarray(big, 'RGBA').save(out + 'sunfyre.png', optimize=True)
    Image.fromarray(glow.astype(np.uint8), 'RGBA').save(out + 'sunfyre_glow.png', optimize=True)
    mem, mglow = paint_membrane(MEMBRANE_TEX, json.load(open(lin)))
    mem.save(out + 'sunfyre_wing_membrane.png', optimize=True)
    mglow.save(out + 'sunfyre_wing_membrane_glow.png', optimize=True)
    total = sum(len(b.get('cubes', [])) for b in bones)
    print(f'removed {removed} old boxes, added {len(new)} ({k} spikes); total {total} boxes; '
          f'texture rows used up to y={packer.y + packer.row} (area {packer.ai + 1}/{len(packer.areas)})')


if __name__ == '__main__':
    main()
