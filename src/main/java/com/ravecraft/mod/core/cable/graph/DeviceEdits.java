package com.ravecraft.mod.core.cable.graph;

import com.ravecraft.mod.core.geometry.Vec;
import com.ravecraft.mod.core.cable.clip.CableDrop;
import com.ravecraft.mod.core.cable.clip.CableSpans;
import com.ravecraft.mod.core.cable.clip.Clip;
import com.ravecraft.mod.core.cable.clip.LooseCable;
import com.ravecraft.mod.core.cable.clip.Removal;
import com.ravecraft.mod.core.cable.clip.Segment;
import com.ravecraft.mod.core.cable.device.Device;
import com.ravecraft.mod.core.cable.device.DevicePos;
import com.ravecraft.mod.core.cable.device.SocketPlan;
import com.ravecraft.mod.core.cable.device.SocketRef;
import com.ravecraft.mod.core.cable.device.SocketSpots;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.UnaryOperator;
import java.util.stream.Stream;

/** Edits a cable graph when a device goes: broken, its cables hang where they can; moved, they follow it. */
final class DeviceEdits {
	private DeviceEdits() {
	}

	/**
	 * Removes a device. Each cable between two sockets that has clips becomes a loose cable on its other socket,
	 * hanging from the clip nearest the device; one without clips drops. A loose cable plugged into the device drops.
	 *
	 * @param graph the graph
	 * @param pos the device
	 * @return the loose cables left and the items that fall
	 */
	static Removal remove(CableGraph graph, DevicePos pos) {
		List<LooseCable> left = new ArrayList<>();
		List<CableDrop> drops = new ArrayList<>();
		int sockets = graph.device(pos).map(Device::plan).orElse(SocketPlan.SPEAKER).size();
		for (int socket = 0; socket < sockets; socket++) {
			Removal one = release(graph, new SocketRef(pos, socket));
			left.addAll(one.left());
			drops.addAll(one.drops());
		}
		graph.store().removeDevice(pos);
		return new Removal(left, drops);
	}

	/**
	 * Unplugs the cable of one socket: a clipped cable hangs from its far side, and an unclipped one falls, as does a
	 * loose cable hanging from the socket.
	 *
	 * @param graph the cables
	 * @param near the socket
	 * @return the loose cable left and the items that fall
	 */
	static Removal release(CableGraph graph, SocketRef near) {
		List<LooseCable> left = new ArrayList<>();
		List<CableDrop> drops = new ArrayList<>();
		graph.at(near).ifPresent(segment -> {
			SocketRef far = segment.other(near);
			graph.store().unplugSegment(segment);
			if (segment.clips().isEmpty()) {
				drops.add(new CableDrop(segment.color(), segment.units()));
			} else {
				LooseCable cable = new LooseCable(far, segment.color(), segment.clipsFrom(far));
				graph.store().plugLoose(cable);
				left.add(cable);
			}
			graph.store().forgetAlone(far.pos());
		});
		graph.loose().at(near).ifPresent(cable -> {
			graph.store().unplugLoose(cable);
			drops.add(new CableDrop(cable.color(), cable.units()));
		});
		graph.store().forgetAlone(near.pos());
		return new Removal(left, drops);
	}

	/**
	 * Whether no cable of the moving devices would stretch past the limit.
	 *
	 * @param graph the graph that holds the devices
	 * @param moving where the devices are
	 * @param to where each block goes; a block that stays goes to itself
	 * @param maxLength the longest span allowed
	 * @return true when no cable would be too long; a cable already over the limit may still get shorter
	 */
	static boolean fits(CableGraph graph, Set<DevicePos> moving, UnaryOperator<DevicePos> to, double maxLength) {
		return moving.stream().allMatch(from ->
				graph.segments(from).stream().noneMatch(segment -> stretched(graph, segment, to, maxLength))
						&& hanging(graph, from).noneMatch(cable -> firstSpanStretched(graph, cable, to, maxLength)));
	}

	private static Stream<LooseCable> hanging(CableGraph graph, DevicePos pos) {
		return Stream.of(0, 1).flatMap(socket -> graph.loose().at(new SocketRef(pos, socket)).stream());
	}

	/** Whether the span from the socket of a loose cable to its first clip would get too long, and longer. */
	private static boolean firstSpanStretched(CableGraph graph, LooseCable cable, UnaryOperator<DevicePos> to,
			double maxLength) {
		Vec first = cable.clips().get(0).spot();
		double before = spot(graph, cable.socket()).distance(first);
		double after = spot(graph, cable.socket(), to).distance(first);
		return tooLong(before, after, maxLength);
	}

	private static boolean tooLong(double before, double after, double maxLength) {
		return after > maxLength && after > before;
	}

	/** Plugs the loose cables of the device at {@code from} into the same sockets at {@code to}. */
	static void carryLoose(CableGraph graph, DevicePos from, DevicePos to) {
		for (LooseCable cable : hanging(graph, from).toList()) {
			graph.store().unplugLoose(cable);
			graph.store().plugLoose(new LooseCable(new SocketRef(to, cable.socket().socket()), cable.color(), cable.clips()));
		}
	}

	/** Whether a span ending on a moving device would get too long, and longer. */
	private static boolean stretched(CableGraph graph, Segment segment, UnaryOperator<DevicePos> to, double maxLength) {
		boolean aMoves = !to.apply(segment.a().pos()).equals(segment.a().pos());
		boolean bMoves = !to.apply(segment.b().pos()).equals(segment.b().pos());
		// Both ends go the same way: a single span keeps its length. Clips stay, so the spans to them do not.
		if (aMoves && bMoves && segment.clips().isEmpty()) {
			return false;
		}
		List<Vec> before = CableSpans.points(spot(graph, segment.a()), segment.clips(), spot(graph, segment.b()));
		List<Vec> after = CableSpans.points(spot(graph, segment.a(), to), segment.clips(), spot(graph, segment.b(), to));
		return aMoves && spanStretched(before, after, 1, maxLength)
				|| bMoves && spanStretched(before, after, before.size() - 1, maxLength);
	}

	/** Whether the span ending at point {@code end} would get too long, and longer. */
	private static boolean spanStretched(List<Vec> before, List<Vec> after, int end, double maxLength) {
		return tooLong(before.get(end - 1).distance(before.get(end)), after.get(end - 1).distance(after.get(end)),
				maxLength);
	}

	/** Where a socket would be once its device went where {@code to} says. */
	private static Vec spot(CableGraph graph, SocketRef socket, UnaryOperator<DevicePos> to) {
		Device device = graph.device(socket.pos()).orElseThrow();
		return SocketSpots.of(device, to.apply(socket.pos()), socket.socket());
	}

	/**
	 * Moves the cable of one socket to another, when its first span is not stretched past the limit.
	 *
	 * @param graph the cables
	 * @param from the socket that holds the cable
	 * @param to the free socket it goes to
	 * @param maxLength the longest span allowed
	 * @return true when a cable moved
	 */
	static boolean moveSocket(CableGraph graph, SocketRef from, SocketRef to, double maxLength) {
		if (graph.device(to.pos()).isEmpty() || graph.at(to).isPresent() || graph.loose().at(to).isPresent()) {
			return false;
		}
		Optional<Segment> wired = graph.at(from);
		if (wired.isPresent()) {
			return moveWired(graph, wired.get(), from, to, maxLength);
		}
		return graph.loose().at(from).filter(cable -> moveLoose(graph, cable, to, maxLength)).isPresent();
	}

	/** Moves the end {@code from} of a cable between two sockets to {@code to}, when it still reaches. */
	private static boolean moveWired(CableGraph graph, Segment segment, SocketRef from, SocketRef to, double maxLength) {
		List<Clip> clips = segment.clipsFrom(from);
		SocketRef far = segment.other(from);
		Vec next = clips.isEmpty() ? spot(graph, far) : clips.get(0).spot();
		if (!reaches(graph, from, to, next, maxLength)) {
			return false;
		}
		graph.store().unplugSegment(segment);
		graph.store().plugSegment(new Segment(to, far, segment.color(), clips));
		return true;
	}

	/** Plugs a loose cable into {@code to} instead of its socket, when its first span still reaches. */
	private static boolean moveLoose(CableGraph graph, LooseCable cable, SocketRef to, double maxLength) {
		if (!reaches(graph, cable.socket(), to, cable.clips().get(0).spot(), maxLength)) {
			return false;
		}
		graph.store().unplugLoose(cable);
		graph.store().plugLoose(new LooseCable(to, cable.color(), cable.clips()));
		return true;
	}

	/** Whether the span from {@code to} to {@code next} fits, or is no longer than the one from {@code from}. */
	private static boolean reaches(CableGraph graph, SocketRef from, SocketRef to, Vec next, double maxLength) {
		double after = spot(graph, to).distance(next);
		return after <= maxLength || after <= spot(graph, from).distance(next);
	}

	private static Vec spot(CableGraph graph, SocketRef socket) {
		return spot(graph, socket, UnaryOperator.identity());
	}

	static Segment moved(Segment segment, DevicePos from, DevicePos to) {
		return new Segment(moved(segment.a(), from, to), moved(segment.b(), from, to), segment.color(), segment.clips());
	}

	private static SocketRef moved(SocketRef socket, DevicePos from, DevicePos to) {
		return socket.pos().equals(from) ? new SocketRef(to, socket.socket()) : socket;
	}
}
