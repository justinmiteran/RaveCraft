# System processor Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Add the system processor: a rack block between a source and the amplifiers, with 4 outputs that each pick a source, filter a band, set a gain, mute and limit, heard in game and counted in the amplifier load.

**Architecture:** The processor is a new `Device` variant with its own socket plan. The signal walk (`SignalFlow`, `MixPaths`) crosses it like an amplifier: it adds `min(gain, threshold)` to the signal's gain and stamps a `ProcessorBand` (cuts, limiter, mono, which output) on every speaker behind it. The band travels to the client with each speaker output; the client narrows the speaker's equalizer to the band and runs a peak limiter on the voice. Settings live in the block entity and its item, like the amplifier's.

**Tech Stack:** Java 25, Fabric 26.3 (Mojang names), JUnit 5, Fabric GameTests, Checkstyle/PMD/ArchUnit.

**Spec:** `docs/superpowers/specs/2026-12-22-big-systems-design.md` §3 (and §8 palier 3, §9, §10 PR 1, §11). The spec is on branch `docs/big-systems-spec`; cut `feat/system-processor` from `main` once that spec PR is merged, or from `docs/big-systems-spec` until then.

## Global Constraints

- Follow `CLAUDE.md`: Mojang names, `core` in pure Java, no `static` mutable state, Javadoc on every class and public method, cognitive complexity ≤ 15, ≤ 400 lines per file, ≤ 25 methods per class.
- `./gradlew build` and `./gradlew codeQuality` green before a task is called done (`export JAVA_HOME="/c/Program Files/Eclipse Adoptium/jdk-25.0.5.8-hotspot"` first).
- Sockets: 2 inputs A (orange dot) and B (blue dot), no line; 4 outputs 1 to 4, no dot, **violet** line, new charter row « Violet : sortie de processeur ».
- Output defaults: source A for outputs 1 and 3, B for 2 and 4; low cut off; high cut off; gain 0 dB; not muted; limiter off.
- Ranges: low cut off or 20–500 Hz; high cut off or 1–20 kHz; gain −∞ (fader at bottom) to +6 dB; limiter threshold −30 to 0 dB or off. Filters 24 dB/octave (the speaker equalizer's slope).
- Presets (not stored): « Têtes » = low cut 100 Hz, high cut off; « Caissons » = source A+B, high cut 100 Hz, low cut off.
- Load: level reaching the amp = output gain, capped by the limiter threshold when on; muted output or no source = no load. Computed on events, never per tick.
- Mute reason for a speaker behind a muted processor output: « Sortie du processeur coupée » / "Processor output muted".
- Palier 3 recipe; translations in `en_us.json` and `fr_fr.json`; creative tab; loot; `mineable/pickaxe`.
- Visual rule: show 3–4 rendered concepts and let the user pick before drawing the final model and textures.
- Commits in English, imperative, **no Claude attribution line**. No push, no PR without the user's approval.

## Review Focus

1. **Equalizer rebuilt every tick.** `OutputVoice.configure` compares profiles with `!=`; a narrowed profile is a new record each tick, so the EQ would reset 20 times a second and click. Expect equal profiles to keep the same EQ → Task 5 changes the check to `equals` and tests `DeviceProfile.narrowed` equality.
2. **Loops through the processor.** Output 1 cabled back into input A (or two processors in a ring) must give `Mute.LOOP`, never hang → test in Task 3.
3. **One speaker behind two outputs.** Outputs 1 and 2 both reaching the same speaker (through two amps on a linked chain) must follow the existing `FED_TWICE` rule → test in Task 3.
4. **Old items and worlds.** A processor item or block entity with no saved settings loads `ProcessorSettings.DEFAULT` → GameTest in Task 6.
5. **Bad packets.** An output index outside 0–3, or out-of-range values, must be refused or clamped server-side, never crash → test in Task 6.

---

### Task 1: Visual concepts (user gate)

**Files:**
- Create: `art/models/system_processor_concepts.bbmodel` (scratch, not committed if the user rejects all)

- [ ] **Step 1:** Extract the closest vanilla references (the amplifier's own textures in `textures/block/amplifier/`, vanilla `smoker_front`, `observer_front`) and the current amplifier models; note the rack size the amps use (`AmpModels`).
- [ ] **Step 2:** Render 4 concepts of a 1-block rack processor, front and back (back shows the 6 sockets per the charter: A/B inputs with orange/blue dots, 4 outputs with violet lines), plus a flat inventory icon idea. Use `bbmodel_render` / `bbmodel_contact_sheet`.
- [ ] **Step 3:** Show the sheet to the user and **stop until they pick one**. Record the pick in the ledger.

### Task 2: Processor settings in `core`

**Files:**
- Create: `src/main/java/com/ravecraft/mod/core/processor/ProcessorSource.java`, `ProcessorOutput.java`, `ProcessorSettings.java`, `ProcessorPreset.java`
- Create: `src/main/java/com/ravecraft/mod/component/ProcessorCodecs.java`
- Modify: `src/main/java/com/ravecraft/mod/registry/ModDataComponents.java` (add `PROCESSOR_SETTINGS`)
- Test: `src/test/java/com/ravecraft/mod/core/processor/ProcessorSettingsTest.java`

**Interfaces:**
- Produces:
  - `enum ProcessorSource { A, B, BOTH; boolean takes(int input) }` (input 0 = A, 1 = B).
  - `record ProcessorOutput(ProcessorSource source, int lowCutHz, int highCutHz, int gain, boolean muted, Limiter limiter)` with constants `LOW_CUT_MIN = 20`, `LOW_CUT_MAX = 500`, `HIGH_CUT_MIN = 1000`, `HIGH_CUT_MAX = 20000`, `CUT_OFF = 0`, `MAX_GAIN = 6`, `GAIN_OFF = AmpSettings.GAIN_OFF`, `MIN_THRESHOLD = -30`; methods `double gainDb()` (−∞ at `GAIN_OFF`), `double levelDb()` (gainDb capped by the threshold when the limiter is on), `ProcessorOutput with(ProcessorPreset)`, and one `withX` per field. Reuses `core.mixer.Limiter` (release left at its default).
  - `record ProcessorSettings(List<ProcessorOutput> outputs)`, `OUTPUTS = 4`, `DEFAULT`, `ProcessorOutput output(int index)`, `ProcessorSettings with(int index, ProcessorOutput output)` (throws `IllegalArgumentException` outside 0–3).
  - `enum ProcessorPreset { TOPS, SUBS }`.
  - `ProcessorCodecs.SETTINGS` (`Codec`) and `ProcessorCodecs.SETTINGS_STREAM` (`StreamCodec`), reusing the limiter codec in `MixerCodecs`.

- [ ] **Step 1: Write the failing tests** in `ProcessorSettingsTest`:
  - `defaultsFollowTheSpec`: outputs 0 and 2 have source `A`, 1 and 3 have `B`; every output has both cuts `CUT_OFF`, gain 0, not muted, limiter off.
  - `cutsAreClampedOrOff`: `lowCutHz` 5 → 20, 900 → 500, 0 → 0; `highCutHz` 300 → 1000, 30000 → 20000, 0 → 0.
  - `gainIsClamped`: 12 → 6, −99 → `GAIN_OFF`; `gainDb()` of `GAIN_OFF` is `NEGATIVE_INFINITY`.
  - `thresholdIsClampedToMinus30`: limiter threshold −60 → −30.
  - `levelIsCappedByTheLimiter`: gain +6, limiter on at −1 → `levelDb()` −1; limiter off → 6.
  - `presetsFillTheBand`: `TOPS` → low 100, high off, source unchanged; `SUBS` → source `BOTH`, high 100, low off.
  - `outputIndexOutsideRangeThrows`: `with(4, …)` and `output(-1)` throw `IllegalArgumentException`.
  - `listIsCopied`: the record holds an immutable copy of exactly 4 outputs; 3 outputs throw.
- [ ] **Step 2: Run** `./gradlew test --tests '*ProcessorSettingsTest'`. Expected: FAIL, classes missing.
- [ ] **Step 3: Implement** the four `core.processor` classes, then `ProcessorCodecs` and the `PROCESSOR_SETTINGS` data component (registered like `AMPLIFIER_SETTINGS`).
- [ ] **Step 4: Run** the same command. Expected: PASS.
- [ ] **Step 5: Commit** `Add the system processor settings`.

### Task 3: The processor in the signal walk

**Files:**
- Modify: `core/cable/device/Port.java` (add `PROCESSOR_IN(IN)`, `PROCESSOR_OUT(OUT)`), `SocketPlan.java` (add `PROCESSOR = pair(PROCESSOR_IN, 0)` + 4 × `mono(PROCESSOR_OUT, n)`), `Device.java` (add `record Processor(Facing4 facing, ProcessorSettings settings)` to the sealed list, factory `Device.processor(...)`, `powered()` true), `SocketSpots.java`, `core/sockets/PeerKind.java` (add `PROCESSOR`), `core/sockets/SocketReports.java` (returns `Optional.empty()` for now; Task 7 fills it)
- Create: `core/cable/signal/ProcessorBand.java`, `core/cable/signal/ProcessorRoutes.java`
- Modify: `core/cable/signal/SignalPassage.java` (add `Processed`), `SignalFlow.java`, `MixPaths.java`, `Fed.java` (add `ProcessorBand band`), `Mute.java` (add `PROCESSOR_MUTED("processor_muted")`)
- Test: `src/test/java/com/ravecraft/mod/core/cable/signal/SignalFlowProcessorTest.java`, `ProcessorBandTest.java`; extend `AmpLoadsTest.java`, `WalksAgreeTest.java`

**Interfaces:**
- Consumes: Task 2 `ProcessorSettings`, `ProcessorOutput.levelDb()`, `ProcessorSource.takes(int)`.
- Produces:
  - `record ProcessorBand(DevicePos processor, int output, int lowCutHz, int highCutHz, int limitDb, boolean limiting, boolean mono)` with `NONE` (output −1), `boolean present()`, `static ProcessorBand of(DevicePos, int, ProcessorOutput)` and `ProcessorBand then(ProcessorBand next)` (a speaker behind two chained processors keeps the narrowest band: highest low cut, lowest non-off high cut, lowest threshold, `mono` or-ed, identity of the last processor).
  - `SignalPassage.Processed(List<ProcessorRoutes.Output> outputs)`; `ProcessorRoutes.Output(SocketRef out, double levelDb, ProcessorBand band, Mute stops)`; `stops` is `PROCESSOR_MUTED` for a muted output.
  - `Fed.band()`; `Fed` gains the field last, `ProcessorBand.NONE` where no processor was crossed.
- Rules: the processor passes line level only (`powered ? STOPPED`, like a mixer); an output takes the arrival when its source `takes` the input's side; the signal leaves with `gainDb + levelDb` and its band `then`-ed; `MixPaths` crosses it without adding a hop.

- [ ] **Step 1: Write the failing tests** (build graphs like `SignalFlowTest` does):
  - `ProcessorBandTest.thenKeepsTheNarrowestBand`: (low 100, high off) then (low 50, high 120) → low 100, high 120; `mono` or-ed.
  - `topBehindProcessorGetsItsBand`: player L → input A → output 1 (preset `TOPS`) → compact amp → rubber top: the top is fed, `band().lowCutHz()` 100, `band().output()` 0.
  - `mutedOutputSilencesWithReason`: output 1 muted → the top's `mute` is `PROCESSOR_MUTED`.
  - `outputWithoutItsSourceStaysSilent`: only input A cabled, output 2 (source B) → speaker behind it is not fed.
  - `bothSourceMarksMono`: output with source `BOTH` → `band().mono()` true.
  - `gainAddsToTheSignal`: output gain −6, amp gain −3 → `fed.gainDb()` −9; with limiter on at −10 and gain 0 → −13.
  - `loopThroughProcessorIsSilenced`: output 1 cabled into input B of the same processor → flow `loop()` true, every speaker `Mute.LOOP`.
  - `oneSpeakerThroughTwoOutputsIsFedTwice`: outputs 1 and 2 → two amps → the same linked chain → `FED_TWICE` (as without a processor).
  - `AmpLoadsTest.limiterKeepsThreeTopsUnderBudget`: 3 rubber tops (450 W) on a compact amp at 0 dB behind an output with limiter on at −1 → `LoadState.NORMAL`; limiter off → `CLIPPING`.
  - `WalksAgreeTest`: add a graph with a processor between a mixer master and an amp; both walks reach the same speakers.
- [ ] **Step 2: Run** `./gradlew test --tests '*Processor*' --tests '*AmpLoadsTest' --tests '*WalksAgreeTest'`. Expected: FAIL (compile errors on the new types).
- [ ] **Step 3: Implement** the types and passages above. Let the compiler list every `switch` on `Device` or `SignalPassage` to extend; in `SocketSpots` place the 6 sockets on the back like the amplifier (own `PROCESSOR_X` array, same height and depth).
- [ ] **Step 4: Run** the same command, then `./gradlew test`. Expected: PASS, no other test broken.
- [ ] **Step 5: Commit** `Route the signal through the system processor`.

### Task 4: The band reaches the client

**Files:**
- Modify: `core/cable/signal/SpeakerPlace.java`, `core/acoustics/radiation/SpeakerGroups.java` (the `Group` and its equality at line ~239), `core/audio/stream/GroupMatcher.java`, `network/payload/StreamOutputsPayload.java` (`Output` gains `ProcessorBand band`; codec entry), plus the server code that builds `SpeakerPlace` from `Fed` (find with `grep -rn "new SpeakerPlace("`)
- Test: extend the existing tests of `SpeakerGroups`, `GroupMatcher` and the payload round-trip (`NetworkViewPayloadTest` pattern) with a band

**Interfaces:**
- Consumes: Task 3 `Fed.band()`, `ProcessorBand`.
- Produces: `SpeakerPlace.band()`, `SpeakerGroups.Group.band()` (the anchor's, like `drive()`), `StreamOutputsPayload.Output.band()`; a place whose band is `mono` gets `OutputChannel.BOTH`.

- [ ] **Step 1: Write the failing tests:** two places identical but for their band are not grouped as equal; a `mono` band gives channel `BOTH`; `StreamOutputsPayload` encodes and decodes an output with a band unchanged.
- [ ] **Step 2: Run** those tests. Expected: FAIL.
- [ ] **Step 3: Implement** the field through each record and codec (`ProcessorBand` stream codec next to `HOP_CODEC`).
- [ ] **Step 4: Run** `./gradlew test`. Expected: PASS.
- [ ] **Step 5: Commit** `Send the processor band with each speaker output`.

### Task 5: The client plays the band and the limiter

**Files:**
- Modify: `core/acoustics/DeviceProfile.java` (add `DeviceProfile narrowed(int lowCutHz, int highCutHz)`)
- Modify: `client/.../audio/render/OutputVoice.java` (`configure` uses `equals`; a `PeakLimiter` run after the equalizer, before `SoftClip`), `RenderOutput.java` (`volatile ProcessorBand band`, `volatile double reductionDb` written on the audio thread), `RenderSession.java` (`placeLinked` and the single-speaker path pass `settings.profile(kind).narrowed(...)` and the band)
- Create: `client/.../audio/render/ProcessorLevels.java` (like `AmpLevels`: `float level(DevicePos processor, int output)` and `double reductionDb(DevicePos processor, int output)`, loudest over the outputs whose band matches)
- Test: `src/test/java/com/ravecraft/mod/core/acoustics/DeviceProfileTest.java`

**Interfaces:**
- Consumes: Task 4 `Output.band()`; `PeakLimiter.gains(peaks, count, Limiter, unit, out)` and `reductionDb()`; `Limiter` built as `new Limiter(band.limiting(), band.limitDb(), Limiter.DEFAULT.releaseMs())`; `unit` = amplitude of the output's gain.
- Produces: `ProcessorLevels` for Task 7's screen meters and limiter light.

- [ ] **Step 1: Write the failing tests** in `DeviceProfileTest`:
  - `narrowedKeepsTheTighterCut`: rubber top (low 70, high 0) narrowed by (100, 0) → low 100, high 0; by (50, 5000) → low 70, high 5000.
  - `narrowedByNothingIsEqual`: narrowed by (0, 0) `equals` the original (Review Focus 1).
- [ ] **Step 2: Run** `./gradlew test --tests '*DeviceProfileTest'`. Expected: FAIL.
- [ ] **Step 3: Implement** `narrowed`, then the client changes. Keep the audio thread allocation-free (arrays sized once per voice).
- [ ] **Step 4: Run** `./gradlew build`. Expected: PASS.
- [ ] **Step 5: Commit** `Play the processor band and limiter on each speaker`.

### Task 6: Block, block entity, item and packet

**Files:**
- Create: `block/ProcessorBlock.java` (copy the shape of `AmplifierBlock`: facing, standing rules), `blockentity/ProcessorBlockEntity.java` (holds `ProcessorSettings`, saved with `ProcessorCodecs.SETTINGS`, copied to and from the item component), `world/cable/PlacedProcessor.java` (interface declared by `world`, like `PlacedAmplifier`), `world/ProcessorScreens.java` (like `AmplifierScreens`), `network/ProcessorNetwork.java`, `network/payload/ProcessorSettingsPayload.java` (`BlockPos pos, int output, ProcessorOutput value`)
- Modify: `registry/AmpBlocks.java` (register `SYSTEM_PROCESSOR`), `registry/ModBlockEntities.java`, `registry/ModItems.java` if amp items are listed there, `network/ModPayloads.java`, `world/cable/CableDevices.java` (the processor becomes a `Device.processor`), `world/ClientSide.java`
- Test: `src/gametest/java/com/ravecraft/mod/gametest/ProcessorGameTest.java`, declared in `src/gametest/resources/fabric.mod.json`

**Interfaces:**
- Consumes: Task 2 settings and codecs, Task 3 `Device.processor`.
- Produces: `ProcessorSettingsPayload` (client → server, budget « curseurs » of `PacketLimits`, reach + loaded-chunk check like `AmplifierNetwork`); `ProcessorScreens.open(ServerPlayer, BlockPos)` for Task 7; block id `ravecraft:system_processor`.

- [ ] **Step 1: Write the failing GameTests:**
  - `chainPlaysThroughProcessor`: player → processor (output 1 preset `TOPS`) → compact amp → rubber top, playing → the top is fed with band low cut 100.
  - `settingsSurviveTheItem`: set output 2 muted, break the block, place the item → output 2 still muted.
  - `blockWithoutSettingsLoadsDefaults`: a processor placed from a bare item → `ProcessorSettings.DEFAULT` (Review Focus 4).
  - `outOfReachPacketIsRefused`: a payload from a player 20 blocks away changes nothing.
  - `badOutputIndexIsRefused`: payload with output 7 changes nothing and does not throw (Review Focus 5).
- [ ] **Step 2: Run** `./gradlew runGameTest`. Expected: FAIL.
- [ ] **Step 3: Implement** the block, block entity, item component, registration, `CableDevices` mapping, the packet and its handler.
- [ ] **Step 4: Run** `./gradlew build`. Expected: PASS.
- [ ] **Step 5: Commit** `Add the system processor block`.

### Task 7: Screen, sockets popup and tester

**Files:**
- Create: `client/.../screen/ProcessorScreen.java` (4 columns: source switch, small filter curve with `FrequencyCurve`/`CurvePane`, gain fader, limiter threshold with its light from `ProcessorLevels.reductionDb`, meter from `ProcessorLevels.level`, buttons « Têtes » / « Caissons », mute, common « Prises » button; tooltips on each control like the mixer screen), `core/sockets/ProcessorSockets.java` (report of each output: band text « 100 Hz – 20 kHz », source, load of the amp behind)
- Modify: `core/sockets/SocketReports.java` (use `ProcessorSockets`), `core/cable/network/NetworkPalette.java`, `NetworkSummaryText.java` (processor as a link with its colour), the socket line colour table on the block and in the popup (find with `grep -rn "MATRIX_OUT" src/client`), `RaveCraftClient.java` (screen + `CableRenderer` for the block entity), `CLAUDE.md` (charter row « Violet : sortie de processeur »)
- Test: `src/test/java/com/ravecraft/mod/core/sockets/ProcessorSocketsTest.java`; extend `SocketReportsTest`, `NetworkSnapshotTest`

**Interfaces:**
- Consumes: Task 5 `ProcessorLevels`, Task 6 payload and screen opener, Task 3 `ProcessorBand`.

- [ ] **Step 1: Write the failing tests:** `ProcessorSocketsTest.bandTextShowsTheCuts` (low 100, high off → "100 Hz – 20 kHz"; low off, high 100 → "20 Hz – 100 Hz"), `sourceIsReported`; the snapshot test sees the processor as a link of the system.
- [ ] **Step 2: Run** those tests. Expected: FAIL.
- [ ] **Step 3: Implement** the report, palette and screen. Values on screen are real (meters still when there is no signal).
- [ ] **Step 4: Run** `./gradlew build`. Expected: PASS.
- [ ] **Step 5: Commit** `Add the system processor screen and socket report`.

### Task 8: Model, textures, recipe, translations and docs

**Files:**
- Modify: `tools/textures/<amplifiers family>.py` (processor faces, from the concept picked in Task 1), `datagen/model/AmpModels.java`, `RaveCraftBlockLootProvider`, `RaveCraftBlockTagProvider` (`mineable/pickaxe`), `datagen/TableRecipes.java` (`amplifiers`: `SYSTEM_PROCESSOR`, keys `f` female connector, `D` display screen, `p` chip, `B` circuit board, `I` iron tag; rows `"fDf", "BpB", "fIf"`), `ModCreativeTabs.displayItems`, `assets/ravecraft/lang/en_us.json` and `fr_fr.json` (block name, screen labels and tooltips, presets, mute reason, socket names), `ConventionTagsTest` if the item gets a tag, `docs/SPEC.md` (tranche 3 progress, link to the spec, the `v0.3.0` note moved before tranche 3)

- [ ] **Step 1:** Regenerate textures (`python tools/textures/gen_textures.py`) and look at `art/textures/preview/block_amplifier.png`.
- [ ] **Step 2:** Run `./gradlew build` and `./gradlew codeQuality`. Expected: both green, `SocketsLangTest` and `ConventionTagsTest` pass.
- [ ] **Step 3:** In game (`runClient`), check front, back, side, two blocks side by side, and the inventory icon; ask the user to do the in-game check of the success criteria (sub-only below 100 Hz, limiter holding an overloaded amp under 100 %).
- [ ] **Step 4: Commit** `Draw and document the system processor`.
