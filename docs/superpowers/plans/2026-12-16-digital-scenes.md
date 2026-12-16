# Digital Scenes Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Give the digital mixer 4 DCA, each one fader that commands several voies, and 8 scenes, each a memory of every setting of the table.

**Architecture:** A voie saves which DCA command it; the Master section saves the 4 DCA levels, so both follow the rules already there. Each client adds the DCA to the voie's fader when it works out a gain. The scenes live on the Master block beside its settings, never inside them, because they are up to 64 blocks of settings: the server saves and recalls them on a small request, and clients only receive each memory's name and whether it is filled.

**Tech Stack:** Java 25, Fabric (Minecraft 26.3, Mojang names), JUnit 5, Fabric GameTests.

**Spec:** [docs/superpowers/specs/2026-12-14-mixing-console-design.md](../specs/2026-12-14-mixing-console-design.md), §3.3, §4.2, §6, §7, §8 and §9 (« Écran de la console numérique choisi »).

## Global Constraints

- Branch `feat/digital-scenes`, cut from `feat/digital-effects`. Commits in English, imperative, **no Claude attribution**. Never push without the user's yes.
- `core` stays pure Java, and each new `core` class has its JUnit test. `world`, `block` and `blockentity` never import `network`.
- Checkstyle, PMD and ArchUnit pass. Done only when `./gradlew build` and `./gradlew codeQuality` are green.
- Translations in `en_us.json` **and** `fr_fr.json`.
- The audio thread never allocates per block.
- A screen shows real values only.
- The window's look is chosen: the « DCA » and « Scenes » pages of `pages_final.png` (`pages2.py`). What they lack is in `pages_scenes.png` (`pages4.py`): 15 voies, an empty memory, replacing, renaming. Both are in `art/proposals/digital-mixer/` of the main checkout, never committed. Their coordinates are the reference.
- The analog mixer must look and sound as before.

**Values and rules the spec leaves open, fixed here:**

DCA
- 4 per table. Level: `DbStep` (off, up to +10 dB), fresh at 0 dB. No mute button: the bottom of the fader is off.
- A voie joins any number of DCA. Their levels add up in decibels on top of its fader; one DCA off silences it. The voie's own fader does not move.
- A DCA acts where the fader does: Master, post-fader Aux, effect sends and the voie's meter. Pre-fader Aux and PFL ignore it.
- Which DCA command a voie stays with the voie's block. The 4 levels are Master settings, and go wherever those go.

Scenes
- 8 per table, on the Master block and in its item. A scene holds all the settings of every block, the Master section and the DCA included; not the cables, nor the PFL.
- Names: 16 characters at most, trimmed, without control characters or `§`. Without a name, the window shows « Scène 5 ». Saving again over a memory keeps its name.
- Saving over a filled memory asks for a second press (« Remplacer ? »). Recalling acts at once, as on a real console.
- In a scene, blocks are counted from the Master, on the right. After a block is added or removed on the left, each block still gets its own settings back, and its sends stay on their Aux and effects. A block the scene does not know keeps its settings.
- When a block placed on the right takes the Master role, the scenes move to it, and their blocks are counted one further. If the table has no scene at all, the block keeps those of its item.
- A table that splits: the part with the old Master block keeps the scenes.

**Left out:** fading from one scene to the next, protecting some voies from a recall, copying a scene to another table.

## Review Focus

1. **A scene recalled after a block was added or broken on either side:** each block gets its own settings, sends on the right Aux. Pinned by `SceneTest.aBlockAddedOnTheLeftChangesNothing` and `aNewMasterOnTheRightChangesNothing` (Task 2).
2. **Breaking the Master block and placing it back:** the 8 scenes are still there. Pinned by `MixerScenesGameTest.aBrokenMasterKeepsItsScenes` and `aPlacedMasterKeepsItsItemsScenes` (Task 3).
3. **Saving just after moving a fader, or recalling while one is moving:** the save has the last value, and the window does not send old settings over the recall. Pinned by `MixerScenesGameTest.aSaveHoldsTheLastSettingsReceived` (Task 3) for the server, and by the order fixed in Task 4 for the window (no client test exists: in-game check).
4. **A forged or late request** (memory 99, a name too long, an empty memory recalled, a player too far, an analog table): nothing changes; a name is cut, by the window and by `Scene`. Pinned by `SceneTest.aNameIsCleaned`, `ScenesTest.anUnknownMemoryChangesNothing` (Task 2) and `MixerScenesGameTest.aBadRequestChangesNothing` (Task 3).
5. **Every scene filled on a table of 8 blocks:** turning a knob still sends a small update, never the scenes. Pinned by `MixerScenesGameTest.clientsReceiveOnlyTheNames` (Task 3).

---

### Task 1: The DCA, from settings to sound

**Files:**
- Create: `src/main/java/com/ravecraft/mod/core/mixer/Dca.java`
- Modify: `core/mixer/VoieProcessing.java`, `core/mixer/MasterSettings.java`, `world/cable/ProcessingCodecs.java`, `world/cable/MixerCodecs.java`, `core/audio/mix/HopSettings.java`, `HopGain.java`, `StripRender.java`; client `audio/render/TableSettings.java`
- Test: create `core/mixer/DcaTest.java`; extend `HopGainTest`, `MixerSettingsTest`, `MixerCodecsTest`, `TableMixTest`

**Interfaces, produced:**
- `Dca` (final, static): `int COUNT = 4`; `int ALL = 0b1111`; `double amplitude(int groups, List<Integer> levels)`: the product of `DbStep.amplitude` over the groups set, 1 for none.
- `VoieProcessing(int cutHz, Gate gate, Compressor comp, List<EqBand> bands, int dcas)`: `dcas` is one bit per DCA, masked by `Dca.ALL`, fresh 0. `boolean inDca(int dca)`, `VoieProcessing withDca(int dca, boolean in)`; an index out of range is never in, and changes nothing. It sits here because this record is what only a digital mixer does to a voie, and `VoieSettings` already fills the 12 fields of its codec.
- `MasterSettings(..., OutputProcessing processing, List<Integer> dcaDb)`: always 4 levels, clamped, padded with 0. `withDca(int dca, int db)`.
- Saved as `dcas` in the voie's `processing` and `dca` in `master`; a missing field reads as fresh. The stream list is capped at `Dca.COUNT`.
- `HopSettings(voie, aux, master, effectDb, double dca)`; the 3 and 4 argument constructors stay, with `dca` 1.
- `HopGain.of(HopSettings with, Hop hop)` and `HopGain.fader(HopSettings with)`, DCA included. They replace the public `of(VoieSettings, Hop, AuxSettings, MasterSettings)` and `fader(VoieSettings)`; move their callers (`StripRender`, `through`, `effect`, `AirHop`, `HopGainTest`).

- [ ] **Step 1: Write the failing tests.**
  - `DcaTest`: `noGroupChangesNothing` → `amplitude(0, List.of(OFF, OFF, OFF, OFF)) == 1`; `levelsAddUp` → groups 1 and 3 at -6 and -4 equal `DbStep.amplitude(-10)` within 1e-9; `oneOffSilences` → 0.
  - `MixerSettingsTest`: `aVoieJoinsSeveralDca`; `aDcaOutOfRangeChangesNothing` (4 and -1); `dcaLevelsAreAlwaysFour` (from an empty list, then from 6 levels with 99 in it → clamped to the `DbStep` maximum).
  - `MixerCodecsTest`: both new fields survive the saved codec and the stream; a master and a voie saved without them read as fresh.
  - `HopGainTest`, with `dca = Dca.amplitude(1, List.of(-6, 0, 0, 0))`: `aDcaLowersTheMasterAndPostFaderAuxes`; `aPreFaderAuxIgnoresTheDca`; `aDcaLowersTheEffectSends`; `theMeterFollowsTheDca` (`fader(with)`).
  - `TableMixTest.aDcaMovesWithoutAClick`: on a steady tone, `dca` going from 1 to 0 gives the same samples as the voie's fader going from 0 dB to off, which `GainRamp` already smooths.
- [ ] **Step 2:** Run `./gradlew test --tests '*DcaTest' --tests '*HopGainTest' </dev/null`. Expected: compilation FAILS on `Dca`.
- [ ] **Step 3: Implement.** In `TableSettings.read`, the DCA levels come from the Master block of the table the hop crosses, `hop.table().getLast()`, not from `outBlock`, which for an Aux is another block. A tap of a Matrix carries no table, so pass the table of the hop it comes from. An empty table means no DCA. `TableSettings.gain` passes it too.
- [ ] **Step 4:** Run `./gradlew build codeQuality </dev/null`. Expected: BUILD SUCCESSFUL.
- [ ] **Step 5:** Commit: `Add the DCA of the digital mixer`.

### Task 2: What a scene holds

**Files:**
- Create in `src/main/java/com/ravecraft/mod/core/mixer/`: `Scene.java`, `Scenes.java`
- Modify: `core/mixer/AuxSeats.java`, `blockentity/MixerBlockEntity.java` (`reseat`), `world/cable/MixerCodecs.java`
- Test: create `SceneTest.java`, `ScenesTest.java`; extend `AuxSeatsTest`, `MixerCodecsTest`

**Interfaces, produced:**
- `AuxSeats.reseat(MixerSettings settings, Seat from, Map<Seat, Integer> newIndex, MixerModel model)` → `MixerSettings`: the body of `MixerBlockEntity.reseat`, moved, which now calls it.
- `Scene(String name, MasterSettings master, List<MixerSettings> blocks, int behind)`: `blocks` left to right, at most `MixerTables.MAX_BLOCKS`; `behind` is how many blocks now stand between the last of them and the Master, clamped to 0…8. `MAX_NAME = 16`; the constructor cleans the name, then cuts it, then trims it. `Scene.EMPTY`; `boolean filled()` = `!blocks.isEmpty()`.
  - `static Scene of(String name, List<MixerSettings> table)`: the master comes from the last block.
  - `List<MixerSettings> recall(List<MixerSettings> now, MixerModel model)`: the settings each block takes, as many as `now`.
  - `withName(String)`, `pushed(int by)` (adds to `behind`).
- `Scenes(List<Scene> all)`: always `COUNT = 8`, padded with `Scene.EMPTY`. `Scenes.EMPTY`; `boolean none()`; `Scene get(int)` (`Scene.EMPTY` when out of range); `Scenes with(int, Scene)` (unchanged when out of range); `Scenes pushed(int by)`; `List<Label> labels()` with `record Label(boolean filled, String name)`.
- `MixerCodecs.SCENES`, `SCENES_STREAM`, `LABELS` (`Codec<List<Scenes.Label>>`). The streams cap the memories at 8, the blocks at 8 and the name at `Scene.MAX_NAME`.

`recall`, the one algorithm to get right, with S saved blocks and N blocks now:
1. `shift = N - behind - S`. Saved block `i` goes to place `i + shift`; those outside 0…N-1 are ignored.
2. Each one kept is renumbered by `AuxSeats.reseat`, from seat `i` of an invented table to the map `seat i → i + shift`, so that its sends follow their Aux and effects.
3. Each keeps the `master` the block has in `now`; then the last block of the result takes the scene's `master`.

- [ ] **Step 1: Write the failing tests.** `SceneTest`, on digital blocks told apart by a fader level, with a send from the last voie to the Aux of the first block:
  - `aSceneComesBack`: save 3 blocks, change them all, recall → the saved settings.
  - `aBlockAddedOnTheLeftChangesNothing`: 3 saved, 4 now → block 0 keeps its settings, blocks 1 to 3 get theirs, and the send is now on Aux 2.
  - `aBlockGoneOnTheLeftIsIgnored`: 3 saved, 2 now → they get the settings of saved blocks 1 and 2; the send to the block gone is off.
  - `aNewMasterOnTheRightChangesNothing`: `pushed(1)`, 4 now → blocks 0 to 2 get theirs, block 3 keeps its voies and takes the scene's Master settings.
  - `aNameIsCleaned`: `"  §cLive\n set  "` → `"cLive set"`; 40 letters → 16.
  - `ScenesTest`: `thereAreAlwaysEight`; `anUnknownMemoryChangesNothing` (-1, 8, 99); `labelsTellWhatIsFilled`.
  - `AuxSeatsTest.reseatMovesSendsReturnsAndSources`.
  - `MixerCodecsTest.scenesSurviveBothCodecs`, and `theLargestScenesFitAPacket`: 8 scenes of 8 blocks with nothing at its default encode to less than 200 000 bytes on the stream.
- [ ] **Step 2:** Run `./gradlew test --tests '*SceneTest' --tests '*ScenesTest' </dev/null`. Expected: compilation FAILS on `Scene`.
- [ ] **Step 3: Implement.**
- [ ] **Step 4:** Run `./gradlew build codeQuality </dev/null`. Expected: BUILD SUCCESSFUL; the existing GameTests on sends that follow their block still pass.
- [ ] **Step 5:** Commit: `Add the scenes of a mixer table`.

### Task 3: Keeping, saving and recalling scenes

**Files:**
- Create: `world/cable/MixerScenes.java`, `network/payload/MixerScenePayload.java`, `src/gametest/java/com/ravecraft/mod/gametest/MixerScenesGameTest.java` (declared in the gametest `fabric.mod.json`)
- Modify: `blockentity/MixerBlockEntity.java`, `world/cable/MixerRows.java`, `registry/ModDataComponents.java`, `network/ModPayloads.java`, `network/MixerNetwork.java`, client `datagen/RaveCraftBlockLootProvider.java`

**Interfaces, produced:**
- `ModDataComponents.MIXER_SCENES` (`ravecraft:mixer_scenes`), persistent and synchronized: a creative player's client sends items back to the server, so an unsynchronized component would be lost. Set on the item only when a scene is filled, so that other blocks still stack. The loot table of a mixer copies it.
- `MixerBlockEntity`: `Scenes scenes()`, `void setScenes(Scenes)` (saves and sends), `List<Scenes.Label> sceneLabels()`; `takeMaster(MasterSettings master, Scenes handed)`. Saved under `scenes`. `getUpdateTag` removes `scenes` and adds `scene_labels`, so clients only have the labels.
- `MixerScenes` (static, server side), all on the table of the block at `pos`, all returning false and changing nothing when the table is not digital, a block entity is missing, or the memory does not exist: `boolean save(ServerLevel level, BlockPos pos, int memory)`, `recall(...)`, `rename(..., int memory, String name)`. The last two also refuse an empty memory.
- `MixerScenePayload(BlockPos pos, Action action, int memory, String name)` C→S, `Action` = `RENAME, SAVE, RECALL`, read by index; an unknown one reads as the first, as for the mod's other enums. `MixerNetwork` handles it with the reach check of `receive`, extracted, on the `SpeakerNetwork.allowCommand` budget.

Handing over, in `MixerRows`: `previousMaster` now returns the block entity. The new Master takes `from.scenes().pushed(d)`, `d` being the distance between the two blocks, and the old one is left with `Scenes.EMPTY`. If `from` has none, the new Master keeps its own, those of its item included: `applyImplicitComponents` must not replace scenes handed over, but must load the item's otherwise. When nobody hands over, the scenes are not touched.

- [ ] **Step 1: Write the failing GameTests**, on the helpers of `MixerSettingsGameTest`:
  - `aSceneComesBackOnTheWholeTable`: 3 digital blocks; save memory 2, change a fader, a DCA level and an effect on different blocks, recall → as saved.
  - `aSaveHoldsTheLastSettingsReceived`: `MixerNetwork.receive` with a new fader, then a save in the same tick, then another fader, recall → the first one.
  - `scenesSurviveSaveAndLoad`.
  - `aBrokenMasterKeepsItsScenes`: the dropped item has them. `aPlacedMasterKeepsItsItemsScenes`: that item placed back on the right of the same table shows them.
  - `scenesFollowTheRole`: a fresh block placed on the right gets them, the old Master has none, and a recall gives each block its settings.
  - `theItemsScenesDoNotReplaceTheTables`: a block whose item has scenes, placed on the right of a table that has some → the table's.
  - `aSplitKeepsTheScenesWithTheOldMaster`.
  - `replacingKeepsTheName`.
  - `aBadRequestChangesNothing`: memory 99 and -1, recall and rename of an empty memory, a player 20 blocks away, an analog table.
  - `clientsReceiveOnlyTheNames`: the update tag has `scene_labels`, and not `scenes`.
- [ ] **Step 2:** Run `./gradlew runGameTest </dev/null`. Expected: compilation FAILS on `MixerScenes`.
- [ ] **Step 3: Implement.** If `MixerBlockEntity` passes a size or coupling limit, move the reading and writing of its scenes into a small package-private class beside it.
- [ ] **Step 4:** Run `./gradlew build codeQuality </dev/null`. Expected: BUILD SUCCESSFUL.
- [ ] **Step 5:** Commit: `Save and recall the scenes of a digital table`.

### Task 4: The pages of the DCA and the scenes

**Files:**
- Create in `src/client/java/com/ravecraft/mod/client/screen/`: `DcaPage.java`, `ScenesPage.java`, `ScenesView.java`
- Modify: `core/mixer/TableStrip.java` (`Kind.DCA`), `StripSelection.java`, `DigitalScreen.java`, `BusStrip.java` (`addDca`, `dca`), `MixerTable.java`, `MixerText.java`, `widget/MixerToggle.java`, both `lang` files
- Test: `TableStripTest`, `SocketsLangTest`

**Decisions:**
- Layers, in order: Voies, Bus, DCA, Effets, Scènes. The DCA layer has its 4 strips; Scènes, like Effets, keeps the strips of the voies. The page buttons at the top left show for a voie, a bus strip and the Master only. The chosen DCA strip is framed. Choosing the Master from the DCA layer keeps the DCA strips.
- **DCA strip:** name « DCA1 » in `VoieStrip.STEEL`, fader at x 13, y 30, 80 high, level at the bottom. No M, no P, no meter.
- **DCA page:** title « DCA 1 » at 4, 4; « Voies de ce groupe » at y 22; one `MixerToggle` per voie, 32 × 18, from x 4, y 38, 8 per row, pitch 34 × 22, copper when in.
- **Scenes page:** title at 4, 4; memories 71 × 21 from x 4, y 16, pitch 72 × 23, 4 per row, copper for the chosen one (the first at opening). Text: number and name, cut to the button by `SpeakerSprites.fit`, the whole name in the tooltip; `5 -` when empty. At y 74, three buttons 71 × 15, pitch 72: Rappeler, Enregistrer, Renommer. Rappeler and Renommer are out of use on an empty memory.
- **Replacing:** the first press on a filled memory turns the button red, « Remplacer ? »; the second saves. Choosing a memory, a layer or another button cancels it.
- **Renaming:** the row becomes a text box (x 4, 143 wide, `setMaxLength(Scene.MAX_NAME)`) holding the current name, focused, and OK at x 148. Enter does the same as OK. The text typed lives in `ScenesView`, kept by `StripSelection` like `EffectsView`: the controls are rebuilt whenever another player changes the table, and the text and focus must survive.
- `MixerToggle` centres its text by its height; 12 and 13 give the place it has today.
- `MixerTable`: `int dcaDb(int)`, `setDca(int, int)`, `List<Scenes.Label> scenes()` read from the Master block entity each time, and `void scene(Action action, int memory, String name)`. The last one calls `flush()` **before** it sends, so that a save holds what the window shows and a recall is not followed by older settings. After a recall it sets every block's `quiet` to `SETTLE_TICKS`, so that the recalled settings show as soon as they arrive instead of a second later. `tick` also returns true when the labels changed.
- If a class passes a limit (25 methods for `MixerTable`, 20 classes for `DigitalScreen`), move the scenes of `MixerTable` into `ScenesView`, and the choice of a strip's drawing into `BusStrip`.

| Key (`screen.ravecraft.mixer.` …) | English | French |
|---|---|---|
| `layer.dca`, `layer.scenes` | DCA, Scenes | DCA, Scènes |
| `label.dca_voies` | Channels in this group | Voies de ce groupe |
| `dca` | DCA %s: %s | DCA %s : %s |
| `dca.hint` | Raises or lowers every channel of this group | Monte ou baisse toutes les voies de ce groupe |
| `dca_voie` | Channel %s: %s | Voie %s : %s |
| `dca_voie.hint` | Puts this channel under DCA %s | Place cette voie sous le DCA %s |
| `scene` | Scene %s | Scène %s |
| `scene.empty` | Empty memory | Mémoire vide |
| `scene.recall`, `scene.save`, `scene.rename` | Recall, Save, Rename | Rappeler, Enregistrer, Renommer |
| `scene.replace` | Replace? | Remplacer ? |
| `scene.recall.hint` | Sets the whole table as it was saved. What is not saved is lost | Remet toute la table comme enregistrée. Ce qui n'est pas enregistré est perdu |
| `scene.save.hint` | Keeps every setting of the table in this memory | Garde tous les réglages de la table dans cette mémoire |
| `scene.replace.hint` | Press again to replace this memory | Appuyer encore pour remplacer cette mémoire |

- [ ] **Step 1: Write the failing tests.** Add these keys to `SocketsLangTest.everyMixerControlIsTranslated`, and the two layers to `TABS` (8 characters at most). `TableStripTest.aDcaStaysWhenTheTableChanges`: a DCA strip keeps its index whatever block joins or leaves.
- [ ] **Step 2:** Run `./gradlew test --tests '*SocketsLangTest' --tests '*TableStripTest' </dev/null`. Expected: compilation FAILS on `Kind.DCA`.
- [ ] **Step 3: Implement.**
- [ ] **Step 4:** Run `./gradlew build codeQuality </dev/null`. Expected: BUILD SUCCESSFUL.
- [ ] **Step 5:** Commit: `Show the DCA and the scenes of the digital mixer`.

### Task 5: Documentation

**Files:** `docs/superpowers/specs/2026-12-14-mixing-console-design.md`, `docs/SPEC.md`

- [ ] **Step 1:** Spec §4.2: the rules above for the DCA and the scenes. §6: the scenes are apart from the settings, and clients only get their names. §7: ✅ on `feat/digital-effects` and `feat/digital-scenes`. §9: the states of the Scènes page; every layer now shows. `SPEC.md`: one line for `feat/digital-scenes`, in French, after `feat/digital-effects`. The box of item d stays unticked until the PRs are merged.
- [ ] **Step 2:** Run `./gradlew build codeQuality </dev/null`. Expected: BUILD SUCCESSFUL, every JUnit test and GameTest passed.
- [ ] **Step 3:** Commit: `Document the DCA and the scenes`.

**To check in game** (the user's side): two voies in a DCA, its fader moved while music plays; a voie with a pre-fader Aux whose DCA is off; save, change everything, recall with music playing, and listen for a click; rename while another player turns a knob; break the Master block and place it back; the analog table, unchanged.
