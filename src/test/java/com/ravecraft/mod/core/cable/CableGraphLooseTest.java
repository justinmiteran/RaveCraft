package com.ravecraft.mod.core.cable;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.ravecraft.mod.core.acoustics.Vec;
import com.ravecraft.mod.core.speaker.SpeakerKind;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import org.junit.jupiter.api.Test;

class CableGraphLooseTest {
	private static final CableLimits LIMITS = new CableLimits(12, 3, Segment.MAX_CLIPS);
	private static final int RED = 0xFF0000;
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

	private static Clip clipAt(int hostX, double x, ClipFace face) {
		return new Clip(new DevicePos(hostX, 0, 1), face, new Vec(x, 0.5, 0.5));
	}

	private ConnectResult leaveAt(int x, int socket, List<Clip> clips) {
		return graph.leave(end(x, socket, top()), RED, clips, LIMITS);
	}

	@Test
	void leavingKeepsTheSocketTaken() {
		assertEquals(ConnectResult.CONNECTED, leaveAt(0, 0, List.of(clipAt(0, 0.5, ClipFace.UP))));
		assertEquals(OptionalInt.of(1), graph.freeSocket(at(0)));
		assertEquals(ConnectResult.NO_FREE_SOCKET,
				graph.connect(end(0, 0, top()), end(3, 0, top()), Segment.NO_COLOR, LIMITS));
		assertEquals(ConnectResult.NO_FREE_SOCKET, leaveAt(0, 0, List.of(clipAt(0, 0.5, ClipFace.UP))));
	}

	@Test
	void aLooseCableCarriesNoSound() {
		graph.connect(end(0, 0, player()), end(2, 0, top()), Segment.NO_COLOR, LIMITS);
		leaveAt(2, 1, List.of(clipAt(3, 3.5, ClipFace.UP)));
		assertEquals(Set.of(at(0), at(2)), graph.system(at(2)));
		assertEquals(List.of(at(2)), graph.speakers(at(0)));
	}

	@Test
	void leavingWithAnEmptyClipListThrows() {
		assertThrows(IllegalArgumentException.class, () -> leaveAt(0, 0, List.of()));
	}

	@Test
	void leavingTooFarIsRefused() {
		assertEquals(ConnectResult.TOO_FAR, leaveAt(0, 0, List.of(clipAt(13, 13.5, ClipFace.UP))));
		assertTrue(graph.allLoose().isEmpty());
	}

	@Test
	void resumeGivesTheCableBackAndFreesTheSocket() {
		leaveAt(0, 0, List.of(clipAt(1, 1.5, ClipFace.UP)));
		LooseCable cable = graph.loose(new SocketRef(at(0), 0)).orElseThrow();
		assertEquals(2, cable.units());
		assertEquals(Optional.of(cable), graph.resume(new SocketRef(at(0), 0)));
		assertTrue(graph.allLoose().isEmpty());
		assertTrue(graph.devices().isEmpty());
		assertTrue(graph.clipHosts().isEmpty());
		assertEquals(OptionalInt.of(0), graph.freeSocket(at(0)));
	}

	@Test
	void looseClipsAreWatched() {
		Clip clip = clipAt(1, 1.5, ClipFace.UP);
		leaveAt(0, 0, List.of(clip));
		assertEquals(Set.of(clip.host()), graph.clipHosts());
	}

	@Test
	void aDeviceKeepsItsPlaceWhileItHoldsALooseCable() {
		graph.connect(end(0, 0, player()), end(2, 0, top()), Segment.NO_COLOR, LIMITS);
		leaveAt(2, 1, List.of(clipAt(3, 3.5, ClipFace.UP)));
		graph.disconnect(new SocketRef(at(2), 0));
		assertEquals(Set.of(at(2)), graph.devices().keySet());
	}

	@Test
	void restoreKeepsLooseCablesWhoseDeviceIsKnown() {
		LooseCable known = new LooseCable(new SocketRef(at(0), 0), RED, List.of(clipAt(1, 1.5, ClipFace.UP)));
		LooseCable orphan = new LooseCable(new SocketRef(at(5), 0), RED, List.of(clipAt(5, 5.5, ClipFace.UP)));
		CableGraph restored = CableGraph.restore(Map.of(at(0), top()), List.of(), List.of(known, orphan));
		assertEquals(List.of(known), List.copyOf(restored.allLoose()));
		assertEquals(Set.of(at(0)), restored.devices().keySet());
	}

	@Test
	void settleConsumesOrRefundsTheDifference() {
		assertEquals(new CableUnits.Settle(3, 0), CableUnits.settle(2, 5));
		assertEquals(new CableUnits.Settle(0, 3), CableUnits.settle(5, 2));
		assertEquals(new CableUnits.Settle(0, 0), CableUnits.settle(4, 4));
	}

	@Test
	void aLooseCableNeedsAClipButNotTooMany() {
		SocketRef socket = new SocketRef(at(0), 0);
		assertThrows(IllegalArgumentException.class, () -> new LooseCable(socket, RED, List.of()));
		List<Clip> many = java.util.Collections.nCopies(Segment.MAX_CLIPS + 1, clipAt(1, 1.5, ClipFace.UP));
		assertThrows(IllegalArgumentException.class, () -> new LooseCable(socket, RED, many));
	}
}
