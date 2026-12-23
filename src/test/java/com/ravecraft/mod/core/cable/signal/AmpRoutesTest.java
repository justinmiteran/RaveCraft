package com.ravecraft.mod.core.cable.signal;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.ravecraft.mod.core.amp.AmpMode;
import com.ravecraft.mod.core.amp.AmpModel;
import com.ravecraft.mod.core.amp.AmpSettings;
import com.ravecraft.mod.core.amp.AmpTrips;
import com.ravecraft.mod.core.cable.device.Device;
import com.ravecraft.mod.core.cable.device.DevicePos;
import com.ravecraft.mod.core.cable.device.Facing4;
import com.ravecraft.mod.core.cable.device.SocketRef;
import com.ravecraft.mod.core.cable.graph.CableGraph;
import com.ravecraft.mod.core.cable.graph.GraphFixture;
import java.util.List;
import org.junit.jupiter.api.Test;

class AmpRoutesTest {
	private static final DevicePos AMP = new DevicePos(2, 0, 0);
	private final CableGraph graph = new CableGraph();
	private final GraphFixture store = new GraphFixture(graph);

	private List<AmpRoutes.Channel> routes(AmpSettings settings, AmpTrips trips, int input) {
		return routes(AmpModel.COMPACT, settings, trips, input);
	}

	private List<AmpRoutes.Channel> routes(AmpModel model, AmpSettings settings, AmpTrips trips, int input) {
		store.putDevice(AMP, Device.amplifier(model, Facing4.NORTH, settings, trips));
		return AmpRoutes.of(graph, new SocketRef(AMP, input));
	}

	private List<SocketRef> outputs(List<AmpRoutes.Channel> channels) {
		return channels.stream().map(AmpRoutes.Channel::output).toList();
	}

	@Test
	void festivalPairsAreIndependent() {
		AmpSettings settings = AmpSettings.DEFAULT.withMode(1, AmpMode.BRIDGED);
		assertEquals(List.of(new SocketRef(AMP, 4)), outputs(routes(AmpModel.FESTIVAL, settings, AmpTrips.NONE, 0)));
		assertEquals(List.of(new SocketRef(AMP, 6)), outputs(routes(AmpModel.FESTIVAL, settings, AmpTrips.NONE, 2)));
		assertEquals(List.of(), routes(AmpModel.FESTIVAL, settings, AmpTrips.NONE, 3));
	}

	@Test
	void parallelSendsInputAToBothOutputs() {
		List<AmpRoutes.Channel> channels = routes(AmpSettings.DEFAULT.withMode(0, AmpMode.PARALLEL), AmpTrips.NONE, 0);
		assertEquals(List.of(new SocketRef(AMP, 2), new SocketRef(AMP, 3)), channels.stream().map(AmpRoutes.Channel::output).toList());
		assertEquals(List.of(), routes(AmpSettings.DEFAULT.withMode(0, AmpMode.PARALLEL), AmpTrips.NONE, 1));
	}

	@Test
	void offAndTrippedChannelsStop() {
		assertEquals(Mute.AMP_OFF, routes(AmpSettings.DEFAULT.withOn(false), AmpTrips.NONE, 0).getFirst().stops());
		assertEquals(Mute.PROTECTED, routes(AmpSettings.DEFAULT, AmpTrips.NONE.with(0), 0).getFirst().stops());
		assertEquals(Mute.NONE, routes(AmpSettings.DEFAULT, AmpTrips.NONE, 1).getFirst().stops());
	}

	@Test
	void outputsAndOtherDevicesRouteNothing() {
		assertEquals(List.of(), routes(AmpSettings.DEFAULT, AmpTrips.NONE, 2));
		assertEquals(List.of(), AmpRoutes.of(graph, new SocketRef(new DevicePos(9, 0, 0), 0)));
	}
}
