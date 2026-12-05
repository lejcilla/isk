#!/usr/bin/env python3
"""Rebuild Vhagar's head horns after the "Book Vhagar" concept art: curved, rounded, ringed horns
coloured to match her olive body.

usage: vhagar_horns.py <in.geo.json> <in.png> <out.geo.json> <out.png> [<out.map.json>]

What it does
  * removes the old head horns: the ram curl, the three crest rows, the spikes along the lips
    (Head cubes 13+) and the spikes on the lower jaw (Lowerjaw cubes 10+); the skull, the jaw and
    the neck spikes are kept
  * adds the raised bony crest behind the eye that the crown grows from
  * builds on each side: H4 brow horn, H2 big upright horn, H3, H5, H1 longest swept-back horn,
    H6 rear horn, H7 big cheek horn under the eye, H8 short horn behind the jaw hinge and three
    small brow-ridge spikes
  * every horn is a smooth curve of short tapering segments. Thick segments get a second box
    turned 45 degrees about the horn's axis, so the horn is eight-sided instead of square. Those
    boxes sit in one small extra bone per horn (child of Head): the bone's rotation provides the
    45 degree roll, so no cube or bone uses a Z rotation. Raised growth rings sit near the base of
    the big horns
  * every box gets its own painted patch of texture in free space (y >= 1285): a smooth colour
    gradient along the horn, from the skin's dark olive-brown at the base to pale bone at the tip,
    with lengthwise grain and darker grooves between the growth rings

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

KEEP_HEAD = 13      # Head cubes 0..12 are the skull; 13+ were horns
KEEP_JAW = 10       # Lowerjaw cubes 0..9 are the jaw; 10+ were spikes
SEG_LEN = 4.2       # target segment length
ROUND_MIN_W = 3.0   # segments at least this thick get the 45-degree box

# Bony crest the crown grows from, right side: centre(x, y, z), size(x, y, z), rotation(x, y)
CRESTS = [
    ((-8.5, 159.5, -327.0), (9.0, 10.0, 32.0), (12.0, -4.0)),
    ((-8.5, 166.0, -320.0), (7.0, 8.0, 20.0), (18.0, -5.0)),
    ((-10.0, 161.5, -336.0), (6.0, 6.0, 12.0), (6.0, -8.0)),
]

# name, root(x, y, z) right side, surface, (th0, a, b), (ph0, ph1), length, root w, tip w, rings, ramp
# surface 'crest': root y found on top of skull + crest at (x, z)
# surface 'brow' : root y found on top of the bare skull at (x, z)
# surface 'side' : root x found on the outer side of the skull at (y, z)
HORNS = [
    # crown, front to back: arcs that rise steeply and sweep back toward the tip
    ('H4', (-9.0, None, -339.0), 'crest', (68.0, -34.0, 0.0), (12.0, -6.0), 30.0, 5.5, 1.0, 2, 'crown'),
    ('H2', (-9.5, None, -331.0), 'crest', (60.0, -34.0, 0.0), (11.0, -7.0), 76.0, 7.5, 1.0, 5, 'crown'),
    ('H3', (-10.5, None, -325.0), 'crest', (48.0, -26.0, 0.0), (13.0, -7.0), 38.0, 5.0, 1.0, 2, 'crown'),
    ('H5', (-11.0, None, -318.5), 'crest', (32.0, -20.0, 0.0), (14.0, -6.0), 40.0, 4.8, 1.0, 2, 'crown'),
    # longest horn: dips along the neck, then its tip lifts again
    ('H1', (-12.5, None, -313.5), 'brow', (19.0, -36.0, 36.0), (16.0, -10.0), 96.0, 7.0, 1.0, 5, 'crown'),
    # rear and cheek horns: run back, tips hook upward
    ('H6', (None, 152.0, -314.5), 'side', (8.0, -14.0, 14.0), (18.0, -8.0), 54.0, 5.5, 1.0, 3, 'cheek'),
    ('H7', (None, 142.5, -317.5), 'side', (-26.0, 0.0, 34.0), (24.0, -14.0), 82.0, 8.2, 1.0, 5, 'cheek'),
    ('H8', (None, 139.0, -313.5), 'side', (-46.0, 0.0, 46.0), (24.0, -10.0), 32.0, 5.0, 1.0, 0, 'cheek'),
    # small curved spikes along the brow ridge above the eye
    ('B1', (-13.0, None, -342.0), 'brow', (40.0, -26.0, 0.0), (22.0, 0.0), 7.0, 2.4, 1.0, 0, 'crown'),
    ('B2', (-13.4, None, -338.0), 'brow', (38.0, -26.0, 0.0), (22.0, 0.0), 7.5, 2.4, 1.0, 0, 'crown'),
    ('B3', (-13.6, None, -334.0), 'brow', (36.0, -26.0, 0.0), (22.0, 0.0), 7.0, 2.2, 1.0, 0, 'crown'),
]

# colour ramps root -> tip (positions 0..1), picked to sit with the body texture: its skin is olive
# (72,88,56), olive-grey (72,72,56), brown (88,72,56), dark (56,56,40) and khaki (104,104,72)
RAMPS = {
    'crown': [(0.00, (56, 54, 38)), (0.18, (78, 70, 48)), (0.40, (108, 98, 70)),
              (0.62, (140, 130, 98)), (0.82, (170, 161, 126)), (1.00, (196, 188, 154))],
    'cheek': [(0.00, (58, 62, 42)), (0.20, (82, 82, 60)), (0.45, (114, 110, 84)),
              (0.68, (146, 141, 113)), (0.86, (172, 167, 139)), (1.00, (194, 190, 162))],
}
CREST_BASE = (74, 74, 50)      # olive-brown, between the skin's olive and brown
CREST_DARK = (50, 52, 36)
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
    """Boxes of one horn: (head boxes, (bone, rounding boxes) or None)."""
    name, (x, y, z), surface, (th0, ta, tb), (ph0, ph1), length, w0, w1, rings, ramp = spec
    if surface in ('crest', 'brow'):
        t = ray_hit(skull + (crest if surface == 'crest' else []), np.array([x, 400.0, z]), np.array([0, -1.0, 0]))
        assert t is not None, name
        y = 400.0 - t
    else:
        t = ray_hit(skull, np.array([-200.0, y, z]), np.array([1.0, 0, 0]))
        assert t is not None, name
        x = -200.0 + t
    root = np.array([abs(x) * side, y, z], float)

    def theta(t):
        return math.radians(th0 + ta * t + tb * t * t)

    def phi(t):
        return math.radians(ph0 + ph1 * t)

    def direction(t):
        th, ph = theta(t), phi(t)
        return np.array([side * math.sin(ph) * math.cos(th), math.sin(th), math.cos(ph) * math.cos(th)])

    def width(t):
        return w1 + (w0 - w1) * (1 - t) ** 0.75   # stays thick, then comes to a point

    nseg = max(2, round(length / SEG_LEN))
    seg = length / nseg
    bury = w0 * 0.6
    head, rnd = [], []
    p = root - direction(0) * bury             # the base is buried a little in the skull
    centres = []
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
        # texture position of each end of the box along the whole horn
        ta_ = max(0.0, t0 - ov / length)
        paint = dict(ramp=ramp, t0=ta_, t1=t1, rings=rings, horn=name)
        head.append(box(c, [w, w, L + ov], euler_for(d), 'horn', **paint))
        centres.append((c, d, w, L + ov, paint))
        p = b
    # growth rings near the base: thin raised bands, darker
    for k in range(rings):
        tr = 0.07 + 0.085 * k
        # find the point at tr by walking the segments
        idx = min(nseg - 1, int(tr * nseg))
        c, d, w, L, paint = centres[idx]
        frac = (tr * nseg - idx) - 0.5
        pos = c + d * frac * seg
        wr = width(tr) * (1.16 - 0.02 * k)
        head.append(box(pos, [wr, wr, 1.0], euler_for(d), 'ring', ramp=ramp, t0=tr, t1=tr, rings=0, horn=name))
    # 45-degree boxes for the thick part, in a bone whose rotation supplies the roll
    thick = [cd for cd in centres if cd[2] >= ROUND_MIN_W]
    if thick:
        D = direction(0.25)
        e1 = np.cross([0, 1.0, 0], D)
        e1 /= np.linalg.norm(e1)                 # the plain box's horizontal edge
        e2 = np.cross(D, e1)
        n = (e2 - e1) / math.sqrt(2)             # bone +y: the 45-degree box keeps its edge normal to it
        bx, by = euler_y_to(n)
        Rb = bed_rot([bx, by, 0])
        assert np.allclose(Rb @ [0, 1, 0], n, atol=1e-6)
        piv = root
        for c, d, w, L, paint in thick:
            cl = Rb.T @ (c - piv) + piv
            dl = Rb.T @ d
            rnd.append(box(cl, [w * 0.94, w * 0.94, L], euler_for(dl), 'horn', **paint))
        bone = {'name': f'horn_{name}_{"r" if side < 0 else "l"}', 'parent': 'Head',
                'pivot': [round(v, 3) for v in piv], 'rotation': [round(bx, 3), round(by, 3), 0]}
        return head, (bone, rnd)
    return head, None


def crest_boxes(side):
    out = []
    for (cx, cy, cz), size, (rxd, ryd) in CRESTS:
        out.append(box([abs(cx) * side, cy, cz], size, (rxd, -side * ryd), 'crest'))
    return out


# ---------------------------------------------------------------- texture

def ramp_colour(ramp, t):
    pts = RAMPS[ramp]
    t = min(1.0, max(0.0, t))
    for (pa, ca), (pb, cb) in zip(pts, pts[1:]):
        if t <= pb:
            f = (t - pa) / (pb - pa)
            f = f * f * (3 - 2 * f)
            return np.array(ca, float) * (1 - f) + np.array(cb, float) * f
    return np.array(pts[-1][1], float)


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


def patch_info(cube):
    """Take the paint description off a box; return it with the box-UV sizes and patch size."""
    sx, sy, sz = (max(1, math.floor(s)) for s in cube['size'])
    info = cube.pop('_paint')
    return info, (sx, sy, sz), 2 * (sz + sx), sz + sy


def horn_texel(info, t, across, rng_val):
    """Colour of a horn texel at position t along the horn; across in 0..1 over the face width."""
    col = ramp_colour(info['ramp'], t)
    # lengthwise grain: a few fixed dark/light lines across the face
    g = (0.05 * math.sin(across * 2 * math.pi * 1.0 + info['seed'])
         + 0.035 * math.sin(across * 2 * math.pi * 3.0 + 2 * info['seed']))
    tone = 1 + g + rng_val
    # grooves between the growth rings and a soft darkening toward the root
    if info['rings']:
        for k in range(info['rings']):
            tr = 0.07 + 0.085 * k + 0.0425
            if abs(t - tr) < 0.012:
                tone *= 0.82
    tone *= 0.88 + 0.12 * min(1.0, t / 0.25)
    if info['kind'] == 'ring':
        tone *= 0.86
    return np.clip(col * tone, 0, 255)


def paint_patch(a, u, v, sizes, info, rng):
    sx, sy, sz = sizes
    t0, t1 = info['t0'], info['t1']

    def T(f):  # f: 0 at the root end of the box, 1 at the tip end
        return t0 + (t1 - t0) * f

    def fill(x0, y0, w, h, along_u, tip_first):
        for j in range(h):
            for i in range(w):
                f = ((i + 0.5) / w) if along_u else ((j + 0.5) / h)
                if tip_first:
                    f = 1 - f
                across = ((j + 0.5) / h) if along_u else ((i + 0.5) / w)
                a[y0 + j, x0 + i, :3] = horn_texel(info, T(f), across, rng.normal(0, 0.025))
                a[y0 + j, x0 + i, 3] = 255

    # Blockbench box layout; the box's +z runs from the root end to the tip end
    fill(u, v + sz, sz, sy, True, True)                  # +x side (Java): u runs toward -z
    for j in range(sy):                                  # root cap
        for i in range(sx):
            a[v + sz + j, u + sz + i, :3] = horn_texel(info, t0, 0.5, rng.normal(0, 0.025))
            a[v + sz + j, u + sz + i, 3] = 255
    fill(u + sz + sx, v + sz, sz, sy, True, False)       # -x side (Java): u runs toward +z
    for j in range(sy):                                  # tip cap
        for i in range(sx):
            a[v + sz + j, u + 2 * sz + sx + i, :3] = horn_texel(info, t1, 0.5, rng.normal(0, 0.025))
            a[v + sz + j, u + 2 * sz + sx + i, 3] = 255
    fill(u + sz, v, sx, sz, False, True)                 # top: v runs toward -z
    fill(u + sz + sx, v, sx, sz, False, True)            # bottom


def paint_crest(a, u, v, sizes, rng):
    sx, sy, sz = sizes
    W, H = 2 * (sz + sx), sz + sy
    base = np.array(CREST_BASE, float)
    dark = np.array(CREST_DARK, float)
    yy, xx = np.mgrid[0:H, 0:W]
    # overlapping scale rows: darker rims of 3-texel scales, offset every other row
    sc = 3.0
    row = np.floor(yy / sc)
    off = (row % 2) * sc / 2
    fx = ((xx + off) % sc) / sc - 0.5
    fy = (yy % sc) / sc
    rim = (fx * fx + (fy - 0.15) ** 2) > 0.22
    col = base[None, None, :] * (1 + 0.06 * rng.normal(0, 1, (H, W)))[..., None]
    col = np.where(rim[..., None], dark[None, None, :] * (1 + 0.05 * rng.normal(0, 1, (H, W)))[..., None], col)
    # a little of the skin's green in the lower half
    green = np.array((72, 88, 56), float)
    mix = np.clip((yy - sz) / max(1, sy), 0, 1)[..., None] * 0.35
    col = col * (1 - mix) + green * mix * (1 + 0.04 * rng.normal(0, 1, (H, W)))[..., None]
    a[v:v + H, u:u + W, :3] = np.clip(col, 0, 255).astype(np.uint8)
    a[v:v + H, u:u + W, 3] = 255


def texture_and_uv(cubes, img, seed=11):
    rng = np.random.default_rng(seed)
    a = np.array(img)
    for x0, y0, x1, y1 in FREE_AREAS:
        assert (a[y0:y1, x0:x1, 3] == 0).all(), 'texture area not free'
    packer = Packer(FREE_AREAS)
    for c in cubes:
        info, sizes, W, H = patch_info(c)
        u, v = packer.take(W, H)
        c['uv'] = [u, v]
        if info['kind'] == 'crest':
            paint_crest(a, u, v, sizes, rng)
        else:
            # one grain phase per horn so the lines run on from box to box
            info['seed'] = (sum(map(ord, info['horn'])) * 1.37) % 6.28
            paint_patch(a, u, v, sizes, info, rng)
    return Image.fromarray(a, 'RGBA')


# ---------------------------------------------------------------- main

def main():
    gin, tin, gout, tout = sys.argv[1:5]
    mout = sys.argv[5] if len(sys.argv) > 5 else None
    geo = json.load(open(gin))
    bones = geo['minecraft:geometry'][0]['bones']
    byname = {b['name']: b for b in bones}
    head, jaw = byname['Head'], byname['Lowerjaw']
    assert len(head['cubes']) >= KEEP_HEAD and len(jaw['cubes']) >= KEEP_JAW
    head['cubes'] = head['cubes'][:KEEP_HEAD]
    jaw['cubes'] = jaw['cubes'][:KEEP_JAW]
    skull = [t for c in head['cubes'][:2] + head['cubes'][4:5] + head['cubes'][8:9] for t in cube_tris(c)]
    crest = [t for c in crest_boxes(-1) for t in cube_tris(c)]
    new_head, new_bones, hmap = [], [], []
    for side in (-1, 1):
        for spec in HORNS:
            hb, rb = build_horn(spec, skull, crest, side)
            for c in hb:
                hmap.append(('Head', KEEP_HEAD + len(new_head), spec[0], side))
                new_head.append(c)
            if rb:
                bone, cubes = rb
                bone['cubes'] = cubes
                for i in range(len(cubes)):
                    hmap.append((bone['name'], i, spec[0], side))
                new_bones.append(bone)
        new_head += crest_boxes(side)
    head['cubes'] += new_head
    at = bones.index(head) + 1
    bones[at:at] = new_bones
    painted = new_head + [c for b in new_bones for c in b['cubes']]
    tex = texture_and_uv(painted, Image.open(tin).convert('RGBA'))
    json.dump(geo, open(gout, 'w'))   # single line, like the shipped file
    tex.save(tout, optimize=True)
    if mout:
        json.dump(hmap, open(mout, 'w'))
    nr = sum(len(b['cubes']) for b in new_bones)
    print(f'head: {KEEP_HEAD} skull + {len(new_head)} horn/ring/crest boxes; {len(new_bones)} rounding bones '
          f'with {nr} boxes; jaw: {len(jaw["cubes"])}; total new boxes {len(new_head) + nr}')


if __name__ == '__main__':
    main()
