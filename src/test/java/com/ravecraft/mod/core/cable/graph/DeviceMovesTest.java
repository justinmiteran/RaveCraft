package com.ravecraft.mod.core.cable.graph;

import static com.ravecraft.mod.core.cable.graph.CableGraphTest.LIMITS;
import static com.ravecraft.mod.core.cable.graph.CableGraphTest.at;
import static com.ravecraft.mod.core.cable.graph.CableGraphTest.clipAt;
import static com.ravecraft.mod.core.cable.graph.CableGraphTest.end;
import static com.ravecraft.mod.core.cable.graph.CableGraphTest.player;
import static com.ravecraft.mod.core.cable.graph.CableGraphTest.speaker;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.ravecraft.mod.core.cable.clip.CableDrop;
import com.ravecraft.mod.core.cable.clip.Clip;
import com.ravecraft.mod.core.cable.clip.ClipFace;
import com.ravecraft.mod.core.cable.clip.Removal;
import com.ravecraft.mod.core.cable.clip.Segment;
import com.ravecraft.mod.core.cable.device.Device;
import com.ravecraft.mod.core.cable.device.DevicePos;
import com.ravecraft.mod.core.cable.device.SocketRef;
import com.ravecraft.mod.core.cable.signal.Signals;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class DeviceMovesTest {
	private final CableGraph graph = new CableGraph();

	private ConnectResult link(int x0, int s0, Device d0, int x1, int s1, Device d1) {
		return graph.connect(end(x0, s0, d0), end(x1, s1, d1), Segment.NO_COLOR, LIMITS);
	}

	/** Player at 0, tops at 2 and 4 on its output 0. */
	private void chain() {
		link(0, 0, player(), 2, 0, speaker());
		link(2, 1, speaker(), 4, 0, speaker());
	}

	private ConnectResult linkClipped(int x0, int x1, List<Clip> clips) {
		return graph.connect(end(x0, 0, speaker()), end(x1, 0, speaker()), Segment.NO_COLOR, clips, LIMITS);
	}

	@Test
	void canMoveMeasuresOnlyTheSpansTouchingTheDevice() {
		linkClipped(0, 20, List.of(clipAt(10, 10.5, ClipFace.UP)));
		assertTrue(graph.moves().canMove(at(20), new DevicePos(20, 1, 0), LIMITS));
		assertFalse(graph.moves().canMove(at(20), at(23), LIMITS));
	}

	@Test
	void removingOneEndFreesTheOther() {
		chain();
		Removal removal = graph.moves().remove(at(2));
		assertEquals(List.of(new CableDrop(Segment.NO_COLOR, 1), new CableDrop(Segment.NO_COLOR, 1)), removal.drops());
		assertTrue(removal.left().isEmpty());
		assertEquals(List.of(), graph.moves().remove(at(2)).drops());
		assertTrue(graph.all().isEmpty());
		assertEquals(ConnectResult.CONNECTED, link(0, 0, player(), 4, 0, speaker()));
	}

	@Test
	void movingKeepsTheCablesAndTheirOrder() {
		chain();
		DevicePos up = new DevicePos(2, 1, 0);
		assertTrue(graph.moves().canMove(at(2), up, LIMITS));
		graph.moves().move(at(2), up);
		assertEquals(List.of(up, at(4)), new Signals(graph).flow(at(0)).output(0));
	}

	@Test
	void aSocketMovesWithItsCable() {
		link(0, 0, speaker(), 2, 0, speaker());
		graph.place(at(3), speaker());
		assertTrue(graph.moves().moveSocket(new SocketRef(at(2), 0), new SocketRef(at(3), 1), LIMITS));
		assertEquals(Optional.of(new Segment(new SocketRef(at(3), 1), new SocketRef(at(0), 0), Segment.NO_COLOR)),
				graph.at(new SocketRef(at(0), 0)));
		assertTrue(graph.at(new SocketRef(at(2), 0)).isEmpty());
	}

	@Test
	void aSocketMoveThatStretchesACableTooFarIsRefused() {
		link(0, 0, speaker(), 12, 0, speaker());
		graph.place(at(13), speaker());
		assertFalse(graph.moves().moveSocket(new SocketRef(at(12), 0), new SocketRef(at(13), 0), LIMITS));
		assertTrue(graph.at(new SocketRef(at(12), 0)).isPresent());
	}

	@Test
	void aMoveThatStretchesACableTooFarIsRefused() {
		link(0, 0, speaker(), 12, 0, speaker());
		assertFalse(graph.moves().canMove(at(12), new DevicePos(12, 1, 0), LIMITS));
	}

	@Test
	void aShorterMoveIsAcceptedOverTheLimit() {
		graph.connect(end(0, 0, speaker()), end(12, 0, speaker()), Segment.NO_COLOR, LIMITS);
		assertTrue(graph.moves().canMove(at(12), at(11), new CableLimits(4, 3, Segment.MAX_CLIPS)));
	}
}
