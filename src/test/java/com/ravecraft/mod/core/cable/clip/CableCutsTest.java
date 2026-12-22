package com.ravecraft.mod.core.cable.clip;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.ravecraft.mod.core.Pixels;
import com.ravecraft.mod.core.acoustics.Vec;
import com.ravecraft.mod.core.cable.device.CableEnd;
import com.ravecraft.mod.core.cable.device.Device;
import com.ravecraft.mod.core.cable.device.DevicePos;
import com.ravecraft.mod.core.cable.device.Facing4;
import com.ravecraft.mod.core.cable.device.SocketRef;
import com.ravecraft.mod.core.cable.graph.CableGraph;
import com.ravecraft.mod.core.cable.graph.CableLimits;
import com.ravecraft.mod.core.cable.graph.ConnectResult;
import com.ravecraft.mod.core.speaker.SpeakerKind;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class CableCutsTest {
	private static final CableLimits LIMITS = new CableLimits(12, 3, Segment.MAX_CLIPS);
	private static final int RED = 0xFF0000;
	private static final double THREE_PIXELS = Pixels.of(3);
	private final CableGraph graph = new CableGraph();

	private static Device speaker() {
		return Device.speaker(SpeakerKind.RUBBER_TOP, Facing4.NORTH);
	}

	private static DevicePos at(int x) {
		return new DevicePos(x, 0, 0);
	}

	private static SocketRef socket(int x) {
		return new SocketRef(at(x), 0);
	}

	private static CableEnd end(int x) {
		return new CableEnd(socket(x), speaker());
	}

	private static Clip clipAt(int hostX, double x, ClipFace face) {
		return new Clip(new DevicePos(hostX, 0, 1), face, new Vec(x, 0.5, 0.5));
	}

	private static Clip clipAt(int x) {
		return clipAt(x, x + 0.5, ClipFace.UP);
	}

	private static List<Clip> clips(int... xs) {
		return Arrays.stream(xs).mapToObj(CableCutsTest::clipAt).toList();
	}

	private Segment lay(int x0, int x1, List<Clip> clips) {
		assertEquals(ConnectResult.CONNECTED, graph.connect(end(x0), end(x1), RED, clips, LIMITS));
		return graph.at(socket(x0)).orElseThrow();
	}

	private int worldUnits() {
		return graph.all().stream().mapToInt(Segment::units).sum() + graph.loose().all().stream().mapToInt(LooseCable::units).sum();
	}

	private List<ClipLoss> lose(int hostX) {
		return graph.clips().loseAt(new DevicePos(hostX, 0, 1), face -> true, LIMITS);
	}

	@Test
	void pickingTheMiddleClipSendsTheShorterSideToTheHand() {
		Segment segment = lay(0, 40, clips(8, 16, 24, 32));
		Cut cut = graph.clips().pick(new ClipHit(segment.a(), 2, false));
		assertEquals(socket(40), cut.hand().start());
		assertEquals(clips(32), cut.hand().clips());
		LooseCable left = cut.left().orElseThrow();
		assertEquals(socket(0), left.socket());
		assertEquals(clips(8, 16), left.clips());
		assertEquals(0, cut.refund());
		assertEquals(5, segment.units());
		assertEquals(5, cut.hand().units() + left.units());
		assertEquals(Optional.of(left), graph.loose().at(socket(0)));
		assertTrue(graph.all().isEmpty());
	}

	@Test
	void aTieSendsSideAToTheHand() {
		Segment segment = lay(0, 40, clips(10, 20, 30));
		Cut cut = graph.clips().pick(new ClipHit(segment.a(), 1, false));
		assertEquals(socket(0), cut.hand().start());
		assertEquals(clips(10), cut.hand().clips());
		LooseCable left = cut.left().orElseThrow();
		assertEquals(socket(40), left.socket());
		assertEquals(clips(30), left.clips());
	}

	@Test
	void pickingTheOnlyClipUnplugsTheOtherSide() {
		Segment segment = lay(0, 20, clips(10));
		Cut cut = graph.clips().pick(new ClipHit(segment.a(), 0, false));
		assertEquals(socket(0), cut.hand().start());
		assertEquals(List.of(), cut.hand().clips());
		assertEquals(Optional.empty(), cut.left());
		assertEquals(1, cut.refund());
		assertEquals(segment.units(), cut.hand().units() + cut.refund());
		assertTrue(graph.all().isEmpty());
		assertTrue(graph.loose().all().isEmpty());
		assertTrue(graph.devices().isEmpty());
	}

	@Test
	void rewindingALooseCableGivesBackTheClipsToTheEnd() {
		graph.loose().leave(end(0), RED, clips(10, 20, 30), LIMITS);
		Cut cut = graph.clips().pick(new ClipHit(socket(0), 1, true));
		assertEquals(socket(0), cut.hand().start());
		assertEquals(clips(10), cut.hand().clips());
		assertEquals(Optional.empty(), cut.left());
		assertEquals(2, cut.refund());
		assertEquals(4, cut.hand().units() + cut.refund());
		assertTrue(graph.loose().all().isEmpty());
		assertTrue(graph.devices().isEmpty());
	}

	@Test
	void rewindingTheFirstClipRestartsFromTheSocket() {
		graph.loose().leave(end(0), RED, clips(10, 20, 30), LIMITS);
		Cut cut = graph.clips().pick(new ClipHit(socket(0), 0, true));
		assertEquals(List.of(), cut.hand().clips());
		assertEquals(3, cut.refund());
	}

	@Test
	void losingAClipThatFitsTightens() {
		Segment segment = lay(0, 10, clips(5));
		List<ClipLoss> losses = lose(5);
		assertEquals(1, losses.size());
		assertEquals(1, losses.get(0).dropped());
		assertEquals(List.of(at(0), at(10)), losses.get(0).ends());
		assertEquals(RED, losses.get(0).color());
		assertEquals(Optional.of(new Segment(segment.a(), segment.b(), RED, List.of())), graph.at(socket(0)));
	}

	@Test
	void losingAClipTooFarSplitsInTwoLooseCables() {
		lay(0, 40, clips(10, 20, 30));
		List<ClipLoss> losses = lose(20);
		assertEquals(0, losses.get(0).dropped());
		assertTrue(graph.all().isEmpty());
		assertEquals(clips(10), graph.loose().at(socket(0)).orElseThrow().clips());
		assertEquals(clips(30), graph.loose().at(socket(40)).orElseThrow().clips());
	}

	@Test
	void losingTheFirstClipOfALongCableUnplugsSideA() {
		lay(0, 40, clips(10, 20, 30));
		List<ClipLoss> losses = lose(10);
		assertEquals(1, losses.get(0).dropped());
		assertTrue(graph.all().isEmpty());
		assertEquals(Optional.empty(), graph.loose().at(socket(0)));
		assertEquals(clips(30, 20), graph.loose().at(socket(40)).orElseThrow().clips());
		assertEquals(Optional.empty(), graph.device(at(0)));
	}

	@Test
	void losingTheOnlyClipOfALongCableDropsEverything() {
		lay(0, 20, clips(10));
		assertEquals(2, lose(10).get(0).dropped());
		assertEquals(0, worldUnits());
		assertTrue(graph.devices().isEmpty());
	}

	@Test
	void losingTwoClipsOfOneBlockKeepsTheOuterPieces() {
		List<Clip> held = List.of(clipAt(10), clipAt(20, 19.9, ClipFace.WEST), clipAt(20, 20.1, ClipFace.EAST),
				clipAt(30));
		lay(0, 40, held);
		List<ClipLoss> losses = lose(20);
		assertEquals(1, losses.get(0).dropped());
		assertEquals(clips(10), graph.loose().at(socket(0)).orElseThrow().clips());
		assertEquals(clips(30), graph.loose().at(socket(40)).orElseThrow().clips());
		assertEquals(5, worldUnits() + losses.get(0).dropped());
	}

	@Test
	void aLooseCableLosingItsEndKeepsTheDeviceSide() {
		graph.loose().leave(end(0), RED, clips(10, 20), LIMITS);
		List<ClipLoss> losses = lose(20);
		assertEquals(1, losses.get(0).dropped());
		assertEquals(List.of(at(0)), losses.get(0).ends());
		assertEquals(clips(10), graph.loose().at(socket(0)).orElseThrow().clips());
	}

	@Test
	void aLooseCableLosingAFarClipDropsTheRest() {
		graph.loose().leave(end(0), RED, clips(10, 20), LIMITS);
		List<ClipLoss> losses = lose(10);
		assertEquals(3, losses.get(0).dropped());
		assertTrue(graph.loose().all().isEmpty());
		assertTrue(graph.devices().isEmpty());
	}

	@Test
	void clipAtFindsTheNearestClipWithinThreePixels() {
		Segment segment = lay(0, 20, clips(10));
		DevicePos host = new DevicePos(10, 0, 1);
		Vec spot = clipAt(10).spot();
		Optional<ClipHit> found = graph.clips().at(host, ClipFace.UP, new Vec(spot.x() + Pixels.of(2), spot.y(), spot.z()),
				THREE_PIXELS);
		assertEquals(Optional.of(new ClipHit(segment.a(), 0, false)), found);
		assertEquals(Optional.empty(),
				graph.clips().at(host, ClipFace.UP, new Vec(spot.x() + Pixels.of(4), spot.y(), spot.z()), THREE_PIXELS));
		assertEquals(Optional.empty(), graph.clips().at(host, ClipFace.DOWN, spot, THREE_PIXELS));
	}

	@Test
	void clipAtFindsALooseClip() {
		graph.loose().leave(end(0), RED, clips(10), LIMITS);
		assertEquals(Optional.of(new ClipHit(socket(0), 0, true)),
				graph.clips().at(new DevicePos(10, 0, 1), ClipFace.UP, clipAt(10).spot(), THREE_PIXELS));
	}
}
