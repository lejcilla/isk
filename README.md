# AntiNaturaL (Forge 1.20.1 port)

Java Edition port of the **AntiNaturaL** Bedrock add-on (pre-release, by NoahHeart<3 and Linz):
robust dragons, direwolves, unicorns, weirwood trees, dragon nests and the egg incubator.
The original Bedrock models, animations, textures and sounds are used as-is through GeckoLib.

## Install

1. Minecraft **1.20.1** with **Forge 47.x**
2. **GeckoLib 4.4.x (or newer 4.x) for Forge 1.20.1** (required)
3. Put `antinatural-1.0.3.jar` (from `build/libs/`) and GeckoLib in `mods/`

Build it yourself with `./gradlew build` (JDK 17).

## What is in it

| Bedrock | Java port |
| --- | --- |
| `dat:robust_dragon` | 22 colour variants, 6 growth stages (baby → toddler → young → young adult → adult → elder) that grow over time or by feeding cooked meat. Tame with cooked meat (50%). Wild young+ dragons attack players and breathe fire. |
| Dragon saddle, riding | Tamed young+ dragons can be ridden; saddle them to steer, fly and breathe fire. Shears remove the saddle. |
| `dat:robust_dragon_egg` | Place the egg item; an owned egg hatches into a tamed baby 10 s after it is set on fire. Right-click to pick up an egg. |
| `dat:incubator` | Use an egg on it: after 25 s an *incubated* egg pops out, which hatches by itself once placed. Hit it to pick it up. |
| `dat:direwolf` | 7 coats (biome based), babies, tame with bones, rideable tamed adults (charged jump), bites/howl/growl animations, bleeding overlay, custom sounds. |
| `dat:unicorn` | 5 coats × 16 wool colours, shearable (grass regrows wool), tame with torchflower / pitcher plant, ride with reins, horn charge and kick. |
| Weirwood | log, stripped log (axe), carved log (use shears on a log), planks, leaves, sapling that grows the original tree structure. |
| Nests | Wild dragon nests (original structure) with loot chests and a dragon and/or an egg. |
| Items | Dragonglass shard (smelt obsidian) and dagger, dragon saddle, reins, whip, skill items, spawn eggs. |

## Controls while riding

| Key | Dragon | Unicorn | Direwolf |
| --- | --- | --- | --- |
| Jump (Space) | take off / fly up | charged jump | charged jump |
| `X` | fly down | | |
| `R` | Dracarys (fire breath) | horn charge | howl |
| `G` | roar | kick | growl |

Keys can be changed under *Controls → AntiNaturaL Mounts*. The skill items
(Dracarys, Horn Charge, Kick, Gallop, ...) also work when used while riding.
Fly in the direction you look by holding forward.

**Camera:** in third person (F5) the camera is pulled back automatically for big mounts.
Scroll the mouse wheel while riding in third person to zoom in/out (2–64 blocks); the distance is saved
per mount type in `config/antinatural-client.toml` (`-1` = automatic).

## Differences from the Bedrock pre-release

* Bedrock swapped your hotbar for skill items while riding; here abilities are keybinds and the skill items are normal items.
* The lateral camera (Soves skill) is not ported; that item roars instead.
* Recipes were added for items that had none (dragonglass dagger, reins, whip, incubator), so they can be made in survival.
* Direwolves and unicorns also spawn naturally (taiga/snowy and meadow/flower biomes); Bedrock only had spawn eggs.
  Delete `data/antinatural/forge/biome_modifier/spawn_*.json` with a datapack override to disable.
* Nests are rarer (1 in ~350 chunks instead of every chunk) and weirwood trees more common (1 in ~90 forest/taiga chunks instead of 1 in 2000).

## Regenerating assets

`tools/convert.py` converts the Bedrock resource/behaviour packs (models, animations, textures, sounds, `.mcstructure` → `.nbt`)
and `tools/gendata.py` writes blockstates, models, lang, loot tables, recipes, tags and worldgen JSON:

```
python3 tools/convert.py <extracted .mcaddon dir> src/main/resources
python3 tools/gendata.py src/main/resources "<extracted .mcaddon dir>/AntiNaturaL RP"
```
