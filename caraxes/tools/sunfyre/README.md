# Sunfyre (caraxes:sunfyre)

`sunfyre_head.py` changes only Sunfyre's head. The rest of the model and the whole skin stay exactly as in the
original (`original/`). The new pieces are plain boxes at one texture pixel per model unit, painted with
colours from the original texture, in the same Minecraft style as the rest of the dragon.

- **Horns** (after the fan art): the original short horns lying flat on the head go (`drogon2` cubes 0-12).
  - Each side gets a long pale horn rising from the back of the skull, up and back over the neck. It is
    three stepped boxes that curve up toward the tip, cream at the tip and a shade darker at the root.
  - Under it sit a smaller horn and two spikes fanning back from the cheek.
  - The table is `HORNS`.
- **Teeth**: the original flat tooth strips go (`drogon2` 23-26, `jaw` 4-7).
  - Block teeth line the lips: the upper ones (on `drogon2`) hang over the lower jaw, and the lower ones (on
    `jaw`) stand beside the snout, so they show with the mouth shut and move with the jaw.
  - The table is `TEETH`.
- **Eye**: the same two pixels; the grey-teal iris is made blue.

## Rebuild

From this folder:

```bash
python3 sunfyre_head.py original/sunfyre.geo.json original/sunfyre.png out
```

Then copy the output into the mod's resources:

```bash
cp out/sunfyre.geo.json ../../src/main/resources/assets/caraxes/geo/
```

```bash
cp out/sunfyre.png ../../src/main/resources/assets/caraxes/textures/entity/
```

## Preview

`../cannibal/preview.py` renders the rest pose. For the game's own poses, dump one with
`../preview/PoseDump.java` (`-Djaw=-38` opens the mouth) and render it with `../preview/render.py`.
