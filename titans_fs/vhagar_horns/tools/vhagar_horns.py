#!/usr/bin/env python3
"""Rebuild Vhagar's head horns and dorsal spikes after the "Book Vhagar" concept art: curved, rounded
horns that grow out of her skin, and one row of matching spikes down the middle of her neck and back.

usage: vhagar_horns.py <in.geo.json> <in.png> <out.geo.json> <out.png> [<out.map.json>]

Run it on the texture vhagar_paint.py made: the horn roots and the crest take their colour from the same
skin colour function, so they match the head around them.

What it does
  * removes the old head horns: the ram curl, the three crest rows, the spikes along the lips
    (Head cubes 13+) and the spikes on the lower jaw (Lowerjaw cubes 10+); the skull, the jaw and
    the neck spikes are kept
  * adds the raised bony crest behind the eye that the crown grows from
  * builds on each side: H4 brow horn, H2 big upright horn, H3, H5, H1 longest swept-back horn,
    H6 rear horn, H7 big cheek horn under the eye, H8 short horn behind the jaw hinge and three
    small brow-ridge spikes
  * removes the old dorsal spikes, two rows along the edges of the neck and back, and grows one row
    of 15 curved spikes along the middle instead, built like the horns (SPIKES): small behind the
    head, biggest along the neck, smaller again toward the end of the back, with a gap at the
    saddle where the rider sits. Each spike sits in the bone of the neck or back segment under it,
    so it moves with it
  * every horn is a smooth curve of short tapering segments that starts in a wider, flared base
    half sunk into the skull. Thick segments get a second box turned 45 degrees about the horn's
    axis, so the horn is eight-sided instead of square. Those boxes sit in one small extra bone per
    horn (child of Head): the bone's rotation provides the 45 degree roll, so no cube or bone uses
    a Z rotation
  * every box gets its own patch of texture in free space (y >= 1285), painted texel by texel from
    where it sits: the crest and the flared bases in exactly the head's skin colour, each horn
    from that skin colour at its root through dark bronze-brown to pale bone at the tip. No rings,
    grooves, stripes or scales: one smooth gradient, so nothing draws a line across the horn

Angles are in the model's head frame, measured from the head's back-horizontal: theta(t) =
th0 + a*t + b*t^2 along the horn (t = 0 at the root, 1 at the tip), outward splay phi(t) = ph0 +
ph1*t. In game the head rests about 12 degrees nose-down, as in the picture, so the chords of the
horns sit at the picture's angles.
Coordinates are Bedrock model units in the head frame: front = -z, up = +y, the dragon's right side
= -x (mirrored for the left side).
"""
import json
import math
import sys

import numpy as np
from PIL import Image

sys.path.insert(0, __file__.rsplit('/', 1)[0])
import georender as gr  # noqa: E402
import vhagar_paint as vp  # noqa: E402

KEEP_HEAD = 13      # Head cubes 0..12 are the skull; 13+ were horns
KEEP_JAW = 10       # Lowerjaw cubes 0..9 are the jaw; 10+ were spikes
SEG_LEN = 4.2       # target segment length
ROUND_MIN_W = 3.0   # segments at least this thick get the 45-degree box
# flared base around each root: (width, length, centre offset along the horn), all times the root width
FLARE = [(1.55, 0.9, -0.15), (1.25, 1.3, 0.2)]
SKIN_BLEND = 1.8    # the horn turns from skin colour to horn colour over this many root widths

# Bony crest the crown grows from, right side: centre(x, y, z), size(x, y, z), rotation(x, y)
CRESTS = [
    ((-8.5, 159.5, -327.0), (9.0, 10.0, 32.0), (12.0, -4.0)),
    ((-8.5, 166.0, -320.0), (7.0, 8.0, 20.0), (18.0, -5.0)),
    ((-10.0, 161.5, -336.0), (6.0, 6.0, 12.0), (6.0, -8.0)),
]

# name, root(x, y, z) right side, surface, (th0, a, b), (ph0, ph1), length, root w, tip w, ramp
# surface 'crest': root y found on top of skull + crest at (x, z)
# surface 'brow' : root y found on top of the bare skull at (x, z)
# surface 'side' : root x found on the outer side of the skull at (y, z)
HORNS = [
    # crown, front to back: arcs that rise steeply and sweep back toward the tip
    ('H4', (-9.0, None, -339.0), 'crest', (68.0, -34.0, 0.0), (12.0, -6.0), 30.0, 5.5, 1.0, 'crown'),
    ('H2', (-9.5, None, -331.0), 'crest', (60.0, -34.0, 0.0), (11.0, -7.0), 76.0, 7.5, 1.0, 'crown'),
    ('H3', (-10.5, None, -325.0), 'crest', (48.0, -26.0, 0.0), (13.0, -7.0), 38.0, 5.0, 1.0, 'crown'),
    ('H5', (-11.0, None, -318.5), 'crest', (32.0, -20.0, 0.0), (14.0, -6.0), 40.0, 4.8, 1.0, 'crown'),
    # longest horn: dips along the neck, then its tip lifts again
    ('H1', (-12.5, None, -313.5), 'brow', (19.0, -36.0, 36.0), (16.0, -10.0), 96.0, 7.0, 1.0, 'crown'),
    # rear and cheek horns: run back, tips hook upward
    ('H6', (None, 152.0, -314.5), 'side', (8.0, -14.0, 14.0), (18.0, -8.0), 54.0, 5.5, 1.0, 'cheek'),
    ('H7', (None, 142.5, -317.5), 'side', (-26.0, 0.0, 34.0), (24.0, -14.0), 82.0, 8.2, 1.0, 'cheek'),
    ('H8', (None, 139.0, -313.5), 'side', (-46.0, 0.0, 46.0), (24.0, -10.0), 32.0, 5.0, 1.0, 'cheek'),
    # small curved spikes along the brow ridge above the eye
    ('B1', (-13.0, None, -342.0), 'brow', (40.0, -26.0, 0.0), (22.0, 0.0), 7.0, 2.4, 1.0, 'brow'),
    ('B2', (-13.4, None, -338.0), 'brow', (38.0, -26.0, 0.0), (22.0, 0.0), 7.5, 2.4, 1.0, 'brow'),
    ('B3', (-13.6, None, -334.0), 'brow', (36.0, -26.0, 0.0), (22.0, 0.0), 7.0, 2.2, 1.0, 'brow'),
]

# Dorsal spikes: one row along the middle of the neck and back (replaces the old two rows along the
# edges). bone, z of the root on the bone's top midline (bone frame), length, root width.
# The row leaves a gap at the saddle, where the rider sits (the Saddle bone, Body frame z = -164.4).
SPIKES = [
    ('Neck', -302.0, 15.0, 4.8), ('Neck', -289.0, 18.0, 5.3),
    ('Neck2', -276.0, 21.0, 5.8), ('Neck2', -263.0, 23.0, 6.1), ('Neck2', -250.0, 24.0, 6.3),
    ('Neck2', -237.0, 25.0, 6.4), ('Neck2', -224.0, 25.0, 6.4),
    ('Neck3', -211.0, 25.0, 6.4), ('Neck3', -198.0, 24.0, 6.3), ('Neck3', -185.0, 22.0, 6.0),
    # saddle gap
    ('Body', -146.0, 22.0, 6.0), ('Body', -133.0, 21.0, 5.8),
    ('Body', -120.0, 18.0, 5.2), ('Body', -107.0, 14.0, 4.6), ('Body', -94.0, 11.0, 4.0),
]
SPIKE_ANGLE = (64.0, -28.0)   # angle above the back-horizontal: at the root, change toward the tip


def is_old_spike(c):
    """One of the boxes of the old dorsal spikes along the edges of the neck and back."""
    return isinstance(c.get('uv'), list) and tuple(c['uv']) in vp.OLD_SPIKE_UVS


# colour ramps root -> tip (positions 0..1). The root end is blended into the skin colour of the head
# around the root (see paint_new_boxes); from there: dark bronze-brown, then up to pale bone at the tip
RAMPS = {
    'crown': [(0.00, (58, 48, 36)), (0.22, (70, 60, 46)), (0.44, (96, 86, 66)),
              (0.66, (124, 114, 90)), (0.85, (150, 140, 112)), (1.00, (168, 158, 128))],
    'cheek': [(0.00, (56, 48, 37)), (0.22, (66, 58, 45)), (0.46, (92, 84, 66)),
              (0.68, (118, 110, 88)), (0.86, (144, 136, 110)), (1.00, (162, 154, 126))],
    'brow': [(0.00, (54, 46, 35)), (0.50, (64, 56, 43)), (1.00, (88, 80, 62))],
}
# Minecraft's entity lights (from above, front and back; 40% ambient), to even out the end faces
MC_LIGHTS = np.array([[0.2, 1.0, -0.7], [-0.2, 1.0, 0.7]]) / np.linalg.norm([0.2, 1.0, 0.7])
FREE_AREAS = [(0, 1285, 1290, 1600), (0, 1600, 2048, 2048)]   # x0, y0, x1, y1 of unused texture


def rx(a):
    c, s = math.cos(a), math.sin(a)
    return np.array([[1, 0, 0], [0, c, -s], [0, s, c]])


def ry(a):
    c, s = math.cos(a), math.sin(a)
    return np.array([[c, 0, s], [0, 1, 0], [-s, 0, c]])


def bed_rot(r):
    """Bedrock euler (deg) -> matrix acting on Bedrock-space points (GeckoLib convention)."""
    x, y, z = (math.radians(v) for v in r)
    c, s = math.cos(-z), math.sin(-z)
    Rz = np.array([[c, -s, 0], [s, c, 0], [0, 0, 1]])
    return Rz @ ry(y) @ rx(-x)


def euler_for(d):
    """x, y rotation (deg, z = 0) that turns a box's +z axis onto unit vector d."""
    return math.degrees(math.asin(max(-1.0, min(1.0, d[1])))), math.degrees(math.atan2(d[0], d[2]))


def euler_y_to(n):
    """x, y rotation (deg, z = 0) whose matrix turns +y onto unit vector n."""
    x = math.degrees(math.acos(max(-1.0, min(1.0, n[1]))))
    y = math.degrees(math.atan2(-n[0], -n[2])) if abs(n[1]) < 0.9999 else 0.0
    return x, y


def cube_tris(c):
    """Triangles of a cube in its bone's frame (Bedrock space)."""
    o = np.array(c['origin'], float)
    s = np.array(c['size'], float)
    inf = c.get('inflate', 0) or 0
    lo, hi = o - inf, o + s + inf
    P = np.array([[x, y, z] for x in (lo[0], hi[0]) for y in (lo[1], hi[1]) for z in (lo[2], hi[2])])
    if c.get('rotation'):
        p = np.array(c.get('pivot', [0, 0, 0]), float)
        P = (bed_rot(c['rotation']) @ (P - p).T).T + p
    idx = [(0, 1, 3, 2), (4, 6, 7, 5), (0, 4, 5, 1), (2, 3, 7, 6), (0, 2, 6, 4), (1, 5, 7, 3)]
    tris = []
    for a, b, cc, d in idx:
        tris.append((P[a], P[b], P[cc]))
        tris.append((P[a], P[cc], P[d]))
    return tris


def ray_hit(tris, o, d):
    """Nearest positive hit distance of ray o + t d against triangles (Moller-Trumbore)."""
    best = None
    for a, b, c in tris:
        e1, e2 = b - a, c - a
        p = np.cross(d, e2)
        det = e1 @ p
        if abs(det) < 1e-9:
            continue
        inv = 1 / det
        tv = o - a
        u = (tv @ p) * inv
        if u < 0 or u > 1:
            continue
        q = np.cross(tv, e1)
        v = (d @ q) * inv
        if v < 0 or u + v > 1:
            continue
        t = (e2 @ q) * inv
        if t > 0 and (best is None or t < best):
            best = t
    return best


def box(centre, size, rot, kind, **paint):
    """A box centred on its pivot. kind/paint describe how to colour its texture patch."""
    c = np.asarray(centre, float)
    return {
        'origin': [round(c[0] - size[0] / 2, 3), round(c[1] - size[1] / 2, 3), round(c[2] - size[2] / 2, 3)],
        'size': [round(s, 3) for s in size],
        'pivot': [round(v, 3) for v in c],
        'rotation': [round(rot[0], 2), round(rot[1], 2), 0],
        '_paint': dict(kind=kind, **paint),
    }


def build_horn(spec, skull, crest, side):
    """Boxes of one head horn: (head boxes, (bone, rounding boxes) or None, root)."""
    name, (x, y, z), surface, (th0, ta, tb), (ph0, ph1), length, w0, w1, ramp = spec
    if surface in ('crest', 'brow'):
        t = ray_hit(skull + (crest if surface == 'crest' else []), np.array([x, 400.0, z]), np.array([0, -1.0, 0]))
        assert t is not None, name
        y = 400.0 - t
    else:
        t = ray_hit(skull, np.array([-200.0, y, z]), np.array([1.0, 0, 0]))
        assert t is not None, name
        x = -200.0 + t
    root = np.array([abs(x) * side, y, z], float)

    def direction(t):
        th = math.radians(th0 + ta * t + tb * t * t)
        ph = math.radians(ph0 + ph1 * t)
        return np.array([side * math.sin(ph) * math.cos(th), math.sin(th), math.cos(ph) * math.cos(th)])

    boxes, rnd = make_horn(name, root, direction, w0, w1, length, dict(ramp=ramp, part='head'),
                           f'horn_{name}_{"r" if side < 0 else "l"}', 'Head')
    return boxes, rnd, root


def build_spike(k, spec, bones):
    """Boxes of one dorsal spike on the top midline of a neck or back bone: (bone name, boxes, rounding, root)."""
    bone, z, length, w0 = spec
    body = [c for c in bones[bone]['cubes'] if not is_old_spike(c) and '_paint' not in c]   # not new boxes
    tris = [t for c in body for t in cube_tris(c)]
    t = ray_hit(tris, np.array([0.0, 400.0, z]), np.array([0, -1.0, 0]))
    assert t is not None, (bone, z)
    root = np.array([0.0, 400.0 - t, z])
    th0, ta = SPIKE_ANGLE

    def direction(t):  # in the bone's frame: up, leaning back (+z), curving further back toward the tip
        th = math.radians(th0 + ta * t)
        return np.array([0.0, math.sin(th), math.cos(th)])

    part = 'body' if bone.startswith('Body') else 'neck'
    boxes, rnd = make_horn(f'S{k}', root, direction, w0, 1.0, length, dict(ramp='crown', part=part),
                           f'spike_{k}', bone)
    return bone, boxes, rnd, root


def make_horn(name, root, direction, w0, w1, length, extra, bone_name, parent):
    """A curved, tapering horn of short segments from root along direction(t), t = 0..1, starting in a
    flared base. Returns (boxes for the parent bone, (rounding bone, its boxes) or None)."""
    def width(t):
        return w1 + (w0 - w1) * (1 - t) ** 0.75   # stays thick, then comes to a point

    nseg = max(2, round(length / SEG_LEN))
    seg = length / nseg
    bury = w0 * 0.6
    head, rnd = [], []
    centres = []
    common = dict(horn=name, length=length, w0=w0, **extra)
    # flared base: two wider, short boxes around the root, mostly sunk into the skin, in skin colour
    d0 = direction(0)
    for fw, fl, off in FLARE:
        c = root + d0 * off * w0
        paint = dict(t0=0.0, t1=0.0, **common)
        size = [fw * w0, fw * w0, fl * w0]
        head.append(box(c, size, euler_for(d0), 'flare', **paint))
        centres.append((c, d0, size[0], size[2], 'flare', paint))
    p = root - d0 * bury                       # the base is buried a little in the skin
    for i in range(nseg):
        t0, t1 = i / nseg, (i + 1) / nseg
        tm = (t0 + t1) / 2
        d = direction(tm)
        L = seg + (bury if i == 0 else 0)
        w = width(tm)
        ov = w * 0.45 if i > 0 else 0.0
        a = p - d * ov
        b = p + d * L
        c = (a + b) / 2
        # texture position of each end of the box along the whole horn (the buried part is below 0)
        ta_ = (t0 - ov / length) if i > 0 else -bury / length
        paint = dict(t0=ta_, t1=t1, **common)
        head.append(box(c, [w, w, L + ov], euler_for(d), 'horn', **paint))
        centres.append((c, d, w, L + ov, 'horn', paint))
        p = b
    # 45-degree boxes for the thick part, in a bone whose rotation supplies the roll
    thick = [cd for cd in centres if cd[2] >= ROUND_MIN_W]
    if not thick:
        return head, None
    D = direction(0.25)
    e1 = np.cross([0, 1.0, 0], D)
    e1 /= np.linalg.norm(e1)                 # the plain box's horizontal edge
    e2 = np.cross(D, e1)
    n = (e2 - e1) / math.sqrt(2)             # bone +y: the 45-degree box keeps its edge normal to it
    bx, by = euler_y_to(n)
    Rb = bed_rot([bx, by, 0])
    assert np.allclose(Rb @ [0, 1, 0], n, atol=1e-6)
    piv = root
    for c, d, w, L, kind, paint in thick:
        cl = Rb.T @ (c - piv) + piv
        dl = Rb.T @ d
        rnd.append(box(cl, [w * 0.94, w * 0.94, L], euler_for(dl), kind, **dict(paint)))
    bone = {'name': bone_name, 'parent': parent,
            'pivot': [round(v, 3) for v in piv], 'rotation': [round(bx, 3), round(by, 3), 0]}
    return head, (bone, rnd)


def crest_boxes(side):
    out = []
    for (cx, cy, cz), size, (rxd, ryd) in CRESTS:
        out.append(box([abs(cx) * side, cy, cz], size, (rxd, -side * ryd), 'crest'))
    return out


# ---------------------------------------------------------------- texture

def ramp_colour(ramp, t):
    """Colour of a ramp at positions t (array) along the horn."""
    pts = RAMPS[ramp]
    t = np.clip(np.asarray(t, float), 0.0, 1.0)
    out = np.zeros(t.shape + (3,))
    for (pa, ca), (pb, cb) in zip(pts, pts[1:]):
        m = (t >= pa) & (t <= pb)
        f = (t[m] - pa) / (pb - pa)
        f = f * f * (3 - 2 * f)
        out[m] = np.array(ca, float) * (1 - f)[:, None] + np.array(cb, float) * f[:, None]
    return out


class Packer:
    """Shelf packer over the free texture areas."""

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


def assign_uvs(cubes, img):
    """Give every new box its own box-UV patch in free texture space; return {id(cube): paint info}."""
    a = np.asarray(img)
    for x0, y0, x1, y1 in FREE_AREAS:
        assert (a[y0:y1, x0:x1, 3] == 0).all(), 'texture area not free'
    packer = Packer(FREE_AREAS)
    infos = {}
    for c in cubes:
        sx, sy, sz = (max(1, math.floor(v)) for v in c['size'])
        u, v = packer.take(2 * (sz + sx), sz + sy)
        c['uv'] = [u, v]
        infos[id(c)] = c.pop('_paint')
    return infos


def skin_context(head_texels, p):
    """Normal and in-box height of the painted head texel nearest to world point p."""
    P, N, H = head_texels
    i = int(np.argmin(((P - p) ** 2).sum(1)))
    return N[i], H[i]


def mc_shade(n):
    """Game brightness of a face with Bedrock-space normal n (the game renders the model with x negated)."""
    nj = np.asarray(n, float) * [-1, 1, 1]
    return min(1.0, 0.4 + 0.6 * float(np.maximum(0.0, MC_LIGHTS @ nj).sum()))


def box_faces(geo, infos):
    """The faces of each new box, grouped per box: [(cube, [(X, Y, pos, normal, along), ...]), ...]."""
    want = lambda b, ci, c: id(c) in infos  # noqa: E731
    out = []
    for bone, ci, c, X, Y, pos, n, hh, along in vp.cube_texels(geo, want):
        if not out or out[-1][0] is not c:
            out.append((c, []))
        out[-1][1].append((X, Y, pos, n, along))
    return out


def paint_new_boxes(geo, img, infos, contexts, seed=11):
    """Paint the new boxes texel by texel from their rest-pose position.
    crest, flare: the head's skin colour (vhagar_paint.skin_colour, with the surface context of the head
    under them). horn: that skin colour at the root, blending into the horn ramp over SKIN_BLEND root
    widths, then the ramp alone. Only a faint texel noise on top.

    Light: the game shades every face by its direction (rest pose, Minecraft's two lights from above).
    * flared bases are shaded so each face comes out as bright as the head surface they grow from, so
      no box edge shows between them and the skull; a horn's root does the same, fading into the
      horn's own shading as its colour fades from skin to horn. The crest is lit like the skull's own
      boxes
    * end faces: where a segment meets the next, thinner one, a thin rim of the wider segment's end
      face shows. Each part of it is shaded to come out exactly as bright as the side it borders, so
      the rim does not draw a line around the horn"""
    rng = np.random.default_rng(seed)
    a = np.array(img).astype(float)
    for c, faces in box_faces(geo, infos):
        info = infos[id(c)]
        nc, hc = contexts[info['ctx']]
        sc = mc_shade(nc)

        def surface_factor(n):
            """Brightness factor that makes a face look like the surface under the box. Darkening is
            applied in full; brightening (a side face under a lit skull top) only in part, or the crest
            would glow when seen from the side or below."""
            r = sc / mc_shade(n)
            return float(np.clip(r if r < 1 else r ** 0.4, 0.55, 1.2))

        sides = [f[3] for f in faces if np.ptp(f[4]) > 1e-6]
        for X, Y, pos, n, along in faces:
            N = np.repeat(np.asarray(nc, float)[None], len(X), 0)
            skin = vp.skin_colour(info.get('part', 'head'), pos, N, np.full(len(X), hc))
            if info['kind'] in ('crest', 'flare'):
                col = skin
                w = np.ones(len(X))
            else:
                t = info['t0'] + (info['t1'] - info['t0']) * along
                tb = min(0.4, SKIN_BLEND * info['w0'] / info['length'])
                w = 1 - vp.smooth(0.15 * tb, tb, t)
                col = vp.mix(ramp_colour(info['ramp'], t), skin, w)
            if info['kind'] in ('horn', 'flare') and np.ptp(along) < 1e-6 and sides:
                # end face: each texel as bright as the side it is nearest to (near a corner, where two
                # sides meet, the darker of the two, so no bright notch shows)
                v = pos - pos.mean(0)
                S = np.array(sides)
                dots = v @ S.T
                near = dots >= 0.6 * dots.max(axis=1, keepdims=True)
                side_lit = np.array([mc_shade(sn) for sn in S])               # (k,)
                side_f = 1 + (np.array([surface_factor(sn) for sn in S])[None] - 1) * w[:, None]
                f = side_f * side_lit[None] / mc_shade(n)
                f = np.clip(np.where(near, f, np.inf).min(axis=1), 0.3, 1.8)
            elif info['kind'] == 'crest':
                f = np.ones(len(X))     # the crest is lit like the skull's own boxes
            else:
                f = 1 + (surface_factor(n) - 1) * w
            col = col * f[:, None]
            col = col * (1 + rng.normal(0, 0.02, len(X)))[:, None]
            a[Y, X, :3] = np.clip(col, 0, 255)
            a[Y, X, 3] = 255
    return Image.fromarray(np.round(a).astype(np.uint8), 'RGBA')


# ---------------------------------------------------------------- main

def texel_index(own, parts):
    v = [t for t in own.values() if t[0] in parts]
    return np.array([t[1] for t in v]), np.array([t[2] for t in v]), np.array([t[3] for t in v])


def main():
    gin, tin, gout, tout = sys.argv[1:5]
    mout = sys.argv[5] if len(sys.argv) > 5 else None
    geo = json.load(open(gin))
    bones = geo['minecraft:geometry'][0]['bones']
    byname = {b['name']: b for b in bones}
    head, jaw = byname['Head'], byname['Lowerjaw']
    assert len(head['cubes']) >= KEEP_HEAD and len(jaw['cubes']) >= KEEP_JAW
    # painted skin texels, for the skin context under each new box
    own = vp.gather(geo)
    head_texels = texel_index(own, ('head', 'jaw'))
    back_texels = texel_index(own, ('neck', 'body'))
    M = gr.bone_transforms(bones)

    def to_world(p, bone='Head'):  # bone-frame Bedrock point -> rest-pose model space
        return (M[bone][:3, :3] @ gr.jpt(p) + M[bone][:3, 3]) * [-1, 1, 1]

    head['cubes'] = head['cubes'][:KEEP_HEAD]
    jaw['cubes'] = jaw['cubes'][:KEEP_JAW]
    removed = 0
    for b in bones:  # the old dorsal spikes along the edges of the neck and back
        n0 = len(b.get('cubes', []))
        if n0:
            b['cubes'] = [c for c in b['cubes'] if not is_old_spike(c)]
            removed += n0 - len(b['cubes'])
    skull = [t for c in head['cubes'][:2] + head['cubes'][4:5] + head['cubes'][8:9] for t in cube_tris(c)]
    crest = [t for c in crest_boxes(-1) for t in cube_tris(c)]
    new_head, hmap = [], []
    new_bones = {}   # parent -> rounding bones
    contexts = {}
    for side in (-1, 1):
        for spec in HORNS:
            hb, rb, root = build_horn(spec, skull, crest, side)
            key = f'{spec[0]}{side}'
            contexts[key] = skin_context(head_texels, to_world(root))
            for c in hb + (rb[1] if rb else []):
                c['_paint']['ctx'] = key
            for c in hb:
                hmap.append(('Head', KEEP_HEAD + len(new_head), spec[0], side))
                new_head.append(c)
            if rb:
                bone, cubes = rb
                bone['cubes'] = cubes
                for i in range(len(cubes)):
                    hmap.append((bone['name'], i, spec[0], side))
                new_bones.setdefault('Head', []).append(bone)
        for k, c in enumerate(crest_boxes(side)):
            key = f'crest{k}{side}'
            o, sz = np.array(c['origin']), np.array(c['size'])
            contexts[key] = skin_context(head_texels, to_world(o + sz * [0.5, 0.0, 0.5]))
            c['_paint']['ctx'] = key
            new_head.append(c)
    head['cubes'] += new_head
    painted = list(new_head)
    for k, spec in enumerate(SPIKES, 1):
        bone, boxes, rb, root = build_spike(k, spec, byname)
        key = f'S{k}'
        contexts[key] = skin_context(back_texels, to_world(root, bone))
        for c in boxes + (rb[1] if rb else []):
            c['_paint']['ctx'] = key
        for c in boxes:
            hmap.append((bone, len(byname[bone]['cubes']), key, 0))
            byname[bone]['cubes'].append(c)
        painted += boxes
        if rb:
            rbone, cubes = rb
            rbone['cubes'] = cubes
            for i in range(len(cubes)):
                hmap.append((rbone['name'], i, key, 0))
            new_bones.setdefault(bone, []).append(rbone)
    for parent, extra in new_bones.items():   # rounding bones go right after their parent
        at = bones.index(byname[parent]) + 1
        bones[at:at] = extra
        painted += [c for b in extra for c in b['cubes']]
    img = Image.open(tin).convert('RGBA')
    infos = assign_uvs(painted, img)
    tex = paint_new_boxes(geo, img, infos, contexts)
    json.dump(geo, open(gout, 'w'))   # single line, like the shipped file
    tex.save(tout, optimize=True)
    if mout:
        json.dump(hmap, open(mout, 'w'))
    nb = sum(len(v) for v in new_bones.values())
    print(f'removed {removed} old dorsal spike boxes; {len(painted)} new boxes '
          f'({len(HORNS) * 2} horns, {len(SPIKES)} dorsal spikes, {nb} rounding bones); '
          f'total boxes {sum(len(b.get("cubes", [])) for b in bones)}')


if __name__ == '__main__':
    main()
