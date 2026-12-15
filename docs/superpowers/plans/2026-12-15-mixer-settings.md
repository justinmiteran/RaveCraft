# Mixer Settings Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Give the analog mixer its settings and its screen. Each voie gets gain, low cut, a 3-band EQ, balance, Aux sends (pre or post fader), mute and a fader. The Aux outputs get a level, the Master gets a fader, and there are meters. Settings are saved in the block and in the item, synced to the players, and heard: each player's client renders each stream through the table.

**Architecture:**
- The server walks every *path* a player's signal takes through the mixer tables: player output → voie → table output → … → speaker. It sends those paths with each speaker output, instead of a single channel.
- Each client turns every path into a chain of linear filters and gains, reading the settings of the blocks the path crosses. It then sums a stream's paths into the block its speaker plays ("flux par flux", spec §5.1 amendment).
- Settings live in `core.mixer` (pure records), the DSP in `core.audio.mix`, and the paths in `core.cable`.

**Tech Stack:** Java 25, Fabric 26.3 (Mojang names), JUnit 5, Fabric GameTests, Pillow for the screen mock-ups.

**Spec:** `docs/superpowers/specs/2026-12-14-mixing-console-design.md` (this PR: the `feat/mixer-settings` row of §7; §3.3 last bullet, §3.5, §4.1, §4.2 analog column, §5.2, §6). Branch `feat/mixer-settings`, based on `feat/mixer-block`.

## Global Constraints

- Ranges, verbatim from spec §4.1 analog column: gain −20 to +20 dB; low cut a button at 80 Hz; EQ 3 fixed bands at 80 Hz, 2.5 kHz and 12 kHz, ±15 dB; fader −∞ to +10 dB. One send knob per Aux of the table.
- Order inside a voie (§4.1): gain → low cut → EQ → mute → fader → balance. Pre-fader sends leave after the EQ, before mute and fader. Post-fader sends leave after the balance.
- Aux outputs are mono (§3.1). Each has a level and a pre/post-fader switch (§4.2). The Master has a fader and a meter (§4.2, analog).
- Mono input (§3.5): when only a voie's L socket is cabled, the voie copies L to both sides.
- Settings follow the Master role (§3.3). When a table splits, the piece that keeps the old Master block keeps its Master settings, and the other piece's new Master starts from the defaults.
- Saving (§6): each block keeps the settings of its own voies and Aux; the Master block also keeps the Master. A broken block keeps its settings in the item, like the amp (`AMP_SETTINGS`).
- Network (§5.2): settings changes are rate-limited (the amp's slider budget) and checked for reach. Lists are capped **before** sending (CLAUDE.md: a list codec past its max disconnects the player).
- No reverb and no PFL: they belong to `feat/mixer-effects`. No limiter: that is digital only.
- Visual proposals before drawing (spec §9; user memory): 3 or 4 rendered screen concepts, and the user picks one.
- CLAUDE.md code rules: core is pure Java; every new core class has its JUnit test; methods short; Javadoc; no static mutable state; `./gradlew build` and `./gradlew codeQuality` green at the end of each task.

## Review Focus

1. **A setting moved while music plays:** no click. Gains ramp across one block. Pinned by `HopChainTest.gainRampsAcrossOneBlock`.
2. **A modified client sends out-of-range or foreign values:** they are clamped, or ignored when the block is not a mixer or is out of reach. Pinned by `MixerSettingsTest.clampsEveryField` and `MixerSettingsGameTest.farPlayerCannotSetTheMixer`.
3. **Long chains of tables (Aux → voie → Aux…):** the path count grows fast. Paths are capped per speaker (16) and per packet (512), hops at 4, and nothing disconnects the player. Pinned by `MixPathsTest.pathsAreCappedPerSpeaker` and `StreamOutputsPayloadTest.pathsAreCappedPerPacket`.
4. **The Master role moves or the table splits while settings are set:** the Master settings follow the role, and the cut-off piece's Master starts from the defaults. Pinned by `MixerSettingsGameTest.masterSettingsFollowTheRole` and `splitPieceStartsFromDefaults`.
5. **Old worlds and items:** a mixer saved by `feat/mixer-block` (no settings) loads with `MixerSettings.DEFAULT`. Pinned by `MixerSettingsGameTest.blockWithoutSettingsLoadsDefaults`.

---

### Task 1: Screen proposals

**Files:** `art/proposals/mixer-screen/` (never `git add`-ed).

- [ ] **Step 1:** Write a Pillow mock-up script for each concept and render 3 or 4 concepts of the screen at ×3, for a table of 3 analog blocks (5 voies, 3 Aux, Master).
  - Start from the amp screen (`AmplifierScreen`, `AmpPanel`, `AmpFader` textures) and the vanilla GUI sprites. Measure them and follow their palette.
  - Every concept shows, per voie: gain, low-cut button, 3 EQ knobs, the Aux send knobs, balance, mute, fader and meter. It also shows the Aux section (level and pre/post per Aux), the Master fader and meter, the « Prises » button and horizontal scrolling.
  - Concepts should differ in layout, for example: one strip per voie with sends in a column; sends folded into a "page" switch (Aux 1/2/3) to keep strips short; a vanilla-panel look against a dark console look.
- [ ] **Step 2:** Send the sheet to the user (SendUserFile) and **wait for their pick**. This is a user decision, so ask; do not rule on it. Record the pick in the ledger and add one line to spec §9 ("écran choisi : …").

### Task 2: Settings model (`core.mixer`)

**Files:**
- Create: `src/main/java/com/ravecraft/mod/core/mixer/{Level.java,VoieSettings.java,AuxSettings.java,MasterSettings.java,MixerSettings.java}`
- Test: `src/test/java/com/ravecraft/mod/core/mixer/MixerSettingsTest.java`

**Interfaces — Produces:**
- `final class Level`: `MIN = -60`, `OFF = -61`, `MAX = 10` (dB steps, as `AmpSettings`); `static int clamp(int)`; `static double amplitude(int db)`, which is 0 for `OFF`.
- `record VoieSettings(int gainDb, boolean lowCut, int lowDb, int midDb, int highDb, int balance, List<Integer> sends, boolean mute, int faderDb)`:
  - gain clamps to ±20, the EQ bands to ±15, balance to −10..+10, the fader and each send to `Level`;
  - `sends` is padded or cut to `MAX_SENDS = MixerTables.MAX_BLOCKS * MixerModel.ANALOG.auxes()` (8) and copied;
  - `DEFAULT`: everything 0 or false, sends `Level.OFF`, fader 0;
  - `withX(...)` copy methods for each field the screen sets.
- `record AuxSettings(int levelDb, boolean preFader)`; `DEFAULT = (0, true)`.
- `record MasterSettings(int levelDb)`; `DEFAULT = (0)`.
- `record MixerSettings(List<VoieSettings> voies, List<AuxSettings> auxes, MasterSettings master)`:
  - `DEFAULT` has 2 voies and 1 Aux (analog);
  - `static MixerSettings defaults(MixerModel model)`;
  - `fit(MixerModel)` pads with defaults or cuts to `model.voies()` / `model.auxes()`;
  - `withVoie(int, VoieSettings)`, `withAux(int, AuxSettings)`, `withMaster(MasterSettings)`.

- [ ] **Step 1: Write the failing tests** in `MixerSettingsTest`:
  - `clampsEveryField`: `new VoieSettings(99, false, 40, -40, 16, 50, List.of(99), false, 99)` gives gain 20, low 15, mid −15, high 15, balance 10, `sends.get(0) == Level.MAX`, `sends.size() == 8`, fader `Level.MAX`.
  - `offIsSilent`: `Level.amplitude(Level.OFF) == 0` and `Level.amplitude(0) == 1`.
  - `fitPadsAndCuts`: a settings with 3 voies fits ANALOG with 2; one with 0 Aux gets 1 `AuxSettings.DEFAULT`.
- [ ] **Step 2:** Run `./gradlew test --tests '*MixerSettingsTest'`. Expected: compile failure (classes missing).
- [ ] **Step 3:** Implement the records. Compact constructors clamp and copy the lists.
- [ ] **Step 4:** Run the same command. Expected: PASS.
- [ ] **Step 5:** Commit "Add the mixer settings model".

### Task 3: Hop DSP (`core.audio.mix`)

**Files:**
- Create: `src/main/java/com/ravecraft/mod/core/acoustics/Peak.java` (a peaking biquad, the same shape as `Shelf`: `static Peak of(double sampleRate, double hz, double q)`, `gainDb(double)`, `double next(double)`)
- Create: `src/main/java/com/ravecraft/mod/core/audio/mix/{HopGain.java,HopChain.java}`
- Tests: `PeakTest`, `HopGainTest`, `HopChainTest`

**Interfaces:**
- Consumes: `Hop` (Task 4: `voie()`, `side()`, `monoCopy()`, `out()`, `send()`) and the Task 2 records.
- Produces:
  - `HopGain.of(VoieSettings voie, Hop hop, AuxSettings aux, MasterSettings master) -> double`, the linear amplitude of the hop after its filters. `aux` is ignored for Master hops and `master` for Aux hops.
  - `HopChain(double sampleRate)` with `void process(float[] samples, int count, VoieSettings voie, double gain)`. It runs the low cut (`CutFilter.low` at 80 Hz, only when on), `Shelf.low` at 80 Hz, `Peak` at 2.5 kHz with Q 0.7, and `Shelf.high` at 12 kHz. It then applies `Level.amplitude(voie.gainDb()) * gain`, ramped linearly from the previous call's value across the block.

**Gain law** (balance `b = balance / 10.0`; `balL = b > 0 ? 1 - b : 1`; `balR = b < 0 ? 1 + b : 1`; `A = Level.amplitude`):

| Out | Factor |
|---|---|
| `MASTER_L` / `MASTER_R` (side X) | `mute ? 0 : A(fader) · bal_X · A(master.level)` |
| `AUX`, pre-fader | `A(send) · A(aux.level) · (monoCopy ? 1 : 0.5)` |
| `AUX`, post-fader | `mute ? 0 : A(send) · A(aux.level) · A(fader) · (monoCopy ? (balL + balR) / 2 : bal_side · 0.5)` |

- [ ] **Step 1: Write the failing tests:**
  - `HopGainTest.preFaderAuxIgnoresFader`: the same voie at fader 0 and at fader `Level.OFF` gives the same pre-fader Aux gain, `> 0`. This is the spec §1 success criterion.
  - `postFaderAuxFollowsFader`: fader `OFF` gives 0.
  - `muteKeepsPreFaderAux`: mute true gives Master 0, post-Aux 0, pre-Aux unchanged.
  - `balanceFullLeftSilencesMasterRight`: balance −10 on side R to `MASTER_R` gives 0; side L to `MASTER_L` gives 1.
  - `monoCopyFeedsBothMasters`: a monoCopy hop gives 1 at fader 0 for both `MASTER_L` and `MASTER_R`.
  - `HopChainTest.flatSettingsPassTheSignal`: DEFAULT settings at gain 1 leave a 1 kHz sine within 0.01 dB RMS after the filters settle.
  - `gainRampsAcrossOneBlock`: going from gain 1 to 0 between two calls on a constant 0.5 signal gives a first sample ≈ 0.5, a last sample ≈ 0, and monotonic steps in between.
  - `lowCutRemovesBass`: a 30 Hz sine loses more than 6 dB with `lowCut` on.
  - `PeakTest.boostsItsBand`: +15 dB at 2.5 kHz lifts a 2.5 kHz sine by 15 ± 0.5 dB and a 100 Hz sine by less than 1 dB.
- [ ] **Step 2:** Run `./gradlew test --tests '*HopGainTest' --tests '*HopChainTest' --tests '*PeakTest'`. Expected: compile failure.
- [ ] **Step 3:** Implement `Peak` (RBJ cookbook peaking EQ), `HopGain` and `HopChain`.
- [ ] **Step 4:** Run the same command. Expected: PASS.
- [ ] **Step 5:** Commit "Add the mixer voie processing".

### Task 4: Signal paths through the tables (`core.cable`)

**Files:**
- Create: `src/main/java/com/ravecraft/mod/core/cable/{Hop.java,HopOut.java,MixPath.java,RoutedPath.java,MixPaths.java}`
- Modify: `SignalFlow.java` (the Aux now carries the line signal), `Mute.java` (remove `NO_SEND` and its `Level.SILENT`, with their lang keys), `CableSystems.java` (add `paths`)
- Tests: `MixPathsTest`; update `SignalFlowMixerTest`

**Interfaces — Produces:**
- `enum HopOut { MASTER_L, MASTER_R, AUX }`
- `record Hop(DevicePos voieBlock, int voie, int side, boolean monoCopy, HopOut out, DevicePos outBlock, int outSlot, int send)`:
  - `side`: 0 = L, 1 = R;
  - `outSlot`: the Aux index inside `outBlock` (0 for the Master);
  - `send`: the table-wide Aux index the voie sends to, numbered left to right as in spec §3.2 (−1 for the Master).
- `record MixPath(int output, List<Hop> hops)`, `output` being the player socket. `RoutedPath route(ChannelLayout layout, SpeakerKind kind)` uses `OutputChannel.of`.
- `record RoutedPath(OutputChannel start, List<Hop> hops)`.
- `MixPaths.of(CableStore store, DevicePos player) -> Map<DevicePos, List<MixPath>>`, keyed by speaker.
- `CableSystems.paths(DevicePos player)`.
- Caps: `MixPaths.MAX_PER_SPEAKER = 16`, `MAX_HOPS = 4`.

**The walk** is a depth-first search from each player output socket. Each path keeps its own set of entered sockets and crossed table Masters.
- A speaker socket records the path, then continues out of its other socket.
- An amp input goes out of each `AmpRoutes.of` output.
- An active voie input of a mixer adds one hop per table output it reaches:
  - `MASTER_L` when `side == 0 || monoCopy`, `MASTER_R` when `side == 1 || monoCopy`;
  - `AUX` for each Aux of the table;
  - `monoCopy` is `side == 0` and the voie's R socket has no cable.
- The walk stops at a table already crossed, at `MAX_HOPS` hops, or once a speaker holds `MAX_PER_SPEAKER` paths.
- Reuse `MixerRoutes` for the table's outputs; extend it with the Aux list in table order if it lacks it.

- [ ] **Step 1: Write the failing tests** in `MixPathsTest` (helpers as in `SignalFlowMixerTest`):
  - `directSpeakerHasOneEmptyPath`: player → speaker gives `[MixPath(0, [])]`.
  - `stereoVoieReachesBothMasterSides`: player out 0 → voie L, out 1 → voie R, Master L → speaker A, Master R → speaker B. A gets one path `(0, [hop side 0 MASTER_L])` and B gets `(1, [hop side 1 MASTER_R])`.
  - `monoVoieFeedsBothMasters`: only out 0 → voie L. Speakers on Master L and R each get one path with `monoCopy`.
  - `twoMonoVoiesBothReachMasterLeft`: out 0 → voie 1 L, out 1 → voie 2 L (another block). The speaker on Master L gets 2 paths. This replaces `SignalFlowMixerTest.twoMonoVoiesKeepTheFirstOutput`, whose limit this task lifts. Delete that test.
  - `auxCarriesTheSignal`: the speaker on the Aux gets a path with `out == AUX` and `send == 0`, and `SignalFlow` now feeds it (no longer `NO_SEND`).
  - `chainedTablesStackHops`: table 1's Aux → table 2's voie → Master → speaker gives a path of 2 hops.
  - `pathsAreCappedPerSpeaker`: a speaker reached by more than 16 paths keeps 16.
- [ ] **Step 2:** Run `./gradlew test --tests '*MixPathsTest' --tests '*SignalFlowMixerTest'`. Expected: compile failure.
- [ ] **Step 3:** Implement. In `SignalFlow.cross`, the Aux outputs now leave with the signal's own level.
- [ ] **Step 4:** Run `./gradlew test` (whole JUnit suite). Expected: PASS. Fix every test that expected `NO_SEND`.
- [ ] **Step 5:** Commit "Walk every signal path through the mixer tables".

### Task 5: Settings in the block, the item and the Master role

**Files:**
- Modify: `blockentity/MixerBlockEntity.java` (settings field, save/load, implicit components, update tag, `apply`); `registry/ModDataComponents.java` (`MIXER_SETTINGS`); `world/cable/CableCodecs.java` (`MIXER_SETTINGS` codec and stream codec); `world/cable/MixerRows.java` (the Master settings follow the role); loot (`copyComponents`, as for the amp)
- Test: `src/gametest/java/com/ravecraft/mod/gametest/MixerSettingsGameTest.java`, declared in `src/gametest/resources/fabric.mod.json`

**Interfaces — Produces:**
- `MixerBlockEntity.settings() -> MixerSettings`.
- `MixerBlockEntity.apply(MixerSettings)`: fits it to the model, `setChanged`, `sendBlockUpdated(UPDATE_CLIENTS)`.
- `ModDataComponents.MIXER_SETTINGS`.

**Role moves (`MixerRows.setMaster`):**
- When a block becomes the Master and the table's previous Master block still exists in the same table, it takes that block's `master()`.
- When the previous Master block is no longer part of this table (a split, or it was broken), the new Master gets `MasterSettings.DEFAULT`. A broken Master's settings stay in its item.

- [ ] **Step 1: Write the failing GameTests:**
  - `settingsSurviveSaveAndLoad`: apply settings with fader −5, reload the block entity from its saved tag, read fader −5.
  - `brokenBlockKeepsSettingsInItem`: the dropped item carries `MIXER_SETTINGS`, and placing it restores them.
  - `blockWithoutSettingsLoadsDefaults`: an entity loaded from a tag with no settings gives `MixerSettings.DEFAULT`.
  - `masterSettingsFollowTheRole`: one block with Master level −7; place a block to its right; the new Master reads −7.
  - `splitPieceStartsFromDefaults`: 3 blocks, Master −7; break the middle one. The left piece's new Master reads 0, and the right block keeps −7.
- [ ] **Step 2:** Run `./gradlew runGameTest </dev/null`. Expected: the new tests fail.
- [ ] **Step 3:** Implement.
- [ ] **Step 4:** Run the same command. Expected: all GameTests pass.
- [ ] **Step 5:** Commit "Save the mixer settings in the block and the item".

### Task 6: Network — settings in, paths out

**Files:**
- Create: `network/payload/MixerSettingsPayload.java` (C→S `(BlockPos pos, MixerSettings settings)`); `network/MixerNetwork.java` (reach check `REACH_BUFFER = 1.0` and `SpeakerNetwork.allowVolume`, as in `AmplifierNetwork`)
- Modify:
  - `ModPayloads` (register);
  - `world/cable/SocketSpeaker.java` (+ `List<MixPath> paths`) and `CableNetwork.loadedSpeakers` (fill it from `graph.systems().paths(player)`);
  - `world/audio/SpeakerOutput.java` and `StreamOutputsNotice.Output` (+ `List<RoutedPath> paths`), `PlayerOutputs` (route each path with the layout and kind);
  - `StreamOutputsPayload` (codecs for `Hop` and `RoutedPath`; caps);
  - `SpeakerPlace` and `SpeakerGroups` (speakers group only when their paths are equal).
- Tests: `src/test/.../network/payload/StreamOutputsPayloadTest.java` (or the existing payload test class); GameTest `MixerSettingsGameTest.farPlayerCannotSetTheMixer`, `settingsPacketIsClamped`

**Interfaces — Produces:**
- `StreamOutputsPayload.MAX_PATHS = 512` in total per packet; `MAX_HOPS = 4` per path. The constructor drops the paths past the total (outputs keep their order) before encoding.

- [ ] **Step 1: Write the failing tests:**
  - `pathsAreCappedPerPacket`: 40 outputs × 16 paths encode and decode with 512 paths in total, with no exception.
  - `pathsRoundTrip`: a path with 2 hops decodes equal.
  - `farPlayerCannotSetTheMixer`: a mock player 10 blocks away sends fader −20, and the block keeps 0.
  - `settingsPacketIsClamped`: a near player sends gain 99, and the block reads 20.
- [ ] **Step 2:** Run `./gradlew test runGameTest </dev/null`. Expected: the new tests fail.
- [ ] **Step 3:** Implement. Paths depend only on cables, so the existing invalidation of `PlayerOutputs` is enough.
- [ ] **Step 4:** Run the same command. Expected: PASS.
- [ ] **Step 5:** Commit "Send the mixer settings and the signal paths".

### Task 7: Client rendering through the paths and meters

**Files:**
- Modify: `client/audio/render/RenderOutput.java` (+ `volatile List<RoutedPath> paths`, and one `PathRender` per path on the audio thread); `SessionMixer.blockFor`; `ClientStreamOutputs` (store the paths; rebuild the chains when they change)
- Create:
  - `client/audio/render/PathRender.java` (the `HopChain`s of one path, the volatile settings of each hop, and its meter taps);
  - `client/audio/render/MixerMeters.java` (taps keyed by `(BlockPos, slot)`, slot = voie index, or `MASTER_L` / `MASTER_R`; each tap is a `volatile float peak` the audio thread raises and the screen reads and decays).

**Behaviour:**
- An output with only empty paths plays exactly as today (`bus.take(channel)`).
- Otherwise, for each path: `bus.take(path.start)` into a scratch array; then for each hop, `HopChain.process` with the hop's voie settings and `HopGain.of(...)`; then add the result into the output's block.
- Settings reach the audio thread once per client tick: `RenderSession`'s tick reads each hop's `MixerBlockEntity` from the client level (direct lookups by position, no scan) and publishes the immutable `MixerSettings` to the `PathRender`.
- Meters: a voie tap takes the post-fader peak of its hop. A Master tap adds the peaks of the paths ending on it. Write the comment `// shortcut: sums each stream's peak, exact once streams share a bus in feat/digital-console`.

- [ ] **Step 1:** No core logic is left to test here: `HopGain` and `HopChain` are covered by Task 3. Write `PathRender` and the `SessionMixer` change.
- [ ] **Step 2:** Run `./gradlew build codeQuality </dev/null`. Expected: BUILD SUCCESSFUL. Existing render tests and GameTests are unchanged (a player without a table sounds as before).
- [ ] **Step 3:** Commit "Render each stream through the mixer settings".

### Task 8: The mixer screen

**Files:**
- Create: `client/screen/MixerScreen.java` and its widgets in `client/screen/widget/` (a knob, a toggle, a meter; reuse `AmpFader` if the chosen concept allows), following the concept picked in Task 1.
- Modify:
  - `block/MixerBlock.java`: an empty hand outside a socket opens the screen, as on `AmplifierBlock`;
  - `world/ClientSide`, `LocalClientSide`: `mixerScreens()`;
  - `SocketsPopup`: replace `boolean amp` with a `Rear` enum `{PLAYER, AMP, MIXER}` and draw the mixer's rear (steel voie plates, copper Aux/Master) from `SocketSpots`;
  - lang `en_us.json`, `fr_fr.json`.

**Behaviour:**
- The screen shows every block of the table, left to right. The client finds the blocks from the clicked block's neighbours, at most 8, once on open and again when a neighbour changes. It scrolls horizontally.
- Each control edits the block it belongs to and sends that block's whole `MixerSettings` through `MixerSettingsPayload`, throttled as `AmpFader` sends.
- The meters read `MixerMeters`.

- [ ] **Step 1: Write the failing test.** Add `SocketsLangTest` / `ScreenLangTest` entries for each new key (`screen.ravecraft.mixer.*`), then run `./gradlew test`. Expected: FAIL on the missing keys.
- [ ] **Step 2:** Implement the screen and add the translations.
- [ ] **Step 3:** Run `./gradlew build codeQuality </dev/null`. Expected: BUILD SUCCESSFUL.
- [ ] **Step 4:** Commit "Add the mixer screen".
- [ ] **Step 5:** In-game check by the user:
  - two players on two voies are both heard, each at its fader;
  - a pre-fader Aux to another amp keeps sending when the fader goes down;
  - the meters move with the music;
  - EQ and low cut are audible;
  - settings survive breaking and placing the block.

### Task 9: SPEC and wrap-up

- [ ] Add the `feat/mixer-settings` line under step 2d in `docs/SPEC.md`. Run `./gradlew build codeQuality </dev/null` (expected: BUILD SUCCESSFUL). Commit "Note the mixer settings in the SPEC".
