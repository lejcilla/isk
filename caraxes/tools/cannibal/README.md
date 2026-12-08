# The Cannibal (caraxes:cannibal)

Generator for the Cannibal's model, skin, wing membranes and glow texture. It starts from the original
Fire & Steel model in `original/` and writes the files that go into
`src/main/resources/assets/caraxes/{geo,textures/entity}`.

## Rebuild

From this folder:

```bash
python3 cannibal_build.py original/cannibal.geo.json original/cannibal.png original/cannibal_wing_membrane.png out out/map.json
```

Then copy the output into the mod's resources:

```bash
cp out/cannibal.geo.json ../../src/main/resources/assets/caraxes/geo/
```

```bash
cp out/cannibal.png out/cannibal_glow.png out/cannibal_wing_membrane.png ../../src/main/resources/assets/caraxes/textures/entity/
```

The header of `cannibal_build.py` describes what is removed and added.

- The horn table (`HORNS`) holds the horns traced on reference picture 1 (the HOTD still of Cannibal flying
  at the viewer, 1200 x 1192): each horn pair as two pixel traces, root first, plus where it leaves the skull
  and its thickness in model units. `ref1map.py` holds the camera fitted to that picture and lifts the traces
  into model space (run it to print the lifted horns).
- The traced crest list in `build_spike_table` holds the crest blades in pixels on reference image 4 (the side
  render: head seen from the left, snout to the left, 1080 x 1064). `refmap.py` maps those pixels to model
  units, pinned on the front of the snout and the eye.
- The neck (pictures 9-11: the profile drawing, the dark render in the cave, the painting with the flying
  Cannibal) is built by `neck_boxes` and `neck_spikes`: `neck_profile` gives its half width, bottom and top
  along z, everything else (scale plates, crest, mane, fringe, hooks) is placed on that surface. The game bends
  the neck bones' cubes smoothly by their z (`SpineSkin`), so every neck piece is put on the bone (`Neck4`,
  `Neck2`, `Neck`) whose stretch of z holds it.
- The neck is shorter than the shared skeleton's: `NECK_SHORTEN` (12 units, so about 37 long instead of 49) moves
  the whole head nearer the chest. The head, its horns and the spikes tied to it are built where the shared
  skeleton has them and moved at the end (`shorten_neck`: `drogon2` and every bone under it, plus the curled horns
  `U` and `L` on `Neck4`); the neck bones' pivots in between are squeezed evenly toward the chest (`nz`), and the
  neck itself is built straight onto the shorter span. `DragonProfile.CANNIBAL.head` (chin and mouth) is moved by
  the same 12 units, so fire comes out of the mouth and the chin clears the ground.
- The spiked club at the end of the tail (the concept art of him flying) is the centre-line horn `T` in `HORNS`
  (built once, `center=True`) with the spikes of `tail_spikes` around it, all on the last tail bone `Tail5`.
  Behind z 198 that bone is not blended with the one before it, so the club swings rigidly with the tail tip.
- The head is a loft over reference image 4: `head_section(z)` and `jaw_section(z)` give each slice's widths,
  heights and bevels (tables in model units, from the picture's outline), and `head_boxes` stacks boxes on them
  segment by segment, then adds the brow, cheeks, jowls and nostrils. Each layer's ends are shifted a little in
  z so no two box faces share a plane. The cheek hooks (`C`) and the curled horns behind the head (`U`, `L`) in
  `HORNS` are traced on the same picture and lifted with `refmap.py`. The curled horns lie along the neck, so
  they are put on the neck bone `Neck4` and bend with it.
- The head is a wedge (`HEAD_TOP`, `HEAD_W`, `JAW_BOT`): the nose slopes down to a low, narrow tip and the chin
  rises to meet it. The tooth band is lower at the nose (`BAND_Z`, `JAW_BAND_Z`) so the wedge can run down that
  far. On the ridge of the nose stands a row of small hooked thorns (`NOSE_THORNS`, `NOSE_THORN_LEAN`,
  `NOSE_THORN_CURL`) in front of the crest.
- Teeth (`fang_boxes`, after the Whispering / Screaming Death): an outer row of curved needles along each lip
  (`TEETH_UP`, `TEETH_LOW`), two inner rows in each jaw (`TEETH_IN`) and a ring round the gullet (`GULLET`). The
  outer rows stand `TOOTH_INSET` inside both jaws' lips, so with the mouth shut every tooth lies inside the other
  jaw and none show, except the crooked ones: `CROOKED` picks ten a side (different teeth on each side), each
  rooted a little deeper in its own jaw and leaning out past the other jaw's lip at its own angle, rake, length
  and curl, so a few real teeth stick out of the shut mouth. Add or remove entries there for more or fewer.
- Each horn is built of boxes, segment by segment along its traced centre line. The horns of the head (`turn`
  in `HORNS`) are cut into few, long segments, shorter only where the horn bends (`turn` degrees at most from one
  segment to the next) or thins fast (`HORN_LEDGE`) and toward the point (`horn_stations`); each segment's boxes
  are square to the ones before but for a slight twist (`HORN_TWIST`), so the faces run on down the horn as long
  facets with a small step at each joint. Two boxes a segment (an octagon in section) and one root collar:
  about a quarter of the boxes of evenly cut, alternately turned segments (91 instead of 332 per side), and a
  much calmer surface. Make `seg` smaller or `turn` lower for more, shorter segments, or lower `HORN_LEDGE`
  and `HORN_STRAY` for smaller steps.
- The wings' outline is cut in the mod, not here: `CannibalWings.java` holds the trailing-edge profiles (deep U
  scallops between the fingers, a wide arch on the inner panel) and how much of each finger is left bare, and
  `DragonProfile.CANNIBAL` hands them to `WingMembrane` through `wingEdges`. Each depth is the fraction of the
  membrane's mesh column cut away, so even a deep cut never folds the membrane over a finger.
- The torso (`torso_boxes`) replaces the old two plain boxes (the chest `drogon3` and the hips `Lowerbody`). It is
  blocky, Minecraft style: built of square blocks (`TORSO_VOX`, 2 x 2 x 2.2 units) like pixel art in three
  dimensions, so its outline steps instead of running smooth. `TORSO_TOP`, `TORSO_BOT` and `TORSO_W` give the
  smooth shape it follows along z (a massive barrel chest, widest and deepest under the shoulders, a keel, a waist
  behind the ribs, the haunches swelling again over the thighs, a taper into the tail; the back high over the
  withers, the belly rising toward the hips), `torso_halfwidth` its section (flatter over the back than under the
  belly, `TORSO_ROUND`); `torso_grid` fills a block wherever that shape holds its centre, and `torso_boxes` merges
  the blocks into as few boxes as it can (runs of slices with the same width, rows with the same run). The chest's
  slices are on `drogon3`, the hips' on `Lowerbody` (split at `TORSO_JOINT`), and a filler on the hips reaches
  `TORSO_LAP` into the chest, just inside the surface, so no gap opens when the body bends. Everywhere along the
  flank the torso is wider than the line where the wing membrane meets it (`WingMembrane`: from the humerus to
  `DragonProfile.CANNIBAL.flank`), so the membrane runs into the body's side with no gap. The back over the saddle
  is higher than the old box's top, so `DragonProfile.CANNIBAL.seat` is raised by the same amount (`torso_top`),
  and the dorsal fin planes are lifted onto it. Make `TORSO_VOX` bigger for chunkier steps, smaller for finer ones.
- He is dark charcoal all over but for his horns, with no bands. The torso, legs and tail are
  shaded by part so they read apart, the way the neck's plates do (`torso_shade`, `leg_shade`, `tail_shade`, tuned
  by `SHADE_*`): countershaded (the ridge of the back dark, the flanks charcoal, the belly and the tail's underside
  pale), a soft light along the ribcage, the upper flank and the haunches, the legs darkening to the feet, and
  darker creases where parts meet (the neck going into the chest, round the wing roots, the thighs going into the
  haunches, the waist, the root of the tail, the top of each leg segment and the front of each tail segment). The
  torso's blocks are shaded toward the light a smooth body would get, so the steps keep their outline but the game's
  flat lighting doesn't turn the belly into a light and dark staircase. Over the shading lie painted scales in the
  style of the neck's plates (`torso_scales`, `tail_scales`, `leg_scales`, `_scale_raw`, tuned by `SCALE_*`): rows of
  overlapping scales, each one's free edge toward the tail (down the legs: toward the feet), domed and lit from
  above with a dull keel, a worn rim and a soft shadow on the scale it covers; transverse plates under the belly and
  the tail like the neck's belly plates. Up each side of the torso there is a fixed number of rows (`SCALE_ROWS`),
  so the scales are as big as the neck's plates at the chest and shrink with the girth toward the tail; they stray a
  little from their places and differ a little in tone (`SCALE_JIT`, `SCALE_TONE`) so they don't look tiled, and they
  are kept soft (`SCALE_STRENGTH`, softer in the creases) so his form reads first and the scales second. The tail's
  and legs' old boxes are rebuilt as identical new ones (`REBUILD`) so they get texture of their own at the torso's
  finer density (`rho`); faces hidden inside the torso get a coarse one (`face_rho`), and all faces are packed
  tallest first into the texture's free areas (`assign_face_uvs`, `free_areas`). The head and neck keep the plain shading: a
  shade darker on faces turned up, a shade lighter on faces turned down (`skin_colour`: `DORSAL`, `COAL`, `BELLY`). Besides the horns
  the only colours are his green eyes, his green fire, the ivory teeth and the pink inside of his mouth. The horns
  keep their colours (`RAMPS`: the great horns `horn` and cheek hooks `tusk` pale, the curled horns `curl` darker
  grey). The wing membranes are a solid charcoal a little darker than the hide (`MEMBRANE`, `paint_membrane`): no
  gradient, no lighter edge, only a faint leather grain, and veins under the skin so the wings are not bland
  (`wing_veins`, tuned by `VEIN_*`). The veins are grown at random, as leaf veins grow (space colonization:
  scattered points across each panel draw veins out of the fingers and the arm, branch by branch), so they are
  uneven and no two alike, and each tapers from the bone to nothing at its tips. They are not drawn as lines but as
  a faint, soft relief: a blurred lift a few shades lighter (`VEIN_LIFT`, `VEIN_SOFT`), light on one flank and shade
  on the other (`VEIN_RELIEF`), coming and going along their length (`VEIN_FADE`). The mod maps the
  membrane texture as a top-down projection of the wing at rest, so the veins grow on a map of the wing,
  `membrane_layout.json` (`WingMembrane.debugLayout`: the fingers, the arm, the flank and the trailing edges, in
  texture units). Dump it again with `tools/preview/LayoutDump.java` (compiled and run like `PoseDump`:
  `java LayoutDump ../../src/main/resources cannibal`) when the wing's bones or its outline (`CannibalWings`)
  change. The wing bones get the same charcoal as the membranes (`repaint_old`,
  part `wingarm`); spikes, blades, thorns, the tail club and the claws are a shade darker than the hide. The inside
  of the mouth is pink like a person's (`MOUTH`, `GUM`, `TONGUE`), deeper red toward the throat, with a dark lip
  line (`LIP`) so the shut mouth shows no pink. The eyes are Minecraft style: a few big square pixels of green
  with a black slit pupil (`EYE_LAYOUT`), glowing.

## Check

- `preview.py <geo> <png> <out.png> name:yaw:pitch:ortho:x,y,z[:head|all] ...`: software render of the rest
  pose (same face and UV conventions as the mod's own loader).
- `overlay.py <geo> <png> <reference-4.png> <out.png> [alpha]`: the head's left side drawn in the reference
  picture's own pixels, so each horn can be compared with the art.
- `zfight.py <geo> [--all]`: lists pairs of faces that lie in one plane and overlap in the rest pose (they
  flicker in game). The current model has none; `--all` also lists back-to-back pairs, where two solid boxes
  meet end to end and neither face can be seen.

## Patch a release jar

`patch_jar.py <in.jar> <out.jar> entry=file ...` copies a jar, replacing the named entries in place and
appending any new ones; every other entry is copied unchanged.
