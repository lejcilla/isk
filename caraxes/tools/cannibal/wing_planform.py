#!/usr/bin/env python3
"""Map of the Cannibal's spread left wing in membrane-texture space, for painting the membrane's veins.

The mod maps the membrane texture as a top-down projection of the wing's rest pose (WingMembrane: u from x, v from
z, the whole wing fitted in the square), so the texture is a map of the spread wing. This reads a PoseDump of the
rest pose (tools/preview/PoseDump.java: `PoseDump <resources> cannibal rest 0 <out.json>`) and writes the membrane's
outline (a list of loops: the hand's panels and the inner panel are separate meshes), the wrist, the four finger bones and the arm, all in texture units (0..1). (The wing's spare strut at the
hand is cut to a stub by cannibal_build.py, so it is not among the fingers.)

usage: wing_planform.py <rest dump.json> <out.json>
"""
import json
import sys
from collections import defaultdict

import numpy as np


def flat(uv, tol=2e-5):
    """True if the quad's corners lie on one line (in texture space): the strips beside a bare finger tip."""
    i, j = max(((i, j) for i in range(4) for j in range(i + 1, 4)), key=lambda ij: np.linalg.norm(uv[ij[0]] - uv[ij[1]]))
    d = uv[j] - uv[i]
    n = np.linalg.norm(d)
    if n < 1e-9:
        return True
    return max(abs(d[0] * (p[1] - uv[i][1]) - d[1] * (p[0] - uv[i][0])) / n for p in uv) < tol


def main():
    d = json.load(open(sys.argv[1]))
    mem = [np.array(q['v']) for q in d['quads'] if q['t'] == 'membrane']
    mem = [q for q in mem if q[:, 0].mean() > 0]                  # the left wing
    body = [np.array(q['v']) for q in d['quads'] if q['t'] == 'body']
    body = [q for q in body if q[:, 0].mean() > 0.9]                # the left wing's bones (and anything that far out)
    M = np.concatenate(mem)
    cu = np.polyfit(M[:, 0], M[:, 3], 1)                           # u = a x + b, v = c z + e (exact: WingMembrane)
    cv = np.polyfit(M[:, 2], M[:, 4], 1)
    # outline: the edges of the membrane's grid that belong to one quad only
    key = lambda p: (round(float(p[3]), 5), round(float(p[4]), 5))
    cnt, seen = defaultdict(int), set()
    for q in mem:
        k = tuple(sorted(key(p) for p in q))
        if k in seen:
            continue                                               # each quad is drawn twice (top and bottom)
        seen.add(k)
        if flat(q[:, 3:5]):
            continue                                               # zero-area slivers along a finger (bare tips)
        for i in range(4):
            a, b = key(q[i]), key(q[(i + 1) % 4])
            if a != b:
                cnt[tuple(sorted((a, b)))] += 1
    adj = defaultdict(list)
    for (a, b), c in cnt.items():
        if c == 1:
            adj[a].append(b)
            adj[b].append(a)
    assert all(len(n) == 2 for n in adj.values()), 'the outline is not a set of simple loops'
    loops, left = [], set(adj)
    while left:
        start = min(left)
        loop, prev, cur = [start], None, start
        while True:
            nxt = [n for n in adj[cur] if n != prev]
            prev, cur = cur, nxt[0]
            if cur == start:
                break
            loop.append(cur)
        left -= set(loop)
        loops.append([list(p) for p in loop])
    # bones in texture space; the wrist is where the fingers meet, each finger tip the farthest bone point in its
    # direction
    P = np.concatenate([np.c_[np.polyval(cu, q[:, 0]), np.polyval(cv, q[:, 2])] for q in body])
    wrist = np.array([0.452, 0.262])
    r = np.linalg.norm(P - wrist, axis=1)
    ang = np.degrees(np.arctan2(P[:, 1] - wrist[1], P[:, 0] - wrist[0]))
    tips = []
    for lo, hi in ((-20, 0), (0, 20), (20, 50), (60, 90)):
        m = (ang >= lo) & (ang < hi) & (r > 0.15)
        tips.append(P[np.where(m)[0][r[m].argmax()]].round(4).tolist())
    arm = [[0.02, 0.327], [0.265, 0.302], wrist.tolist()]
    json.dump(dict(outline=loops, wrist=wrist.tolist(), fingers=tips, arm=arm), open(sys.argv[2], 'w'),
              indent=1)


if __name__ == '__main__':
    main()
