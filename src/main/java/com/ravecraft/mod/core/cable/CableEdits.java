package com.ravecraft.mod.core.cable;

import com.ravecraft.mod.core.acoustics.Vec;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/** Applies to a cable graph the pieces {@link CableCuts} works out. */
final class CableEdits {
	private CableEdits() {
	}

	/**
	 * Replaces every cable that holds a lost clip by what stays of it.
	 *
	 * @param graph the graph
	 * @param host the block that lost faces
	 * @param lost whether a face of that block can no longer hold a clip
	 * @param limits the server's limits
	 * @return what became of each cable that lost clips
	 */
	static List<ClipLoss> lose(CableGraph graph, DevicePos host, Predicate<ClipFace> lost, CableLimits limits) {
		Predicate<Clip> gone = clip -> clip.host().equals(host) && lost.test(clip.face());
		List<ClipLoss> losses = new ArrayList<>();
		for (Segment segment : graph.all()) {
			if (segment.clips().stream().anyMatch(gone)) {
				Vec from = graph.store().spot(segment.a());
				Vec to = graph.store().spot(segment.b());
				CableCuts.Pieces pieces = CableCuts.lose(segment, gone, from, to, limits.maxLength());
				graph.store().unplugSegment(segment);
				losses.add(settle(graph, segment.color(), List.of(segment.a().pos(), segment.b().pos()),
						CableUnits.of(segment), pieces));
			}
		}
		for (LooseCable cable : List.copyOf(graph.loose().all())) {
			if (cable.clips().stream().anyMatch(gone)) {
				CableCuts.Pieces pieces = CableCuts.lose(cable, gone, graph.store().spot(cable.socket()), limits.maxLength());
				graph.store().unplugLoose(cable);
				losses.add(settle(graph, cable.color(), List.of(cable.socket().pos()), CableUnits.of(cable), pieces));
			}
		}
		return losses;
	}

	/** Plugs the pieces that replace a cable, forgets devices no cable holds, and counts what falls. */
	static ClipLoss settle(CableGraph graph, int color, List<DevicePos> ends, int units,
			CableCuts.Pieces pieces) {
		pieces.segments().forEach(graph.store()::plugSegment);
		pieces.loose().forEach(graph.store()::plugLoose);
		ends.forEach(graph.store()::forgetAlone);
		return new ClipLoss(color, ends, units - pieces.units());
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
			LooseCable cable = graph.loose().at(hit.owner()).orElseThrow(() -> new IllegalArgumentException("No loose cable"));
			checkIndex(hit, cable.clips().size());
			graph.store().unplugLoose(cable);
			graph.store().forgetAlone(cable.socket().pos());
			return CableCuts.rewind(cable, hit.index());
		}
		Segment segment = graph.at(hit.owner()).orElseThrow(() -> new IllegalArgumentException("No cable"));
		if (!segment.a().equals(hit.owner())) {
			throw new IllegalArgumentException("Not the first socket of the cable: " + hit.owner());
		}
		checkIndex(hit, segment.clips().size());
		Cut cut = CableCuts.cut(segment, hit.index());
		graph.store().unplugSegment(segment);
		cut.left().ifPresent(graph.store()::plugLoose);
		graph.store().forgetAlone(segment.a().pos());
		graph.store().forgetAlone(segment.b().pos());
		return cut;
	}

	private static void checkIndex(ClipHit hit, int clips) {
		if (hit.index() < 0 || hit.index() >= clips) {
			throw new IllegalArgumentException("No clip " + hit.index() + " among " + clips);
		}
	}
}
