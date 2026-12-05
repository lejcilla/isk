#!/usr/bin/env python3
"""Before/after sheet: rows of views, columns of model versions.
usage: sheet.py out.png label1=geo1:tex1 label2=geo2:tex2 ..."""
import json
import sys

from PIL import Image, ImageDraw, ImageFont

sys.path.insert(0, __file__.rsplit('/', 1)[0])
import georender as gr  # noqa: E402

HEAD = {'Head', 'Lowerjaw', 'Neck', 'Neck2', 'Neck3', 'Body'}
VIEWS = [  # name, bones (None = all), yaw, pitch, dist, target, size, fov, ortho
    ('neck from the left', HEAD | {'Body2'}, -75, 8, 330, (0, 160, -235), (900, 800), 40, None),
    ('three-quarter, from above', HEAD | {'Body2'}, 50, 22, 420, (0, 150, -250), (900, 800), 40, None),
    ('right side', HEAD | {'Body2'}, 90, 5, 0, (0, 140, -220), (900, 800), 35, 230),
    ('front-left, from below', HEAD, -40, -12, 250, (0, 155, -315), (900, 800), 40, None),
    ('whole dragon', None, 55, 18, 1800, (-40, 120, -110), (900, 800), 35, None),
]


def main():
    out = sys.argv[1]
    cols = []
    for arg in sys.argv[2:]:
        label, rest = arg.split('=', 1)
        g, t = rest.split(':')
        cols.append((label, json.load(open(g)), Image.open(t)))
    try:
        font = ImageFont.truetype('/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf', 34)
    except OSError:
        font = ImageFont.load_default()
    rows = []
    for name, bones, yaw, pitch, dist, target, (w, h), fov, ortho in VIEWS:
        row = []
        for label, geo, tex in cols:
            only = None
            if bones:
                only = gr.with_rounding_bones(geo, bones)
            q = gr.collect(geo, only)
            row.append(gr.render(q, tex, w, h, yaw, pitch, dist or 400, target, fov, ortho))
        rows.append(row)
    pad, top = 12, 56
    W = max(sum(im.width for im in r) + pad * (len(r) - 1) for r in rows)
    H = top + sum(r[0].height for r in rows) + pad * (len(rows) - 1)
    sheet = Image.new('RGB', (W, H), (255, 255, 255))
    d = ImageDraw.Draw(sheet)
    y = top
    for r in rows:
        x = 0
        for (label, _, _), im in zip(cols, r):
            sheet.paste(im, (x, y))
            if y == top:
                d.text((x + 10, 10), label, fill=(20, 20, 20), font=font)
            x += im.width + pad
        y += r[0].height + pad
    sheet.save(out)


if __name__ == '__main__':
    main()
