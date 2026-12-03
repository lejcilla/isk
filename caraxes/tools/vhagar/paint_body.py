#!/usr/bin/env python3
"""Paint Vhagar's body texture (an original design) from the model's own rest pose.

Every texel of the per-face UV atlas is mapped back to its 3D rest position with a PoseDump of the real renderer, so
all patterns are painted in 3D and run continuously across cube faces: osteoderm plates along the back, pebbly scales
on the flanks, transverse scutes on the belly, deep wrinkles in the loose throat skin, old scars, the teeth, the
eyes, horn claws and the silver cheek spines.

usage: paint_body.py <rest dump.json> <layout.json> <geometry scale> <out.png>
"""
import json
import math
import sys

import numpy as np
from PIL import Image

TEX = 2048


# ---- noise -------------------------------------------------------------------------------------------------------
def _u32(a):
    return (np.asarray(a).astype(np.int64) & 0xFFFFFFFF).astype(np.uint32)


def hashf(*ints):
    h = np.full(np.shape(ints[0]), 2166136261, dtype=np.uint32)
    with np.errstate(over='ignore'):
        for a in ints:
            h = (h ^ _u32(a)) * np.uint32(16777619)
        h ^= h >> np.uint32(15)
        h *= np.uint32(0x2C1B3C6D)
        h ^= h >> np.uint32(12)
        h *= np.uint32(0x297A2D39)
        h ^= h >> np.uint32(15)
    return h.astype(np.float64) / 4294967296.0


def vnoise(p, seed=0):
    i = np.floor(p).astype(np.int64)
    f = p - i
    u = f * f * (3.0 - 2.0 * f)
    out = np.zeros(len(p))
    for dx in (0, 1):
        wx = u[:, 0] if dx else 1.0 - u[:, 0]
        for dy in (0, 1):
            wy = u[:, 1] if dy else 1.0 - u[:, 1]
            for dz in (0, 1):
                wz = u[:, 2] if dz else 1.0 - u[:, 2]
                out += wx * wy * wz * hashf(i[:, 0] + dx, i[:, 1] + dy, i[:, 2] + dz, np.full(len(p), seed))
    return out


def fbm(p, octaves=4, seed=0):
    total = np.zeros(len(p))
    amp = 1.0
    norm = 0.0
    for o in range(octaves):
        total += amp * vnoise(p * (2.03 ** o), seed + 17 * o)
        norm += amp
        amp *= 0.5
    return total / norm


def voronoi(p, seed=0, jitter=0.85):
    """F1, F2 distances (in cell units) and a random value per nearest cell."""
    i = np.floor(p).astype(np.int64)
    f = p - i
    n = len(p)
    f1 = np.full(n, 9.0)
    f2 = np.full(n, 9.0)
    cid = np.zeros(n)
    s = np.full(n, seed)
    for dx in (-1, 0, 1):
        for dy in (-1, 0, 1):
            for dz in (-1, 0, 1):
                cx, cy, cz = i[:, 0] + dx, i[:, 1] + dy, i[:, 2] + dz
                ox = dx + 0.5 + jitter * (hashf(cx, cy, cz, s) - 0.5)
                oy = dy + 0.5 + jitter * (hashf(cx, cy, cz, s + 1) - 0.5)
                oz = dz + 0.5 + jitter * (hashf(cx, cy, cz, s + 2) - 0.5)
                d = np.sqrt((ox - f[:, 0]) ** 2 + (oy - f[:, 1]) ** 2 + (oz - f[:, 2]) ** 2)
                closer = d < f1
                f2 = np.where(closer, f1, np.minimum(f2, d))
                cid = np.where(closer, hashf(cx, cy, cz, s + 3), cid)
                f1 = np.where(closer, d, f1)
    return f1, f2, cid


def smooth(a, b, x):
    t = np.clip((x - a) / (b - a), 0.0, 1.0)
    return t * t * (3.0 - 2.0 * t)


def mix(a, b, t):
    t = np.asarray(t, float)
    if t.ndim == 1 and (np.ndim(a) == 2 or np.ndim(b) == 2):
        t = t[:, None]
    return a + (b - a) * t


def ramp(stops, x):
    xs = np.array([s[0] for s in stops])
    cols = np.array([s[1] for s in stops], float)
    out = np.zeros((len(x), 3))
    for c in range(3):
        out[:, c] = np.interp(x, xs, cols[:, c])
    return out


def seg_dist(p, a, b):
    a = np.array(a, float)
    b = np.array(b, float)
    ab = b - a
    t = np.clip(((p - a) @ ab) / (ab @ ab), 0.0, 1.0)
    q = a + t[:, None] * ab
    return np.linalg.norm(p - q, axis=1), t


# ---- texel -> 3D --------------------------------------------------------------------------------------------------
def gather(dump, layout, gs):
    rects = layout['rects']
    by_xy = {(r['rect'][0], r['rect'][1]): k for k, r in enumerate(rects)}
    quads = [q for q in dump['quads'] if q['t'] == 'body']
    cube_pts = {}
    qinfo = []
    for q in quads:
        v = np.array([x[:5] for x in q['v']], float)
        u = v[:, 3] * TEX
        w = v[:, 4] * TEX
        key = (int(round(u.min())), int(round(w.min())))
        k = by_xy.get(key)
        if k is None:
            continue
        r = rects[k]
        cube_pts.setdefault((r['bone'], r['cube']), []).append(v[:, :3])
        qinfo.append((k, v))
    centers = {c: np.concatenate(p).mean(axis=0) for c, p in cube_pts.items()}
    P, N, FU, FV, PX, PY, RID = [], [], [], [], [], [], []
    for k, v in qinfo:
        r = rects[k]
        x0, y0, w, h = r['rect']
        A = np.c_[v[:, 3] * TEX, v[:, 4] * TEX, np.ones(4)]
        M, *_ = np.linalg.lstsq(A, v[:, :3], rcond=None)
        py, px = np.mgrid[y0:y0 + h, x0:x0 + w]
        px = px.ravel()
        py = py.ravel()
        pos = np.c_[px + 0.5, py + 0.5, np.ones(len(px))] @ M
        n = np.cross(v[1, :3] - v[0, :3], v[2, :3] - v[0, :3])
        n /= max(1e-9, np.linalg.norm(n))
        if np.dot(n, v[:, :3].mean(axis=0) - centers[(r['bone'], r['cube'])]) < 0:
            n = -n
        P.append(pos)
        N.append(np.repeat(n[None], len(px), axis=0))
        FU.append((px - x0 + 0.5) / w)
        FV.append((py - y0 + 0.5) / h)
        PX.append(px)
        PY.append(py)
        RID.append(np.full(len(px), k))
    P = np.concatenate(P)
    N = np.concatenate(N)
    # model blocks -> bedrock units (x flipped back)
    P = P / 2.0 * 16.0 / gs
    P[:, 0] *= -1.0
    N[:, 0] *= -1.0
    return P, N, np.concatenate(FU), np.concatenate(FV), np.concatenate(PX), np.concatenate(PY), np.concatenate(RID)


TRUNK = {'drogon3', 'Neck', 'Neck3', 'Neck2', 'Neck4', 'drogon2', 'jaw', 'Lowerbody', 'Tail', 'Tail2', 'Tail3', 'Tail4',
         'Tail5', 'dewlap1', 'dewlap2', 'dewlap3'}


def main():
    dump = json.load(open(sys.argv[1]))
    layout = json.load(open(sys.argv[2]))
    gs = float(sys.argv[3])
    out = sys.argv[4]
    rects = layout['rects']
    P, N, FU, FV, PX, PY, RID = gather(dump, layout, gs)
    n = len(P)
    print('texels', n)
    bone = np.array([rects[k]['bone'] for k in range(len(rects))])[RID]
    tag = np.array([rects[k]['tag'] for k in range(len(rects))])[RID]
    cube = np.array([rects[k]['cube'] for k in range(len(rects))])[RID]
    face = np.array([rects[k]['face'] for k in range(len(rects))])[RID]
    x, y, z = P[:, 0], P[:, 1], P[:, 2]
    ax = np.abs(x)
    trunk = np.isin(bone, list(TRUNK))
    is_head = np.isin(bone, ['drogon2', 'jaw'])
    is_dew = tag == 'dewlap'
    is_neck = np.isin(bone, ['Neck', 'Neck3', 'Neck2', 'Neck4'])
    is_tail = np.char.startswith(bone, 'Tail')
    is_leg = np.char.startswith(bone, 'Leg')
    is_wing = np.char.find(bone, 'wing') >= 0

    # ---- relative height in the trunk cross-section (0 belly .. 1 spine) ----
    zb = np.floor((z + 400) / 4).astype(int)
    nb = zb.max() + 2
    top = np.full(nb, -1e9)
    bot = np.full(nb, 1e9)
    tm = trunk & ~is_dew
    np.maximum.at(top, zb[tm & (ax < 10)], y[tm & (ax < 10)])
    np.minimum.at(bot, zb[trunk], y[trunk])
    idx = np.arange(nb)
    good = top > -1e8
    top = np.interp(idx, idx[good], top[good])
    good = bot < 1e8
    bot = np.interp(idx, idx[good], bot[good])
    k = np.ones(5) / 5
    top = np.convolve(np.pad(top, 2, mode='edge'), k, 'valid')
    bot = np.convolve(np.pad(bot, 2, mode='edge'), k, 'valid')
    hrel = np.clip((y - bot[zb]) / np.maximum(8.0, top[zb] - bot[zb]), 0, 1)

    outward = np.sign(x + 1e-6) * N[:, 0]
    dors = np.where(trunk, 0.72 * hrel + 0.28 * (0.5 + 0.5 * N[:, 1]), 0.5 + 0.32 * N[:, 1] + 0.18 * outward)
    dors = np.where(is_leg, dors + 0.22 * np.clip(y / 130.0 - 0.45, -0.5, 0.5), dors)
    dors = np.where(is_wing, 0.52 + 0.42 * N[:, 1], dors)
    dors = np.where(is_dew, 0.1 + 0.25 * hrel, dors)
    warp = fbm(P / 22.0, 3, 5) - 0.5
    dors = np.clip(dors + 0.16 * warp, 0, 1)

    # ---- base colours: deep moss back, olive flanks, aged khaki to pale cream belly ----
    base = ramp([(0.0, (196, 182, 144)), (0.2, (180, 164, 122)), (0.36, (142, 132, 90)), (0.5, (104, 106, 64)),
                 (0.64, (78, 88, 50)), (0.8, (58, 70, 40)), (1.0, (42, 52, 31))], dors)
    # broad mottling: dark green-brown blotches and bronze-warm patches of age
    blot = fbm(P / 26.0 + 3.1, 4, 11)
    dark = smooth(0.55, 0.72, blot) * smooth(0.35, 0.6, dors)
    base = mix(base, base * np.array([0.62, 0.66, 0.6]), dark)
    warm = smooth(0.58, 0.8, fbm(P / 40.0 + 7.7, 3, 23))
    base = mix(base, base * np.array([1.1, 0.98, 0.82]), 0.45 * warm)

    # ---- scales: three Voronoi layers blended by region ----
    size_big = 6.5
    w_big = smooth(0.62, 0.85, dors) * (trunk & ~is_head & ~is_dew) * np.clip(1.0 - (z - 200) / 140.0, 0, 1)
    w_small = np.clip(is_head * 1.0 + is_wing * 0.8 + np.char.startswith(bone, 'cheek') + is_leg * 0.45
                      + is_tail * np.clip((z - 250) / 120.0, 0, 1), 0, 1)
    w_med = np.clip(1.0 - w_big - w_small, 0, 1)
    crease = np.zeros(n)
    cell = np.zeros(n)
    inner = np.zeros(n)
    for w, s, seed, edge in ((w_big, size_big, 101, 0.07), (w_med, 3.1, 202, 0.09), (w_small, 1.7, 303, 0.12)):
        m = w > 0.01
        if not m.any():
            continue
        f1, f2, cid = voronoi(P[m] / s, seed)
        e = 1.0 - smooth(0.0, edge, f2 - f1)
        crease[m] += w[m] * e
        cell[m] += w[m] * cid
        inner[m] += w[m] * np.clip(1.0 - f1 / 0.75, 0, 1)
    belly = smooth(0.32, 0.14, dors) * trunk * ~is_head
    # transverse belly scutes (rows along the body, split down the middle)
    rowz = np.abs(((z + 0.6 * np.sin(x / 7.0)) / 4.6) % 1.0 - 0.5)
    colx = np.abs((x / 7.0) % 1.0 - 0.5)
    scute = np.maximum(smooth(0.43, 0.5, rowz), 0.7 * smooth(0.45, 0.5, colx))
    crease = mix(crease, scute, belly)
    cell = np.where(belly > 0.5, hashf(np.floor((z + 0.6 * np.sin(x / 7.0)) / 4.6), np.floor(x / 7.0), np.full(n, 9)), cell)

    col = base * (0.9 + 0.2 * cell)[:, None]
    # every scale is slightly domed; the big dorsal plates catch the light along a keel; crevices go dark
    col = col * (0.84 + 0.24 * inner * (1 - belly))[:, None]
    plate = w_big * inner
    col = mix(col, col * np.array([1.25, 1.28, 1.15]), 0.5 * plate)
    col = mix(col, col * 0.5, 0.7 * crease)

    # ---- pale spots in a loose row along the side of neck and back (and on the head plates) ----
    f1s, _, cids = voronoi(P / 9.0, 404, 0.7)
    spot_zone = (smooth(0.55, 0.68, dors) * smooth(0.95, 0.8, dors) * trunk) + is_head * smooth(0.45, 0.7, dors)
    spot = (cids < 0.33) * (1.0 - smooth(0.1, 0.17, f1s)) * np.clip(spot_zone, 0, 1)
    col = mix(col, np.array([188, 176, 120.0]) * (0.9 + 0.2 * cids[:, None]), 0.8 * spot)

    # ---- wrinkles: rings around the neck, sagging folds in the throat skin, creases at the joints ----
    wn = fbm(P / 9.0, 3, 55)
    ring = 0.5 + 0.5 * np.sin(2 * math.pi * (z / 5.2 + 0.9 * wn))
    neck_w = (is_neck | is_dew | (bone == 'drogon3') * (z < -140)) * smooth(0.75, 0.25, dors)
    fold = 0.5 + 0.5 * np.sin(2 * math.pi * (z / 7.5 + 1.2 * wn + y / 23.0))
    sag = 0.5 + 0.5 * np.sin(2 * math.pi * (y / 6.0 + 0.8 * fbm(P / 12.0, 2, 66)))
    wr = np.where(is_dew, np.maximum(smooth(0.82, 0.98, fold), 0.7 * smooth(0.85, 0.99, sag)), smooth(0.8, 0.97, ring))
    wr = wr * np.where(is_dew, 1.0, neck_w)
    col = mix(col, col * 0.5, 0.75 * wr)
    col = mix(col, col * 1.12, 0.35 * (1 - wr) * (is_dew | (neck_w > 0.3)) * smooth(0.3, 0.7, ring))
    jointy = np.zeros(n)
    for jb, jp, rad in (('Legleft', (30, 66, -27), 14), ('Legright', (-30, 66, -27), 14), ('Legleft', (28, 49, 35), 10),
                        ('Legright', (-28, 49, 35), 10)):
        d = np.linalg.norm(P - np.array(jp, float), axis=1)
        jointy += (np.char.startswith(bone, jb)) * smooth(rad, 0, d)
    jr = 0.5 + 0.5 * np.sin(2 * math.pi * (y / 3.0 + 0.6 * wn))
    col = mix(col, col * 0.55, 0.7 * np.clip(jointy, 0, 1) * smooth(0.75, 0.97, jr))

    # ---- old scars ----
    rng = np.random.default_rng(1953)
    scars = [((34, 135, -150), (36, 110, -118), 1.6), ((-30, 120, -100), (-27, 95, -60), 1.3), ((-20, 130, -230), (-16, 98, -200), 1.2),
             ((22, 112, 30), (18, 140, 70), 1.1), ((-15, 96, -330), (-14, 104, -312), 0.8), ((14, 100, 140), (12, 121, 175), 1.0),
             ((-33, 150, -170), (-31, 120, -140), 1.4), ((10, 160, -100), (25, 150, -75), 1.0)]
    for a, b, wdt in scars:
        d, t = seg_dist(P, a, b)
        wv = wdt * (0.6 + 0.8 * np.sin(math.pi * t)) * (0.85 + 0.3 * vnoise(P / 3.0, 77))
        core = smooth(wv, wv * 0.3, d)
        rim = smooth(wv * 2.2, wv, d) * (1 - core)
        col = mix(col, col * 0.7, 0.6 * rim)
        col = mix(col, np.array([170, 148, 122.0]) * (0.9 + 0.15 * vnoise(P / 1.5, 78))[:, None], 0.85 * core)
    # an old raking wound across her left shoulder: three long healed gashes (x is down-weighted so the strokes
    # follow the curve of the flank)
    W3 = np.array([0.3, 1.0, 1.0])
    for k, (a, b) in enumerate((((33, 134, -142), (34, 104, -112)), ((33, 136, -133), (34, 108, -104)),
                                ((32, 137, -124), (33, 114, -98)))):
        d, t = seg_dist(P * W3, np.array(a) * W3, np.array(b) * W3)
        wv = (1.5 - 0.25 * k) * (0.5 + 0.8 * np.sin(math.pi * t)) * (0.85 + 0.3 * vnoise(P / 2.5, 79 + k))
        on = (x > 20)
        core = smooth(wv, wv * 0.3, d) * on
        rim = smooth(wv * 2.4, wv, d) * (1 - core) * on
        col = mix(col, col * 0.68, 0.6 * rim)
        col = mix(col, np.array([150, 136, 108.0]) * (0.9 + 0.15 * vnoise(P / 1.5, 82 + k))[:, None], 0.8 * core)

    # ---- fine grime / weathering ----
    grime = vnoise(P * 1.3, 88) * 0.5 + vnoise(P * 2.9, 89) * 0.5
    col *= (0.9 + 0.2 * grime)[:, None]
    # dirt on the feet and lower legs, darker underside of the claws' toes
    dirt = smooth(30, 2, y) * (is_leg | (tag == 'claw'))
    col = mix(col, np.array([70, 60, 46.0]), 0.5 * dirt)

    # ---- head details ----
    head = bone == 'drogon2'
    jaw = bone == 'jaw'
    lip = (head | jaw) * (np.abs(N[:, 1]) < 0.6) * smooth(1.6, 0.4, np.abs(y - 76.5)) * (z < -306)
    col = mix(col, np.array([34, 28, 22.0]), 0.85 * lip)
    for sx in (-1, 1):
        dn = np.linalg.norm((P - np.array([sx * 3.6, 103.0, -350.0])) * np.array([1.0, 0.6, 0.55]), axis=1)
        col = mix(col, np.array([18, 15, 12.0]), (head * (N[:, 1] > 0.3) * smooth(1.6, 0.9, dn)))
        de = np.linalg.norm((P - np.array([sx * 14.0, 92.5, -327.5])) * np.array([0.5, 1.0, 0.8]), axis=1)
        col = mix(col, col * 0.55, 0.6 * head * smooth(7.0, 3.0, de))
    brow = head & np.isin(cube, [8, 9, 10, 11])
    col = np.where(brow[:, None], col * np.array([0.82, 0.84, 0.8]), col)
    # palate and mouth floor (seen when she opens her jaws)
    mouth_in = (head & (N[:, 1] < -0.6) & (z < -300)) | (jaw & (N[:, 1] > 0.6))
    gum_side = np.zeros(n, bool)
    mcol = np.array([96, 40, 38.0]) * (0.75 + 0.35 * vnoise(P / 2.0, 91))[:, None]
    ridges = 0.5 + 0.5 * np.sin(2 * math.pi * z / 3.0)
    mcol = mix(mcol, mcol * 0.7, 0.5 * ridges * head)
    col = np.where((mouth_in | gum_side)[:, None], mcol, col)

    # ---- teeth: crooked, yellowed rows (upper: hanging from the gum line, lower: rising) ----
    upper_t = head & np.isin(cube, [3, 5, 6, 7])
    lower_t = jaw & np.isin(cube, [5, 6])
    teeth = upper_t | lower_t
    if teeth.any():
        tz = z / 2.9 + 0.3 * np.sign(x)
        ti = np.floor(tz)
        tf = tz - ti
        tlen = 0.65 + 0.35 * hashf(ti, np.sign(x), np.full(n, 5))
        ytop = np.where(upper_t, 82.0, 76.0)
        ybot = np.where(upper_t, 72.0, 87.0)
        # fraction along the tooth from gum (0) to tip (1)
        g = np.where(upper_t, (ytop - y) / (ytop - ybot), (y - ytop) / (ybot - ytop))
        half = 0.42 * (1.0 - np.clip(g / np.maximum(tlen, 0.3), 0, 1)) ** 0.8
        inside = (np.abs(tf - 0.5) < half) & (g >= 0) & (g <= tlen)
        ivory = np.array([214, 202, 164.0]) * (0.85 + 0.2 * vnoise(P * 0.8, 93))[:, None]
        ivory = mix(ivory, np.array([150, 120, 80.0]), 0.6 * smooth(0.35, 0.0, g))
        gap = np.array([40, 22, 20.0])
        tcol = np.where(inside[:, None], ivory, np.where((g < 0.15)[:, None], mcol, gap))
        col = np.where(teeth[:, None], tcol, col)

    # ---- eyes ----
    eye = tag == 'eye'
    if eye.any():
        outer = eye & (np.abs(N[:, 0]) > 0.9)
        u = (z + 327.5) / 3.7
        v = (y - 92.5) / 2.35
        r = np.sqrt(u * u + v * v)
        iris = np.array([236, 172, 46.0]) * (0.75 + 0.45 * vnoise(np.c_[np.arctan2(v, u) * 6, r * 3, z * 0], 95))[:, None]
        iris = mix(iris, np.array([120, 60, 14.0]), smooth(0.5, 1.0, r))
        pupil = smooth(0.32, 0.18, np.abs(u) / np.maximum(0.05, 1.0 - v * v) ** 0.5) * (r < 1.0)
        ecol = mix(iris, np.array([8, 6, 4.0]), pupil)
        ecol = mix(ecol, np.array([30, 24, 16.0]), smooth(0.92, 1.08, r))
        ecol = mix(ecol, np.array([255, 245, 210.0]), smooth(0.12, 0.0, np.hypot(u + 0.35, v - 0.35)) * 0.8)
        col = np.where(outer[:, None], ecol, np.where(eye[:, None], np.array([26, 22, 16.0]), col))
    lid = tag == 'eyelid'
    if lid.any():
        v = (y - 92.5) / 2.5
        col = np.where(lid[:, None], mix(col, col * 0.45, smooth(0.25, 0.0, np.abs(v + 0.1))), col)

    # ---- silver cheek spines ----
    silver = tag == 'silver'
    if silver.any():
        t = np.clip((z + 318.0) / 30.0, 0, 1)
        streak = vnoise(np.c_[x * 2.2, y * 2.2, z * 0.25], 97)
        sc = ramp([(0.0, (92, 98, 104)), (0.35, (150, 157, 164)), (0.8, (196, 202, 208)), (1.0, (222, 226, 230))], t)
        sc = sc * (0.86 + 0.22 * streak)[:, None]
        sc = sc * (0.82 + 0.3 * np.clip(N[:, 1] * 0.5 + 0.5, 0, 1))[:, None]
        col = np.where(silver[:, None], sc, col)

    # ---- horn: claws and dorsal spikes ----
    claw = tag == 'claw'
    spike = tag == 'spike'
    hstreak = vnoise(np.c_[x * 1.5, y * 0.4, z * 1.5], 98)
    if claw.any():
        cc = np.array([42, 36, 29.0]) * (0.8 + 0.4 * hstreak)[:, None]
        cc = mix(cc, np.array([104, 92, 72.0]), 0.35 * smooth(0.6, 1.0, hstreak))
        col = np.where(claw[:, None], cc, col)
    if spike.any():
        sp = np.array([56, 52, 38.0]) * (0.8 + 0.4 * hstreak)[:, None]
        rel = np.clip((y - (top[zb] - 4.0)) / 10.0, 0, 1)
        sp = mix(sp, np.array([128, 116, 86.0]), 0.7 * rel)
        col = np.where(spike[:, None], sp, col)

    # ---- write the atlas, bleeding colour into the padding ----
    img = np.zeros((TEX, TEX, 4), np.uint8)
    img[PY, PX, :3] = np.clip(col, 0, 255).astype(np.uint8)
    img[PY, PX, 3] = 255
    filled = img[..., 3] > 0
    for _ in range(3):
        grow = np.zeros_like(img)
        cnt = np.zeros((TEX, TEX), np.int32)
        for dy, dx in ((0, 1), (0, -1), (1, 0), (-1, 0)):
            sh = np.roll(np.roll(img, dy, 0), dx, 1)
            m = (sh[..., 3] > 0) & ~filled
            grow[m] = sh[m]
            cnt[m] += 1
        newm = (cnt > 0) & ~filled
        img[newm, :3] = grow[newm, :3]
        img[newm, 3] = 255
        filled |= newm
    Image.fromarray(img).save(out)
    print('wrote', out)


if __name__ == '__main__':
    main()
