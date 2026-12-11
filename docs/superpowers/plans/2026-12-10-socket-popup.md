# Sockets popup Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** A "Sockets" button in the amplifier and media player screens opens a popup showing each socket of the block, what is plugged into it, its channel, and warnings, with details in hover tooltips.

**Architecture:** `core.sockets` computes a `SocketReport` from the cable graph and the player's `Flow` (pure Java, JUnit). `world.cable.CableSockets` adapts it to a `ServerLevel`. `network.SocketsNetwork` answers a rate-limited `SocketsRequestPayload` with a `SocketsPayload`. The client draws `SocketsPopup` over the screen, like `FoldersPopup`, and re-asks every 20 ticks.

**Tech Stack:** Java 25, Fabric 26.3 (Mojang names), JUnit 5, Fabric GameTest, Pillow for sprites.

**Spec:** [docs/superpowers/specs/2026-12-10-socket-popup-design.md](../specs/2026-12-10-socket-popup-design.md)

## Global Constraints

- Branch `feat/socket-popup` cut from `feat/amplifier`.
- `core` imports neither Minecraft nor the rest of the mod; no package cycle (`core.sockets` → `core.cable`, `core.amp`, `core.speaker` only).
- No `Optional` field or parameter; `record` for values; `List.copyOf` at boundaries; no mutable `static` state.
- `world`, `block`, `blockentity`, `item` never import `network`.
- List codecs cap before sending: at most 4 lines, 8 warnings per line.
- Server answers only within interaction reach + 1.0 block, loaded chunk, block is an amp or a media player; budget 2 requests per second per player.
- Client re-requests every 20 ticks while the popup is open.
- Socket indices: amp 0 = input A, 1 = input B, 2 = output A, 3 = output B; player 0 = output L, 1 = output R.
- Translations in `en_us.json` **and** `fr_fr.json`; Javadoc on every class and public method; `./gradlew build` and `./gradlew codeQuality` green at the end of every task.
- Textures from `gen_textures.py` only, checked in `art/textures/preview.png`; no black outline.

## Review Focus

- A cable loop (speaker chain that comes back to the same block): the chain walk must stop, `count` stays finite. Test in Task 2.
- A block with no player in its system: empty `Flow`, no LED lit, no mute-based warning, no crash. Test in Task 2.
- Two cables to the same peer block (amp output A and B to one speaker's two sockets): the second is `FED_TWICE`, each socket reports it. Test in Task 2.
- The block is broken while the popup is open: the server answers nothing, the popup keeps the last report and the screen closes normally. Covered by Task 3's `CableSockets.report` returning empty for a non-device.
- Player and peer on the same column (dx = dz = 0): `Compass.VERTICAL`, no direction text. Test in Task 1.

---

### Task 1: Flow remembers the player output of each amp input, and `Compass`

**Files:**
- Modify: `src/main/java/com/ravecraft/mod/core/cable/Flow.java`, `SignalFlow.java`, `NetworkSnapshot.java:37`
- Create: `src/main/java/com/ravecraft/mod/core/sockets/Compass.java`
- Test: `src/test/java/com/ravecraft/mod/core/cable/SignalFlowTest.java`, `src/test/java/com/ravecraft/mod/core/sockets/CompassTest.java`

**Interfaces:**
- Produces: `Flow(List<Fed> fed, Map<DevicePos, Mute> muted, Map<SocketRef, Integer> ampInputs)`; `OptionalInt Flow.playerOutput(SocketRef input)`; `Flow.ampsWithSignal(int)` unchanged.
- Produces: `enum Compass { NORTH, NORTH_EAST, EAST, SOUTH_EAST, SOUTH, SOUTH_WEST, WEST, NORTH_WEST, VERTICAL; static Compass of(int dx, int dz); String id(); }` — `id()` is the lowercase name, used in translation keys.

- [ ] **Step 1: Write the failing tests**

`SignalFlowTest.ampInputKeepsThePlayerOutputThatFeedsIt`: player output 0 → amp input 0, player output 1 → amp input 1; assert `flow.playerOutput(new SocketRef(amp, 0))` is `OptionalInt.of(0)`, input 1 → `OptionalInt.of(1)`, an unfed input → `OptionalInt.empty()`.

`CompassTest`: `of(0, -5) == NORTH`, `of(5, 0) == EAST`, `of(0, 5) == SOUTH`, `of(-5, 0) == WEST`, `of(3, -3) == NORTH_EAST`, `of(-3, 3) == SOUTH_WEST`, `of(5, -1) == EAST` (22.5° sector edge), `of(0, 0) == VERTICAL`.

- [ ] **Step 2: Run** `./gradlew test --tests '*SignalFlowTest' --tests '*CompassTest'` — Expected: compile FAIL (`playerOutput`, `Compass` missing).

- [ ] **Step 3: Implement.** `SignalFlow.ampInputs` becomes a `Map<SocketRef, Integer>`, filled with `putIfAbsent(arrival.socket(), signal.output())`. `Flow` copies it with `Map.copyOf`; `ampsWithSignal` filters its keys. `NetworkSnapshot.NO_FLOW` uses `Map.of()`. `Compass.of` rounds `atan2(dx, -dz)` to the nearest 45° sector.

- [ ] **Step 4: Run** `./gradlew test` — Expected: PASS, every existing `Flow` user still compiles.

- [ ] **Step 5: Commit** `git commit -m "Remember which player output feeds each amp input"`

### Task 2: `SocketReports` in `core.sockets`

**Files:**
- Create in `src/main/java/com/ravecraft/mod/core/sockets/`: `PeerKind.java`, `Channel.java`, `SocketWarning.java`, `Peer.java`, `SocketLine.java`, `Setting.java`, `SocketReport.java`, `SocketReports.java`
- Test: `src/test/java/com/ravecraft/mod/core/sockets/SocketReportsTest.java`

**Interfaces:**
- Consumes: Task 1 `Flow.playerOutput`, `Compass.of`; `CableGraph.at/device/systems`, `Segment.color()/units()/other()`, `OutputChannel.of(ChannelLayout, int, SpeakerKind)`, `AmpSettings.GAIN_OFF`.
- Produces:
  - `enum PeerKind { PLAYER, AMP, TOP, SUB, PARTY, PORTABLE, HOME; static PeerKind of(Device device); String id(); }` — TOP for `RUBBER_TOP`/`MOLDED_TOP`, SUB for `RUBBER_SUB`/`MOLDED_SUB`/`HOME_SUB`, HOME for `BOOKSHELF`/`TOWER`.
  - `enum Channel { NONE, LEFT, RIGHT, MONO }`
  - `enum SocketWarning { IGNORED_INPUT, CUT_OUTPUT, AMP_OFF, CHANNEL_OFF, ACTIVE_ON_AMP, PASSIVE_ON_PLAYER, FED_TWICE, SIDE_MISSING; String id(); }` — declaration order is display order; `id()` is the lowercase name.
  - `sealed interface Peer permits Peer.Free, Peer.Linked`; `record Free()`; `record Linked(PeerKind kind, int count, int color, int lengthBlocks, Compass direction)`.
  - `record SocketLine(int socket, boolean lit, Peer peer, Channel channel, List<SocketWarning> warnings)`, `MAX_WARNINGS = 8`.
  - `enum Setting { STEREO, MONO, PARALLEL, BRIDGED; String id(); }`
  - `record SocketReport(Setting setting, List<SocketLine> lines)`, `MAX_LINES = 4`.
  - `final class SocketReports { static Optional<SocketReport> of(CableGraph graph, Flow flow, DevicePos pos, boolean stereo); }` — empty when `pos` is not an amp or a player.

- [ ] **Step 1: Write the failing tests** in `SocketReportsTest`, each building a small `CableGraph` like `SignalFlowTest` does and passing `graph.systems().flow(player)`:
  - `freeSocketHasNoPeer`: lone amp → 4 lines, all `Peer.Free`, `lit == false`, no warnings, setting `STEREO`.
  - `ampInputShowsThePlayerAndItsSide`: player out 0 → amp in 0, stereo → line 0 `lit`, peer `PLAYER`, channel `LEFT`; `lengthBlocks == segment.units()`.
  - `parallelOutputsCarryInputA`: mode `PARALLEL`, player out 0 → amp in 0, tops on both outputs → lines 2 and 3 channel `LEFT`, both lit.
  - `ignoredInputWarns` (PARALLEL and BRIDGED, cable on input B) → `IGNORED_INPUT` on line 1.
  - `bridgedOutputBIsCut` → `CUT_OUTPUT` on line 3.
  - `ampOffWarnsOnCabledOutputs` → `AMP_OFF` on lines 2 and 3 when both have a cable, not on a free one.
  - `channelOffWarns`: `gainB == AmpSettings.GAIN_OFF` → `CHANNEL_OFF` on line 3.
  - `activeSpeakerOnAmpWarns`: party speaker on output A → `ACTIVE_ON_AMP`, peer `PARTY`.
  - `passiveSpeakerOnPlayerWarns`: top on player out 0 → `PASSIVE_ON_PLAYER` on line 0.
  - `fedTwiceWarns`: amp outputs A and B to one top's two sockets → `FED_TWICE` on lines 2 and 3.
  - `stereoSideMissingWarns`: stereo player, only out 0 cabled → `SIDE_MISSING` on line 1, none on line 0; mono → none.
  - `chainCountsSpeakers`: output A → top → top → top → `count == 3`, kind `TOP`.
  - `chainLoopStops`: two tops cabled to each other in a ring back to the amp output B → finite count, no exception.
  - `subPlaysMono`: stereo, sub on output A → channel `MONO`.
  - `noPlayerLightsNothing`: amp with tops, no player → no line lit, no mute warning.
  - `notADeviceIsEmpty`: speaker pos → `Optional.empty()`.
  - `warningsFollowDeclarationOrder`: a line with several warnings lists them in enum order.

- [ ] **Step 2: Run** `./gradlew test --tests '*SocketReportsTest'` — Expected: compile FAIL.

- [ ] **Step 3: Implement.** Rules (spec §4–5):
  - *Chain* of an output socket: follow its segment; while the device reached is a speaker not yet visited and not the block itself, count it and leave by its other socket. Peer kind = first device reached.
  - *Lit*: amp input ∈ `flow.playerOutput` keys; amp output: amp on, `GainScale.fed(mode, channel, inputA lit, inputB lit)` and gain ≠ `GAIN_OFF`; player output: some `Fed` with `output() == socket` or some amp input with `playerOutput == socket`.
  - *Channel* (only when lit, else `NONE`): player output `p` of the line — for a player line it is the socket, for an amp input it is `playerOutput`, for an amp output it is that of the input its mode routes to it (STEREO: same index, PARALLEL: input A, BRIDGED: input A for output A). If the first peer is a speaker, map `OutputChannel.of(layout, p, kind)` (BOTH → `MONO`); otherwise `MONO` when mono, else `p == 0 ? LEFT : RIGHT`.
  - *Setting*: amp → its mode; player → `stereo ? STEREO : MONO`.
  - Keep each method under the complexity limits: one private method per warning rule, collected in an `EnumSet` and turned into a list.

- [ ] **Step 4: Run** `./gradlew test` — Expected: PASS.

- [ ] **Step 5: Commit** `git commit -m "Compute what each socket of an amp or player carries"`

### Task 3: Payloads and server handler

**Files:**
- Create: `src/main/java/com/ravecraft/mod/network/payload/SocketsRequestPayload.java`, `SocketsPayload.java`, `src/main/java/com/ravecraft/mod/network/SocketsNetwork.java`, `src/main/java/com/ravecraft/mod/world/cable/CableSockets.java`
- Modify: `network/ModPayloads.java` (register C2S and S2C), `network/PacketLimits.java` (`Budget.SOCKETS(SocketsNetwork.REQUESTS_PER_SECOND, SocketsNetwork.REQUESTS_PER_SECOND)`), `RaveCraft.java` (`SocketsNetwork.init()` after `AmplifierNetwork.init()`)
- Test: `src/test/java/com/ravecraft/mod/network/SocketsPayloadTest.java` (or wherever existing payload codec tests live), `src/gametest/java/com/ravecraft/mod/gametest/SocketsGameTest.java` + entry in `src/gametest/resources/fabric.mod.json`

**Interfaces:**
- Consumes: Task 2 `SocketReports.of`, `SocketReport`, `SocketLine`, `Peer`.
- Produces:
  - `record SocketsRequestPayload(BlockPos pos)`, id `ravecraft:sockets_request`.
  - `record SocketsPayload(BlockPos pos, SocketReport report)`, id `ravecraft:sockets`; codec lists `list(SocketReport.MAX_LINES)` and `list(SocketLine.MAX_WARNINGS)`; `Peer` encoded as a bool (linked) then the `Linked` fields.
  - `CableSockets.report(ServerLevel level, BlockPos pos): Optional<SocketReport>` — reads `CableNetwork.get(level).graph()`, the flow of `graph.systems().playerOf(pos)` (empty `Flow` when none), stereo from that player's `MediaPlayerBlock.STEREO` block state.
  - `SocketsNetwork.REQUESTS_PER_SECOND = 2`; `SocketsNetwork.init()`.

- [ ] **Step 1: Write the failing tests.** JUnit `SocketsPayloadTest.roundTrips`: a report with one `Linked` and one `Free` line, two warnings → encode/decode equals. GameTest `SocketsGameTest.ampInputShowsThePlayer`: place a media player and an amp, connect player 0 → amp 0 through `CableNetwork.connect` (as `AmpSignalGameTest` does) → `CableSockets.report(level, ampPos)` has line 0 with peer `PLAYER`; `report` on a stone block is empty.
- [ ] **Step 2: Run** `./gradlew test --tests '*SocketsPayloadTest'` — Expected: compile FAIL.
- [ ] **Step 3: Implement** the payloads, `CableSockets`, and `SocketsNetwork` (receiver: `SpeakerNetwork`-style budget check, then the same reach/loaded checks as `AmplifierNetwork.receive`, then `CableSockets.report(...).ifPresent(report -> Net.send(player, new SocketsPayload(pos, report)))`).
- [ ] **Step 4: Run** `./gradlew build` — Expected: PASS including `SocketsGameTest`.
- [ ] **Step 5: Commit** `git commit -m "Send the socket report of a block to the player who asks"`

### Task 4: Sprites and translations

**Files:**
- Modify: `tools/textures/gen_textures.py` (`GUI` dict), `src/main/resources/assets/ravecraft/lang/en_us.json`, `fr_fr.json`

**Interfaces:**
- Produces sprites (9×9 unless said): `speaker/peer_player`, `peer_amp`, `peer_top`, `peer_sub`, `peer_party`, `peer_portable`, `peer_home`, `speaker/warning` (orange triangle), `speaker/sockets` (button icon, size of the other `IconButton` icons).
- Produces keys `screen.ravecraft.sockets.*`: `title` (« Prises : %s » / "Sockets: %s"), `button`, `free`, `chain` (« %s enceintes à la suite » / "%s speakers in a row"), `toward` (« vers le %s » / "toward %s"), `socket.amp.0..3` (Entrée A, Entrée B, Sortie A, Sortie B / Input A…), `socket.player.0..1` (Sortie G, Sortie D / Output L, Output R), `peer.<PeerKind.id>`, `channel.left|right|mono` (G, D, M / L, R, M), `setting.<Setting.id>`, `compass.<Compass.id>` (except `vertical`), `warning.<SocketWarning.id>` with the texts of spec §4.

- [ ] **Step 1:** Write the sprite functions from the mockup glyphs (`amp_ui8.py` `GLYPHS`), light grey ink with a darker lower-right edge, no black outline. Run `python tools/textures/gen_textures.py` and look at `art/textures/preview.png`.
- [ ] **Step 2:** Add the keys to both lang files; `./gradlew build` — Expected: PASS (lang tests if any).
- [ ] **Step 3: Commit** `git commit -m "Add the sockets popup sprites and texts"`

### Task 5: `SocketsPopup` and the buttons

**Files:**
- Create: `src/client/java/com/ravecraft/mod/client/screen/SocketsPopup.java`, `src/client/java/com/ravecraft/mod/client/screen/SocketsHost.java`
- Modify: `client/screen/AmplifierScreen.java`, `client/screen/SpeakerScreen.java`, `client/screen/widget/ControlRow.java`, `client/screen/widget/SpeakerSprites.java`, `client/RaveCraftClient.java` (receiver), `client/LocalClientSide.java`, `world/ClientSide.java` (`SpeakerScreens.openPlaced(long speakerId, Component title, BlockPos pos)`), `block/SpeakerPlacement.java` (call `openPlaced` when the block is a `MediaPlayerBlock`)

**Interfaces:**
- Consumes: Task 3 payloads, Task 4 sprites and keys.
- Produces: `interface SocketsHost { void sockets(BlockPos pos, SocketReport report); }` implemented by `AmplifierScreen` and `SpeakerScreen`, forwarding to their open popup; `SocketsPopup(BlockPos pos, Component blockName, boolean amp)` with `layout(int, int)`, `tick()` (sends `SocketsRequestPayload` on open and every 20 ticks), `show(SocketReport)`, `extractRenderState(...)`, `close()`.

- [ ] **Step 1:** Popup drawing as spec §3: window 240×150 (`WINDOW` nine-slice), dimmed background `0xA0000000`, title + copper setting badge, recessed band (`AmpPanel.recessed`), flat plate (70,70,76) with 9×9 jacks and the copper underline under amp outputs, one label per socket (LED, coloured name, icon row: peer sprite or grey dash, `xN`, channel chip, warning sprite), cable-coloured elbow wire from jack to label, vanilla `OK` button, Escape closes. Tooltip on hover of a jack or label: lines of spec §3, warnings in `SpeakerSprites.WARNING`.
- [ ] **Step 2:** Buttons: `AmplifierScreen` `IconButton` at (`POWER_X - 17`, `POWER_Y`); `ControlRow` gets a sockets button left of `layout`, only when `SpeakerScreen` was opened with a block pos. Clicks underneath the popup are blocked, as with `FoldersPopup`.
- [ ] **Step 3:** `RaveCraftClient`: `registerGlobalReceiver(SocketsPayload.TYPE, ...)` → `if (screen instanceof SocketsHost host) host.sockets(...)`.
- [ ] **Step 4: Run** `./gradlew build` and `./gradlew codeQuality` — Expected: both green.
- [ ] **Step 5:** `runClient` check (by the user): open an amp in parallel with a cable on input B, hover → warning tooltip; open a placed player in stereo with one output → `SIDE_MISSING`.
- [ ] **Step 6: Commit** `git commit -m "Show the sockets of an amp or player in a popup"`

### Task 6: SPEC.md

- [ ] Add the sockets popup to the amplifier sub-project in `docs/SPEC.md`; `git commit -m "Note the sockets popup in the spec"`.
