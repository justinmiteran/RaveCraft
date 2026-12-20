package com.ravecraft.mod.core.cable.signal;

import com.ravecraft.mod.core.cable.device.Device;
import com.ravecraft.mod.core.cable.device.DevicePos;
import com.ravecraft.mod.core.cable.device.Port;
import com.ravecraft.mod.core.cable.device.SocketRef;
import com.ravecraft.mod.core.cable.graph.CableGraph;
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
	private final CableGraph graph;
	private final Set<SocketRef> entered = new HashSet<>();
	private final Map<DevicePos, SocketRef> firstEntry = new HashMap<>();
	private final Map<DevicePos, Fed> fed = new LinkedHashMap<>();
	private final Map<DevicePos, Mute> muted = new HashMap<>();
	private final Map<SocketRef, Integer> ampInputs = new HashMap<>();
	private final Queue<Arrival> pending = new ArrayDeque<>();
	private boolean loop;
	/** Whether a signal crossed more tables in a row than {@link MixPaths} follows. */
	private boolean tooManyTables;

	private SignalFlow(CableGraph graph) {
		this.graph = graph;
	}

	/**
	 * Where the signal of a media player goes.
	 *
	 * @param graph the cables and devices
	 * @param player the media player; a device that is not one feeds nothing, one that is off silences what it would feed
	 * @return the flow
	 */
	static Flow from(CableGraph graph, DevicePos player) {
		SignalFlow walk = new SignalFlow(graph);
		Device device = graph.device(player).orElse(null);
		if (device != null && device.isPlayer()) {
			for (int output : device.plan().sockets(Port.PLAYER_OUT)) {
				SocketRef socket = new SocketRef(player, output);
				walk.leave(socket, new Signal(Level.LINE, output, 1, 0, socket, Set.of()));
				walk.drain();
			}
		}
		if (walk.tooManyTables) {
			walk.silenceWithoutPath(player);
		}
		return device == null || device.powered() ? walk.flow() : walk.silenced(Mute.PLAYER_OFF, false);
	}

	/**
	 * Silences the speakers no path reaches: clients render what they hear from its paths. Another way, through fewer
	 * tables, may still reach a speaker, so {@link MixPaths} decides.
	 */
	private void silenceWithoutPath(DevicePos player) {
		Set<DevicePos> reached = MixPaths.of(graph, player).keySet();
		for (DevicePos pos : List.copyOf(fed.keySet())) {
			if (!reached.contains(pos)) {
				fed.remove(pos);
				muted.put(pos, Mute.TOO_MANY_TABLES);
			}
		}
	}

	/** What the walk found; after a loop, every speaker it reached is silent. */
	private Flow flow() {
		return loop ? silenced(Mute.LOOP, true) : new Flow(new ArrayList<>(fed.values()), muted, ampInputs);
	}

	/** Every speaker the walk reached, silent for {@code why}, and no amplifier input with a signal. */
	private Flow silenced(Mute why, boolean looped) {
		Map<DevicePos, Mute> silenced = new HashMap<>();
		fed.keySet().forEach(pos -> silenced.put(pos, why));
		muted.keySet().forEach(pos -> silenced.put(pos, why));
		return new Flow(List.of(), silenced, Map.of(), looped);
	}

	/** Sends {@code signal} out of {@code socket}, to whatever its cable plugs into. */
	private void leave(SocketRef socket, Signal signal) {
		graph.at(socket).ifPresent(segment -> pending.add(new Arrival(segment.other(socket), signal)));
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
		Signal signal = arrival.signal();
		switch (SignalPassage.of(graph, arrival.socket(), signal.level() != Level.LINE)) {
			case SignalPassage.Stopped _ -> {
				// Nothing goes on.
			}
			case SignalPassage.Sounded sounded -> sound(arrival, sounded.out());
			case SignalPassage.Amplified amplified -> amplify(arrival, amplified.channels());
			case SignalPassage.Mixed mixed -> cross(mixed.route().master(), mixed.route().outputs(), signal);
		}
	}

	/** A speaker, or a device the graph does not know, walked through as an active two-socket speaker. */
	private void sound(Arrival arrival, SocketRef out) {
		DevicePos pos = arrival.socket().pos();
		Device device = graph.device(pos).orElse(null);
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
		leave(out, next);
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

	/** A line signal on an input goes out of the outputs its mode routes it to. */
	private void amplify(Arrival arrival, List<AmpRoutes.Channel> channels) {
		Signal signal = arrival.signal();
		ampInputs.putIfAbsent(arrival.socket(), signal.output());
		channels.forEach(channel -> leave(channel.output(), new Signal(
				Level.after(channel.stops()), signal.output(), signal.step(),
				signal.gainDb() + channel.gainDb(), channel.output(), signal.tables())));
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
