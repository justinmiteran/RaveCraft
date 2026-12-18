package com.ravecraft.mod.core.cable;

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
 * into power on its outputs. A mixer passes a line signal on a voie input out of its table's Master and its Aux outputs;
 * a signal that comes back into a table it crossed is a loop, and silences the whole chain. A speaker only reached
 * through more than {@link MixPaths#MAX_HOPS} tables stays silent. An
 * active speaker sounds on a line signal, a passive one on power; a speaker reached through both its sockets stays
 * silent. Every speaker passes on what it receives.
 */
final class SignalFlow {
	private final CableStore store;
	private final Set<SocketRef> entered = new HashSet<>();
	private final Map<DevicePos, SocketRef> firstEntry = new HashMap<>();
	private final Map<DevicePos, Fed> fed = new LinkedHashMap<>();
	private final Map<DevicePos, Mute> muted = new HashMap<>();
	private final Map<SocketRef, Integer> ampInputs = new HashMap<>();
	private final Queue<Arrival> pending = new ArrayDeque<>();
	private boolean loop;
	/** Whether a signal crossed more tables in a row than {@link MixPaths} follows. */
	private boolean tooManyTables;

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
				SocketRef socket = new SocketRef(player, output);
				walk.leave(socket, new Signal(Level.LINE, output, 1, 0, socket, Set.of()));
				walk.drain();
			}
		}
		if (walk.tooManyTables) {
			walk.silenceWithoutPath(player);
		}
		return walk.flow();
	}

	/**
	 * Silences the speakers no path reaches: clients render what they hear from its paths. Another way, through fewer
	 * tables, may still reach a speaker, so {@link MixPaths} decides.
	 */
	private void silenceWithoutPath(DevicePos player) {
		Set<DevicePos> reached = MixPaths.of(store, player).keySet();
		for (DevicePos pos : List.copyOf(fed.keySet())) {
			if (!reached.contains(pos)) {
				fed.remove(pos);
				muted.put(pos, Mute.TOO_MANY_TABLES);
			}
		}
	}

	/** What the walk found; after a loop, every speaker it reached is silent. */
	private Flow flow() {
		if (!loop) {
			return new Flow(new ArrayList<>(fed.values()), muted, ampInputs);
		}
		Map<DevicePos, Mute> silenced = new HashMap<>();
		fed.keySet().forEach(pos -> silenced.put(pos, Mute.LOOP));
		muted.keySet().forEach(pos -> silenced.put(pos, Mute.LOOP));
		return new Flow(List.of(), silenced, Map.of(), true);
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
		if (device != null && device.isAmplifier()) {
			amplify(arrival);
		} else if (device != null && device.isMixer()) {
			mix(arrival);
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
		Signal next = new Signal(signal.level(), signal.output(), signal.step() + 1, signal.gainDb(), signal.source(), signal.tables());
		leave(new SocketRef(pos, 1 - arrival.socket().socket()), next);
	}

	/** Whether a speaker sounds on a signal of {@code level}. */
	private static Mute verdict(Device device, Level level) {
		if (level.stops != Mute.NONE) {
			return level.stops;
		}
		boolean passive = device != null && device.kind().map(kind -> kind.passive()).orElse(false);
		if (passive == (level == Level.POWER)) {
			return Mute.NONE;
		}
		return passive ? Mute.NO_AMP : Mute.ON_AMP;
	}

	/** A line signal on an input goes out of the outputs its mode routes it to; anything else stops here. */
	private void amplify(Arrival arrival) {
		Signal signal = arrival.signal();
		if (arrival.socket().socket() >= AmpRoutes.OUTPUT_A || signal.level() != Level.LINE) {
			return;
		}
		ampInputs.putIfAbsent(arrival.socket(), signal.output());
		AmpRoutes.of(store, arrival.socket()).forEach(channel -> leave(channel.output(), new Signal(
				Level.after(channel.stops()), signal.output(), signal.step(),
				signal.gainDb() + channel.gainDb(), channel.output(), signal.tables())));
	}

	/** A line signal on an active voie input crosses the table; anything else stops here. */
	private void mix(Arrival arrival) {
		Signal signal = arrival.signal();
		if (signal.level() == Level.LINE) {
			MixerRoutes.of(store, arrival.socket()).ifPresent(route -> cross(route.master(), route.outputs(), signal));
		}
	}

	/** Leaves by the Master and every Aux, unless the signal already crossed this table. */
	private void cross(DevicePos master, List<SocketRef> outputs, Signal signal) {
		if (signal.tables().contains(master)) {
			loop = true;
			return;
		}
		Set<DevicePos> tables = new HashSet<>(signal.tables());
		tables.add(master);
		tooManyTables |= tables.size() > MixPaths.MAX_HOPS;
		for (SocketRef out : outputs) {
			leave(out, new Signal(signal.level(), signal.output(), signal.step(), signal.gainDb(), out, Set.copyOf(tables)));
		}
	}

	/**
	 * What travels along a cable: a line signal from a player or a mixer, power from an amplifier, nothing from one off,
	 * or nothing from a tripped channel.
	 */
	private enum Level {
		LINE(Mute.NONE), POWER(Mute.NONE), OFF(Mute.AMP_OFF), PROTECTED(Mute.PROTECTED);

		/** Why every speaker it reaches stays silent, or {@link Mute#NONE} when it may sound. */
		private final Mute stops;

		Level(Mute stops) {
			this.stops = stops;
		}

		/** What an amplifier channel sends out on a line signal, given why it would stop. */
		static Level after(Mute stops) {
			if (stops == Mute.NONE) {
				return POWER;
			}
			return stops == Mute.AMP_OFF ? OFF : PROTECTED;
		}
	}

	/**
	 * What travels along a cable.
	 *
	 * @param level what it carries
	 * @param output the player's output it comes from
	 * @param step the rank the next speaker takes on that output
	 * @param gainDb the gain of the amplifiers on its way
	 * @param source the output socket it last left
	 * @param tables the Masters of the mixer tables it crossed
	 */
	private record Signal(Level level, int output, int step, double gainDb, SocketRef source, Set<DevicePos> tables) {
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
