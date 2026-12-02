package com.ravecraft.mod.core.cable;

import java.util.Optional;

/** Where a cable taken at a clip would be laid on from, worked out before anything is taken. */
public final class CablePicks {
	private CablePicks() {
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
			return graph.loose().at(hit.owner()).map(LooseCable::socket);
		}
		return graph.at(hit.owner())
				.filter(segment -> segment.a().equals(hit.owner()) && hit.index() >= 0
						&& hit.index() < segment.clips().size())
				.map(segment -> CableCuts.cut(segment, hit.index()).hand().start());
	}
}
