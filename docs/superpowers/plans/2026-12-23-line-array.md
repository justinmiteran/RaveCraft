# Line Array Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Add the line array module, the festival sub and the bumper. Modules hang in a column under a bumper, or stand on a festival sub. Each module has its own angle, and the column sounds as one source whose pattern sums its tilted modules. This is the third PR of tranche 3 « Grands systèmes ».

**Architecture:** A column is a multiblock held by its bumper: the bumper's block entity keeps the ordered modules (angle step and grille each), invisible part blocks give collisions and clicks, and a block entity renderer draws the real hinged curve. Pure geometry (`ColumnGeometry`) in `core` gives each module's pose and the cells it touches; the column is one speaker whose pattern (`ColumnShape`) sums its tilted modules in power through the existing `RadiationPattern.ofGroup`. Everything is computed on events (add, remove, angle), never per tick.

**Tech Stack:** Java 25, Fabric 26.3 (Mojang names), JUnit 5, Fabric GameTests, Pillow texture generator, Blockbench MCP.

**Spec:** `docs/superpowers/specs/2026-12-22-big-systems-design.md` (§6 line array, §7 figures, §8 recipes, §9 edge cases, §10 PR 3, §11 tests).

**Revision (2026-12-23, after the user's review of Task 1):** the column is a **multiblock held by the bumper**, modules, festival subs and bumper are **1 block wide** (the user tried 2 and found it too wide), every speaker has a removable grille with the mod logo, and every element carries the logo. Tasks 1–3 are done as first written; Task 4's first version (one block per module, commit d8dc25c7) is replaced by the new Tasks 4–5. Task 1 is replaced by Task 1b.

**Branch:** `feat/line-array`, stacked on `feat/festival-amp` (PR #72), worktree `C:/Users/justi/Desktop/Projets/RaveCraft-linearray`.

## Global Constraints

- Follow CLAUDE.md:
  - Mojang names; core in pure Java, with a JUnit test for each new class.
  - No mutable static state.
  - Javadoc with `@param`/`@return` on public methods.
  - Cognitive complexity ≤ 15, at most 6 parameters, at most 400 lines per file, at most 25 methods per class.
  - ArchUnit `LAYERS` unchanged: `world` sees blocks only through interfaces it declares.
- `./gradlew build` and `./gradlew codeQuality` are green before any commit is called done.
- All three blocks are passive: they only sound behind an amplifier.
- **Module** (`line_array_module`, `SpeakerKind.LINE_ARRAY`): 2 × 10" woofers and one horn, very wide horizontally, very narrow vertically, 1 000 W, band 70 Hz – 20 kHz. **1 block wide**, low (half a block), trapezoid side cheeks, rigging front and back. It is an item; in the world it only exists inside a column.
- **Festival sub** (`festival_sub`, `SpeakerKind.FESTIVAL_SUB`): double 18", 2 500 W, band 30–120 Hz, 1 full block. It groups with neighbouring festival subs, like the other subs do.
- **Bumper** (`line_array_bumper`): 1 block. Hanging: against the bottom face of a sturdy block. Ground: on top of a festival sub, same facing.
- **Grilles:** module and festival sub have a grille on/off, toggled by sneak-click like the existing linked speakers (`LinkedSpeakerBlock.GRILLE`), with the mod logo on the grille. Every element (module, sub, bumper, compression driver) carries the logo.
- **Column = multiblock held by the bumper.** The bumper's block entity keeps the ordered modules (`step` 0..6 and `grille` each), at most **16**.
  - **Add:** with a module item, right-click the bottom face of the last module (hanging) or its top face (ground), like placing a block; on an empty column, the bumper's bottom face (hanging) or top face (ground).
  - **Draw:** a block entity renderer on the bumper draws every module at its true pose; each module hangs from the previous one by its front edge, so the column follows its real curve at any angle.
  - **Collide and click:** invisible part blocks (`line_array_part`) fill every cell a drawn module touches; their shape follows the modules in that cell; a click targets the module under the cursor. A part points to its bumper.
  - **Blocked cell:** adding a module or changing an angle that needs a cell that is neither air nor a part of the same column is refused with a message; nothing changes.
  - **Remove:** breaking a module (through a part) drops it and every module after it as items. Breaking the bumper, or the bumper losing its support, drops the whole column; cables become loose ends, as today.
  - **Sockets:** 4 inputs on the bumper's back (1 to 4, no dot, steel plate). The column is split top to bottom into 4 **zones** whose sizes differ by at most one module, larger ones on top (`ColumnGeometry.zones(n)`); input 1 feeds the top zone, input 4 the bottom one. An unplugged input leaves its zone silent. Modules have no sockets. The bumper is the cable device.
  - **What is plugged shows** (user's pick, « as if cabled by hand »): each plugged input draws a cable down the back of the column to the first module of its zone; each module has an LED on its back, green when its zone gets signal, dark otherwise (real state, never animated).
- **Angle:** the right-click screen « Colonne » has one slider per module, steps **0, 1, 2, 3, 5, 7, 10°**, and a side view of the curve. A module's angle is its gap with the previous one (the first: from horizontal). Every angle aims **down**, hanging or ground.
- The tester shows a module's **cumulative** angle.
- Angles live in the bumper. A module removed and added again is back at 0°.
- The screen's packet uses the `COMMAND` budget and the reach check; the server bounds every value it receives.
- **Sound:** each module radiates with its own pattern, tilted by its cumulative angle and placed at its **true pose on the curve**. Each fed zone is one sound source (at most 4 per column) with its input's channel, gain and band; for each listener, the gain of each band of a zone is the power sum of its modules (existing `RadiationPattern.ofGroup`, mids and highs).
  - The pattern is computed again only when the column changes (angle, module, cable, acoustic settings), off the render thread (`GroupPatterns`).
  - No interference calculation.
- **Edge cases:** an existing world changes in nothing without the new blocks. `Mute.COLUMN_CUT` (Task 2) is removed: a cut column no longer exists.
- **Amp load:** an input asks for `zone modules × module watts` from the amp output that feeds it. A column of 8 fits one festival amp (2 modules, 2 000 W per channel); a column of 16 needs two, bridged (4 modules, 4 000 W per output).
- **Figures:** speaker watts and profiles can be set in `config/ravecraft/server.json5`, like the existing speakers.
- **Recipes:** all three blocks are tier 4, with a new tier-4 component, the **compression driver** (`ravecraft:compression_driver`, « Moteur à compression »).
  - Common `c:` tags are checked at the source; new items go in `ConventionTagsTest`.
  - Lang en_us and fr_fr, creative tab, `mineable/pickaxe`.
  - The recipe collision GameTest must stay green.
- **Visuals:** 3 or 4 rendered proposals per block, item and screen, picked by the user before final drawing (CLAUDE.md textures: vanilla examples, faces per side, family folders, no black outline).
- Commits in English, imperative, with no Claude attribution line. Never push without the user's approval.

## Review Focus

1. A module broken in the middle of a hanging column of 8 (through any of its part cells): it and the modules after it drop as items, their parts are gone, the 3 remaining modules still sound — test in Task 5.
2. A 17th module added to a 16-module column, hanging or ground, is refused and the item is kept — tests in Task 4 (rules) and Task 5 (placement).
3. A forged angle packet (index -1 or ≥ size, step 7, a far or unloaded position, a block that is no bumper) changes nothing; an angle whose new curve needs a cell taken by stone is refused with a message and the old angle stays — test in Task 7.
4. A bumper whose support is broken, or a chunk unloaded and loaded again: no orphan part is left (a part whose bumper is gone removes itself on its next neighbour update or random tick, never by scanning) — test in Task 5.
5. Cables in inputs 1 and 3 of a column, then modules added and removed: the cables stay, zones are recomputed, each input's load follows its zone's module count, zones 2 and 4 stay silent — test in Task 6.

---

### Task 1: Visual concepts (art/proposals only, runs alongside Task 2)

**Files:** Create under `art/proposals/linearray/` only, never committed.

- [ ] **Step 1:** Render 3 or 4 concepts of each, from vanilla references and the existing speaker family (rubber and molded tops and subs):
  - the **module**: a wide, flat box with 2 woofers and a horn, and on its back the speaker plate of the head;
  - the **festival sub**: double 18";
  - the **bumper**: a frame under a block;
  - the **compression driver** item icon.
- [ ] **Step 2:** Render 2 or 3 mockups of the « Colonne » screen. The side view must show real values: each module's aim line from its cumulative angle.
- [ ] **Step 3:** Check how a block model can show a tilt in 26.3. Read `BlockElementRotation` in the decompiled client sources (`.gradle/loom-cache/minecraftMaven/net/minecraft/minecraft-clientOnly-*/26.3/*-sources.jar`) and note which angles an element accepts. Render a column of 8 curved modules with that method.
- [ ] **Step 4:** Make one contact sheet per family; the controller shows them to the user. The user's picks gate Task 8 only.

### Task 2: Core: kinds, profiles, column rules, angles

**Files:**
- Modify: `core/speaker/SpeakerKind.java`, `StackRules.java`; `core/acoustics/DeviceProfile.java` and `DeviceProfiles.java` (defaults); `core/acoustics/radiation/Cabinets.java`; `core/cable/signal/Mute.java`.
- Create: `core/speaker/ColumnRules.java`, `core/speaker/ColumnAngles.java`.
- Test: `ColumnRulesTest`, `ColumnAnglesTest`, `StackRulesTest`, `CabinetsTest` (or the existing one), `DeviceProfilesTest`.

**Interfaces — Produces:**
- `SpeakerKind.LINE_ARRAY("line_array_module")` and `SpeakerKind.FESTIVAL_SUB("festival_sub")`. Both are `passive()`, neither is `isHome()`. `StackRules.isSub(FESTIVAL_SUB)` is true.
- `StackRules.accepts(LINE_ARRAY, below)` is true only for the new `Support.FESTIVAL_SUB` and `Support.LINE_MODULE`. `supportOf(FESTIVAL_SUB) == Support.FESTIVAL_SUB`, `supportOf(LINE_ARRAY) == Support.LINE_MODULE`.
- On `FESTIVAL_SUB` and `LINE_MODULE`, the other kinds follow today's rule for a sub and a top, respectively. A festival sub stands on `GROUND` or a sub.
- `ColumnRules` (pure):
  - `MAX_MODULES = 16`;
  - `enum Hang { BUMPER, MODULE, NONE }`;
  - `static boolean mayHang(Hang above)`: true for `BUMPER` and `MODULE`;
  - `static boolean fits(int modulesNow)`: true while `modulesNow < MAX_MODULES`;
  - `record Column(int size, int headIndex, boolean anchored)`, with `boolean cut()` returning `!anchored`.
- `ColumnAngles` (pure):
  - `STEPS_DEG = List.of(0, 1, 2, 3, 5, 7, 10)`;
  - `static int degrees(int step)` clamps the step to `[0, 6]`;
  - `static List<Integer> cumulative(List<Integer> steps)` takes the steps from top to bottom and returns the running sums in degrees;
  - `static int aimBucket(int cumulativeDeg, int bucketDeg, int maxBucket)` gives the block state value of the tilted model; Task 8 fixes the bucket from Task 1's check.
- `Mute.COLUMN_CUT("column_cut")`.
- `DeviceProfile` defaults for `LINE_ARRAY` (1 000 W, low cut 70 Hz, high cut 0) and `FESTIVAL_SUB` (2 500 W, low cut 30 Hz, high cut 120 Hz). Sensitivity: the molded top's value + 3 dB for the module, and the molded sub's value + 4 dB for the sub. These are starting values, tuned in Task 3.
- `Cabinets.of(LINE_ARRAY)`: width 1, height 0.5, two 0.13 m-radius woofers side by side and a horn between them (the molded top's horn driver, crossed at the molded top's frequency). `Cabinets.of(FESTIVAL_SUB)`: two 0.23 m-radius woofers, one above the other.

- [ ] **Step 1:** Write the failing tests:
  - `ColumnAnglesTest.cumulativeRunsDown`: steps `[0,1,2,3]` give `[0,1,3,6]`.
  - `ColumnAnglesTest.stepsAreClamped`: step -1 gives 0°, step 9 gives 10°.
  - `ColumnRulesTest.sixteenIsTheMost`: `fits(15)` is true, `fits(16)` is false.
  - `ColumnRulesTest.onlyBumperOrModuleHolds`: `mayHang(BUMPER)` and `mayHang(MODULE)` are true, `mayHang(NONE)` is false.
  - `StackRulesTest.moduleStandsOnlyOnFestivalSubOrModule`: true on `FESTIVAL_SUB` and `LINE_MODULE`, false on `GROUND`, `SUB`, `TOP`, `STAND` and `NONE`.
  - `StackRulesTest.festivalSubIsASub`.
  - A test that every `SpeakerKind` has a cabinet and a default profile.
- [ ] **Step 2:** Run `./gradlew test`. Expected: compile failure, then those tests fail.
- [ ] **Step 3:** Implement. Every `switch` over `SpeakerKind` or `Support` that becomes non-exhaustive gets its new cases. Read their uses (grep `SpeakerKind.` and `Support.`) and keep the old kinds' results unchanged.
- [ ] **Step 4:** Run `./gradlew test`. Expected: PASS.
- [ ] **Step 5:** Commit: `Add the line array and festival sub kinds and column rules`.

### Task 3: Core: tilted groups and column coverage

**Files:**
- Modify: `core/acoustics/radiation/GroupShape.java`, `SpeakerGroups.java`.
- Test: `GroupShapeTest`, `SpeakerGroupsTest`, new `ColumnCoverageTest`.

**Interfaces:**
- Consumes: Task 2's `ColumnAngles`, `ColumnRules.MAX_MODULES`, `SpeakerKind.LINE_ARRAY`.
- Produces:
  - `GroupShape.Member(int right, int up, int front, int turns, int tiltDeg)`;
  - `GroupShape.Oriented(DevicePos pos, int stepX, int stepZ, int tiltDeg)`, with a 3-argument constructor that keeps `tiltDeg = 0` for existing callers;
  - `placed(...)` subtracts `tiltDeg` from each driver's `elevationDeg` (the module aims down; positions stay on the block grid);
  - the record equality covers the tilt, so the `GroupPatterns` cache tells tilts apart;
  - `SpeakerGroups.MAX_SIDE` stays 8 for every kind except `LINE_ARRAY`, whose vertical span may reach `ColumnRules.MAX_MODULES`.

- [ ] **Step 1:** Write the failing tests:
  - `GroupShapeTest.tiltLowersEveryDriver`: a member tilted 7° gives drivers whose elevation is 7° lower.
  - `GroupShapeTest.tiltsMakeDistinctShapes`.
  - `SpeakerGroupsTest.sixteenModulesAreOneGroup`, and nine stacked rubber tops are still split.
  - `ColumnCoverageTest` (Review Focus 4): build the patterns of 8 modules stacked at 10 blocks high, once straight (all 0°) and once curved (steps 0,1,2,3,5,7,10,10), with `RadiationPattern.ofGroup`. Take the mid-band level heard at ear height (1.6 blocks) at 10, 30, 60, 100 and 150 blocks in front, with the same distance law the client uses (`Propagation`). Assert that the straight column is louder at 150 blocks, and that the curved column's max-to-min spread over those points is smaller than the straight one's.
- [ ] **Step 2:** Run `./gradlew test`. Expected: the new tests fail.
- [ ] **Step 3:** Implement. If `ColumnCoverageTest` fails only because of the starting figures, tune the module's cabinet or sensitivity from Task 2 (not the test), and write the values you kept in the report.
- [ ] **Step 4:** Run `./gradlew test`. Expected: PASS.
- [ ] **Step 5:** Commit: `Tilt the members of a speaker group`.

### Task 4: Core: column geometry and column sound shape

Replaces the column part of Task 2 and extends Task 3 to poses off the block grid.

**Files:**
- Create: `core/speaker/ColumnGeometry.java`, `core/speaker/ModulePose.java`, `core/acoustics/radiation/ColumnShape.java`.
- Modify: `core/acoustics/radiation/GroupShape.java` (extract the driver placement so it takes `double` offsets).
- Test: `ColumnGeometryTest`, `ColumnShapeTest`, `SpeakerGroupsTest`, `CabinetsTest`, `ColumnCoverageTest` (moved to `ColumnShape`).

**Interfaces — Produces:**
- `record ModulePose(double up, double front, double tiltDeg)`: the module's hinge point (front top edge for a hanging column, front bottom edge for a ground column), relative to the bumper's attach point, in blocks; `up` is negative below a hanging bumper; `front` is toward the audience.
- `ColumnGeometry` (pure, all `static`):
  - constants `MODULE_HEIGHT = 0.5`, `MODULE_DEPTH = 0.75` (blocks; Task 8 may retune them after the user's picks, the tests use the constants);
  - `List<ModulePose> poses(boolean hanging, List<Integer> steps)`: cumulative angles from `ColumnAngles.cumulative`; each module hangs from the previous one's front edge and turns down by its cumulative angle;
  - `Set<Cell> cells(boolean hanging, List<Integer> steps)` with `record Cell(int up, int front)`: the side-view cells (relative to the bumper cell);
  - `List<Box> boxes(boolean hanging, List<Integer> steps, Cell cell)` with `record Box(double minUp, double maxUp, double minFront, double maxFront)` in cell-local 0..1 coordinates: the axis-aligned bounds of each module's rotated box clipped to that cell (for collision shapes);
  - `int[] zones(int modules)`: the module count of each of the 4 zones, top first, sizes differing by at most one, larger on top;
  - `int moduleAt(boolean hanging, List<Integer> steps, double up, double front)`: the index of the module whose rotated box contains that side-view point, or the nearest one; -1 for an empty column.
- `ColumnShape(Facing stepX/stepZ as in GroupShape.Oriented, boolean hanging, List<Integer> steps, int zone)` (zone -1 = all modules) → `Cabinet group()`, `List<Cabinet> members()` built with the shared driver placement, each module at its pose and tilt; equal shapes are equal records (for the `GroupPatterns` cache).

- [ ] **Step 1:** Write the failing tests:
  - `ColumnGeometryTest.straightColumnHangsStraight`: 4 modules at step 0 → `up` = 0, -0.5, -1.0, -1.5, `front` all 0, tilt all 0.
  - `curvedColumnBendsBackUnderTheFront`: steps 0,3,5,6 (0,3,8,15°) → tilt 0,3,8,15 and each next hinge is the previous module's front-bottom edge after rotation (`front` decreases, `up` decreases by less than 0.5).
  - `groundColumnStacksUp`: hanging = false → `up` = 0, 0.5, 1.0.
  - `cellsCoverTheDrawnModules`: a straight column of 4 occupies cells (−1,0) and (−2,0) only (2 modules per cell); a curve of 8 at max steps reaches a cell with `front` = −1.
  - `boxesStayInsideTheCell` for every cell of a curved 8.
  - `moduleAtFindsTheModuleUnderThePoint`.
  - `ColumnShapeTest.equalStepsMakeEqualShapes`, `tiltLowersEveryDriver`.
  - Port `ColumnCoverageTest` to `ColumnShape` with the same three assertions and the same figures (8 modules, bumper 10 blocks high, ear 1.6, points 10/30/60/100/150).
- [ ] **Step 2:** Run `./gradlew test`. Expected: compile failure, then the new tests fail.
- [ ] **Step 3:** Implement. Leave `ColumnRules.Hang`, `mayHang`, `Column` and `Mute.COLUMN_CUT` in place: Task 5 removes them with the world classes that use them.
- [ ] **Step 4:** Run `./gradlew build codeQuality`. Expected: BUILD SUCCESSFUL.
- [ ] **Step 5:** Commit: `Compute line array columns off the block grid`.

### Task 5: World: bumper multiblock, part blocks, 2-wide festival sub

Replaces commit d8dc25c7's one-block-per-module design.

**Files:**
- Delete: `block/LineModuleBlock.java`, `blockentity/LineModuleBlockEntity.java`, `world/.../LineColumns.java`, `PlacedLineModule.java`, `ColumnAnchor.java` (if no longer needed), and their tests.
- Create: `blockentity/BumperBlockEntity.java`, `block/LineArrayPartBlock.java`, `blockentity/LineArrayPartBlockEntity.java`, `item/LineModuleItem.java`, `world/speaker/LineArrayColumn.java` (world interface the bumper block entity implements: `hanging()`, `steps()`, `grilles()`, `facing()`, `pos()`), `world/speaker/ColumnEdits.java` (add, remove from index, set step: each checks cells, places or removes parts, returns a refusal or success).
- Modify: `core/speaker/ColumnRules.java` (keep `MAX_MODULES` and `fits`; remove `Hang`, `mayHang`, `Column` and their tests), `core/cable/signal/Mute.java` (remove `COLUMN_CUT` and its lang keys), `block/BumperBlock.java` (hanging or ground, sockets, `canSurvive`), `registry/LineArrayBlocks.java`, `registry/ModBlockEntities.java`, `registry/ModItems.java` (the module becomes an item, no block), `core/cable/device/SocketSpots.java` (bumper sockets; module entry removed), lang, loot.
- Test: GameTests `LineArrayGameTest` (rewritten).

**Interfaces — Produces:**
- `BumperBlock`: `FACING`, `HANGING` (boolean); holds `BumperBlockEntity`.
- `BumperBlockEntity` saves `"modules"` as a list of `{step, grille}` (at most 16, values clamped when read), implements `LineArrayColumn`, `CableDevice` and the speaker interfaces the cable network uses to find speakers (as `LinkedSpeakerBlockEntity` does), kind `LINE_ARRAY`. It syncs its modules to the client (update packet) for Task 8's renderer and Task 6's sound.
- `LineArrayPartBlock`: invisible (`RenderShape.INVISIBLE`), no item, no loot; its block entity keeps the bumper's position. `getShape`/`getCollisionShape` from `ColumnGeometry.boxes`, read through the bumper; an empty shape if the bumper is gone. On neighbour update or random tick, a part whose bumper is gone or does not list its cell removes itself (Review Focus 4).
- `LineModuleItem.useOn`: on a bumper face or the last module's part face as in Global Constraints → `ColumnEdits.add`; consumes one item on success; on refusal shows the message (`ravecraft.line_array.refused.full`, `.blocked`, `.wrong_face`) and keeps the item.
- Breaking a part: `ColumnEdits.removeFrom(index)` with the module under the player's hit point (`ColumnGeometry.moduleAt`), drops that module and every later one as items (one module item each). Breaking the bumper or its losing support drops the bumper and all modules and removes all parts.
- Sneak-click on a part with an empty hand toggles that module's grille; on a festival sub, as on the existing linked speakers.

- [ ] **Step 1:** Write the failing GameTests:
  - `bumperHangsUnderSturdyBlockOnly`, `bumperStandsOnFestivalSub`.
  - `addingModulesFillsParts`: 4 modules at 0° under a bumper → parts in the 2 cells below; the bumper lists 4 modules; 4 items consumed.
  - `addingNeedsTheBottomFace`: clicking the side of the last module adds nothing.
  - `seventeenthIsRefused` (hanging and ground) — item kept (Review Focus 2).
  - `blockedCellRefuses`: stone in the cell the next module needs → refused with `.blocked`, item kept.
  - `middleBreakDropsTheRest` (Review Focus 1).
  - `bumperLosingSupportDropsColumn` and `noOrphanParts` (Review Focus 4).
  - `grilleToggles` on a module and on a festival sub.
- [ ] **Step 2:** Run `./gradlew runGameTest`. Expected: the new tests fail.
- [ ] **Step 3:** Implement. Temporary rendering: none for modules (parts invisible, the renderer comes in Task 8); bumper and sub reuse existing models marked `// shortcut: temporary model, final art in Task 8`.
- [ ] **Step 4:** Run `./gradlew build codeQuality`. Expected: BUILD SUCCESSFUL.
- [ ] **Step 5:** Commit: `Hold line array columns in the bumper`.

### Task 6: Signal and sound of a column

**Files:**
- Modify: `core/cable/device/Device.java` (`Speaker` with `units`), `core/cable/signal/AmpLoads.java`, `world/audio/PlayerOutputs.java`, `world/cable/CableNetwork.java` (tester: module count and cumulative angles), `client/audio/render/LinkedGroup.java` and `RenderOutput.java` (a bumper gives a `ColumnShape` pattern).
- Test: `AmpLoadsTest`, a JUnit timing check, GameTests `LineArrayGameTest`.

**Interfaces:**
- Consumes: Task 4's `ColumnShape`, `ColumnGeometry`; Task 5's `LineArrayColumn`.
- Produces:
  - `Device.Speaker(SpeakerKind model, Facing4 facing, int units)`, 2-argument constructor gives `units = 1`. The bumper is a device with 4 input sockets; each input is its own speaker endpoint with `units` = its zone's module count (0 → silent, no load).
  - `AmpLoads` demand is `units × watts(kind) × gain`.
  - `PlayerOutputs.load`: each fed bumper input adds one `SpeakerOutput` of kind `LINE_ARRAY` at its zone's acoustic centre (mean of its module poses), with its block = the bumper and its zone index.
  - Client: an output whose block is a bumper builds its pattern from `ColumnShape(facing, hanging, steps, zone)` (only that zone's modules) read from the bumper's synced data, through `GroupPatterns` (off the render thread); a change of steps rebuilds it. The bumper syncs which inputs are fed for the LEDs and cables of Task 8.
  - The tester on a bumper or part shows the module count and, for the targeted module, its cumulative angle.

- [ ] **Step 1:** Write the failing tests:
  - `AmpLoadsTest.zoneCountsItsModules`: a zone of 4 modules on a 5 000 W bridged output at 0 dB asks for 4 000 W.
  - `ColumnGeometryTest.zonesSplitTopFirst`: 8 → 2,2,2,2; 6 → 2,2,1,1; 3 → 1,1,1,0; 16 → 4,4,4,4.
  - `ColumnShapeTimingTest`: `RadiationPattern.ofGroup` for 16 modules at max steps finishes under 2 s (report the measured time).
  - GameTest `playerProcessorFestivalAmpColumn`: player → processor → festival amp (4 channels) → bumper inputs 1–4 with 8 modules; four outputs of kind `LINE_ARRAY`, each with its processor output's band.
  - GameTest `zonesFollowModules` (Review Focus 5).
- [ ] **Step 2:** Run them. Expected: FAIL.
- [ ] **Step 3:** Implement. A column change clears the `PlayerOutputs` cache through the same change notice the cable system uses when a device changes.
- [ ] **Step 4:** Run `./gradlew build codeQuality`. Expected: BUILD SUCCESSFUL.
- [ ] **Step 5:** Commit: `Feed and hear line array columns`.

### Task 7: The « Colonne » screen and its packet

**Files:**
- Create: `network/payload/ColumnAnglePayload.java`, `network/LineArrayNetwork.java` (following `ProcessorNetwork`), `client/screen/ColumnScreen.java`, `world/ColumnScreens.java` (following `ProcessorScreens`).
- Modify: `BumperBlock` and `LineArrayPartBlock` (right-click with an empty hand opens it), `ModPayloads`, lang files.
- Test: GameTests `LineArrayNetworkGameTest`.

**Interfaces — Produces:**
- `ColumnAnglePayload(BlockPos bumper, int index, int step)`. The server checks, in order: `SpeakerNetwork.allowCommand`; reach (`isWithinBlockInteractionRange(pos, 1.0)`), chunk loaded, block entity is a `BumperBlockEntity`; `index` in the column; `step` in `[0, 6]`; then `ColumnEdits.setStep`, which refuses when the new curve needs a blocked cell (message `ravecraft.line_array.refused.blocked` sent to the player). Anything else is dropped without a word.
- The screen has one slider per module with the 7 steps and a side view of each module from `ColumnGeometry.poses` (real values; nothing moves with no column).

- [ ] **Step 1:** Write the failing GameTests (Review Focus 3): `angleIsApplied` (step saved, parts follow the new curve), `forgedAnglesAreIgnored`, `blockedCurveIsRefused`.
- [ ] **Step 2:** Run them. Expected: FAIL.
- [ ] **Step 3:** Implement. Layout from the user's screen pick (Task 1b), or a plain functional layout marked `shortcut:` until then.
- [ ] **Step 4:** Run `./gradlew build codeQuality`. Expected: BUILD SUCCESSFUL.
- [ ] **Step 5:** Commit: `Set line array angles from the column screen`.

### Task 1b: New visual concepts (art/proposals only; gates Task 8)

- [ ] **Step 1:** From photos-style references of real festival line array modules (wide, low, trapezoid side cheeks, rigging links front and back, slot horn between two 10"), render 3–4 concepts each of: the module (1 block wide, **with and without grille**, mod logo on the grille; a column of 8 curved drawn hinged at the front), the festival sub (1 block wide, with and without grille, logo), the bumper (1 block wide, logo, with the sockets on its back), the compression driver item (with the logo). Reuse the mod logo from the existing speaker textures (`tools/textures/linked_speakers.py` and `home_speakers.py` draw it).
- [ ] **Step 2:** 2–3 mockups of the « Colonne » screen (real values).
- [ ] **Step 3:** Contact sheets in `art/proposals/linearray2/`; the controller shows them to the user.

### Task 8: Rendering, art, items, recipes, docs

**Files:** `client/render/LineArrayRenderer.java` (block entity renderer of the bumper, following `MixerRenderer`), extra models loaded for the module (with and without grille), `tools/textures/` (speaker family), `datagen/model/` (`LineArrayModels`), `registry/ModItems.java` (`COMPRESSION_DRIVER`), `datagen/TableRecipes.java`, `RaveCraftBlockTagProvider` (`mineable/pickaxe`), `ModCreativeTabs.displayItems`, lang en_us and fr_fr, `ConventionTagsTest`, `docs/SPEC.md`, `RaveCraftClient` (register the renderer and a `CableRenderer` for the bumper's block entity type).

Recipes. Keys: `I` `iron()` (`c:ingots/iron`); `N` neodymium magnet; `R` reinforced membrane; `h` horn driver; `d` compression driver; `W` woofer; `L` large woofer; `x` passive crossover; `P` plastic casing; `f` female connector; `t` molded top; `s` molded sub; `C` the chain (common tag if Fabric has one in `ConventionalItemTags`, else the vanilla chain item, id checked in 26.3).
- `"NRN"`, `"IhI"` → compression driver.
- `"PdP"`, `"WtW"`, `"PxP"` → module.
- `"PLP"`, `"LsL"`, `"PfP"` → festival sub.
- `"III"`, `"C C"` → bumper.
- Whichever collides in the collision GameTest gets the nearest free shape; the report says which.

- [ ] **Step 1:** Draw the user's picks from Task 1b in the texture generator; regenerate and look at the family previews.
- [ ] **Step 2:** The renderer draws each module of the bumper's list at its `ColumnGeometry.poses` pose (with or without grille), its back LED from the fed-zone state, and a hand-run cable from each plugged input down the back to its zone's first module, from the bumper's synced data; verify the extra-model loading and block entity renderer APIs of 26.3 in the decompiled sources and `MixerRenderer` first. Final models for the bumper (4 inputs) and the festival sub (with and without grille). Remove every `shortcut:` that points to Task 8.
- [ ] **Step 3:** Item, recipes, tags, lang, creative tab (module, festival sub, bumper after the molded sub; compression driver after the horn driver), `ConventionTagsTest`.
- [ ] **Step 4:** Update `docs/SPEC.md` (tranche 3: line array as a multiblock, its figures in `server.json5`).
- [ ] **Step 5:** Run `./gradlew build codeQuality`. Expected: BUILD SUCCESSFUL.
- [ ] **Step 6:** In `runClient` (the user's world or a test world), screenshot a hanging column of 8 curved from the side, front and back, a ground stack on 2 subs, grilles on and off, and the inventory icons; fix holes, gaps between modules, or misaligned sockets.
- [ ] **Step 7:** Commit: `Draw and document the line array`.
