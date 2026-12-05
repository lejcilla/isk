# Vhagar horn fix (Titans of the Wild 0.20.2 → 0.20.3)

Vhagar's head horns, remade to match the "Book Vhagar" concept art.
Both Vhagars in the mod (`caraxes:vhagar` and `titans_fs:vhagar_hotd`) use this one model,
`assets/titans_fs/geo/entity/vhagar_hotd.geo.json`, with `textures/entity/vhagar.png`.

![before / after](before_after.png)

## What changed

Removed:
* the ram horn that curled down past the jaw
* the spikes along the lips and on the lower jaw (the "horns coming out of the mouth")
* the three upright crest rows and the small nose spikes

Added, on each side (angles and lengths measured on the reference picture):

| Horn | Where it grows | Direction |
| --- | --- | --- |
| H4 | brow, above the eye | steep, up and back |
| H2 | top of the head (the big upright horn) | up and back |
| H3, H5 | behind it | fanning lower and lower |
| H1 | back of the skull, the longest horn | swept back along the neck |
| H6 | back of the head, at eye height | back |
| H7 | big cheek horn, below and behind the eye | straight back |
| H8 | short horn behind the jaw hinge | back and down |
| B1–B3 | small spikes on the brow ridge | |

The crown grows from a raised bony crest behind the eye, as in the picture. The crown horns are golden
and the cheek horns ivory. The skull, jaw, neck spikes, all other bones and all animations are unchanged.
Nothing is attached to the lower jaw any more.

![overlay](overlay_vs_reference.png)

*Overlay: the model's right-side horns in flat colours over the reference, with the horn axes measured on
the picture in yellow, eye on eye. The angles match. The roots sit a little lower than in the picture,
because the model's skull is lower and flatter than the painted one.*

## Rebuild

```
python3 tools/vhagar_horns.py original_0.20.2/vhagar_hotd.geo.json original_0.20.2/vhagar.png \
    fixed/vhagar_hotd.geo.json fixed/vhagar.png
python3 tools/patch_jar.py titans_of_the_wild-0.20.2.jar titans_of_the_wild-0.20.3.jar \
    assets/titans_fs/geo/entity/vhagar_hotd.geo.json=fixed/vhagar_hotd.geo.json \
    assets/titans_fs/textures/entity/vhagar.png=fixed/vhagar.png
```

Horns are listed in `HORNS` in `tools/vhagar_horns.py` (root, angle, splay, length, thickness, bend).

Preview without the game:

```
python3 tools/georender.py fixed/vhagar_hotd.geo.json fixed/vhagar.png side.png \
    --bones Head,Lowerjaw,Neck,Neck2 --yaw 90 --ortho 150 --target 0,100,-300
python3 tools/compare.py fixed/vhagar_hotd.geo.json fixed/vhagar.png reference.png compare.png
```
