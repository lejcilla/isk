#!/usr/bin/env python3
"""Rasterise a PoseDump JSON with the dragon's textures (software renderer, no GPU).

usage: render.py <dump.json> <body.png> <membrane.png> <out.png> [yaw pitch dist tx ty tz] [WxH] [bg]
                 [<body_glow.png> [<membrane_glow.png>]]

bg: sky (default), grey or night (the scene lit at a sixth, so what glows stands out). The glow textures are added
on top, full-bright, as the game's emissive pass does ('-' for none).
"""
import json
import math
import sys

import numpy as np
from PIL import Image


def load_tex(p):
    im = Image.open(p).convert('RGBA')
    return np.asarray(im).astype(np.float32) / 255.0


def main():
    a = sys.argv[1:]
    dump = json.load(open(a[0]))
    tex = {'body': load_tex(a[1]), 'membrane': load_tex(a[2])}
    out = a[3]
    yaw, pitch, dist, tx, ty, tz = (float(v) for v in (a[4:10] if len(a) >= 10 else (210, 20, 60, 0, 4, 0)))
    W, H = (int(v) for v in (a[10].split('x') if len(a) >= 11 else (1200, 800)))
    bg = a[11] if len(a) >= 12 else 'sky'
    glow = {}
    for k, i in (('body', 12), ('membrane', 13)):
        if len(a) > i and a[i] != '-':
            glow[k] = load_tex(a[i])
    dim = 1.0 / 6.0 if bg == 'night' else 1.0
    quads = dump['quads']
    V = np.array([[v[:3] for v in q['v']] for q in quads], dtype=np.float64)  # n,4,3
    UV = np.array([[v[3:5] for v in q['v']] for q in quads], dtype=np.float64)
    SH = np.array([[v[5] for v in q['v']] for q in quads], dtype=np.float64)
    T = [q['t'] for q in quads]
    # camera
    cy, sy = math.cos(math.radians(yaw)), math.sin(math.radians(yaw))
    cp, sp = math.cos(math.radians(pitch)), math.sin(math.radians(pitch))
    fwd = np.array([-sy * cp, -sp, -cy * cp])
    eye = np.array([tx, ty, tz]) - fwd * dist
    right = np.cross(fwd, [0, 1, 0]); right /= np.linalg.norm(right)
    up = np.cross(right, fwd)
    rel = V - eye
    cx_ = rel @ right; cy_ = rel @ up; cz_ = rel @ fwd
    f = 1.0 / math.tan(math.radians(35) / 2)
    sx = W / 2 + cx_ / np.maximum(cz_, 0.05) * f * H / 2
    syy = H / 2 - cy_ / np.maximum(cz_, 0.05) * f * H / 2
    img = np.zeros((H, W, 3), np.float32)
    if bg == 'sky':
        grad = np.linspace(0, 1, H)[:, None]
        img[:] = (np.array([0.55, 0.70, 0.88]) * (1 - grad) + np.array([0.85, 0.88, 0.90]) * grad)[:, None, :][:, 0, None, :]
    elif bg == 'night':
        img[:] = np.array([0.04, 0.05, 0.09])
    else:
        img[:] = np.array([0.35, 0.36, 0.38])
    zb = np.full((H, W), np.inf, np.float32)
    light = np.array([0.35, 0.85, 0.4]); light /= np.linalg.norm(light)
    for qi in range(len(quads)):
        if np.any(cz_[qi] < 0.1):
            continue
        t = tex[T[qi]]
        th, tw = t.shape[:2]
        n = np.cross(V[qi, 2] - V[qi, 0], V[qi, 3] - V[qi, 1])
        nl = np.linalg.norm(n)
        if nl < 1e-12:
            continue
        n /= nl
        view = eye - V[qi].mean(0)
        if T[qi] == 'membrane':
            # membranes are emitted twice (top/bottom); keep the face that looks at the camera
            if np.dot(n, view) < 0:
                continue
            shade = 0.55 + 0.45 * abs(np.dot(n, light))
        else:
            if np.dot(n, view) < 0:
                n = -n
            shade = 0.45 + 0.55 * max(0.0, np.dot(n, light))
        shade *= SH[qi, 0]
        for tri in ((0, 1, 2), (0, 2, 3)):
            px = sx[qi, list(tri)]; py = syy[qi, list(tri)]; pz = cz_[qi, list(tri)]
            x0, x1 = int(max(0, math.floor(px.min()))), int(min(W - 1, math.ceil(px.max())))
            y0, y1 = int(max(0, math.floor(py.min()))), int(min(H - 1, math.ceil(py.max())))
            if x1 < x0 or y1 < y0:
                continue
            den = (py[1] - py[2]) * (px[0] - px[2]) + (px[2] - px[1]) * (py[0] - py[2])
            if abs(den) < 1e-9:
                continue
            gx, gy = np.meshgrid(np.arange(x0, x1 + 1) + 0.5, np.arange(y0, y1 + 1) + 0.5)
            w0 = ((py[1] - py[2]) * (gx - px[2]) + (px[2] - px[1]) * (gy - py[2])) / den
            w1 = ((py[2] - py[0]) * (gx - px[2]) + (px[0] - px[2]) * (gy - py[2])) / den
            w2 = 1 - w0 - w1
            m = (w0 >= -1e-4) & (w1 >= -1e-4) & (w2 >= -1e-4)
            if not m.any():
                continue
            iz = w0 / pz[0] + w1 / pz[1] + w2 / pz[2]
            z = 1 / iz
            uvt = UV[qi, list(tri)]
            u = (w0 * uvt[0, 0] / pz[0] + w1 * uvt[1, 0] / pz[1] + w2 * uvt[2, 0] / pz[2]) * z
            v = (w0 * uvt[0, 1] / pz[0] + w1 * uvt[1, 1] / pz[1] + w2 * uvt[2, 1] / pz[2]) * z
            ui = np.clip((u * tw).astype(int), 0, tw - 1)
            vi = np.clip((v * th).astype(int), 0, th - 1)
            col = t[vi, ui]
            sub = zb[y0:y1 + 1, x0:x1 + 1]
            m &= (col[..., 3] > 0.1) & (z < sub)
            if not m.any():
                continue
            sub[m] = z[m]
            rgb = col[..., :3] * shade * dim
            if T[qi] in glow:
                g = glow[T[qi]][vi, ui]
                rgb = rgb + g[..., :3] * g[..., 3:4]
            img[y0:y1 + 1, x0:x1 + 1][m] = rgb[m]
    Image.fromarray((np.clip(img, 0, 1) * 255).astype(np.uint8)).save(out)
    print(out)


if __name__ == '__main__':
    main()
