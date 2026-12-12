# Sunfyre (caraxes:sunfyre)

Generator for Sunfyre's model, skin, glow texture and wing membranes. It starts from the original model in
`original/` and writes the files that go into `src/main/resources/assets/caraxes/{geo,textures/entity}`.
It reuses the Cannibal generator's helpers (`../cannibal/cannibal_build.py`, `../cannibal/georender.py`).

## Rebuild

From this folder:

```bash
python3 sunfyre_build.py original/sunfyre.geo.json original/sunfyre.png membrane_layout.json out
```

Then copy the output into the mod's resources:

```bash
cp out/sunfyre.geo.json ../../src/main/resources/assets/caraxes/geo/
```

```bash
cp out/sunfyre.png out/sunfyre_glow.png out/sunfyre_wing_membrane.png out/sunfyre_wing_membrane_glow.png ../../src/main/resources/assets/caraxes/textures/entity/
```

## What it builds

- **Head**: lofted from the side outlines `HEAD_TOP` and `JAW_BOT` in blocks, with brow, cheeks, jowls and
  a nose hook. It has two long ivory horns swept back, a smaller pair under them (`HORNS`), a pink cheek frill,
  brow blades, nose spikes and a beard. The teeth are 15 upper and 14 lower a side, set in a pink gum groove
  (`TEETH_UP`, `TEETH_LOW`). The eye is a flat plate on the `drogon` bone with a blocky blue pixel eye, so
  the overlay blink still works. The tongue lies flat in the jaw and the jaw hinges at `JAW_HINGE`.
- **Neck**: `neck_profile` gives its half width, bottom and top along z. The scale plates and the pink crest
  sit on that surface, each on the neck bone (`Neck4`, `Neck2`, `Neck`) whose z range holds it, because
  `SpineSkin` bends cubes by z.
- **Torso**: built from blocky slices (`TORSO_TOP`, `TORSO_BOT`, `TORSO_W`).
- **Tail**: tapering segments on `Tail` to `Tail5` with small spikes on top. It ends in a pink leaf of 15
  blades a side (`FROND_*`) round a gold midrib.
- **Colours**: bright gold worley scales with a cream belly and sparkles (`glints`). `sunfyre_glow.png` makes
  the hide glow at `GLOW_SKIN` (0.3) of its colour, plus the sparkles, so he shines in the dark. Horns, claws
  and teeth are ivory.
- **Wings**: rose-pink membranes, peach near the bones, with golden veins (`wing_veins`). The veins glow
  through `sunfyre_wing_membrane_glow.png`. `membrane_layout.json` is the membrane UV layout from
  `tools/preview/LayoutDump.java` for the sunfyre profile. The wing bones are repainted gold.

## In the code

- `DragonProfile.SUNFYRE`:
  - `wingEdges(SunfyreWings...)` gives the scalloped edge and keeps the membrane joined to the flank.
  - `hangLegs()` and `rig(SunfyreRig::apply)` make the legs hang down in flight.
  - `eyes(Eyes.OVERLAY)` and `glow("sunfyre_glow", ...)` add the blink and the glowing hide.
  - `membraneGlow(...)` makes the veins glow; `membraneTint(...)` makes the top of the membrane less dark.
- `WingMembrane` draws the membrane glow pass (`RenderType.eyes`) and the per-profile top tint.

## Preview

Dump a pose with `tools/preview/PoseDump.java`, then render it with `tools/preview/render.py`. The last
arguments of `render.py` are the background (`night` dims the scene so the glow shows) and the two glow
textures.
