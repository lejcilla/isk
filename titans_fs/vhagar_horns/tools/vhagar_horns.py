#!/usr/bin/env python3
"""Rebuild Vhagar's head horns to match the "Book Vhagar" concept art.

usage: vhagar_horns.py <in.geo.json> <in.png> <out.geo.json> <out.png>

What it does
  * removes the old head horns: the ram curl, the three crest rows, the spikes
    along the lips (Head cubes 13+) and the spikes on the lower jaw (Lowerjaw
    cubes 10+); the base skull, the jaw and the neck spikes are kept
  * adds the raised bony crest behind the eye that the crown grows from
  * builds the crown of the concept art on each side of the skull, every horn a
    chain of tapering box segments rooted on the skull or the crest:
        H4 brow horn, H2 big upright horn, H3, H5, H1 longest swept-back horn,
        H6 rear horn, H7 big cheek horn under the eye, H8 short horn behind the
        jaw hinge, plus three small brow-ridge spikes
  * paints two horn colour ramps (golden crown, ivory cheek) and the crest colour
    into free texture space (x >= 1300, y >= 1300)

Angles were measured on the reference picture and are given here as the angle
above the head's back-horizontal in the model's own head frame. In game the
head rests about 12 degrees nose-down, the same as in the picture, so on screen
the horns sit at the picture's angles.
Coordinates are Bedrock model units, head frame: front = -z, up = +y, the
dragon's right side = -x (mirrored for the left side).
"""
import json
import math
import sys

import numpy as np
from PIL import Image

KEEP_HEAD = 13      # Head cubes 0..12 are the skull; 13+ were horns
KEEP_JAW = 10       # Lowerjaw cubes 0..9 are the jaw; 10+ were spikes

# Bony crest the crown grows from (the raised mass behind the eye in the picture), right side:
#   centre(x, y, z), size(x, y, z), rotation(x, y) in degrees; mirrored for the left side
CRESTS = [
    ((-8.5, 159.5, -327.0), (9.0, 10.0, 32.0), (12.0, -4.0)),
    ((-8.5, 166.0, -320.0), (7.0, 8.0, 20.0), (18.0, -5.0)),
]

# name, root(x, y, z) on the right side, up-angle, outward splay, length,
#   root width, tip width, bend (deg, + = tip curls up), segments, ramp, surface
# surface 'crest': root y found on top of skull + crest at (x, z)
# surface 'brow' : root y found on top of the bare skull at (x, z)
# surface 'side' : root x found on the outer side of the skull at (y, z)
HORNS = [
    # crown (golden), from front to back
    ('H4', (-9.0, None, -339.0), 52.0, 12.0, 28.0, 5.0, 1.0, -8.0, 5, 'crown', 'crest'),
    ('H2', (-9.5, None, -331.0), 43.5, 11.0, 72.0, 7.0, 1.0, -6.0, 10, 'crown', 'crest'),
    ('H3', (-10.5, None, -325.0), 35.5, 13.0, 36.0, 4.6, 1.0, -4.0, 6, 'crown', 'crest'),
    ('H5', (-11.0, None, -318.5), 22.0, 14.0, 37.0, 4.3, 1.0, 0.0, 6, 'crown', 'crest'),
    ('H1', (-12.5, None, -313.5), 13.0, 14.0, 92.0, 6.5, 1.0, 6.0, 12, 'crown', 'brow'),
    # rear and cheek (ivory)
    ('H6', (None, 152.0, -314.5), 5.0, 17.0, 51.0, 5.2, 1.0, 4.0, 8, 'cheek', 'side'),
    ('H7', (None, 142.5, -317.5), -16.0, 20.0, 78.0, 7.8, 1.0, 7.0, 11, 'cheek', 'side'),
    ('H8', (None, 139.0, -313.5), -32.0, 22.0, 30.0, 4.5, 1.0, 8.0, 5, 'cheek', 'side'),
    # small spikes along the brow ridge above the eye
    ('B1', (-13.0, None, -342.0), 28.0, 22.0, 6.0, 2.2, 1.0, 0.0, 2, 'crown', 'brow'),
    ('B2', (-13.4, None, -338.0), 26.0, 22.0, 6.5, 2.2, 1.0, 0.0, 2, 'crown', 'brow'),
    ('B3', (-13.6, None, -334.0), 24.0, 22.0, 6.0, 2.0, 1.0, 0.0, 2, 'crown', 'brow'),
]

# horn colour ramps, root -> tip, sampled by eye from the picture
RAMPS = {
    'crown': [(128, 90, 58), (172, 126, 80), (202, 162, 108), (220, 184, 134), (232, 204, 158), (240, 222, 184)],
    'cheek': [(96, 102, 78), (128, 128, 102), (154, 150, 126), (174, 170, 146), (194, 190, 168), (212, 208, 188)],
}
SWATCH_W, SWATCH_H, SWATCH_STEP = 120, 90, 125
RAMP_ROW = {'crown': 1300, 'cheek': 1400}
RAMP_X0 = 1300
CREST_COLOUR, CREST_UV = (150, 96, 62), (1300, 1500)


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


def horn_cubes(spec, skull, crest, side):
    """Segments of one horn. side = -1 for the right side (x < 0), +1 for the left."""
    name, (x, y, z), up, splay, length, w0, w1, bend, nseg, ramp, surface = spec
    if surface in ('crest', 'brow'):   # top surface
        t = ray_hit(skull + (crest if surface == 'crest' else []), np.array([x, 400.0, z]), np.array([0, -1.0, 0]))
        assert t is not None, name
        y = 400.0 - t
    else:   # outer side surface of the right side
        t = ray_hit(skull, np.array([-200.0, y, z]), np.array([1.0, 0, 0]))
        assert t is not None, name
        x = -200.0 + t
    root = np.array([abs(x) * side, y, z], float)
    cubes = []
    seg = length / nseg
    th0 = math.radians(up)
    ph = math.radians(splay)

    def direction(theta):
        return np.array([side * math.sin(ph) * math.cos(theta), math.sin(theta), math.cos(ph) * math.cos(theta)])

    p = root - direction(th0) * (w0 * 0.6)   # bury the base a little in the skull
    for i in range(nseg):
        t0, t1 = i / nseg, (i + 1) / nseg
        tm = (t0 + t1) / 2
        theta = th0 + math.radians(bend) * tm ** 1.5   # the bend grows toward the tip
        d = direction(theta)
        L = seg + (w0 * 0.6 if i == 0 else 0)
        w = w1 + (w0 - w1) * (1 - tm) ** 0.8   # stays thick, then comes to a point
        ov = w * 0.45 if i > 0 else 0.0
        a = p - d * ov
        b = p + d * L
        c = (a + b) / 2
        size = [round(w, 3), round(w, 3), round(L + ov, 3)]
        rxd = math.degrees(math.asin(max(-1, min(1, d[1]))))
        ryd = math.degrees(math.atan2(d[0], d[2]))
        k = min(5, int(tm * 6))
        cubes.append({
            'origin': [round(c[0] - w / 2, 3), round(c[1] - w / 2, 3), round(c[2] - (L + ov) / 2, 3)],
            'size': size,
            'pivot': [round(c[0], 3), round(c[1], 3), round(c[2], 3)],
            'rotation': [round(rxd, 2), round(ryd, 2), 0],
            'uv': [RAMP_X0 + k * SWATCH_STEP, RAMP_ROW[ramp]],
        })
        p = b
    return cubes


def crest_cubes(side):
    out = []
    for (cx, cy, cz), (sx, sy, sz), (rxd, ryd) in CRESTS:
        cx = abs(cx) * side
        out.append({
            'origin': [round(cx - sx / 2, 3), round(cy - sy / 2, 3), round(cz - sz / 2, 3)],
            'size': [sx, sy, sz],
            'pivot': [cx, cy, cz],
            'rotation': [rxd, -side * ryd, 0],
            'uv': list(CREST_UV),
        })
    return out


def paint_ramps(img):
    rng = np.random.default_rng(7)
    a = np.array(img)
    for ramp, cols in RAMPS.items():
        y0 = RAMP_ROW[ramp]
        for k, col in enumerate(cols):
            x0 = RAMP_X0 + k * SWATCH_STEP
            base = np.array(col, float)
            # lengthwise streaks in both directions + fine grain, like keratin
            sx = rng.normal(0, 1, SWATCH_W)
            sy = rng.normal(0, 1, SWATCH_H)
            sx = np.convolve(sx, np.ones(3) / 3, 'same')
            sy = np.convolve(sy, np.ones(3) / 3, 'same')
            grain = rng.normal(0, 1, (SWATCH_H, SWATCH_W))
            tone = 1 + 0.05 * sx[None, :] + 0.05 * sy[:, None] + 0.03 * grain
            px = np.clip(base[None, None, :] * tone[..., None], 0, 255)
            a[y0:y0 + SWATCH_H, x0:x0 + SWATCH_W, :3] = px.astype(np.uint8)
            a[y0:y0 + SWATCH_H, x0:x0 + SWATCH_W, 3] = 255
    # crest: mottled scaly brown
    x0, y0 = CREST_UV
    grain = rng.normal(0, 1, (SWATCH_H, SWATCH_W))
    blot = np.kron(rng.normal(0, 1, (SWATCH_H // 3 + 1, SWATCH_W // 3 + 1)), np.ones((3, 3)))[:SWATCH_H, :SWATCH_W]
    tone = 1 + 0.06 * blot + 0.04 * grain
    a[y0:y0 + SWATCH_H, x0:x0 + SWATCH_W, :3] = np.clip(np.array(CREST_COLOUR, float) * tone[..., None], 0, 255).astype(np.uint8)
    a[y0:y0 + SWATCH_H, x0:x0 + SWATCH_W, 3] = 255
    return Image.fromarray(a, 'RGBA')


def main():
    gin, tin, gout, tout = sys.argv[1:5]
    geo = json.load(open(gin))
    bones = {b['name']: b for b in geo['minecraft:geometry'][0]['bones']}
    head, jaw = bones['Head'], bones['Lowerjaw']
    assert len(head['cubes']) >= KEEP_HEAD and len(jaw['cubes']) >= KEEP_JAW
    head['cubes'] = head['cubes'][:KEEP_HEAD]
    jaw['cubes'] = jaw['cubes'][:KEEP_JAW]
    skull = [t for c in head['cubes'][:2] + head['cubes'][4:5] + head['cubes'][8:9] for t in cube_tris(c)]
    crest = [t for c in crest_cubes(-1) for t in cube_tris(c)]
    new = []
    for side in (-1, 1):
        for spec in HORNS:
            new += horn_cubes(spec, skull, crest, side)
    for side in (-1, 1):
        new += crest_cubes(side)
    head['cubes'] += new
    json.dump(geo, open(gout, 'w'))   # single line, like the shipped file
    paint_ramps(Image.open(tin).convert('RGBA')).save(tout)
    print(f'head cubes: {KEEP_HEAD} skull + {len(new)} horn/crest cubes; jaw cubes: {len(jaw["cubes"])}')


if __name__ == '__main__':
    main()
