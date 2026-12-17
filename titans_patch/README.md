# Titans of the Wild 0.22.21 patch

Builds only the changed classes against the 0.22.20 jar and swaps them into a copy of it
(the full source of 0.22.20 is not in this repository).

* **Solid dragons** (`DragonClash`): dragons cannot walk or fly through each other. A dragon walking into
  another shoves it (big ones shove small ones easily) and steps around it; dragons inside each other slide apart.
  Works for the Fire & Steel dragons too. Config: `solidDragons`.
* **Wild dragons fight back**: hitting a wild dragon makes it attack you (not in creative). Config: `wildDragonsFightBack`.
* **Dragon fire hurts dragons**: dragons are fire-proof, so dragon fire now hits them as an attack, and the burnt
  dragon fights the one that burnt it. Config: `dragonFireHurtsDragons`.
* **Fire sets things alight again**: the jet lights the block it hits, a patch where it lands, and grass/ground it skims.
  Wild dragons' fire does too (new key `aiFireSetsBlocksAlight`, default on, still needs `mobGriefing`).

Config file: `config/caraxes-common.toml`.

Build: put the original jar at `libs/titans_of_the_wild-0.22.20.jar`, then `tools/make_jar.sh` (JDK 17) writes
`../dist/titans_of_the_wild-0.22.21.jar`. `testmod/PatchTest.java` is the throwaway in-game check used on a Forge server.
