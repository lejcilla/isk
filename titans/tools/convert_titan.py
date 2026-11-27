#!/usr/bin/env python3
"""
Builds the Titans black dragon model.

* body, legs, neck and tail: the Ice and Fire lightning dragon (Tabula model, wyvern body plan)
* head: a slimmer long-snouted head made from cubes (tools/titan_head.py)
* wings: the AntiNaturaL adult wings, scaled up and recoloured black
* animations: the AntiNaturaL adult robust dragon (Bedrock animations)

The Tabula model is converted to Bedrock/GeckoLib geometry with every rest rotation baked into the
cubes, so each bone has an identity rest frame like the AntiNaturaL bones. The bones are renamed and
regrouped to the AntiNaturaL skeleton so the AntiNaturaL animation channels drive them directly.

usage: convert_titan.py <iaf model.json> <iaf texture dir> <antinatural adult geo.json>
                        <antinatural adult texture png> <antinatural adult animation.json> <out resources dir>
"""
import json
import math
import os
import sys

import numpy as np
from PIL import Image

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import titan_head  # noqa: E402

# Tabula px are rendered 6x bigger (Ice and Fire adults render at 6.7-10x). Body animation translations
# (made for the AntiNaturaL body) are divided by this.
SCALE = 6.0
# AntiNaturaL wing px -> model px. 0.167 gives the same reach as the old Ice and Fire wing; 0.22 = 30% bigger.
WING_SCALE = 0.22

IAF_SKIN = 'black_5'

# ------------------------------------------------------------------ texture atlas (actual pixels)
# The Ice and Fire texture is 512x256 px for a 256x128 UV space (2 px per texel); the atlas keeps that
# density: [0,0]-[512,256] Ice and Fire, [512,0]-[1024,256] painted head, [0,256]-[1024,1280] AntiNaturaL.
ATLAS_W, ATLAS_H = 1024, 1280
HEAD_AREA = (512, 0, 1024, 256)
AN_OFFSET = (0, 256)


def rx(a):
    c, s = math.cos(a), math.sin(a)
    return np.array([[1, 0, 0], [0, c, -s], [0, s, c]])


def ry(a):
    c, s = math.cos(a), math.sin(a)
    return np.array([[c, 0, s], [0, 1, 0], [-s, 0, c]])


def rz(a):
    c, s = math.cos(a), math.sin(a)
    return np.array([[c, -s, 0], [s, c, 0], [0, 0, 1]])


def decompose_zyx(r):
    """R = Rz(a) Ry(b) Rx(c); returns radians (c, b, a)."""
    sb = max(-1.0, min(1.0, -r[2, 0]))
    b = math.asin(sb)
    if abs(sb) < 0.999999:
        c = math.atan2(r[2, 1], r[2, 2])
        a = math.atan2(r[1, 0], r[0, 0])
    else:
        c = math.atan2(-r[1, 2], r[1, 1])
        a = 0.0
    return c, b, a


def java_rotation(r_java):
    """Bedrock cube rotation for a Java-model-space rotation matrix (same Euler angles, see README)."""
    c, b, a = decompose_zyx(r_java)
    return [round(math.degrees(v), 4) for v in (c, b, a)]


def bedrock_rotation(r_file):
    """Bedrock rotation [rx, ry, rz] for a rotation matrix in Bedrock file space: R = Rz(-rz) Ry(ry) Rx(-rx)."""
    c, b, a = decompose_zyx(r_file)
    return [round(-math.degrees(c), 4), round(math.degrees(b), 4), round(-math.degrees(a), 4)]


def r4(v):
    return [round(float(x), 4) for x in v]


# ------------------------------------------------------------------ Ice and Fire body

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


def subtree(node):
    out = [node]
    for c in node.children:
        out += subtree(c)
    return out


# Ice and Fire bone -> AntiNaturaL bone. Bones not listed keep their own name and only follow their parent.
RENAME = {
    'BodyUpper': 'Body', 'BodyLower': 'Trunk',
    'Neck1': 'Neck3', 'Neck2': 'Neck2', 'Neck3': 'Neck', 'Head': 'Head',
    'Tail1': 'Tail', 'Tail2': 'Tail2', 'Tail3': 'Tail3', 'Tail4': 'Tail4', 'Tail5': 'Tail5',
    'ThighR': 'RightLeg', 'LegR': 'RightShin', 'ThighL': 'LeftLeg', 'LegL': 'LeftShin',
    'ToeR3': 'RightRightClaw', 'ToeR2': 'RightMiddleClaw', 'ToeR1': 'RightLeftClaw',
    'ToeL3': 'LeftRightClaw', 'ToeL2': 'LeftMiddleClaw', 'ToeL1': 'LeftLeftClaw',
}
FEET = {'RightFoot': 'RightShin', 'LeftFoot': 'LeftShin'}


def iaf_body(nodes):
    """Bones for the Ice and Fire body without its wings and head (those are replaced)."""
    drop = set()
    for n in nodes:
        if n.name.startswith('armL1') or n.name == 'Head':
            drop.update(id(x) for x in subtree(n))
    keep = [n for n in nodes if id(n) not in drop]
    used = set()
    for n in keep:
        name = RENAME.get(n.name, n.name).replace('.', '_')
        base, i = name, 2
        while name in used:
            name = f'{base}_{i}'
            i += 1
        used.add(name)
        n.out_name = name
    for n in keep:
        n.out_parent = n.parent.out_name if n.parent else None
    bones = []
    for foot, shin in FEET.items():
        toes = [n for n in keep if n.out_parent == shin]
        piv = np.mean([t.world_p for t in toes], axis=0)
        bones.append({'name': foot, 'parent': shin, 'pivot': r4(to_bedrock(piv))})
        for t in toes:
            t.out_parent = foot
    for n in keep:
        p_b = to_bedrock(n.world_p)
        d = np.array(n.dims, float)
        o = n.off
        cube = {'origin': r4(p_b + np.array([o[0], -(o[1] + d[1]), o[2]])), 'size': [int(v) for v in d],
                'uv': [int(n.tex[0]), int(n.tex[1])]}
        rot = java_rotation(n.world_r)
        if any(abs(v) > 1e-4 for v in rot):
            cube['pivot'] = r4(p_b)
            cube['rotation'] = rot
        if n.inflate:
            cube['inflate'] = n.inflate
        if n.mirror:
            cube['mirror'] = True
        b = {'name': n.out_name, 'pivot': r4(p_b), 'cubes': [cube]}
        if n.out_parent:
            b['parent'] = n.out_parent
        bones.append(b)
    head = next(n for n in nodes if n.name == 'Head')
    shoulders = {'Right': to_bedrock(next(n for n in nodes if n.name == 'armL1' and n.world_p[0] < 0).world_p),
                 'Left': to_bedrock(next(n for n in nodes if n.name == 'armL1' and n.world_p[0] > 0).world_p)}
    return bones, to_bedrock(head.world_p), shoulders


# ------------------------------------------------------------------ AntiNaturaL wings

def an_wings(an_geo, shoulders):
    """Copy both AntiNaturaL wing subtrees, scaled by WING_SCALE about the shoulder, onto our shoulders."""
    g = an_geo['minecraft:geometry'][0]
    parent = {b['name']: b.get('parent') for b in g['bones']}

    def under(n, root):
        while n:
            if n == root:
                return True
            n = parent[n]
        return False

    out = []
    names = set()
    for side in ('Right', 'Left'):
        root = side + 'Wing'
        src = next(b for b in g['bones'] if b['name'] == root)
        s_an = np.array(src['pivot'], float)
        s_t = shoulders[side]

        def tp(p):
            return r4(s_t + WING_SCALE * (np.array(p, float) - s_an))

        for b in g['bones']:
            if not under(b['name'], root):
                continue
            nb = {'name': b['name'], 'parent': 'Body' if b['name'] == root else b['parent'], 'pivot': tp(b['pivot'])}
            if b.get('rotation'):
                nb['rotation'] = b['rotation']
            cubes = []
            for c in b.get('cubes', []):
                nc = {'origin': tp(c['origin']), 'size': r4(WING_SCALE * np.array(c['size'], float))}
                if 'pivot' in c:
                    nc['pivot'] = tp(c['pivot'])
                if 'rotation' in c:
                    nc['rotation'] = c['rotation']
                if c.get('inflate'):
                    nc['inflate'] = round(c['inflate'] * WING_SCALE, 4)
                if c.get('mirror'):
                    nc['mirror'] = True
                nc['uv'] = an_uv(c['uv'], c['size'])
                cubes.append(nc)
            if cubes:
                nb['cubes'] = cubes
            out.append(nb)
            names.add(b['name'])
    return out, names


def an_uv(uv, size):
    """AntiNaturaL texture coordinates (1 px per texel) -> atlas texels (2 px per texel), always per-face."""
    ox, oy = AN_OFFSET
    if isinstance(uv, list):  # box UV -> explicit faces
        u, v = uv
        w, h, d = (math.floor(s) for s in size)
        uv = {'east': {'uv': [u, v + d], 'uv_size': [d, h]}, 'west': {'uv': [u + d + w, v + d], 'uv_size': [d, h]},
              'north': {'uv': [u + d, v + d], 'uv_size': [w, h]}, 'south': {'uv': [u + 2 * d + w, v + d], 'uv_size': [w, h]},
              'up': {'uv': [u + d, v], 'uv_size': [w, d]}, 'down': {'uv': [u + d + w, v + d], 'uv_size': [w, -d]}}
    out = {}
    for face, f in uv.items():
        nf = {'uv': [round((f['uv'][0] + ox) / 2, 4), round((f['uv'][1] + oy) / 2, 4)],
              'uv_size': [round(f['uv_size'][0] / 2, 4), round(f['uv_size'][1] / 2, 4)]}
        if 'uv_rotation' in f:
            nf['uv_rotation'] = f['uv_rotation']
        out[face] = nf
    return out


# ------------------------------------------------------------------ head

class Packer:
    """Shelf packer for painted head faces inside HEAD_AREA (actual pixels)."""

    def __init__(self, area):
        self.x0, self.y0, self.x1, self.y1 = area
        self.x, self.y, self.row = self.x0, self.y0, 0

    def place(self, w, h):
        if self.x + w + 1 > self.x1:
            self.x, self.y, self.row = self.x0, self.y + self.row + 1, 0
        if self.y + h > self.y1:
            raise RuntimeError('head texture area full')
        at = (self.x, self.y)
        self.x += w + 1
        self.row = max(self.row, h)
        return at


FACE_DIMS = {'north': (0, 1), 'south': (0, 1), 'east': (2, 1), 'west': (2, 1), 'up': (0, 2), 'down': (0, 2)}


def build_head(head_pivot, atlas, glow, sleep, tiles):
    """Cubes for the new head, painted into the atlas. Returns (Head cubes, Jaw cubes, jaw pivot, mouth)."""
    r_head = titan_head.rx(titan_head.HEAD_PITCH)
    packer = Packer(HEAD_AREA)
    cubes = {'Head': [], 'Jaw': []}
    for i, p in enumerate(titan_head.all_parts()):
        size = p['mx'] - p['mn']
        pivot = head_pivot + r_head @ p['pivot']
        cube = {'origin': r4(pivot + p['mn']), 'size': r4(size), 'pivot': r4(pivot),
                'rotation': bedrock_rotation(r_head @ p['rot'])}
        faces = {}
        for face, (a, b) in FACE_DIMS.items():
            w = max(1, int(math.ceil(size[a] * p['density'])))
            h = max(1, int(math.ceil(size[b] * p['density'])))
            x, y = packer.place(w, h)
            img = titan_head.face_image(p, face, w, h, tiles, seed=i * 7 + len(face))
            atlas.paste(Image.fromarray(img, 'RGBA'), (x, y))
            if p['mat'] == 'eye' and face in ('east', 'west'):
                glow.paste(Image.fromarray(titan_head.eye_glow(w, h), 'RGBA'), (x, y))
                sleep.paste(Image.fromarray(titan_head.eye_closed(w, h, tiles), 'RGBA'), (x, y))
            else:
                sleep.paste(Image.fromarray(img, 'RGBA'), (x, y))
            faces[face] = {'uv': [x / 2, y / 2], 'uv_size': [w / 2, h / 2]}
        cube['uv'] = faces
        cubes[p['bone']].append(cube)
    jaw_pivot = head_pivot + r_head @ np.array(titan_head.JAW_HINGE)
    mouth = head_pivot + r_head @ np.array(titan_head.MOUTH)
    return cubes['Head'], cubes['Jaw'], jaw_pivot, mouth


def scale_tiles(iaf_tex):
    """Small scale-pattern tiles cut from the Ice and Fire body texture (BodyUpper: uv 67,47 size 6x7x7)."""
    a = np.array(iaf_tex.convert('RGBA'))

    def cut(u, v, w, h):
        return a[v * 2:(v + h) * 2, u * 2:(u + w) * 2].copy()

    u, v, w, h, d = 67, 47, 6, 7, 7
    side = cut(u, v + d, d, h)
    top = cut(u + d, v, w, d)
    belly = cut(u + d + w, v, w, d)
    for t in (side, top, belly):
        t[..., 3] = 255
    # nearest 2x so the head matches the body's pixel size at 4 px per model px
    up2 = lambda t: t.repeat(2, axis=0).repeat(2, axis=1)  # noqa: E731
    return {'side': up2(side), 'top': up2(top), 'belly': up2(belly)}


# ------------------------------------------------------------------ geometry + textures

def recolour_black(img):
    """AntiNaturaL scarlet-black -> plain black/charcoal (keeps the shading and alpha)."""
    a = np.array(img.convert('RGBA')).astype(float)
    lum = 0.30 * a[..., 0] + 0.59 * a[..., 1] + 0.11 * a[..., 2]
    g = np.clip((lum / 255.0) ** 0.85 * 150, 0, 255)
    a[..., 0] = g
    a[..., 1] = g
    a[..., 2] = g * 1.04
    return Image.fromarray(np.clip(a, 0, 255).astype(np.uint8), 'RGBA')


def order_bones(bones):
    by = {b['name']: b for b in bones}
    out, done = [], set()

    def add(b):
        if b['name'] in done:
            return
        if b.get('parent'):
            add(by[b['parent']])
        out.append(b)
        done.add(b['name'])

    for b in bones:
        add(b)
    return out


# ------------------------------------------------------------------ animations

def scale_value(v, f):
    if isinstance(v, (int, float)):
        return round(v * f, 5)
    if isinstance(v, str):
        return f'({v})*{round(f, 5)}'
    return v


def scale_channel(ch, f):
    """Scale a Bedrock position channel (vector, keyframe map, or pre/post keyframes)."""
    if isinstance(ch, list):
        return [scale_value(v, f) for v in ch]
    if isinstance(ch, dict):
        return {k: (v if k == 'lerp_mode' else scale_channel(v, f)) for k, v in ch.items()}
    return scale_value(ch, f)


# AntiNaturaL animations used by the entity
KEEP = ['standing', 'walking', 'sitting', 'sleeping', 'takeoff', 'running_takeoff', 'landing', 'flying', 'gliding',
        'flying_up', 'diving', 'hovering', 'roar', 'dracarys', 'Yawn']


def write_animations(src, bone_names, wing_bones, path):
    a = json.load(open(src))
    out = {}
    for full, anim in a['animations'].items():
        short = full.split('.')[-1]
        if short not in KEEP or '.adult.' not in full:
            continue
        bones = {}
        for b, ch in anim.get('bones', {}).items():
            if b not in bone_names:
                continue
            ch = dict(ch)
            wing = b in wing_bones
            if 'position' in ch:
                ch['position'] = scale_channel(ch['position'], WING_SCALE if wing else 1.0 / SCALE)
            if not wing:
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
    tbl, iaf_tex_dir, an_geo_path, an_tex_path, anim_src, res = sys.argv[1:7]
    model, nodes = load_tabula(tbl)
    compute_world(nodes)
    body, head_pivot, shoulders = iaf_body(nodes)

    iaf = {k: Image.open(os.path.join(iaf_tex_dir, f'{IAF_SKIN}{s}.png')).convert('RGBA')
           for k, s in (('base', ''), ('eyes', '_eyes'), ('sleep', '_sleeping'))}
    atlas = Image.new('RGBA', (ATLAS_W, ATLAS_H), (0, 0, 0, 0))
    glow = Image.new('RGBA', (ATLAS_W, ATLAS_H), (0, 0, 0, 0))
    sleep = Image.new('RGBA', (ATLAS_W, ATLAS_H), (0, 0, 0, 0))
    atlas.paste(iaf['base'], (0, 0))
    glow.paste(iaf['eyes'], (0, 0))
    sleep.paste(iaf['sleep'], (0, 0))
    an_tex = recolour_black(Image.open(an_tex_path))
    atlas.paste(an_tex, AN_OFFSET)
    sleep.paste(an_tex, AN_OFFSET)

    head_cubes, jaw_cubes, jaw_pivot, mouth = build_head(head_pivot, atlas, glow, sleep, scale_tiles(iaf['base']))
    for b in body:
        if b['name'] == 'Neck':
            neck = b
    bones = body + [
        {'name': 'Head', 'parent': 'Neck', 'pivot': r4(head_pivot), 'cubes': head_cubes},
        {'name': 'Jaw', 'parent': 'Head', 'pivot': r4(jaw_pivot), 'cubes': jaw_cubes},
        {'name': 'firebreath', 'parent': 'Jaw', 'pivot': r4(mouth)},
    ]
    wings, wing_names = an_wings(json.load(open(an_geo_path)), shoulders)
    bones = order_bones(bones + wings)

    assets = os.path.join(res, 'assets', 'titans')
    geo = {'format_version': '1.12.0', 'minecraft:geometry': [{
        'description': {'identifier': 'geometry.titans.black_dragon', 'texture_width': ATLAS_W // 2,
                        'texture_height': ATLAS_H // 2, 'visible_bounds_width': 24, 'visible_bounds_height': 10,
                        'visible_bounds_offset': [0, 2, 0]},
        'bones': bones}]}
    os.makedirs(os.path.join(assets, 'geo'), exist_ok=True)
    json.dump(geo, open(os.path.join(assets, 'geo', 'black_dragon.geo.json'), 'w'), indent=1)
    tdir = os.path.join(assets, 'textures', 'entity')
    os.makedirs(tdir, exist_ok=True)
    atlas.save(os.path.join(tdir, 'black_dragon.png'), optimize=True)
    glow.save(os.path.join(tdir, 'black_dragon_eyes.png'), optimize=True)
    sleep.save(os.path.join(tdir, 'black_dragon_sleeping.png'), optimize=True)
    names = {b['name'] for b in bones}
    anims = write_animations(anim_src, names, wing_names, os.path.join(assets, 'animations', 'black_dragon.animation.json'))
    print(f'{len(bones)} bones, {len(anims)} animations')
    print('mouth (model px):', r4(mouth), '-> blocks:', r4(mouth * SCALE / 16))


if __name__ == '__main__':
    main()
