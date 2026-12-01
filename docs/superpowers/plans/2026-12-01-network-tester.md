# Network Tester Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** A `ravecraft:network_tester` item: a right click on a device, a clip or a loose end selects that cable system, which the holder sees through blocks with labels and a summary while the tester stays in the main hand.

**Architecture:** The server owns the selection (one anchor device per player) and builds a capped, pure-Java `NetworkSnapshot` from the `CableGraph`; it sends it to that player only, again (at most twice a second) when the cable changes touch the selected system. The client keeps the last view and draws it with vanilla gizmos on top of the blocks (as `SoundViewRenderer` does), plus a HUD summary.

**Tech Stack:** Java 25, Fabric 0.166.2+26.3 on Minecraft 26.3 (Mojang names), JUnit 5, Fabric GameTests, Pillow for the texture.

**Spec:** [docs/superpowers/specs/2026-12-01-network-tester-design.md](../specs/2026-12-01-network-tester-design.md)

## Global Constraints

- Every Bash command starts with `export JAVA_HOME="/c/Program Files/Eclipse Adoptium/jdk-25.0.5.8-hotspot"`; Gradle runs with `</dev/null` and its output goes to a log in the scratchpad.
- No `net.minecraft` import in `core`; no `net.minecraft.client` import in `src/main`.
- Methods: cognitive complexity ≤ 15, cyclomatic ≤ 10, at most 2 nesting levels, at most 6 parameters; files ≤ 500 lines (`CableNetwork.java` is at 499: do not add lines to it); Javadoc on every class, every public/protected method (with `@param`/`@return`) and every method over 10 lines.
- `RaveCraft.id(path)` for identifiers, `RaveCraft.LOGGER` for logs, named constants in `core`.
- Caps applied **before** sending: 64 devices, 128 cables, 4 096 anchor points in all; past them the summary says partial and its counts stay exact.
- Server resends a selection at most **2 times per second** (every 10 ticks) per player; no block or chunk scan per tick.
- Drawing distance: 64 blocks. Colours: cyan `0xFF46D2E6` (devices, cables), copper `0xFFE0895F` (clips), red `0xFFE24B4A` (loose spans and tails, dashed).
- Translations in both `en_us.json` and `fr_fr.json`. Commits in English, imperative, **no** `Co-Authored-By` line. Never `git push`.
- Done means `./gradlew build` and `./gradlew codeQuality` green.

## Review Focus

- A click on a clip or loose end of a cable whose other device is in an unloaded chunk: the selection still works and the summary counts the far part; the client draws it without ground.
- A selected system cut in two while selected: the view follows the half holding the anchor; the other half disappears within 10 ticks.
- The anchor device broken while its system still has other devices: the anchor moves, the view stays.
- A player who switches hotbar slot, dies, changes dimension or logs out: the selection is dropped on the server and the view on the client, with no stale view left on screen when they pick the tester up again.
- A system larger than the caps (70 devices): the packet never exceeds the codec's list limits (a disconnect), the summary says partial.

---

## File Structure

| File | Role |
|---|---|
| `src/main/java/com/ravecraft/mod/core/cable/NetworkSnapshot.java` (create) | Pure Java: walk a system from an anchor, ranks, wires, summary, caps |
| `src/test/java/com/ravecraft/mod/core/cable/NetworkSnapshotTest.java` (create) | JUnit for the above |
| `src/main/java/com/ravecraft/mod/network/payload/NetworkViewPayload.java` (create) | S→C view or clear, codecs with the caps |
| `src/test/java/com/ravecraft/mod/network/payload/NetworkViewPayloadTest.java` (create) | Round trips |
| `src/main/java/com/ravecraft/mod/network/ModPayloads.java` (modify) | Register the payload clientbound |
| `src/main/java/com/ravecraft/mod/item/NetworkTesterItem.java` (create) | The item: air click clears, tooltip |
| `src/main/java/com/ravecraft/mod/registry/ModItems.java`, `ModCreativeTabs.java` (modify) | Register, tab after `AUDIO_CABLE` |
| `tools/textures/network_tester.py` (create), `tools/textures/gen_textures.py` (modify) | The chosen A1 grid |
| datagen: `RaveCraftModelProvider`, `RaveCraftRecipeProvider`, `RaveCraftItemTagProvider` (modify) | Flat model, shapeless recipe, `c:tools` |
| `src/main/resources/assets/ravecraft/lang/en_us.json`, `fr_fr.json` (modify) | Keys of spec §8 |
| `src/test/java/com/ravecraft/mod/ConventionTagsTest.java` (modify) | Declare the tester's tag |
| `src/main/java/com/ravecraft/mod/world/cable/CableChanges.java` (modify) | `onTouched` listener fired at the end-of-tick flush |
| `src/main/java/com/ravecraft/mod/world/cable/LooseCableGesture.java` (modify) | Make `looseEndNear` reachable from the package |
| `src/main/java/com/ravecraft/mod/world/cable/NetworkSelections.java` (create) | Anchor per player, marking, throttled sends, clearing rules |
| `src/main/java/com/ravecraft/mod/world/cable/NetworkTesterGesture.java` (create) | `UseBlockCallback`: device, clip, loose end, other block |
| `src/main/java/com/ravecraft/mod/world/cable/NetworkNames.java` (create) | Translation key of a device's name |
| `src/main/java/com/ravecraft/mod/RaveCraft.java` (modify) | `init()` the two new world classes |
| `src/gametest/java/com/ravecraft/mod/gametest/NetworkTesterGameTest.java` (create), gametest `fabric.mod.json` (modify) | GameTests |
| `src/client/java/com/ravecraft/mod/client/render/ClientNetworkView.java` (create) | Receiver, current view, clearing on hand change and disconnect |
| `src/client/java/com/ravecraft/mod/client/render/NetworkViewRenderer.java` (create) | Gizmos through blocks, labels, HUD summary |
| `src/client/java/com/ravecraft/mod/client/RaveCraftClient.java` (modify) | Register both |
| `docs/SPEC.md` (modify) | Mark done once checked in game |

---

### Task 1: `NetworkSnapshot` in `core`

**Files:**
- Create: `src/main/java/com/ravecraft/mod/core/cable/NetworkSnapshot.java`
- Test: `src/test/java/com/ravecraft/mod/core/cable/NetworkSnapshotTest.java`

**Interfaces:**
- Consumes: `CableGraph.segments(DevicePos)`, `allLoose()`, `device(DevicePos)`, `speakers(DevicePos)`, package-private `spot(SocketRef)`; `Segment.clipsFrom(SocketRef)`, `Segment.other`; `LooseCable.socket()/clips()/color()`; `Device.isPlayer()`, `Device.kind()`.
- Produces:
  ```java
  public record NetworkSnapshot(List<Node> devices, List<Wire> wires, Summary summary) {
      public static final int MAX_DEVICES = 64;
      public static final int MAX_WIRES = 128;
      public static final int MAX_POINTS = 4096;
      public static final int NO_RANK = 0;
      public static Optional<NetworkSnapshot> of(CableGraph graph, DevicePos anchor); // empty: anchor unknown, or no cable and no loose cable
      public Set<DevicePos> members();          // every device of the system, caps ignored
      public record Node(DevicePos pos, Device device, int rank) {}   // rank 1.. for speakers behind a player, NO_RANK otherwise
      public record Wire(Vec from, List<Clip> clips, Optional<Vec> to, int color) { public boolean loose(); public int points(); } // to empty = loose; points = clips + 1 or + 2
      public record Summary(boolean player, int speakers, int loose, int length, boolean partial) {}
  }
  ```

- [ ] **Step 1: Write the failing tests** (build graphs with `CableGraph.restore(devices, segments, loose)`, devices placed so that socket spots are known; use `Device` with `Optional.empty()` kind for the player as the existing `CableGraphLooseTest` does)

  - `ranksFollowTheOutputsOfThePlayer`: player P, chain P→A→B on output 0 and P→C on output 1; anchor B. Assert ranks A=1, B=2, C=3, P=`NO_RANK`, devices start with P, `summary().player()` true, `speakers()` 3.
  - `aSystemWithoutPlayerHasNoRanks`: A–B linked, anchor A; all ranks `NO_RANK`, `summary().player()` false, `speakers()` 2.
  - `walksBothWaysFromASpeaker`: same as the first test but anchor C: `members()` is {P, A, B, C}.
  - `looseCablesBelongToTheirDevice`: A–B plus a loose cable on B's free socket with 2 clips; one wire with `loose()` true, `to()` empty, `clips()` the 2 clips; `summary().loose()` 1.
  - `lengthSumsStraightSpans`: P at (0,64,0) and A whose socket spot is 10 blocks away in x with one clip at the middle 3 blocks up; `length` = `Math.round(2 * Math.hypot(5, 3))` = 12.
  - `aLoneDeviceIsNoSystem`: one device, no cable: `of` returns empty; an unknown anchor returns empty.
  - `capsKeepCountsExact`: a chain of 70 speakers behind a player (2 sockets each, chained through `opposite()`): `devices().size()` 64, `wires().size()` ≤ 128, `summary().speakers()` 70, `summary().partial()` true, sum of `points()` ≤ 4096.
  - `pointsCapCutsWires`: 40 devices in a chain whose cables each carry 120 clips (total > 4096 points): sum of `points()` ≤ 4096, `wires().size()` < 39, `partial()` true, `summary().length` still counts every cable.

- [ ] **Step 2: Run the tests to see them fail**

  Run: `./gradlew test --tests "*NetworkSnapshotTest" </dev/null > "$S/t1.log" 2>&1; tail -30 "$S/t1.log"`
  Expected: compilation failure, `NetworkSnapshot` missing.

- [ ] **Step 3: Implement `NetworkSnapshot`**

  Rank ruling: the spec (§5) wants the order in which the sound arrives; `CableGraph.speakers(player)` gives output 0's chain then output 1's, which is that order. Use it rather than a new walk.

  Walk: breadth-first from the anchor over `segments(pos)` (the other end's `pos()`), visited set in insertion order. Ranks: when a member `isPlayer()`, number `graph.speakers(player)` 1, 2, … in that order (first player found if several). Order of `devices`: players first, then by rank, then the rest in `DevicePos` order; cut at `MAX_DEVICES`. Wires: each segment once (key: the smaller `SocketRef`), from `spot(a)` through `clipsFrom(a)` to `spot(b)`, then each loose cable of a member from `spot(socket)` through its clips; add while the wire count stays ≤ `MAX_WIRES` and the point total ≤ `MAX_POINTS`. Length: per wire, sum of distances between consecutive anchors (from, clip spots, to), total rounded once with `Math.round`. `partial` = any device or wire left out. Keep each method short (split walk, ranks, wires, summary).

- [ ] **Step 4: Run the tests to see them pass**

  Run: `./gradlew test --tests "*NetworkSnapshotTest" </dev/null > "$S/t1.log" 2>&1; tail -30 "$S/t1.log"`
  Expected: `BUILD SUCCESSFUL`, 8 tests passed.

- [ ] **Step 5: Commit**

  ```bash
  git add src/main/java/com/ravecraft/mod/core/cable/NetworkSnapshot.java src/test/java/com/ravecraft/mod/core/cable/NetworkSnapshotTest.java
  git commit -m "Build a capped snapshot of a cable system"
  ```

### Task 2: `NetworkViewPayload`

**Files:**
- Create: `src/main/java/com/ravecraft/mod/network/payload/NetworkViewPayload.java`
- Modify: `src/main/java/com/ravecraft/mod/network/ModPayloads.java` (after the `CablePendingPayload` line)
- Test: `src/test/java/com/ravecraft/mod/network/payload/NetworkViewPayloadTest.java`

**Interfaces:**
- Consumes: `NetworkSnapshot` caps and records (Task 1); the `VEC`/`CLIP` codecs as written in `CablePendingPayload` (copy them or make them package-visible there and reuse).
- Produces:
  ```java
  public record NetworkViewPayload(Optional<View> view) implements CustomPacketPayload {
      public static final Type<NetworkViewPayload> TYPE;          // RaveCraft.id("network_view")
      public static final StreamCodec<ByteBuf, NetworkViewPayload> CODEC;
      public static final NetworkViewPayload CLEAR;                // Optional.empty()
      public record View(List<Entry> devices, List<NetworkSnapshot.Wire> wires, NetworkSnapshot.Summary summary) {}
      public record Entry(BlockPos pos, String nameKey, int rank, boolean player) {}   // not "Device": that name is the core record
  }
  ```
  Lists: `ByteBufCodecs.list(NetworkSnapshot.MAX_DEVICES)` for devices, `list(NetworkSnapshot.MAX_WIRES)` for wires, `list(Segment.MAX_CLIPS)` for a wire's clips; `Optional<Vec>` with `ByteBufCodecs.optional`.

- [ ] **Step 1: Write the failing tests**
  - `clearRoundTrips`: `CLEAR` encodes and decodes equal, no byte left.
  - `viewRoundTrips`: a view with a player (`block.ravecraft.media_player`, rank 0, player true), a speaker (`block.ravecraft.molded_top`, rank 1), one wire with `to` present and 2 clips, one loose wire, summary `(true, 1, 1, 12, false)`: equal after a round trip.
  - `tooManyDevicesFailEncoding`: a view with 65 devices: `assertThrows(EncoderException.class, …)` (the cap is enforced by `NetworkSnapshot`, this test pins the codec limit to the same number).
- [ ] **Step 2: Run them to see them fail** — `./gradlew test --tests "*NetworkViewPayloadTest"`; Expected: compilation failure.
- [ ] **Step 3: Implement the payload and register it** with `PayloadTypeRegistry.clientboundPlay().register(NetworkViewPayload.TYPE, NetworkViewPayload.CODEC)`.
- [ ] **Step 4: Run them to see them pass** — Expected: 3 passed.
- [ ] **Step 5: Commit** — `git commit -m "Add the network view payload"`

### Task 3: The tester item

**Files:**
- Create: `src/main/java/com/ravecraft/mod/item/NetworkTesterItem.java`, `tools/textures/network_tester.py`
- Modify: `ModItems.java`, `ModCreativeTabs.java` (accept right after `ModItems.AUDIO_CABLE`), `tools/textures/gen_textures.py` (`ITEMS.update(network_tester.ITEMS)`), `RaveCraftModelProvider` (`generateFlatItem`), `RaveCraftRecipeProvider`, `RaveCraftItemTagProvider`, both lang files, `ConventionTagsTest.java`

**Interfaces:**
- Produces: `ModItems.NETWORK_TESTER` (`register("network_tester", properties -> new NetworkTesterItem(properties.stacksTo(1)))`); `NetworkTesterItem.use(Level, Player, InteractionHand)` returns `InteractionResult.SUCCESS` and, on the server, calls `NetworkSelections.clear(ServerPlayer)` (Task 4 — until then, leave the call out and add it in Task 4).

- [ ] **Step 1: Texture.** `network_tester.py` holds the A1 palette and grid exactly as chosen (scratchpad `tester_a.py`, function `a1`: `BASE` grid plus the four extra pixels `(11,1,'e')`, `(12,1,'l')`, `(12,0,'o')`, `(13,0,'n')`; the light grain of `draw` with seed 1 baked into fixed letters, so the file is a palette + 16 rows like `cable_parts.py`), exported as `ITEMS = {"network_tester": network_tester}`. Run `python tools/textures/gen_textures.py`, open `art/textures/preview.png` and compare with the chosen proposal pixel by pixel.
- [ ] **Step 2: Failing test.** Add `Map.entry("ravecraft:network_tester", "c:tools")` to `TAGGED` in `ConventionTagsTest`. Run `./gradlew test --tests "*ConventionTagsTest"`; Expected: FAIL (tag missing).
- [ ] **Step 3: Item, registry, tab, datagen.**
  - Recipe: `shapelessCraft(ModItems.NETWORK_TESTER, 1, key(ModItems.PLASTIC_CASING), key(ModItems.DISPLAY_SCREEN), key(ModItems.SIMPLE_CIRCUIT), key(ModItems.COPPER_WIRE))`.
  - Tag: `ConventionalItemTags.TOOLS` gets `ModItems.NETWORK_TESTER`.
  - Tooltip: one grey line from `item.ravecraft.network_tester.tooltip`, the way other items of the mod add theirs.
  - Lang keys and texts (French / English):
    | Key | fr_fr | en_us |
    |---|---|---|
    | `item.ravecraft.network_tester` | Testeur de réseau | Network Tester |
    | `item.ravecraft.network_tester.tooltip` | Clic droit sur un appareil, une attache ou un bout libre pour voir son système | Right-click a device, a clip or a loose end to see its system |
    | `message.ravecraft.network.nothing` | Rien n'est branché ici | Nothing is plugged in here |
    | `hud.ravecraft.network.player` | Lecteur | Media player |
    | `hud.ravecraft.network.no_player` | Pas de lecteur | No media player |
    | `hud.ravecraft.network.speakers.one` / `.many` | %s enceinte / %s enceintes | %s speaker / %s speakers |
    | `hud.ravecraft.network.loose.one` / `.many` | %s bout libre / %s bouts libres | %s loose end / %s loose ends |
    | `hud.ravecraft.network.length` | %s blocs de câble | %s blocks of cable |
    | `hud.ravecraft.network.partial` | (partiel) | (partial) |
- [ ] **Step 4: Run** `./gradlew build </dev/null > "$S/t3.log" 2>&1; tail -40 "$S/t3.log"`. Expected: `BUILD SUCCESSFUL` (datagen rerun, `ConventionTagsTest` green).
- [ ] **Step 5: Commit** — `git commit -m "Add the network tester item"`

### Task 4: Server selection and gestures

**Files:**
- Create: `world/cable/NetworkSelections.java`, `world/cable/NetworkTesterGesture.java`, `world/cable/NetworkNames.java`, `src/gametest/java/com/ravecraft/mod/gametest/NetworkTesterGameTest.java`
- Modify: `world/cable/CableChanges.java`, `world/cable/LooseCableGesture.java` (`looseEndNear` from `private` to package-private), `RaveCraft.java` (`NetworkSelections.init(); NetworkTesterGesture.init();` next to `HandClipGesture.init()`), `item/NetworkTesterItem.java` (air click), gametest `fabric.mod.json`

**Interfaces:**
- Consumes: `NetworkSnapshot.of`, `members()` (Task 1); `NetworkViewPayload`, `CLEAR` (Task 2); `ModItems.NETWORK_TESTER` (Task 3); `CableNetwork.get(level)`, `clipAt(BlockPos, Direction, Vec3)`, `graph()`; `CableDevice.pos(BlockPos)`/`blockPos(DevicePos)`; `LooseCableGesture.looseEndNear(ServerPlayer, CableNetwork, Vec3)`.
- Produces:
  ```java
  // CableChanges
  static void onTouched(BiConsumer<ServerLevel, Collection<DevicePos>> listener); // called in flush() with the touched and resent devices, once per tick when non-empty
  // NetworkSelections
  public static void init();                                   // END_SERVER_TICK, DISCONNECT, AFTER_RESPAWN, AFTER_PLAYER_CHANGE_WORLD, CableChanges.onTouched
  public static boolean select(ServerPlayer player, DevicePos anchor); // false (and nothing kept) when NetworkSnapshot.of is empty
  public static void clear(ServerPlayer player);                // sends CLEAR when something was selected
  public static Optional<DevicePos> anchor(ServerPlayer player);
  public static Optional<NetworkSnapshot> lastSent(ServerPlayer player);
  public static final int RESEND_TICKS = 10;
  // NetworkNames
  public static String key(Level level, DevicePos pos, Device device); // the loaded block's description id, else from the kind: media_player, portable_speaker, party_speaker, rubber_top, rubber_sub, molded_top, molded_sub
  // NetworkTesterGesture
  public static void init();                                   // UseBlockCallback, main hand holding the tester
  ```
- Gesture order on a block click (server): device at the clicked block known to the graph → that device; else `clipAt` → `hit.owner().pos()`; else `looseEndNear` → `hit.owner().pos()`; else clear. When `select` returns false: clear and `player.displayClientMessage(Component.translatable("message.ravecraft.network.nothing"), true)`. Always `SUCCESS_SERVER` on the server and `SUCCESS` on the client when the tester is in the main hand (so the block is not used and nothing else runs).
- Selection state: per player UUID — dimension, anchor, members of the last snapshot, last snapshot, last send tick, dirty flag. Tick (only over the players holding a selection): drop it when the player is gone, dead, in another dimension or without the tester in the main hand (send `CLEAR` if still online). When dirty and `RESEND_TICKS` have passed: anchor gone from the graph → first other last member still in the graph, none → clear; rebuild; empty → clear; else send. `onTouched` marks dirty the selections of that level whose members contain a touched device.

- [ ] **Step 1: Failing GameTests** in `NetworkTesterGameTest` (declare the class in the gametest `fabric.mod.json`), reusing the helpers of `HandClipGameTest`/`LooseCableGameTest` (`CableGestureGameTest.devices`, `LooseCableGameTest.threeClips`, `Clicks.clickAt`, `CableNetworkGameTest.network`):
  - `clickingADeviceSelectsItsSystem`: laid cable player→top; click the top with the tester: `anchor` = top, `lastSent` members {player, top}.
  - `clickingAClipSelectsTheCableSystem`: click the second clip: `anchor` = the cable's owner device.
  - `clickingNearALooseEndSelectsItsDevice`: loose cable with 2 clips; click the floor under its tail: `anchor` = top.
  - `aLoneDeviceSelectsNothing`: devices without cable; click the top: `anchor` empty.
  - `clickingTheAirClears`: after a selection, `NetworkTesterItem.use` path via `player.gameMode.useItem(player, level, stack, MAIN_HAND)`: `anchor` empty.
  - `cuttingTheCableShrinksTheView`: select by the player, then `network.unplug(top, 0)`; after `RESEND_TICKS + 1` ticks `lastSent` is empty (no cable left, cleared) — and with a 3-device chain, members lose the cut-off device.
  - `breakingTheAnchorMovesIt`: chain player→A→B, select A, break A's block; after the resend, `anchor` is another member, or empty when nothing is left linked.
  - `puttingTheTesterAwayClears`: select, set the main hand empty; next tick `anchor` empty.
  - `dyingClears`: select, `player.kill(level)`; next tick `anchor` empty.
  - `unloadedDevicesAreNamedFromTheirKind`: `NetworkNames.key(level, pos, device)` on an air block with a `MOLDED_SUB` device returns `block.ravecraft.molded_sub`; with a player device, `block.ravecraft.media_player`.
  - `theTesterChangesNoCable`: units in the world and in hand (`LooseCableGameTest.world` + `carried`) equal before and after a series of tester clicks on clips and loose ends.
- [ ] **Step 2: Run** `./gradlew runGameTest </dev/null > "$S/t4.log" 2>&1; grep -E "NetworkTester|passed|failed" "$S/t4.log" | tail -20`; Expected: compilation failure.
- [ ] **Step 3: Implement** `CableChanges.onTouched`, `NetworkNames`, `NetworkSelections`, `NetworkTesterGesture`, the air click in `NetworkTesterItem`, the `init()` calls.
- [ ] **Step 4: Run the GameTests**; Expected: all `NetworkTesterGameTest` tests pass, no other GameTest fails.
- [ ] **Step 5: Commit** — `git commit -m "Select a cable system with the network tester"`

### Task 5: Client view

**Files:**
- Create: `src/client/java/com/ravecraft/mod/client/render/ClientNetworkView.java`, `NetworkViewRenderer.java`
- Modify: `src/client/java/com/ravecraft/mod/client/RaveCraftClient.java`

**Interfaces:**
- Consumes: `NetworkViewPayload` (Task 2), `ModItems.NETWORK_TESTER` (Task 3), `ClippedCurve.points(Vec, List<Clip>, Vec, CableCurve.Ground)`, `LooseTail.of(Vec, Vec, CableCurve.Ground)`, `CableGround.of(BlockGetter)`.
- Produces: `ClientNetworkView.register()`, `ClientNetworkView.current(): Optional<NetworkViewPayload.View>`; `NetworkViewRenderer.register()`.

- [ ] **Step 1: `ClientNetworkView`** — `ClientPlayNetworking.registerGlobalReceiver(NetworkViewPayload.TYPE, …)` keeps the view; `ClientTickEvents.END_CLIENT_TICK` drops it when the local player's main hand is not the tester; `ClientPlayConnectionEvents.DISCONNECT` drops it.
- [ ] **Step 2: `NetworkViewRenderer`** — `LevelExtractionEvents.END_EXTRACTION` (never throws: catch and log once a minute like `SoundViewRenderer`) and `HudElementRegistry.addLast(RaveCraft.id("network_view"), …)`:
  - devices within 64 blocks: `Gizmos.cuboid(pos, 0.02f, GizmoStyle.stroke(CYAN)).setAlwaysOnTop()`; label `"Lecteur"`-style text (`I18n.get(nameKey)`, prefixed `rank + " · "` when `rank > 0`) 1.3 blocks above the block centre, `setAlwaysOnTop()`;
  - wires: points from `ClippedCurve.points(from, clips, to, ground)` for a full cable; for a loose one, `ClippedCurve.points(from, clips without the last, last clip's spot, ground)` plus `LooseTail.of(previous, last spot, ground).points()`; ground = `CableGround.of(level)` where the chunk is loaded, NaN elsewhere; `Gizmos.line(a, b, CYAN, 2.5f).setAlwaysOnTop()` per step; the loose wire's last span and tail in RED, every other step skipped (dashes);
  - clips: `Gizmos.cuboid` of a 0.1-block box at each spot, COPPER;
  - at most 4 096 lines per frame;
  - HUD: one line centred 72 px above the bottom of the screen on `0x90000000`, built from the summary: player/no player · speakers · loose (omitted when 0) · length · partial (when set), with the `.one`/`.many` keys.
- [ ] **Step 3: Register** both from `RaveCraftClient.onInitializeClient`.
- [ ] **Step 4: Build** `./gradlew build </dev/null > "$S/t5.log" 2>&1` and `./gradlew codeQuality </dev/null > "$S/q5.log" 2>&1`; Expected: both `BUILD SUCCESSFUL`.
- [ ] **Step 5: Commit** — `git commit -m "Draw the selected cable system through blocks"`

### Task 6: In-game check and docs

- [ ] **Step 1:** Ask the user to run the client and check, in this order: the tester in the creative tab and its recipe in the recipe book; a click on the media player of a 3-speaker system with a cable behind a wall (outlines, cyan cables, copper clips through the wall); the labels "Lecteur", "1 · …", "2 · …"; the HUD summary; a loose end in red dashes; a click in the air (cleared); switching slot (cleared); cutting a cable while selected (view follows).
- [ ] **Step 2:** Once the user confirms, update the `docs/SPEC.md` item (« Vérifié en jeu le … ») and commit `Mark the network tester as checked in game`.
