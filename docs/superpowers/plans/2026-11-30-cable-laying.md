# Cable Laying Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Let a player fix a cable to walls, floors and ceilings with copper clips while laying it. When the block holding a clip goes away, the cable tightens between the neighbouring points, or unplugs if that span is now too long.

**Architecture:**
- A segment of `CableGraph` carries an ordered list of `Clip`s.
- The length rule (`maxCableLength`) applies to each span between neighbouring points: socket, then clips, then socket.
- The server watches the blocks holding clips through one `ServerLevel` mixin, which is a hash lookup on block change with no scan.
- On the client, each span hangs as the existing catenary, and each clip is drawn as a copper plate with a ring.

**Tech Stack:** Java 25, Fabric 26.3 (Mojang names), JUnit 5, Fabric GameTests.

**Spec:** [docs/superpowers/specs/2026-11-25-linked-speakers-design.md](../specs/2026-11-25-linked-speakers-design.md), § 10 (and § 4 for the existing cable, D6/D7).

## Global Constraints

- Code and commits are in English, in the imperative mood, with no Claude attribution.
- `./gradlew build` and `./gradlew codeQuality` must be green before a task is done. Set the environment first with `export JAVA_HOME="/c/Program Files/Eclipse Adoptium/jdk-25.0.5.8-hotspot"`, and run Gradle with `</dev/null`.
- Code rules:
  - cognitive complexity ≤ 15 and cyclomatic complexity ≤ 10;
  - at most 2 nested levels of `if` or loops;
  - at most 6 parameters;
  - Javadoc on every class, every public or protected method, and every method over 10 lines;
  - no Minecraft import in `core`;
  - named constants in `core`.
- No per-tick scans. Derived data is invalidated on events.
- `Segment.MAX_CLIPS = 32`: at most 32 clips per segment (spec § 10), capped before any list codec.
- Items:
  - a clip consumes one cable item, and none in creative;
  - unplugging by hand, or a device's removal, gives back one item per clip plus one for the connection (spec § 10, D6).
- Length: every span between neighbouring points must be ≤ `maxCableLength`, measured in a straight line.
- Clip look (spec § 10, picked by the user among 4 mockups):
  - a copper plate of 3 × 3 px, 0.5 px thick, against the face;
  - a ring 1 px wide around the cable;
  - the same copper as the plugs.
- Losing a clip (spec § 10):
  - The clip's item drops at the host block.
  - If the new span between its neighbours is ≤ the max length, the cable tightens there.
  - Otherwise the whole segment unplugs: it drops one item per remaining clip plus one for the connection, at the host block, and the downstream speakers leave the chain.
- Translations go into both `en_us.json` and `fr_fr.json`.

## Rulings made while planning (spec silent)

- **Clip spot.** The hit point snapped to the 1/16 grid within the face, then pushed out by 1 px along the face normal, which puts the cable's centre 1 px off the surface. A clip needs `state.isFaceSturdy(level, pos, face)`.
- **Refused clips.** A clip is refused with a message when:
  - the face is not sturdy: `message.ravecraft.cable.no_hold`, "Nothing to fix the cable to" / « Rien pour fixer le câble » ;
  - the segment already has 32 clips: `message.ravecraft.cable.too_many_clips`, "Too many clips on this cable" / « Trop d'attaches sur ce câble » ;
  - the new span is too long: the existing `too_far` message.
- **Clicks.** A click with the cable on a non-device block clips only while a cable is started, sneaking or not. With no cable started, nothing happens.
- **Refund on cancel.** The items actually paid for clips (`paid`, 0 in creative) go back into the inventory. They drop at the player's feet if the inventory is full or the player is dead. A disconnect refunds through `ServerPlayConnectionEvents.DISCONNECT`, before the start is forgotten.
- **Clips of a started cable.** A started cable's clips are not watched. When the cable is laid, a clip whose face is no longer sturdy is left out and refunded. The remaining spans are then checked, and an over-long span refuses the cable with `too_far`.

## Review Focus

1. A clip's host block is replaced by another solid block, for example stone mined and replaced in the same tick by a piston. The clip must stay, because the check runs at flush on `isFaceSturdy`, not on the change itself. Test: `clipSurvivesWhenItsBlockIsReplacedBySolid` (Task 4).
2. Two clips on the same host block, from one cable or from two cables. Breaking the block removes both, and each segment is judged separately. Test: `twoCablesClippedToOneBlockAreJudgedApart` (Task 1).
3. An old save, written before clips existed. It must load unchanged, with empty clip lists. Test: `readsCablesSavedBeforeClips` (Task 2).
4. A device moved by the tripod lift. Only its first and last spans are re-measured, so a move that keeps those spans short is allowed. Test: `canMoveMeasuresOnlyTheSpansTouchingTheDevice` (Task 1).
5. Unplugging by hand a cable with clips gives back clips + 1 items, even in a stack of the right colour. Test: `unplugGivesBackOneItemPerClipAndOne` (Task 3).

---

### Task 1: Clips in the cable graph (core)

**Files:**
- Create: `src/main/java/com/ravecraft/mod/core/cable/Clip.java`, `ClipFace.java`, `CableSpans.java`, `ClipLoss.java`
- Modify: `src/main/java/com/ravecraft/mod/core/cable/Segment.java`, `CableGraph.java`
- Test: `src/test/java/com/ravecraft/mod/core/cable/CableSpansTest.java`, `CableGraphTest.java`

**Interfaces (Produces):**
- `public enum ClipFace { DOWN, UP, NORTH, SOUTH, WEST, EAST }`, with `Vec normal()`.
- `public record Clip(DevicePos host, ClipFace face, Vec spot)`, where `host` is the block the clip is fixed to.
- `Segment(SocketRef a, SocketRef b, int color, List<Clip> clips)`:
  - `clips` is ordered from `a` to `b`, copied immutably, and has at most `MAX_CLIPS` elements (otherwise `IllegalArgumentException`);
  - the 3-argument constructor is kept and means no clips;
  - `public static final int MAX_CLIPS = 32`;
  - `Segment other(SocketRef)` is unchanged;
  - `public List<Clip> clipsFrom(SocketRef end)` returns the clips ordered from `end`.
- `CableSpans`:
  - `public static List<Vec> points(Vec from, List<Clip> clips, Vec to)`;
  - `public static double longest(List<Vec> points)`;
  - `public static boolean fits(List<Vec> points, double max)`.
- `CableGraph`:
  - `public ConnectResult connect(CableEnd a, CableEnd b, int color, List<Clip> clips, CableLimits limits)`. The 4-argument form delegates with `List.of()`. `TOO_FAR` now means "some span exceeds `maxLength`".
  - `canMove` measures only the spans touching the moved device: socket to first clip, and last clip to socket.
  - `public Set<DevicePos> clipHosts()` is a live index, kept up to date by plug and unplug.
  - `public List<ClipLoss> loseClipsAt(DevicePos host, CableLimits limits)` handles every segment that has clips on `host`. It removes those clips. If the segment still fits, it is re-plugged with the clips that remain; otherwise it is disconnected.
- `public record ClipLoss(Segment before, Optional<Segment> after, int lost)`:
  - `lost` is the number of clips removed from `host`;
  - `after` is empty when the segment unplugged.

- [ ] **Step 1: Write the failing tests**
  - `CableSpansTest.pointsGoFromSocketThroughClipsToSocket` checks that `points` returns `[from, c1.spot, c2.spot, to]`.
  - `CableSpansTest.longestSpanIsMeasured` uses points (0,0,0), (3,0,0) and (3,4,0), and expects `longest == 4.0`.
  - `CableGraphTest` gains these tests (12-block limit, as in `twelveBlocksAreReachedNotThirteen`):
    - `aClipLetsACableReachTwiceAsFar`: sockets 20 blocks apart with one clip in the middle → `CONNECTED`;
    - `aSpanOverTheLimitIsRefused`: one clip 13 blocks from socket a → `TOO_FAR`;
    - `losingAClipTightensWhenTheSpanFits`: sockets 10 apart with a clip at 5 → `after` is present with no clips, `lost == 1`, and `clipHosts()` is empty;
    - `losingAClipUnplugsWhenTheSpanIsTooLong`: sockets 20 apart with a clip at 10 → `after` is empty, `at(socketA)` is empty, and the devices are forgotten;
    - `twoCablesClippedToOneBlockAreJudgedApart`: two segments on one host, one fits and one does not → two `ClipLoss` values with opposite outcomes;
    - `canMoveMeasuresOnlyTheSpansTouchingTheDevice`;
    - `clipsFromReadsBackwardsFromB`;
    - `moreThan32ClipsAreRejected`, which builds a `Segment` with 33 clips and expects `IllegalArgumentException`.
- [ ] **Step 2: Run the tests and check they fail.**
  Run: `./gradlew test --tests '*CableSpansTest' --tests '*CableGraphTest' </dev/null`.
  Expected: compilation failure (the new types do not exist yet).
- [ ] **Step 3: Implement.**
  - `CableGraph.check` builds the points with `CableSpans.points` from the two `SocketSpots` and the clips, and uses `fits`.
  - `plug` and `disconnect` add and remove each clip's `host` in a `Map<DevicePos, Integer>` count, which backs `clipHosts()`.
  - `restore` passes the saved clips.
- [ ] **Step 4: Run the tests again.** Expected: PASS, and the whole `./gradlew test` is green.
- [ ] **Step 5: Commit** with the message `Carry clips on cable segments and measure each span`.

### Task 2: Save and send clips

**Files:**
- Modify:
  - `src/main/java/com/ravecraft/mod/world/cable/CableCodecs.java`
  - `src/main/java/com/ravecraft/mod/blockentity/CableView.java`
  - `src/main/java/com/ravecraft/mod/world/cable/CableNetwork.java` (`view`)
  - `src/main/java/com/ravecraft/mod/network/payload/CablePendingPayload.java`
- Test: `src/test/java/com/ravecraft/mod/world/cable/CableCodecsTest.java`, `src/test/java/com/ravecraft/mod/network/payload/CablePendingPayloadTest.java`

**Interfaces:**
- Consumes `Clip`, `ClipFace` and `Segment.clipsFrom` from Task 1.
- Produces:
  - `CableView(int socket, DevicePos otherEnd, Vec from, Vec to, int color, boolean draws, List<Clip> clips)`, with `clips` ordered from `from` to `to` (built with `segment.clipsFrom(near)`);
  - `CablePendingPayload.Start(BlockPos pos, int socket, int color, List<Clip> clips)`;
  - a `CLIP` codec with the fields `host` (BlockPos form), `face` (lower-case name) and `spot`;
  - in `SEGMENT`, the field `clips` is optional, defaults to empty, and its list size is limited to `0..MAX_CLIPS`;
  - in `VIEWS`, the field `clips` is optional and defaults to empty;
  - in the payload, the clips use `ByteBufCodecs.list(Segment.MAX_CLIPS)`.

- [ ] **Step 1: Write the failing tests**
  - `CableCodecsTest.clipsRoundTrip`: a graph with one segment and two clips, encoded then decoded, gives equal segments.
  - `CableCodecsTest.readsCablesSavedBeforeClips`: the JSON of an existing test with no `clips` field decodes to segments with `clips().isEmpty()`.
  - `CableCodecsTest.viewsCarryClips`.
  - `CablePendingPayloadTest.clipsRoundTrip`.
- [ ] **Step 2: Run the tests and check they fail.** Run `./gradlew test --tests '*CableCodecsTest' --tests '*CablePendingPayloadTest' </dev/null`. Expected: FAIL.
- [ ] **Step 3: Implement.** Fix every caller of the changed records:
  - `CableView` (the block entities and the renderer);
  - `Start` (`PendingCables.payload`), which passes `List.of()` until Task 3.
- [ ] **Step 4: Run `./gradlew test`.** Expected: PASS.
- [ ] **Step 5: Commit** with the message `Save and send cable clips`.

### Task 3: Clip gesture, refunds and item counts (server)

**Files:**
- Modify:
  - `src/main/java/com/ravecraft/mod/world/cable/CableGesture.java`
  - `PendingCables.java`
  - `CableDrops.java`
  - `CableChanges.java` (Drop gains `count`)
  - `CableNetwork.java` (`connect` gains clips; `removed` drops clips + 1)
  - `src/main/java/com/ravecraft/mod/item/AudioCableItem.java`
  - `src/main/resources/assets/ravecraft/lang/en_us.json`, `fr_fr.json`
- Test: `src/gametest/java/com/ravecraft/mod/gametest/CableGestureGameTest.java`

**Interfaces:**
- Consumes `CableGraph.connect(..., clips, limits)` and `Segment.MAX_CLIPS`.
- Produces:
  - `PendingCables.Start(ResourceKey<Level> level, BlockPos pos, int socket, int color, List<Clip> clips, int paid)`;
  - `static void addClip(ServerPlayer, Clip, boolean paid)`;
  - `cancel(ServerPlayer)` now refunds `paid`;
  - `public static InteractionResult clip(ServerPlayer player, ItemStack stack, BlockPos pos, Direction face, Vec3 hit)` in `CableGesture`;
  - `CableNetwork.connect(BlockPos a, int socketA, BlockPos b, int socketB, int color, List<Clip> clips)`;
  - `CableDrops.stack(int color, int count)` and `spawn(ServerLevel, BlockPos, int color, int count)`.

- [ ] **Step 1: Write the failing GameTests** in `CableGestureGameTest`, on a wall of stone between two devices:
  - `aClipIsFixedToAWallAndUsesOneCable`: 3 cables in hand, start, clip, end → 1 cable left, and the segment has 1 clip whose `host` is the stone;
  - `cancellingGivesBackTheClips`: start, 2 clips, a sneaking click in the air → 3 cables are back in hand;
  - `aClipOnGlassPaneIsRefused`: a non-sturdy face → no clip, no item used;
  - `aClipTooFarFromTheLastPointIsRefused`;
  - `unplugGivesBackOneItemPerClipAndOne`: 2 clips → 3 items of the cable's colour;
  - `breakingADeviceDropsItsClipsToo`: 2 clips, device broken → 3 items dropped.
- [ ] **Step 2: Run the tests and check they fail.** Run `./gradlew runGameTest </dev/null`. Expected: the new tests FAIL.
- [ ] **Step 3: Implement.**
  - **`AudioCableItem.useOn`.** Device blocks still handle non-sneaking clicks themselves, so `useOn` only sees clicks on devices when the player sneaks. Handle the click in this order:
    1. The player is sneaking and the block is a device: return `CableGesture.use(...)`, as today.
    2. The player has a started cable: return `CableGesture.clip(player, stack, pos, context.getClickedFace(), hit)`.
    3. Otherwise: return `FAIL` when sneaking (as today) and `PASS` when not.
  - **`PendingCables`.** `reaches` measures from the last clip's spot when there is one, otherwise from the socket. Register `ServerPlayConnectionEvents.DISCONNECT` to cancel with refund. Implement `give` as `placeItemBackInInventory` for living players, and an `ItemEntity` at the player's position otherwise.
  - **Laying.** `end` drops the clips whose face is no longer sturdy, refunding them, then calls `network.connect(..., clips)`.
  - **Translations.** Add the two new messages.
- [ ] **Step 4: Run `./gradlew build`.** Expected: PASS.
- [ ] **Step 5: Commit** with the message `Fix cables to walls with clips while laying them`.

### Task 4: Watch the blocks holding clips

**Files:**
- Create: `src/main/java/com/ravecraft/mod/mixin/ServerLevelMixin.java` (declared in `src/main/resources/ravecraft.mixins.json`)
- Modify: `CableNetwork.java`, `CableChanges.java`
- Test: `src/gametest/java/com/ravecraft/mod/gametest/CableNetworkGameTest.java`

**Interfaces:**
- Consumes `CableGraph.clipHosts()`, `loseClipsAt`, `ClipLoss` and `CableDrops.spawn(..., count)`.
- Produces:
  - `public void blockChanged(BlockPos pos)` in `CableNetwork`. It does an O(1) lookup in `clipHosts()`, and on a hit calls `changes.clipHost(DevicePos)`.
  - At `flush`, for each marked host whose clip face is no longer sturdy (checked per clip, since clips on different faces of one host are judged apart), `CableNetwork.clipLost(DevicePos)` applies `loseClipsAt`, then drops items and touches the ends.

- [ ] **Step 1: Write the failing GameTests** in `CableNetworkGameTest`:
  - `breakingAClipBlockTightensAShortCable`: sockets 10 apart with a clip on stone at 5; set the stone to air → the segment stays with 0 clips, and 1 cable item drops at the stone;
  - `breakingAClipBlockUnplugsALongCable`: sockets 20 apart with a clip at 10 → both sockets are free, and 2 items drop at the stone (1 clip + 1 connection);
  - `clipSurvivesWhenItsBlockIsReplacedBySolid`: replace the stone with dirt in one `setBlock` → the clip stays;
  - `anExplodedClipBlockCounts`: `level.explode` breaks the host → same outcome as breaking it.
- [ ] **Step 2: Run the tests and check they fail.** Run `./gradlew runGameTest </dev/null`. Expected: the new tests FAIL.
- [ ] **Step 3: Implement.** The mixin injects at `HEAD` of `ServerLevel#updatePOIOnBlockStateChange(BlockPos, BlockState, BlockState)`, which `Level#setBlock` calls on every changed state, and calls `CableNetwork.get(this).blockChanged(pos)`. Check the method still exists in 26.3 before writing the mixin (the minecraft-dev MCP, or the sources jar).
- [ ] **Step 4: Run `./gradlew build`.** Expected: PASS.
- [ ] **Step 5: Commit** with the message `Tighten or unplug a cable when a clip loses its block`.

### Task 5: Draw spans and copper clips (client)

**Files:**
- Create: `src/main/java/com/ravecraft/mod/core/cable/ClipPose.java`
- Modify:
  - `src/client/java/com/ravecraft/mod/client/render/CableRenderer.java`
  - `PendingCableRenderer.java`
  - `CableMesh.java`
- Test: `src/test/java/com/ravecraft/mod/core/cable/ClipPoseTest.java`

**Interfaces:**
- Consumes `CableView.clips` and `CablePendingPayload.Start.clips`.
- Produces:
  - `public record ClipPose(Vec normal, Vec along, Vec across)`;
  - `public static ClipPose of(Clip clip, Vec previous, Vec next)`:
    - `along` is `next − previous` projected onto the face plane, then normalised;
    - when that projection is under 1e-6, `along` falls back to the face's first in-plane axis (for UP and DOWN: +X; otherwise +Y);
    - `across = normal × along`;
  - `CableMesh.submitClip(PoseStack, SubmitNodeCollector, Clip, ClipPose, Paint, Vec origin)` draws:
    - the plate, 3 × 3 px and 0.5 px thick, from the face outwards;
    - the ring, 1 px along `along`, enclosing the 1 px cable with 0.25 px around it, from 0.5 px to 1.75 px off the face;
    - both with the copper texels of the plug in `textures/entity/cable.png`.

- [ ] **Step 1: Write the failing tests** in `ClipPoseTest`:
  - `alongFollowsTheCableOnAWall`;
  - `alongFallsBackWhenTheCableLeavesStraightOut`;
  - `axesAreOrthonormal`.
- [ ] **Step 2: Run the tests and check they fail.** Run `./gradlew test --tests '*ClipPoseTest' </dev/null`. Expected: FAIL.
- [ ] **Step 3: Implement.**
  - **`CableRenderer.compute`.** Build the point list:
    - the first plug tip;
    - then a catenary (`CableCurve.points(..., ground)`) for each span between consecutive points;
    - then the last plug tip;
    - join the spans without duplicating the shared points;
    - keep `CableMesh.throughPlugs` at both ends.
  - **Clips.** Submit each clip after the tube, with `lights` sampled at its spot.
  - **`PendingCableRenderer`.** Do the same from the socket, through the clips, to the hand.
- [ ] **Step 4: Run `./gradlew build`.** Expected: PASS.
- [ ] **Step 5: Check visually.** Ask the user to run `runClient` and look at a cable clipped to a wall, a floor and a ceiling.
- [ ] **Step 6: Commit** with the message `Draw clipped cables span by span with copper clips`.

### Task 6: Spec status

**Files:** Modify `docs/SPEC.md`, at the « Pose réaliste du câble (PR `feat/cable-laying`) » line.

- [ ] **Step 1: Update the line.** Describe the feature in one sentence, link this plan, and end it with « En attente de la vérification en jeu ». Leave the box unticked.
- [ ] **Step 2: Run `./gradlew build` and `./gradlew codeQuality`.** Expected: both green.
- [ ] **Step 3: Commit** with the message `Describe cable laying in the spec`.
