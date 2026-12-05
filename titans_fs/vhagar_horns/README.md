# Vhagar: horns, dorsal spikes and dark repaint (Titans of the Wild 0.20.2 → 0.20.6)

Vhagar's head horns and the spikes along her neck and back, remade after the "Book Vhagar" concept art,
and her whole body repainted dark to match it. Both Vhagars in the mod (`caraxes:vhagar` and `titans_fs:vhagar_hotd`) use this one model,
`assets/titans_fs/geo/entity/vhagar_hotd.geo.json`, with `textures/entity/vhagar.png`.

![before / after](before_after.png)

*0.20.5 against 0.20.6, previewed with the game's own face lighting.*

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

Shape (0.20.4):
* Every horn is a smooth curve of short tapering segments.
* The thick part of every horn is eight-sided. Each segment there has a second box turned 45° about the
  horn's axis.
  * Those boxes hang in one small bone per horn (`horn_<name>_r` / `_l`, children of `Head`).
  * The bone's X/Y rotation supplies the 45° roll, so no cube or bone uses a Z rotation.

0.20.5, horns grown from the head:
* Every horn starts in a wider, flared base, half sunk into the skull. The crown horns' bases merge into
  one bony ridge.
* No growth rings, grooves, stripes or scales. Each horn is one smooth gradient:
  1. the head's own skin colour at the root;
  2. dark bronze-brown;
  3. pale bone at the tip.
* The flared bases and the crest under the crown are painted with the same colour function as the head
  skin around them.
* Lighting fixes. The game shades each box face by its direction, so the tool paints some faces darker
  or lighter to make up for it:
  * Segment end faces: where one segment meets the next, a thin rim of the wider segment's end face shows.
    Each part of that rim is painted so it comes out as bright as the side next to it, so it does not
    draw a line around the horn.
  * Flared bases and horn roots: these are painted to come out as bright as the skull surface they grow
    from.

0.20.5, dark repaint after the book art (`tools/vhagar_paint.py`):
* Every skin texel is painted again from where it sits on the dragon:
  * deep dark green flanks;
  * bronze / rust along the top of the head, the neck, the back and the tail;
  * dark grey-olive throat, jaw and belly;
  * dark red-brown wing membranes;
  * dark claws.
* Colour shifts only in large soft patches (smooth 3D noise), never in a scale or tile pattern.
* The old texture's own small detail is kept: nostrils, eye rims, the lip line, membrane veins.
* Eyes, teeth and the red mouth are untouched.
* On average the skin is about a third darker than before.

0.20.6, dorsal spikes:
* Removed the old spikes: two rows of stepped, black spikes along the left and right edges of the neck
  and back.
* Added one row of 15 spikes down the middle instead, built like the horns. Each spike has:
  * a flared base in the skin's bronze;
  * a curve that leans back toward the tail;
  * a smooth fade to pale bone at the tip;
  * an eight-sided thick part.
* Sizes: small just behind the head, biggest along the neck, smaller again toward the end of the back.
* The row leaves a gap at the saddle, where the rider sits.
* Each spike hangs in the bone of the neck or back segment under it, so it bends with the neck. The
  45° boxes hang in one small bone per spike, `spike_<n>`.
* The spikes are listed in `SPIKES` in `tools/vhagar_horns.py`.

Unchanged: the skull, the jaw, the body boxes of the neck and back, every other bone and all animations.
Nothing is attached to the lower jaw. The model goes from 304 to 748 boxes.

![overlay](overlay_vs_reference.png)

*Overlay: the model's right-side horns in flat colours over the reference, eye on eye, with the horn
axes measured on the picture in yellow. The roots sit a little lower than in the picture, because the
model's skull is lower and flatter than the painted one.*

## Rebuild

```
python3 tools/vhagar_paint.py original_0.20.2/vhagar_hotd.geo.json original_0.20.2/vhagar.png body.png
python3 tools/vhagar_horns.py original_0.20.2/vhagar_hotd.geo.json body.png \
    fixed/vhagar_hotd.geo.json fixed/vhagar.png fixed/map.json
python3 tools/patch_jar.py titans_of_the_wild-0.20.2.jar titans_of_the_wild-0.20.6.jar \
    assets/titans_fs/geo/entity/vhagar_hotd.geo.json=fixed/vhagar_hotd.geo.json \
    assets/titans_fs/textures/entity/vhagar.png=fixed/vhagar.png
```

The output is the same every run.

Where to change things:
* Body colours: the palette at the top of `tools/vhagar_paint.py`.
* Horn table: `HORNS` in `tools/vhagar_horns.py`. Each entry gives the root, the angle curve
  `th0 + a*t + b*t²`, the splay curve, the length, the root and tip thickness, and the colour ramp.
* Dorsal spikes: `SPIKES` (bone, position, length, thickness) and `SPIKE_ANGLE` (how far they lean back).
* Horn colours: `RAMPS`. Flared base shape: `FLARE`.

Preview without the game. The previews use Minecraft's two entity lights. `map.json` lets `compare.py`
colour each horn.

```
python3 tools/georender.py fixed/vhagar_hotd.geo.json fixed/vhagar.png side.png \
    --bones Head,Lowerjaw,Neck,Neck2,Neck3,Body --yaw 90 --pitch 5 --ortho 230 --target=0,140,-220
python3 tools/compare.py fixed/vhagar_hotd.geo.json fixed/vhagar.png reference.png compare.png
python3 tools/sheet.py before_after.png "before=old.geo.json:old.png" "after=fixed/vhagar_hotd.geo.json:fixed/vhagar.png"
```
