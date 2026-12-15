# Typed Cable Graph Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Replace the "single line of devices" cable graph with devices that declare their sockets and a signal flow walked from the media player, without changing what the player hears (PR 1 of the amplifier spec).

**Architecture:** `Device` becomes a sealed interface (`MediaPlayer`, `Speaker`) that knows its socket count. A new package-private `SignalFlow` walks the cables breadth-first from each output of a media player and returns a `Flow`: the speakers fed, in order, with their output and step, and the speakers fed twice (muted). `CableSystems.output()/speakers()` and `SocketRef.opposite()` go; their callers read the `Flow`. `ConnectRules` stops refusing loops and refuses only a cable from a device to itself.

**Tech Stack:** Java 25, Fabric 26.3 (Mojang names), JUnit 5, Fabric GameTests.

**Spec:** `docs/superpowers/specs/2026-12-09-amplifier-design.md` (sections 3, 4 and 8 for this PR).

## Global Constraints

- Branch `refactor/typed-cable-graph`, from an up-to-date `main` **after** `feat/home-speakers` is merged.
- No gameplay change: every speaker plays as today, on the same channel, in the same order. Saved cables load unchanged and save in the same format.
- All logic in `core` (pure Java, no Minecraft import), each new `core` class with its JUnit test.
- Code rules of `CLAUDE.md`: Javadoc on every class and public/protected method (`@param`, `@return`), cognitive complexity ≤ 15, cyclomatic ≤ 10, two nesting levels at most, no mutable `static` state, `Optional` only as a return type, records for values.
- `./gradlew build` and `./gradlew codeQuality` green before the PR. Commits in English, imperative, no Claude attribution.
- Out of scope for this PR (spec PR 2): amplifiers, signal levels (`LINE`/`POWER`), gain, passive speakers, mute reasons other than "fed twice", tester colours.

## Review Focus

1. **An old world loads:** saved devices (`kind` present for a speaker, absent for a player, `powered`) decode to the same devices → test in Task 1.
2. **A loop through the player** (output L → A → B → output R), now allowed: both speakers are fed twice and stay silent, nothing loops forever → test in Task 2.
3. **A device the store does not know mid-chain** (`store.device(pos) == null`): the walk goes on through it as a two-socket speaker, as the old walk did → test in Task 2.
4. **Closing a loop inside one system** must not count its media player twice (no false `TWO_PLAYERS`) nor its speakers twice (no false `TOO_MANY`) → test in Task 4.
5. **Speaker order is unchanged** for a plain chain, built forwards or backwards → tests in Tasks 2 and 3.

---

### Task 1: Device becomes a sealed interface with socket counts

**Files:**
- Modify: `src/main/java/com/ravecraft/mod/core/cable/Device.java`
- Modify: every `new Device(` call (main, gametest, test): `blockentity/LinkedSpeakerBlockEntity.java`, `blockentity/SpeakerBlockEntity.java`, `world/cable/CableGraphCodec.java`, `gametest/.../CableNetworkGameTest.java`, `NetworkTesterGameTest.java`, `world/cable/PendingCablesGameTest.java`, and the tests under `src/test/java/com/ravecraft/mod/core/cable/` and `world/cable/CableCodecsTest.java` (list: `grep -rn "new Device(" src`)
- Modify: `core/cable/CableStore.java` (`forgetAlone`), `core/cable/DeviceEdits.java` (loose cables loop), `core/cable/NetworkSnapshot.java` (`looseOf`, drop `SOCKETS`): loop over the device's `sockets()` instead of `2`
- Test: `src/test/java/com/ravecraft/mod/core/cable/DeviceTest.java` (create), `src/test/java/com/ravecraft/mod/world/cable/CableCodecsTest.java`

**Interfaces:**
- Produces:
  - `public sealed interface Device permits Device.MediaPlayer, Device.Speaker`
  - `record MediaPlayer(Facing4 facing, boolean powered) implements Device`
  - `record Speaker(SpeakerKind model, Facing4 facing) implements Device`
  - `static Device player(Facing4 facing, boolean powered)`, `static Device speaker(SpeakerKind model, Facing4 facing)`
  - on `Device`: `Optional<SpeakerKind> kind()` (empty for a player), `Facing4 facing()`, `boolean powered()` (always false for a speaker), `boolean isPlayer()`, `int sockets()` (2 for both), `Device withPowered(boolean on)` (a speaker returns itself)

- [ ] **Step 1: Write the failing tests**

`DeviceTest`:
```java
@Test void aPlayerHasTwoSocketsAndNoKind() {
    Device player = Device.player(Facing4.SOUTH, true);
    assertTrue(player.isPlayer());
    assertEquals(Optional.empty(), player.kind());
    assertEquals(2, player.sockets());
    assertFalse(player.withPowered(false).powered());
}
@Test void aSpeakerHasTwoSocketsAndIsNeverPowered() {
    Device top = Device.speaker(SpeakerKind.RUBBER_TOP, Facing4.WEST);
    assertFalse(top.isPlayer());
    assertEquals(Optional.of(SpeakerKind.RUBBER_TOP), top.kind());
    assertEquals(2, top.sockets());
    assertSame(top, top.withPowered(true));
    assertFalse(top.powered());
}
```
`CableCodecsTest` (or a new `CableGraphCodecTest` next to it if the graph codec is not covered there): decode a saved graph written in today's format — one device `{pos, kind: "rubber_top", facing}` and one `{pos, facing, powered: true}` — and assert they read back as `Device.speaker(RUBBER_TOP, …)` and `Device.player(…, true)`; encode them again and assert the same fields come out (no new field).

- [ ] **Step 2: Run them to see them fail**

Run: `./gradlew test --tests "*DeviceTest" --tests "*CableCodecsTest"`
Expected: FAIL, compilation error (`Device.player` not defined).

- [ ] **Step 3: Turn `Device` into the sealed interface above and replace every `new Device(kind, facing, powered)`**

`new Device(Optional.empty(), f, p)` → `Device.player(f, p)`; `new Device(Optional.of(k), f, false)` → `Device.speaker(k, f)`. `CableGraphCodec` keeps its fields (`kind` optional, `facing`, `powered`) and builds with `kind.map(k -> Device.speaker(k, facing)).orElseGet(() -> Device.player(facing, powered))`. Replace the three `socket < 2` / `SOCKETS` loops with `device.sockets()` (in `forgetAlone`, return early when the store does not know the device).

- [ ] **Step 4: Run the whole suite**

Run: `./gradlew test`
Expected: PASS, every existing test included.

- [ ] **Step 5: Commit**

```bash
git add -A src
git commit -m "Turn the cable device into a sealed media player or speaker"
```

---

### Task 2: SignalFlow walks the cables from a media player

**Files:**
- Create: `src/main/java/com/ravecraft/mod/core/cable/SignalFlow.java` (package-private, final)
- Create: `src/main/java/com/ravecraft/mod/core/cable/Flow.java`, `src/main/java/com/ravecraft/mod/core/cable/Fed.java` (public records)
- Modify: `src/main/java/com/ravecraft/mod/core/cable/CableSystems.java` (add `flow`)
- Test: `src/test/java/com/ravecraft/mod/core/cable/SignalFlowTest.java`

**Interfaces:**
- Consumes: `Device.sockets()`, `Device.isPlayer()` (Task 1); `CableStore.segment(SocketRef)`, `CableStore.device(DevicePos)`; `Segment.other(SocketRef)`.
- Produces:
  - `public record Fed(DevicePos pos, int output, int step)` — `output` is the player's socket (0 = left, 1 = right), `step` is 1 for the first speaker reached on that output, 2 for the next…
  - `public record Flow(List<Fed> fed, Set<DevicePos> fedTwice)` with `List<DevicePos> output(int socket)` (the fed speakers of that output, in order) and `List<DevicePos> speakers()` (all fed speakers, output 0 first)
  - `static Flow SignalFlow.from(CableStore store, DevicePos player)`
  - `public Flow CableSystems.flow(DevicePos player)`

Walk (the rule the tests pin): for output 0, then output 1, breadth-first from the player's socket. Remember every **arrival** socket (`SocketRef` where a cable enters a device); never enter the same one twice. On arrival at:
- a media player: stop;
- a speaker (or a device the store does not know, treated as a two-socket speaker): if it was already reached through its other socket, move it from `fed` to `fedTwice`; otherwise add it to `fed` with this output and step = speakers already crossed on this path + 1. In both cases go on through its other socket (`1 - socket`) with step + 1.

- [ ] **Step 1: Write the failing tests**

Build graphs with the helpers of `CableGraphTest` (`link`, `at`, `top()`, `player()`), then read `graph.systems().flow(at(0))`:
```java
@Test void aChainIsReadInOrder() {            // player 0 → 2 → 4 on output 0
    assertEquals(List.of(new Fed(at(2), 0, 1), new Fed(at(4), 0, 2)), flow.fed());
    assertEquals(List.of(), flow.output(1));
}
@Test void aChainBuiltBackwardsReadsTheSame() { // link 4→2 first, then 2→player socket 1
    assertEquals(List.of(at(2), at(4)), flow.output(1));
}
@Test void bothOutputsAreReadLeftFirst() {    // 2 on output 1, -2 on output 0
    assertEquals(List.of(at(-2), at(2)), flow.speakers());
}
@Test void aLoopThroughThePlayerFeedsItsSpeakersTwice() { // player.0 → 2 → 4 → player.1
    assertEquals(List.of(), flow.fed());
    assertEquals(Set.of(at(2), at(4)), flow.fedTwice());
}
@Test void anUnknownDeviceStillPassesTheSignal() { // chain 0 → 2 → 4, then the store forgets the device at 2 only
    assertEquals(List.of(at(2), at(4)), flow.output(0));
}
@Test void aSpeakerWithNoPlayerIsNotFed() {    // two tops linked, no player
    assertEquals(List.of(), graph.systems().flow(at(2)).fed());
}
```
For `anUnknownDeviceStillPassesTheSignal`, if the store cannot forget a device that still holds a cable through its public API, build the `CableStore` directly in the test (same package) and call `SignalFlow.from` on it.

- [ ] **Step 2: Run them to see them fail**

Run: `./gradlew test --tests "*SignalFlowTest"`
Expected: FAIL, compilation error (`Fed`, `Flow`, `flow` not defined).

- [ ] **Step 3: Implement `Fed`, `Flow`, `SignalFlow.from` and `CableSystems.flow`**

`Flow` copies its inputs (`List.copyOf`, `Set.copyOf`). `SignalFlow` uses an `ArrayDeque` of pending arrivals `(SocketRef, output, step)`; keep each method under the complexity limits (split "arrive at a speaker" into its own method).

- [ ] **Step 4: Run them to see them pass**

Run: `./gradlew test --tests "*SignalFlowTest"`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add src/main/java/com/ravecraft/mod/core/cable src/test/java/com/ravecraft/mod/core/cable/SignalFlowTest.java
git commit -m "Walk the signal from a media player through its cables"
```

---

### Task 3: The game reads the flow; the line walk goes

**Files:**
- Modify: `core/cable/CableSystems.java` (rewrite `system`, delete `output`, `speakers`), `core/cable/SocketRef.java` (delete `opposite`, fix the `socket` Javadoc: "the socket number, 0 and 1 on a speaker, 0 = left and 1 = right output on a media player")
- Modify: `world/cable/CableNetwork.java` (`loadedSpeakers`, drop `PLAYER_OUTPUTS`), `core/cable/NetworkSnapshot.java` (`ranks`, `places`)
- Modify tests: `CableGraphTest` (`ordersTheSpeakersOfAnOutput`, `aChainBuiltBackwardsReadsFromThePlayer`), `DeviceMovesTest` (line 57), `gametest/.../CableNetworkGameTest.java` (line 195)
- Test: `src/test/java/com/ravecraft/mod/core/cable/CableGraphTest.java`

**Interfaces:**
- Consumes: `CableSystems.flow(DevicePos)`, `Flow.output(int)`, `Flow.speakers()`, `Flow.fed()` (Task 2).
- Produces: `CableSystems.system(DevicePos)` = every device reachable through any cable, by any socket (connected component, breadth-first over `0 … sockets() - 1` of each device; a device the store does not know counts as two sockets). `playerOf` unchanged.

- [ ] **Step 1: Write the failing test**

In `CableGraphTest`:
```java
@Test void aSystemIsEveryLinkedDeviceWhateverTheWay() { // player 0 → 2 → 4, plus a cable 4 → 6
    assertEquals(Set.of(at(0), at(2), at(4), at(6)), graph.systems().system(at(6)));
}
```
and switch the two existing order tests to `graph.systems().flow(at(0)).output(n)`.

- [ ] **Step 2: Run it**

Run: `./gradlew test --tests "*CableGraphTest"`
Expected: PASS — the old line walk already finds this system and Task 2's flow already exists. This task is a refactor: the guard is the whole suite and the GameTests in Step 4, which must stay green once the old walk is deleted.

- [ ] **Step 3: Rewrite `system`, move every caller to the flow, delete `output`, `speakers`, `opposite`**

- `CableNetwork.loadedSpeakers(player)`: one `flow(...)`, keep `fed()` order, `SocketSpeaker(pos, fed.output())` for each loaded one.
- `NetworkSnapshot.ranks`: rank = index in `flow.speakers()` + 1. `places`: `new ChainPlace(fed.output() + 1, fed.step())` for each `fed`. A fed-twice speaker gets no rank and no place (tester work comes with PR 2).
- `CableNetworkGameTest` line 195 and `DeviceMovesTest` line 57: read `flow(...).speakers()` / `flow(...).output(0)`.

- [ ] **Step 4: Run the whole suite and the GameTests**

Run: `./gradlew test runGameTest`
Expected: PASS, all tests and GameTests.

- [ ] **Step 5: Commit**

```bash
git add -A src
git commit -m "Read speakers from the signal flow instead of walking a line"
```

---

### Task 4: Loops are allowed, a cable to itself is refused

**Files:**
- Modify: `core/cable/ConnectResult.java` (`ALREADY_LINKED` → `SAME_DEVICE`, key `same_device`), `core/cable/ConnectRules.java` (`checkSystems`)
- Modify: `src/main/resources/assets/ravecraft/lang/en_us.json`, `fr_fr.json`: replace `message.ravecraft.cable.already_linked` with `message.ravecraft.cable.same_device` — en `"A cable cannot link a device to itself"`, fr `"Un câble ne relie pas un appareil à lui-même"`
- Test: `CableGraphTest`, `ConnectResultTest`

**Interfaces:**
- Consumes: `CableSystems.system(DevicePos)` (Task 3).
- Produces: `ConnectResult.SAME_DEVICE`; rules: refuse `SAME_DEVICE` when both ends are on the same device; merge the two systems as a **set** of positions (with the two end devices); `TWO_PLAYERS` when the set holds more than one media player; `TOO_MANY` when it holds one media player and more than `maxSpeakers` non-player devices.

- [ ] **Step 1: Write the failing tests**

Replace `loopsAreRefused` in `CableGraphTest`:
```java
@Test void aLoopIsAllowed() {             // chain(): player 0 → 2 → 4
    assertEquals(ConnectResult.CONNECTED, link(4, 1, top(), 0, 1, player()));
}
@Test void aCableToItselfIsRefused() {
    assertEquals(ConnectResult.SAME_DEVICE, link(4, 1, top(), 4, 0, top()));
}
@Test void closingALoopCountsTheSystemOnce() { // limit 2 speakers, chain player 0 → 2 → 4, close 4.1 → player.1
    assertEquals(ConnectResult.CONNECTED, link(4, 1, top(), 0, 1, player(), limitOf(2)));
}
```
(`limitOf(n)`: the test's `CableLimits` with `maxSpeakers = n`; reuse how `TOO_MANY` is tested at line 174.) In `ConnectResultTest`, the CSV row becomes `"SAME_DEVICE,same_device"`.

- [ ] **Step 2: Run them to see them fail**

Run: `./gradlew test --tests "*CableGraphTest" --tests "*ConnectResultTest"`
Expected: FAIL (`SAME_DEVICE` not defined).

- [ ] **Step 3: Implement the rules above in `ConnectRules.checkSystems`**

- [ ] **Step 4: Run the whole build**

Run: `./gradlew build`
Expected: BUILD SUCCESSFUL (tests, GameTests, datagen).

- [ ] **Step 5: Commit**

```bash
git add -A src
git commit -m "Allow cable loops and refuse a cable from a device to itself"
```

---

### Task 5: Code rules, spec and PR

**Files:**
- Modify: `docs/SPEC.md` (step 2b: "PR `refactor/typed-cable-graph` : graphe à ports typés, sans changement de jeu" with links to the spec and this plan)

- [ ] **Step 1: Run the code rules**

Run: `./gradlew codeQuality`
Expected: BUILD SUCCESSFUL. Fix any finding in the code, never by exception.

- [ ] **Step 2: Update `docs/SPEC.md` and commit**

```bash
git add docs/SPEC.md
git commit -m "Note the typed cable graph in the spec"
```

- [ ] **Step 3: In-game check by the user**

Ask the user to check, in `runClient`: an existing world with a player, two tops and a sub plays as before in stereo; a loop player L → top → top → player R is now accepted and both tops stay silent; a cable from a speaker to itself shows the new message.

- [ ] **Step 4: Push and open the PR only after the user says yes**

PR title `Rewrite the cable graph with typed sockets`, description in French from `.github/pull_request_template.md`.
