#!/usr/bin/env python3
"""Rebuild the Cannibal (caraxes:cannibal): his horns after the reference art, a heavier demon skull, a thick
armoured neck with a crest of spikes, a fanged grin, a coal-black repaint, glowing green eyes.

usage: cannibal_build.py <orig.geo.json> <orig.png> <orig_membrane.png> <out_dir> [<map.json>]

writes into <out_dir>: cannibal.geo.json, cannibal.png (2048 x 2048), cannibal_wing_membrane.png, cannibal_glow.png

The geometry keeps texture_width/height 1024. The texture is stored at twice that size (2048 x 2048): the game
maps UVs as a fraction of texture_width, so every old box keeps its look (each old texel becomes 2 x 2 pixels)
and the new boxes get per-face UVs at up to 6 pixels per model unit, in half-texel steps. That is the detail on
the horns: growth rings, grooves and wear along each horn, painted pixel by pixel from where it sits.

Model space: Bedrock units, front = -z, up = +y. None of the head and neck bones are rotated in the rest pose, so
every coordinate here is plain model space. The dragon's left side is +x; everything is built on the left side
and mirrored.

What it does
  * removes the old horns, fins and the flat crest planes of the head (drogon2 cubes 0-16, 21-28), the original
    flat tooth strips (drogon2 29-32, jaw 4-7) and the whole old neck: its three stepped boxes and its flat spike
    planes (Neck, Neck2, Neck4, neckfins1-3)
  * adds bone to the skull (head bone drogon2): a back-of-skull crown, cheek and jaw-hinge masses, a heavy brow
    ridge over a deep-set eye
  * horns, traced on the HOTD still (reference picture 1, see ref1map.py: a camera fitted to the head, each
    traced horn lifted onto a plane rising toward the tail, the picture's two horns averaged into one symmetric
    pair). Nothing grows from the mouth or the jaw:
      H  the great horns: long, slender, pale; from the outer back corner of the brow they rise up and back in a
         wide V (about 40 degrees up, 30 out), nearly straight, the tip turning up; about 13.6 units long
      H2 the second horns: shorter (about 5 units), beside and below the great horns, along the same line
      K  the cheek horns: thin, lying on the cheek from under the eye, down and back over the jaw hinge; they
         end behind the mouth, above the lower edge of the jaw
    Every horn is a smooth spline cut into short segments; each segment is two or three boxes turned about the
    horn's axis (a star in section), all rotations exact (x, y, z)
  * a new neck after pictures 9-11 (see neck_profile, neck_plates, neck_spikes): deep and slender where it grows
    out of the back of the skull, flaring into the chest (about 15 wide and 20 deep at the shoulders); a rounded
    section of a wide and a tall box per 2-unit segment plus a keel; rows of heavy scale plates (one along each
    upper and lower edge, three staggered rows down each side, the lowest the biggest) and transverse belly plates
    under the throat; a dense crest of dark blades down the top (tall behind the head, shorter at the shoulders),
    a ragged fringe of dark spines along the throat, a row of pale hooked thorns along each lower side and dark
    frill spikes behind the jaw hinge. Every piece sits on the neck bone whose stretch of z holds it, so the
    game bends it with the neck
  * spikes on the head: a row of pale brow blades along each brow ridge leading up to the great horn; a mohawk
    crest traced blade by blade from reference image 4 on a bony keel along the top of the head (pale and leaning
    forward over the snout, tall dark blades up to ~9 units behind the eyes); a beard under the jaw. Crest
    spikes are flat blades (broad from the side, thin from the front)
  * fangs: a row of upper fangs hanging over the lower jaw and lower fangs rising outside the upper jaw
  * repaints the body coal-black (fine scales in 3D, a little lighter on the belly plates), the membranes
    black-charcoal, the claws dark with pale points, the eye a toxic green with a slit pupil; writes a glow
    texture (eyes and the throat's green fire-glow) for the renderer's emissive pass
"""
import json
import math
import sys

import numpy as np
from PIL import Image

sys.path.insert(0, __file__.rsplit('/', 1)[0])
import georender as gr  # noqa: E402
import ref1map  # noqa: E402
import refmap  # noqa: E402

RES = 2                 # texture pixels per geo texel (1024 -> 2048)
CAP_STEP = 0.06         # model units between the end caps of a segment's rolled boxes
TEX = 1024 * RES

# old cubes to drop: (bone, cube indices)
DROP = {
    # drogon2 29-32 and jaw 4-7 are the original flat tooth strips inside the mouth: the new blade teeth replace
    # them (kept, they doubled the teeth and showed as flat plates whenever the jaw opened)
    'drogon2': set(range(0, 17)) | set(range(21, 33)), 'jaw': {4, 5, 6, 7},
    # the whole old neck: three stepped boxes (Neck 4, Neck2 0, Neck4 4) and its flat spike planes; neck_boxes()
    # builds the new one
    'Neck': {0, 1, 2, 3, 4}, 'Neck2': {0, 1, 2, 3, 4}, 'Neck4': {0, 1, 2, 3, 4},
    'neckfins1': {0, 1}, 'neckfins2': {0, 1}, 'neckfins3': {0, 1, 2},
}

EYE = (3.55, 38.5, -67.5)   # left eye centre on the eye box (bone 'drogon', x = +-3.55)
EYE_R = 0.95                # eye radius (model units)


# ======================================================================== geometry helpers

def rx(a):
    c, s = math.cos(a), math.sin(a)
    return np.array([[1, 0, 0], [0, c, -s], [0, s, c]])


def ry(a):
    c, s = math.cos(a), math.sin(a)
    return np.array([[c, 0, s], [0, 1, 0], [-s, 0, c]])


def rz(a):
    c, s = math.cos(a), math.sin(a)
    return np.array([[c, -s, 0], [s, c, 0], [0, 0, 1]])


def bed_matrix(r):
    """Bedrock euler (deg) -> matrix acting on Bedrock-space points (as the game applies it)."""
    x, y, z = (math.radians(v) for v in r)
    return rz(-z) @ ry(y) @ rx(-x)


def bed_euler(M):
    """Bedrock euler (deg) whose matrix is M (inverse of bed_matrix)."""
    b = math.asin(max(-1.0, min(1.0, -M[2, 0])))
    if abs(M[2, 0]) < 0.99999:
        a = math.atan2(M[2, 1], M[2, 2])
        c = math.atan2(M[1, 0], M[0, 0])
    else:
        a = math.atan2(-M[1, 2], M[1, 1])
        c = 0.0
    return [-math.degrees(a), math.degrees(b), -math.degrees(c)]


def obox(centre, axes, size, paint):
    """Oriented box: centre, axes (3x3, columns = the box's x, y, z directions), size (x, y, z)."""
    c = np.asarray(centre, float)
    M = np.asarray(axes, float)
    e = bed_euler(M)
    assert np.allclose(bed_matrix(e), M, atol=1e-6), 'euler round trip'
    return {
        'origin': [round(c[i] - size[i] / 2, 4) for i in range(3)],
        'size': [round(max(s, 0.01), 4) for s in size],
        'pivot': [round(v, 4) for v in c],
        'rotation': [round(v, 4) for v in e],
        '_paint': paint,
    }


def frame_from(d, up=(0, 1, 0)):
    """Orthonormal frame (n, b, d): d the axis, n as close to 'up' as possible."""
    d = np.asarray(d, float)
    d = d / np.linalg.norm(d)
    u = np.asarray(up, float)
    n = u - d * (u @ d)
    if np.linalg.norm(n) < 1e-6:
        n = np.array([1.0, 0, 0]) - d * d[0]
    n /= np.linalg.norm(n)
    b = np.cross(d, n)
    return n, b, d


def catmull(P, n_out):
    """Centripetal Catmull-Rom through points P (k,3), resampled by arc length to n_out points."""
    P = np.asarray(P, float)
    ext = np.vstack([2 * P[0] - P[1], P, 2 * P[-1] - P[-2]])
    dense = []
    for i in range(1, len(ext) - 2):
        p0, p1, p2, p3 = ext[i - 1:i + 3]
        t0 = 0.0
        t1 = t0 + np.linalg.norm(p1 - p0) ** 0.5 + 1e-9
        t2 = t1 + np.linalg.norm(p2 - p1) ** 0.5 + 1e-9
        t3 = t2 + np.linalg.norm(p3 - p2) ** 0.5 + 1e-9
        for t in np.linspace(t1, t2, 24, endpoint=False):
            a1 = (t1 - t) / (t1 - t0) * p0 + (t - t0) / (t1 - t0) * p1
            a2 = (t2 - t) / (t2 - t1) * p1 + (t - t1) / (t2 - t1) * p2
            a3 = (t3 - t) / (t3 - t2) * p2 + (t - t2) / (t3 - t2) * p3
            b1 = (t2 - t) / (t2 - t0) * a1 + (t - t0) / (t2 - t0) * a2
            b2 = (t3 - t) / (t3 - t1) * a2 + (t - t1) / (t3 - t1) * a3
            dense.append((t2 - t) / (t2 - t1) * b1 + (t - t1) / (t2 - t1) * b2)
    dense.append(P[-1])
    dense = np.array(dense)
    seg = np.linalg.norm(np.diff(dense, axis=0), axis=1)
    s = np.concatenate([[0], np.cumsum(seg)])
    want = np.linspace(0, s[-1], n_out)
    out = np.stack([np.interp(want, s, dense[:, k]) for k in range(3)], 1)
    return out, s[-1]


# ======================================================================== horns

# Horn table, all traced on reference picture 1 (the HOTD still, see ref1map.py). ref1: the two traced horns in
# picture px, root first (R = the picture's right horn = the dragon's left), elev: the rise of the horn's plane
# toward the tail. model: a centre line given directly in model units (left side). root: where the horn leaves
# the skull (model units, left side); wu: thickness in model units along the horn as (fraction, units); rolls:
# box turns about the horn's axis per segment; rho: texture pixels per model unit; seg: segment length.
HORNS = [
    # the great horns: long, slender, pale, from the outer back corner of the brow; rise up and back in a wide V,
    # nearly straight, the tip turning up
    dict(name='H', bone='drogon2', ramp='horn', rolls=(0, 30, 60), rho=6, seg=0.75, flare=1.0,
         root=(3.6, 41.4, -65.2),
         ref1=dict(R=[(795, 390), (807, 300), (815, 275), (823, 250), (831, 225), (842, 200), (849, 175),
                      (854, 150), (854, 117)],
                   L=[(590, 395), (550, 375), (500, 346), (450, 323), (400, 295), (350, 262), (325, 242),
                      (311, 218)], elev=40.0),
         wu=[(0.0, 1.6), (0.3, 1.4), (0.6, 1.05), (0.85, 0.55), (1.0, 0.1)]),
    # the second horns: shorter, beside and below the great horns, along the same line
    dict(name='H2', bone='drogon2', ramp='horn', rolls=(0, 45), rho=5, seg=0.6, flare=0.9,
         root=(4.25, 40.1, -64.4),
         ref1=dict(R=[(850, 400), (855, 355), (860, 305), (861, 265)],
                   L=[(510, 447), (480, 420), (455, 400), (430, 382)], elev=40.0),
         wu=[(0.0, 0.85), (0.5, 0.6), (1.0, 0.08)]),
    # the cheek horns: thin pale horns lying on the cheek (the picture's thin pale lines down each side of the
    # face), from under the eye down and back over the jaw hinge toward the neck; they end behind the mouth and
    # above the lower edge of the jaw, so they never read as fangs
    dict(name='K', bone='drogon2', ramp='horn', rolls=(0, 45), rho=5, seg=0.55, flare=0.7,
         root=(4.45, 36.9, -66.3),
         model=[(4.45, 36.9, -66.3), (4.95, 35.7, -65.2), (5.25, 34.5, -63.9), (5.3, 33.4, -62.5),
                (5.15, 32.6, -61.0)],
         wu=[(0.0, 0.62), (0.5, 0.45), (1.0, 0.08)]),
]

# Spikes: (bone, root (x, y, z) left side, direction (dx, dy, dz) unnormalised, length, root width, ramp, curve)
# curve: how far the tip bends back (degrees) relative to the root direction.
SPIKES = []


def add_spike_row(bone, pts, length, width, lean, splay, ramp, curve=18.0, mirror=True, x=0.0, blade=0.0):
    """pts: list of (y, z) on the bone's top/bottom; lean: degrees from vertical toward the tail (+) / snout (-)."""
    for (y, z), L, W, ln in zip(pts, length, width, lean):
        a = math.radians(ln)
        sp = math.radians(splay)
        d = (math.sin(sp) * math.cos(a), math.cos(sp) * math.cos(a), math.sin(a))
        SPIKES.append(dict(bone=bone, root=(x, y, z), dir=d, length=L, w=W, ramp=ramp, curve=curve,
                           mirror=mirror and abs(x) > 1e-6, blade=blade))


def crest_top(z):
    """Top of the head's keel (see skull_boxes) at z, for rooting the crest spikes."""
    if z < -72.9:
        return 39.3
    if z < -67.8:
        return 41.4
    return 42.3


def add_spike_traced(bone, base_px, tip_px, w, x, ramp, curve=12.0, splay=0.0, sink=0.45, blade=0.6):
    """A spike traced on picture 4: root on the keel under the picture's base point, tip at the picture's tip."""
    zb, _ = refmap.ref2model(*base_px)
    zt, yt = refmap.ref2model(*tip_px)
    yb = crest_top(zb) - sink
    d = np.array([0.0, yt - yb, zt - zb])
    L = float(np.linalg.norm(d))
    d /= L
    sp = math.radians(splay)
    d = np.array([math.sin(sp) * math.hypot(d[1], 0.0), math.cos(sp) * d[1], d[2]])
    SPIKES.append(dict(bone=bone, root=(x, yb, zb), dir=tuple(d), length=L, w=w, ramp=ramp, curve=curve,
                       mirror=abs(x) > 1e-6, blade=blade))


def build_spike_table():
    SPIKES.clear()
    # --- head crest, traced spike by spike from picture 4: a mohawk of tall dark blades rising off a bony keel
    # behind the brow (tips up to ~9 units over the skull), pale shorter blades on the snout leaning forward.
    # Middle row on the keel's ridge, the in-between blades on the keel's flanks (mirrored, splayed out).
    for base, tip, w, xx, ramp in (
            ((302, 452), (262, 428), 0.62, 0.95, 'pale'),     # snout: forward-pointing
            ((306, 448), (276, 358), 0.74, 0.0, 'pale'),
            ((336, 440), (332, 368), 0.68, 1.15, 'pale'),
            ((365, 425), (352, 327), 0.86, 0.0, 'spike'),     # behind the brow: tall, leaning back more and more
            ((405, 416), (405, 300), 0.82, 1.3, 'spike'),
            ((430, 405), (422, 267), 0.98, 0.0, 'spike'),
            ((452, 396), (442, 240), 0.94, 1.35, 'spike'),
            ((476, 386), (470, 215), 1.08, 0.0, 'spike'),
            ((500, 376), (500, 190), 1.02, 1.4, 'spike'),
            ((530, 366), (535, 185), 1.14, 0.0, 'spike'),
            ((570, 356), (600, 200), 1.08, 1.45, 'spike')):
        add_spike_traced('drogon2', base, tip, w * 1.35, xx, ramp, curve=12, splay=14 if xx > 0.5 else 0)
    # --- brow blades (picture 1): a row of small pale blades along each brow ridge, from the bridge of the nose
    # back to the great horn, growing toward it and pointing the same way (up, back and out)
    for z, y, xx, L, W in ((-73.6, 40.05, 2.75, 0.9, 0.38), (-72.2, 40.35, 2.95, 1.15, 0.42),
                           (-70.8, 40.65, 3.15, 1.4, 0.47), (-69.4, 40.9, 3.3, 1.7, 0.52),
                           (-68.0, 41.1, 3.4, 2.0, 0.58), (-66.6, 41.3, 3.5, 2.4, 0.64)):
        add_spike_row('drogon2', [(y, z)], [L], [W], [45], 25, 'pale', curve=10, x=xx, blade=0.3)
    # --- beard: under the lower jaw, hanging down and back (moves with the jaw)
    for z, L in ((-78.5, 1.2), (-76.6, 1.6), (-74.6, 1.9), (-72.6, 2.2), (-70.4, 2.5), (-68.2, 2.7), (-66.2, 2.6)):
        add_spike_row('jaw', [(29.45, z)], [L], [0.62], [180 - 30], 14, 'spike', curve=-16, x=1.7 if z < -71.4 else 2.5)
    neck_spikes()


def add_spike(bone, root, d, L, W, ramp, curve, blade=0.0, lite=False):
    """One spike (left side, mirrored when off the centre line): root (x, y, z), direction d (x outward). lite: four
    segments of one box each (for the many thin spikes of the neck's side rows and fringe)."""
    SPIKES.append(dict(bone=bone, root=tuple(map(float, root)), dir=tuple(map(float, d)), length=L, w=W, ramp=ramp,
                       curve=curve, mirror=abs(root[0]) > 1e-6, blade=blade, lite=lite))


def neck_spikes():
    """The neck's spikes, rooted on the new neck (neck_profile):
    crest   (pictures 9, 10) a dense crest of dark blades down the top of the neck, carrying on from the head's
            mohawk: tall behind the head, shorter toward the shoulders; a middle row on the keel and a lower row on
            each side of it, the side rows alternating near and far from the middle
    fringe  (pictures 9, 10) a ragged fringe of dark spines hanging down and back along the throat, from behind
            the jaw to the chest: a middle row and a row along each side of the throat
    hooks   (picture 9) a row of pale hooked thorns along each lower side of the neck, pointing out and back with
            the tip curling toward the tail, larger toward the shoulders; they start well behind the jaw hinge
    frill   dark spikes behind the jaw hinge, out, down and back, on the lower edge plates"""
    k = 0
    z = -60.2
    while z < -14.0:
        hw, yb, yt = neck_profile(z)
        f = (z + 60.2) / 46.2                       # 0 behind the head, 1 at the shoulders
        bone = neck_bone(z)
        L = 8.2 - 4.4 * f ** 0.8 + 0.6 * math.sin(k * 2.1)
        a = math.radians(36 + 12 * f)
        add_spike(bone, (0.0, yt + 0.25, z), (0.0, math.cos(a), math.sin(a)), L, 1.6 - 0.2 * f, 'spike', 22, 0.6)
        zs = z + 0.95
        hs, _, ts = neck_profile(zs)
        xs = (0.3 if k % 2 else 0.47) * hs
        a, sp = math.radians(42 + 6 * f), math.radians(20 if k % 2 else 30)
        add_spike(neck_bone(zs), (xs, ts - 0.25, zs),
                  (math.sin(sp) * math.cos(a), math.cos(sp) * math.cos(a), math.sin(a)),
                  L * (0.6 if k % 2 else 0.45), 0.95 - 0.1 * f, 'spike', 18, 0.6, lite=True)
        z += 1.9
        k += 1
    k = 0
    z = -59.6
    while z < -15.0:
        hw, yb, yt = neck_profile(z)
        f = (z + 59.6) / 44.6
        L = 3.4 + 1.6 * f + (0.8 if k % 2 else -0.4) + 0.3 * math.sin(k * 1.7)
        a = math.radians(34 + 4 * math.sin(k * 2.3))
        add_spike(neck_bone(z), (0.0, yb + 0.25, z), (0.0, -math.cos(a), math.sin(a)), L, 0.85 + 0.25 * f, 'spike',
                  -14, 0.6, lite=True)
        if k % 2 == 0:
            zs = z + 1.2
            hs, bs, _ = neck_profile(zs)
            add_spike(neck_bone(zs), (0.45 * hs, bs + 0.3, zs), (0.3, -0.78, 0.55), L * 0.72, 0.75 + 0.2 * f,
                      'spike', -12, 0.6, lite=True)
        z += 2.4
        k += 1
    for i, z in enumerate((-53.0, -49.0, -45.0, -41.0, -37.0, -33.0)):
        hw, yb, yt = neck_profile(z)
        H = yt - yb
        y0 = yb + 0.2 * H
        add_spike(neck_bone(z), (hw + 0.25, y0 + 0.12 * 0.6 * H, z), (0.8, -0.38, 0.46), 2.9 + 0.28 * i,
                  0.95 + 0.05 * i, 'pale', 42)
    for z, L in ((-58.6, 2.6), (-56.6, 2.9), (-54.4, 2.4)):
        hw, yb, yt = neck_section(z)
        pc, pa, n = neck_notch(hw, yb, yt, upper=False)
        p = (pc + pa) / 2 + n * 0.3
        add_spike(neck_bone(z), (p[0], p[1], z), (0.75, -0.5, 0.42), L, 0.7, 'spike', -20, lite=True)


def build_horn(spec, side):
    """Boxes of one horn on one side (+1 left, -1 right)."""
    if 'ref1' in spec:
        r = spec['ref1']
        P, _, _ = ref1map.lift_pair(r['R'], r['L'], spec['root'], r.get('elev', 40.0))
    else:
        P = np.array(spec['model'], float)
    P = P * [side, 1, 1]
    _, length = catmull(P, 200)
    nseg = max(3, int(round(length / spec['seg'])))
    C, _ = catmull(P, nseg + 1)
    wprof = spec['wu']

    def width(t):
        return float(np.interp(t, [a for a, _ in wprof], [b for _, b in wprof]))

    w0 = width(0.0)
    boxes = []
    # parallel-transport frame along the horn, starting with n facing outward/up
    T = [C[i + 1] - C[i] for i in range(nseg)]
    n, b, d = frame_from(T[0], up=(side * 0.6, 0.8, 0.0))
    frames = []
    for i in range(nseg):
        d_new = T[i] / np.linalg.norm(T[i])
        if i:
            v = np.cross(d, d_new)
            sv, cv = np.linalg.norm(v), float(d @ d_new)
            if sv > 1e-9:
                ax = v / sv
                ang = math.atan2(sv, cv)
                K = np.array([[0, -ax[2], ax[1]], [ax[2], 0, -ax[0]], [-ax[1], ax[0], 0]])
                R = np.eye(3) + math.sin(ang) * K + (1 - math.cos(ang)) * K @ K
                n = R @ n
                b = R @ b
        d = d_new
        frames.append((n.copy(), b.copy(), d.copy()))
    # bury the root: start the first segment inside the skull
    bury = 0.42 * w0
    common = dict(horn=spec['name'], side=side, ramp=spec['ramp'], rho=spec['rho'], w0=w0, length=length,
                  axis_root=C[0].tolist())
    # flared base: two short wide boxes around the root, mostly sunk into the skin, in skin colour
    if spec.get('flare'):
        n0, b0, d0 = frames[0]
        # end caps of the first segment's boxes, along the axis from the root: a collar cap must keep clear of them
        # (two caps in one plane flicker)
        caps = [-bury + CAP_STEP * j for j in range(len(spec['rolls']))]
        for fw, fl, off in ((1.5, 0.75, -0.23), (1.22, 1.15, 0.12)):
            o = off * w0
            for _ in range(20):
                ends = [o - fl * w0 / 2 + CAP_STEP * j for j in (0, 1)]
                if min(abs(e - cp) for e in ends for cp in caps) >= 0.02:
                    break
                o += 0.025
            c = C[0] + d0 * o
            for j, roll in enumerate((0, 45)):
                a = math.radians(roll)
                ex = math.cos(a) * n0 + math.sin(a) * b0
                ey = -math.sin(a) * n0 + math.cos(a) * b0
                size = [fw * w0 * spec['flare'], fw * w0 * spec['flare'], fl * w0 - 2 * CAP_STEP * j]
                boxes.append(obox(c, np.column_stack([ex, ey, d0]), size,
                                  dict(kind='flare', t0=0.0, t1=0.0, seg_n=n0.tolist(), seg_b=b0.tolist(),
                                       seg_c=c.tolist(), seg_d=d0.tolist(), **common)))
    for i in range(nseg):
        t0, t1 = i / nseg, (i + 1) / nseg
        n_, b_, d_ = frames[i]
        a_pt, b_pt = C[i].copy(), C[i + 1].copy()
        w = max(width((t0 + t1) / 2), 0.12)
        L = np.linalg.norm(b_pt - a_pt)
        ov = min(0.3 * w, 0.45 * L) if i else bury
        start = a_pt - d_ * ov
        centre = (start + b_pt) / 2
        Ltot = L + ov
        ta = t0 - ov / length
        # every other segment is turned half a step about the horn's axis, so the side faces of neighbouring
        # segments (which overlap a little) are never parallel, hence never flush
        half = 90.0 / len(spec['rolls']) / 2 if len(spec['rolls']) > 1 else 22.5
        for j, roll in enumerate(spec['rolls']):
            if w < 0.5 and j > 0:
                continue          # thin tips: one box is enough
            a = math.radians(roll + half * (i % 2))
            ex = math.cos(a) * n_ + math.sin(a) * b_
            ey = -math.sin(a) * n_ + math.cos(a) * b_
            f = 1.0 if j == 0 else 0.97
            # each rolled box a little shorter at both ends than the one before, so their end caps never lie in
            # one plane (coplanar caps flicker in game where a segment is wider than the next)
            boxes.append(obox(centre, np.column_stack([ex, ey, d_]), [w * f, w * f, Ltot - 2 * CAP_STEP * j],
                              dict(kind='horn', t0=ta, t1=t1, seg_n=n_.tolist(), seg_b=b_.tolist(),
                                   seg_c=centre.tolist(), seg_d=d_.tolist(), **common)))
    return boxes


def build_spike(sp, side, idx):
    """A tapering, gently curved spike of 4-5 segments from its root along dir."""
    x, y, z = sp['root']
    root = np.array([x * side, y, z], float)
    d0 = np.array(sp['dir'], float)
    d0[0] *= side
    d0 /= np.linalg.norm(d0)
    L = sp['length']
    W = sp['w']
    nseg = 5 if L > 2.5 and not sp.get('lite') else 4
    # bend toward the tail (+z) or, for hanging spikes (curve < 0), also toward the tail
    back = np.array([0, 0, 1.0]) - d0 * d0[2]
    if np.linalg.norm(back) < 1e-6:
        back = np.array([0, 1.0, 0])
    back /= np.linalg.norm(back)
    pts = [root - d0 * 0.45 * W]
    p = root.copy()
    for i in range(nseg):
        t = (i + 0.5) / nseg
        ang = math.radians(abs(sp['curve'])) * t
        d = d0 * math.cos(ang) + back * math.sin(ang)
        p = p + d * L / nseg
        pts.append(p.copy())
    pts = np.array(pts)
    common = dict(horn=f'S{idx}', side=side, ramp=sp['ramp'], rho=4, w0=W, length=L, axis_root=root.tolist())
    boxes = []
    n0, b0, _ = frame_from(d0, up=(0, 0, 1.0))
    # small flare in skin colour
    fc = root + d0 * 0.05 * W
    fwid = (1.45 + 0.037 * (idx % 5)) * W
    boxes.append(obox(fc, np.column_stack([n0, b0, d0]), [fwid, fwid, (0.7 + 0.03 * (idx % 3)) * W],
                      dict(kind='flare', t0=0.0, t1=0.0, seg_n=n0.tolist(), seg_b=b0.tolist(), seg_c=fc.tolist(),
                           seg_d=d0.tolist(), **common)))
    for i in range(len(pts) - 1):
        a_pt, b_pt = pts[i], pts[i + 1]
        dd = (b_pt - a_pt) / np.linalg.norm(b_pt - a_pt)
        n_, b_, _ = frame_from(dd, up=n0)
        t0, t1 = (i - 1) / nseg, i / nseg      # segment 0 is the buried stub below the root
        tm = max(0.0, (t0 + t1) / 2)
        blade = sp.get('blade', 0.0)
        w = max(W * (1 - tm) ** (0.85 + 0.45 * blade), 0.1)
        Ls = np.linalg.norm(b_pt - a_pt)
        ov = 0.25 * w if i else 0.0
        start = a_pt - dd * ov
        centre = (start + b_pt) / 2
        # a blade is flat: broad along the body (n, toward the tail), thin across it (b); one box per segment
        # plus a narrower rolled core near the root, so it reads as a blade from the side, a thorn from the front
        if blade:
            # neighbouring blades in a row get slightly different thickness: their flat sides must not be flush
            dims = [(0, w, w * (1 - 0.5 * blade) * (1 + 0.09 * (idx % 2)))]
            if w > 0.7 and not sp.get('lite'):
                dims.append((45, w * 0.78, w * 0.78))
        else:
            dims = [(0, w, w)] + ([(45, w * 0.95, w * 0.95)] if w > 0.55 else [])
        for j, (roll, wa, wb) in enumerate(dims):
            a = math.radians(roll)
            ex = math.cos(a) * n_ + math.sin(a) * b_
            ey = -math.sin(a) * n_ + math.cos(a) * b_
            boxes.append(obox(centre, np.column_stack([ex, ey, dd]), [wa, wb, Ls + ov - 2 * CAP_STEP * j],
                              dict(kind='horn', t0=max(t0, -0.1), t1=t1, seg_n=n_.tolist(), seg_b=b_.tolist(),
                                   seg_c=centre.tolist(), seg_d=dd.tolist(), **common)))
    return boxes


# ======================================================================== skull additions

def skull_boxes(side):
    """Extra bone on the head (drogon2), left side mirrored by 'side'. Painted as skin."""
    out = []

    def add(centre, size, rot_deg, part='skull'):
        cx, cy, cz = centre
        M = bed_matrix([rot_deg[0], side * rot_deg[1], side * rot_deg[2]])
        out.append(obox((cx * side, cy, cz), M, size, dict(kind='skin', part=part)))

    # back-of-skull crown the great horns grow from (one per side, meeting in the middle)
    add((1.7, 40.1, -61.6), (3.4, 4.6, 7.8), (-8, 0, 0))   # inside the head's sides, not flush
    # cheek / jaw-hinge mass: wide, behind the eye, carries the cheek and jaw horns
    add((3.85, 34.0, -61.9), (2.4, 7.4, 7.6), (0, 4, 0))
    add((3.6, 36.2, -65.2), (1.6, 3.6, 3.2), (0, 10, 0))
    # heavy brow ridge over the eye, lower toward the snout (a scowl), splayed outward at the back
    add((3.05, 40.15, -67.9), (1.9, 1.7, 7.2), (-9, 8, 0))
    add((2.55, 39.55, -72.4), (1.5, 1.3, 3.6), (-14, 4, 0))
    # bony keel along the top of the head the crest grows from (half per side, meeting on the centre line)
    add((0.35, 38.85, -75.0), (0.7, 0.9, 4.4), (0, 0, 0))
    add((0.55, 40.4, -70.5), (1.1, 2.2, 6.2), (0, 0, 0))
    add((0.65, 41.05, -64.6), (1.3, 2.6, 7.4), (0, 0, 0))
    # temple boss behind the brow the second horn grows from
    add((3.95, 39.75, -64.5), (1.3, 1.5, 2.2), (0, 10, 0))
    # eye socket rim under the eye
    add((3.75, 36.85, -67.8), (0.9, 0.9, 3.4), (0, 6, 0))
    return out


def fang_boxes(side):
    """Teeth along the closed mouth, as flat ivory blades (broad along the jaw, thin across it): upper teeth hang
    from the lip line down the outside of the lower jaw, lower teeth rise up the outside of the upper jaw, in
    between. Each tooth's top sits exactly on the lip line and its inner face just inside the jaw's side, so no
    root shows and nothing lies flush with the skin."""
    LIP_UP, LIP_LOW = 33.15351, 33.17691          # bottom of the upper jaw, top of the lower jaw

    def surf(z):                                  # half width of the snout / cranium (upper and lower jaw alike)
        return 2.5 if z < -71.44 else 3.5

    teeth = []
    for z, L, W in ((-79.7, 1.2, 0.62), (-78.2, 2.1, 0.86), (-76.7, 1.15, 0.6), (-75.2, 1.45, 0.66),
                    (-73.7, 1.15, 0.6), (-72.3, 1.35, 0.64), (-70.6, 1.55, 0.72), (-68.9, 1.25, 0.62),
                    (-67.3, 0.95, 0.52)):
        teeth.append(('drogon2', z, LIP_UP, L, W, -1))
    for z, L, W in ((-79.0, 1.0, 0.54), (-77.45, 1.3, 0.6), (-75.95, 0.95, 0.52), (-74.45, 1.15, 0.56),
                    (-72.95, 0.95, 0.52), (-71.4 + 0.75, 1.1, 0.56), (-69.75, 1.15, 0.56), (-68.1, 0.95, 0.5)):
        teeth.append(('jaw', z, LIP_LOW, L, W, 1))
    out = []
    for bone, z, lip, L, W, sgn in teeth:
        th = max(0.3, 0.42 * W)                   # thickness across the jaw
        x_in = surf(z) - 0.07                     # inner face, just inside the skin
        d = np.array([side * 0.07, float(sgn), 0.0])
        d /= np.linalg.norm(d)
        nseg = 3
        for i in range(nseg):
            t0, t1 = i / nseg, (i + 1) / nseg
            w = W * (1 - (t0 + t1) / 2) ** 0.9 + 0.05
            ln = L / nseg                       # segments abut exactly: no overlap, so no shared planes
            top = lip + sgn * L * t0
            c = np.array([side * (x_in + th / 2), top + sgn * ln / 2, z])
            # box axes: x along the jaw (z), y across it, z down/up the tooth
            ez = d
            ex = np.array([0, 0, 1.0])
            ey = np.cross(ez, ex)
            ey /= np.linalg.norm(ey)
            ex = np.cross(ey, ez)
            M = np.column_stack([ex, ey, ez])
            out.append((bone, obox(c, M, [w, th * (1 - 0.35 * t0), ln],
                                   dict(kind='tooth', t0=t0, t1=t1, rho=6,
                                        seg_n=ex.tolist(), seg_b=ey.tolist(), seg_c=c.tolist(), seg_d=d.tolist()))))
    return out


# ======================================================================== neck

# The neck runs from inside the back of the skull to inside the chest. Its cubes stay on the three neck bones
# (Neck4 behind the head, Neck2, Neck at the shoulders): the game bends every cube of those bones smoothly between
# its neighbours by the cube's z (SpineSkin), so each piece goes on the bone whose stretch of z holds it.
NECK_Z0, NECK_Z1 = -61.6, -12.6          # head end (inside the back of the skull), body end (inside the chest)
NECK_JOINTS = (-46.44389, -30.44389)     # Neck4 | Neck2 | Neck (the bones' pivots)
NECK_THICK = 0.75                        # thickness of a scale plate


def neck_bone(z):
    return 'Neck4' if z < NECK_JOINTS[0] else ('Neck2' if z < NECK_JOINTS[1] else 'Neck')


def neck_profile(z):
    """(half width, bottom, top) of the neck at z: deep and slender behind the head, flaring into the chest
    (pictures 9-11: a massive neck, deeper than the head behind the jaw, as wide as the chest at the shoulders)."""
    s = min(1.0, max(0.0, (z - NECK_Z0) / (NECK_Z1 - NECK_Z0)))     # 0 at the head, 1 at the body
    hw, yb, yt = 5.2 + 2.2 * s ** 1.6, 28.3 - 6.1 * s ** 1.5, 41.2 + 1.25 * s
    # the first few units grow out of the back of the skull (no wider than the cheeks, no taller than the crown)
    # instead of starting at full size like a pipe stuck on behind the head
    g = float(smooth(NECK_Z0, NECK_Z0 + 6.0, z))
    return 4.75 + (hw - 4.75) * g, 28.95 + (yb - 28.95) * g, 40.55 + (yt - 40.55) * g


def neck_edges():
    """Segment boundaries, about 2 units apart; the bone joints are boundaries."""
    edges = [NECK_Z0]
    for a, b in ((NECK_Z0, NECK_JOINTS[0]), (NECK_JOINTS[0], NECK_JOINTS[1]), (NECK_JOINTS[1], NECK_Z1)):
        n = max(1, int(round((b - a) / 2.0)))
        edges += [float(v) for v in np.linspace(a, b, n + 1)[1:]]
    return edges


NECK_EDGES = neck_edges()


def neck_section(z):
    """(hw, yb, yt) of the segment that holds z (constant along a segment)."""
    E = NECK_EDGES
    i = int(np.clip(np.searchsorted(E, z, side='right') - 1, 0, len(E) - 2))
    return neck_profile((E[i] + E[i + 1]) / 2)


def neck_layers(hw, yb, yt):
    """The boxes of one segment's section as (half width, bottom, top): a wide box over the middle, a tall box
    as deep as the neck, a keel on top for the crest. The two notches left at the upper and lower edges are
    covered by the rows of edge plates (see neck_plates), which round the neck off."""
    H = yt - yb
    return [(hw, yb + 0.2 * H, yt - 0.2 * H), (0.6 * hw, yb, yt), (0.9 + 0.08 * hw, yt - 0.6, yt + 0.55)]


def neck_notch(hw, yb, yt, upper):
    """The edge notch between the wide and the tall box: its two outer corners (on the tall box, on the wide box)
    and the outward normal of the line through them (left side, x >= 0)."""
    H = yt - yb
    if upper:
        pc, pa = np.array([0.6 * hw, yt]), np.array([hw, yt - 0.2 * H])
    else:
        pc, pa = np.array([0.6 * hw, yb]), np.array([hw, yb + 0.2 * H])
    d = pa - pc
    n = np.array([abs(d[1]), d[0] if upper else -d[0]])
    return pc, pa, n / np.linalg.norm(n)


def neck_core():
    out = []
    E = NECK_EDGES
    for i in range(len(E) - 1):
        z0, z1 = E[i], E[i + 1]
        bone = neck_bone((z0 + z1) / 2)
        for j, (a, y0, y1) in enumerate(neck_layers(*neck_profile((z0 + z1) / 2))):
            # each layer's ends are moved CAP_STEP further along than the one before: the ends of one segment's
            # boxes never lie in one plane where the step to the next segment shows them
            c = (0.0, (y0 + y1) / 2, (z0 + z1) / 2 + CAP_STEP * j)
            out.append((bone, obox(c, np.eye(3), [2 * a, y1 - y0, z1 - z0],
                                   dict(kind='skin', part='neck', rho=3, rho_ns=1))))
    return out


def scale_plate(centre, n, across, along, size, tilt, paint):
    """A scale plate lying on the skin: n its outward normal, its free rear edge (toward +along, the tail) lifted
    by tilt degrees, like a shingle. size = (across, thickness, along)."""
    t = math.radians(tilt)
    ez = math.cos(t) * along + math.sin(t) * n
    ey = -math.sin(t) * along + math.cos(t) * n
    ex = np.cross(ey, ez)
    paint = dict(paint, seg_c=list(map(float, centre)), seg_n=ey.tolist(), seg_b=ex.tolist(), seg_d=ez.tolist(),
                 w=size[0], l=size[2])
    return obox(centre, np.column_stack([ex, ey, ez]), size, paint)


def neck_plates(side, rng):
    """Rows of heavy scale plates down the neck (pictures 9 and 11): a row along each upper and lower edge (over
    the notches, so the neck reads round), three rows down the side, growing toward the shoulders, and transverse
    belly plates under the throat (one row, built with side = +1 only)."""
    out = []
    along0 = np.array([0.0, 0.0, 1.0])
    count = [0]

    def put(z, p2, n2, w, l, tilt, sink, part, row):
        n = np.array([n2[0] * side, n2[1], 0.0])
        n /= np.linalg.norm(n)
        across = np.cross(along0, n)
        # a little out of line, turned the other way from the plate before it and a little wider or narrower:
        # no two neighbouring plates have a face in one plane
        odd = count[0] % 2
        count[0] += 1
        a = math.radians((1 if odd else -1) * rng.uniform(1.5, 3.5))
        al = math.cos(a) * along0 + math.sin(a) * across
        ac = -math.sin(a) * along0 + math.cos(a) * across
        sk = sink + rng.uniform(-0.04, 0.04)
        c = np.array([p2[0] * side, p2[1], z]) + n * (NECK_THICK / 2 - sk)
        ww = w * (1 + 0.04 * odd + 0.03 * (row % 2) + rng.uniform(-0.015, 0.015))
        ll = l * (1 + rng.uniform(-0.04, 0.04))
        out.append((neck_bone(z), scale_plate(c, n, ac, al, [ww, NECK_THICK, ll], tilt + rng.uniform(-1.5, 1.5),
                                              dict(kind='scale', part=part, rho=6))))

    def run(start, length, place):
        """plates from the head end to the shoulders, each overlapping the one before by an eighth (the free
        rear edge of each lies over the front of the next)"""
        z = NECK_Z0 + start
        while z < NECK_Z1 - 1.2:
            l = length(neck_section(z))
            zc = z + l / 2
            place(zc, l, neck_section(zc))
            z += 0.88 * l

    def edge(upper, row):
        def place(zc, l, sec):
            pc, pa, n = neck_notch(*sec, upper)
            put(zc, (pc + pa) / 2, n, np.linalg.norm(pa - pc) + 0.5, l, 7.0, 0.25, 'neck', row)
        return place

    # the side: three rows, the lowest scales the biggest (picture 11), every row half a scale along from the
    # next (the middle row sets the spacing, the upper and lower rows sit between its scales)
    FLANK = ((0.30, 0.0), (0.333, 0.30), (0.367, 0.633))      # (share of the side's height, from the top)

    def flank_put(zc, r, sec):
        hw, yb, yt = sec
        H = yt - yb
        y1 = yt - 0.2 * H
        sh, top = FLANK[r]
        w = 0.97 * sh * 0.6 * H
        yc = y1 - (top + sh / 2) * 0.6 * H + rng.uniform(-0.08, 0.08)
        put(zc, (hw, yc), (1.0, 0.0), w, 1.18 * w, 10.0, 0.25, 'neck', r)
        return 1.18 * w

    z = NECK_Z0 + 0.4
    mids = []
    while z < NECK_Z1 - 1.2:
        sec = neck_section(z)
        l = 1.18 * 0.97 * 0.333 * 0.6 * (sec[2] - sec[1])
        mids.append(z + l / 2)
        z += 0.88 * l
    for zc in mids:
        flank_put(zc, 1, neck_section(zc))
    # the upper and lower rows: between the middle row's scales, plus one before the first and one after the last
    halves = [(a + b) / 2 for a, b in zip(mids, mids[1:])]
    halves = [1.5 * mids[0] - 0.5 * mids[1]] + halves + [1.5 * mids[-1] - 0.5 * mids[-2]]
    for zh in halves:
        for r in (0, 2):
            flank_put(zh, r, neck_section(zh))

    def belly(zc, l, sec):
        hw, yb, yt = sec
        put(zc, (0.0, yb), (0.0, -1.0), 1.13 * hw, l, 6.0, 0.25, 'belly', 0)

    run(0.6, lambda s: 2.9 * s[0] / 5.2, edge(True, 0))
    run(1.9, lambda s: 2.9 * s[0] / 5.2, edge(False, 1))
    if side == 1:
        run(0.3, lambda s: 1.75 * s[0] / 5.2, belly)
    return out


def neck_boxes(rng):
    out = neck_core()
    for side in (1, -1):
        out += neck_plates(side, rng)
    return out


# ======================================================================== UVs

class Packer:
    """Shelf packer over free texture areas, in texture pixels."""

    def __init__(self, areas):
        self.areas = list(areas)
        self.ai = 0
        self.x, self.y, self.row = areas[0][0], areas[0][1], 0

    def take(self, w, h):
        while True:
            x0, y0, x1, y1 = self.areas[self.ai]
            if self.x + w > x1:
                self.x, self.y, self.row = x0, self.y + self.row + 1, 0
            if self.y + h <= y1 and self.x + w <= x1:
                pos = (self.x, self.y)
                self.x += w + 1
                self.row = max(self.row, h)
                return pos
            self.ai += 1
            assert self.ai < len(self.areas), 'texture space exhausted'
            self.x, self.y, self.row = self.areas[self.ai][0], self.areas[self.ai][1], 0


def free_areas(alpha):
    """Rectangles (texture px) of the upscaled texture that are fully transparent, coarse 64 px cells merged per
    row band. Returns a list of (x0, y0, x1, y1)."""
    cell = 64
    H, W = alpha.shape
    rows = []
    for gy in range(0, H, cell):
        band = alpha[gy:gy + cell]
        free = [not band[:, gx:gx + cell].any() for gx in range(0, W, cell)]
        # runs of free cells
        gx = 0
        while gx < len(free):
            if free[gx]:
                g0 = gx
                while gx < len(free) and free[gx]:
                    gx += 1
                if gx - g0 >= 4:
                    rows.append((g0 * cell + 2, gy + 2, gx * cell - 2, gy + cell - 2))
            else:
                gx += 1
    # merge vertically identical runs
    rows.sort(key=lambda r: (r[0], r[2], r[1]))
    merged = []
    for r in rows:
        if merged and merged[-1][0] == r[0] and merged[-1][2] == r[2] and merged[-1][3] + 4 >= r[1]:
            m = merged[-1]
            merged[-1] = (m[0], m[1], m[2], r[3])
        else:
            merged.append(r)
    merged.sort(key=lambda r: -(r[2] - r[0]) * (r[3] - r[1]))
    return merged


FACES = ('north', 'east', 'south', 'west', 'up', 'down')


def assign_face_uvs(cubes, packer):
    """Per-face UVs for every new box, at its paint's rho (texture px per model unit); geo units = px / RES."""
    for c in cubes:
        rho = c['_paint'].get('rho', 2)
        rho_ns = c['_paint'].get('rho_ns', rho)      # the ends (north, south): inside the neck, barely seen
        sx, sy, sz = c['size']
        dims = {'north': (sx, sy), 'south': (sx, sy), 'east': (sz, sy), 'west': (sz, sy),
                'up': (sx, sz), 'down': (sx, sz)}
        uv = {}
        for f in FACES:
            a, b = dims[f]
            r = rho_ns if f in ('north', 'south') else rho
            w = max(1, int(math.ceil(a * r - 0.25)))
            h = max(1, int(math.ceil(b * r - 0.25)))
            x, y = packer.take(w, h)
            uv[f] = {'uv': [x / RES, y / RES], 'uv_size': [w / RES, h / RES]}
        c['uv'] = uv


# ======================================================================== painting

def _hash(ix, iy, iz, seed):
    h = (ix * 374761393 + iy * 668265263 + iz * 2147483647 + seed * 144665) & 0xFFFFFFFF
    h = ((h ^ (h >> 13)) * 1274126177) & 0xFFFFFFFF
    return ((h ^ (h >> 16)) & 0xFFFF) / 65535.0


def noise3(p, scale, seed):
    q = np.asarray(p, float) / scale
    i = np.floor(q).astype(np.int64)
    f = q - i
    f = f * f * (3 - 2 * f)
    out = 0.0
    for dx in (0, 1):
        for dy in (0, 1):
            for dz in (0, 1):
                w = ((f[..., 0] if dx else 1 - f[..., 0]) * (f[..., 1] if dy else 1 - f[..., 1])
                     * (f[..., 2] if dz else 1 - f[..., 2]))
                out = out + w * _hash(i[..., 0] + dx, i[..., 1] + dy, i[..., 2] + dz, seed)
    return out


def fbm(p, scale, seed):
    return 0.55 * noise3(p, scale, seed) + 0.3 * noise3(p, scale / 2.2, seed + 7) + 0.15 * noise3(p, scale / 4.7, seed + 13)


def smooth(a, b, x):
    t = np.clip((x - a) / (b - a), 0, 1)
    return t * t * (3 - 2 * t)


def mix(c0, c1, t):
    t = np.asarray(t, float)[..., None]
    return np.asarray(c0, float) * (1 - t) + np.asarray(c1, float) * t


def worley(p, scale, seed):
    """Distance to the nearest and second nearest feature point (3D cells), for a scale pattern."""
    q = np.asarray(p, float) / scale
    i = np.floor(q).astype(np.int64)
    d1 = np.full(len(q), 9.0)
    d2 = np.full(len(q), 9.0)
    for dx in (-1, 0, 1):
        for dy in (-1, 0, 1):
            for dz in (-1, 0, 1):
                cx, cy, cz = i[:, 0] + dx, i[:, 1] + dy, i[:, 2] + dz
                fp = np.stack([cx + _hash(cx, cy, cz, seed), cy + _hash(cx, cy, cz, seed + 1),
                               cz + _hash(cx, cy, cz, seed + 2)], 1)
                d = np.linalg.norm(q - fp, axis=1)
                d2 = np.where(d < d1, d1, np.minimum(d2, d))
                d1 = np.minimum(d1, d)
    return d1, d2


COAL = np.array((21, 21, 23), float)
COAL_HI = np.array((44, 45, 48), float)
COAL_DK = np.array((10, 10, 11), float)
BELLY = np.array((36, 35, 36), float)
GREEN_SHEEN = np.array((20, 27, 22), float)

RAMPS = {   # root -> tip
    'horn': [(0.0, (26, 26, 27)), (0.12, (48, 50, 47)), (0.32, (86, 92, 84)), (0.55, (124, 132, 119)),
             (0.8, (160, 167, 151)), (1.0, (186, 191, 176))],
    'pale': [(0.0, (24, 24, 25)), (0.25, (70, 73, 68)), (0.6, (138, 142, 130)), (1.0, (182, 186, 172))],
    'spike': [(0.0, (19, 19, 21)), (0.45, (30, 30, 32)), (0.75, (58, 59, 58)), (1.0, (118, 120, 114))],
    'dark': [(0.0, (20, 20, 22)), (0.5, (34, 35, 36)), (0.85, (70, 72, 68)), (1.0, (120, 122, 114))],
}
TOOTH = [(0.0, (168, 160, 138)), (0.35, (212, 205, 184)), (1.0, (240, 236, 220))]
MC_LIGHTS = np.array([[0.2, 1.0, -0.7], [-0.2, 1.0, 0.7]]) / np.linalg.norm([0.2, 1.0, 0.7])


def ramp(pts, t):
    t = np.clip(np.asarray(t, float), 0, 1)
    out = np.zeros(t.shape + (3,))
    for (a, ca), (b, cb) in zip(pts, pts[1:]):
        m = (t >= a) & (t <= b)
        f = (t[m] - a) / (b - a)
        f = f * f * (3 - 2 * f)
        out[m] = np.array(ca, float) * (1 - f)[:, None] + np.array(cb, float) * f[:, None]
    return out


def mc_shade(n):
    """Game brightness of faces with Bedrock-space normals n (k,3) (rendered with x negated)."""
    nj = np.atleast_2d(n) * [-1, 1, 1]
    return np.minimum(1.0, 0.4 + 0.6 * np.maximum(0.0, nj @ MC_LIGHTS.T).sum(1))


def skin_colour(pos, nrm, part='body'):
    """Coal-black skin with fine scales. pos, nrm: (k,3) model space."""
    pos = np.atleast_2d(pos)
    nrm = np.atleast_2d(nrm)
    ny = nrm[:, 1]
    scale = 0.85 if part in ('head', 'skull', 'jaw') else (1.05 if part in ('neck', 'belly') else 1.25)
    d1, d2 = worley(pos, scale, 21)
    edge = smooth(0.0, 0.22, d2 - d1)          # 0 on scale borders, 1 inside
    bump = 1 - smooth(0.0, 0.8, d1)            # raised centre of each scale
    patch = fbm(pos, 14.0, 3)
    col = mix(COAL, COAL_HI, 0.35 * bump * (0.6 + 0.6 * patch))
    col = mix(COAL_DK, col, 0.35 + 0.65 * edge)          # dark gaps between scales
    col = mix(col, GREEN_SHEEN, 0.35 * smooth(0.55, 0.85, fbm(pos, 9.0, 8)) * smooth(0.2, 0.9, ny))
    belly = smooth(-0.3, -0.9, ny)
    if part not in ('membrane',):
        # transverse belly plates: bands across the underside
        plates = 0.5 + 0.5 * np.cos(pos[:, 2] * 2 * math.pi / 1.9)
        bcol = mix(BELLY * 0.8, BELLY, smooth(0.15, 0.6, plates))
        col = mix(col, bcol, belly * 0.8)
    col = col * (0.88 + 0.24 * fbm(pos, 5.0, 11))[:, None]
    return col


def paint_horn_texels(info, pos, n_face, along_t, rng):
    """Colour of horn texels: ramp along the horn, growth rings near the base, grooves along it, wear and chips."""
    t = along_t
    col = ramp(RAMPS[info['ramp']], t) if info['kind'] != 'tooth' else ramp(TOOTH, t)
    if info['kind'] == 'tooth':
        return col * (1 + rng.normal(0, 0.025, len(t)))[:, None]
    c = np.array(info['seg_c'])
    nn = np.array(info['seg_n'])
    bb = np.array(info['seg_b'])
    v = pos - c
    ang = np.arctan2(v @ bb, v @ nn)                      # around the horn's axis
    L = info['length']
    s_units = t * L                                        # model units from the root
    # growth rings: strong near the root, fading out by half way (picture 2's ridged horns)
    ring = 0.5 + 0.5 * np.cos(s_units * 2 * math.pi / 0.62 + 0.6 * np.sin(ang * 2))
    ring_w = 0.12 * (1 - smooth(0.15, 0.6, t))
    # grooves along the horn (picture 1's striations), wavy
    gro = 0.5 + 0.5 * np.cos(ang * 9 + 1.7 * np.sin(s_units * 0.9 + info['side']) + 3.0 * fbm(pos, 3.0, 5))
    gro_w = 0.1 * smooth(0.05, 0.3, t)
    # cracks: thin dark lines along the horn where a noise crosses zero
    crk = np.abs(fbm(np.stack([ang * 1.6, s_units * 0.25, np.full_like(t, info['side'] * 3.0)], 1), 1.0, 31) - 0.5)
    crack = (1 - smooth(0.0, 0.035, crk)) * smooth(0.1, 0.35, t) * 0.35
    wear = fbm(pos * 3.0, 2.0, 17)
    f = (1 - ring_w * (1 - ring)) * (1 - gro_w * (1 - gro)) * (1 - crack) * (0.93 + 0.14 * wear)
    col = col * f[:, None]
    # the root blends into the coal skin over about one root width
    tb = min(0.35, 1.3 * info['w0'] / L)
    wskin = 1 - smooth(0.1 * tb, tb, t)
    col = mix(col, skin_colour(pos, np.repeat(n_face[None], len(t), 0), 'skull'), wskin)
    return col * (1 + rng.normal(0, 0.018, len(t)))[:, None]


def paint_scale_texels(info, pos, n_face):
    """A heavy scale plate (pictures 9 and 11): coal-black, a dull raised keel down its back half that catches
    the light, darker toward the edges, its free rear edge worn a shade lighter; the plate's sides dark. Belly
    plates are smooth, a little lighter, with a dark seam at the front."""
    k = len(pos)
    base = skin_colour(pos, np.repeat(n_face[None], k, 0), info['part'])
    if float(n_face @ np.array(info['seg_n'])) < 0.6:
        return base * 0.6
    v = pos - np.array(info['seg_c'])
    u = np.abs(v @ np.array(info['seg_b'])) / (info['w'] / 2)      # 0 down the middle, 1 at the sides
    s = (v @ np.array(info['seg_d'])) / (info['l'] / 2)            # -1 at the front, +1 at the free rear edge
    grain = fbm(pos * 2.0, 1.0, 41)
    if info['part'] == 'belly':
        col = mix(base, BELLY * 1.12, 0.45 + 0.25 * grain)
        col = col * (1 - 0.45 * smooth(-0.55, -0.95, s))[:, None]                # seam under the plate in front
        col = col * (1 - 0.3 * smooth(0.8, 1.0, u))[:, None]
        return col * (1 + 0.12 * smooth(0.75, 0.95, s) * (1 - smooth(0.95, 1.0, s)))[:, None]
    # a rounded scale on the plate (darker gaps at its corners, so the plates read as scales, not tiles), domed
    # and lit from above, a dull keel down its back half, its free rear edge worn a shade lighter
    ua = (v @ np.array(info['seg_b'])) / (info['w'] / 2)
    up = float(np.array(info['seg_b'])[1]) * ua                    # > 0 on the plate's upper half
    so = (s - 0.12) / 0.95
    r = (np.abs(ua) ** 2.4 + np.abs(so) ** 2.4) ** (1 / 2.4)
    body = 1 - smooth(0.8, 0.97, r)
    keel = (1 - smooth(0.0, 0.3, u)) * smooth(-0.4, 0.4, s) * (1 - smooth(0.7, 0.9, r))
    dome = np.clip(1 - r ** 2, 0, 1) * (0.55 + 0.45 * np.clip(up * 1.4, -1, 1))
    rim = smooth(0.62, 0.74, r) * (1 - smooth(0.76, 0.84, r)) * smooth(0.1, 0.6, so)
    col = mix(base, COAL_HI * 1.35, np.clip(0.45 * keel + 0.4 * dome + 0.25 * rim + 0.12 * (grain - 0.5), 0, 1))
    return mix(COAL_DK * 0.8, col, 0.15 + 0.85 * body)


def box_texels(c, tw_geo, res):
    """Texels of every face of box c (in its bone = model space): yields (face, X, Y, pos, normal)."""
    T = np.eye(4)
    if c.get('rotation'):
        p = gr.jpt(c.get('pivot', [0, 0, 0]))
        R = gr.bed_rot(c['rotation'])
        T[:3, :3] = R
        T[:3, 3] = p - R @ p
    for P, UV in gr.cube_quads(c, tw_geo, tw_geo):
        Pw = (T[:3, :3] @ P.T).T + T[:3, 3]
        a, b = UV[0] * TEX
        w, h = (UV[1][0] - UV[0][0]) * TEX, (UV[3][1] - UV[0][1]) * TEX
        if abs(w) < 0.5 or abs(h) < 0.5:
            continue
        x0, x1 = sorted((a, a + w))
        y0, y1 = sorted((b, b + h))
        xs = np.arange(int(round(x0)), int(round(x1)))
        ys = np.arange(int(round(y0)), int(round(y1)))
        if not len(xs) or not len(ys):
            continue
        X, Y = np.meshgrid(xs, ys)
        s = (X + 0.5 - a) / w
        t = (Y + 0.5 - b) / h
        # bilinear over the quad: corners 0 (s0,t0), 1 (s1,t0), 2 (s1,t1), 3 (s0,t1)
        pos = ((1 - s)[..., None] * (1 - t)[..., None] * Pw[0] + s[..., None] * (1 - t)[..., None] * Pw[1]
               + s[..., None] * t[..., None] * Pw[2] + (1 - s)[..., None] * t[..., None] * Pw[3])
        n = np.cross(Pw[1] - Pw[0], Pw[3] - Pw[0])
        if np.linalg.norm(n) < 1e-9:
            continue
        n /= np.linalg.norm(n)
        ctr = T[:3, :3] @ (np.array(c['origin']) * [-1, 1, 1] - [c['size'][0], 0, 0] + np.array(c['size']) / 2) + T[:3, 3]
        if np.dot(n, Pw.mean(0) - ctr) < 0:
            n = -n
        yield X.ravel(), Y.ravel(), pos.reshape(-1, 3) * [-1, 1, 1], n * [-1, 1, 1]


def paint_new(img, cubes, rng):
    a = img
    for c in cubes:
        info = c['_paint']
        for X, Y, pos, n in box_texels(c, 1024, RES):
            if info['kind'] == 'skin':
                col = skin_colour(pos, np.repeat(n[None], len(X), 0), info.get('part', 'skull'))
                f = np.ones(len(X))
            elif info['kind'] == 'scale':
                col = paint_scale_texels(info, pos, n)
                f = np.ones(len(X))
            else:
                d = np.array(info.get('seg_d', [0, 0, 1]))
                cc = np.array(info.get('seg_c', pos.mean(0)))
                if info['kind'] == 'flare':
                    t = np.zeros(len(X))
                else:
                    sl = (pos - cc) @ d                    # along this segment
                    half = c['size'][2] / 2
                    t = info['t0'] + (info['t1'] - info['t0']) * np.clip((sl + half) / (2 * half), 0, 1)
                col = paint_horn_texels(info, pos, n, t, rng)
                # shade toward a smooth round horn: compare the game light on this flat face with the light on
                # the true round surface under the texel (its direction away from the axis); half strength
                if info['kind'] in ('horn', 'tooth'):
                    v = pos - cc
                    radial = v - np.outer(v @ d, d)
                    rl = np.linalg.norm(radial, axis=1, keepdims=True)
                    radial = np.where(rl > 1e-6, radial / np.maximum(rl, 1e-6), n)
                    want = mc_shade(radial)
                    have = mc_shade(n[None])[0]
                    f = np.clip((want / have) ** 0.5, 0.75, 1.3)
                else:
                    f = np.ones(len(X))
            col = col * f[:, None]
            a[Y, X, :3] = np.clip(col, 0, 255)
            a[Y, X, 3] = 255


# ---------------------------------------------------------------- old texture repaint

def part_of(bone, c):
    s = c['size']
    if bone in ('drogon2', 'drogon'):
        return 'head'
    if bone in ('jaw',):
        return 'jaw'
    if bone.startswith('tongue'):
        return 'tongue'
    if bone.startswith(('Legright5', 'Legright6', 'Legright7', 'Legright8', 'Legleft5', 'Legleft6', 'Legleft7',
                        'Legleft8')):
        return 'claw'
    if min(s) == 0 and bone.startswith('Tail'):
        return 'tailfin'
    if bone.startswith(('rightwing', 'leftwing')):
        return 'wingarm'
    return 'body'


def repaint_old(geo, big, orig_big):
    """Repaint every texel of the old boxes (upscaled) from its 3D position: coal skin; keep mouth, teeth, nostrils
    and tongue colours (darkened toward the scheme); claws dark with pale points."""
    g = geo['minecraft:geometry'][0]
    W = gr.bone_transforms(g['bones'])
    a = big
    o = orig_big.astype(float)
    done = np.zeros(a.shape[:2], bool)
    for bn in g['bones']:
        M = W[bn['name']]
        for c in bn.get('cubes', []):
            if '_paint' in c:
                continue
            part = part_of(bn['name'], c)
            Rc = np.eye(4)
            if c.get('rotation'):
                p = gr.jpt(c.get('pivot', [0, 0, 0]))
                R = gr.bed_rot(c['rotation'])
                Rc[:3, :3] = R
                Rc[:3, 3] = p - R @ p
            T = M @ Rc
            quads = gr.cube_quads(c, 1024, 1024)
            for P, UV in quads:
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
                if min(c['size']) == 0 and n[1] < 0:
                    n = -n
                new = ~done[Y, X]
                X, Y, pos = X[new], Y[new], pos[new]
                if not len(X):
                    continue
                done[Y, X] = True
                rgb = o[Y, X, :3]
                al = o[Y, X, 3]
                r, gg, b = rgb[:, 0], rgb[:, 1], rgb[:, 2]
                lum = 0.299 * r + 0.587 * gg + 0.114 * b
                N = np.repeat(n[None], len(X), 0)
                col = skin_colour(pos, N, part)
                keep_mouth = (r > 40) & (r > 1.35 * gg) & (part in ('head', 'jaw', 'tongue'))
                teeth = (lum > 120) & (part in ('head', 'jaw'))
                if part == 'tongue':
                    keep_mouth |= True
                if part == 'claw':
                    col = mix(col, np.array((52, 52, 50.0)), 0.6)
                if part == 'tailfin':
                    col = mix(col, np.array((14, 14, 15.0)), 0.3)
                # mouth: deep red-black gums, wet dark tongue
                mouth = np.clip(rgb * np.array([0.72, 0.55, 0.6]), 0, 255)
                col = np.where(keep_mouth[:, None], mouth, col)
                col = np.where(teeth[:, None], np.array((214, 206, 184.0)) * (lum / 200.0)[:, None] ** 0.3, col)
                a[Y, X, :3] = np.clip(col, 0, 255)
                a[Y, X, 3] = al
    return done


def paint_eye(big, glow, geo):
    """Paint the eyes on the eye box (bone 'drogon'): toxic green iris, black slit pupil, dark rim, wet glint."""
    g = geo['minecraft:geometry'][0]
    eye_bone = next(b for b in g['bones'] if b['name'] == 'drogon')
    c = eye_bone['cubes'][0]
    W = gr.bone_transforms(g['bones'])
    T = W['drogon']
    for P, UV in gr.cube_quads(c, 1024, 1024):
        Pw = (T[:3, :3] @ P.T).T + T[:3, 3]
        n = np.cross(Pw[1] - Pw[0], Pw[3] - Pw[0])
        if np.linalg.norm(n) < 1e-9:
            continue
        n /= np.linalg.norm(n)
        if abs(n[0]) < 0.9:
            # top, bottom, front and back of the shell lie on the head's own faces: keep them see-through
            ua, va = UV[0] * TEX
            w, h = (UV[1][0] - UV[0][0]) * TEX, (UV[3][1] - UV[0][1]) * TEX
            x0, x1 = sorted((ua, ua + w))
            y0, y1 = sorted((va, va + h))
            big[int(round(y0)):int(round(y1)), int(round(x0)):int(round(x1)), 3] = 0
            continue
        ua, va = UV[0] * TEX
        w, h = (UV[1][0] - UV[0][0]) * TEX, (UV[3][1] - UV[0][1]) * TEX
        x0, x1 = sorted((ua, ua + w))
        y0, y1 = sorted((va, va + h))
        xs = np.arange(int(round(x0)), int(round(x1)))
        ys = np.arange(int(round(y0)), int(round(y1)))
        X, Y = np.meshgrid(xs, ys)
        s = (X + 0.5 - ua) / w
        t = (Y + 0.5 - va) / h
        pos = ((1 - s)[..., None] * (1 - t)[..., None] * Pw[0] + s[..., None] * (1 - t)[..., None] * Pw[1]
               + s[..., None] * t[..., None] * Pw[2] + (1 - s)[..., None] * t[..., None] * Pw[3])
        pos = pos.reshape(-1, 3) * [-1, 1, 1]
        X, Y = X.ravel(), Y.ravel()
        dz = pos[:, 2] - EYE[2]
        dy = pos[:, 1] - EYE[1]
        # almond shape, outer corner lifted toward the back (an angry slant)
        dyy = dy - 0.22 * dz
        r = np.sqrt((dz / (EYE_R * 1.35)) ** 2 + (dyy / (EYE_R * 0.78)) ** 2)
        inside = r < 1.0
        rim = (r >= 1.0) & (r < 1.35)
        iris = np.array((96, 236, 52.0)) * (1.15 - 0.45 * r[:, None])
        iris = mix(iris, np.array((200, 255, 120.0)), smooth(0.55, 0.0, r) * 0.45)
        # the eye is only a few texels across: a one-texel black slit down the middle, no highlight (a single
        # bright texel reads as a grey blob at this size)
        pupil = (np.abs(dz) < 0.26) & inside & (np.abs(dyy) < 0.8 * EYE_R)
        glint = np.zeros_like(pupil)
        # the eye box is a see-through shell over the head: only the eye and its sunken rim are opaque, the
        # old (too small, too far forward) eye is wiped
        col = np.zeros((len(X), 3))
        col[rim] = (7, 7, 8)
        col[inside] = iris[inside]
        col[pupil] = (6, 10, 4)
        col[glint & inside] = (235, 255, 215)
        big[Y, X, :3] = np.clip(col, 0, 255)
        big[Y, X, 3] = np.where(inside | rim, 255, 0)
        gl = np.zeros((len(X), 4))
        gl[inside, :3] = iris[inside] * 0.9
        gl[inside, 3] = 255
        gl[pupil] = (0, 0, 0, 0)
        glow[Y, X] = np.maximum(glow[Y, X], gl)


def paint_throat_glow(glow, big, geo):
    """A faint green fire-glow on the inside of the mouth (the gums and tongue texels of the head and jaw)."""
    g = geo['minecraft:geometry'][0]
    for bn in g['bones']:
        if bn['name'] not in ('tongue', 'tongue2'):
            continue
        for c in bn.get('cubes', []):
            for P, UV in gr.cube_quads(c, 1024, 1024):
                ua, va = UV[0] * TEX
                w, h = (UV[1][0] - UV[0][0]) * TEX, (UV[3][1] - UV[0][1]) * TEX
                if abs(w) < 0.5 or abs(h) < 0.5:
                    continue
                x0, x1 = sorted((ua, ua + w))
                y0, y1 = sorted((va, va + h))
                glow[int(round(y0)):int(round(y1)), int(round(x0)):int(round(x1))] = (30, 120, 26, 255)


def repaint_membrane(mem):
    """Smoky charcoal membranes: keep the old veins and folds as a brightness ratio, recolour everything."""
    a = np.asarray(mem.convert('RGBA')).astype(float)
    lum = 0.299 * a[..., 0] + 0.587 * a[..., 1] + 0.114 * a[..., 2]
    m = a[..., 3] > 0
    ref = np.median(lum[m]) if m.any() else 1.0
    ratio = np.clip(lum / max(ref, 1), 0.35, 1.6) ** 0.8
    H, W = lum.shape
    yy, xx = np.mgrid[0:H, 0:W]
    pts = np.stack([xx.ravel() * 0.25, yy.ravel() * 0.25, np.zeros(H * W)], 1)
    nz = fbm(pts, 18.0, 4).reshape(H, W)
    # smoky dark grey, a shade lighter than the coal-black bones so the wings read against them and the sky
    # (the game darkens the top of the membrane to 70%)
    base = mix(np.array((50, 47, 49.0)), np.array((76, 72, 74.0)), smooth(0.3, 0.8, nz))
    out = a.copy()
    out[..., :3] = np.clip(base * ratio[..., None], 0, 255)
    return Image.fromarray(np.round(out).astype(np.uint8), 'RGBA')


def fix_original(by):
    """Faces of the original model that lie in one plane and would flicker (z-fight) in game."""
    # the lower jaw is exactly as wide as the upper one and overlaps it by a hair at the lip line: narrow it a touch
    for i in (0, 1, 2, 3):
        c = by['jaw']['cubes'][i]
        c['origin'][0] += 0.025
        c['size'][0] -= 0.05
    # the eye shell sits only 0.05 off the skin: lift it a little further so the eye never sinks into the head
    # (and keep its top and bottom off the head's)
    c = by['drogon']['cubes'][0]
    c['origin'][0] = -3.62
    c['size'][0] = 7.24
    c['origin'][1] += 0.04
    c['size'][1] -= 0.08
    # the tongue is modelled curled up 1-2 units above the floor of the jaw with its forked tip out past the snout:
    # whenever the jaw opens that shows as a red stick and loose red lines hanging in the air. Lay it flat on the
    # floor of the jaw (the fork just behind the front teeth); it still rises when he breathes fire (the animator
    # lifts it 15 degrees about its root) and stays hidden inside the head when the mouth is shut.
    t = by['tongue']
    t['rotation'] = [0, 0, 0]
    c = t['cubes'][0]
    c['origin'] = [-1, 33.30, -76.6]
    c.pop('rotation', None)
    c.pop('pivot', None)
    t = by['tongue2']
    t['rotation'] = [0, 0, 0]
    c = t['cubes'][0]
    c['origin'] = [-1.5, 33.36, -79.9]
    c.pop('rotation', None)
    c.pop('pivot', None)
    # wing bones lying flush on each other (arm and finger roots): swell the finger bones a hair
    for side in ('left', 'right'):
        for bn in ('wing9', 'wing13'):
            by[side + bn]['cubes'][0]['inflate'] = 0.03
    # dorsal fin planes on the spine that overlap where body parts meet: move one of each pair off the centre line
    by['Tail']['cubes'][1]['origin'][0] += 0.04
    by['drogon3']['cubes'][1]['origin'][0] -= 0.04


# ======================================================================== main

def main():
    gin, tin, min_, out_dir = sys.argv[1:5]
    mout = sys.argv[5] if len(sys.argv) > 5 else None
    geo = json.load(open(gin))
    g = geo['minecraft:geometry'][0]
    bones = g['bones']
    by = {b['name']: b for b in bones}
    fix_original(by)
    removed = 0
    for bn, idx in DROP.items():
        cubes = by[bn].get('cubes', [])
        keep = [c for i, c in enumerate(cubes) if i not in idx]
        removed += len(cubes) - len(keep)
        by[bn]['cubes'] = keep
    build_spike_table()
    new = []          # (bone, cube)
    hmap = []
    for side in (1, -1):
        for c in skull_boxes(side):
            new.append(('drogon2', c))
        for spec in HORNS:
            for c in build_horn(spec, side):
                new.append((spec['bone'], c))
                hmap.append((spec['name'], side))
        for bone, c in fang_boxes(side):
            new.append((bone, c))
    new += neck_boxes(np.random.default_rng(11))
    k = 0
    for sp in SPIKES:
        for side in ((1, -1) if sp['mirror'] else (1,)):
            for c in build_spike(sp, side, k):
                new.append((sp['bone'], c))
            k += 1
    # texture: upscale the old one 2x (nearest), repaint the old boxes, then pack and paint the new ones
    orig = Image.open(tin).convert('RGBA')
    assert orig.size == (1024, 1024)
    big0 = np.asarray(orig.resize((TEX, TEX), Image.NEAREST)).copy()
    big = big0.copy()
    repaint_old(geo, big, big0)
    glow = np.zeros_like(big)
    paint_eye(big, glow, geo)
    paint_throat_glow(glow, big, geo)
    # free texture: transparent, and outside every old box's faces (see-through faces included: the old wing
    # panels and the saddle are never drawn, but nothing new is painted where an old face could show it)
    used = big[..., 3] > 0
    for bn in g['bones']:
        for c in bn.get('cubes', []):
            for _, UV in gr.cube_quads(c, 1024, 1024):
                u0, u1 = sorted((UV[:, 0].min() * TEX, UV[:, 0].max() * TEX))
                v0, v1 = sorted((UV[:, 1].min() * TEX, UV[:, 1].max() * TEX))
                used[max(0, int(math.floor(v0))):int(math.ceil(v1)), max(0, int(math.floor(u0))):int(math.ceil(u1))] = True
    areas = free_areas(used)
    packer = Packer(areas)
    cubes = [c for _, c in new]
    # biggest rho first so the horns get the best spots
    for c in sorted(cubes, key=lambda c: -c['_paint'].get('rho', 2)):
        assign_face_uvs([c], packer)
    rng = np.random.default_rng(7)
    paint_new(big, cubes, rng)
    for bone, c in new:
        c.pop('_paint')
        by[bone].setdefault('cubes', []).append(c)
    tex = Image.fromarray(big, 'RGBA')
    out = out_dir.rstrip('/') + '/'
    json.dump(geo, open(out + 'cannibal.geo.json', 'w'), separators=(',', ':'))
    tex.save(out + 'cannibal.png', optimize=True)
    Image.fromarray(glow.astype(np.uint8), 'RGBA').save(out + 'cannibal_glow.png', optimize=True)
    repaint_membrane(Image.open(min_)).save(out + 'cannibal_wing_membrane.png', optimize=True)
    if mout:
        json.dump(hmap, open(mout, 'w'))
    total = sum(len(b.get('cubes', [])) for b in bones)
    print(f'removed {removed} old boxes, added {len(new)} ({len(HORNS) * 2} horns, {k} spikes); total {total} boxes; '
          f'texture rows used up to y={packer.y + packer.row}')


if __name__ == '__main__':
    main()
