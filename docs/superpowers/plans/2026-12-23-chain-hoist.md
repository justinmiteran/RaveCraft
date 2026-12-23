# Chain Hoist Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** A motor under the ceiling that raises and lowers a hanging line array column one block at a time, by a click or a remote.

**Architecture:** The motor never moves. Below it hang 0 to 16 real `hoist_chain` blocks, then the bumper and its speakers; the height is read by counting chains when a command comes, never stored. A step checks every hoist it was given, then moves real blocks one by one from the leading end, the way `TripodLift` moves a top. Falling is vanilla survival (`canSurvive` + `updateShape`).

**Tech Stack:** Fabric, Minecraft 26.3 (Mojang names), Java 25, JUnit 5, Fabric GameTests, Pillow texture generator.

**Spec:** [2026-12-23-chain-hoist-design.md](../specs/2026-12-23-chain-hoist-design.md)

## Global Constraints

- Branch `feat/chain-hoist`, on top of `feat/line-array`. Never push. No Claude attribution in commits. Never `git add` `.superpowers/` or `art/proposals/`.
- `export JAVA_HOME="/c/Program Files/Eclipse Adoptium/jdk-25.0.5.8-hotspot"`; run Gradle with `</dev/null` and `timeout`. Every task ends with `./gradlew build codeQuality` green.
- All rules of `CLAUDE.md`: Javadoc, complexity limits, `core` without Minecraft, no new `LAYERS` entry, no per-tick work, no static mutable state.
- Chain: at most **16** blocks. Remote: at most **8** hoists, **64** blocks from the player, same dimension, **10 ticks** between two steps.
- A refused step changes nothing. A step never unplugs or breaks a cable.
- All or none: several hoists given together all move, or none does.
- No redstone, no screen, no block entity, no new network packet, no logo on the motor.
- `hoist_chain` has no item, no loot, no creative tab entry. Its model points to `minecraft:block/iron_chain`; no Mojang texture is copied.
- Texts in `en_us.json` and `fr_fr.json`, both in the same commit as the code that shows them.

## Review Focus

1. Two hoisted columns cabled to each other and moved together by the remote: the cable between them keeps its length, so the step is allowed (Task 1 test `aCableBetweenTwoMovingDevicesIsNotMeasured`, Task 4 test `remoteMovesTwoCabledColumns`).
2. A player standing right under a column that comes down: refused, nobody is stuck in a speaker (Task 3 test `somethingInTheWayRefuses`).
3. A linked hoist that was broken: the click only unlinks it and says so; nothing moves, and the next click moves the others (Task 4 test `brokenHoistIsUnlinked`).
4. A hoist broken in creative while the chain is out: no floating chain, no bumper left, nothing dropped twice (Task 2 test `brokenHoistLeavesNoChain`).
5. A cable clip in a cell the column enters, or held by a block of the column: refused, the clip and its cable stay (Task 3 test `clipsRefuse`).

---

### Task 1: The rules in core

**Files:**
- Create: `src/main/java/com/ravecraft/mod/core/speaker/HoistRules.java`
- Modify: `core/cable/graph/DeviceMoves.java`, `core/cable/graph/DeviceEdits.java`
- Test: `src/test/java/com/ravecraft/mod/core/speaker/HoistRulesTest.java`, `core/cable/graph/DeviceMovesTest.java`

**Interfaces — Produces:**
- `HoistRules.MAX_CHAIN = 16`
- `enum HoistRules.Move { OK, EMPTY, AT_TOP, CHAIN_OUT, BLOCKED, CLIPPED, CABLE_TOO_SHORT }`
- `record HoistRules.Column(int chain, boolean loaded, boolean free, boolean clipped)`: chains out, whether a bumper hangs, whether every cell it would enter is free, whether a clip is held by one of its blocks
- `static Move HoistRules.step(Column column, boolean down)`: every reason but the cables, in the order of the enum
- `boolean DeviceMoves.canShift(Set<DevicePos> moving, int dy, CableLimits limits)`: whether all these devices may move `dy` blocks up together

- [x] **Step 1: Write the failing tests**

`HoistRulesTest`:
```java
private static Move step(int chain, boolean down) {
	return HoistRules.step(new Column(chain, true, true, false), down);
}

@Test
void goesFromTheMotorToTheEndOfTheChain() {
	assertEquals(Move.OK, step(0, true));
	assertEquals(Move.AT_TOP, step(0, false));
	assertEquals(Move.OK, step(15, true));
	assertEquals(Move.CHAIN_OUT, step(16, true));
	assertEquals(Move.OK, step(16, false));
}

@Test
void saysWhyItRefuses() {
	assertEquals(Move.EMPTY, HoistRules.step(new Column(0, false, true, false), true));
	assertEquals(Move.BLOCKED, HoistRules.step(new Column(3, true, false, true), true));
	assertEquals(Move.CLIPPED, HoistRules.step(new Column(3, true, true, true), false));
}
```

`DeviceMovesTest` (limit 12, helpers of the file; cables on speakers at `(x, y, 0)`):
- `aFullColumnIsNotInItsOwnWay`: speakers at y 1 to 8, each cabled to the next; `canShift(all, -1, LIMITS)` and `canShift(all, 1, LIMITS)` are true; with another device at y 0 not in the set, `canShift(all, -1, LIMITS)` is false.
- `aCableBetweenTwoMovingDevicesIsNotMeasured`: two speakers linked at the full 12 blocks along x, and the same pair linked under a limit of 1 (`new CableLimits(1, 64, 128)`) once placed: `canShift(both, 1, …)` is true.
- `aCableToAStillDeviceIsMeasured`: a still speaker 12 blocks below a moving one: up is false, down is true.
- `aCableAlreadyTooLongMayShorten`: the same pair checked with a limit of 5: down is true, up is false.
- `aClipRestartsTheLength`: a clip halfway of a 20 block cable: `canShift` is true for one block up.
- `aLooseCableIsMeasuredToItsFirstClip`: a loose cable whose first clip is 12 blocks below: up is false, down is true.

- [x] **Step 2: Run them to see them fail**

Run: `timeout 300 ./gradlew test --tests '*HoistRulesTest' --tests '*DeviceMovesTest' </dev/null`
Expected: compilation fails, `HoistRules` and `canShift` do not exist.

- [x] **Step 3: Implement both**

`canShift` reuses the span measures of `DeviceEdits`: give them the function "where a device goes" instead of one `from` and one `to`, so that `canMove` and `canShift` share one path. Skip a segment whose two ends move. `canMove` keeps its results.

- [x] **Step 4: Run the tests again** — same command. Expected: PASS, the older `DeviceMovesTest` cases included.
- [x] **Step 5: Full build, then commit** `Decide when a chain hoist may move its column`

---

### Task 2: The motor, its chain and what hangs from them

**Files:**
- Create: `block/ChainHoistBlock.java`, `block/HoistChainBlock.java`, `block/HangingSupport.java`, `tools/textures/chain_hoist.py`, `src/gametest/java/com/ravecraft/mod/gametest/ChainHoistGameTest.java`
- Modify: `block/BumperBlock.java`, `registry/LineArrayBlocks.java`, `registry/ModCreativeTabs.java`, `datagen/model/LineArrayModels.java`, `RaveCraftBlockLootProvider`, `RaveCraftBlockTagProvider`, `TableRecipes`, `tools/textures/gen_textures.py`, `tools/textures/folders.py`, both lang files, `src/gametest/resources/fabric.mod.json`
- Test: `ChainHoistGameTest`, `LinkedSpeakerGameTest` (tab order, recipe), `ConventionTagsTest`

**Interfaces — Produces:**
- `LineArrayBlocks.HOIST` (`chain_hoist`, with `FACING`) and `LineArrayBlocks.HOIST_CHAIN` (`hoist_chain`, no item), both `PushReaction.IMMOVEABLE`
- `HangingSupport.ceiling(LevelReader level, BlockPos pos)`: the block above `pos` has a sturdy bottom face or is a `TrussBlock`; used by the motor and the bumper
- `ChainHoistGameTest.hoisted(GameTestHelper h, BlockPos hoist, int chain, int speakers)`: stone, motor, chains, bumper and speakers, for the later tasks

Rules: the motor survives under `ceiling`. A chain survives under a motor or a chain. The bumper survives under `ceiling`, a motor or a chain. All three go through `updateShape` from `Direction.UP`, as `BumperBlock` does today. The motor's outline follows its model: `Block.box(5, 5, 5, 14, 16, 11)` facing north, turned with `Shapes.rotateHorizontal`. The chain's is the vanilla one, `Block.box(6.5, 0, 6.5, 9.5, 16, 9.5)`. Middle click on a chain gives the motor's item.

- [x] **Step 1: Write the failing GameTests**
  - `hangsFromCeilingAndTruss`: a player's click places the motor under stone and under `ModBlocks.SPEAKER_TRUSS`, and the bumper under stone, a truss and the motor; a motor clicked under glass pane or with nothing above is not placed and the item stays.
  - `brokenChainDropsTheColumn`: 3 chains, 2 speakers; destroy the second chain. The motor and the first chain stay; the rest is air; the items are 1 bumper and 2 speakers, no chain of any kind.
  - `brokenHoistLeavesNoChain`: 3 chains, 2 speakers; destroy the motor with drops, then the same without drops (creative): no block left either time; items 1 motor, 1 bumper, 2 speakers, then no motor item.
  - Tab order: `LineArrayBlocks.HOIST` right after `LineArrayBlocks.BUMPER`. Recipe: the grid below gives one `chain_hoist`.
- [x] **Step 2: Run `timeout 590 ./gradlew runGameTest </dev/null`.** Expected: compilation fails, `LineArrayBlocks.HOIST` does not exist.
- [x] **Step 3: Implement the blocks, their data and texts**
  - Recipe `"IMI", "CRC", " C "`: `I` `iron()`, `M` `ModItems.NEODYMIUM_MAGNET`, `C` `ConventionalItemTags.CHAINS`, `R` the redstone key of `KeyedRecipes` (`ConventionalItemTags.REDSTONE_DUSTS`).
  - Names: « Chain Hoist » / « Moteur à chaîne », « Hoist Chain » / « Chaîne du moteur ». `message.ravecraft.column_place` stays true as it is.
  - Chain blockstate: the single variant `minecraft:block/iron_chain`.
- [x] **Step 4: Draw the motor** in `tools/textures/chain_hoist.py`, on the model of `line_array.py` (`pack`, `write_model`, `write_source`). Shape: `motor()` of `art/proposals/linearray2/hoist_top.py`, validated by the user, so it is not redrawn: body 5×6×5, yellow plate in front, chain bag on the side, hook up to y 16. Steel, rubber and yellow from the mod's palette, vanilla-like grain, no black outline, no logo. Flat icon as for the bumper. Regenerate, look at the previews, and render the block from the front, back and side, plus once with 3 chains and a bumper.
- [x] **Step 5: Run the GameTests, then the full build.** Expected: PASS.
- [x] **Step 6: Commit** `Add the chain hoist and its chain`

---

### Task 3: Moving the column

**Files:**
- Create: `block/HoistLift.java`, `block/SpeakerCarry.java`
- Modify: `block/TripodLift.java`, `block/ChainHoistBlock.java`, `world/cable/CableDevices.java`, both lang files
- Test: `ChainHoistGameTest`; `TripodGameTest` unchanged and green

**Interfaces:**
- Consumes: `HoistRules.step`, `DeviceMoves.canShift`, `LineArrayBlocks.HOIST`, `HOIST_CHAIN`, `ChainHoistGameTest.hoisted`
- Produces:
  - `CableDevices.canShift(Collection<BlockPos> moving, int dy)`, and `void shift(BlockPos from, BlockPos to)`, which moves one device without checking; `move` becomes `canMove` then `shift`
  - `SpeakerCarry.carry(ServerLevel level, BlockPos from, BlockPos to)`: device, block entity data and state, out of `TripodLift`; the old cell is left to the caller
  - `static HoistRules.Move HoistLift.step(ServerLevel level, List<BlockPos> hoists, boolean down)`: all or none; returns the first refusal
  - `static void HoistLift.tell(Player player, HoistRules.Move move)`: the refusal above the hotbar

How a step works:
1. Read each column: chains under the motor (stop at 16), the bumper, then hanging speakers (stop at 8).
2. Moving cells are the bumper and the speakers of **all** the hoists. A cell to enter is free when it is one of them, or when it can be replaced, is inside the build height, holds no clip (`ClipCover.covered`) and no entity stands in the new shape (`isUnobstructed`). Going up, the last chain's cell counts as free of blocks.
3. A clip held by a moving block or by the chain that goes away (`graph.clips().hosts()`) is `CLIPPED`.
4. `HoistRules.step` for each hoist, then `canShift` once for all the speakers: `CABLE_TOO_SHORT`.
5. Only then move, hoist by hoist, from the leading end (lowest first going down, bumper first going up). For each speaker: `carry`, then empty its old cell before the next one enters, so that removing a block never meets the device of its neighbour. Use `TripodLift`'s flags. Then write or remove the chain under the motor's last one. Neighbours look only at the end, over the whole range.

- [x] **Step 1: Write the failing GameTests**
  - `lowersAndRaisesAFullColumn`: 8 speakers, one dyed red and one without its grille, all chained by cable, fed by an amplifier. Down 1, up 1: after each step the place, facing, colour, grille and cables of every speaker are the same one block lower or back; no item on the ground; the speakers still get the signal; exactly 1 then 0 chains.
  - `stopsAtBothEnds`: `AT_TOP` with no chain; `CHAIN_OUT` with 16 (bumper only, past the test's bounds, cleaned with a `clear` helper as in `LineArrayGameTest`); `EMPTY` with a motor alone.
  - `somethingInTheWayRefuses`: stone, then a mob, right under the last speaker: `BLOCKED`, and every block is unchanged. Water there does not block, and the speaker is waterlogged.
  - `clipsRefuse`: a clip in the cell below: `BLOCKED`; a clip held by the bumper: `CLIPPED`; both cables unchanged.
  - `cableTooShortRefuses`: a cable from a still device at the limit: `CABLE_TOO_SHORT` one way, `OK` the other.
  - `allOrNone`: two columns, stone under the second: `BLOCKED`, and the first has not moved.
  - `clicksMoveTheColumn`: empty hand raises, sneaking lowers, a stick does nothing, adventure mode does nothing.
- [x] **Step 2: Run the GameTests.** Expected: compilation fails, `HoistLift` does not exist.
- [x] **Step 3: Implement.** `ChainHoistBlock.useWithoutItem` follows `TripodParts.lift`: main hand empty and `player.mayBuild()`, else `PASS`. Messages `message.ravecraft.hoist.<move in lower case>`:

| Key | en | fr |
|---|---|---|
| `empty` | Nothing hangs from the hoist | Rien n'est accroché au moteur |
| `at_top` | The column is all the way up | La colonne est tout en haut |
| `chain_out` | The chain is fully out | La chaîne est au bout |
| `blocked` | Something is in the column's way | Quelque chose gêne la colonne |
| `clipped` | A cable clip holds on to the column | Une attache de câble tient à la colonne |
| `cable_too_short` | A cable is too short | Un câble est trop court |

- [x] **Step 4: Run the GameTests, then the full build.** Expected: PASS, `TripodGameTest` included.
- [x] **Step 5: Commit** `Raise and lower a column with the chain hoist`

---

### Task 4: The remote

**Files:**
- Create: `item/HoistRemoteItem.java`, `core/speaker/HoistLinks.java`, `src/gametest/java/com/ravecraft/mod/gametest/HoistRemoteGameTest.java`, `tools/textures/hoist_remote.py`
- Modify: `registry/ModItems.java`, `registry/ModDataComponents.java`, `registry/ModCreativeTabs.java`, `client/ComponentTooltip.java`, `RaveCraftModelProvider`, `RaveCraftItemTagProvider`, `TableRecipes`, `tools/textures/gen_textures.py`, `tools/textures/folders.py`, both lang files, `src/gametest/resources/fabric.mod.json`
- Test: `HoistLinksTest`, `HoistRemoteGameTest`, tab order, recipe, `ConventionTagsTest`

**Interfaces:**
- Consumes: `HoistLift.step`, `HoistLift.tell`
- Produces:
  - `HoistLinks.MAX = 8`, `RANGE = 64`; `static <T> Optional<List<T>> toggle(List<T> linked, T hoist)`: without it when it was there, with it otherwise, empty when full
  - `ModItems.HOIST_REMOTE` (`hoist_remote`, one per stack); `ModDataComponents.HOISTS`: `List<GlobalPos>`, at most 8 in both codecs

**Before Step 4:** the user picks the icon among 3 or 4 rendered proposals. The rest of the task does not wait for it.

- [x] **Step 1: Write the failing tests**
  - `HoistLinksTest`: add, remove, the 8th is added, the 9th is refused, the 8 stay removable when full.
  - `linksAndUnlinks`: a click on a motor, sneaking or not, links it, a second one unlinks it; the message gives the count.
  - `remoteMovesTwoCabledColumns`: two linked columns with a cable between them: a click elsewhere raises both, a sneaking click lowers both.
  - `remoteMovesAllOrNone`: stone under one: none moves.
  - `brokenHoistIsUnlinked`: one of two broken: the first click moves nothing and leaves one link; the next click moves the other.
  - `refusesFarAndForbidden`: a player 65 blocks away, a link to another dimension, a player in adventure mode: nothing moves, the links stay.
  - `waitsBetweenSteps`: right after a step the item is on cooldown for 10 ticks.
- [x] **Step 2: Run the tests.** Expected: compilation fails.
- [x] **Step 3: Implement.** `useOn` on a motor toggles the link; anywhere else it returns `PASS`, so that vanilla goes on to `use`, which moves. `use` checks in this order, for all the links before anything moves: no link; another dimension, over 64 blocks or chunk not loaded; motor gone (unlink, stop); `player.mayBuild()` and `level.mayInteract(player, hoist)`; then `HoistLift.step`. Never load a chunk to look at a motor. Set the cooldown with `player.getCooldowns().addCooldown(stack, 10)`, refused or not.

| Key | en | fr |
|---|---|---|
| `message.ravecraft.hoist_remote.linked` | Linked hoists: %s/%s | Moteurs reliés : %s/%s |
| `message.ravecraft.hoist_remote.full` | The remote already has %s hoists | La télécommande a déjà %s moteurs |
| `message.ravecraft.hoist_remote.none` | Click a chain hoist to link it | Clique sur un moteur à chaîne pour le relier |
| `message.ravecraft.hoist_remote.out_of_reach` | A linked hoist is out of reach | Un moteur relié est hors de portée |
| `message.ravecraft.hoist_remote.gone` | A linked hoist is gone, unlinked | Un moteur relié a disparu, il est retiré |
| `message.ravecraft.hoist_remote.forbidden` | You cannot build at a linked hoist | Tu ne peux pas construire à un moteur relié |
| `item.ravecraft.hoist_remote` | Hoist Remote | Télécommande de moteur |
| `item.ravecraft.hoist_remote.tooltip` | Click: up. Sneak-click: down. On a hoist: link | Clic : monter. Clic accroupi : descendre. Sur un moteur : relier |

  The tooltip shows that line, then the `linked` count. Recipe, one column: `"B", "R", "P"`: any button (`BlockItemTags.BUTTONS.item()`, the vanilla `buttons` tag), the same redstone key, `ModItems.PLASTIC_CASING`. The remote goes in `c:tools` and right after the network tester in the tab, as that item does.
- [x] **Step 4: Draw the picked icon** in `tools/textures/hoist_remote.py`, regenerate and look at the preview.
- [x] **Step 5: Run the tests, then the full build.** Expected: PASS.
- [x] **Step 6: Commit** `Add the hoist remote`

---

### Task 5: Docs and last check

**Files:** Modify `docs/SPEC.md` (line « Moteur à chaîne »), this plan's boxes.

- [x] **Step 1:** Rewrite the SPEC line: PR `feat/chain-hoist`, links to this plan and its spec, what it adds and its limits. Leave its box empty until the merge, as for the other open PRs.
- [x] **Step 2:** `timeout 590 ./gradlew build codeQuality --rerun-tasks --parallel </dev/null`. Expected: `BUILD SUCCESSFUL`, all GameTests passed.
- [x] **Step 3: Commit** `Document the chain hoist`

In-game checks left to the user: the look of the motor, its chain and its icon, a column going up and down with its cables behind it, the sound going on during a step, the remote from the ground with two columns.
