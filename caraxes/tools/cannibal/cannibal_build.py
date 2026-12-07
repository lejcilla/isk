#!/usr/bin/env python3
"""Rebuild the Cannibal (caraxes:cannibal): his horns after the reference art, a sculpted demon head with cheek
hooks and curled horns behind it, a short, thick armoured neck with a crest of spikes and a mane, a spiked club at
the end of the tail, a fanged grin; black all over (spikes, claws and wings included) but for his pale horns,
glowing green eyes.

usage: cannibal_build.py <orig.geo.json> <orig.png> <orig_membrane.png> <out_dir> [<map.json>]

writes into <out_dir>: cannibal.geo.json, cannibal.png (2048 x 2048), cannibal_wing_membrane.png, cannibal_glow.png

The geometry keeps texture_width/height 1024. The texture is stored at twice that size (2048 x 2048): the game
maps UVs as a fraction of texture_width, so every old box keeps its look (each old texel becomes 2 x 2 pixels)
and the new boxes get per-face UVs at up to 6 pixels per model unit, in half-texel steps. The smooth horns get a
strip each (MESH_RHO pixels per model unit along the horn, MESH_COLS once around it).

Model space: Bedrock units, front = -z, up = +y. None of the head and neck bones are rotated in the rest pose, so
every coordinate here is plain model space. The dragon's left side is +x; everything is built on the left side
and mirrored.

What it does
  * removes the whole old head (drogon2 cubes 0-32: skull, horns, fins, crest planes, flat tooth strips), the old
    lower jaw (jaw 0-7; the hinge plates 8-9 stay), the old eye shell (drogon 0) and the whole old neck: its
    three stepped boxes and its flat spike planes (Neck, Neck2, Neck4, neckfins1-3)
  * a new head, sculpted on the side render (reference image 4; see head_section, jaw_section, head_boxes): a
    rounded loft cut into short segments along z, each a stack of boxes (palate, a broad upper lip, a set-back
    face, the brow, a bony keel) with bevels along the edges, so no flat walls or square corners. The nose slopes
    down to a blunt snout that overhangs a shorter, deep lower jaw; the lips meet on the original lip planes so
    the open mouth shows a palate, gums, the tongue and a dark gullet. On it: a heavy brow and a scowl over a
    deep-set eye, a cheek ridge, cheek and jaw-hinge masses, jowls, a back-of-skull crown, temple bosses,
    nostrils, and bony plates scattered along the brow and beside the keel (face_plates)
  * the eye (eye_boxes): a thin plate on the eye bone (drogon) in the socket, painted as a green almond eye with
    a slit pupil (everything else on it cut out), glowing; the game hides that bone to blink, so the socket shows
  * horns (HORNS). H and H2 traced on the HOTD still (reference picture 1, see ref1map.py: a camera fitted to
    the head, each traced horn lifted onto a plane rising toward the tail, the picture's two horns averaged into
    one symmetric pair); C, U and L traced on the side render (reference image 4, see refmap.py):
      H  the great horns: long, slender, pale; from the outer back corner of the brow they rise up and back in a
         wide V (about 40 degrees up, 30 out), nearly straight, the tip turning up; about 13.6 units long
      H2 the second horns: shorter (about 5 units), beside and below the great horns, along the same line
      C  the cheek hooks: massive, pale, from the cheek behind the jaw hinge forward and down past the lower
         jaw, the tip turning straight down and in (about 11.6 units, 3.3 thick at the root); wide enough
         apart that the jaw opens between them
      U  the upper curled horns, darker grey: from the back of the skull back and down along the upper side of
         the neck, the end curling up (about 18 units, 2.7 thick at the base)
      L  the lower curled horns, darker grey: from under the cheek hook's root back along the lower side of
         the neck, the tip turning up and in (about 11.5 units, 2.2 thick at the root)
    U and L lie along the neck, so they sit on the neck bone Neck4 and bend with it (their roots follow the head)
    These five (MESH_HORNS) are each one smooth piece, not boxes: a tube lofted along the traced centre line
    (build_horn_mesh: MESH_SIDES corners round, rings closer together where the horn bends, a round flare at the
    root sunk into the skin, low slanted growth ridges near the root, closing to a sharp point), with normals
    taken from the surface so the game shades it smoothly. Each horn pair shares one texture strip
    (paint_horn_strip: the colour ramp, the root fading into the hide, darker valleys between the ridges, soft
    grooves and hairline streaks along the horn, a faint mottling; no texel noise). They are written as a Bedrock
    poly_mesh on their bone (drogon2 for H, H2 and C; Neck4 for U and L), which the mod's loader reads
    (BedrockModelLoader.buildMesh). The tail club T is still built of boxes: each segment two or three boxes
    turned about the axis (a star in section), all rotations exact (x, y, z)
  * a shorter neck: the head (drogon2 and everything under it, with the curled horns U and L) sits NECK_SHORTEN
    (12 units) nearer the chest than on the shared skeleton, so the neck is about 37 units long instead of 49; the
    neck bones' pivots in between are squeezed evenly toward the chest (nz, shorten_neck). The head is built
    where the shared skeleton has it and moved at the end; the neck is built straight onto the shorter span
  * a new neck after pictures 9-11 (see neck_profile, neck_plates, neck_spikes): deep and slender where it grows
    out of the back of the skull, flaring into the chest (about 15 wide and 20 deep at the shoulders); a rounded
    section of a wide and a tall box per 2-unit segment plus a keel; rows of heavy scale plates (one along each
    upper and lower edge, three staggered rows down each side, the lowest the biggest) and transverse belly plates
    under the throat; a crest of tall dark spikes standing up along the top (tall behind the head, lower
    mid-neck, tallest and nearly upright at its base), a mane of long thin spines lying back along each upper
    side (two staggered rows), a ragged fringe of dark spines along the throat, a row of hooked thorns along
    each lower side and dark frill spikes behind the jaw hinge. Every piece sits on the neck bone whose stretch
    of z holds it, so the game bends it with the neck
  * the end of the tail (horn T and tail_spikes, after the concept art of him flying): the tail swells into a
    round club and runs out into a long point that turns up a little; around it a crown of spikes along the top
    (the front one tall and nearly upright, the others leaning back), two under it and three splayed out on each
    side. All on the last tail bone (Tail5), so it swings with the tail. The tail's last box and its two flat fin
    planes are shortened (fix_original) so they end inside the club and where it begins
  * spikes on the head: a row of brow blades along each brow, rooted on the new head's upper bevel; a mohawk
    crest traced blade by blade from reference image 4 on the bony keel along the top of the head (short and
    leaning forward over the snout, tall blades up to ~9 units behind the eyes); a beard under the jaw.
    Crest spikes are flat blades (broad from the side, thin from the front)
  * fangs: a row of upper fangs hanging over the lower jaw and lower fangs rising outside the upper jaw, each row
    set into the recessed tooth band of the new head
  * paints him black all over but for his horns: the body near-black (fine scales in 3D, a little lighter on the
    belly plates), the spikes, blades, thorns and claws as black as the hide (RAMPS), the wing bones the same flat
    black as the membranes; the inside of the mouth black with a tinge of green (palate ridges, gums, a black
    gullet). The horns keep their colours: the great horns and cheek hooks pale, the curled horns darker grey.
    Besides them the only colours are the green eyes, the green glow of the throat, the green fire and the ivory
    teeth
  * the wing membranes (paint_membrane): solid coal black, as black as his hide, with no veins, no gradient and
    no lighter edge (only a faint leather grain). The outline is cut by the mod (CannibalWings.java, through
    DragonProfile.wingEdges): deep U-shaped scallops between the fingers, the finger ends bare, a wide arch on the
    inner panel, no tears or holes. The wing's spare strut at the hand, which is no finger of the membrane, is cut
    to a stub (fix_original)
  * writes a glow texture (the eyes and the throat's green fire-glow) for the renderer's emissive pass
"""
import json
import math
import os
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
    # the whole old head goes (head_boxes builds a new one): drogon2 17-20 (the snout, cranium and throat
    # blocks), jaw 0-3 (the lower jaw); the jaw's two hinge plates (jaw 8, 9) stay inside the new head; the old eye
    # shell (drogon 0) gives way to the new eyes
    'drogon2': set(range(0, 33)), 'jaw': {0, 1, 2, 3, 4, 5, 6, 7}, 'drogon': {0},
    # the whole old neck: three stepped boxes (Neck 4, Neck2 0, Neck4 4) and its flat spike planes; neck_boxes()
    # builds the new one
    'Neck': {0, 1, 2, 3, 4}, 'Neck2': {0, 1, 2, 3, 4}, 'Neck4': {0, 1, 2, 3, 4},
    'neckfins1': {0, 1}, 'neckfins2': {0, 1}, 'neckfins3': {0, 1, 2},
}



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
# box turns about the horn's axis per segment; rho: texture pixels per model unit; seg: segment length (rolls, rho
# and seg only matter for a horn built of boxes, the tail club; the others are smooth meshes, see MESH_HORNS).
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
    # the curled horns behind the head (picture 4), darker than the cheek hooks. The upper one grows from the back
    # of the skull, sweeps back and down along the upper side of the neck and curls up at the end; the lower one
    # comes out from under the cheek hook's root and runs back along the lower side of the neck, the tip turning
    # up and in. (z, y) traced on the picture with refmap; x keeps them outside the neck (half width about 5.4
    # there). They lie along the neck, so they sit on the neck bone Neck4: the game bends them with the neck
    # (SpineSkin blends each vertex by its z, all head at the skull, so the roots follow the head) and they
    # never cut into it when the head turns or rears
    dict(name='U', bone='Neck4', ramp='curl', rolls=(0, 30, 60), rho=5, seg=0.5, flare=0.8,
         root=(3.4, 42.1, -59.0),
         model=[(3.4, 42.1, -59.0), (4.3, 42.09, -55.9), (5.3, 41.18, -53.91), (6.1, 40.09, -52.2),
                (6.7, 39.0, -50.49), (7.05, 38.07, -48.98), (7.2, 37.66, -47.61), (7.2, 37.99, -46.33),
                (7.05, 38.92, -45.53), (6.85, 40.2, -45.25), (6.6, 41.43, -45.36)],
         wu=[(0.0, 2.5), (0.176, 2.7), (0.308, 2.26), (0.427, 2.14), (0.542, 1.95), (0.641, 1.9), (0.719, 1.75),
             (0.791, 1.55), (0.859, 1.3), (0.931, 1.0), (1.0, 0.15)]),
    dict(name='L', bone='Neck4', ramp='curl', rolls=(0, 30, 60), rho=5, seg=0.45, flare=0.8,
         root=(4.0, 30.2, -62.2),
         model=[(4.0, 30.2, -62.2), (4.9, 29.79, -60.09), (5.7, 29.46, -58.34), (6.2, 29.07, -56.48),
                (6.45, 28.63, -54.63), (6.5, 28.4, -53.23), (6.4, 28.35, -52.17), (6.2, 28.5, -51.39)],
         wu=[(0.0, 2.2), (0.203, 2.14), (0.373, 1.97), (0.545, 1.55), (0.712, 0.95), (0.836, 0.65), (0.929, 0.4),
             (1.0, 0.1)]),
    # the cheek hooks (pictures 4 and 9): massive pale hooks from a broad base plate on the jaw hinge, behind and
    # below the eye, curving forward and down past the lower jaw, the tip pointing down by the corner of the mouth.
    # They stay outside the lower jaw, so it opens inside their curve
    dict(name='C', bone='drogon2', ramp='tusk', rolls=(0, 30, 60), rho=5, seg=0.48, flare=0.62, root_blend=0.0,
         root=(5.0, 34.95, -60.75),
         model=[(5.0, 34.95, -60.75), (5.6, 32.78, -62.98), (6.0, 31.32, -65.23), (6.15, 29.98, -66.97),
                (6.15, 28.74, -67.97), (6.05, 27.57, -68.21), (5.95, 26.88, -68.36)],
         wu=[(0.0, 3.3), (0.2, 3.1), (0.45, 2.8), (0.65, 2.45), (0.8, 1.7), (0.92, 0.8), (1.0, 0.15)]),
    # the end of the tail (the concept art of him flying): the tail swells into a club and runs out into a long
    # point that turns up a little, ringed with spikes (tail_spikes). It lies on the centre line, so it is built
    # once (center). The tail's last box ends inside its widest part (fix_original)
    dict(name='T', bone='Tail5', ramp='spike', rolls=(0, 30, 60), rho=4, seg=1.1, flare=0, center=True,
         root=(0.0, 35.15, 196.0),
         model=[(0.0, 35.15, 196.0), (0.0, 35.3, 202.0), (0.0, 35.6, 208.0), (0.0, 36.2, 213.0), (0.0, 37.0, 217.5),
                (0.0, 38.0, 221.5)],
         wu=[(0.0, 4.1), (0.2, 5.6), (0.38, 6.2), (0.55, 5.2), (0.72, 3.4), (0.88, 1.6), (1.0, 0.15)]),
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
    # behind the brow (tips up to ~9 units over the skull), shorter blades on the snout leaning forward.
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
    # --- brow blades (picture 1): a row of small blades along each brow ridge, from the bridge of the nose
    # back to the great horn, growing toward it and pointing the same way (up, back and out); rooted on the top of
    # the brow (the head's upper bevel)
    for z, L, W in ((-73.6, 0.9, 0.38), (-72.2, 1.15, 0.42), (-70.8, 1.4, 0.47), (-69.4, 1.7, 0.52),
                    (-68.0, 2.0, 0.58), (-66.6, 2.4, 0.64)):
        s = head_section(z)
        xx = 0.45 * s['hu'] + 0.55 * s['tw'] + (0.25 if z > -70.5 else 0.12)
        y = s['yhi'] + (s['yt'] - s['yhi']) * (s['hu'] - xx) / (s['hu'] - s['tw']) + (0.45 if z > -70.5 else 0.2)
        add_spike_row('drogon2', [(y, z)], [L], [W], [45], 25, 'pale', curve=10, x=xx, blade=0.3)
    # --- beard: under the lower jaw, hanging down and back (moves with the jaw)
    for z, L in ((-78.5, 1.2), (-76.6, 1.6), (-74.6, 1.9), (-72.6, 2.2), (-70.4, 2.5), (-68.2, 2.7), (-66.2, 2.6)):
        s = jaw_section(z)
        add_spike_row('jaw', [(s['yb'] + 0.3, z)], [L], [0.62], [180 - 30], 14, 'spike', curve=-16,
                      x=min(1.7 if z < -71.4 else 2.5, 0.8 * s['bw']))
    neck_spikes()
    tail_spikes()


def add_spike(bone, root, d, L, W, ramp, curve, blade=0.0, lite=False):
    """One spike (left side, mirrored when off the centre line): root (x, y, z), direction d (x outward). lite: four
    segments of one box each (for the many thin spikes of the neck's side rows and fringe)."""
    SPIKES.append(dict(bone=bone, root=tuple(map(float, root)), dir=tuple(map(float, d)), length=L, w=W, ramp=ramp,
                       curve=curve, mirror=abs(root[0]) > 1e-6, blade=blade, lite=lite))


def neck_spikes():
    """The neck's spikes, rooted on the new neck (neck_profile):
    crest   (pictures 9, 10 and the neck render) a crest of tall dark spikes standing up along the top of the neck,
            carrying on from the head's mohawk: tall behind the head, lower along the middle of the neck and
            tallest at its base, where they stand nearly upright; spaced so each reads as a spike of its own
    mane    (the neck render) a mane of long thin spines lying back along each upper side of the neck: a row along
            the upper edge plates and a row down the side, staggered
    fringe  (pictures 9, 10) a ragged fringe of dark spines hanging down and back along the throat, from behind
            the jaw to the chest: a middle row and a row along each side of the throat
    hooks   (picture 9) a row of hooked thorns along each lower side of the neck, pointing out and back with
            the tip curling toward the tail, larger toward the shoulders; they start well behind the jaw hinge
    frill   dark spikes behind the jaw hinge, out, down and back, on the lower edge plates
    The rows are laid out along the shared skeleton's neck (zo) and moved onto the shorter one with nz, each step
    lengthened by 1 / NECK_K so the spikes stand as far apart as before (there are fewer of them); the frill keeps
    its place behind the jaw hinge (it moves back with the head)."""
    crest_len = _table([(0.0, 8.0), (0.25, 7.0), (0.5, 6.3), (0.75, 7.8), (1.0, 9.8)])
    k = 0
    zo = -60.2
    while zo < -13.5:
        z = nz(zo)
        hw, yb, yt = neck_profile(z)
        f = (zo + 60.2) / 46.2                      # 0 behind the head, 1 at the shoulders
        L = crest_len(f) + (0.45 if k % 2 else -0.35)
        a = math.radians(26 - 9 * f)                # from upright, toward the tail
        add_spike(neck_bone(z), (0.0, yt + 0.25, z), (0.0, math.cos(a), math.sin(a)), L, 1.9 + 0.25 * f, 'spike',
                  14, 0.6)
        zo += 2.3 / NECK_K
        k += 1
    # the mane: spines about 35 degrees off the skin, pointing back and a little down, bending further back
    back = np.array([0.0, 0.0, 1.0])
    k = 0
    zo = -57.8
    while zo < -15.0:
        z = nz(zo)
        f = (zo + 57.8) / 42.8
        hw, yb, yt = neck_section(z)
        pc, pa, n = neck_notch(hw, yb, yt, upper=True)
        p = pc + (pa - pc) * (0.35 if k % 2 else 0.6) + n * 0.35
        d = 0.58 * np.array([n[0], n[1], 0.0]) + 0.8 * back - np.array([0.0, 0.12, 0.0])
        add_spike(neck_bone(z), (p[0], p[1], z), d, 6.4 + 1.8 * f + (0.6 if k % 2 else 0.0), 0.95 + 0.15 * f,
                  'spike', 12, 0.6, lite=True)
        zs = z + 1.0
        hs, bs, ts = neck_section(zs)
        H = ts - bs
        d = 0.52 * np.array([1.0, 0.2, 0.0]) + 0.82 * back - np.array([0.0, 0.2, 0.0])
        add_spike(neck_bone(zs), (hs + 0.3, ts - (0.32 if k % 2 else 0.42) * H, zs), d,
                  5.0 + 1.6 * f + (0.5 if k % 2 else 0.0), 0.85 + 0.15 * f, 'spike', 12, 0.6, lite=True)
        zo += 2.0 / NECK_K
        k += 1
    k = 0
    zo = -59.6
    while zo < -15.0:
        z = nz(zo)
        hw, yb, yt = neck_profile(z)
        f = (zo + 59.6) / 44.6
        L = 3.4 + 1.6 * f + (0.8 if k % 2 else -0.4) + 0.3 * math.sin(k * 1.7)
        a = math.radians(34 + 4 * math.sin(k * 2.3))
        add_spike(neck_bone(z), (0.0, yb + 0.25, z), (0.0, -math.cos(a), math.sin(a)), L, 0.85 + 0.25 * f, 'spike',
                  -14, 0.6, lite=True)
        if k % 2 == 0:
            zs = z + 1.2
            hs, bs, _ = neck_profile(zs)
            add_spike(neck_bone(zs), (0.45 * hs, bs + 0.3, zs), (0.3, -0.78, 0.55), L * 0.72, 0.75 + 0.2 * f,
                      'spike', -12, 0.6, lite=True)
        zo += 2.4 / NECK_K
        k += 1
    for i, zo in enumerate((-53.0, -49.0, -45.0, -41.0, -37.0, -33.0)):
        z = nz(zo)
        hw, yb, yt = neck_profile(z)
        H = yt - yb
        y0 = yb + 0.2 * H
        add_spike(neck_bone(z), (hw + 0.25, y0 + 0.12 * 0.6 * H, z), (0.8, -0.38, 0.46), 2.9 + 0.28 * i,
                  0.95 + 0.05 * i, 'pale', 42)
    for zo, L in ((-58.6, 2.6), (-56.6, 2.9), (-54.4, 2.4)):
        z = zo + NECK_SHORTEN
        hw, yb, yt = neck_section(z)
        pc, pa, n = neck_notch(hw, yb, yt, upper=False)
        p = (pc + pa) / 2 + n * 0.3
        add_spike(neck_bone(z), (p[0], p[1], z), (0.75, -0.5, 0.42), L, 0.7, 'spike', -20, lite=True)


def tail_spikes():
    """The spikes around the club at the end of the tail (horn T; the concept art of him flying): a crown along its
    top, the front one standing tall and nearly upright, the ones behind it lower and leaning back more and more;
    two pointing down and back under it; three on each side splayed out and back, so it reads as a fan of points
    from the side and from above. club(z): the club's axis height and radius at z."""
    spec = next(h for h in HORNS if h['name'] == 'T')
    P = np.array(spec['model'])
    zs, ys = P[:, 2], P[:, 1]
    span = zs[-1] - zs[0]

    def club(z):
        t = (z - zs[0]) / span
        w = float(np.interp(t, [a for a, _ in spec['wu']], [b for _, b in spec['wu']]))
        return float(np.interp(z, zs, ys)), w / 2

    for z, L, W, lean in ((199.5, 8.4, 1.7, 10), (203.4, 5.8, 1.55, 28), (207.0, 6.6, 1.6, 38),
                          (210.6, 5.6, 1.45, 48), (214.2, 4.2, 1.2, 56)):
        y, r = club(z)
        a = math.radians(lean)
        add_spike('Tail5', (0.0, y + r - 0.35, z), (0.0, math.cos(a), math.sin(a)), L, W, 'spike', 10, 0.5)
    for z, L, W, ang in ((207.6, 6.0, 1.55, 46), (212.8, 4.4, 1.25, 56)):
        y, r = club(z)
        a = math.radians(ang)
        add_spike('Tail5', (0.0, y - r + 0.35, z), (0.0, -math.cos(a), math.sin(a)), L, W, 'spike', -12, 0.5)
    for z, L, W, elev, d in ((201.8, 5.4, 1.45, 15, (0.85, 0.25, 0.45)), (206.4, 6.2, 1.5, -10, (0.8, -0.1, 0.6)),
                             (211.0, 5.0, 1.3, 20, (0.65, 0.3, 0.7))):
        y, r = club(z)
        e = math.radians(elev)
        add_spike('Tail5', ((r - 0.35) * math.cos(e), y + (r - 0.35) * math.sin(e), z), d, L, W, 'spike', 10,
                  0.5)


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
                  axis_root=C[0].tolist(), root_blend=spec.get('root_blend'))
    # flared base: two short wide boxes around the root, mostly sunk into the skin, in skin colour
    if spec.get('flare'):
        n0, b0, d0 = frames[0]
        # end caps of the segments that still run along the root's axis, measured along it from the root: a collar's
        # caps must keep clear of them (two caps in one plane flicker)
        caps = []
        for i in range(nseg):
            d_ = frames[i][2]
            if d_ @ d0 < 0.9995:
                break
            w = max(width((i + 0.5) / nseg), 0.12)
            L = np.linalg.norm(C[i + 1] - C[i])
            ov = min(0.3 * w, 0.45 * L) if i else bury
            s0, s1 = (C[i] - d_ * ov - C[0]) @ d0, (C[i + 1] - C[0]) @ d0
            caps += [v for j in range(len(spec['rolls'])) for v in (s0 + CAP_STEP * j, s1 - CAP_STEP * j)]
        for fw, fl, off in ((1.5, 0.75, -0.23), (1.22, 1.15, 0.12)):
            o = off * w0
            for _ in range(40):
                ends = [o + sgn * (fl * w0 / 2 - CAP_STEP * j) for j in (0, 1) for sgn in (-1, 1)]
                if min(abs(e - cp) for e in ends for cp in caps) >= 0.02:
                    break
                o += 0.013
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


# ------------------------------------------------------------------------ smooth horns (poly_mesh)

MESH_HORNS = ('H', 'H2', 'C', 'U', 'L')  # built as one smooth mesh each; the rest of HORNS (the tail club) as boxes
MESH_SIDES = 14                          # corners around a horn
MESH_STEP = 0.32                         # most model units between rings along a horn
MESH_TURN = math.radians(7.0)            # most the centre line turns between two rings
MESH_RHO = 10                            # texture pixels per model unit along a horn's strip
MESH_COLS = 48                           # texture pixels around a horn
RING_PERIOD = 0.9                        # model units between the growth ridges near a horn's root
RING_DEPTH = 0.022                       # how far a ridge stands out, as a share of the radius


def horn_curve(spec, side):
    """Centre-line points of a horn (model space, the side's own x)."""
    if 'ref1' in spec:
        r = spec['ref1']
        P, _, _ = ref1map.lift_pair(r['R'], r['L'], spec['root'], r.get('elev', 40.0))
    else:
        P = np.array(spec['model'], float)
    return P * [side, 1, 1]


def horn_width(spec, t):
    wprof = spec['wu']
    return float(np.interp(t, [a for a, _ in wprof], [b for _, b in wprof]))


def ring_weight(t):
    """How strongly the growth ridges show at t along a horn: full at the root, gone by about a third of the way."""
    return 1.0 - smooth(0.08, 0.38, t)


def ring_wave(s, a):
    """The growth ridges at s model units from the root and angle a around the horn: +1 on a ridge, -1 between two.
    A little uneven in spacing and slanted round the horn, as grown rings are."""
    return np.cos(2 * math.pi * s / RING_PERIOD + 0.6 * np.sin(1.3 * s + 0.5) + 0.45 * np.cos(a + 0.4))


def build_horn_mesh(spec, side):
    """One horn as a single smooth tube (a loft of rings along the traced centre line): the same centre line and
    thickness (wu) as the box horns had, a round flare at the root sunk into the skin, low growth ridges near the
    root, closing to a sharp point. Returns the ring grid: positions (R, S+1, 3) with the last column repeating the
    first (the texture seam), normals, the distance s of each ring from the root along the horn, and the root's
    burial depth; the root end is closed by a cap."""
    P = horn_curve(spec, side)
    _, length = catmull(P, 400)
    dense, _ = catmull(P, 1201)
    sd = np.concatenate([[0], np.cumsum(np.linalg.norm(np.diff(dense, axis=0), axis=1))])
    w0 = horn_width(spec, 0.0)
    # ring positions along the horn: at most MESH_STEP apart, closer where the centre line bends (MESH_TURN), near
    # the root's flare, and five to a ridge where the growth ridges are
    tng = np.gradient(dense, sd, axis=0)
    curv = np.linalg.norm(np.gradient(tng / np.linalg.norm(tng, axis=1, keepdims=True), sd, axis=0), axis=1)
    s_list, s = [], 0.0
    while s < length - 0.05:
        s_list.append(s)
        k = float(np.interp(s, sd, curv))
        step = min(MESH_STEP, MESH_TURN / max(k, 1e-6))
        if ring_weight(s / length) > 0.03:
            step = min(step, RING_PERIOD / 5)
        if s < 0.6 * w0:
            step = min(step, 0.12 * w0)
        s += step
    s_list.append(length)
    bury = 0.55 * w0
    s_all = np.array([-bury, -0.5 * bury] + s_list)
    # centre and parallel-transport frame of every ring; behind the root the tube runs straight back into the skull
    cen = np.stack([np.interp(np.clip(s_all, 0, length), sd, dense[:, k]) for k in range(3)], 1)
    tan = np.stack([np.interp(np.clip(s_all, 0, length), sd, np.gradient(dense[:, k], sd)) for k in range(3)], 1)
    tan /= np.linalg.norm(tan, axis=1, keepdims=True)
    d0 = tan[2]
    for i in (0, 1):
        tan[i] = d0
        cen[i] = cen[2] + d0 * s_all[i]
    n, b, d = frame_from(d0, up=(side * 0.6, 0.8, 0.0))
    frames = []
    for i in range(len(s_all)):
        d_new = tan[i]
        v = np.cross(d, d_new)
        sv, cv = np.linalg.norm(v), float(d @ d_new)
        if sv > 1e-9:
            ax = v / sv
            ang = math.atan2(sv, cv)
            K = np.array([[0, -ax[2], ax[1]], [ax[2], 0, -ax[0]], [-ax[1], ax[0], 0]])
            R = np.eye(3) + math.sin(ang) * K + (1 - math.cos(ang)) * K @ K
            n, b = R @ n, R @ b
        d = d_new
        frames.append((n.copy(), b.copy(), d.copy()))
    # radius: the box horns' thickness (a star of rolled boxes about 0.51 w across), a round flare at the root
    # (as wide as the old collar boxes, fading out within about one root width), low ridges near the root, a point
    t_all = np.clip(s_all / length, 0, 1)
    rad = np.array([0.51 * max(horn_width(spec, t), 0.02) for t in t_all])
    flare = spec.get('flare', 0.0)
    rad *= 1 + 0.5 * flare * np.exp(-((np.maximum(s_all, 0) + 0.1 * w0) / (0.45 * w0)) ** 2)
    rad[-1] = 0.0
    S = MESH_SIDES
    ang = np.arange(S + 1) / S * 2 * math.pi
    ridge = (ring_weight(t_all) * (s_all > 0.3 * w0))[:, None] * ring_wave(s_all[:, None], ang[None, :])
    rr = rad[:, None] * (1 + RING_DEPTH * ridge)                     # (rings, corners)
    pos = np.zeros((len(s_all), S + 1, 3))
    rad_dir = np.zeros_like(pos)
    for i, (n_, b_, d_) in enumerate(frames):
        e = np.cos(ang)[:, None] * n_ + np.sin(ang)[:, None] * b_
        rad_dir[i] = e
        pos[i] = cen[i] + rr[i][:, None] * e
    # normals from the surface itself (along and around), turned outward; at the point from the cone's slope
    nrm = np.zeros_like(pos)
    for i in range(len(s_all)):
        ia, ib = max(i - 1, 0), min(i + 1, len(s_all) - 1)
        along = pos[ib] - pos[ia]
        around = np.roll(pos[i][:-1], -1, 0) - np.roll(pos[i][:-1], 1, 0)
        around = np.vstack([around, around[:1]])
        nn = np.cross(around, along)
        flip = np.sum(nn * rad_dir[i], 1) < 0
        nn[flip] *= -1
        ln = np.linalg.norm(nn, axis=1)
        if i == len(s_all) - 1 or np.any(ln < 1e-9):
            dr = (rad[i] - rad[ia]) / max(s_all[i] - s_all[ia], 1e-6)
            nn = rad_dir[i] - dr * frames[i][2]
            ln = np.linalg.norm(nn, axis=1)
        nrm[i] = nn / ln[:, None]
    return dict(pos=pos, nrm=nrm, s=s_all, length=length, bury=bury, w0=w0, cap=(cen[0], -d0))


def horn_strip_size(spec):
    """(width, height) in texture pixels of a horn's strip, its 1 px border included; both sides of the dragon
    share it. The strip lies along the texture's x (root at the left), once around the horn down its y."""
    m = build_horn_mesh(spec, 1)
    return int(math.ceil((m['length'] + m['bury']) * MESH_RHO)) + 2, MESH_COLS + 2


def paint_horn_strip(img, rect, spec):
    """A horn's texture strip: down the strip from the buried root to the point, across it once around. Smooth
    colour only (no texel noise): the horn's colour ramp, the root blending into the hide, soft darker bands in
    the valleys between the growth ridges, faint fluting along the horn and a gentle mottling."""
    x0, y0, W, H = rect
    m = build_horn_mesh(spec, 1)
    L, bury, w0 = m['length'], m['bury'], m['w0']
    W, H = W - 2, H - 2                               # inside the border
    s = -bury + (np.arange(W) + 0.5) / W * (L + bury)  # model units from the root
    a = (np.arange(H) + 0.5) / H * 2 * math.pi
    A, S = np.meshgrid(a, s, indexing='ij')          # (H, W): around down the strip, along across it
    T = np.clip(S / L, 0, 1)
    col = ramp(RAMPS[spec['ramp']], T.ravel()).reshape(H, W, 3)
    rw = ring_weight(T) * (S > 0.3 * w0)
    valley = 0.5 - 0.5 * ring_wave(S, A)                             # 1 between two ridges
    f = 1 - 0.12 * rw * valley
    # the horn's grain: soft grooves along it, wavering, and a few darker hairline streaks
    cyl = lambda r, k: np.stack([np.cos(A).ravel() * r, np.sin(A).ravel() * r, S.ravel() * k], 1)
    warp = fbm(cyl(1.0, 0.3), 1.0, 67).reshape(H, W)
    groove = 0.5 + 0.5 * np.cos(9 * A + 2.4 * warp + 0.8 * np.sin(0.5 * S))
    f *= 1 - 0.07 * groove * smooth(0.06, 0.25, T)
    streak = np.abs(fbm(cyl(1.6, 0.12), 1.0, 31).reshape(H, W) - 0.5)
    f *= 1 - (0.1 if spec['ramp'] == 'tusk' else 0.18) * (1 - smooth(0.0, 0.03, streak)) * smooth(0.1, 0.35, T)
    mott = fbm(cyl(1.3, 0.45), 1.0, 61).reshape(H, W)
    f *= 0.95 + 0.1 * mott
    col = col * f[..., None]
    tb = spec.get('root_blend')
    if tb is None:
        tb = min(0.35, 1.3 * w0 / L)
    skin = mix(COAL, COAL_HI, 0.3)
    wskin = (1 - smooth(0.1 * tb, tb, T)) if tb > 0 else np.zeros_like(T)
    wskin = np.where(S < 0, 1.0, wskin) if tb > 0 else wskin
    col = col * (1 - wskin[..., None]) + skin * wskin[..., None]
    col = np.clip(np.round(col), 0, 255).astype(np.uint8)
    # the border: around the horn it wraps, at the ends it repeats the end column
    col = np.concatenate([col[-1:], col, col[:1]], 0)
    col = np.concatenate([col[:, :1], col, col[:, -1:]], 1)
    img[y0:y0 + H + 2, x0:x0 + W + 2, :3] = col
    img[y0:y0 + H + 2, x0:x0 + W + 2, 3] = 255


def horn_mesh_part(spec, side, rect):
    """One horn's corners and faces for a bone's poly_mesh: positions, normals, uvs (fractions of the texture, v
    counted up from the bottom as Bedrock has it) and quads (the root cap as triangles)."""
    m = build_horn_mesh(spec, side)
    x0, y0, W, H = rect
    x0, y0, W, H = x0 + 1, y0 + 1, W - 2, H - 2      # inside the border
    R, C = m['pos'].shape[:2]
    along = (m['s'] + m['bury']) / (m['length'] + m['bury'])
    pos = m['pos'].reshape(-1, 3)
    nrm = m['nrm'].reshape(-1, 3)
    uu = (x0 + along * W) / TEX
    vv = (y0 + np.arange(C) / (C - 1) * H) / TEX
    uv = np.stack([np.repeat(uu, C), np.tile(1 - vv, R)], 1)
    quads = []
    for i in range(R - 1):
        for j in range(C - 1):
            quads.append((i * C + j, i * C + j + 1, (i + 1) * C + j + 1, (i + 1) * C + j))
    # the root cap: a fan round the centre of the first ring
    c_pos, c_n = m['cap']
    ci = len(pos)
    pos = np.vstack([pos, c_pos])
    nrm = np.vstack([nrm, c_n])
    uv = np.vstack([uv, [(x0 + 0.5) / TEX, 1 - (y0 + H / 2) / TEX]])
    for j in range(C - 1):
        quads.append((ci, j + 1, j, j))
    return dict(pos=pos, nrm=nrm, uv=uv, quads=quads)


def poly_mesh_json(parts, shift_z=0.0):
    """Merge horn parts into one Bedrock poly_mesh (every corner its own position, normal and uv index)."""
    P, N, U, polys = [], [], [], []
    for part in parts:
        base = len(P)
        P += [[round(float(p[0]), 4), round(float(p[1]), 4), round(float(p[2]) + shift_z, 4)] for p in part['pos']]
        N += [[round(float(v), 4) for v in n] for n in part['nrm']]
        U += [[round(float(v), 6) for v in uv] for uv in part['uv']]
        for q in part['quads']:
            corners = [base + k for k in (q if len(set(q)) == 4 else q[:3])]
            polys.append([[k, k, k] for k in corners])
    return {'normalized_uvs': True, 'positions': P, 'normals': N, 'uvs': U, 'polys': polys}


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


# ======================================================================== head

# The head is rebuilt on its two bones (drogon2: skull and upper jaw; jaw: lower jaw) after reference picture 4, its
# outline traced and mapped onto the model with refmap: a loft of short segments along z, each a rounded section of
# stacked boxes (a band at the lips, a wide box over the cheeks, a narrow one over the top, a keel) with a bevel box
# on each corner, so the head reads round from every side. The lips stay on the original planes and the lower jaw
# keeps its hinge, so the teeth, the tongue and the opening mouth work as before.
LIP_UP, LIP_LOW = 33.15351, 33.17691     # bottom of the upper jaw, top of the lower jaw
JAW_BACK = -65.41588                     # back end of the lower jaw (the original's; the hinge is just behind it)
BAND = 1.72                              # height of the upper jaw's tooth band (the lower teeth rise along it)
JAW_BAND = 30.75                         # the lower jaw's tooth band reaches down to here (the upper fangs hang along it)


def _table(pts):
    """Smooth (monotone cubic) profile through (z, value) points, held constant past the ends."""
    from scipy.interpolate import PchipInterpolator
    zs, vs = zip(*pts)
    f = PchipInterpolator(zs, vs)
    return lambda z: float(f(min(max(z, zs[0]), zs[-1])))


# upper head along z: half width at the lips; how far the upper lip and cheek bulge out past it; top; height of the
# upper bevel; half width of the top as a share of the cheek's; height of the keel over the top
HEAD_W = _table([(-81.0, 1.85), (-80.5, 2.2), (-79.8, 2.42), (-78.0, 2.55), (-75.0, 2.75), (-72.0, 2.98),
                 (-69.0, 3.28), (-66.5, 3.55), (-65.0, 3.65), (-61.2, 3.7)])
HEAD_OUT = _table([(-81.0, 0.3), (-79.5, 0.45), (-75.0, 0.55), (-71.0, 0.65), (-68.0, 0.75), (-66.0, 0.85),
                   (-63.5, 0.9), (-61.2, 0.85)])
HEAD_TOP = _table([(-81.0, 35.95), (-80.5, 36.75), (-79.8, 37.75), (-79.0, 38.75), (-78.2, 39.55), (-77.3, 40.0),
                   (-74.0, 40.1), (-71.0, 40.15), (-68.5, 40.3), (-66.0, 40.65), (-63.5, 40.95), (-61.2, 41.0)])
HEAD_BEVEL = _table([(-81.0, 0.9), (-80.0, 1.2), (-79.0, 1.5), (-77.0, 1.75), (-73.0, 1.75), (-70.0, 1.3), (-67.5, 1.0),
                     (-65.0, 1.3), (-61.2, 1.5)])
HEAD_INSET = _table([(-81.0, 0.1), (-79.5, 0.3), (-75.0, 0.4), (-70.0, 0.4), (-67.5, 0.25), (-65.0, 0.35),
                     (-61.2, 0.35)])
HEAD_TOPW = _table([(-81.0, 0.5), (-78.0, 0.55), (-70.0, 0.58), (-61.2, 0.62)])
KEEL_H = _table([(-81.0, 0.2), (-79.5, 0.5), (-79.0, 0.75), (-74.0, 0.8), (-72.0, 1.2), (-68.5, 1.3), (-66.5, 1.6), (-61.2, 1.6)])
# lower jaw along z: bulge below the tooth band, bottom, height of the lower bevel
JAW_OUT = _table([(-80.3, 0.22), (-79.0, 0.3), (-75.0, 0.38), (-70.0, 0.45), (JAW_BACK, 0.4)])
JAW_BOT = _table([(-80.3, 29.4), (-79.8, 28.4), (-79.0, 27.8), (-77.0, 27.4), (-73.0, 27.1), (-69.0, 26.95),
                  (-66.5, 27.0), (JAW_BACK, 27.25)])
JAW_BEVEL = _table([(-80.3, 0.7), (-79.0, 1.1), (-75.0, 1.3), (-70.0, 1.2), (JAW_BACK, 1.2)])

# segment ends: short at the nose, which rounds off quickly; one segment holds the eye
HEAD_EDGES = [-81.0, -80.55, -80.05, -79.5, -78.9, -78.25, -77.5, -76.5, -75.3, -74.1, -72.85, -71.6, -70.35,
              -68.85, -66.15, -64.9, -63.4, -61.2]
JAW_FRONT = -80.3                        # the lower jaw is shorter than the upper: the snout overhangs it
JAW_EDGES = [JAW_FRONT, -79.95, -79.38, -78.73, -78.08, -77.24, -76.17, -75.1, -73.82, -72.57, -71.24, -69.96,
             -68.62, -67.14, JAW_BACK]


def _seg(edges, z):
    i = int(np.clip(np.searchsorted(edges, z, side='right') - 1, 0, len(edges) - 2))
    return edges[i], edges[i + 1]


def head_section(z):
    """The upper head's section at z (constant along a segment): lip half width W, cheek half width hw, top of the
    tooth band, top of the cheek box yhi, top yt, top half width tw, keel top, the segment's ends."""
    z0, z1 = _seg(HEAD_EDGES, z)
    m = (z0 + z1) / 2
    W = HEAD_W(m)
    hw = W + HEAD_OUT(m)
    yt = HEAD_TOP(m)
    band = LIP_UP + BAND
    yhi = yt - HEAD_BEVEL(m)
    hu = hw - HEAD_INSET(m)
    return dict(W=W, hw=hw, band=band, ymid=band + 0.42 * max(yhi - band, 0.0), hu=hu, yhi=yhi, yt=yt,
                tw=HEAD_TOPW(m) * hu, keel=yt + KEEL_H(m), kw=0.5 + 0.02 * (m + 81.25), z0=z0, z1=z1)


def jaw_section(z):
    """The lower jaw's section at z: lip half width W (a hair narrower than every upper jaw segment over it, so
    no two side faces share a plane), half width below the tooth band hw, top of the lower bevel ylo, bottom yb, bottom half width."""
    z0, z1 = _seg(JAW_EDGES, z)
    m = (z0 + z1) / 2
    W = min(head_section(q)['W'] for q in np.linspace(z0, z1, 9)) - 0.03
    hw = W + JAW_OUT(m)
    yb = JAW_BOT(m)
    return dict(W=W, hw=hw, ylo=yb + JAW_BEVEL(m), yb=yb, bw=0.55 * hw, z0=z0, z1=z1)


def band_width(section, z, w):
    """Narrowest lip half width under a tooth that spans z +- w/2 (it may straddle two segments)."""
    return min(section(z - w / 2)['W'], section(z)['W'], section(z + w / 2)['W'])


def crest_top(z):
    """Top of the head's keel at z, for rooting the crest spikes."""
    return head_section(z)['keel']


EYE = (head_section(-67.5)['hu'] + 0.05, 38.5, -67.5)   # left eye centre, on the side of the eye segment
EYE_R = 0.95                                           # eye radius (model units)
NOSTRIL = None                                         # left nostril centre (set in head_boxes)


def bevel(pa, pb, z0, z1, depth, paint):
    """A box along z whose outer face runs from pa to pb (x, y; left side) and reaches depth inward."""
    pa, pb = np.asarray(pa, float), np.asarray(pb, float)
    d = pb - pa
    L = float(np.linalg.norm(d))
    n = np.array([d[1], -d[0]]) / L
    mid = (pa + pb) / 2
    if n @ (mid - [0.0, 36.0]) < 0:
        n = -n
    ey = np.array([n[0], n[1], 0.0])
    ez = np.array([0.0, 0.0, 1.0])
    ex = np.cross(ey, ez)
    c = np.array([mid[0] - n[0] * depth / 2, mid[1] - n[1] * depth / 2, (z0 + z1) / 2])
    return obox(c, np.column_stack([ex, ey, ez]), [L, depth, z1 - z0], paint)


def mirror_x(c):
    """The same box mirrored to the other side (x -> -x)."""
    M = bed_matrix(c['rotation'])
    S = np.diag([-1.0, 1.0, 1.0])
    Mm = S @ M @ S
    piv = np.array(c['pivot']) * [-1, 1, 1]
    size = c['size']
    return obox(piv, Mm, size, dict(c['_paint']))


def head_boxes():
    """Every box of the new head: (bone, cube)."""
    global NOSTRIL
    out = []
    skin = dict(kind='skin', part='skull', rho=4, rho_ns=2)

    def both(bone, c):
        out.append((bone, c))
        out.append((bone, mirror_x(c)))

    # ---- upper head (drogon2)
    for z0, z1 in zip(HEAD_EDGES, HEAD_EDGES[1:]):
        s = head_section((z0 + z1) / 2)
        W, hw, band, yhi, yt, tw = s['W'], s['hw'], s['band'], s['yhi'], s['yt'], s['tw']
        ym, hu = s['ymid'], s['hu']
        lay = [(W, LIP_UP, band + 0.35, 'palate'),             # the lips' band: the teeth stand along its sides
               (hw, band, ym, 'skull'),                        # the broad upper lip
               (hu, ym - 0.3, yhi, 'skull'),                   # the face above it, set back a little
               (tw, yhi - 0.4, yt, 'skull'),                   # top
               (s['kw'], yt - 0.35, s['keel'], 'skull')]       # keel the crest grows from
        for j, (a, y0, y1, part) in enumerate(lay):
            c = (0.0, (y0 + y1) / 2, (z0 + z1) / 2 + CAP_STEP * j)
            out.append(('drogon2', obox(c, np.eye(3), [2 * a, y1 - y0, z1 - z0], dict(skin, part=part))))
        sh = CAP_STEP * 5
        # bevels: the upper corner (face to top), the crease over the upper lip, the underside of the upper lip
        both('drogon2', bevel((hu, yhi), (tw, yt), z0 + sh, z1 + sh, 0.9, dict(skin)))
        both('drogon2', bevel((hw, ym), (hu, ym + 0.42), z0 + sh + CAP_STEP, z1 + sh + CAP_STEP, 0.5, dict(skin)))
        both('drogon2', bevel((W, band - 0.3), (hw, band), z0 + sh + 2 * CAP_STEP, z1 + sh + 2 * CAP_STEP, 0.45,
                              dict(skin)))
    # throat behind the lower jaw (its front is the back of the open mouth)
    out.append(('drogon2', obox((0.0, (28.3 + LIP_UP + 0.5) / 2, (-65.7 - 61.4) / 2), np.eye(3),
                                [2 * 3.93, LIP_UP + 0.5 - 28.3, 65.7 - 61.4], dict(skin, part='throat'))))

    def add(centre, size, rot, part='skull', bone='drogon2'):
        c = obox(centre, bed_matrix(rot), size, dict(skin, part=part))
        both(bone, c)
        return c

    e = head_section(EYE[2])
    # the eye in a socket under a heavy brow (a ridge over it and a hump behind it), a cheek ridge under it
    add((e['hu'] + 0.3, 40.05, -67.7), (1.5, 1.35, 6.6), (-7, 8, -14))
    add((e['hu'] - 0.25, 40.75, -66.4), (1.6, 1.3, 4.2), (-10, 10, -30))
    add((e['hw'] - 0.12, 37.05, -67.4), (1.05, 1.15, 6.4), (-4, 5, 8))
    # the brow carries on toward the snout, lower (a scowl)
    f = head_section(-72.3)
    add((0.5 * (f['hu'] + f['tw']) + 0.35, 0.5 * (f['yhi'] + f['yt']) + 0.3, -72.3), (1.05, 0.95, 4.2), (-11, 5, -35))
    # heavy rounded cheeks under and behind the eye, over the corner of the mouth
    add((e['hw'] + 0.12, 35.95, -66.0), (1.4, 2.3, 5.2), (0, 7, 16))
    add((e['hw'] + 0.05, 36.15, -65.7), (1.3, 2.0, 5.6), (-5, 4, -14))
    # jowls: the jaw muscles bulge out low on the back of the lower jaw (the jaw opens inside the cheek hooks)
    for z0, z1, y, h in ((-74.0, -69.6, 28.95, 2.1), (-70.2, -65.6, 28.75, 2.4)):
        a, b = jaw_section(z0 + 0.3), jaw_section(z1 - 0.3)
        add((0.5 * (a['hw'] + b['hw']) + 0.05, y, 0.5 * (z0 + z1)), (1.0, h, z1 - z0),
            (0, math.degrees(math.atan2(b['hw'] - a['hw'], z1 - z0)), -12), part='jaw', bone='jaw')
    # back-of-skull crown the great horns grow from (one per side, meeting in the middle)
    add((1.7, 40.1, -61.6), (3.4, 4.6, 7.8), (-8, 0, 0))
    # cheek / jaw-hinge mass behind the mouth: the cheek hooks grow out of it
    add((4.45, 34.4, -61.7), (2.9, 6.8, 7.2), (0, 4, 0))
    add((4.6, 34.9, -61.2), (2.2, 5.2, 5.6), (8, 6, 22))
    # temple boss the second horn grows from
    add((4.3, 40.0, -64.6), (1.2, 1.4, 2.4), (0, 10, 0))
    # nostril: a raised rim on the upper bevel near the front of the snout
    s = head_section(-78.7)
    pa, pb = np.array([s['hu'], s['yhi']]), np.array([s['tw'], s['yt']])
    p = pa + (pb - pa) * 0.32
    dd = (pb - pa) / np.linalg.norm(pb - pa)
    nn = np.array([-dd[1], dd[0]]) if dd[1] < 0 else np.array([dd[1], -dd[0]])
    NOSTRIL = (float(p[0] + nn[0] * 0.1), float(p[1] + nn[1] * 0.1), -78.75)
    both('drogon2', bevel(p - dd * 0.5 + nn * 0.14, p + dd * 0.5 + nn * 0.14, -79.35, -78.1, 0.5,
                          dict(skin, part='skull')))

    # ---- lower jaw (jaw)
    for z0, z1 in zip(JAW_EDGES, JAW_EDGES[1:]):
        s = jaw_section((z0 + z1) / 2)
        W, hw, ylo, yb, bw = s['W'], s['hw'], s['ylo'], s['yb'], s['bw']
        lay = [(W, JAW_BAND - 0.35, LIP_LOW, 'jawfloor'),       # the lips' band: the upper fangs hang along it
               (hw, ylo, JAW_BAND, 'jaw'),                     # the jaw's bulk under it
               (bw, yb, ylo + 0.4, 'jaw')]                     # its underside
        for j, (a, y0, y1, part) in enumerate(lay):
            c = (0.0, (y0 + y1) / 2, (z0 + z1) / 2 + CAP_STEP * j)
            out.append(('jaw', obox(c, np.eye(3), [2 * a, y1 - y0, z1 - z0], dict(skin, part=part))))
        sh = CAP_STEP * 3
        both('jaw', bevel((hw, ylo), (bw, yb), z0 + sh, z1 + sh, 0.9, dict(skin, part='jaw')))
        both('jaw', bevel((W, JAW_BAND + 0.28), (hw, JAW_BAND), z0 + sh + CAP_STEP, z1 + sh + CAP_STEP, 0.45,
                          dict(skin, part='jaw')))
    return out


def face_plates():
    """Bony scales on the face (picture 4's rough, armoured snout): a row along each upper bevel of the snout, a
    row down the face under it, one each side of the keel on top, a few round the eye. Each plate lies on the face
    under it, its rear edge lifted a little; neighbours are turned and sized a little differently (no two faces in
    one plane)."""
    out = []
    k = [0]

    def plate(c, n, size, tilt=8.0):
        n = np.asarray(n, float)
        n /= np.linalg.norm(n)
        along = np.array([0.0, 0.0, 1.0]) - n * n[2]
        along /= np.linalg.norm(along)
        across = np.cross(along, n)
        odd = k[0] % 2
        k[0] += 1
        a = math.radians((1 if odd else -1) * (2.0 + 1.3 * (k[0] % 3)))
        al = math.cos(a) * along + math.sin(a) * across
        ac = -math.sin(a) * along + math.cos(a) * across
        sz = [size[0] * (1 + 0.05 * odd), size[1], size[2] * (1 - 0.04 * (k[0] % 3))]
        ctr = np.asarray(c, float) + n * (size[1] / 2 - 0.13)
        box = scale_plate(ctr, n, ac, al, sz, tilt + 2 * (k[0] % 2), dict(kind='scale', part='head', rho=6))
        out.append(('drogon2', box))
        out.append(('drogon2', mirror_x(box)))

    rng = np.random.default_rng(5)
    z = -78.3
    while z < -70.2:
        s = head_section(z)
        pa, pb = np.array([s['hu'], s['yhi']]), np.array([s['tw'], s['yt']])
        d = pb - pa
        n = np.array([d[1], -d[0]]) / np.linalg.norm(d)
        f = rng.uniform(0.3, 0.7)
        p = pa + d * f
        L = rng.uniform(0.75, 1.3)
        plate((p[0], p[1], z + L / 2), (n[0], n[1], 0.0), (rng.uniform(0.55, 0.85) * np.linalg.norm(d), 0.3, L))
        z += L * rng.uniform(0.95, 1.25)
    z = -77.6
    while z < -69.6:
        s = head_section(z)
        L = rng.uniform(0.7, 1.15)
        plate((s['kw'] + rng.uniform(0.4, 0.75), s['yt'], z + L / 2), (0.25, 1.0, 0.0),
              (rng.uniform(0.65, 0.95), 0.28, L))
        z += L * rng.uniform(1.0, 1.4)
    e = head_section(EYE[2])
    for y, z, w in ((38.85, -65.55, 1.0), (37.95, -65.45, 0.9), (38.4, -64.5, 1.0)):
        s = head_section(z)
        plate((s['hu'], y, z), (1.0, 0.0, 0.25), (w, 0.3, 1.0))
    return out


def eye_boxes():
    """The eyes: a thin plate over each socket on bone 'drogon' (the game hides that bone to blink, which leaves
    the socket's skin: a shut eye). Only the eye itself is opaque."""
    out = []
    c = obox((EYE[0] + 0.04, EYE[1], EYE[2]), np.eye(3), [0.08, 1.75, 2.7], dict(kind='eye', side=1, rho=10))
    out.append(('drogon', c))
    m = mirror_x(c)
    m['_paint']['side'] = -1
    out.append(('drogon', m))
    return out


def fang_boxes(side):
    """Teeth along the closed mouth, as flat ivory blades (broad along the jaw, thin across it): upper teeth hang
    from the lip line down the outside of the lower jaw's tooth band, lower teeth rise up the outside of the upper
    jaw's, in between. Each tooth's top sits exactly on the lip line and its inner face just inside the band, so no
    root shows and nothing lies flush with the skin."""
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
        # upper teeth stand along the lower jaw's band, lower teeth along the upper jaw's
        x_in = (band_width(jaw_section, z, W) - 0.05) if sgn < 0 else (band_width(head_section, z, W) - 0.07)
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
#
# The neck is shorter than the shared skeleton's: the whole head (the bone drogon2 with everything under it, and
# the curled horns U and L that grow from the back of the skull) sits NECK_SHORTEN nearer the chest, and the neck
# bones' pivots between the head and the chest are squeezed evenly toward it (nz). Head, horns and the spikes tied
# to the head are built where the shared skeleton has them and moved at the end (shorten_neck); the neck itself is
# built straight between the moved head and the chest.
NECK_SHORTEN = 12.0                      # how much nearer the chest the head sits (model units): 49 -> 37 long
NECK_HEAD_OLD = -61.6                    # the neck's head end on the shared skeleton (inside the back of the skull)
NECK_Z1 = -12.6                          # body end (inside the chest): nothing behind it moves
NECK_K = (NECK_Z1 - (NECK_HEAD_OLD + NECK_SHORTEN)) / (NECK_Z1 - NECK_HEAD_OLD)


def nz(z):
    """z on the shared skeleton -> z on the Cannibal: in front of the neck moved back by NECK_SHORTEN, along the
    neck squeezed evenly toward the chest, behind it unchanged."""
    if z >= NECK_Z1:
        return z
    if z <= NECK_HEAD_OLD:
        return z + NECK_SHORTEN
    return NECK_Z1 + (z - NECK_Z1) * NECK_K


NECK_Z0 = nz(NECK_HEAD_OLD)              # head end (inside the back of the skull)
NECK_JOINTS = (nz(-46.44389), nz(-30.44389))     # Neck4 | Neck2 | Neck (the bones' pivots, see shorten_neck)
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


COAL = np.array((13, 13, 15), float)
COAL_HI = np.array((31, 31, 34), float)
COAL_DK = np.array((6, 6, 7), float)
BELLY = np.array((24, 23, 24), float)
GREEN_SHEEN = np.array((13, 18, 14), float)
MEMBRANE = COAL                         # the wings' leather: as black as his hide

# He is black all over but for his horns: the great horns (H, H2: 'horn') and cheek hooks (C: 'tusk') pale, the
# curled horns (U, L: 'curl') darker grey, each ramp from the skin at the root. Every spike, blade and thorn
# ('pale', 'spike', 'dark', the tail club included) is as black as his hide, no lighter than its highlights
# (COAL_HI), only a shade glossier toward the tip
_SPIKE_BLACK = [(0.0, (12, 12, 13)), (0.6, (17, 17, 19)), (1.0, (26, 26, 28))]
RAMPS = {   # root -> tip
    'horn': [(0.0, (26, 26, 27)), (0.12, (48, 50, 47)), (0.32, (86, 92, 84)), (0.55, (124, 132, 119)),
             (0.8, (160, 167, 151)), (1.0, (186, 191, 176))],
    'tusk': [(0.0, (88, 92, 84)), (0.15, (128, 133, 121)), (0.5, (164, 169, 154)), (1.0, (200, 203, 188))],
    'curl': [(0.0, (20, 20, 21)), (0.12, (36, 38, 36)), (0.4, (66, 70, 64)), (0.75, (92, 97, 89)),
             (1.0, (118, 122, 112))],
    'pale': _SPIKE_BLACK, 'spike': _SPIKE_BLACK, 'dark': _SPIKE_BLACK,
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
    scale = 0.85 if part in ('head', 'skull', 'jaw', 'palate', 'jawfloor', 'throat') else (
        1.05 if part in ('neck', 'belly') else 1.25)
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
    crack = (1 - smooth(0.0, 0.035, crk)) * smooth(0.1, 0.35, t) * (0.12 if info['ramp'] == 'tusk' else 0.35)
    wear = fbm(pos * 3.0, 2.0, 17)
    f = (1 - ring_w * (1 - ring)) * (1 - gro_w * (1 - gro)) * (1 - crack) * (0.93 + 0.14 * wear)
    col = col * f[:, None]
    # the root blends into the coal skin over about one root width
    tb = info.get('root_blend')
    if tb is None:
        tb = min(0.35, 1.3 * info['w0'] / L)
    wskin = 1 - smooth(0.1 * tb, tb, t) if tb > 0 else np.zeros_like(t)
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
    col = mix(base, COAL_HI * 1.3, np.clip(0.45 * keel + 0.4 * dome + 0.25 * rim + 0.12 * (grain - 0.5), 0, 1))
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


# the inside of the mouth: black with a tinge of green (no red), so the green glow of the throat stands out
MOUTH = np.array((14, 22, 15), float)
MOUTH_DK = np.array((5, 8, 5), float)
GUM = np.array((18, 28, 19), float)


def mouth_texels(pos, n, part):
    """Inside of the mouth, by part and face: the palate (underside of the upper jaw), the floor of the lower jaw,
    the back of the throat; the gums along the lips between the teeth. None where the face is ordinary skin."""
    k = len(pos)
    ridge = 0.5 + 0.5 * np.cos(pos[:, 2] * 2 * math.pi / 0.85 + 2.0 * fbm(pos * 1.5, 1.0, 51))
    if part == 'palate' and n[1] < -0.7 and pos[:, 2].mean() > JAW_FRONT or part == 'jawfloor' and n[1] > 0.7:
        sec = head_section if part == 'palate' else jaw_section
        W = np.array([sec(z)['W'] for z in pos[:, 2]])
        edge = smooth(0.55, 0.1, W - np.abs(pos[:, 0]))         # 1 at the lips, 0 inside
        deep = smooth(-72.0, -66.0, pos[:, 2])                  # darker toward the throat
        col = mix(MOUTH_DK, MOUTH, (0.45 + 0.4 * ridge) * (1 - 0.6 * deep))
        return mix(col, GUM, 0.7 * edge)
    if part == 'throat' and n[2] < -0.7:
        r = np.hypot(pos[:, 0] / 3.9, (pos[:, 1] - 31.6) / 2.6)
        return mix(np.array((2.0, 4, 2)), MOUTH_DK * 1.2, smooth(0.2, 0.9, r) * (0.7 + 0.3 * ridge))
    if part == 'palate' and abs(n[0]) > 0.7:
        gum = smooth(LIP_UP + 0.42, LIP_UP + 0.12, pos[:, 1])
    elif part == 'jawfloor' and abs(n[0]) > 0.7:
        gum = smooth(LIP_LOW - 0.42, LIP_LOW - 0.12, pos[:, 1])
    else:
        return None
    if not gum.any():
        return None
    base = skin_colour(pos, np.repeat(n[None], k, 0), 'head')
    return mix(base, mix(MOUTH_DK, GUM, 0.5 + 0.3 * ridge), gum)


def nostril_dark(pos, col):
    """Darken the nostrils (a hole with a dark rim) on the skin round NOSTRIL, both sides."""
    if NOSTRIL is None:
        return col
    q = pos.copy()
    q[:, 0] = np.abs(q[:, 0])
    r = np.linalg.norm((q - np.array(NOSTRIL)) / [1.0, 1.0, 1.5], axis=1)
    return mix(col, np.array((4.0, 3, 3)), smooth(0.48, 0.22, r))


def paint_eye_box(img, glow, c):
    """The eye plate: on its outer face a toxic green almond eye with a black slit pupil and a dark lid rim, the
    rest of the plate see-through; the iris also goes into the glow texture."""
    info = c['_paint']
    side = info['side']
    for X, Y, pos, n in box_texels(c, 1024, RES):
        if n[0] * side < 0.9:
            img[Y, X, 3] = 0
            continue
        dz = pos[:, 2] - EYE[2]
        dy = pos[:, 1] - EYE[1]
        dyy = dy - 0.2 * dz                          # the outer (back) corner lifted: an angry slant
        r = np.sqrt((dz / (EYE_R * 1.36)) ** 2 + (dyy / (EYE_R * 0.8)) ** 2)
        inside = r < 0.86
        rim = (r >= 0.86) & (r < 1.0)
        iris = mix(np.array((40, 150, 24.0)), np.array((150, 255, 70.0)), smooth(0.85, 0.15, r))
        iris = mix(iris, np.array((22, 70, 12.0)), smooth(0.62, 0.84, r))         # dark ring at the iris' edge
        slit = np.abs(dz) < 0.16 * (1 - 0.55 * np.clip(np.abs(dyy) / (0.8 * EYE_R), 0, 1))
        pupil = slit & inside
        halo = (np.abs(dz) < 0.32) & inside & ~pupil
        col = np.zeros((len(X), 3))
        col[rim] = (6, 6, 7)
        col[inside] = iris[inside]
        col[halo] = col[halo] * 0.7
        col[pupil] = (4, 6, 3)
        img[Y, X, :3] = np.clip(col, 0, 255)
        img[Y, X, 3] = np.where(inside | rim, 255, 0)
        gl = np.zeros((len(X), 4))
        gl[inside, :3] = col[inside] * 0.95
        gl[inside, 3] = 255
        gl[pupil] = (0, 0, 0, 0)
        glow[Y, X] = np.maximum(glow[Y, X], gl)


def paint_new(img, glow, cubes, rng):
    a = img
    for c in cubes:
        info = c['_paint']
        if info['kind'] == 'eye':
            paint_eye_box(img, glow, c)
            continue
        for X, Y, pos, n in box_texels(c, 1024, RES):
            if info['kind'] == 'skin':
                part = info.get('part', 'skull')
                col = mouth_texels(pos, n, part)
                if col is None:
                    col = skin_colour(pos, np.repeat(n[None], len(X), 0), part)
                if part in ('skull', 'palate'):
                    col = nostril_dark(pos, col)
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
    and tongue (turned black-green); claws and wing bones black."""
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
                    col = mix(col, COAL, 0.6)
                if part == 'wingarm':
                    # the wing bones: the same flat black as the membrane (no scales, no lighter belly bands)
                    col = MEMBRANE[None] * (0.94 + 0.12 * fbm(pos, 5.0, 11))[:, None]
                if part == 'tailfin':
                    col = mix(col, np.array((8, 8, 9.0)), 0.3)
                # mouth: black-green gums and tongue (the tongue glows green through the glow texture)
                mouth = mix(MOUTH_DK, GUM, np.clip(lum / 150.0, 0, 1))
                col = np.where(keep_mouth[:, None], mouth, col)
                col = np.where(teeth[:, None], np.array((214, 206, 184.0)) * (lum / 200.0)[:, None] ** 0.3, col)
                a[Y, X, :3] = np.clip(col, 0, 255)
                a[Y, X, 3] = al
    return done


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


def paint_membrane(N, seed=3):
    """The wing membranes: solid coal black, the same black as his hide (COAL), with no veins, no gradient and no
    lighter edge; only a faint leather grain, a level or two either way, so up close it is still skin. The game's
    lighting shades the folds."""
    from scipy import ndimage
    rng = np.random.default_rng(seed)
    grain = ndimage.gaussian_filter(rng.normal(0, 1.0, (N, N)), 0.7) * 2.2
    out = np.zeros((N, N, 4))
    out[..., :3] = np.clip(MEMBRANE[None, None] + grain[..., None], 0, 255)
    out[..., 3] = 255
    return Image.fromarray(np.round(out).astype(np.uint8), 'RGBA')


STRUT_STUB = 4.0                         # length left of the wing's spare strut (fix_original)
TAIL5_LEN = 27.5                         # length left of the tail's last box: it ends inside the club (fix_original)
TAIL5_FIN = 18.3                         # length left of the tail's last fin planes: they end where the club begins


def fix_original(by):
    """Faces of the original model that lie in one plane and would flicker (z-fight) in game."""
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
    # the wing's spare strut (wing10 cube 0, from the hand back toward the body) is no finger of the membrane; the
    # Cannibal's deep inner scallop (CannibalWings) would leave it sticking out bare into the air, and the art has
    # four fingers. Cut it to a stub at the hand. It stays cube 0 with its turn, which WingFold reads as the
    # folding reference
    # the tail's last box ends inside the club at the tip (horn T): its square end would show through the club's
    # round sides where they narrow toward the point
    c = by['Tail5']['cubes'][0]
    assert c['size'][2] == 35
    c['size'][2] = TAIL5_LEN
    for face, i in (('east', 0), ('west', 0), ('up', 1), ('down', 1)):
        u = c['uv'][face]['uv_size']
        u[i] = math.copysign(TAIL5_LEN, u[i])
    # its two fin planes (the flat fringe of spikes cut out of the texture, a fan widening to the tip) end where the
    # club begins: their square cut-out spikes would stick out all over it. The front of each plane keeps its strip
    # of the texture, shortened in proportion
    for c in by['Tail5']['cubes'][1:3]:
        assert c['size'][1] == 0 and c['size'][2] == 46
        f = TAIL5_FIN / c['size'][2]
        for face, i in (('east', 0), ('west', 0), ('up', 1), ('down', 1)):
            c['uv'][face]['uv_size'][i] *= f
        c['size'][2] = TAIL5_FIN
    for side, s in (('left', 1), ('right', -1)):
        c = by[side + 'wing10']['cubes'][0]
        assert c['size'][0] == 98 and abs(c['rotation'][1]) == 100
        if s < 0:                       # mirrored: the hand end is at origin + size
            c['origin'][0] += c['size'][0] - STRUT_STUB
        for face in ('north', 'south', 'up', 'down'):      # the long faces: same texture start, shorter strip
            u = c['uv'][face]['uv_size']
            u[0] = math.copysign(STRUT_STUB, u[0])
        c['size'][0] = STRUT_STUB


def shorten_neck(bones, by, at_skull):
    """Moves the head NECK_SHORTEN nearer the chest (see nz): drogon2 and every bone under it, with all their cubes
    (old and new), and the cubes in at_skull (the curled horns on Neck4, built where they leave the skull). The
    neck bones' pivots are squeezed toward the chest with nz. The neck's own cubes are built on the shorter neck
    already (NECK_Z0, NECK_JOINTS), so they stay. Every cube has its own pivot, so moving origin and pivot is a
    plain shift."""
    head = {'drogon2'}
    grown = True
    while grown:
        grown = False
        for b in bones:
            if b.get('parent') in head and b['name'] not in head:
                head.add(b['name'])
                grown = True

    def shift(c):
        c['origin'][2] = round(c['origin'][2] + NECK_SHORTEN, 5)
        if 'pivot' in c:
            c['pivot'][2] = round(c['pivot'][2] + NECK_SHORTEN, 5)

    for name in head:
        by[name]['pivot'][2] = round(by[name]['pivot'][2] + NECK_SHORTEN, 5)
        for c in by[name].get('cubes', []):
            shift(c)
    for c in at_skull:
        shift(c)
    for name in ('Neck3', 'Neck2', 'Neck4', 'neckfins1', 'neckfins2', 'neckfins3'):
        by[name]['pivot'][2] = round(nz(by[name]['pivot'][2]), 5)
    for name, z in zip(('Neck4', 'Neck2'), NECK_JOINTS):
        assert abs(by[name]['pivot'][2] - z) < 1e-4, (name, by[name]['pivot'][2], z)


# ======================================================================== main

def main():
    gin, tin, min_, out_dir = sys.argv[1:5]
    mout = sys.argv[5] if len(sys.argv) > 5 else None
    os.makedirs(out_dir, exist_ok=True)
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
    at_skull = []
    new += head_boxes()
    new += face_plates()
    new += eye_boxes()
    for side in (1, -1):
        for spec in HORNS:
            if spec.get('center') and side < 0:
                continue                        # on the centre line: one is enough
            if spec['name'] in MESH_HORNS:
                continue                        # smooth meshes, added after the texture is packed
            for c in build_horn(spec, side):
                new.append((spec['bone'], c))
                hmap.append((spec['name'], side))
                if spec['bone'] == 'Neck4':
                    at_skull.append(c)          # the curled horns: they move back with the head (shorten_neck)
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
    # the smooth horns' strips first (one per horn, both sides share it), then the boxes
    strips = {}
    for spec in HORNS:
        if spec['name'] in MESH_HORNS:
            w, h = horn_strip_size(spec)
            x, y = packer.take(w, h)
            strips[spec['name']] = (x, y, w, h)
    cubes = [c for _, c in new]
    # biggest rho first so the horns get the best spots
    for c in sorted(cubes, key=lambda c: -c['_paint'].get('rho', 2)):
        assign_face_uvs([c], packer)
    rng = np.random.default_rng(7)
    paint_new(big, glow, cubes, rng)
    for spec in HORNS:
        if spec['name'] in strips:
            paint_horn_strip(big, strips[spec['name']], spec)
    for bone, c in new:
        c.pop('_paint')
        by[bone].setdefault('cubes', []).append(c)
    # painted where they were built; now the head moves back onto the shorter neck
    shorten_neck(bones, by, at_skull)
    # the smooth horns, built where they leave the skull like everything else, move back with the head
    for bone in sorted({spec['bone'] for spec in HORNS if spec['name'] in strips}):
        parts = [horn_mesh_part(spec, side, strips[spec['name']]) for spec in HORNS
                 if spec['name'] in strips and spec['bone'] == bone for side in (1, -1)]
        by[bone]['poly_mesh'] = poly_mesh_json(parts, NECK_SHORTEN)
    tex = Image.fromarray(big, 'RGBA')
    out = out_dir.rstrip('/') + '/'
    json.dump(geo, open(out + 'cannibal.geo.json', 'w'), separators=(',', ':'))
    tex.save(out + 'cannibal.png', optimize=True)
    Image.fromarray(glow.astype(np.uint8), 'RGBA').save(out + 'cannibal_glow.png', optimize=True)
    paint_membrane(Image.open(min_).size[0]).save(out + 'cannibal_wing_membrane.png', optimize=True)
    if mout:
        json.dump(hmap, open(mout, 'w'))
    total = sum(len(b.get('cubes', [])) for b in bones)
    faces = sum(len(b['poly_mesh']['polys']) for b in bones if 'poly_mesh' in b)
    print(f'removed {removed} old boxes, added {len(new)} ({k} spikes); total {total} boxes; '
          f'{2 * len(strips)} smooth horns ({faces} faces); texture rows used up to y={packer.y + packer.row}')


if __name__ == '__main__':
    main()
