package com.ravecraft.mod.core.sockets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.ravecraft.mod.core.cable.clip.Segment;
import com.ravecraft.mod.core.cable.device.Device;
import com.ravecraft.mod.core.cable.device.DevicePos;
import com.ravecraft.mod.core.cable.device.Facing4;
import com.ravecraft.mod.core.cable.device.MixerModel;
import com.ravecraft.mod.core.cable.device.SocketRef;
import com.ravecraft.mod.core.cable.graph.CableGraph;
import com.ravecraft.mod.core.cable.graph.SavedCables;
import com.ravecraft.mod.core.cable.signal.Signals;
import com.ravecraft.mod.core.speaker.SpeakerKind;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** Mixers face north: the block with the lowest x of a row is the Master. */
class MixerSocketsTest {
	private static final DevicePos PLAYER = at(0);
	private static final DevicePos BLOCK = at(10);
	private static final DevicePos MASTER = at(9);
	private final Map<DevicePos, Device> devices = new HashMap<>();
	private final List<Segment> segments = new ArrayList<>();

	private static DevicePos at(int x) {
		return new DevicePos(x, 0, 0);
	}

	private void cable(DevicePos a, int sa, DevicePos b, int sb) {
		segments.add(new Segment(new SocketRef(a, sa), new SocketRef(b, sb), Segment.NO_COLOR));
	}

	/** A player into voie 1 L of the left block, a two-block table, and a speaker on Master L. */
	private void table() {
		devices.put(PLAYER, Device.player(Facing4.NORTH, true));
		devices.put(BLOCK, Device.mixer(MixerModel.ANALOG, Facing4.NORTH));
		devices.put(MASTER, Device.mixer(MixerModel.ANALOG, Facing4.NORTH));
		devices.put(at(4), Device.speaker(SpeakerKind.BOOKSHELF, Facing4.NORTH));
		cable(PLAYER, 0, BLOCK, 0);
		cable(MASTER, 5, at(4), 0);
	}

	private SocketReport report(DevicePos pos) {
		CableGraph graph = SavedCables.restore(devices, segments);
		return SocketReports.of(graph, new Signals(graph).systemFlow(pos), pos, devices.get(pos), true, Map.of()).orElseThrow();
	}

	private static List<Integer> sockets(SocketReport report) {
		return report.lines().stream().map(SocketLine::socket).toList();
	}

	@Test
	void masterBlockListsItsMasterSockets() {
		table();
		SocketReport report = report(MASTER);
		assertEquals(List.of(0, 1, 4, 5, 6), sockets(report));
		assertTrue(report.lines().get(3).lit());
		assertEquals(Channel.LEFT, report.lines().get(3).channel());
		assertFalse(report.lines().get(4).lit());
	}

	@Test
	void otherBlockHasNoMasterLines() {
		table();
		SocketReport report = report(BLOCK);
		assertEquals(List.of(0, 1, 2, 3, 4), sockets(report));
		assertTrue(report.lines().get(0).lit());
		assertFalse(report.lines().get(1).lit());
	}

	@Test
	void loopWarns() {
		table();
		DevicePos other = at(20);
		devices.put(other, Device.mixer(MixerModel.ANALOG, Facing4.NORTH));
		cable(MASTER, 6, other, 0);
		cable(other, 5, BLOCK, 2);
		SocketLine masterRight = report(MASTER).lines().get(4);
		assertTrue(masterRight.warnings().contains(SocketWarning.LOOP));
	}

	@Test
	void digitalBlockListsItsMatrix() {
		table();
		devices.put(BLOCK, Device.mixer(MixerModel.DIGITAL, Facing4.NORTH));
		devices.put(at(6), Device.speaker(SpeakerKind.BOOKSHELF, Facing4.NORTH));
		cable(BLOCK, 5, MASTER, 0);
		cable(BLOCK, 7, MASTER, 1);
		cable(BLOCK, 8, at(6), 0);
		SocketReport report = report(BLOCK);
		assertEquals(List.of(0, 1, 4, 5, 6, 7, 8), sockets(report));
		assertTrue(report.lines().get(3).lit());
		for (SocketLine matrix : report.lines().subList(5, 7)) {
			assertTrue(matrix.peer() instanceof Peer.Linked);
			assertFalse(matrix.lit());
		}
	}
}
