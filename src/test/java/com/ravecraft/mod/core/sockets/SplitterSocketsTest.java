package com.ravecraft.mod.core.sockets;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.ravecraft.mod.core.cable.clip.Segment;
import com.ravecraft.mod.core.cable.device.Device;
import com.ravecraft.mod.core.cable.device.DevicePos;
import com.ravecraft.mod.core.cable.device.Facing4;
import com.ravecraft.mod.core.cable.device.SocketRef;
import com.ravecraft.mod.core.cable.graph.CableGraph;
import com.ravecraft.mod.core.cable.graph.SavedCables;
import com.ravecraft.mod.core.cable.signal.Flow;
import com.ravecraft.mod.core.cable.signal.Signals;
import com.ravecraft.mod.core.speaker.SpeakerKind;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** The player's right output into a splitter at 2, a speaker on its output 1. */
class SplitterSocketsTest {
	private static final DevicePos PLAYER = new DevicePos(0, 0, 0);
	private static final DevicePos SPLITTER = new DevicePos(2, 0, 0);
	private static final DevicePos SHELF = new DevicePos(4, 0, 0);

	@Test
	void theCabledSocketsCarryTheInputsSide() {
		Map<DevicePos, Device> devices = Map.of(PLAYER, Device.player(Facing4.NORTH, true), SPLITTER,
				Device.splitter(Facing4.NORTH), SHELF, Device.speaker(SpeakerKind.BOOKSHELF, Facing4.NORTH));
		CableGraph graph = SavedCables.restore(devices, List.of(
				new Segment(new SocketRef(PLAYER, 1), new SocketRef(SPLITTER, 0), Segment.NO_COLOR),
				new Segment(new SocketRef(SPLITTER, 1), new SocketRef(SHELF, 0), Segment.NO_COLOR)));
		Flow flow = new Signals(graph).systemFlow(SPLITTER);
		List<SocketLine> lines = SocketReports.of(graph, flow, SPLITTER, devices.get(SPLITTER), true, Map.of())
				.orElseThrow().lines();
		assertEquals(List.of(true, true, false, false, false), lines.stream().map(SocketLine::lit).toList());
		assertEquals(Channel.RIGHT, lines.get(0).channel());
		assertEquals(Channel.RIGHT, lines.get(1).channel());
		assertEquals(PeerKind.SPLITTER,
				((Peer.Linked) SocketReports.of(graph, flow, PLAYER, devices.get(PLAYER), true, Map.of()).orElseThrow()
						.lines().get(1).peer()).kind());
	}
}
