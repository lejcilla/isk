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
- The horns of the head (`MESH_HORNS`: `H`, `H2`, `C`, `U`, `L`) are each one smooth piece instead of a stack of
  boxes: `build_horn_mesh` lofts a round tube along the same centre line with the same thickness (`wu`), and
  `paint_horn_strip` paints one texture strip per horn pair. They go into the geometry as a Bedrock `poly_mesh`
  on their bone (`drogon2`, or `Neck4` for the curled ones), with a normal at every corner so the game shades
  them smoothly; the mod's loader reads it (`BedrockModelLoader.buildMesh`, drawn by
  `BedrockModelRenderer.renderMesh`, bent with the neck like the cubes). Tune the look with the `MESH_*` and
  `RING_*` constants (corners round, ring spacing, ridge spacing and depth).
- The wings' outline is cut in the mod, not here: `CannibalWings.java` holds the trailing-edge profiles (deep U
  scallops between the fingers, a wide arch on the inner panel) and how much of each finger is left bare, and
  `DragonProfile.CANNIBAL` hands them to `WingMembrane` through `wingEdges`. Each depth is the fraction of the
  membrane's mesh column cut away, so even a deep cut never folds the membrane over a finger.
- He is black all over but for his horns; besides them the only colours are his green eyes, the green glow in his
  throat, his green fire and the ivory teeth. The horns keep their colours (`RAMPS`: the great horns `horn` and
  cheek hooks `tusk` pale, the curled horns `curl` darker grey). The wing membranes are solid coal black, the same
  black as the hide (`paint_membrane`): no veins, no gradient, no lighter edge, only a faint leather grain. The
  wing bones get the same flat black (`repaint_old`, part `wingarm`); spikes, blades, thorns, the tail club and the
  claws are no lighter than the hide's highlights, and the inside of the mouth is black with a tinge of green
  (`MOUTH`, `GUM`).

## Check

- `preview.py <geo> <png> <out.png> name:yaw:pitch:ortho:x,y,z[:head|all] ...`: software render of the rest
  pose (same face and UV conventions as the mod's own loader). It draws the cubes only, so not the smooth horns:
  for those use `../preview/PoseDump.java` and `../preview/render.py`, which run the mod's own loader and
  renderer (and `-DneckYaw` / `-DneckPitch` on PoseDump bend the neck).
- `overlay.py <geo> <png> <reference-4.png> <out.png> [alpha]`: the head's left side drawn in the reference
  picture's own pixels, so each horn can be compared with the art.
- `zfight.py <geo> [--all]`: lists pairs of faces that lie in one plane and overlap in the rest pose (they
  flicker in game). The current model has none; `--all` also lists back-to-back pairs, where two solid boxes
  meet end to end and neither face can be seen.
- `overlay.py` and `zfight.py` look at the cubes only, like `preview.py`.

## Patch a release jar

`patch_jar.py <in.jar> <out.jar> entry=file ...` copies a jar, replacing the named entries in place and
appending any new ones; every other entry is copied unchanged.
