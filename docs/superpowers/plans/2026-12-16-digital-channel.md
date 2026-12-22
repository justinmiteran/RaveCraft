# Digital Channel Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Give each voie of the digital mixer its own treatment (adjustable low cut, gate, compressor, 4-band parametric equalizer) and give the console its own window, with one page per treatment.

**Architecture:** A voie's digital settings are one nested record in `VoieSettings`, neutral on the analog mixer, so both mixers keep one audio path. The linear treatments stay in each crossing's `HopChain`. The gate and the compressor depend on the voie's whole signal, so one `SidechainRender` per voie measures the sum of everything that enters it, left and right together, and gives every crossing the same gain, sample by sample. The window is a new screen that shares its table, refresh and scaling code with the analog one.

**Tech Stack:** Java 25, Fabric (Minecraft 26.3, Mojang names), JUnit 5, Fabric GameTests.

**Spec:** [docs/superpowers/specs/2026-12-14-mixing-console-design.md](../specs/2026-12-14-mixing-console-design.md), §4.1, §5.1, §6, §7 and §9 (« Écran de la console numérique choisi »).

## Global Constraints

- Branch `feat/digital-channel`, cut from `feat/digital-block`. Commits in English, imperative, **no Claude attribution**. Never push without the user's yes.
- `core` stays pure Java, and each new `core` class has its JUnit test. `world`, `block` and `blockentity` never import `network`.
- Checkstyle, PMD and ArchUnit pass. Done only when `./gradlew build` and `./gradlew codeQuality` are green.
- Translations in `en_us.json` **and** `fr_fr.json`.
- The audio thread never allocates per block.
- A screen shows real values only, and stays still without a signal.
- Order in a voie, from the spec: gain → low cut → gate → compressor → equalizer → mute → fader → balance. Pre-fader sends leave after the equalizer.
- The window's look is chosen: `art/proposals/digital-mixer/pages_final.png`, drawn by `pages2.py` (main checkout, never committed). Its coordinates are the reference. Its painted levels and curves are examples.
- The analog mixer must look and sound as before.

**Values the spec leaves open, fixed here:**

| Setting | Range | Fresh |
|---|---|---|
| Low cut | 20 to 400 Hz (spec), 24 dB per octave | 80 Hz, off |
| Gate | threshold −60 to 0 dB, depth 0 to 60 dB | off, −40, 40 |
| Compressor | threshold −60 to 0 dB, ratio 1:1 to 20:1, attack 1 to 100 ms, release 20 to 1000 ms, make-up 0 to 20 dB | off, −20, 4:1, 10, 150, 0 |
| Each band | 20 to 20 000 Hz, ±15 dB (spec), Q 0.3 to 10 | 100, 400, 2000, 8000 Hz, 0 dB, Q 0.7 |
| Bands 1 and 4 | shelf or bell | shelf |

Levels in dB are those the voie's meter reads before its fader: the player's volume counts.

**Left to later PRs, on purpose:**
- `feat/digital-outputs`: equalizer and limiter of the Master and the Aux, Matrix strip and sources, two effects per block and the delay. Until then, the « Effets » page holds the table's single reverb (type and return), and « Envois » its single send. Nothing that works today is lost.
- `feat/digital-scenes`: DCA and scenes.
- The window shows only the buttons that work: **Voies, Bus, Effets**. An Aux or the Master has no page yet, so clicking its strip selects nothing and the top keeps the chosen voie's page.

## Review Focus

1. **Two players on one voie, or a stereo voie louder on one side:** the compressor follows the sum, and both sides get the same gain, so the image does not move. Pinned by `TableMixTest.twoStreamsOnAVoieCompressAsTheirSum` and `aLoudLeftSideTurnsTheRightDownToo` (Task 3).
2. **Turning a frequency or Q knob while music plays:** no click. Pinned by `BiquadTest.aFrequencyJumpDoesNotStep` (Task 2).
3. **Settings saved before this PR, and a packet or an item that carries digital settings to an analog block:** old saves read as fresh, and a block never keeps a treatment its window cannot show. Pinned by `MixerCodecsTest.anOldVoieReadsWithAFreshProcessing` and `MixerSettingsTest.fitDropsWhatTheModelCannotShow` (Task 1).
4. **Silence, then music:** no NaN from the logarithm of 0, the gate is closed, the reduction falls back to 0. Pinned by `DynamicsTest.silenceIsSafe` (Task 3).
5. **A table of 8 blocks, or a small game window:** 15 strips scroll, and the interface scale drops until 360 × 255 fits. `ScreenScale` is already tested; checked in game (Task 6).

---

### Task 1: Settings of a digital voie

**Files:**
- Create in `src/main/java/com/ravecraft/mod/core/mixer/`: `VoieProcessing.java`, `Gate.java`, `Compressor.java`, `EqBand.java`, `LogSteps.java`
- Modify: `core/mixer/VoieSettings.java`, `core/mixer/MixerSettings.java` (`fit`), `world/cable/MixerCodecs.java`
- Create: `src/main/java/com/ravecraft/mod/world/cable/ProcessingCodecs.java`
- Test: `VoieProcessingTest`, `LogStepsTest` (new), `MixerSettingsTest`, `MixerCodecsTest`, `MixerSettingsGameTest`

**Interfaces (all produced):**
- `record Gate(boolean on, int thresholdDb, int depthDb)`
- `record Compressor(boolean on, int thresholdDb, int ratioTenths, int attackMs, int releaseMs, int makeupDb)`, with `double reductionDb(double levelDb)`: how far it turns a steady level down, 0 or more, hard knee, always 0 while it is off
- `record EqBand(int hz, int gainDb, int qHundredths, boolean shelf)`
- `record VoieProcessing(int cutHz, Gate gate, Compressor comp, List<EqBand> bands)`: always `BANDS = 4` bands; a missing one is fresh, a surplus one is dropped, and `shelf` is forced to false on bands 2 and 3
- Each record clamps in its constructor and has a `DEFAULT` (`EqBand.fresh(int index)` for a band) and one `with…` per field; `VoieProcessing.withBand(int, EqBand)`. `on` comes only from its own toggle.
- `VoieSettings` gets an 11th and last component `VoieProcessing processing`, with `withProcessing(VoieProcessing)`. The boolean `lowCut` stays the low cut's switch for both mixers; `cutHz` is its frequency.
- `record LogSteps(int min, int max, int count)`: `int value(int step)`, `int step(int value)` (nearest). Constants: `CUT(20, 400, 48)`, `HZ(20, 20_000, 120)`, `Q(30, 1000, 30)`, `RATIO(10, 200, 30)`, `RELEASE(20, 1000, 48)`. Attack is linear.

- [ ] **Step 1: Write the failing tests.**
  - `LogStepsTest.everyStepReadsBack`: for each constant and each step `s`, `step(value(s)) == s`; `value(0) == min` and `value(count) == max`.
  - `VoieProcessingTest.clampsEveryField`: each field far out of both ends of its range gives the bound in the table above.
  - `VoieProcessingTest.alwaysFourBands`: built with 0 and with 6 bands → 4; a shelf asked for on band 2 is a bell.
  - `VoieProcessingTest.compressorReducesAboveItsThreshold`: −20 dB, 4:1 → `reductionDb(0) == 15`, `reductionDb(-8) == 9`, `reductionDb(-30) == 0`; at 1:1 always 0.
  - `MixerSettingsTest.fitDropsWhatTheModelCannotShow`: a voie with `withLow(6).withMid(5).withHigh(4)` and a compressor that is on. `fit(ANALOG)` keeps the three gains and gives `VoieProcessing.DEFAULT`; `fit(DIGITAL)` keeps the processing and gives 0 for the three gains.
  - `MixerCodecsTest`: `processingRoundTrips` (a voie with every processing field changed, through `SETTINGS` and `SETTINGS_STREAM`), and `anOldVoieReadsWithAFreshProcessing` (`oldSave(null)` → `VoieProcessing.DEFAULT`).
  - `MixerSettingsGameTest.digitalProcessingSurvivesSaveAndLoad`: as `settingsSurviveSaveAndLoad`, on a digital block with a band and the gate changed.
- [ ] **Step 2:** Run `./gradlew test --tests '*core.mixer*' --tests '*MixerCodecsTest' </dev/null`. Expected: it fails to compile on `VoieProcessing`.
- [ ] **Step 3: Implement.** `MixerSettings.fit` is where a model's unknown treatments are reset: it already runs on a packet, a load and an item. `ProcessingCodecs` has `CODEC` (every field `optionalFieldOf`, under the voie's `processing` key) and `STREAM_CODEC`; the bands' list codec is capped at 4.
- [ ] **Step 4:** Run the same command, then `./gradlew runGameTest </dev/null`. Expected: PASS for both.
- [ ] **Step 5:** Commit: `Add the digital voie's settings`.

### Task 2: Parametric filters

**Files:**
- Create: `core/acoustics/Biquad.java`, `core/audio/mix/EqCurve.java`
- Modify: `core/audio/mix/HopChain.java`, `core/mixer/ScreenPixels.java` and `client/render/MixerRenderer.java`
- Test: `BiquadTest`, `EqCurveTest` (new), `HopChainTest`, `ScreenPixelsTest`

**Interfaces:**
- Consumes: `VoieSettings.processing()`, `EqBand`, `LogSteps` (Task 1).
- Produces:
  - `Biquad(double sampleRate)`, `enum Biquad.Shape {BELL, LOW_SHELF, HIGH_SHELF, LOW_CUT}`;
  - `void aim(Shape shape, double hz, double gainDb, double q, int samples)`: its five coefficients move in a straight line to the new ones over the next `samples` samples; the first call sets them at once. Same arguments as last time: no work;
  - `double next(double sample)`, `double responseDb(double hz)` (where it is aimed);
  - `HopChain.input(float[], int, VoieSettings)` (gain, low cut) and `HopChain.equalize(float[], int, VoieSettings)`; `filter` is one then the other;
  - `EqCurve(VoieSettings voie)`: `double db(double hz)` with the low cut when it is on, `double bandDb(int band)` at the band's own frequency, `double strongest(double fromHz, double toHz)`: the equalizer alone, its value furthest from 0 over 12 evenly spaced (logarithmic) points.

Moving the coefficients in a straight line is safe: the stable second-order filters form a convex set, so every filter on the way is stable.

- [ ] **Step 1: Write the failing tests** (48 kHz).
  - `BiquadTest`: `aBellPeaksAtItsFrequency` (1 kHz, +9 dB, Q 2 → `responseDb(1000)` 9, `responseDb(50)` near 0, both within 0.1); `aShelfIsHalfwayAtItsCorner` (low shelf 100 Hz, +12 dB → 6 at 100 Hz, 12 within 0.5 at 20 Hz); `theSoundFollowsTheResponse` (a 1 kHz sine's measured gain equals `responseDb(1000)` within 0.1, for each shape); `aFrequencyJumpDoesNotStep` (a 83 Hz sine of 0.1, a +15 dB bell jumps from 100 Hz to 5 kHz over one block of 4800: the largest step between two samples in that block is at most 1.5 times the larger steady one, before or after).
  - `HopChainTest`: `theLowCutFollowsItsFrequency` (`withLowCut(true)`, `cutHz` 400: −6 dB ± 0.5 at 400 Hz, under −20 dB at 200 Hz); `aBandActsOnTheSound` (band 3 at +9 → 1 kHz sine up by `EqCurve.db(1000)` ± 0.1). The existing tests stay as they are and pass.
  - `EqCurveTest`: `aFreshVoieIsFlat` (0 everywhere, `strongest` included); `theLowCutShowsOnlyWhenOn`; `theStrongestPointKeepsItsSign` (band 2 at −12 → `strongest(200, 2000)` under −10).
  - `ScreenPixelsTest.theCurveFollowsTheEqualizer`: now sets band 1 at +15 and band 4 at −15, same expected rows 9, 6 and 3.
- [ ] **Step 2:** Run `./gradlew test --tests '*Biquad*' --tests '*EqCurve*' --tests '*HopChain*' --tests '*ScreenPixels*' </dev/null`. Expected: it fails to compile on `Biquad`.
- [ ] **Step 3: Implement.** Audio EQ Cookbook formulas, as in `Peak` and `Shelf`. A shelf takes its band's Q, at most 1. `HopChain`'s low cut is two `LOW_CUT` in a row with Q √½ (the same 24 dB per octave as `CutFilter`), and still fades in and out. The three fixed bands stay, then the four new ones; a band at 0 dB since the last block is skipped. The gain now comes first, as the order says; nothing changes to the ear on the analog mixer.
  `ScreenPixels` takes its three points from `strongest` over 20–200, 200–2000 and 2000–20 000 Hz, clamped to ±15.
- [ ] **Step 4:** Run the whole `./gradlew test </dev/null`. Expected: BUILD SUCCESSFUL, `TableMixTest` untouched.
- [ ] **Step 5:** Commit: `Add the parametric equalizer and the adjustable low cut`.

### Task 3: Gate and compressor

**Files:**
- Create in `core/audio/mix/`: `Dynamics.java`, `SidechainRender.java`, `Sidechains.java`; `core/mixer/VoieGauge.java`
- Modify: `core/audio/mix/TableMix.java` (`Taps`, `wire`), `BusRender.java` (`Entry`), `StripRender.java`; client `audio/render/MixerMeters.java`, `PflRender.java`, `HeadphoneFeed.java`
- Test: `DynamicsTest` (new), `TableMixTest`

**Interfaces:**
- Consumes: `HopChain.input`, `HopChain.equalize` (Task 2); `Gate`, `Compressor.reductionDb` (Task 1).
- Produces:
  - `Dynamics(double sampleRate)`: `void gains(float[] peaks, int count, VoieProcessing with, double unit, float[] out)` writes the gain to apply to each sample; `boolean idle(VoieProcessing with)`: gate and compressor off and their gains back to 1; `double reductionDb()`: the compressor's largest reduction in the last block; `boolean open()`;
  - `VoieGauge`: `set(float reductionDb, boolean open)` on the audio thread, `reductionDb()` and `open()` anywhere;
  - `TableMix.Taps.gauge(Hop hop)` → `VoieGauge`; `MixerMeters.reductionDb(BlockPos, int slot)` (0 when nothing plays) and `MixerMeters.open(BlockPos, int slot)` (false when nothing plays);
  - `SidechainRender.gains(long block, TableMix.Input input)` → the block's gains, or null while idle.

**How it measures**, the part the signatures do not say:
- One `SidechainRender` per voie (`Hop.voieBlock`, `Hop.voie`), found again by that key when the mix is rewired, so the compressor does not restart. `Sidechains` holds them and finds their inputs: the distinct (side, signal) pairs of every crossing of that voie, in every bus.
- For each block: sum the signals of each side, run each side through its own `HopChain.input`, then take `max(|left|, |right|)`. Times `Input.unit()`, that is the level the meter reads.
- As `BusRender.read`, it marks the block as rendered **before** reading its inputs, so a crossing that fades out never makes it render forever.
- Level follower: rises at once, falls with a 20 ms time constant, and is never under −120 dB.
- Gate: opens at its threshold, closes 3 dB under it. Its gain moves with a 1 ms time constant when opening and 100 ms when closing, down to `−depthDb`.
- Compressor: reads the level after the gate. Its reduction moves with the attack time when it grows, with the release time when it falls. The make-up gain glides over the block.
- Turned off, each one goes back to 1 at its own speed: no click.

- [ ] **Step 1: Write the failing tests.** Constant signals at 48 kHz, long enough to settle (1 s), tolerance 0.1 dB.
  - `DynamicsTest`: `theCompressorSettlesOnItsRatio` (level 0 dB, −20, 4:1 → gain −15 dB, `reductionDb()` 15); `makeupAddsToTheGain`; `attackAndReleaseTakeTheirTime` (attack 10 ms: 63 % ± 3 of the reduction after 10 ms; release 150 ms: the level falls to silence, and the reduction 250 ms later is 37 % ± 3 of what it was at 100 ms, once the follower is under the threshold); `theGateClosesUnderItsThreshold` (−40, depth 40: −50 dB → gain −40 and not `open()`; −30 dB → gain 0 and `open()`); `theGateDoesNotChatter` (open, then −41.5 dB → still open); `theUnitCountsInTheLevel` (peaks 1 and unit 0.1 read as −20 dB); `silenceIsSafe` (all gains finite, gate closed, reduction 0); `turningOffFadesBack` (after `on` goes false the gain climbs without a step over 0.02 and ends at `idle`).
  - `TableMixTest`:
    - `twoStreamsOnAVoieCompressAsTheirSum`: sessions 1 and 2 at 0.25 on `master(T1, 0)`, compressor −20, 4:1 → settles at 0.1495 ± 0.002 (0.2515 if each stream were compressed alone);
    - `aLoudLeftSideTurnsTheRightDownToo`: 0.5 on side 0 to `MASTER_L` and 0.05 on side 1 to `MASTER_R`, two sinks → right is still a tenth of left, within 1 %;
    - `theCompressorSurvivesARewire`: settled, then a second, silent stream joins another voie → the next block starts within 0.001 of the last one;
    - `theGaugeReadsTheReduction`: the first case → the voie's gauge reads 10.5 ± 0.1 dB.
- [ ] **Step 2:** Run `./gradlew test --tests '*Dynamics*' --tests '*TableMix*' </dev/null`. Expected: it fails to compile on `Dynamics`.
- [ ] **Step 3: Implement.** A strip does `input`, multiplies by its sidechain's gains when there are some, then `equalize`. It gets its sidechain again at each wiring. While idle, a sidechain reads no input and costs nothing, so the analog mixer pays nothing.
- [ ] **Step 4: The headphones.** `PflRender` gives each hop a `Dynamics` of its own, fed with the stream at `level`, the volume its session plays at (a new argument of `process`, read from the session by `HeadphoneFeed`). Comment it: `shortcut: in the headphones each signal is compressed alone, sides not linked; share the table's gains if players hear the difference`.
- [ ] **Step 5:** Run `./gradlew test </dev/null`. Expected: BUILD SUCCESSFUL.
- [ ] **Step 6:** Commit: `Add the gate and the compressor`.

### Task 4: The digital window and its strips

**Files (client `screen/`):**
- Create: `TableScreen.java` (abstract), `DigitalScreen.java`, `DigitalLayout.java`, `BankStrip.java`
- Modify: `MixerScreen.java` (extends `TableScreen`), `VoieStrip.java` (`buttons` becomes package-visible), `LocalClientSide.java`, `MixerTable.java` (`model()`)
- Modify: `en_us.json`, `fr_fr.json`
- Test: `SocketsLangTest`

**Interfaces:**
- Consumes: `MixerTable`, `MixerMeters`, `PflSelection`, `MixerToggle`, `AmpFader`, `AmpPanel.recessed/meter`, `HorizontalBar`, `SocketsPopup.button`.
- Produces:
  - `TableScreen(BlockPos, Component, MixerMeters, PflSelection)`: the table and its refresh, the interface scale, the title, « Prises », and the clean-up on close, moved from `MixerScreen` as they are. Subclasses say the room they need and lay themselves out;
  - `interface DigitalPage { void add(Consumer<AbstractWidget> sink, int x, int y); void draw(GuiGraphicsExtractor graphics, Font font, int x, int y); }`, where `x, y` is the page panel's corner (Task 5);
  - `DigitalScreen` keeps the selected voie, the layer (`VOIES`, `BUS`, `EFFECTS`), the voie page and the scroll when its widgets are rebuilt.

`DigitalLayout`, from the mock-up: window 360 wide and 255 high (252 in the mock-up, plus 3 for the scroll bar); page panel at (58, 20), 295 × 98; page buttons at x 7, from y 20, 48 × 13, every 14; layer buttons at x 7, from y 121, every 15; strips from x 58, y 121, 32 × 124, every 34, 7 shown; Master at x 309, 44 wide.

- [ ] **Step 1: Write the failing test.** In `SocketsLangTest.everyMixerControlIsTranslated`, add the words `layer.voies`, `layer.bus`, `layer.effects`, `page.input`, `page.gate`, `page.comp`, `page.eq`, `page.sends`. New test `aTabNameFitsItsButton`: each of those is at most 8 characters long in both languages. French: Voies, Bus, Effets, Entrée, Gate, Comp, EQ, Envois. English: Voies, Bus, Effects, Input, Gate, Comp, EQ, Sends.
- [ ] **Step 2:** Run `./gradlew test --tests '*SocketsLangTest' </dev/null`. Expected: FAIL, missing `layer.voies`.
- [ ] **Step 3: Extract `TableScreen`.** The scale must fit the height and now the width too: `ScreenScale.fit(ScreenScale.fit(scale, windowHeight, needH), windowWidth, needW)`. `MixerScreen` behaves exactly as before.
- [ ] **Step 4: Write `DigitalScreen` and `BankStrip`.** Strips as in `strip2` and `master2` of `pages2.py`:
  - voie: copper number and signal LED, M and P, fader, meter, value. A white frame on the selected one, in the Voies layer. Pressing anywhere in the strip selects it, its controls included, and they still work on the same press;
  - Aux: green name, Pre/Post, fader, meter, value;
  - Master, always visible: G and D over its two meters, fader, value;
  - scroll bar under the strips when there are more than 7; the wheel scrolls outside a control;
  - the selected voie falls back to the last one when the table shrinks.

  The page panel shows the voie's number and the page's name only, until Task 5.
- [ ] **Step 5: Open it.** `LocalClientSide.mixerScreens` opens `DigitalScreen` when the block's model is `DIGITAL`.
- [ ] **Step 6:** Run `./gradlew test compileClientJava </dev/null`. Expected: BUILD SUCCESSFUL.
- [ ] **Step 7:** Commit: `Give the digital mixer its own window`.

### Task 5: The pages

**Files (client `screen/`):**
- Create: `CurvePane.java`, `PageKnobs.java`, `InputPage.java`, `GatePage.java`, `CompPage.java`, `EqPage.java`, `SendsPage.java`, `EffectsPage.java`
- Modify: `DigitalScreen.java`, `MixerText.java`, `BusStrip.java` (the reverb's notch and return become package-visible), `en_us.json`, `fr_fr.json`
- Test: `SocketsLangTest`, `LevelCurveTest` (new, with `core/mixer/LevelCurve.java`)

**Interfaces:**
- Consumes: `DigitalPage` (Task 4), `EqCurve` (Task 2), `MixerMeters.reductionDb/open` (Task 3), `LogSteps` (Task 1).
- Produces:
  - `LevelCurve.gate(Gate, double inDb)` and `LevelCurve.comp(Compressor, double inDb)`: the level out for a level in, what the two curves draw, built on `Compressor.reductionDb`. A closed gate gives `inDb − depthDb`;
  - `CurvePane.draw(graphics, x, y, w, h, IntToDoubleFunction)`: dark glass, its grid, and a turquoise line through a height from 0 to 1 per column;
  - `PageKnobs.add(sink, x, y, w, control, voie)`: a label centred over a `MixerKnob`. A logarithmic control runs a `Scale.linear(0, steps.count())` through `LogSteps`.

**Pages**, at the places `q_input`, `q_gate`, `q_comp`, `q_eq`, `q_sends` and `q_effects` give them:

| Page | Controls | Drawn |
|---|---|---|
| Entrée | Coupe-bas switch, Gain, Coupe, Balance (between G and D) | the low cut's curve and the cut in Hz |
| Gate | Gate switch, Seuil, Profondeur | the gate's curve, −60 to 0 dB; « Ouvert » in green or « Fermé » in grey, nothing while it is off |
| Comp | Compresseur switch, Seuil, Ratio, Gain, Attaque, Relâche | the compressor's curve with its make-up; the reduction, as a bar from the top and in dB |
| EQ | per band: Freq, Gain, Q; a « Plateau » switch on bands 1 and 4, the number on 2 and 3 | the whole curve, 20 Hz to 20 kHz, ±15 dB, low cut included, and a blue square per band |
| Envois | top row: one green knob per Aux, every 46 px up to 6 Aux and every 35 px for 7 or 8; second row: one violet « Réverb » knob | — |
| Effets | the 3-notch reverb slider and its return | the type's name |

- [ ] **Step 1: Write the failing tests.**
  - `LevelCurveTest`: `theGateDropsWhatIsUnderIt` (−40, depth 40: −50 → −90, −30 → −30; off → the input); `theCompressorBends` (−20, 4:1, make-up 3: 0 → −12, −30 → −27; off → the input).
  - `SocketsLangTest`: every new control has its name and its `.hint`: `cut`, `gate`, `gate_threshold`, `gate_depth`, `comp`, `comp_threshold`, `ratio`, `attack`, `release`, `makeup`, `band_freq`, `band_gain`, `band_q`, `shelf`; and the words `open`, `closed` and a short `label.*` for each knob.
- [ ] **Step 2:** Run `./gradlew test --tests '*LevelCurve*' --tests '*SocketsLangTest' </dev/null`. Expected: it fails to compile on `LevelCurve`.
- [ ] **Step 3: Write the pages.** Every control has its two-line tooltip, as on the analog mixer. The low cut's tooltip no longer says 80 Hz on this window: it uses the new `cut` key. An `EqCurve` is rebuilt when the voie's settings change, not at each frame.
- [ ] **Step 4:** Run `./gradlew test compileClientJava </dev/null`. Expected: BUILD SUCCESSFUL.
- [ ] **Step 5:** Commit: `Add the digital voie's pages`.

### Task 6: Docs and full check

**Files:**
- Modify: the spec, `docs/SPEC.md`

- [ ] **Step 1: Update the spec.** §4.1: the ranges of this plan's table, and that the compressor follows the voie's sum, both sides together, at the volume the player hears. §7: mark `feat/digital-block` and `feat/digital-channel`. §9: the window shows only the layers that work, until the next two PRs; the block's curve is the strongest point of the bass, mids and treble.
- [ ] **Step 2: Update `docs/SPEC.md`**, item 2d: a line for `feat/digital-channel`, and the `feat/digital-block` line no longer sends to the analog window.
- [ ] **Step 3:** Run `./gradlew build codeQuality </dev/null`. Expected: BUILD SUCCESSFUL.
- [ ] **Step 4:** Commit: `Document the digital mixer's channel`.
- [ ] **Step 5: In-game check (by the user):**
  - the window matches the chosen mock-up, at interface scales 2, 3 and auto, and in a small window;
  - each page's knobs change the sound, and no knob clicks while it turns;
  - the gate shuts between two sounds, and the compressor's bar follows the music and falls back in silence;
  - a stereo track stays centred under strong compression;
  - the block's own screen bends with the equalizer;
  - a table of 8 blocks scrolls; « Prises » opens; PFL is heard with the treatments;
  - settings are still there after leaving the world, and in the item of a broken block;
  - the analog mixer looks and sounds as before.
