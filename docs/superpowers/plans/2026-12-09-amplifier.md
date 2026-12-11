# Amplifier Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Add the compact and touring amplifiers between the media player and the speakers, make the party tops and subs passive, and add the passive crossover component (PR 2 of the amplifier spec).

**Architecture:** `Device` gains a third variant, `Amplifier`, with four sockets and its settings. `SignalFlow` now carries a signal (level `LINE`/`POWER`/`OFF`, player output, gain, step) and returns, for each speaker, either "it sounds" with its gain, or a `Mute` reason. The gain rides to the client in each stream output and scales the output's volume like the media player's volume. The amp block keeps its settings in its block entity, in the cable graph (for unloaded chunks) and in its item.

**Tech Stack:** Java 25, Fabric 26.3 (Mojang names), JUnit 5, Fabric GameTests, Pillow textures, Blockbench MCP.

**Spec:** `docs/superpowers/specs/2026-12-09-amplifier-design.md` (sections 4 to 9; section 3's `Amplifier` variant).

## Global Constraints

- Branch `feat/amplifier`, on top of `refactor/typed-cable-graph` (PR #38); rebased on `main` once #37 and #38 are merged.
- Models `compact_amplifier` 400 W per channel (800 W bridged), `touring_amplifier` 1 000 W (2 000 W bridged). Watts are shown, they **do not change the sound**.
- Amp sockets: 0 = input A, 1 = input B, 2 = output A, 3 = output B. A placed amp is on, stereo, both gains 0 dB.
- Gain per channel: from "off" to 0 dB, in 1 dB steps from −30 dB; off = silent.
- Passive: `rubber_top`, `rubber_sub`, `molded_top`, `molded_sub`. Home speakers stay active and keep their recipes.
- Recipes (crafting table): compact `fAf/IcI/fAf`, touring `IAI/AaA/IpI` (`f` female connector, `A` amplifier board, `I` tag `c:ingots/iron` via `ConventionalItemTags.IRON_INGOTS`, `c` simple circuit, `a` compact amp, `p` chip); `passive_crossover` `WPW/ B ` (`W` copper wire, `P` plastic sheet, `B` circuit board); tops and subs: the crossover replaces the amplifier board in the same slot.
- `passive_crossover` gets no common tag (none exists).
- Models, textures and icons: **4 rendered proposals each, the user picks** before they are coded; textures start from vanilla examples, no black outline.
- Every new text in `en_us.json` **and** `fr_fr.json`.
- Code rules of `CLAUDE.md` (Javadoc, complexity, no `Optional` field or parameter, records, `core` pure Java with tests). `./gradlew build` and `./gradlew codeQuality` green.

## Review Focus

1. **An old world with tops and subs:** they load, go silent, and the tester says "No amp" → GameTest in Task 7.
2. **A gain set to off, or an amp switched off while playing:** its speakers stop at once, nothing crashes on the client (no output with an infinite gain sent) → tests in Tasks 4 and 6.
3. **An amp in an unloaded chunk mid-system:** the flow still uses its saved settings → JUnit in Task 3 (codec) and Task 2 (flow reads only the graph).
4. **Two speakers touching but behind different gains:** they must not merge into one group playing one gain → JUnit in Task 4.
5. **A forged settings packet** (far block, not an amp, out-of-range gain): ignored or clamped on the server → GameTest in Task 6.

---

### Task 1: Amp values and the third device variant

**Files:**
- Create: `src/main/java/com/ravecraft/mod/core/amp/AmpModel.java`, `AmpMode.java`, `AmpSettings.java`
- Modify: `core/speaker/SpeakerKind.java` (add `passive()`), `core/cable/Device.java` (add `Amplifier`), `core/cable/ConnectRules.java` (speaker count)
- Test: `src/test/java/com/ravecraft/mod/core/amp/AmpSettingsTest.java`, `core/cable/DeviceTest.java`, `core/cable/CableGraphTest.java`

**Interfaces:**
- Produces:
  - `enum AmpModel { COMPACT("compact_amplifier", 400), TOURING("touring_amplifier", 1000) }` with `String id()`, `int watts()`, `int bridgedWatts()` (twice `watts()`)
  - `enum AmpMode { STEREO("stereo"), PARALLEL("parallel"), BRIDGED("bridged") }` with `String id()`
  - `record AmpSettings(boolean on, AmpMode mode, int gainA, int gainB)`: `MIN_GAIN = -30`, `GAIN_OFF = -31`, `MAX_GAIN = 0`, `DEFAULT = (true, STEREO, 0, 0)`; the compact constructor clamps both gains into `[GAIN_OFF, MAX_GAIN]`; `double decibels(int gain)` (static: `NEGATIVE_INFINITY` for `GAIN_OFF`, else the value); `withOn`, `withMode`, `withGainA`, `withGainB`
  - `SpeakerKind.passive()`: true for the four party tops and subs
  - `record Device.Amplifier(AmpModel model, Facing4 facing, AmpSettings settings) implements Device`: `sockets() == 4`, `kind()` empty, `powered()` = `settings.on()`, `withPowered` changes `on`; factory `Device.amplifier(AmpModel, Facing4, AmpSettings)`; `boolean isAmplifier()` default on `Device`
  - `ConnectRules`: `maxSpeakers` counts devices whose `kind()` is present (amps and the player are not counted)

- [ ] **Step 1: Write the failing tests**

```java
@Test void gainsAreClamped() {
    assertEquals(AmpSettings.GAIN_OFF, new AmpSettings(true, AmpMode.STEREO, -99, 0).gainA());
    assertEquals(0, new AmpSettings(true, AmpMode.STEREO, 0, 12).gainB());
}
@Test void offIsSilent() {
    assertEquals(Double.NEGATIVE_INFINITY, AmpSettings.decibels(AmpSettings.GAIN_OFF));
    assertEquals(-30.0, AmpSettings.decibels(-30));
}
@Test void bridgedDoublesTheWatts() { assertEquals(2000, AmpModel.TOURING.bridgedWatts()); }
@Test void anAmpHasFourSockets() {           // DeviceTest
    Device amp = Device.amplifier(AmpModel.COMPACT, Facing4.NORTH, AmpSettings.DEFAULT);
    assertEquals(4, amp.sockets());
    assertTrue(amp.isAmplifier());
    assertFalse(amp.withPowered(false).powered());
}
@Test void onlyPartyTopsAndSubsArePassive() {
    assertEquals(Set.of(RUBBER_TOP, RUBBER_SUB, MOLDED_TOP, MOLDED_SUB),
        EnumSet.allOf(SpeakerKind.class).stream().filter(SpeakerKind::passive).collect(toSet()));
}
@Test void ampsAreOutsideTheSpeakerLimit() { // CableGraphTest, LIMITS.maxSpeakers() == 3
    link(0, 0, player(), 2, 0, amp());
    link(2, 2, amp(), 4, 0, top()); link(4, 1, top(), 6, 0, top());
    assertEquals(ConnectResult.CONNECTED, link(6, 1, top(), 8, 0, top()));
}
```

- [ ] **Step 2: Run them to see them fail**

Run: `./gradlew test --tests "*AmpSettingsTest" --tests "*DeviceTest" --tests "*CableGraphTest"`
Expected: FAIL, compilation errors (`AmpSettings`, `Device.amplifier` not defined).

- [ ] **Step 3: Implement the types above**

Every `switch` over `Device` (e.g. `SocketSpots.of`, `CableGraphCodec`) must compile: give the amp the media player's spots for now (Task 5 sets the real ones) and leave the codec for Task 3 (an amp cannot be placed yet).

- [ ] **Step 4: Run the whole suite**

Run: `./gradlew test`
Expected: PASS.

- [ ] **Step 5: Commit** — `git commit -m "Add the amplifier device and its settings"`

---

### Task 2: The signal carries a level and a gain; muted speakers say why

**Files:**
- Create: `src/main/java/com/ravecraft/mod/core/cable/Mute.java`
- Modify: `core/cable/SignalFlow.java`, `Flow.java`, `Fed.java`
- Test: `src/test/java/com/ravecraft/mod/core/cable/SignalFlowTest.java`

**Interfaces:**
- Consumes: `Device.Amplifier`, `AmpSettings`, `SpeakerKind.passive()` (Task 1).
- Produces:
  - `enum Mute { NONE, NO_AMP, ON_AMP, FED_TWICE, AMP_OFF, NO_PLAYER }` with `String id()` (`"none"`, `"no_amp"`, `"on_amp"`, `"fed_twice"`, `"amp_off"`, `"no_player"`)
  - `record Fed(DevicePos pos, int output, int step, double gainDb)`
  - `record Flow(List<Fed> fed, Map<DevicePos, Mute> muted)`; `fedTwice()` is removed; `output(int)`, `speakers()` unchanged; `Mute mute(DevicePos pos)` → `NONE` if fed, its reason if muted, `NO_PLAYER` otherwise; `Set<DevicePos> ampsWithSignal(int input)` → amps whose given input (0 = A, 1 = B) received `LINE`
  - `SignalFlow.from(store, player)`: a player that is off feeds nothing (every speaker is then `NO_PLAYER`)

Walk rules (spec §4.2–4.3). An arrival carries `(socket, level, output, step, gainDb)`; levels are `LINE`, `POWER` and `OFF` (signal behind a switched-off amp). Each socket is entered once.
- Player: stop.
- Speaker: sounds if (active and `LINE`) or (passive and `POWER`) → `fed` with `gainDb`; else muted `NO_AMP` (passive, `LINE`), `ON_AMP` (active, `POWER`), `AMP_OFF` (`OFF`). Reached by its other socket too → `FED_TWICE`, which wins over every other reason and removes it from `fed`. In all cases the same signal goes on through the other socket with `step + 1`.
- Amp, arrival on socket 2 or 3, or with level `POWER` or `OFF`: stop.
- Amp, arrival on input A (0) or B (1) with `LINE`: record the input in `ampsWithSignal`; emit by the outputs of the mode — stereo: in A → out A (gain A), in B → out B (gain B); parallel: in A → out A (gain A) and out B (gain B), in B → nothing; bridged: in A → out A (gain A), in B → nothing. Emitted level is `POWER` if the amp is on, `OFF` if not; `gainDb` adds `AmpSettings.decibels(gain)`; `step` and `output` unchanged.
- Unknown device: a two-socket active speaker passing the signal through (as in PR 1).

- [ ] **Step 1: Write the failing tests** (helpers `amp(x, settings)`, `top(x)` = passive rubber top, `bookshelf(x)` = active)

```java
@Test void aPassiveTopOnThePlayerHasNoAmp()     // player.0 → top
    { assertEquals(Mute.NO_AMP, flow().mute(at(2))); }
@Test void aPassiveTopBehindAnAmpSounds()        // player.0 → amp.0, amp.2 → top
    { assertEquals(List.of(new Fed(at(4), 0, 1, 0.0)), flow().fed()); }
@Test void anActiveSpeakerOnAnAmpIsMuted()       // player.0 → amp.0, amp.2 → bookshelf
    { assertEquals(Mute.ON_AMP, flow().mute(at(4))); }
@Test void aSwitchedOffAmpMutesItsSpeakers()    // same as aPassiveTop…, amp off
    { assertEquals(Mute.AMP_OFF, flow().mute(at(4))); }
@Test void aSwitchedOffPlayerFeedsNothing()     { assertEquals(Mute.NO_PLAYER, flow().mute(at(4))); }
@Test void stereoKeepsTheSides() {               // player.0 → amp.0, player.1 → amp.1, amp.2 → top 4, amp.3 → top 6
    assertEquals(List.of(at(4)), flow().output(0)); assertEquals(List.of(at(6)), flow().output(1));
}
@Test void parallelSendsInputAToBothOutputs() {  // same wiring, PARALLEL, gainB = -6
    assertEquals(List.of(new Fed(at(4), 0, 1, 0.0), new Fed(at(6), 0, 1, -6.0)), flow().fed());
}
@Test void bridgedUsesOutputAOnly()              // same wiring, BRIDGED
    { assertEquals(List.of(at(4)), flow().speakers()); assertEquals(Mute.NO_PLAYER, flow().mute(at(6))); }
@Test void theGainFollowsTheChain()              // player.0 → amp(gainA -6).0, amp.2 → top 4 → top 6
    { assertEquals(List.of(new Fed(at(4), 0, 1, -6.0), new Fed(at(6), 0, 2, -6.0)), flow().fed()); }
@Test void theStepIgnoresAmps()                  // player.0 → bookshelf 2 (sounds, LINE goes on) → amp 4 input A, amp.2 → top 6
    { assertEquals(List.of(new Fed(at(2), 0, 1, 0.0), new Fed(at(6), 0, 2, 0.0)), flow().fed()); }
@Test void aSubBehindAnAmpSounds()               // player.0 → amp.0, amp.2 → rubber sub
    { assertEquals(List.of(at(4)), flow().output(0)); }
@Test void fedTwiceWinsOverOtherReasons()        // loop player.0 → top 2 → top 4 → player.1 (passive, no amp)
    { assertEquals(Mute.FED_TWICE, flow().mute(at(2))); }
@Test void anOffGainStillSounds()                // gainA = GAIN_OFF
    { assertEquals(Double.NEGATIVE_INFINITY, flow().fed().get(0).gainDb()); }
@Test void theAmpInputLightsItsSignal()          { assertEquals(Set.of(at(2)), flow().ampsWithSignal(0)); }
```
Keep the PR 1 tests (with active speakers, e.g. the bookshelf) and update `fedTwice()` to `mute(...) == FED_TWICE`.

- [ ] **Step 2: Run them to see them fail** — `./gradlew test --tests "*SignalFlowTest"`; Expected: FAIL, compilation errors.
- [ ] **Step 3: Implement the walk above** — keep each method under the complexity limits: one method per kind of device arrived at, the mode table as a `switch` on `AmpMode`.
- [ ] **Step 4: Run the whole suite** — `./gradlew test runGameTest`; Expected: FAIL only where tops and subs are now passive (game tests and JUnit that expect a top on the player to sound). Switch those fixtures to an active speaker (`BOOKSHELF`) or put an amp in front; ledger each changed fixture. Then PASS.
- [ ] **Step 5: Commit** — `git commit -m "Carry level and gain along the signal and name why a speaker is muted"`

---

### Task 3: Saving and sending an amplifier device

**Files:**
- Modify: `world/cable/CableCodecs.java` (codecs `AMP_MODEL`, `AMP_MODE`, `AMP_SETTINGS`), `world/cable/CableGraphCodec.java` (`PLACED`)
- Test: `src/test/java/com/ravecraft/mod/world/cable/CableCodecsTest.java`

**Interfaces:**
- Produces: `CableCodecs.AMP_SETTINGS` (`Codec<AmpSettings>`, fields `on`, `mode`, `gain_a`, `gain_b`, all optional with `DEFAULT`'s values) reused by Task 5 for the block entity and the item component. A saved amp writes `facing`, `powered`, and an `amplifier` object `{model, mode, gain_a, gain_b}`; a device without `amplifier` reads as before.

- [ ] **Step 1: Write the failing tests** — `anAmplifierSurvivesARoundTrip` (amp COMPACT, PARALLEL, −6/−31, off: read back equal); `savedDevicesKeepTheirFormat` stays green unchanged.
- [ ] **Step 2: Run** — `./gradlew test --tests "*CableCodecsTest"`; Expected: FAIL (amp read back as a player).
- [ ] **Step 3: Implement** the optional `amplifier` field; an unknown model drops the device like an unknown `kind`.
- [ ] **Step 4: Run** — same command; Expected: PASS.
- [ ] **Step 5: Commit** — `git commit -m "Save amplifier devices with their settings"`

---

### Task 4: Stream outputs carry their gain

**Files:**
- Modify: `world/cable/CableNetwork.java` (`loadedSpeakers` → `SocketSpeaker(pos, socket, gainDb)`), `world/cable/SocketSpeaker.java`, `world/audio/SpeakerOutput.java`, `world/audio/PlayerOutputs.java`, `world/audio/StreamOutputsNotice.java` (`Output`), `world/audio/StreamOutputNotices.java`, `network/payload/StreamOutputsPayload.java` (`OUTPUT_CODEC` + `FLOAT` gain), `core/cable/SpeakerPlace.java`, `core/acoustics/radiation/SpeakerGroups.java` (join only same gain), client `audio/render/LinkedGroup.java`, `RenderSession.java`/`RenderOutput.java` (volume)
- Test: `src/test/java/com/ravecraft/mod/core/acoustics/radiation/SpeakerGroupsTest.java`

**Interfaces:**
- Consumes: `Fed.gainDb()` (Task 2).
- Produces: `SpeakerPlace(DevicePos pos, SpeakerKind kind, OutputChannel channel, double gainDb)`; `SpeakerOutput` and `StreamOutputsNotice.Output` gain `double gainDb` (`0` for a lone speaker). `PlayerOutputs.load` **leaves out** outputs whose gain is `NEGATIVE_INFINITY`. The client multiplies the output's volume by `Decibels.toAmplitude(gainDb)` where it sets `volume = hostVolume` (`RenderOutput.place`), so the gain lowers both loudness and range like the player's volume.

- [ ] **Step 1: Write the failing test** — `SpeakerGroupsTest.differentGainsDoNotJoin`: two touching tops, same channel, gains 0 and −6 → two groups; same gain → one group.
- [ ] **Step 2: Run** — `./gradlew test --tests "*SpeakerGroupsTest"`; Expected: FAIL (compilation).
- [ ] **Step 3: Implement** the chain above; update every `new SpeakerPlace(`/`new SpeakerOutput(`/`new Output(` caller (`grep -rn` them).
- [ ] **Step 4: Run** — `./gradlew test`; Expected: PASS.
- [ ] **Step 5: Commit** — `git commit -m "Send each stream output with its amplifier gain"`

---

### Task 5: Visual proposals (user gate)

**Files:** `art/proposals/amplifier/` (not committed), then `art/models/compact_amplifier.bbmodel`, `touring_amplifier.bbmodel`, `tools/textures/gen_textures.py`

- [ ] **Step 1:** Extract the closest vanilla references (e.g. `jukebox`, `note_block`, `crafter`, `iron_block`, `comparator` items), measure tones.
- [ ] **Step 2:** Render 4 proposals of each amp model (rack face with two gain knobs, power LED, two signal LEDs; back with 4 sockets marked A/B in/out like the player's L/R), 4 icons for `passive_crossover`, and 4 tester colours for amp boxes; show them side by side to the user.
- [ ] **Step 3:** **Stop until the user picks.** Ledger the choices.
- [ ] **Step 4:** Build the chosen models and textures (generator functions, `preview.png` checked), with `powered`, `signal_a`, `signal_b` LED variants; note the 4 socket positions in pixels for `SocketSpots`.

---

### Task 6: The amplifier blocks, their screen and the crossover

**Files:**
- Create: `block/AmplifierBlock.java` (waterlogged, facing, states `powered`, `signal_a`, `signal_b`), `blockentity/AmplifierBlockEntity.java` (implements `CableDevice`), `block/AmplifierScreens.java` (functional interface, like `SpeakerScreens`), `network/payload/AmplifierSettingsPayload.java` (C→S `BlockPos pos, AmpSettings settings`), client `client/screen/AmplifierScreen.java`
- Modify: `registry/ModBlocks` (`COMPACT_AMPLIFIER`, `TOURING_AMPLIFIER`), `ModBlockEntities`, `ModItems` (`PASSIVE_CROSSOVER`), `ModDataComponents` (`AMP_SETTINGS`, codec from Task 3), `ModCreativeTabs`, `world/cable/CableDevices.java` (add `updated(BlockPos, Device)`), `core/cable/SocketSpots.java` (4 amp spots), `network/NetworkServer.java` (handler), `client/LocalClientSide.java` (screen opener), datagen (models, loot, `mineable/pickaxe`, recipes from Global Constraints, tops and subs with the crossover), `lang/en_us.json`, `fr_fr.json`, tooltips (watts, "Passive: plug it behind an amp" / "Passive : à brancher derrière un ampli", "Active")
- Test: `src/gametest/java/com/ravecraft/mod/gametest/AmplifierGameTest.java` (declared in `src/gametest/resources/fabric.mod.json`), `ConventionTagsTest`, recipe GameTests

**Interfaces:**
- Consumes: `Device.amplifier`, `AmpSettings`, `CableCodecs.AMP_SETTINGS`.
- Produces: `AmplifierBlockEntity.settings()` / `apply(AmpSettings)`; `apply` stores, `setChanged`, updates the block state `powered`, and calls `CableNetwork.get(level).devices().updated(pos, device)`, which replaces the graph's device and refreshes its system (lights, outputs re-sent) like `powered(...)` does today.
- Server handler: ignore the payload unless the block entity at `pos` is an amp and the player can reach it (`Player.canInteractWithBlock(pos, 1.0)`, check it exists); the settings are re-clamped by the record.
- Right-click without a cable opens the screen (sneak + cable keeps the cable gestures, as on the media player). Screen: on/off button, two sliders `off, −30 … 0 dB`, three mode buttons with tooltips; each change sends the payload.

- [ ] **Step 1: Write the failing GameTests** — `settingsSurviveBreaking` (place, apply PARALLEL −6/−12, break, the drop's `AMP_SETTINGS` equal, placing it back restores them); `aForgedPacketFromAfarIsIgnored`; `aRecipeMakesEachAmp` and `theTopNeedsTheCrossover` (in the existing recipe GameTest class).
- [ ] **Step 2: Run** — `./gradlew runGameTest`; Expected: FAIL (compilation).
- [ ] **Step 3: Implement** the files above; translations for blocks, item, screen, modes, tooltips.
- [ ] **Step 4: Run** — `./gradlew build`; Expected: PASS.
- [ ] **Step 5: Check in game** with `runClient` that both amps render as chosen and cables plug into the 4 sockets at the right spots; then commit — `git commit -m "Add the compact and touring amplifiers and the passive crossover"`

---

### Task 7: LEDs and sound follow the flow and the playback

**Files:**
- Modify: `world/cable/CableChanges.java` (`refreshSystem`: a speaker's `lit` only when it is in `flow.fed()`; an amp's `signal_a`/`signal_b` on when `flow.ampsWithSignal(0/1)` holds it **and** the system's media player is playing), `world/cable/CableDevices.java` (add `playing(BlockPos player, boolean playing)`: remembers which players play, in the server's cable state, and refreshes that player's system), `world/audio/PlayingSpeakers.java` or its caller (call `playing(pos, true)` when a session of a placed media player starts, `false` when it pauses, stops or its queue ends)

Signal LEDs follow the playback in progress (spec §5.2: "a media player that plays"), refreshed only on start/stop events, never per tick. A track change that stops and restarts within the same tick must not blink: set "playing" off only when the media player has no session left.
- Test: `src/gametest/java/com/ravecraft/mod/gametest/AmplifierGameTest.java`

- [ ] **Step 1: Write the failing GameTests** — `aTopOnThePlayerStaysDark` (powered player → top: `lit` false, no stream output for it); `aTopBehindAnAmpSounds` (player → amp → top: `lit` true, output present); `aHomeSpeakerOnAnAmpStaysDark`; `switchingTheAmpOffSilencesIt` (apply off: `lit` false, outputs re-sent without it); `theSignalLightFollowsThePlayback` (player → amp: `signal_a` off while stopped, on once a track plays, off after stop); `anOldWorldGoesQuiet` (decode a saved graph player → top in today's format: the top is muted `NO_AMP`).
- [ ] **Step 2: Run** — `./gradlew runGameTest`; Expected: FAIL on the `lit` assertions.
- [ ] **Step 3: Implement** — one `flow(player)` per refreshed system.
- [ ] **Step 4: Run** — `./gradlew build`; Expected: PASS.
- [ ] **Step 5: Commit** — `git commit -m "Light only the speakers that sound and the amp inputs that get a signal"`

---

### Task 8: The network tester shows amps and why a speaker is silent

**Files:**
- Modify: `core/cable/NetworkSnapshot.java` (`Node` gains `Mute mute`; `Summary` gains `int amps`, `int muted`), `NetworkPalette.java` (amp colour chosen in Task 5; muted speaker `RED`), `NetworkSummaryText.java` (amps and muted counts), `network/payload/NetworkViewPayload.java` (`Entry` gains `boolean amp`, `int mute` ordinal; summary fields), client `render/NetworkDeviceGizmos.java` (filled amp boxes, red muted boxes, reason in the label), lang (`hud.ravecraft.network.amps`, `.muted`, `hud.ravecraft.network.mute.no_amp` "No amp"/"Pas d'ampli", `.on_amp` "Active behind an amp"/"Active derrière un ampli", `.fed_twice` "Fed twice"/"Alimentée deux fois", `.amp_off` "Amp off"/"Ampli éteint", `.no_player` "No player"/"Pas de lecteur")
- Test: `src/test/java/com/ravecraft/mod/core/cable/NetworkSnapshotTest.java`, `NetworkSummaryTextTest.java`

- [ ] **Step 1: Write the failing tests** — `aTopWithoutAmpIsMutedNoAmp` (node mute `NO_AMP`, rank `NO_RANK`); `ampsDoNotTakeARank` (player → amp → two tops: ranks 1 and 2, amp `NO_RANK`, place `G·1`, `G·2`); `parallelOutputBCarriesTheLetterOfInputA` (place output 1 for both tops); summary counts amps and muted speakers.
- [ ] **Step 2: Run** — `./gradlew test --tests "*NetworkSnapshotTest" --tests "*NetworkSummaryTextTest"`; Expected: FAIL (compilation).
- [ ] **Step 3: Implement** — ranks and places from `flow.fed()` only; mute from `flow.mute(pos)` for every speaker node.
- [ ] **Step 4: Run** — `./gradlew build`; Expected: PASS.
- [ ] **Step 5: Commit** — `git commit -m "Show amps and the reason a speaker is silent in the network tester"`

---

### Task 9: Docs, code rules and PR

- [ ] **Step 1:** `./gradlew codeQuality` green (fix the code, never by exception).
- [ ] **Step 2:** `docs/SPEC.md`: tick the `feat/amplifier` line with what was done and the in-game checks left; add to the release notes draft that **party tops and subs need an amp from now on**.
- [ ] **Step 3:** Ask the user to check in game: player → amp → two tops and a sub in stereo; the three modes; the gains; the amp off; a top directly on the player; a home speaker on an amp; an old world.
- [ ] **Step 4:** Push and open the PR only after the user says yes. Title `Add the amplifiers and make party tops and subs passive`.
