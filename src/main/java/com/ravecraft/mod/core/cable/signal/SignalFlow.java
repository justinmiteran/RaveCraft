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
 * a signal that comes back into a table it crossed is a loop, and silences the whole chain, every output of the table
 * included. A processor passes a line signal on an input out of the outputs that take it, adding their level and
 * narrowing their band; coming back into it is a loop too, and a muted output silences what it feeds. A splitter copies a
 * line signal on its input out of its outputs. A speaker only reached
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
				walk.leave(socket, new Signal(Level.LINE, output, 1, 0, socket, Set.of(), ProcessorBand.NONE));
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

	/** Does what becomes of a signal entering a device. */
	private void enter(Arrival arrival) {
		Signal signal = arrival.signal();
		switch (SignalPassage.of(graph, arrival.socket(), signal.level().powered())) {
			case SignalPassage.Stopped _ -> {
				// Nothing goes on.
			}
			case SignalPassage.Sounded sounded -> sound(arrival, sounded.out());
			case SignalPassage.Amplified amplified -> amplify(arrival, amplified.channels());
			case SignalPassage.Mixed mixed -> cross(mixed.route().master(), mixed.route().outputs(), signal);
			case SignalPassage.Processed processed -> process(arrival, processed.outputs());
			case SignalPassage.Copied copied -> copy(arrival, copied.outputs());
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
				fed.put(pos, new Fed(pos, signal.output(), signal.step(), signal.gainDb(), signal.source(), signal.band()));
			} else {
				muted.put(pos, mute);
			}
		} else if (!first.equals(arrival.socket())) {
			fed.remove(pos);
			muted.put(pos, Mute.FED_TWICE);
		}
		Signal next = new Signal(signal.level(), signal.output(), signal.step() + 1, signal.gainDb(), signal.source(), signal.tables(),
				signal.band());
		leave(out, next);
	}

	/** Whether a speaker sounds on a signal of {@code level}. */
	private static Mute verdict(Device device, Level level) {
		if (level.stops() != Mute.NONE) {
			return level.stops();
		}
		boolean passive = device != null && device.kind().map(kind -> kind.passive()).orElse(false);
		if (passive == level.powered()) {
			return Mute.NONE;
		}
		return passive ? Mute.NO_AMP : Mute.ON_AMP;
	}

	/** A line signal on an input goes out of the outputs its mode routes it to. */
	private void amplify(Arrival arrival, List<AmpRoutes.Channel> channels) {
		Signal signal = arrival.signal();
		noteInput(arrival);
		channels.forEach(channel -> leave(channel.output(), new Signal(
				signal.level().amplified(channel.stops()), signal.output(), signal.step(),
				signal.gainDb() + channel.gainDb(), channel.output(), signal.tables(), signal.band())));
	}

	/** Notes an input that gets a signal which may sound. */
	private void noteInput(Arrival arrival) {
		if (arrival.signal().level().stops() == Mute.NONE) {
			ampInputs.putIfAbsent(arrival.socket(), arrival.signal().output());
		}
	}

	/** A splitter sends the very same signal out of each output. */
	private void copy(Arrival arrival, List<SocketRef> outputs) {
		noteInput(arrival);
		outputs.forEach(out -> leave(out, arrival.signal()));
	}

	/**
	 * Leaves by the Master and every Aux. Coming back into a table it crossed is a loop, and the walk goes on so every
	 * speaker after the table is known: each socket is entered once, so it still ends.
	 */
	private void cross(DevicePos master, List<SocketRef> outputs, Signal signal) {
		loop |= signal.tables().contains(master);
		Set<DevicePos> tables = new HashSet<>(signal.tables());
		tables.add(master);
		tooManyTables |= tables.stream().filter(this::isTable).count() > MixPaths.MAX_HOPS;
		for (SocketRef out : outputs) {
			leave(out, new Signal(signal.level(), signal.output(), signal.step(), signal.gainDb(), out, Set.copyOf(tables),
					signal.band()));
		}
	}

	/** Whether a device the signal crossed is a mixer table, not a processor. */
	private boolean isTable(DevicePos pos) {
		return graph.device(pos).map(Device::isMixer).orElse(true);
	}

	/**
	 * Leaves by each output whose source takes the signal, with its level and band; a muted output silences what it
	 * feeds. Coming back into a processor it crossed is a loop, walked on as through a table. Its input is noted with the
	 * amplifiers' as getting a signal.
	 */
	private void process(Arrival arrival, List<ProcessorRoutes.Output> outputs) {
		Signal signal = arrival.signal();
		DevicePos processor = arrival.socket().pos();
		ampInputs.putIfAbsent(arrival.socket(), signal.output());
		loop |= signal.tables().contains(processor);
		Set<DevicePos> crossed = new HashSet<>(signal.tables());
		crossed.add(processor);
		for (ProcessorRoutes.Output output : outputs) {
			leave(output.out(), new Signal(signal.level().muted(output.stops()), signal.output(), signal.step(),
					signal.gainDb() + output.levelDb(), output.out(), Set.copyOf(crossed), signal.band().then(output.band().after(signal.gainDb()))));
		}
	}

	/**
	 * What a cable carries: a line signal from a player, a mixer or a processor (a splitter copies it), or power from an amplifier, and why the
	 * speakers it reaches stay silent, if they do.
	 *
	 * @param powered whether it is power
	 * @param stops why every speaker it reaches stays silent, or {@link Mute#NONE} when it may sound
	 */
	private record Level(boolean powered, Mute stops) {
		/** A line signal that may sound. */
		static final Level LINE = new Level(false, Mute.NONE);

		/** What an amplifier channel sends out: power, silent for the first reason on its way. */
		Level amplified(Mute channel) {
			return new Level(true, stops == Mute.NONE ? channel : stops);
		}

		/** What a processor output sends out: the same signal, silent for the first reason on its way. */
		Level muted(Mute output) {
			return new Level(powered, stops == Mute.NONE ? output : stops);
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
	 * @param tables the Masters of the mixer tables and the processors it crossed
	 * @param band what the processors it crossed let through
	 */
	private record Signal(Level level, int output, int step, double gainDb, SocketRef source, Set<DevicePos> tables,
			ProcessorBand band) {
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
