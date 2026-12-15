# Digital Block Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Add the digital mixer block: a second mixer model that fuses, has one Master per table and carries sound like the analog one, with a stereo Matrix output on every block.

**Architecture:** The game already handles a mixer by its `MixerModel`: fusion, Master role, routes, settings, loot, tags and creative tab all read it. This plan adds `MixerModel.DIGITAL`, teaches the few places that assume seven sockets about the Matrix, then registers the block with its own model, texture and recipe. No new class in the game layer.

**Tech Stack:** Java 25, Fabric (Minecraft 26.3, Mojang names), JUnit 5, Fabric GameTests, Pillow, Blockbench MCP.

**Spec:** [docs/superpowers/specs/2026-12-14-mixing-console-design.md](../specs/2026-12-14-mixing-console-design.md), §3.1 to §3.3, §3.6, §7 and §9 (« Bloc numérique choisi »).

## Global Constraints

- Branch `feat/digital-block`, cut from `refactor/table-bus`. Commits in English, imperative, **no Claude attribution**. Never push without the user's yes.
- `core` stays pure Java. `world`, `block` and `blockentity` never import `network`.
- Checkstyle, PMD and ArchUnit pass. Done only when `./gradlew build` and `./gradlew codeQuality` are green.
- Translations in `en_us.json` **and** `fr_fr.json`.
- The block's look is chosen: do not change its shape or layout. No black outline, light from the top left.
- Digital block: 2 stereo voies, 1 Aux, 1 stereo Matrix. The Master block has 1 voie, 1 Aux, 1 Matrix and the Master, so a table of n blocks has 2n − 1 voies. At most 8 blocks per table. A digital and an analog block never fuse.

**Socket numbers of a digital block:** 0 to 6 as on the analog block (voie 1 L/R, voie 2 L/R, Aux, Master L/R), then **7 = Matrix L, 8 = Matrix R**. The Matrix comes last so that the shared numbers, and their translations, keep their meaning.

**Left to later PRs, on purpose:**
- **A Matrix carries no sound.** Its sources and their levels come with `feat/digital-outputs`. Its sockets take cables, and the speakers behind it stay silent as if no player reached them (`Mute.NO_PLAYER`).
- **A right click opens the analog mixer's screen**, whose controls all work on this block. The paged screen comes with `feat/digital-channel`.

## Review Focus

1. **Opening « Prises » on a digital table:** a block now reports 7 sockets, and the packet's list codec throws above 5, which disconnects the player. Pinned by `SocketsPayloadTest.aBlockWithEverySocketItCanShowFitsThePacket` (Task 1).
2. **A digital block placed beside an analog one:** two tables, each with its Master, and no cable unplugged on the analog side. Pinned by `MixerBlockGameTest.digitalAndAnalogBlocksDoNotFuse` (Task 2).
3. **The Master role moving while a Matrix is cabled:** only the Master and voie 2 cables unplug; the Matrix cable stays on its block. Pinned by `MixerBlockGameTest.matrixCableStaysWhenTheMasterMoves` (Task 2).
4. **A speaker on a Matrix:** it is silent, and the Matrix of one table cabled into another raises no false loop. Pinned by `SignalFlowMixerTest.matrixCarriesNothing` and `matrixIntoAnotherTableIsNoLoop` (Task 1).
5. **Clicking a Matrix socket just under the Master's:** each of the nine sockets is aimed where it is drawn, on both roles. Pinned by `SocketSpotsTest.everyDigitalSocketIsAimedWhereItSits` (Task 1).

---

### Task 1: The digital model and its Matrix (core and popup)

One task, because the socket numbers, their places and the popup's plan only make sense together.

**Files:**
- Modify in `src/main/java/com/ravecraft/mod/core/`: `cable/MixerModel.java`, `cable/Device.java` (`MAX_SOCKETS`), `cable/SocketSpots.java`, `sockets/MixerSockets.java`, `sockets/RearPlan.java`, `sockets/SocketReport.java` (`MAX_LINES`)
- Modify: `src/client/java/com/ravecraft/mod/client/screen/SocketColumn.java`, `VoieStrip.java` (one colour)
- Modify: `src/main/resources/assets/ravecraft/lang/en_us.json`, `fr_fr.json`
- Test: `MixerModelTest`, `SignalFlowMixerTest`, `SocketSpotsTest`, `RearPlanTest`, `MixerSocketsTest`, `SocketsPayloadTest`, `SocketsLangTest`

**Interfaces:**
- Produces, on `MixerModel`:
  - `ANALOG(2, 1, 0, 9)` and `DIGITAL(2, 1, 1, 12)`: voies, Aux, Matrices, height in pixels;
  - `int matrices()`;
  - `int height()`;
  - `int matrixLeft()` → `masterLeft() + 2`, the first Matrix socket; its right one follows;
  - `sockets()` → 7 for `ANALOG`, 9 for `DIGITAL`;
  - `active(socket, master)`: true for a Matrix socket on both roles.
- Produces: `Device.MAX_SOCKETS = 9`; `SocketReport.MAX_LINES = 7`; `RearPlan.Kind.MATRIX("matrix")`.

- [ ] **Step 1: Write the failing tests.**

`MixerModelTest`:

```java
@Test
void aDigitalBlockAddsAMatrixAfterTheMaster() {
	MixerModel digital = MixerModel.DIGITAL;
	assertEquals(9, digital.sockets());
	assertEquals(4, digital.auxSocket(0));
	assertEquals(5, digital.masterLeft());
	assertEquals(7, digital.matrixLeft());
	assertEquals(15, digital.tableVoies(8));
	assertEquals(0, MixerModel.ANALOG.matrices());
	for (int socket = 0; socket < digital.sockets(); socket++) {
		boolean voieTwo = socket == 2 || socket == 3;
		boolean masterOut = socket == 5 || socket == 6;
		assertEquals(!voieTwo, digital.active(socket, true), "Master, socket " + socket);
		assertEquals(!masterOut, digital.active(socket, false), "other, socket " + socket);
	}
}
```

In `aMixerIsAlwaysOnAndHasNoKind`, `Device.MAX_SOCKETS` is now the size of a `DIGITAL` mixer.

`SignalFlowMixerTest`, with a helper `digital(int x)` beside `mixer(int x)`:
  - `digitalTableFeedsItsMasterAndItsAux`: player output 0 into voie 1 L, speakers on sockets 5 and 4 → both are in `flow().output(0)`;
  - `matrixCarriesNothing`: player output 0 into voie 1 L, a speaker on socket 7 → `flow().speakers()` is empty;
  - `matrixIntoAnotherTableIsNoLoop`: digital tables at 10 and 20. Player into voie 1 L of 10; socket 5 of 10 into voie 1 L of 20; socket 7 of 20 into voie 1 R of 10 → `flow().loop()` is false;
  - `digitalAndAnalogSideBySideAreTwoTables`: analog at 10, digital at 9, player into the analog's voie 1 L, a speaker on the digital's socket 5 → the speaker is not fed.

`SocketSpotsTest`:

```java
@Test
void everyDigitalSocketIsAimedWhereItSits() {
	Device mixer = Device.mixer(MixerModel.DIGITAL, Facing4.NORTH);
	for (boolean master : new boolean[] {true, false}) {
		for (int socket = 0; socket < mixer.sockets(); socket++) {
			if (MixerModel.DIGITAL.active(socket, master)) {
				assertEquals(OptionalInt.of(socket), SocketSpots.aimed(mixer, POS, SocketSpots.of(mixer, POS, socket), master));
			}
		}
	}
}

@Test
void digitalSocketsSitWhereTheRearTextureDrawsThem() {
	Device mixer = Device.mixer(MixerModel.DIGITAL, Facing4.NORTH);
	double[] x = {13.5, 10.5, 5.5, 2.5, 11.5, 5.5, 2.5, 5.5, 2.5};
	double[] y = {8.5, 8.5, 8.5, 8.5, 2.5, 8.5, 8.5, 2.5, 2.5};
	for (int socket = 0; socket < mixer.sockets(); socket++) {
		Vec spot = SocketSpots.of(mixer, POS, socket);
		assertEquals(POS.x() + x[socket] / 16, spot.x(), 1e-9, "socket " + socket);
		assertEquals(POS.y() + y[socket] / 16, spot.y(), 1e-9, "socket " + socket);
	}
}
```

`RearPlanTest`:
  - make `everyBlockShowsTheSocketsItsRoleGivesIt` loop over `MixerModel.values()`;
  - `everyDigitalBlockHasItsMatrixAtTheLeftOfItsAux`: for `RearPlan.mixer(DIGITAL, 3)`, the `MATRIX` numbers are 1, 2, 3; each has row 1, `x` smaller than its block's `AUX` group, and sockets `List.of(8, 7)`.

`MixerSocketsTest.digitalBlockListsItsMatrix`: a lone digital block, a speaker on socket 8 and one on socket 7. The report's sockets are `List.of(0, 1, 4, 5, 6, 7, 8)`; the lines of sockets 7 and 8 are linked and not lit.

`SocketsPayloadTest.aBlockWithEverySocketItCanShowFitsThePacket`: for every `MixerModel` and both roles, the number of active sockets is at most `SocketReport.MAX_LINES`; and a payload with a 7-line report survives the encode and decode round trip the class already uses.

`SocketsLangTest.everyMixerControlIsTranslated`: loop the socket names over `MixerModel.DIGITAL.sockets()`. The loop on `RearPlan.Kind` already asks for `matrix`.

- [ ] **Step 2:** Run `./gradlew test </dev/null`. Expected: it fails to compile on `MixerModel.DIGITAL`.
- [ ] **Step 3: Implement** `MixerModel`, `MAX_SOCKETS`, `MAX_LINES` and the spots. In `SocketSpots`, both models share their x positions (`MIXER_X` gains `5.5, 2.5`). A voie or Master socket sits at 6.5 on the analog block and 8.5 on the digital one; an Aux or Matrix socket sits at 2.5 on both. These heights match the rear textures (Task 2).
- [ ] **Step 4: Implement** the report and the popup:
  - `MixerSockets`: the side of a Matrix socket is `socket - model.matrixLeft()`, and it is never lit. The class comment names the Matrix;
  - `RearPlan.mixer`: one `MATRIX` pair per Matrix on row 1, at `x = VOIE_X - VOIE_PITCH`, numbered across the table. Let the private `pair` helper take the row;
  - `SocketColumn.plate`: rim and name in turquoise for `MATRIX`, from a new `VoieStrip.TURQUOISE = 0xFF46BEBE`. Its sockets keep the orange and blue of a stereo pair.
- [ ] **Step 5: Add the translations** under `screen.ravecraft.sockets.`:

| Key | en_us | fr_fr |
|---|---|---|
| `matrix` | `Matrix %s` | `Matrice %s` |
| `socket.mixer.7` | `Matrix %s L` | `Matrice %s G` |
| `socket.mixer.8` | `Matrix %s R` | `Matrice %s D` |

- [ ] **Step 6:** Run `./gradlew test </dev/null`. Expected: BUILD SUCCESSFUL.
- [ ] **Step 7:** Commit: `Add the digital mixer model and its Matrix sockets`.

### Task 2: The block, its model, its texture and its recipe

The block cannot be registered without its model: the datagen needs both.

**Files:**
- Create: `tools/textures/digital_mixer.py`
- Create, written by that script: `art/models/digital_mixer.bbmodel`, `art/models/digital_mixer_master.bbmodel`, `src/main/resources/assets/ravecraft/models/block/digital_mixer.json`, `digital_mixer_master.json`
- Create, written by `gen_textures.py`: the block and item textures `digital_mixer.png`
- Modify: `tools/textures/gen_textures.py` (import, `BLOCKS`, `ITEMS`)
- Modify: `src/main/java/com/ravecraft/mod/registry/MixerBlocks.java`, `block/MixerBlock.java`
- Modify: `src/client/java/com/ravecraft/mod/datagen/TableRecipes.java`, `MixerModels.java` (its Javadoc names the second script)
- Modify: `en_us.json`, `fr_fr.json`
- Test: `src/gametest/java/com/ravecraft/mod/gametest/MixerBlockGameTest.java`, `LinkedSpeakerGameTest.java` (`creativeTabOrder`)

**Interfaces:**
- Consumes: Task 1 (`MixerModel.DIGITAL`, `height()`).
- Produces: `MixerBlocks.DIGITAL`, id `digital_mixer`; `MixerBlocks.all()` returns `List.of(ANALOG, DIGITAL)`.

- [ ] **Step 1: Write the failing GameTests.** Give `MixerBlockGameTest` a placing helper that takes the block; the existing `mixer(...)` helpers call it with `MixerBlocks.ANALOG`.
  - `threeDigitalBlocksFuseWithOneMaster`: `LEFT`, `MIDDLE`, `RIGHT` → Master only on `RIGHT`;
  - `digitalAndAnalogBlocksDoNotFuse`: an analog block on `MIDDLE` with a speaker on socket 5 (`speakerOn`), then a digital block on `RIGHT` → both are Master, and the cable is still on socket 5;
  - `matrixCableStaysWhenTheMasterMoves`: a digital block on `MIDDLE` with a speaker on socket 5 and another on socket 7, then another on `RIGHT` → socket 5 is free, socket 7 still holds its cable;
  - `digitalMixerSurvivesSaveAndLoad`: as `mixerSurvivesSaveAndLoad`, with a cable on socket 8;
  - `digitalBlockIsTallerThanTheAnalogOne`: the top of the block's shape is 12/16, and 9/16 for the analog one.

  In `creativeTabOrder`, `MixerBlocks.DIGITAL` follows `MixerBlocks.ANALOG`.
- [ ] **Step 2:** Run `./gradlew runGameTest </dev/null`. Expected: it fails to compile on `MixerBlocks.DIGITAL`.
- [ ] **Step 3: Write `digital_mixer.py`**, shaped like `mixers.py` (`block(master)`, `sheet()`, `icon()`, `BLOCKS`, `ITEMS`, `main()`), importing `pair`, `cap` and `AUX_GREEN` from it. Its icon is provisional until Task 3. Port the chosen mock-up: `block2`, `deck2`, `top_screen` in `art/proposals/digital-mixer/blocks3.py`, with the helpers they call in `blocks.py`. That folder is in the main checkout and is never committed. Values that are fixed:
  - flat deck 4 px high for z 0 to 8, screen at 45° behind it, rim on top at 12 px;
  - two looks only: the plain block takes the mock-up's `n = 1`, the Master its `n = 0`. Master half: red fader cap, light grey band `(200, 204, 210)`, a meter and no curve;
  - rear, 16×12, from `charter2.py` (bare jacks, no plate): `pair(i, 1, 2, COPPER if master else None)`, `pair(i, 9, 2)`, `pair(i, 1, 8, TURQUOISE)`, `jack(i, 10, 8, out=AUX_GREEN)`, with `TURQUOISE = (70, 190, 190)`;
  - body from x 0.05 to 15.95 and panels from 0 to 16, as on the analog block, so that fused blocks show no gap.
- [ ] **Step 4: Register the block.** `MixerBlock` takes its shape's height from `model.height()`. Add `MixerBlocks.DIGITAL`, the names « Digital Mixer » / « Console de mixage numérique » (`block.ravecraft.digital_mixer`), and the recipe in `TableRecipes.amplifiers`:
  - `"fDf"`, `"pBp"`, `"III"`;
  - `f` = `FEMALE_CONNECTOR`, `D` = `DISPLAY_SCREEN`, `p` = `CHIP`, `B` = `CIRCUIT_BOARD`, `I` = `iron()`.
- [ ] **Step 5:** Run `python tools/textures/gen_textures.py`, then `python tools/textures/digital_mixer.py`, then `./gradlew runGameTest </dev/null`. Expected: every GameTest passes, the older ones included.
- [ ] **Step 6: Look at it.** Open `art/textures/preview.png`. Render both models from the front, the back and each side, and three blocks side by side, with the blockbench MCP. Compare with `block2_final.png` and `charter_final.png`. Expected: same shape and layout, no gap between blocks, no slit behind the screen, no stair of pixels past the sloped edge.
- [ ] **Step 7:** Commit: `Add the digital mixer block`.

### Task 3: Docs, icon choice and full check

**Files:**
- Modify: the spec, `docs/SPEC.md`, `tools/textures/digital_mixer.py` (the chosen icon)

- [ ] **Step 1: Update the spec.**
  - §3.3: replace « (La console numérique sera décidée avec ses propositions visuelles.) » with: the digital Master block also gives its right voie to the Master section, and keeps its Aux and its Matrix;
  - §3.1: a note that a Matrix is silent until `feat/digital-outputs`;
  - §10: the recipes of both blocks are now fixed; remove the line.
- [ ] **Step 2: Update `docs/SPEC.md`**, item 2d: replace `feat/digital-console` with the four remaining PRs, and add a line for `feat/digital-block` that says what is playable now and what waits.
- [ ] **Step 3:** Run `./gradlew build codeQuality </dev/null`. Expected: BUILD SUCCESSFUL.
- [ ] **Step 4:** Commit: `Document the digital mixer block`.
- [ ] **Step 5: Icon choice (by the user).** The block was chosen from proposals, its inventory icon was not. Render 3 flat icons in the family of the analog one, show them beside it, and apply the pick. Commit: `Use the chosen digital mixer icon`.
- [ ] **Step 6: In-game check (by the user):**
  - three blocks side by side look like one console, from the front and the back;
  - a player into a voie plays through the Master and through an Aux;
  - « Prises » opens on a table of 8 blocks, scrolls, and shows the Matrices in turquoise;
  - a digital block beside an analog one stays separate.
