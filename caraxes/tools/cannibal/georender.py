#!/usr/bin/env python3
"""Textured software render of a Bedrock geometry in its rest pose (caraxes loader conventions).

usage: georender.py <geo.json> <texture.png> <out.png> [--yaw D] [--pitch D] [--dist N]
                    [--target x,y,z] [--size WxH] [--bones a,b,c] [--fov D] [--ortho H]
Coordinates are Bedrock model units (16 = 1 block). Model front is -Z.
Geometry is converted the way GeckoLib bakes it (x negated, x/y rotations negated, applied Z*Y*X),
box UVs follow the Blockbench layout, so the picture matches the game (the dragon's right side is +x here).
Faces are lit like Minecraft lights entities: two lights from above (front and back), 40% ambient.
--yaw 90 looks at the right side with the snout to the right.
"""
import argparse
import json
import math

import numpy as np
from PIL import Image

# GeckoLib assigns a per-face UV called "east" to the -x face (Blockbench naming); the caraxes mod's own
# loader (BedrockModelLoader) puts it on the face of the same name. The Cannibal is drawn by the caraxes loader.
GECKOLIB_FACES = False


def rx(a):
    c, s = math.cos(a), math.sin(a)
    return np.array([[1, 0, 0], [0, c, -s], [0, s, c]])


def ry(a):
    c, s = math.cos(a), math.sin(a)
    return np.array([[c, 0, s], [0, 1, 0], [-s, 0, c]])


def rz(a):
    c, s = math.cos(a), math.sin(a)
    return np.array([[c, -s, 0], [s, c, 0], [0, 0, 1]])


def bed_rot(r):
    """Rotation of a Bedrock euler triple, expressed in GeckoLib/Blockbench (x-negated) space."""
    x, y, z = (math.radians(v) for v in (r or [0, 0, 0]))
    return rz(z) @ ry(-y) @ rx(-x)


def jpt(p):
    return np.array([-p[0], p[1], p[2]], float)


def bone_transforms(bones):
    by = {b['name']: b for b in bones}
    cache = {}

    def world(name):
        if name in cache:
            return cache[name]
        b = by[name]
        p = jpt(b.get('pivot', [0, 0, 0]))
        R = bed_rot(b.get('rotation'))
        # local: v -> R (v - p) + p
        M = np.eye(4)
        M[:3, :3] = R
        M[:3, 3] = p - R @ p
        if b.get('parent'):
            M = world(b['parent']) @ M
        cache[name] = M
        return M

    return {n: world(n) for n in by}


def cube_quads(c, tw, th):
    """(corners[4,3], uv[4,2]) per face, in GeckoLib (x-negated) space.
    Corner order: top-left, top-right, bottom-right, bottom-left of the texture rect."""
    s = np.array(c['size'], float)
    o = np.array([-(c['origin'][0] + s[0]), c['origin'][1], c['origin'][2]], float)
    inf = c.get('inflate', 0) or 0
    x0, y0, z0 = o - inf
    x1, y1, z1 = o + s + inf
    faces = {  # viewed from outside, texture-up = +y for the sides
        'east': [(x1, y1, z1), (x1, y1, z0), (x1, y0, z0), (x1, y0, z1)],   # +x, u toward -z
        'north': [(x1, y1, z0), (x0, y1, z0), (x0, y0, z0), (x1, y0, z0)],  # -z, u toward -x
        'west': [(x0, y1, z0), (x0, y1, z1), (x0, y0, z1), (x0, y0, z0)],   # -x, u toward +z
        'south': [(x0, y1, z1), (x1, y1, z1), (x1, y0, z1), (x0, y0, z1)],  # +z, u toward +x
        'up': [(x1, y1, z1), (x0, y1, z1), (x0, y1, z0), (x1, y1, z0)],     # v toward -z
        'down': [(x1, y0, z0), (x0, y0, z0), (x0, y0, z1), (x1, y0, z1)],
    }
    uv = c.get('uv')
    if isinstance(uv, list) or uv is None:
        u, v = uv if uv else (0, 0)
        sx, sy, sz = (math.floor(t) for t in s)
        rects = {
            'east': (u, v + sz, sz, sy),
            'north': (u + sz, v + sz, sx, sy),
            'west': (u + sz + sx, v + sz, sz, sy),
            'south': (u + sz + sx + sz, v + sz, sx, sy),
            'up': (u + sz, v, sx, sz),
            # the caraxes loader reads the bottom face upside down: rows v + sz up to v
            'down': (u + sz + sx, v + sz, sx, -sz) if not GECKOLIB_FACES else (u + sz + sx, v, sx, sz),
        }
        if c.get('mirror'):
            rects['east'], rects['west'] = rects['west'], rects['east']
            rects = {k: (a + w, b, -w, h) for k, (a, b, w, h) in rects.items()}
    else:
        rects = {}
        for k, f in uv.items():
            us, vs = f.get('uv_size', [0, 0])
            kk = {'east': 'west', 'west': 'east'}.get(k, k) if GECKOLIB_FACES else k
            rects[kk] = (f['uv'][0], f['uv'][1], us, vs)
    out = []
    for k, pts in faces.items():
        if k not in rects:
            continue
        a, b, w, h = rects[k]
        uvq = [(a, b), (a + w, b), (a + w, b + h), (a, b + h)]
        P = np.array(pts, float)
        if (np.linalg.norm(np.cross(P[1] - P[0], P[3] - P[0])) < 1e-9
                and np.linalg.norm(np.cross(P[2] - P[1], P[0] - P[1])) < 1e-9):
            continue
        out.append((P, np.array(uvq, float) / [tw, th]))
    return out


def collect(geo, only=None, tags=None):
    g = geo['minecraft:geometry'][0]
    tw = g['description'].get('texture_width', 64)
    th = g['description'].get('texture_height', 64)
    W = bone_transforms(g['bones'])
    quads = []
    for b in g['bones']:
        if only and b['name'] not in only:
            continue
        M = W[b['name']]
        for ci, c in enumerate(b.get('cubes', [])):
            Rc = np.eye(4)
            if c.get('rotation'):
                p = jpt(c.get('pivot', [0, 0, 0]))
                R = bed_rot(c['rotation'])
                Rc[:3, :3] = R
                Rc[:3, 3] = p - R @ p
            T = M @ Rc
            tag = (tags or {}).get((b['name'], ci))
            for P, UV in cube_quads(c, tw, th):
                Pw = (T[:3, :3] @ P.T).T + T[:3, 3]
                quads.append((Pw, UV, tag))
    return quads


def render(quads, tex, W, H, yaw, pitch, dist, target, fov=35, ortho=None, bg=(0.62, 0.74, 0.88)):
    t = np.asarray(tex.convert('RGBA')).astype(np.float32) / 255.0
    th, tw = t.shape[:2]
    cy, sy = math.cos(math.radians(yaw)), math.sin(math.radians(yaw))
    cp, sp = math.cos(math.radians(pitch)), math.sin(math.radians(pitch))
    fwd = np.array([-sy * cp, -sp, -cy * cp])
    eye = np.array(target, float) - fwd * dist
    right = np.cross(fwd, [0, 1, 0])
    right /= np.linalg.norm(right)
    up = np.cross(right, fwd)
    img = np.zeros((H, W, 3), np.float32)
    img[:] = bg
    zb = np.full((H, W), np.inf, np.float32)
    # Minecraft's entity lighting: two lights from above (front and back), 40% ambient
    L0 = np.array([0.2, 1.0, -0.7]) / np.linalg.norm([0.2, 1.0, -0.7])
    L1 = np.array([-0.2, 1.0, 0.7]) / np.linalg.norm([-0.2, 1.0, 0.7])
    f = 1.0 / math.tan(math.radians(fov) / 2)
    for P, UV, tag in quads:
        rel = P - eye
        cx = rel @ right
        cyv = rel @ up
        cz = rel @ fwd
        if ortho:
            sc = H / ortho
            sx = W / 2 + cx * sc
            syy = H / 2 - cyv * sc
            depth = cz
        else:
            if np.any(cz < 1):
                continue
            sx = W / 2 + cx / cz * f * H / 2
            syy = H / 2 - cyv / cz * f * H / 2
            depth = cz
        n = np.cross(P[1] - P[0], P[3] - P[0])
        nl = np.linalg.norm(n)
        if nl < 1e-12:
            n = np.cross(P[2] - P[1], P[0] - P[1])
            nl = np.linalg.norm(n)
            if nl < 1e-12:
                continue
        n /= nl
        view = (eye - P.mean(0)) if not ortho else -fwd
        if np.dot(n, view) < 0:
            n = -n  # double-sided (plane cubes)
        shade = min(1.0, 0.4 + 0.6 * (max(0.0, float(n @ L0)) + max(0.0, float(n @ L1))))
        for tri in ((0, 1, 2), (0, 2, 3)):
            tri = list(tri)
            px, py, pz = sx[tri], syy[tri], depth[tri]
            x0, x1 = int(max(0, math.floor(px.min()))), int(min(W - 1, math.ceil(px.max())))
            y0, y1 = int(max(0, math.floor(py.min()))), int(min(H - 1, math.ceil(py.max())))
            if x1 < x0 or y1 < y0:
                continue
            den = (py[1] - py[2]) * (px[0] - px[2]) + (px[2] - px[1]) * (py[0] - py[2])
            if abs(den) < 1e-9:
                continue
            X, Y = np.meshgrid(np.arange(x0, x1 + 1) + 0.5, np.arange(y0, y1 + 1) + 0.5)
            l0 = ((py[1] - py[2]) * (X - px[2]) + (px[2] - px[1]) * (Y - py[2])) / den
            l1 = ((py[2] - py[0]) * (X - px[2]) + (px[0] - px[2]) * (Y - py[2])) / den
            l2 = 1 - l0 - l1
            m = (l0 >= -1e-4) & (l1 >= -1e-4) & (l2 >= -1e-4)
            if not m.any():
                continue
            if ortho:
                z = l0 * pz[0] + l1 * pz[1] + l2 * pz[2]
                w0, w1, w2 = l0, l1, l2
            else:
                iz = l0 / pz[0] + l1 / pz[1] + l2 / pz[2]
                z = 1 / iz
                w0, w1, w2 = l0 / pz[0] * z, l1 / pz[1] * z, l2 / pz[2] * z
            uvt = UV[tri]
            u = w0 * uvt[0, 0] + w1 * uvt[1, 0] + w2 * uvt[2, 0]
            v = w0 * uvt[0, 1] + w1 * uvt[1, 1] + w2 * uvt[2, 1]
            ui = np.clip((u * tw).astype(int), 0, tw - 1)
            vi = np.clip((v * th).astype(int), 0, th - 1)
            col = t[vi, ui]
            if tag is not None:
                col = col.copy()
                col[..., :3] = np.array(tag, np.float32)
                col[..., 3] = 1
            sub = zb[y0:y1 + 1, x0:x1 + 1]
            mm = m & (z < sub) & (col[..., 3] > 0.1)
            if not mm.any():
                continue
            sub[mm] = z[mm]
            img[y0:y1 + 1, x0:x1 + 1][mm] = col[..., :3][mm] * shade
    return Image.fromarray((np.clip(img, 0, 1) * 255).astype(np.uint8))


def with_rounding_bones(geo, names):
    """The chosen bones plus the small rounding bones hung on them (horn_* on Head, spike_* on the neck)."""
    only = set(names)
    for bn in geo['minecraft:geometry'][0]['bones']:
        if bn.get('parent') in only and bn['name'].startswith(('horn_', 'spike_')):
            only.add(bn['name'])
    return only


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument('geo')
    ap.add_argument('tex')
    ap.add_argument('out')
    ap.add_argument('--yaw', type=float, default=90)
    ap.add_argument('--pitch', type=float, default=0)
    ap.add_argument('--dist', type=float, default=400)
    ap.add_argument('--target', default='0,140,-330')
    ap.add_argument('--size', default='900x700')
    ap.add_argument('--bones', default='')
    ap.add_argument('--fov', type=float, default=35)
    ap.add_argument('--ortho', type=float, default=0)
    a = ap.parse_args()
    geo = json.load(open(a.geo))
    W, H = (int(v) for v in a.size.split('x'))
    only = with_rounding_bones(geo, a.bones.split(',')) if a.bones else None
    q = collect(geo, only)
    im = render(q, Image.open(a.tex), W, H, a.yaw, a.pitch, a.dist,
                [float(v) for v in a.target.split(',')], a.fov, a.ortho or None)
    im.save(a.out)


if __name__ == '__main__':
    main()
