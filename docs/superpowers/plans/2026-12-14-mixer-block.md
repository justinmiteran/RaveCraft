# Mixer Block Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Add the analog mixer block: modules that fuse side by side into one table with a single Master, sockets, and a signal path that lets several media players play through one table into amplifiers and speakers, every setting at unity.

**Architecture:** A new `Device.Mixer` in the cable graph, with 7 sockets per block. A pure function `MixerTables` cuts a row of blocks into tables and finds the Master. Both `core` (from the cable store) and the world (from block states) use it. `SignalFlow` walks a player's signal into a voie and out of its table's Master at unity. Several players may share a cable system when it holds a mixer, and the code that assumed one player per system reads a merged flow. The client render does not change: each player's stream already plays on every speaker its flow reaches.

**Tech Stack:** Java 25, Fabric (Minecraft 26.3, Mojang names), JUnit 5, Fabric GameTests, Blockbench MCP, Pillow.

**Spec:** [docs/superpowers/specs/2026-12-14-mixing-console-design.md](../specs/2026-12-14-mixing-console-design.md), §3, §5.3 and §5.4. The analog mixer PR of §7 is split into three successive PRs (see the spec's amended §7). This is the first one.

## Global Constraints

- Branch `feat/mixer-block`, cut from `refactor/bus-render`. Commits in English, imperative, **no Claude attribution**. Never push without the user's yes.
- **Visual proposals first:** 3 or 4 rendered concepts of the block (front, and back as Master and not Master); the user picks before any final texture or model. Vanilla art direction (CLAUDE.md): no black outline, light from the top left, 6 to 8 tones.
- `core` stays pure Java, and every new `core` class has its JUnit test. `world`, `block` and `blockentity` never import `network`.
- No scan per tick: tables are recomputed on block events only (placement, break, neighbour change, rotation).
- Checkstyle, PMD and ArchUnit pass. Done only when `./gradlew build` and `./gradlew codeQuality` are green.
- Translations in `en_us.json` **and** `fr_fr.json`.
- Values from the spec:
  - analog block: 2 stereo voies and 1 Aux; the **Master block has only its left voie** (seen from the front): the Master section takes the place of its right voie (spec §3.3), so a table of n blocks has 2n − 1 voies;
  - at most **8 blocks** per table;
  - the Master sits on the **rightmost block seen from the front**;
  - cables on a Master that moves **unplug**: they hang if they have clips, and drop otherwise, as when a device breaks. The block that gains the role unplugs its right voie (sockets 2 and 3) the same way;
  - a voie with only its L socket plugged copies L to both sides;
  - a **loop** silences the whole chain and shows « Boucle ».

**Socket numbers of an analog block:** 0 = voie 1 L, 1 = voie 1 R, 2 = voie 2 L, 3 = voie 2 R, 4 = Aux, 5 = Master L, 6 = Master R. Voie 1 is the left voie seen from the front. Sockets 5 and 6 exist only on the Master block, and sockets 2 and 3 only off it: elsewhere they cannot be aimed or connected (`MixerModel.active(int socket, boolean master)`).

**At unity (this PR has no settings):**
- a voie passes straight to the Master: L to Master L, R to Master R;
- the Aux sends are off, so an Aux carries nothing, and its speakers are muted with the new `Mute.NO_SEND`;
- a table has no power switch and is always on.

## Review Focus

1. **A player whose two outputs go into two mono voies of one table:** Master L then receives both player outputs. `SignalFlow` enters each socket once, so the first output wins, and the speakers play one channel instead of the sum. This is accepted here and fixed by the routes of the settings PR. Pinned by `SignalFlowMixerTest.twoMonoVoiesKeepTheFirstOutput`, so the limit is explicit.
2. **A 9th block in a row:** it starts a new table with its own Master, and the 8th block is the Master of the first table. Covered by `MixerTablesTest.ninthBlockStartsANewTable`.
3. **Breaking the Master block while cables hang on its Master sockets:** this is the ordinary device removal. Only the *role* moving to a neighbour must unplug them. Covered by `MixerBlockGameTest.masterMovesAndItsCablesUnplug` and `breakingAMiddleBlockSplitsTheTable`.
4. **Old worlds:** saved socket numbers stay valid when the socket range grows from 0–3 to 0–6, and saved devices with no mixer part still load as before. Covered by the existing codec GameTests, plus `mixerSurvivesSaveAndLoad`.
5. **Two players on the same amp through a table:** the amp load must count each speaker once, not once per player. Covered by `AmpLoadsTest.mergedFlowsCountEachSpeakerOnce`.

---

### Task 1: Visual proposals for the analog block — DONE (2026-12-14)

The user picked a sloped rubber desk; the design is in spec §3.4. The mock-up scripts are in `art/proposals/mixer/scripts/` (never `git add`-ed); `mixer_clean3.py` builds the chosen one. Kept below for the record.

**Files:**
- Create: `art/proposals/mixer/*.bbmodel` and renders (never `git add`-ed)

- [ ] **Step 1:** Extract the nearest vanilla textures to measure them:
  - `assets/minecraft/textures/block/` from the client jar: `crafter_*`, `observer_*` and `smithing_table_*`;
  - the mod's `compact_amplifier.bbmodel` and its texture, so the family stays consistent.
- [ ] **Step 2:** Build 4 concepts of a 16×16 block, as a sloped desk console no higher than 10 px:
  - the front has 2 channel strips, each with knobs and a fader, plus an Aux knob;
  - the back shows 4 jacks and 1 Aux jack, plus 2 Master jacks drawn only on the Master variant.

  Render each concept with `bbmodel_contact_sheet` (front, back as Master, back not Master, three blocks side by side).
- [ ] **Step 3:** Show the sheet to the user and **stop until they pick**. Record the pick in the ledger.

### Task 2: `MixerModel`, `Device.Mixer` and `MixerTables` (core)

**Files:**
- Create: `src/main/java/com/ravecraft/mod/core/cable/MixerModel.java`, `src/main/java/com/ravecraft/mod/core/cable/MixerTables.java`
- Modify: `src/main/java/com/ravecraft/mod/core/cable/Device.java` (permit `Mixer`, add `MAX_SOCKETS = 7`, `isMixer()`)
- Test: `src/test/java/com/ravecraft/mod/core/cable/MixerTablesTest.java`

**Interfaces:**
- Produces:
  - `enum MixerModel { ANALOG }` with:
    - `int voies()` → 2;
    - `int auxes()` → 1;
    - `int sockets()` → `voies() * 2 + auxes() + 2` = 7;
    - `int auxSocket(int aux)` → `voies() * 2 + aux`;
    - `int masterLeft()` → 5;
    - `boolean isInput(int socket)` → `socket < voies() * 2`;
    - `boolean active(int socket, boolean master)` → false for 5 and 6 off the Master, and for 2 and 3 on it;
  - `record Device.Mixer(MixerModel model, Facing4 facing) implements Device`:
    - `kind()` empty, `powered()` true, `sockets()` = `model.sockets()`, `withPowered` returns `this`;
    - factory `Device.mixer(MixerModel, Facing4)`;
  - `MixerTables.MAX_BLOCKS = 8`;
  - `record MixerTables.Table(List<DevicePos> blocks)`: the blocks ordered left to right seen from the front, with `DevicePos master()` (the last one) and `int indexOf(DevicePos)`;
  - `static MixerTables.Table tableOf(DevicePos pos, Facing4 facing, Predicate<DevicePos> sameModule)`:
    - walk left and right along the facing's side axis while `sameModule` holds, to find the whole row;
    - cut the row into tables of 8 from its leftmost block;
    - return the table holding `pos`.
  - `Facing4` gets `int rightX()` and `int rightZ()`: the step to the right seen from the front. Add them only if `Facing4` has no equivalent yet; check first.

- [ ] **Step 1: Write the failing tests:**
  - `aloneIsItsOwnMaster`;
  - `threeInARowMasterIsTheRightmostSeenFromTheFront`: for each `Facing4`, the right as seen *from the front* is the facing's own right, mirrored;
  - `otherModulesCutTheRow` (the predicate is false at one position);
  - `ninthBlockStartsANewTable`: 9 in a row, block 8 is the Master of blocks 1–8, and block 9 is alone;
  - `masterBlockHasOnlyItsLeftVoie` (in a `MixerModelTest`): `active(2, true)` and `active(3, true)` are false, `active(5, true)` true, `active(5, false)` false;
  - `indexCountsFromTheLeft`.
- [ ] **Step 2:** Run `./gradlew test --tests "*MixerTablesTest" </dev/null`. Expected: it fails to compile.
- [ ] **Step 3:** Implement. The whole `switch` on `Device` (`CableDevice.matches`, `CableGraphCodec`, `SignalFlow.enter`) must compile: a mixer is not a speaker.
- [ ] **Step 4:** Run the same command. Expected: PASS, 5 tests.
- [ ] **Step 5:** Commit: `Add the mixer device and its tables`.

### Task 3: The signal through a table (core)

**Files:**
- Modify:
  - `src/main/java/com/ravecraft/mod/core/cable/SignalFlow.java`;
  - `src/main/java/com/ravecraft/mod/core/cable/Mute.java` (`NO_SEND("no_send")`, `LOOP("loop")`);
  - `src/main/java/com/ravecraft/mod/core/cable/Flow.java` (`static Flow merge(List<Flow>)`, `boolean loop()`);
  - `src/main/java/com/ravecraft/mod/core/cable/CableSystems.java` (`List<DevicePos> players(DevicePos)`, `Flow systemFlow(DevicePos)`; `playerOf` stays, as the first of `players`);
  - `src/main/java/com/ravecraft/mod/core/cable/ConnectRules.java`.
- Test: `src/test/java/com/ravecraft/mod/core/cable/SignalFlowMixerTest.java`, `src/test/java/com/ravecraft/mod/core/cable/AmpLoadsTest.java` (add one case), and the existing `ConnectRules` test class (find it with `grep -rl TWO_PLAYERS src/test`).

**Interfaces:**
- Consumes: Task 2 (`Device.Mixer`, `MixerModel`, `MixerTables.tableOf`). In core, the predicate is `p -> store.device(p) instanceof Device.Mixer m && m.model() == model && m.facing() == facing`.
- Produces:
  - `Flow` gets a 4th component, `boolean loop`. When it is true, `fed` is empty and every speaker the walk reached is muted with `Mute.LOOP`;
  - `Flow.merge(List<Flow>)`: the union of `fed` (first wins per speaker), of `muted` (a speaker fed anywhere is not muted) and of `ampInputs`, and `loop` if any flow has one;
  - `CableSystems.systemFlow(pos)`: the merge of the flows of every powered player of the system.

- [ ] **Step 1: Write the failing tests** in `SignalFlowMixerTest`, building stores the way the existing `SignalFlowTest` does:
  - `stereoPlayerPassesThroughToTheMaster`: player out 0 → voie 1 L, out 1 → voie 1 R. Master L → amp input A, Master R → amp input B. The amp is in stereo. Speakers on output A are fed with `output() == 0`, and those on B with `output() == 1`;
  - `leftAloneFeedsBothMasterSides`: only voie 1 L is plugged, from player out 0. Both Master sides carry output 0;
  - `inputOnASecondBlockLeavesByTheMaster`: two blocks in a row. The voie is on the left block, and the cable leaves the right block's socket 5;
  - `auxCarriesNothing`: the speakers behind the Aux are muted `NO_SEND`;
  - `twoMonoVoiesKeepTheFirstOutput` (Review Focus 1), on a two-block table since the Master block has one voie: Master L feeds with `output() == 0` only;
  - `rightVoieOfTheMasterCarriesNothing`: a cable forced onto socket 2 of a Master block (a store built by hand) feeds nothing;
  - `tableLoopSilencesTheChain`: table T1's Master L → a voie of T2, and T2's Master L → a voie of T1. `loop()` is true, `fed` is empty, and the speakers are muted `LOOP`;
  - `chainedTablesPass`: T1 Master → T2 voie → speakers, with no loop: the speakers are fed.

  In `AmpLoadsTest`, add `mergedFlowsCountEachSpeakerOnce`: two players through one table onto one amp. `AmpLoads.of(Flow.merge(...))` equals `AmpLoads.of` of one player's flow.

  In the `ConnectRules` tests:
  - `twoPlayersJoinThroughAMixer` → `CONNECTED`;
  - `twoPlayersWithoutAMixerStillRefused` → `TWO_PLAYERS`.
- [ ] **Step 2:** Run `./gradlew test --tests "*SignalFlowMixerTest" --tests "*AmpLoadsTest" --tests "*ConnectRules*" </dev/null`. Expected: FAIL.
- [ ] **Step 3: Implement** in `SignalFlow`:
  - a `Device.Mixer` entered on an input socket with a `LINE` signal leaves its table's Master. The voie's L socket leaves by socket 5, and its R socket by socket 6. An L socket whose R partner has no cable leaves by both;
  - a mixer entered on an output socket stops the signal;
  - `Signal` carries `Set<DevicePos> tables` (the Masters crossed). Entering a table whose Master is already in the set sets `loop`. When the walk ends with `loop`, `fed` moves into `muted` as `LOOP`;
  - Aux sockets send nothing. Instead, the speakers reached from an Aux socket are recorded: walk from it with a new `Level.SILENT` that mutes them `NO_SEND`.

  In `ConnectRules`, players > 1 is refused only when `joined` holds no `Device.Mixer`. Keep each method within the complexity limits: split helpers as the existing code does.
- [ ] **Step 4:** Run the same command. Expected: PASS. Then run `./gradlew test </dev/null`: every existing `SignalFlow` and `ConnectRules` test still passes.
- [ ] **Step 5:** Commit: `Walk the signal through mixer tables`.

### Task 4: Sockets, aim and the « Prises » popup for a mixer (core)

**Files:**
- Modify:
  - `src/main/java/com/ravecraft/mod/core/cable/SocketSpots.java` (mixer spots, read from the model picked in Task 1);
  - `src/main/java/com/ravecraft/mod/core/sockets/SocketReports.java`, `PeerKind.java`.
- Create: `src/main/java/com/ravecraft/mod/core/sockets/MixerSockets.java`, modelled on `AmpSockets`.
- Test: `src/test/java/com/ravecraft/mod/core/sockets/MixerSocketsTest.java`, and add cases to `SocketSpotsTest`.

**Interfaces:**
- Consumes: Tasks 2 and 3.
- Produces:
  - `SocketSpots.aimed` and `SocketSpots.of` handle `Device.Mixer`;
  - `SocketSpots.aimed(device, pos, hit, boolean master)`: a socket with `!model.active(socket, master)` is never aimed. The caller passes `MixerTables.tableOf(...).master().equals(pos)`. The spots follow the back of spec §3.4: from behind, the right voie (or the Master outputs) on the left half, the left voie on the right half, the Aux low in the middle-right;
  - `MixerSockets.report(SocketContext)` lines:
    - « Voie n G/D » with its peer;
    - « Aux » with its peer;
    - « Master G/D » on the Master only, and no « Voie 2 » line there;
    - a `SocketWarning` « Boucle » when `flow.loop()`.

- [ ] **Step 1: Write the failing tests:**
  - `MixerSocketsTest.masterBlockListsItsMasterSockets`;
  - `MixerSocketsTest.otherBlockHasNoMasterLines`;
  - `MixerSocketsTest.loopWarns`;
  - `SocketSpotsTest.masterSocketsNotAimedOffTheMaster`;
  - `SocketSpotsTest.rightVoieNotAimedOnTheMaster`.
- [ ] **Step 2:** Run them. Expected: FAIL.
- [ ] **Step 3:** Implement. The translation keys follow the existing `AmpSockets` keys.
- [ ] **Step 4:** Run them. Expected: PASS.
- [ ] **Step 5:** Commit: `Show mixer sockets in the popup`.

### Task 5: The block, its table and its Master in the world

**Files:**
- Create:
  - `src/main/java/com/ravecraft/mod/block/MixerBlock.java`: horizontal `FACING`, boolean `MASTER`, a low desk shape;
  - `src/main/java/com/ravecraft/mod/blockentity/MixerBlockEntity.java`, implementing `CableDevice` like `AmplifierBlockEntity`;
  - `src/gametest/java/com/ravecraft/mod/gametest/MixerBlockGameTest.java`, declared in `src/gametest/resources/fabric.mod.json`.
- Modify:
  - `registry/ModBlocks` (`ANALOG_MIXER`), `registry/ModBlockEntities` (`MIXER`);
  - `blockentity/CableDevice.matches`;
  - `world/cable/CableGraphCodec` (a `mixer` part with its model);
  - `world/cable/CableCodecs` (`SOCKET` range up to `Device.MAX_SOCKETS - 1`). Grep `FOUR_SOCKETS` and widen every bound used for socket numbers: payloads and codecs;
  - the place that ends a cable on a socket when aimed (`world/cable/SocketAim`): pass the Master flag;
  - `core/cable/CableGraph`: `Removal release(SocketRef socket)`. It applies `DeviceEdits.remove`'s rule to one socket: a clipped cable hangs from its far side, and an unclipped one drops.

**Interfaces:**
- Consumes: `MixerTables.tableOf`. In the world, the predicate is "same block and same `FACING`" from the level.
- Produces:
  - `MixerBlock.refreshRow(ServerLevel, BlockPos)`: recomputes the tables of the row and sets `MASTER` on each block. For every block that loses `MASTER`, it calls `CableNetwork` → `CableGraph.release` on sockets 5 and 6; for every block that gains it, on sockets 2 and 3. It spawns the drops with `CableDrops.spawn`. It runs on `onPlace`, `affectNeighborsAfterRemoval`/`onRemove`, and `updateShape` when a side neighbour changes. Check the 26.3 names with the minecraft-dev MCP before use.

- [ ] **Step 1: Write the failing GameTests:**
  - `aloneIsMaster`;
  - `threeFuseWithOneMaster`: the rightmost seen from the front, for two facings;
  - `breakingAMiddleBlockSplitsTheTable`: both pieces have a Master;
  - `masterMovesAndItsCablesUnplug`: a clipped cable on socket 5 hangs after a block is placed to the right, and an unclipped one drops as an item;
  - `newMasterUnplugsItsRightVoie`: a cable on socket 2 of a block unplugs when the block to its right breaks and it becomes the Master;
  - `turnedBlockCutsTheTable`;
  - `mixerSurvivesSaveAndLoad`: round-trip of the graph codec.
- [ ] **Step 2:** Run `./gradlew runGameTest </dev/null`. Expected: FAIL.
- [ ] **Step 3:** Implement the block, the block entity, the registrations, the codec and the release.
- [ ] **Step 4:** Run `./gradlew runGameTest </dev/null`. Expected: PASS, and all 421 older GameTests still pass.
- [ ] **Step 5:** Commit: `Add the analog mixer block and its tables`.

### Task 6: Several players in one system

**Files:**
- Modify:
  - `world/cable/CableChanges.java` (`Lights` over every powered player);
  - `world/cable/AmpPower.java` (loads from the merged flow of the playing players);
  - `world/cable/CableNetwork.loadedSpeakers` (drives from the system loads);
  - `world/cable/CableSockets.java` (the `systemFlow`; the stereo flag comes from the first player);
  - `core/cable/NetworkSnapshot.java` (places from `systemFlow`; mixer nodes).
- Test: add to `MixerBlockGameTest`.

**Interfaces:**
- Consumes: `CableSystems.players`, `systemFlow` and `Flow.merge` from Task 3.

- [ ] **Step 1: Write the failing GameTests:**
  - `twoPlayersThroughATableBothFeedTheSpeakers`: both players are on and playing. `loadedSpeakers` of each player lists the speakers behind the amp, and the amp load equals that of one player;
  - `tableLoopMutesTheChain`: the network tester's mute reason is `LOOP`.
- [ ] **Step 2:** Run `./gradlew runGameTest </dev/null`. Expected: FAIL.
- [ ] **Step 3:** Implement.
- [ ] **Step 4:** Run `./gradlew runGameTest </dev/null`. Expected: PASS.
- [ ] **Step 5:** Commit: `Let several players share a system through a mixer`.

### Task 7: Model, textures, data and docs

**Files:**
- Create:
  - `art/models/analog_mixer.bbmodel`, from the concept picked in Task 1: port `art/proposals/mixer/scripts/mixer_clean3.py` (`block_clean`, `back_face`, `top_face`, `clean_side`) into a `tools/textures/mixers.py` module modelled on `amplifiers.py`. At most 8 elements per block (6 on the Master). The sides are cutout faces (transparent above the slope): 26.3 picks the cutout layer from the texture alone (`ChunkSectionLayer`: `hasTransparent() ? CUTOUT : SOLID`), so no render-layer code;
  - the exported block models (`analog_mixer.json`, `analog_mixer_master.json`);
  - the texture functions in `tools/textures/gen_textures.py`.
- Modify:
  - `RaveCraftModelProvider` (blockstate on `FACING` × `MASTER`);
  - `RaveCraftBlockLootProvider` (drops itself);
  - `RaveCraftBlockTagProvider` (`mineable/pickaxe`);
  - `datagen/TableRecipes.amplifiers` (the recipe below);
  - `en_us.json` and `fr_fr.json`;
  - `ConventionTagsTest`, if the block joins a common tag (it joins none);
  - `docs/SPEC.md` (line 2d, this PR).
- Recipe, shaped 3×3, keys from the existing recipes:
  - `"fBf"`, `"PSP"`, `"III"`;
  - `f` = `FEMALE_CONNECTOR`, `B` = `CIRCUIT_BOARD`, `P` = `PLASTIC_SHEET`, `S` = `SIMPLE_CIRCUIT`, `I` = `iron()`.
- Names:
  - `block.ravecraft.analog_mixer`: "Analog Mixer" / « Table de mixage analogique »;
  - the mute reasons `no_send`: "No Aux send" / « Aucun départ Aux », and `loop`: "Loop" / « Boucle »;
  - the socket lines.

- [ ] **Step 1:** Model and textures from the pick. Regenerate the textures and look at `art/textures/preview.png`. Render front, back Master and back non-Master with `bbmodel_render`, and check them.
- [ ] **Step 2:** Add the datagen lines, the recipe and the translations.
- [ ] **Step 3:** Run `./gradlew build codeQuality </dev/null`. Expected: BUILD SUCCESSFUL.
- [ ] **Step 4:** Add the PR line to `docs/SPEC.md` under 2d. Commit: `Add the analog mixer model, textures and recipe`.
- [ ] **Step 5: In-game check (by the user):**
  - three blocks fuse into 5 voies, and the Master sockets show on the right block only;
  - the cutout sides look right in game (lighting, no holes);
  - two players through the table into an amp both play;
  - placing a 4th block on the right unplugs the Master cables;
  - a loop between two tables shows « Boucle ».
