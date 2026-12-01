# Loose Cable Ends Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Let a cable stay in the world plugged at one end only, hanging from its last clip, so that a player can pause a lay, cut a laid cable at a clip and rejoin it, and so that breaking a clip block or a device no longer drops the whole cable.

**Architecture:**
- `core.cable` gains `LooseCable` (one socket, at least one clip). `CableGraph` stores loose cables next to segments; they take a socket but carry no sound.
- The arithmetic of cutting a cable into pieces lives in a new pure class `CableCuts`, so that `CableGraph` stays under 500 lines.
- `CableNetwork` saves loose cables and sends them to clients inside the existing `CableView` list, with a `loose` flag.
- `PendingCables` keeps a lay when the item in hand changes. It leaves a loose cable instead of refunding when the player walks away, changes dimension, dies, leaves or the server stops.
- `CableGesture` adds three clicks: resume a loose end, cut or rewind at a clip, and rejoin onto a loose end.

**Tech Stack:** Java 25, Fabric 26.3 (Mojang names), JUnit 5, Fabric GameTests.

**Spec:** [docs/superpowers/specs/2026-12-01-loose-cable-ends-design.md](../specs/2026-12-01-loose-cable-ends-design.md), based on [2026-11-25-linked-speakers-design.md](../specs/2026-11-25-linked-speakers-design.md) § 10.

## Global Constraints

- **Branch:** `feat/cable-laying` (PR #33). Commit locally and never push.
- **Language:** code and commits are in English, in the imperative mood, with no Claude attribution.
- **Done means green:** `./gradlew build` and `./gradlew codeQuality` must pass before a task is done.
  - First run `export JAVA_HOME="/c/Program Files/Eclipse Adoptium/jdk-25.0.5.8-hotspot"`.
  - Run Gradle with `</dev/null`.
- **Code rules:**
  - cognitive complexity ≤ 15 and cyclomatic complexity ≤ 10;
  - at most 2 nested levels;
  - at most 6 parameters;
  - files ≤ 500 lines, GameTests included;
  - Javadoc on every class, on every public or protected method, and on every method over 10 lines;
  - no Minecraft import in `core`;
  - named constants in `core`;
  - every new GameTest class is declared in `src/gametest/resources/fabric.mod.json`.
- **Loose cable** (spec § 3):
  - it has exactly one plugged socket and 1 to `Segment.MAX_CLIPS` clips, ordered from the socket;
  - its free end is its last clip;
  - it takes its socket, so `freeSocket` and `connect` treat that socket as taken;
  - `system`, `output`, `speakers` and `playerOf` ignore it;
  - its device stays in `devices()` while it holds it.
- **Units** (spec § 6):
  - A cable in the world is worth `clips + 1` items, whether it is a segment or a loose cable.
  - A lay in hand is worth `Start.paid` items, which counts its paid clips, plus one when it owns its piece (`Start.owned`).
  - Every operation keeps the total of world, hand, inventory and ground unchanged.
- **Aiming a clip:** a click on a face aims the clip whose `spot` is nearest the hit point, on that host and face, within 3 px (`3.0 / 16`). Otherwise the click keeps its old meaning.
- **Rejoining colours:** a loose end only rejoins a lay of its own colour. Any other colour is refused with the new message `other_color`.
  - Ruling: the spec is silent on this. Mixing colours would make one cable with two colours.
- **New messages**, in `en_us.json` and `fr_fr.json`:

  | Key | English | French |
  |---|---|---|
  | `message.ravecraft.cable.other_color` | "This cable is another colour" | « Ce câble est d'une autre couleur » |
  | `message.ravecraft.cable.left` | "Cable left hanging" | « Câble laissé en attente » |

## Review Focus

1. **A clip block that holds several clips of one cable**, for example a cable running around two faces of one block. Losing that block removes them all. The pieces are the clips before the first lost one and the clips after the last lost one; the clips in between drop, and so does every lost clip except one, which pays the second piece. Pinned by `CableCutsTest.losingTwoClipsOfOneBlockKeepsTheOuterPieces`.
2. **Rejoining a loose end whose device is in an unloaded chunk.** The join only needs the graph's stored `Device`, not a loaded block. Pinned by `CableGraphLooseTest.joinUsesTheStoredDeviceOfTheLooseEnd`.
3. **An old save with no `loose` field** must load with every cable intact. Pinned by `CableCodecsTest.aSaveWithoutLooseCablesLoads`.
4. **Pausing in survival with no spare cable**, after the player switched items and dropped them. Nothing may be created from nothing: the lay is cancelled and refunded. Pinned by `LooseCableGameTest.pausingWithoutASpareCancels`.
5. **Two loose cables of one device** (both sockets), then the device breaks. Both drop, each in its own colour, and nothing is left in the graph. Pinned by `CableGraphLooseTest.removingADeviceDropsItsLooseCables`.

---

### Task 1: Loose cables in the graph

**Files:**
- Create: `src/main/java/com/ravecraft/mod/core/cable/LooseCable.java`
- Create: `src/main/java/com/ravecraft/mod/core/cable/CableUnits.java`
- Modify: `src/main/java/com/ravecraft/mod/core/cable/CableGraph.java`
- Test: `src/test/java/com/ravecraft/mod/core/cable/CableGraphLooseTest.java` (new; reuse the `CableGraphTest` helpers by copying the 4 small factories it needs)

**Interfaces:**
- Produces:
  - `public record LooseCable(SocketRef socket, int color, List<Clip> clips)`:
    - the compact constructor throws `IllegalArgumentException` when `clips` is empty or longer than `Segment.MAX_CLIPS`, then copies the list;
    - `Clip end()` returns the last clip;
    - `int units()` returns `clips.size() + 1`.
  - `public final class CableUnits`:
    - `static int of(Segment s)` returns `clips + 1`;
    - `static int of(LooseCable c)`;
    - `record Settle(int consume, int refund)`;
    - `static Settle settle(int held, int needed)`: when `held < needed`, consume the difference; otherwise refund it.
  - `CableGraph`:
    - `ConnectResult leave(CableEnd start, int color, List<Clip> clips, CableLimits limits)`: `NO_FREE_SOCKET` when the socket is taken, `TOO_FAR` when a span from the socket through the clips is too long, else `CONNECTED`. It throws `IllegalArgumentException` on an empty `clips`.
    - `Optional<LooseCable> loose(SocketRef socket)`;
    - `Collection<LooseCable> allLoose()`;
    - `Optional<LooseCable> resume(SocketRef socket)` removes the loose cable and returns it, and forgets a device left with nothing;
    - `static CableGraph restore(Map<DevicePos, Device>, List<Segment>, List<LooseCable>)`. The old 2-argument `restore` delegates with `List.of()`.
  - Package-private, for `CableCuts` (Task 2):
    - `void plugLoose(LooseCable)` and `void unplugLoose(LooseCable)`, which keep `clipCounts`;
    - `void plugSegment(Segment)` and `void unplugSegment(Segment)`, which are the old `plug` and `unplug`, renamed.

- [ ] **Step 1: Write the failing tests** in `CableGraphLooseTest`:
  - `leavingKeepsTheSocketTaken`: after `leave(end(0,0,top), RED, List.of(clipAt(...)), LIMITS) == CONNECTED`:
    - `freeSocket(at(0))` is `OptionalInt.of(1)`;
    - `connect` on that socket returns `NO_FREE_SOCKET`.
  - `aLooseCableCarriesNoSound`: `player()` at x=0 with a segment to a top at x=2, and a loose cable from the top's socket 1. Then:
    - `system(at(2))` is `{at(0), at(2)}`;
    - `speakers(at(0))` is `[at(2)]`.
  - `leavingWithAnEmptyClipListThrows`.
  - `leavingTooFarIsRefused`: a clip 13 blocks from the socket returns `TOO_FAR`, and `allLoose()` stays empty.
  - `resumeGivesTheCableBackAndFreesTheSocket`:
    - `resume` returns the same `LooseCable`;
    - `allLoose()` is empty and `devices()` is empty;
    - `clipHosts()` is empty.
  - `looseClipsAreWatched`: `clipHosts()` contains the loose cable's clip host.
  - `restoreKeepsLooseCablesWhoseDeviceIsKnown`, and one whose device is missing is left out.
  - `settleConsumesOrRefundsTheDifference`:
    - `settle(2, 5)` is `(3, 0)`;
    - `settle(5, 2)` is `(0, 3)`;
    - `settle(4, 4)` is `(0, 0)`.
- [ ] **Step 2: Run and see it fail.** Run `./gradlew test --tests '*CableGraphLooseTest' </dev/null`. Expected: compilation FAIL, because `LooseCable` does not exist.
- [ ] **Step 3: Implement.**
  - `sockets` stays `Map<SocketRef, Segment>`. Add `private final Map<SocketRef, LooseCable> loose = new TreeMap<>()`.
  - A socket is taken when either map holds it. Use one private `taken(SocketRef)` in `check`, `freeSocket` and `leave`.
  - `forgetAlone` keeps a device that still holds a loose cable.
- [ ] **Step 4: Run** `./gradlew test </dev/null`. Expected: PASS, and the old `CableGraphTest` still passes.
- [ ] **Step 5: Commit** with the message `Let a cable stay plugged at one end with a loose end`.

### Task 2: Cutting, rewinding and losing clips (`CableCuts`)

**Files:**
- Create: `src/main/java/com/ravecraft/mod/core/cable/CableCuts.java`
- Create: `src/main/java/com/ravecraft/mod/core/cable/ClipHit.java`, `Lay.java`, `Cut.java` (same package)
- Modify: `src/main/java/com/ravecraft/mod/core/cable/CableGraph.java`
- Modify: `src/main/java/com/ravecraft/mod/core/cable/ClipLoss.java`
- Test: `src/test/java/com/ravecraft/mod/core/cable/CableCutsTest.java` (new)
- Test: `src/test/java/com/ravecraft/mod/core/cable/CableGraphTest.java` (update `losingAClip…`)

**Interfaces:**
- Consumes: from Task 1, `LooseCable`, `CableUnits`, `plugLoose`, `unplugLoose`, `plugSegment` and `unplugSegment`.
- Produces:
  - `public record ClipHit(SocketRef owner, int index, boolean loose)`:
    - `owner` is the segment's `a()` or the loose cable's socket;
    - `index` counts in that cable's own clip order.
  - `public record Lay(SocketRef start, int color, List<Clip> clips)`: what goes to a player's hand. It owns its piece, and its units are `clips + 1`.
  - `public record Cut(Lay hand, Optional<LooseCable> left, int refund)`: `refund` is the number of items for the player.
  - `public record ClipLoss(int color, List<DevicePos> ends, int dropped)`. It replaces the old record. `ends` are the devices to resend; `dropped` is the number of items falling at the host.
  - `CableGraph`:
    - `Optional<ClipHit> clipAt(DevicePos host, ClipFace face, Vec hit, double reach)`: the nearest clip on that host and face, among segments and loose cables, with `spot` within `reach`;
    - `Cut pick(ClipHit hit)`: spec § 4.1 on a segment and the rewind on a loose cable. It removes from the graph what goes to the hand.
    - `List<ClipLoss> loseClipsAt(DevicePos host, Predicate<ClipFace> lost, CableLimits limits)`: same signature as before, new result and rules (spec § 5).
  - `CableCuts` is package-private and pure. It turns a cable and the indices it loses into the pieces that stay. `CableGraph` applies them.

- [ ] **Step 1: Write the failing tests** in `CableCutsTest`. Use a cable from a top at x=0 socket 0 to a top at x=40 socket 0, with clips every 10 blocks at x=10, 20 and 30, so indices 0 to 2, and `LIMITS` = 12 blocks.
  - `pickingTheMiddleClipSendsTheShorterSideToTheHand`: picking index 2.
    - The hand is the b-side: `start` is `b`, clips `[30]`.
    - Left is a loose cable on `a`, clips `[10, 20]`, end `20`.
    - Refund is 0.
    - Units: before `4 + 1` equal hand `2` plus left `3`.
  - `aTieSendsSideAToTheHand`: picking index 1 of 3 clips.
    - The hand is the a-side, `[10]`.
    - Left is on `b`, `[30]`.
  - `pickingTheOnlyClipUnplugsTheOtherSide`: with one clip, the hand is `a` with no clips, nothing is left, and refund is 1.
  - `rewindingALooseCableGivesBackTheClipsToTheEnd`: a loose cable with `[10, 20, 30]`, picking index 1.
    - The hand is `[10]` from its socket.
    - Nothing is left, and refund is 2.
  - `rewindingTheFirstClipRestartsFromTheSocket`: the hand has no clips, and refund equals the clip count.
  - `losingAClipThatFitsTightens`: the old rule. The cable stays a segment, and `dropped` is 1.
  - `losingAClipTooFarSplitsInTwoLooseCables`:
    - two loose cables, on `a` with `[10]` and on `b` with `[30]`;
    - `dropped` is 0;
    - no segment is left.
  - `losingTheFirstClipOfALongCableUnplugsSideA`: side a has no clips, so it drops its unit. `dropped` is 1, and one loose cable is left on `b`.
  - `losingTwoClipsOfOneBlockKeepsTheOuterPieces` (Review Focus 1): a cable with clips `[10, 20W, 20E, 30]`, where `20W` and `20E` sit on the west and east faces of the block at x=20, and that block is lost.
    - The span from 10 to 30 is 20 blocks, too long, so the cable splits.
    - The pieces are a loose cable on `a` with `[10]` and one on `b` with `[30]`.
    - `dropped` is 1: the second lost clip drops, the first one pays the second piece.
    - Checked with `CableUnits`: before 5 = after 2 + 2 + dropped 1.
  - `aLooseCableLosingItsEndKeepsTheDeviceSide`: a loose `[10, 20]` loses `20` and the span fits, so it is now `[10]`.
  - `aLooseCableLosingAFarClipDropsTheRest`: a loose `[10, 30]` loses `10`. The span from the socket to `30` is too long, so the device side has no clips, and everything drops: `dropped` is `3 - 0`.
  - `clipAtFindsTheNearestClipWithinThreePixels`: `Optional.empty()` at 4 px away.
- [ ] **Step 2: Run and see it fail.** Run `./gradlew test --tests '*CableCutsTest' </dev/null`. Expected: FAIL.
- [ ] **Step 3: Implement** `CableCuts`, `ClipHit`, `Lay`, `Cut`, the new `ClipLoss`, `CableGraph.clipAt`, `pick` and `loseClipsAt`.
  - In `CableGraphTest`:
    - update `losingAClipUnplugsWhenTheSpanIsTooLong`: one clip, both sides empty, `dropped` 2 (the old behaviour, kept);
    - update `losingAClipTightensWhenTheSpanFits` to the new `ClipLoss`.
- [ ] **Step 4: Run** `./gradlew test </dev/null`. Expected: PASS.
- [ ] **Step 5: Commit** with the message `Cut a cable at a clip and keep loose ends when a clip is lost`.

### Task 3: Rejoining, removing and moving with loose cables

**Files:**
- Modify: `src/main/java/com/ravecraft/mod/core/cable/CableGraph.java`
- Test: `src/test/java/com/ravecraft/mod/core/cable/CableGraphLooseTest.java`
- Test: `src/test/java/com/ravecraft/mod/core/cable/CableGraphTest.java` (update `removingOneEndFreesTheOther`)

**Interfaces:**
- Consumes: from Tasks 1 and 2, `LooseCable`, `Lay` and `CableUnits`.
- Produces:
  - `ConnectResult join(CableEnd start, Lay lay, SocketRef looseSocket, CableLimits limits)`.
    - The cable laid is `start → lay.clips → reversed(loose.clips) → looseSocket`.
    - It is checked like `connect`, using the stored `Device` of the loose cable's device.
    - On success the loose cable is replaced by the segment.
    - It returns `NO_FREE_SOCKET` when there is no loose cable at `looseSocket`.
  - `record Removal(List<LooseCable> left, List<CableDrop> drops)` and `record CableDrop(int color, int count)`, both in `core.cable`.
  - `Removal remove(DevicePos pos)`:
    - each segment of `pos` with clips becomes a loose cable on its other socket, hanging from the clip nearest `pos`, which is the last one seen from the other socket;
    - a segment with no clips drops `1`;
    - a loose cable plugged into `pos` drops `clips + 1`.
  - `canMove` and `move` carry loose cables, judging only the span from the socket to the first clip.

- [ ] **Step 1: Write the failing tests:**
  - `joiningTwoLooseEndsMakesOneCable`:
    - a loose cable on a top at x=0 with `[10]`, and a lay from a top at x=30 with `[20]`;
    - `join` returns `CONNECTED`;
    - `at(socketOf30)` is a segment whose clips are, seen from x=30, `[20, 10]`;
    - `allLoose()` is empty;
    - units: the lay's `2` plus the loose cable's `2` equal the segment's `3` plus a refund of 1, checked with `CableUnits.settle`.
  - `joiningTooFarIsRefusedAndChangesNothing`.
  - `joiningTwoPlayersIsRefused`: returns `TWO_PLAYERS`.
  - `joinUsesTheStoredDeviceOfTheLooseEnd` (Review Focus 2): the device is restored through `restore`, with no other cable, and the join succeeds.
  - `removingADeviceLeavesLooseEndsOnTheOtherSide`: a segment with `[10, 20]` from x=0 to x=30, and x=30 is removed. Then:
    - there is a loose cable on x=0 with `[10, 20]`;
    - `drops` is empty.
  - `removingADeviceDropsItsLooseCables` (Review Focus 5): two loose cables on one device, red and undyed. The drops are `(RED, 2)` and `(NO_COLOR, 2)`, and `devices()` is empty.
  - `movingADeviceCarriesItsLooseCable`, and `aMoveThatStretchesTheFirstLooseSpanIsRefused`.
  - Update `CableGraphTest.removingOneEndFreesTheOther`, which has no clips: the drop is `(NO_COLOR, 1)` and nothing is left.
- [ ] **Step 2: Run and see it fail.** Run `./gradlew test --tests '*CableGraph*' </dev/null`. Expected: FAIL.
- [ ] **Step 3: Implement.**
- [ ] **Step 4: Run** `./gradlew test </dev/null`. Expected: PASS.
- [ ] **Step 5: Commit** with the message `Rejoin loose ends and leave them when a device breaks`.

### Task 4: Saving, sending and the world network

**Files:**
- Modify: `src/main/java/com/ravecraft/mod/world/cable/CableCodecs.java`
- Modify: `src/main/java/com/ravecraft/mod/world/cable/CableNetwork.java`
- Modify: `src/main/java/com/ravecraft/mod/world/cable/CableChanges.java` (where `Drop` gets its place)
- Modify: `src/main/java/com/ravecraft/mod/blockentity/CableView.java`
- Test: `src/test/java/com/ravecraft/mod/world/cable/CableCodecsTest.java` (existing file; find it with `grep -rl CableCodecsTest src/test`)
- Test: `src/gametest/java/com/ravecraft/mod/gametest/CableNetworkGameTest.java`

**Interfaces:**
- Consumes: from Tasks 1–3, `restore` with 3 arguments, `allLoose`, `ClipLoss`, `Removal` and `CableDrop`.
- Produces:
  - `CableView` gains a last component, `boolean loose`. For a loose cable:
    - `otherEnd` is the device itself;
    - `to` is `end().spot()`;
    - `draws` is `true`.
  - The codec field is `loose`, optional, defaulting to `false`.
  - `GRAPH` codec field: `loose`, `readable(LOOSE)`, optional, defaulting to `List.of()`.
  - `CableNetwork`:
    - `ConnectResult leave(BlockPos device, int socket, int color, List<Clip> clips)`;
    - `Optional<LooseCable> resume(SocketRef socket)`;
    - `Optional<Cut> pick(ClipHit hit)`;
    - `ConnectResult join(BlockPos start, int socket, Lay lay, SocketRef looseSocket)`;
    - `Optional<ClipHit> clipAt(BlockPos host, Direction face, Vec3 hit)`, which uses the reach of `3.0 / 16`.
  - Each method marks the touched devices like `touched` does.
  - `clipLost` and `removed` drop `ClipLoss.dropped` and `CableDrop.count`, at the host and at the device respectively.

- [ ] **Step 1: Write the failing tests:**
  - `aSaveWithoutLooseCablesLoads` (Review Focus 3): decode a `Dynamic` with only `devices` and `cables`; the segments are intact.
  - `looseCablesSurviveASave`: encode, then decode, and get the same `allLoose()`.
  - In `CableNetworkGameTest`:
    - `clientsSeeALooseCable`: the `views` of the device hold one view with `loose == true` and `to` equal to the end clip's spot.
    - `breakingADeviceLeavesALooseEnd`: a cable from PLAYER to TOP with one clip, then destroy TOP.
      - PLAYER has a loose cable.
      - No cable item dropped near TOP.
    - Keep `breakingAClipBlockUnplugsALongCable` unchanged (one clip, still 2 dropped).
    - Add `breakingAClipBlockOfATwoClipCableLeavesTwoLooseEnds`: two loose cables, and 0 items dropped.
- [ ] **Step 2: Run and see it fail.** Run `./gradlew test </dev/null`, then `./gradlew runGameTest </dev/null`. Expected: FAIL.
- [ ] **Step 3: Implement.**
- [ ] **Step 4: Run** `./gradlew build </dev/null`. Expected: PASS.
- [ ] **Step 5: Commit** with the message `Save loose cable ends and send them to clients`.

### Task 5: Pausing and keeping a lay

**Files:**
- Modify: `src/main/java/com/ravecraft/mod/world/cable/PendingCables.java`
- Modify: `src/main/java/com/ravecraft/mod/item/AudioCableItem.java`
- Modify: `src/main/java/com/ravecraft/mod/world/cable/CableGesture.java` (connect consumes per `Start.owned`)
- Modify: both `lang` files (`left`)
- Test: `src/gametest/java/com/ravecraft/mod/gametest/LooseCableGameTest.java` (new, declared in the gametest `fabric.mod.json`)
- Test: `src/gametest/java/com/ravecraft/mod/gametest/CableGestureGameTest.java` (`cancelledBy`)
- Test: `src/gametest/java/com/ravecraft/mod/world/cable/PendingCablesGameTest.java`

**Interfaces:**
- Consumes: from Task 4, `CableNetwork.leave` and `resume`.
- Produces:
  - `Start` gains `boolean owned`, true when the lay came from the world, and keeps `paid` as the units it holds.
  - `static void startFrom(ServerPlayer player, BlockPos pos, Lay lay)` starts a lay that owns its piece, with `paid = clips + 1`.
  - `static boolean pause(ServerPlayer player)`:
    - with no clips, it calls `cancel` and returns false;
    - otherwise the lay must own its piece: if it does not and the player is not creative, it takes one cable of its colour from the inventory, and with none it calls `cancel` and returns false;
    - it then calls `CableNetwork.leave` on the start device, which must be loaded, and forgets the start;
    - when `leave` is refused, it cancels;
    - it sends the overlay message `left`.
  - `tick`:
    - `holds` no longer cancels;
    - out of reach, another dimension or death calls `pause`.
  - `DISCONNECT` and `stopping` call `pause` instead of `cancel`.
  - A lay whose start device is gone is still cancelled.
  - `AudioCableItem.use`, sneaking in the air, calls `pause`, so the old cancel happens only through `pause` with no clips.
  - In `CableGesture.end`, connecting consumes one item only when `!start.owned()`, in survival; when `owned`, nothing is consumed.

- [ ] **Step 1: Write the failing tests** in `LooseCableGameTest`, using the `CableGestureGameTest` helpers (`devices`, `cables`, `Clicks`):
  - `sneakingInTheAirLeavesALooseEnd`: start at TOP, fix 2 clips, then a sneaking use in the air.
    - The graph has a loose cable on TOP with 2 clips.
    - No lay is pending.
    - The stack lost 3: 2 clips and 1 piece.
  - `pausingWithoutClipsCancels`: as before, the stack is unchanged.
  - `pausingWithoutASpareCancels` (Review Focus 4): survival, fix 1 clip, then empty the inventory and pause.
    - There is no loose cable.
    - The clip is refunded to the inventory.
  - `switchingItemsKeepsTheLay`: set the main hand to `ItemStack.EMPTY`, then `tick`; the lay is still pending.
  - `leavingTheGameLeavesALooseEnd`: with 1 clip, `SharedQueueGameTest.leave`, and a loose cable exists.
  - Update `cancelledBy`: drop the "putting the cable away" and "a cable of another colour" cases, and add them to `switchingItemsKeepsTheLay`. The other cases have no clip, so they still cancel.
  - Update `PendingCablesGameTest`: the stop refund applies to a lay without clips, and a lay with clips becomes a loose cable.
- [ ] **Step 2: Run and see it fail.** Run `./gradlew runGameTest </dev/null`. Expected: FAIL.
- [ ] **Step 3: Implement.**
- [ ] **Step 4: Run** `./gradlew build </dev/null`. Expected: PASS.
- [ ] **Step 5: Commit** with the message `Leave a loose end when a lay is paused or left`.

### Task 6: Resume, cut, rewind and rejoin clicks

**Files:**
- Modify: `src/main/java/com/ravecraft/mod/world/cable/CableGesture.java`. If it would pass 500 lines, move the new clicks into a new `world/cable/LooseCableGesture.java`.
- Modify: `src/main/java/com/ravecraft/mod/item/AudioCableItem.java`
- Create: `src/main/java/com/ravecraft/mod/world/cable/LocalCableClips.java`
- Modify: `src/main/java/com/ravecraft/mod/blockentity/CableDevice.java` (`cables(BlockEntity, received)` feeds `LocalCableClips` on the client)
- Modify: both `lang` files (`other_color`)
- Test: `src/gametest/java/com/ravecraft/mod/gametest/LooseCableGameTest.java`

**Interfaces:**
- Consumes:
  - from Task 4, `CableNetwork.clipAt`, `pick`, `resume` and `join`;
  - from Task 5, `PendingCables.startFrom`, and `Start.owned` and `paid`;
  - from Task 1, `CableUnits.settle`.
- Produces:
  - `static InteractionResult grab(ServerPlayer player, ItemStack stack, BlockPos pos, Direction face, Vec3 hit)`: with no lay pending, it acts on an aimed clip and returns `PASS` when none is aimed.
    - Aiming a loose end resumes it.
    - Aiming any other clip `pick`s it: the hand goes to `startFrom`, and `refund` items go to the inventory.
    - The cable's colour must match the stack. Otherwise it returns `other_color`.
  - In `clip(...)`, when a lay is pending and the click aims the end clip of a loose cable:
    - it calls `join`;
    - on `CONNECTED` it settles units with `CableUnits.settle(start.paid() + loose units, segment units)`, consuming from the stack or refunding to the inventory, never consuming in creative, and calls `PendingCables.laid`;
    - a refusal keeps the lay and shows the usual message;
    - another colour is refused with `other_color`;
    - aiming a clip that is not a loose end places a clip as before.
  - `LocalCableClips`:
    - `static void received(DevicePos device, List<CableView> views)` and `static void clear()`;
    - `static boolean near(BlockPos host, Direction face, Vec3 hit)`: whether some known clip is within `3.0 / 16` there.
  - In `AudioCableItem.useOn`, the server calls `grab` when no lay is pending. On the client, `elsewhere` also returns `SUCCESS` when `LocalCableClips.near(...)`, so that the other hand is not used.
  - `clear()` is called from the existing client disconnect hook that resets `LocalCableStart`.

- [ ] **Step 1: Write the failing tests:**
  - `clickingALooseEndResumesTheLay`:
    - the lay is pending from TOP with the loose cable's clips, `owned == true`;
    - the graph has no loose cable left.
  - `cuttingALaidCableAtAClip`: a cable PLAYER→TOP with clips `[a, b, c]` laid by the test, then a click on `c`, which is nearest to TOP.
    - The lay is pending from TOP with no clips.
    - PLAYER has a loose cable `[a, b]`.
  - `rejoiningMakesTheCableWholeAndGivesOneBack`: after the cut, a click on `b`, the loose end.
    - The segment PLAYER→TOP has clips `[a, b]`.
    - The inventory got 1 back.
    - The total of world plus inventory is unchanged since before the cut.
  - `rewindingALooseCable`: a loose cable `[a, b, c]`, then a click on `b`.
    - The lay is pending with `[a]`.
    - 2 items are refunded.
  - `aLooseEndOfAnotherColourIsRefused`: the overlay says `other_color`, and the lay is unchanged.
  - `aClickOffAnyClipStillFixesAClip`: the old behaviour, a click 5 px from any clip fixes a new clip.
- [ ] **Step 2: Run and see it fail.** Run `./gradlew runGameTest </dev/null`. Expected: FAIL.
- [ ] **Step 3: Implement.**
- [ ] **Step 4: Run** `./gradlew build </dev/null` and `./gradlew codeQuality </dev/null`. Expected: PASS.
- [ ] **Step 5: Commit** with the message `Resume, cut and rejoin cables at their clips`.

### Task 7: Drawing a loose end

**Files:**
- Modify: `src/client/java/com/ravecraft/mod/client/render/CableRenderer.java`
- Modify: `src/client/java/com/ravecraft/mod/client/render/CableMesh.java`. If `CableMesh` would pass 500 lines, put the tail in a new `LooseEndMesh.java`.
- Possibly modify: `tools/textures/linked_speakers.py` and `textures/entity/cable.png`, if the chosen design needs texels.
- Proposals (not committed): `art/proposals/loose_end.png`

**Interfaces:**
- Consumes: from Task 4, `CableView.loose()`.

- [ ] **Step 1: Make 4 proposals and stop for the user's choice.**
  - Draw a board of 4 renders of a cable hanging from a wall clip with a loose end, in the style of `art/proposals/clip_copper.png`. Use Pillow, with the font `C:/Windows/Fonts/arial.ttf`.
  - Variants:
    - (A) a straight tail of 0.5 block falling down, ending in a copper plug like the socket plug;
    - (B) the same, curled into a small loop;
    - (C) a short tail of 0.25 block with a bare copper tip;
    - (D) a tail that falls to the ground, or 1 block at most, with a plug lying flat.
  - Show the board with `SendUserFile` and ask the user to choose. Do not go on before the user answers.
- [ ] **Step 2: Implement the chosen design.**
  - In `compute`, a loose view draws:
    - the catenary from the plug, through the clips, up to `view.to()`;
    - then the tail from `view.to()`.
  - `anchorsNear` and the view-distance rules apply as for other cables.
- [ ] **Step 3: Check it visually.**
  - Run `./gradlew build </dev/null`.
  - Launch `runClient` if the user agrees, or render the mesh points into a PNG with a small JUnit-free debug script in the scratchpad.
  - Compare the result with the chosen proposal.
- [ ] **Step 4: Commit** with the message `Draw the loose end of a cable`.

### Task 8: Documentation

**Files:**
- Modify: `docs/SPEC.md` (section 10, the speaker range: loose ends, pause, cut and rejoin)
- Modify: `docs/superpowers/specs/2026-11-25-linked-speakers-design.md` § 10 (the line « Sinon le câble se débranche » now points to the new spec § 5)

- [ ] **Step 1: Update both documents.** Check that they agree with the spec, §§ 3 to 6.
- [ ] **Step 2: Run** `./gradlew build </dev/null` and `./gradlew codeQuality </dev/null`. Expected: PASS.
- [ ] **Step 3: Commit** with the message `Describe loose cable ends in the spec`.
- [ ] **Step 4: Update the PR #33 description draft** at `C:\Users\justi\AppData\Local\Temp\claude\5600d46520e2bbec\b32a0f49-059a-4dd6-bc92-6745e01b8cb7\scratchpad\pr-cable-laying.md`.
  - Add the loose ends, the tests and the in-game checks.
  - Do not edit the PR on GitHub: that needs the user's yes.
