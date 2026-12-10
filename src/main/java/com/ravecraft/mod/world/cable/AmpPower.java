package com.ravecraft.mod.world.cable;

import com.ravecraft.mod.blockentity.AmplifierBlockEntity;
import com.ravecraft.mod.blockentity.CableDevice;
import com.ravecraft.mod.config.AcousticConfig;
import com.ravecraft.mod.core.acoustics.settings.AcousticSettings;
import com.ravecraft.mod.core.amp.ChannelLoad;
import com.ravecraft.mod.core.cable.AmpLoads;
import com.ravecraft.mod.core.cable.CableGraph;
import com.ravecraft.mod.core.cable.DevicePos;
import com.ravecraft.mod.core.cable.SocketRef;
import java.util.Map;
import java.util.Set;
import java.util.function.ToDoubleFunction;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/** The power the amplifiers of a system deliver: what each output is asked for, kept by the amps and counted down. */
final class AmpPower {
	private static final int OUTPUT_A = 2;
	private static final int CHANNELS = 2;

	private AmpPower() {
	}

	/**
	 * What each amplifier output fed by {@code player} is asked to deliver: nothing while the player does not play, as
	 * no speaker sounds then.
	 */
	static Map<SocketRef, ChannelLoad> loads(CableNetwork network, ServerLevel level, DevicePos player) {
		if (!network.devices().isPlaying(player)) {
			return Map.of();
		}
		AcousticSettings acoustics = AcousticConfig.of(level.getServer()).get();
		CableGraph graph = network.graph();
		return AmpLoads.of(graph.systems().flow(player), graph::device, kind -> acoustics.profile(kind).powerWatts());
	}

	/** The overload of each amplifier output fed by {@code player}: 0 for a socket that carries no load. */
	static ToDoubleFunction<SocketRef> drives(CableNetwork network, ServerLevel level, DevicePos player) {
		Map<SocketRef, ChannelLoad> loads = loads(network, level, player);
		return socket -> loads.getOrDefault(socket, ChannelLoad.NONE).ratio();
	}

	/** Gives each loaded amplifier of {@code system} its loads, and the trip service the ratio of each channel. */
	static void apply(ServerLevel level, Set<DevicePos> system, Map<SocketRef, ChannelLoad> loads) {
		AmpTripService trips = AmpTripService.of(level.getServer());
		for (DevicePos pos : system) {
			if (CableChanges.blockEntity(level, CableDevice.blockPos(pos)) instanceof AmplifierBlockEntity amp) {
				apply(level, amp, loads, trips);
			}
		}
	}

	private static void apply(ServerLevel level, AmplifierBlockEntity amp, Map<SocketRef, ChannelLoad> loads,
			AmpTripService trips) {
		DevicePos pos = CableDevice.pos(amp.getBlockPos());
		amp.loads(loads.getOrDefault(new SocketRef(pos, OUTPUT_A), ChannelLoad.NONE),
				loads.getOrDefault(new SocketRef(pos, OUTPUT_A + 1), ChannelLoad.NONE));
		BlockPos block = amp.getBlockPos();
		for (int channel = 0; channel < CHANNELS; channel++) {
			trips.update(level, block, channel, amp.load(channel).ratio());
		}
	}
}
