# Vhagar horn fix (Titans of the Wild 0.20.2 → 0.20.4)

Vhagar's head horns, remade after the "Book Vhagar" concept art: curved, rounded, ringed and coloured to
match her olive body. Both Vhagars in the mod (`caraxes:vhagar` and `titans_fs:vhagar_hotd`) use this one
model, `assets/titans_fs/geo/entity/vhagar_hotd.geo.json`, with `textures/entity/vhagar.png`.

![before / after](before_after.png)

## What changed

Removed (0.20.3):
* the ram horn that curled down past the jaw
* the spikes along the lips and on the lower jaw (the "horns coming out of the mouth")
* the three upright crest rows and the small nose spikes

Added, on each side (chord angles and lengths measured on the reference picture):

| Horn | Where it grows | Shape |
| --- | --- | --- |
| H4 | brow, above the eye | rises steeply, arcs back |
| H2 | top of the head (the big upright horn) | tall arc sweeping back |
| H3, H5 | behind it | smaller arcs, fanning lower |
| H1 | back of the skull, the longest horn | dips along the neck, tip lifts again |
| H6 | back of the head, at eye height | runs back, tip turns up |
| H7 | big cheek horn, below and behind the eye | sweeps back, tip hooks up |
| H8 | short horn behind the jaw hinge | points down-back, hooks up |
| B1–B3 | small spikes on the brow ridge | curved back |

0.20.4 detail:
* Every horn is a smooth curve of short tapering segments, not a straight stick.
* The thick part of every horn is eight-sided: each segment there has a second box turned 45° about the
  horn's axis. Those boxes hang in one small bone per horn (`horn_<name>_r` / `_l`, children of `Head`).
  The bone's X/Y rotation supplies the 45° roll, so no cube or bone uses a Z rotation.
* Raised growth rings sit near the base of the big horns.
* Every box has its own painted texture patch: a smooth gradient along the horn, from the skin's dark
  olive-brown at the base to pale bone at the tip, with lengthwise grain and dark grooves at the rings. The
  bony crest the crown grows from is painted with olive-brown scales that fade into the skin's green.
* Skull, jaw, neck spikes, every other bone and all animations are unchanged. Nothing is attached to the
  lower jaw. The model goes from 304 to 640 boxes.

![overlay](overlay_vs_reference.png)

*Overlay: the model's right-side horns in flat colours over the reference, eye on eye, with the horn
axes measured on the picture in yellow. The roots sit a little lower than in the picture, because the
model's skull is lower and flatter than the painted one.*

## Rebuild

```
python3 tools/vhagar_horns.py original_0.20.2/vhagar_hotd.geo.json original_0.20.2/vhagar.png \
    fixed/vhagar_hotd.geo.json fixed/vhagar.png fixed/map.json
python3 tools/patch_jar.py titans_of_the_wild-0.20.2.jar titans_of_the_wild-0.20.4.jar \
    assets/titans_fs/geo/entity/vhagar_hotd.geo.json=fixed/vhagar_hotd.geo.json \
    assets/titans_fs/textures/entity/vhagar.png=fixed/vhagar.png
```

Horns are listed in `HORNS` in `tools/vhagar_horns.py`: root, angle curve `th0 + a*t + b*t²`, splay
curve, length, root and tip thickness, number of rings. Colours are in `RAMPS` and `CREST_*`. The output is
the same every run.

Preview without the game (`map.json` lets `compare.py` colour each horn):

```
python3 tools/georender.py fixed/vhagar_hotd.geo.json fixed/vhagar.png side.png \
    --bones Head,Lowerjaw,Neck,Neck2 --yaw 90 --ortho 150 --target 0,100,-300
python3 tools/compare.py fixed/vhagar_hotd.geo.json fixed/vhagar.png reference.png compare.png
```
