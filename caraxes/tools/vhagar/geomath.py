"""Bedrock geometry maths matching the mod's loader (BedrockModelLoader / BedrockModelRenderer).

Everything is done in the loader's "java" space: X = -bedrock x, rotations (-rx, -ry, rz), R = Rz * Ry * Rx.
"""
import math

import numpy as np


def rx(a):
    c, s = math.cos(a), math.sin(a)
    return np.array([[1, 0, 0], [0, c, -s], [0, s, c]])


def ry(a):
    c, s = math.cos(a), math.sin(a)
    return np.array([[c, 0, s], [0, 1, 0], [-s, 0, c]])


def rz(a):
    c, s = math.cos(a), math.sin(a)
    return np.array([[c, -s, 0], [s, c, 0], [0, 0, 1]])


def j_rot(rot):
    """bedrock rotation (deg) -> java rotation matrix"""
    if rot is None:
        return np.eye(3)
    a, b, c = (math.radians(v) for v in rot)
    return rz(c) @ ry(-b) @ rx(-a)


def j_vec(v):
    return np.array([-v[0], v[1], v[2]], float)


def b_vec(v):
    return [-float(v[0]), float(v[1]), float(v[2])]


def affine(R, p):
    """T(p) R T(-p) as 4x4"""
    M = np.eye(4)
    M[:3, :3] = R
    M[:3, 3] = p - R @ p
    return M


def euler_from(R):
    """java R = Rz(c) Ry(b) Rx(a) -> bedrock rotation [-a, -b, c] (degrees)"""
    sb = -R[2, 0]
    sb = max(-1.0, min(1.0, sb))
    b = math.asin(sb)
    if abs(math.cos(b)) > 1e-6:
        a = math.atan2(R[2, 1], R[2, 2])
        c = math.atan2(R[1, 0], R[0, 0])
    else:
        a = math.atan2(-R[1, 2], R[1, 1])
        c = 0.0
    out = [-math.degrees(a), -math.degrees(b), math.degrees(c)]
    return [0.0 if abs(v) < 1e-7 else round(v, 5) for v in out]


class Geo:
    def __init__(self, geo):
        self.geo = geo
        self.bones = {b['name']: b for b in geo['bones']}

    def bone_matrix(self, name):
        b = self.bones[name]
        M = affine(j_rot(b.get('rotation')), j_vec(b.get('pivot', [0, 0, 0])))
        if b.get('parent') in self.bones:
            return self.bone_matrix(b['parent']) @ M
        return M

    def cube_world(self, bone, cube):
        """4x4 world transform of a cube's box (java space)"""
        M = self.bone_matrix(bone)
        if cube.get('rotation'):
            piv = cube.get('pivot', [0, 0, 0])
            M = M @ affine(j_rot(cube['rotation']), j_vec(piv))
        return M

    def point(self, bone, p):
        """world (java) position of bedrock point p expressed in bone space"""
        M = self.bone_matrix(bone)
        return (M @ np.append(j_vec(p), 1))[:3]


def box_corners(cube):
    o, s = cube['origin'], cube['size']
    x0, x1 = -(o[0] + s[0]), -o[0]
    out = []
    for X in (x0, x1):
        for Y in (o[1], o[1] + s[1]):
            for Z in (o[2], o[2] + s[2]):
                out.append([X, Y, Z])
    return np.array(out, float)


def rebake(cube, M, pivot_b=None):
    """Return a copy of cube whose rest placement equals world transform M (java 4x4) under an unrotated bone."""
    c = dict(cube)
    R = M[:3, :3]
    p_o = j_vec(cube.get('pivot') or pivot_b or center_b(cube))
    p_c = (M @ np.append(p_o, 1))[:3]
    d = p_c - p_o
    o = cube['origin']
    c['origin'] = [round(o[0] - d[0], 5), round(o[1] + d[1], 5), round(o[2] + d[2], 5)]
    c['pivot'] = [round(v, 5) for v in b_vec(p_c)]
    rot = euler_from(R)
    if any(abs(v) > 1e-6 for v in rot):
        c['rotation'] = rot
    else:
        c.pop('rotation', None)
    return c


def center_b(cube):
    o, s = cube['origin'], cube['size']
    return [o[0] + s[0] / 2, o[1] + s[1] / 2, o[2] + s[2] / 2]


def world_box(geo_obj, bone, cube):
    M = geo_obj.cube_world(bone, cube)
    C = box_corners(cube)
    W = (M[:3, :3] @ C.T).T + M[:3, 3]
    return W
