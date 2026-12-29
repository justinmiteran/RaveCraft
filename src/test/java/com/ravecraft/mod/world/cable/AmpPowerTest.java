package com.ravecraft.mod.world.cable;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.ravecraft.mod.core.amp.ChannelLoad;
import com.ravecraft.mod.core.amp.LoadState;
import com.ravecraft.mod.core.cable.device.DevicePos;
import com.ravecraft.mod.core.cable.device.SocketRef;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class AmpPowerTest {
	private static final DevicePos AMP = new DevicePos(0, 0, 0);
	private static final ChannelLoad LOAD = new ChannelLoad(150, 2500, LoadState.NORMAL);

	/** A festival amp's output A is socket 4: its load goes to channel A only. */
	@Test
	void festivalOutputAFeedsChannelAOnly() {
		Map<SocketRef, ChannelLoad> loads = Map.of(new SocketRef(AMP, 4), LOAD);
		assertEquals(List.of(LOAD, ChannelLoad.NONE, ChannelLoad.NONE, ChannelLoad.NONE), AmpPower.channelLoads(AMP, 4, loads));
	}

	/** A two-channel amp's output B is socket 3. */
	@Test
	void twoChannelOutputBFeedsChannelB() {
		Map<SocketRef, ChannelLoad> loads = Map.of(new SocketRef(AMP, 3), LOAD);
		assertEquals(List.of(ChannelLoad.NONE, LOAD), AmpPower.channelLoads(AMP, 2, loads));
	}
}
