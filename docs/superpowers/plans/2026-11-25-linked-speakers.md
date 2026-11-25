# Linked Speakers Implementation Plan (PR 2a)

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** A media player plays one track in sync on several tops and subs, linked by hanging cables.

**Architecture:** Cables live in a pure-Java `CableGraph`, saved per level by `CableNetwork` and flushed at the end of a tick when something changed. The server keeps sending one audio stream per session and tells clients the list of its outputs. On the client, `RenderSession` pulls each 100 ms block once and every `RenderOutput` plays it from the same OpenAL clock.

**Tech Stack:** Java 25, JUnit 5, Minecraft 26.3 (Mojang names), Fabric API, OpenAL Soft, Pillow, Blockbench MCP.

**Spec:** [2026-11-25-linked-speakers-design.md](../specs/2026-11-25-linked-speakers-design.md) — this plan covers §§ 3 to 7, 12 and the matching tests of § 13. §§ 8 to 11 are later PRs.

## Global Constraints

- Every command runs from the worktree, with `export JAVA_HOME="/c/Program Files/Eclipse Adoptium/jdk-25.0.5.8-hotspot"` and `</dev/null`.
- No `net.minecraft.client` import in `src/main`; `core` has no Minecraft import. Every id through `RaveCraft.id(path)`, every block and item id set before construction.
- Code rules: cognitive ≤ 15, cyclomatic ≤ 10, at most one nested `for`, no nested `try`, named constants, Javadoc on classes, public and protected methods (`@param`/`@return`) and methods over 10 lines.
- No scan of blocks or chunks per tick. Payload lists are capped before sending.
- English code, comments and commits (imperative). No Claude attribution. No push. Never add `art/proposals/` or `.superpowers/` to git.
- Textures: no black outline, 6 to 8 close tones per material, light from the top left, grain; nothing copied from Mojang. The shapes chosen by the user are ported as they are.
- Every item, message and tooltip has a line in `en_us.json` and `fr_fr.json`. In-game French names: « Plaque de plastique », « Bobine mobile », « Aimant en néodyme », « Graveur », « Moule à … ».
- Recipes ask for convention tags, through their Fabric constant, as soon as one exists.
- Values: `maxCableLength` 12 (1–64), `maxLinkedSpeakers` 64 (1–256), 256 outputs per payload, ring of 8 blocks, slack 8 %, at most 24 pieces, floor 1.5 blocks under both sockets, cable drawn up to 64 blocks, tube 1 px, fade-in 20 ms, 3 join attempts.
- Each task ends green on `./gradlew build codeQuality </dev/null`.

## Review Focus

- Two players start a cable from the same last free socket: the second one is refused and loses no item (Task 7, `secondPlayerLosesTheSocketNotTheCable`).
- One end of a cable disappears while the other end's chunk is unloaded: the cable drops once, and the far device accepts a cable when it comes back (Task 1, `removingOneEndFreesTheOther`; Task 6, `missingBlockLeavesOnChunkLoad`).
- `maxCableLength` lowered under existing cables: they stay, and a move that shortens them is accepted (Task 1, `aShorterMoveIsAcceptedOverTheLimit`).
- A player broken while playing: its queue stays in the item, paused, and the item never plays, dropped or carried (Task 5, `brokenPlayerStaysPaused`).
- A top raised by its tripod mid-track keeps its OpenAL source: no gap (Task 10, `aRaisedTopKeepsItsKey`).

## File Structure

| File | Role |
|---|---|
| `core/cable/DevicePos`, `Facing4`, `Device`, `SocketRef`, `Segment`, `CableEnd`, `CableLimits`, `ConnectResult` | Data of the cable graph |
| `core/cable/SocketSpots` | Exact position of each model's two sockets, and which one a click aims at |
| `core/cable/CableGraph` | Connect, unplug, move, remove, ordered speakers of each output |
| `core/cable/CableCurve` | Points of a hanging cable |
| `core/acoustics/CutFilter` | 24 dB/octave Linkwitz-Riley filter |
| `core/speaker/StackRules`, `core/speaker/Tripod` | What stands on what; height rules |
| `core/audio/stream/BlockRing`, `SessionSync`, `OutputKey`, `OutputMatcher` | Synchronised playback, without OpenAL |
| `block/LinkedSpeakerBlock`, `MediaPlayerBlock`, `TripodBlock`, `TrussBlock`; `blockentity/LinkedSpeakerBlockEntity`, `CableDevice`, `CableView`, `FabricTinted` | Blocks |
| `item/LinkedSpeakerItem`, `MediaPlayerItem`, `AudioCableItem`; `recipe/CableDyeRecipe` | Items |
| `world/cable/CableCodecs`, `CableNetwork`, `CableDrops`, `CableGesture`, `PendingCables`, `TripodLift` | Cables on the server |
| `world/audio/SpeakerOutput`, `StreamOutputNotices`; `network/payload/StreamOutputsPayload`, `CablePendingPayload` | Session outputs |
| `client/audio/render/RenderSession`, `RenderOutput`, `ClientStreamOutputs` (replace `RenderStream`) | Synchronised rendering |
| `client/render/CableRenderer`, `CableMesh`, `PendingCableRenderer`, `ClientPendingCables` | Cables on screen |
| `tools/textures/linked_speakers.py`, `machine_parts.py`; `art/models/*.bbmodel` | Assets |

Paths below are relative to `src/main/java/com/ravecraft/mod/`, `src/client/java/com/ravecraft/mod/` (`client/…`, `datagen/…`), `src/test/java/com/ravecraft/mod/` and `src/gametest/java/com/ravecraft/mod/gametest/`. Each new GameTest class is declared in `src/gametest/resources/fabric.mod.json`.

---

### Task 1: Cable graph and curve

**Files:**
- Create: the `core/cable/` files above
- Test: `core/cable/CableGraphTest.java`, `SocketSpotsTest.java`, `CableCurveTest.java`

**Interfaces:**
- Consumes: `core.acoustics.Vec(x, y, z)`, `SpeakerKind` (its four new values are added here, at the end: `RUBBER_TOP("rubber_top")`, `RUBBER_SUB("rubber_sub")`, `MOLDED_TOP("molded_top")`, `MOLDED_SUB("molded_sub")`; the `switch`es over it get a temporary `default` taking `PARTY`'s values, replaced in Task 2).
- Produces:
  - `record DevicePos(int x, int y, int z) implements Comparable<DevicePos>` — order y, z, x
  - `enum Facing4 { NORTH, EAST, SOUTH, WEST }`
  - `record Device(Optional<SpeakerKind> kind, Facing4 facing, boolean powered)` with `boolean isPlayer()` (no kind), `withPowered(boolean)`
  - `record SocketRef(DevicePos pos, int socket)` (0 or 1), `record CableEnd(SocketRef socket, Device device)`
  - `record Segment(SocketRef a, SocketRef b, int color)`, `static final int NO_COLOR = -1`, `SocketRef other(SocketRef)`
  - `record CableLimits(double maxLength, int maxSpeakers)`, `DEFAULT = (12, 64)`
  - `enum ConnectResult { CONNECTED, TOO_FAR, NO_FREE_SOCKET, ALREADY_LINKED, TWO_PLAYERS, TOO_MANY }`
  - `SocketSpots.of(Device, DevicePos, int socket)` → `Vec`; `SocketSpots.aimed(Device, DevicePos, Vec hit)` → `OptionalInt`
  - `CableGraph`: `ConnectResult connect(CableEnd a, CableEnd b, int color, CableLimits)`, `Optional<Segment> disconnect(SocketRef)`, `List<Segment> remove(DevicePos)`, `boolean canMove(DevicePos from, DevicePos to, CableLimits)`, `void move(DevicePos from, DevicePos to)`, `Optional<Segment> at(SocketRef)`, `List<Segment> segments(DevicePos)`, `Optional<Device> device(DevicePos)`, `boolean setPowered(DevicePos, boolean)`, `Optional<DevicePos> playerOf(DevicePos)`, `List<DevicePos> output(DevicePos player, int socket)`, `List<DevicePos> speakers(DevicePos player)` (output 0 then 1), `Set<DevicePos> system(DevicePos)`, `OptionalInt freeSocket(DevicePos)`, `Collection<Segment> all()`, `Map<DevicePos, Device> devices()`, `static CableGraph restore(Map<DevicePos, Device>, List<Segment>)`
  - `CableCurve.points(Vec a, Vec b)` → `List<Vec>`

A device is in the graph only while a cable holds it. `restore` drops a segment whose device is missing, whose socket is taken or whose two ends are one device.

- [ ] **Step 1: Write the failing tests**

```java
class CableGraphTest {
	private static final CableLimits LIMITS = new CableLimits(12, 3);
	private final CableGraph graph = new CableGraph();

	private static Device top() {
		return new Device(Optional.of(SpeakerKind.RUBBER_TOP), Facing4.NORTH, false);
	}

	private static Device player() {
		return new Device(Optional.empty(), Facing4.NORTH, true);
	}

	private static DevicePos at(int x) {
		return new DevicePos(x, 0, 0);
	}

	private static CableEnd end(int x, int socket, Device device) {
		return new CableEnd(new SocketRef(at(x), socket), device);
	}

	private ConnectResult link(int x0, int s0, Device d0, int x1, int s1, Device d1) {
		return graph.connect(end(x0, s0, d0), end(x1, s1, d1), Segment.NO_COLOR, LIMITS);
	}

	/** Player at 0, tops at 2 and 4 on its output 0. */
	private void chain() {
		link(0, 0, player(), 2, 0, top());
		link(2, 1, top(), 4, 0, top());
	}

	@Test
	void ordersTheSpeakersOfAnOutput() {
		chain();
		assertEquals(List.of(at(2), at(4)), graph.output(at(0), 0));
		assertEquals(List.of(), graph.output(at(0), 1));
		assertEquals(Optional.of(at(0)), graph.playerOf(at(4)));
	}

	@Test
	void aChainBuiltBackwardsReadsFromThePlayer() {
		link(4, 1, top(), 2, 0, top());
		link(2, 1, top(), 0, 1, player());
		assertEquals(List.of(at(2), at(4)), graph.output(at(0), 1));
	}

	@Test
	void twelveBlocksAreReachedNotThirteen() {
		assertEquals(ConnectResult.CONNECTED, link(0, 0, top(), 12, 0, top()));
		assertEquals(ConnectResult.TOO_FAR, link(0, 1, top(), -13, 1, top()));
	}

	@Test
	void aTakenSocketIsRefused() {
		chain();
		assertEquals(ConnectResult.NO_FREE_SOCKET, link(0, 0, player(), 6, 0, top()));
	}

	@Test
	void loopsAreRefused() {
		chain();
		assertEquals(ConnectResult.ALREADY_LINKED, link(4, 1, top(), 0, 1, player()));
		assertEquals(ConnectResult.ALREADY_LINKED, link(4, 1, top(), 4, 1, top()));
	}

	@Test
	void aSecondPlayerIsRefused() {
		chain();
		assertEquals(ConnectResult.TWO_PLAYERS, link(4, 1, top(), 6, 0, player()));
	}

	@Test
	void theLimitCountsBothOutputs() {
		chain();
		assertEquals(ConnectResult.CONNECTED, link(0, 1, player(), -2, 0, top()));
		assertEquals(ConnectResult.TOO_MANY, link(-2, 1, top(), -4, 0, top()));
	}

	@Test
	void aRefusalChangesNothing() {
		chain();
		link(4, 1, top(), 6, 0, player());
		assertEquals(Optional.empty(), graph.device(at(6)));
		assertEquals(2, graph.all().size());
	}

	@Test
	void unpluggingReturnsTheSegmentAndForgetsLoneDevices() {
		chain();
		Segment cut = graph.disconnect(new SocketRef(at(4), 0)).orElseThrow();
		assertEquals(new SocketRef(at(2), 1), cut.other(new SocketRef(at(4), 0)));
		assertEquals(Optional.empty(), graph.device(at(4)));
		assertEquals(Optional.empty(), graph.disconnect(new SocketRef(at(4), 0)));
	}

	@Test
	void removingOneEndFreesTheOther() {
		chain();
		assertEquals(2, graph.remove(at(2)).size());
		assertEquals(List.of(), graph.remove(at(2)));
		assertTrue(graph.all().isEmpty());
		assertEquals(ConnectResult.CONNECTED, link(0, 0, player(), 4, 0, top()));
	}

	@Test
	void movingKeepsTheCablesAndTheirOrder() {
		chain();
		DevicePos up = new DevicePos(2, 1, 0);
		assertTrue(graph.canMove(at(2), up, LIMITS));
		graph.move(at(2), up);
		assertEquals(List.of(up, at(4)), graph.output(at(0), 0));
	}

	@Test
	void aMoveThatStretchesACableTooFarIsRefused() {
		link(0, 0, top(), 12, 0, top());
		assertFalse(graph.canMove(at(12), new DevicePos(12, 1, 0), LIMITS));
	}

	@Test
	void aShorterMoveIsAcceptedOverTheLimit() {
		graph.connect(end(0, 0, top()), end(12, 0, top()), Segment.NO_COLOR, LIMITS);
		assertTrue(graph.canMove(at(12), at(11), new CableLimits(4, 3)));
	}

	@Test
	void restoreDropsBrokenSegments() {
		Segment good = new Segment(new SocketRef(at(0), 0), new SocketRef(at(2), 0), 0xFF0000);
		Segment sameSocket = new Segment(new SocketRef(at(0), 0), new SocketRef(at(4), 0), 0);
		Segment noDevice = new Segment(new SocketRef(at(2), 1), new SocketRef(at(9), 0), 0);
		CableGraph restored = CableGraph.restore(Map.of(at(0), player(), at(2), top(), at(4), top()),
				List.of(good, sameSocket, noDevice));
		assertEquals(List.of(good), List.copyOf(restored.all()));
		assertEquals(Set.of(at(0), at(2)), restored.devices().keySet());
	}
}

class SocketSpotsTest {
	private static final DevicePos POS = new DevicePos(10, 64, -3);

	@ParameterizedTest
	@CsvSource({"RUBBER_TOP, 5.5, 10.5, 7.5, 14", "RUBBER_SUB, 5.5, 10.5, 7.5, 16", "MOLDED_TOP, 5.5, 10.5, 7.5, 14",
			"MOLDED_SUB, 5.5, 10.5, 9.5, 16"})
	void speakersFacingNorth(SpeakerKind kind, double x0, double x1, double y, double z) {
		check(Optional.of(kind), x0, x1, y, z);
	}

	@Test
	void playerFacingNorth() {
		check(Optional.empty(), 4.5, 11.5, 2.5, 15);
	}

	private static void check(Optional<SpeakerKind> kind, double x0, double x1, double y, double z) {
		Device device = new Device(kind, Facing4.NORTH, false);
		assertEquals(new Vec(10 + x0 / 16, 64 + y / 16, -3 + z / 16), SocketSpots.of(device, POS, 0));
		assertEquals(new Vec(10 + x1 / 16, 64 + y / 16, -3 + z / 16), SocketSpots.of(device, POS, 1));
	}

	@Test
	void turnsWithTheDevice() {
		Device south = new Device(Optional.empty(), Facing4.SOUTH, false);
		assertEquals(new Vec(10 + 11.5 / 16, 64 + 2.5 / 16, -3 + 1.0 / 16), SocketSpots.of(south, POS, 0));
		Device east = new Device(Optional.empty(), Facing4.EAST, false);
		assertEquals(new Vec(10 + 1.0 / 16, 64 + 2.5 / 16, -3 + 4.5 / 16), SocketSpots.of(east, POS, 0));
	}

	@Test
	void aimsWithinTwoAndAHalfPixels() {
		Device device = new Device(Optional.of(SpeakerKind.RUBBER_TOP), Facing4.NORTH, false);
		Vec socket = SocketSpots.of(device, POS, 1);
		assertEquals(OptionalInt.of(1), SocketSpots.aimed(device, POS, new Vec(socket.x() + 2 / 16.0, socket.y(), socket.z())));
		assertEquals(OptionalInt.empty(), SocketSpots.aimed(device, POS, new Vec(socket.x() + 3 / 16.0, socket.y(), socket.z())));
	}
}

class CableCurveTest {
	private static double length(List<Vec> points) {
		double sum = 0;
		for (int i = 1; i < points.size(); i++) {
			Vec a = points.get(i - 1);
			Vec b = points.get(i);
			sum += Math.sqrt(Math.pow(b.x() - a.x(), 2) + Math.pow(b.y() - a.y(), 2) + Math.pow(b.z() - a.z(), 2));
		}
		return sum;
	}

	@Test
	void endsAreExactAndPiecesLimited() {
		Vec a = new Vec(1, 2, 3);
		Vec b = new Vec(40, 9, -20);
		List<Vec> points = CableCurve.points(a, b);
		assertEquals(a, points.getFirst());
		assertEquals(b, points.getLast());
		assertTrue(points.size() <= 25);
	}

	@Test
	void hangsWithEightPercentOfSlack() {
		assertEquals(4 * 1.08, length(CableCurve.points(new Vec(0, 5, 0), new Vec(4, 5, 0))), 0.03);
	}

	@Test
	void isSymmetricBetweenLevelEnds() {
		List<Vec> points = CableCurve.points(new Vec(0, 0, 0), new Vec(4, 0, 0));
		for (int i = 0; i < points.size(); i++) {
			assertEquals(points.get(i).y(), points.get(points.size() - 1 - i).y(), 1e-9);
		}
	}

	@Test
	void neverDropsMoreThanABlockAndAHalfUnderBothEnds() {
		CableCurve.points(new Vec(0, 10, 0), new Vec(60, 11, 0)).forEach(p -> assertTrue(p.y() >= 8.5 - 1e-9));
	}

	@Test
	void verticalAndEmptyCablesAreFinite() {
		for (Vec end : List.of(new Vec(0, 6, 0), new Vec(0, 0, 0), new Vec(0.001, 3, 0))) {
			CableCurve.points(new Vec(0, 0, 0), end).forEach(p -> assertTrue(Double.isFinite(p.x() + p.y() + p.z())));
		}
	}
}
```

- [ ] **Step 2: Run** `./gradlew test --tests '*core.cable*' </dev/null`. Expected: compilation failure, package missing.
- [ ] **Step 3: Implement.** `SocketSpots` holds the five table rows of the test (pixels, facing north) and turns `(x, z)` around the block centre. `connect` checks in the order of `ConnectResult`: `TOO_FAR`, `NO_FREE_SOCKET`, `ALREADY_LINKED`, `TWO_PLAYERS`, `TOO_MANY` (speakers of both systems together, only when one has a player). `canMove` refuses a segment only when it ends up both over the limit and longer than before. `CableCurve`: pieces `clamp(ceil(3 × chord), 4, 24)`; horizontal distance under 0.01 → straight line; otherwise the catenary through both ends with length `1.08 × chord`, its parameter found by bisection (40 rounds) on `sqrt(L² − v²) = 2a·sinh(h / 2a)`; then each `y` raised to `min(a.y, b.y) − 1.5`.
- [ ] **Step 4: Run** the same command. Expected: PASS.
- [ ] **Step 5: Commit** — `git commit -m "Add the cable graph and the hanging cable curve"`.

---

### Task 2: Sound of the four speakers

**Files:**
- Create: `core/acoustics/CutFilter.java`
- Modify: `core/acoustics/{DeviceProfile,DeviceProfiles,AcousticSettings,Equalizer}.java`, `core/acoustics/radiation/{Cabinets,RadiationPattern}.java`, `config/{AcousticSettingsJson,AcousticSettingsWriter,ProfilesText}.java`, `network/payload/AcousticSettingsPayload.java`, `client/audio/render/{RenderStream,SpeakerRadiation}.java`
- Test: `core/acoustics/EqualizerTest`, `DeviceProfilesTest` (new), `radiation/RadiationPatternTest`, `config/AcousticSettingsJsonTest`, and the existing payload test

**Interfaces:**
- Consumes: `CableLimits` (Task 1).
- Produces:
  - `record DeviceProfile(powerWatts, sensitivityDb, bassCutDb, bassCutHz, lowCutHz, highCutHz)`, plus the existing four-argument constructor meaning no cut (0, 0)
  - `record DeviceProfiles(Map<SpeakerKind, DeviceProfile> byKind)`, `of(SpeakerKind)`, `with(SpeakerKind, DeviceProfile)`, `DEFAULT`; the constructor fills missing kinds from `DEFAULT`'s values and copies the map
  - `AcousticSettings` gains a last component `CableLimits cables`; JSON keys `maxCableLength`, `maxLinkedSpeakers` at the root; `AcousticSettingsPayload` carries both and all six profiles
  - `Equalizer(double sampleRate, DeviceProfile profile)`
  - `CutFilter.low(sampleRate, hz)` (cuts below), `CutFilter.high(sampleRate, hz)` (cuts above), `float process(float)`

- [ ] **Step 1: Write the failing tests** (existing ones move to the new `Equalizer` constructor)

```java
// EqualizerTest
@ParameterizedTest
@CsvSource({"70, -6.0", "35, -24.6", "140, -0.5"})
void lowCutFallsTwentyFourDecibelsPerOctave(double hz, double expected) {
	assertEquals(expected, changeDb(new Equalizer(RATE, new DeviceProfile(150, 90, 0, 80, 70, 0)), hz), 0.6);
}

@ParameterizedTest
@CsvSource({"120, -6.0", "240, -24.6", "60, -0.5"})
void highCutFallsTwentyFourDecibelsPerOctave(double hz, double expected) {
	assertEquals(expected, changeDb(new Equalizer(RATE, new DeviceProfile(300, 88, 0, 80, 0, 120)), hz), 0.6);
}

@Test
void noCutLeavesTheSignalIntact() {
	float[] in = sine(60, 0.5, 4800);
	float[] out = in.clone();
	new Equalizer(RATE, new DeviceProfile(1, 90, 0, 80, 0, 0)).process(out, out.length);
	assertArrayEquals(in, out, 1e-6f);
}

// DeviceProfilesTest
@ParameterizedTest
@CsvSource({"RUBBER_TOP, 111.8, 154", "RUBBER_SUB, 112.8, 173", "MOLDED_TOP, 113.0, 178", "MOLDED_SUB, 111.4, 149"})
void matchesTheSpecTable(SpeakerKind kind, double level, double range) {
	AcousticSettings settings = AcousticSettings.DEFAULT;
	assertEquals(level, Propagation.levelAt1m(settings.profile(kind)), 0.06);
	assertEquals(range, Propagation.range(settings, settings.profile(kind), 1), 1);
}

// RadiationPatternTest
@ParameterizedTest
@EnumSource(value = SpeakerKind.class, names = {"RUBBER_SUB", "MOLDED_SUB"})
void aSubTakesItsBassPatternInTheBandsItDoesNotPlay(SpeakerKind kind) {
	RadiationPattern pattern = RadiationPattern.of(Cabinets.of(kind));
	for (int azimuth = 0; azimuth < 360; azimuth += 30) {
		BandGains gains = pattern.at(azimuth, 0);
		assertEquals(gains.low(), gains.mid(), 1e-12);
		assertEquals(gains.low(), gains.high(), 1e-12);
	}
}

@ParameterizedTest
@EnumSource(SpeakerKind.class)
void everySpeakerIsFiniteAndWholeOnItsAxis(SpeakerKind kind) {
	BandGains gains = RadiationPattern.of(Cabinets.of(kind)).at(0, 0);
	assertEquals(1, gains.low(), 1e-9);
	assertEquals(1, gains.mid(), 1e-9);
	assertEquals(1, gains.high(), 1e-9);
}

@Test
void theMoldedTopIsNarrowerThanTheRubberOne() {
	double molded = RadiationPattern.of(Cabinets.of(SpeakerKind.MOLDED_TOP)).at(60, 0).high();
	double rubber = RadiationPattern.of(Cabinets.of(SpeakerKind.RUBBER_TOP)).at(60, 0).high();
	assertTrue(molded < rubber);
}

// AcousticSettingsJsonTest
@Test
void anOldFileTakesTheNewDefaults() {
	AcousticSettingsJson.Result result = result("{\"profiles\": {\"portable\": {\"powerWatts\": 20}}}");
	assertFalse(result.complete());
	assertEquals(new CableLimits(12, 64), result.settings().cables());
	assertEquals(70, result.settings().profile(SpeakerKind.RUBBER_TOP).lowCutHz());
}

@Test
void newSettingsAreClamped() {
	AcousticSettings s = read("{\"maxCableLength\": 900, \"maxLinkedSpeakers\": 0, \"profiles\": {\"rubber_sub\": "
			+ "{\"lowCutHz\": 5, \"highCutHz\": 90000}}}");
	assertEquals(new CableLimits(64, 1), s.cables());
	assertEquals(20, s.profile(SpeakerKind.RUBBER_SUB).lowCutHz());
	assertEquals(20_000, s.profile(SpeakerKind.RUBBER_SUB).highCutHz());
}

@Test
void writtenDefaultsReadBackWhole() {
	StringWriter out = new StringWriter();
	AcousticSettingsWriter.write(AcousticSettings.DEFAULT, out);
	AcousticSettingsJson.Result result = result(out.toString());
	assertTrue(result.complete());
	assertEquals(AcousticSettings.DEFAULT, result.settings());
}
```

`read` and `result` are the test class's existing helpers. A cut of exactly 0 stays 0; another value is clamped to 20–20 000.

- [ ] **Step 2: Run** `./gradlew test --tests '*EqualizerTest' --tests '*DeviceProfilesTest' --tests '*RadiationPatternTest' --tests '*AcousticSettingsJsonTest' </dev/null`. Expected: compilation failure.
- [ ] **Step 3: Implement.**
  - Profiles (W, dB, shelf dB, shelf Hz, low cut, high cut): RUBBER_TOP 150, 90, 0, 80, 70, 0; RUBBER_SUB 300, 88, 0, 80, 40, 120; MOLDED_TOP 100, 93, 0, 80, 90, 0; MOLDED_SUB 350, 86, 0, 80, 30, 100. Portable and party keep theirs, cuts 0 and 0.
  - `CutFilter`: two identical RBJ Butterworth biquads in series (Q = 1/√2), double precision.
  - Cabinets, `Driver(0, 0, 0, up, 0, radius, lowHz, highHz)`: RUBBER_TOP 0.75 × 1 × 0.69: (−0.15, 0.15, 0, 1500), (0.3, 0.05, 1500, 0). MOLDED_TOP 0.875 × 1 × 0.75: (−0.19, 0.125, 0, 1300), (0.3, 0.09, 1300, 0). RUBBER_SUB 1 × 1 × 1: (0, 0.23, 0, 120). MOLDED_SUB 1 × 1 × 0.94: (0.12, 0.2, 0, 100).
  - `RadiationPattern.of`: a band whose on-axis power is 20 dB or more under the loudest band takes the whole grid of the nearest played band (the lower one when two are as near).
  - `SpeakerRadiation.pattern` also catches `Error`, logs it and returns `FLAT`.
  - `ProfilesText` writes the six profiles in a loop over `SpeakerKind`; the full comments only on the first; its party comment no longer mentions 60 degrees and 10 dB. Remove Task 1's temporary `default`s.
- [ ] **Step 4: Run** the same command, then `./gradlew test </dev/null`. Expected: PASS.
- [ ] **Step 5: Commit** — `git commit -m "Describe the sound of the tops and subs"`.

---

### Task 3: Components and their recipes

**Files:**
- Modify: `registry/ModItems.java`, `datagen/{RaveCraftRecipeProvider,RaveCraftModelProvider,RaveCraftItemTagProvider}.java`, `tools/textures/{machine_parts,gen_textures}.py`, both lang files
- Test: `ComponentsGameTest`, `ConventionTagsTest`

**Interfaces:**
- Produces: `ModItems.HORN_DRIVER`, `LARGE_WOOFER`, `MALE_CONNECTOR`, `FEMALE_CONNECTOR`, `DISPLAY_SCREEN`, `CABLE_SHEATH`, `SHEATH_MOLD`; `shapedCraft(RecipeCategory, ItemLike result, int count, String symbols, Key[] keys, String... rows)`; a Python palette `COPPER` shared by the connectors, the cable and the sockets.

- [ ] **Step 1: Write the failing tests.** In `ConventionTagsTest.TAGGED` add `minecraft:iron_nugget → c:nuggets/iron`, `minecraft:iron_bars → c:bars/iron`, `minecraft:glowstone_dust → c:dusts/glowstone`. In `ComponentsGameTest`:

```java
@GameTest
public void linkedSpeakerPartsCraft(GameTestHelper h) {
	crafted(h, "horn_driver", 1, null, ModItems.MEMBRANE, null, Items.IRON_INGOT, ModItems.VOICE_COIL, Items.IRON_INGOT,
			null, ModItems.NEODYMIUM_MAGNET, null);
	crafted(h, "large_woofer", 1, null, ModItems.REINFORCED_MEMBRANE, null, Items.IRON_INGOT, ModItems.WOOFER,
			Items.IRON_INGOT, null, ModItems.NEODYMIUM_MAGNET, null);
	crafted(h, "male_connector", 4, Items.IRON_NUGGET, Items.COPPER_INGOT, ModItems.CABLE_SHEATH);
	crafted(h, "female_connector", 4, Items.IRON_NUGGET, Items.COPPER_INGOT, Items.IRON_NUGGET, null,
			ModItems.PLASTIC_SHEET, null);
	shapelessIngredients(h, "sheath_mold", shapeless(h, "sheath_mold"), ModItems.BLANK_MOLD, ModItems.COPPER_WIRE);
	h.succeed();
}

@GameTest
public void sheathAndScreenAreMadeByMachines(GameTestHelper h) {
	machine(h, "extruding/cable_sheath", ModItems.CABLE_SHEATH, 2);
	machine(h, "etching/display_screen", ModItems.DISPLAY_SCREEN, 1);
	h.assertTrue(new ItemStack(ModItems.SHEATH_MOLD).is(ModTags.Items.MOLDS), "the sheath mold is a mold");
	h.succeed();
}
```

`crafted` reuses `shaped` and `cells` and checks the assembled count; `machine` reads the recipe by id (the id format of the existing etching and extruding recipes) and checks its result. `componentsInTabOrder` becomes: existing list, with `HORN_DRIVER`, `LARGE_WOOFER`, `MALE_CONNECTOR`, `FEMALE_CONNECTOR`, `DISPLAY_SCREEN`, `CABLE_SHEATH` after `WOOFER`; `SHEATH_MOLD` is last in `molds()`.

- [ ] **Step 2: Run** `./gradlew runGameTest </dev/null`. Expected: compilation failure.
- [ ] **Step 3: Implement.** Recipes of § 12.2 (first five rows) and § 12.3: etcher 1 `GLASS_BLOCKS_COLORLESS` + 1 simple circuit + 1 `GLOWSTONE_DUSTS` → 1 screen; extruder 1 plastic sheet + sheath mold → 2 sheaths. French names: « Moteur d'aigus », « Grand haut-parleur de grave », « Connecteur mâle », « Connecteur femelle », « Écran », « Gaine », « Moule à gaine ».
- [ ] **Step 4: Port the textures** from `parts2.hb`, `parts2.bb`, `parts6.MALES[0]`, `parts6.FEMALES[1]`, `parts2.sc`, `parts2.ge` and `crafts2`'s mold, pixel for pixel, then `python.exe -B tools/textures/gen_textures.py` and open `art/textures/preview.png`. Expected: the seven new textures match the chosen concepts; every other texture is unchanged in `git status`.
- [ ] **Step 5: Run** `./gradlew build codeQuality </dev/null`. Expected: green.
- [ ] **Step 6: Commit** — `git commit -m "Add the linked speaker components"`.

---

### Task 4: Tops, subs, grille and truss

**Files:**
- Create: `block/{LinkedSpeakerBlock,TrussBlock}.java`, `blockentity/{LinkedSpeakerBlockEntity,FabricTinted,CableDevice,CableView}.java`, `item/LinkedSpeakerItem.java`, `core/speaker/StackRules.java`, `client/item/SpeakerGrille.java`, `tools/textures/linked_speakers.py`, `art/models/{rubber_top,rubber_sub,molded_top,molded_sub,speaker_truss}.bbmodel` and their exported block models
- Modify: `registry/{ModBlocks,ModBlockEntities,ModItems,ModDataComponents,ModCreativeTabs}.java`, `client/{SpeakerFabricTint,SpeakerTooltip,RaveCraftClient}.java`, `datagen/*`, lang files
- Test: `core/speaker/StackRulesTest.java`, `LinkedSpeakerGameTest.java`

**Interfaces:**
- Produces:
  - Blocks `RUBBER_TOP`, `RUBBER_SUB`, `MOLDED_TOP`, `MOLDED_SUB`, `SPEAKER_TRUSS`; item `SPEAKER_GRILLE`; `ModBlocks.linkedSpeakers()`
  - `ModDataComponents.GRILLE` (`ravecraft:grille`, `Boolean`, default `true` on the four items)
  - `LinkedSpeakerBlock(Properties, SpeakerKind, VoxelShape northSouth, VoxelShape eastWest)`, states `FACING`, `LIT`, `GRILLE`, `WATERLOGGED`; `kind()`
  - `LinkedSpeakerBlockEntity` (type `ravecraft:linked_speaker`): grille colour, custom name
  - `interface FabricTinted { int fabricColor(); @Nullable DyedItemColor dyedColor(); }`, implemented by both speaker block entities
  - `interface CableDevice { List<CableView> cables(); Optional<Device> device(); }`, on both speaker block entities; `SpeakerBlockEntity.device()` is empty until Task 5, then present only in a media player: the portable and party speakers are never linked, `record CableView(int socket, DevicePos otherEnd, Vec from, Vec to, int color, boolean draws)`; `cables()` is empty until Task 6
  - `enum StackRules.Support { GROUND, TOP, SUB, STAND, NONE }`, `static boolean StackRules.accepts(SpeakerKind kind, Support below)`

- [ ] **Step 1: Write the failing tests**

```java
class StackRulesTest {
	@ParameterizedTest
	@CsvSource({"RUBBER_TOP, GROUND, true", "RUBBER_TOP, TOP, true", "MOLDED_TOP, SUB, true", "RUBBER_TOP, STAND, true",
			"RUBBER_SUB, GROUND, true", "MOLDED_SUB, SUB, true", "RUBBER_SUB, TOP, false", "MOLDED_SUB, STAND, false",
			"RUBBER_TOP, NONE, false", "RUBBER_SUB, NONE, false"})
	void whatStandsOnWhat(SpeakerKind kind, StackRules.Support below, boolean accepted) {
		assertEquals(accepted, StackRules.accepts(kind, below));
	}
}

public class LinkedSpeakerGameTest {
	@GameTest
	public void grilleGoesToTheHandAndBack(GameTestHelper h) {
		place(h, ModBlocks.RUBBER_TOP, POS);
		ServerPlayer player = SharedQueueGameTest.online(h, 2);
		click(h, player, POS, ItemStack.EMPTY, true);
		h.assertTrue(player.getInventory().contains(new ItemStack(ModItems.SPEAKER_GRILLE)), "grille taken");
		h.assertBlockProperty(POS, LinkedSpeakerBlock.GRILLE, false);
		ItemStack red = dyed(new ItemStack(ModItems.SPEAKER_GRILLE), 0xB02E26);
		click(h, player, POS, red, false);
		h.assertBlockProperty(POS, LinkedSpeakerBlock.GRILLE, true);
		h.assertValueEqual(speaker(h).fabricColor() & 0xFFFFFF, 0xB02E26, "grille colour");
		h.assertTrue(red.isEmpty(), "grille used");
		h.succeed();
	}

	@GameTest
	public void theItemKeepsItsGrilleOrItsAbsence(GameTestHelper h);
	// dropped without grille: GRILLE false, no DYED_COLOR; dropped with a red grille: GRILLE true, DYED_COLOR red;
	// placed again: same block state and colour.

	@GameTest
	public void dyeingNeedsAGrille(GameTestHelper h);
	// crafting (speaker, red dye): red speaker; (speaker with GRILLE false, red dye): no recipe matches;
	// (grille, red dye, blue dye): one dyed grille.

	@GameTest
	public void subRefusedOnATopAndOnAStand(GameTestHelper h);
	// the item's use on a rubber top, then on a truss: block stays air, stack count unchanged.

	@GameTest
	public void removingTheSupportDropsTheTop(GameTestHelper h);
	// truss with a top: breaking the truss drops one top item.

	@GameTest
	public void speakersCraft(GameTestHelper h);
	// the six recipes of § 12.2 (grille ×4, four speakers, truss ×2), one speaker from a red grille: result has no DYED_COLOR.
}
```

`click(h, player, pos, stack, sneaking)` puts the stack in the main hand and goes through `player.gameMode.useItemOn`; it lives in a new helper class `Clicks`, used by Tasks 5 to 8. The four commented methods are written with the assertions of their comment.

- [ ] **Step 2: Run** `./gradlew test --tests '*StackRulesTest' </dev/null`. Expected: compilation failure.
- [ ] **Step 3: Implement the blocks.** Support of the block below: a linked top → `TOP`, a linked sub → `SUB`, truss or tripod plate → `STAND`, else `Block.canSupportCenter` → `GROUND`, else `NONE`. `LinkedSpeakerItem` shows `message.ravecraft.sub_place` (« Un caisson se pose au sol ou sur un caisson ») in the overlay when a sub is refused by a top or a stand; `canSurvive` uses the same rule. Shapes: rubber top x 2–14, y 0–16, z 3–14 (frame from z 2); rubber sub full, z 0–16; molded top x 1–15, z 2–14; molded sub full width, z 1–16 (facing north). Emptying the grille drops on the ground when the inventory is full; creative also gives the grille only when it is not already held. Loot copies `DYED_COLOR`, `CUSTOM_NAME`, `GRILLE` from the block entity. The dye recipes of the four speakers use `DefaultCustomIngredients.components(Ingredient.of(item), b -> b.set(GRILLE, true))` as `DyeRecipe` target; the grille uses `dyedItem`.
- [ ] **Step 4: Models.** Port the generators of § 3 into `tools/textures/linked_speakers.py` (textures) and `art/models/` (geometry, through the Blockbench MCP), export the block models with and without grille (`<id>`, `<id>_bare`); `lit` changes only the LED texel of the rear face. Icons: `icons5` set A, with grille (grey tinted layer) and `_bare`, chosen by the conditional property `SpeakerGrille`. Render each model with Blockbench and compare with the concept images. Expected: same shapes, no missing texture.
- [ ] **Step 5: Tooltip.** The existing lines plus the played band: `tooltip.ravecraft.speaker.band_above` (« Bande : au-dessus de %s Hz »), `band_between` (« Bande : %s à %s Hz »), and `band_below` for a profile with only a high cut. No line when both cuts are 0.
- [ ] **Step 6: Run** `./gradlew build codeQuality </dev/null`. Expected: green.
- [ ] **Step 7: Commit** — `git commit -m "Add tops, subs, their grille and the truss"`.

---

### Task 5: Media player

**Files:**
- Create: `block/MediaPlayerBlock.java`, `item/MediaPlayerItem.java`, `art/models/media_player.bbmodel`
- Modify: `block/SpeakerBlock.java`, `blockentity/SpeakerBlockEntity.java`, `world/audio/{SpeakerHandle,BlockHandle,CarrierHandle,DroppedHandle,SpeakerHosts,SpeakerHostNotices}.java`, `network/payload/SpeakerHostPayload.java`, `network/AudioRelay.java`, `client/audio/render/RenderStream.java`, `registry/*`, `datagen/*`, lang
- Test: `MediaPlayerGameTest.java`, the host payload's JUnit test

**Interfaces:**
- Produces: `ModBlocks.MEDIA_PLAYER`; `SpeakerBlock.kind()`, `SpeakerBlockEntity.kind()` and `SpeakerHandle.kind()` return `Optional<SpeakerKind>` (empty for the player); `SpeakerHostPayload(…, Optional<SpeakerKind> kind, …)`. `MediaPlayerBlock extends SpeakerBlock`, same block entity type `SPEAKER`; `SpeakerBlockEntity.device()` is present for it.

- [ ] **Step 1: Write the failing tests**

```java
@GameTest
public void placedPlayerHasAQueueAndNoKind(GameTestHelper h) {
	h.setBlock(POS, ModBlocks.MEDIA_PLAYER);
	SpeakerBlockEntity player = h.getBlockEntity(POS, SpeakerBlockEntity.class);
	h.assertTrue(player.data().id() != null, "identity");
	h.assertTrue(player.kind().isEmpty(), "a player has no sound of its own");
	h.succeed();
}

@GameTest(maxTicks = 60)
public void brokenPlayerStaysPaused(GameTestHelper h);
// a powered player playing (SpeakerPlayerGameTest helpers); broken by its owner: SpeakerPlayback.isPlaying(id) is false
// at once, the dropped item holds the queue with its position, the dropped entity is no host (SpeakerHosts.handle empty);
// after 40 ticks in the owner's inventory still not playing; placed again: same queue, still not playing.

@GameTest
public void playerIsNeitherWornNorDyed(GameTestHelper h);
// no EQUIPPABLE component; not in any dye recipe; max stack size 1; SpeakerLookup.findCarried does not find it.
```

JUnit: the host payload round-trips with an empty and a present kind.

- [ ] **Step 2: Run** `./gradlew runGameTest </dev/null`. Expected: compilation failure.
- [ ] **Step 3: Implement.** A player alone relays nothing: `AudioRelay.relayRadius` is 0 without kind, and `RenderStream` gives it volume 0. `SpeakerHosts.placeDropped` and `carried`, and `SpeakerLookup.findCarried`, ignore a stack that is not a `SpeakerItem`. `SpeakerBlockEntity.preRemoveSideEffects` pauses a player's session with `SpeakerPlayback.pauseAt` before the block goes, so the item gets the paused queue. Block shape: x 0–16, y 0–6, z 1.5–15 (facing north). Screen of the model dark when off, lit when on. Recipe, loot, icon `rack_front`, creative tab: before the four speakers. French: « Lecteur ».
- [ ] **Step 4: Run** `./gradlew build codeQuality </dev/null`. Expected: green.
- [ ] **Step 5: Commit** — `git commit -m "Add the media player"`.

---

### Task 6: Cable network

**Files:**
- Create: `world/cable/{CableCodecs,CableNetwork,CableDrops}.java`, `item/AudioCableItem.java` (a plain item here), `recipe/CableDyeRecipe.java`, JEI and REI displays `client/compat/{jei,rei}/CableDyeDisplays.java`
- Modify: both speaker block entities, `registry/*` (item `audio_cable`, serializer `ravecraft:cable_dye`), `datagen/*`, `tools/textures/linked_speakers.py` (cable, two layers), `RaveCraft.java`, lang
- Test: `world/cable/CableCodecsTest.java` (JUnit), `CableNetworkGameTest.java`, `CableDyeGameTest.java`

**Interfaces:**
- Consumes: `CableGraph` (Task 1), `CableDevice`, `CableView` (Task 4).
- Produces:
  - `CableCodecs.GRAPH` → `Codec<CableGraph>`
  - `CableNetwork.get(ServerLevel)` (limits read from `AcousticConfig.get().cables()`): `ConnectResult connect(BlockPos a, int socketA, BlockPos b, int socketB, int color)`, `Optional<Segment> unplug(BlockPos, int socket)`, `void removed(BlockPos)`, `boolean move(BlockPos from, BlockPos to)` (false when refused by `canMove`), `void powered(BlockPos, boolean)`, `List<BlockPos> loadedSpeakers(BlockPos player)`, `List<CableView> views(BlockPos)`, `CableGraph graph()`, `void onSystemChanged(Consumer<UUID> listener)` (called with the player's speaker id)
  - `ModItems.AUDIO_CABLE`; `CableDrops.stack(int color)` → `ItemStack`, `AudioCableItem.color(ItemStack)` → `int` (`Segment.NO_COLOR` when undyed)

- [ ] **Step 1: Write the failing tests**

```java
class CableCodecsTest {
	@Test
	void graphSurvivesARoundTrip();
	// player at 0, two tops, one segment 0xFF8800 and one NO_COLOR, player powered: encode with JsonOps, decode: same
	// devices(), same segments, same output(player, 0).

	@Test
	void anUnknownKindDropsOnlyItsCables();
	// "kind": "gone" on one device of the encoded JSON: the other segment is still there.
}

public class CableNetworkGameTest {
	@GameTest public void ledFollowsThePowerOfThePlayer(GameTestHelper h);
	// player – top – sub; 2 ticks after power on: both LIT; power off: none; unplug the sub while on: only the top.

	@GameTest public void brokenSpeakerDropsItsCablesInTheirColours(GameTestHelper h);
	// red and undyed cables on one top; top destroyed: exactly one red cable and one undyed cable on the ground, graph empty.

	@GameTest public void replacedByACommandLeavesTheGraph(GameTestHelper h);
	// h.setBlock(top, STONE): the cable drops, the player's speakers are empty.

	@GameTest public void missingBlockLeavesOnChunkLoad(GameTestHelper h);
	// graph holding a device where the world has air: CableNetwork.chunkLoaded(chunk) then 2 ticks: cable dropped, gone.

	@GameTest public void chainSurvivesASave(GameTestHelper h);
	// network encoded and decoded with NbtOps: same speakers of the player.

	@GameTest public void clientsGetTheCablesOfADevice(GameTestHelper h);
	// getUpdateTag of both ends, read back by a fresh block entity: one view each, same colour, exactly one has draws() true:
	// the end with the smallest (y, z, x).
}

public class CableDyeGameTest {
	@GameTest public void dyesOneToEightCables(GameTestHelper h);
	// 1 and 8 undyed cables + 1 red dye → 1 and 8 red cables, remaining slots empty; 3 cables + red + blue → 3 of
	// DyedItemColor.applyDyes(null, [RED, BLUE]); 2 red cables + blue → applyDyes(red, [BLUE]); a red and an undyed cable
	// + dye → no match; 9 slots of cables → no match; dyes alone → no match.
}
```

- [ ] **Step 2: Run** `./gradlew test --tests '*CableCodecsTest' </dev/null`. Expected: compilation failure.
- [ ] **Step 3: Implement.**
  - `SavedDataType` id `ravecraft:cables`, `DataFixTypes.SAVED_DATA_COMMAND_STORAGE`, held by `level.getDataStorage()`. Colour is stored only when set.
  - Changes fill a set of touched positions, emptied once at `ServerTickEvents.END_LEVEL_TICK` (empty set = nothing done): for each loaded device, `sendBlockUpdated` and `LIT`; for each touched system, the listener with its player's id; dropped cables spawn there, at the centre of the removed device.
  - `LIT` = the system's player exists and is powered, from the graph's memory: it works with the player's chunk unloaded.
  - `preRemoveSideEffects` of a `CableDevice` calls `removed`. `ServerChunkEvents.CHUNK_LOAD` looks only at the graph's devices of that chunk (index by chunk). `BLOCK_ENTITY_LOAD`/`UNLOAD` of a device mark its system.
  - `getUpdateTag` writes `cables`; nothing of it is saved. `togglePower` calls `powered`.
  - Cable recipe: `·t·` / `kwk` → 2. Cable icon from `icons4.e_`: layers `audio_cable` (grey wire, tinted, undyed tint black as in `icons4.e_(None)`) and `audio_cable_overlay` (copper). `CableDyeRecipe` keeps the other components of the first cable. JEI and REI: one page per vanilla dye, 8 cables + 1 dye.
- [ ] **Step 4: Run** `./gradlew build codeQuality </dev/null`. Expected: green.
- [ ] **Step 5: Commit** — `git commit -m "Save the cables of each level and dye them"`.

---

### Task 7: Laying and unplugging a cable

**Files:**
- Create: `world/cable/{CableGesture,PendingCables}.java`, `network/payload/CablePendingPayload.java`, `client/render/ClientPendingCables.java`
- Modify: `item/AudioCableItem.java`, `block/{LinkedSpeakerBlock,MediaPlayerBlock}.java`, `network/Net.java` registrations, lang
- Test: `CableGestureGameTest.java`, payload round trip in JUnit

**Interfaces:**
- Consumes: `CableNetwork` (Task 6), `SocketSpots.aimed` (Task 1), `Clicks` (Task 4).
- Produces: `CableGesture.click(ServerPlayer, ItemStack, BlockPos, Vec3 hit)` → `InteractionResult`; `CableGesture.unplug(ServerPlayer, BlockPos, Vec3 hit)` → `boolean`; `PendingCables.of(ServerPlayer)` → `Optional<PendingCables.Start(ResourceKey<Level> level, BlockPos pos, int socket, int color)>`, `cancel(ServerPlayer)`, `tick(MinecraftServer)`; `CablePendingPayload(int playerEntityId, Optional<Start> start)` with `Start(BlockPos pos, int socket, int color)`.

- [ ] **Step 1: Write the failing tests** in `CableGestureGameTest`, each with `Clicks`:

| Test | Setup and assertions |
|---|---|
| `twoClicksLayOneCable` | 2 cables in hand, click player then top: connected, stack 1, no pending start |
| `creativeUsesNoCable` | creative: stack still 2 |
| `theAimedSocketIsTaken` | hit on socket 1 of both: segment joins socket 1 and socket 1 |
| `aTakenAimedSocketFallsBackToTheFreeOne` | socket 0 taken, hit on 0: segment on socket 1 |
| `refusalsSayWhyAndKeepTheStart` | second click 13 blocks away, on a full device, on the same device, on a second player's chain: graph unchanged, stack unchanged, start still pending |
| `secondPlayerLosesTheSocketNotTheCable` | A and B start from the last free socket of one top; A connects; B clicks another top: refused, B's stack unchanged |
| `cancelledBy` | one case each: sneak + use in the air, cable put away, cable of another colour in hand, player 13 blocks away, device broken, death, disconnect: no start, stack unchanged |
| `sneakingOnAPlainBlockKeepsTheStart` | sneak + click on stone: start still pending |
| `emptyHandUnplugs` | empty hand on a taken socket: cable in the inventory with its colour; full inventory: on the ground; on a free socket of a player: nothing unplugged |
| `dyedCableComesBackDyed` | crafted red, laid, unplugged: red; segment colour red |

- [ ] **Step 2: Run** `./gradlew runGameTest </dev/null`. Expected: compilation failure.
- [ ] **Step 3: Implement.** Both blocks route a cable in hand through `useItemOn` before any screen; `AudioCableItem.useOn` does the same for a sneaking player and returns `FAIL` on any other block (so `use` is not called); `use` cancels when sneaking. A player block clicked with an empty main hand on a taken socket unplugs instead of opening its screen: the client decides from `CableDevice.cables()`, the server checks again. Either hand may hold the cable. `PendingCables.tick` runs from the existing server tick and does nothing when the map is empty. Overlay messages: `message.ravecraft.cable.too_far` « Câble trop court », `no_free_socket` « Plus de prise libre », `already_linked` « Ces appareils sont déjà reliés », `two_players` « Un seul lecteur par système », `too_many` « Trop d'enceintes reliées ». The payload goes to the player and everyone tracking them, and to a player who starts tracking them (`EntityTrackingEvents.START_TRACKING`).
- [ ] **Step 4: Run** `./gradlew build codeQuality </dev/null`. Expected: green.
- [ ] **Step 5: Commit** — `git commit -m "Lay and unplug cables by hand"`.

---

### Task 8: Tripod

**Files:**
- Create: `core/speaker/Tripod.java`, `block/TripodBlock.java`, `world/cable/TripodLift.java`, `art/models/speaker_tripod_{base,base_top,mid,mid_top,top}.bbmodel`
- Modify: `registry/*`, `datagen/*`, textures, lang
- Test: `core/speaker/TripodTest.java`, `TripodGameTest.java`

**Interfaces:**
- Consumes: `CableNetwork.move` (Task 6), `StackRules.Support.STAND` (Task 4).
- Produces: `ModBlocks.SPEAKER_TRIPOD`, states `HEIGHT` 1–3, `PART` 0–2, `WATERLOGGED`; `enum Tripod.Load { NONE, ONE_TOP, OTHER }`, `enum Tripod.Move { OK, AT_TOP, AT_BOTTOM, BLOCKED, NOT_ONE_TOP, CABLE_TOO_SHORT }`, `Tripod.raise(int height, Load, boolean freeAbove, boolean cablesReach)`, `Tripod.lower(int height, Load, boolean cablesReach)`; `TripodLift.raise/lower(ServerLevel, BlockPos base)` → `Tripod.Move`.

- [ ] **Step 1: Write the failing tests**

```java
class TripodTest {
	@ParameterizedTest
	@CsvSource({"1, NONE, true, true, OK", "2, ONE_TOP, true, true, OK", "3, NONE, true, true, AT_TOP",
			"1, NONE, false, true, BLOCKED", "1, ONE_TOP, false, true, BLOCKED", "1, OTHER, true, true, NOT_ONE_TOP",
			"1, ONE_TOP, true, false, CABLE_TOO_SHORT"})
	void raising(int height, Tripod.Load load, boolean free, boolean reach, Tripod.Move expected) {
		assertEquals(expected, Tripod.raise(height, load, free, reach));
	}

	@ParameterizedTest
	@CsvSource({"2, NONE, true, OK", "3, ONE_TOP, true, OK", "1, NONE, true, AT_BOTTOM", "2, OTHER, true, NOT_ONE_TOP",
			"2, ONE_TOP, false, CABLE_TOO_SHORT"})
	void lowering(int height, Tripod.Load load, boolean reach, Tripod.Move expected) {
		assertEquals(expected, Tripod.lower(height, load, reach));
	}
}
```

`TripodGameTest`: `raisesAndLowersAWiredTop` (top with a red grille, cabled to a player: after two raises and one lower the top is one block up, same colour, same cable, no item on the ground, `LIT` unchanged); `refusesWhenTheCellAboveIsTaken`; `refusesWhenTheCableIsTooShort`; `refusesTwoTops`; `breakingAnyPartGivesOneTripod` (parts 0, 1, 2; the top on it drops too); `takesNothingButATop` (lantern and sub refused on the plate); `tripodCraft` (§ 12.2).

- [ ] **Step 2: Run** `./gradlew test --tests '*TripodTest' </dev/null`. Expected: compilation failure.
- [ ] **Step 3: Implement.** `freeAbove` is the cell above the top speaker, or above the plate when empty; replaceable counts as free. `TripodLift` first calls `CableNetwork.move`, so the block that goes is no longer in the graph; then writes the top speaker at its new place with its block entity data, then the tripod parts, all with `UPDATE_CLIENTS | UPDATE_KNOWN_SHAPE | UPDATE_SUPPRESS_DROPS`, then updates neighbours. `getBlockSupportShape` is empty, so only a top stands on it. Overlay messages: `tripod.at_top` « Hauteur maximale », `at_bottom` « Hauteur minimale », `blocked` « Pas de place au-dessus », `not_one_top` « Le trépied ne déplace qu'une seule tête », `cable` « Câble trop court ». Geometry of `gen7_tripod.tripod(0, h, 3)` cut at each block: base (h > 1), base_top (h = 1), mid (h = 3), mid_top (h = 2), top (h = 3). Icon `icons7.t1`.
- [ ] **Step 4: Run** `./gradlew build codeQuality </dev/null`. Expected: green.
- [ ] **Step 5: Commit** — `git commit -m "Add the height-adjustable tripod"`.

---

### Task 9: Outputs of a session on the network

**Files:**
- Create: `world/audio/{SpeakerOutput,StreamOutputNotices}.java`, `network/payload/StreamOutputsPayload.java`, `client/audio/render/ClientStreamOutputs.java`
- Modify: `world/audio/{SpeakerHandle,BlockHandle,SpeakerHostNotices,SpeakerHosts}.java`, `network/AudioRelay.java`, `client/RaveCraftClient.java`
- Test: `StreamOutputsGameTest.java`, payload round trip in JUnit

**Interfaces:**
- Consumes: `CableNetwork.loadedSpeakers`, `onSystemChanged` (Task 6).
- Produces:
  - `record SpeakerOutput(Vec3 position, Optional<BlockPos> block, SpeakerKind kind)`
  - `SpeakerHandle.outputs()` → `List<SpeakerOutput>` (a speaker: itself; a player: its loaded speakers), `SpeakerHandle.trackers(SpeakerOutput)`
  - `StreamOutputsPayload(UUID speakerId, ResourceKey<Level> dimension, List<Output> outputs)`, `record Output(BlockPos pos, SpeakerKind kind)`, `MAX_OUTPUTS = 256`
  - `AudioRelay.listeners(SpeakerHandle, UUID owner)` → `Set<ServerPlayer>`; `AudioRelay.relayRadius(SpeakerHandle, SpeakerKind)`; the existing five-argument `listeners` stays and is called once per output
  - `ClientStreamOutputs.get(UUID)` → `Optional<StreamOutputsPayload>`; cleared with `ClientSpeakerHosts`

- [ ] **Step 1: Write the failing tests**

`StreamOutputsGameTest`: `playerRelaysFromItsSpeakers` (a listener 100 blocks from the player and 5 from a linked top is in `listeners`; one 5 from the player and beyond the reach of every output is not; the owner never is); `outputsFollowTheGraph` (playing: after a connect, `StreamOutputNotices.noticeOf(session)` lists the new top, after an unplug it does not); `aListenerGetsTheOutputsBeforeItsFirstChunk` (`tellHost` then `tellOutputs` sent once per player and change); `standaloneSpeakerSendsNoOutputs`. JUnit: round trip, and a payload built from 300 outputs holds the first 256.

- [ ] **Step 2: Run** `./gradlew runGameTest </dev/null`. Expected: compilation failure.
- [ ] **Step 3: Implement.** `StreamOutputNotices` wraps a `SessionNotices<StreamOutputsPayload>` like `SpeakerHostNotices`; `SpeakerHostNotices.notice`, `tellHost`, `end`, `forget` and `clear` drive both. `onSystemChanged` → `SpeakerHostNotices.notice` when that speaker is playing, to the trackers of every output and of the player. A player's outputs are cached per speaker id until its system changes. Volume and power are the player's.
- [ ] **Step 4: Run** `./gradlew build codeQuality </dev/null`. Expected: green.
- [ ] **Step 5: Commit** — `git commit -m "Tell clients the outputs of a session"`.

---

### Task 10: Synchronised playback, without OpenAL

**Files:**
- Create: `core/audio/stream/{BlockRing,SessionSync,OutputKey,OutputMatcher}.java`
- Modify: `core/acoustics/SourceSelector.java`, `core/acoustics/occlusion/OcclusionRota.java`, `core/acoustics/reverb/SpaceSlots.java` (keys become generic), their callers
- Test: `BlockRingTest`, `SessionSyncTest`, `OutputMatcherTest`, `SourceSelectorTest`

**Interfaces:**
- Produces:
  - `record OutputKey(int session, int output) implements Comparable<OutputKey>` (session, then output)
  - `BlockRing(Supplier<byte[]> pull)`, `SIZE = 8`, `long next()`, `long oldest()`, `byte @Nullable [] block(long number)` (pulls what is missing up to `number`; null when older than the ring)
  - `SessionSync.Source(boolean started, boolean stopped, long firstBlock, int queued)`; `enum Step { KEEP, START, RESTART }`; `static Step next(List<Source>)`; `static long restartBlock(List<Source>, BlockRing)`; `record Join(long block, int sampleOffset)`, `static Join join(long firstBlock, int sampleOffset, int blockSamples)`
  - `OutputMatcher.match(List<Placed> before, List<Place> now)` → `List<Placed>`, with `record Place(DevicePos pos, SpeakerKind kind)`, `record Placed(int output, Place place)`
  - `<K extends Comparable<K>> Set<K> SourceSelector.select(Map<K, Double>, Set<K>, int)`, `OcclusionRota<K>`, `<K extends Comparable<K>> List<@Nullable K> SpaceSlots.assign(Map<K, Double>, List<@Nullable K>)`

- [ ] **Step 1: Write the failing tests**

```java
class BlockRingTest {
	private final AtomicInteger pulls = new AtomicInteger();
	private final BlockRing ring = new BlockRing(() -> new byte[] {(byte) pulls.getAndIncrement()});

	@Test
	void pullsEachBlockOnce() {
		assertSame(ring.block(0), ring.block(0));
		assertEquals(1, pulls.get());
		assertEquals(1, ring.next());
	}

	@Test
	void numbersFollowEachOther() {
		assertEquals(3, ring.block(3)[0]);
		assertEquals(4, pulls.get());
		assertEquals(2, ring.block(2)[0]);
	}

	@Test
	void forgetsBlocksOlderThanEight() {
		ring.block(8);
		assertNull(ring.block(0));
		assertEquals(1, ring.oldest());
		assertEquals(1, ring.block(1)[0]);
		assertEquals(9, pulls.get());
	}
}

class SessionSyncTest {
	private static final Source NEW = new Source(false, false, 0, 4);
	private static final Source PLAYING = new Source(true, false, 10, 4);
	private static final Source DRY = new Source(true, true, 14, 0);

	@Test
	void startsTogetherWhenNoneHasStarted() {
		assertEquals(Step.START, SessionSync.next(List.of(NEW, NEW)));
	}

	@Test
	void keepsGoingWhileAllPlayOrOneJoins() {
		assertEquals(Step.KEEP, SessionSync.next(List.of(PLAYING, PLAYING)));
		assertEquals(Step.KEEP, SessionSync.next(List.of(PLAYING, NEW)));
		assertEquals(Step.KEEP, SessionSync.next(List.of()));
	}

	@Test
	void oneDrySourceRestartsAll() {
		assertEquals(Step.RESTART, SessionSync.next(List.of(PLAYING, DRY)));
	}

	@Test
	void restartsAtTheFurthestBlockStillInTheRing() {
		BlockRing ring = new BlockRing(() -> new byte[0]);
		ring.block(13);
		assertEquals(14, SessionSync.restartBlock(List.of(PLAYING, DRY), ring));
		ring.block(40);
		assertEquals(33, SessionSync.restartBlock(List.of(DRY), ring));
	}

	@Test
	void joinsInTheBlockTheReferencePlays() {
		assertEquals(new Join(10, 4799), SessionSync.join(10, 4799, 4800));
		assertEquals(new Join(12, 100), SessionSync.join(10, 9700, 4800));
	}
}

class OutputMatcherTest {
	private static final Place A = new Place(new DevicePos(0, 0, 0), SpeakerKind.RUBBER_TOP);
	private static final Place B = new Place(new DevicePos(5, 0, 0), SpeakerKind.RUBBER_TOP);

	@Test
	void keepsTheKeysOfSpeakersInPlace() {
		assertEquals(List.of(new Placed(4, B), new Placed(7, A)),
				OutputMatcher.match(List.of(new Placed(7, A), new Placed(4, B)), List.of(B, A)));
	}

	@Test
	void aRaisedTopKeepsItsKey() {
		Place up = new Place(new DevicePos(0, 1, 0), SpeakerKind.RUBBER_TOP);
		assertEquals(List.of(new Placed(7, up)), OutputMatcher.match(List.of(new Placed(7, A)), List.of(up)));
	}

	@Test
	void anotherModelOrPlaceGetsAFreshKey() {
		Place sub = new Place(new DevicePos(0, 1, 0), SpeakerKind.RUBBER_SUB);
		assertEquals(List.of(new Placed(8, sub)), OutputMatcher.match(List.of(new Placed(7, A)), List.of(sub)));
		assertEquals(List.of(new Placed(7, A), new Placed(8, B)), OutputMatcher.match(List.of(new Placed(7, A)), List.of(A, B)));
	}
}

// SourceSelectorTest
@Test
void outputsOfOneSessionCompete() {
	OutputKey near = new OutputKey(1, 0);
	OutputKey far = new OutputKey(1, 1);
	OutputKey other = new OutputKey(2, 0);
	assertEquals(Set.of(near, other), SourceSelector.select(Map.of(near, 0.5, far, 0.1, other, 0.3), Set.of(), 2));
	assertEquals(Set.of(near), SourceSelector.select(Map.of(near, 0.2, far, 0.2), Set.of(), 1));
}
```

- [ ] **Step 2: Run** `./gradlew test --tests '*core.audio.stream*' --tests '*SourceSelectorTest' </dev/null`. Expected: compilation failure.
- [ ] **Step 3: Implement.** `restartBlock` = the largest `firstBlock + queued` of the sources that ran dry, kept between `ring.oldest()` and `ring.next()`. `OutputMatcher` takes exact places first, then the same model one block straight up or down among what is left; a fresh key is one above the highest key of `before`.
- [ ] **Step 4: Run** the same command, then `./gradlew build codeQuality </dev/null`. Expected: green.
- [ ] **Step 5: Commit** — `git commit -m "Prepare the synchronised playback of several outputs"`.

---

### Task 11: Synchronised rendering

**Files:**
- Create: `client/audio/render/{RenderSession,RenderOutput}.java`
- Delete: `client/audio/render/RenderStream.java`
- Modify: `client/audio/render/{AudioWorker,AlSource,AcousticRenderer,OcclusionScheduler,ReverbScheduler,EffectSlots,AcousticDebugInfo,SoundViewSnapshots}.java`, `core/acoustics/debug/view/PathView.java`, `client/debug/SoundViewRenderer.java`
- Test: existing suites (no client test exists); the in-game list of Task 13

**Interfaces:**
- Consumes: Tasks 2, 9, 10.
- Produces:
  - `RenderSession(int sessionId, UUID speakerId, StreamPlayout, BooleanSupplier alive, long nowMs)`: `BlockRing ring`, `VirtualPacer pacer`, `Collection<RenderOutput> outputs()` (a concurrent map by output number), `void refresh(@Nullable ClientLevel)`
  - `RenderOutput(OutputKey key)`: every field of today's `RenderStream` except the playout, its clock and its identity; plus `long nextBlock`, `double fade`; `void block(byte[] pcm, float[] scratch, ByteBuffer out, double highLossDb, @Nullable FluidReverb)`
  - `AlSource`: `queue(ByteBuffer)` no longer starts the source; `boolean stopped()`, `int sampleOffset()`, `void sampleOffset(int)`, `void stopAndClear()`, `static void playAll(List<AlSource>)`, `static void pauseAll(List<AlSource>)`
  - `AcousticRenderer.sessions()`, `outputs()`; `heard()` = loudest output per session; `PathView` carries an `OutputKey`

- [ ] **Step 1: Split `RenderStream`.** `RenderSession.refresh` builds the places: with a host kind, one output at the host's position (key 0, axis as today); without, the outputs of `ClientStreamOutputs` through `OutputMatcher`, each with its position, kind, profile and the axis of its block's `FACING`. Volume 0 in another dimension or when the block there is not a `LinkedSpeakerBlock` of that kind. Volume and power come from the host.
- [ ] **Step 2: Schedulers.** Occlusion, reverb, sound view and the selector work on outputs, keyed by `OutputKey`; the budgets do not change. The F3 screen and the sound view label an output `session` when alone, `session.output` otherwise. Stream statistics stay per session.
- [ ] **Step 3: Rendering of a session**, once per step, after `assignSources`:
  1. Each output with a source fills its buffers from `ring.block(nextBlock++)`.
  2. `SessionSync.next`: `START` → every source starts by one `alSourcePlayv`; `RESTART` → all stop, clear, take `restartBlock`, fill and start the same way.
  3. A source not started while others play joins: reference = the started output with the lowest key; read its offset, `SessionSync.join`, queue from that block, set `AL_SAMPLE_OFFSET`, play, read the reference's offset again; if it moved (or its first block changed), stop, set it again, at most 3 attempts. Its `fade` then goes from 0 to 1 in 20 ms.
  4. Gain = output gain × player volume × fade; the rest as today.
  5. No source in the session: `VirtualPacer` pulls `ring.block(ring.next())`, nothing is filtered. When the last source goes, `pacer.resetAfter` its pending blocks.
  A new or released output resets its filters' state. Pausing and resuming act on all sources of a session in one call. Each block is queued at most once per output, and the last started sources of a session are never freed before the others are handled in the same step.
- [ ] **Step 4: Run** `./gradlew build codeQuality </dev/null`. Expected: green. Search `grep -rn "RenderStream" src` → no result.
- [ ] **Step 5: Check the standalone speakers.** Read the diff of the single-output path against `RenderStream`: same filters, same order, same gains, four buffers of 100 ms.
- [ ] **Step 6: Commit** — `git commit -m "Play the outputs of a session in sync"`.

---

### Task 12: Cables on screen

**Files:**
- Create: `client/render/{CableMesh,CableRenderer,PendingCableRenderer}.java`
- Modify: `client/RaveCraftClient.java` (renderers of both block entity types)
- Test: none automatic; `CableCurve` is covered by Task 1

**Interfaces:**
- Consumes: `CableDevice.cables()`, `CableCurve.points`, `ClientPendingCables`.
- Produces: `CableMesh.submit(PoseStack, SubmitNodeCollector, List<Vec> points, int color, BlockAndLightGetter, Vec origin)`.

- [ ] **Step 1: Implement `CableRenderer`**: draws only views with `draws()`; `shouldRenderOffScreen()` true, `getViewDistance()` 64; points computed at extraction and kept in the render state until the view changes; tube of four sides, 1 px wide, through `submitCustomGeometry` with an opaque entity render type, light sampled at each point, colour from the view (the undyed colour of the icon otherwise), a copper plug of 3 × 3 × 2 px at each socket.
- [ ] **Step 2: Implement `PendingCableRenderer`**: for each pending start in the level, the same tube from the socket to the player's hand (the local player's in first person, the model's otherwise), interpolated between ticks, drawn after `LevelExtractionEvents.END_EXTRACTION` as the sound view does.
- [ ] **Step 3: Run** `./gradlew build codeQuality </dev/null`. Expected: green.
- [ ] **Step 4: Commit** — `git commit -m "Draw the hanging cables"`.

---

### Task 13: Final pass

**Files:**
- Modify: `docs/SPEC.md`, `registry/ModCreativeTabs.java` (order check), lang files

- [ ] **Step 1: Creative tab**: molds end with the sheath mold; speakers read portable, party, player, rubber top, molded top, rubber sub, molded sub, grille, tripod, truss, cable. A GameTest `creativeTabOrder` in `LinkedSpeakerGameTest` pins it.
- [ ] **Step 2: Every recipe of § 12** has its GameTest (Tasks 3, 4, 5, 6, 8); every new key exists in both lang files: `python.exe -B` one-liner comparing key sets. Expected: no difference.
- [ ] **Step 3: `docs/SPEC.md`**: fill the PR 2a line with what was delivered and the plan's link; leave it unticked until the in-game check.
- [ ] **Step 4: Run** `./gradlew clean build codeQuality </dev/null`. Expected: green; the jar holds no `art/` file.
- [ ] **Step 5: Commit** — `git commit -m "Describe the linked speakers in the project spec"`.
- [ ] **Step 6: Hand the in-game checklist to the user** (§ 13, « En jeu ») : no echo between two tops 20 blocks apart; a third one plugged mid-track; 8 outputs and more, acoustic effects on and off, game pause, resource reload; two players with a hanging cable; the six speakers compared at 5 and 20 blocks; every model and icon seen in game.
</content>
</invoke>
