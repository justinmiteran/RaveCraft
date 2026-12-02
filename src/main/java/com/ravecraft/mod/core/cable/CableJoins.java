package com.ravecraft.mod.core.cable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

/** Welds a cable in hand onto a loose end. */
final class CableJoins {
	private CableJoins() {
	}

	/**
	 * Joins a lay to a loose cable: the cable laid runs from the start of the lay, through its clips, then through
	 * the clips of the loose cable in reverse order, to the socket of the loose cable. The loose cable is replaced.
	 *
	 * @param graph the graph
	 * @param start the socket the lay is plugged into, and its device
	 * @param lay the cable in hand
	 * @param looseSocket the socket of the loose cable aimed at
	 * @param limits the server's limits
	 * @return {@link ConnectResult#CONNECTED}, or why nothing changed
	 * @throws IllegalArgumentException when {@code start} is not the socket the lay is plugged into
	 */
	static ConnectResult join(CableGraph graph, CableEnd start, Lay lay, SocketRef looseSocket, CableLimits limits) {
		if (!start.socket().equals(lay.start())) {
			throw new IllegalArgumentException("The start " + start.socket() + " is not the socket of the lay " + lay.start());
		}
		Optional<LooseCable> found = graph.loose().at(looseSocket);
		Optional<Device> device = graph.device(looseSocket.pos());
		if (found.isEmpty() || device.isEmpty()) {
			return ConnectResult.NO_FREE_SOCKET;
		}
		LooseCable cable = found.get();
		List<Clip> clips = new ArrayList<>(lay.clips());
		List<Clip> hanging = new ArrayList<>(cable.clips());
		Collections.reverse(hanging);
		clips.addAll(hanging);
		if (clips.size() > Math.min(limits.maxClips(), Segment.MAX_CLIPS)) {
			return ConnectResult.TOO_MANY_CLIPS;
		}
		graph.store().unplugLoose(cable);
		ConnectResult result = graph.connect(start, new CableEnd(looseSocket, device.get()), lay.color(), clips, limits);
		if (result != ConnectResult.CONNECTED) {
			graph.store().plugLoose(cable);
		}
		return result;
	}
}
