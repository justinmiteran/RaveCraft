package com.ravecraft.mod.core.cable;

import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;

/** Takes clips off cables with an empty hand: one clip, or the whole cable at once. */
public final class CableUnclips {
	private CableUnclips() {
	}

	/**
	 * Takes one clip off its cable, as if its block were gone: the cable tightens when it still fits, else it breaks
	 * into loose cables hanging from the clips that remain, and a side with no clip left unplugs. See
	 * {@link CableCuts}.
	 *
	 * @param graph the graph
	 * @param hit the clip, from {@link CableGraph#clipAt}
	 * @param limits the server's limits
	 * @return what became of the cable, with the items given back; nothing when no such cable holds that clip
	 */
	public static Optional<ClipLoss> one(CableGraph graph, ClipHit hit, CableLimits limits) {
		if (hit.loose()) {
			return graph.loose().at(hit.owner()).filter(cable -> holds(cable.clips(), hit))
					.map(cable -> oneOfLoose(graph, cable, hit.index(), limits));
		}
		return laid(graph, hit).map(segment -> oneOfSegment(graph, segment, hit.index(), limits));
	}

	private static ClipLoss oneOfLoose(CableGraph graph, LooseCable cable, int index, CableLimits limits) {
		CableCuts.Pieces pieces = CableCuts.lose(cable, only(cable.clips(), index), graph.store().spot(cable.socket()),
				limits.maxLength());
		graph.store().unplugLoose(cable);
		return CableEdits.settle(graph, cable.color(), List.of(cable.socket().pos()), CableUnits.of(cable), pieces);
	}

	private static ClipLoss oneOfSegment(CableGraph graph, Segment segment, int index, CableLimits limits) {
		CableCuts.Pieces pieces = CableCuts.lose(segment, only(segment.clips(), index), graph.store().spot(segment.a()),
				graph.store().spot(segment.b()), limits.maxLength());
		graph.store().unplugSegment(segment);
		return CableEdits.settle(graph, segment.color(), List.of(segment.a().pos(), segment.b().pos()),
				CableUnits.of(segment), pieces);
	}

	/**
	 * Takes a whole cable out of the world at one of its clips: a cable between two sockets unplugs at both, a loose
	 * cable at its own.
	 *
	 * @param graph the graph
	 * @param hit the clip, from {@link CableGraph#clipAt}
	 * @return the cable's colour, its devices and its value, all given back; nothing when no such cable holds that
	 *         clip
	 */
	public static Optional<ClipLoss> whole(CableGraph graph, ClipHit hit) {
		if (hit.loose()) {
			return graph.loose().at(hit.owner()).filter(cable -> holds(cable.clips(), hit))
					.flatMap(cable -> graph.loose().resume(cable.socket()))
					.map(cable -> new ClipLoss(cable.color(), List.of(cable.socket().pos()), cable.units()));
		}
		return laid(graph, hit).flatMap(segment -> graph.disconnect(segment.a()))
				.map(segment -> new ClipLoss(segment.color(), List.of(segment.a().pos(), segment.b().pos()),
						CableUnits.of(segment)));
	}

	/** The cable between two sockets a hit names, when it holds that clip. */
	private static Optional<Segment> laid(CableGraph graph, ClipHit hit) {
		return graph.at(hit.owner()).filter(segment -> segment.a().equals(hit.owner()) && holds(segment.clips(), hit));
	}

	private static boolean holds(List<Clip> clips, ClipHit hit) {
		return hit.index() >= 0 && hit.index() < clips.size();
	}

	/** The clip at {@code index} of {@code clips} itself, and not an equal one elsewhere in the cable. */
	private static Predicate<Clip> only(List<Clip> clips, int index) {
		Clip taken = clips.get(index);
		return clip -> clip == taken;
	}
}
