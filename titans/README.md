# Titans (Forge 1.20.1)

One full-grown **black dragon**. No ages, no colour variants.

* **Model and texture:** the Ice and Fire lightning dragon (wyvern body), black adult skin with its glowing eyes and sleeping texture.
* **Animations and behaviour:** the AntiNaturaL adult robust dragon: standing, walking, sitting, sleeping, takeoff,
  flying, gliding, climbing, diving, hovering, landing, roar and Dracarys (fire breath).

## Install

1. Minecraft **1.20.1** with **Forge 47.x**
2. **GeckoLib 4.4.x (or newer 4.x) for Forge 1.20.1** (required)
3. Put `titans-1.0.0.jar` and GeckoLib in `mods/`

Ice and Fire and AntiNaturaL are **not** needed; everything is inside the jar. It also runs alongside them.

## Use

* Get the **Black Dragon Spawn Egg** from the Spawn Eggs creative tab (it does not spawn naturally).
* A wild dragon is neutral and only fights back. Feed it **cooked meat or fish** to tame it (50% per try).
  Cooked food also heals a tamed dragon.
* Tamed: right-click with an empty hand to ride (no saddle needed), sneak + right-click to sit / stand.

| Key | Action |
| --- | --- |
| Space | take off / fly up |
| `X` | fly down |
| `R` | fire breath (Dracarys) |
| `G` | roar |

Hold forward to fly where you look. Keys can be changed under *Controls → Titans*.
In third person (F5) the camera is pulled back; scroll the mouse wheel while riding to zoom (saved in `config/titans-client.toml`).

## Rebuilding the assets

`tools/convert_titan.py` converts the Ice and Fire Tabula model to GeckoLib geometry (rest rotations baked into the
cubes so every bone has the AntiNaturaL rest frame), renames/regroups the bones to the AntiNaturaL skeleton and
copies the AntiNaturaL adult animations onto it. `tools/preview.py` draws a wireframe of any pose for checking.

```
python3 tools/convert_titan.py <lightningdragon_base_male.tbl>/model.json black_5.png black_5_eyes.png \
    <antinatural>/robust_dragon_adult.animation.json src/main/resources
./gradlew build   # JDK 17
```
