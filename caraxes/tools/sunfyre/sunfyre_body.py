#!/usr/bin/env python3
"""Sunfyre's neck, body and tail (used by sunfyre_head.py): one sculpt of one-unit blocks (Minecraft pixels) from
the back of the head to the tip of the tail, in place of the original's big boxes, after the fan art.

- Neck: ten units longer (its three bones spread out, the head and everything on it moved forward), as big as the
  head where it meets it and thickening into the chest. A row of gold spikes, a block thick, runs down it from the crest.
- Body: stout, a deep, rounded chest under broad shoulders (the wings' roots sit in them), a waist hardly
  narrower, round haunches over the thighs, and into the tail without a step. The hind legs are thicker to match.
- Tail: shorter than the original's, thick at the root, tapering all the way to a thin whip, spikes along its top,
  and at the end a big pink spade: a fan of gold spines with pink webbing filling it, its edge straight from tip
  to tip (no holes).

Every section across the body is a rounded shape (a superellipse: |x|^n + |y|^n <= 1) about the height where it is
widest; the sizes along the body come from smooth tables. The blocks are a unit across, stepped like any
Minecraft model. Each bone gets the blocks along its own stretch of
the spine, so the body still bends with the animations (SpineSkin blends the neck's and tail's bones smoothly).
Faces that other blocks of the same bone cover are left out: they get no texture and are not drawn.

The skin is the original's (in the fan art's colours): each new face pixel takes its colour from the matching place
on the old box it replaces (its top, side or belly), one pixel per unit like the head's.
"""
import math

import numpy as np

import cannibal_build as cb
import sunfyre_colours as sc

gr = cb.gr
G = 1.0                 # the block: a unit across and high (a Minecraft pixel)
GZ = 2.0                # and two units long (the body's sections change slowly along it)
Y0 = 34.65              # rows of blocks line up with the head's (its lip line)
RHO = 1                 # texture pixels per unit (one per block face): Minecraft's own resolution

# ---------------------------------------------------------------- the longer neck
DELTA = 10.0            # how much longer the neck is
NECK_PIVOT = -10.94     # the neck's root stays (bone Neck)
HEAD_PIVOT = -65.89     # the head's bone (drogon2), and everything before it, moves forward by DELTA
OLD_NECK_FRONT = -68.94
NECK_FRONT = OLD_NECK_FRONT - DELTA
STRETCH = (HEAD_PIVOT - DELTA - NECK_PIVOT) / (HEAD_PIVOT - NECK_PIVOT)


def nz(z):
    """Where an old z on the neck is now."""
    if z >= NECK_PIVOT:
        return z
    if z <= HEAD_PIVOT:
        return z - DELTA
    return NECK_PIVOT + (z - NECK_PIVOT) * STRETCH


def old_z(z):
    """Inverse of nz."""
    if z >= NECK_PIVOT:
        return z
    if z <= HEAD_PIVOT - DELTA:
        return z + DELTA
    return NECK_PIVOT + (z - NECK_PIVOT) / STRETCH


# ---------------------------------------------------------------- the shorter tail
# The tail's shaft, from where it leaves the hips (TAIL_FROM) to the spade, is TAIL_K times as long as the original
# tail's; the spade keeps its size, moved in with the shaft's end. The tail's places below are the original's, mapped
# by tz (bones, sizes, spikes, spade and skin alike).
TAIL_FROM = 41.0
TAIL_K = 0.5
OLD_SPADE_FRONT = 183.0


def tz(z):
    """Where a z along the original's tail is on the shorter one."""
    if z <= TAIL_FROM:
        return z
    if z <= OLD_SPADE_FRONT:
        return TAIL_FROM + (z - TAIL_FROM) * TAIL_K
    return z - (OLD_SPADE_FRONT - TAIL_FROM) * (1 - TAIL_K)


# ---------------------------------------------------------------- the shape
# Along the body (z, now): top, bottom, the height where it is widest, the half width there, roundness (lower is
# rounder). Head end first. The front matches the back of the (bigger) head: 4.7 wide each side, 31.7 - 41.2 high.
# A strong neck thickening all the way into a deep, broad chest, and hips as stout as the chest is.
SHAPE = [
    # neck: slender at the head, swelling into the chest
    (NECK_FRONT, 41.2, 31.7, 37.2, 4.7, 3.0),
    (-72.0, 41.3, 31.4, 37.0, 4.95, 2.9),
    (-64.0, 41.6, 30.8, 36.8, 5.3, 2.7),
    (-56.0, 42.0, 30.0, 36.6, 5.75, 2.6),
    (-46.0, 42.7, 28.8, 36.5, 6.4, 2.5),
    (-36.0, 43.5, 27.0, 36.5, 7.3, 2.4),
    (-27.0, 44.3, 24.4, 36.8, 8.4, 2.4),
    (-20.5, 44.9, 21.6, 37.3, 9.5, 2.4),
    # chest: deep, under broad shoulders (the wings' roots, 34.75 - 41.75 high, -12.4 to -5.4 along)
    (-15.0, 45.3, 19.0, 37.8, 10.4, 2.4),
    (-10.0, 45.5, 17.6, 38.3, 11.0, 2.4),
    (-4.0, 45.5, 17.0, 38.5, 11.3, 2.4),
    (2.0, 45.4, 17.1, 38.5, 11.3, 2.4),
    (8.0, 45.1, 18.0, 38.5, 11.1, 2.4),
    (14.0, 44.6, 19.9, 38.4, 10.7, 2.4),
    # waist and hips (the thighs, 18.6 - 29.6 along)
    (20.0, 44.0, 21.9, 38.1, 10.2, 2.4),
    (26.0, 43.3, 23.8, 37.5, 9.5, 2.4),
    (31.0, 42.4, 26.4, 36.6, 8.3, 2.4),
    (36.0, 41.5, 28.7, 35.8, 6.8, 2.4),
]
# the tail: round, about a line 35.4 high, its radius tapering to a whip (z on the original's tail, radius)
TAIL_Y = 35.4
TAIL_R = [(tz(z), r) for z, r in ((41.0, 6.0), (50.0, 5.4), (67.0, 4.7), (85.0, 4.0), (100.0, 3.4), (120.0, 2.8),
                                  (141.0, 2.25), (160.0, 1.8), (176.0, 1.4), (186.0, 1.1), (194.0, 0.85),
                                  (199.0, 0.75))]
TAIL_N = 2.3
TAIL_TIP = tz(199.0)
# rounded bulges added to the sculpt: shoulders round the wings' roots, haunches over the thighs (left side's
# centre, radii; mirrored)
BULGES = [((9.2, 39.6, -8.9), (3.0, 4.8, 6.0)),
          ((9.0, 35.2, 24.0), (3.6, 4.8, 6.8))]


def _tables():
    zs = [s[0] for s in SHAPE]
    cols = list(zip(*[s[1:] for s in SHAPE]))
    body = [cb._table(list(zip(zs, c))) for c in cols]
    tail = cb._table(TAIL_R)
    return body, tail


_BODY, _TAIL = _tables()
BLEND = (36.0, 41.0)    # the body runs into the tail over this stretch


def section(z):
    """(top, bottom, mid, half width, roundness) of the body at z."""
    zt = min(max(z, TAIL_R[0][0]), TAIL_TIP)
    r = _TAIL(zt)
    tail = (TAIL_Y + r * 1.05, TAIL_Y - r * 1.05, TAIL_Y, r, TAIL_N)
    if z <= BLEND[0]:
        return tuple(f(z) for f in _BODY)
    body = tuple(f(BLEND[0]) for f in _BODY)
    if z >= BLEND[1]:
        return tail
    t = (z - BLEND[0]) / (BLEND[1] - BLEND[0])
    t = t * t * (3 - 2 * t)
    return tuple(a + (b - a) * t for a, b in zip(body, tail))


def top(z):
    return section(z)[0]


def half_width(z, y):
    """Half width of the body at height y (negative: none)."""
    t, b, m, w, n = section(z)
    u = (y - m) / (t - m) if y >= m else (m - y) / (m - b)
    if u >= 1:
        return -1.0
    return w * (1 - u ** n) ** (1 / n)


# ---------------------------------------------------------------- bones along the spine
# (bone, start, end): each bone gets the blocks along its stretch. 'blend' marks ends the game bends smoothly
# (SpineSkin), so the faces there are inside the body; drogon3 and Lowerbody are bent apart at their join, which
# each covers with a plug of the other's shape, a little inside it.
JOIN = 13.0
PLUG = 3.0
PLUG_IN = 0.3


TAIL_BONES = [('Tail', 33.6), ('Tail2', 67.1), ('Tail3', 100.1), ('Tail4', 141.11), ('Tail5', 178.91)]


def segments():
    """(bone, z0, z1, blended front, blended back), head end first."""
    p = {'Neck4': nz(-49.94), 'Neck2': nz(-31.94), 'Neck': NECK_PIVOT}
    tail = [(b, tz(z)) for b, z in TAIL_BONES]
    out = [('Neck4', NECK_FRONT, p['Neck4'], False, True), ('Neck2', p['Neck4'], p['Neck2'], True, True),
           ('Neck', p['Neck2'], p['Neck'], True, True), ('drogon3', p['Neck'], JOIN, True, False),
           ('Lowerbody', JOIN, tail[0][1], False, True)]
    for i, (bone, z0) in enumerate(tail):
        z1 = tail[i + 1][1] if i + 1 < len(tail) else TAIL_TIP
        out.append((bone, z0, z1, True, i + 1 < len(tail)))
    return out


def rows():
    j0 = int(math.floor((13.0 - Y0) / G))
    j1 = int(math.ceil((48.0 - Y0) / G))
    return np.arange(j0, j1)


NI = int(round(14 / G))  # columns each side (14 units)


def slab(z0, z1, inset=0.0, gz=GZ):
    """The left half of the body between z0 and z1 in blocks: [slice, row, column], and the slices' edges."""
    n = max(1, int(round((z1 - z0) / gz)))
    edges = np.linspace(z0, z1, n + 1)
    js = rows()
    yc = Y0 + (js + 0.5) * G
    xc = (np.arange(NI) + 0.5) * G
    v = np.zeros((n, len(js), NI), bool)
    for k in range(n):
        z = (edges[k] + edges[k + 1]) / 2
        w = np.array([half_width(z, y) for y in yc]) - inset
        v[k] = xc[None, :] <= w[:, None]
        if not inset:
            for (cx, cy, cz), (ax, ay, az) in BULGES:
                q = ((xc[None, :] - cx) / ax) ** 2 + ((yc[:, None] - cy) / ay) ** 2 + ((z - cz) / az) ** 2
                v[k] |= q <= 1
    return v, edges


def greedy(vox, order=(2, 0, 1)):
    """Boxes covering the blocks, (k0, k1, j0, j1, i0, i1) half open: each grown along the axes in this order
    (0 along, 1 up, 2 across)."""
    v = np.array(vox)
    shape = v.shape
    out = []
    for idx in zip(*np.nonzero(v)):
        if not v[idx]:
            continue
        lo = list(idx)
        hi = [a + 1 for a in idx]
        for ax in order:
            while hi[ax] < shape[ax]:
                sl = [slice(lo[a], hi[a]) for a in range(3)]
                sl[ax] = slice(hi[ax], hi[ax] + 1)
                if not v[tuple(sl)].all():
                    break
                hi[ax] += 1
        v[tuple(slice(lo[a], hi[a]) for a in range(3))] = False
        out.append((lo[0], hi[0], lo[1], hi[1], lo[2], hi[2]))
    return out


ORDERS = [(2, 0, 1), (0, 2, 1), (2, 1, 0), (0, 1, 2), (1, 2, 0), (1, 0, 2)]


def best_greedy(vox):
    """The greedy cover with the fewest boxes (counting the mirrored ones twice)."""
    best = None
    for o in ORDERS:
        boxes = greedy(vox, o)
        n = sum(1 if b[4] == 0 else 2 for b in boxes)
        if best is None or n < best[0]:
            best = (n, boxes)
    return best[1]


def _face_keys():
    """The json face name of each outward direction in model space (as the game reads them)."""
    out = {}
    for k in cb.FACES:
        c = {'origin': [1.0, 2.0, 3.0], 'size': [1.0, 1.0, 1.0], 'uv': {k: {'uv': [0, 0], 'uv_size': [1, 1]}}}
        (P, _), = gr.cube_quads(c, 1024, 1024)
        P = P * [-1, 1, 1]
        n = np.cross(P[1] - P[0], P[3] - P[0])
        if np.dot(n, P.mean(0) - np.array([1.5, 2.5, 3.5])) < 0:
            n = -n
        out[tuple(int(round(v)) for v in n / np.linalg.norm(n))] = k
    return out


FACE_OF = _face_keys()


def body_boxes():
    """Every block box of the neck, body and tail: (bone, cube), each cube with the faces to draw in '_faces'."""
    segs = segments()
    vox = [slab(z0, z1) for _, z0, z1, _, _ in segs]
    js = rows()
    out = []
    for s, (bone, z0, z1, bf, bb) in enumerate(segs):
        v, edges = vox[s]
        nk, nj, ni = v.shape
        front = vox[s - 1][0][-1] if bf and s > 0 else np.zeros((nj, ni), bool)
        back = vox[s + 1][0][0] if bb and s + 1 < len(segs) else np.zeros((nj, ni), bool)
        # padded: [slice + 2, row + 2, column + 1 (the middle mirrors)]
        P = np.zeros((nk + 2, nj + 2, ni + 1), bool)
        P[1:-1, 1:-1, :ni] = v
        P[0, 1:-1, :ni] = front
        P[-1, 1:-1, :ni] = back

        def covered(ks, jj, ii):
            return P[ks[0] + 1:ks[1] + 1, jj[0] + 1:jj[1] + 1, ii[0]:ii[1]].all()

        for k0, k1, j0, j1, i0, i1 in best_greedy(v):
            za, zb = edges[k0], edges[k1]
            ya, yb = Y0 + js[j0] * G, Y0 + js[j1 - 1] * G + G
            hid = {
                (0, 1, 0): covered((k0, k1), (j1, j1 + 1), (i0, i1)),
                (0, -1, 0): covered((k0, k1), (j0 - 1, j0), (i0, i1)),
                (0, 0, -1): covered((k0 - 1, k0), (j0, j1), (i0, i1)),
                (0, 0, 1): covered((k1, k1 + 1), (j0, j1), (i0, i1)),
            }
            outer = covered((k0, k1), (j0, j1), (i1, i1 + 1))
            inner = True if i0 == 0 else covered((k0, k1), (j0, j1), (i0 - 1, i0))
            paint = dict(kind='body', bone=bone, rho=RHO, gap=0)
            if i0 == 0:
                boxes = [((-i1 * G, i1 * G), {(1, 0, 0): outer, (-1, 0, 0): outer})]
            else:
                boxes = [((i0 * G, i1 * G), {(1, 0, 0): outer, (-1, 0, 0): inner}),
                         ((-i1 * G, -i0 * G), {(1, 0, 0): inner, (-1, 0, 0): outer})]
            for (xa, xb), side in boxes:
                h = {**hid, **side}
                c = {'origin': [round(xa, 4), round(ya, 4), round(za, 4)],
                     'size': [round(xb - xa, 4), round(yb - ya, 4), round(zb - za, 4)],
                     '_paint': dict(paint), '_faces': [FACE_OF[d] for d, x in h.items() if not x]}
                if c['_faces']:
                    out.append((bone, c))
    # the plugs across drogon3 and Lowerbody's join (a little inside the body: unseen till it bends)
    for bone, z0, z1 in (('drogon3', JOIN, JOIN + PLUG), ('Lowerbody', JOIN - PLUG, JOIN)):
        v, edges = slab(z0, z1, PLUG_IN, gz=PLUG)
        for k0, k1, j0, j1, i0, i1 in best_greedy(v):
            za, zb = edges[k0], edges[k1]
            ya, yb = Y0 + js[j0] * G, Y0 + js[j1 - 1] * G + G
            for xa, xb in ([(-i1 * G, i1 * G)] if i0 == 0 else [(i0 * G, i1 * G), (-i1 * G, -i0 * G)]):
                if xb - xa < G * 1.5 and i0 == 0:
                    continue
                c = {'origin': [round(xa, 4), round(ya, 4), round(za, 4)],
                     'size': [round(xb - xa, 4), round(yb - ya, 4), round(zb - za, 4)],
                     '_paint': dict(kind='body', bone=bone, rho=RHO, gap=0), '_faces': list(cb.FACES)}
                out.append((bone, c))
    return out


def bone_at(z):
    for bone, z0, z1, _, _ in segments():
        if z0 <= z < z1:
            return bone
    return 'Tail5' if z >= TAIL_TIP else 'Neck4'


# ---------------------------------------------------------------- spikes along the back
# (z from, z to, spacing, length from, length to): gold spikes leaning back, one block thick, from behind the crest
# down the neck to the shoulders, and along the tail
SPIKE_RUNS = [(nz(-48.6), -16.0, 5.0, 2.6, 2.0), (40.0, tz(180.0), 5.0, 2.3, 1.3)]
SPIKE_LEAN = 40.0           # degrees back from upright
SPIKE_W = 1.0


def spike_boxes():
    out = []
    for z0, z1, step, l0, l1 in SPIKE_RUNS:
        n = int((z1 - z0) / step) + 1
        for i in range(n):
            z = z0 + i * step
            t = i / max(1, n - 1)
            L = l0 + (l1 - l0) * t + 0.6
            r = math.radians(SPIKE_LEAN)
            d = np.array([0.0, math.cos(r), math.sin(r)])
            p = np.array([0.0, top(z) - 0.6, z])
            nrm, _, dd = cb.frame_from(d, up=(1, 0, 0))
            b = np.cross(nrm, dd)
            box = cb.obox(p + dd * L / 2, np.column_stack([b, nrm, dd]), (SPIKE_W, SPIKE_W, L),
                          dict(kind='spine', rho=1, p0=p.tolist(), d=dd.tolist(), L=L, t0=0.0, t1=1.0))
            out.append((bone_at(z), box))
    return out


# ---------------------------------------------------------------- the spade at the end of the tail
# A flat fan of spines out of the tail's end (left side; mirrored), each from its root on the middle line out and
# back to its tip, and webbing filling the whole fan: its edge runs straight from tip to tip. (root z, tip x, tip z)
SPADE_Y = TAIL_Y
SPADE_RIBS = [(tz(r), x, tz(t)) for r, x, t in ((186.0, 9.0, 194.0), (189.0, 13.5, 203.0), (194.0, 11.5, 213.0),
                                                 (199.0, 6.5, 222.0))]
SPADE_TIP = (tz(196.0), tz(231.0))  # the middle spine: root z, tip z
SPADE_FRONT = tz(183.0)             # the webbing starts here on the tail
SPADE_MID = tz(204.0)               # the middle of the spade (for its shading)
SPADE_PAD = 0.7                     # the webbing reaches this far past the spines' tips (it covers their ends)
SPADE_RHO = 1
RIB_W = 1.0
SPADE_RAMP = [(0.0, (240, 184, 114)), (0.3, (238, 160, 128)), (0.65, (230, 140, 128)), (1.0, (220, 122, 120))]


# The spade's own bone, on the tail's last: the game bends the tail's bones' boxes by where they are along it, which
# would bend the spade's slanting spines unlike its webbing. On a bone of its own it moves with the tail's tip, whole.
FIN_BONE = 'TailFin'


def add_bones(geo):
    """The tail's bones where the shorter tail has them, and the spade's own bone."""
    bones = geo['bones']
    by = {b['name']: b for b in bones}
    for bone, z in TAIL_BONES:
        by[bone]['pivot'][2] = round(tz(by[bone]['pivot'][2]), 5)
    i = next(k for k, b in enumerate(bones) if b['name'] == 'Tail5')
    bones.insert(i + 1, {'name': FIN_BONE, 'parent': 'Tail5', 'pivot': list(bones[i]['pivot']), 'cubes': []})


def spade_ribs():
    """(root, tip) of every spine (x, y, z), the middle one first."""
    out = [(np.array([0.0, SPADE_Y, SPADE_TIP[0]]), np.array([0.0, SPADE_Y, SPADE_TIP[1]]))]
    for rz, tx, tipz in SPADE_RIBS:
        for s in (1, -1):
            out.append((np.array([0.0, SPADE_Y, rz]), np.array([s * tx, SPADE_Y, tipz])))
    return out


def spade_outline():
    """The webbing's edge (x, z): from the front on the tail round through every spine's tip (a little past it,
    SPADE_PAD) to the middle spine's tip and back down the right side, in straight lines."""
    mid = np.array([0.0, SPADE_MID])
    left = [np.array([0.0, SPADE_FRONT])]
    for _, tx, tipz in SPADE_RIBS:
        t = np.array([tx, tipz])
        left.append(t + (t - mid) / np.linalg.norm(t - mid) * SPADE_PAD)
    left.append(np.array([0.0, SPADE_TIP[1] + SPADE_PAD]))
    left = np.array(left)
    right = left[::-1][1:-1] * [-1, 1]
    return np.vstack([left, right])


def inside_polygon(pts, poly):
    x, z = pts[:, 0], pts[:, 1]
    inside = np.zeros(len(pts), bool)
    xa, za = poly[:, 0], poly[:, 1]
    xb, zb = np.roll(xa, -1), np.roll(za, -1)
    for i in range(len(poly)):
        c = ((za[i] > z) != (zb[i] > z))
        xi = xa[i] + (z - za[i]) * (xb[i] - xa[i]) / (zb[i] - za[i] + 1e-12)
        inside ^= c & (x < xi)
    return inside


def spade_boxes():
    out = []
    for root, tip in spade_ribs():
        d = tip - root
        L = np.linalg.norm(d)
        d = d / L
        nrm, _, dd = cb.frame_from(d, up=(0, 1, 0))
        b = np.cross(nrm, dd)
        box = cb.obox(root + dd * L / 2, np.column_stack([b, nrm, dd]), (RIB_W, RIB_W, L),
                      dict(kind='spine', rho=1, p0=root.tolist(), d=dd.tolist(), L=L, t0=0.0, t1=1.0))
        out.append((FIN_BONE, box))
    poly = spade_outline()
    x1 = math.ceil(float(np.abs(poly[:, 0]).max()))
    z0, z1 = math.floor(float(poly[:, 1].min())), math.ceil(float(poly[:, 1].max()))
    out.append((FIN_BONE, {'origin': [-x1, SPADE_Y, z0], 'size': [2 * x1, 0.0, z1 - z0],
                          '_paint': dict(kind='spade', rho=SPADE_RHO, share=True), '_faces': ['up']}))
    return out


def spade_texels(pos, rng):
    """Colour and coverage of the spade's webbing at points pos (k, 3): gold where it leaves the tail, rose pink
    toward its edge. A pixel is webbing when any of it is inside the edge (no notches between the spines)."""
    xz = pos[:, [0, 2]]
    poly = spade_outline()
    inside = np.zeros(len(xz), bool)
    for dx in (-0.45, 0.0, 0.45):
        for dz in (-0.45, 0.0, 0.45):
            inside |= inside_polygon(xz + [dx, dz], poly)
    mid = np.array([0.0, SPADE_MID - 4.0])
    rel = xz - mid
    ang = np.arctan2(rel[:, 0], rel[:, 1])
    pr = poly - mid
    pang = np.arctan2(pr[:, 0], pr[:, 1])
    order = np.argsort(pang)
    edge_r = np.interp(ang, pang[order], np.linalg.norm(pr, axis=1)[order])
    v = np.clip(np.linalg.norm(rel, axis=1) / np.maximum(edge_r, 1.0), 0, 1)
    return cb.ramp(SPADE_RAMP, v), inside


# ---------------------------------------------------------------- the legs
# The hind legs, as strong as the body is now: each box of the thigh, shin and foot LEG_THICK times as thick (not
# longer: the legs reach the ground as before), the toes spread with the foot, and both legs LEG_OUT further out, so
# the thighs show beside the broader hips. Their skin stretches with them (its pixels are a little bigger than the
# body's), laid out face by face first.
LEG_THICK = 1.25
LEG_OUT = 1.5
LEG_SEGMENTS = ('', '2', '3', '4')          # thigh, shin, ankle, foot (Leg<side><segment>)
TOES = ('5', '6', '7', '8')


def box_faces(c):
    """The same skin as cube c's box layout (uv [u, v] by its size), face by face, as the game reads both: a mirrored
    box's east and west skins change sides and read the other way, which a face-by-face skin says with a negative
    width."""
    u, v = c['uv']
    fx, fy, fz = (math.floor(t) for t in c['size'])
    rect = {'west': (u + fz + fx, v + fz, fz, fy), 'east': (u, v + fz, fz, fy), 'north': (u + fz, v + fz, fx, fy),
            'south': (u + fz + fx + fz, v + fz, fx, fy), 'up': (u + fz, v, fx, fz), 'down': (u + fz + fx, v + fz, fx, -fz)}
    out = {}
    for k, (a, b, w, h) in rect.items():
        if c.get('mirror'):
            out[{'west': 'east', 'east': 'west'}.get(k, k)] = {'uv': [a + w, b], 'uv_size': [-w, h]}
        else:
            out[k] = {'uv': [a, b], 'uv_size': [w, h]}
    return out


def strengthen_legs(geo, thick=LEG_THICK, out=LEG_OUT):
    by = {b['name']: b for b in geo['bones']}
    for side in ('left', 'right'):
        sgn = 1 if side == 'left' else -1
        bones = ['Leg' + side + k for k in LEG_SEGMENTS + TOES]
        foot_x = by['Leg' + side + '4']['pivot'][0]
        for n in bones:
            b = by[n]
            for c in b.get('cubes', []):
                if isinstance(c.get('uv'), list):
                    c['uv'] = box_faces(c)
                    c.pop('mirror', None)
            # the toes spread with the foot
            dx = sgn * out + ((b['pivot'][0] - foot_x) * (thick - 1) if n[-1] in TOES else 0.0)
            b['pivot'][0] = round(b['pivot'][0] + dx, 5)
            for c in b.get('cubes', []):
                c['origin'][0] = round(c['origin'][0] + dx, 5)
                if c.get('pivot'):
                    c['pivot'][0] = round(c['pivot'][0] + dx, 5)
                # thicker about the box's middle: across the leg (x, z), or the foot's (x, y); the toes' too
                o, sz = np.array(c['origin'], float), np.array(c['size'], float)
                ax = (0, 2) if n[-1] in ('t', '2', '3') else (0, 1)
                for a in ax:
                    o[a] -= sz[a] * (thick - 1) / 2
                    sz[a] *= thick
                c['origin'] = [round(float(t), 5) for t in o]
                c['size'] = [round(float(t), 5) for t in sz]


# ---------------------------------------------------------------- the skin
SEAM = 4.0


class Hide:
    """The original's boxes (in the fan art's colours) whose skin the new body wears: faces by their direction."""

    def __init__(self, img, by):
        self.img = img[..., :3].astype(float)
        self.boxes = []
        src = [('Neck4', 1), ('Neck2', 0), ('Neck', 1), ('drogon3', 0), ('Lowerbody', 0), ('Tail', 0), ('Tail2', 0),
               ('Tail3', 0), ('Tail4', 0), ('Tail5', 0)]
        for bone, k in src:
            c = by[bone]['cubes'][k]
            o, s = np.array(c['origin'], float), np.array(c['size'], float)
            faces = {}
            for P, UV in gr.cube_quads(c, 1024, 1024):
                P = P * [-1, 1, 1]
                n = np.cross(P[1] - P[0], P[3] - P[0])
                if np.dot(n, P.mean(0) - (o + s / 2)) < 0:
                    n = -n
                faces[tuple(int(round(v)) for v in n / np.linalg.norm(n))] = (P, UV * 1024)
            # its stretch along the body (now): the neck's boxes stretched with it
            z0, z1 = tz(nz(o[2])), tz(nz(o[2] + s[2]))
            self.boxes.append(dict(bone=bone, o=o, s=s, z0=z0, z1=z1, faces=faces))
        # the stretches touch: each box covers up to the next one's start
        for a, b in zip(self.boxes, self.boxes[1:]):
            m = (a['z1'] + b['z0']) / 2
            a['use1'], b['use0'] = m, m
        self.boxes[0]['use0'] = -1e9
        self.boxes[-1]['use1'] = 1e9

    def sample(self, face, pts, rng):
        P, UV = face
        e1, e3 = P[1] - P[0], P[3] - P[0]
        s = np.clip((pts - P[0]) @ e1 / (e1 @ e1), 0, 1)
        t = np.clip((pts - P[0]) @ e3 / (e3 @ e3), 0, 1)
        uv = UV[0] + s[:, None] * (UV[1] - UV[0]) + t[:, None] * (UV[3] - UV[0])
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

    def texels(self, pos, nrm, rng):
        x, y, z = pos.T
        col = np.zeros((len(z), 3))
        sec = np.array([section(v) for v in z])
        t, b, m, w = sec[:, 0], sec[:, 1], sec[:, 2], sec[:, 3]
        v = np.where(y >= m, (y - m) / np.maximum(t - m, 0.1), -(m - y) / np.maximum(m - b, 0.1))
        ang = np.degrees(np.arctan2(v, np.abs(x) / np.maximum(w, 0.1)))
        part = np.where(ang > 52, 1, np.where(ang < -48, -1, 0))
        acc = np.zeros(len(z))
        for box in self.boxes:
            # each old box's skin fades into the next one's over SEAM units, so their shades don't meet in a line
            wt = np.clip(np.minimum(z - box['use0'] + SEAM, box['use1'] + SEAM - z) / (2 * SEAM), 0, 1)
            sel = wt > 0
            if not sel.any():
                continue
            part_col = np.zeros((len(z), 3))
            o, s = box['o'], box['s']
            span = max(box['z1'] - box['z0'], 1e-3)
            zo = o[2] + np.clip((z - box['z0']) / span, 0, 1) * s[2]
            hw = s[0] / 2
            cx = o[0] + hw
            for p, key in ((1, (0, 1, 0)), (-1, (0, -1, 0))):
                q = sel & (part == p)
                if q.any():
                    yy = o[1] + s[1] if p == 1 else o[1]
                    pts = np.column_stack([cx + np.clip(x[q] / np.maximum(w[q], 0.1), -1, 1) * hw,
                                           np.full(q.sum(), yy), zo[q]])
                    part_col[q] = self.sample(box['faces'][key], pts, rng)
            for sgn in (1, -1):
                q = sel & (part == 0) & (np.sign(x + 1e-6) == sgn)
                if q.any():
                    yy = o[1] + (np.clip(v[q], -1, 1) + 1) / 2 * s[1]
                    pts = np.column_stack([np.full(q.sum(), cx + sgn * hw), yy, zo[q]])
                    part_col[q] = self.sample(box['faces'][(sgn, 0, 0)], pts, rng)
            col += part_col * wt[:, None]
            acc += wt
        col /= np.maximum(acc, 1e-6)[:, None]
        return col


# ---------------------------------------------------------------- the rest of the model
# the original's boxes the sculpt replaces: the neck's, body's and tail's boxes and the fins along them
DROP = {'drogon3': {0, 1}, 'Lowerbody': {0}, 'Neck': {0, 1, 2}, 'Neck2': {0, 1, 2}, 'Neck4': {0, 1},
        'Tail': {0}, 'Tail2': {0}, 'Tail3': {0}, 'Tail4': {0}, 'Tail5': {0, 1}}


def descendants(geo, root):
    kids = {}
    for b in geo['bones']:
        kids.setdefault(b.get('parent'), []).append(b['name'])
    out, todo = [], [root]
    while todo:
        n = todo.pop()
        out.append(n)
        todo.extend(kids.get(n, []))
    return out


def shift_cube(c, dz):
    c['origin'][2] = round(c['origin'][2] + dz, 5)
    if c.get('pivot'):
        c['pivot'][2] = round(c['pivot'][2] + dz, 5)


def stretch_neck(geo, crest):
    """The neck ten units longer: its bones' pivots spread out; the head, everything on it, and the crest (cubes
    crest, already on Neck4) move forward."""
    by = {b['name']: b for b in geo['bones']}
    for n in descendants(geo, 'drogon2'):
        b = by[n]
        b['pivot'][2] = round(b['pivot'][2] - DELTA, 5)
        for c in b.get('cubes', []):
            shift_cube(c, -DELTA)
    for c in crest:
        shift_cube(c, -DELTA)
    for n in ('Neck3', 'Neck2', 'Neck4'):
        by[n]['pivot'][2] = round(nz(by[n]['pivot'][2]), 5)
