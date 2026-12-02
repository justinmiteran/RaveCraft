package com.ravecraft.mod.core.cable;

import com.ravecraft.mod.core.acoustics.Vec;
import java.util.List;
import java.util.stream.Stream;

/** Judges whether the device of a cable graph may move without stretching its cables. */
final class CableMoves {
	private CableMoves() {
	}

	/**
	 * Whether no cable of a device would stretch past the limit when it moves.
	 *
	 * @param graph the graph that holds the device
	 * @param from where the device is
	 * @param to where it would go
	 * @param maxLength the longest span allowed
	 * @return true when no cable would be too long; a cable already over the limit may still get shorter
	 */
	static boolean fits(CableGraph graph, DevicePos from, DevicePos to, double maxLength) {
		return graph.segments(from).stream().noneMatch(segment -> stretched(graph, segment, from, to, maxLength))
				&& hanging(graph, from).noneMatch(cable -> firstSpanStretched(graph, cable, from, to, maxLength));
	}

	private static Stream<LooseCable> hanging(CableGraph graph, DevicePos pos) {
		return Stream.of(0, 1).flatMap(socket -> graph.loose().at(new SocketRef(pos, socket)).stream());
	}

	/** Whether the span from the socket of a loose cable to its first clip would get too long, and longer. */
	private static boolean firstSpanStretched(CableGraph graph, LooseCable cable, DevicePos from, DevicePos to,
			double maxLength) {
		Vec first = cable.clips().get(0).spot();
		Device device = graph.device(from).orElseThrow();
		double before = SocketSpots.distance(SocketSpots.of(device, from, cable.socket().socket()), first);
		double after = SocketSpots.distance(SocketSpots.of(device, to, cable.socket().socket()), first);
		return after > maxLength && after > before;
	}

	/** Plugs the loose cables of the device at {@code from} into the same sockets at {@code to}. */
	static void carryLoose(CableGraph graph, DevicePos from, DevicePos to) {
		for (LooseCable cable : hanging(graph, from).toList()) {
			graph.store().unplugLoose(cable);
			graph.store().plugLoose(new LooseCable(new SocketRef(to, cable.socket().socket()), cable.color(), cable.clips()));
		}
	}

	private static boolean stretched(CableGraph graph, Segment segment, DevicePos from, DevicePos to, double maxLength) {
		double before = touching(graph, segment, from, from, from);
		double after = touching(graph, moved(segment, from, to), from, to, to);
		return after > maxLength && after > before;
	}

	/**
	 * The longest span of {@code segment} that ends at the device standing at {@code device}, where the device of
	 * {@code from} stands at {@code to}.
	 */
	private static double touching(CableGraph graph, Segment segment, DevicePos from, DevicePos to, DevicePos device) {
		List<Vec> points = CableSpans.points(spot(graph, segment.a(), from, to), segment.clips(),
				spot(graph, segment.b(), from, to));
		int last = points.size() - 1;
		double longest = 0;
		if (segment.a().pos().equals(device)) {
			longest = SocketSpots.distance(points.get(0), points.get(1));
		}
		if (segment.b().pos().equals(device)) {
			longest = Math.max(longest, SocketSpots.distance(points.get(last - 1), points.get(last)));
		}
		return longest;
	}

	private static Vec spot(CableGraph graph, SocketRef socket, DevicePos from, DevicePos to) {
		Device device = graph.device(socket.pos().equals(to) ? from : socket.pos()).orElseThrow();
		return SocketSpots.of(device, socket.pos(), socket.socket());
	}

	static Segment moved(Segment segment, DevicePos from, DevicePos to) {
		return new Segment(moved(segment.a(), from, to), moved(segment.b(), from, to), segment.color(), segment.clips());
	}

	private static SocketRef moved(SocketRef socket, DevicePos from, DevicePos to) {
		return socket.pos().equals(from) ? new SocketRef(to, socket.socket()) : socket;
	}
}
