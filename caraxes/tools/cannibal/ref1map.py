#!/usr/bin/env python3
"""Reference picture 1 (the HOTD still: Cannibal flying at the viewer, 1200 x 1192) <-> model space.

The camera was fitted to landmarks seen in both (the front of the snout and the teeth on each side of the mouth,
plus where the two great horns leave the head): a near-front view from about 10 degrees above, orthographic,
written with georender's yaw/pitch, then an in-plane roll, a scale (picture px per model unit) and an anchor
(a model point and the picture pixel it lands on).

A horn traced on this picture only gives two of its three coordinates. lift_pair() puts each traced horn on a
plane through its root on the skull that rises toward the tail at `elev` degrees, mirrors the picture's left horn
onto the dragon's left side and averages the two. With this camera both traced horns come out the same length at
elev = 40 (13.6 and 13.5 units); steeper or flatter planes make them disagree, so 40 is what the picture says.

usage: ref1map.py   (prints the lifted horns of cannibal_build.HORNS that are traced on picture 1)
"""
import math

import numpy as np

CAM = dict(yaw=-185.3, pitch=10.39, roll=1.54, scale=26.67, anchor=(0.0, 35.9, -80.44), at=(739.31, 614.59))


def _basis(c):
    cy, sy = math.cos(math.radians(c['yaw'])), math.sin(math.radians(c['yaw']))
    cp, sp = math.cos(math.radians(c['pitch'])), math.sin(math.radians(c['pitch']))
    fwd = np.array([-sy * cp, -sp, -cy * cp])
    right = np.cross(fwd, [0, 1, 0])
    right /= np.linalg.norm(right)
    up = np.cross(right, fwd)
    return fwd, right, up


def project(P, c=CAM):
    """model points (k,3) -> picture px (k,2)"""
    P = np.atleast_2d(np.asarray(P, float))
    fwd, right, up = _basis(c)
    rel = (P - np.array(c['anchor'], float)) * [-1, 1, 1]       # georender's space has x negated
    x, y = rel @ right, -(rel @ up)
    r = math.radians(c['roll'])
    xr = x * math.cos(r) + y * math.sin(r)
    yr = -x * math.sin(r) + y * math.cos(r)
    return np.stack([c['at'][0] + xr * c['scale'], c['at'][1] + yr * c['scale']], 1)


def unproject(px, plane, c=CAM):
    """picture px (k,2) -> the model points on their view rays that lie on plane = (point, normal)"""
    fwd, right, up = _basis(c)
    px = np.atleast_2d(np.asarray(px, float))
    xr = (px[:, 0] - c['at'][0]) / c['scale']
    yr = (px[:, 1] - c['at'][1]) / c['scale']
    r = math.radians(c['roll'])
    x = xr * math.cos(r) - yr * math.sin(r)
    y = xr * math.sin(r) + yr * math.cos(r)
    O = (x[:, None] * right - y[:, None] * up) * [-1, 1, 1] + np.array(c['anchor'], float)
    D = fwd * [-1, 1, 1]
    p0, nrm = (np.asarray(v, float) for v in plane)
    t = ((p0 - O) @ nrm) / (D @ nrm)
    return O + t[:, None] * D


def _resample(P, n):
    d = np.concatenate([[0], np.cumsum(np.linalg.norm(np.diff(P, axis=0), axis=1))])
    s = np.linspace(0, d[-1], n)
    return np.stack([np.interp(s, d, P[:, k]) for k in range(P.shape[1])], 1), d[-1]


def lift(trace, root, elev, side):
    """one traced horn (picture px, root first) -> model points of the horn on the dragon's left side. The trace is
    moved so that its root lands on the root's projection: the root is placed on the skull by hand, the picture
    gives the horn's shape."""
    tr = np.asarray(trace, float)
    rootm = np.array(root, float) * [side, 1, 1]
    tr = tr - tr[0] + project(rootm)[0]
    e = math.radians(elev)
    P = unproject(tr, (rootm, (0.0, -math.cos(e), math.sin(e))))
    return P * [side, 1, 1]


def lift_pair(R, L, root, elev=40.0, n=8):
    """R: the picture's right horn (the dragon's left), L: the picture's left horn; returns the averaged centre
    line on the dragon's left side (n points) and the two single-side lengths."""
    A, la = _resample(lift(R, root, elev, 1), n)
    B, lb = _resample(lift(L, root, elev, -1), n)
    return (A + B) / 2, la, lb


if __name__ == '__main__':
    import sys
    sys.path.insert(0, __file__.rsplit('/', 1)[0])
    import cannibal_build as cb
    for h in cb.HORNS:
        if 'ref1' in h:
            r = h['ref1']
            P, la, lb = lift_pair(r['R'], r['L'], h['root'], r.get('elev', 40.0))
            print(h['name'], 'right %.2f left %.2f units' % (la, lb), np.round(P, 2).tolist())
