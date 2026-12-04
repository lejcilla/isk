#!/usr/bin/env python3
"""Paint Vhagar's body texture (an original design in the show's colours) from the model's own rest pose.

Every texel of the per-face UV atlas is mapped back to its 3D rest position with a PoseDump of the real renderer, so
all patterns are painted in 3D and run continuously across cube faces: osteoderm plates along the back, pebbly scales
on the flanks, transverse scutes on the belly, deep wrinkles in the loose throat skin, old scars, the teeth, the
eyes, horn claws and the ivory cheek spines. The face gets bony ridges, nodules, nostrils, deep eye sockets, labial
scales, skin folds and scars.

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

    # ---- base colours (the show's Vhagar): near-black grey-olive along the spine, dark olive-bronze flanks, a
    # dusty khaki-taupe underside; nothing bright, nothing saturated ----
    base = ramp([(0.0, (136, 130, 110)), (0.18, (124, 118, 96)), (0.33, (104, 102, 78)), (0.48, (84, 86, 62)),
                 (0.62, (68, 74, 53)), (0.78, (54, 61, 45)), (1.0, (42, 48, 38))], dors)
    # broad mottling: dark brown-olive blotches, faint moss-green patches and bronze patches of age
    blot = fbm(P / 26.0 + 3.1, 4, 11)
    dark = smooth(0.55, 0.72, blot) * smooth(0.35, 0.6, dors)
    base = mix(base, base * np.array([0.7, 0.68, 0.64]), dark)
    moss = smooth(0.6, 0.78, fbm(P / 18.0 + 1.9, 3, 31)) * smooth(0.4, 0.7, dors)
    base = mix(base, base * np.array([0.92, 1.08, 0.86]), 0.5 * moss)
    warm = smooth(0.58, 0.8, fbm(P / 40.0 + 7.7, 3, 23))
    base = mix(base, base * np.array([1.14, 1.0, 0.8]), 0.5 * warm)

    # ---- scales: three Voronoi layers blended by region ----
    size_big = 6.5
    w_big = smooth(0.62, 0.85, dors) * (trunk & ~is_head & ~is_dew) * np.clip(1.0 - (z - 200) / 140.0, 0, 1)
    w_small = np.clip(is_head * 0.6 + is_wing * 0.8 + np.char.startswith(bone, 'cheek') + is_leg * 0.45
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

    # the scales stay quiet (colour first): a little variation per scale, faint crevices; only the big osteoderm
    # plates along the back read clearly
    col = base * (0.94 + 0.12 * cell)[:, None]
    col = col * (0.9 + 0.14 * inner * (1 - belly))[:, None]
    plate = w_big * inner
    col = mix(col, col * np.array([1.2, 1.2, 1.1]), 0.45 * plate)
    col = mix(col, col * 0.6, (0.25 + 0.35 * w_big + 0.15 * belly) * crease)

    # ---- pale spots in a loose row along the side of neck and back (and on the head plates) ----
    f1s, _, cids = voronoi(P / 9.0, 404, 0.7)
    spot_zone = (smooth(0.55, 0.68, dors) * smooth(0.95, 0.8, dors) * trunk) + is_head * smooth(0.45, 0.7, dors)
    spot = (cids < 0.33) * (1.0 - smooth(0.1, 0.17, f1s)) * np.clip(spot_zone, 0, 1)
    col = mix(col, np.array([118, 108, 82.0]) * (0.9 + 0.2 * cids[:, None]), 0.35 * spot)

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
        col = mix(col, np.array([140, 128, 108.0]) * (0.9 + 0.15 * vnoise(P / 1.5, 78))[:, None], 0.8 * core)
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
        col = mix(col, np.array([132, 120, 98.0]) * (0.9 + 0.15 * vnoise(P / 1.5, 82 + k))[:, None], 0.8 * core)

    # ---- fine grime / weathering ----
    grime = vnoise(P * 1.3, 88) * 0.5 + vnoise(P * 2.9, 89) * 0.5
    col *= (0.9 + 0.2 * grime)[:, None]
    # dirt on the feet and lower legs, darker underside of the claws' toes
    dirt = smooth(30, 2, y) * (is_leg | (tag == 'claw'))
    col = mix(col, np.array([70, 60, 46.0]), 0.5 * dirt)

    # ---- face: a craggy, heavily lined old head (the show's Vhagar as the reference, not a copy) ----
    head = bone == 'drogon2'
    jaw = bone == 'jaw'
    F = head | jaw | (bone == 'Neck4')
    fi = np.nonzero(F)[0]
    fp = P[fi]
    fn = N[fi]
    fh = head[fi]
    fj = jaw[fi]
    fc = cube[fi]
    fx, fy, fz = fp[:, 0], fp[:, 1], fp[:, 2]
    dl = fy - 76.5                     # height above the lip line
    side = np.abs(fn[:, 0]) > 0.3
    fcol = col[fi]

    # a darker mask over the top of the head and the snout; warm bronze over the cheeks
    mask = smooth(10.0, 24.0, dl) * (fz < -296)
    fcol = mix(fcol, fcol * np.array([0.88, 0.88, 0.86]), 0.5 * mask)
    cheek = (fh | fj) * smooth(0.3, 0.8, np.abs(fn[:, 0])) * smooth(1.0, 8.0, dl) * smooth(24.0, 14.0, dl)
    fcol = mix(fcol, fcol * np.array([1.14, 1.0, 0.8]), 0.35 * cheek)

    # cracked-leather lines all over the face
    rn = np.abs(fbm(fp / 3.5 * np.array([1.0, 1.6, 0.6]), 3, 570) - 0.5)
    fcol = mix(fcol, fcol * 0.6, 0.5 * (fh | fj) * smooth(0.035, 0.0, rn))

    # two bony ridges along the top of the snout, from the nostrils back to the brows, with a groove beside each
    topf = fh & (fn[:, 1] > 0.4) & (fz < -312)
    for sx in (-1, 1):
        dr = np.abs(fx - sx * (4.2 + 0.06 * (fz + 355.0)))
        ridge = topf * smooth(1.5, 0.4, dr)
        groove = topf * smooth(3.2, 1.8, dr) * (1.0 - smooth(1.5, 0.4, dr))
        fcol = mix(fcol, fcol * np.array([1.3, 1.28, 1.18]), 0.55 * ridge)
        fcol = mix(fcol, fcol * 0.6, 0.55 * groove)

    # bony nodules (osteoderm knobs) over the skull, the brows, the horn plates and the jaw plates
    kz = fh * smooth(0.35, 0.7, fn[:, 1]) * (fz < -300) + fh * np.isin(fc, [8, 9, 10, 11]) + fj * np.isin(fc, [7, 8])
    kz = np.clip(kz, 0, 1) * (tag[fi] == 'skin')
    km = kz > 0.01
    if km.any():
        f1n, _, cidn = voronoi(fp[km] / 2.3, 515, 0.8)
        knob = np.zeros(len(fi))
        rim = np.zeros(len(fi))
        knob[km] = (cidn < 0.55) * smooth(0.6, 0.2, f1n)
        rim[km] = (cidn < 0.55) * smooth(0.45, 0.62, f1n) * smooth(0.85, 0.66, f1n)
        fcol = mix(fcol, fcol * 0.6, 0.7 * kz * rim)
        fcol = mix(fcol, mix(fcol * 1.3, np.array([140, 130, 104.0]), 0.25), 0.6 * kz * knob)

    # nostrils: slanted slits on top of the snout tip, dark inside, with a raised rim
    ca, sa = math.cos(math.radians(25.0)), math.sin(math.radians(25.0))
    for sx in (-1, 1):
        r = fp - np.array([sx * 3.4, 102.6, -351.5])
        u = r[:, 0] * ca - sx * r[:, 2] * sa
        w = sx * r[:, 0] * sa + r[:, 2] * ca
        dn = np.sqrt((u / 1.15) ** 2 + (w / 2.4) ** 2 + (r[:, 1] / 1.5) ** 2)
        on = fh & (fn[:, 1] > 0.3)
        inner_n = on * smooth(1.0, 0.72, dn)
        rim_n = on * smooth(1.8, 1.15, dn) * (1.0 - inner_n)
        fcol = mix(fcol, fcol * 1.35, 0.7 * rim_n)
        fcol = mix(fcol, np.array([14, 11, 9.0]), 0.95 * inner_n)

    # deep eye sockets under heavy brows, with folds of skin ringing the eye and creases running back from it
    for sx in (-1, 1):
        rel = fp - np.array([sx * 14.0, 92.5, -327.5])
        de = np.sqrt((rel[:, 0] * 0.5) ** 2 + rel[:, 1] ** 2 + (rel[:, 2] * 0.75) ** 2)
        socket = fh * smooth(8.5, 3.2, de)
        fcol = mix(fcol, fcol * 0.5, 0.65 * socket)
        ang = np.arctan2(rel[:, 1], rel[:, 2])
        rays = 0.5 + 0.5 * np.sin(ang * 11.0 + 2.5 * fbm(fp / 4.0, 2, 520 + sx))
        rings = 0.5 + 0.5 * np.sin(de * 1.7 + 1.5 * fbm(fp / 5.0, 2, 523))
        zone = (fh | fj) * smooth(3.8, 6.0, de) * smooth(16.0, 8.0, de)
        lines = np.maximum(smooth(0.8, 0.97, rays) * smooth(-2.0, 4.0, rel[:, 2]), smooth(0.86, 0.98, rings))
        fcol = mix(fcol, fcol * 0.55, 0.6 * zone * lines)
    brow = fh & np.isin(fc, [8, 11])
    fcol = np.where((brow & (fn[:, 1] < -0.3))[:, None], fcol * 0.4, fcol)
    fcol = mix(fcol, fcol * np.array([1.25, 1.22, 1.12]), 0.5 * (brow & (fn[:, 1] > 0.3)))
    # the horn plates behind the eyes: dark horn, worn paler along the top
    horn = fh & np.isin(fc, [9, 10])
    hr = np.clip((fy - 86.0) / 28.0, 0, 1)
    hc = mix(fcol * 0.8, np.array([118, 108, 84.0]) * (0.85 + 0.3 * vnoise(fp * 0.7, 530))[:, None], 0.45 * smooth(0.55, 1.0, hr))
    fcol = np.where(horn[:, None], hc, fcol)

    # lips: a row of labial scales along each jaw, then the dark lip line between them
    lipf = (fh | fj) & (np.abs(fn[:, 1]) < 0.6) & (fz < -304)
    upper = lipf & fh & (dl > 0) & (dl < 4.2)
    lower = lipf & fj & (dl < 0) & (dl > -4.6)
    zc = (fz + 0.4 * np.sign(fx)) / 2.6
    seam = smooth(0.4, 0.5, np.abs(zc % 1.0 - 0.5))
    lab = np.array([108, 98, 78.0]) * (0.88 + 0.2 * hashf(np.floor(zc), np.sign(fx), np.full(len(fi), 7)))[:, None]
    lab = mix(lab, fcol, 0.35)
    fcol = np.where((upper | lower)[:, None], mix(lab, fcol * 0.45, seam), fcol)
    fcol = np.where(((upper & (dl > 3.6)) | (lower & (dl < -4.0)))[:, None], fcol * 0.6, fcol)
    lip = (fh | fj) * (np.abs(fn[:, 1]) < 0.6) * smooth(1.0, 0.3, np.abs(dl)) * (fz < -304)
    fcol = mix(fcol, np.array([26, 20, 16.0]), 0.9 * lip)

    # folds of loose skin fanning back from the corner of the mouth
    for sx in (-1, 1):
        rc = fp - np.array([sx * 14.0, 76.5, -306.0])
        dc = np.sqrt(rc[:, 1] ** 2 + rc[:, 2] ** 2)
        fold = 0.5 + 0.5 * np.sin(dc * 1.3 + 1.2 * fbm(fp / 5.0, 2, 540))
        zone = (sx * fn[:, 0] > 0.3) * smooth(3.0, 6.0, dc) * smooth(18.0, 9.0, dc) * smooth(-4.0, 2.0, rc[:, 2])
        fcol = mix(fcol, fcol * 0.5, 0.75 * zone * smooth(0.8, 0.96, fold))

    # pleated skin under the jaw and down the throat pouch
    under = fj & ((fn[:, 1] < -0.4) | (fc == 3))
    pleat = 0.5 + 0.5 * np.sin(fz / 2.4 + 0.7 * np.sin(fx / 3.0) + 1.3 * fbm(fp / 6.0, 2, 550))
    fcol = mix(fcol, fcol * 0.55, 0.6 * under * smooth(0.78, 0.95, pleat))
    fcol = mix(fcol, fcol * 1.1, 0.3 * under * smooth(0.4, 0.1, pleat))

    # faint dark bands running back from behind the eyes down the side of the head
    bz = ((fh & ((fc == 1) | (np.isin(fc, [4, 12]) & (fz > -330)))) | (bone[fi] == 'Neck4')) & side
    sv = (fy - 0.32 * (fz + 330.0)) / 4.5 + 0.8 * fbm(fp / 10.0, 2, 560)
    band = smooth(0.75, 0.92, 0.5 + 0.5 * np.sin(sv * math.pi)) * smooth(0.42, 0.65, fbm(fp / 7.0, 2, 561))
    fcol = mix(fcol, fcol * 0.65, 0.5 * bz * band)

    # old battle scars across the face
    for a, b, wdt in (((7.0, 102.6, -348.0), (-3.0, 102.6, -326.0), 0.9), ((-6.8, 100.0, -344.0), (-7.4, 86.0, -333.0), 0.7),
                      ((15.5, 104.0, -324.0), (16.6, 92.0, -312.0), 0.8), ((-14.6, 71.0, -346.0), (-15.2, 82.0, -330.0), 0.7)):
        d, t = seg_dist(fp, a, b)
        wv = wdt * (0.6 + 0.8 * np.sin(math.pi * t)) * (0.85 + 0.3 * vnoise(fp / 3.0, 580))
        core = smooth(wv, wv * 0.3, d) * (fh | fj)
        srim = smooth(wv * 2.2, wv, d) * (1.0 - core) * (fh | fj)
        fcol = mix(fcol, fcol * 0.65, 0.6 * srim)
        fcol = mix(fcol, np.array([138, 126, 106.0]), 0.75 * core)
    col[fi] = fcol
    # palate and mouth floor (seen when she opens her jaws)
    # (the angled side cubes of the snout show a sliver of their underside: that stays a dark gum line)
    sliver = (head & np.isin(cube, [4, 12]) & (N[:, 1] < -0.6)) | (jaw & np.isin(cube, [4, 9]) & (N[:, 1] > 0.6))
    col = np.where(sliver[:, None], np.array([30, 24, 19.0]), col)
    mouth_in = (head & np.isin(cube, [0, 2]) & (N[:, 1] < -0.6) & (z < -300)) | (jaw & np.isin(cube, [0, 1]) & (N[:, 1] > 0.6))
    gum_side = np.zeros(n, bool)
    mcol = np.array([80, 40, 36.0]) * (0.75 + 0.35 * vnoise(P / 2.0, 91))[:, None]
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
        iris = np.array([222, 180, 52.0]) * (0.75 + 0.45 * vnoise(np.c_[np.arctan2(v, u) * 6, r * 3, z * 0], 95))[:, None]
        iris = mix(iris, np.array([96, 82, 20.0]), smooth(0.45, 1.0, r))
        pupil = smooth(0.32, 0.18, np.abs(u) / np.maximum(0.05, 1.0 - v * v) ** 0.5) * (r < 1.0)
        ecol = mix(iris, np.array([8, 6, 4.0]), pupil)
        ecol = mix(ecol, np.array([30, 24, 16.0]), smooth(0.92, 1.08, r))
        ecol = mix(ecol, np.array([255, 245, 210.0]), smooth(0.12, 0.0, np.hypot(u + 0.35, v - 0.35)) * 0.8)
        col = np.where(outer[:, None], ecol, np.where(eye[:, None], np.array([26, 22, 16.0]), col))
    lid = tag == 'eyelid'
    if lid.any():
        v = (y - 92.5) / 2.5
        col = np.where(lid[:, None], mix(col, col * 0.45, smooth(0.25, 0.0, np.abs(v + 0.1))), col)

    # ---- ivory cheek spines (the tag keeps its old name) ----
    silver = tag == 'silver'
    if silver.any():
        t = np.clip((z + 318.0) / 30.0, 0, 1)
        streak = vnoise(np.c_[x * 2.2, y * 2.2, z * 0.25], 97)
        sc = ramp([(0.0, (70, 62, 48)), (0.35, (138, 126, 100)), (0.8, (190, 180, 150)), (1.0, (210, 202, 176))], t)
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
        sp = np.array([46, 42, 33.0]) * (0.8 + 0.4 * hstreak)[:, None]
        rel = np.clip((y - (top[zb] - 4.0)) / 10.0, 0, 1)
        sp = mix(sp, np.array([150, 138, 108.0]), 0.7 * rel)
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
