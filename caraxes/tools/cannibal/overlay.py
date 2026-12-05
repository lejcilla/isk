#!/usr/bin/env python3
"""Overlay a left-side render of the head on the side-view reference picture (reference image 4).

usage: overlay.py <geo.json> <texture.png> <reference.png> <out.png> [alpha]
The render is drawn in the picture's own pixels through refmap, so horn by horn the two can be compared.
"""
import json
import sys

from PIL import Image

sys.path.insert(0, __file__.rsplit('/', 1)[0])
import georender as gr  # noqa: E402
import preview  # noqa: E402
import refmap  # noqa: E402


def main():
    geo_p, tex_p, ref_p, out_p = sys.argv[1:5]
    alpha = float(sys.argv[5]) if len(sys.argv) > 5 else 0.55
    geo = json.load(open(geo_p))
    ref = Image.open(ref_p).convert('RGB')
    W, H, tz, ty = 1400, 1000, -62.0, 36.0
    sc = refmap.SCALE
    ortho = H / sc
    q = gr.collect(geo, preview.bone_set(geo, 'head'))
    bg = (1.0, 0.0, 1.0)
    im = gr.render(q, Image.open(tex_p), W, H, -90, 0, 600, [0, ty, tz], ortho=ortho, bg=bg)
    # picture px -> model (z, y) -> render px, both affine
    z0, y0 = refmap.ref2model(0, 0)
    zx, yx = refmap.ref2model(1, 0)
    zy, yy = refmap.ref2model(0, 1)
    def rp(z, y):
        return W / 2 + (z - tz) * sc, H / 2 - (y - ty) * sc
    ox, oy = rp(z0, y0)
    ax, ay = rp(zx, yx)
    bx, by = rp(zy, yy)
    coeffs = (ax - ox, bx - ox, ox, ay - oy, by - oy, oy)
    warped = im.transform(ref.size, Image.AFFINE, coeffs, resample=Image.NEAREST, fillcolor=(255, 0, 255))
    mask = Image.eval(warped.convert('RGB').split()[1], lambda v: 255)
    px = warped.load()
    m = Image.new('L', ref.size, 0)
    mp = m.load()
    for yv in range(ref.size[1]):
        for xv in range(ref.size[0]):
            r, g, b = px[xv, yv]
            if not (r > 250 and g < 5 and b > 250):
                mp[xv, yv] = int(255 * alpha)
    out = Image.composite(warped, ref, m)
    side = Image.new('RGB', (ref.size[0] * 2, ref.size[1]))
    side.paste(out, (0, 0))
    side.paste(Image.composite(warped, Image.new('RGB', ref.size, (140, 150, 165)), m.point(lambda v: 255 if v else 0)), (ref.size[0], 0))
    side.save(out_p)


if __name__ == '__main__':
    main()
