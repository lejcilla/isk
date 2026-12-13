# Sunfyre (caraxes:sunfyre)

`sunfyre_head.py` changes Sunfyre's head and neck, and his colours. The rest of the model stays exactly as in
the original (`original/`). The new pieces are plain boxes with pixel textures, in the same Minecraft style as the
rest of the dragon.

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
  - The new head is a sculpt of half-size blocks (`G`, half a unit), so its curves are smooth while it stays
    blocky. It has about 125 boxes, merged from the voxels (`greedy`).
  - Each section across it is rounded (a superellipse). Its height, width and roundness run along the head
    through smooth tables (`HEAD_H`, `HEAD_W`, `HEAD_N`; the jaw's `JAW_H`, `JAW_N`). It is four units
    longer than the original's and slimmer, with a blunt, rounded nose.
  - Brow ridges overhang the eyes (`BROW`).
  - The skin is the original head's, laid over the new shape at two texture pixels per unit, one per voxel
    face (`OldSkin`, `head_texels`):
    - top, sides, mouth and nose each come from the matching old face;
    - each texel's sample wanders a little (`SKIN_JITTER`), for the finer pixels' mottling;
    - the grey-olive shade where the old horns sat is turned gold (`SKIN_GREY`);
    - nostrils are painted on the nose (`NOSTRILS`).
  - The throat, the planes round the jaw hinge and the cheek plates move in with the narrower head
    (`THROAT`, `INWARD`, `CHEEK_PLATES`).
- **Eyes**: blocky, a dark pupil in front of a blue iris, each a one-unit square plate on the side of the head
  (`eye_boxes`; the head is flat under them).
  - The plates are on bone `drogon` and 0.95 units tall in the game (`EYE_H`).
  - The game hides plates of that size to blink and while he sleeps, which leaves the skin under them: a shut
    eye. The old eye overlay (`drogon` 0) goes.
- **Neck**: slimmer, tapering to the head (`NECK`). The original's top piece was 9 by 10, bigger than the
  head behind it; now it is about the head's size. The fins along its top and bottom move with it
  (`NECK_FINS`).
- **Horns** (after the fan art: a crown): the original short horns lying flat on the head go (`drogon2`
  cubes 0-12 and 18-20).
  - Each horn is a chain of small boxes whose direction turns smoothly (`HORNS`, `horn_dir`), tapering to
    its tip, at two texture pixels per unit, ringed (`HORN_RING`) and cream toward the tip.
  - The main horn sweeps back, then rises, its tip curving in toward the other's. A smaller crescent stands
    outside it, and two spikes fan back from the cheek.
- **Teeth** (after the Cannibal's and Sheepstealer's): the original flat tooth strips go (`drogon2` 23-26,
  `jaw` 4-7).
  - Curved needles of two or three stepped boxes line both lips (`tooth_rows`, `teeth`): 17 upper teeth, long and short in
    turn with a canine behind the muzzle, and the lower ones between them. The upper ones
    (on `drogon2`) hang just outside the lower jaw, and the lower ones (on `jaw`) stand just outside the snout,
    so they show with the mouth shut and move with the jaw.
  - Twelve of them (`CROOKED`, not mirrored) lean out at their own angles.
  - The rows are spaced along the whole longer jaw. No outer tooth stands on a step in the lips' width
    (`tooth_rows`, `STEP_CLEAR`), and each stands just outside the lips' width where it is (`jaw_x`).
  - Incisors stand at the front of the nose and chin (`TEETH_FRONT`), and an inner row on each block
    (`TEETH_IN`) fills the open mouth.
- **Crest** (the pink fin behind the head): the original flat fin goes (`Neck4` cube 2).
  - Seven gold spines rake back from behind the horns, each two stepped boxes (`CREST`).
  - Pink webbing sits between them in one plane down the middle, its top edge scalloped between the spine tips
    (`CREST_SAG`), with a darker ray down each panel.
  - The colours are the original fin's own. The webbing has two texture pixels per unit, for its scallops.
  - All of it is on `Neck4`, so it bends with the neck.

## Shining in the sun

The mod's `SunShine` (client, `src/main/java/.../client/render/SunShine.java`) makes Sunfyre shine by day. His
profile sets `sunShine(0.28F)` in `DragonProfile`. Under an open sky in daylight:

- he is drawn as if lit by his own light (full-bright);
- 28% of his own colours are added on top, unshaded, so even his sides turned from the light glow;
- now and then a wave of brighter light runs down him from the nose to the tail;
- golden glints spark off his hide.

It fades with dusk, rain and storms. At night, under a roof, and in the Nether and the End he looks as any other
dragon does.

## Rebuild

From this folder:

```bash
python3 sunfyre_head.py original/sunfyre.geo.json original/sunfyre.png original/sunfyre_wing_membrane.png out
```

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
(`SHINE=0.28` before it shows him shining in the sun).
