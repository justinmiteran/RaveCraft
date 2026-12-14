package com.ravecraft.mod.core.cable;

import com.ravecraft.mod.core.amp.AmpMode;
import com.ravecraft.mod.core.amp.AmpSettings;
import java.util.ArrayList;
import java.util.List;

/** Where a line signal on an amplifier input goes: the outputs its mode routes it to, each with its gain and its state. */
final class AmpRoutes {
	/** The first output socket of an amplifier: output A; output B follows. */
	static final int OUTPUT_A = 2;

	private AmpRoutes() {
	}

	/**
	 * The output channels a line signal on an amplifier input feeds.
	 *
	 * @param store the cables and devices
	 * @param input the socket the signal enters by
	 * @return the channels, none for an output socket or a device that is not an amplifier
	 */
	static List<Channel> of(CableStore store, SocketRef input) {
		if (!(store.device(input.pos()) instanceof Device.Amplifier amp) || input.socket() >= OUTPUT_A) {
			return List.of();
		}
		AmpSettings settings = amp.settings();
		List<Channel> found = new ArrayList<>();
		for (int channel : channels(settings.mode(), input.socket())) {
			int gain = channel == 0 ? settings.gainA() : settings.gainB();
			found.add(new Channel(new SocketRef(input.pos(), OUTPUT_A + channel), AmpSettings.decibels(gain), stops(amp, channel)));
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

	/** The output channels (0 = A, 1 = B) an input feeds in a mode. */
	private static List<Integer> channels(AmpMode mode, int input) {
		return switch (mode) {
			case STEREO -> List.of(input);
			case PARALLEL -> input == 0 ? List.of(0, 1) : List.of();
			case BRIDGED -> input == 0 ? List.of(0) : List.of();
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
