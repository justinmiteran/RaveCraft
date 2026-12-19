package com.ravecraft.mod.core.sockets;

import com.ravecraft.mod.core.cable.clip.Segment;
import com.ravecraft.mod.core.cable.device.Device;
import com.ravecraft.mod.core.cable.device.DevicePos;
import com.ravecraft.mod.core.cable.device.SocketPlan;
import com.ravecraft.mod.core.cable.device.SocketRef;
import com.ravecraft.mod.core.cable.graph.CableGraph;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * What a socket's cable leads to.
 *
 * @param segment the cable plugged into the socket
 * @param far the socket at its far end
 * @param first the device at its far end
 * @param speakers the speakers in a row from the socket, nearest first
 */
record SocketChain(Segment segment, SocketRef far, Device first, List<DevicePos> speakers) {
	SocketChain {
		speakers = List.copyOf(speakers);
	}

	/**
	 * Follows a socket's cable through the speakers behind it, until another kind of device, a free socket,
	 * the block itself, or a speaker already met.
	 *
	 * @param graph the cables
	 * @param socket the socket
	 * @return the chain, or nothing when the socket is free
	 */
	static Optional<SocketChain> of(CableGraph graph, SocketRef socket) {
		Optional<Segment> segment = graph.at(socket);
		if (segment.isEmpty()) {
			return Optional.empty();
		}
		SocketRef far = segment.get().other(socket);
		return graph.device(far.pos())
				.map(first -> new SocketChain(segment.get(), far, first, speakers(graph, socket.pos(), far)));
	}

	private static List<DevicePos> speakers(CableGraph graph, DevicePos start, SocketRef far) {
		List<DevicePos> speakers = new ArrayList<>();
		Set<DevicePos> seen = new HashSet<>();
		Optional<SocketRef> at = Optional.of(far);
		while (at.isPresent() && isNewSpeaker(graph, at.get().pos(), start, seen)) {
			SocketRef entry = at.get();
			speakers.add(entry.pos());
			SocketRef exit = new SocketRef(entry.pos(), SocketPlan.SPEAKER.partner(entry.socket()).orElseThrow());
			at = graph.at(exit).map(next -> next.other(exit));
		}
		return speakers;
	}

	private static boolean isNewSpeaker(CableGraph graph, DevicePos pos, DevicePos start, Set<DevicePos> seen) {
		return !pos.equals(start) && graph.device(pos).filter(Device.Speaker.class::isInstance).isPresent()
				&& seen.add(pos);
	}

	/**
	 * The far end as the popup shows it.
	 *
	 * @param graph the cables
	 * @return the peer
	 */
	Peer.Linked peer(CableGraph graph) {
		long kinds = speakers.stream().map(graph::device).flatMap(Optional::stream).map(PeerKind::of).distinct().count();
		return new Peer.Linked(PeerKind.of(first), Math.max(1, speakers.size()), segment.color(), kinds > 1);
	}
}
