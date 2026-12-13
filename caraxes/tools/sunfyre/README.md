# Sunfyre (caraxes:sunfyre)

`sunfyre_head.py` changes only Sunfyre's head and neck. The rest of the model and the whole skin stay exactly
as in the original (`original/`). The new pieces are plain boxes at one texture pixel per model unit, painted
with colours from the original texture, in the same Minecraft style as the rest of the dragon.

- **Shape** (after the Syrax's head): the original skull, snout and jaw boxes go (`drogon2` 21-22, `jaw` 0
  and 3).
  - Three stepped blocks replace them, slimmer and four units longer (`UPPER`): a cranium 7 wide, a muzzle
    5 wide and lower, and a nose 4 wide and lower still.
  - The lower jaw steps in under them the same way (`LOWER`), so the teeth still line up.
  - Brow ridges overhang the eyes (`BROW`).
  - Each block wears part of the original face it replaces (`reskin`), so no new skin is painted.
  - The throat, the planes round the jaw hinge and the cheek plates move in with the narrower head
    (`THROAT`, `INWARD`, `CHEEK_PLATES`).
  - The eye overlay (`drogon`) shrinks round the cranium (`EYE_BOX`).
- **Neck**: slimmer, tapering to the head (`NECK`). The original's top piece was 9 by 10, bigger than the
  head behind it; now it is about the head's size. The fins along its top and bottom move with it
  (`NECK_FINS`).
- **Horns** (after the fan art): the original short horns lying flat on the head go (`drogon2` cubes 0-12
  and 18-20).
  - Each side gets a long pale horn rising from the back of the skull, up and back over the neck. It is
    three stepped boxes that curve up toward the tip, cream at the tip and a shade darker at the root.
  - Under it sit a smaller horn and two spikes fanning back from the cheek.
  - The table is `HORNS`.
- **Teeth** (after the Cannibal's and Sheepstealer's): the original flat tooth strips go (`drogon2` 23-26,
  `jaw` 4-7).
  - Curved needles of two or three stepped boxes line both lips (`TEETH_UP`, `TEETH_LOW`). The upper ones
    (on `drogon2`) hang just outside the lower jaw, and the lower ones (on `jaw`) stand just outside the snout,
    so they show with the mouth shut and move with the jaw.
  - Twelve of them (`CROOKED`, not mirrored) lean out at their own angles.
  - The rows are spaced along the whole longer jaw, and none stands on a step between two blocks
    (`tooth_rows`).
  - Incisors stand at the front of the nose and chin (`TEETH_FRONT`), and an inner row on each block
    (`TEETH_IN`) fills the open mouth.
- **Crest** (the pink fin behind the head): the original flat fin goes (`Neck4` cube 2).
  - Seven gold spines rake back from behind the horns, each two stepped boxes (`CREST`).
  - Pink webbing sits between them in one plane down the middle, its top edge scalloped between the spine tips
    (`CREST_SAG`), with a darker ray down each panel.
  - The colours are the original fin's own. The webbing has two texture pixels per unit, for its scallops.
  - All of it is on `Neck4`, so it bends with the neck.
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
