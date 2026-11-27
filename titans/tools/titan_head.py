"""
The Titans dragon head: a slim, long-snouted head with swept-back brow horns, built from cubes.

Coordinates are head-local model px: origin at the neck joint (the Head bone pivot), -Z forward (snout),
+Y up, +X the dragon's left. Every part is mirrored to the other side when `mirror` is set.
Edit PARTS to reshape the head, then re-run convert_titan.py.
"""
import math

import numpy as np

# whole head pitched nose-down by this many degrees relative to the neck joint frame
HEAD_PITCH = -6.0
# where the lower jaw hinges (head-local)
JAW_HINGE = (0.0, -0.75, -0.4)


def rx(deg):
    a = math.radians(deg)
    c, s = math.cos(a), math.sin(a)
    return np.array([[1, 0, 0], [0, c, -s], [0, s, c]])


def ry(deg):
    a = math.radians(deg)
    c, s = math.cos(a), math.sin(a)
    return np.array([[c, 0, s], [0, 1, 0], [-s, 0, c]])


def rz(deg):
    a = math.radians(deg)
    c, s = math.cos(a), math.sin(a)
    return np.array([[c, -s, 0], [s, c, 0], [0, 0, 1]])


I3 = np.eye(3)


def box(name, mn, mx, mat='scale', bone='Head', mirror=False, density=4):
    """Axis-aligned part (head-local min/max corners)."""
    return dict(name=name, bone=bone, pivot=np.zeros(3), rot=I3, mn=np.array(mn, float), mx=np.array(mx, float),
                mat=mat, mirror=mirror, density=density)


def rod(name, pivot, rot, length, thick, mat='horn', bone='Head', mirror=False, taper=None, density=4):
    """A horn/spike segment: square rod starting at `pivot`, running along its local +Z for `length`."""
    t = thick / 2
    return dict(name=name, bone=bone, pivot=np.array(pivot, float), rot=rot, mn=np.array([-t, -t, 0.0]),
                mx=np.array([t, t, length]), mat=mat, mirror=mirror, density=density)


def chain(name, pivot, rot, segs, mat='horn', bone='Head', mirror=False):
    """Curving horn: list of (length, thickness, extra rotation applied before the segment)."""
    parts = []
    p = np.array(pivot, float)
    r = rot
    for i, (length, thick, bend) in enumerate(segs):
        r = r @ bend
        parts.append(rod(f'{name}{i + 1}', p, r, length, thick, mat=mat, bone=bone, mirror=mirror))
        p = p + r @ np.array([0, 0, length * 0.92])
    return parts


PARTS = [
    # ---- skull
    box('cranium', [-1.4, -0.9, -3.8], [1.4, 1.3, 0.9]),
    box('occiput', [-1.15, -0.8, 0.5], [1.15, 1.05, 1.9]),
    box('brow', [0.7, 0.8, -4.0], [1.7, 1.55, -1.3], mirror=True),
    box('cheek', [0.95, -0.85, -4.6], [1.6, 0.25, -0.7], mirror=True),
    box('eye', [1.38, 0.2, -3.45], [1.47, 0.7, -2.15], mat='eye', mirror=True, density=8),
    # ---- snout
    box('snout', [-1.0, -0.75, -8.9], [1.0, 0.95, -3.6]),
    box('nose', [-0.8, -0.75, -9.8], [0.8, 0.7, -8.8]),
    box('keel', [-0.3, 0.9, -7.9], [0.3, 1.2, -3.3]),
    box('nostril', [0.3, 0.6, -9.65], [0.82, 0.95, -8.55], mat='nostril', mirror=True, density=8),
    box('snout_ridge', [0.75, 0.7, -8.4], [1.12, 1.0, -4.2], mirror=True),
    box('upper_teeth', [-0.88, -1.08, -9.45], [0.88, -0.75, -3.9], mat='teeth_down', density=8),
    # ---- main horns: from the back of the brow, swept back, up and out
    *chain('horn', [1.05, 1.1, -0.9], ry(15) @ rx(3),
           [(4.2, 1.0, I3), (3.4, 0.72, rx(-8) @ ry(-4)), (2.6, 0.45, rx(-12)), (1.6, 0.25, rx(-14))], mirror=True),
    # ---- lower horns behind the eye
    *chain('horn_low', [1.5, 0.25, -1.3], ry(26) @ rx(10),
           [(2.9, 0.6, I3), (2.0, 0.36, rx(-10)), (1.2, 0.2, rx(-8))], mirror=True),
    *chain('horn_mid', [1.3, 0.8, -0.1], ry(20) @ rx(4), [(2.4, 0.45, I3), (1.5, 0.24, rx(-8))], mirror=True),
    # ---- crest along the top of the skull
    rod('crest1', [0, 1.25, -2.0], rx(-34), 1.1, 0.3),
    rod('crest2', [0, 1.25, -0.8], rx(-28), 1.5, 0.32),
    rod('crest3', [0, 1.0, 0.7], rx(-22), 1.7, 0.34),
    # ---- lower jaw
    box('jaw', [-0.9, -1.6, -9.3], [0.9, -0.95, -0.6], bone='Jaw', mat='jaw'),
    box('jaw_rear', [-1.3, -1.8, -3.4], [1.3, -0.8, 0.7], bone='Jaw', mat='jaw'),
    box('chin', [-0.72, -1.78, -9.2], [0.72, -1.35, -7.4], bone='Jaw', mat='jaw'),
    box('lower_teeth', [-0.8, -0.98, -9.05], [0.8, -0.7, -3.9], bone='Jaw', mat='teeth_up', density=8),
    # ---- jaw frills: spikes along the back of the jaw, pointing back, down and out
    rod('frill1', [1.15, -1.6, -2.6], ry(28) @ rx(22), 1.6, 0.32, bone='Jaw', mirror=True),
    rod('frill2', [1.25, -1.45, -1.3], ry(30) @ rx(16), 2.0, 0.36, bone='Jaw', mirror=True),
    rod('frill3', [1.2, -1.25, 0.1], ry(28) @ rx(8), 2.3, 0.38, bone='Jaw', mirror=True),
]

# front of the upper jaw, where the fire comes out (head-local)
MOUTH = (0.0, -0.9, -9.6)


def mirrored(p):
    """The same part on the dragon's right side (x -> -x)."""
    m = np.diag([-1.0, 1.0, 1.0])
    q = dict(p)
    q['name'] = p['name'] + '_r'
    q['pivot'] = m @ p['pivot']
    q['rot'] = m @ p['rot'] @ m
    mn, mx = m @ p['mn'], m @ p['mx']
    q['mn'], q['mx'] = np.minimum(mn, mx), np.maximum(mn, mx)
    return q


def all_parts():
    out = []
    for p in PARTS:
        if p['mirror']:
            left = dict(p)
            left['name'] = p['name'] + '_l'
            out += [left, mirrored(p)]
        else:
            out.append(p)
    return out


# ---------------------------------------------------------------- texture painting

def _noise(w, h, seed):
    rng = np.random.default_rng(seed)
    return rng.random((h, w))


def _tile(tile, w, h):
    """Repeat a tile image (H, W, 4 uint8) to w x h px."""
    th, tw = tile.shape[:2]
    reps = (h // th + 1, w // tw + 1, 1)
    return np.tile(tile, reps)[:h, :w].copy()


def face_image(part, face, w, h, tiles, seed):
    """RGBA uint8 array (h, w, 4) for one face of one part."""
    mat = part['mat']
    img = np.zeros((h, w, 4), np.uint8)
    img[..., 3] = 255
    side = face in ('north', 'south', 'east', 'west')

    def scales(kind):
        return _tile(tiles[kind], w, h)

    if mat in ('scale', 'jaw', 'eye', 'nostril'):
        if face == 'up':
            img = scales('top')
        elif face == 'down':
            img = scales('belly' if mat == 'jaw' else 'side')
        else:
            img = scales('side')
        if mat == 'jaw' and face == 'up':
            img = _mouth(w, h, seed)
        if mat == 'nostril' and face in ('up', 'north'):
            img = img.copy()
            cy, cx = h // 2, w // 2
            img[max(0, cy - 1):cy + 1, max(0, cx - 2):cx + 2, :3] = (8, 8, 10)
        if mat == 'eye' and face in ('east', 'west'):
            img = _eye(w, h)
        return img
    if mat == 'horn':
        n = _noise(w, h, seed)
        if side or face in ('up', 'down'):
            along = np.linspace(0, 1, w)[None, :] if face in ('east', 'west') else np.linspace(0, 1, h)[:, None]
            if face == 'east':
                along = along[:, ::-1]
            if face in ('up', 'down', 'north', 'south'):
                along = np.full((h, w), 0.5)
            base = np.array([34, 33, 36], float)
            tip = np.array([128, 124, 116], float)
            t = np.broadcast_to(along, (h, w))[..., None]
            col = base * (1 - t) + tip * t
            col *= (0.85 + 0.25 * n)[..., None]
            img[..., :3] = np.clip(col, 0, 255).astype(np.uint8)
        return img
    if mat in ('teeth_down', 'teeth_up'):
        img[..., :3] = (178, 172, 158)
        if side:
            # a row of fangs: triangles pointing down (upper teeth) or up (lower teeth)
            img[..., 3] = 0
            period = 4
            for x in range(w):
                k = (x % period) / (period - 1)
                tooth = 1 - abs(2 * k - 1)  # 0..1..0
                length = max(1, int(round(h * (0.35 + 0.65 * tooth))))
                if mat == 'teeth_down':
                    img[:length, x, 3] = 255
                else:
                    img[h - length:, x, 3] = 255
            img[..., :3] = (np.array([178, 172, 158]) * (0.85 + 0.15 * _noise(w, h, seed)[..., None])).astype(np.uint8)
        return img
    return img


def _mouth(w, h, seed):
    n = _noise(w, h, seed)
    img = np.zeros((h, w, 4), np.uint8)
    img[..., 0] = (70 + 40 * n).astype(np.uint8)
    img[..., 1] = (14 + 10 * n).astype(np.uint8)
    img[..., 2] = (18 + 10 * n).astype(np.uint8)
    img[..., 3] = 255
    return img


def _eye(w, h):
    """Dark socket with a pale ice-blue iris and a vertical slit."""
    img = np.zeros((h, w, 4), np.uint8)
    img[..., :3] = (14, 14, 18)
    img[..., 3] = 255
    yy, xx = np.mgrid[0:h, 0:w]
    cx, cy = (w - 1) / 2, (h - 1) / 2
    ell = ((xx - cx) / (w * 0.42)) ** 2 + ((yy - cy) / (h * 0.46)) ** 2
    iris = ell <= 1.0
    img[iris, :3] = (150, 205, 240)
    img[iris & (ell <= 0.45), :3] = (205, 235, 255)
    slit = iris & (np.abs(xx - cx) <= 0.6)
    img[slit, :3] = (10, 12, 20)
    return img


def eye_glow(w, h):
    img = _eye(w, h)
    dark = (img[..., 0] < 40)
    img[dark, 3] = 0
    return img


def eye_closed(w, h, tiles):
    img = _tile(tiles['side'], w, h)
    img[h // 2:h // 2 + 1, 1:w - 1, :3] = (6, 6, 8)
    return img
