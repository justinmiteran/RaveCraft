package com.ravecraft.mod.core.cable;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.ravecraft.mod.core.acoustics.Vec;
import com.ravecraft.mod.core.speaker.SpeakerKind;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;

class CableGraphTest {
	private static final CableLimits LIMITS = new CableLimits(12, 3, Segment.MAX_CLIPS);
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

	private static Clip clipAt(int hostX, double x, ClipFace face) {
		return new Clip(new DevicePos(hostX, 0, 1), face, new Vec(x, 0.5, 0.5));
	}

	private ConnectResult linkClipped(int x0, int x1, List<Clip> clips) {
		return graph.connect(end(x0, 0, top()), end(x1, 0, top()), Segment.NO_COLOR, clips, LIMITS);
	}

	@Test
	void aClipLetsACableReachTwiceAsFar() {
		assertEquals(ConnectResult.CONNECTED, linkClipped(0, 20, List.of(clipAt(10, 10.5, ClipFace.UP))));
	}

	@Test
	void aSpanOverTheLimitIsRefused() {
		assertEquals(ConnectResult.TOO_FAR, linkClipped(0, 20, List.of(clipAt(13, 13.5, ClipFace.UP))));
		assertTrue(graph.all().isEmpty());
	}

	@Test
	void losingAClipTightensWhenTheSpanFits() {
		linkClipped(0, 10, List.of(clipAt(5, 5.5, ClipFace.UP)));
		assertEquals(Set.of(new DevicePos(5, 0, 1)), graph.clipHosts());
		List<ClipLoss> losses = graph.loseClipsAt(new DevicePos(5, 0, 1), face -> true, LIMITS);
		assertEquals(1, losses.size());
		assertEquals(1, losses.get(0).dropped());
		assertEquals(List.of(at(0), at(10)), losses.get(0).ends());
		assertEquals(List.of(), graph.at(new SocketRef(at(0), 0)).orElseThrow().clips());
		assertTrue(graph.clipHosts().isEmpty());
	}

	@Test
	void losingAClipUnplugsWhenTheSpanIsTooLong() {
		linkClipped(0, 20, List.of(clipAt(10, 10.5, ClipFace.UP)));
		List<ClipLoss> losses = graph.loseClipsAt(new DevicePos(10, 0, 1), face -> true, LIMITS);
		assertEquals(1, losses.size());
		assertEquals(2, losses.get(0).dropped());
		assertEquals(Optional.empty(), graph.at(new SocketRef(at(0), 0)));
		assertEquals(Optional.empty(), graph.device(at(0)));
		assertEquals(Optional.empty(), graph.device(at(20)));
		assertTrue(graph.clipHosts().isEmpty());
	}

	@Test
	void twoCablesClippedToOneBlockAreJudgedApart() {
		DevicePos host = new DevicePos(10, 0, 1);
		linkClipped(0, 20, List.of(clipAt(10, 10.5, ClipFace.UP)));
		graph.connect(end(8, 0, top()), end(14, 0, top()), Segment.NO_COLOR,
				List.of(clipAt(10, 10.5, ClipFace.UP)), LIMITS);
		List<ClipLoss> losses = graph.loseClipsAt(host, face -> true, LIMITS);
		assertEquals(2, losses.size());
		assertEquals(1, losses.stream().filter(loss -> loss.dropped() == 1).count());
		assertEquals(1, losses.stream().filter(loss -> loss.dropped() == 2).count());
	}

	@Test
	void onlyClipsOnLostFacesAreRemoved() {
		DevicePos host = new DevicePos(10, 0, 1);
		linkClipped(0, 20, List.of(clipAt(10, 10.5, ClipFace.UP), clipAt(10, 10.6, ClipFace.NORTH)));
		List<ClipLoss> losses = graph.loseClipsAt(host, face -> face == ClipFace.NORTH, LIMITS);
		assertEquals(1, losses.get(0).dropped());
		assertEquals(List.of(ClipFace.UP),
				graph.at(new SocketRef(at(0), 0)).orElseThrow().clips().stream().map(Clip::face).toList());
		assertEquals(Set.of(host), graph.clipHosts());
	}

	@Test
	void canMoveMeasuresOnlyTheSpansTouchingTheDevice() {
		linkClipped(0, 20, List.of(clipAt(10, 10.5, ClipFace.UP)));
		assertTrue(graph.canMove(at(20), new DevicePos(20, 1, 0), LIMITS));
		assertFalse(graph.canMove(at(20), at(23), LIMITS));
	}

	@Test
	void clipsFromReadsBackwardsFromB() {
		Clip first = clipAt(1, 1.5, ClipFace.UP);
		Clip second = clipAt(2, 2.5, ClipFace.UP);
		SocketRef a = new SocketRef(at(0), 0);
		SocketRef b = new SocketRef(at(4), 0);
		Segment segment = new Segment(a, b, Segment.NO_COLOR, List.of(first, second));
		assertEquals(List.of(first, second), segment.clipsFrom(a));
		assertEquals(List.of(second, first), segment.clipsFrom(b));
	}

	@Test
	void moreThan32ClipsAreRejected() {
		List<Clip> clips = Collections.nCopies(Segment.MAX_CLIPS + 1, clipAt(1, 1.5, ClipFace.UP));
		SocketRef a = new SocketRef(at(0), 0);
		SocketRef b = new SocketRef(at(4), 0);
		assertThrows(IllegalArgumentException.class, () -> new Segment(a, b, Segment.NO_COLOR, clips));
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
		Removal removal = graph.remove(at(2));
		assertEquals(List.of(new CableDrop(Segment.NO_COLOR, 1), new CableDrop(Segment.NO_COLOR, 1)), removal.drops());
		assertTrue(removal.left().isEmpty());
		assertEquals(List.of(), graph.remove(at(2)).drops());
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
		assertTrue(graph.canMove(at(12), at(11), new CableLimits(4, 3, Segment.MAX_CLIPS)));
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
