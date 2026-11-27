#!/usr/bin/env python3
"""Wireframe preview of a Bedrock geometry, optionally posed by one animation at time t.

usage: preview.py <geo.json> <out.png> [<animation.json> <animation name> <t>]
"""
import json
import math
import re
import sys

import numpy as np
from PIL import Image, ImageDraw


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
    x, y, z = (math.radians(v) for v in r)
    return rz(-z) @ ry(y) @ rx(-x)


def molang(expr, t):
    if isinstance(expr, (int, float)):
        return float(expr)
    e = expr.lower()
    e = e.replace('query.anim_time', str(t)).replace('q.anim_time', str(t))
    e = re.sub(r'(variable|v|query|q)\.[a-z_]+', '0', e)
    e = e.replace('math.', 'm_')
    ns = {'m_sin': lambda a: math.sin(math.radians(a)), 'm_cos': lambda a: math.cos(math.radians(a)),
          'm_abs': abs, 'm_clamp': lambda v, a, b: max(a, min(b, v)), 'm_lerp': lambda a, b, f: a + (b - a) * f,
          'm_pi': math.pi, 'm_sqrt': math.sqrt, 'm_min': min, 'm_max': max}
    try:
        return float(eval(e, {'__builtins__': {}}, ns))
    except Exception:
        return 0.0


def vec(v, t):
    if isinstance(v, list):
        return np.array([molang(x, t) for x in v])
    if isinstance(v, dict):
        v = v.get('post', v.get('pre'))
        return vec(v, t)
    f = molang(v, t)
    return np.array([f, f, f])


def channel(ch, t):
    if ch is None:
        return np.zeros(3)
    if isinstance(ch, dict) and all(re.match(r'^[0-9.]+$', k) for k in ch):
        keys = sorted(ch, key=float)
        times = [float(k) for k in keys]
        if t <= times[0]:
            return vec(ch[keys[0]], t)
        for i in range(len(times) - 1):
            if times[i] <= t <= times[i + 1]:
                a, b = vec(ch[keys[i]], t), vec(ch[keys[i + 1]], t)
                f = (t - times[i]) / max(1e-6, times[i + 1] - times[i])
                return a + (b - a) * f
        return vec(ch[keys[-1]], t)
    return vec(ch, t)


def pose(geo, anim, t):
    bones = {b['name']: b for b in geo['bones']}
    mats = {}

    def world(name):
        if name in mats:
            return mats[name]
        b = bones[name]
        piv = np.array(b.get('pivot', [0, 0, 0]), float)
        ch = (anim or {}).get('bones', {}).get(name, {})
        r = np.array(b.get('rotation', [0, 0, 0]), float) + channel(ch.get('rotation'), t)
        p = channel(ch.get('position'), t)
        R = bed_rot(r)
        local = (R, piv - R @ piv + p)
        if b.get('parent'):
            PR, PT = world(b['parent'])
            m = (PR @ local[0], PR @ local[1] + PT)
        else:
            m = local
        mats[name] = m
        return m

    quads = []
    for name, b in bones.items():
        BR, BT = world(name)
        for c in b.get('cubes', []):
            o = np.array(c['origin'], float)
            s = np.array(c['size'], float)
            corners = np.array([[o[0] + s[0] * i, o[1] + s[1] * j, o[2] + s[2] * k]
                                for i in (0, 1) for j in (0, 1) for k in (0, 1)])
            if 'rotation' in c:
                cp = np.array(c.get('pivot', [0, 0, 0]), float)
                CR = bed_rot(c['rotation'])
                corners = (corners - cp) @ CR.T + cp
            corners = corners @ BR.T + BT
            quads.append((name, corners))
    return quads


EDGES = [(0, 1), (2, 3), (4, 5), (6, 7), (0, 2), (1, 3), (4, 6), (5, 7), (0, 4), (1, 5), (2, 6), (3, 7)]


def draw(quads, path, highlight=()):
    pts = np.concatenate([c for _, c in quads])
    views = [('top x/z', 0, 2), ('side z/y', 2, 1), ('front x/y', 0, 1)]
    W = 600
    img = Image.new('RGB', (W * 3, W), 'white')
    d = ImageDraw.Draw(img)
    span = (pts.max(0) - pts.min(0)).max() * 1.05
    center = (pts.max(0) + pts.min(0)) / 2
    for vi, (label, a, b) in enumerate(views):
        ox = vi * W
        d.text((ox + 5, 5), label, fill='black')
        for name, c in quads:
            col = 'red' if any(name.startswith(h) for h in highlight) else ('blue' if 'Right' in name or 'R' in name[-3:] else 'gray')
            for e0, e1 in EDGES:
                p0, p1 = c[e0], c[e1]
                u0 = ox + W / 2 + (p0[a] - center[a]) / span * W
                v0 = W / 2 - (p0[b] - center[b]) / span * W
                u1 = ox + W / 2 + (p1[a] - center[a]) / span * W
                v1 = W / 2 - (p1[b] - center[b]) / span * W
                d.line([(u0, v0), (u1, v1)], fill=col)
    img.save(path)


def main():
    geo = json.load(open(sys.argv[1]))['minecraft:geometry'][0]
    anim = None
    t = 0.0
    hl = ()
    if len(sys.argv) > 5 and sys.argv[3] != "x":
        anims = json.load(open(sys.argv[3]))['animations']
        anim = anims[sys.argv[4]]
        t = float(sys.argv[5])
    if len(sys.argv) > 6:
        hl = tuple(sys.argv[6].split(','))
    draw(pose(geo, anim, t), sys.argv[2], hl)


if __name__ == '__main__':
    main()
