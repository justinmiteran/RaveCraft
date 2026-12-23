package com.ravecraft.mod.core.cable.signal;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.ravecraft.mod.core.cable.clip.Segment;
import com.ravecraft.mod.core.cable.device.Device;
import com.ravecraft.mod.core.cable.device.DevicePos;
import com.ravecraft.mod.core.cable.device.Facing4;
import com.ravecraft.mod.core.cable.device.SocketRef;
import com.ravecraft.mod.core.cable.graph.CableGraph;
import com.ravecraft.mod.core.cable.graph.GraphFixture;
import com.ravecraft.mod.core.speaker.SpeakerKind;
import java.util.List;
import org.junit.jupiter.api.Test;

/** The LEDs of a splitter: player at 0, splitter at 2, speakers on outputs 1, 2 and 4. */
class SplitterLedsTest {
	private static final DevicePos PLAYER = at(0);
	private static final DevicePos SPLITTER = at(2);
	private final CableGraph graph = new CableGraph();
	private final GraphFixture store = new GraphFixture(graph);

	private static DevicePos at(int x) {
		return new DevicePos(x, 0, 0);
	}

	private void cable(DevicePos a, int socketA, DevicePos b, int socketB) {
		store.plugSegment(new Segment(new SocketRef(a, socketA), new SocketRef(b, socketB), Segment.NO_COLOR));
	}

	private void threeSpeakers() {
		store.putDevice(PLAYER, Device.player(Facing4.NORTH, true));
		store.putDevice(SPLITTER, Device.splitter(Facing4.NORTH));
		cable(PLAYER, 0, SPLITTER, 0);
		for (int output : List.of(1, 2, 4)) {
			store.putDevice(at(4 + output), Device.speaker(SpeakerKind.BOOKSHELF, Facing4.NORTH));
			cable(SPLITTER, output, at(4 + output), 0);
		}
	}

	@Test
	void aPlayingSignalLightsTheInputAndTheCabledOutputs() {
		threeSpeakers();
		assertEquals(new SplitterLeds(true, List.of(true, true, false, true)),
				SplitterLeds.of(graph, SignalFlow.from(graph, PLAYER), SPLITTER));
	}

	@Test
	void withoutSignalEveryLedIsDark() {
		threeSpeakers();
		assertEquals(new SplitterLeds(false, List.of(false, false, false, false)),
				SplitterLeds.of(graph, Flow.merge(List.of()), SPLITTER));
	}
}
