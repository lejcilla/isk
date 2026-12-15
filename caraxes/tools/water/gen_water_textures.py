"""Writes the particle textures of the dragon's downwash on water.

    python3 tools/water/gen_water_textures.py src/main/resources/assets/caraxes/textures/particle

water_ripple.png  a band across the ring: v = 0 is the inner edge, v = 1 the outer edge. A bright crest near the
                  outside, a faint shadowed trough inside it and a weaker second crest behind; the same along u, so
                  the ring can be drawn from short pieces of it.
water_foam_N.png  blotchy white foam patches lying flat on the water.
water_mist_N.png  soft round puffs of spray.
"""
import math
import os
import sys

import numpy as np
from PIL import Image

N = 32


def save(path, rgba):
    img = np.clip(rgba * 255.0 + 0.5, 0, 255).astype(np.uint8)
    Image.fromarray(img, "RGBA").save(path)


def bump(v, centre, width):
    return np.exp(-((v - centre) / width) ** 2)


def ripple():
    v = (np.arange(N) + 0.5) / N
    crest = bump(v, 0.70, 0.085)
    second = 0.45 * bump(v, 0.34, 0.075)
    trough = 0.35 * bump(v, 0.52, 0.09)
    edge = np.clip(np.minimum(v, 1.0 - v) / 0.12, 0.0, 1.0)
    alpha = np.clip(crest + second + trough, 0.0, 1.0) * edge
    # the trough is a shadow: darker and bluer than the white crests
    light = np.clip((crest + second) / np.maximum(crest + second + trough, 1e-6), 0.0, 1.0)
    r = 0.55 + 0.45 * light
    g = 0.66 + 0.34 * light
    b = 0.78 + 0.22 * light
    col = np.stack([r, g, b, alpha], axis=-1)  # (N, 4) along v
    rgba = np.repeat(col[:, None, :], N, axis=1)  # rows = v, columns = u
    return rgba


def value_noise(rng, cells):
    grid = rng.random((cells + 1, cells + 1))
    xs = np.linspace(0, cells, N, endpoint=False) + cells / N / 2
    x0 = np.floor(xs).astype(int)
    t = xs - x0
    t = t * t * (3 - 2 * t)
    a = grid[x0][:, x0]
    b = grid[x0 + 1][:, x0]
    c = grid[x0][:, x0 + 1]
    d = grid[x0 + 1][:, x0 + 1]
    ty = t[:, None]
    tx = t[None, :]
    return (a * (1 - ty) + b * ty) * (1 - tx) + (c * (1 - ty) + d * ty) * tx


def radius():
    c = (np.arange(N) + 0.5) / N * 2.0 - 1.0
    return np.sqrt(c[:, None] ** 2 + c[None, :] ** 2)


def foam(seed):
    rng = np.random.default_rng(seed)
    n = 0.6 * value_noise(rng, 4) + 0.4 * value_noise(rng, 8)
    r = radius()
    fall = np.clip(1.0 - r, 0.0, 1.0) ** 0.7
    alpha = np.clip((n * fall - 0.18) / 0.32, 0.0, 1.0) * np.clip((1.0 - r) / 0.25, 0.0, 1.0)
    rgba = np.zeros((N, N, 4))
    rgba[..., 0] = 0.92 + 0.08 * n
    rgba[..., 1] = 0.96 + 0.04 * n
    rgba[..., 2] = 1.0
    rgba[..., 3] = alpha * 0.95
    return rgba


def mist(seed):
    rng = np.random.default_rng(seed)
    n = 0.5 * value_noise(rng, 3) + 0.5 * value_noise(rng, 6)
    r = radius()
    soft = np.clip(1.0 - r, 0.0, 1.0) ** 1.3
    alpha = np.clip(soft * (0.55 + 0.45 * n) * 1.1, 0.0, 1.0)
    rgba = np.zeros((N, N, 4))
    rgba[..., 0] = 0.94
    rgba[..., 1] = 0.97
    rgba[..., 2] = 1.0
    rgba[..., 3] = alpha
    return rgba


def main():
    out = sys.argv[1]
    os.makedirs(out, exist_ok=True)
    save(os.path.join(out, "water_ripple.png"), ripple())
    for i in range(3):
        save(os.path.join(out, "water_foam_%d.png" % i), foam(11 + i))
    for i in range(2):
        save(os.path.join(out, "water_mist_%d.png" % i), mist(31 + i))


if __name__ == "__main__":
    main()
