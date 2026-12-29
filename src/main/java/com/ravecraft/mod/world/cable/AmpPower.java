package com.ravecraft.mod.world.cable;

import com.ravecraft.mod.core.acoustics.settings.AcousticSettings;
import com.ravecraft.mod.core.amp.ChannelLoad;
import com.ravecraft.mod.core.cable.device.DevicePos;
import com.ravecraft.mod.core.cable.device.Port;
import com.ravecraft.mod.core.cable.device.Side;
import com.ravecraft.mod.core.cable.device.SocketPlan;
import com.ravecraft.mod.core.cable.device.SocketRef;
import com.ravecraft.mod.core.cable.graph.CableGraph;
import com.ravecraft.mod.core.cable.signal.AmpLoads;
import com.ravecraft.mod.core.cable.signal.Flow;
import com.ravecraft.mod.core.cable.signal.Signals;
import com.ravecraft.mod.world.ServerParts;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.ToDoubleFunction;
import java.util.stream.IntStream;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/** The power the amplifiers of a system deliver: what each output is asked for, kept by the amps and counted down. */
final class AmpPower {
	private AmpPower() {
	}

	/**
	 * What each amplifier output of the system of {@code pos} is asked to deliver, from the merged flow of its playing
	 * players: nothing while none plays, as no speaker sounds then.
	 */
	static Map<SocketRef, ChannelLoad> loads(CableNetwork network, ServerLevel level, DevicePos pos) {
		CableGraph graph = network.graph();
		List<Flow> playing = graph.systems().players(pos).stream().filter(network.devices()::isPlaying)
				.map(new Signals(graph)::flow).toList();
		if (playing.isEmpty()) {
			return Map.of();
		}
		AcousticSettings acoustics = ServerParts.of(level.getServer()).acoustics().get();
		return AmpLoads.of(Flow.merge(playing), graph::device, kind -> acoustics.profile(kind).powerWatts(),
				acoustics.amps());
	}

	/** The overload of each amplifier output of the system of {@code pos}: 0 for a socket that carries no load. */
	static ToDoubleFunction<SocketRef> drives(CableNetwork network, ServerLevel level, DevicePos pos) {
		Map<SocketRef, ChannelLoad> loads = loads(network, level, pos);
		return socket -> loads.getOrDefault(socket, ChannelLoad.NONE).ratio();
	}

	/** Gives each loaded amplifier of {@code system} its loads, and the trip service the ratio of each channel. */
	static void apply(ServerLevel level, Set<DevicePos> system, Map<SocketRef, ChannelLoad> loads) {
		AmpTripService trips = AmpTripService.of(level.getServer());
		for (DevicePos pos : system) {
			if (CableChanges.blockEntity(level, CableDevice.blockPos(pos)) instanceof PlacedAmplifier amp) {
				apply(level, amp, loads, trips);
			}
		}
	}

	/** The load of each output channel of the amp of {@code channels} channels at {@code pos}, from A. */
	static List<ChannelLoad> channelLoads(DevicePos pos, int channels, Map<SocketRef, ChannelLoad> loads) {
		SocketPlan plan = SocketPlan.amplifier(channels);
		return IntStream.range(0, channels).mapToObj(channel -> loads.getOrDefault(
				new SocketRef(pos, plan.socket(Port.AMP_OUT, channel, Side.NONE)), ChannelLoad.NONE)).toList();
	}

	private static void apply(ServerLevel level, PlacedAmplifier amp, Map<SocketRef, ChannelLoad> loads,
			AmpTripService trips) {
		amp.loads(channelLoads(CableDevice.pos(amp.getBlockPos()), amp.channels(), loads));
		BlockPos block = amp.getBlockPos();
		for (int channel = 0; channel < amp.channels(); channel++) {
			trips.update(level, block, channel, amp.load(channel).ratio());
		}
	}
}
