#!/usr/bin/env python3
"""Rebuild the Cannibal (caraxes:cannibal): his horns after the reference art, a sculpted demon head with cheek
hooks and curled horns behind it, a short, thick armoured neck with a crest of spikes and a mane, a spiked club at
the end of the tail, a fanged grin, a deep barrel chest; dark charcoal all over (spikes, claws and wings included)
but for his pale horns, glowing green eyes and a pink mouth.

usage: cannibal_build.py <orig.geo.json> <orig.png> <orig_membrane.png> <out_dir> [<map.json>]

writes into <out_dir>: cannibal.geo.json, cannibal.png (2048 x 2048), cannibal_wing_membrane.png (1024 x 1024),
cannibal_glow.png. <orig_membrane.png> is no longer read (the membrane is painted from scratch), but kept in the usage
so old command lines still work.

The geometry keeps texture_width/height 1024. The texture is stored at twice that size (2048 x 2048): the game
maps UVs as a fraction of texture_width, so every old box keeps its look (each old texel becomes 2 x 2 pixels)
and the new boxes get per-face UVs at up to 6 pixels per model unit, in half-texel steps. That is the detail on
the horns: growth rings, grooves and wear along each horn, painted pixel by pixel from where it sits.

Model space: Bedrock units, front = -z, up = +y. None of the head and neck bones are rotated in the rest pose, so
every coordinate here is plain model space. The dragon's left side is +x; everything is built on the left side
and mirrored.

What it does
  * removes the whole old head (drogon2 cubes 0-32: skull, horns, fins, crest planes, flat tooth strips), the old
    lower jaw (jaw 0-7; the hinge plates 8-9 stay), the old eye shell (drogon 0) and the whole old neck: its
    three stepped boxes and its flat spike planes (Neck, Neck2, Neck4, neckfins1-3)
  * a new head, sculpted on the side render (reference image 4; see head_section, jaw_section, head_boxes): a
    rounded loft cut into short segments along z, each a stack of boxes (palate, a broad upper lip, a set-back
    face, the brow, a bony keel) with bevels along the edges, so no flat walls or square corners. A wedge: the
    nose slopes from a high brow down to a low, narrow, pointed tip that hooks over a shorter lower jaw, whose
    chin rises to meet it and whose underside is a V; the lips meet on the original lip planes so
    the open mouth shows a palate, gums, the tongue and a dark gullet. On it: a heavy brow and a scowl over a
    deep-set eye, a cheek ridge, cheek and jaw-hinge masses, jowls, a back-of-skull crown, temple bosses,
    nostrils, and bony plates scattered along the brow and beside the keel (face_plates)
  * the eye (eye_boxes): a thin plate on the eye bone (drogon) in the socket, painted Minecraft style as a few big
    square pixels of green with a black slit pupil (EYE_LAYOUT; everything else on it cut out), glowing; the game
    hides that bone to blink, so the socket shows
  * a new torso (torso_boxes) in place of the old chest and hip boxes (drogon3 0, Lowerbody 0): blocky, Minecraft
    style, built of square blocks (TORSO_VOX) so its outline steps like pixel art; a massive barrel chest deepest
    and widest under the shoulders, a keel, a waist behind the ribs, haunches swelling over the thighs, a taper
    into the tail, the back high over the withers. It is wider than the line where the wing membrane meets the
    flank, so there is no gap between wing and body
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
    Every horn is a smooth spline cut into segments; each segment is two or three boxes turned about the
    horn's axis (a star in section), all rotations exact (x, y, z). The root collar (flare) is placed so none
    of its faces lands in the plane of a segment's end. The horns of the head are lined up (turn, see
    horn_stations): few, long segments, cut shorter only where the horn bends or thins fast and toward the point,
    their boxes square to the ones before (but for a slight HORN_TWIST), so the faces run on down the horn as long
    facets with a small step at each joint: two boxes a segment (an octagon in section), the last one slimmer for
    a sharp point, a single root collar; about a quarter of the boxes the evenly cut horns had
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
    crest traced blade by blade from reference image 4 on the bony keel behind the eyes (tall blades up to ~9
    units); in front of it a row of small hooked thorns along the ridge of the nose, curling back and growing
    toward the brow (NOSE_THORNS); a beard under the jaw. Crest spikes and thorns are flat blades (broad from
    the side, thin from the front)
  * teeth (fang_boxes), after the Whispering / Screaming Death: curved needles in an outer row along each lip (15
    upper, 14 lower a side), two more rows inside each jaw and a ring round the gullet. With the mouth shut they
    lie inside the other jaw, but for the crooked ones (CROOKED: ten a side, not mirrored), which lean out past
    the other jaw's lip at their own angles; open, the rows fill the mouth
  * paints him dark charcoal all over but for his horns, with no bands. The torso, legs and tail
    are shaded by part so they read apart (torso_shade, leg_shade, tail_shade): countershaded (dark ridge of the
    back, charcoal flanks, a pale belly and tail underside), a soft light along the ribcage, the upper flank and the
    haunches, the legs darkening to the feet, and darker creases where parts meet (neck into chest, wing roots,
    thighs into haunches, the waist, the tail root, each leg and tail segment); the torso's blocks are shaded toward
    the light of a smooth body, so its steps keep their outline without a light and dark staircase. Over that,
    painted scales in the style of the neck's plates (torso_scales, tail_scales, leg_scales): overlapping rows, the
    free edge toward the tail, domed with a dull keel and a worn rim, transverse plates under the belly and the
    tail; soft, so the body's form reads first. Head and neck:
    a shade darker on faces turned up, a shade lighter on faces turned down (skin_colour). The spikes, blades, thorns and claws a
    shade darker than the hide (RAMPS), the wing bones the same charcoal as the membranes; the inside of the mouth
    pink like a person's (palate ridges, gums, a red-pink tongue, a deep red gullet) behind a dark lip line. The
    horns keep their colours: the great horns and cheek hooks pale, the curled horns darker grey. Besides them the
    only colours are the green eyes, the green fire, the pink mouth and the ivory teeth
  * the wing membranes (paint_membrane, 1024 x 1024): solid charcoal, a little darker than his hide, with no
    gradient and no lighter edge (only a faint leather grain), and veins under the skin (wing_veins, grown on the
    wing's map in membrane_layout.json): grown at random out of the fingers and the arm, tapering to nothing, and
    painted as a faint, soft relief (a blurred lift, light on one flank and shade on the other) rather than as lines,
    so the wings stay black. The outline is cut by the mod (CannibalWings.java, through
    DragonProfile.wingEdges): deep U-shaped scallops between the fingers, the finger ends bare, a wide arch on the
    inner panel, no tears or holes. The wing's spare strut at the hand, which is no finger of the membrane, is cut
    to a stub (fix_original)
  * writes a glow texture (the eyes) for the renderer's emissive pass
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
    # the old torso: the chest box (drogon3 0) and the hip box (Lowerbody 0); torso_boxes() builds a rounded one.
    # Their flat dorsal fin planes (cube 1 of each) stay, lifted onto the new back (fix_original)
    'drogon3': {0}, 'Lowerbody': {0},
}
# old boxes built again as new ones: the same boxes, but with texture of their own at a finer rho, so the painted
# scales (scale_lift) are sharp: the tail's segments and the hind legs' (not the toes)
REBUILD = {'Tail': 0, 'Tail2': 1, 'Tail3': 1, 'Tail4': 1, 'Tail5': 0,
           'Legleft': 0, 'Legleft2': 0, 'Legleft3': 0, 'Legleft4': 0,
           'Legright': 0, 'Legright2': 0, 'Legright3': 0, 'Legright4': 0}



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
    cb = math.hypot(M[2, 1], M[2, 2])
    b = math.atan2(-M[2, 0], cb)                  # (asin of M[2, 0] loses precision near +-90)
    if cb > 1e-6:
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
# box turns about the horn's axis per segment; rho: texture pixels per model unit; seg: segment length (with
# turn: the longest a segment may be, and the most degrees one may turn from the one before; see horn_stations).
HORNS = [
    # the great horns: long, slender, pale, from the outer back corner of the brow; rise up and back in a wide V,
    # nearly straight, the tip turning up
    dict(name='H', bone='drogon2', ramp='horn', rolls=(0, 45), rho=6, seg=3.0, turn=20, flare=1.0,
         root=(3.6, 41.4, -65.2),
         ref1=dict(R=[(795, 390), (807, 300), (815, 275), (823, 250), (831, 225), (842, 200), (849, 175),
                      (854, 150), (854, 117)],
                   L=[(590, 395), (550, 375), (500, 346), (450, 323), (400, 295), (350, 262), (325, 242),
                      (311, 218)], elev=40.0),
         wu=[(0.0, 1.6), (0.3, 1.4), (0.6, 1.05), (0.85, 0.55), (1.0, 0.1)]),
    # the second horns: shorter, beside and below the great horns, along the same line
    dict(name='H2', bone='drogon2', ramp='horn', rolls=(0, 45), rho=5, seg=2.2, turn=20, flare=0.9,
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
    dict(name='U', bone='Neck4', ramp='curl', rolls=(0, 45), rho=5, seg=2.2, turn=20, flare=0.8,
         root=(3.4, 42.1, -59.0),
         model=[(3.4, 42.1, -59.0), (4.3, 42.09, -55.9), (5.3, 41.18, -53.91), (6.1, 40.09, -52.2),
                (6.7, 39.0, -50.49), (7.05, 38.07, -48.98), (7.2, 37.66, -47.61), (7.2, 37.99, -46.33),
                (7.05, 38.92, -45.53), (6.85, 40.2, -45.25), (6.6, 41.43, -45.36)],
         wu=[(0.0, 2.5), (0.176, 2.7), (0.308, 2.26), (0.427, 2.14), (0.542, 1.95), (0.641, 1.9), (0.719, 1.75),
             (0.791, 1.55), (0.859, 1.3), (0.931, 1.0), (1.0, 0.15)]),
    dict(name='L', bone='Neck4', ramp='curl', rolls=(0, 45), rho=5, seg=2.0, turn=20, flare=0.8,
         root=(4.0, 30.2, -62.2),
         model=[(4.0, 30.2, -62.2), (4.9, 29.79, -60.09), (5.7, 29.46, -58.34), (6.2, 29.07, -56.48),
                (6.45, 28.63, -54.63), (6.5, 28.4, -53.23), (6.4, 28.35, -52.17), (6.2, 28.5, -51.39)],
         wu=[(0.0, 2.2), (0.203, 2.14), (0.373, 1.97), (0.545, 1.55), (0.712, 0.95), (0.836, 0.65), (0.929, 0.4),
             (1.0, 0.1)]),
    # the cheek hooks (pictures 4 and 9): massive pale hooks from a broad base plate on the jaw hinge, behind and
    # below the eye, curving forward and down past the lower jaw, the tip pointing down by the corner of the mouth.
    # They stay outside the lower jaw, so it opens inside their curve
    dict(name='C', bone='drogon2', ramp='tusk', rolls=(0, 45), rho=5, seg=2.2, turn=20, flare=0.62, root_blend=0.0,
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


NOSE_THORNS = [(-79.75, 1.1, 0.6), (-78.65, 1.45, 0.68), (-77.5, 1.8, 0.76), (-76.3, 2.15, 0.85), (-75.1, 2.5, 0.93),
               (-73.95, 2.85, 1.02)]        # (z, length, root width) from the tip of the nose back
NOSE_THORN_LEAN = -8.0                      # degrees from upright toward the tail (a hair forward: square to the sloping nose)
NOSE_THORN_CURL = 62.0                      # how far the tip curls further back


def build_spike_table():
    SPIKES.clear()
    # --- head crest, traced spike by spike from picture 4: a mohawk of tall dark blades rising off a bony keel
    # behind the brow (tips up to ~9 units over the skull), shorter blades on the snout leaning forward.
    # Middle row on the keel's ridge, the in-between blades on the keel's flanks (mirrored, splayed out).
    for base, tip, w, xx, ramp in (
            ((365, 425), (352, 327), 0.86, 0.0, 'spike'),     # behind the brow: tall, leaning back more and more
            ((405, 416), (405, 300), 0.82, 1.3, 'spike'),
            ((430, 405), (422, 267), 0.98, 0.0, 'spike'),
            ((452, 396), (442, 240), 0.94, 1.35, 'spike'),
            ((476, 386), (470, 215), 1.08, 0.0, 'spike'),
            ((500, 376), (500, 190), 1.02, 1.4, 'spike'),
            ((530, 366), (535, 185), 1.14, 0.0, 'spike'),
            ((570, 356), (600, 200), 1.08, 1.45, 'spike')):
        add_spike_traced('drogon2', base, tip, w * 1.35, xx, ramp, curve=12, splay=14 if xx > 0.5 else 0)
    # --- nose thorns (in place of the tall blades the snout had): a row of small hooked thorns along the ridge of
    # the nose, leaning back and curling toward the brow, growing from the tip of the nose to the crest
    for z, L, W in NOSE_THORNS:
        a = math.radians(NOSE_THORN_LEAN)
        add_spike('drogon2', (0.0, crest_top(z) - 0.3, z), (0.0, math.cos(a), math.sin(a)), L, W, 'spike',
                  NOSE_THORN_CURL, 0.6)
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


HORN_TURN_TIP = 3.0     # near the point a lined-up horn's segments are at most this many times as long as thick
HORN_STEP = 0.05        # least difference in thickness between two segments of a lined-up horn
HORN_LEDGE = 0.4        # most a lined-up horn thins along one segment, as a share of its thickness
HORN_STRAY = 0.33       # most the centre line strays from a lined-up horn's segment, as a share of its thickness
HORN_TWIST = 5.0        # degrees every other segment of a lined-up horn is turned about its axis


def horn_stations(P, spec, width):
    """Where a lined-up horn (one with turn) is cut into segments, as fractions of its length. Each segment as
    long as it can be up to seg, but: it turns at most turn degrees from the one before (so a bend stays round),
    the curve strays from it by at most HORN_STRAY of its thickness, the horn thins along it by at most HORN_LEDGE of
    its thickness (so the step at each joint stays small) and toward the point it is at most HORN_TURN_TIP times
    as long as thick (so the point stays sharp)."""
    dense, _ = catmull(P, 1201)
    sd = np.concatenate([[0], np.cumsum(np.linalg.norm(np.diff(dense, axis=0), axis=1))])
    L = sd[-1]
    turn = math.cos(math.radians(spec['turn']))

    def at(x):
        return np.array([np.interp(x, sd, dense[:, k]) for k in range(3)])

    def fits(s0, s1, prev):
        a, b = at(s0), at(s1)
        d = (b - a) / np.linalg.norm(b - a)
        if prev is not None and d @ prev < turn:
            return False
        w = width(min((s0 + s1) / 2 / L, 1.0))
        if s1 - s0 > max(0.3, HORN_TURN_TIP * width(s1 / L)):
            return False
        if abs(width(s0 / L) - width(min(s1 / L, 1.0))) > HORN_LEDGE * w + 0.05:
            return False
        mid = dense[(sd > s0) & (sd < s1)] - a
        stray = np.linalg.norm(mid - np.outer(mid @ d, d), axis=1).max() if len(mid) else 0.0
        return stray <= HORN_STRAY * w

    out, s, prev = [0.0], 0.0, None
    while True:
        step = min(spec['seg'], L - s)
        while step > 0.12 and not fits(s, s + step, prev):
            step *= 0.92
        if s + step >= L - 0.4 * step:
            out.append(1.0)
            return np.array(out)
        prev = (at(s + step) - at(s)) / np.linalg.norm(at(s + step) - at(s))
        s += step
        out.append(s / L)


def build_horn(spec, side):
    """Boxes of one horn on one side (+1 left, -1 right)."""
    if 'ref1' in spec:
        r = spec['ref1']
        P, _, _ = ref1map.lift_pair(r['R'], r['L'], spec['root'], r.get('elev', 40.0))
    else:
        P = np.array(spec['model'], float)
    P = P * [side, 1, 1]
    wprof = spec['wu']

    def width(t):
        return float(np.interp(t, [a for a, _ in wprof], [b for _, b in wprof]))

    _, length = catmull(P, 200)
    if spec.get('turn'):
        tseg = horn_stations(P, spec, width)
    else:
        nseg = max(3, int(round(length / spec['seg'])))
        tseg = np.linspace(0, 1, nseg + 1)
    nseg = len(tseg) - 1
    dense, _ = catmull(P, 1201)
    sd = np.concatenate([[0], np.cumsum(np.linalg.norm(np.diff(dense, axis=0), axis=1))])
    C = np.stack([np.interp(tseg * sd[-1], sd, dense[:, k]) for k in range(3)], 1) if spec.get('turn') else \
        catmull(P, nseg + 1)[0]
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
    # each segment's thickness: the profile at its middle. Lined-up segments (turn) must differ by HORN_STEP or
    # more, or their sides would lie in one plane where they overlap on a straight stretch
    seg_w = [max(width((tseg[i] + tseg[i + 1]) / 2), 0.12) for i in range(nseg)]
    if spec.get('turn'):
        # the point: the last segment as thick as the horn two thirds of the way along it, so it ends sharp
        seg_w[-1] = max(width((tseg[-2] + 2 * tseg[-1]) / 3), 0.12)
        for i in range(1, nseg):
            if abs(seg_w[i] - seg_w[i - 1]) < HORN_STEP:
                seg_w[i] = max(seg_w[i - 1] - HORN_STEP, 0.1)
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
            w = seg_w[i]
            L = np.linalg.norm(C[i + 1] - C[i])
            ov = min(0.3 * w, 0.45 * L) if i else bury
            s0, s1 = (C[i] - d_ * ov - C[0]) @ d0, (C[i + 1] - C[0]) @ d0
            caps += [v for j in range(len(spec['rolls'])) for v in (s0 + CAP_STEP * j, s1 - CAP_STEP * j)]
        # boxed horns: a wide short collar and a narrower longer one; lined-up horns: one, between the two
        collars = ((1.36, 0.95, -0.06),) if spec.get('turn') else ((1.5, 0.75, -0.23), (1.22, 1.15, 0.12))
        for fw, fl, off in collars:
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
        t0, t1 = tseg[i], tseg[i + 1]
        n_, b_, d_ = frames[i]
        a_pt, b_pt = C[i].copy(), C[i + 1].copy()
        w = seg_w[i]
        L = np.linalg.norm(b_pt - a_pt)
        ov = min(0.3 * w, 0.45 * L) if i else bury
        start = a_pt - d_ * ov
        centre = (start + b_pt) / 2
        Ltot = L + ov
        ta = t0 - ov / length
        # boxed horns (no turn): every other segment is turned half a step about the horn's axis, so the side faces
        # of neighbouring segments (which overlap a little) are never parallel, hence never flush. Lined-up horns
        # (turn) turn every other segment by only HORN_TWIST, so the faces run on down the horn as long facets with
        # a step at each joint, and still never lie flush (a narrower segment on the outside of a bend could)
        half = 90.0 / len(spec['rolls']) / 2 if len(spec['rolls']) > 1 else 22.5
        if spec.get('turn'):
            half = HORN_TWIST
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

    def at(z):
        v = f(np.clip(z, zs[0], zs[-1]))
        return float(v) if np.ndim(v) == 0 else v
    return at


# upper head along z: half width at the lips; how far the upper lip and cheek bulge out past it; top; height of the
# upper bevel; half width of the top as a share of the cheek's; height of the keel over the top
HEAD_W = _table([(-81.0, 0.85), (-80.5, 1.25), (-79.8, 1.58), (-78.0, 1.92), (-75.0, 2.3), (-72.0, 2.72),
                 (-69.0, 3.18), (-66.5, 3.55), (-65.0, 3.65), (-61.2, 3.7)])
HEAD_OUT = _table([(-81.0, 0.15), (-79.5, 0.3), (-75.0, 0.45), (-71.0, 0.6), (-68.0, 0.8), (-66.0, 0.95),
                   (-63.5, 1.0), (-61.2, 0.9)])
# a wedge: the nose slopes down from a high brow to a low, pointed tip
HEAD_TOP = _table([(-81.0, 34.75), (-80.5, 35.2), (-79.8, 35.65), (-78.5, 36.4), (-76.0, 37.55), (-73.5, 38.65),
                   (-71.0, 39.7), (-69.5, 40.4), (-68.3, 41.0), (-66.5, 41.45), (-63.5, 41.4), (-61.2, 41.0)])
# the tooth band is lower at the nose, so the wedge can run down to a low tip
BAND_Z = _table([(-81.0, 1.0), (-79.5, 1.35), (-77.5, 1.72), (-61.2, 1.72)])
OLD_HEAD_TOP = _table([(-81.0, 35.95), (-80.5, 36.75), (-79.8, 37.75), (-79.0, 38.75), (-78.2, 39.55), (-77.3, 40.0),
                       (-74.0, 40.1), (-71.0, 40.15), (-68.5, 40.3), (-66.0, 40.65), (-63.5, 40.95), (-61.2, 41.0)])
HEAD_BEVEL = _table([(-81.0, 0.6), (-80.5, 0.9), (-79.8, 1.2), (-79.0, 1.5), (-76.0, 1.9), (-73.0, 2.1), (-70.0, 1.9),
                     (-67.5, 1.4), (-65.0, 1.5), (-61.2, 1.6)])
HEAD_INSET = _table([(-81.0, 0.1), (-79.5, 0.3), (-75.0, 0.4), (-70.0, 0.4), (-67.5, 0.25), (-65.0, 0.35),
                     (-61.2, 0.35)])
# the top narrow (a ridge, not a plank): the sides slope up to it
HEAD_TOPW = _table([(-81.0, 0.32), (-78.0, 0.36), (-72.0, 0.42), (-68.0, 0.5), (-61.2, 0.6)])
KEEL_H = _table([(-81.0, 0.25), (-79.5, 0.55), (-77.0, 0.75), (-74.0, 0.85), (-72.0, 1.0), (-68.5, 1.1), (-66.5, 1.5),
                 (-61.2, 1.6)])
# lower jaw along z: bulge below the tooth band, bottom, height of the lower bevel. A wedge too: shallow at the
# chin, deep at the back, its underside a V
JAW_OUT = _table([(-80.3, 0.22), (-79.0, 0.3), (-75.0, 0.38), (-70.0, 0.45), (JAW_BACK, 0.4)])
JAW_BOT = _table([(-80.3, 30.7), (-79.8, 30.2), (-78.5, 29.5), (-76.0, 28.6), (-73.0, 27.8), (-70.0, 27.2),
                  (-67.5, 26.9), (JAW_BACK, 26.9)])
# the lower tooth band rises toward the chin with it
JAW_BAND_Z = _table([(-80.3, 31.75), (-79.0, 31.4), (-77.0, 31.0), (-75.0, JAW_BAND), (JAW_BACK, JAW_BAND)])
JAW_BEVEL = _table([(-80.3, 0.5), (-79.5, 0.85), (-77.0, 1.3), (-73.0, 1.6), (-70.0, 1.7), (JAW_BACK, 1.6)])
JAW_BW = 0.42                            # half width of the jaw's underside as a share of its bulk's (the V)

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
    band = LIP_UP + BAND_Z(m)
    yhi = max(yt - HEAD_BEVEL(m), band + 0.24)          # (the thin nose: leave the upper lip some height)
    hu = hw - HEAD_INSET(m)
    if abs(hu - W) < 0.05:                               # at the thin nose: keep the face off the tooth band's plane
        hu = W + 0.05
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
    return dict(W=W, hw=hw, ylo=yb + JAW_BEVEL(m), yb=yb, bw=JAW_BW * hw, z0=z0, z1=z1)


def band_width(section, z, w):
    """Narrowest lip half width under a tooth that spans z +- w/2 (it may straddle two segments)."""
    return min(section(z - w / 2)['W'], section(z)['W'], section(z + w / 2)['W'])


def crest_top(z):
    """Top of the head's keel at z, for rooting the crest spikes."""
    return head_section(z)['keel']


EYE = (head_section(-67.5)['hu'] + 0.05, 38.5, -67.5)   # left eye centre, on the side of the eye segment
NOSTRIL = None                                         # left nostril centre (set in head_boxes)


def bevel(pa, pb, z0, z1, depth, paint, inside=(0.0, 36.0)):
    """A box along z whose outer face runs from pa to pb (x, y; left side) and reaches depth inward (toward the
    point inside)."""
    pa, pb = np.asarray(pa, float), np.asarray(pb, float)
    d = pb - pa
    L = float(np.linalg.norm(d))
    n = np.array([d[1], -d[0]]) / L
    mid = (pa + pb) / 2
    if n @ (mid - np.asarray(inside, float)) < 0:
        n = -n
    ey = np.array([n[0], n[1], 0.0])
    ez = np.array([0.0, 0.0, 1.0])
    ex = np.cross(ey, ez)
    c = np.array([mid[0] - n[0] * depth / 2, mid[1] - n[1] * depth / 2, (z0 + z1) / 2])
    return obox(c, np.column_stack([ex, ey, ez]), [L, depth, z1 - z0], paint)


def corner_depth(hu, yhi, tw, yt, most=0.9):
    """Depth of the bevel over a head segment's upper corner: not past the middle, where on the thin nose it would
    meet its mirror image in one plane."""
    d = np.array([tw - hu, yt - yhi])
    n = np.array([d[1], -d[0]]) / float(np.linalg.norm(d))
    room = (tw - 0.03) / max(abs(n[0]), 1e-6)
    return float(max(0.3, min(most, room)))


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
        both('drogon2', bevel((hu, yhi), (tw, yt), z0 + sh, z1 + sh, corner_depth(hu, yhi, tw, yt), dict(skin)))
        both('drogon2', bevel((hw, ym), (hu, ym + 0.42), z0 + sh + CAP_STEP, z1 + sh + CAP_STEP, 0.5, dict(skin)))
        both('drogon2', bevel((W, band - 0.3), (hw, band), z0 + sh + 2 * CAP_STEP, z1 + sh + 2 * CAP_STEP, 0.45,
                              dict(skin)))
    # the nose's tip hooks down over the front of the lower jaw (which is shorter)
    out.append(('drogon2', obox((0.0, 33.35, -80.72), bed_matrix((-14, 0, 0)), [1.5, 1.6, 0.62], dict(skin))))
    # throat behind the lower jaw (its front is the back of the open mouth)
    out.append(('drogon2', obox((0.0, (28.3 + LIP_UP + 0.5) / 2, (-65.7 - 61.4) / 2), np.eye(3),
                                [2 * 3.93, LIP_UP + 0.5 - 28.3, 65.7 - 61.4], dict(skin, part='throat'))))

    def add(centre, size, rot, part='skull', bone='drogon2'):
        c = obox(centre, bed_matrix(rot), size, dict(skin, part=part))
        both(bone, c)
        return c

    e = head_section(EYE[2])
    # the eye in a socket under a heavy brow (a ridge over it and a hump behind it), a cheek ridge under it
    up = lambda z: HEAD_TOP(z) - OLD_HEAD_TOP(z)          # the brow sits higher on the new, wedge-shaped head
    add((e['hu'] + 0.3, 40.05 + up(-67.7), -67.7), (1.5, 1.35, 6.6), (-7, 8, -14))
    add((e['hu'] - 0.25, 40.75 + up(-66.4), -66.4), (1.6, 1.3, 4.2), (-10, 10, -30))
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
        jb = JAW_BAND_Z((z0 + z1) / 2)
        lay = [(W, jb - 0.35, LIP_LOW, 'jawfloor'),             # the lips' band: the upper fangs hang along it
               (hw, ylo, jb, 'jaw'),                           # the jaw's bulk under it
               (bw, yb, ylo + 0.4, 'jaw')]                     # its underside
        for j, (a, y0, y1, part) in enumerate(lay):
            c = (0.0, (y0 + y1) / 2, (z0 + z1) / 2 + CAP_STEP * j)
            out.append(('jaw', obox(c, np.eye(3), [2 * a, y1 - y0, z1 - z0], dict(skin, part=part))))
        sh = CAP_STEP * 3
        both('jaw', bevel((hw, ylo), (bw, yb), z0 + sh, z1 + sh, 0.9, dict(skin, part='jaw')))
        both('jaw', bevel((W, jb + 0.28), (hw, jb), z0 + sh + CAP_STEP, z1 + sh + CAP_STEP, 0.45,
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


def tooth_boxes(bone, root, d0, d1, L, W, th, nseg=3):
    """One tooth from root: nseg boxes, each a little narrower than the one before, its direction turning from d0
    at the root to d1 at the tip (a curved tooth). W: breadth along the jaw, th: thickness across it. The root
    box's top lies square to d0, so a tooth growing straight out of a lip line ends flush with it."""
    d0 = np.asarray(d0, float) / np.linalg.norm(d0)
    d1 = np.asarray(d1, float) / np.linalg.norm(d1)
    ln = L / nseg
    p = np.asarray(root, float)
    out = []
    for i in range(nseg):
        t0, t1 = i / nseg, (i + 1) / nseg
        f = i / max(nseg - 1, 1)
        d = d0 * (1 - f) + d1 * f
        d /= np.linalg.norm(d)
        ex = np.array([0.0, 0.0, 1.0]) - d * d[2]
        ex /= np.linalg.norm(ex)
        ey = np.cross(d, ex)
        ex = np.cross(ey, d)
        ov = 0.03 if i else 0.0                       # a joint overlaps a hair, so a bend leaves no gap
        c = p + d * (ln - ov) / 2
        w = W * (1 - (t0 + t1) / 2) ** 0.9 + 0.04
        out.append((bone, obox(c, np.column_stack([ex, ey, d]), [w, th * (1 - 0.35 * t0), ln + ov],
                               dict(kind='tooth', t0=t0, t1=t1, rho=6, seg_n=ex.tolist(), seg_b=ey.tolist(),
                                    seg_c=c.tolist(), seg_d=d.tolist()))))
        p = p + d * ln                                # the box runs from ov behind p to ln past it
    return out


# Teeth (after the Whispering / Screaming Death: a mouth full of rows of needles). Outer rows along the lips: the
# upper teeth hang just inside the lips, the lower ones rise just inside them, interleaved; with the mouth shut each
# row lies inside the other jaw (no teeth show), open they make a dense grin. Each curves back toward the throat. Inner
# rows: two more rows on each jaw inside the lips, raked back and in, shorter further in; with the mouth shut they
# lie inside the other jaw, open they fill it. Around the gullet at the back of the mouth a ring of teeth points in
# and forward. Each row as (z, length) along the jaw, left side.
TEETH_UP = [(-80.05, 1.5), (-79.15, 2.1), (-78.2, 1.2), (-77.25, 1.65), (-76.3, 1.25), (-75.3, 1.85), (-74.3, 1.3),
            (-73.3, 1.75), (-72.3, 1.25), (-71.3, 1.65), (-70.3, 1.2), (-69.3, 1.5), (-68.3, 1.1), (-67.3, 1.3),
            (-66.35, 0.95)]
TEETH_LOW = [(-79.6, 1.3), (-78.7, 0.95), (-77.7, 1.3), (-76.75, 1.0), (-75.8, 1.3), (-74.8, 1.0), (-73.8, 1.25),
             (-72.8, 0.95), (-71.75, 1.2), (-70.8, 0.95), (-69.8, 1.15), (-68.8, 0.9), (-67.8, 1.0), (-66.85, 0.8)]
TEETH_IN = [  # (bone, inset from the lip edge, z from, z to, count, length from, length to)
    ('drogon2', 0.6, -78.0, -66.0, 11, 1.2, 0.9), ('drogon2', 1.2, -75.6, -66.4, 9, 1.0, 0.75),
    ('jaw', 0.6, -78.4, -66.3, 11, 1.1, 0.85), ('jaw', 1.2, -75.9, -66.7, 9, 0.95, 0.7)]
# Crooked teeth: ten a side of the outer rows (no two alike, the sides not mirrored) lean out past the other jaw's lip, so
# they stick out of the shut mouth. (side, row 0 upper / 1 lower, index in TEETH_UP / TEETH_LOW):
# (lean out from the jaw's plane, rake toward the throat (+) or the nose (-), length factor, tip curl), degrees
CROOKED = {
    (1, 0, 0): (14, -14, 1.0, 10), (1, 0, 1): (18, -8, 1.1, 14), (1, 0, 4): (22, 6, 1.05, 12),
    (1, 0, 5): (26, 14, 1.0, 10), (1, 0, 7): (19, -5, 1.1, 16), (1, 0, 9): (16, 4, 1.05, 18),
    (1, 0, 11): (23, 10, 1.0, 12),
    (1, 1, 2): (24, -12, 1.15, 12), (1, 1, 4): (19, 8, 1.1, 14), (1, 1, 8): (26, -4, 1.2, 10),
    (-1, 0, 2): (20, -6, 1.15, 12), (-1, 0, 3): (17, 6, 1.1, 16), (-1, 0, 6): (24, 12, 1.0, 10),
    (-1, 0, 7): (28, -10, 1.0, 8), (-1, 0, 10): (18, -3, 1.1, 15),
    (-1, 1, 0): (21, 10, 1.1, 14), (-1, 1, 3): (25, -8, 1.1, 12), (-1, 1, 5): (27, -6, 1.2, 10),
    (-1, 1, 7): (20, 12, 1.15, 14), (-1, 1, 10): (23, 0, 1.1, 12),
}
CROOKED_ROOT = 0.45                             # how deep in its own jaw a crooked tooth's root starts
TOOTH_INSET = 0.1                               # how far inside the lips the outer rows stand
GULLET = (0.0, 30.95, -65.7, 2.65, 1.85, 12)    # centre x, y, z (the throat's front), radii, teeth around it


def fang_boxes(side):
    """Every tooth of one side (+1 left, -1 right): (bone, box). See TEETH_UP."""
    out = []

    def x_out(z, W):
        # outer face of an outer-row tooth: inside both jaws' lips, so with the mouth shut it lies in the other jaw
        return min(band_width(jaw_section, z, W), band_width(head_section, z, W)) - TOOTH_INSET

    for row, (bone, teeth, sgn, lip, Wf, Lf) in enumerate((('drogon2', TEETH_UP, -1, LIP_UP, 0.34, 2.1),
                                                          ('jaw', TEETH_LOW, 1, LIP_LOW, 0.32, 1.3))):
        for i, (z, L) in enumerate(teeth):
            W = Wf + 0.12 * L / Lf
            th = max(0.26, 0.42 * W)
            x = side * (x_out(z, W) - th / 2)
            bent = CROOKED.get((side, row, i))
            if bent is None:
                out += tooth_boxes(bone, (x, lip, z), (-side * 0.02, sgn, 0), (-side * 0.04, sgn, 0.3 + 0.02 * (row == 0)),
                                   L, W, th)
                continue
            # a crooked one: rooted a little deeper in its own jaw, it leans out past the other jaw's lip
            lean, rake, grow, curl = (math.radians(v) if k != 2 else v for k, v in enumerate(bent))
            d0 = np.array([side * math.sin(lean) * math.cos(rake), sgn * math.cos(lean) * math.cos(rake), math.sin(rake)])
            d1 = d0 * math.cos(curl) + np.array([side * 0.25, 0.0, 1.0]) / math.hypot(0.25, 1.0) * math.sin(curl)
            out += tooth_boxes(bone, (x, lip - sgn * CROOKED_ROOT, z), d0, d1, L * grow + CROOKED_ROOT, W * 1.3, th * 1.25)
    for bone, inset, za, zb, n, La, Lb in TEETH_IN:
        sec, sgn, lip = (head_section, -1, LIP_UP) if bone == 'drogon2' else (jaw_section, 1, LIP_LOW)
        for k in range(n):
            f = k / (n - 1)
            z = za + (zb - za) * f + (0.25 if k % 2 else 0.0) * (inset > 1)
            L = La + (Lb - La) * f
            W = 0.3 + 0.08 * L
            x = sec(z)['W'] - inset
            d0 = (-side * 0.12, sgn, 0.15)
            d1 = (-side * 0.2, sgn, 0.42)
            out += tooth_boxes(bone, (side * x, lip - sgn * 0.2, z), d0, d1, L + 0.2, W, max(0.24, 0.42 * W), nseg=2)
    cx, cy, cz, rx, ry, n = GULLET
    for k in range(n // 2):
        a = math.pi / 2 - (k + 0.5) * math.pi / (n // 2)      # down the left side of the ring
        rim = np.array([side * rx * math.cos(a), cy + ry * math.sin(a), cz + 0.15])
        inward = np.array([cx, cy, cz]) - np.array([rim[0], rim[1], cz])
        inward /= np.linalg.norm(inward)
        d0 = 0.75 * inward + np.array([0.0, 0.0, -0.65])
        d1 = 0.95 * inward + np.array([0.0, 0.0, -0.35])
        L = 1.05 + 0.25 * abs(math.cos(a))
        out += tooth_boxes('drogon2', rim, d0, d1, L, 0.42, 0.3, nseg=2)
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


# ======================================================================== torso
# The old torso was two plain boxes (drogon3 0: the chest, Lowerbody 0: the hips), narrower than the neck at the
# shoulders, and the hips narrower than the line where the wing membrane meets the flank (WingMembrane: from the
# inner end of the humerus to DragonProfile.flankRoot, x 8.2), so the ground showed between wing and body. The new
# one is blocky, Minecraft style: built of square blocks (TORSO_VOX) like pixel art in three dimensions, so its
# outline steps instead of running smooth. Its shape: a massive barrel chest, deepest and widest under the
# shoulders, a keel hanging below it, a waist behind the ribs, the haunches swelling again over the thighs and a
# taper into the tail; the back is high over the withers and drops toward the tail, the belly rises toward the
# hips. Everywhere along the flank it is wider than the membrane's root line, so the membrane runs into the body.
TORSO_VOX = (2.0, 2.0, 2.2)  # one block of the torso: across (x), up (y), along (z)
TORSO_Y0 = 12.0              # bottom of the lowest row of blocks
TORSO_Z0 = -17.6             # front of the first slice (inside the neck's root)
TORSO_SLICES = 25            # slices of TORSO_VOX[2] along z: to 37.4, inside the root of the tail
TORSO_MIN_HW = 6.0           # rows narrower than this are left out (the tail root is 5 wide a side)
TORSO_JOINT = 13.2           # chest (drogon3) in front, hips (Lowerbody) behind: a slice boundary
TORSO_LAP = 1.0              # how far the hips' filler reaches into the chest (so bending shows no gap)
TORSO_FILL_IN = 0.15         # how far that filler sits inside the surface
TORSO_TOP = _table([(-17.6, 36.0), (-15.0, 41.0), (-12.0, 43.2), (-8.0, 44.2), (-2.0, 44.3), (4.0, 43.9),
                    (10.0, 43.4), (16.0, 43.0), (22.0, 42.6), (28.0, 41.8), (32.0, 41.2), (37.4, 40.8)])
TORSO_BOT = _table([(-17.6, 24.0), (-16.0, 19.0), (-14.0, 16.0), (-12.0, 14.4), (-8.0, 13.4), (-4.0, 13.2),
                    (0.0, 13.6), (4.0, 14.8), (8.0, 16.8), (12.0, 19.2), (16.0, 21.2), (20.0, 22.6),
                    (24.0, 23.6), (28.0, 25.2), (32.0, 27.4), (37.4, 30.4)])
TORSO_W = _table([(-17.6, 8.0), (-16.0, 10.4), (-14.0, 12.4), (-12.0, 13.8), (-9.0, 14.8), (-5.0, 15.3),
                  (-1.0, 15.1), (3.0, 14.5), (7.0, 13.4), (11.0, 12.2), (14.0, 11.6), (17.0, 11.6),
                  (21.0, 12.2), (25.0, 12.4), (29.0, 11.2), (33.0, 9.0), (37.4, 6.8)])
TORSO_ROUND = (3.2, 2.3)     # how square the section is above / below its widest height (higher: squarer)
TORSO_SEAT_Z = 1.06          # where the rider sits (DragonProfile.CANNIBAL.seat)


def torso_halfwidth(z, y):
    """Half width of the smooth torso at (z, y): TORSO_TOP, TORSO_BOT and TORSO_W along z; across, a superellipse
    round the widest height (a little below the middle), flatter over the back than under the belly."""
    yt, yb, hw = TORSO_TOP(z), TORSO_BOT(z), TORSO_W(z)
    if y > yt or y < yb:
        return 0.0
    ym = yb + 0.46 * (yt - yb)
    t, p = ((y - ym) / (yt - ym), TORSO_ROUND[0]) if y >= ym else ((ym - y) / (ym - yb), TORSO_ROUND[1])
    return hw * max(0.0, 1.0 - t ** p) ** (1.0 / p)


def torso_grid():
    """The torso in blocks: rows (y0, y1), slices (z0, z1) and per row and slice the half width (0: empty), on
    the block grid: a block is solid where the smooth torso holds its centre, each row of a slice as wide as the
    smooth one at its centre, rounded to whole blocks (columns centred on x = 0)."""
    vx, vy, vz = TORSO_VOX
    rows = [(TORSO_Y0 + vy * i, TORSO_Y0 + vy * (i + 1)) for i in range(int(round((48.0 - TORSO_Y0) / vy)))]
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


def rebuilt_boxes(by):
    """The boxes of REBUILD as new boxes (bone, cube), each with its bounds (x0, x1, y0, y1, z0, z1) for the shading
    (leg_shade, tail_shade). Called after fix_original (the tail's last box is already cut short)."""
    out = []
    for bn, i in REBUILD.items():
        c = by[bn]['cubes'][i]
        assert not c.get('rotation') and min(c['size']) > 0 and not c.get('inflate'), bn
        o, sz = np.array(c['origin'], float), np.array(c['size'], float)
        box = tuple(float(v) for v in (o[0], o[0] + sz[0], o[1], o[1] + sz[1], o[2], o[2] + sz[2]))
        part = 'tail' if bn.startswith('Tail') else 'leg'
        paint = dict(kind='skin', part=part, rho=4, box=box)
        if part == 'tail':
            paint['rho_ns'] = 1                 # the ends: inside the segment before, or the club
        out.append((bn, obox(o + sz / 2, np.eye(3), list(sz), paint)))
    return out


def torso_top(z):
    """Top of the blocky back over z (the highest solid row of the slice that holds z)."""
    rows, slices, grid = torso_grid()
    k = int(np.clip(math.floor((z - TORSO_Z0) / TORSO_VOX[2]), 0, len(slices) - 1))
    return max(y1 for (y0, y1), line in zip(rows, grid) if line[k] > 0)


def torso_boxes():
    """Every box of the new torso: (bone, cube), all square to the axes. Each row of blocks is cut into runs of
    slices with the same half width (never across TORSO_JOINT); rows lying on each other with the same run make
    one box. The boxes only touch, so no two faces that show lie in one plane. Behind the joint the hips get a
    filler reaching TORSO_LAP into the chest, TORSO_FILL_IN inside both, which shows only when the body bends."""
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
            out.append((bone, obox(((0.0, (y0 + y1) / 2, (z0 + z1) / 2)), np.eye(3), [2 * h, y1 - y0, z1 - z0],
                                   dict(skin))))
    # the filler: per run of rows where both the chest's last slice and the hips' first are solid, as wide as the
    # narrower of the two, TORSO_FILL_IN inside it; it reaches into the next run up or down (so no slit shows
    # between them) only where that one is at least as wide, and stays inside the body everywhere else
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
    # a face lying wholly against or inside other blocks never shows: it gets hardly any texture
    ext = [(np.array(c['origin']), np.array(c['origin']) + np.array(c['size'])) for _, c in out]
    g = np.linspace(0.04, 0.96, 6)
    for k, (bone, c) in enumerate(out):
        lo, hi = ext[k]
        hidden = {}
        for f, ax, sgn in (('east', 0, -1), ('west', 0, 1), ('down', 1, -1), ('up', 1, 1), ('north', 2, -1),
                           ('south', 2, 1)):
            o1, o2 = [i for i in range(3) if i != ax]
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
    """Rectangles (texture px) of the upscaled texture that are fully transparent, coarse 32 px cells merged per
    row band. Returns a list of (x0, y0, x1, y1)."""
    cell = 32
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
                if gx - g0 >= 2:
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
    """Per-face UVs for every new box, at its paint's rho (texture px per model unit); geo units = px / RES. All the
    faces are packed together, tallest first, so the shelves waste little."""
    faces = []
    for c in cubes:
        rho = c['_paint'].get('rho', 2)
        rho_ns = c['_paint'].get('rho_ns', rho)      # the ends (north, south): inside the neck, barely seen
        sx, sy, sz = c['size']
        dims = {'north': (sx, sy), 'south': (sx, sy), 'east': (sz, sy), 'west': (sz, sy),
                'up': (sx, sz), 'down': (sx, sz)}
        c['uv'] = {}
        for f in FACES:
            a, b = dims[f]
            r = rho_ns if f in ('north', 'south') else rho
            r = c['_paint'].get('face_rho', {}).get(f, r)      # faces that never show (torso_boxes): barely any
            w = max(1, int(math.ceil(a * r - 0.25)))
            h = max(1, int(math.ceil(b * r - 0.25)))
            faces.append((h, w, len(faces), c, f))
    for h, w, _, c, f in sorted(faces, key=lambda e: (-e[0], -e[1], e[2])):
        x, y = packer.take(w, h)
        c['uv'][f] = {'uv': [x / RES, y / RES], 'uv_size': [w / RES, h / RES]}
    for c in cubes:
        c['uv'] = {f: c['uv'][f] for f in FACES}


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


# dark charcoal, not pitch black (he should still show at night): a shade darker along the back, a shade lighter
# under the belly, no bands
COAL = np.array((50, 50, 55), float)            # his flanks
DORSAL = np.array((40, 40, 44), float)          # along the back (faces turned up)
BELLY = np.array((58, 57, 61), float)           # under the belly (faces turned down)
COAL_HI = np.array((58, 58, 63), float)         # highlights on the neck's scale plates
COAL_DK = np.array((26, 26, 29), float)         # the gaps between them
MEMBRANE = np.array((36, 36, 40), float)        # the wings' leather (and the wing bones): a little darker than his hide

# He is charcoal all over but for his horns: the great horns (H, H2: 'horn') and cheek hooks (C: 'tusk') pale, the
# curled horns (U, L: 'curl') darker grey, each ramp from the skin at the root. Every spike, blade and thorn
# ('pale', 'spike', 'dark', the tail club included) is a shade darker than his hide at the root, only a little
# glossier toward the tip
_SPIKE_BLACK = [(0.0, (34, 34, 37)), (0.6, (42, 42, 46)), (1.0, (56, 56, 61))]
RAMPS = {   # root -> tip
    'horn': [(0.0, (44, 44, 48)), (0.12, (58, 60, 57)), (0.32, (88, 94, 86)), (0.55, (124, 132, 119)),
             (0.8, (160, 167, 151)), (1.0, (186, 191, 176))],
    'tusk': [(0.0, (88, 92, 84)), (0.15, (128, 133, 121)), (0.5, (164, 169, 154)), (1.0, (200, 203, 188))],
    'curl': [(0.0, (40, 40, 44)), (0.12, (48, 50, 48)), (0.4, (70, 74, 68)), (0.75, (94, 99, 91)),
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


# Shading by body part (no spots; the scales come after, see torso_scales): each part is countershaded (dark along the top, charcoal down the
# sides, lighter underneath), its big masses catch a soft highlight and it darkens into the creases where it meets
# the next part, so torso, legs, tail and neck read as separate parts like the neck's plates do
SHADE_BACK = np.array((34, 34, 38), float)      # the ridge of the back and the top of the tail
SHADE_BELLY = np.array((84, 82, 84), float)     # the lowest part of the belly and the underside of the tail
SHADE_FOOT = np.array((30, 30, 34), float)      # the feet: the legs darken down to them
SHADE_HI = 0.5                                  # how much the masses (chest, shoulders, haunches, thighs) brighten
SHADE_CREASE = 0.5                              # how much the creases between parts darken
SHADE_SHEEN = 0.22                              # the light along the upper flank, below the ridge of the back
TAIL_Z = (34.6, 205.0)                          # the tail from its root to the club
TORSO_RAMP = [(0.0, tuple(SHADE_BELLY)), (0.28, tuple(BELLY)), (0.52, tuple(COAL)), (0.82, tuple(DORSAL)),
              (1.0, tuple(SHADE_BACK))]


def blob(pos, c, r):
    """Soft ellipsoid weight round c with radii r (1 at the centre, 0 outside). x is mirrored (both sides)."""
    q = np.column_stack([np.abs(pos[:, 0]), pos[:, 1], pos[:, 2]])
    e = (((q - np.asarray(c, float)) / np.asarray(r, float)) ** 2).sum(1)
    return 1.0 - smooth(0.15, 1.0, e)


# Painted scales, in the style of the neck's plates (paint_scale_texels): the same rounded scale, domed and lit from
# above, a dull keel down its back half, its free rear edge worn a shade lighter, darker gaps at its corners, in rows
# staggered by half a scale with the free edge toward the tail (down the legs: toward the feet); under the belly and
# the tail the neck's smooth transverse belly plates. They follow the body: up each side of the torso a fixed number of
# rows, so the scales are biggest round the chest (as big as the neck's plates at the shoulders) and shrink with the
# girth toward the tail, smaller still on the legs. They lie over the part shading (torso_shade, ...), a little
# softer than the neck's and softer still in its creases, so the body's form reads first and the scales second.
SCALE_ROWS = 12           # rows up each side of the torso above the belly plates (the top one centred on the spine)
SCALE_ASPECT = 1.15       # a scale's length over its width (the neck's plates: 1.18)
SCALE_HI = 0.34           # how much a scale's dome, keel and rim brighten it (the neck's plates: about 0.5)
SCALE_STRENGTH = 0.7      # how strongly the scales show over the part shading (1: the full recipe)
SCALE_LEG = 0.5           # ... on the legs
SCALE_LEG_SIZE = 2.0      # a leg scale's width (model units)
SCALE_TAIL_SIZE = 2.0     # a tail scale's width at the root (the rows on a segment are fixed by its width)
BELLY_T = 0.24            # the belly plates: this share of the way from the belly's centre line up to the spine
PLATE_LEN = 0.8           # a belly plate's length, as a share of a flank scale's


def _scale_hash(a, b, seed):
    v = np.sin(a * 12.9898 + b * 78.233 + seed * 37.719) * 43758.5453
    return v - np.floor(v)


SCALE_RA = 0.64           # a scale's half width, in rows (over 0.5: it overlaps its neighbours in the row)
SCALE_RB = 0.78           # its half length, in scales (over 0.5: it covers the front of the scale behind it)
SCALE_SQ = 2.6            # how square its outline is (2: an ellipse; the neck's plates: about 2.4)
SCALE_SHADOW = 0.3        # how dark the shadow a scale's free edge casts on the scale it covers
SCALE_TONE = 0.12         # how much one scale differs in tone from the next
SCALE_JIT = (0.06, 0.1)   # how far a scale strays from its place in the rows (across, along; in scales)


def _scale_cands(U, V):
    """The scales that can cover a texel: the 3 x 3 nearest places in the staggered rows, each with its centre,
    its half width and its seed."""
    i0 = np.floor(U)
    for di in (-1, 0, 1):
        row = i0 + di
        off = 0.5 * np.mod(row, 2)
        j0 = np.floor(V - off)
        for dj in (-1, 0, 1):
            col = j0 + dj
            h1, h2, h3 = (_scale_hash(row, col, k) for k in (1, 3, 4))
            cu = row + 0.5 + SCALE_JIT[0] * (h2 - 0.5) * 2
            cv = col + 0.5 + off + SCALE_JIT[1] * (h3 - 0.5) * 2
            yield cu, cv, SCALE_RA * (1 + 0.1 * (h1 - 0.5)), _scale_hash(row, col, 2)


def _scale_raw(U, V, up, pos):
    """Overlapping scales (imbricate, like the neck's plates): every scale is a little wider and longer than its
    place in the rows, and the one nearer the head lies over the front of the one behind, so of each scale only its
    rear shows: rounded at the free edge, domed and lit from above, a dull keel down the middle, a lighter worn rim
    along the free edge, and just behind that edge the shadow it casts on the scale it covers. The scales stray a
    little from their places and differ a little in tone, so they read as grown, not tiled."""
    cands = list(_scale_cands(U, V))
    best = np.full(U.shape, np.inf)            # the owner: the inside scale nearest the head (smallest centre V)
    ua = np.zeros(U.shape)
    sv = np.zeros(U.shape)
    jit = np.zeros(U.shape)
    for cu, cv, ra, h in cands:
        a_ = (U - cu) / ra
        b_ = (V - cv) / SCALE_RB
        inside = (np.abs(a_) ** SCALE_SQ + np.abs(b_) ** SCALE_SQ < 1.0) & (cv < best)
        best = np.where(inside, cv, best)
        ua = np.where(inside, a_, ua)
        sv = np.where(inside, b_, sv)
        jit = np.where(inside, h, jit)
    # the shadow of the scales in front: how near the texel lies behind the free edge of a scale nearer the head
    near = np.full(U.shape, 9.0)
    for cu, cv, ra, h in cands:
        a_ = (U - cu) / ra
        b_ = (V - cv) / SCALE_RB
        q = (np.abs(a_) ** SCALE_SQ + np.abs(b_) ** SCALE_SQ) ** (1 / SCALE_SQ)
        front = (cv < best - 1e-6) & (b_ > 0)
        near = np.where(front, np.minimum(near, q), near)
    r = (np.abs(ua) ** SCALE_SQ + np.abs(sv) ** SCALE_SQ) ** (1 / SCALE_SQ)
    dome = np.clip(1 - r ** 2, 0, 1) * (0.55 + 0.45 * np.clip(up * ua * 1.4, -1, 1))
    keel = (1 - smooth(0.0, 0.32, np.abs(ua))) * smooth(-0.3, 0.5, sv) * (1 - smooth(0.75, 0.95, r))
    rim = smooth(0.7, 0.84, r) * (1 - smooth(0.88, 0.98, r)) * smooth(0.0, 0.5, sv)
    grain = fbm(pos * 2.0, 1.0, 41)
    lift = np.clip(0.4 * dome + 0.35 * keel + 0.3 * rim + 0.12 * (grain - 0.5), 0, 1)
    edge = smooth(0.93, 1.0, r) * smooth(0.0, 0.4, sv)          # the free edge's own thin dark lip
    shadow = 1 - smooth(1.0, 1.22, near)
    m = (1 + SCALE_HI * lift) * (1 - SCALE_SHADOW * np.maximum(shadow, 0.6 * edge))
    return m * (1 + SCALE_TONE * (jit - 0.5))


def _plate_raw(across, V, pos):
    sv = 2 * (V - np.floor(V)) - 1
    m = (1 - 0.32 * smooth(-0.55, -0.95, sv)) * (1 - 0.22 * smooth(0.8, 1.0, across))
    m = m * (1 + 0.1 * smooth(0.75, 0.95, sv) * (1 - smooth(0.95, 1.0, sv)))
    return m * (1 + 0.06 * (fbm(pos * 2.0, 1.0, 43) - 0.5))


_g = np.stack(np.meshgrid(np.linspace(0, 2, 160, endpoint=False), np.linspace(0, 2, 160, endpoint=False)), -1)
_g = _g.reshape(-1, 2)
_SCALE_MEAN = float(_scale_raw(_g[:, 0], _g[:, 1], 0.5, np.zeros((len(_g), 3))).mean())
_PLATE_MEAN = float(_plate_raw(_g[:, 0] / 2, _g[:, 1], np.zeros((len(_g), 3))).mean())


def scale_lift(U, V, up, pos):
    """Brightness factor (1 on average) of texels at scale coordinates: U across the rows, V along them (one unit a
    scale, the free rear edge toward +V); up: how far +U runs upward there (the scale's upper half is lit)."""
    return _scale_raw(U, V, up, pos) / _SCALE_MEAN


def plate_lift(across, V, pos):
    """Brightness factor (1 on average) of texels on the transverse belly plates (the neck's 'belly' plates): a dark
    seam at the front of each, its free rear edge a little lighter, darker toward its ends. across: 0 on the centre
    line, 1 at the plates' ends; V along, one unit a plate."""
    return _plate_raw(across, V, pos) / _PLATE_MEAN


def scales_or_plates(t, belly_t, rows, V, up, pos):
    """Scales above the belly plates: t is the share of the way round from the belly's centre line (0) to the
    spine (1); the rows of scales start where the plates end and the top one is centred on the spine."""
    m_sc = scale_lift((t - belly_t) / (1 - belly_t) * (rows - 0.5), V, up, pos)
    m_pl = plate_lift(t / belly_t, V / PLATE_LEN, pos)
    return np.where(t < belly_t, m_pl, m_sc)


_TORSO_ARC = []


def torso_arc():
    """Tables over z for the torso's scales: z, the section's angle, the share of the way round (belly centre 0 to
    spine 1) at that angle, the scale width and the scale count along z (V)."""
    if not _TORSO_ARC:
        zs = np.arange(TORSO_Z0, TORSO_Z0 + TORSO_VOX[2] * TORSO_SLICES + 0.26, 0.25)
        th = np.linspace(-np.pi / 2, np.pi / 2, 241)
        T = np.zeros((len(zs), len(th)))
        P = np.zeros(len(zs))
        for i, z in enumerate(zs):
            yt, yb, hw = TORSO_TOP(z), TORSO_BOT(z), TORSO_W(z)
            ym = yb + 0.46 * (yt - yb)
            pw = np.where(th >= 0, TORSO_ROUND[0], TORSO_ROUND[1])
            ry = np.where(th >= 0, yt - ym, ym - yb)
            X = hw * np.abs(np.cos(th)) ** (2 / pw)
            Y = ym + ry * np.sign(th) * np.abs(np.sin(th)) ** (2 / pw)
            c = np.concatenate([[0.0], np.cumsum(np.hypot(np.diff(X), np.diff(Y)))])
            P[i], T[i] = c[-1], c / c[-1]
        width = P * (1 - BELLY_T) / (SCALE_ROWS - 0.5)
        Vz = np.concatenate([[0.0], np.cumsum(np.diff(zs) / (SCALE_ASPECT * 0.5 * (width[1:] + width[:-1])))])
        from scipy.interpolate import RegularGridInterpolator
        _TORSO_ARC.extend([zs, RegularGridInterpolator((zs, th), T), Vz])
    return _TORSO_ARC


def torso_scales(pos, sn, crease):
    """The torso's scales: brightness factor per texel. sn: the smooth body's normal under each texel."""
    zs, arc, Vz = torso_arc()
    x, y, z = pos[:, 0], pos[:, 1], pos[:, 2]
    z = np.clip(z, zs[0], zs[-1])
    yt, yb, hw = TORSO_TOP(z), TORSO_BOT(z), TORSO_W(z)
    ym = yb + 0.46 * (yt - yb)
    above = y >= ym
    pw = np.where(above, TORSO_ROUND[0], TORSO_ROUND[1])
    X = np.clip(np.abs(x) / np.maximum(hw, 1.0), 0.0, 1.5)
    Y = np.clip((y - ym) / np.maximum(np.where(above, yt - ym, ym - yb), 1.0), -1.5, 1.5)
    theta = np.arctan2(np.sign(Y) * np.abs(Y) ** (pw / 2), X ** (pw / 2))
    t = np.clip(arc(np.column_stack([z, theta])), 0.0, 1.0)
    m = scales_or_plates(t, BELLY_T, SCALE_ROWS, np.interp(z, zs, Vz), np.abs(sn[:, 0]), pos)
    return 1 + SCALE_STRENGTH * (1 - 0.5 * np.clip(crease, 0, 1)) * (m - 1)


def tail_scales(pos, nrm, b):
    """The tail's scales on one of its box segments b (x0, x1, y0, y1, z0, z1): round the box from the middle of
    its underside (the belly plates, the bottom face) up the side to the middle of its top; the rows on a segment
    fixed by its width, so the scales shrink segment by segment toward the club."""
    x0, x1, y0, y1, z0, z1 = b
    ha, hb = (x1 - x0) / 2, (y1 - y0) / 2
    a = np.abs(pos[:, 0] - (x0 + x1) / 2)
    v = np.clip(pos[:, 1] - y0, 0.0, 2 * hb)
    ny = nrm[:, 1]
    sp = np.where(ny < -0.5, a, np.where(ny > 0.5, ha + 2 * hb + (ha - a), ha + v))
    per = 2 * (ha + hb)
    bt = ha / per
    rows = max(3, int(round(1.5 * 2 * ha / SCALE_TAIL_SIZE + 0.5)))
    width = per * (1 - bt) / (rows - 0.5)
    m = scales_or_plates(sp / per, bt, rows, (pos[:, 2] - z0) / (SCALE_ASPECT * width), np.abs(nrm[:, 0]), pos)
    along = np.clip((pos[:, 2] - TAIL_Z[0]) / (TAIL_Z[1] - TAIL_Z[0]), 0.0, 1.0)
    return 1 + SCALE_STRENGTH * (1 - 0.45 * along) * (m - 1)


def leg_scales(pos, nrm, b):
    """The legs' scales on a box segment b: small, in rows round the leg, the free edge toward the foot (on the
    foot, toward the toes)."""
    x0, x1, y0, y1, z0, z1 = b
    if y1 - y0 >= z1 - z0:              # upright: round the leg in x and z, down along y
        A, B, L, nA, nB, ra, rb = pos[:, 0], pos[:, 2], -pos[:, 1], nrm[:, 0], nrm[:, 2], (x0, x1), (z0, z1)
    else:                               # the foot: round it in x and y, forward along -z
        A, B, L, nA, nB, ra, rb = pos[:, 0], pos[:, 1], -pos[:, 2], nrm[:, 0], nrm[:, 1], (x0, x1), (y0, y1)
    ha, hb = (ra[1] - ra[0]) / 2, (rb[1] - rb[0]) / 2
    a, bb = A - (ra[0] + ra[1]) / 2, B - (rb[0] + rb[1]) / 2
    sp = np.where(nB < -0.5, a + ha, np.where(nA > 0.5, 2 * ha + bb + hb,
                  np.where(nB > 0.5, 2 * ha + 2 * hb + ha - a, 4 * ha + 2 * hb + hb - bb)))
    per = 4 * (ha + hb)
    rows = max(6, int(round(per / SCALE_LEG_SIZE)))
    m = scale_lift(sp / per * rows, L / (SCALE_ASPECT * per / rows), 0.0, pos)
    return 1 + SCALE_LEG * (m - 1)


def torso_shade(pos, nrm):
    """The torso: a gradient from the pale lowest belly up the flanks to the dark ridge of the back (by height in
    the section, so it runs on across the blocks' steps); highlights along the ribcage, on the haunches and along the
    upper flank; creases where the neck goes into the chest, round the wing roots, over the legs, at the waist
    between ribs and haunches and at the root of the tail."""
    x, y, z = pos[:, 0], pos[:, 1], pos[:, 2]
    yt, yb, hw = TORSO_TOP(z), TORSO_BOT(z), TORSO_W(z)
    h = np.clip((y - yb) / np.maximum(yt - yb, 1.0), 0.0, 1.0)
    col = ramp(TORSO_RAMP, h)
    col *= (1.0 - 0.06 * smooth(0.3, 0.9, nrm[:, 1]) + 0.06 * smooth(-0.3, -0.9, nrm[:, 1]))[:, None]
    side = np.abs(x) / np.maximum(hw, 1.0)          # 1 at the widest part of the flank
    # the light along the ribcage (the barrel of the chest, from behind the shoulder to the last ribs, on the side
    # a little above the middle) and on the haunch over the thigh
    hi = (0.85 * np.exp(-((h - 0.52) / 0.24) ** 2) * smooth(-15.0, -8.0, z) * smooth(12.0, 3.0, z)
          + 0.75 * blob(pos, (11.5, 34.0, 23.5), (5.0, 7.0, 7.5)))
    hi *= smooth(0.55, 0.95, side)
    hi += SHADE_SHEEN / SHADE_HI * np.exp(-((h - 0.7) / 0.11) ** 2) * smooth(-13.0, -8.0, z) * smooth(36.0, 30.0, z)
    crease = np.maximum.reduce([
        smooth(-12.0, -17.6, z),                                         # the neck going into the chest
        0.8 * blob(pos, (15.0, 38.3, -8.9), (3.0, 4.5, 5.0)) * smooth(0.7, 0.95, side),     # round the wing root
        0.8 * blob(pos, (8.5, 21.0, 24.0), (5.5, 6.0, 8.0)),             # under the haunch, where the thigh goes in
        0.55 * np.exp(-((z - 15.4) / 2.6) ** 2) * (1.0 - smooth(0.4, 0.9, h)),    # the waist behind the ribs
        0.85 * smooth(31.5, 37.4, z),                                    # the root of the tail
    ])
    col = col * (1.0 + SHADE_HI * np.clip(hi, 0, 1) - SHADE_CREASE * crease)[:, None]
    # the blocks' faces are lit flat by the game, step by step; shade each toward the light the smooth body under it
    # would get (its normal from the section's superellipse), half way, so the steps keep their outline but the
    # torso still reads as one rounded mass instead of a light and dark staircase
    ym = yb + 0.46 * (yt - yb)
    above = y >= ym
    ry = np.where(above, yt - ym, ym - yb)
    pw = np.where(above, TORSO_ROUND[0], TORSO_ROUND[1])
    t = np.clip(np.abs(y - ym) / np.maximum(ry, 1.0), 1e-3, 1.0)
    u = np.clip(np.abs(x) / np.maximum(hw, 1.0), 1e-3, 1.0)
    gx = np.sign(x) * u ** (pw - 1) / np.maximum(hw, 1.0)
    gy = np.sign(y - ym) * t ** (pw - 1) / np.maximum(ry, 1.0)
    sn = np.column_stack([gx, gy, np.zeros_like(gx)])
    sn /= np.maximum(np.linalg.norm(sn, axis=1, keepdims=True), 1e-9)
    col = col * torso_scales(pos, sn, crease)[:, None]
    f = np.clip((mc_shade(sn) / mc_shade(nrm)) ** 0.5, 0.75, 1.3)
    return col * f[:, None]


def leg_shade(pos, nrm, bounds):
    """The hind legs: a little lighter than the hide where they come out under the belly, darkening down to the
    feet; the faces turned out and forward catch a highlight down the middle of each segment, and each segment is
    darker at its top, where it tucks under the one above (the thigh where it goes into the haunch)."""
    x, y = pos[:, 0], pos[:, 1]
    col = mix(SHADE_FOOT, COAL * 1.1, smooth(1.0, 22.0, y))
    y0, y1 = bounds[2], bounds[3]
    f = np.clip((y - y0) / max(y1 - y0, 0.5), 0.0, 1.0)              # 0 at the segment's bottom, 1 at its top
    lit = np.maximum(0.0, nrm[:, 0] * np.sign(x)) + 0.6 * np.maximum(0.0, -nrm[:, 2])   # out and forward
    hi = np.minimum(1.0, lit) * np.exp(-((f - 0.45) / 0.3) ** 2) * smooth(0.0, 6.0, y)
    crease = 0.75 * smooth(0.7, 1.0, f) * (1.0 if y0 > 15.0 else 0.7) + 0.2 * smooth(0.2, 0.0, f)
    col = col * (1.0 + 0.8 * SHADE_HI * hi - SHADE_CREASE * crease)[:, None]
    return col * leg_scales(pos, nrm, bounds)[:, None]


def tail_shade(pos, nrm, bounds):
    """The tail: countershaded like the torso (dark top, pale underside), by height on its box and by the face
    turned up or down; darkening a little toward the club, a crease at its root and a soft one at the front of
    each segment, where it comes out of the one before."""
    y, z = pos[:, 1], pos[:, 2]
    y0, y1, z0, z1 = bounds[2:]
    v = np.clip((y - y0) / max(y1 - y0, 0.5), 0.0, 1.0)              # 0 underneath, 1 on top
    v = np.where(nrm[:, 1] > 0.7, 1.0, np.where(nrm[:, 1] < -0.7, 0.0, v))
    col = ramp([(0.0, tuple(SHADE_BELLY * 0.95)), (0.3, tuple(BELLY)), (0.6, tuple(COAL)), (1.0, tuple(DORSAL * 0.92))],
               v)
    s = np.clip((z - TAIL_Z[0]) / (TAIL_Z[1] - TAIL_Z[0]), 0.0, 1.0)
    fz = np.clip((z - z0) / max(z1 - z0, 0.5), 0.0, 1.0)              # 0 at the segment's front end
    crease = np.maximum(0.8 * smooth(TAIL_Z[0] + 6.0, TAIL_Z[0], z), 0.35 * smooth(0.12, 0.0, fz))
    hi = 0.25 * np.exp(-((v - 0.62) / 0.3) ** 2) * (1.0 - s)          # a faint sheen along the upper side
    col = col * (1.0 - 0.18 * s + SHADE_HI * hi - SHADE_CREASE * crease)[:, None]
    return col * tail_scales(pos, nrm, bounds)[:, None]


def skin_colour(pos, nrm, part='body', bounds=None):
    """Charcoal hide with a soft mottling over large patches and a faint grain. The torso, legs and tail are
    shaded by part and carry painted scales (torso_shade, leg_shade, tail_shade); elsewhere (head, neck) a
    shade darker on faces turned up and a shade lighter on faces turned down. pos, nrm: (k,3) model space; bounds:
    (x0, x1, y0, y1, z0, z1) of the box the texels are on (legs and tail)."""
    pos = np.atleast_2d(pos)
    nrm = np.atleast_2d(nrm)
    if part == 'torso':
        col = torso_shade(pos, nrm)
    elif part in ('leg', 'claw') and bounds is not None:
        col = leg_shade(pos, nrm, bounds)
    elif part == 'tail' and bounds is not None:
        col = tail_shade(pos, nrm, bounds)
    else:
        ny = nrm[:, 1]
        up = smooth(0.15, 0.85, ny)[:, None]
        down = smooth(-0.15, -0.85, ny)[:, None]
        col = COAL[None] * (1 - up - down) + DORSAL[None] * up + BELLY[None] * down
    col = col * (0.95 + 0.1 * fbm(pos, 12.0, 3))[:, None]
    return col * (0.975 + 0.05 * fbm(pos, 0.9, 11))[:, None]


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


# the inside of the mouth: plain pink, like a person's (palate and gums), deeper red toward the throat
MOUTH = np.array((204, 112, 122), float)
MOUTH_DK = np.array((120, 48, 58), float)
GUM = np.array((222, 138, 146), float)
LIP = np.array((58, 34, 38), float)          # the lips' outer edge: a dark line when the mouth is shut
TONGUE = np.array((196, 86, 100), float)
GULLET_RED = np.array((52, 14, 20), float)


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
        return mix(GULLET_RED, MOUTH_DK, smooth(0.2, 0.9, r) * (0.7 + 0.3 * ridge))
    if part == 'palate' and abs(n[0]) > 0.7:
        gum = smooth(LIP_UP + 0.42, LIP_UP + 0.12, pos[:, 1])
    elif part == 'jawfloor' and abs(n[0]) > 0.7:
        gum = smooth(LIP_LOW - 0.42, LIP_LOW - 0.12, pos[:, 1])
    else:
        return None
    if not gum.any():
        return None
    base = skin_colour(pos, np.repeat(n[None], k, 0), 'head')
    return mix(base, LIP * (0.9 + 0.2 * ridge)[:, None], gum)


def nostril_dark(pos, col):
    """Darken the nostrils (a hole with a dark rim) on the skin round NOSTRIL, both sides."""
    if NOSTRIL is None:
        return col
    q = pos.copy()
    q[:, 0] = np.abs(q[:, 0])
    r = np.linalg.norm((q - np.array(NOSTRIL)) / [1.0, 1.0, 1.5], axis=1)
    return mix(col, np.array((4.0, 3, 3)), smooth(0.48, 0.22, r))


# the eye, Minecraft style: a few big square pixels (EYE_BLOCK texels each) of toxic green with a black slit pupil,
# front (toward the snout) to back, top row first. B bright, G green, D dark green, P the pupil
EYE_LAYOUT = ('DBPG', 'DGPD')
EYE_BLOCK = 5
EYE_COLOURS = {'B': (178, 255, 96), 'G': (92, 214, 44), 'D': (40, 128, 24), 'P': (10, 16, 8)}


def paint_eye_box(img, glow, c):
    """The eye plate: on its outer face a blocky green eye (EYE_LAYOUT) in the middle, the rest of the plate
    see-through (the socket shows); the green also goes into the glow texture, the pupil stays dark."""
    info = c['_paint']
    side = info['side']

    def index(v):
        u = np.unique(np.round(v, 4))
        step = float(np.min(np.diff(u))) if len(u) > 1 else 1.0
        return np.round((v - v.min()) / step).astype(int), len(u)

    for X, Y, pos, n in box_texels(c, 1024, RES):
        if n[0] * side < 0.9:
            img[Y, X, 3] = 0
            continue
        iz, nz_ = index(pos[:, 2])               # 0 at the front
        iy, ny_ = index(pos[:, 1])
        iy = ny_ - 1 - iy                        # 0 at the top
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
                    col = skin_colour(pos, np.repeat(n[None], len(X), 0), part, info.get('box'))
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
    if min(s) == 0 and bone.startswith(('Tail', 'drogon3', 'Lowerbody')):
        return 'tailfin'                      # the fin planes along the back and the tail
    if bone.startswith(('Legright', 'Legleft')):
        return 'leg'
    if bone.startswith('Tail'):
        return 'tail'
    if bone.startswith(('rightwing', 'leftwing')):
        return 'wingarm'
    return 'body'


def repaint_old(geo, big, orig_big):
    """Repaint every texel of the old boxes (upscaled) from its 3D position: coal skin (the legs and tail shaded by
    part, from where the texel lies on its box); keep mouth, teeth, nostrils and tongue (pink); claws a shade
    darker, the fin planes along the back and tail darker still, wing bones the charcoal of the membranes."""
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
            # the box's centre: a face's normal from its corner order can point into the box (then the top of the
            # chest read as belly and got the belly's bands: the grey stripes along his back)
            ctr = np.mean([(T[:3, :3] @ P.T).T + T[:3, 3] for P, _ in quads], axis=(0, 1)) if quads else None
            if quads:
                allp = np.concatenate([(T[:3, :3] @ P.T).T + T[:3, 3] for P, _ in quads])
                bounds = (-allp[:, 0].max(), -allp[:, 0].min(), allp[:, 1].min(), allp[:, 1].max(),
                          allp[:, 2].min(), allp[:, 2].max())
            else:
                bounds = None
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
                n = n / np.linalg.norm(n)
                if min(c['size']) > 0 and n @ (Pw.mean(0) - ctr) < 0:
                    n = -n
                n = n * [-1, 1, 1]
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
                col = skin_colour(pos, N, part, bounds)
                keep_mouth = (r > 40) & (r > 1.35 * gg) & (part in ('head', 'jaw', 'tongue'))
                teeth = (lum > 120) & (part in ('head', 'jaw'))
                if part == 'tongue':
                    keep_mouth |= True
                if part == 'claw':
                    col = mix(col, np.array((30, 30, 33.0)), 0.6)
                if part == 'wingarm':
                    # the wing bones: the same flat black as the membrane (no scales, no lighter belly bands)
                    col = MEMBRANE[None] * (0.94 + 0.12 * fbm(pos, 5.0, 11))[:, None]
                if part == 'tailfin':
                    col = DORSAL[None] * 0.82 * (0.94 + 0.12 * fbm(pos, 4.0, 13))[:, None]
                # mouth: pink gums, a red-pink tongue
                mouth = mix(MOUTH_DK, GUM, np.clip(lum / 150.0, 0, 1))
                if part == 'tongue':
                    mouth = mix(TONGUE * 0.78, TONGUE, np.clip(lum / 150.0, 0, 1))
                col = np.where(keep_mouth[:, None], mouth, col)
                col = np.where(teeth[:, None], np.array((214, 206, 184.0)) * (lum / 200.0)[:, None] ** 0.3, col)
                a[Y, X, :3] = np.clip(col, 0, 255)
                a[Y, X, 3] = al
    return done


# Veins under the wing membranes: a little detail, so the wings are not bland but stay black. They are grown at
# random (space colonization, as leaf veins grow: scattered points across the membrane draw the veins out of the
# bones, branch by branch), so no two are alike and they are not evenly spaced; each tapers from the bone to
# nothing at its tips. They are not drawn as lines but as a soft relief under the skin: a faint, blurred lift a few
# shades lighter, light on one flank and shade on the other, coming and going along their length. The mod maps the
# membrane texture as a top-down projection of the wing at rest (WingMembrane), so they grow on a map of the wing:
# membrane_layout.json, WingMembrane.debugLayout dumped by tools/preview/LayoutDump.java (the four fingers from the
# wrist to the tip, the arm from the wrist to the shoulder, the flank, the inner panel's trailing edge and the three
# finger panels' scalloped edges, all in texture units). Dump it again when the wing's bones or outline
# (CannibalWings) change.
MEMBRANE_TEX = 1024         # the membrane texture's size (the wing is about 1000 px across)
VEIN_LIFT = 6.0             # how much lighter a vein's crest is than the leather (levels of 255)
VEIN_RELIEF = 5.0           # light and shade across its flanks (levels)
VEIN_SOFT = 3.2             # how blurred the thickest vein is (px at 1024; the tips: 0.6)
VEIN_FADE = 0.6             # the faintest a vein gets where it fades along its length (1: never fades)
VEIN_ATTR = 0.025           # mean spacing of the points that draw the veins out (more: fewer, longer veins)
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


def paint_membrane(N, layout, seed=3):
    """The wing membranes: solid coal black, a little darker than his hide, with no gradient and no lighter edge;
    a faint leather grain, a level or two either way, so up close it is still skin, and the veins under it as a soft
    relief (wing_veins). The game's lighting shades the folds."""
    from scipy import ndimage
    rng = np.random.default_rng(seed)
    grain = ndimage.gaussian_filter(rng.normal(0, 1.0, (N, N)), 0.7) * 2.2
    H, light = wing_veins(layout, N)
    out = np.zeros((N, N, 4))
    out[..., :3] = np.clip(MEMBRANE[None, None] + (grain + VEIN_LIFT * H + VEIN_RELIEF * light)[..., None], 0, 255)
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
    # the dorsal fin planes stand as far out of the new, higher back (torso_boxes) as out of the old boxes' tops:
    # the chest's over the shoulders, the hips' tilted down with the back toward the tail
    fin = by['drogon3']['cubes'][1]
    fin['origin'][1] = round(fin['origin'][1] + torso_top(0.0) - 42.75351, 4)
    fin = by['Lowerbody']['cubes'][1]
    z0, z1 = fin['origin'][2], fin['origin'][2] + fin['size'][2]
    fin['origin'][1] = round(fin['origin'][1] + torso_top(z0) - 41.55659, 4)
    fin['pivot'] = [0.0, round(fin['origin'][1], 4), round(z0, 4)]
    fin['rotation'] = [round(-math.degrees(math.atan2(torso_top(z0) - torso_top(z1), z1 - z0)), 3), 0, 0]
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
    rebuilt = rebuilt_boxes(by)
    removed = 0
    gone = []                                   # the dropped boxes: their texture is free for the new ones
    for bn in set(DROP) | set(REBUILD):
        idx = DROP.get(bn, set()) | ({REBUILD[bn]} if bn in REBUILD else set())
        cubes = by[bn].get('cubes', [])
        gone += [c for i, c in enumerate(cubes) if i in idx]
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
            for c in build_horn(spec, side):
                new.append((spec['bone'], c))
                hmap.append((spec['name'], side))
                if spec['bone'] == 'Neck4':
                    at_skull.append(c)          # the curled horns: they move back with the head (shorten_neck)
        for bone, c in fang_boxes(side):
            new.append((bone, c))
    new += neck_boxes(np.random.default_rng(11))
    new += torso_boxes()
    new += rebuilt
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
    # clear the dropped boxes' texture first (repaint_old then paints every kept box's faces again, so a face a kept
    # box shares with a dropped one keeps its texture)
    for c in gone:
        for _, UV in gr.cube_quads(c, 1024, 1024):
            u0, u1 = sorted((UV[:, 0].min() * TEX, UV[:, 0].max() * TEX))
            v0, v1 = sorted((UV[:, 1].min() * TEX, UV[:, 1].max() * TEX))
            big[max(0, int(math.floor(v0))):int(math.ceil(v1)), max(0, int(math.floor(u0))):int(math.ceil(u1))] = 0
    repaint_old(geo, big, big0)
    glow = np.zeros_like(big)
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
    assign_face_uvs(cubes, packer)
    rng = np.random.default_rng(7)
    paint_new(big, glow, cubes, rng)
    for bone, c in new:
        c.pop('_paint')
        by[bone].setdefault('cubes', []).append(c)
    # painted where they were built; now the head moves back onto the shorter neck
    shorten_neck(bones, by, at_skull)
    tex = Image.fromarray(big, 'RGBA')
    out = out_dir.rstrip('/') + '/'
    json.dump(geo, open(out + 'cannibal.geo.json', 'w'), separators=(',', ':'))
    tex.save(out + 'cannibal.png', optimize=True)
    Image.fromarray(glow.astype(np.uint8), 'RGBA').save(out + 'cannibal_glow.png', optimize=True)
    layout = json.load(open(os.path.join(os.path.dirname(os.path.abspath(__file__)), 'membrane_layout.json')))
    paint_membrane(MEMBRANE_TEX, layout).save(out + 'cannibal_wing_membrane.png', optimize=True)
    if mout:
        json.dump(hmap, open(mout, 'w'))
    total = sum(len(b.get('cubes', [])) for b in bones)
    print(f'removed {removed} old boxes, added {len(new)} ({sum(1 if h.get("center") else 2 for h in HORNS)} horns, {k} spikes); total {total} boxes; '
          f'texture rows used up to y={packer.y + packer.row}')


if __name__ == '__main__':
    main()
