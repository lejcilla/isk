#!/usr/bin/env python3
"""
Builds the Titans black dragon from two sources:

* geometry + texture: the Ice and Fire lightning dragon (Tabula model, wyvern body plan)
* animations: the AntiNaturaL adult robust dragon (Bedrock animations)

The Tabula model is converted to Bedrock/GeckoLib geometry with every rest rotation baked into the
cubes, so each bone has an identity rest frame like the AntiNaturaL bones. The bones are then renamed
and regrouped to the AntiNaturaL skeleton so the AntiNaturaL animation channels drive them directly.

usage: convert_titan.py <iaf model.json> <iaf texture png> <iaf eyes png> <antinatural adult animation.json> <out resources dir>
"""
import json
import math
import os
import shutil
import sys

import numpy as np

# Tabula (1 unit = 1 px) is scaled up to the size of the AntiNaturaL adult in the renderer; animation
# translations are divided by this so they keep their AntiNaturaL size.
SCALE = 6.0


def rx(a):
    c, s = math.cos(a), math.sin(a)
    return np.array([[1, 0, 0], [0, c, -s], [0, s, c]])


def ry(a):
    c, s = math.cos(a), math.sin(a)
    return np.array([[c, 0, s], [0, 1, 0], [-s, 0, c]])


def rz(a):
    c, s = math.cos(a), math.sin(a)
    return np.array([[c, -s, 0], [s, c, 0], [0, 0, 1]])


def euler_zyx(r):
    """Decompose R = Rz(z) Ry(y) Rx(x); returns degrees (x, y, z)."""
    sy = -r[2, 0]
    sy = max(-1.0, min(1.0, sy))
    y = math.asin(sy)
    if abs(sy) < 0.999999:
        x = math.atan2(r[2, 1], r[2, 2])
        z = math.atan2(r[1, 0], r[0, 0])
    else:
        x = math.atan2(-r[1, 2], r[1, 1])
        z = 0.0
    return [round(math.degrees(v), 4) for v in (x, y, z)]


class Node:
    def __init__(self, d, parent):
        self.name = d['name']
        self.parent = parent
        self.pos = np.array(d['position'], float)
        self.rot = np.radians(np.array(d['rotation'], float))
        self.dims = d['dimensions']
        self.off = np.array(d['offset'], float)
        self.tex = d['txOffset']
        self.mirror = bool(d.get('txMirror'))
        self.inflate = float(d.get('mcScale') or 0)
        self.children = []
        self.world_r = None
        self.world_p = None
        self.out_name = None
        self.out_parent = None


def load_tabula(path):
    m = json.load(open(path))
    nodes = []

    def walk(lst, parent):
        for d in lst:
            n = Node(d, parent)
            nodes.append(n)
            if parent:
                parent.children.append(n)
            walk(d.get('children', []), n)

    walk(m['cubes'], None)
    return m, nodes


def compute_world(nodes):
    for n in nodes:  # parents come first
        r_local = rz(n.rot[2]) @ ry(n.rot[1]) @ rx(n.rot[0])
        if n.parent is None:
            n.world_r = r_local
            n.world_p = n.pos.copy()
        else:
            n.world_r = n.parent.world_r @ r_local
            n.world_p = n.parent.world_p + n.parent.world_r @ n.pos


def to_bedrock(p):
    """Java model space (Y down, ground at 24) -> Bedrock geometry space (Y up, ground at 0)."""
    return np.array([p[0], 24.0 - p[1], p[2]])


def side_of(n):
    """+1 left (x > 0), -1 right."""
    return 1 if n.world_p[0] > 0 else -1


def assign_names(nodes):
    """Unique names. The Tabula file names both wing chains 'armL...'; the x<0 one is the right wing."""
    used = set()
    for n in nodes:
        name = n.name.replace('.', '_')
        arm_chain = name.startswith(('arm', 'finger', 'membrane', 'Claw'))
        if arm_chain and side_of(n) < 0:
            name = name.replace('L', 'R', 1) if 'L' in name else name + '_R'
        base, i = name, 2
        while name in used:
            name = f'{base}_{i}'
            i += 1
        used.add(name)
        n.out_name = name


# Ice and Fire bone -> AntiNaturaL bone. Bones not listed keep their own name and only follow their parent.
RENAME = {
    'BodyUpper': 'Body', 'BodyLower': 'Trunk',
    'Neck1': 'Neck3', 'Neck2': 'Neck2', 'Neck3': 'Neck', 'Head': 'Head', 'Jaw': 'Jaw',
    'Tail1': 'Tail', 'Tail2': 'Tail2', 'Tail3': 'Tail3', 'Tail4': 'Tail4', 'Tail5': 'Tail5',
    'ThighR': 'RightLeg', 'LegR': 'RightShin', 'ThighL': 'LeftLeg', 'LegL': 'LeftShin',
    'ToeR3': 'RightRightClaw', 'ToeR2': 'RightMiddleClaw', 'ToeR1': 'RightLeftClaw',
    'ToeL3': 'LeftRightClaw', 'ToeL2': 'LeftMiddleClaw', 'ToeL1': 'LeftLeftClaw',
    'armR1': 'RightWing', 'armR2': 'RightWing2', 'armL1': 'LeftWing', 'armL2': 'LeftWing1',
    # wing fingers, innermost (pointing back) to outermost; the AntiNaturaL fingers form a chain, see FINGER_CHAIN
    'fingerR4_1': 'RightWing8', 'fingerR3_1': 'RightWing7', 'fingerR2_1': 'RightWing6', 'fingerR1_1': 'RightWing5',
    'fingerL4_1': 'LeftWing14', 'fingerL3_1': 'LeftWing15', 'fingerL2_1': 'LeftWing16', 'fingerL1_1': 'LeftWing17',
}
# AntiNaturaL hand bones (between forearm and fingers) and feet (between shin and toes), which Ice and Fire lacks
HANDS = {'RightWing4': 'RightWing2', 'LeftWing13': 'LeftWing1'}
FEET = {'RightFoot': 'RightShin', 'LeftFoot': 'LeftShin'}
FINGER_CHAIN = {
    'RightWing7': 'RightWing8', 'RightWing6': 'RightWing7', 'RightWing5': 'RightWing6',
    'LeftWing15': 'LeftWing14', 'LeftWing16': 'LeftWing15', 'LeftWing17': 'LeftWing16',
}


def build_bones(nodes):
    by_out = {}
    for n in nodes:
        n.out_name = RENAME.get(n.out_name, n.out_name)
        by_out[n.out_name] = n
    for n in nodes:
        n.out_parent = n.parent.out_name if n.parent else None

    extra = {}  # name -> (pivot java-space, parent)
    for hand, arm in HANDS.items():
        fingers = [n for n in nodes if n.out_parent == arm and n.out_name != arm]
        piv = np.mean([f.world_p for f in fingers if f.out_name in RENAME.values()], axis=0)
        extra[hand] = (piv, arm)
        for f in fingers:
            f.out_parent = hand
    for foot, shin in FEET.items():
        toes = [n for n in nodes if n.out_parent == shin]
        piv = np.mean([t.world_p for t in toes], axis=0)
        extra[foot] = (piv, shin)
        for t in toes:
            t.out_parent = foot
    for child, parent in FINGER_CHAIN.items():
        if child in by_out and parent in by_out:
            by_out[child].out_parent = parent
    return by_out, extra


def cube_json(n, tex_w, tex_h):
    p_b = to_bedrock(n.world_p)
    d = np.array(n.dims, float)
    o = n.off
    origin = p_b + np.array([o[0], -(o[1] + d[1]), o[2]])
    c = {
        'origin': [round(v, 4) for v in origin],
        'size': [int(v) for v in d],
        'uv': [int(n.tex[0]), int(n.tex[1])],
    }
    rot = euler_zyx(n.world_r)
    if any(abs(v) > 1e-4 for v in rot):
        c['pivot'] = [round(v, 4) for v in p_b]
        c['rotation'] = rot
    if n.inflate:
        c['inflate'] = n.inflate
    if n.mirror:
        c['mirror'] = True
    return c


def write_geo(model, nodes, extra, path):
    tex_w, tex_h = model['textureWidth'], model['textureHeight']
    bones = []
    order = []
    for n in nodes:
        order.append(n)
    emitted = set()

    def emit_extra(name):
        piv, parent = extra[name]
        bones.append({'name': name, 'parent': parent, 'pivot': [round(v, 4) for v in to_bedrock(piv)]})
        emitted.add(name)

    for n in order:
        if n.out_parent in extra and n.out_parent not in emitted:
            emit_extra(n.out_parent)
        b = {'name': n.out_name, 'pivot': [round(v, 4) for v in to_bedrock(n.world_p)],
             'cubes': [cube_json(n, tex_w, tex_h)]}
        if n.out_parent:
            b['parent'] = n.out_parent
        bones.append(b)
    # GeckoLib needs parents before children
    names = {b['name']: b for b in bones}
    out, done = [], set()

    def add(b):
        if b['name'] in done:
            return
        if b.get('parent'):
            add(names[b['parent']])
        out.append(b)
        done.add(b['name'])

    for b in bones:
        add(b)
    # the mouth: where the fire breath comes out (front of the upper jaw)
    front = next(n for n in nodes if n.name == 'HeadFront')
    local = np.array([front.off[0] + front.dims[0] / 2, front.off[1] + front.dims[1], front.off[2]])
    mouth = to_bedrock(front.world_p + front.world_r @ local)
    out.append({'name': 'firebreath', 'parent': 'Jaw', 'pivot': [round(v, 4) for v in mouth]})
    print('mouth (model px):', [round(v, 2) for v in mouth], 'blocks at scale:',
          [round(v * SCALE / 16, 2) for v in mouth])
    body = next(n for n in nodes if n.name == 'BodyUpper')
    print('body pivot (model px):', [round(v, 2) for v in to_bedrock(body.world_p)])
    geo = {
        'format_version': '1.12.0',
        'minecraft:geometry': [{
            'description': {
                'identifier': 'geometry.titans.black_dragon',
                'texture_width': tex_w, 'texture_height': tex_h,
                'visible_bounds_width': 16, 'visible_bounds_height': 8, 'visible_bounds_offset': [0, 2, 0],
            },
            'bones': out,
        }]
    }
    os.makedirs(os.path.dirname(path), exist_ok=True)
    json.dump(geo, open(path, 'w'), indent=1)
    return out


def scale_value(v, f):
    if isinstance(v, (int, float)):
        return round(v * f, 5)
    if isinstance(v, str):
        return f'({v})*{f}'
    return v


def scale_channel(ch, f):
    """Scale a Bedrock position channel (vector, keyframe map, or pre/post keyframes)."""
    if isinstance(ch, list):
        return [scale_value(v, f) for v in ch]
    if isinstance(ch, dict):
        out = {}
        for k, v in ch.items():
            if k in ('lerp_mode',):
                out[k] = v
            else:
                out[k] = scale_channel(v, f)
        return out
    return scale_value(ch, f)


# AntiNaturaL animations used by the entity
KEEP = ['standing', 'walking', 'sitting', 'sleeping', 'takeoff', 'running_takeoff', 'landing', 'flying', 'gliding',
        'flying_up', 'diving', 'hovering', 'roar', 'dracarys', 'Yawn']


def write_animations(src, bone_names, path):
    a = json.load(open(src))
    out = {}
    for full, anim in a['animations'].items():
        short = full.split('.')[-1]
        if short not in KEEP:
            continue
        bones = {}
        for b, ch in anim.get('bones', {}).items():
            if b not in bone_names:
                continue
            ch = dict(ch)
            if 'position' in ch:
                ch['position'] = scale_channel(ch['position'], 1.0 / SCALE)
            ch.pop('scale', None)
            bones[b] = ch
        # Ice and Fire has a fifth tail segment; let it follow the fourth when the animation does not move it
        if 'Tail4' in bones and 'Tail5' not in bones and 'rotation' in bones['Tail4']:
            bones['Tail5'] = {'rotation': bones['Tail4']['rotation']}
        new = {k: v for k, v in anim.items() if k != 'bones'}
        new['bones'] = bones
        out['animation.titans.black_dragon.' + short.lower()] = new
    os.makedirs(os.path.dirname(path), exist_ok=True)
    json.dump({'format_version': '1.8.0', 'animations': out}, open(path, 'w'), indent=1)
    return out


def main():
    tbl, tex, eyes, anim_src, res = sys.argv[1:6]
    model, nodes = load_tabula(tbl)
    compute_world(nodes)
    assign_names(nodes)
    by_out, extra = build_bones(nodes)
    assets = os.path.join(res, 'assets', 'titans')
    bones = write_geo(model, nodes, extra, os.path.join(assets, 'geo', 'black_dragon.geo.json'))
    names = {b['name'] for b in bones}
    anims = write_animations(anim_src, names, os.path.join(assets, 'animations', 'black_dragon.animation.json'))
    tdir = os.path.join(assets, 'textures', 'entity')
    os.makedirs(tdir, exist_ok=True)
    shutil.copyfile(tex, os.path.join(tdir, 'black_dragon.png'))
    shutil.copyfile(eyes, os.path.join(tdir, 'black_dragon_eyes.png'))
    ys = [c['origin'][1] for b in bones for c in b.get('cubes', [])]
    print(f'{len(bones)} bones, {len(anims)} animations, lowest cube y {min(ys):.2f}')


if __name__ == '__main__':
    main()
