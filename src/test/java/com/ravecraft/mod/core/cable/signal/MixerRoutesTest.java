package com.ravecraft.mod.core.cable.signal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.ravecraft.mod.core.cable.device.Device;
import com.ravecraft.mod.core.cable.device.DevicePos;
import com.ravecraft.mod.core.cable.device.Facing4;
import com.ravecraft.mod.core.cable.device.MixerModel;
import com.ravecraft.mod.core.cable.device.SocketRef;
import com.ravecraft.mod.core.cable.graph.CableGraph;
import com.ravecraft.mod.core.cable.graph.GraphFixture;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class MixerRoutesTest {
	private final CableGraph graph = new CableGraph();
	private final GraphFixture store = new GraphFixture(graph);
	private final Device.Mixer mixer = new Device.Mixer(MixerModel.ANALOG, Facing4.NORTH, false);

	private static DevicePos at(int x) {
		return new DevicePos(x, 0, 0);
	}

	@Test
	void leftAloneLeavesByBothMasterSidesAndEveryAux() {
		store.putDevice(at(10), mixer);
		store.putDevice(at(9), mixer);
		MixerRoutes.Route route = MixerRoutes.of(graph, new SocketRef(at(10), 0)).orElseThrow();
		assertEquals(at(9), route.master());
		assertEquals(List.of(new SocketRef(at(9), 5), new SocketRef(at(9), 6)), route.masterOuts());
		assertEquals(List.of(new SocketRef(at(10), 4), new SocketRef(at(9), 4)), route.auxes());
	}

	@Test
	void outputsAndInactiveSocketsLeadNowhere() {
		store.putDevice(at(10), mixer);
		assertEquals(Optional.empty(), MixerRoutes.of(graph, new SocketRef(at(10), 5)));
		assertTrue(MixerRoutes.of(graph, new SocketRef(at(10), 2)).isEmpty());
	}

	@Test
	void aDigitalTableLeavesByItsMatrices() {
		store.putDevice(at(20), new Device.Mixer(MixerModel.DIGITAL, Facing4.NORTH, false));
		store.putDevice(at(19), new Device.Mixer(MixerModel.DIGITAL, Facing4.NORTH, false));
		MixerRoutes.Route route = MixerRoutes.of(graph, new SocketRef(at(20), 0)).orElseThrow();
		assertEquals(List.of(new SocketRef(at(20), 7), new SocketRef(at(20), 8), new SocketRef(at(19), 7),
				new SocketRef(at(19), 8)), route.matrices());
		assertEquals(List.of(at(20), at(19)), route.table());
		assertTrue(route.outputs().containsAll(route.matrices()));
		store.putDevice(at(10), mixer);
		assertEquals(List.of(), MixerRoutes.of(graph, new SocketRef(at(10), 0)).orElseThrow().matrices());
	}
}
