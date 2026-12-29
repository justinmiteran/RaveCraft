# Line Splitter and Festival Amp Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Add the passive line splitter (1 input copied to 4 outputs) and the 4-channel festival amplifier, the second PR of tranche 3 « Grands systèmes ».

**Architecture:** The amplifier core goes from "two channels" to "the model's channels": `AmpModel` gains a channel count, `AmpSettings` and `AmpTrips` hold per-pair modes and per-channel values, and every loop over channels reads the model. The compact and touring amps keep their exact behaviour and save format. The splitter is a new `Device` that the signal walk crosses without changing the signal.

**Tech Stack:** Java 25, Fabric 26.3 (Mojang names), JUnit 5, Fabric GameTests, Pillow texture generator, Blockbench MCP.

**Spec:** `docs/superpowers/specs/2026-12-22-big-systems-design.md` (§4 splitter, §5 festival amp, §7 figures, §8 recipes, §9 edge cases, §10 PR 2).

**Branch:** `feat/festival-amp`, stacked on `feat/system-processor` (PR #71), worktree `C:/Users/justi/Desktop/Projets/RaveCraft-festival`.

## Global Constraints

- Follow CLAUDE.md: Mojang names, core in pure Java with a JUnit test per new class, no static mutable state, Javadoc with `@param`/`@return` on public methods, cognitive complexity ≤ 15, ≤ 6 parameters, ≤ 400 lines per file, ≤ 25 methods per class, ArchUnit `LAYERS` unchanged.
- `./gradlew build` and `./gradlew codeQuality` green before each commit is called done.
- Splitter: passive, no screen, no setting; 1 input, 4 outputs that copy the received signal with its channel (left, right or mono). A stereo pair needs two splitters. It changes neither the sound nor the load.
- Splitter sockets: input with no line; outputs with a **white** line, new « recopie » colour added to the CLAUDE.md socket charter, on the block and in the « Prises » popup.
- Existing system limits (speaker count, bounded path search) apply to splitters: no endless system.
- Festival amp: `AmpModel.FESTIVAL`, 4 channels at 2 500 W; pairs A-B and C-D, each with its own mode (stereo, parallel, bridge); bridge gives 5 000 W on the pair's first output. 4 inputs, 4 outputs, a gain and a protection light per channel, one power switch.
- Compact and touring amps keep their exact behaviour and their exact save format (old worlds and items load unchanged).
- Festival screen: the touring amp's screen with 4 faders and one mode selector per pair. No delay, no routing matrix.
- Recipes: splitter tier 3; festival amp tier 4 with a new tier-4 component, the **power stage** (`ravecraft:power_stage`, « Étage de puissance »). Common `c:` tags checked at the source, lang en_us + fr_fr, creative tab.
- Amplifier watts per channel are set in `config/ravecraft/server.json5` (spec §7: « Réglables dans le fichier des profils »), for all three models; defaults compact 400, touring 1 000, festival 2 500; bridge stays twice the channel; the client shows the server's values.
- Commits in English, imperative, no Claude attribution line. Never push without the user's approval.

## Review Focus

1. An old world or item with a compact or touring amp (fields `mode`, `gain_a`, `gain_b`, trips `a`, `b`) loads with the same settings and trips — test in Task 2 (codec round-trip of the old shape).
2. Festival amp with A-B in stereo and C-D bridged: input C feeds output C at 5 000 W, output D and input D are dead, A and B are untouched — test in Task 2.
3. A forged settings packet with too many or too few modes or gains: the record pads or truncates, the server never crashes — test in Task 4.
4. A splitter whose output is cabled back into its own input, or a chain of splitters: the walk ends, the loop shows « boucle », the speaker limit still holds — test in Task 5.
5. A left signal into a splitter stays left on all 4 outputs; a mono player stays mono — test in Task 5.

---

### Task 1: Visual concepts (art/proposals only, runs alongside Task 2)

**Files:** Create under `art/proposals/festival/` only (never committed).

- [ ] **Step 1:** Render 3–4 concepts each, from vanilla references and the existing amp family (`art/proposals/processor/amp_style/` as the style source): the **line splitter** block (small passive box, 1 input + 4 outputs with the white line on the back), the **festival amp** block (4 channels, 4 protection lights, 4 meters, same family as compact/touring), the **power stage** item icon (no black outline).
- [ ] **Step 2:** Render 2–3 mockups of the festival screen (touring screen with 4 faders, mode selector per pair).
- [ ] **Step 3:** Contact sheets per family; the controller shows them to the user. The user's picks gate Tasks 6–8 only.

### Task 2: Amplifier core for N channels, festival model

**Files:**
- Modify: `core/amp/AmpModel.java`, `AmpSettings.java`, `AmpTrips.java`, `AmpLight.java`; `core/cable/device/SocketPlan.java`, `Device.java` (`Amplifier.plan()`); `core/cable/signal/AmpRoutes.java`, `AmpLoads.java`; `component/AmpCodecs.java`
- Test: `AmpSettingsTest`, `AmpLoadsTest`, `AmpRoutesTest`, new `AmpModelTest`, `AmpCodecsTest` (or the existing codec test class)

**Interfaces — Produces:**
- `AmpModel.FESTIVAL("festival_amplifier", 2500, 4)`; `int channels()`, `int pairs()` (= channels / 2); COMPACT and TOURING keep 2.
- `AmpSettings(boolean on, List<AmpMode> modes, List<Integer> gains)`: constants `MAX_CHANNELS = 4`, `MAX_PAIRS = 2`; the constructor copies, pads with `AmpMode.STEREO` / `MAX_GAIN` and truncates to exactly `MAX_PAIRS` modes and `MAX_CHANNELS` gains, and clamps gains. Accessors `AmpMode mode(int pair)`, `int gain(int channel)`; withers `withOn(boolean)`, `withMode(int pair, AmpMode)`, `withGain(int channel, int)`. A 2-channel amp only reads pair 0 and channels 0–1. `gainA()/gainB()/mode()` and `withGainA/B` are removed; update their callers.
- `AmpTrips(List<Boolean> channels)` padded/truncated to `MAX_CHANNELS`; `boolean channel(int)`, `AmpTrips with(int)`, `NONE`.
- `SocketPlan.amplifier(int channels)`: inputs `AMP_IN` 0..n-1, then outputs `AMP_OUT` 0..n-1; `SocketPlan.AMPLIFIER == amplifier(2)` (socket numbers of 2-channel amps unchanged). `Device.Amplifier.plan()` returns `amplifier(model.channels())`.
- Routing per pair: input `i` belongs to pair `i / 2`; the pair's mode maps it as today (stereo → same channel, parallel → both channels of the pair from the pair's first input, bridged → the pair's first channel only, at `bridgedWatts()`).
- Codecs: `SETTINGS_FIELDS` keeps `on`, `mode`, `gain_a`, `gain_b` and adds optional `mode_cd`, `gain_c`, `gain_d` (defaults STEREO / MAX_GAIN); `TRIPS` keeps `a`, `b` and adds optional `c`, `d`. `SETTINGS_STREAM` sends `on`, the 2 modes and the 4 gains as fixed fields (no list codec).

- [ ] **Step 1: Write the failing tests**
  - `AmpModelTest.festivalHasFourChannelsOf2500W`: `FESTIVAL.channels() == 4`, `watts() == 2500`, `bridgedWatts() == 5000`, `pairs() == 2`; `COMPACT.channels() == 2`.
  - `AmpSettingsTest.padsAndTruncates`: `new AmpSettings(true, List.of(), List.of(-5))` → `mode(1) == STEREO`, `gain(0) == -5`, `gain(3) == MAX_GAIN`; 6 gains in → 4 kept.
  - `AmpRoutesTest.festivalPairsAreIndependent`: festival, A-B stereo, C-D bridged → input 0 → output 0; input 2 → output 2 only; input 3 → nothing.
  - `AmpLoadsTest.bridgedFestivalPairGives5000W`: speaker on output 2 of a festival with C-D bridged → `availableWatts == 5000`, output 3 load `ChannelLoad.NONE`, outputs 0 and 1 at 2500.
  - `AmpLoadsTest.compactAndTouringUnchanged`: the existing 2-channel expectations still pass unmodified (only renamed accessors).
  - Codec test `oldAmpShapeLoadsUnchanged`: decode `{on:true, mode:"bridged", gain_a:-3, gain_b:-7}` and trips `{a:true}` → `mode(0) == BRIDGED`, `gain(0) == -3`, `gain(1) == -7`, `mode(1) == STEREO`, trips channel 0 only; encoding a 2-channel default amp still writes `gain_a`/`gain_b`.
- [ ] **Step 2:** `./gradlew test` → new tests fail to compile or fail.
- [ ] **Step 3:** Implement the interfaces above; replace both `CHANNELS = 2` loops in `AmpLoads` with `amp.model().channels()`.
- [ ] **Step 4:** `./gradlew test` → green; `./gradlew codeQuality` → green.
- [ ] **Step 5: Commit** `Count amplifier channels from the model`.

### Task 3: Amplifier watts in server.json5

**Files:**
- Create: `core/amp/AmpPowers.java`
- Modify: `core/acoustics/settings/AcousticSettings.java` (new component `AmpPowers amps`, `DEFAULT` uses `AmpPowers.DEFAULT`, clamped like the other fields), `config/AcousticSettingsJson.java`, `config/AcousticSettingsWriter.java`, `network/payload/AcousticSettingsPayload.java`, `core/cable/signal/AmpLoads.java`, `world/cable/AmpPower.java`, `client/SpeakerTooltip.java`, `core/amp/AmpModel.java` (keeps its watts only as the defaults)
- Test: new `AmpPowersTest`, `AcousticSettingsJsonTest`, the payload round-trip test, `AmpLoadsTest`

**Interfaces:**
- Consumes: Task 2's `AmpModel.FESTIVAL`.
- Produces: `record AmpPowers(Map<AmpModel, Double> channelWatts)` with `DEFAULT` (from `AmpModel.watts()`), `double watts(AmpModel)`, `double bridgedWatts(AmpModel)` (= 2 × watts); a missing model reads its default; values clamped to the speakers' `POWER_WATTS` bound (0.1 to 100 000). `AmpLoads.of(flow, devices, speakerWatts, AmpPowers amps)`. Config: an `"amplifiers"` object with keys `compactWatts`, `touringWatts`, `festivalWatts`, each with a comment line in the written file (« Power of one channel, in watts; bridged gives twice. Bounds: 0.1 to 100000. »). Payload: the three values as doubles, in `AmpModel` order, sent with the other settings on join.

- [ ] **Step 1: Write the failing tests**
  - `AmpPowersTest.defaultsAreTheModelWatts`: `DEFAULT.watts(COMPACT) == 400`, `watts(FESTIVAL) == 2500`, `bridgedWatts(TOURING) == 2000`.
  - `AmpPowersTest.clampsAndFillsMissing`: `new AmpPowers(Map.of(COMPACT, -5.0)).watts(COMPACT) == 0.1`, `.watts(TOURING) == 1000`.
  - `AcousticSettingsJsonTest.readsAmplifierWatts`: `"amplifiers": {"compactWatts": 800}` → `amps().watts(COMPACT) == 800`, touring stays 1 000; a file without the section reads the defaults.
  - Payload round-trip keeps `amps()`.
  - `AmpLoadsTest.usesConfiguredAmpWatts`: compact at 800 W per channel → `availableWatts == 800`, bridged 1 600.
- [ ] **Step 2:** `./gradlew test` → fail.
- [ ] **Step 3:** Implement; the tooltip reads the client's received settings (`AcousticSettingsClient`), falling back to `AmpPowers.DEFAULT` before the join packet.
- [ ] **Step 4:** `./gradlew build`, `codeQuality` → green.
- [ ] **Step 5: Commit** `Set amplifier watts in the server profiles`.

### Task 4: N-channel amp in the world, network, sockets popup and screen widgets

**Files:**
- Modify: `world/cable/AmpPower.java` (`CHANNELS = 2`), `world/cable/AmpTripService.java`, `world/cable/PlacedAmplifier.java`, `blockentity/AmplifierBlockEntity.java`, `network/AmplifierNetwork.java`, `network/payload/AmplifierSettingsPayload.java`, `core/sockets/AmpSockets.java`, `core/sockets/RearPlan.java` (amp plan for 4 channels), `client/screen/AmplifierScreen.java`, `client/screen/SocketColumn.java`, `client/screen/widget/AmpPanel.java`, `AmpFader.java`
- Test: `AmpSocketsTest`/`RearPlanTest` (JUnit), `AmplifierGameTest` (or the existing amp GameTest class)

**Interfaces:**
- Consumes: Task 2's `AmpSettings`, `AmpTrips`, `AmpModel.channels()/pairs()`, `SocketPlan.amplifier(n)`.
- Produces: `AmplifierScreen` lays out `model.channels()` faders and `model.pairs()` mode selectors (touring layout for 2 channels unchanged); `RearPlan.amplifier(AmpModel)` places inputs then outputs as on the block, like the existing 2-channel plan; the settings payload carries the whole `AmpSettings` through `SETTINGS_STREAM`.

- [ ] **Step 1: Write the failing tests**
  - `RearPlanTest.festivalShowsFourInputsAndFourOutputs`: 8 groups, outputs with the copper line, inputs A–D with dots orange/blue per pair (A, C orange; B, D blue).
  - GameTest `festivalAmpChainsFourChannels`: player → festival input A → output A → speaker: speaker sounds, load on channel A only.
  - GameTest `forgedSettingsAreBounded`: a settings payload whose gains are out of range and whose pair-1 mode is set on a compact amp → stored gains clamped, the compact amp ignores pair 1, no exception.
  - GameTest `oldCompactAmpKeepsItsSettings`: a compact amp item with the old component shape keeps mode and gains once placed.
- [ ] **Step 2:** Run them → fail.
- [ ] **Step 3:** Replace every two-channel assumption in the files above with the model's channels; the screen keeps the touring screen's widgets (`AmpFader`, `AmpPanel`, mode switch) and its pacing (`SendPacer`, flushed in `removed()`).
- [ ] **Step 4:** `./gradlew build` and `./gradlew codeQuality` → green.
- [ ] **Step 5: Commit** `Run amplifiers on as many channels as their model`.

### Task 5: Line splitter in the core and the tester

**Files:**
- Modify: `core/cable/device/Port.java` (`SPLITTER_IN(Direction.IN)`, `SPLITTER_OUT(Direction.OUT)`), `Device.java` (`record Splitter(Facing4 facing)`, always powered, no kind), `SocketPlan.java` (`SPLITTER`: input 0 mono, outputs 0–3 mono), `core/cable/signal/SignalFlow.java`, `MixPaths.java`, `SignalPassage.java` if it lists device kinds, `core/cable/network/NetworkPalette.java` (a free colour, not violet), `NetworkSummaryText.java`, `core/sockets/RearPlan.java` (`splitter()`), new `core/sockets/SplitterSockets.java` if the report needs it, `world/cable/CableGraphCodec.java` (splitter kind)
- Test: new `SignalFlowSplitterTest`, `WalksAgreeTest`, `RearPlanTest`, `CableCodecsTest`

**Interfaces — Produces:** `Device.Splitter(Facing4 facing)`; `SocketPlan.SPLITTER`; the walk enters the input and leaves by the 4 outputs with the same `Signal` (gain, channel, band, crossed set unchanged); a splitter adds no table hop.

- [ ] **Step 1: Write the failing tests**
  - `SignalFlowSplitterTest.copiesTheSignalToFourOutputs`: player L → splitter → 4 active speakers → 4 fed, same gain as without splitter.
  - `keepsTheChannel`: player output L into the splitter → every speaker fed with channel LEFT; mono player → BOTH.
  - `splitterLoopIsALoop`: output 1 cabled into the splitter's input → every speaker `Mute.LOOP`, the walk ends.
  - `splittersRespectTheSpeakerLimit`: a tree of splitters past the cable system's speaker limit behaves as the limit says today (same result as the same speakers without splitters).
  - `WalksAgreeTest`: add a case through a splitter.
  - `RearPlanTest.splitterOutputsHaveTheWhiteLine`: 1 input group without line, 4 output groups with the « recopie » line.
  - `CableCodecsTest.aSplitterSurvivesARoundTrip`.
- [ ] **Step 2:** Run → fail. **Step 3:** Implement. **Step 4:** `./gradlew build`, `codeQuality` → green.
- [ ] **Step 5: Commit** `Copy a line signal through a splitter`.

### Task 6: Splitter block

**Files:** new `block/SplitterBlock.java`, a minimal block entity only if cables need one (the cable renderer is registered per block-entity type — follow `ProcessorBlock`/`ProcessorBlockEntity` without settings or screen), `world/cable/PlacedSplitter.java` if `world` needs the interface, `registry/AmpBlocks.java` (`LINE_SPLITTER`, id `line_splitter`), `RaveCraftClient` (`CableRenderer`), loot, `SocketSpots` (positions from the user's picked model), temporary model with a `shortcut:` comment until Task 8.
- Test: GameTest `splitterFeedsFourSpeakers`, `brokenSplitterLeavesLooseEnds`.

- [ ] Steps: failing GameTests → implement → `./gradlew build`, `codeQuality` green → **Commit** `Add the line splitter block`.

### Task 7: Festival amp block and screen

**Files:** `registry/AmpBlocks.java` (`FESTIVAL`, id `festival_amplifier`), `block/AmplifierBlock.java`/`AmpRear.java`/`AmpLed.java` for 4 LEDs, `SocketSpots` (positions from the user's pick), `RaveCraftClient` (`CableRenderer`), loot (keeps settings), the screen from Task 4 laid out from the user's picked mockup, lang keys for the pair selectors.
- Test: GameTest `festivalAmpKeepsSettingsInItsItem`, `festivalBridgedPairTripsAlone` (overload C-D bridged past `TRIP_RATIO` → only channel C trips; A, B keep playing).

- [ ] Steps: failing GameTests → implement → `./gradlew build`, `codeQuality` green → **Commit** `Add the festival amplifier block`.

### Task 8: Models, textures, power stage, recipes, docs

**Files:** `tools/textures/amplifiers.py` (splitter, festival amp, from the user's picks), the parts family for the power stage icon, `datagen/model/AmpModels.java`, `registry/ModItems.java` (`POWER_STAGE`), `datagen/TableRecipes.java`, `RaveCraftBlockTagProvider` (`mineable/pickaxe`), `ModCreativeTabs.displayItems`, lang en_us/fr_fr, `ConventionTagsTest`, `CLAUDE.md` charter (new row « Blanc : recopie (répartiteur) » in the « Couleur du trait » line), `docs/SPEC.md` (tranche 3 progress).

Recipes (keys: `f` female connector, `B` circuit board, `I` `iron()` = `c:ingots/iron`, `W` copper wire, `A` amplifier board, `p` chip, `G` `ConventionalItemTags.GOLD_INGOTS`, `P` power stage, `t` touring amp, `D` display screen):
- Line splitter: `"fff"`, `"fBf"`, `"III"`.
- Power stage: `"WAW"`, `"pGp"`, `"WAW"`.
- Festival amp: `"IPI"`, `"PtP"`, `"fDf"`.

- [ ] **Step 1:** Regenerate textures; look at `art/textures/preview/block_amplifier.png` and the parts preview.
- [ ] **Step 2:** `./gradlew build`, `codeQuality` → green (`SocketsLangTest`, `ConventionTagsTest`, `SocketSpotsTest` pass).
- [ ] **Step 3:** Render front, back, side, two blocks side by side and the inventory icons; the user does the in-game check (4 channels, bridge 5 000 W, splitter copies L/R).
- [ ] **Step 4: Commit** `Draw and document the splitter and festival amplifier`.
