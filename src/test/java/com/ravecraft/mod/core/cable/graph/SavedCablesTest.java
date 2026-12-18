package com.ravecraft.mod.core.cable.graph;

import static com.ravecraft.mod.core.cable.graph.CableGraphTest.at;
import static com.ravecraft.mod.core.cable.graph.CableGraphTest.player;
import static com.ravecraft.mod.core.cable.graph.CableGraphTest.speaker;
import static org.junit.jupiter.api.Assertions.assertEquals;

import com.ravecraft.mod.core.cable.clip.Segment;
import com.ravecraft.mod.core.cable.device.SocketRef;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class SavedCablesTest {
	@Test
	void restoreDropsBrokenSegments() {
		Segment good = new Segment(new SocketRef(at(0), 0), new SocketRef(at(2), 0), 0xFF0000);
		Segment sameSocket = new Segment(new SocketRef(at(0), 0), new SocketRef(at(4), 0), 0);
		Segment noDevice = new Segment(new SocketRef(at(2), 1), new SocketRef(at(9), 0), 0);
		CableGraph restored = SavedCables.restore(Map.of(at(0), player(), at(2), speaker(), at(4), speaker()),
				List.of(good, sameSocket, noDevice));
		assertEquals(List.of(good), List.copyOf(restored.all()));
		assertEquals(Set.of(at(0), at(2)), restored.devices().keySet());
	}
}
