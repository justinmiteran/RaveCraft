package com.ravecraft.mod.core.cable;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class MixerRoutesTest {
	private final CableStore store = new CableStore();
	private final Device.Mixer mixer = new Device.Mixer(MixerModel.ANALOG, Facing4.NORTH);

	private static DevicePos at(int x) {
		return new DevicePos(x, 0, 0);
	}

	@Test
	void leftAloneLeavesByBothMasterSidesAndEveryAux() {
		store.putDevice(at(10), mixer);
		store.putDevice(at(9), mixer);
		MixerRoutes.Route route = MixerRoutes.of(store, new SocketRef(at(10), 0)).orElseThrow();
		assertEquals(at(9), route.master());
		assertEquals(List.of(new SocketRef(at(9), 5), new SocketRef(at(9), 6)), route.masterOuts());
		assertEquals(List.of(new SocketRef(at(10), 4), new SocketRef(at(9), 4)), route.auxes());
	}

	@Test
	void outputsAndInactiveSocketsLeadNowhere() {
		store.putDevice(at(10), mixer);
		assertEquals(Optional.empty(), MixerRoutes.of(store, new SocketRef(at(10), 5)));
		assertTrue(MixerRoutes.of(store, new SocketRef(at(10), 2)).isEmpty());
	}
}
