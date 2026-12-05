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
    ('front-left, from below', HEAD, -40, -12, 250, (0, 155, -315), (900, 800), 40, None),
    ('three-quarter, from above', HEAD, 35, 20, 210, (0, 150, -315), (900, 800), 40, None),
    ('right side', HEAD, 90, 0, 0, (0, 115, -300), (900, 800), 35, 125),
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
                only = set(bones) | {b['name'] for b in geo['minecraft:geometry'][0]['bones']
                                     if b.get('parent') == 'Head' and b['name'].startswith('horn_')}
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
