# Line Array Implementation Plan

> **OBSOLETE: do not execute.** The spec (§6) was redesigned with one real block per column cell. This plan is rewritten once the new spec is approved.

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Add the line array module, the festival sub, the bumper and the chain hoist. Modules hang in a column under a bumper (itself under a sturdy block or a chain hoist), or stand on a festival sub. Each module has its own angle and its own two sockets, cabled by hand. This is the third PR of tranche 3 « Grands systèmes ».

**Architecture:** A column is a multiblock held by its bumper: the bumper's block entity keeps the ordered modules (angle step and grille each), invisible part blocks give collisions and clicks, and a block entity renderer draws the real hinged curve. For the cable network the whole column is **one device at the bumper's position** (`Device.Column`), with two sockets per module whose spots come from the module poses. Pure geometry (`ColumnGeometry`) in `core` gives each module's pose and the cells it touches; the modules fed by the same signal form one source whose pattern (`ColumnShape`) sums them in power through `RadiationPattern.ofGroup`. The chain hoist moves the bumper one block at a time with the existing `DeviceMoves.move`. Everything is computed on events, never per tick.

**Tech Stack:** Java 25, Fabric 26.3 (Mojang names), JUnit 5, Fabric GameTests, Pillow texture generator, Blockbench render engine.

**Spec:** `docs/superpowers/specs/2026-12-22-big-systems-design.md` (§6 line array, §7 figures, §8 recipes, §9 edge cases, §10 PR 3, §11 tests).

**Revisions:**
- 2026-12-23, after Task 1: the column is a **multiblock held by the bumper**; modules, festival subs and bumper are **1 block wide**; every speaker has a removable grille with the logo. Tasks 1–3 are done as first written; Task 4's first version (commit d8dc25c7) is replaced by Tasks 4–5.
- 2026-12-23, user's picks: module **D**, festival sub **A**, bumper **A without logo or socket**, chain hoist **A**. The bumper's 4 inputs and the column zones are dropped: **each module is cabled by hand**, like the chained speakers of today. New: the **chain hoist** (Task 6b). Renders and `.bbmodel` sources of the picks: `art/proposals/linearray2/bb/` in the main checkout (`module_d`, `sub_a`, `hoist_a` with `bumper_plain`).

**Branch:** `feat/line-array`, stacked on `feat/festival-amp` (PR #72), worktree `C:/Users/justi/Desktop/Projets/RaveCraft-linearray`.

## Global Constraints

- Follow CLAUDE.md:
  - Mojang names; core in pure Java, with a JUnit test for each new class.
  - No mutable static state.
  - Javadoc with `@param`/`@return` on public methods.
  - Cognitive complexity ≤ 15, at most 6 parameters, at most 400 lines per file, at most 25 methods per class.
  - ArchUnit `LAYERS` unchanged: `world` sees blocks only through interfaces it declares.
- `./gradlew build` and `./gradlew codeQuality` are green before any commit is called done.
- All speakers are passive: they only sound behind an amplifier.
- **Module** (`line_array_module`, `SpeakerKind.LINE_ARRAY`): 2 × 10" woofers and one horn, very wide horizontally, very narrow vertically, 1 000 W, band 70 Hz – 20 kHz. **1 block wide**, half a block high, trapezoid side cheeks, rigging front and back; design D (touring steel frame, visible rigging bars, logo on the left of the grille). It is an item; in the world it only exists inside a column.
- **Festival sub** (`festival_sub`, `SpeakerKind.FESTIVAL_SUB`): double 18", 2 500 W, band 30–120 Hz, 1 full block, design A (two 18" side by side, ports above and below, the module's cheeks and link plates). It groups with neighbouring festival subs, like the other subs do, and has the two sockets of today's speakers.
- **Bumper** (`line_array_bumper`): 1 block, design A (flat steel frame, shackle in the middle), **no logo, no socket**. Hanging: against the bottom face of a sturdy block or of a chain hoist. Ground: on top of a festival sub, same facing.
- **Chain hoist** (`chain_hoist`): design A (black motor with a yellow band, hanging by its hook, chain bag on the side). Under a sturdy block; moves its column **one block at a time**, chain at most **16 blocks** (Task 6b).
- **Grilles:** module and festival sub have a grille on/off, toggled by sneak-click like the existing linked speakers (`LinkedSpeakerBlock.GRILLE`), with the mod logo on the grille. Module, sub and compression driver carry the logo; the bumper and the hoist do not.
- **Column = multiblock held by the bumper.** The bumper's block entity keeps the ordered modules (`step` 0..6 and `grille` each), at most **16**.
  - **Add:** with a module item, right-click the bottom face of the last module (hanging) or its top face (ground), like placing a block; on an empty column, the bumper's bottom face (hanging) or top face (ground).
  - **Draw:** a block entity renderer on the bumper draws every module at its true pose; each module hangs from the previous one by its front edge.
  - **Collide and click:** invisible part blocks (`line_array_part`) fill every cell a drawn module touches; their shape follows the modules in that cell; a click targets the module under the cursor. A part points to its bumper.
  - **Blocked cell:** adding a module, changing an angle or a hoist step that needs a cell that is neither air nor a part of the same column is refused with a message; nothing changes.
  - **Remove:** breaking a module (through a part) drops it and every module after it as items; their cables become loose ends. Breaking the bumper or the hoist, or losing the support, drops the whole column; cables become loose ends, as today.
- **Sockets** (user's pick, « on branche les enceintes manuellement »): each module has on its back the two sockets of today's speakers (steel plate, copper line between them, plug into either). The cable network sees the column as **one device at the bumper's position**, `Device.Column`, with sockets `2i` and `2i+1` for module `i`; their spots come from the module's pose. A cable click on a part targets the socket of the module under the cursor (nearest of its two). The signal passes through a module from one socket to the other, as through today's chained speakers; a module fed on both sockets stays silent, as today. `Device.MAX_SOCKETS` becomes 32.
- **Cables follow the modules:** a cable end on a module is drawn at its socket, at its true place on the curve; it follows when an angle changes or the hoist steps. A cable that becomes too long turns into a loose end.
- **What is plugged shows:** the cables themselves, and on each module's back an LED, green when the module gets signal, dark otherwise (real state, never animated).
- **Angle:** the right-click screen « Colonne » has one slider per module, steps **0, 1, 2, 3, 5, 7, 10°**, and a side view of the curve. A module's angle is its gap with the previous one (the first: from horizontal). Every angle aims **down**, hanging or ground. The tester shows a module's **cumulative** angle. Angles live in the bumper; a module removed and added again is back at 0°.
- Every new packet uses the `COMMAND` budget and the reach check; the server bounds every value it receives.
- **Sound:** each module radiates with its own pattern, tilted by its cumulative angle and placed at its true pose on the curve. The modules of a column reached by the same signal (same amp output, so same channel, gain and band) form **one sound source**; for each listener, the gain of each band of a source is the power sum of its modules (`RadiationPattern.ofGroup`). An unfed module is silent.
  - The pattern is computed again only when the column changes (angle, module, cable, hoist step, acoustic settings), off the render thread (`GroupPatterns`).
  - No interference calculation.
- **Amp load:** an amp output asks for `modules it feeds × 1 000 W`, like chained speakers today. A column of 8 cabled in pairs fits one festival amp (2 000 W per output); a column of 16 cabled in fours needs two, bridged (4 000 W per output).
- **Edge cases:** an existing world changes in nothing without the new blocks. `Mute.COLUMN_CUT` (Task 2) is removed.
- **Figures:** speaker watts and profiles can be set in `config/ravecraft/server.json5`, like the existing speakers.
- **Recipes:** module, sub, bumper and hoist are tier 4, with a new tier-4 component, the **compression driver** (`ravecraft:compression_driver`, « Moteur à compression »).
  - Common `c:` tags are checked at the source; new items go in `ConventionTagsTest`.
  - Lang en_us and fr_fr, creative tab, `mineable/pickaxe`.
  - The recipe collision GameTest must stay green.
- **Visuals:** 3 or 4 rendered proposals per block, item and screen, picked by the user before final drawing (CLAUDE.md textures: vanilla examples, faces per side, family folders, no black outline).
- Commits in English, imperative, with no Claude attribution line. Never push without the user's approval.

## Review Focus

1. A module broken in the middle of a hanging column of 8 (through any of its part cells): it and the modules after it drop as items, their cables become loose ends, the remaining modules still sound — test in Task 5.
2. A 17th module added to a 16-module column, hanging or ground, is refused and the item is kept — tests in Task 4 (rules) and Task 5 (placement).
3. A forged angle or hoist packet (index -1 or ≥ size, step 7, a far or unloaded position, a block that is not a bumper or hoist) changes nothing; an angle or step whose new cells hold stone is refused with a message — tests in Tasks 6b and 7.
4. A bumper whose support is broken, a hoist step, or a chunk unloaded and loaded again: no orphan part is left (a part whose bumper is gone or does not list its cell removes itself on its next neighbour update or random tick, never by scanning) — tests in Tasks 5 and 6b.
5. An amp output cabled to module 0, then module 0 to module 1 by hand, then module 1 removed: module 0 still sounds, the cable from 0 to 1 is a loose end, the output's load falls from 2 000 W to 1 000 W — test in Task 6.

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
- Test: `ColumnGeometryTest`, `ColumnShapeTest`, `ColumnCoverageTest` (moved to `ColumnShape`).

**Interfaces — Produces:**
- `record ModulePose(double up, double front, double tiltDeg)`: the module's hinge point (front top edge for a hanging column, front bottom edge for a ground column), relative to the bumper's attach point, in blocks; `up` is negative below a hanging bumper; `front` is toward the audience.
- `ColumnGeometry` (pure, all `static`):
  - constants `MODULE_HEIGHT = 0.5`, `MODULE_DEPTH = 0.75` (blocks; the tests use the constants);
  - `List<ModulePose> poses(boolean hanging, List<Integer> steps)`: cumulative angles from `ColumnAngles.cumulative`; each module hangs from the previous one's front edge and turns down by its cumulative angle;
  - `Set<Cell> cells(boolean hanging, List<Integer> steps)` with `record Cell(int up, int front)` (side-view cells relative to the bumper cell);
  - `List<Box> boxes(boolean hanging, List<Integer> steps, Cell cell)` with `record Box(double minUp, double maxUp, double minFront, double maxFront)` in cell-local 0..1 coordinates (collision shapes);
  - `int moduleAt(boolean hanging, List<Integer> steps, double up, double front)`: the module whose rotated box contains that side-view point, or the nearest one; -1 for an empty column;
  - `Socket socket(boolean hanging, List<Integer> steps, int module, int side)` with `record Socket(double up, double front)`: the side-view spot of socket `side` (0 or 1) on the module's back, at the module's pose (the two sockets of one module share the spot in side view; their left-right offset is the speaker one in `SocketSpots`).
- `ColumnShape(int stepX, int stepZ, boolean hanging, List<Integer> steps, Set<Integer> modules)`: the shape of the listed modules only → `Cabinet group()`, `List<Cabinet> members()` built with the shared driver placement, each module at its pose and tilt; equal shapes are equal records (for the `GroupPatterns` cache).

- [ ] **Step 1:** Write the failing tests:
  - `ColumnGeometryTest.straightColumnHangsStraight`: 4 modules at step 0 → `up` = 0, -0.5, -1.0, -1.5, `front` all 0, tilt all 0.
  - `curvedColumnBendsBackUnderTheFront`: steps 0,3,5,6 (0,3,8,15°) → tilt 0,3,8,15 and each next hinge is the previous module's front-bottom edge after rotation (`front` decreases, `up` decreases by less than 0.5).
  - `groundColumnStacksUp`: hanging = false → `up` = 0, 0.5, 1.0.
  - `cellsCoverTheDrawnModules`: a straight column of 4 occupies cells (−1,0) and (−2,0) only; a curve of 8 at max steps reaches a cell with `front` = −1.
  - `boxesStayInsideTheCell` for every cell of a curved 8.
  - `moduleAtFindsTheModuleUnderThePoint`.
  - `socketsFollowTheCurve`: socket of module 7 in a curved 8 sits at its pose's back face, behind module 7's hinge by `MODULE_DEPTH` along the tilted axis.
  - `ColumnShapeTest.equalInputsMakeEqualShapes`, `tiltLowersEveryDriver`, `onlyListedModulesRadiate`.
  - Port `ColumnCoverageTest` to `ColumnShape` with the same three assertions and figures (8 modules, bumper 10 blocks high, ear 1.6, points 10/30/60/100/150).
- [ ] **Step 2:** Run `./gradlew test`. Expected: compile failure, then the new tests fail.
- [ ] **Step 3:** Implement. Leave `ColumnRules.Hang`, `mayHang`, `Column` and `Mute.COLUMN_CUT` in place: Task 5 removes them.
- [ ] **Step 4:** Run `./gradlew build codeQuality`. Expected: BUILD SUCCESSFUL.
- [ ] **Step 5:** Commit: `Compute line array columns off the block grid`.

### Task 5: World: bumper multiblock, part blocks, festival sub

Replaces commit d8dc25c7's one-block-per-module design.

**Files:**
- Delete: `block/LineModuleBlock.java`, `blockentity/LineModuleBlockEntity.java`, `world/.../LineColumns.java`, `PlacedLineModule.java`, `ColumnAnchor.java` (if no longer needed), and their tests.
- Create: `blockentity/BumperBlockEntity.java`, `block/LineArrayPartBlock.java`, `blockentity/LineArrayPartBlockEntity.java`, `item/LineModuleItem.java`, `world/speaker/LineArrayColumn.java` (world interface the bumper block entity implements: `hanging()`, `steps()`, `grilles()`, `facing()`, `pos()`), `world/speaker/ColumnEdits.java` (add, remove from index, set step: each checks cells, places or removes parts, returns a refusal or success).
- Modify: `core/speaker/ColumnRules.java` (keep `MAX_MODULES` and `fits`; remove `Hang`, `mayHang`, `Column` and their tests), `core/cable/signal/Mute.java` (remove `COLUMN_CUT` and its lang keys), `block/BumperBlock.java` (hanging or ground, `canSurvive` under a sturdy face or a `chain_hoist`, no socket), `registry/LineArrayBlocks.java`, `registry/ModBlockEntities.java`, `registry/ModItems.java` (the module becomes an item, no block), lang, loot.
- Test: GameTests `LineArrayGameTest` (rewritten).

**Interfaces — Produces:**
- `BumperBlock`: `FACING`, `HANGING` (boolean); holds `BumperBlockEntity`.
- `BumperBlockEntity` saves `"modules"` as a list of `{step, grille}` (at most 16, values clamped when read), implements `LineArrayColumn`, and syncs its modules to the client (update packet) for Task 8's renderer and Task 6's sound.
- `LineArrayPartBlock`: invisible (`RenderShape.INVISIBLE`), no item, no loot; its block entity keeps the bumper's position. `getShape`/`getCollisionShape` from `ColumnGeometry.boxes`, read through the bumper; an empty shape if the bumper is gone. On neighbour update or random tick, a part whose bumper is gone or does not list its cell removes itself (Review Focus 4).
- `LineModuleItem.useOn`: on a bumper face or the last module's part face as in Global Constraints → `ColumnEdits.add`; consumes one item on success; on refusal shows the message (`ravecraft.line_array.refused.full`, `.blocked`, `.wrong_face`) and keeps the item.
- Breaking a part: `ColumnEdits.removeFrom(index)` with the module under the player's hit point (`ColumnGeometry.moduleAt`), drops that module and every later one as items. Breaking the bumper or its losing support drops the bumper and all modules and removes all parts. (Cables come in Task 6.)
- Sneak-click on a part with an empty hand toggles that module's grille; on a festival sub, as on the existing linked speakers.

- [ ] **Step 1:** Write the failing GameTests:
  - `bumperHangsUnderSturdyBlockOnly`, `bumperStandsOnFestivalSub`.
  - `addingModulesFillsParts`: 4 modules at 0° under a bumper → parts in the 2 cells below; the bumper lists 4 modules; 4 items consumed.
  - `addingNeedsTheBottomFace`: clicking the side of the last module adds nothing.
  - `seventeenthIsRefused` (hanging and ground), item kept (Review Focus 2).
  - `blockedCellRefuses`: stone in the cell the next module needs → refused with `.blocked`, item kept.
  - `middleBreakDropsTheRest` (Review Focus 1, without cables).
  - `bumperLosingSupportDropsColumn` and `noOrphanParts` (Review Focus 4).
  - `grilleToggles` on a module and on a festival sub.
- [ ] **Step 2:** Run `./gradlew runGameTest`. Expected: the new tests fail.
- [ ] **Step 3:** Implement. Temporary rendering: none for modules (parts invisible, the renderer comes in Task 8); bumper and sub reuse existing models marked `// shortcut: temporary model, final art in Task 8`.
- [ ] **Step 4:** Run `./gradlew build codeQuality`. Expected: BUILD SUCCESSFUL.
- [ ] **Step 5:** Commit: `Hold line array columns in the bumper`.

### Task 6: Cables, signal and sound of a column

**Files:**
- Modify: `core/cable/device/Device.java` (new `Device.Column`, `MAX_SOCKETS = 32`), `core/cable/device/SocketSpots.java` (column sockets from `ColumnGeometry.socket`), the signal walk in `core/cable/signal/` (a column passes signal per module pair), `core/cable/signal/AmpLoads.java`, `world/audio/PlayerOutputs.java`, `world/cable/CableNetwork.java` (tester: module count and cumulative angle), cable placement (a click on a part targets the column device), `client/audio/render/LinkedGroup.java` and `RenderOutput.java` (a column source gives a `ColumnShape` pattern), `BumperBlockEntity` (`CableDevice`; removing modules releases their sockets).
- Test: `SocketSpotsTest`, the signal tests next to the speaker chain tests, `AmpLoadsTest`, a JUnit timing check, GameTests `LineArrayGameTest`.

**Interfaces:**
- Consumes: Task 4's `ColumnShape`, `ColumnGeometry`; Task 5's `LineArrayColumn`, `ColumnEdits`.
- Produces:
  - `Device.Column(Facing4 facing, boolean hanging, List<Integer> steps)`: sockets `2i`, `2i+1` for module `i`, both inputs that pass signal on like today's speakers; `socketCount() = 2 × modules`. Check every use of `Device.MAX_SOCKETS` (`CableCodecs.SOCKET` among them) after raising it to 32.
  - The signal walk treats module `i` of a column like one chained speaker: fed on one socket, it sounds and passes the signal to its other socket; fed on both, it is silent (`Mute` as today).
  - `AmpLoads`: an output's demand counts every module it feeds, `1 000 W × gain` each, as for chained speakers.
  - `PlayerOutputs.load`: for each column, the fed modules grouped by the output that feeds them give one `SpeakerOutput` of kind `LINE_ARRAY` each, at the group's acoustic centre (mean of its module poses), with its block = the bumper and the set of module indices.
  - Client: an output whose block is a bumper builds its pattern from `ColumnShape(facing, hanging, steps, modules)` read from the bumper's synced data, through `GroupPatterns` (off the render thread). The bumper syncs which modules are fed, for Task 8's LEDs.
  - `ColumnEdits.removeFrom(index)` and the setStep path release the removed modules' sockets with `DeviceMoves.release` (loose ends), and any cable a new angle makes too long (`CableLimits`) becomes a loose end.
  - The tester on a bumper or part shows the module count and, for the targeted module, its cumulative angle.

- [ ] **Step 1:** Write the failing tests:
  - `SocketSpotsTest.columnSocketsFollowTheModules`: socket 14 of a curved 8 sits at `ColumnGeometry.socket(…, 7, 0)`, turned by the facing.
  - Signal: an amp output to module 0, module 0 to module 1 → both fed; module 1 fed on both sockets → module 1 silent.
  - `AmpLoadsTest.columnModulesAddUp`: one output feeding 4 modules at 0 dB asks for 4 000 W.
  - `ColumnShapeTimingTest`: `RadiationPattern.ofGroup` for 16 modules at max steps finishes under 2 s (report the measured time).
  - GameTest `playerProcessorFestivalAmpColumn`: player → processor → festival amp (4 outputs) → 8 modules cabled in pairs; four outputs of kind `LINE_ARRAY`, two modules each, each with its processor output's band.
  - GameTest `handWiredChainSurvivesRemoval` (Review Focus 5).
  - GameTest `middleBreakLoosensItsCables`: cables on modules 3 and 5 of 8, break module 3 → both cables are loose ends, no item lost.
- [ ] **Step 2:** Run them. Expected: FAIL.
- [ ] **Step 3:** Implement. A column change clears the `PlayerOutputs` cache through the same change notice the cable system uses when a device changes.
- [ ] **Step 4:** Run `./gradlew build codeQuality`. Expected: BUILD SUCCESSFUL.
- [ ] **Step 5:** Commit: `Wire and hear line array modules`.

### Task 6b: The chain hoist

**Files:**
- Create: `block/ChainHoistBlock.java`, `blockentity/ChainHoistBlockEntity.java`, `world/speaker/HoistMoves.java`, `network/payload/HoistStepPayload.java`, `client/screen/HoistScreen.java`.
- Modify: `BumperBlock.canSurvive` (under a hoist), `registry/LineArrayBlocks.java`, `ModBlockEntities`, `ModPayloads`, `network/LineArrayNetwork.java` (created here if Task 7 has not run yet), lang, loot.
- Test: `HoistRulesTest` (core), GameTests `ChainHoistGameTest`.

**Interfaces — Produces:**
- `core/speaker/HoistRules` (pure): `MAX_DROP = 16`; `int next(int drop, boolean down)` clamps to `[0, MAX_DROP]`; a drop of 0 means the bumper is right under the hoist.
- `ChainHoistBlock`: `FACING`; survives under a sturdy face only; its block entity saves `"drop"` (clamped when read) and finds its bumper at `pos.below(drop + 1)`.
- `HoistMoves.step(hoist, down)`: computes the column's cells one block lower or higher; refuses with `ravecraft.line_array.refused.blocked` if any new cell is neither air nor a part of this column (the ground included); else moves the bumper block and its block entity data, moves the parts, moves the column's device with `DeviceMoves.move(from, to)`, turns too-long cables into loose ends, saves the new drop. All in one server tick; nothing in between.
- `HoistStepPayload(BlockPos hoist, boolean down)`: `SpeakerNetwork.allowCommand`, reach, chunk loaded, block entity is a hoist; otherwise dropped.
- Right-click on the hoist with an empty hand opens `HoistScreen` with two buttons (Monter, Descendre) and the current drop in blocks (real value).
- Breaking the hoist drops the hoist, the bumper and the whole column; cables become loose ends.

- [ ] **Step 1:** Write the failing tests: `HoistRulesTest.dropIsClamped`; GameTests `stepDownMovesColumnOneBlock` (bumper, parts and cable ends one block lower, no orphan part), `stepUpStopsUnderTheHoist`, `stepIntoGroundIsRefused`, `forgedHoistPacketsAreIgnored` (Review Focus 3), `tooLongCableLoosensOnStep`, `breakingHoistDropsColumn`.
- [ ] **Step 2:** Run them. Expected: FAIL.
- [ ] **Step 3:** Implement. Temporary model for the hoist marked `// shortcut: temporary model, final art in Task 8`; screen from the user's pick (Task 1b) or a plain layout marked `shortcut:` until then.
- [ ] **Step 4:** Run `./gradlew build codeQuality`. Expected: BUILD SUCCESSFUL.
- [ ] **Step 5:** Commit: `Raise and lower line array columns with a chain hoist`.

### Task 7: The « Colonne » screen and its packet

**Files:**
- Create: `network/payload/ColumnAnglePayload.java`, `network/LineArrayNetwork.java` (following `ProcessorNetwork`; reuse it if Task 6b made it), `client/screen/ColumnScreen.java`, `world/ColumnScreens.java` (following `ProcessorScreens`).
- Modify: `BumperBlock` and `LineArrayPartBlock` (right-click with an empty hand opens it), `ModPayloads`, lang files.
- Test: GameTests `LineArrayNetworkGameTest`.

**Interfaces — Produces:**
- `ColumnAnglePayload(BlockPos bumper, int index, int step)`. The server checks, in order: `SpeakerNetwork.allowCommand`; reach (`isWithinBlockInteractionRange(pos, 1.0)`), chunk loaded, block entity is a `BumperBlockEntity`; `index` in the column; `step` in `[0, 6]`; then `ColumnEdits.setStep`, which refuses when the new curve needs a blocked cell (message `ravecraft.line_array.refused.blocked` sent to the player). Anything else is dropped without a word.
- The screen has one slider per module with the 7 steps and a side view of each module from `ColumnGeometry.poses` (real values; nothing moves with no column).

- [ ] **Step 1:** Write the failing GameTests (Review Focus 3): `angleIsApplied` (step saved, parts and cable ends follow the new curve), `forgedAnglesAreIgnored`, `blockedCurveIsRefused`.
- [ ] **Step 2:** Run them. Expected: FAIL.
- [ ] **Step 3:** Implement. Layout from the user's screen pick (Task 1b), or a plain functional layout marked `shortcut:` until then.
- [ ] **Step 4:** Run `./gradlew build codeQuality`. Expected: BUILD SUCCESSFUL.
- [ ] **Step 5:** Commit: `Set line array angles from the column screen`.

### Task 1b: Visual concepts (art/proposals only; gates Task 8)

Done: module (D picked), festival sub (A), bumper (A, without logo), chain hoist (A), rendered with the Blockbench engine. Left:
- [ ] **Step 1:** 3–4 concepts of the compression driver item icon, with the logo.
- [ ] **Step 2:** 2–3 mockups of the « Colonne » screen and of the hoist screen (real values).
- [ ] **Step 3:** Contact sheets in `art/proposals/linearray2/`; the controller shows them to the user.

### Task 8: Rendering, art, items, recipes, docs

**Files:** `client/render/LineArrayRenderer.java` (block entity renderer of the bumper, following `MixerRenderer`), `client/render/ChainHoistRenderer.java` (the chain from the hoist down to the bumper, `drop + 1` blocks long), extra models loaded for the module (with and without grille), `tools/textures/` (speaker family), `datagen/model/` (`LineArrayModels`), `registry/ModItems.java` (`COMPRESSION_DRIVER`), `datagen/TableRecipes.java`, `RaveCraftBlockTagProvider` (`mineable/pickaxe`), `ModCreativeTabs.displayItems`, lang en_us and fr_fr, `ConventionTagsTest`, `docs/SPEC.md`, `RaveCraftClient` (register the renderers and a `CableRenderer` for the bumper's block entity type).

Recipes. Keys: `I` `iron()` (`c:ingots/iron`); `N` neodymium magnet; `R` reinforced membrane; `h` horn driver; `d` compression driver; `W` woofer; `L` large woofer; `x` passive crossover; `P` plastic casing; `f` female connector; `t` molded top; `s` molded sub; `C` the chain (common tag if Fabric has one in `ConventionalItemTags`, else the vanilla chain item, id checked in 26.3); `M` the mod's motor component if one exists, else a redstone block via its `c:` tag.
- `"NRN"`, `"IhI"` → compression driver.
- `"PdP"`, `"WtW"`, `"PxP"` → module.
- `"PLP"`, `"LsL"`, `"PfP"` → festival sub.
- `"III"`, `"C C"` → bumper.
- `"IMI"`, `"CCC"`, `" C "` → chain hoist.
- Whichever collides in the collision GameTest gets the nearest free shape; the report says which.

- [ ] **Step 1:** Draw the user's picks in the texture generator from their proposal sources (`art/proposals/linearray2/gen2.py` `module_d`, `family.py` `sub_a`, `hoist.py` `bumper_plain` without its 4 sockets and `hoist_a`); regenerate and look at the family previews.
- [ ] **Step 2:** The renderer draws each module of the bumper's list at its `ColumnGeometry.poses` pose (with or without grille) and its back LED from the synced fed state; the hoist renderer draws the chain. Cable ends on modules use `SocketSpots` (Task 6), so the existing cable renderer places them; check it with a curved column. Verify the extra-model loading and block entity renderer APIs of 26.3 in the decompiled sources and `MixerRenderer` first. Final models for the bumper, the festival sub (with and without grille) and the hoist. Remove every `shortcut:` that points to Task 8.
- [ ] **Step 3:** Item, recipes, tags, lang, creative tab (module, festival sub, bumper, chain hoist after the molded sub; compression driver after the horn driver), `ConventionTagsTest`.
- [ ] **Step 4:** Update `docs/SPEC.md` (tranche 3: line array as a multiblock, hand wiring, the hoist, figures in `server.json5`).
- [ ] **Step 5:** Run `./gradlew build codeQuality`. Expected: BUILD SUCCESSFUL.
- [ ] **Step 6:** In `runClient`, screenshot a hanging column of 8 curved from the side, front and back with its cables, the hoist raising it, a ground stack on 2 subs, grilles on and off, and the inventory icons; fix holes, gaps between modules, or misaligned sockets.
- [ ] **Step 7:** Commit: `Draw and document the line array`.
