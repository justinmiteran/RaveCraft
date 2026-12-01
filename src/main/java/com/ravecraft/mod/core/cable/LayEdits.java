package com.ravecraft.mod.core.cable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

/** Edits a cable graph for the cable in a player's hand: takes it at a clip, and welds it onto a loose end. */
public final class LayEdits {
	private LayEdits() {
	}

	/**
	 * The socket the lay of {@link CableGraph#pick} would start from, without changing the graph.
	 *
	 * @param graph the graph
	 * @param hit the clip, from {@link CableGraph#clipAt}
	 * @return the socket of a loose cable, or the one of the side of a cut that goes to the hand; nothing when no such
	 *         cable holds that clip
	 */
	public static Optional<SocketRef> start(CableGraph graph, ClipHit hit) {
		if (hit.loose()) {
			return graph.loose(hit.owner()).map(LooseCable::socket);
		}
		return graph.at(hit.owner())
				.filter(segment -> segment.a().equals(hit.owner()) && hit.index() >= 0
						&& hit.index() < segment.clips().size())
				.map(segment -> CableCuts.cut(segment, hit.index()).hand().start());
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
		Optional<LooseCable> found = graph.loose(looseSocket);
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
		graph.unplugLoose(cable);
		ConnectResult result = graph.connect(start, new CableEnd(looseSocket, device.get()), lay.color(), clips, limits);
		if (result != ConnectResult.CONNECTED) {
			graph.plugLoose(cable);
		}
		return result;
	}

	/**
	 * Takes a cable at a clip, and removes from the graph what goes to the hand.
	 *
	 * @param graph the graph
	 * @param hit the clip
	 * @return the hand, what stays and the refund
	 * @throws IllegalArgumentException when no such cable is there
	 */
	static Cut pick(CableGraph graph, ClipHit hit) {
		if (hit.loose()) {
			LooseCable cable = graph.loose(hit.owner()).orElseThrow(() -> new IllegalArgumentException("No loose cable"));
			checkIndex(hit, cable.clips().size());
			graph.unplugLoose(cable);
			graph.forgetAlone(cable.socket().pos());
			return CableCuts.rewind(cable, hit.index());
		}
		Segment segment = graph.at(hit.owner()).orElseThrow(() -> new IllegalArgumentException("No cable"));
		if (!segment.a().equals(hit.owner())) {
			throw new IllegalArgumentException("Not the first socket of the cable: " + hit.owner());
		}
		checkIndex(hit, segment.clips().size());
		Cut cut = CableCuts.cut(segment, hit.index());
		graph.unplugSegment(segment);
		cut.left().ifPresent(graph::plugLoose);
		graph.forgetAlone(segment.a().pos());
		graph.forgetAlone(segment.b().pos());
		return cut;
	}

	private static void checkIndex(ClipHit hit, int clips) {
		if (hit.index() < 0 || hit.index() >= clips) {
			throw new IllegalArgumentException("No clip " + hit.index() + " among " + clips);
		}
	}
}
