package com.ravecraft.mod.core.cable.signal;

import com.ravecraft.mod.core.amp.AmpMode;
import com.ravecraft.mod.core.amp.AmpPowers;
import com.ravecraft.mod.core.amp.ChannelLoad;
import com.ravecraft.mod.core.amp.PowerLoad;
import com.ravecraft.mod.core.cable.device.Device;
import com.ravecraft.mod.core.cable.device.DevicePos;
import com.ravecraft.mod.core.cable.device.Port;
import com.ravecraft.mod.core.cable.device.Side;
import com.ravecraft.mod.core.cable.device.SocketRef;
import com.ravecraft.mod.core.speaker.SpeakerKind;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.ToDoubleFunction;

/** What each output of the amplifiers a player feeds is asked to deliver. */
public final class AmpLoads {
	private AmpLoads() {
	}

	/**
	 * The load of every output of every amplifier that receives the player's signal.
	 *
	 * @param flow the signal of the player
	 * @param devices the device at a position
	 * @param watts the power of a speaker kind at 0 dB
	 * @param amps the watts of each amplifier model
	 * @return one load per amplifier output socket
	 */
	public static Map<SocketRef, ChannelLoad> of(Flow flow, Function<DevicePos, Optional<Device>> devices,
			ToDoubleFunction<SpeakerKind> watts, AmpPowers amps) {
		Map<SocketRef, ChannelLoad> loads = new HashMap<>();
		for (DevicePos pos : flow.ampInputs().keySet().stream().map(SocketRef::pos).distinct().toList()) {
			if (devices.apply(pos).orElse(null) instanceof Device.Amplifier amp) {
				for (int channel = 0; channel < amp.model().channels(); channel++) {
					SocketRef out = new SocketRef(pos, amp.plan().socket(Port.AMP_OUT, channel, Side.NONE));
					loads.put(out, load(amps, amp, channel, demand(flow, devices, watts, out)));
				}
			}
		}
		return loads;
	}

	/** The load of one output channel: the demand of the speakers it feeds against what it can deliver. */
	private static ChannelLoad load(AmpPowers amps, Device.Amplifier amp, int channel, double demand) {
		boolean bridged = amp.settings().mode(channel / 2) == AmpMode.BRIDGED;
		if (bridged && channel % 2 == 1) {
			return ChannelLoad.NONE;
		}
		double available = bridged ? amps.bridgedWatts(amp.model()) : amps.watts(amp.model());
		return PowerLoad.of(demand, available, amp.trips().channel(channel));
	}

	/** What the speakers fed by the output {@code out} ask for, in watts. */
	private static double demand(Flow flow, Function<DevicePos, Optional<Device>> devices,
			ToDoubleFunction<SpeakerKind> watts, SocketRef out) {
		double demand = 0;
		for (Fed fed : flow.fed()) {
			if (fed.source().equals(out)) {
				demand += devices.apply(fed.pos()).flatMap(Device::kind)
						.map(kind -> PowerLoad.demand(watts.applyAsDouble(kind), fed.gainDb() - fed.band().overLimitDb())).orElse(0.0);
			}
		}
		return demand;
	}
}
