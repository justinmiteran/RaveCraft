# Line Array Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Add the line array speaker, the festival sub and the bumper. Speakers hang one under the other below a bumper, in an automatic curve, or stack straight on a festival sub.

**Architecture:** A line array speaker is one more `LinkedSpeakerBlock` (grille, dye, LED, cables, chaining, load and groups are inherited) with one extra block state, `PLACE`: 0 on the ground, 1 to 8 under a bumper. Everything that depends on the curve (model, hitbox, sockets, sound tilt) is a pure function of the place, in one `core` class, `ColumnCurve`. A column is never walked or stored; vanilla `canSurvive` makes it fall.

**Tech Stack:** Java 25, Fabric 26.3 (Mojang names), JUnit 5, Fabric GameTests, Pillow texture generator, Blockbench render engine.

**Spec:** `docs/superpowers/specs/2026-12-22-big-systems-design.md` (§6 line array, §7 figures, §8 recipes, §9 edge cases, §11 tests).

**Starting point:** branch `feat/line-array`, worktree `C:/Users/justi/Desktop/Projets/RaveCraft-linearray`, stacked on `feat/festival-amp` (PR #72). An earlier design left code on the branch (commits cb6d8661, 2f01ee47, d8dc25c7). This plan keeps its festival sub, `GroupShape` tilt and placement tests, and deletes the rest. None of it was ever released: ids and saved formats may change freely.

## Global Constraints

- Follow CLAUDE.md: Mojang names; `core` in pure Java with a JUnit test per new class; no mutable static state; Javadoc with `@param`/`@return` on public methods; cognitive complexity ≤ 15; at most 6 parameters, 400 lines per file, 25 methods per class; ArchUnit `LAYERS` unchanged.
- `./gradlew build` and `./gradlew codeQuality` are green before any task is called done.
- One block holds **two modules** and has **one pair of sockets**, on the back of its **lower** module (the upper one leaves its cell at place 8 and could not be clicked).
- Aim of places 1 to 8: **0, 1, 2, 4, 6, 9, 12, 16°** downwards. Place 0 (ground): 0°.
- At most **8 blocks**, hanging or on the ground.
- The place is set when the block is placed and never changes.
- Line array speaker: 2 000 W, 70 Hz – 20 kHz. Festival sub: 2 500 W, 30 – 120 Hz.
- Visuals are the user's picks: module D, festival sub A, bumper A (no logo, no socket). Grilles carry the mod logo.
- No chain hoist, no column screen, no angle setting, no packet, no block entity renderer in this PR.
- An existing world changes in nothing without the new blocks. A cable graph saved before this change still loads.
- Commits in English, imperative, with no Claude attribution line. Never push without the user's approval.

## Review Focus

1. A speaker broken in the middle of a hanging column of 8: it and those below drop once each, their cables become loose ends, those above still sound. Task 3.
2. A single line array speaker (a group of one) at place 8 must still aim 16° down: today a group of one has no shape, hence no tilt. Task 4.
3. A cable graph saved without a place loads with place 0. Task 2.
4. The hitbox part outside the cell stops a player, and the socket of place 8 is clickable from behind. Task 3.
5. A 9th block, or a block with no bumper, sub or speaker to hold it, is refused with a message and the item is kept. Task 3.

---

### Task 1: Core: the curve and the placement rule

**Files:**
- Create: `core/speaker/ColumnCurve.java`.
- Rewrite: `core/speaker/ColumnRules.java`.
- Test: `ColumnCurveTest` (new), `ColumnRulesTest` (rewritten).

(`ColumnAngles` and the old `ColumnRules` users are deleted in Task 3; until then keep what they need to compile.)

**Interfaces — Produces:**
- `ColumnRules.MAX_BLOCKS = 8`, `ColumnRules.GROUND = 0`.
- `sealed interface ColumnRules.Spot` with `record At(int place)` and `enum Refusal { NO_SUPPORT, FULL }`, both implementing it.
- `static Spot spot(int held, int stacked)`:
  - `held`: what is above, -1 for nothing that holds a speaker, 0 for a bumper, 1 to 8 for a hanging speaker of that place;
  - `stacked`: what is below, -1 for nothing that takes a speaker, 0 for a festival sub, n for n ground speakers standing on a sub;
  - hanging wins over standing.
- `ColumnCurve` (static, all lengths in pixels, in the frame of a speaker facing north whose cell spans 0..16; `back` is +z):
  - `int aimDeg(int place)`;
  - `Pose pose(int place, boolean upper)` with `record Pose(double up, double back, int aimDeg)`: how far a module drawn at y 4..12, z 1.5..14 moves, after turning by `-aimDeg` about x at (8, 8, 8);
  - `Box box(int place, boolean upper)` with `record Box(double minY, double maxY, double minZ, double maxZ)`: the module's 8 × 12.5 box, straight, centred on the drawn module;
  - `Vec socket(int place, int socket)`: x 5.5 for socket 0 and 10.5 for socket 1, on the back face of the lower module at mid-height.
- How the poses chain: each module's front top edge (y 12, z 2 before the pose) meets the front bottom edge (y 4, z 2) of the module above it. The first one hangs at y 16, z 2 of place 1. Crossing to the next place adds 16 to y.

- [ ] **Step 1:** Write the failing tests.
  - `ColumnCurveTest.aims`: places 0..8 give 0, 0, 1, 2, 4, 6, 9, 12, 16.
  - `ColumnCurveTest.poses` (tolerance 0.001), `up` and `back`:

    | Place | Upper | Lower |
    |---|---|---|
    | 0 and 1 | 4, 0 | -4, 0 |
    | 4 | 4.440, 1.102 | -3.540, 1.660 |
    | 8 | 6.494, 10.326 | -1.196, 12.531 |

  - `ColumnCurveTest.boxes`: place 1 upper is y 8..16, z 1.5..14; place 8 lower is y 2.735..10.735, z 14.041..26.541.
  - `ColumnCurveTest.boxesStayWithinOneBlock`: every box of every place is inside -16..32 on both axes.
  - `ColumnCurveTest.sockets`: place 1 is at y 4, z 14; place 8 at y 8.458, z 26.299.
  - `ColumnCurveTest.socketHeightStaysInTheCell`: 0 < y < 16 for every place.
  - `ColumnRulesTest`: `spot(0,-1)` → `At(1)`; `spot(7,-1)` → `At(8)`; `spot(8,-1)` → `FULL`; `spot(-1,0)` and `spot(-1,7)` → `At(0)`; `spot(-1,8)` → `FULL`; `spot(-1,-1)` → `NO_SUPPORT`; `spot(3,0)` → `At(4)`.
- [ ] **Step 2:** Run `./gradlew test`. Expected: compile failure on the new names.
- [ ] **Step 3:** Implement. Compute the poses once into an immutable table.
- [ ] **Step 4:** Run `./gradlew test`. Expected: PASS.
- [ ] **Step 5:** Commit: `Compute the line array curve from a speaker's place`.

### Task 2: Core: a speaker's place in the cable graph, its cabinet and its figures

**Files:**
- Modify: `core/cable/device/Device.java`, `core/cable/device/SocketSpots.java`, `world/cable/CableGraphCodec.java`, `core/acoustics/DeviceProfile.java`, `core/acoustics/radiation/Cabinets.java`, `core/acoustics/radiation/SpeakerGroups.java`, `core/speaker/SpeakerKind.java`, `core/cable/signal/Mute.java`, both lang files.
- Test: `SocketSpotsTest`, `CableCodecsTest`, `CabinetsTest`, `RadiationPatternTest`, `SpeakerGroupsTest`, `ColumnCoverageTest`, `DeviceProfilesTest`, `AmpLoadsTest`.

**Interfaces:**
- Consumes: `ColumnCurve`.
- Produces:
  - `Device.Speaker(SpeakerKind model, Facing4 facing, int place)`, clamped to 0..8; `Device.speaker(model, facing)` keeps place 0; new `Device.speaker(model, facing, place)`.
  - `SocketSpots.of` places the sockets of a `LINE_ARRAY` from `ColumnCurve.socket`; the other kinds do not change.
  - The graph codec writes the place as an optional int, default 0.
  - `SpeakerKind.LINE_ARRAY("line_array")`: the id of the block, item and config entry.
  - `DeviceProfile.LINE_ARRAY`: 2 000 W at 83 dB (3 dB over the molded top at full power), 70 Hz low cut.
  - `Cabinets.of(LINE_ARRAY)`: height 1, the drivers of the current one-module cabinet twice, at ±0.25 m.
  - `SpeakerGroups` uses `MAX_SIDE` for every kind. `Mute.COLUMN_CUT` and its two lang keys are gone.

- [ ] **Step 1:** Write the failing tests.
  - `SocketSpotsTest`: place 8 facing north at the origin gives sockets at (5.5, 8.458, 26.299) and (10.5, 8.458, 26.299) pixels; facing east turns them; the molded top row does not change.
  - `CableCodecsTest`: a speaker with place 5 survives a round trip; a saved speaker without the field reads as place 0.
  - `AmpLoadsTest`: one festival amp output feeding one line array speaker at 0 dB asks for 2 000 W; two chained ones ask for 4 000 W.
  - `RadiationPatternTest`: the block's mid band is wider horizontally than vertically.
  - `SpeakerGroupsTest`: 8 stacked line array speakers are one group (replaces the test on sixteen).
  - `ColumnCoverageTest`: 8 blocks with the aims of `ColumnCurve`, highest block first; keep its three assertions against the straight column and its distances (10, 30, 60, 100, 150).
  - `ColumnCoverageTest.fullColumnIsQuick`: `RadiationPattern.ofGroup` on 8 blocks ends within 2 s; put the measured time in the report.
- [ ] **Step 2:** Run `./gradlew test`. Expected: FAIL.
- [ ] **Step 3:** Implement. If a coverage assertion fails, report the levels and tune the cabinet or the sensitivity, never the test.
- [ ] **Step 4:** Run `./gradlew test`. Expected: PASS.
- [ ] **Step 5:** Commit: `Give speakers a place in their column`.

### Task 3: The blocks: line array speaker and bumper

**Files:**
- Create: `block/LineArrayBlock.java` (extends `LinkedSpeakerBlock`).
- Rewrite: `block/BumperBlock.java`, `block/ModulePlacement.java` → `block/ColumnPlacement.java`.
- Modify: `block/FestivalSubBlock.java` (no more `ColumnAnchor`), `block/SpeakerSupport.java`, `item/LinkedSpeakerItem.java`, `blockentity/LinkedSpeakerBlockEntity.java` (`device()` passes the place), `registry/LineArrayBlocks.java`, `registry/ModBlocks.java` (`linkedSpeakers()` includes it), `registry/ModBlockEntities.java`, loot and tag providers, `LineArrayModels.java`, lang files.
- Delete: `LineModuleBlock`, `LineModuleBlockEntity`, `LineColumns`, `PlacedLineModule`, `ColumnAnchor`, `ColumnAngles`, with their tests and the old `ColumnRules` parts.
- Test: GameTests `LineArrayGameTest`.

**Interfaces:**
- Consumes: `ColumnRules.spot`, `ColumnCurve.box`, `Device.speaker(model, facing, place)`.
- Produces: `LineArrayBlocks.SPEAKER` (id `line_array`), `LineArrayBlock.PLACE` (`IntegerProperty`, 0 to 8).

Rules:
- `getStateForPlacement`: the place from `ColumnRules.spot`, the facing of the block that holds it, null when refused. Counting ground speakers reads at most 8 blocks down, at placement only.
- `canSurvive`: place 1 under a bumper; place n under a hanging speaker of place n - 1; place 0 on a festival sub or on a speaker of place 0.
- `updateShape` also reacts to `UP` for a hanging speaker. No loop over the column: each block that falls updates the next.
- `outline`: the union of the two boxes of its place, turned to its facing, computed once per place and facing.
- Bumper: under a sturdy face; its shape fills the bottom 4 pixels of its cell (where the speaker hangs) plus a narrow stem up to the ceiling. It reacts to `UP` only and no longer clears the column itself. A piston cannot push it (`PushReaction.BLOCK`).
- Messages: `message.ravecraft.column_place` (« Se pose sous un bumper ou une enceinte line array, ou sur un caisson de festival ») and `message.ravecraft.column_full` (« Une colonne fait 8 enceintes au plus »).

- [ ] **Step 1:** Write the failing GameTests (reuse the click helpers of the current file).
  - `hangsUnderBumper`: 3 clicks on bottom faces give places 1, 2, 3 and the bumper's facing.
  - `standsOnFestivalSub`: 3 clicks give place 0 and the sub's facing.
  - `ninthIsRefused`, hanging and standing: no block, item kept.
  - `refusedWithoutSupport`: under stone, on stone and on a molded top: no block, item kept.
  - `middleBreakDropsBelow`: column of 8, break place 4: places 1 to 3 stay, 5 items lie around in all.
  - `middleBreakLoosensCables`: an amp output cabled to place 3, then 3 → 4 → 5 by hand; break place 4: place 3 is still fed, no cable is attached to 4 or 5, no cable item is lost.
  - `bumperLosingSupportDropsColumn`: 1 bumper and 3 speakers dropped.
  - `overhangStopsAnEntity`: an entity moved forward into the part of place 8 that sticks out of its cell stops before it.
  - `lowestSocketClicksFromBehind`: a cable click from 2 blocks behind place 8, aimed at its socket through `Level.clip`, hits that block and plugs in.
  - `grilleComesOff`: sneak-click removes the grille and gives it back.
  - `playerToColumn`: player → processor → festival amp → places 1 to 4, one output each: four fed speakers, each output asked for 2 000 W.
- [ ] **Step 2:** Run `./gradlew runGameTest`. Expected: the new tests fail.
- [ ] **Step 3:** Implement. Models stay borrowed from the molded top and sub, marked `// shortcut: temporary model, final art in Task 5`.
- [ ] **Step 4:** Run `./gradlew build codeQuality`. Expected: BUILD SUCCESSFUL.
- [ ] **Step 5:** Commit: `Hang line array speakers one under the other`.

### Task 4: The sound follows the curve

**Files:**
- Modify: `client/audio/render/LinkedGroup.java`, `core/acoustics/radiation/GroupShape.java`, the network tester report.
- Test: `GroupShapeTest`, GameTest `NetworkTesterGameTest`.

**Interfaces:**
- Consumes: `LineArrayBlock.PLACE`, `ColumnCurve.aimDeg`, `GroupShape.Oriented(pos, stepX, stepZ, tiltDeg)`.
- Produces: `boolean GroupShape.plain()`: one member with no tilt, so the kind's own pattern is enough.

- [ ] **Step 1:** Write the failing tests.
  - `GroupShapeTest.loneTiltedSpeakerIsNotPlain`; `loneLevelSpeakerIsPlain`; two speakers are never plain.
  - `NetworkTesterGameTest`: the tester on place 8 says 16°, on a molded top says nothing about an angle.
- [ ] **Step 2:** Run them. Expected: FAIL.
- [ ] **Step 3:** Implement. `LinkedGroup.read` keeps each member's state (facing and place), rebuilds the shape when either changes, and drops the shape only when it is `plain()`.
- [ ] **Step 4:** Run `./gradlew build codeQuality`. Expected: BUILD SUCCESSFUL.
- [ ] **Step 5:** Commit: `Aim line array sound along the curve`.

### Task 5: Final models and textures

**Files:**
- Create: `tools/textures/line_array.py` (family `speaker/line_array`), registered in `gen_textures.py` and `folders.py`.
- Modify: `LineArrayModels.java`, `RaveCraftClient` (grille tint, if not covered by `linkedSpeakers()`).

Sources of the picks: `art/proposals/linearray2/gen2.py` `module_d`, `family.py` `sub_a`, `hoist.py` `bumper_plain` (without `sockets4` and the plate that carries them), `curve.py` for the curve. These files are not committed: move what is needed into `tools/textures`, never import them.

- [ ] **Step 1:** Draw the block: two D modules, the socket plate and the LED on the lower one, the logo on both grilles. The grille uses the light grey tinted layer like the other speakers, not the dark one of the renders.
- [ ] **Step 2:** Write one model per place (0 to 8), with and without grille, all sharing the same textures. Each cube gets the pose of its module: moved by `up`/`back`, turned by `-aimDeg` on x. The generator computes the poses itself; `ColumnCurveTest.modelsMatch` reads the generated model of place 8 from the test classpath and compares its rotation with `ColumnCurve`, so the two cannot drift apart.
- [ ] **Step 3:** Draw the festival sub A (with and without grille) and the bumper A: its frame in the bottom 4 pixels of the cell, its shackle carried up to the ceiling by a short chain.
- [ ] **Step 4:** Blockstates by facing, grille, lit and place; item models from place 0, in 3D in hand and flat in the inventory. Remove the `shortcut:` marks of Task 3.
- [ ] **Step 5:** Regenerate; open the family preview; render with the Blockbench engine a column of 8 from the side, the front and the back, a stack on a sub, and two columns side by side. Fix holes and gaps.
- [ ] **Step 6:** Run `./gradlew build codeQuality`. Expected: BUILD SUCCESSFUL. Commit: `Draw the line array, the festival sub and the bumper`.

### Task 6: Recipes, creative tab and docs

**Files:** `registry/ModItems.java` (`LARGE_HORN_DRIVER`), `tools/textures/` (its icon), `datagen/TableRecipes.java`, item tag provider, `ModCreativeTabs`, both lang files, `ConventionTagsTest`, `docs/SPEC.md`.

**Gate:** the large horn driver (« Grand moteur d'aigus ») is a new item icon: show 3 or 4 rendered proposals to the user before drawing it.

Recipes (keys: `I` `c:ingots/iron`; `N` neodymium magnet; `R` reinforced membrane; `h` horn driver; `d` large horn driver; `G` speaker grille; `W` woofer; `L` large woofer; `A` passive crossover; `S` plastic casing, as in the molded top and sub; `f` female connector; `C` chain, by its common tag if Fabric has one, else the vanilla item):

| Result | Shape |
|---|---|
| Large horn driver | `NRN` / `IhI` |
| Line array speaker | `SdS` / `WGW` / `Adf` |
| Festival sub | `SSS` / `LGL` / `ASf` |
| Bumper | `C C` / `III` |

If a shape collides in the collision GameTest, swap two of its keys and say which in the report. The dyed grille recipe comes with `linkedSpeakers()`.

- [ ] **Step 1:** Add the new items to `ConventionTagsTest`; run it. Expected: FAIL.
- [ ] **Step 2:** Add the item, recipes, tags, translations and tab entries (after the molded sub: line array, festival sub, bumper; the large horn driver after the horn driver).
- [ ] **Step 3:** Update `docs/SPEC.md`: line array done, chain hoist listed as its own later PR.
- [ ] **Step 4:** Run `./gradlew build codeQuality`. Expected: BUILD SUCCESSFUL.
- [ ] **Step 5:** In `runClient`, check a column of 8 (front, back, side, hitbox outline with F3+B off and on, cables), a stack on two subs, grilles, dye, icons, and the sound while walking from 10 to 150 blocks. List what was not checked.
- [ ] **Step 6:** Commit: `Craft and document the line array`.
