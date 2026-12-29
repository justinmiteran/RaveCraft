package com.ravecraft.mod.core.cable.signal;

import com.ravecraft.mod.core.amp.AmpSettings;
import com.ravecraft.mod.core.cable.device.Device;
import com.ravecraft.mod.core.cable.device.Port;
import com.ravecraft.mod.core.cable.device.Side;
import com.ravecraft.mod.core.cable.device.SocketRef;
import com.ravecraft.mod.core.cable.device.SocketRole;
import com.ravecraft.mod.core.cable.graph.CableGraph;
import java.util.ArrayList;
import java.util.List;

/** Where a line signal on an amplifier input goes: the outputs its mode routes it to, each with its gain and its state. */
final class AmpRoutes {
	private AmpRoutes() {
	}

	/**
	 * The output channels a line signal on an amplifier input feeds.
	 *
	 * @param graph the cables and devices
	 * @param input the socket the signal enters by
	 * @return the channels, none for an output socket or a device that is not an amplifier
	 */
	static List<Channel> of(CableGraph graph, SocketRef input) {
		if (!(graph.device(input.pos()).orElse(null) instanceof Device.Amplifier amp)) {
			return List.of();
		}
		SocketRole role = amp.plan().role(input.socket());
		if (role.port() != Port.AMP_IN) {
			return List.of();
		}
		AmpSettings settings = amp.settings();
		List<Channel> found = new ArrayList<>();
		for (int channel : channels(settings, role.number())) {
			int gain = settings.gain(channel);
			SocketRef output = new SocketRef(input.pos(), amp.plan().socket(Port.AMP_OUT, channel, Side.NONE));
			found.add(new Channel(output, AmpSettings.decibels(gain), stops(amp, channel)));
		}
		return found;
	}

	/** Why a channel sends nothing, or {@link Mute#NONE} when it sends power. */
	private static Mute stops(Device.Amplifier amp, int channel) {
		if (!amp.settings().on()) {
			return Mute.AMP_OFF;
		}
		return amp.trips().channel(channel) ? Mute.PROTECTED : Mute.NONE;
	}

	/** The output channels an input feeds, in the mode of its pair: input {@code i} belongs to pair {@code i / 2}. */
	private static List<Integer> channels(AmpSettings settings, int input) {
		int first = input - input % 2;
		boolean leads = input == first;
		return switch (settings.mode(input / 2)) {
			case STEREO -> List.of(input);
			case PARALLEL -> leads ? List.of(first, first + 1) : List.of();
			case BRIDGED -> leads ? List.of(first) : List.of();
		};
	}

	/**
	 * One output channel an input feeds.
	 *
	 * @param output its output socket
	 * @param gainDb the gain it adds
	 * @param stops why it sends nothing, or {@link Mute#NONE}
	 */
	record Channel(SocketRef output, double gainDb, Mute stops) {
	}
}
