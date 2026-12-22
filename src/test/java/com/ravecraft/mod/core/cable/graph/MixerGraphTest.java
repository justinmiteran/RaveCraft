package com.ravecraft.mod.core.cable.graph;

import static com.ravecraft.mod.core.cable.graph.CableGraphTest.LIMITS;
import static com.ravecraft.mod.core.cable.graph.CableGraphTest.at;
import static com.ravecraft.mod.core.cable.graph.CableGraphTest.clipAt;
import static com.ravecraft.mod.core.cable.graph.CableGraphTest.end;
import static com.ravecraft.mod.core.cable.graph.CableGraphTest.speaker;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.ravecraft.mod.core.cable.clip.ClipFace;
import com.ravecraft.mod.core.cable.clip.Removal;
import com.ravecraft.mod.core.cable.clip.Segment;
import com.ravecraft.mod.core.cable.device.Device;
import com.ravecraft.mod.core.cable.device.Facing4;
import com.ravecraft.mod.core.cable.device.MixerModel;
import com.ravecraft.mod.core.cable.device.SocketRef;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import org.junit.jupiter.api.Test;

/** Mixers face north: the block with the lowest x of a row is the Master. */
class MixerGraphTest {
	private static final Device MIXER = Device.mixer(MixerModel.ANALOG, Facing4.NORTH);
	private final CableGraph graph = new CableGraph();

	@Test
	void aMixerStaysWithoutCables() {
		graph.place(at(0), MIXER);
		graph.connect(end(0, 5, MIXER), end(3, 0, speaker()), Segment.NO_COLOR, LIMITS);
		graph.disconnect(new SocketRef(at(0), 5));
		assertEquals(Optional.of(MIXER), graph.device(at(0)));
	}

	@Test
	void twoBlocksOfOneTableAreOneDevice() {
		graph.place(at(0), MIXER);
		graph.place(at(1), MIXER);
		assertEquals(ConnectResult.SAME_DEVICE, graph.connect(end(0, 5, MIXER), end(1, 0, MIXER), Segment.NO_COLOR, LIMITS));
		assertTrue(graph.all().isEmpty());
	}

	@Test
	void restoreKeepsMixersWithoutCables() {
		CableGraph restored = SavedCables.restore(Map.of(at(0), MIXER, at(1), MIXER), List.of());
		assertEquals(List.of(at(1), at(0)), restored.systems().table(at(0)).orElseThrow().blocks());
	}

	@Test
	void removingAMixerForgetsIt() {
		graph.place(at(0), MIXER);
		graph.moves().remove(at(0));
		assertEquals(Optional.empty(), graph.device(at(0)));
	}

	@Test
	void releaseDropsAnUnclippedCable() {
		graph.place(at(0), MIXER);
		graph.connect(end(0, 5, MIXER), end(3, 0, speaker()), Segment.NO_COLOR, LIMITS);
		Removal removal = graph.moves().release(new SocketRef(at(0), 5));
		assertEquals(1, removal.drops().size());
		assertTrue(graph.at(new SocketRef(at(0), 5)).isEmpty());
		assertEquals(Optional.of(MIXER), graph.device(at(0)));
	}

	@Test
	void releaseLeavesAClippedCableHanging() {
		graph.place(at(0), MIXER);
		graph.connect(end(0, 5, MIXER), end(20, 0, speaker()), Segment.NO_COLOR,
				List.of(clipAt(10, 10.5, ClipFace.UP)), LIMITS);
		Removal removal = graph.moves().release(new SocketRef(at(0), 5));
		assertEquals(List.of(), removal.drops());
		assertEquals(1, removal.left().size());
		assertTrue(graph.loose().at(new SocketRef(at(20), 0)).isPresent());
	}

	@Test
	void freeSocketSkipsInactiveMixerSockets() {
		graph.place(at(1), MIXER);
		graph.place(at(0), MIXER);
		for (int socket : new int[] {0, 1, 4}) {
			graph.connect(end(0, socket, MIXER), end(3 + socket, 0, speaker()), Segment.NO_COLOR, LIMITS);
		}
		assertEquals(OptionalInt.of(5), graph.freeSocket(at(0)));
		assertEquals(OptionalInt.of(0), graph.freeSocket(at(1)));
	}
}
