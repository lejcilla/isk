#!/usr/bin/env python3
"""Repaint Vhagar's body texture dark, after the "Book Vhagar" concept art.

usage: vhagar_paint.py <geo.json> <in.png> <out.png> [<debug_parts.png>]

The old texture is flat olive and khaki with light side strips. This paints every skin texel again
from where it sits on the dragon (rest pose, Bedrock model units):
  * deep, dark green flanks
  * bronze / rust along the top of the head, the neck, the back and the tail
  * dark grey-olive throat, jaw and belly
  * dark red-brown wing membranes, dark bronze dorsal spikes, dark horn-brown claws
The colour changes in soft, large patches (smooth noise in 3D, wavelength of a head's width), never
in a scale or tile pattern. The old texture's own small detail (nostrils, eye rims, lip line,
membrane veins, edge darkening) is kept as a brightness ratio against its blurred self. Eyes,
teeth, the red mouth and every texel that is not skin coloured are left exactly as they were.

The old horn cubes (Head 13+, Lowerjaw 10+), which vhagar_horns.py removes, are not painted.
"""
import json
import math
import sys

import numpy as np
from PIL import Image

sys.path.insert(0, __file__.rsplit('/', 1)[0])
import georender as gr  # noqa: E402

KEEP = {'Head': 13, 'Lowerjaw': 10}   # cubes past these are the old horns (removed by vhagar_horns.py)

# palette (texture colours; the game shades faces darker still)
GREEN = np.array((34, 52, 28), float)        # flanks: deep dark green
GREEN_HI = np.array((46, 68, 36), float)     # lighter green patches
BRONZE = np.array((82, 54, 34), float)       # dorsal: bronze / rust
BRONZE_DK = np.array((56, 40, 27), float)
BELLY = np.array((58, 58, 46), float)        # throat, jaw, belly: dark grey-olive
HEAD_GREY = np.array((48, 58, 40), float)    # snout and cheeks: grey-green
MEMBRANE = np.array((56, 36, 29), float)     # wing membrane: dark red-brown
MEMBRANE_HI = np.array((72, 46, 35), float)
SPIKE_BASE = np.array((48, 36, 26), float)   # dorsal spikes
SPIKE_TIP = np.array((104, 80, 54), float)
CLAW = np.array((54, 48, 40), float)

SPIKE_UVS = {(1300, 1200), (1410, 1200), (1520, 1200), (1630, 1200)}


def part_of(bone, c):
    s = c['size']
    uv = tuple(c['uv']) if isinstance(c.get('uv'), list) else None
    if uv in SPIKE_UVS:
        return 'spike'
    if bone.startswith('Wing') and min(s) == 0:
        return 'membrane'
    if bone.startswith('Claw'):
        return 'claw'
    if bone.startswith('Finger') and min(s) == 0:
        return 'claw'
    if bone in ('Head', 'Lowerjaw'):
        return 'jaw' if bone == 'Lowerjaw' else 'head'
    if bone.startswith('Neck'):
        return 'neck'
    if bone.startswith('Tail'):
        return 'tail'
    if bone.startswith('Wing'):
        return 'wingarm'
    if bone.startswith('Leg') or bone.startswith('Finger'):
        return 'leg'
    return 'body'


# ---------- smooth 3D value noise (soft patches, no cells or tiles) ----------
def _hash(ix, iy, iz, seed):
    h = (ix * 374761393 + iy * 668265263 + iz * 2147483647 + seed * 144665) & 0xFFFFFFFF
    h = ((h ^ (h >> 13)) * 1274126177) & 0xFFFFFFFF
    return ((h ^ (h >> 16)) & 0xFFFF) / 65535.0


def noise3(p, scale, seed):
    q = np.asarray(p, float) / scale
    i = np.floor(q).astype(np.int64)
    f = q - i
    f = f * f * (3 - 2 * f)
    out = 0.0
    for dx in (0, 1):
        for dy in (0, 1):
            for dz in (0, 1):
                w = ((f[..., 0] if dx else 1 - f[..., 0]) * (f[..., 1] if dy else 1 - f[..., 1])
                     * (f[..., 2] if dz else 1 - f[..., 2]))
                out = out + w * _hash(i[..., 0] + dx, i[..., 1] + dy, i[..., 2] + dz, seed)
    return out  # 0..1


def fbm(p, scale, seed):
    return (0.6 * noise3(p, scale, seed) + 0.3 * noise3(p, scale / 2.3, seed + 7)
            + 0.1 * noise3(p, scale / 5.1, seed + 13)) / 1.0


def smooth(a, b, x):
    t = np.clip((x - a) / (b - a), 0, 1)
    return t * t * (3 - 2 * t)


def mix(c0, c1, t):
    t = np.asarray(t, float)[..., None]
    return c0 * (1 - t) + c1 * t


def skin_colour(part, pos, nrm, h):
    """Colour of skin texels. pos, nrm: (N,3) rest-pose world position and outward normal (Bedrock
    model space, y up); h: (N,) height of the texel within its box's vertical extent (0 bottom, 1 top).
    Shared with vhagar_horns.py so the crest and the horn roots match the head exactly."""
    pos = np.atleast_2d(pos)
    nrm = np.atleast_2d(nrm)
    h = np.atleast_1d(h)
    ny = nrm[:, 1]
    patch = fbm(pos, 26.0, 3)          # big soft patches
    warm = fbm(pos, 15.0, 5)           # where bronze bleeds into the green
    # dorsal weight: tops of boxes, and the upper part of their sides
    dors = np.clip(smooth(0.35, 0.9, ny) + smooth(0.62, 1.0, h) * (np.abs(ny) < 0.5) * 0.85, 0, 1)
    belly = np.clip(smooth(-0.35, -0.9, ny) + smooth(0.38, 0.0, h) * (np.abs(ny) < 0.5) * 0.9, 0, 1)
    if part in ('head', 'jaw', 'crest'):
        base = mix(HEAD_GREY, GREEN, smooth(0.3, 0.7, patch) * 0.6)
        top = mix(BRONZE_DK, BRONZE, smooth(0.3, 0.8, warm))
        dw = dors * (0.75 if part != 'jaw' else 0.2)
        col = mix(base, top, dw * (0.55 + 0.45 * warm))
        col = mix(col, BELLY, belly * (0.9 if part == 'jaw' else 0.7))
    elif part == 'membrane':
        col = mix(MEMBRANE, MEMBRANE_HI, smooth(0.25, 0.8, patch))
        col = mix(col, BRONZE_DK, smooth(0.6, 0.9, warm) * 0.25)
    elif part == 'claw':
        col = np.repeat(CLAW[None], len(pos), 0)
    else:  # neck, body, tail, legs, wing arms
        base = mix(GREEN, GREEN_HI, smooth(0.35, 0.8, patch))
        top = mix(BRONZE_DK, BRONZE, smooth(0.25, 0.8, warm))
        dw = dors * (0.9 if part in ('neck', 'body', 'tail') else 0.6)
        col = mix(base, top, dw * (0.5 + 0.5 * warm))
        # a little bronze bleeds down the flanks in soft patches
        col = mix(col, BRONZE_DK, smooth(0.62, 0.9, warm) * (1 - belly) * 0.3)
        bw = 0.85 if part != 'wingarm' else 0.45
        col = mix(col, BELLY, belly * bw)
    # gentle value variation, still big and soft
    col = col * (0.9 + 0.2 * fbm(pos, 9.0, 11))[:, None]
    return col


def lum(a):
    return a[..., 0] * 0.299 + a[..., 1] * 0.587 + a[..., 2] * 0.114


def face_texels(P, UV, tw, th):
    """Integer texels of one face rect with their 3D positions (bilinear over the quad corners)."""
    a, b = UV[0] * [tw, th]
    w, h = (UV[2] - UV[0]) * [tw, th]
    if abs(w) < 0.5 or abs(h) < 0.5:
        return None
    x0, x1 = sorted((a, a + w))
    y0, y1 = sorted((b, b + h))
    xs = np.arange(int(round(x0)), int(round(x1)))
    ys = np.arange(int(round(y0)), int(round(y1)))
    if len(xs) == 0 or len(ys) == 0:
        return None
    X, Y = np.meshgrid(xs, ys)
    s = (X + 0.5 - a) / w
    t = (Y + 0.5 - b) / h
    pos = P[0][None, None] + s[..., None] * (P[1] - P[0]) + t[..., None] * (P[3] - P[0])
    return X.ravel(), Y.ravel(), pos.reshape(-1, 3), s.ravel(), t.ravel()


def cube_texels(geo, want):
    """For every face of every cube with want(bone, index, cube) true, yield
    (bone, index, cube, X, Y, pos, normal, h, along): integer texel coords, the texels' rest-pose positions
    and the face's outward normal (Bedrock model space), height within the box's vertical extent
    (0 bottom .. 1 top) and position along the box's own +z (0 at its -z end .. 1 at its +z end)."""
    g = geo['minecraft:geometry'][0]
    tw = g['description']['texture_width']
    th = g['description']['texture_height']
    W = gr.bone_transforms(g['bones'])
    for bn in g['bones']:
        M = W[bn['name']]
        for ci, c in enumerate(bn.get('cubes', [])):
            if not want(bn['name'], ci, c):
                continue
            Rc = np.eye(4)
            if c.get('rotation'):
                p = gr.jpt(c.get('pivot', [0, 0, 0]))
                R = gr.bed_rot(c['rotation'])
                Rc[:3, :3] = R
                Rc[:3, 3] = p - R @ p
            T = M @ Rc
            quads = gr.cube_quads(c, tw, th)
            if not quads:
                continue
            allP = np.concatenate([(T[:3, :3] @ P.T).T + T[:3, 3] for P, _ in quads])
            ctr = allP.mean(0)
            ylo, yhi = allP[:, 1].min(), allP[:, 1].max()
            zaxis = T[:3, :3] @ np.array([0, 0, 1.0])
            L = max(np.abs((allP - ctr) @ zaxis).max(), 1e-6)
            for P, UV in quads:
                Pw = (T[:3, :3] @ P.T).T + T[:3, 3]
                ft = face_texels(Pw, UV, tw, th)
                if ft is None:
                    continue
                X, Y, pos, _, _ = ft
                n = np.cross(Pw[1] - Pw[0], Pw[3] - Pw[0])
                if np.linalg.norm(n) < 1e-9:
                    continue
                n /= np.linalg.norm(n)
                if np.dot(n, Pw.mean(0) - ctr) < 0:
                    n = -n
                if min(c['size']) == 0 and n[1] < 0:  # planes: use the upward side
                    n = -n
                hh = (pos[:, 1] - ylo) / max(yhi - ylo, 1e-6)
                along = np.clip(0.5 + 0.5 * ((pos - ctr) @ zaxis) / L, 0, 1)
                # back to Bedrock space (x un-negated) so the paint is in model coordinates
                yield (bn['name'], ci, c, X, Y, pos * [-1, 1, 1], n * [-1, 1, 1], hh, along)


def gather(geo):
    """Per painted texel (x, y): (part, position, normal, h, along, bone, cube index); first cube wins."""
    owner = {}
    want = lambda b, ci, c: not (b in KEEP and ci >= KEEP[b])  # noqa: E731
    for bone, ci, c, X, Y, pos, n, hh, along in cube_texels(geo, want):
        part = part_of(bone, c)
        for k in range(len(X)):
            key = (int(X[k]), int(Y[k]))
            if key not in owner:
                owner[key] = (part, pos[k], n, hh[k], along[k], bone, ci)
    return owner


def keep_original(part, rgb, a):
    """Texels that are not skin: eyes, mouth, teeth, claws' pale marks, transparent ones."""
    r, g, b = rgb[:, 0], rgb[:, 1], rgb[:, 2]
    L = lum(rgb)
    keep = a < 128
    if part in ('head', 'jaw'):
        keep |= (g > 95) & (g - r > 30) & (g - b > 45)        # eyes
        keep |= (r > 24) & (r > 1.3 * g)                       # mouth, tongue, gums
        keep |= L > 150                                         # teeth
    else:
        keep |= L > 165
    return keep


def gauss(a, sigma):
    r = int(3 * sigma)
    k = np.exp(-0.5 * (np.arange(-r, r + 1) / sigma) ** 2)
    k /= k.sum()
    a = np.apply_along_axis(lambda m: np.convolve(m, k, 'same'), 0, a)
    return np.apply_along_axis(lambda m: np.convolve(m, k, 'same'), 1, a)


def repaint(geo, img, debug=None):
    a = np.asarray(img.convert('RGBA')).astype(float)
    out = a.copy()
    lum_img = lum(a[..., :3])
    owner = gather(geo)
    # blur of the old luminance, per box face only: build a mask image of painted texels
    mask = np.zeros(lum_img.shape, bool)
    for (x, y) in owner:
        mask[y, x] = a[y, x, 3] >= 128
    # normalised blur over painted texels (so face borders and transparency don't bleed in)
    bl = gauss(np.where(mask, lum_img, 0.0), 3.0)
    bm = gauss(mask.astype(float), 3.0)
    blur = bl / np.maximum(bm, 1e-3)
    by_part = {}
    for key, v in owner.items():
        by_part.setdefault(v[0], []).append((key, v))
    dbg_cols = {'head': (255, 0, 0), 'jaw': (255, 128, 0), 'neck': (0, 200, 0), 'body': (0, 120, 255),
                'tail': (0, 255, 255), 'leg': (255, 0, 255), 'wingarm': (255, 255, 0),
                'membrane': (128, 0, 64), 'spike': (255, 255, 255), 'claw': (128, 128, 128)}
    dbg = np.zeros_like(a) if debug else None
    for part, items in by_part.items():
        xs = np.array([k[0] for k, _ in items])
        ys = np.array([k[1] for k, _ in items])
        pos = np.array([v[1] for _, v in items])
        nrm = np.array([v[2] for _, v in items])
        hh = np.array([v[3] for _, v in items])
        al = np.array([v[4] for _, v in items])
        rgb = a[ys, xs, :3]
        keep = keep_original(part, rgb, a[ys, xs, 3])
        if part == 'spike':
            col = mix(SPIKE_BASE, SPIKE_TIP, smooth(0.15, 1.0, al))
        else:
            col = skin_colour(part, pos, nrm, hh)
        ratio = lum_img[ys, xs] / np.maximum(blur[ys, xs], 1.0)
        strength = 0.9 if part == 'membrane' else 0.75
        ratio = np.clip(ratio, 0.3, 1.25) ** strength
        new = np.clip(col * ratio[:, None], 0, 255)
        sel = ~keep
        out[ys[sel], xs[sel], :3] = new[sel]
        if dbg is not None:
            dbg[ys, xs, :3] = dbg_cols[part]
            dbg[ys, xs, 3] = 255
            dbg[ys[keep], xs[keep], :3] = (0, 0, 0)
    res = Image.fromarray(np.round(out).astype(np.uint8), 'RGBA')
    if dbg is not None:
        Image.fromarray(dbg.astype(np.uint8), 'RGBA').save(debug)
    return res


def main():
    geo_p, in_p, out_p = sys.argv[1:4]
    dbg = sys.argv[4] if len(sys.argv) > 4 else None
    geo = json.load(open(geo_p))
    res = repaint(geo, Image.open(in_p), dbg)
    res.save(out_p, optimize=True)


if __name__ == '__main__':
    main()
