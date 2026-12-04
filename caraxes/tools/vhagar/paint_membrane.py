#!/usr/bin/env python3
"""Paint Vhagar's wing membrane, traced from the concept art: old and weathered, whole by default.

The mod maps the membrane texture as a top-down projection of the wing's rest pose, so the texture is painted as a
map of the spread left wing. Dusty grey-brown skin over the arm and the inner wing, dark olive along the bones, and
between the fingers the leather warms from a deep brown at the knuckle through rust to a muted tan trailing edge
(the show's colours: old, dark and weathered), with radial fibres and veins.

The default wing is whole: no holes and a clean trailing edge. --damaged paints a torn wing instead (for a broken-wing
illness): holes with scarred rims, healed patches, tears and a ragged trailing edge, cut into the alpha (the membrane
renders with alpha cutout).

usage: paint_membrane.py <rest dump.json> <layout.json> <geometry scale> <out.png> [--damaged]
"""
import json
import math
import os
import sys

import numpy as np
from PIL import Image, ImageDraw
from scipy import ndimage

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))

from paint_body import fbm, hashf, mix, ramp, smooth, vnoise

TEX = 2048
BLOCK_TO_BEDROCK = None  # set from the geometry scale


def seg_dist2(p, a, b):
    ab = b - a
    t = np.clip(((p - a) @ ab) / (ab @ ab), 0.0, 1.0)
    q = a + t[:, None] * ab
    return np.linalg.norm(p - q, axis=1), t


def skeleton(dump, layout, to_b):
    """Rest-pose centrelines of the left wing's bones (bedrock x, z), found by matching dumped quads to the layout."""
    tex = layout['tex']
    rects = layout['rects']
    R = np.array([r['rect'] for r in rects], float)
    pts = {}
    for q in dump['quads']:
        if q['t'] != 'body':
            continue
        v = np.array(q['v'])
        k = np.where((abs(R[:, 0] - v[:, 3].min() * tex) < 0.6) & (abs(R[:, 1] - v[:, 4].min() * tex) < 0.6))[0]
        if len(k) and rects[k[0]]['bone'].startswith('leftwing') and rects[k[0]]['cube'] == 0:
            pts.setdefault(rects[k[0]]['bone'], []).append(v[:, :3] * to_b)
    lines = {}
    for bone, arr in pts.items():
        P = np.concatenate(arr)
        P = np.c_[-P[:, 0], P[:, 2]]  # bedrock x (left wing positive), z
        m = P.mean(0)
        ax = np.linalg.svd(P - m)[2][0]
        t = (P - m) @ ax
        lines[bone] = (m + ax * t.min(), m + ax * t.max())
    return lines


def main():
    dump = json.load(open(sys.argv[1]))
    layout = json.load(open(sys.argv[2]))
    gs = float(sys.argv[3])
    out = sys.argv[4]
    damaged = '--damaged' in sys.argv[5:]
    quads = [q for q in dump['quads'] if q['t'] == 'membrane']
    V = np.array([[v[:5] for v in q['v']] for q in quads], float)
    P = V.reshape(-1, 5)
    right = P[:, 0] > 0
    # exact planar mapping (same for both wings): u = a*|x| + b, v = c*z + d (model blocks)
    A = np.c_[np.abs(P[:, 0]), np.ones(len(P))]
    a, b = np.linalg.lstsq(A, P[:, 3], rcond=None)[0]
    c, d = np.linalg.lstsq(np.c_[P[:, 2], np.ones(len(P))], P[:, 4], rcond=None)[0]
    to_b = 16.0 / 2.0 / gs

    # coverage of the membrane mesh in texture space
    cov = Image.new('L', (TEX, TEX), 0)
    dr = ImageDraw.Draw(cov)
    for q in V[V[:, 0, 0] > 0]:
        dr.polygon([(float(u * TEX), float(v * TEX)) for u, v in q[:, 3:5]], fill=255)
    cov = np.asarray(cov) > 0

    vv, uu = np.mgrid[0:TEX, 0:TEX]
    X = ((uu + 0.5) / TEX - b) / a * to_b
    Z = ((vv + 0.5) / TEX - d) / c * to_b
    m = cov | ndimage.binary_dilation(cov, iterations=4)
    px = X[m]
    pz = Z[m]
    p2 = np.c_[px, pz]
    p3 = np.c_[px, np.zeros(len(px)), pz]
    n = len(px)

    lines = skeleton(dump, layout, to_b)
    a2, e2 = lines['leftwing2']
    SHOULDER, ELBOW = (a2, e2) if a2[0] < e2[0] else (e2, a2)
    a9, e9 = lines['leftwing9']
    WRIST, KNUCKLE = (a9, e9) if a9[0] < e9[0] else (e9, a9)
    T = []
    roots = []
    for name in ('leftwing13', 'leftwing5', 'leftwing1', 'leftwing10'):
        a_, e_ = lines[name]
        far = np.linalg.norm(a_ - KNUCKLE) > np.linalg.norm(e_ - KNUCKLE)
        T.append(a_ if far else e_)
        roots.append(e_ if far else a_)
    KNUCKLE = np.mean(roots, axis=0)
    FINGERS = []
    for t_ in T:
        r_ = t_ - KNUCKLE
        FINGERS.append((math.degrees(math.atan2(-r_[1], r_[0])), float(np.linalg.norm(r_))))
    HIP = np.array([SHOULDER[0], SHOULDER[1] + 100.0])
    print('skeleton', 'shoulder', SHOULDER.round(), 'elbow', ELBOW.round(), 'wrist', WRIST.round(), 'knuckle', KNUCKLE.round(),
          'fingers', [(round(y, 1), round(l)) for y, l in FINGERS])
    arm = [(SHOULDER, ELBOW), (ELBOW, WRIST), (WRIST, KNUCKLE)]
    dbone = np.full(n, 1e9)
    for s0, s1 in arm + [(KNUCKLE, t) for t in T]:
        dd, _ = seg_dist2(p2, s0, s1)
        dbone = np.minimum(dbone, dd)

    # which panel: angle around the knuckle between consecutive fingers; inner wing behind the last finger
    rel = p2 - KNUCKLE
    ang = np.degrees(np.arctan2(-rel[:, 1], rel[:, 0]))  # = finger yaw convention
    yaws = [f[0] for f in FINGERS]
    radial = np.linalg.norm(rel, axis=1)
    inner = (ang < yaws[3]) | (ang > 90.0)
    # fraction from knuckle to the trailing edge (approx by finger length)
    flen = np.interp(ang, yaws[::-1], [f[1] for f in FINGERS][::-1])
    span = np.clip(radial / flen, 0, 1.2)

    # distance to the trailing edge (mesh boundary, excluding the arm, the leading finger and the body side)
    edge = cov & ~ndimage.binary_erosion(cov, iterations=1)
    E = np.c_[X[edge], Z[edge]]
    keep = np.ones(len(E), bool)
    for s0, s1 in arm + [(KNUCKLE, T[0]), (SHOULDER, HIP)]:
        dd, _ = seg_dist2(E, s0, s1)
        keep &= dd > 7.0
    trail = np.zeros((TEX, TEX), bool)
    ey, ex = np.nonzero(edge)
    trail[ey[keep], ex[keep]] = True
    dist_px = ndimage.distance_transform_edt(~trail)
    px_per_unit = a * TEX / to_b
    dtrail = dist_px[m] / px_per_unit
    # signed: outside the mesh counts negative
    dtrail = np.where(cov[m], dtrail, -dtrail)

    # ---- colour ----
    warp = fbm(p3 / 30.0, 3, 501) - 0.5
    khaki = ramp([(0.0, (82, 74, 56)), (0.35, (100, 90, 68)), (0.7, (118, 104, 80)), (1.0, (130, 114, 88))],
                 np.clip(dbone / 40.0 + 0.3 * warp, 0, 1))
    hot = ramp([(0.0, (50, 32, 26)), (0.18, (68, 40, 30)), (0.45, (98, 62, 42)), (0.72, (122, 86, 60)),
                (0.9, (138, 106, 78)), (1.0, (146, 118, 90))], np.clip(span + 0.12 * warp, 0, 1))
    # between the fingers the membrane glows warm; the leading panel and the inner wing stay khaki
    warmth = np.where(inner, 0.1, np.where(ang > yaws[1], 0.35, 0.85))
    warmth = warmth * smooth(4.0, 22.0, dbone)
    col = mix(khaki, hot, np.clip(warmth + 0.15 * warp, 0, 1))
    # green along the bones
    col = mix(col, np.array([52, 52, 38.0]), 0.8 * smooth(5.5, 1.5, dbone))
    # the finger panels darken to a deep red along the bones and toward the knuckle (concept art)
    col = mix(col, np.array([56, 36, 28.0]), 0.45 * np.where(inner | (ang > yaws[1]), 0.0, 1.0)
              * smooth(16.0, 5.0, dbone) * smooth(0.9, 0.3, span))
    # radial fibres from the knuckle (and from the arm in the inner wing) + mottling
    fore = (KNUCKLE - ELBOW) / np.linalg.norm(KNUCKLE - ELBOW)
    along = (p2 - ELBOW) @ fore
    across = (p2 - ELBOW) @ np.array([-fore[1], fore[0]])
    fib_ang = np.where(inner, along * 0.45, np.radians(ang) * 160.0)
    fib_len = np.where(inner, across * 0.05, radial * 0.05)
    fib = vnoise(np.c_[fib_ang + 3.0 * warp, fib_len, np.zeros(n)], 502)
    fib = 0.6 * fib + 0.4 * vnoise(np.c_[fib_ang * 2.7 + 2.0 * warp, fib_len * 1.5, np.ones(n) * 5], 508)
    col *= (0.86 + 0.24 * fib)[:, None]
    blot = fbm(p3 / 14.0, 4, 503)
    col = mix(col, col * np.array([0.72, 0.66, 0.62]), 0.5 * smooth(0.55, 0.75, blot))
    # veins: dark branching lines (zero-crossings of warped noise), stronger near the bones
    vn = fbm(p3 / 26.0 + 9.0, 4, 504) - 0.5
    vein = smooth(0.008, 0.0, np.abs(vn)) * smooth(45.0, 8.0, dbone)
    col = mix(col, col * np.array([0.7, 0.58, 0.55]), 0.35 * vein)
    # pale flecks
    fl = vnoise(np.c_[px * 0.35, pz * 0.9, np.zeros(n)], 505)
    col = mix(col, np.array([150, 136, 110.0]), 0.4 * smooth(0.95, 0.98, fl))
    # pale rim along the trailing edge
    rim = smooth(4.5, 1.0, dtrail) * (dtrail > -1)
    col = mix(col, np.array([142, 124, 96.0]) * (0.9 + 0.2 * fib[:, None]), 0.5 * rim)

    alpha = np.ones(n)
    if damaged:
        wing = dict(n=n, px=px, pz=pz, p2=p2, fib=fib, dtrail=dtrail, cov=cov, uv=(a, b, c, d), to_b=to_b, yaws=yaws,
                    tips=T, fingers=FINGERS, knuckle=KNUCKLE, elbow=ELBOW, hip=HIP)
        col, alpha = damage(col, alpha, wing)
    else:
        print('whole wing')

    img = np.zeros((TEX, TEX, 4), np.uint8)
    rgb = np.clip(col, 0, 255).astype(np.uint8)
    img[m, :3] = rgb
    img[m, 3] = (alpha * 255).astype(np.uint8)
    # everything outside: membrane colour, transparent
    img[~m, :3] = np.array([110, 90, 68], np.uint8)
    Image.fromarray(img).save(out)
    print('wrote', out, 'coverage px', int(cov.sum()))


def damage(col, alpha, wing):
    """A torn wing: ragged trailing edge, open holes with scarred rims, healed patches and tears."""
    n, px, pz, p2, fib, dtrail, cov = (wing[k] for k in ('n', 'px', 'pz', 'p2', 'fib', 'dtrail', 'cov'))
    (a, b, c, d), to_b, yaws, T = wing['uv'], wing['to_b'], wing['yaws'], wing['tips']
    FINGERS, KNUCKLE, ELBOW, HIP = wing['fingers'], wing['knuckle'], wing['elbow'], wing['hip']
    # ragged trailing edge
    rag = vnoise(np.c_[px * 0.6, pz * 0.6, np.zeros(n)], 506) * 0.65 + vnoise(np.c_[px * 2.1, pz * 2.1, np.zeros(n)], 507) * 0.35
    alpha = np.where(dtrail < rag * 3.2, 0.0, alpha)

    # holes (some open, some healed over with dark scar tissue), placed by panel: (between finger i and i+1 at
    # fraction f of the angle, fraction s of the way out, radius); panel 3 is the inner wing, measured from the elbow
    def panel_point(i, f, sp):
        if i < 3:
            y = math.radians(yaws[i] + (yaws[i + 1] - yaws[i]) * f)
            ln = FINGERS[i][1] + (FINGERS[i + 1][1] - FINGERS[i][1]) * f
            return KNUCKLE + sp * ln * np.array([math.cos(y), -math.sin(y)])
        # inner wing: between the forearm and the last finger, f along the forearm (0 = elbow), s toward the trailing edge
        root = ELBOW + (KNUCKLE - ELBOW) * f
        far = HIP + (T[3] - HIP) * f
        return root + (far - root) * sp

    holes = [(0, 0.35, 0.55, 6), (0, 0.7, 0.8, 4), (1, 0.3, 0.45, 8), (1, 0.75, 0.62, 5), (1, 0.5, 0.82, 3.5),
             (2, 0.4, 0.5, 6), (2, 0.65, 0.75, 9), (2, 0.2, 0.3, 4), (3, 0.3, 0.35, 7), (3, 0.62, 0.55, 5),
             (3, 0.15, 0.7, 4), (3, 0.85, 0.3, 5), (0, 0.15, 0.3, 3), (2, 0.85, 0.35, 4.5), (3, 0.45, 0.8, 3.5)]
    nhole = 0
    for k, (i, f, sp, r) in enumerate(holes):
        hx, hz = panel_point(i, f, sp)
        dh = np.hypot(px - hx, pz - hz)
        wob = r * (0.65 + 0.7 * vnoise(np.c_[px * 0.22, pz * 0.22, np.full(n, k * 7.0)], 510 + k))
        healed = k % 4 == 3
        scar = smooth(wob + 3.5, wob, dh)
        col = mix(col, col * np.array([0.5, 0.33, 0.28]), 0.8 * scar)
        if healed:
            patch = smooth(wob, wob * 0.55, dh)
            col = mix(col, np.array([68, 46, 36.0]) * (0.8 + 0.4 * fib[:, None]), 0.85 * patch)
        else:
            alpha = np.where(dh < wob, 0.0, alpha)
            nhole += 1
    # tears running in from the trailing edge toward the knuckle (or toward the forearm on the inner wing)
    def inside(pt):
        u = (a * abs(pt[0]) / to_b + b) * TEX
        v = (c * pt[1] / to_b + d) * TEX
        iu, iv = int(u), int(v)
        return 0 <= iu < TEX and 0 <= iv < TEX and cov[iv, iu]

    tears = [(0, 0.55, 20), (1, 0.4, 28), (2, 0.6, 24), (2, 0.25, 12), (3, 0.5, 22), (3, 0.8, 14)]
    for k, (i, f, length) in enumerate(tears):
        if i < 3:
            start = T[i] + (T[i + 1] - T[i]) * f
            target = KNUCKLE
        else:
            start = HIP + (T[3] - HIP) * f
            target = ELBOW + (KNUCKLE - ELBOW) * f
        dirn = (target - start) / np.linalg.norm(target - start)
        step = 0
        while not inside(start + dirn * step) and step < 200:
            step += 1
        if step >= 200:
            continue
        s0 = start + dirn * (step - 3)
        # a slightly bent tear: two segments
        bend = np.array([-dirn[1], dirn[0]]) * (0.25 if k % 2 else -0.25)
        mid = s0 + dirn * (length * 0.55 + 3)
        end = mid + (dirn + bend) / np.linalg.norm(dirn + bend) * length * 0.45
        for q0, q1, w0, w1 in ((s0, mid, 2.2, 1.0), (mid, end, 1.0, 0.15)):
            ds, ts = seg_dist2(p2, q0, q1)
            wid = w0 + (w1 - w0) * ts
            alpha = np.where(ds < wid, 0.0, alpha)
            col = mix(col, col * np.array([0.62, 0.5, 0.45]), 0.65 * smooth(wid + 2.5, wid, ds))
    print('holes', nhole, 'tears', len(tears))
    return col, alpha


if __name__ == '__main__':
    main()
