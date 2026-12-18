# Digital Effects Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Give each digital mixer block two effects, a reverb or a delay with a tapped tempo, that any voie can feed and that come back into the Master and the Aux.

**Architecture:** Each block saves its two effects; a voie saves one send per effect of the table, and an Aux one return per effect. On the audio thread every output runs its own copy of the effects it returns, fed by its own crossings. The analog mixer's reverb becomes one such effect, so both models share one path. The server already sends a table's blocks with a Matrix path; it now does so with every path, because any block may hold an effect.

**Tech Stack:** Java 25, Fabric (Minecraft 26.3, Mojang names), JUnit 5, Fabric GameTests.

**Spec:** [docs/superpowers/specs/2026-12-14-mixing-console-design.md](../specs/2026-12-14-mixing-console-design.md), §3.1, §4.1, §4.2, §6, §7, §8 and §9 (« Écran de la console numérique choisi »).

## Global Constraints

- Branch `feat/digital-effects`, cut from `feat/digital-outputs`. Commits in English, imperative, **no Claude attribution**. Never push without the user's yes.
- `core` stays pure Java, and each new `core` class has its JUnit test. `world`, `block` and `blockentity` never import `network`.
- Checkstyle, PMD and ArchUnit pass. Done only when `./gradlew build` and `./gradlew codeQuality` are green.
- Translations in `en_us.json` **and** `fr_fr.json`.
- The audio thread never allocates per block. An effect's buffers are made once, the first time something is sent to it.
- A screen shows real values only.
- The window's look is chosen: `pages_final.png` (`pages2.py`). What it lacks is in `pages_effects.png` (`pages3.py`): the « Retours » page and the full-size sends. Both are in `art/proposals/digital-mixer/` of the main checkout, never committed. Their coordinates are the reference.
- The analog mixer must look and sound as before.

**Values and rules the spec leaves open, fixed here:**

| Setting | Range | Fresh |
|---|---|---|
| Effect | reverb or delay | the first of a block is a reverb, the second a delay |
| Reverb | room, hall, plate | room |
| Delay time | 20 to 2000 ms | 375 ms |
| Delay repeats | 0 to 90 %, by 1 | 40 % |
| Return into the Master | `DbStep` | 0 dB |
| Return into each Aux | `DbStep` | off |
| A voie's send to each effect | `DbStep` | off |

- Effects are numbered left to right, block by block: 16 at most for a table of 8 blocks. Sends and returns follow their effect's block when the table changes, as the Aux sends do.
- A send leaves after the mute and the fader, the balance aside. An Aux is mono, so it gets half of each side of a stereo voie, as its dry sends do.
- Order on an output: sum and fader → effect returns → equalizer → limiter → meter. A Matrix gets the effects through the outputs it takes.
- The return is applied before the effect, as today: closing a send or a return lets the tail die out.
- Delay: the first echo comes one time later at full level, and each next one is the last × repeats.
- Tap: the time is the mean of the last 4 gaps between presses. More than 2000 ms after the last press, the count starts again. One press alone changes nothing.
- The digital mixer no longer reads the single reverb (`rev`, `reverb`, `return`), which stays the analog one's. No release had it, so nothing is converted: a test world's digital table goes back to its sends off.

**Left to a later PR:** DCA and scenes (`feat/digital-scenes`).

## Review Focus

1. **A block added on the left, or a table split, with effects in use:** sends, returns and playing tails stay with their effect. Pinned by `MixerSettingsGameTest.effectSendsFollowTheirBlock` (Task 1) and `EffectRackTest.aTailFollowsItsEffect` (Task 3).
2. **Turning the delay's time, or tapping, while music plays:** no click. Pinned by `DelayLineTest.aNewTimeCrossfades` (Task 2).
3. **Switching an effect from reverb to delay while its tail rings, or breaking its block:** the tail fades, no click, and nothing old comes back on switching again. Pinned by `EffectRackTest.aNewKindFadesTheOldOne` and `aGoneEffectFadesOut` (Task 3).
4. **An effect returned into an Aux whose dry sends are all off:** the Aux plays the effect alone. Pinned by `TableEffectsTest.anAuxPlaysAnEffectAlone` (Task 3).
5. **A table half out of the loaded chunks:** the effects of the loaded blocks keep their numbers. Pinned by `EffectReturnsTest.aMissingBlockKeepsItsPlaces` (Task 3).

---

### Task 1: Settings of the effects

**Files:**
- Create in `src/main/java/com/ravecraft/mod/core/mixer/`: `EffectKind.java`, `EffectSettings.java`
- Modify: `core/cable/MixerModel.java`, `core/mixer/VoieSettings.java`, `AuxSettings.java`, `MixerSettings.java`, `AuxSeats.java`, `LogSteps.java`, `world/cable/MixerCodecs.java`, `blockentity/MixerBlockEntity.java` (`reseat`)
- Modify every caller of the changed constructors and of `AuxSeats.remap`
- Test: `EffectSettingsTest` (new), `MixerSettingsTest`, `AuxSeatsTest`, `LogStepsTest`, `MixerModelTest`, `MixerCodecsTest`, `MixerSettingsGameTest`

**Interfaces (all produced):**
- `enum EffectKind { REVERB, DELAY }`, with `id()`, `byId(String)`, `byIndex(int)` as in `ReverbType`; an unknown one reads as `REVERB`
- `record EffectSettings(EffectKind kind, ReverbType reverb, int timeMs, int repeats, int returnDb)`: clamps, one `with…` per field, `static EffectSettings fresh(int slot)`, constants `MIN_TIME`, `MAX_TIME`, `MAX_REPEATS`
- `int MixerModel.effects()`: 0 for `ANALOG`, 2 for `DIGITAL`
- `VoieSettings` gets a 12th component, `List<Integer> effectDb`; `AuxSettings` a 4th, `List<Integer> effectDb`. Both are always `VoieSettings.MAX_EFFECTS` (16) long, padded with `DbStep.OFF`, with `withEffect(int effect, int db)` and `withEffects(List<Integer>)`
- `MixerSettings` gets a 5th component, `List<EffectSettings> effects`, with `withEffect(int, EffectSettings)`. `fit(DIGITAL)` gives 2, a missing one being `fresh(slot)`; `fit(ANALOG)` gives none and turns every `effectDb` off
- `AuxSeats.remap(List<Integer> levels, Seat seat, Map<Seat, Integer> newIndex, int perBlock)`: same signature, but the result is as long as `levels`
- `LogSteps.TIME`: 20 to 2000 ms, 96 steps, 375 marked

- [ ] **Step 1: Write the failing tests.**
  - `EffectSettingsTest`: `clampsEveryField` (both ends of the table above); `aBlockStartsWithAReverbAndADelay`.
  - `MixerSettingsTest.fitGivesEachModelItsEffects`: one saved effect on `DIGITAL` is kept and completed by `fresh(1)`; on `ANALOG`, no effect, and a voie and an Aux with `withEffect(3, -6)` read off.
  - `AuxSeatsTest.effectsMoveTwoByTwo`: 16 levels, effects 1 and 2 of block 0 at −4 and −8, block 0 becomes block 1 → indices 2 and 3 hold −4 and −8, the rest is off. Existing cases pass lists of 8.
  - `LogStepsTest`: `TIME.value(TIME.step(375))` is 375, and both ends are exact.
  - `MixerCodecsTest`: `effectsRoundTrip` (every field changed, through `SETTINGS` and `SETTINGS_STREAM`); `anOldSaveReadsWithFreshEffects` (no effect keys, then `fit(DIGITAL)`).
  - `MixerSettingsGameTest.effectSendsFollowTheirBlock`: two digital blocks; on the right one, voie 1 sends −6 to effect 3 and its Aux returns effect 4 at −9. A third block joins on the left → the same sends read −6 on effect 5 and −9 on effect 6, and effects 3 and 4 read off.
- [ ] **Step 2:** Run `./gradlew test --tests '*core.mixer*' --tests '*MixerCodecsTest' </dev/null`. Expected: it fails to compile on `EffectSettings`.
- [ ] **Step 3: Implement.** Every new field is `optionalFieldOf`, under the key `effects` in the voie, the Aux and the block. `reseat` renumbers `effectDb` of the voies and of the Aux with `model().effects()`, and leaves them alone on the analog model, which has none.
- [ ] **Step 4:** Run the same command, then `./gradlew runGameTest </dev/null`. Expected: PASS for both.
- [ ] **Step 5:** Commit: `Add the digital effects' settings`.

### Task 2: The delay and the tapped tempo

**Files:**
- Create: `core/audio/mix/DelayLine.java`, `core/mixer/TapTempo.java`
- Test: `DelayLineTest`, `TapTempoTest`

**Interfaces (produced):**
- `DelayLine(double sampleRate)`: `void process(float[] in, float[] out, int count, int timeMs, int repeats)`, `out` holding the echoes only, and `void clear()`
- `TapTempo`: `OptionalInt tap(long nowMs)`, the time to set, within `EffectSettings`' range, or empty after a first press

**How it works:** one ring buffer of `MAX_TIME`, written with the input plus `out × repeats / 100`. When `timeMs` differs from the last block's, the output glides in a straight line from the old read position to the new one over the block. Values under 1e-20 are flushed to 0, as in `MixerReverb`.

- [ ] **Step 1: Write the failing tests.**
  - `DelayLineTest` (48 kHz, blocks of 4800):
    - `echoesFallByTheRepeats`: an impulse of 1, 100 ms, 50 % → 1, 0.5 and 0.25 at samples 4800, 9600 and 14400, and 0 elsewhere;
    - `noRepeatsGiveOneEcho`;
    - `theShortestTimeFitsInsideABlock`: 20 ms, 50 % → 1 and 0.5 at samples 960 and 1920 of the same block;
    - `aNewTimeCrossfades`: a 100 Hz sine of 0.5, no repeats, 200 ms then 310 ms → no step between two output samples above 0.02;
    - `repeatsNeverGrow`: 20 s of full-scale noise at 90 % stays under 10.01;
    - `clearForgets`.
  - `TapTempoTest`: `onePressSetsNothing`; `theMeanOfTheLastFourGaps` (gaps 1000, 500, 500, 500, 500 → 500); `aLongPauseStartsAgain` (a gap of 2001 → empty, then a gap of 300 → 300); `aFastDoubleClickIsClamped` (gap 5 → 20).
- [ ] **Step 2:** Run `./gradlew test --tests '*DelayLine*' --tests '*TapTempo*' </dev/null`. Expected: it fails to compile on `DelayLine`.
- [ ] **Step 3: Implement.**
- [ ] **Step 4:** Run the same command. Expected: PASS.
- [ ] **Step 5:** Commit: `Add the delay line and the tap tempo`.

### Task 3: Every output runs its effects

**Files:**
- Create in `core/audio/mix/`: `EffectReturn.java`, `EffectReturns.java`, `EffectRender.java`, `EffectRack.java`
- Modify: `BusRender.java`, `StripRender.java`, `HopGain.java`, `HopSettings.java`, `MixerReverb.java` (`clear()`), `TableMix.java` (`Input`)
- Modify the implementers of `Input`: client `MixSessions.java`, which returns null until Task 4, and test `MixRig.java`
- Test: `EffectReturnsTest`, `EffectRackTest`, `TableEffectsTest` (new), `HopGainTest`, `AirHop`

**Interfaces:**
- Consumes: `EffectSettings`, `effectDb` (Task 1), `DelayLine` (Task 2).
- Produces:
  - `record EffectReturn(DevicePos block, int slot, EffectSettings effect, int returnDb)`: an effect as one output returns it
  - `EffectReturns.of(Hop tap, List<DevicePos> table, Function<DevicePos, MixerSettings> at)` → `List<EffectReturn>`, all the table's effects in order. `returnDb` is the effect's own for the Master, and the Aux's `effectDb` for an Aux
  - `EffectReturns.analog(DevicePos master, HopOut out, MasterSettings settings)` → one reverb, off in an Aux. `of` uses it when no block of the table has effects. When only some have none (not loaded), each of those keeps 2 places, returned off
  - `TableMix.Input.effects(BusKey key)` → `@Nullable List<EffectReturn>`, null keeps the last ones
  - `HopSettings` gets a 4th component, `List<Integer> effectDb`: what the voie sends to each effect. The 3-argument constructor stays, for an analog table: `List.of(voie.revDb())`
  - `HopGain.effect(HopSettings with, Hop hop, int effect, int returnDb)` replaces `reverb`: fader × send × return × the output's level, × ½ into an Aux unless `monoCopy`; 0 when muted or past the end of `effectDb`
  - `EffectRack(double sampleRate, int blockSamples, boolean right)`: `void begin(@Nullable List<EffectReturn> returns)`, `int size()`, `int returnDb(int effect)`, `float[] send(int effect)`, `void addTo(float[] sum)`
  - `StripRender.render(long block, TableMix.Input input, float[] bus, EffectRack effects)`

**How it works**, the part the signatures do not say:
- `BusRender` holds one rack, null for a Matrix, in place of its reverb, `send`, `wet` and `type`. Each block: `begin`, then the strips, then `addTo`, then the equalizer.
- A strip has one `GainRamp` per effect, its array growing with the table. It skips an effect whose target and ramp are both 0.
- The rack keys its `EffectRender`s by block and slot, so a renumbered effect keeps its tail. One that left plays one last block, fading to 0. `begin` does nothing when it gets an equal list.
- `EffectRender` makes its `MixerReverb` or its `DelayLine` the first time its send is not silent. On a change of kind, the old one fades out over one block, then is cleared.
- It sleeps once its send and its output have both stayed under 1e-6 for longer than `MAX_TIME`. It then clears its buffers and costs nothing. This replaces the `shortcut:` comment of `BusRender.addReverb`.
- A renumbering reaches the settings and the paths a tick apart: a send may feed its neighbour for that tick. Comment it as a `shortcut:`.

- [ ] **Step 1: Write the failing tests.**
  - `EffectReturnsTest`: `numberedLeftToRight` (3 digital blocks → 6, blocks and slots in order); `anAuxReturnsItsOwnLevels`; `anAnalogTableHasItsReverb` (type and return of the Master; off for an Aux); `aMissingBlockKeepsItsPlaces` (the middle block reads `MixerSettings.DEFAULT` → 6 entries, the third and fourth off).
  - `EffectRackTest`: `aTailFollowsItsEffect` (the same delay moved from index 0 to 2 gives the same samples as one that stayed); `aNewKindFadesTheOldOne` (a delay fed a 100 Hz sine of 0.5, switched to reverb: no step above 0.02; switched back two blocks later, silent); `aGoneEffectFadesOut` (last sample of the last block is 0, then silence); `aSilentEffectSleepsThenWakesClean` (`size()` unchanged; after 3 s of silence an impulse sounds exactly as on a new rack).
  - `TableEffectsTest`, on `MixRig`, a constant or impulse stream:
    - `aDelayComesBackIntoTheMaster`: send −6 dB, return −6 dB, fader −6 dB → the first echo is the input × `DbStep.amplitude(-18)`, within 1e-5;
    - `anAuxPlaysAnEffectAlone`: dry send off, return 0 dB, a `monoCopy` voie → the same echo, nothing dry;
    - `aStereoVoieSendsHalfOfEachSideToAnAux`;
    - `twoVoiesShareOneEffect`: two impulses of 0.25 → an echo of 0.5;
    - `aMatrixPlaysTheEffectsOfItsSources`;
    - `theLimiterHoldsTheReturns`: an Aux with its dry send off, limiter at −20 dB, a constant echo of 0.5 → 0.1;
    - `muteStopsTheSendNotTheTail`.
  - `HopGainTest`: the `reverb` cases call `effect`, with the same expected values. The Aux case expects 0 from a return off.
  - `MixRig.effects` gives what a test set, else `EffectReturns.analog` of the settings of that bus. The existing `TableMixTest` cases stay as they are.
- [ ] **Step 2:** Run `./gradlew test --tests '*core.audio.mix*' </dev/null`. Expected: it fails to compile on `EffectReturn`.
- [ ] **Step 3: Implement.**
- [ ] **Step 4:** Run `./gradlew test </dev/null`. Expected: BUILD SUCCESSFUL, the analog reverb cases of `TableMixTest` (`aNewStreamKeepsTheReverbTail` and the comparisons with `AirSum`) untouched and passing.
- [ ] **Step 5:** Commit: `Run every output's effects`.

### Task 4: The client learns the effects of a table

**Files:**
- Modify: `core/cable/Hop.java`, `core/cable/MixPaths.java` (`cross`), `core/audio/mix/MixSignal.java` (`Feed`), `core/audio/mix/PflEntries.java`, client `audio/render/TableSettings.java`, `MixSessions.java`
- Test: `HopTest`, `MixPathsTest`, `MixSignalTest`, `PflEntriesTest`, `StreamOutputsPayloadTest`, `StreamOutputsGameTest`

**Interfaces:**
- Consumes: `EffectReturns.of`, `TableMix.Input.effects` (Task 3).
- Produces:
  - `Hop.table` is filled for every output. `MixPaths.cross` passes `route.table()` to all three kinds
  - `Hop Hop.bare()`: the hop without its table for the Master and an Aux; itself for a Matrix. `taps()` returns bare hops
  - `Feed`'s constructor makes the hops of its path bare, and `PflEntries` compares bare hops. A block added to a table then changes no signal, and nothing restarts
  - `TableSettings.effects(BusKey key)` → `@Nullable List<EffectReturn>`, read once per tick beside the Matrices, for the bus of every tap. `TableSettings.read(level, hop)` sets `effectDb`: the voie's when its block has effects, else its `revDb` alone

- [ ] **Step 1: Write the failing tests.**
  - `HopTest`: `bareForgetsTheTableButForAMatrix`; `tapsAreBare`.
  - `MixPathsTest.everyOutputKnowsItsTable`: 2 blocks → the Master, Aux and Matrix hops all list both, the Master last.
  - `MixSignalTest.aLargerTableIsTheSameSignal`: the same path with a table of 1 then 2 blocks → equal signals.
  - `PflEntriesTest.aLargerTableIsTheSameEntry`.
  - `StreamOutputsPayloadTest.theFullestPayloadFits`: 512 paths of 4 hops, tables of 8 blocks → the encoded payload is under 1 MiB (`1 << 20`).
  - `StreamOutputsGameTest`: the output of a speaker on a digital Master lists the two blocks of its table.
- [ ] **Step 2:** Run `./gradlew test --tests '*HopTest' --tests '*MixPathsTest' --tests '*MixSignalTest' --tests '*PflEntriesTest' --tests '*StreamOutputsPayloadTest' </dev/null`. Expected: it fails to compile on `bare`.
- [ ] **Step 3: Implement.** If the payload test fails, lower `MAX_PATHS` to the largest power of two that fits and record it as a ruling.
- [ ] **Step 4:** Run `./gradlew test runGameTest </dev/null`. Expected: PASS.
- [ ] **Step 5:** Commit: `Send the blocks of a table with every path`.

### Task 5: The window

**Files:**
- Create in client `screen/`: `ReturnsPage.java`, `EffectsView.java`, `EffectRow.java`
- Modify: `EffectsPage.java`, `SendsPage.java`, `StripPage.java`, `DigitalScreen.java`, `MixerTable.java`, `PageTarget.java`, `widget/MixerKnob.java`, `en_us.json`, `fr_fr.json`
- Test: `SocketsLangTest`

**Interfaces:**
- Consumes: Tasks 1 and 2.
- Produces:
  - `MixerTable`: `int effects()`, `EffectSettings effect(int)`, `void setEffect(int, EffectSettings)`
  - `PageTarget.effect(MixerTable, int effect)`
  - `EffectRow`: puts a table's effect knobs in a `PageKnobs`, shared by the sends and the returns
  - `EffectsView`: the pair shown and one `TapTempo` per side, held by `DigitalScreen` since the page is rebuilt on every outside change. It keeps the pair within the table, and changing pair forgets the taps
  - `void MixerKnob.show(int value)`: moves the knob without reporting a change
  - `StripPage.RETURNS`, for an Aux, after `LIMITER`

**Layout**, in page pixels (panel 295 × 98):
- **Effects page:** as `q_effects` of `pages2.py`, two effects side by side. The pager (« < », « 1 / 3 », « > ») shows only when the table has more than one block.
- « Reverb » and « Delay » are two toggles of which one is lit; pressing either sets the kind and rebuilds the page. « Tap » and the pager's arrows are vanilla `Button`s: they hold no state.
- Tap sets the time, then calls `show` on the time knob. The time text and the knob's tooltip read the saved time, since a tapped one falls between two steps.
- **Sends page:** Aux at y 18. Effects at y 58 on one row up to 8, else at y 44 and 70. Pitch 46, or 35 for both rows when either has more than 6.
- **Returns page:** effects at y 38 on one row up to 8, else at y 26 and 60. Same pitch rule.

| Key (`screen.ravecraft.mixer.` …) | English | French |
|---|---|---|
| `page.returns` | Returns | Retours |
| `label.effect` | FX %s | Eff %s |
| `label.reverb`, `label.delay` | Reverb, Delay | Réverb, Délai |
| `label.tap`, `label.time`, `label.repeats` | Tap, Time, Repeat | Tap, Temps, Répét. |
| `effect_send` | FX %s: %s | Eff %s : %s |
| `effect_send.hint` | How much of channel %s goes to this effect | Envoi de la voie %s vers cet effet |
| `effect_return` | FX %s return: %s | Retour eff %s : %s |
| `effect_return.hint` | How much of this effect the Master plays | Quantité de cet effet envoyée dans le Master |
| `effect_aux` | FX %s: %s | Eff %s : %s |
| `effect_aux.hint` | How much of this effect %s plays | Quantité de cet effet envoyée dans %s |
| `effect_reverb.hint`, `effect_delay.hint` | Makes this effect a reverb; a delay | Cet effet devient une réverbération ; un délai |
| `delay_time` | Time: %s | Temps : %s |
| `delay_time.hint` | Time between two echoes | Temps entre deux échos |
| `delay_repeats` | Repeats: %s %% | Répétitions : %s %% |
| `delay_repeats.hint` | What each echo keeps of the last one | Ce que chaque écho garde du précédent |
| `tap.hint` | Press in time with the music | Appuyer au rythme de la musique |

- [ ] **Step 1: Write the failing test.** Add these keys to `SocketsLangTest.everyMixerControlIsTranslated`, and `page.returns` to `TABS` (8 characters at most).
- [ ] **Step 2:** Run `./gradlew test --tests '*SocketsLangTest' </dev/null`. Expected: FAIL on `page.returns`.
- [ ] **Step 3: Implement.** `BusStrip.reverbType` and `reverbReturn`, and `VoieStrip.rev`, stay for the analog window; make private what only it still uses.
- [ ] **Step 4:** Run `./gradlew build codeQuality </dev/null`. Expected: BUILD SUCCESSFUL. `DigitalScreen` is near the 20-class limit: if it goes over, move the choice of the page into `StripSelection`.
- [ ] **Step 5:** Commit: `Show the digital mixer's effects`.

### Task 6: Documentation

**Files:** `docs/superpowers/specs/2026-12-14-mixing-console-design.md`, `docs/SPEC.md`

- [ ] **Step 1:** Spec §4.2: the values table and rules above, and the new order on an output. §9: the Aux's « Retours » page and the two rows of effects on « Envois ». `SPEC.md`: one line for `feat/digital-effects`, in French, after `feat/digital-outputs`.
- [ ] **Step 2:** Run `./gradlew build codeQuality </dev/null`. Expected: BUILD SUCCESSFUL, every JUnit test and GameTest passed.
- [ ] **Step 3:** Commit: `Document the digital mixer's effects`.

**To check in game** (the user's side): tap a tempo on a song and hear the echoes fall on the beat; an effect in an Aux only; turn the time knob while music plays; add a block on the left while a tail rings; the analog table's reverb, unchanged.
