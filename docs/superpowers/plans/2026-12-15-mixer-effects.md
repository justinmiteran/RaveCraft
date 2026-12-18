# Mixer fixes, reverb and PFL Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Fix the eight minors deferred from `feat/mixer-settings`, then give the analog table its built-in reverb and the PFL in the headphones.

**Architecture:** Part A lands on `feat/mixer-settings` (PR #45), Part B on `feat/mixer-effects`, branched from it. Part A is finished first, then `feat/mixer-effects` is cut from it. The reverb is a linear Freeverb-style DSP in `core`. Each path ending on the Master runs its own reverb, side-tuned, so the table still renders stream by stream (spec §5.1 amendment). The PFL is a client-only selection. A per-session headphone feed rebuilds the pre-fader signal of the selected voies and plays it on one listener-relative stereo OpenAL source, joined in step with the room's sources.

**Tech Stack:** Java 25, Fabric 26.3 (Mojang names), OpenAL through LWJGL, JUnit 5, Fabric GameTests.

**Spec:** [docs/superpowers/specs/2026-12-14-mixing-console-design.md](../specs/2026-12-14-mixing-console-design.md) (§4.1, §4.2, §4.3, §7, §9)

## Global Constraints

- Worktree `C:/Users/justi/Desktop/Projets/RaveCraft-mixer`. Prefix every Gradle call with `export JAVA_HOME="/c/Program Files/Eclipse Adoptium/jdk-25.0.5.8-hotspot"` and run it with `</dev/null`.
- No task is done without `./gradlew build` and `./gradlew codeQuality` green at the end of each part.
- Code, comments and commits in English, imperative mood. No Claude attribution line.
- Code rules:
  - Javadoc on every class, public or protected method, and every method over 10 lines.
  - Cognitive complexity ≤ 15, cyclomatic ≤ 10, boolean expression ≤ 3 operators, ≤ 6 parameters.
  - Files ≤ 400 lines, ≤ 25 methods, coupling ≤ 20.
  - No `Optional` in fields or parameters, no magic numbers in `core`, no static mutable state.
- Audio thread: no allocation per block. Use indexed loops over immutable random-access lists and preallocated arrays.
- `DbStep`: MIN −60, OFF −61, MAX +10.
- Every new control has a tooltip, translated in `en_us.json` and `fr_fr.json`, with the name and value, then what it does (spec §9).
- Never `git add` `.superpowers/` or `art/proposals/`. No push without the user's approval for that push.

## Rulings taken while writing this plan

- **One reverb per analog table, on the Master block, and one Rev send per voie.**
  - Spec §3.1 says "1 effect per block", but the chosen screen (§9) has one reverb section on the Master strip and one Rev send per voie.
  - Several reverbs would need a choice per voie, which the analog strip does not have.
  - The settings live in `MasterSettings`, so they follow the Master role like the fader.
  - Task B7 amends §3.1 to "1 per table".
- **The reverb return enters the Master only, not the Aux, on the analog table.**
  - §4.2 says "and in the Aux according to their setting", but an analog Aux has no FX-return setting.
  - Return-to-Aux comes with the digital console.
  - Task B7 notes it in §4.2.
- **Rev send: post-fader, after mute, before balance.** This is a classic analog FX send. Each side of a stereo voie feeds its own side's reverb, because paths are per side. A hard-panned voie still reverberates on both sides.
- **The PFL plays only while one of the session's outputs sounds.** It joins the room's sources to stay in step. With no speaker heard, it is silent. Mark it `shortcut:` in `HeadphoneFeed`.
- **"Fix everything" covers the 8 mixer minors** listed in the PR #45 report. Older minors from other features are out of scope.

## Review Focus

1. Every way the screen closes (Esc, the block broken, leaving the world) must cut the PFL. `MixerScreen.removed()` clears the selection. Task B6 checks the leaving-the-world path with `ClientEvents` disconnect.
2. A world saved by `feat/mixer-settings`, without the new fields, must load with Rev sends off, reverb ROOM, return 0 dB. Task B1 pins this with `MixerCodecsTest.oldSaveReadsWithReverbDefaults`.
3. With every Rev send off, the Master must sound exactly as before. Task B3 pins this with `HopGainTest.reverbIsSilentWithSendOff` and `MixerReverbTest.silenceInSilenceOut`.
4. A voie with only its left socket plugged (mono copy) must PFL into both ears. Task B4 pins this with `PflEntriesTest.monoCopyGoesToBothEars`.
5. A path rebuilt while playing (a cable added next to a playing one) must not click on the paths kept. Task A4 pins this with `GainRampTest.newRampStartsSilent`; keeping unchanged renders is checked in game.

---

## Part A — fixes on `feat/mixer-settings`

Part A runs on `feat/mixer-settings`, where this plan is committed.

### Task A1: Cap the lists of an op-made item

**Files:**
- Modify: `src/main/java/com/ravecraft/mod/core/mixer/MixerSettings.java`
- Test: `src/test/java/com/ravecraft/mod/core/mixer/MixerSettingsTest.java`, `src/test/java/com/ravecraft/mod/world/cable/MixerCodecsTest.java`

**Interfaces:**
- Produces: `MixerSettings.MAX_ENTRIES = MixerTables.MAX_BLOCKS`. The compact constructor keeps at most this many voies and Aux.

- [ ] **Step 1: Write the failing tests**
  - `MixerSettingsTest.settingsKeepAtMostEightVoiesAndAux`: build settings with 12 voies and 12 Aux, then assert `voies().size() == 8` and `auxes().size() == 8`.
  - `MixerCodecsTest.anOversizedItemStillEncodes`: encode the same settings with `MixerCodecs.SETTINGS_STREAM` into an `Unpooled.buffer()` without an exception, then decode 8 voies.
- [ ] **Step 2: Run them.** `./gradlew test --tests '*MixerSettingsTest' --tests '*MixerCodecsTest'`. Expected: FAIL. The first gets 12, the second throws `EncoderException`.
- [ ] **Step 3: Implement.** In the compact constructor, `voies = List.copyOf(voies.subList(0, Math.min(voies.size(), MAX_ENTRIES)))`, and the same for `auxes`.
- [ ] **Step 4: Run them.** Expected: PASS.
- [ ] **Step 5: Commit.** `Cap a mixer's settings lists so an oversized item cannot disconnect players`

### Task A2: Meter peaks safe across threads, taps that die with their paths

**Files:**
- Create: `src/main/java/com/ravecraft/mod/core/mixer/PeakHold.java`, test `src/test/java/com/ravecraft/mod/core/mixer/PeakHoldTest.java`
- Modify: `src/client/java/com/ravecraft/mod/client/audio/render/MixerMeters.java`, `client/screen/MixerScreen.java` (and `VoieStrip`/`BusStrip` where they read taps)

**Interfaces:**
- Produces:
  - `PeakHold`: `float peak()`, `void raise(float)`, `void fall(float decay)`, `void add(float)`, `void commit()`.
  - The peak lives in an `AtomicInteger` of float bits. `raise` and `fall` use `accumulateAndGet` with non-capturing lambdas, so the audio thread does not allocate.
  - `pending` stays a plain field, audio thread only.
  - `MixerMeters.Tap` is replaced by `PeakHold`.
  - `MixerMeters.tap(pos, slot)` (paths, creates) keeps its signature and returns `PeakHold`.
  - New `float MixerMeters.peak(BlockPos pos, int slot)` (screen, never creates, 0 when absent).
  - New `void MixerMeters.fall(float decay)` lets every live tap fall once.
  - Taps are held through `WeakReference`. A tap no path holds any more is collected, and `tap()` purges cleared entries.

- [ ] **Step 1: Write the failing tests** in `PeakHoldTest`:
  - `raiseKeepsTheLoudest`: raise 0.5, then 0.3, gives 0.5.
  - `fallScalesThePeak`: 0.5, then fall 0.5, gives 0.25.
  - `commitRaisesToTheSumOfTheBlock`: add 0.2 and 0.3, commit, gives 0.5; a second commit with nothing added keeps 0.5.
- [ ] **Step 2: Run.** `./gradlew test --tests '*PeakHoldTest'`. Expected: FAIL, the class is missing.
- [ ] **Step 3: Implement `PeakHold`, then switch `MixerMeters` and the screen.**
  - `MixerScreen.tick` calls `meters.fall(DECAY)` once instead of one fall per slot.
  - The strips read `view.meters().peak(pos, slot)`.
  - No screen code calls `tap()` any more.
- [ ] **Step 4: Run** the test, then `./gradlew build`. Expected: PASS.
- [ ] **Step 5: Commit.** `Keep mixer meter peaks thread-safe and drop taps no path uses`

### Task A3: Split a voie's processing, so the low cut and EQ do not click and the meter is post-fader

**Files:**
- Modify: `src/main/java/com/ravecraft/mod/core/audio/mix/HopChain.java`, `HopGain.java`
- Create: `src/main/java/com/ravecraft/mod/core/audio/mix/GainRamp.java`, test `src/test/java/com/ravecraft/mod/core/audio/mix/GainRampTest.java`
- Modify: `src/client/java/com/ravecraft/mod/client/audio/render/PathRender.java`
- Test: `src/test/java/com/ravecraft/mod/core/audio/mix/HopChainTest.java`, `HopGainTest.java`

**Interfaces:**
- Produces:
  - `HopChain.filter(float[] samples, int count, VoieSettings voie)`: the low cut, the 3 bands and the input gain, in place, pre-fader.
    - The low-cut filter always runs, so its state stays warm. Its wet/dry mix ramps from 0 to 1, or 1 to 0, across the block where the toggle changed.
    - The EQ runs in sub-blocks of `EQ_STEP = 64` samples. Each band's dB is interpolated linearly from its value at the end of the last block to the target.
    - The input gain ramps as before, from the last value, or from the target on the first block.
  - `GainRamp`, constructed silent (first value 0):
    - `void apply(float[] samples, int count, double target)` ramps linearly from the last value to `target` over the block, in place;
    - `void addTo(float[] from, float[] into, int count, double target)` adds `from × ramp` into `into` (used by B3);
    - `double value()`.
  - `HopGain.fader(VoieSettings voie)`: 0 when muted, else `DbStep.amplitude(faderDb)`.
  - `HopChain.process` is removed. `PathRender` per hop: `filter`, then the voie meter takes `peak × HopGain.fader(voie)`, then `ramps[i].apply(samples, count, HopGain.of(...))`.

- [ ] **Step 1: Write the failing tests**
  - `GainRampTest.newRampStartsSilent`: a fresh ramp applied to 4 samples of 1.0 with target 1 gives `0, 1/3, 2/3, 1`.
  - `GainRampTest.secondBlockStartsWhereTheFirstEnded`.
  - `HopChainTest.switchingTheLowCutOnDoesNotJump`: feed a 40 Hz full-scale sine for 1 s with the cut off, then one block with it on. The largest sample-to-sample step in that block is ≤ the largest step of the last block before the switch × 1.5.
  - `HopChainTest.anEqJumpIsSpreadOverTheBlock`: steady 80 Hz sine, low band 0 dB, then +15 dB for one block of 4800 samples. The RMS of consecutive 64-sample windows in that block never rises by more than 1 dB from one window to the next.
  - `HopGainTest.faderIsSilentWhenMuted` and `faderFollowsTheFaderAlone` (balance −10 gives the same value as balance 0).
- [ ] **Step 2: Run.** `./gradlew test --tests '*GainRampTest' --tests '*HopChainTest' --tests '*HopGainTest'`. Expected: FAIL (missing methods).
- [ ] **Step 3: Implement** as the Interfaces block says. Update the existing `HopChainTest` cases that called `process` to `filter` plus `GainRamp`.
- [ ] **Step 4: Run** the tests. Expected: PASS.
- [ ] **Step 5: Commit.** `Fade the low cut and EQ changes and meter voies after their fader`

### Task A4: Rebuild a path without clicks

**Files:**
- Modify: `src/client/java/com/ravecraft/mod/client/audio/render/OutputPaths.java`, `PathRender.java`, `SessionMixer.java`

**Interfaces:**
- Consumes: `GainRamp` (A3), which starts silent, so a new path fades in over its first block.
- Produces:
  - `OutputPaths.read` keeps the `PathRender` of every told path equal to one already built (same filter and ramp state). It builds new ones only for new paths.
  - Renders whose path is gone stay in the published list with `PathRender.leaving = true` (volatile). The audio thread ramps their hop gains to 0 over their next block, then sets `PathRender.done = true` (volatile).
  - The next `read` drops the done ones.
  - `SessionMixer.mixPaths` processes leaving renders like the others.

- [ ] **Step 1: No unit test.** This is client-only wiring. The fade-in is covered by `GainRampTest.newRampStartsSilent` (A3), and the in-game check is in Task A7. Record it as a ruling in the ledger.
- [ ] **Step 2: Implement.** In `PathRender.process`, a leaving render uses target 0 for every hop and sets `done` at the end of the block.
- [ ] **Step 3: Run** `./gradlew build`. Expected: PASS.
- [ ] **Step 4: Commit.** `Keep unchanged mixer paths and fade the others in and out`

### Task A5: Stop walking through a full speaker

**Files:**
- Modify: `src/main/java/com/ravecraft/mod/core/cable/MixPaths.java`
- Test: `src/test/java/com/ravecraft/mod/core/cable/MixPathsTest.java`

**Interfaces:**
- Produces: in `enter`, once a speaker holds `MAX_PER_SPEAKER` paths, the walk returns without going on through its other socket.
  - This loses nothing. Every walk recorded there already went on downstream, so a speaker daisy-chained after it is full too.

- [ ] **Step 1: Write the test** `MixPathsTest.aSpeakerAfterAFullOneIsFullToo`.
  - Setup: a player feeds a table whose 2 voies (4 inputs) cross Master L/R and 1 Aux to 2 amplifiers, so ≥ 17 paths reach speaker A, and speaker B is daisy-chained from A.
  - Assert both A and B have exactly 16 paths and B's are A's.
  - The test passes before and after the change: the change only saves work. Record the ruling: no RED is possible for a pure speed-up.
- [ ] **Step 2: Implement.** Return early when `paths.size() >= MAX_PER_SPEAKER` before adding.
- [ ] **Step 3: Run.** `./gradlew test --tests '*MixPathsTest'`. Expected: PASS.
- [ ] **Step 4: Commit.** `Stop walking mixer paths through a full speaker`

### Task A6: Keep each send on its Aux when the table changes

**Files:**
- Create: `src/main/java/com/ravecraft/mod/core/mixer/AuxSeats.java`, test `src/test/java/com/ravecraft/mod/core/mixer/AuxSeatsTest.java`
- Modify: `src/main/java/com/ravecraft/mod/blockentity/MixerBlockEntity.java`, `src/main/java/com/ravecraft/mod/world/cable/MixerRows.java`
- Test: `src/gametest/java/com/ravecraft/mod/gametest/MixerSettingsGameTest.java`

**Interfaces:**
- Produces:
  - `record AuxSeats.Seat(DevicePos master, int index)`: where a block sat when its sends were last numbered. That is the Master of its table and its place from the left.
  - `static List<Integer> AuxSeats.remap(List<Integer> sends, Seat voieSeat, Map<Seat, Integer> newIndex, int auxesPerBlock)`:
    - each send `j` points at the Aux `j % auxesPerBlock` of the block whose old seat is `Seat(voieSeat.master(), j / auxesPerBlock)`;
    - when that block is in `newIndex`, the send moves to `newIndex × auxesPerBlock + j % auxesPerBlock`;
    - otherwise it is dropped (OFF);
    - the result goes through `VoieSettings`' own padding.
  - `MixerBlockEntity` saves a `seat` (NBT only, not in the item, key `"seat"`, absent for a fresh block). It gains `Optional<AuxSeats.Seat> seat()` and `void reseat(AuxSeats.Seat seat, Map<AuxSeats.Seat, Integer> newIndex)`. `reseat` remaps every voie's sends when it has a seat, then stores the new seat.
  - `MixerRows.refresh`, per table:
    - compute the new `Seat(table.master(), i)` of each block;
    - when any block's stored seat differs, build `newIndex` from the old seats of the table's blocks and call `reseat` on each block;
    - a fresh block (no seat) keeps its item's sends.

- [ ] **Step 1: Write the failing tests**
  - `AuxSeatsTest.aBlockAddedOnTheLeftShiftsTheSends`: the old seats (M,0), (M,1) become new indexes 1 and 2, so the send list `[−6, OFF]` becomes `[OFF, −6, OFF]`.
  - `AuxSeatsTest.aSendToABlockThatLeftIsDropped`.
  - `AuxSeatsTest.aSplitTableRenumbersItsRightPieceFromZero`.
  - `AuxSeatsTest.seatsOfAnotherTableAreIgnored`: when two tables join, each voie only maps through its own old Master.
  - GameTest `MixerSettingsGameTest.addingABlockOnTheLeftKeepsTheSendOnItsAux`:
    - place two blocks;
    - set voie 0 of the right block to send −6 dB to Aux 2 (the right block's Aux, index 1);
    - place a third block on the left;
    - assert the voie now sends −6 dB at index 2 and OFF at index 1.
- [ ] **Step 2: Run.** `./gradlew test --tests '*AuxSeatsTest'` then `./gradlew runGameTest`. Expected: FAIL (the class is missing; the GameTest reads −6 at index 1).
- [ ] **Step 3: Implement** as the Interfaces block says.
- [ ] **Step 4: Run** both. Expected: PASS.
- [ ] **Step 5: Commit.** `Keep each mixer send on its Aux when blocks join or leave the table`

### Task A7: Close Part A

- [ ] Run `./gradlew build codeQuality --continue`. Expected: BUILD SUCCESSFUL.
- [ ] Update `docs/SPEC.md`: the `feat/mixer-settings` line says the deferred fixes are in. Commit `Note the mixer fixes in the SPEC`.
- [ ] `git switch -c feat/mixer-effects` (from `feat/mixer-settings`).
- [ ] To check in game (add these to PR #45's checklist):
  - plug a second cable on a playing table, with no click on the first;
  - switch the low cut on and off with no click;
  - add a block on the left and check the Aux sends stay on the same output.

---

## Part B — reverb and PFL on `feat/mixer-effects`

### Task B1: Reverb settings

**Files:**
- Create: `src/main/java/com/ravecraft/mod/core/mixer/ReverbType.java`
- Modify: `core/mixer/VoieSettings.java`, `core/mixer/MasterSettings.java`, `world/cable/MixerCodecs.java`, and every caller of the two constructors (screen, tests)
- Test: `src/test/java/com/ravecraft/mod/core/mixer/MixerSettingsTest.java`, `src/test/java/com/ravecraft/mod/world/cable/MixerCodecsTest.java`

**Interfaces:**
- Produces:
  - `enum ReverbType { ROOM, HALL, PLATE }`, with `String id()` ("room", "hall", "plate"), `static ReverbType byId(String)` (ROOM when unknown) and `static ReverbType byIndex(int)` (clamped).
  - `VoieSettings` gains `int revDb` as the last component, a `DbStep` with default `DbStep.OFF`, and `withRev(int)`.
  - `MasterSettings(int levelDb, ReverbType reverb, int returnDb)`, default `(0, ROOM, 0)`, with `withLevel`, `withReverb` and `withReturn`.
  - Codecs:
    - `"rev"` on the voie;
    - `"reverb"` (string id) and `"return"` on the Master;
    - all `optionalFieldOf` with the defaults.
  - Stream: `VOIE_STREAM` gains `VAR_INT revDb` (10 fields, within `composite`'s 12). The Master becomes a composite `VAR_INT level`, `VAR_INT reverb index`, `VAR_INT return`.

- [ ] **Step 1: Write the failing tests**
  - `MixerSettingsTest.aFreshVoieSendsNothingToTheReverb`;
  - `MixerSettingsTest.aFreshMasterIsARoomAtZeroReturn`;
  - `MixerCodecsTest.reverbSettingsRoundTrip` (NBT and stream);
  - `MixerCodecsTest.oldSaveReadsWithReverbDefaults`: decode an NBT tag with only `voies:[{gain:3}]` and `master:{level:-6}`, then assert rev OFF, ROOM, return 0, level −6;
  - `MixerCodecsTest.unknownReverbReadsAsRoom`.
- [ ] **Step 2: Run.** `./gradlew test --tests '*MixerSettingsTest' --tests '*MixerCodecsTest'`. Expected: FAIL (compile).
- [ ] **Step 3: Implement**, and update the callers.
- [ ] **Step 4: Run** the tests, then `./gradlew build`. Expected: PASS.
- [ ] **Step 5: Commit.** `Add the reverb settings of the mixer`

### Task B2: The reverb DSP

**Files:**
- Create: `src/main/java/com/ravecraft/mod/core/audio/mix/MixerReverb.java`, test `src/test/java/com/ravecraft/mod/core/audio/mix/MixerReverbTest.java`

**Interfaces:**
- Produces: `MixerReverb(double sampleRate, boolean right)`, with `void process(float[] in, float[] out, int count, ReverbType type)`. It reads `in` and adds nothing: it writes the wet signal into `out`. Not thread-safe.
- Algorithm (Freeverb, mono in, mono out per side):
  - 8 parallel lowpass-feedback combs, then 4 series allpasses (feedback 0.5);
  - comb lengths `1116, 1188, 1277, 1356, 1422, 1491, 1557, 1617` and allpass lengths `556, 441, 341, 225`, all at 44 100 Hz, scaled by `sampleRate / 44 100`; `right` adds a spread of 23 samples, scaled the same way;
  - input gain 0.015; a pre-delay line before the combs;
  - per type, as `(comb feedback, damping, pre-delay ms)`: ROOM `(0.70, 0.45, 5)`, HALL `(0.84, 0.30, 25)`, PLATE `(0.80, 0.10, 0)`;
  - buffers are allocated once, for the longest pre-delay, so switching type never allocates;
  - output scale `WET = 1.0`; lower it only if `fullScaleNoiseStaysUnderFullScale` fails;
  - all values are named constants.

- [ ] **Step 1: Write the failing tests**
  - `silenceInSilenceOut`;
  - `anImpulseRingsThenDies`: HALL at 48 kHz. The RMS of 50–100 ms is > 1e-4, and the peak after 6 s is < 1e-4;
  - `aHallRingsLongerThanARoom`: the RMS over 0.5–1.5 s is higher for HALL;
  - `itIsLinear`: seeded random blocks a and b. `process(a+b)` equals `process(a)+process(b)` within 1e-5, each with a fresh reverb. This is the §5.1 amendment's premise;
  - `bothSidesDiffer`: left and right outputs of the same impulse are not equal;
  - `fullScaleNoiseStaysUnderFullScale`: 2 s of seeded uniform noise in [−1, 1] through HALL, with a peak < 1.0.
- [ ] **Step 2: Run.** `./gradlew test --tests '*MixerReverbTest'`. Expected: FAIL (the class is missing).
- [ ] **Step 3: Implement.**
- [ ] **Step 4: Run.** Expected: PASS.
- [ ] **Step 5: Commit.** `Add the mixer's built-in reverb`

### Task B3: Feed the reverb from the voies into the Master

**Files:**
- Modify: `src/main/java/com/ravecraft/mod/core/audio/mix/HopGain.java`, `src/client/java/com/ravecraft/mod/client/audio/render/PathRender.java`
- Test: `src/test/java/com/ravecraft/mod/core/audio/mix/HopGainTest.java`

**Interfaces:**
- Consumes: `MixerReverb` (B2), `GainRamp.addTo` (A3), and `MasterSettings.reverb()` and `returnDb()` (B1).
- Produces:
  - `static double HopGain.reverb(VoieSettings voie, Hop hop, MasterSettings master)`:
    - 0 for an Aux hop or a muted voie;
    - otherwise `fader × amplitude(revDb) × amplitude(returnDb) × amplitude(master.levelDb)`, with no balance.
  - `PathRender`: each hop leaving by `MASTER_L` or `MASTER_R` owns a `MixerReverb(rate, out == MASTER_R)`, a wet `GainRamp`, and two preallocated `float[CHUNK_SAMPLES]` buffers (the pre-fader copy and the wet output).
  - After `filter`, the hop copies the pre-fader block, applies its dry ramp, runs the reverb on the copy (ramped by `HopGain.reverb` before it), and adds the wet signal.
  - The reverb always runs, even at gain 0, so a tail fades naturally when the send closes.

- [ ] **Step 1: Write the failing tests**
  - `HopGainTest.reverbIsSilentWithSendOff`;
  - `reverbIgnoresTheBalance`;
  - `reverbIsSilentWhenMuted`;
  - `auxHopsSendNoReverb`;
  - `reverbFollowsFaderSendReturnAndMaster`: fader −6, rev −6, return 0, master 0 gives `amplitude(-12)` within 1e-9.
- [ ] **Step 2: Run.** `./gradlew test --tests '*HopGainTest'`. Expected: FAIL.
- [ ] **Step 3: Implement** `HopGain.reverb`, then the `PathRender` wiring. Keep `PathRender` under 25 methods by extracting `HopRender` (one hop's chain, ramps, reverb and buffers) if needed.
- [ ] **Step 4: Run** the test, then `./gradlew build`. Expected: PASS.
- [ ] **Step 5: Commit.** `Send the voies to the reverb and return it to the Master`

### Task B4: Which signals the PFL plays

**Files:**
- Create: `src/main/java/com/ravecraft/mod/core/audio/mix/PflEntries.java`, test `src/test/java/com/ravecraft/mod/core/audio/mix/PflEntriesTest.java`

**Interfaces:**
- Produces:
  - `record PflEntries.Voie(DevicePos block, int voie)`, a voie the player listens to.
  - `enum PflEntries.Ear { LEFT, RIGHT, BOTH }`.
  - `record PflEntries.Entry(OutputChannel start, List<Hop> before, Hop at, Ear ear)`:
    - `before` are the hops crossed fully before reaching the voie;
    - `at` is the hop of the voie, only filtered, so pre-fader;
    - `ear` is `BOTH` for a mono copy, else `LEFT` for side 0 and `RIGHT` for side 1.
  - `static List<Entry> of(List<RoutedPath> paths, Set<Voie> selected)`:
    - one entry per distinct `(start, before, voieBlock, voie, side, monoCopy)` among all hops of all paths whose voie is selected;
    - in the paths' order;
    - empty when nothing is selected.

- [ ] **Step 1: Write the failing tests**
  - `nothingSelectedPlaysNothing`;
  - `aVoieReachedByThreePathsPlaysOnce`: Master L, Master R and Aux of the same side make one entry;
  - `bothSidesOfAStereoVoieGoToTheirEar`;
  - `monoCopyGoesToBothEars`;
  - `aVoieOfAChainedTableKeepsTheHopsBeforeIt`: path player, then table A's Aux, then table B's voie, with B's voie selected, gives `before == [hop A]`.
- [ ] **Step 2: Run.** `./gradlew test --tests '*PflEntriesTest'`. Expected: FAIL.
- [ ] **Step 3: Implement.**
- [ ] **Step 4: Run.** Expected: PASS.
- [ ] **Step 5: Commit.** `Find the signals a mixer's PFL plays`

### Task B5: The headphone feed

**Files:**
- Create:
  - `src/client/java/com/ravecraft/mod/client/audio/render/PflSelection.java`: the client-only selection;
  - `src/client/java/com/ravecraft/mod/client/audio/render/HeadphoneFeed.java`: the per-session renderer.
- Modify: `AlSource.java`, `Acoustics.java`, `AcousticRenderer.java`, `RenderSession.java`, `SessionMixer.java`

**Interfaces:**
- Consumes: `PflEntries.of` (B4), `HopChain.filter` and `GainRamp` (A3), `HopGain.of`.
- Produces:
  - `PflSelection`, held by `Acoustics` (`pfl()`):
    - `Set<PflEntries.Voie> voies()` (volatile, immutable copy);
    - `void toggle(PflEntries.Voie voie)`;
    - `boolean has(PflEntries.Voie voie)`;
    - `void clear()`.
  - `AlSource.headphones()`: `@Nullable static`, relative to the listener at (0, 0, 0), with no EFX, filter or sends.
  - `AlSource.queueStereo(ByteBuffer)`: `AL_FORMAT_STEREO16`, buffers of `CHUNK_SAMPLES × 4` bytes.
  - `HeadphoneFeed`, one per `RenderSession` (field `headphones`):
    - **Client tick** (`read(ClientLevel level, Collection<RenderOutput> outputs, Set<PflEntries.Voie> selected)`): rebuilds its entry renders only when the union of the outputs' told paths, or the selection, changed. Each entry render holds a `HopChain` per hop and a `GainRamp` per `before` hop. It publishes the voies' settings like `PathRender.read`.
    - **Audio thread** (`render(BlockRing ring, @Nullable RenderOutput reference, StepMix mix)`, called by `SessionMixer.render` after its outputs are placed, with the first started output as `reference`):
      - with no entries or no reference, it stops and deletes its source;
      - otherwise it creates its source on first use and joins the reference with `SessionSync.join`, as `SessionMixer.join` does;
      - it fills while the source wants blocks: each entry runs `before` fully, then `at`'s filter, and is summed into the left, right or both buffers; the result is interleaved into 16-bit stereo;
      - the gain is `mix.volume()`, faded in over `RenderOutput.FADE_IN_MS`;
      - `shortcut: silent while no speaker of the session sounds; give it its own clock if players ask for PFL with no room sound`.
    - `void close()` deletes the source. It is called when the session ends, from the same place its outputs' sources are released.

- [ ] **Step 1: No unit test.** This is OpenAL wiring, and the decisions are tested in `PflEntriesTest` and `HopChainTest`. Record it as a ruling.
- [ ] **Step 2: Implement.** Keep `SessionMixer` within its limits: the join logic is shared through a package-private static helper if `HeadphoneFeed` would duplicate it.
- [ ] **Step 3: Run** `./gradlew build`. Expected: PASS.
- [ ] **Step 4: Commit.** `Play a mixer's PFL in the headphones of the player at its screen`

### Task B6: Screen controls

**Files:**
- Create: `src/client/java/com/ravecraft/mod/client/screen/widget/MixerNotch.java`, a 3-step slider
- Modify: `client/screen/VoieStrip.java`, `BusStrip.java`, `MixerLayout.java`, `MixerScreen.java`, `MixerText.java`, `client/LocalClientSide.java`, `client/ClientEvents.java`, `assets/ravecraft/lang/en_us.json`, `fr_fr.json`
- Test: `src/test/java/com/ravecraft/mod/SocketsLangTest.java`

**Interfaces:**
- Consumes: `VoieSettings.withRev`, `MasterSettings.withReverb` and `withReturn` (B1), and `PflSelection` (B5).
- Produces:
  - Role colour `VIOLET = 0xFFA064DC`.
  - Voie strip:
    - a violet `MixerKnob` at `layout.fxHead()` with the head label "Rev", on the `AmpFader.Scale.DB` scale, bound to `withRev`;
    - a `P` toggle (`MixerToggle`, colour `0xFFE6B43C`) beside `M`, both `MUTE_W` wide, on the same row;
    - `P` reads and toggles `pfl.has` and `pfl.toggle(new Voie(block, voie))`, and is never sent to the server.
  - Master strip top, in the space kept above `MASTER_RULE_Y`:
    - `MixerNotch` with 3 steps, ROOM/HALL/PLATE, violet, about 9 px tall: a groove with 3 notches and a light cap, clicked, dragged, or moved with the wheel or the left/right keys;
    - a violet return knob next to it.
  - `MixerScreen` takes `PflSelection` in its constructor (`LocalClientSide` passes `acoustics().pfl()`) and calls `pfl.clear()` in `removed()`.
  - `ClientEvents`' disconnect handler also clears it.
  - Tooltips (key, then the EN and FR line). `%s` is the voie or the value:
    - `screen.ravecraft.mixer.rev`: "Reverb send: %s" / "Départ réverb : %s". Hint: "Send voie %s to the reverb" / "Envoi de la voie %s vers la réverbération".
    - `screen.ravecraft.mixer.pfl`: "PFL: %s" / "PFL : %s". Hint: "Hear voie %s alone in your headphones, before the fader" / "Écouter la voie %s seule au casque, avant le fader".
    - `screen.ravecraft.mixer.reverb`: "Reverb: %s" / "Réverbération : %s". Hint: "Room, hall or plate" / "Salle, hall ou plaque".
    - `screen.ravecraft.mixer.reverb.room`, `.hall` and `.plate`: "Room", "Hall", "Plate" / "Salle", "Hall", "Plaque".
    - `screen.ravecraft.mixer.return`: "Reverb return: %s" / "Retour réverb : %s". Hint: "How much reverb goes into the Master" / "Quantité de réverbération envoyée dans le Master".

- [ ] **Step 1: Write the failing test.** Extend `SocketsLangTest` with the new keys in both files.
- [ ] **Step 2: Run.** `./gradlew test --tests '*SocketsLangTest'`. Expected: FAIL (missing keys).
- [ ] **Step 3: Implement.** Follow the look of `art/proposals/mixer-screen/` (the chosen mock-up: violet notch slider and return knob at the top of the Master strip).
- [ ] **Step 4: Run** the test, then `./gradlew build`. Expected: PASS.
- [ ] **Step 5: Commit.** `Add the reverb and PFL controls to the mixer screen`

### Task B7: Close Part B

- [ ] Amend the spec:
  - §3.1 "Effets intégrés": analog "1 par table (sur le bloc Master)";
  - §4.2: "Sur la table analogique, le retour de la réverbération n'entre que dans le Master".
- [ ] Update the `docs/SPEC.md` line for `feat/mixer-effects`.
- [ ] Run `./gradlew build codeQuality --continue`. Expected: BUILD SUCCESSFUL.
- [ ] Commit `Note the mixer effects in the SPEC`.
- [ ] To check in game:
  - turn up a voie's Rev, and the reverb is heard in the room;
  - the three types sound different;
  - the return at −∞ makes the reverb disappear;
  - `P` plays the voie in the headphones even with its fader down, and the room is unchanged for a second player;
  - closing the screen cuts the PFL.
