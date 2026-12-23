# Line Array Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Add the line array module, the festival sub and the bumper. Modules hang in a column under a bumper, or stand on a festival sub. Each module has its own angle, and the column sounds as one source whose pattern sums its tilted modules. This is the third PR of tranche 3 « Grands systèmes ».

**Architecture:** A column is a run of up to 16 modules found by walking blocks from a module, only on events (placement, break, neighbour change), never per tick. Its **head**, the module nearest the hanging point, is the only one with sockets. When the head is fed, `PlayerOutputs` adds every module of the column as a speaker with the head's channel, gain and band. Modules that touch already form one speaker group. The group's shape (`GroupShape`) gains a tilt per member. `RadiationPattern.ofGroup` already adds the members' mids and highs in power, so a tilted column gets its curve for free. Angles live in each module's block entity, and the cumulative aim is mirrored in a block state for the tilted model.

**Tech Stack:** Java 25, Fabric 26.3 (Mojang names), JUnit 5, Fabric GameTests, Pillow texture generator, Blockbench MCP.

**Spec:** `docs/superpowers/specs/2026-12-22-big-systems-design.md` (§6 line array, §7 figures, §8 recipes, §9 edge cases, §10 PR 3, §11 tests).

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
- **Module** (`line_array_module`, `SpeakerKind.LINE_ARRAY`): 2 × 10" woofers and one horn. Very wide horizontally, very narrow vertically. 1 000 W, band 70 Hz – 20 kHz.
- **Festival sub** (`festival_sub`, `SpeakerKind.FESTIVAL_SUB`): double 18". 2 500 W, band 30–120 Hz. It groups with neighbouring festival subs, like the other subs do.
- **Bumper** (`line_array_bumper`): a hanging frame, placed only against the bottom face of a sturdy block.
- **Column, hanging:** modules one under another, below a bumper. A module goes under nothing but a bumper or a module.
- **Column, ground:** modules one on another, standing on a festival sub (extension of `StackRules`).
- A column has at most **16** modules.
- Every module of a column faces the same way as the block it hangs from or stands on.
- **Head:** the top module of a hanging column, or the bottom module of a ground column. Only the head has sockets (the speaker's steel plate with its copper line, as today). The other modules have none, and plugging into one is refused.
- **Angle:** the right-click screen « Colonne » has one slider per module, with steps **0, 1, 2, 3, 5, 7, 10°**, and a side view of the curve. A module's angle is its gap with the module above it; the top module's angle is its tilt from horizontal. Every angle aims **down**.
- The tester shows a module's **cumulative** angle.
- Angles are kept in the block entity. A module broken and placed again is back at 0° (nothing on the item).
- The screen's packet uses the `COMMAND` budget and the reach check, and the server bounds every value it receives.
- **Sound:** each module radiates with its own pattern, tilted by its cumulative angle. The column is one sound source; for each listener, the gain of each band is the power sum of its modules (existing `RadiationPattern.ofGroup`, mids and highs).
  - The pattern is computed again only when the column changes (angle, module, cable, acoustic settings), off the render thread (`GroupPatterns`).
  - No interference calculation.
- **Edge cases:**
  - When a bumper loses its support, the bumper and the column hanging from it drop as items. Their cables become loose ends, as today.
  - When a module is broken in the middle, the part holding the head still sounds. The other part is silent, and the tester gives the reason `Mute.COLUMN_CUT` (« Colonne coupée »).
  - An existing world changes in nothing without the new blocks.
- **Amp load:** a column asks for `modules × module watts` from the amp output that feeds its head.
- **Figures:** speaker watts and profiles can be set in `config/ravecraft/server.json5`, like the existing speakers.
- **Recipes:** all three blocks are tier 4, with a new tier-4 component, the **compression driver** (`ravecraft:compression_driver`, « Moteur à compression »).
  - Common `c:` tags are checked at the source; new items go in `ConventionTagsTest`.
  - Lang en_us and fr_fr, creative tab, `mineable/pickaxe`.
  - The recipe collision GameTest must stay green.
- **Visuals:** 3 or 4 rendered proposals per block, item and screen, picked by the user before final drawing (CLAUDE.md textures: vanilla examples, faces per side, family folders, no black outline).
- Commits in English, imperative, with no Claude attribution line. Never push without the user's approval.

## Review Focus

1. A middle module broken in a hanging column of 8: the upper part keeps sounding, the lower part is silent with `COLUMN_CUT`, and the lower modules do **not** drop (modules have no `canSurvive`) — test in Task 4.
2. A 17th module, placed under a 16-module column or on top of a ground one, is refused — test in Task 2 (rules) and Task 4 (placement).
3. A forged angle packet (index -1 or 7, a module index out of the column, a far or unloaded position, a block that is not a module) changes nothing — test in Task 7.
4. A column of 8 straight (all 0°) against the same column curved (0,1,2,3,5,7,10,10): the straight column is louder at 150 blocks, and the curved one varies less between 10 and 150 blocks — test in Task 3.
5. A cable plugged into the head, then a module added under the column: the head and its cable stay; the new module sounds through the head and has no socket — test in Task 5.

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

### Task 4: World: bumper, festival sub and module blocks, columns

**Files:**
- Create: `block/LineModuleBlock.java`, `block/BumperBlock.java`, `blockentity/LineModuleBlockEntity.java`, `world/speaker/LineColumns.java` (or the `world` family where linked speakers live), and an interface `world/speaker/PlacedLineModule` that the block entity implements.
- Modify: `registry/ModBlocks.java` (or a new `LineArrayBlocks`, following `AmpBlocks`), `registry/ModBlockEntities.java`, `block/SpeakerSupport.java`, `item/LinkedSpeakerItem.java` (placement), and the festival sub as a `LinkedSpeakerBlock` with `SpeakerKind.FESTIVAL_SUB`.
- Test: GameTests `LineArrayGameTest` (declared in `src/gametest/resources/fabric.mod.json`).

**Interfaces — Produces:**
- `LineModuleBlock`, with block states:
  - `FACING` (horizontal);
  - `HEAD` (boolean, shows the sockets);
  - `AIM` (integer, from Task 1's bucket, for the tilted model; temporary 0..9 until Task 8).
- `LineModuleBlockEntity` keeps `int step` (0..6) in NBT under `"step"`, read through `ColumnAngles.degrees`.
- `LineColumns.of(Level, BlockPos module)` returns `ColumnRules.Column` plus the ordered module positions from top to bottom. It walks at most `MAX_MODULES` blocks up and down, and is called only from events.
- Every module's `HEAD` and `AIM` are updated when the column changes (placement, break, neighbour shape update, angle change).
- Placement:
  - against the bottom face of a bumper or module, the module goes below if `mayHang` and `fits` allow it;
  - on top of a festival sub or a module, it goes above if `StackRules` and `fits` allow it;
  - the module copies the facing of the block it hangs from or stands on;
  - anything else is refused, with the existing « can't place » feedback.
- The bumper has `FACING`, and `canSurvive` needs `isFaceSturdy(above, Direction.DOWN)`. When the bumper is removed, it breaks the modules hanging below it (walking down, at most 16) and drops them as items. Modules have **no** `canSurvive`.

- [ ] **Step 1:** Write the failing GameTests:
  - `hangsUnderBumper`: a bumper and 3 modules; the top one is `HEAD`, the others are not.
  - `standsOnFestivalSub`: the bottom one is `HEAD`.
  - `seventeenthIsRefused`.
  - `moduleNotUnderBumperIsRefused`.
  - `bumperLosingSupportDropsColumn`: break the block above the bumper; the bumper and the modules are gone and their items are on the ground.
  - `middleBreakSplitsColumn` (Review Focus 1): break module 4 of 8 hanging; modules 5–8 stay, none of them is `HEAD`, and `LineColumns.of` on module 6 gives `cut()`.
  - `brokenModuleComesBackAtZero`.
- [ ] **Step 2:** Run `./gradlew runGameTest`. Expected: the new tests fail.
- [ ] **Step 3:** Implement. The models stay temporary (the molded top's model, rotated), with a `shortcut:` comment pointing to Task 8.
- [ ] **Step 4:** Run `./gradlew build codeQuality`. Expected: BUILD SUCCESSFUL.
- [ ] **Step 5:** Commit: `Add the bumper, the festival sub and line array columns`.

### Task 5: Signal: the head feeds its column

**Files:**
- Modify: `core/cable/device/Device.java` (`Speaker`), `core/cable/signal/AmpLoads.java`, `core/cable/graph/ConnectRules.java` (or the place where a plug is refused), `world/audio/PlayerOutputs.java`, `world/cable/CableNetwork.java` (the tester's mute reason), `core/cable/device/SocketSpots` for the module (the head's plate).
- Test: `AmpLoadsTest`, `ConnectRulesTest`; GameTests `LineArrayGameTest`.

**Interfaces:**
- Consumes: Task 4's `LineColumns`, `PlacedLineModule`, `HEAD`.
- Produces:
  - `Device.Speaker(SpeakerKind model, Facing4 facing, int units)`, with a 2-argument constructor giving `units = 1`. A column head reports its module count; a module that is not a head reports 0 and has no socket plan (`SocketPlan.NONE`, or the existing empty plan).
  - `AmpLoads` demand is `units × watts(kind) × gain`.
  - `PlayerOutputs.load`: for a fed head, add one `SpeakerOutput` per module of its column (`LineColumns.of`), each with the head's channel, gain, drive, paths and band, and its own `soundCentre` and block.
  - The tester shows `COLUMN_CUT` on every module of a cut column, and each module's cumulative angle.
  - Plugging into a module that is not a head gives a new refusal reason, `ConnectResult.NOT_HEAD`, translated in en_us and fr_fr.

- [ ] **Step 1:** Write the failing tests:
  - JUnit `AmpLoadsTest.columnHeadCountsEveryModule`: a head with `units = 8` on a 5 000 W bridged channel at 0 dB asks for 8 000 W.
  - `ConnectRulesTest.notHeadIsRefused`.
  - GameTest `playerProcessorFestivalAmpColumn`: player → processor → festival amp → hanging column of 8; all 8 modules are among the player's outputs, with the processor's band.
  - GameTest `cutColumnIsSilent`: with modules 5–8 split off, only 1–4 are outputs, and 5–8 report `COLUMN_CUT`.
  - GameTest `addedModuleSoundsThroughHead` (Review Focus 5).
- [ ] **Step 2:** Run the tests. Expected: they fail.
- [ ] **Step 3:** Implement. The `PlayerOutputs` cache is already cleared on system change; a column change must clear it too, through the same change notice the cable system uses when a device changes.
- [ ] **Step 4:** Run `./gradlew build codeQuality`. Expected: BUILD SUCCESSFUL.
- [ ] **Step 5:** Commit: `Feed a line array column through its head`.

### Task 6: Client sound: tilted column patterns

**Files:**
- Modify: `client/audio/render/LinkedGroup.java` and `RenderOutput.java` (wherever `GroupShape.of` is built), and the client side that reads the facing of `LinkedSpeakerBlock`, so that it also accepts `LineModuleBlock`.
- Test: JUnit, for any decision moved into core; otherwise covered by Task 3's tests.

**Interfaces:**
- Consumes: Task 3's `Oriented(..., tiltDeg)`, Task 2's `ColumnAngles`, Task 4's block states.
- Produces:
  - `LinkedGroup.read` reads each member's facing and its **cumulative** tilt. The cumulative tilt is computed with `ColumnAngles.cumulative` from the modules' steps, sent to the client with the block entity's update packet. A tilt change rebuilds the shape, like a turn does.
  - A group of one module with a tilt other than 0° still gets a shape, so its pattern is tilted.

- [ ] **Step 1:** Write the failing test, if a decision moves to core (for example `ColumnAngles` used on the client); otherwise note in the report why no new test is needed.
- [ ] **Step 2:** Implement.
- [ ] **Step 3:** Run `./gradlew build codeQuality`. Expected: BUILD SUCCESSFUL.
- [ ] **Step 4:** Commit: `Hear line array columns with their angles`.

### Task 7: The « Colonne » screen and its packet

**Files:**
- Create: `network/payload/ColumnAnglePayload.java`, `network/LineArrayNetwork.java` (following `ProcessorNetwork`), `client/screen/ColumnScreen.java`, the world interface that opens it (following `ProcessorScreens`).
- Modify: `LineModuleBlock` (right-click opens it), `ModPayloads`, lang files.
- Test: GameTests (`LineArrayGameTest` or `LineArrayNetworkGameTest`).

**Interfaces — Produces:**
- `ColumnAnglePayload(BlockPos module, int index, int step)`. `index` counts from the top module (0) of the column holding `module`.
- The server checks, in this order:
  - the `COMMAND` budget (`SpeakerNetwork.allowCommand`);
  - `index` within the column;
  - `step` in `[0, 6]`;
  - the reach (`isWithinBlockInteractionRange(pos, 1.0)`), the chunk loaded, and that the block is a `LineModuleBlock`.
  - Anything wrong is dropped without a word.
- The screen has one slider per module with the 7 steps, and a side view of each module's aim line from its cumulative angle. Real values only: with no column, nothing moves.

- [ ] **Step 1:** Write the failing GameTests (Review Focus 3):
  - `angleIsApplied`: the step lands in the module's block entity, and `AIM` updates down the column.
  - `forgedAnglesAreIgnored`: index -1, index ≥ size, step 7, a far position, a block that is not a module; nothing changes.
- [ ] **Step 2:** Run them. Expected: FAIL.
- [ ] **Step 3:** Implement the payload, the handler and the screen. The screen's layout follows the user's pick from Task 1, or a plain functional layout until then, marked `shortcut:`.
- [ ] **Step 4:** Run `./gradlew build codeQuality`. Expected: BUILD SUCCESSFUL.
- [ ] **Step 5:** Commit: `Set line array angles from the column screen`.

### Task 8: Models, textures, items, recipes, docs

**Files:** `tools/textures/` (speaker family), `datagen/model/` (`LinkedSpeakerModels` or a new `LineArrayModels`), `registry/ModItems.java` (`COMPRESSION_DRIVER`), `datagen/TableRecipes.java`, `RaveCraftBlockTagProvider` (`mineable/pickaxe`), `ModCreativeTabs.displayItems`, lang en_us and fr_fr, `ConventionTagsTest`, `docs/SPEC.md`.

Recipes. Keys:
- `I`: `iron()` (`c:ingots/iron`);
- `N`: neodymium magnet;
- `R`: reinforced membrane;
- `h`: horn driver;
- `d`: compression driver;
- `W`: woofer;
- `L`: large woofer;
- `x`: passive crossover;
- `P`: plastic casing;
- `f`: female connector;
- `t`: molded top;
- `s`: molded sub;
- `C`: the chain, using the common tag if Fabric has one (check `ConventionalItemTags`), else the vanilla chain item (check its 26.3 id).

Each recipe has its shape, then its result:
- `"NRN"`, `"IhI"` → compression driver.
- `"PdP"`, `"WtW"`, `"PxP"` → module. A molded top in the centre, as the amps step up.
- `"PLP"`, `"LsL"`, `"PfP"` → festival sub.
- `"III"`, `"C C"` → bumper.
- Whichever collides in the collision GameTest gets the nearest free shape, and the report says which.

- [ ] **Step 1:** Draw the user's picks from Task 1 in the texture generator, and set `AIM`'s bucket from Task 1's check. Regenerate and look at the family previews.
- [ ] **Step 2:** Make the models: the module tilted by `AIM`, the sockets plate shown only when `HEAD`, the festival sub, the bumper. Remove every `shortcut:` that points to Task 8.
- [ ] **Step 3:** Add the item, the recipes, tags, lang, the creative tab (modules and subs after the molded sub, the bumper after them, the compression driver after the horn driver), and `ConventionTagsTest`.
- [ ] **Step 4:** Update `docs/SPEC.md` (tranche 3: line array, its figures in `server.json5`).
- [ ] **Step 5:** Run `./gradlew build codeQuality`. Expected: BUILD SUCCESSFUL.
- [ ] **Step 6:** Render a column of 8 curved from the side, from the front and from the back, a ground stack on 2 subs, and the inventory icons, into `art/proposals/linearray/final_check.png`. Look at it, and fix any holes or misaligned sockets.
- [ ] **Step 7:** Commit: `Draw and document the line array`.
