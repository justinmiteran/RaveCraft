package com.ravecraft.mod.core.cable;

import com.ravecraft.mod.core.acoustics.Vec;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;

/**
 * Edits a cable graph at its clips: finds the clip a player aims at, takes clips off by hand, and settles the cables
 * of a block that lost faces. The arithmetic of the pieces is in {@link CableCuts}.
 */
public final class ClipEdits {
	private ClipEdits() {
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
				Vec from = graph.spot(segment.a());
				Vec to = graph.spot(segment.b());
				CableCuts.Pieces pieces = CableCuts.lose(segment, gone, from, to, limits.maxLength());
				graph.unplugSegment(segment);
				losses.add(settle(graph, segment.color(), List.of(segment.a().pos(), segment.b().pos()),
						segment.units(), pieces));
			}
		}
		for (LooseCable cable : List.copyOf(graph.allLoose())) {
			if (cable.clips().stream().anyMatch(gone)) {
				CableCuts.Pieces pieces = CableCuts.lose(cable, gone, graph.spot(cable.socket()), limits.maxLength());
				graph.unplugLoose(cable);
				losses.add(settle(graph, cable.color(), List.of(cable.socket().pos()), cable.units(), pieces));
			}
		}
		return losses;
	}

	/** Plugs the pieces that replace a cable, forgets devices no cable holds, and counts what falls. */
	static ClipLoss settle(CableGraph graph, int color, List<DevicePos> ends, int units,
			CableCuts.Pieces pieces) {
		pieces.segments().forEach(graph::plugSegment);
		pieces.loose().forEach(graph::plugLoose);
		ends.forEach(graph::forgetAlone);
		return new ClipLoss(color, ends, units - pieces.units());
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
	public static Optional<ClipLoss> unclipOne(CableGraph graph, ClipHit hit, CableLimits limits) {
		if (hit.loose()) {
			return graph.loose(hit.owner()).filter(cable -> holds(cable.clips(), hit))
					.map(cable -> oneOfLoose(graph, cable, hit.index(), limits));
		}
		return laid(graph, hit).map(segment -> oneOfSegment(graph, segment, hit.index(), limits));
	}

	private static ClipLoss oneOfLoose(CableGraph graph, LooseCable cable, int index, CableLimits limits) {
		CableCuts.Pieces pieces = CableCuts.lose(cable, only(cable.clips(), index), graph.spot(cable.socket()),
				limits.maxLength());
		graph.unplugLoose(cable);
		return settle(graph, cable.color(), List.of(cable.socket().pos()), cable.units(), pieces);
	}

	private static ClipLoss oneOfSegment(CableGraph graph, Segment segment, int index, CableLimits limits) {
		CableCuts.Pieces pieces = CableCuts.lose(segment, only(segment.clips(), index), graph.spot(segment.a()),
				graph.spot(segment.b()), limits.maxLength());
		graph.unplugSegment(segment);
		return settle(graph, segment.color(), List.of(segment.a().pos(), segment.b().pos()),
				segment.units(), pieces);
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
	public static Optional<ClipLoss> unclipWhole(CableGraph graph, ClipHit hit) {
		if (hit.loose()) {
			return graph.loose(hit.owner()).filter(cable -> holds(cable.clips(), hit))
					.flatMap(cable -> graph.resume(cable.socket()))
					.map(cable -> new ClipLoss(cable.color(), List.of(cable.socket().pos()), cable.units()));
		}
		return laid(graph, hit).flatMap(segment -> graph.disconnect(segment.a()))
				.map(segment -> new ClipLoss(segment.color(), List.of(segment.a().pos(), segment.b().pos()),
						segment.units()));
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

	/**
	 * The clip nearest to a point on one face of one block.
	 *
	 * @param segments the cables between two sockets
	 * @param loose the loose cables
	 * @param host the block aimed at
	 * @param face the face aimed at
	 * @param hit the aimed point, in the world
	 * @param reach the farthest a clip may be from the point
	 * @return the nearest clip within reach, or nothing
	 */
	static Optional<ClipHit> nearest(Collection<Segment> segments, Collection<LooseCable> loose, DevicePos host,
			ClipFace face, Vec hit, double reach) {
		Search search = new Search(host, face, hit, reach);
		segments.forEach(segment -> search.offer(segment.clips(), segment.a(), false));
		loose.forEach(cable -> search.offer(cable.clips(), cable.socket(), true));
		return Optional.ofNullable(search.best);
	}

	/** A search for the nearest clip to an aimed point, among all the clips of a graph. */
	private static final class Search {
		private final DevicePos host;
		private final ClipFace face;
		private final Vec aimed;
		private final double reach;
		private double distance = Double.POSITIVE_INFINITY;
		private ClipHit best;

		private Search(DevicePos host, ClipFace face, Vec aimed, double reach) {
			this.host = host;
			this.face = face;
			this.aimed = aimed;
			this.reach = reach;
		}

		private void offer(List<Clip> clips, SocketRef owner, boolean isLoose) {
			for (int i = 0; i < clips.size(); i++) {
				Clip clip = clips.get(i);
				double d = clip.spot().distance(aimed);
				if (clip.sitsOn(host, face) && d <= reach && d < distance) {
					distance = d;
					best = new ClipHit(owner, i, isLoose);
				}
			}
		}
	}
}
