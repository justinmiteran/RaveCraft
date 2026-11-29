# Speaker Groups Implementation Plan (PR 2b)

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** A speaker's watts and decibels set how loud it sounds, not only how far, and same-model speakers touching each other sound as one bigger, louder, more directed speaker.

**Architecture:** `Propagation` gains a force (`10^((level − referenceLevelDb)/20)`) and a speaker count; the gain is capped at 1. A pure-Java `SpeakerGroups` splits a media player's outputs into groups, the same way on the client (one `RenderOutput` per group) and on the server (relay radius). A group's pattern comes from one `Cabinet` holding every driver, computed off the render thread and cached by shape. When a group changes, the old output fades out and the new one fades in over 200 ms.

**Tech Stack:** Java 25, JUnit 5, Minecraft 26.3 (Mojang names), Fabric API, OpenAL Soft.

**Spec:** [2026-11-25-linked-speakers-design.md](../specs/2026-11-25-linked-speakers-design.md) — this plan covers §§ 8 and 9, and their tests in § 13 (`PropagationTest`, `AcousticSettingsJsonTest`, `RadiationPatternTest`, `SpeakerGroupsTest`).

## Global Constraints

- Every command runs from the worktree `C:\Users\justi\Desktop\Projets\RaveCraft\.claude\worktrees\speakers-list` (branch `feat/speaker-groups`), with `export JAVA_HOME="/c/Program Files/Eclipse Adoptium/jdk-25.0.5.8-hotspot"` and `</dev/null`.
- No `net.minecraft.client` import in `src/main`; `core` has no Minecraft import.
- Code rules: cognitive ≤ 15, cyclomatic ≤ 10, at most two levels of `if`/loops, named constants in `core`, `RaveCraft.LOGGER` (never the console), Javadoc on classes, public and protected methods (`@param`/`@return`) and methods over 10 lines.
- No scan of blocks or chunks per tick: groups are computed only when the outputs change (a new `StreamOutputsPayload` on the client, a new `PlayerOutputs` cache entry on the server).
- English code, comments and commits (imperative). No Claude attribution. No push. Never add `art/proposals/` or `.superpowers/` to git.
- Values (spec § 8–9): `referenceLevelDb` 98 (bounds 70–130); level = `sensitivityDb + 10·log10(watts) + 10·log10(n)`; range capped at `maxRange` (256); group box at most 8 blocks per side (`MAX_SIDE = 8`); crossfade 200 ms (`CROSSFADE_MS`); at most 64 cached shapes (`MAX_SHAPES`); fade-in for an ordinary join stays 20 ms.
- Channels (§ 9 "same channel") arrive with PR 4: until then every output of a player is on the same channel. Do not add a channel field.
- Each task ends green on `./gradlew build codeQuality </dev/null`.

## Review Focus

- A speaker broken in the middle of a 3 × 1 row splits it into two groups: both new outputs fade in over 200 ms while the old one fades out, and the sound never stops (Task 6, `splittingARowCrossfadesBothHalves`).
- A group of 8 tops side by side, 8 m wide: its pattern still computes, in a reasonable time, off the render thread (Task 4, `aRowOfEightTopsComputesInTime`).
- A session ends while one of its outputs is fading out: the leaving output gives its source back and nothing keeps playing (Task 7, `dropDeadOutputs` covers `gone`; checked in game).
- Speakers of two models stacked in one column: tops group with tops, subs with subs, and each group keeps its own band (Task 3, `differentModelsNeverGroup`).
- A single speaker raised on its tripod keeps its output number and plays on without a gap, as in PR 2a (Task 6, `aRaisedSingleKeepsItsNumber`).

## File Structure

| File | Role |
|---|---|
| `core/acoustics/AcousticSettings` | + `referenceLevelDb` |
| `config/AcousticSettingsJson`, `network/payload/AcousticSettingsPayload` | Read, write and carry it |
| `core/acoustics/Propagation` | Force, count, gain capped at 1 |
| `core/acoustics/radiation/SpeakerGroups` (new) | Splits places into groups; centre and nearest member |
| `core/acoustics/radiation/GroupShape` (new) | A group's shape (cache key) and its `Cabinet` |
| `core/acoustics/radiation/RadiationPattern` | + `ofGroup` |
| `core/acoustics/radiation/GroupPatterns` (new) | LRU cache of 64 shapes, computed on an injected executor |
| `core/audio/stream/GroupMatcher` (new) | Numbers the groups across notices; says which ones crossfade |
| `client/audio/render/RenderSession`, `RenderOutput`, `AudioWorker`, `SessionMixer`, `OcclusionScheduler`, `SpeakerRadiation` | One output per group, nearest-member distance, crossfade |
| `world/audio/PlayerOutputs`, `SpeakerHandle`, `BlockHandle`, `network/AudioRelay` | Group sizes for the relay radius |
| `docs/SPEC.md` | Progress line of PR 2b |

---

### Task 1: `referenceLevelDb` setting

**Files:**
- Modify: `src/main/java/com/ravecraft/mod/core/acoustics/AcousticSettings.java`
- Modify: `src/main/java/com/ravecraft/mod/config/AcousticSettingsJson.java` (around line 94)
- Modify: `src/main/java/com/ravecraft/mod/network/payload/AcousticSettingsPayload.java` (around line 124)
- Modify every other constructor call: `src/gametest/java/com/ravecraft/mod/gametest/AudioRelayGameTest.java:198`, `AcousticSettingsTest`, `PropagationTest`, `AcousticSettingsPayloadTest` (find them with `grep -rn "new AcousticSettings(" src`)
- Test: `src/test/java/com/ravecraft/mod/config/AcousticSettingsJsonTest.java`, `AcousticSettingsPayloadTest`

**Interfaces:**
- Produces: `AcousticSettings(double rolloff, double fadeFraction, double audibilityThresholdDb, double maxRange, double referenceLevelDb, DeviceProfiles profiles, OcclusionSettings occlusion, ReverbSettings reverb, CableLimits cables)`; `DEFAULT.referenceLevelDb() == 98`; JSON key `"referenceLevelDb"`.

- [ ] **Step 1: Write the failing tests** in `AcousticSettingsJsonTest`:
  - `anOldFileTakesTheDefaultReferenceLevel`: a JSON5 text without `referenceLevelDb` reads to `98`.
  - `readsTheReferenceLevel`: `referenceLevelDb: 105` reads to `105`.
  - `clampsTheReferenceLevel`: `60` → `70` and `140` → `130` after `clamped(warn)`, with one warning naming `referenceLevelDb` each.
  - `writesTheReferenceLevel`: write then read `DEFAULT` with `referenceLevelDb` 110 gives 110.
  And in `AcousticSettingsPayloadTest`, the round trip of settings with `referenceLevelDb` 104 keeps 104.
- [ ] **Step 2: Run** `./gradlew test --tests '*AcousticSettingsJsonTest' --tests '*AcousticSettingsPayloadTest' </dev/null`. Expected: compile failure (no such component).
- [ ] **Step 3: Implement**: the component after `maxRange`, `Bound REFERENCE_DB = new Bound(70, 130)` applied in `clamped` under the name `"referenceLevelDb"`, read with `r.number(o, "referenceLevelDb", d.referenceLevelDb())` and written next to `maxRange`, one `double` in the payload codec right after `maxRange`. Update every other constructor call with `98` (or `DEFAULT.referenceLevelDb()`). Add the commented line to the default `server.json5` text if the JSON writer has one.
- [ ] **Step 4: Run** the same command. Expected: PASS.
- [ ] **Step 5: Run** `./gradlew build codeQuality </dev/null`. Expected: BUILD SUCCESSFUL.
- [ ] **Step 6: Commit** `git commit -m "Add the reference level setting for speaker loudness"`.

### Task 2: Power sets the volume

**Files:**
- Modify: `src/main/java/com/ravecraft/mod/core/acoustics/Propagation.java`
- Test: `src/test/java/com/ravecraft/mod/core/acoustics/PropagationTest.java`

**Interfaces:**
- Consumes: `AcousticSettings.referenceLevelDb()` (Task 1).
- Produces (all `public static`):
  - `double levelAt1m(DeviceProfile profile, int count)` — `levelAt1m(profile) + 10·log10(count)`.
  - `double force(AcousticSettings settings, DeviceProfile profile, int count)` — `10^((levelAt1m(profile, count) − referenceLevelDb)/20)`.
  - `double range(AcousticSettings settings, DeviceProfile profile, double volume, int count)`.
  - `double gain(AcousticSettings settings, DeviceProfile profile, double volume, int count, double distance, double directionGain)` — `min(1, volume × force / max(d,1)^rolloff) × fade(distance, range) × directionGain`; 0 at volume ≤ 0.
  - `double relayRadius(AcousticSettings settings, DeviceProfile profile, double volume, int count)`.
  - The existing `range`, `gain` and `relayRadius` signatures stay and call these with `count = 1`.

- [ ] **Step 1: Write the failing tests:**
  - `matchesTheTableOfSection8` (`@ParameterizedTest`, `@CsvSource`), volume 1, direction 1, count 1, with the default profiles of `DeviceProfiles.DEFAULT` for `PORTABLE, PARTY, RUBBER_TOP, RUBBER_SUB, MOLDED_TOP, MOLDED_SUB`. Columns: kind, full volume until, gain at 5, 20, 60 blocks (`-1` = out of range, gain exactly 0):

    ```
    PORTABLE,   1.0, 0.20, 0.05,  -1
    PARTY,      3.1, 0.62, 0.15,  0.052
    RUBBER_TOP, 4.9, 0.98, 0.24,  0.081
    RUBBER_SUB, 5.5, 1.00, 0.27,  0.091
    MOLDED_TOP, 5.6, 1.00, 0.28,  0.094
    MOLDED_SUB, 4.7, 0.94, 0.24,  0.078
    ```
    "Full volume until" is `force` (rolloff 1), tolerance 0.06; gains tolerance 0.006.
  - `neverGoesAboveOne`: `gain(S, RUBBER_SUB, 1, 1, 0.5, 1) == 1` and at distance 2 also 1.
  - `thePortableSoundsAsBefore`: for distances 0.5, 1, 3, 10, 30, the gain equals `volume × distanceGain × fade` (the PR 2a formula) at volumes 1 and 0.4, tolerance 1e-9.
  - `eightTopsMatchTheExampleOfSection9`: count 8 RUBBER_TOP: `levelAt1m` 120.8 (±0.05), `range` 256, `force` 13.8 (±0.05), gain at 20 blocks 0.69 (±0.006).
  - `relayRadiusGrowsWithTheGroup`: RUBBER_TOP volume 1, count 2: `relayRadius ≈ 217.9 + 8` (±0.5); count 1: `154 + 8` (±0.5).
- [ ] **Step 2: Run** `./gradlew test --tests '*PropagationTest' </dev/null`. Expected: FAIL (missing methods; old gain gives the party 0.2 at 5 blocks).
- [ ] **Step 3: Implement** the signatures above. Existing tests that asserted the PR 2a gain for a non-portable profile are updated to the new formula; say which in the commit body.
- [ ] **Step 4: Run** the same command. Expected: PASS.
- [ ] **Step 5: Run** `./gradlew build codeQuality </dev/null`. Expected: BUILD SUCCESSFUL (GameTests that check a party speaker's loudness may need the new values; fix them to the formula, never loosen them).
- [ ] **Step 6: Commit** `git commit -m "Let a speaker's power set how loud it sounds"`.

### Task 3: `SpeakerGroups`

**Files:**
- Create: `src/main/java/com/ravecraft/mod/core/acoustics/radiation/SpeakerGroups.java`
- Test: `src/test/java/com/ravecraft/mod/core/acoustics/radiation/SpeakerGroupsTest.java`

**Interfaces:**
- Consumes: `OutputMatcher.Place(DevicePos pos, SpeakerKind kind)` (`core.audio.stream`), `DevicePos(int x, int y, int z)`, `Vec` (`core.acoustics`).
- Produces:
  - `public static final int MAX_SIDE = 8;`
  - `public record Group(List<Place> members)`: `SpeakerKind kind()`, `int count()`, `Place anchor()` (first member), `Vec centre()` (centre of the box enclosing the member blocks: `(min + max + 1) / 2` on each axis), `double nearest(Vec ear)` (distance from `ear` to the nearest member's block centre).
  - `public static List<Group> of(List<Place> places)`: groups ordered by anchor, members ordered, both by (y, z, x).
  - `public static List<Integer> sizes(List<Place> places)`: per place, in the order given, the size of its group.

- [ ] **Step 1: Write the failing tests:**
  - `touchingSpeakersFormOneGroup`: 3 RUBBER_SUB at (0,0,0), (1,0,0), (1,1,0) → one group of 3.
  - `cornersAndGapsDoNotTouch`: (0,0,0) and (1,1,0) → two groups; (0,0,0) and (2,0,0) → two groups.
  - `differentModelsNeverGroup`: RUBBER_TOP at (0,1,0) on RUBBER_SUB at (0,0,0), and a MOLDED_TOP at (1,1,0) → three groups of 1.
  - `aGroupFitsInABoxOfEight`: a row of 10 RUBBER_TOP from x = 0 to 9 → groups of 8 (x 0–7) and 2 (x 8–9); a 9 × 1 × 9 slab gives no group wider than 8 on any axis, and every speaker is in exactly one group.
  - `theOrderOfPlacingDoesNotMatter`: the 10-speaker row and an L shape, shuffled with 20 seeds (`Collections.shuffle(list, new Random(seed))`) → `of` gives equal lists.
  - `measuresFromTheNearestMember`: row (0,0,0)–(3,0,0): `centre()` is (2, 0.5, 0.5); `nearest(new Vec(3.5, 0.5, 5.5))` is 5.0.
  - `sizesFollowTheGivenOrder`: places [A(0,0,0), B(5,0,0), C(1,0,0)] same model → `[2, 1, 2]`.
- [ ] **Step 2: Run** `./gradlew test --tests '*SpeakerGroupsTest' </dev/null`. Expected: compile failure.
- [ ] **Step 3: Implement.** Sort the places by (y, z, x). Take the first place not yet grouped as a seed; grow by breadth-first search over the 6 face neighbours (fixed order: −y, +y, −z, +z, −x, +x), same kind, not yet grouped, accepting a neighbour only if the group's enclosing box stays within `MAX_SIDE` on every axis. A neighbour refused for the box stays free for a later group. Index places by position in a `HashMap` so the split is linear.
- [ ] **Step 4: Run** the same command. Expected: PASS.
- [ ] **Step 5: Run** `./gradlew build codeQuality </dev/null`. Expected: BUILD SUCCESSFUL.
- [ ] **Step 6: Commit** `git commit -m "Split touching speakers of the same model into groups"`.

### Task 4: A group's shape and pattern

**Files:**
- Create: `src/main/java/com/ravecraft/mod/core/acoustics/radiation/GroupShape.java`
- Modify: `src/main/java/com/ravecraft/mod/core/acoustics/radiation/RadiationPattern.java`
- Test: `src/test/java/com/ravecraft/mod/core/acoustics/radiation/GroupShapeTest.java`, `RadiationPatternTest.java`

**Interfaces:**
- Consumes: `Cabinet(double width, double height, double depth, List<Driver> drivers)`, `Driver(azimuthDeg, elevationDeg, right, up, front, radius, lowHz, highHz)`, `Cabinets.of(SpeakerKind)`.
- Produces:
  - `public record GroupShape(SpeakerKind kind, List<Member> members)`, where `public record Member(int right, int up, int front, int turns)` is a speaker's offset from the anchor in the anchor's frame (blocks) and its quarter turns clockwise from the anchor's facing (0–3). Members sorted by (up, front, right); equal shapes are equal records (cache key).
  - `public record Oriented(DevicePos pos, int stepX, int stepZ)` (nested in `GroupShape`): a speaker and its horizontal facing.
  - `public static GroupShape of(SpeakerKind kind, List<Oriented> speakers)`: the first speaker is the anchor. Frame: front = (stepX, stepZ), right = (−stepZ, stepX), up = +y. So for an offset (dx, dz): `right = −dx·stepZ + dz·stepX`, `front = dx·stepX + dz·stepZ`.
  - `public Cabinet cabinet(Cabinet single)`: every driver of `single` for each member, its (right, front) turned by `turns` quarter turns clockwise (`(r, f) → (f, −r)` per turn) and its azimuth `+ 90 × turns`, then moved by the member's offset from the group's centre (in metres, 1 block = 1 m). Box: `width = spanRight − 1 + single.width`, `height = spanUp − 1 + single.height`, `depth = spanFront − 1 + single.depth`, spans in blocks.
  - `public static RadiationPattern ofGroup(Cabinet group, Cabinet single, int count)` on `RadiationPattern`: like `of(group)`, but each band's powers are divided by `count ×` the on-axis power of `single` in that band, not by the group's own on-axis power. Unplayed bands take the nearest played band, as in `of`.

- [ ] **Step 1: Write the failing tests:**
  - `GroupShapeTest.isTheSameWhateverTheFacingOfTheRow`: two RUBBER_TOP side by side, both facing north (stepZ −1) at x 0 and 1, and both facing east at z 0 and 1 → equal shapes `[Member(0,0,0,0), Member(1,0,0,0)]`.
  - `GroupShapeTest.turnsTheDriversOfATurnedMember`: anchor facing north, a second one at x+1 facing east → its member has `turns = 1`; in `cabinet(Cabinets.of(RUBBER_TOP))`, its drivers have azimuth 90.
  - `GroupShapeTest.enclosesTheGroup`: a 2 × 1 row of RUBBER_SUB → cabinet 2 × 1 × 1 with 2 drivers at right −0.5 and +0.5.
  - `RadiationPatternTest.twoTouchingSubsGainSixDecibelsInTheLows`: row of 2 RUBBER_SUB: `20·log10(ofGroup(...).at(0, 0).low()) + 10·log10(2)` is 6 ± 1 dB.
  - `RadiationPatternTest.twoTouchingTopsGainTwoToFourDecibelsInTheHighs`: row of 2 RUBBER_TOP: same total on `high()` between 2 and 4 dB.
  - `RadiationPatternTest.aGroupOfOneIsTheSpeakerItself`: `ofGroup(single, single, 1).at(a, e)` equals `of(single).at(a, e)` for a few directions (±1e-9).
  - `RadiationPatternTest.aRowOfEightTopsComputesInTime`: `assertTimeoutPreemptively(Duration.ofSeconds(30), ...)` on the pattern of 8 RUBBER_TOP in a row, and its on-axis highs are finite.
- [ ] **Step 2: Run** `./gradlew test --tests '*GroupShapeTest' --tests '*RadiationPatternTest' </dev/null`. Expected: compile failure.
- [ ] **Step 3: Implement** the signatures above. In `RadiationPattern`, pass the divisor per band to `rings` instead of reading `calculator.power(band, 0, 0)` inside it; `of(cabinet)` keeps its behaviour.
- [ ] **Step 4: Run** the same command. Expected: PASS. If the 8-top row takes more than 30 s, profile `PistonOnSphere` (its order grows with the sphere's radius) before touching the test, and ledger what you find.
- [ ] **Step 5: Run** `./gradlew build codeQuality </dev/null`. Expected: BUILD SUCCESSFUL.
- [ ] **Step 6: Commit** `git commit -m "Compute the pattern of a group of speakers as one cabinet"`.

### Task 5: Pattern cache

**Files:**
- Create: `src/main/java/com/ravecraft/mod/core/acoustics/radiation/GroupPatterns.java`
- Test: `src/test/java/com/ravecraft/mod/core/acoustics/radiation/GroupPatternsTest.java`

**Interfaces:**
- Consumes: `GroupShape` (Task 4), `RadiationPattern`.
- Produces:
  - `public static final int MAX_SHAPES = 64;`
  - `public GroupPatterns(Executor executor, Function<GroupShape, RadiationPattern> compute)`.
  - `public @Nullable RadiationPattern get(GroupShape shape)`: the pattern when computed; otherwise null, and the first call for a shape submits one computation to `executor`. A computation that throws leaves the shape at null for good (the caller then uses the single speaker's pattern) and is not retried. Least recently used shapes beyond 64 are forgotten. Thread-safe: `get` is called from the audio thread, the result is written from the executor.

- [ ] **Step 1: Write the failing tests** (with a manual `Executor` that queues `Runnable`s, and a counting `compute`):
  - `isNullUntilComputed`: first `get` → null, one task queued; after running it, `get` returns the pattern.
  - `computesEachShapeOnce`: three `get` before and after running → `compute` called once.
  - `forgetsTheOldestShapesBeyondSixtyFour`: 65 shapes computed, then shape 0 again → null and a new task queued; shape 64 still cached.
  - `aFailedShapeStaysNull`: `compute` throws `IllegalArgumentException` → `get` keeps returning null, no new task.
- [ ] **Step 2: Run** `./gradlew test --tests '*GroupPatternsTest' </dev/null`. Expected: compile failure.
- [ ] **Step 3: Implement** with a synchronized access-ordered `LinkedHashMap` (`removeEldestEntry` over `MAX_SHAPES`) holding a small state per shape (pending, done with pattern, failed).
- [ ] **Step 4: Run** the same command. Expected: PASS.
- [ ] **Step 5: Run** `./gradlew build codeQuality </dev/null`. Expected: BUILD SUCCESSFUL.
- [ ] **Step 6: Commit** `git commit -m "Cache group patterns by shape"`.

### Task 6: Group numbering

**Files:**
- Create: `src/main/java/com/ravecraft/mod/core/audio/stream/GroupMatcher.java`
- Test: `src/test/java/com/ravecraft/mod/core/audio/stream/GroupMatcherTest.java`

**Interfaces:**
- Consumes: `SpeakerGroups.Group` (Task 3), `OutputMatcher.match` and its `raised` rule.
- Produces:
  - `public record Numbered(int output, SpeakerGroups.Group group, boolean crossfade)`.
  - `public record Result(List<Numbered> now, Set<Integer> left)`.
  - `public static Result match(List<Numbered> before, List<SpeakerGroups.Group> now)`: a group equal to one of `before` keeps its number; a group of one keeps the number of a group of one through `OutputMatcher.match` (same place, or raised on its tripod); any other gets a fresh number above every number of `before`, with `crossfade = true` when it shares a member's position with a group of `before` that did not keep its number. `left`: the numbers of `before` not kept.

- [ ] **Step 1: Write the failing tests:**
  - `anUnchangedGroupKeepsItsNumber`.
  - `aRaisedSingleKeepsItsNumber`: a single RUBBER_TOP moved one block up keeps its number, `crossfade` false, `left` empty.
  - `joiningAGroupCrossfades`: single at (0,0,0) numbered 0, then a group (0,0,0)+(1,0,0) → number 1, `crossfade` true, `left` = {0}.
  - `splittingARowCrossfadesBothHalves`: a row of 3 numbered 4, middle removed → two groups numbered 5 and 6, both `crossfade` true, `left` = {4}.
  - `aNewSpeakerAloneDoesNotCrossfade`: a new single far from the others → fresh number, `crossfade` false.
- [ ] **Step 2: Run** `./gradlew test --tests '*GroupMatcherTest' </dev/null`. Expected: compile failure.
- [ ] **Step 3: Implement** the signature above.
- [ ] **Step 4: Run** the same command. Expected: PASS.
- [ ] **Step 5: Run** `./gradlew build codeQuality </dev/null`. Expected: BUILD SUCCESSFUL.
- [ ] **Step 6: Commit** `git commit -m "Number speaker groups across output notices"`.

### Task 7: One output per group on the client

**Files:**
- Modify: `src/client/java/com/ravecraft/mod/client/audio/render/RenderSession.java` (`refreshPlayer`, `renumber`, `placeLinked`)
- Modify: `RenderOutput.java`, `AudioWorker.java` (`weigh`, `dropDeadOutputs`), `SessionMixer.java` (`join`, `place`), `OcclusionScheduler.java` (`range`, line ~326), `SpeakerRadiation.java`

**Interfaces:**
- Consumes: Tasks 2–6.
- Produces (client, package-private):
  - `RenderOutput`: `static final double CROSSFADE_MS = 200;` `volatile List<Vec> members` (block centres), `volatile int count = 1`, `volatile @Nullable GroupShape shape`, `volatile double fadeInMs = FADE_IN_MS`, `volatile boolean leaving`, `volatile boolean gone`; audio thread `double leave = 1`. `place(...)` gains the members and the shape; `x, y, z` is the group's `centre()`.
  - `SpeakerRadiation.pattern(SpeakerKind kind, @Nullable GroupShape shape)`: the single pattern when `shape` is null or has one member, else `GROUPS.get(shape)` falling back to the single pattern. `GROUPS` is a `GroupPatterns` on a single daemon thread named `"RaveCraft group radiation"`, whose `compute` is `RadiationPattern.ofGroup(shape.cabinet(single), single, n)` and logs an `Error` or exception with `RaveCraft.LOGGER` before rethrowing.

- [ ] **Step 1: `renumber`**: build `SpeakerGroups.of(places)`, match with `GroupMatcher.match(previous, groups)`. A matched number keeps or creates its `RenderOutput`; one with `crossfade` gets `fadeInMs = CROSSFADE_MS`. Each number in `left` is marked `leaving = true` and stays in `outputs` until `gone`. `refreshPlayer` skips leaving outputs (they stay where they were) and removes the `gone` ones. `placeLinked` reads each member's `FACING` to build the `GroupShape` (`Oriented(pos, stepX, stepZ)`), mutes the output when any member is not the expected block, and places it at the centre with `count`, `members`, `shape` and the anchor's axis.
- [ ] **Step 2: `AudioWorker.weigh`**: direction `dx, dy, dz` from the centre as today; `distance = min` over `members` (one pass, no allocation); pattern `SpeakerRadiation.pattern(output.kind, output.shape)`; `Propagation.gain(settings, output.profile, output.volume, output.count, distance, ...)`. A leaving output without a source is flagged `gone` at once.
- [ ] **Step 3: `SessionMixer`**: `place` fades in by `dt / output.fadeInMs`; a leaving output's `leave` falls by `dt / CROSSFADE_MS` and, at 0, sets `gone`; the source gain is `gain × volume × fade × leave`. `AudioWorker.dropDeadOutputs` also releases a held output that is `gone`.
- [ ] **Step 4: `OcclusionScheduler.range`** passes `stream.count` to `Propagation.range`.
- [ ] **Step 5: Run** `./gradlew build codeQuality </dev/null`. Expected: BUILD SUCCESSFUL (client code has no unit tests; its logic sits in Tasks 3–6).
- [ ] **Step 6: Commit** `git commit -m "Render touching speakers as one output per group"`.

### Task 8: Group relay radius on the server

**Files:**
- Modify: `src/main/java/com/ravecraft/mod/world/audio/PlayerOutputs.java` (`Cached` gains the group sizes, computed in `load`)
- Modify: `SpeakerHandle.java`, `BlockHandle.java`, `src/main/java/com/ravecraft/mod/network/AudioRelay.java` (`listeners`, `relayRadius`)
- Test: `src/gametest/java/com/ravecraft/mod/gametest/StreamOutputsGameTest.java`

**Interfaces:**
- Consumes: `SpeakerGroups.sizes` (Task 3), `Propagation.relayRadius(..., count)` (Task 2).
- Produces:
  - `SpeakerHandle.groupSizes()`: `default List<Integer>`, one `1` per output; `BlockHandle` returns the cached sizes for a media player.
  - `AudioRelay.relayRadius(SpeakerHandle speaker, SpeakerKind kind, int count)`; the two-argument form calls it with 1. `listeners` uses each output's group size.

- [ ] **Step 1: Write the failing GameTest** `twoTouchingTopsRelayFurther`, modelled on the existing test at line ~74: a media player linked to two RUBBER_TOP side by side → `groupSizes()` is `[2, 2]` and `relayRadius(handle, RUBBER_TOP, 2)` is 225.9 ± 0.5 at full volume; a third top two blocks away has size 1.
- [ ] **Step 2: Run** `./gradlew runGameTest </dev/null`. Expected: FAIL (compile error on `groupSizes`).
- [ ] **Step 3: Implement** the signatures above. Sizes are computed once per cache entry, from the outputs' `block()` positions (an output without a block counts as alone).
- [ ] **Step 4: Run** `./gradlew runGameTest </dev/null`. Expected: PASS.
- [ ] **Step 5: Run** `./gradlew build codeQuality </dev/null`. Expected: BUILD SUCCESSFUL.
- [ ] **Step 6: Commit** `git commit -m "Relay a speaker group as far as it carries"`.

### Task 9: Docs

**Files:**
- Modify: `docs/SPEC.md` (progress line of PR 2b in section 10, gamme d'enceintes)

- [ ] **Step 1:** Mark PR 2b done in `docs/SPEC.md`, in French, with what is left to check in game: compare the six speakers at 5 and 20 blocks, the party speaker about 10 dB louder, a group of 8 tops, a speaker added to and removed from a group mid-track.
- [ ] **Step 2: Run** `./gradlew build codeQuality </dev/null`. Expected: BUILD SUCCESSFUL.
- [ ] **Step 3: Commit** `git commit -m "Mark speaker groups done in the spec"`.
