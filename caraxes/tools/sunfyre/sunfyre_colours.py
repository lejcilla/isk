"""Sunfyre's colours, after the fan art: one even honey gold with a cream belly, and one soft rose pink for the
crest, the fins and the wings. Only the colours change: every pixel keeps its place and its share of the
original's light and dark, only much calmer (the original mixed tan, brown, olive and grey from pixel to pixel,
and streaked the wings pink and yellow).

recolour(img, geo) repaints the hide in place: each texel of a visible cube is gold, belly or pink by where it
sits and what colour it was. recolour_membrane(mem) repaints the wing membrane texture.
"""
import os
import sys

import numpy as np
from scipy.ndimage import gaussian_filter

sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'cannibal'))
import cannibal_build as cb  # noqa: E402  (box texels and colour ramps)

# the hide: the fan art's gold (226, 168, 77), lighter toward (252, 228, 150), deeper toward amber
GOLD = [(0.0, (150, 90, 30)), (0.3, (200, 135, 45)), (0.55, (228, 170, 70)), (0.8, (243, 200, 105)),
        (1.0, (252, 228, 150))]
# under the chest, neck, tail and jaw: pale cream gold
BELLY = [(0.0, (214, 150, 64)), (0.5, (244, 204, 124)), (1.0, (252, 230, 170))]
# the fins, the crest's webbing and the mouth: the fan art's rose pink (225, 138, 119)
PINK = [(0.0, (178, 84, 88)), (0.5, (222, 128, 122)), (1.0, (244, 180, 158))]
# the horns: golden ivory, warmer at the root
IVORY = [(0.0, (222, 164, 76)), (0.45, (242, 206, 128)), (1.0, (255, 240, 196))]
# the crest's spines: the hide's gold, a little deeper at the root
SPINE = [(0.0, (196, 132, 50)), (0.5, (226, 168, 72)), (1.0, (246, 212, 130))]
# the wings: rose pink out to the trailing edge, peach gold along the arm and the body
WING_PINK = np.array((228, 136, 124.0))
WING_GOLD = np.array((242, 192, 118.0))

MID = 0.56        # where an average pixel of the hide falls on its ramp
CALM = 0.11       # how far one standard deviation of the original's light and dark moves along the ramp
WING_CALM = 0.25  # how much of the wings' fine light and dark is kept

# bones whose cubes are never seen (saddles and bags are hidden in the game; the old flat wing panels too)
HIDDEN = {'teenSaddleMain', 'SaddleNeck', 'Saddle', 'SaddleLB', 'SaddleTail', 'BagL', 'BagR'}
# kept as they are: the eyes and the tongue
KEEP = {'drogon', 'tongue', 'tongue2'}


def _hue_sat(rgb):
    mx, mn = rgb.max(-1), rgb.min(-1)
    d = np.maximum(mx - mn, 1e-6)
    r, g, b = rgb[..., 0], rgb[..., 1], rgb[..., 2]
    h = np.where(mx == r, ((g - b) / d) % 6, np.where(mx == g, (b - r) / d + 2, (r - g) / d + 4)) * 60
    return h, (mx - mn) / np.maximum(mx, 1e-6)


def _luma(rgb):
    return rgb @ np.array([0.299, 0.587, 0.114])


def _calm(y, mask):
    """Each pixel's place on a ramp: the average at MID, one standard deviation CALM either way."""
    m, s = y[mask].mean(), max(y[mask].std(), 1.0)
    return np.clip(MID + CALM * (y - m) / s, 0, 1)


def _hidden(by, name):
    while name:
        if name in HIDDEN or name.endswith('_membrane'):
            return True
        name = by[name].get('parent')
    return False


def recolour(img, geo):
    """Repaint img (RGBA uint8, the texture of geo) in place."""
    by = {b['name']: b for b in geo['bones']}
    tex = img.shape[0]
    hide = np.zeros(img.shape[:2], bool)
    belly = np.zeros(img.shape[:2], bool)
    for b in geo['bones']:
        if _hidden(by, b['name']) or b['name'] in KEEP:
            continue
        for c in b.get('cubes', []):
            for X, Y, _, n in cb.box_texels(c, geo['description']['texture_width'], 1):
                ok = (X >= 0) & (X < tex) & (Y >= 0) & (Y < tex)
                hide[Y[ok], X[ok]] = True
                if n[1] < -0.5:
                    belly[Y[ok], X[ok]] = True
    hide &= img[..., 3] > 0
    rgb = img[..., :3].astype(float)
    h, s = _hue_sat(rgb)
    y = _luma(rgb)
    pink = hide & (s > 0.3) & ((h > 320) | (h < 15))
    gold = hide & ~pink & ~belly
    under = hide & ~pink & belly
    for mask, pal in ((gold, GOLD), (under, BELLY), (pink, PINK)):
        if mask.any():
            t = _calm(y, mask)
            rgb[mask] = cb.ramp(pal, t[mask])
    img[..., :3] = np.where(hide[..., None], np.clip(rgb, 0, 255).round(), img[..., :3]).astype(img.dtype)
    return {'gold': int(gold.sum()), 'belly': int(under.sum()), 'pink': int(pink.sum())}


def recolour_membrane(mem):
    """Repaint the wing membrane texture (RGBA uint8) in place: one smooth, wide blend from peach gold where the
    original was mostly gold (along the arm and the body) to rose pink where it was mostly pink, with a little of
    its fine light and dark. Its pink and yellow streaks go."""
    rgb = mem[..., :3].astype(float)
    h, s = _hue_sat(rgb)
    # goldness: 0 at the original's pink (hue 340-360 and 0-10), 1 at its yellow (hue 30 and over)
    hh = np.where(h > 180, h - 360, h)
    g = np.clip((hh - 8) / 22, 0, 1)
    # the wing itself: every pixel but the flat colour round it (the commonest one)
    flat = np.unique(rgb.reshape(-1, 3), axis=0, return_counts=True)
    flat = flat[0][flat[1].argmax()]
    wing = (np.abs(rgb - flat).sum(-1) > 6).astype(float)
    sig = mem.shape[0] / 9
    g = gaussian_filter(g * wing, sig) / np.maximum(gaussian_filter(wing, sig), 1e-3)
    g = np.clip(g, 0, 1)
    g = g * g * (3 - 2 * g)
    y = _luma(rgb)
    fine = (y - gaussian_filter(y, mem.shape[0] / 128)) * WING_CALM
    col = WING_PINK + (WING_GOLD - WING_PINK) * g[..., None] + fine[..., None]
    mem[..., :3] = np.clip(col, 0, 255).round().astype(mem.dtype)
