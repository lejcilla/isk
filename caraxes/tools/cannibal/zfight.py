#!/usr/bin/env python3
"""Find faces that would flicker in game (z-fighting): faces of different cubes lying in the same plane and
overlapping, in the rest pose.

usage: zfight.py <geo.json> [--all]
Faces facing the same way are reported (both visible from one side, so they fight); with --all, back-to-back
faces too (they only show where one of the cubes is a zero-thickness plane).
"""
import json
import math
import sys
from collections import defaultdict

import numpy as np

sys.path.insert(0, __file__.rsplit('/', 1)[0])
import georender as gr  # noqa: E402


# never drawn in game: the saddle and bags (CaraxesAnimator.HIDDEN_BONES) and the old flat wing panels the
# cloth membrane replaces (WingMembrane.LEGACY)
HIDDEN = ('teenSaddleMain', 'SaddleNeck', 'Saddle', 'SaddleLB', 'SaddleTail', 'BagL', 'BagR')
LEGACY = ('wing2_membrane', 'wing4_membrane', 'wing5_membrane', 'wing1_membrane', 'wing10_membrane',
          'wing13_membrane', 'wing15_membrane', 'wing5_web', 'wing1_web', 'wing10_web', 'wing10b_web', 'wing13_web')


def drawn(by, name):
    if any(name == s + l for s in ('left', 'right') for l in LEGACY):
        return False
    while name:
        if name in HIDDEN:
            return False
        name = by[name].get('parent')
    return True


def faces(geo):
    g = geo['minecraft:geometry'][0]
    W = gr.bone_transforms(g['bones'])
    by = {b['name']: b for b in g['bones']}
    out = []
    for b in g['bones']:
        if not drawn(by, b['name']):
            continue
        M = W[b['name']]
        for ci, c in enumerate(b.get('cubes', [])):
            Rc = np.eye(4)
            if c.get('rotation'):
                p = gr.jpt(c.get('pivot', [0, 0, 0]))
                R = gr.bed_rot(c['rotation'])
                Rc[:3, :3] = R
                Rc[:3, 3] = p - R @ p
            T = M @ Rc
            s = np.array(c['size'], float)
            o = np.array([-(c['origin'][0] + s[0]), c['origin'][1], c['origin'][2]], float)
            inf = c.get('inflate', 0) or 0
            x0, y0, z0 = o - inf
            x1, y1, z1 = o + s + inf
            box = {
                'east': [(x1, y1, z1), (x1, y1, z0), (x1, y0, z0), (x1, y0, z1)],
                'north': [(x1, y1, z0), (x0, y1, z0), (x0, y0, z0), (x1, y0, z0)],
                'west': [(x0, y1, z0), (x0, y1, z1), (x0, y0, z1), (x0, y0, z0)],
                'south': [(x0, y1, z1), (x1, y1, z1), (x1, y0, z1), (x0, y0, z1)],
                'up': [(x1, y1, z1), (x0, y1, z1), (x0, y1, z0), (x1, y1, z0)],
                'down': [(x1, y0, z0), (x0, y0, z0), (x0, y0, z1), (x1, y0, z1)],
            }
            ctr = (T[:3, :3] @ ((o + o + s) / 2)) + T[:3, 3]
            for k, pts in box.items():
                P = np.array(pts, float)
                P = (T[:3, :3] @ P.T).T + T[:3, 3]
                n = np.cross(P[1] - P[0], P[3] - P[0])
                if np.linalg.norm(n) < 1e-9:
                    continue
                n /= np.linalg.norm(n)
                if n @ (P.mean(0) - ctr) < 0:
                    n = -n          # outward
                out.append(dict(bone=b['name'], cube=ci, face=k, P=P, n=n, d=float(n @ P[0]),
                                flat=min(s) < 1e-6))
    return out


def clip(poly, a, b):
    """Sutherland-Hodgman: clip 2D convex polygon poly by the half plane left of a->b."""
    out = []
    for i in range(len(poly)):
        p, q = poly[i], poly[(i + 1) % len(poly)]
        sp = (b[0] - a[0]) * (p[1] - a[1]) - (b[1] - a[1]) * (p[0] - a[0])
        sq = (b[0] - a[0]) * (q[1] - a[1]) - (b[1] - a[1]) * (q[0] - a[0])
        if sp >= 0:
            out.append(p)
        if (sp >= 0) != (sq >= 0):
            t = sp / (sp - sq)
            out.append((p[0] + t * (q[0] - p[0]), p[1] + t * (q[1] - p[1])))
    return out


def area(poly):
    return 0.5 * abs(sum(poly[i][0] * poly[(i + 1) % len(poly)][1] - poly[(i + 1) % len(poly)][0] * poly[i][1]
                         for i in range(len(poly))))


def ccw(poly):
    s = sum(poly[i][0] * poly[(i + 1) % len(poly)][1] - poly[(i + 1) % len(poly)][0] * poly[i][1]
            for i in range(len(poly)))
    return poly if s > 0 else poly[::-1]


def overlap(f1, f2):
    n = f1['n']
    u = np.cross(n, [0, 0, 1.0] if abs(n[2]) < 0.9 else [1.0, 0, 0])
    u /= np.linalg.norm(u)
    v = np.cross(n, u)
    A = ccw([(float(p @ u), float(p @ v)) for p in f1['P']])
    B = ccw([(float(p @ u), float(p @ v)) for p in f2['P']])
    poly = A
    for i in range(len(B)):
        poly = clip(poly, B[i], B[(i + 1) % len(B)])
        if not poly:
            return 0.0
    return area(poly)


def main():
    geo = json.load(open(sys.argv[1]))
    both = '--all' in sys.argv
    F = faces(geo)
    bins = defaultdict(list)
    for i, f in enumerate(F):
        n = f['n']
        key = (round(n[0] * 100), round(n[1] * 100), round(n[2] * 100), round(f['d'] * 50))
        bins[key].append(i)
        nk = (round(-n[0] * 100), round(-n[1] * 100), round(-n[2] * 100), round(-f['d'] * 50))
        f['nkey'] = nk
    seen = set()
    hits = []
    for i, f in enumerate(F):
        n = f['n']
        k = (round(n[0] * 100), round(n[1] * 100), round(n[2] * 100), round(f['d'] * 50))
        keys = []
        for dx in (-1, 0, 1):
            for dy in (-1, 0, 1):
                for dz in (-1, 0, 1):
                    for dd in (-1, 0, 1):
                        keys.append((k[0] + dx, k[1] + dy, k[2] + dz, k[3] + dd))
                        if both:
                            keys.append((-k[0] + dx, -k[1] + dy, -k[2] + dz, -k[3] + dd))
        for kk in keys:
            for j in bins.get(kk, ()):
                if j <= i or (i, j) in seen:
                    continue
                g = F[j]
                if (f['bone'], f['cube']) == (g['bone'], g['cube']):
                    continue
                same = f['n'] @ g['n'] > 0.99995
                opp = f['n'] @ g['n'] < -0.99995
                if not (same or (both and opp)):
                    continue
                dist = abs(f['d'] - g['d']) if same else abs(f['d'] + g['d'])
                if dist > 0.004:
                    continue
                seen.add((i, j))
                a = overlap(f, g)
                if a > 1e-3:
                    hits.append((a, f, g, same))
    hits.sort(key=lambda h: -h[0])
    print(f'{len(hits)} overlapping coplanar face pairs')
    for a, f, g, same in hits:
        c = f['P'].mean(0)
        print(f"{a:7.3f}  {f['bone']}[{f['cube']}].{f['face']}  {g['bone']}[{g['cube']}].{g['face']}  "
              f"{'same' if same else 'back'}  at ({-c[0]:.2f},{c[1]:.2f},{c[2]:.2f})")


if __name__ == '__main__':
    main()
