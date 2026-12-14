# Bus Render Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Make the client render every speaker output from a summing stereo bus of float samples instead of from one stream's raw PCM, with no audible change.

**Architecture:** A new pure-Java `core.audio.mix.MixBus` adds interleaved 16-bit blocks (with a gain) into a left and a right float buffer, and gives each output the channel it plays (left, right, or their mean). `SessionMixer` sums a session's ring block into the bus and hands the output's channel, as floats, to `RenderOutput.block`, which no longer decodes PCM. `ChannelSplit` goes away: the bus replaces it.

**Tech Stack:** Java 25, Fabric (Minecraft 26.3, Mojang names), JUnit 5, OpenAL through the existing `AlSource`.

**Spec:** [docs/superpowers/specs/2026-12-14-mixing-console-design.md](../specs/2026-12-14-mixing-console-design.md), §5.1 and §7 (PR `refactor/bus-render`).

**Scope against the spec:** §5.1 lists what the bus engine makes possible. This PR lays the bus and the float path only. Three pieces wait for `feat/analog-mixer`, the first PR where two streams meet:
- a mix fed by several streams, each with its own clock;
- one source per speaker group (without a table, a group is already fed by one player, so the count does not change);
- amp saturation on the sum (with one stream per amp channel, the sum is that stream).

## Global Constraints

- Branch `refactor/bus-render`, cut from `docs/mixing-console-spec`. Commits in English, imperative, **no Claude attribution line**. Never push without the user's yes.
- `core` imports nothing from Minecraft nor the rest of the mod (ArchUnit). Every new `core` class has its JUnit test.
- No allocation on the audio thread per block: `MixBus` buffers are allocated once, in its constructor.
- Checkstyle/PMD: Javadoc on the class, on every public method (`@param`, `@return`) and on every method over 10 lines; cyclomatic ≤ 10, cognitive ≤ 15, at most two nested `if`/loops; named constants in `core`.
- Done only when `./gradlew build` and `./gradlew codeQuality` are green (`export JAVA_HOME="/c/Program Files/Eclipse Adoptium/jdk-25.0.5.8-hotspot"`, `</dev/null`).
- No audible change: same channel picked, same processing order (speaker EQ → soft clip → radiation → occlusion → chorus), samples within one 16-bit step (1/32768) of the old path.

## Review Focus

1. **A mono stream** (1 channel) on a stereo amp: both the left and the right speakers must play it, as before. Covered by `MixBusTest.monoBlockFeedsBothSides`.
2. **Full-scale negative samples** (−32768): the result must be exactly −1, and the bus must not wrap around. Covered by `MixBusTest.fullScaleStaysInRange`.
3. **A block shorter than the bus** (end of a track): the frames after it must be silent, not left over from the previous block. Covered by `MixBusTest.clearSilencesFramesNotAdded`.
4. **A stream wider than stereo:** today `ChannelSplit` takes the last channel for an index past it and averages all channels for BOTH. Streams are built stereo (`Pcm16.toLayout`), so `MixBus.add` rejects more than 2 channels rather than guess. Covered by `MixBusTest.rejectsMoreThanTwoChannels`.
5. **Outputs joining, leaving or restarting** mid-track (crossfade, `SessionSync` join): the bus must not change which block an output plays. The block numbering in `SessionMixer` stays as is, and only the step that turns a block into samples changes. Checked in game (Task 2, Step 6).

---

### Task 1: `MixBus` in `core`

**Files:**
- Create: `src/main/java/com/ravecraft/mod/core/audio/mix/MixBus.java`
- Create: `src/test/java/com/ravecraft/mod/core/audio/mix/MixBusTest.java`
- Delete: `src/main/java/com/ravecraft/mod/core/audio/ChannelSplit.java`, `src/test/java/com/ravecraft/mod/core/audio/ChannelSplitTest.java` (their cases move into `MixBusTest`)

**Interfaces:**
- Produces:
  - `public final class MixBus`;
  - `public MixBus(int frames)`: capacity in frames, both buffers zeroed;
  - `public void clear()`: zeroes both sides;
  - `public void add(byte[] pcm, int channels, double gain)`: adds interleaved 16-bit little-endian PCM of 1 or 2 channels, each sample divided by 32768 and multiplied by `gain`. Mono goes to both sides. More than 2 channels, or more frames than the capacity, throws `IllegalArgumentException`;
  - `public int frames()`: the frames of the last block added since `clear()` (the longest one);
  - `public void take(OutputChannel channel, float[] out)`: writes `frames()` samples into `out`. `LEFT` copies the left side, `RIGHT` the right side, and `BOTH` writes `(left + right) / 2`.

- [ ] **Step 1: Write the failing tests** (`MixBusTest`, helper `stereo(short... lr)` / `mono(short... m)` building PCM bytes with `Pcm16.put`)

```java
@Test void stereoBlockTakesEachSide() {        // add stereo (1000, -2000), (3000, 4000)
    // take LEFT → {1000/32768f, 3000/32768f}; take RIGHT → {-2000/32768f, 4000/32768f}; frames() == 2
}
@Test void monoBlockFeedsBothSides() {          // add mono (1000), (-500)
    // LEFT, RIGHT and BOTH all → {1000/32768f, -500/32768f}
}
@Test void bothIsTheMeanOfTheSides() {          // stereo (1000, 3000) → BOTH {2000/32768f}
}
@Test void blocksAddWithTheirGain() {           // add stereo (1000,1000) gain 1, then stereo (1000,1000) gain 0.5
    // LEFT → {1500/32768f}
}
@Test void clearSilencesFramesNotAdded() {      // add a 4-frame block, clear() → frames() == 0;
    // add a 2-frame block → frames() == 2 and LEFT equals the second block only
}
@Test void fullScaleStaysInRange() {            // stereo (-32768, 32767) → LEFT {-1f}, RIGHT {32767/32768f}
}
@Test void rejectsMoreThanTwoChannels() {       // assertThrows(IllegalArgumentException, add(new byte[12], 3, 1))
}
@Test void rejectsMoreFramesThanItHolds() {     // new MixBus(1); assertThrows on a 2-frame stereo block
}
@Test void matchesTheOldChannelPick() {         // the no-audible-change proof
    // a 480-frame stereo block of a fixed Random(42) seed; for LEFT, RIGHT, BOTH,
    // take() equals the old path within 1/32768f: old = sampleAt(ChannelSplit-equivalent) / 32768f,
    // where the old BOTH was the integer mean (l + r) / 2 truncated toward zero
}
```

- [ ] **Step 2: Run them to see them fail**

Run: `./gradlew test --tests "com.ravecraft.mod.core.audio.mix.MixBusTest" </dev/null`
Expected: FAIL to compile, `MixBus` does not exist.

- [ ] **Step 3: Implement `MixBus`** with two `float[]` buffers of `frames` length, and an `int filled` counter that `clear()` resets and `add` raises. Read the samples with `Pcm16.sampleAt`. `SAMPLE_SCALE = 32768f` is a named constant.

- [ ] **Step 4: Delete `ChannelSplit` and `ChannelSplitTest`.** `SessionMixer` still imports it, so the client compile breaks until Task 2. Do Task 2 before running the full build.

- [ ] **Step 5: Run the tests to see them pass**

Run: `./gradlew test --tests "com.ravecraft.mod.core.audio.mix.MixBusTest" </dev/null`
Expected: PASS, 9 tests.

- [ ] **Step 6: Commit** (together with Task 2, so that every commit compiles)

---

### Task 2: Render through the bus

**Files:**
- Modify: `src/client/java/com/ravecraft/mod/client/audio/render/SessionMixer.java` (`fill`, `blockFor`, the fields)
- Modify: `src/client/java/com/ravecraft/mod/client/audio/render/RenderOutput.java` (`block`)
- Modify: `docs/SPEC.md` (line 2d: note the first PR)

**Interfaces:**
- Consumes: `MixBus(int)`, `clear()`, `add(byte[], int, double)`, `frames()`, `take(OutputChannel, float[])` from Task 1.
- Produces:
  - `RenderOutput.block(float[] samples, int count, ByteBuffer out, double highLoss, @Nullable FluidReverb fluid)`: processes `samples[0..count)` in place, in this order: EQ, `SoftClip`, radiation, occlusion, chorus. It then writes 16-bit PCM into `out`, cleared and flipped, with the clamp unchanged;
  - `SessionMixer.blockFor(BlockRing, RenderOutput) -> int`: the number of samples written into `scratch`.

- [ ] **Step 1: In `SessionMixer`**, add a field `private final MixBus bus = new MixBus(BLOCK_SAMPLES);`. Then make `blockFor` an instance method:
  - it keeps the skip to `ring.oldest()` and the `nextBlock++`;
  - it does `bus.clear(); bus.add(block.pcm(), block.channels(), 1); bus.take(output.channel, scratch); return bus.frames();`.

  `fill` then calls `output.block(scratch, count, pcm, highLossDb, mix.chorus())`. Add `// shortcut: re-sums the block for each output; sum once per mix when a mix has several streams (feat/analog-mixer)`.

- [ ] **Step 2: In `RenderOutput.block`**, drop the PCM decode loop and take `float[] samples, int count`. The rest stays as is. Update the Javadoc: the samples are the output's channel, from the bus.

- [ ] **Step 3: Build and check quality**

Run: `./gradlew build codeQuality </dev/null`
Expected: BUILD SUCCESSFUL. All JUnit tests and GameTests pass (421 GameTests before this PR). Checkstyle and PMD are clean.

- [ ] **Step 4: Add the first PR to `docs/SPEC.md`**, under line 2d: `- [ ] PR \`refactor/bus-render\` (plan [2026-12-14-bus-render.md](superpowers/plans/2026-12-14-bus-render.md)) : le rendu passe par un bus stéréo en flottants (MixBus) au lieu du PCM brut d'un flux ; aucun changement audible.`

- [ ] **Step 5: Commit**

```bash
git add src/main/java/com/ravecraft/mod/core/audio/mix src/test/java/com/ravecraft/mod/core/audio/mix \
  src/client/java/com/ravecraft/mod/client/audio/render/SessionMixer.java \
  src/client/java/com/ravecraft/mod/client/audio/render/RenderOutput.java docs/SPEC.md
git rm src/main/java/com/ravecraft/mod/core/audio/ChannelSplit.java src/test/java/com/ravecraft/mod/core/audio/ChannelSplitTest.java
git commit -m "Render speaker outputs through a stereo mix bus"
```

- [ ] **Step 6: In-game check (by the user)**, compared with the `docs/mixing-console-spec` build:
  - a player in stereo plays left on the orange output and right on the blue one;
  - a portable speaker plays alone in mono;
  - an amp at 3 heads still saturates;
  - adding or removing a speaker mid-track still crossfades without a click.
