# Digital Outputs Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Give the digital mixer's outputs their treatment (equalizer and limiter on the Master and each Aux) and make its Matrices play.

**Architecture:** An output's settings are one nested record in `AuxSettings` and `MasterSettings`, neutral on the analog mixer. They act on the bus, after its sum, in `BusRender`. A Matrix is one more bus, made of the other buses of its table instead of crossings: the server sends one path per Matrix output, and the client expands it into the Master side and the Aux it carries. The window's pages learn to edit a voie or an output with the same code.

**Tech Stack:** Java 25, Fabric (Minecraft 26.3, Mojang names), JUnit 5, Fabric GameTests.

**Spec:** [docs/superpowers/specs/2026-12-14-mixing-console-design.md](../specs/2026-12-14-mixing-console-design.md), §1, §3.1, §4.2, §5, §6 and §9 (« Écran de la console numérique choisi »).

## Global Constraints

- Branch `feat/digital-outputs`, cut from `feat/digital-channel`. Commits in English, imperative, **no Claude attribution**. Never push without the user's yes.
- `core` stays pure Java, and each new `core` class has its JUnit test. `world`, `block` and `blockentity` never import `network`.
- Checkstyle, PMD and ArchUnit pass. Done only when `./gradlew build` and `./gradlew codeQuality` are green.
- Translations in `en_us.json` **and** `fr_fr.json`.
- The audio thread never allocates per block.
- A screen shows real values only, and stays still without a signal.
- The window's look is chosen: `art/proposals/digital-mixer/pages_final.png`, drawn by `pages2.py` (main checkout, never committed). Its coordinates are the reference.
- The analog mixer must look and sound as before.

**Values and rules the spec leaves open, fixed here:**

| Setting | Range | Fresh |
|---|---|---|
| Output equalizer | same 4 bands as a voie | flat |
| Limiter | threshold −60 to 0 dB, release 20 to 1000 ms | off, −3 dB, 150 ms |
| Matrix | fader, Master level, one level per Aux: all `DbStep` | 0, 0, off: a cabled Matrix plays the Master |

- Order on the Master and an Aux: sum and fader → reverb return (Master only) → equalizer → limiter → meter.
- Thresholds count the player's volume, as the compressor's do.
- A Matrix takes its sources **after** their fader, equalizer and limiter. Left takes Master left, right takes Master right, and each Aux, being mono, goes to both. It has no equalizer and no limiter (spec §4.2).
- The limiter is one per output, not one per side: the Master's two sides get the same gain.

**Left to later PRs, on purpose:**
- **`feat/digital-effects` (new):** two effects per block, the delay and its tapped tempo, one send per effect, the returns into the Aux. The spec had them in this PR. They touch the sends, the saved reverb and their own page, and nothing here needs them. Until then the table keeps its single reverb.
- `feat/digital-scenes`: DCA and scenes.

## Review Focus

1. **A Matrix cabled back into its own table, directly or through another one:** the chain is silenced as a loop, and rendering never recurses forever. Pinned by `SignalFlowMixerTest.aMatrixBackIntoItsTableIsALoop` (Task 4) and `TableMixTest.matricesCabledInALoopStillRender` (Task 3).
2. **A block added on the left, or a table split:** a Matrix's level for an Aux follows that Aux. Pinned by `MixerSettingsGameTest.matrixLevelsFollowTheirAux` (Task 1).
3. **A Matrix used alone, with nothing on the Master's sockets:** it still plays the Master's sum. Pinned by `TableMixTest.aMatrixPlaysWithoutAMasterSpeaker` (Task 3).
4. **Two players together, or one side louder:** the limiter holds the sum, and the image does not move. Pinned by `TableOutputsTest.twoStreamsAreLimitedAsTheirSum` and `theMasterSidesShareTheirLimiter` (Task 2).
5. **Switching the limiter on, or lowering its threshold, while music plays:** no click. Pinned by `PeakLimiterTest.aNewSettingGlides` (Task 2).

---

### Task 1: Settings of the outputs

**Files:**
- Create in `src/main/java/com/ravecraft/mod/core/mixer/`: `Limiter.java`, `OutputProcessing.java`, `MatrixSettings.java`
- Modify: `AuxSettings.java`, `MasterSettings.java`, `MixerSettings.java`, `VoieProcessing.java` and `VoieSettings.java` (their private `fitBands` and `fitSends` become package-visible), `world/cable/MixerCodecs.java`, `world/cable/ProcessingCodecs.java`, `blockentity/MixerBlockEntity.java` (`reseat`)
- Modify the callers of the changed constructors: client `BusStrip.java`, and the tests that build `AuxSettings`, `MasterSettings` or `MixerSettings`
- Test: `OutputProcessingTest` (new), `MixerSettingsTest`, `MixerCodecsTest`, `MixerSettingsGameTest`

**Interfaces (all produced):**
- `record Limiter(boolean on, int thresholdDb, int releaseMs)`
- `record OutputProcessing(List<EqBand> bands, Limiter limiter)`: always 4 bands, same rules as `VoieProcessing`; `withBand(int, EqBand)`, `withLimiter(Limiter)`
- `record AuxSettings(int levelDb, boolean preFader, OutputProcessing processing)`, `record MasterSettings(int levelDb, ReverbType reverb, int returnDb, OutputProcessing processing)`
- `record MatrixSettings(int levelDb, int masterDb, List<Integer> auxDb)`: `auxDb` always `VoieSettings.MAX_SENDS` long, padded with `DbStep.OFF`; `withAux(int aux, int db)`, `withAuxes(List<Integer>)`
- `record MixerSettings(List<VoieSettings> voies, List<AuxSettings> auxes, List<MatrixSettings> matrices, MasterSettings master)`, with `withMatrix(int, MatrixSettings)`
- Each record clamps in its constructor, has a `DEFAULT` and one `with…` per field.
- `MixerSettings.fit(MixerModel)` resizes `matrices` to `model.matrices()`, and on `ANALOG` resets the processing of the Aux and the Master.

- [ ] **Step 1: Write the failing tests.**
  - `OutputProcessingTest`: `clampsEveryField` (both ends of the table above); `alwaysFourBands` (0 and 6 bands → 4, a shelf asked for on band 2 is a bell); `aFreshMatrixPlaysTheMaster` (`MatrixSettings.DEFAULT`: 0, 0, eight times `DbStep.OFF`).
  - `MixerSettingsTest`: extend `fitDropsWhatTheModelCannotShow`: an Aux and a Master with a limiter that is on keep it through `fit(DIGITAL)` and lose it through `fit(ANALOG)`; `matrices()` has 1 entry on `DIGITAL`, 0 on `ANALOG`.
  - `MixerCodecsTest`: `outputsRoundTrip` (Aux, Master and Matrix with every field changed, through `SETTINGS` and `SETTINGS_STREAM`); `anOldSaveReadsWithFreshOutputs`.
  - `MixerSettingsGameTest.matrixLevelsFollowTheirAux`: two digital blocks; the right block's Matrix has Aux 1 at −4 dB and Aux 2 at −8 dB. A third block joins on the left → the same Matrix reads off, −4, −8.
- [ ] **Step 2:** Run `./gradlew test --tests '*core.mixer*' --tests '*MixerCodecsTest' </dev/null`. Expected: it fails to compile on `OutputProcessing`.
- [ ] **Step 3: Implement.** Every new field is `optionalFieldOf` (keys `processing`, `limiter`, `matrices`). `MixerBlockEntity.reseat` renumbers `auxDb` with the same `AuxSeats.remap` as the sends.
- [ ] **Step 4:** Run the same command, then `./gradlew runGameTest </dev/null`. Expected: PASS for both.
- [ ] **Step 5:** Commit: `Add the digital outputs' settings`.

### Task 2: Equalizer and limiter of an output

**Files:**
- Create in `core/audio/mix/`: `EqBands.java`, `PeakLimiter.java`, `LimiterRender.java`, `Limiters.java`
- Modify: `HopChain.java`, `StripRender.java`, `BusRender.java`, `TableMix.java` (`Taps`, `wire`), client `audio/render/MixerMeters.java`
- Test: `PeakLimiterTest`, `TableOutputsTest` (new), `MixRig` (the new tap); `HopChainTest` stays as it is and passes

**Interfaces:**
- Consumes: `OutputProcessing`, `Limiter` (Task 1).
- Produces:
  - `EqBands(double sampleRate)`: `void apply(float[] samples, int count, List<EqBand> bands)`, the four-band part of `HopChain.equalize`, now shared;
  - `PeakLimiter(double sampleRate)`: `void gains(float[] peaks, int count, Limiter with, double unit, float[] out)`, `boolean idle(Limiter with)`, `double reductionDb()` (the largest of the last block);
  - `LimiterRender.gains(long block, TableMix.Input input)` → the block's gains, or null while idle;
  - `TableMix.Taps.gauge(BusKey bus)` → `VoieGauge`; `MixerMeters.reductionDb(pos, slot)` also answers for `MASTER_L` and `aux(index)`. Both Master sides use the `MASTER_L` slot.

**How it works**, the part the signatures do not say:
- `BusRender` works in two cached steps. `mixed(block, input)` sums, adds the reverb, then equalizes. `read` asks its limiter for the gains, applies them once, then raises the meter. Both mark the block as rendered **before** reading anything, as today.
- The output's `OutputProcessing` comes from the settings its strips read (`HopSettings.aux()` or `master()`), as the reverb's type does now.
- `Limiters` mirrors `Sidechains`: one `LimiterRender` per output block, kind (Master or Aux), slot and depth, kept through a rewire. Depth is the one `Sidechains` already computes, for the same reason: no limiter waits for a sum that waits for it. Its peaks are the largest of its buses' `mixed` samples.
- Reduction in dB, per sample: `r = max(wanted, r · e^(−1/(release · rate)))`, with `wanted = max(0, peakDb − threshold)`. The attack is instant, so nothing passes the threshold. Comment: `shortcut: no look-ahead, so a hard attack is flattened at once; add a few ms of it if players hear it crackle`.
- A change of threshold glides in a straight line over one block, and switching on or off scales `wanted` from 0 to 1 over one block.

- [ ] **Step 1: Write the failing tests.**
  - `PeakLimiterTest` (48 kHz): `nothingPassesTheThreshold` (a 100 Hz sine of 0.5, threshold −20 → from the second block, no sample × gain above 0.1 + 1e−4); `theReleaseTakesItsTime` (peaks 0.5 until settled, then 0.05; release 150 ms → after 150 ms the reduction is 37 % ± 3 of its 13.98 dB); `theUnitCountsInTheLevel` (peaks 1, unit 0.05, threshold −20 → gain 1); `aNewSettingGlides` (constant 0.5, switched on at −20, then threshold −40: no step between two output samples above 0.001); `offIsIdle`.
  - `TableOutputsTest`, constant streams, limiter on at −20:
    - `twoStreamsAreLimitedAsTheirSum`: 0.25 and 0.25 on `MASTER_L` → 0.1 ± 0.001, and the gauge reads 14 ± 0.1 dB;
    - `theMasterSidesShareTheirLimiter`: 0.5 left and 0.05 right → 0.1 and 0.01;
    - `anAuxHasItsOwnLimiter`: limiter on for the Aux only → the Aux at 0.1, the Master untouched;
    - `theOutputEqualizerActsOnTheSum`: Master band 1 a low shelf at 100 Hz, +6 dB, on a constant 0.1 → 0.2 ± 0.002 once settled;
    - `theLimiterSurvivesARewire`: settled, then a silent stream joins → the next block starts within 0.001 of the last.
- [ ] **Step 2:** Run `./gradlew test --tests '*PeakLimiter*' --tests '*TableOutputs*' </dev/null`. Expected: it fails to compile on `PeakLimiter`.
- [ ] **Step 3: Implement.**
- [ ] **Step 4:** Run `./gradlew test </dev/null`. Expected: BUILD SUCCESSFUL, the existing `TableMixTest` cases untouched.
- [ ] **Step 5:** Commit: `Add the outputs' equalizer and limiter`.

### Task 3: A Matrix sums its table

**Files:**
- Modify: `core/cable/HopOut.java`, `core/cable/Hop.java`, `core/audio/mix/MixSignal.java`, `BusRender.java`, `TableMix.java` (`Input`, `collect`, `wire`), `Sidechains.java` (`depth`), `HopGain.java`
- Create: `core/audio/mix/SourceRender.java`
- Modify: `network/payload/StreamOutputsPayload.java` (`HOP_CODEC`), client `TableSettings.java`, `MixSessions.java`, `MixerMeters.java`, `PflRender.java`, and the tests that build a `Hop`
- Test: `HopTest` (new), `MixSignalTest`, `TableMixTest`, `HopGainTest`, `StreamOutputsPayloadTest`

**Interfaces:**
- Consumes: `MatrixSettings` (Task 1), `BusRender.read` (Task 2).
- Produces:
  - `HopOut.MATRIX_L`, `HopOut.MATRIX_R`, after `AUX`;
  - `Hop` gets a 9th component `List<DevicePos> table`: the blocks of the table, left to right, Master last, for a hop to a Matrix; empty otherwise. For a Matrix, `outSlot` is the Matrix inside its block and `send` is −1;
  - `List<Hop> Hop.taps()`: for a Matrix, the hops of the same voie to the Master side it carries (when the voie feeds that side) and to every Aux; otherwise the hop itself. They equal the hops `MixPaths` gives to a speaker on that output;
  - `Bus(BusKey key, Set<Crossing> crossings, Set<Source> sources)`, `record Source(int aux, Bus bus)` with `aux` −1 for the Master. One of the two sets is always empty;
  - `TableMix.Input.matrix(BusKey key)` → `@Nullable MatrixSettings`, null keeps the last ones;
  - `HopGain.through(Hop hop, Function<Hop, HopSettings> settings, MatrixSettings matrix)`: the whole gain of a hop, a Matrix's being the sum over its taps. `HopGain.of` refuses a Matrix hop with an `IllegalArgumentException`;
  - `MixerMeters.matrix(int index, int side)`: its meter slot.

- [ ] **Step 1: Write the failing tests.**
  - `HopTest`: `aStereoVoieTapsItsOwnMasterSide` (side 0 → `MATRIX_L`, table of 2: Master left, Aux 1, Aux 2; to `MATRIX_R`: the two Aux only); `aMonoVoieTapsBothSides`; `anotherHopIsItsOwnTap`.
  - `MixSignalTest`: `aMatrixIsMadeOfTheTablesOutputs` (its Master source equals the `Bus` of a speaker on the Master); `aMatrixMeetsTheStreamsOfItsSources` (`MixSignal.buses` of a path to a Matrix also holds the Master's and the Aux's keys, so `MixMembers` plays their streams together).
  - `TableMixTest`, constant stream 0.5:
    - `aMatrixPlaysWithoutAMasterSpeaker`: only a Matrix sink, fresh settings → 0.5;
    - `aMatrixMixesItsSources`: the Matrix takes the Master at −20 dB and Aux 1 at 0 dB, the voie's send at 0 dB → 0.3 ± 0.001 (0.05 from the Master, 0.25 from the Aux, which takes half of each side);
    - `aMatrixComesAfterTheLimiter`: Master limiter at −20 → 0.1;
    - `aMatrixIntoAnotherTable`: the second table's Master plays it;
    - `matricesCabledInALoopStillRender`: two tables, each Matrix path entering the other → the render ends, and every sample is finite.
  - `HopGainTest.aMatrixGainIsTheSumOfItsTaps`.
  - `StreamOutputsPayloadTest`: the round trip holds a hop to `MATRIX_R` with a table of 8.
- [ ] **Step 2:** Run `./gradlew test --tests '*HopTest' --tests '*MixSignal*' --tests '*TableMix*' --tests '*HopGain*' </dev/null`. Expected: it fails to compile on `MATRIX_L`.
- [ ] **Step 3: Implement.** `SourceRender` is a source of a Matrix as it plays: its `BusRender`, its ramp, and the fade-out over one block when it leaves, as `StripRender` does. A Matrix bus has no reverb, no equalizer and no limiter. Its depth is the largest of its sources'. `TableSettings` reads each hop's taps, and the Matrix settings by `BusKey`. `PflRender` publishes per hop the voie and `HopGain.through`; extend its `shortcut:` comment: the headphones also skip the equalizer and the limiter of the outputs crossed before.
- [ ] **Step 4:** Run `./gradlew test compileClientJava </dev/null`. Expected: BUILD SUCCESSFUL.
- [ ] **Step 5:** Commit: `Let a Matrix sum its table's outputs`.

### Task 4: Cables on the Matrix sockets

**Files:**
- Modify: `core/cable/MixerRoutes.java` (`Route`), `core/cable/MixPaths.java` (`cross`)
- Test: `MixerRoutesTest`, `MixPathsTest`, `SignalFlowMixerTest`, `MixerBlockGameTest`

**Interfaces:**
- Consumes: `Hop` with its table (Task 3).
- Produces: `Route(DevicePos master, List<SocketRef> masterOuts, List<SocketRef> auxes, List<SocketRef> matrices, List<DevicePos> table)`; `outputs()` gives the Master, the Aux, then the Matrices, so `SignalFlow` follows them too.

A Matrix output gets **one** path per way into the table, not one per source: a speaker keeps at most 16 paths, and 8 Aux would fill them.

- [ ] **Step 1: Write the failing tests.**
  - `MixerRoutesTest.aDigitalTableLeavesByItsMatrices`: two blocks → four Matrix sockets, left to right; an analog table has none.
  - `MixPathsTest`: `aMatrixTakesOnePathPerInput` (a stereo player → the Matrix's left speaker has 2 paths, each with one hop to `MATRIX_L`, its slot, and the table's blocks); `theTapsAreThePathsOfTheOtherOutputs` (speakers on the Master and the Aux too: the taps of the Matrix's hops equal their hops).
  - `SignalFlowMixerTest`: `matrixCarriesNothing` becomes `aMatrixCarriesTheSignal`; `aMatrixBackIntoItsTableIsALoop` (a Matrix into a voie of the same table); `matrixIntoAnotherTableIsNoLoop` cables table 1's Master into table 2 and table 2's Matrix back into table 1, which is now a real loop: it becomes `aMatrixBackThroughAnotherTableIsALoop`; `aMatrixIntoAnotherTablePasses` (table 1's Matrix into table 2: its Master speaker sounds, no loop).
  - `MixerBlockGameTest`: a player, a digital block and a speaker on the Matrix → the speaker is linked to the player.
- [ ] **Step 2:** Run `./gradlew test --tests '*core.cable*' </dev/null`. Expected: it fails to compile on `Route`'s `matrices`.
- [ ] **Step 3: Implement.**
- [ ] **Step 4:** Run `./gradlew test runGameTest </dev/null`. Expected: BUILD SUCCESSFUL.
- [ ] **Step 5:** Commit: `Carry the signal out of the Matrix sockets`.

### Task 5: Pages of the Aux and the Master

**Files:**
- Create: `core/mixer/TableStrip.java`, client `screen/LimiterPage.java`, `screen/StripPage.java` (replaces `VoiePage.java`), `screen/PageTarget.java`
- Modify: client `PageKnobs.java`, `EqPage.java`, `InputPage.java`, `GatePage.java`, `CompPage.java`, `FrequencyCurve.java`, `DigitalScreen.java`, `BankStrip.java`, `BusStrip.java`, `MixerTable.java`; `core/mixer/EqCurve.java`, `core/mixer/LevelCurve.java`; `en_us.json`, `fr_fr.json`
- Test: `TableStripTest` (new), `EqCurveTest`, `LevelCurveTest`, `SocketsLangTest`

**Interfaces:**
- Consumes: the records of Task 1, `MixerMeters.reductionDb` (Task 2).
- Produces:
  - `record TableStrip(Kind kind, int index)`, `enum Kind {VOIE, AUX, MATRIX, MASTER}`, `static TableStrip bus(int place, int auxes)`: the Bus layer's strip at a place, every Aux then every Matrix;
  - `record PageTarget<T>(Supplier<T> get, Consumer<T> set, Object name)`: what a page edits, and how its tooltips name it. `PageKnobs.Control<T>` and `PageKnobs.of(PageTarget<T>, Control<T>)` follow;
  - `StripPage`: `INPUT, GATE, COMP, EQ, SENDS` for a voie, `EQ, LIMITER` for an Aux and the Master, `static List<StripPage> of(TableStrip.Kind)`;
  - `EqCurve(List<EqBand> bands)`: without a low cut; `LevelCurve.limiter(Limiter, double inDb)`.

- [ ] **Step 1: Write the failing tests.**
  - `TableStripTest.theAuxComeBeforeTheMatrices`: 3 Aux → place 2 is Aux 2 (from 0), place 3 is Matrix 0.
  - `LevelCurveTest.theLimiterIsAFlatTop`: −12 → 0 gives −12, −20 gives −20; off gives the input.
  - `EqCurveTest.anOutputHasNoLowCut`: flat at 20 Hz.
  - `SocketsLangTest`: `page.limiter` (Limiteur, Limiter) joins `aTabNameFitsItsButton`; `limiter`, `limiter_threshold`, `limiter_release` have their name and `.hint`; `strip.voie`, `strip.aux`, `strip.master` exist.
- [ ] **Step 2:** Run `./gradlew test --tests '*TableStrip*' --tests '*Curve*' --tests '*SocketsLangTest' </dev/null`. Expected: it fails to compile on `TableStrip`.
- [ ] **Step 3: Let the pages edit any target.** The hints of `band_freq`, `band_gain`, `band_q`, `shelf` take a strip's name instead of a voie's number: « … sur %s », with « la voie 3 », « l’Aux 1 », « le Master ». A voie's window looks exactly as before.
- [ ] **Step 4: Write `LimiterPage`** as `q_limiter`: curve at (4, 16), 76 × 76; reduction bar at (84, 16); switch « Limiteur » at (96, 16), 56 wide; the reduction in dB at (160, 18); knobs Seuil and Relâche at (92, 42), 62 apart. Share the curve, bar and value with `CompPage`: they are the same.
- [ ] **Step 5: Choose an output in `DigitalScreen`.**
  - Pressing an Aux strip or the Master selects it, its controls included. The white frame follows; the page title gives its name.
  - Master selected: its pages on the left and no layer button lit, as in the mock-up; the bank of strips stays. From the Effets layer, pressing the Master shows the Voies strips.
  - A layer button goes back to the strip last chosen in that layer, the first one otherwise. The page chosen is kept per kind.
  - The chosen Aux follows its block when the table changes, as the voie does.
- [ ] **Step 6:** Run `./gradlew test compileClientJava codeQuality </dev/null`. Expected: BUILD SUCCESSFUL. `DigitalScreen` is close to the coupling limit: if it passes it, the selection moves to its own class, not the limit.
- [ ] **Step 7:** Commit: `Add the pages of the Aux and the Master`.

### Task 6: The Matrix strip and its sources

**Files:**
- Create: client `screen/SourcesPage.java`
- Modify: client `BusStrip.java`, `DigitalScreen.java`, `StripPage.java` (`SOURCES`, for a Matrix), `MixerTable.java` (`matrices()`, `matrix(int)`, `setMatrix(int, MatrixSettings)`, `matrixBlock(int)`, `matrixSlot(int)`), `en_us.json`, `fr_fr.json`
- Test: `SocketsLangTest`

**Interfaces:**
- Consumes: `TableStrip.bus`, `StripPage`, `PageTarget` (Task 5), `MixerMeters.matrix` (Task 3).

- [ ] **Step 1: Write the failing test.** `SocketsLangTest`: `page.sources` fits its button; `matrix`, `matrix_master`, `matrix_aux` have their name and `.hint`; `strip.matrix` exists (« la Matrice %s »).
- [ ] **Step 2:** Run `./gradlew test --tests '*SocketsLangTest' </dev/null`. Expected: FAIL, missing `page.sources`.
- [ ] **Step 3: Write the strip.** Turquoise « Mat n » (`VoieStrip.TURQUOISE`), no button, fader, value, and a meter that reads the louder of its two sides. The Bus layer counts the Matrices, so its bar scrolls.
- [ ] **Step 4: Write `SourcesPage`** as `q_sources`: a steel « Master » knob at (20, 38), 60 wide, then green « Aux n » knobs from x 80, 60 apart. With more than 3 Aux: Master at x 2, 44 wide, and the Aux from x 46, 31 apart, so 8 Aux fit the 295 px panel.
- [ ] **Step 5:** Run `./gradlew test compileClientJava </dev/null`. Expected: BUILD SUCCESSFUL.
- [ ] **Step 6:** Commit: `Show the Matrices on the digital mixer's window`.

### Task 7: Docs and full check

**Files:**
- Modify: the spec, `docs/SPEC.md`

- [ ] **Step 1: Update the spec.** §3.1: the Matrix is no longer mute. §4.2: the values and rules of this plan's table. §7: mark `feat/digital-outputs` (equalizer, limiter, Matrices), add `feat/digital-effects` (two effects per block, delay with tapped tempo) before `feat/digital-scenes`, and count six PRs. §9: the pages of the outputs and the Matrix strips are there.
- [ ] **Step 2: Update `docs/SPEC.md`**, item 2d.
- [ ] **Step 3:** Run `./gradlew build codeQuality </dev/null`. Expected: BUILD SUCCESSFUL.
- [ ] **Step 4:** Commit: `Document the digital mixer's outputs`.
- [ ] **Step 5: In-game check (by the user):**
  - the window matches the mock-up for an Aux, the Master and a Matrix, with 1, 3 and 8 blocks;
  - the limiter holds two players together, its bar follows the music and falls back in silence, and nothing crackles;
  - a stereo track stays centred under strong limiting, and no knob clicks;
  - a speaker on the Matrix plays the Master at once; each source's level changes it, and an Aux can play there alone;
  - a Matrix cabled into another table is heard, and back into its own table is silenced;
  - settings are still there after leaving the world, and in the item of a broken block;
  - the analog mixer looks and sounds as before.
