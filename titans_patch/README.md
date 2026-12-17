# Titans of the Wild 0.22.23 patch

Builds only the changed classes against the 0.22.22 jar and swaps them into a copy of it
(the full source of the mod is not in this repository).

* **New rider roar** (R): the dragon keeps its wings down on the ground, leans its chest in and reaches its neck
  forward, then roars straight ahead with the jaw wide open while the neck sways slowly from side to side (3.5 s).
  It no longer looks around or follows the rider's view while roaring. The keys are in `tools/roar_anim.py`
  (authored and previewed on Drogon in Blockbench); `python3 tools/roar_anim.py` regenerates
  `anim/roar.animation.json`, which `make_jar.sh` adds to the mod's animation file.

* **Solid dragons** (`DragonClash`): dragons cannot walk or fly through each other. A dragon walking into
  another shoves it (big ones shove small ones easily) and steps around it; dragons inside each other slide apart.
  Works for the Fire & Steel dragons too. Config: `solidDragons`.
* **Solid body and wings** (`DragonBody`, `DragonPart`): each Caraxes-family dragon has 15 collision parts (torso,
  neck, head, tail, and wings that are folded on the ground and spread in the air), sized per dragon. Dragons
  can't get into each other's bodies or wings. Players can walk under the belly and folded wings but not through them,
  and can't push a dragon (dragons are not pushable at all).
* **Ground chase**: a dragon fighting something on the ground runs after it on foot (faster than walking), stays
  behind it on its track and bites while running, or burns it from further away. It no longer takes off to chase
  someone on foot, and it doesn't stop to bite at someone who is running away.
* **Quick takeoff**: wing flapping before lift-off takes 9 ticks instead of about 1.5 s, with a stronger first lift.
* **Wild dragons fight back**: hitting a wild dragon makes it attack you (not in creative). Config: `wildDragonsFightBack`.
* **Dragon fire hurts dragons**: dragons are fire-proof, so dragon fire now hits them as an attack, and the burnt
  dragon fights the one that burnt it. Config: `dragonFireHurtsDragons`.
* **Fire sets things alight again**: the jet lights the block it hits, a patch where it lands, and grass/ground it skims.
  Wild dragons' fire does too (new key `aiFireSetsBlocksAlight`, default on, still needs `mobGriefing`).

Config file: `config/caraxes-common.toml`.

Build: put the 0.22.22 jar at `libs/titans_of_the_wild-0.22.22.jar`, then `tools/make_jar.sh` (JDK 17) writes
`../dist/titans_of_the_wild-0.22.23.jar`. `testmod/PatchTest.java` is the throwaway in-game check used on a Forge server.
