package com.ravecraft.mod.core.cable.signal;

import com.ravecraft.mod.core.cable.device.DevicePos;
import com.ravecraft.mod.core.cable.device.SocketRef;
import com.ravecraft.mod.core.cable.graph.CableGraph;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.Set;

/**
 * The speakers wired somewhere after a socket, so a walk leaves out the ways that end nowhere. It counts too many
 * rather than too few: it ignores that a path crosses each table once, and at most {@link MixPaths#MAX_HOPS} of them.
 */
final class SpeakersAhead {
	private final CableGraph graph;
	/** By input socket, or by the Master sides a table is left by: voies feeding the same sides go the same ways. */
	private final Map<Object, Set<DevicePos>> known = new HashMap<>();

	SpeakersAhead(CableGraph graph) {
		this.graph = graph;
	}

	/** The speakers a signal entering by {@code in} may reach, that device included. */
	Set<DevicePos> of(SocketRef in) {
		Object key = key(in, SignalPassage.of(graph, in, false));
		Set<DevicePos> speakers = known.get(key);
		if (speakers == null) {
			speakers = search(in);
			known.put(key, speakers);
		}
		return speakers;
	}

	/** Follows every cable after {@code from} once, breadth-first. */
	private Set<DevicePos> search(SocketRef from) {
		Set<DevicePos> speakers = new HashSet<>();
		Set<Object> seen = new HashSet<>();
		Queue<SocketRef> pending = new ArrayDeque<>(List.of(from));
		for (SocketRef in = pending.poll(); in != null; in = pending.poll()) {
			SignalPassage passage = SignalPassage.of(graph, in, false);
			if (!seen.add(key(in, passage))) {
				continue;
			}
			if (passage instanceof SignalPassage.Sounded) {
				speakers.add(in.pos());
			}
			for (SocketRef out : outputs(passage)) {
				graph.at(out).map(segment -> segment.other(out)).ifPresent(pending::add);
			}
		}
		return speakers;
	}

	private static Object key(SocketRef in, SignalPassage passage) {
		return passage instanceof SignalPassage.Mixed mixed ? List.of(mixed.route().master(), mixed.route().masterOuts()) : in;
	}

	/** The sockets a signal leaves by. */
	private static List<SocketRef> outputs(SignalPassage passage) {
		return switch (passage) {
			case SignalPassage.Stopped _ -> List.of();
			case SignalPassage.Sounded sounded -> List.of(sounded.out());
			case SignalPassage.Amplified amplified -> amplified.channels().stream().map(AmpRoutes.Channel::output).toList();
			case SignalPassage.Processed processed -> processed.outputs().stream().map(ProcessorRoutes.Output::out).toList();
			case SignalPassage.Copied copied -> copied.outputs();
			case SignalPassage.Mixed mixed -> {
				List<SocketRef> outs = new ArrayList<>(mixed.route().masterOuts());
				outs.addAll(mixed.route().auxes());
				outs.addAll(mixed.route().matrices());
				yield outs;
			}
		};
	}
}
