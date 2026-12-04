#!/usr/bin/env python3
"""Build caraxes:geo/vhagar.geo.json.

The body, neck, head, legs and tail cubes come from the 'Queen of Dragons' Vhagar model (vhagar_hotd.geo.json, as
shipped inside Fire and Steel): every cube keeps its rest placement but is re-parented onto the Titans skeleton
(Drogon-family bone names), so the mod's shared animation rig drives it. The saddle and its ropes are dropped.
The wings are rebuilt as Titans wing bones (arm + four fingers) so the procedural membrane can span them, and new
parts are added: silver cheek spines, eyes, saggy throat folds, a back toe, dorsal spikes and teeth.
Every face gets a fresh per-face UV in a new 2048x2048 atlas (the old texture is not used).

usage: build_geo.py <vhagar_hotd.geo.json> <out geo.json> <out layout.json>
"""
import json
import math
import sys

import numpy as np

sys.path.insert(0, __import__("os").path.dirname(__import__("os").path.abspath(__file__)))
from geomath import Geo, affine, b_vec, box_corners, euler_from, j_rot, j_vec, rebake

TEX = 2048
DENSITY = 2.6      # texels per model unit (shrunk automatically until the atlas fits)
PAD = 2
KEEL_TRIM = 18      # model units taken off the bottom of the chest keel
NECK_STRETCH = 24   # model units added to the middle of the neck (Neck2); everything in front of it moves forward
# where the source texture paints each eye on the outer face of its snout side box (Head cubes 4 and 12): rows 3..5
# down from the top of the box and 25..28 units back from its front. The eye plates stand EYE_T proud of the face.
EYE_BOXES = (4, 12)
EYE_ROWS = (3, 5)
EYE_FRONT = (25, 28)
EYE_T = 0.12
JAW_FLUSH = (4, 9)  # Lowerjaw side boxes trimmed flush with the upper jaw's side boxes


class Builder:
    def __init__(self, src):
        self.src = src
        self.order = []
        self.bones = {}
        self.tags = {}

    def bone(self, name, parent, pivot, rotation=None):
        b = {'name': name, 'pivot': [round(v, 4) for v in pivot]}
        if parent:
            b['parent'] = parent
        if rotation and any(abs(v) > 1e-9 for v in rotation):
            b['rotation'] = [round(v, 5) for v in rotation]
        b['cubes'] = []
        self.bones[name] = b
        self.order.append(name)
        return b

    def cube(self, bone, c, tag='skin'):
        c = {k: v for k, v in c.items() if k not in ('uv', 'mirror')}
        self.bones[bone]['cubes'].append(c)
        self.tags[(bone, len(self.bones[bone]['cubes']) - 1)] = tag
        return c

    def src_cube(self, bone, src_bone, idx, tag='skin'):
        sc = self.src.bones[src_bone]['cubes'][idx]
        M = self.src.cube_world(src_bone, sc)
        return self.cube(bone, rebake(sc, M), tag)


def seg_cube(a, b, h, w, extend0=0.0, extend1=0.0, roll_up=(0, 1, 0)):
    """Cube whose long (bedrock x) axis runs from point a to point b (bedrock coords), cross-section h x w."""
    a = np.array(a, float)
    b = np.array(b, float)
    d = b - a
    L = float(np.linalg.norm(d))
    dn = d / L
    a2 = a - dn * extend0
    L2 = L + extend0 + extend1
    # java space basis: local java -X maps to the segment direction
    dj = j_vec(dn)
    ex = -dj
    up = np.array(roll_up, float)
    ey = up - ex * np.dot(up, ex)
    ey /= np.linalg.norm(ey)
    ez = np.cross(ex, ey)
    R = np.stack([ex, ey, ez], axis=1)
    rot = euler_from(R)
    c = {'origin': [round(a2[0], 4), round(a2[1] - h / 2, 4), round(a2[2] - w / 2, 4)],
         'size': [round(L2, 4), h, w], 'pivot': [round(v, 4) for v in a2]}
    if any(abs(v) > 1e-6 for v in rot):
        c['rotation'] = rot
    return c


def spine(builder, bone, root, direction, length, base, segs=4, curl=(0, 0, 0), tag='horn'):
    """Tapered spine made of segments (like Syrax's cheek spikes); direction is a bedrock unit vector."""
    p = np.array(root, float)
    d = np.array(direction, float)
    d /= np.linalg.norm(d)
    curl = np.array(curl, float)
    seg_len = length / segs
    for i in range(segs):
        t = i / segs
        thick = base * (1.0 - 0.78 * t)
        q = p + d * seg_len
        builder.cube(bone, seg_cube(p, q, thick, thick, extend0=thick * 0.25), tag)
        p = q
        d = d + curl
        d /= np.linalg.norm(d)


def mirror_cube(c):
    m = dict(c)
    o, s = c['origin'], c['size']
    m['origin'] = [round(-(o[0] + s[0]), 4), o[1], o[2]]
    if 'pivot' in c:
        m['pivot'] = [round(-c['pivot'][0], 4), c['pivot'][1], c['pivot'][2]]
    if 'rotation' in c:
        r = c['rotation']
        m['rotation'] = [r[0], round(-r[1], 5), round(-r[2], 5)]
    return m


def build(src_path):
    raw = json.load(open(src_path))['minecraft:geometry'][0]
    src = Geo(raw)
    B = Builder(src)

    # ---- torso ---------------------------------------------------------------------------------------------
    B.bone('Body3', None, [0, 125, -85])
    B.bone('drogon3', 'Body3', [0, 135, -110])
    B.src_cube('drogon3', 'Body', 0)
    keel = B.src_cube('drogon3', 'Body', 1)
    # the chest keel hung down almost to the grass when she walks: take KEEL_TRIM units off its bottom (it turns
    # about its own pivot, so the top stays where it was)
    keel['origin'] = [keel['origin'][0], round(keel['origin'][1] + KEEL_TRIM, 5), keel['origin'][2]]
    keel['size'] = [keel['size'][0], keel['size'][1] - KEEL_TRIM, keel['size'][2]]

    # ---- neck and head -------------------------------------------------------------------------------------
    B.bone('Neck', 'drogon3', [0, 140, -160])
    B.src_cube('Neck', 'Neck3', 0)            # (the source has this cube twice)
    B.src_cube('Neck', 'Neck3', 2)            # deep throat / chest front
    B.bone('Neck3', 'Neck', [0, 122, -205])
    B.bone('Neck2', 'Neck3', [0, 122, -205])
    B.src_cube('Neck2', 'Neck2', 0)
    B.bone('Neck4', 'Neck2', [0, 108, -262])
    B.src_cube('Neck4', 'Neck', 0)
    B.bone('drogon2', 'Neck4', [0, 95, -300])
    for i in range(13):
        B.src_cube('drogon2', 'Head', i)
    B.bone('jaw', 'drogon2', [0, 86, -306])
    for i in range(10):
        B.src_cube('jaw', 'Lowerjaw', i)
    # the lower jaw's two side boxes stood a unit proud of the upper jaw's side boxes above them, and the top of that
    # step showed as a thin line along the side of the shut mouth: take the unit off their outer sides so they are flush
    for i in JAW_FLUSH:
        c = B.bones['jaw']['cubes'][i]
        if c['origin'][0] + c['size'][0] / 2.0 < 0:
            c['origin'] = [c['origin'][0] + 1.0] + c['origin'][1:]
        c['size'] = [c['size'][0] - 1.0] + c['size'][1:]

    # saggy throat skin: separate bones so VhagarRig can let them swing
    B.bone('dewlap1', 'Neck', [0, 80, -228])
    B.cube('dewlap1', {'origin': [-12, 54, -247], 'size': [24, 28, 24]}, 'dewlap')
    B.cube('dewlap1', {'origin': [-8, 47, -243], 'size': [16, 9, 17]}, 'dewlap')
    B.bone('dewlap2', 'Neck2', [0, 74, -236])
    B.cube('dewlap2', {'origin': [-10, 57, -262], 'size': [20, 18, 50]}, 'dewlap')
    B.cube('dewlap2', {'origin': [-7, 50, -254], 'size': [14, 9, 34]}, 'dewlap')
    B.cube('dewlap2', {'origin': [-4, 45, -245], 'size': [8, 7, 16]}, 'dewlap')
    B.bone('dewlap3', 'Neck4', [0, 80, -284])
    B.src_cube('dewlap3', 'Neck', 1, 'dewlap')
    B.cube('dewlap3', {'origin': [-5, 43, -294], 'size': [10, 7, 22]}, 'dewlap')

    # eyes (open / closed pairs): small pixel eyes, 3 x 2 texels of the source art, laid as thin plates over the
    # spot where the source texture paints its eye on the outer face of each snout side box (Head 4 and 12, the
    # ones turned 10 degrees outwards). Each plate turns with its box, so it lies flat on it.
    B.bone('open_eyes', 'drogon2', [0, 92, -326])
    B.bone('closed_eyes', 'drogon2', [0, 92, -326])
    for ci in EYE_BOXES:
        box = B.bones['drogon2']['cubes'][ci]
        o, s = box['origin'], box['size']
        outer_x = o[0] - EYE_T if o[0] + s[0] / 2 < 0 else o[0] + s[0]
        for bone_name, tag in (('open_eyes', 'eye'), ('closed_eyes', 'eyelid')):
            c = {'origin': [round(outer_x, 5), round(o[1] + s[1] - EYE_ROWS[1], 5), round(o[2] + EYE_FRONT[0], 5)],
                 'size': [EYE_T, EYE_ROWS[1] - EYE_ROWS[0], EYE_FRONT[1] - EYE_FRONT[0]],
                 'pivot': box['pivot']}
            if 'rotation' in box:
                c['rotation'] = box['rotation']
            B.cube(bone_name, c, tag)

    # silver cheek spines swept back along the cheek, like Syrax's (both sides)
    B.bone('cheek_spines', 'drogon2', [0, 92, -312])
    for side in (-1, 1):
        fan = [(-0.26, 13, 3.0), (-0.12, 17, 3.4), (0.02, 20, 3.6), (0.16, 18, 3.4), (0.30, 15, 3.1),
               (0.44, 11, 2.7)]
        for k, (dy, length, base) in enumerate(fan):
            y = 86.0 + 3.4 * k
            z = -318 + 2.0 * k
            x = side_surface(B, ('drogon2', 'jaw'), side, y, z) - 1.2
            direction = [side * 0.22, dy, 1.0]
            spine(B, 'cheek_spines', [side * x, y, z], direction, length, base,
                  curl=(side * 0.015, -0.03, 0.0), tag='silver')
        for k in range(2):
            y = 81.0 - 3.2 * k
            z = -314 + 3 * k
            x = side_surface(B, ('drogon2', 'jaw'), side, y, z) - 1.0
            spine(B, 'cheek_spines', [side * x, y, z], [side * 0.25, -0.3, 1.0], 9 - 2.5 * k, 2.6, segs=3,
                  tag='silver')

    # ---- wings ---------------------------------------------------------------------------------------------
    shoulder = np.array([30.0, 140.0, -150.0])
    elbow = np.array([110.0, 144.0, -118.0])
    wrist = np.array([255.0, 140.0, -165.0])
    knuckle = np.array([270.0, 140.0, -170.0])
    fingers = [('wing13', 16.7, 196.0), ('wing5', 2.5, 268.0), ('wing1', -41.0, 274.0), ('wing10', -63.4, 246.0)]
    side_cubes = []

    def wing_side(side):
        pre = 'left' if side == 1 else 'right'

        def P(p):
            return [side * p[0], p[1], p[2]]

        def C(c):
            return c if side == 1 else mirror_cube(c)

        B.bone(pre + 'wing2', 'drogon3', P(shoulder))
        hum = seg_cube(P(shoulder), P(elbow), 26, 28, extend0=10, extend1=8)
        B.cube(pre + 'wing2', hum, 'wingbone')
        B.cube(pre + 'wing2', seg_cube(P(shoulder + [6, 3, 4]), P(elbow), 34, 30, extend0=4, extend1=-30), 'wingbone')
        B.bone(pre + 'wing3', pre + 'wing2', P(elbow))
        B.bone(pre + 'wing4', pre + 'wing3', P(elbow))
        B.cube(pre + 'wing4', seg_cube(P(elbow), P(wrist), 18, 20, extend0=6, extend1=4), 'wingbone')
        B.cube(pre + 'wing4', seg_cube(P(elbow), P(elbow + (wrist - elbow) * 0.3), 24, 24, extend0=8), 'wingbone')
        B.bone(pre + 'wing8', pre + 'wing4', P(wrist))
        B.bone(pre + 'wing9', pre + 'wing8', P(wrist))
        B.cube(pre + 'wing9', seg_cube(P(wrist), P(knuckle + [6, 0, -2]), 20, 24, extend0=6), 'wingbone')
        # thumb with its big hooked claw (the wing-hand the dragon walks on)
        B.bone(pre + 'wing14', pre + 'wing9', P(wrist + [2, -2, -4]))
        t0 = wrist + [2, -3, -8]
        t1 = t0 + [-3, -3, -30]
        t2 = t1 + [-2, -6, -14]
        B.cube(pre + 'wing14', seg_cube(P(t0), P(t1), 11, 11, extend0=3), 'wingbone')
        B.cube(pre + 'wing14', seg_cube(P(t1), P(t2), 7, 7, extend0=2), 'claw')
        B.cube(pre + 'wing14', seg_cube(P(t2), P(t2 + [-1, -6, 2]), 4, 4, extend0=1), 'claw')
        for name, yaw, length in fingers:
            B.bone(pre + name, pre + 'wing9', P(knuckle), [0, side * yaw, 0])
            k = knuckle
            main = {'origin': [k[0] - 3, k[1] - 3.5, k[2] - 3.5], 'size': [length + 3, 7, 7]}
            base = {'origin': [k[0] - 4, k[1] - 6, k[2] - 6], 'size': [length * 0.34, 12, 12]}
            mid = {'origin': [k[0] + length * 0.3, k[1] - 4.75, k[2] - 4.75], 'size': [length * 0.3, 9.5, 9.5]}
            tip = {'origin': [k[0] + length - 1, k[1] - 2, k[2] - 2], 'size': [9, 4, 4]}
            for c, tag in ((main, 'wingbone'), (base, 'wingbone'), (mid, 'wingbone'), (tip, 'claw')):
                B.cube(pre + name, C(c), tag)

    wing_side(1)
    wing_side(-1)

    # ---- hips, legs, tail ----------------------------------------------------------------------------------
    B.bone('Lowerbody', 'Body3', [0, 125, -40])
    B.src_cube('Lowerbody', 'Body2', 0)
    legs = {'left': ('Leg5', 'Leg6', 'Leg7', 'Leg8', {'5': 'Finger6', '6': 'Finger5', '8': 'Finger4'}),
            'right': ('Leg', 'Leg2', 'Leg3', 'Leg4', {'5': 'Finger3', '6': 'Finger2', '8': 'Finger'})}
    for side, (thigh, shin, meta, foot, toes) in legs.items():
        s = 1 if side == 'left' else -1
        base = 'Leg' + side
        B.bone(base, 'Lowerbody', [s * 30, 128, -12])
        B.src_cube(base, thigh, 0)
        B.bone(base + '2', base, [s * 29, 66, -27])
        B.src_cube(base + '2', shin, 0)
        B.bone(base + '3', base + '2', [s * 28, 49, 35])
        B.src_cube(base + '3', meta, 0)
        B.bone(base + '4', base + '3', [s * 28, 13, 29])
        B.src_cube(base + '4', foot, 0)
        for suffix, src_toe in toes.items():
            piv = src.point(src_toe, src.bones[src_toe]['pivot'])
            B.bone(base + suffix, base + '4', b_vec(piv))
            B.src_cube(base + suffix, src_toe, 0)
            # the source claw is a flat plane; give it a real tapered claw
            toe = B.bones[base + suffix]['cubes'][0]
            tw = toe['size'][0]
            cx = toe['origin'][0] + tw / 2
            tip_z = toe['origin'][2]
            c0 = [cx, 4.5, tip_z + 2]
            c1 = [cx, 2.0, tip_z - 10]
            c2 = [cx, 0.6, tip_z - 15]
            rot = toe.get('rotation')
            for cc, (a, bpt, th) in ((0, (c0, c1, 4.6)), (1, (c1, c2, 2.6))):
                cube = seg_cube(a, bpt, th, th, extend0=1)
                if rot:
                    # keep the claw on the rotated toe
                    R = j_rot(rot)
                    piv2 = j_vec(toe['pivot'])
                    M = affine(R, piv2)
                    cube = rebake(cube, M @ cube_matrix(cube))
                B.cube(base + suffix, cube, 'claw')
        # back toe (dew claw)
        B.bone(base + '7', base + '4', [s * 28, 6, 38])
        B.cube(base + '7', seg_cube([s * 28, 6, 37], [s * 28, 3, 50], 7, 7), 'skin')
        B.cube(base + '7', seg_cube([s * 28, 3, 50], [s * 28, -0.5, 57], 3.5, 3.5, extend0=1), 'claw')

    tail = src.bones['Tail4']['cubes'][0]
    B.bone('Tail', 'Lowerbody', [0, 128, 12])
    B.src_cube('Tail', 'Tail', 0)
    B.bone('Tail2', 'Tail', [0, 118, 100])
    B.src_cube('Tail2', 'Tail2', 0)
    B.bone('Tail3', 'Tail2', [0, 106, 195])
    B.src_cube('Tail3', 'Tail3', 0)
    B.bone('Tail4', 'Tail3', [0, 94, 290])
    B.bone('Tail5', 'Tail4', [0, 92, 352])
    # split the long last source cube into a tapering Tail4 / Tail5
    t4 = rebake(tail, src.cube_world('Tail4', tail))
    t4a = dict(t4)
    t4a['size'] = [12, 20, 64]
    B.cube('Tail4', t4a)
    t5 = dict(t4)
    t5['origin'] = [t4['origin'][0] + 1.5, t4['origin'][1] + 2.5, t4['origin'][2] + 63]
    t5['size'] = [9, 15, 44]
    B.cube('Tail5', t5)
    t6 = dict(t4)
    t6['origin'] = [t4['origin'][0] + 3.5, t4['origin'][1] + 5.5, t4['origin'][2] + 106]
    t6['size'] = [5, 9, 30]
    B.cube('Tail5', t6)

    # dorsal spikes along neck and tail, rooted in the skin (kept clear of the rider's seat on the shoulders)
    def ridge(bone_name, z0, z1, n, h0, h1, size0, size1, skip=None):
        for i in range(n):
            t = i / max(1, n - 1)
            z = z0 + (z1 - z0) * t
            if skip and skip[0] <= z <= skip[1]:
                continue
            top = surface_top(B, bone_name, 0.0, z)
            if top is None:
                continue
            h = h0 + (h1 - h0) * t
            sz = size0 + (size1 - size0) * t
            B.cube(bone_name, seg_cube([0, top - sz * 0.9, z], [0, top + h, z + h * 0.6], sz, sz * 0.6,
                                       roll_up=(0, 0, 1)), 'spike')

    ridge('Neck4', -300, -270, 4, 4.5, 6, 3.4, 3.8)
    ridge('Neck2', -266, -205, 6, 6.5, 7.5, 4.0, 4.6)
    ridge('Neck', -222, -182, 4, 8, 8.5, 4.6, 5.0)
    ridge('Lowerbody', -40, 16, 5, 8, 9, 5.0, 5.4)
    ridge('Tail', 22, 98, 7, 9, 7.5, 5.2, 4.6)
    ridge('Tail2', 104, 190, 7, 7, 5.5, 4.4, 3.6)
    ridge('Tail3', 200, 288, 7, 5, 3.8, 3.4, 2.8)
    ridge('Tail4', 296, 345, 4, 3.5, 3, 2.6, 2.2)
    ridge('Tail5', 356, 388, 3, 2.6, 2, 2.0, 1.6)
    stretch_neck(B, NECK_STRETCH)
    return B


def stretch_neck(B, delta):
    """Lengthen the neck as the Queen of Dragons model holds it: the head and everything in front of the middle
    segment (Neck2) move straight forward by delta (the head keeps its height and angle), and the segment's main cube
    grows and turns a little flatter to reach it; its dorsal spikes and the throat fold under it are carried along."""
    if delta <= 0:
        return
    seg = B.bones['Neck2']['cubes'][0]
    R0 = cube_matrix(seg)[:3, :3]
    M = cube_matrix(seg)
    o, sz = seg['origin'], seg['size']
    cx, cy = -(o[0] + sz[0] / 2.0), o[1] + sz[1] / 2.0
    back = (M @ np.array([cx, cy, o[2] + sz[2], 1.0]))[:3]
    front = (M @ np.array([cx, cy, o[2], 1.0]))[:3]
    L = float(np.linalg.norm(front - back))
    move = np.array([0.0, 0.0, -delta])                # java space: -z is forward
    front2 = front + move
    L2 = float(np.linalg.norm(front2 - back))
    want = (front2 - back) / L2
    # the pitch that points the segment's local -z at its new front
    ths = np.linspace(-45.0, 45.0, 90001)
    errs = [np.linalg.norm(j_rot([t, 0.0, 0.0]) @ np.array([0.0, 0.0, -1.0]) - want) for t in ths[::100]]
    t0 = ths[::100][int(np.argmin(errs))]
    fine = np.linspace(t0 - 0.2, t0 + 0.2, 4001)
    th = float(fine[int(np.argmin([np.linalg.norm(j_rot([t, 0.0, 0.0]) @ np.array([0.0, 0.0, -1.0]) - want) for t in fine]))])
    R1 = j_rot([th, 0.0, 0.0])

    def warp(pj):
        pj = np.asarray(pj, float)
        q = R0.T @ (pj - back)
        t = -q[2] / L
        if t <= 0.0:
            return pj
        if t >= 1.0:
            return pj + move
        q = np.array([q[0], q[1], q[2] * L2 / L])
        return back + R1 @ q

    def bwarp(pb):
        w = warp(j_vec(pb))
        return np.array([-w[0], w[1], w[2]])

    moved = ['Neck2', 'dewlap2']
    for n in B.order:
        p = B.bones[n].get('parent')
        while p and p != 'Neck2':
            p = B.bones[p].get('parent')
        if p == 'Neck2' and n not in moved:
            moved.append(n)
    for n in moved:
        b = B.bones[n]
        if n not in ('Neck2', 'dewlap2'):
            # in front of the segment: the whole part moves rigidly
            mb = np.array([-move[0], move[1], move[2]])
            b['pivot'] = [round(float(v), 4) for v in np.asarray(b['pivot'], float) + mb]
            for c in b['cubes']:
                c['origin'] = [round(float(v), 5) for v in np.asarray(c['origin'], float) + mb]
                if c.get('pivot'):
                    c['pivot'] = [round(float(v), 5) for v in np.asarray(c['pivot'], float) + mb]
            continue
        b['pivot'] = [round(float(v), 4) for v in bwarp(b['pivot'])]
        for ci, c in enumerate(b['cubes']):
            co, cs = c['origin'], c['size']
            if n == 'Neck2' and ci == 0:
                bb = b_vec(back)
                c['pivot'] = [round(float(v), 5) for v in bb]
                c['origin'] = [co[0], round(float(bb[1]) - cs[1] / 2.0, 5), round(float(bb[2]) - L2, 5)]
                c['size'] = [cs[0], cs[1], round(L2, 5)]
                c['rotation'] = [round(th, 5), 0.0, 0.0]
            elif n == 'dewlap2' and not c.get('rotation'):
                xc, yc = co[0] + cs[0] / 2.0, co[1] + cs[1] / 2.0
                z0 = bwarp([xc, yc, co[2]])[2]
                z1 = bwarp([xc, yc, co[2] + cs[2]])[2]
                dy = bwarp([xc, yc, co[2] + cs[2] / 2.0])[1] - yc
                c['origin'] = [co[0], round(co[1] + dy, 5), round(float(z0), 5)]
                c['size'] = [cs[0], cs[1], round(float(z1 - z0), 5)]
            else:
                ctr = (cube_matrix(c) @ np.r_[box_corners(c).mean(axis=0), 1.0])[:3]
                d = warp(ctr) - ctr
                db = np.array([-d[0], d[1], d[2]])
                c['origin'] = [round(float(v), 5) for v in np.asarray(co, float) + db]
                if c.get('pivot'):
                    c['pivot'] = [round(float(v), 5) for v in np.asarray(c['pivot'], float) + db]
    print('neck +%g: head moves %g forward; Neck2 %.1f -> %.1f long, pitch %.2f; bones moved: %s'
          % (delta, delta, L, L2, th, ' '.join(moved)))


def surface_top(B, bone, x, z):
    """Highest skin point of a bone's cubes on the vertical line (bedrock x, z), or None."""
    best = None
    for c in B.bones[bone]['cubes']:
        M = cube_matrix(c)
        Minv = np.linalg.inv(M)
        o = Minv @ np.array([-x, 1000.0, z, 1.0])
        d = Minv[:3, :3] @ np.array([0.0, -1.0, 0.0])
        corners = box_corners(c)
        lo, hi = corners.min(axis=0), corners.max(axis=0)
        t0, t1 = -1e9, 1e9
        ok = True
        for k in range(3):
            if abs(d[k]) < 1e-9:
                if o[k] < lo[k] or o[k] > hi[k]:
                    ok = False
                    break
            else:
                a = (lo[k] - o[k]) / d[k]
                b = (hi[k] - o[k]) / d[k]
                t0 = max(t0, min(a, b))
                t1 = min(t1, max(a, b))
        if ok and t0 <= t1:
            y = 1000.0 - t0
            best = y if best is None else max(best, y)
    return best


def ray_hit(B, bone, origin_b, dir_b):
    """Distance along a ray (bedrock coords) to the first cube of a bone, or None."""
    best = None
    for c in B.bones[bone]['cubes']:
        Minv = np.linalg.inv(cube_matrix(c))
        o = Minv @ np.append(j_vec(origin_b), 1.0)
        d = Minv[:3, :3] @ j_vec(dir_b)
        corners = box_corners(c)
        lo, hi = corners.min(axis=0), corners.max(axis=0)
        t0, t1 = -1e9, 1e9
        ok = True
        for k in range(3):
            if abs(d[k]) < 1e-9:
                if o[k] < lo[k] or o[k] > hi[k]:
                    ok = False
                    break
            else:
                p = (lo[k] - o[k]) / d[k]
                q = (hi[k] - o[k]) / d[k]
                t0 = max(t0, min(p, q))
                t1 = min(t1, max(p, q))
        if ok and t0 <= t1 and t1 > 0:
            best = t0 if best is None else min(best, t0)
    return best


def side_surface(B, bone, side, y, z):
    """|x| of the outer skin of a bone at height y, depth z on the given side (+1 left / -1 right)."""
    hits = [ray_hit(B, b, [side * 500.0, y, z], [-side, 0.0, 0.0]) for b in (bone if isinstance(bone, tuple) else (bone,))]
    hits = [h for h in hits if h is not None]
    t = min(hits) if hits else None
    if t is None:
        raise ValueError('no skin at %s y=%.1f z=%.1f side %d' % (bone, y, z, side))
    return 500.0 - t


def cube_matrix(c):
    if c.get('rotation'):
        return affine(j_rot(c['rotation']), j_vec(c['pivot']))
    return np.eye(4)


# ---- per-face UV packing -----------------------------------------------------------------------------------
FACE_DIMS = {'north': (0, 1), 'south': (0, 1), 'east': (2, 1), 'west': (2, 1), 'up': (0, 2), 'down': (0, 2)}


def pack(B, density):
    rects = []
    for bname in B.order:
        for ci, c in enumerate(B.bones[bname]['cubes']):
            s = c['size']
            for face, (a, b) in FACE_DIMS.items():
                if s[a] <= 1e-6 or s[b] <= 1e-6:
                    continue
                w = max(1, int(math.ceil(s[a] * density)))
                h = max(1, int(math.ceil(s[b] * density)))
                rects.append([bname, ci, face, w, h])
    rects.sort(key=lambda r: -r[4] * 10000 - r[3])
    x = y = PAD
    shelf = 0
    out = []
    for r in rects:
        w, h = r[3], r[4]
        if x + w + PAD > TEX:
            x = PAD
            y += shelf + PAD
            shelf = 0
        if y + h + PAD > TEX:
            return None
        out.append((r[0], r[1], r[2], x, y, w, h))
        x += w + PAD
        shelf = max(shelf, h)
    return out


def main():
    src_path, out_geo, out_layout = sys.argv[1:4]
    B = build(src_path)
    density = DENSITY
    while True:
        packed = pack(B, density)
        if packed is not None:
            break
        density *= 0.95
    layout = []
    for bname, ci, face, x, y, w, h in packed:
        c = B.bones[bname]['cubes'][ci]
        a, b = FACE_DIMS[face]
        uv = c.setdefault('uv', {})
        # exact texel scale per face so that the painted rect is filled
        uv[face] = {'uv': [x, y], 'uv_size': [w, h]}
        layout.append({'bone': bname, 'cube': ci, 'face': face, 'rect': [x, y, w, h], 'tag': B.tags[(bname, ci)]})
    bones = []
    for n in B.order:
        b = B.bones[n]
        if not b['cubes']:
            del b['cubes']
        bones.append(b)
    geo = {'format_version': '1.12.0', 'minecraft:geometry': [{
        'description': {'identifier': 'geometry.vhagar', 'texture_width': TEX, 'texture_height': TEX,
                        'visible_bounds_width': 80, 'visible_bounds_height': 30, 'visible_bounds_offset': [0, 8, 0]},
        'bones': bones}]}
    json.dump(geo, open(out_geo, 'w'), separators=(',', ':'))
    json.dump({'density': density, 'tex': TEX, 'rects': layout}, open(out_layout, 'w'))
    ncubes = sum(len(b.get('cubes', [])) for b in bones)
    print('bones', len(bones), 'cubes', ncubes, 'density %.3f' % density)


if __name__ == '__main__':
    main()
