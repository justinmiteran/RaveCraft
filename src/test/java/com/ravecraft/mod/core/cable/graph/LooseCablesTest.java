package com.ravecraft.mod.core.cable.graph;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.ravecraft.mod.core.acoustics.Vec;
import com.ravecraft.mod.core.cable.clip.CableDrop;
import com.ravecraft.mod.core.cable.clip.CableSettle;
import com.ravecraft.mod.core.cable.clip.Clip;
import com.ravecraft.mod.core.cable.clip.ClipFace;
import com.ravecraft.mod.core.cable.clip.ClipHit;
import com.ravecraft.mod.core.cable.clip.Lay;
import com.ravecraft.mod.core.cable.clip.LooseCable;
import com.ravecraft.mod.core.cable.clip.Removal;
import com.ravecraft.mod.core.cable.clip.Segment;
import com.ravecraft.mod.core.cable.device.CableEnd;
import com.ravecraft.mod.core.cable.device.Device;
import com.ravecraft.mod.core.cable.device.DevicePos;
import com.ravecraft.mod.core.cable.device.Facing4;
import com.ravecraft.mod.core.cable.device.SocketRef;
import com.ravecraft.mod.core.cable.signal.Signals;
import com.ravecraft.mod.core.speaker.SpeakerKind;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import org.junit.jupiter.api.Test;

class LooseCablesTest {
	private static final CableLimits LIMITS = new CableLimits(12, 3, Segment.MAX_CLIPS);
	private static final int RED = 0xFF0000;
	private final CableGraph graph = new CableGraph();

	private static Device speaker() {
		return Device.speaker(SpeakerKind.BOOKSHELF, Facing4.NORTH);
	}

	private static Device player() {
		return Device.player(Facing4.NORTH, true);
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
		return graph.loose().leave(end(x, socket, speaker()), RED, clips, LIMITS);
	}

	@Test
	void leavingKeepsTheSocketTaken() {
		assertEquals(ConnectResult.CONNECTED, leaveAt(0, 0, List.of(clipAt(0, 0.5, ClipFace.UP))));
		assertEquals(OptionalInt.of(1), graph.freeSocket(at(0)));
		assertEquals(ConnectResult.NO_FREE_SOCKET,
				graph.connect(end(0, 0, speaker()), end(3, 0, speaker()), Segment.NO_COLOR, LIMITS));
		assertEquals(ConnectResult.NO_FREE_SOCKET, leaveAt(0, 0, List.of(clipAt(0, 0.5, ClipFace.UP))));
	}

	@Test
	void aLooseCableCarriesNoSound() {
		graph.connect(end(0, 0, player()), end(2, 0, speaker()), Segment.NO_COLOR, LIMITS);
		leaveAt(2, 1, List.of(clipAt(3, 3.5, ClipFace.UP)));
		assertEquals(Set.of(at(0), at(2)), graph.systems().system(at(2)));
		assertEquals(List.of(at(2)), new Signals(graph).flow(at(0)).speakers());
	}

	@Test
	void leavingWithAnEmptyClipListThrows() {
		assertThrows(IllegalArgumentException.class, () -> leaveAt(0, 0, List.of()));
	}

	@Test
	void leavingTooFarIsRefused() {
		assertEquals(ConnectResult.TOO_FAR, leaveAt(0, 0, List.of(clipAt(13, 13.5, ClipFace.UP))));
		assertTrue(graph.loose().all().isEmpty());
	}

	@Test
	void resumeGivesTheCableBackAndFreesTheSocket() {
		leaveAt(0, 0, List.of(clipAt(1, 1.5, ClipFace.UP)));
		LooseCable cable = graph.loose().at(new SocketRef(at(0), 0)).orElseThrow();
		assertEquals(2, cable.units());
		assertEquals(Optional.of(cable), graph.loose().resume(new SocketRef(at(0), 0)));
		assertTrue(graph.loose().all().isEmpty());
		assertTrue(graph.devices().isEmpty());
		assertTrue(graph.clips().hosts().isEmpty());
		assertEquals(OptionalInt.of(0), graph.freeSocket(at(0)));
	}

	@Test
	void looseClipsAreWatched() {
		Clip clip = clipAt(1, 1.5, ClipFace.UP);
		leaveAt(0, 0, List.of(clip));
		assertEquals(Set.of(clip.host()), graph.clips().hosts());
	}

	@Test
	void aDeviceKeepsItsPlaceWhileItHoldsALooseCable() {
		graph.connect(end(0, 0, player()), end(2, 0, speaker()), Segment.NO_COLOR, LIMITS);
		leaveAt(2, 1, List.of(clipAt(3, 3.5, ClipFace.UP)));
		graph.disconnect(new SocketRef(at(2), 0));
		assertEquals(Set.of(at(2)), graph.devices().keySet());
	}

	@Test
	void restoreKeepsLooseCablesWhoseDeviceIsKnown() {
		LooseCable known = new LooseCable(new SocketRef(at(0), 0), RED, List.of(clipAt(1, 1.5, ClipFace.UP)));
		LooseCable orphan = new LooseCable(new SocketRef(at(5), 0), RED, List.of(clipAt(5, 5.5, ClipFace.UP)));
		CableGraph restored = SavedCables.restore(Map.of(at(0), speaker()), List.of(), List.of(known, orphan));
		assertEquals(List.of(known), List.copyOf(restored.loose().all()));
		assertEquals(Set.of(at(0)), restored.devices().keySet());
	}

	@Test
	void settleConsumesOrRefundsTheDifference() {
		assertEquals(new CableSettle(3, 0), CableSettle.of(2, 5));
		assertEquals(new CableSettle(0, 3), CableSettle.of(5, 2));
		assertEquals(new CableSettle(0, 0), CableSettle.of(4, 4));
	}

	@Test
	void aLooseCableNeedsAClipButNotTooMany() {
		SocketRef socket = new SocketRef(at(0), 0);
		assertThrows(IllegalArgumentException.class, () -> new LooseCable(socket, RED, List.of()));
		List<Clip> many = java.util.Collections.nCopies(Segment.MAX_CLIPS + 1, clipAt(1, 1.5, ClipFace.UP));
		assertThrows(IllegalArgumentException.class, () -> new LooseCable(socket, RED, many));
	}

	private static Lay layFrom(int x, int color, Clip... clips) {
		return new Lay(new SocketRef(at(x), 0), color, List.of(clips));
	}

	private ConnectResult joinFrom(int x, Device device, Lay lay, int looseX) {
		return graph.loose().join(end(x, 0, device), lay, new SocketRef(at(looseX), 0), LIMITS);
	}

	@Test
	void joiningTwoLooseEndsMakesOneCable() {
		Clip ten = clipAt(10, 10.5, ClipFace.UP);
		Clip twenty = clipAt(20, 20.5, ClipFace.UP);
		leaveAt(0, 0, List.of(ten));
		Lay lay = layFrom(30, RED, twenty);
		LooseCable cable = graph.loose().at(new SocketRef(at(0), 0)).orElseThrow();
		assertEquals(ConnectResult.CONNECTED, joinFrom(30, speaker(), lay, 0));
		Segment segment = graph.at(new SocketRef(at(30), 0)).orElseThrow();
		assertEquals(List.of(twenty, ten), segment.clipsFrom(new SocketRef(at(30), 0)));
		assertTrue(graph.loose().all().isEmpty());
		assertEquals(Set.of(at(0), at(30)), graph.devices().keySet());
		assertEquals(new CableSettle(0, 1),
				CableSettle.of(lay.units() + cable.units(), segment.units()));
	}

	@Test
	void joiningTooFarIsRefusedAndChangesNothing() {
		leaveAt(0, 0, List.of(clipAt(10, 10.5, ClipFace.UP)));
		assertEquals(ConnectResult.TOO_FAR, joinFrom(40, speaker(), layFrom(40, RED, clipAt(30, 30.5, ClipFace.UP)), 0));
		assertEquals(1, graph.loose().all().size());
		assertTrue(graph.all().isEmpty());
		assertEquals(Set.of(clipAt(10, 10.5, ClipFace.UP).host()), graph.clips().hosts());
	}

	@Test
	void joiningTwoPlayersIsRefused() {
		graph.loose().leave(end(0, 0, player()), RED, List.of(clipAt(10, 10.5, ClipFace.UP)), LIMITS);
		assertEquals(ConnectResult.TWO_PLAYERS,
				joinFrom(30, player(), layFrom(30, RED, clipAt(20, 20.5, ClipFace.UP)), 0));
		assertEquals(1, graph.loose().all().size());
	}

	@Test
	void joiningWithoutALooseCableIsRefused() {
		assertEquals(ConnectResult.NO_FREE_SOCKET, joinFrom(30, speaker(), layFrom(30, RED), 0));
	}

	@Test
	void joiningRefusesMoreClipsThanTheServerAllows() {
		leaveAt(0, 0, List.of(clipAt(10, 10.5, ClipFace.UP)));
		CableLimits two = new CableLimits(12, 3, 1);
		ConnectResult result = graph.loose().join(end(30, 0, speaker()), layFrom(30, RED, clipAt(20, 20.5, ClipFace.UP)),
				new SocketRef(at(0), 0), two);
		assertEquals(ConnectResult.TOO_MANY_CLIPS, result);
		assertEquals(1, graph.loose().all().size());
	}

	@Test
	void joinUsesTheStoredDeviceOfTheLooseEnd() {
		LooseCable cable = new LooseCable(new SocketRef(at(0), 0), RED, List.of(clipAt(10, 10.5, ClipFace.UP)));
		CableGraph restored = SavedCables.restore(Map.of(at(0), speaker()), List.of(), List.of(cable));
		ConnectResult result = restored.loose().join(end(20, 0, speaker()), layFrom(20, RED), new SocketRef(at(0), 0), LIMITS);
		assertEquals(ConnectResult.CONNECTED, result);
		assertEquals(1, restored.all().size());
	}

	@Test
	void removingADeviceLeavesLooseEndsOnTheOtherSide() {
		List<Clip> clips = List.of(clipAt(10, 10.5, ClipFace.UP), clipAt(20, 20.5, ClipFace.UP));
		graph.connect(end(0, 0, speaker()), end(30, 0, speaker()), RED, clips, LIMITS);
		Removal removal = graph.moves().remove(at(30));
		assertEquals(List.of(new LooseCable(new SocketRef(at(0), 0), RED, clips)), removal.left());
		assertTrue(removal.drops().isEmpty());
		assertEquals(removal.left(), List.copyOf(graph.loose().all()));
		assertTrue(graph.all().isEmpty());
		assertEquals(Set.of(at(0)), graph.devices().keySet());
	}

	@Test
	void removingADeviceDropsItsLooseCables() {
		leaveAt(0, 0, List.of(clipAt(1, 1.5, ClipFace.UP)));
		graph.loose().leave(end(0, 1, speaker()), Segment.NO_COLOR, List.of(clipAt(2, 2.5, ClipFace.UP)), LIMITS);
		Removal removal = graph.moves().remove(at(0));
		assertEquals(List.of(new CableDrop(RED, 2), new CableDrop(Segment.NO_COLOR, 2)), removal.drops());
		assertTrue(removal.left().isEmpty());
		assertTrue(graph.devices().isEmpty());
		assertTrue(graph.loose().all().isEmpty());
		assertTrue(graph.clips().hosts().isEmpty());
	}

	@Test
	void movingADeviceCarriesItsLooseCable() {
		Clip clip = clipAt(1, 1.5, ClipFace.UP);
		leaveAt(0, 0, List.of(clip));
		DevicePos up = new DevicePos(0, 1, 0);
		assertTrue(graph.moves().canMove(at(0), up, LIMITS));
		graph.moves().move(at(0), up);
		assertEquals(Optional.empty(), graph.loose().at(new SocketRef(at(0), 0)));
		assertEquals(List.of(clip), graph.loose().at(new SocketRef(up, 0)).orElseThrow().clips());
		assertEquals(Set.of(up), graph.devices().keySet());
	}

	@Test
	void aMoveThatStretchesTheFirstLooseSpanIsRefused() {
		leaveAt(0, 0, List.of(clipAt(10, 10.5, ClipFace.UP)));
		assertTrue(!graph.moves().canMove(at(0), at(-5), LIMITS));
		assertTrue(graph.moves().canMove(at(0), at(5), LIMITS));
	}

	@Test
	void pickingAnOutOfRangeClipThrows() {
		leaveAt(0, 0, List.of(clipAt(1, 1.5, ClipFace.UP)));
		SocketRef socket = new SocketRef(at(0), 0);
		assertThrows(IllegalArgumentException.class, () -> graph.clips().pick(new ClipHit(socket, 1, true)));
		assertThrows(IllegalArgumentException.class, () -> graph.clips().pick(new ClipHit(socket, -1, true)));
		assertEquals(1, graph.loose().all().size());
	}

	@Test
	void pickingNeedsTheFirstSocketOfACompleteCable() {
		graph.connect(end(0, 0, speaker()), end(4, 0, speaker()), RED, List.of(clipAt(2, 2.5, ClipFace.UP)), LIMITS);
		SocketRef a = new SocketRef(at(0), 0);
		SocketRef b = new SocketRef(at(4), 0);
		assertThrows(IllegalArgumentException.class, () -> graph.clips().pick(new ClipHit(b, 0, false)));
		assertThrows(IllegalArgumentException.class, () -> graph.clips().pick(new ClipHit(a, 3, false)));
		assertEquals(1, graph.all().size());
	}

	@Test
	void removingTheFirstEndOfAClippedCableReversesItsClips() {
		Clip ten = clipAt(10, 10.5, ClipFace.UP);
		Clip twenty = clipAt(20, 20.5, ClipFace.UP);
		graph.connect(end(0, 0, speaker()), end(30, 0, speaker()), RED, List.of(ten, twenty), CableLimits.DEFAULT);
		Removal removal = graph.moves().remove(at(0));
		assertEquals(List.of(new LooseCable(new SocketRef(at(30), 0), RED, List.of(twenty, ten))), removal.left());
		assertTrue(removal.drops().isEmpty());
	}

	@Test
	void restoreSkipsALooseCableWhoseSocketIsTaken() {
		Segment segment = new Segment(new SocketRef(at(0), 0), new SocketRef(at(2), 0), RED, List.of());
		LooseCable taken = new LooseCable(new SocketRef(at(0), 0), RED, List.of(clipAt(1, 1.5, ClipFace.UP)));
		LooseCable free = new LooseCable(new SocketRef(at(2), 1), RED, List.of(clipAt(3, 3.5, ClipFace.UP)));
		CableGraph restored = SavedCables.restore(Map.of(at(0), speaker(), at(2), speaker()), List.of(segment),
				List.of(taken, free));
		assertEquals(List.of(free), List.copyOf(restored.loose().all()));
		assertEquals(1, restored.all().size());
	}

	@Test
	void joiningFromAnotherSocketThanTheLayThrows() {
		leaveAt(0, 0, List.of(clipAt(10, 10.5, ClipFace.UP)));
		Lay lay = layFrom(30, RED, clipAt(20, 20.5, ClipFace.UP));
		assertThrows(IllegalArgumentException.class, () -> joinFrom(31, speaker(), lay, 0));
		assertEquals(1, graph.loose().all().size());
	}
}
