# Digital Mixer Screen Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Give the digital mixer a window like a real console's: a large screen, a row of six wheels with their values, eleven strips, and a screen that folds away to give its height to the faders.

**Architecture:** Only the client's window changes. The frame changes first and keeps the old pages working inside it; then the pages move one family at a time to the new wheel row. Every decision that can be tested (groups of bars, the point under a click, the shape of an effect) goes to `core`. What a page keeps while the screen rebuilds itself lives in one object, `PageView`.

**Tech Stack:** Java 25, Fabric (Minecraft 26.3, Mojang names), JUnit 5.

**Spec:** [docs/superpowers/specs/2026-12-22-digital-mixer-screen-design.md](../specs/2026-12-22-digital-mixer-screen-design.md)

## Global Constraints

- Branch `feat/digital-mixer-screen`, cut from `refactor/world-dependencies`. Commits in English, imperative, **no Claude attribution**. Never push without the user's yes.
- No change to the server, the saves, the network or the analog mixer's window.
- `core` stays pure Java; each new `core` class has its JUnit test. `client.screen.widget` never imports `client.screen`.
- Checkstyle and PMD: at most 400 lines a file, 20 classes used, 25 methods, 6 parameters, 4 returns, 2 levels of nesting; Javadoc on every class and public or protected method, and on methods over 10 lines. No mutable `static`.
- Every text in `en_us.json` **and** `fr_fr.json`. Every control keeps its tooltip.
- A screen shows real values only.
- Files keep CRLF line ends.
- Before each build: `export JAVA_HOME="/c/Program Files/Eclipse Adoptium/jdk-25.0.5.8-hotspot"`. **Check** means `./gradlew build codeQuality --console=plain` ends with `BUILD SUCCESSFUL`.
- The reference for every place and colour is the C sheets of the main checkout, `art/proposals/digital-mixer-redesign/` (`pages_c.py`, `fx_choice.py`), never committed.

## Measures

Window 440 × 262. From its corner:

| What | x, y | Size |
|---|---|---|
| Layer buttons | 152, 4; pitch 53 | 52 × 13 |
| Screen, with wheels / tall / folded | 7, 20 | 426 × 88 / 126 / 18 |
| Wheels | 7, 110 | 426 × 36 |
| Strips, open / folded | 7, 148 / 7, 40 | 11 shown, pitch 34; bottom at 255, or 250 with the scrollbar |
| Master | 389, same top | bottom at 255 always |
| Scrollbar | 7, 252 | 372 wide |

From the screen's corner: name at 6, 6; tabs from x 59, y 3, 13 high, text + 12 wide, gap 2; fold arrow at 411, 4, 11 × 11; glass at 4, 18, 418 × 67. A level curve is 220 × 67 at the glass's corner.

From the wheels' corner, place `i` (0 to 5) starts at `4 + 70 * i`: knob at +0, 11; window at +16, 3, 51 × 31; label centred at y 7, value at y 20. A switch or button in a place: +2, 10, at least 64 × 16.

## Review Focus

1. **A block placed or broken while the window is open**, with an effect of that block chosen or the last group of bars shown: the strip follows its block or falls back to the nearest one, and the group to the last that exists. `TableStripTest.anEffectFollowsItsBlock` (Task 6), `LevelGroupsTest.aGroupThatIsGoneBecomesTheLast` (Task 1).
2. **A table of one block** (1 voie, 1 Aux, 1 Matrix, 2 effects): three bars, one group, no scrollbar. `LevelGroupsTest.aSmallTableHasOneGroup` (Task 1).
3. **Two EQ points on the same spot, or a click far from any:** the nearest one, the first of two equals, none when far. `BandPickTest` (Task 1).
4. **The extremes of a delay** (20 ms, 2 s, 0 %, 90 %): the echoes stay inside the glass and the first is whole. `EffectTailTest` (Task 1).
5. **A long name or label in either language:** never over its neighbour. Texts go through `SpeakerSprites.fit`; `MixerLangTest` (Task 2) checks that both files have the same keys. The rest is checked in game (Task 9).

---

### Task 1: The decisions of the screen, in `core`

**Files:**
- Create: `src/main/java/com/ravecraft/mod/core/mixer/LevelGroups.java`, `core/mixer/BandPick.java`, `core/audio/mix/EffectTail.java`
- Modify: `core/audio/mix/MixerReverb.java` (its `Shape` becomes package-private; add `static double loopSeconds()`)
- Test: `LevelGroupsTest`, `BandPickTest` (`core/mixer`), `EffectTailTest` (`core/audio/mix`)

**Interfaces, produced:**
- `record LevelGroups(int count, int width)`: `int SIZE = 6`; `int groups()`; `int of(int level)`; `int first(int group)`; `int size(int group)`; `int settle(int group)`; `int pitch()`; `int left()`; `int at(double x)`, the level whose bar is at `x`, or -1.
- `BandPick.nearest(List<Point> points, double x, double y)` returns `OptionalInt`; `record Point(int x, int y)`; reach 6 px.
- `EffectTail`: `double DELAY_SECONDS = 2`, `double REVERB_SECONDS = 1`; `static int echoes(int timeMs)`; `static double echo(int repeats, int n)`, `n` from 1; `static double reverb(ReverbType type, double seconds)`. Heights from 0 to 1.

- [ ] **Step 1: Write the failing tests**

```java
// LevelGroupsTest: new LevelGroups(count, 418)
@Test void aSmallTableHasOneGroup()        // count 3: groups 1, size(0) 3, pitch 44
@Test void aFullTableHasFourGroups()       // count 24: groups 4, first(3) 18, size(3) 6, pitch 17, left 5
@Test void theLastGroupMayBeSmaller()      // count 7: groups 2, of(5) 0, of(6) 1, size(1) 1
@Test void aGroupThatIsGoneBecomesTheLast()// count 6: settle(3) 0, settle(0) 0
@Test void theBarsCloseUp()                // pitch: 9 -> 44, 10 -> 23, 18 -> 23, 19 -> 17
@Test void aPlaceGivesItsBar()             // count 24: at(5) 0, at(21.9) 0, at(22) 1, at(4.9) -1, at(413) -1

// BandPickTest, points (10,10) (20,10) (20,10) (60,40)
@Test void theNearestPointIsPicked()       // (13,10) -> 0, (18,11) -> 1
@Test void theFirstOfTwoOnTheSameSpot()    // (20,10) -> 1
@Test void nothingFarFromEveryPoint()      // (40,25) -> empty; (67,40) -> empty; (66,40) -> 3

// EffectTailTest, tolerance 1e-9
@Test void theFirstEchoIsWhole()           // echo(0, 1) 1, echo(50, 1) 1
@Test void eachNextEchoKeepsItsShare()     // echo(50, 3) 0.25, echo(90, 2) 0.9, echo(0, 2) 0
@Test void theEchoesStayInTheGlass()       // echoes(20) 100, echoes(375) 5, echoes(2000) 1
@Test void aReverbStartsAfterItsPreDelay() // reverb(HALL, 0.024) 0, reverb(HALL, 0.025) 1, reverb(PLATE, 0) 1
@Test void aReverbKeepsItsFeedbackEachLoop()
	// reverb(HALL, 0.025 + MixerReverb.loopSeconds()) 0.84f; loopSeconds() 0.03125 within 1e-5
@Test void aHallFadesSlowerThanARoom()     // at 0.5 s
```

- [ ] **Step 2: Run them:** `./gradlew test --tests '*LevelGroupsTest' --tests '*BandPickTest' --tests '*EffectTailTest'`. Expected: they do not compile, the classes are missing.
- [ ] **Step 3: Implement.** `loopSeconds()` is the mean of `COMBS` over `TUNED_RATE`. `reverb` is `feedback ^ ((seconds - preDelay) / loopSeconds())`. `left()` is `(width - pitch * count) / 2`.
- [ ] **Step 4: Run them again, with `--tests '*MixerReverbTest'`.** Expected: PASS, `MixerReverbTest` unchanged.
- [ ] **Step 5: Commit:** `Work out the bars, the points and the effect shapes of the digital mixer's screen`

---

### Task 2: The new window, the old pages inside

**Files:**
- Create: `client/screen/ScreenHead.java`, `client/screen/widget/TextTab.java`, `client/screen/PageView.java`, `client/screen/PageContext.java`, `src/test/java/com/ravecraft/mod/MixerLangTest.java`
- Modify: `DigitalLayout`, `DigitalScreen`, `StripSelection`, `StripPage`, `DigitalPage`, `TableScreen`; every page's title drawing

**Interfaces, produced:**
- `TextTab(int x, int y, Component text, int color, boolean on, Runnable press)`: flat, filled with `color` and white when on, grey `0xFF82828C` otherwise; `static int width(Font, Component)`.
- `PageView`: `int band()`, `void band(int)`; `int group(StripPage)`, `void group(StripPage, int)`; both 0 at first.
- `record PageContext(MixerTable table, MixerMeters meters, PageView view, Runnable rebuild)`; `StripPage.make(PageContext, TableStrip)`; `StripSelection.panel(PageContext)`, and `PageView view()`.
- `DigitalPage`: `default boolean wheels() { return false; }`, true for a page with a wheel row; `default boolean click(double x, double y) { return false; }`, from the screen's corner.
- `ScreenHead`: `static void add(Consumer<AbstractWidget>, StripSelection, Place, Runnable rebuild)` and `static void draw(GuiGraphicsExtractor, Font, StripSelection, Place)`.
- `TableScreen`: `int titleRoom()`, today's width by default; 141 for the digital window.

- [ ] **Step 1: Write `MixerLangTest`**: both language files have the same set of keys that start with `screen.ravecraft.mixer.`, and none is blank. It passes at once: it guards the next tasks. Break a key to see it fail, then put it back.
- [ ] **Step 2: Put the Measures in `DigitalLayout`**, with `bankY(boolean folded)`, `bankH(boolean folded, boolean scrolls)`, `masterH(boolean folded)`; pass `false` for folded until Task 8.
- [ ] **Step 3: Draw the frame**: layer buttons at the top (`MixerToggle`, lit as today), the dark screen (`0xFF141418`, black edge, inner line `0xFF46464E`), the wheels' recessed panel only when `panel.wheels()`, 11 strips, the Master, the scrollbar.
- [ ] **Step 4: Move the page tabs into `ScreenHead`**: name in `MixerText.color(kind)`, then the tabs in copper; a DCA has `label.dca_voies` instead. Remove `pageTitle` and the pages' own titles. Old pages draw below the head at the glass's corner until their task.
- [ ] **Step 5: Hand `mouseClicked` to `panel.click`** when no widget and no strip took the press.
- [ ] **Step 6: Check.** Then `./gradlew runClient` is left to the user.
- [ ] **Step 7: Commit:** `Give the digital mixer a wider window with its tabs in the screen`

---

### Task 3: The wheel row, on Input, Gate, Comp and Limiter

**Files:**
- Create: `client/screen/WheelRow.java`
- Modify: `InputPage`, `GatePage`, `CompPage`, `LimiterPage`, `ReductionPane`, `CurvePane`, `MixerText`, `MixerToggle` (grey text when inactive), both language files

**Interfaces, produced:**
- `WheelRow`:
  - `WheelRow put(Component label, int color, Supplier<Component> value, PageKnobs.Maker knob)`, in the next free place; a seventh throws `IllegalStateException`;
  - `<T> WheelRow put(String label, PageTarget<T> target, PageKnobs.Control<T> control, Function<T, Component> value)`;
  - `WheelRow toggle(MixerToggle.Look look, boolean on, Consumer<Boolean> change)` and `WheelRow button(IntFunction<AbstractWidget> maker)`, in the next free place;
  - `void add(Consumer<AbstractWidget>, int x, int y)`, `void draw(GuiGraphicsExtractor, Font, int x, int y)`, from the screen's corner.
- `CurvePane.levels(graphics, Place at, int w, DoubleUnaryOperator outDb)`: any size, with the marks -60, -45, -30, -15 along the top.
- `ReductionPane.draw(graphics, font, x, y, int reduction, boolean on)`: « Réduction », the value in decibels when on, 24 segments of 1 dB, marks 0 to 24 every 6.
- `MixerText.level(int db)`: `-∞` when off, else signed with ` dB`.

- [ ] **Step 1: Write `WheelRow`.** The value is read from the table at each frame, so a tapped or remote change shows at once.
- [ ] **Step 2: Move the four pages**, `wheels()` true, wheels in this order:

| Page | Wheels | Switch | Glass |
|---|---|---|---|
| Input | gain, cut, balance (steel) | low_cut | the low cut's `FrequencyCurve`, 418 × 67 |
| Gate | threshold, depth (shown negative) | gate | level curve; green or grey square and `open` / `closed` when on |
| Comp | threshold, ratio, attack, release, gain | comp | level curve, `ReductionPane` at x 239 |
| Limiter | threshold, release | limiter | level curve, `ReductionPane` at x 239 |

- [ ] **Step 3: Texts** (fr / en): `label.depth` « Profond. » / "Depth"; `label.comp` « Comp. » / "Comp."; `label.threshold` « Seuil » / "Thresh."; new `label.reduction` « Réduction » / "Reduction".
- [ ] **Step 4: Check, then commit:** `Show the value of each wheel on the digital mixer's voie and output pages`

---

### Task 4: The equalizer, one band at a time

**Files:**
- Modify: `EqPage`, both language files

**Interfaces, consumed:** `PageView.band()`, `BandPick.nearest`, `WheelRow`, `DigitalPage.click`.

- [ ] **Step 1: Wheels** Bande (1 to 4), Freq, Gain, Q in blue, then the switch Plateau: inactive when `!VoieProcessing.canShelve(band)`. Turning Bande or clicking a point sets `view.band` and rebuilds.
- [ ] **Step 2: Glass**: the curve 418 × 67; each band's number, white on a blue 7 × 9 square, at its frequency and at the curve's height, kept inside the glass; the chosen one framed in white. `click` asks `BandPick` with the same points.
- [ ] **Step 3: Texts** (fr / en): `label.band` « Bande » / "Band"; `band` « Bande : %s » / "Band: %s"; `band.hint` « La bande que les molettes règlent sur %s » / "The band the wheels set on %s"; `label.shelf` « Plateau » / "Shelf".
- [ ] **Step 4: Check, then commit:** `Set the digital mixer's equalizer one band at a time`

---

### Task 5: Bars for the sends, the returns and the sources

**Files:**
- Create: `client/screen/LevelBars.java`
- Modify: `SendsPage`, `ReturnsPage`, `SourcesPage`
- Delete: `EffectRow.java` (its `level` control moves to `PageKnobs`)

**Interfaces, produced:**
- `LevelBars(int x, int y, List<Bar> bars, int group, IntConsumer show)`, an `AbstractWidget` 418 × 67; `record Bar(Component name, String shortName, int color, IntSupplier db)`.

- [ ] **Step 1: Write `LevelBars`** over `LevelGroups`. A bar is `(db - OFF) / (MAX - OFF)` of 52 px high, over the same colour at a fifth. Width 16, 9 or 7 for a pitch of 44, 23 or 17; under it the name, the short name (« A1 », « E12 ») or the number. A white frame holds the group.
- [ ] **Step 2: Click and wheel**: a click shows the group of the bar; the mouse wheel moves by `Wheel.step`, one group at a time, and is used up even at the ends, so the strips never scroll under it. With a single group the wheel is not taken.
- [ ] **Step 3: Move the three pages.** Each builds its whole list of levels, gives it to `LevelBars`, and puts only the shown group in a `WheelRow`: Aux green, effects violet, Master steel; values by `MixerText.level`. The group is `new LevelGroups(count, 418).settle(view.group(page))`.
- [ ] **Step 4: Check, then commit:** `Show every send, return and source of the digital mixer as a bar`

---

### Task 6: A strip for each effect

**Files:**
- Create: `client/screen/EffectPage.java`
- Modify: `core/mixer/TableStrip.java`, `StripSelection`, `DigitalScreen`, `BusStrip`, `MixerTable`, `MixerText`, `PageView`, `ScreenHead`, `PageKnobs` (its cells go: only `Control`, `Maker` and the static makers stay), both language files
- Delete: `EffectsPage.java`, `EffectsView.java`
- Test: `core/mixer/TableStripTest.java`

**Interfaces, produced:**
- `TableStrip.Kind.EFFECT`, between `DCA` and `MASTER`.
- `BusStrip.addEffect(sink, table, int effect, Place)`, `BusStrip.effect(graphics, font, table, int effect, Place)`.
- `PageView.taps(TableStrip effect)` returns the `TapTempo` of that effect, a fresh one when another effect is asked for.

- [ ] **Step 1: Write the failing test**

```java
@Test void anEffectFollowsItsBlock() {
	TableStrip effect = new TableStrip(TableStrip.Kind.EFFECT, 3);
	assertEquals(5, effect.follow(2, 2, 6).index(), "a block came on the left");
	assertEquals(1, effect.follow(-1, 2, 2).index(), "its block is gone");
	assertEquals(3, effect.place(3));
}
```

- [ ] **Step 2: Run it:** `./gradlew test --tests '*TableStripTest'`. Expected: does not compile, `EFFECT` is missing. Add it; it passes.
- [ ] **Step 3: The layer.** `Layer.EFFECTS` keeps a chosen strip and shows `table.effects()` strips; `wholeTable()` is now true for the scenes only. The Master chosen from there leaves the effects' strips in place. The other `switch` on `Kind` get their case: `perBlock` is `model.effects()`, colour violet, title `effect_title`.
- [ ] **Step 4: The strip**: name at y 3 (`label.effect` up to 9, `label.effect_long` from 10), kind at y 14 in grey, the fader of a DCA strip on `returnDb` with the `effect_return` tooltip, its level. No meter.
- [ ] **Step 5: `EffectPage`**: `TextTab` « Réverb » and « Délai » in violet at the tabs' place, each with its present tooltip; pressing the one already lit changes nothing. Wheels: type (3 steps, `reverb` tooltip) for a reverb; time, repeats and the button Tap for a delay, with today's rule that a tapped time stays until the knob turns.
- [ ] **Step 6: Its glass**: dry sound as a white bar at the left, then violet. Delay: echo `n` at `n * timeMs` over 2 s, 3 px wide, 2 under 40 ms. Reverb: one column a pixel over 1 s. « 2 s » or « 1 s » at the top right.
- [ ] **Step 7: Texts** (fr / en): `effect_title` « Effet %s » / "Effect %s"; `label.effect_long` « Ef %s » / "FX %s"; `label.reverb_short` « Rév. » / "Reverb"; `label.type` « Type » / "Type"; `label.seconds` « %s s » / "%s s". Remove `label.rev` and `label.return`, unless `grep` still finds a use.
- [ ] **Step 8: Check, then commit:** `Give each effect of the digital mixer its own strip`

---

### Task 7: Tiles for the DCA and the scenes

**Files:**
- Create: `client/screen/widget/ScreenTile.java`
- Modify: `DcaPage`, `ScenesPage`, both language files

**Interfaces, produced:**
- `ScreenTile(ScreenRectangle at, Look look, boolean on, Tooltip tip, Runnable press)`; `record Look(Component head, int headColor, boolean headCentred, Component body, int bodyColor)`. Dark glass, edge `0xFF3C3C44`; on: fill `0xFF462C1A`, copper edge.

- [ ] **Step 1: DCA**: 8 tiles a row from 6, 22, 50 × 46, pitch 52 × 50; « Voie n » in white or grey, « Oui » or « Non » in copper or dark grey. A press changes the voie and rebuilds.
- [ ] **Step 2: Scenes**: 4 tiles a row from 6, 20, 102 × 36, pitch 104 × 38; number in copper at the left, name centred (« Scène n » without one, « Vide » in grey when empty), fitted. The actions at y 100, 102 × 18, pitch 104. `ScenesView` and every rule stay.
- [ ] **Step 3: Texts** (fr / en): `label.yes` « Oui » / "Yes"; `label.no` « Non » / "No"; `scene.free` « Vide » / "Empty". « Scènes » stays as the head's name.
- [ ] **Step 4: Check, then commit:** `Show the digital mixer's DCA and scenes as tiles on its screen`

---

### Task 8: The screen folds away

**Files:**
- Create: `client/screen/widget/FoldArrow.java`
- Modify: `StripSelection`, `ScreenHead`, `DigitalScreen`, both language files

**Interfaces, produced:**
- `FoldArrow(int x, int y, boolean folded, Component tip, Runnable press)`: 11 × 11, `0xFF3A3A40`, a white triangle up when open, down when folded.
- `StripSelection`: `boolean folded()`, false on the scenes whatever was asked; `void fold(boolean)`; `show(StripPage)` unfolds.

- [ ] **Step 1: The state**: open when the window opens. Choosing a strip or a layer keeps it. Leaving the scenes finds it as it was.
- [ ] **Step 2: Folded**, the page is neither made nor drawn: `panel` is null, and `front`, `click` and `focus` skip it. The head shows the name and the tabs, none lit; for an effect its kind and for a DCA `label.dca_voies`, as plain text. Nothing in the head can change the sound.
- [ ] **Step 3: `DigitalLayout`** gets the real folded state: the strips from y 40, a voie's fader 171 px high.
- [ ] **Step 4: Texts** (fr / en): `fold` « Replier l’écran » / "Fold the screen"; `unfold` « Déplier l’écran » / "Unfold the screen".
- [ ] **Step 5: Check, then commit:** `Fold the digital mixer's screen away for taller faders`

---

### Task 9: Documents and final checks

**Files:**
- Modify: `docs/SPEC.md` (one line under the digital mixer's branches), `docs/superpowers/specs/2026-12-14-mixing-console-design.md` §9 (the window's paragraphs point to the new spec)

- [ ] **Step 1: Unused texts**: for each key of `screen.ravecraft.mixer.`, `grep` its use, dynamic ones included (`label.`, `page.`, `layer.`, `strip.`, `reverb.`, `*.hint`), and remove those without any from both files.
- [ ] **Step 2: Go down the table of spec §7** and name, for each line, the class that still does it. A line without one is a bug to fix before going on.
- [ ] **Step 3: Update the two documents. Check.**
- [ ] **Step 4: Commit:** `Document the digital mixer's new screen`
- [ ] **Step 5: Hand the in-game list to the user**, as not checked: every page of each strip; folding on each layer; the tap; a table of 1 and of 8 blocks; a block placed then broken while the window is open; a scene recalled; both languages; a small game window.
