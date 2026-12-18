package com.ravecraft.mod.core.cable.graph;

import com.ravecraft.mod.core.acoustics.Vec;
import com.ravecraft.mod.core.cable.clip.Clip;
import com.ravecraft.mod.core.cable.clip.LooseCable;
import com.ravecraft.mod.core.cable.shape.CableCurve;
import com.ravecraft.mod.core.cable.shape.LooseTail;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;

/**
 * Aims a loose end widely: a click anywhere within {@link LooseTail#LENGTH} of its last clip or of the tail that hangs
 * or trails from it takes it. The server and the client both ask this, so that they agree on the click.
 */
public final class LooseAim {
	/** Under this squared length a piece of the tail is a point. */
	private static final double POINT = 1.0E-12;
	/** How far from its last clip a loose end can be aimed: its tail, its plug and the aim around them. */
	public static final double NEAR = 1.2;

	private LooseAim() {
	}

	/**
	 * How far a point is from the free end of a loose cable: from its last clip, or from the tail past it.
	 *
	 * @param previous the cable's point just before its last clip: the clip before it, or its socket
	 * @param end the spot of its last clip
	 * @param ground what the tail rests on
	 * @param hit the aimed point
	 * @return the distance, in blocks
	 */
	public static double distance(Vec previous, Vec end, CableCurve.Ground ground, Vec hit) {
		List<Vec> points = new ArrayList<>();
		points.add(end);
		points.addAll(LooseTail.of(previous, end, ground).points());
		double best = end.distance(hit);
		for (int i = 1; i < points.size(); i++) {
			best = Math.min(best, toPiece(points.get(i - 1), points.get(i), hit));
		}
		return best;
	}

	/**
	 * Whether a point aims the free end of a loose cable.
	 *
	 * @param previous the cable's point just before its last clip
	 * @param end the spot of its last clip
	 * @param ground what the tail rests on
	 * @param hit the aimed point
	 * @return true when the point is within {@link LooseTail#LENGTH} of the end or its tail
	 */
	public static boolean aims(Vec previous, Vec end, CableCurve.Ground ground, Vec hit) {
		return distance(previous, end, ground, hit) <= LooseTail.LENGTH;
	}

	/**
	 * The point just before the last clip of a loose cable.
	 *
	 * @param socket where its socket is
	 * @param clips its clips, from the socket
	 * @return the clip before the last one, or the socket when the cable has a single clip
	 */
	public static Vec previous(Vec socket, List<Clip> clips) {
		return clips.size() > 1 ? clips.get(clips.size() - 2).spot() : socket;
	}

	/**
	 * Whether the last clip of a loose cable is near enough a point for its tail to be worth building: no tail
	 * reaches farther than {@link #NEAR} from its clip, plug and aim included.
	 *
	 * @param end the spot of its last clip
	 * @param hit the aimed point
	 * @return true when the end may be aimed
	 */
	public static boolean near(Vec end, Vec hit) {
		return end.distance(hit) <= NEAR;
	}

	/**
	 * The loose cable whose free end a point aims, the nearest one when several do. Only the ends {@link #near} the
	 * point and {@code loaded} have their tail built, so that the ground of a far or unloaded end is never asked.
	 *
	 * @param graph the graph
	 * @param ground what the tails rest on
	 * @param hit the aimed point
	 * @param loaded whether the end of a cable is loaded, which must not load it
	 * @return that cable, or nothing
	 */
	public static Optional<LooseCable> nearest(CableGraph graph, CableCurve.Ground ground, Vec hit,
			Predicate<LooseCable> loaded) {
		LooseCable best = null;
		double distance = LooseTail.LENGTH;
		for (LooseCable cable : graph.loose().all()) {
			if (!near(cable.end().spot(), hit) || !loaded.test(cable)) {
				continue;
			}
			Vec previous = previous(graph.store().spot(cable.socket()), cable.clips());
			double d = distance(previous, cable.end().spot(), ground, hit);
			if (d <= distance) {
				distance = d;
				best = cable;
			}
		}
		return Optional.ofNullable(best);
	}

	/** The distance from {@code p} to the piece from {@code a} to {@code b}. */
	private static double toPiece(Vec a, Vec b, Vec p) {
		double dx = b.x() - a.x();
		double dy = b.y() - a.y();
		double dz = b.z() - a.z();
		double length = dx * dx + dy * dy + dz * dz;
		if (length < POINT) {
			return a.distance(p);
		}
		double t = ((p.x() - a.x()) * dx + (p.y() - a.y()) * dy + (p.z() - a.z()) * dz) / length;
		double along = Math.clamp(t, 0, 1);
		return new Vec(a.x() + dx * along, a.y() + dy * along, a.z() + dz * along).distance(p);
	}
}
