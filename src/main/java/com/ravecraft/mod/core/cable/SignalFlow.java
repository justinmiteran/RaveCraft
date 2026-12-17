package com.ravecraft.mod.core.cable;

import com.ravecraft.mod.core.amp.AmpMode;
import com.ravecraft.mod.core.amp.AmpSettings;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.Set;

/**
 * Walks the signal of a media player through its cables, breadth-first, output 0 then output 1. Each socket is
 * entered once, so a loop ends. The player sends a line signal; an amplifier turns the line signal on its inputs
 * into power on its outputs. An active speaker sounds on a line signal, a passive one on power; a speaker reached
 * through both its sockets stays silent. Every speaker passes on what it receives.
 */
final class SignalFlow {
	/** The first output socket of an amplifier: output A; output B follows. */
	private static final int AMP_OUTPUT_A = 2;

	private final CableStore store;
	private final Set<SocketRef> entered = new HashSet<>();
	private final Map<DevicePos, SocketRef> firstEntry = new HashMap<>();
	private final Map<DevicePos, Fed> fed = new LinkedHashMap<>();
	private final Map<DevicePos, Mute> muted = new HashMap<>();
	private final Map<SocketRef, Integer> ampInputs = new HashMap<>();
	private final Queue<Arrival> pending = new ArrayDeque<>();

	private SignalFlow(CableStore store) {
		this.store = store;
	}

	/**
	 * Where the signal of a media player goes.
	 *
	 * @param store the cables
	 * @param player the media player; a device that is not one, or one that is off, feeds nothing
	 * @return the flow
	 */
	static Flow from(CableStore store, DevicePos player) {
		SignalFlow walk = new SignalFlow(store);
		Device device = store.device(player);
		if (device != null && device.isPlayer() && device.powered()) {
			for (int output = 0; output < device.sockets(); output++) {
				walk.leave(new SocketRef(player, output), new Signal(Level.LINE, output, 1, 0, new SocketRef(player, output)));
				walk.drain();
			}
		}
		return new Flow(new ArrayList<>(walk.fed.values()), walk.muted, walk.ampInputs);
	}

	/** Sends {@code signal} out of {@code socket}, to whatever its cable plugs into. */
	private void leave(SocketRef socket, Signal signal) {
		Segment segment = store.segment(socket);
		if (segment != null) {
			pending.add(new Arrival(segment.other(socket), signal));
		}
	}

	private void drain() {
		while (!pending.isEmpty()) {
			Arrival arrival = pending.remove();
			if (entered.add(arrival.socket())) {
				enter(arrival);
			}
		}
	}

	private void enter(Arrival arrival) {
		Device device = store.device(arrival.socket().pos());
		if (device instanceof Device.Amplifier amp) {
			amplify(arrival, amp);
		} else if (device == null || !device.isPlayer()) {
			sound(arrival, device);
		}
	}

	/** A speaker, or a device the store does not know, walked through as an active two-socket speaker. */
	private void sound(Arrival arrival, Device device) {
		DevicePos pos = arrival.socket().pos();
		Signal signal = arrival.signal();
		SocketRef first = firstEntry.putIfAbsent(pos, arrival.socket());
		if (first == null) {
			Mute mute = verdict(device, signal.level());
			if (mute == Mute.NONE) {
				fed.put(pos, new Fed(pos, signal.output(), signal.step(), signal.gainDb(), signal.source()));
			} else {
				muted.put(pos, mute);
			}
		} else if (!first.equals(arrival.socket())) {
			fed.remove(pos);
			muted.put(pos, Mute.FED_TWICE);
		}
		Signal next = new Signal(signal.level(), signal.output(), signal.step() + 1, signal.gainDb(), signal.source());
		leave(new SocketRef(pos, 1 - arrival.socket().socket()), next);
	}

	/** Whether a speaker sounds on a signal of {@code level}. */
	private static Mute verdict(Device device, Level level) {
		if (level == Level.OFF) {
			return Mute.AMP_OFF;
		}
		if (level == Level.PROTECTED) {
			return Mute.PROTECTED;
		}
		boolean passive = device != null && device.kind().map(kind -> kind.passive()).orElse(false);
		if (passive == (level == Level.POWER)) {
			return Mute.NONE;
		}
		return passive ? Mute.NO_AMP : Mute.ON_AMP;
	}

	/** A line signal on an input goes out of the outputs its mode routes it to; anything else stops here. */
	private void amplify(Arrival arrival, Device.Amplifier amp) {
		int input = arrival.socket().socket();
		Signal signal = arrival.signal();
		if (input >= AMP_OUTPUT_A || signal.level() != Level.LINE) {
			return;
		}
		ampInputs.putIfAbsent(arrival.socket(), signal.output());
		AmpSettings settings = amp.settings();
		for (int channel : channels(settings.mode(), input)) {
			Level level = !settings.on() ? Level.OFF : amp.trips().channel(channel) ? Level.PROTECTED : Level.POWER;
			int gain = channel == 0 ? settings.gainA() : settings.gainB();
			double gainDb = signal.gainDb() + AmpSettings.decibels(gain);
			SocketRef output = new SocketRef(arrival.socket().pos(), AMP_OUTPUT_A + channel);
			leave(output, new Signal(level, signal.output(), signal.step(), gainDb, output));
		}
	}

	/** The output channels (0 = A, 1 = B) an input feeds in a mode. */
	private static List<Integer> channels(AmpMode mode, int input) {
		return switch (mode) {
			case STEREO -> List.of(input);
			case PARALLEL -> input == 0 ? List.of(0, 1) : List.of();
			case BRIDGED -> input == 0 ? List.of(0) : List.of();
		};
	}

	/** What travels along a cable: a line signal from a player, power from an amplifier, nothing from one off, or nothing from a tripped channel. */
	private enum Level {
		LINE, POWER, OFF, PROTECTED
	}

	/**
	 * What travels along a cable.
	 *
	 * @param level what it carries
	 * @param output the player's output it comes from
	 * @param step the rank the next speaker takes on that output
	 * @param gainDb the gain of the amplifiers on its way
	 * @param source the output socket it last left
	 */
	private record Signal(Level level, int output, int step, double gainDb, SocketRef source) {
	}

	/**
	 * A signal entering a device.
	 *
	 * @param socket the socket it enters by
	 * @param signal what it carries
	 */
	private record Arrival(SocketRef socket, Signal signal) {
	}
}
