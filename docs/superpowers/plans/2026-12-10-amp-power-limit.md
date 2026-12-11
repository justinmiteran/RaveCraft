# Amplifier Power Limit Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Each amplifier channel has a watt budget; speakers behind it spend it (× gain). Over 100 % the sound clips, over 150 % for 3 s the channel trips into protection until the amp is switched off and on.

**Architecture:** Pure rules in `core.amp` (`PowerLoad`, `TripTimer`) and `core.acoustics` (`SoftClip`). `SignalFlow` tags each fed speaker with the output socket it hangs from, and honours tripped channels (`Mute.PROTECTED`). The world layer computes loads when a cable system refreshes (`CableChanges`), stores them on the amp, and a per-server `AmpTrips` service ticks only the amps over the trip ratio. The overload ratio (`drive`) travels with each speaker output to the client, which soft-clips that speaker's PCM.

**Tech Stack:** Java 25, Fabric 26.3 (Mojang names), JUnit 5, Fabric GameTests, Pillow textures.

**Spec:** [docs/superpowers/specs/2026-12-10-amp-power-limit-design.md](../specs/2026-12-10-amp-power-limit-design.md)

## Global Constraints

- Thresholds: `CLIP_RATIO = 1.0`, `TRIP_RATIO = 1.5`, `TRIP_SECONDS = 3` (= 60 ticks).
- Demand = Σ `powerWatts` of the speakers that sound behind the channel × 10^(gain_dB / 10); `GAIN_OFF` demands 0 W.
- Available: `AmpModel.watts()` per channel (400 / 1 000 W); bridged: output A gets `bridgedWatts()`, output B nothing.
- Speaker watts come from the live acoustic settings: `AcousticConfig.of(server).get().profile(kind).powerWatts()`.
- No scan per tick: loads are recomputed only on cable-system refresh; only amps over `TRIP_RATIO` are ticked.
- Protection is saved with the block and cleared only by an off → on switch of the amp.
- `core` imports neither Minecraft nor the rest of the mod; no `Optional` field or parameter; Javadoc on public/protected methods and methods over 10 lines; class fan-out ≤ 20; `./gradlew build` and `./gradlew codeQuality` green before each commit.
- Texts in `en_us.json` and `fr_fr.json`. Commits in English, imperative, no Claude attribution.

## Review Focus

- A channel at `GAIN_OFF` with ten speakers: demand 0, `NORMAL`, never trips.
- Bridged amp: output B carries nothing and never reports a load; output A uses double watts.
- Ratio exactly 1.5 for 10 s: stays `CLIPPING`, never trips (strictly greater).
- The amp chunk unloads, or the amp is broken, while its trip countdown runs: the countdown is dropped, nothing ticks a missing block, no crash.
- Two speakers of a group (same model, touching) with different drives (one behind a clipping channel, one not): they must not merge into one group.

Each line is pinned by a test in the task that owns the code (Tasks 1, 1, 1, 4, 5).

---

### Task 1: Load and trip rules (`core.amp`)

**Files:**
- Create: `src/main/java/com/ravecraft/mod/core/amp/LoadState.java`, `ChannelLoad.java`, `PowerLoad.java`, `TripTimer.java`
- Test: `src/test/java/com/ravecraft/mod/core/amp/PowerLoadTest.java`, `TripTimerTest.java`

**Interfaces:**
- Produces:
  - `enum LoadState { NORMAL, CLIPPING, PROTECTED }` with `String id()` (`normal`, `clipping`, `protected`).
  - `record ChannelLoad(double demandWatts, double availableWatts, LoadState state)` with `double ratio()` (0 when `availableWatts == 0`) and `static final ChannelLoad NONE = new ChannelLoad(0, 0, NORMAL)`.
  - `final class PowerLoad` with constants `CLIP_RATIO = 1.0`, `TRIP_RATIO = 1.5`, `TRIP_TICKS = 60`, and `static ChannelLoad of(double demandWatts, double availableWatts, boolean tripped)`: tripped → `(0, available, PROTECTED)`; `available == 0` → `NONE`; ratio > `CLIP_RATIO` → `CLIPPING`; else `NORMAL`. Also `static double demand(double watts, double gainDb)` = `watts * 10^(gainDb/10)` (0 for `-∞`).
  - `final class TripTimer` (mutable, one per amp channel): `void update(double ratio, long now)` starts the count when ratio first goes above `TRIP_RATIO`, clears it when ratio ≤ `TRIP_RATIO`; `boolean running()`; `boolean due(long now)` true once `now - start >= TRIP_TICKS`.

- [ ] **Step 1: Write the failing tests**

```java
// PowerLoadTest
@Test void twoTopsFitACompactAmp() { assertEquals(LoadState.NORMAL, PowerLoad.of(300, 400, false).state()); }
@Test void threeTopsClip() { assertEquals(LoadState.CLIPPING, PowerLoad.of(450, 400, false).state()); }
@Test void minusOneDecibelFitsThreeTops() { assertEquals(LoadState.NORMAL, PowerLoad.of(3 * PowerLoad.demand(150, -1), 400, false).state()); }
@Test void gainOffDemandsNothing() { assertEquals(0, PowerLoad.demand(150, Double.NEGATIVE_INFINITY)); }
@Test void minusThreeDecibelsHalvesTheDemand() { assertEquals(75.0, PowerLoad.demand(150, -3), 0.5); }
@Test void noPowerIsNoLoad() { assertSame(ChannelLoad.NONE, PowerLoad.of(900, 0, false)); }
@Test void trippedDemandsNothing() { ChannelLoad l = PowerLoad.of(900, 400, true); assertEquals(LoadState.PROTECTED, l.state()); assertEquals(0, l.ratio()); }
// TripTimerTest
@Test void tripsAfterSixtyTicksOver() { TripTimer t = new TripTimer(); t.update(1.9, 100); assertFalse(t.due(159)); assertTrue(t.due(160)); }
@Test void exactlyTheTripRatioNeverTrips() { TripTimer t = new TripTimer(); t.update(1.5, 0); assertFalse(t.running()); assertFalse(t.due(1000)); }
@Test void droppingBelowResets() { TripTimer t = new TripTimer(); t.update(2, 0); t.update(1.2, 30); t.update(2, 40); assertFalse(t.due(99)); assertTrue(t.due(100)); }
@Test void stayingOverKeepsTheStart() { TripTimer t = new TripTimer(); t.update(2, 0); t.update(1.8, 30); assertTrue(t.due(60)); }
```

- [ ] **Step 2: Run them, expect compile failure** — `./gradlew test --tests '*PowerLoadTest' --tests '*TripTimerTest'` → FAIL (classes missing).
- [ ] **Step 3: Implement the four classes** as the Interfaces block says.
- [ ] **Step 4: Run them, expect PASS**, then `./gradlew build codeQuality` green.
- [ ] **Step 5: Commit** — `Add the power load and trip rules of an amplifier channel`

### Task 2: Soft clip (`core.acoustics`)

**Files:**
- Create: `src/main/java/com/ravecraft/mod/core/acoustics/SoftClip.java`
- Test: `src/test/java/com/ravecraft/mod/core/acoustics/SoftClipTest.java`

**Interfaces:**
- Produces: `final class SoftClip` with `static void process(float[] samples, int count, double drive)`: no change when `drive <= 1`; otherwise each of the first `count` samples becomes `(float) (Math.tanh(s * drive) / drive)` — pushed by `drive`, bent by tanh, brought back so a louder input no longer raises the peak (spec § 5).

- [ ] **Step 1: Failing tests**

```java
@Test void belowOneIsUntouched() { float[] s = {0.5f, -0.25f}; SoftClip.process(s, 2, 1.0); assertArrayEquals(new float[] {0.5f, -0.25f}, s); }
@Test void outputStaysBounded() { float[] s = {1f, -1f, 0.9f}; SoftClip.process(s, 3, 3.0); for (float v : s) assertTrue(Math.abs(v) <= 1f / 3f + 1e-6); }
@Test void moreDriveFlattensMore() { assertTrue(crest(1.2) > crest(3.0)); } // crest = peak / rms of a 440 Hz sine after process
@Test void onlyCountSamplesAreTouched() { float[] s = {0.8f, 0.8f}; SoftClip.process(s, 1, 2.0); assertEquals(0.8f, s[1]); }
```

- [ ] **Step 2: Run, expect FAIL.** **Step 3: Implement.** **Step 4: Run, PASS; build + codeQuality green.**
- [ ] **Step 5: Commit** — `Add a soft clip for overloaded speakers`

### Task 3: Tag fed speakers with their source and honour tripped channels (`core.cable`)

**Files:**
- Create: `src/main/java/com/ravecraft/mod/core/amp/AmpTrips.java`, `src/main/java/com/ravecraft/mod/core/cable/AmpLoads.java`
- Modify: `core/cable/Fed.java`, `core/cable/SignalFlow.java`, `core/cable/Device.java` (`Amplifier` record, `Device.amplifier(...)` factory), `core/cable/Mute.java`, `core/sockets/SocketContext.java`, `core/sockets/SocketWarning.java`, `core/sockets/SocketLine.java`, `core/sockets/AmpSockets.java`, `core/sockets/SocketReports.java`
- Test: `SignalFlowTest`, new `AmpLoadsTest`, `SocketReportsTest`

**Interfaces:**
- Produces:
  - `record AmpTrips(boolean a, boolean b)` in `core.amp`, `NONE = (false, false)`, `boolean channel(int c)`, `AmpTrips with(int channel)`.
  - `Fed(DevicePos pos, int output, int step, double gainDb, SocketRef source)`: `source` is the output socket the signal last left — the player's output, or the amp output (socket 2 or 3) it hangs from.
  - `Device.Amplifier(AmpModel model, Facing4 facing, AmpSettings settings, AmpTrips trips)`; `Device.amplifier(model, facing, settings, trips)`.
  - `Mute.PROTECTED("protected")`: a passive speaker whose only signal leaves a tripped channel. In `SignalFlow.amplify`, a tripped channel sends a new `Level.PROTECTED`; `verdict` maps it to `Mute.PROTECTED` (checked before the passive/active rule, like `OFF`).
  - `final class AmpLoads` with `static Map<SocketRef, ChannelLoad> of(Flow flow, Function<DevicePos, Optional<Device>> devices, ToDoubleFunction<SpeakerKind> watts)`: one entry per output socket (2, 3) of each amp in `flow` that has a signal on an input, demand = Σ `PowerLoad.demand(watts(kind), fed.gainDb())` over `fed` whose `source` is that socket; available per spec § 3.2 (bridged B → `ChannelLoad.NONE`); tripped → `PowerLoad.of(.., .., true)`.
  - `SocketWarning.OVERLOAD`, `SocketWarning.PROTECTED`; `SocketLine.MAX_WARNINGS = SocketWarning.values().length`; `SocketLine` gains `ChannelLoad load` (`ChannelLoad.NONE` for any socket that is not an amp output); `SocketReports.of(...)` takes the `Map<SocketRef, ChannelLoad>` and `AmpSockets` adds `OVERLOAD` when `CLIPPING`, `PROTECTED` when `PROTECTED`; `SocketContext` maps `Mute.PROTECTED` → `SocketWarning.PROTECTED` on the speaker's socket.

- [ ] **Step 1: Failing tests**

```java
// SignalFlowTest
@Test void fedRemembersTheAmpOutput() { /* player → amp in A → out A → top */ assertEquals(new SocketRef(amp, 2), flow.fed().get(0).source()); }
@Test void fedRemembersThePlayerOutput() { /* player out 1 → home speaker */ assertEquals(new SocketRef(player, 1), flow.fed().get(0).source()); }
@Test void trippedChannelMutesItsSpeakers() { /* amp trips (true,false), top on out A */ assertEquals(Mute.PROTECTED, flow.mute(top)); }
@Test void otherChannelStillSounds() { /* trips (true,false), stereo, top on out B */ assertEquals(Mute.NONE, flow.mute(topB)); }
// AmpLoadsTest (watts: every top = 150 W)
@Test void threeTopsOnACompactOutputClip() { assertEquals(LoadState.CLIPPING, loads.get(new SocketRef(amp, 2)).state()); assertEquals(450, loads.get(new SocketRef(amp, 2)).demandWatts(), 1e-6); }
@Test void gainOffNeverLoads() { /* gainA = GAIN_OFF, ten tops */ assertEquals(LoadState.NORMAL, loads.get(outA).state()); assertEquals(0, loads.get(outA).demandWatts()); }
@Test void bridgedDoublesOutputAAndLeavesBEmpty() { /* five tops on A, compact bridged */ assertEquals(800, loads.get(outA).availableWatts()); assertSame(ChannelLoad.NONE, loads.get(outB)); }
@Test void mutedSpeakersDoNotLoad() { /* home (active) speaker on out A */ assertEquals(0, loads.get(outA).demandWatts()); }
@Test void trippedChannelIsProtected() { assertEquals(LoadState.PROTECTED, loads.get(outA).state()); }
// SocketReportsTest
@Test void overloadedAmpOutputWarns() { assertTrue(report.lines().get(2).warnings().contains(SocketWarning.OVERLOAD)); }
@Test void protectedAmpOutputWarns() { assertTrue(report.lines().get(2).warnings().contains(SocketWarning.PROTECTED)); }
```

- [ ] **Step 2: Run, expect FAIL.**
- [ ] **Step 3: Implement.** Fix every `new Fed(` / `Device.amplifier(` / `SocketReports.of(` caller, passing `AmpTrips.NONE` and an empty load map where nothing changes yet (world callers are finished in Task 4). Add `hud.ravecraft.network.mute.protected` (« Amp in protection » / « Ampli en protection ») and `screen.ravecraft.sockets.warning.overload` / `.protected` and `screen.ravecraft.sockets.load` (« Load: %s / %s W » / « Charge : %s / %s W ») to both lang files.
- [ ] **Step 4: Run, PASS; build + codeQuality green.**
- [ ] **Step 5: Commit** — `Find what each amp channel drives and mute the speakers of a tripped one`

### Task 4: Loads and protection in the world

**Files:**
- Create: `src/main/java/com/ravecraft/mod/world/cable/AmpTripService.java` (per server, held by `CableParts`), `src/main/java/com/ravecraft/mod/block/AmpLed.java`
- Modify: `block/AmplifierBlock.java` (replace `SIGNAL_A`/`SIGNAL_B` by `EnumProperty<AmpLed> LED_A`, `LED_B`; values `off`, `signal`, `clip`, `protect`; `showing(...)` sets them), `blockentity/AmplifierBlockEntity.java`, `world/cable/CableChanges.java`, `world/cable/CableParts.java`, `world/cable/CableSockets.java`, `world/cable/CableCodecs.java` (codec for `AmpTrips`)
- Test: new `src/gametest/java/com/ravecraft/mod/gametest/AmpPowerGameTest.java` (declare it in `src/gametest/resources/fabric.mod.json`); update `AmpSignalGameTest` for `LED_A`/`LED_B`.

**Interfaces:**
- Consumes: Task 1 `PowerLoad`, `ChannelLoad`, `TripTimer`; Task 3 `AmpLoads.of`, `AmpTrips`, `Device.amplifier(.., trips)`.
- Produces:
  - `AmplifierBlockEntity`: `AmpTrips trips()`; `void trip(int channel)` (saves, updates the device in the graph like `apply` does); `apply(AmpSettings)` clears trips when `settings.on()` goes false → true; `void loads(ChannelLoad a, ChannelLoad b)` (in memory, sends a block update only when changed, sets the LEDs); `ChannelLoad load(int channel)`; trips saved under key `trips`, loads in the update tag under `load_a`/`load_b` (demand, available, state).
  - LED rule: off when the amp is off; `protect` when the channel is `PROTECTED`; `clip` when `CLIPPING`; `signal` when its input has a playing signal (today's `SIGNAL_A/B` rule); else `off`.
  - `AmpTripService`: `void update(ServerLevel level, BlockPos amp, int channel, double ratio)` (starts/stops a `TripTimer` keyed by dimension + pos + channel); `tick()` on `END_SERVER_TICK` trips due channels through the block entity, and drops entries whose chunk is not loaded or whose block is no longer an amp. Registered in the same `init()` style as `PendingCables`.
  - `CableChanges.refreshSystem`: after the lights, computes `AmpLoads.of(flow, graph::device, kind -> settings.profile(kind).powerWatts())`, calls `loads(..)` on each loaded amp of the system and `AmpTripService.update(..)` per channel.
  - `CableSockets.report` passes the same load map to `SocketReports.of`.

- [ ] **Step 1: Failing GameTests** (`AmpPowerGameTest`, compact amp, rubber tops, player playing):
  - `threeTopsClip`: three tops on out A → `amp.load(0).state() == CLIPPING`, `LED_A == clip`.
  - `fiveTopsTrip`: five tops on out A → after 60 ticks `amp.trips().a()`, the tops `Mute.PROTECTED` (via `CableNetwork.get(level).graph().systems().flow(player).mute(top)`), `LED_A == protect`.
  - `offOnClears`: tripped amp, remove two tops, `apply(off)` then `apply(on)` → `!trips().a()`, `load(0).state() == NORMAL`.
  - `tripSurvivesReload`: tripped amp → `saveWithFullMetadata` / `loadWithComponents` round trip keeps `trips().a()`.
  - `brokenAmpStopsTheCountdown`: five tops, break the amp at tick 20 → no exception up to tick 80, service holds no entry for it.
- [ ] **Step 2: Run `./gradlew runGameTest`, expect FAIL.**
- [ ] **Step 3: Implement.** Datagen: `AmpModels` multipart terms change from `SIGNAL_A/B` booleans to `LED_A/B` values (textures come in Task 6; until then map `clip`/`protect` to the `signal` front so the build stays green).
- [ ] **Step 4: GameTests PASS; build + codeQuality green.**
- [ ] **Step 5: Commit** — `Compute amp loads on cable changes and trip overloaded channels`

### Task 5: Carry the drive to the client and clip the sound

**Files:**
- Modify: `world/cable/SocketSpeaker.java` (+ `double drive`), `world/cable/CableNetwork.loadedSpeakers` (drive = ratio of the fed's `source` load, 0 when no amp), `world/audio/SpeakerOutput.java`, `world/audio/PlayerOutputs.java`, `world/audio/StreamOutputsNotice.java` (`Output` + `drive`), `world/audio/StreamOutputNotices.java`, `network/payload/StreamOutputsPayload.java` (`OUTPUT_CODEC` adds a `FLOAT` drive), `core/cable/SpeakerPlace.java` (+ `double drive`), `core/acoustics/radiation/SpeakerGroups.java` (equality includes drive; `Group.drive()` = anchor's), client `LinkedGroup.groupsOf`, `RenderSession.placeLinked`, `RenderOutput` (`place(.., drive)` stores it; `block(..)` calls `SoftClip.process(scratch, samples, drive)` right after `eq.process`)
- Test: `StreamOutputsPayloadTest` (or the existing payload test) and `SpeakerGroupsTest`

**Interfaces:**
- Consumes: Task 2 `SoftClip.process`; Task 4 loads on the amp (`CableNetwork` reads them through `AmpLoads.of` on the same flow, not from block entities).
- Produces: `drive` on every output record named above, `0` meaning untouched.

- [ ] **Step 1: Failing tests**
  - payload: an `Output` with `drive = 1.8f` survives `OUTPUT_CODEC` encode/decode.
  - `SpeakerGroupsTest.differentDrivesDoNotGroup`: two touching rubber tops, same channel and gain, drives 0 and 1.4 → two groups.
- [ ] **Step 2: Run, FAIL. Step 3: Implement. Step 4: PASS; build + codeQuality green** (RenderOutput is client code: checked by build and in game).
- [ ] **Step 5: Commit** — `Send each speaker its overload and clip its sound`

### Task 6: What the player sees

**Files:**
- Modify: `tools/textures/amplifiers.py` (front states per channel: `off`, `signal`, `clip` = meter bars capped orange, `protect` = meters red, blinking over 2 frames), regenerate textures and `art/textures/preview.png`; `datagen/AmpModels.java` (16 lit fronts per amp: `_on_<ledA>_<ledB>`); `client/screen/AmplifierScreen.java` + `widget/AmpPanel.java` (load gauge under each fader: `"%d / %d W"`, green ≤ 100 %, orange ≤ 150 %, red above, « Protection » text when `PROTECTED`; the power button blinks when any channel is protected); `client/screen/SocketLabel.java` (tooltip line `screen.ravecraft.sockets.load` when `line.load()` is not `NONE`); `client/.../NetworkView` tester colour for `Mute.PROTECTED` (red, like the other mutes) and the protected amp outlined red; lang `screen.ravecraft.amplifier.protection` (« Protection »).
- Test: `SocketsLangTest` gains `everySocketWarningIsTranslated` (each `SocketWarning` id has a key in both files); `MachineSoundsTest`-style lang check for `hud.ravecraft.network.mute.<id>` of every `Mute`.

- [ ] **Step 1: Failing lang tests. Step 2: Run, FAIL.**
- [ ] **Step 3: Implement**, regenerate textures, **open `art/textures/preview.png`** and check the four LED states of both amps.
- [ ] **Step 4: PASS; build + codeQuality green.**
- [ ] **Step 5: Commit** — `Show amp load on the front, in its screen, the sockets popup and the tester`

### Task 7: Spec entry

- [ ] Add under item 2c of `docs/SPEC.md` a `PR feat/amp-power-limit` line (spec, plan, what ships, what is left to check in game: the four cases of spec § 1), and extend the `v0.3.0` release note: a system already over 150 % in an existing world trips 3 s after loading.
- [ ] `./gradlew build codeQuality` green. Commit — `Note the amp power limit in the spec`
