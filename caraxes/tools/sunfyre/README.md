# Sunfyre (caraxes:sunfyre)

`sunfyre_head.py` remakes Sunfyre after the fan art: his colours, his head, and (with `sunfyre_body.py`) his
neck, body and tail. The wings keep the original's shape, and so do the legs, only stronger (`original/`). Everything new is plain boxes
with pixel textures, in the same Minecraft style as the rest of the dragon: blocks one unit across (a Minecraft
pixel) and one texture pixel per unit, plain colours without extra mottling.

- **Colours** (after the fan art; `sunfyre_colours.py`): only the colours change. Every pixel keeps its place and
  its share of the original's light and dark, only much calmer (`CALM`): the original mixed tan, brown, olive and
  grey from pixel to pixel and streaked the wings pink and yellow.
  - The hide is one honey gold (`GOLD`), and pale cream gold underneath (`BELLY`: every face turned down).
  - The fins, the crest's webbing and the mouth are one rose pink (`PINK`).
  - The horns are golden ivory (`IVORY`), and the crest's spines gold (`SPINE`).
  - The wings blend smoothly from peach gold along the arm and the body to rose pink toward the trailing edge
    (`WING_GOLD`, `WING_PINK`), following where the original was mostly gold or mostly pink, without its streaks.
  - The eyes, the teeth and the tongue keep their colours.
  - See-through pixels are made black, since the game adds the skin on top of itself in the sun (below).

- **Shape** (after the fan art's sleek, fishy head): the original skull, snout and jaw boxes go (`drogon2`
  21-22, `jaw` 0 and 3).
  - The new head is a sculpt of one-unit blocks (`G`), stepped like any Minecraft model. It has about 35 boxes,
    merged from the voxels (`greedy`).
  - Each section across it is rounded (a superellipse). Its height, width and roundness run along the head
    through smooth tables (`HEAD_H`, `HEAD_W`, `HEAD_N`; the jaw's `JAW_H`, `JAW_N`), with a blunt, rounded nose.
  - The head is big for his body: everything on it (its tables, brows, eyes' place, nostrils, horns, teeth,
    the crest's spines, the original's pieces left on it and its bones' pivots, such as the jaw's hinge) is
    drawn at the size it first had and made 1.3 times bigger about the back of the head on the lip line
    (`HEAD_SCALE`, `hz`, `hy`, `scale_head`). It is still made of one-unit blocks, only more of them: 25
    units long, 9.5 deep. The teeth are as many more (22 upper ones a side).
  - Brow ridges overhang the eyes (`BROW`).
  - The skin is the original head's, laid over the new shape at one texture pixel per unit, one per voxel
    face (`OldSkin`, `head_texels`):
    - top, sides, mouth and nose each come from the matching old face;
    - the grey-olive shade where the old horns sat is turned gold (`SKIN_GREY`);
    - nostrils are painted on the nose (`NOSTRILS`).
  - The throat, the planes round the jaw hinge and the cheek plates move in with the narrower head
    (`THROAT`, `INWARD`, `CHEEK_PLATES`). Four slanting plates by the hinge (`drogon2` 14 and 16, `jaw` 1 and
    2) go: they hung below the slimmer jaw, bits under the throat.
- **Eyes**: blocky, a dark pupil in front of an amber iris (`EYE_IRIS`), each a one-unit square plate on the side of the head
  (`eye_boxes`; the head is flat under them).
  - The plates are on bone `drogon` and 0.95 units tall in the game (`EYE_H`).
  - The game hides plates of that size to blink and while he sleeps, which leaves the skin under them: a shut
    eye. The old eye overlay (`drogon` 0) goes.
- **Neck, body and tail** (`sunfyre_body.py`, after the Cannibal's and Sheepstealer's smooth bodies): the
  original's big boxes go (`DROP`), from the back of the head to the tip of the tail, along with the fins
  along the neck.
  - One sculpt of one-unit blocks takes their place (`G`; two units long, `GZ`), merged into boxes
    (`best_greedy`, about 400). Each section across it is rounded (a superellipse about the height where it
    is widest), and its sizes run along the body through smooth tables (`SHAPE`, `TAIL_R`).
  - The neck is ten units longer (`DELTA`): its three bones spread out and the head with everything on it
    moves forward (`stretch_neck`). It is as big as the head where it meets it and thickens strongly all the
    way into the chest.
  - The body is stout: a deep, rounded chest (28 units deep, 22 across) under broad shoulders, where the
    wings' roots sit (`BULGES`), a waist hardly narrower, and round haunches over the thighs. It runs into the
    tail without a step.
  - The tail is shorter: its shaft, from where it leaves the hips to the spade, is half as long as the
    original's (`TAIL_FROM`, `TAIL_K`), and the spade keeps its size, moved in with it. Its bones, sizes,
    spikes, spade and skin are the original's places mapped along it (`tz`; `add_bones` moves the bones). It
    tapers from a thick root, as round as the hips, to a thin whip (`TAIL_R`).
  - Each bone gets the blocks along its own stretch of the spine, so the body still bends with the
    animations. The two bodies' roots (`drogon3`, `Lowerbody`) overlap a little (`PLUG`), so no gap opens
    between them as he moves. Faces that blocks of the same bone cover get no texture and are not drawn.
  - A row of gold spikes, one block thick, runs down the top of the neck from the crest, and another down the
    tail (`SPIKE_RUNS`).
  - The skin is the original's: each new face pixel takes its colour from the matching place on the old box
    it replaces (its top, side or belly), blended across the old boxes' joins (`Hide`, `SEAM`), one pixel per
    unit.
- **Hind legs** (`strengthen_legs`): as strong as the body. Each box of the thigh, shin and foot is 1.25 times
  as thick, though no longer, so the feet stand where they did (`LEG_THICK`). The toes spread with the foot, and
  both legs stand 1.5 units further out, so the thighs show beside the broad hips (`LEG_OUT`). Their skin
  stretches with them: its pixels are a little bigger than the body's. Before they change size, their skins
  are laid out face by face, the same pixels as their box layouts (`box_faces`). A mirrored box's skin reads the
  other way, which a face's negative width says.
- **Tail spade** (after the fan art: a big, whip-like end): a fan of nine gold spines, a block thick
  (`SPADE_RIBS`, `SPADE_TIP`), with pink webbing filling the whole fan in one plane. Its edge runs straight from
  tip to tip, a little past each (`SPADE_PAD`), so there are no holes between the spines and none stick out. A
  pixel is webbing when any of it is inside the edge. It is gold at the root and rose pink toward the edge
  (`SPADE_RAMP`), one pixel per unit. It sits on a bone of its own (`TailFin`, a child of `Tail5`), so it stays
  flat and rigid while the tail bends.
- **Horns** (after the fan art: a crown): the original short horns lying flat on the head go (`drogon2`
  cubes 0-12 and 18-20).
  - Each horn is a chain of small boxes whose direction turns smoothly (`HORNS`, `horn_dir`), tapering to
    its tip: a few chunky segments, one texture pixel per unit, ringed every three units (`HORN_RING`) and cream toward the tip.
  - The main horn sweeps back, then rises, its tip curving in toward the other's. A smaller crescent stands
    outside it, and two spikes fan back from the cheek.
- **Teeth** (after the Cannibal's and Sheepstealer's): the original flat tooth strips go (`drogon2` 23-26,
  `jaw` 4-7).
  - Curved needles of two or three stepped boxes line both lips (`tooth_rows`, `teeth`): 22 upper teeth, long and short in
    turn with a canine behind the muzzle, and the lower ones between them. The upper ones
    (on `drogon2`) hang just outside the lower jaw, and the lower ones (on `jaw`) stand just outside the snout,
    so they show with the mouth shut and move with the jaw.
  - Twelve of them (`CROOKED`, not mirrored) lean out at their own angles.
  - The rows are spaced along the whole longer jaw. No outer tooth stands on a step in the lips' width
    (`tooth_rows`, `STEP_CLEAR`), and each stands just outside the lips' width where it is (`jaw_x`).
  - Incisors stand at the front of the nose and chin (`TEETH_FRONT`), and an inner row on each block
    (`TEETH_IN`) fills the open mouth.
- **Crest** (the pink fin behind the head): the original flat fin goes (`Neck4` cube 2).
  - Seven gold spines rake back from behind the horns, each two stepped boxes, as long as the head is big
    (`CREST`).
  - Pink webbing fills the space between them in one plane down the middle, its top edge straight from tip to
    tip, covering them (`CREST_SAG`, `CREST_TIP`): no notches.
  - Gold at the root, rose pink above, one texture pixel per unit.
  - All of it is on `Neck4`, so it bends with the neck.

## In the game

His profile (`SUNFYRE` in `src/main/java/.../client/DragonProfile.java`) matches the new model: the mouth and
chin are where the bigger head has them (`head`: fire comes out of the mouth), the rider sits on his higher back
(`seat`), the wings' membranes meet his broad flanks just inside them (`flank`), the feet are where the legs
stand now (`legs`), and the tail's ends and thickness for the ground are the shorter tail's (`tail`).

- **Wings**: the original's last finger on each wing had a second rod (`wing10` cube 0) pointing back from the
  wrist past the membrane's edge, a stick out of the wing. It is kept, so the wings fold as before (the fold
  takes its angle from it), but has no faces, so it is drawn nowhere (`WING_RODS`).
- **Walking**: long, unhurried steps like Sheepstealer's, for his size (he is about two thirds as big):
  `gait(1.5F, 1.3F, 1.6F, 1.6F)`, longer strides, the front feet reaching further and lifting higher, the body
  swaying more with them. Sheepstealer's is `gait(2.0F, 1.35F, 2.1F, 1.9F)`.
- **Legs in flight**: they hang down and a little back, close together, like Meleys' (`flightLegs`, the
  pose `HangingLegs.SUNFYRE`), instead of being tucked up high and spread.
- **Golden fire**: his flames are particles of their own (`caraxes:sunfyre_flame`, `TintedFlameParticle.SUNFYRE`):
  a white-gold core that stays yellow-gold much longer than ordinary fire, then burns out through deep gold
  and bronze into dark smoke. His sparks and embers are gold too (`FireColors`).

## Shining in the sun

The mod's `SunShine` (client, `src/main/java/.../client/render/SunShine.java`) makes Sunfyre shine by day. His
profile sets `sunShine(0.28F)` in `DragonProfile`. Under an open sky in daylight:

- he is drawn as if lit by his own light (full-bright);
- 28% of his own colours are added on top, unshaded, so even his sides turned from the light glow;
- now and then a wave of brighter light runs down him from the nose to the tail;
- golden glints spark off his hide.

The wings' membranes are two sheets in one place, one for each side. The shine is drawn on them only from the
side being looked at, as the membranes themselves are: drawn from both sides at once, the two sheets would
fight over every square of the membrane and flicker in a pattern of squares (`SunShineRenderType.shineFront`).

It needs the sun on him: it fades with dusk, rain and storms, and needs open sky (sky light above 12 where
he is). At night, in caves, under a roof or deep shade, and in the Nether and the End he does not glow at all
and looks as any other dragon does. Flying in or out of the sun, it fades in and out over a second or so
rather than switching.

## Rebuild

From this folder:

```bash
python3 sunfyre_head.py original/sunfyre.geo.json original/sunfyre.png original/sunfyre_wing_membrane.png out
```

It takes a few seconds.

Then copy the output into the mod's resources:

```bash
cp out/sunfyre.geo.json ../../src/main/resources/assets/caraxes/geo/
```

```bash
cp out/sunfyre.png out/sunfyre_wing_membrane.png ../../src/main/resources/assets/caraxes/textures/entity/
```

## Preview

`../cannibal/preview.py` renders the rest pose. For the game's own poses, dump one with
`../preview/PoseDump.java` (`-Djaw=-38` opens the mouth) and render it with `../preview/render.py`
(`SHINE=0.28` before it shows him shining in the sun). `-Dhide=wings` leaves the wings out, to see the body.
