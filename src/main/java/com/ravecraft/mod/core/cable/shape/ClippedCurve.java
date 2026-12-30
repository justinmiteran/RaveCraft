package com.ravecraft.mod.core.cable.shape;

import com.ravecraft.mod.core.geometry.Vec;
import com.ravecraft.mod.core.cable.clip.Clip;
import com.ravecraft.mod.core.cable.device.DevicePos;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** The shape of a cable held by clips: one hanging span between each two neighbouring points. */
public final class ClippedCurve {
	private ClippedCurve() {
	}

	/**
	 * The points of a cable from its first point to its last through its clips, a catenary for each span; the points
	 * shared by two spans appear once. Between two clips, the cable goes around the block in the straight way (see
	 * {@link Detour}). A span ending at a clip is never lifted above its highest point by the block
	 * that clip holds on to, so that a cable turning around the corner of that block does not climb it.
	 *
	 * @param first where the cable starts: a plug's tip
	 * @param clips its clips, from the start
	 * @param last where it ends: a plug's tip or a hand
	 * @param ground what it rests on
	 * @return the points, from {@code first} to {@code last}
	 */
	public static List<Vec> points(Vec first, List<Clip> clips, Vec last, CableCurve.Ground ground) {
		List<Vec> anchors = anchors(first, clips, last);
		List<Vec> points = new ArrayList<>();
		points.add(first);
		for (int i = 0; i + 1 < anchors.size(); i++) {
			Vec a = anchors.get(i);
			Vec b = anchors.get(i + 1);
			if (a.equals(b)) {
				continue;
			}
			List<Vec> stops = new ArrayList<>(turns(clips, i, ground));
			stops.add(b);
			double highest = stops.stream().mapToDouble(Vec::y).reduce(a.y(), Math::max);
			CableCurve.Ground rest = capped(ground, hosts(clips, i), highest);
			Vec start = a;
			for (Vec stop : stops) {
				hang(points, start, stop, rest);
				start = stop;
			}
		}
		return points;
	}

	/** Adds the points of a cable hanging from {@code a}, already there, to {@code b}. */
	private static void hang(List<Vec> points, Vec a, Vec b, CableCurve.Ground ground) {
		List<Vec> span = CableCurve.points(a, b, ground);
		points.addAll(span.subList(1, span.size()));
	}

	/** Where span {@code span} turns around what is in its way: only between two clips. */
	private static List<Vec> turns(List<Clip> clips, int span, CableCurve.Ground ground) {
		return span == 0 || span == clips.size() ? List.of()
				: way(clips.get(span - 1), clips.get(span), ground).orElse(List.of());
	}

	/**
	 * Whether a cable can go from one clip to the next without running through a block.
	 *
	 * @param from the clip the cable comes from
	 * @param to the clip it goes to
	 * @param ground the solid blocks
	 * @return false when blocks are in the way and no way around them was found
	 */
	public static boolean passes(Clip from, Clip to, CableCurve.Ground ground) {
		return way(from, to, ground).isPresent();
	}

	/** Where a cable turns between two clips: nowhere when it hangs clear or lies over what is between them. */
	private static Optional<List<Vec>> way(Clip from, Clip to, CableCurve.Ground ground) {
		Vec a = from.spot();
		Vec b = to.spot();
		if (!Detour.blocked(a, b, ground)) {
			return Optional.of(List.of());
		}
		CableCurve.Ground rest = capped(ground, List.of(from.host(), to.host()), Math.max(a.y(), b.y()));
		return Detour.crosses(CableCurve.points(a, b, rest), ground) ? Detour.between(from, to, ground) : Optional.of(List.of());
	}

	/** The blocks holding the clips at the ends of span {@code span}: the clip before it and the clip after it. */
	private static List<DevicePos> hosts(List<Clip> clips, int span) {
		List<DevicePos> hosts = new ArrayList<>(2);
		if (span > 0) {
			hosts.add(clips.get(span - 1).host());
		}
		if (span < clips.size()) {
			hosts.add(clips.get(span).host());
		}
		return hosts;
	}

	/**
	 * {@code ground}, except that inside {@code hosts} it never lifts a cable above {@code highest}: it may lie on the
	 * top of a host block, but not climb onto one taller than its ends.
	 *
	 * @param ground the ground
	 * @param hosts the blocks the span's clips hold on to
	 * @param highest the height of the span's higher end
	 * @return that ground
	 */
	static CableCurve.Ground capped(CableCurve.Ground ground, List<DevicePos> hosts, double highest) {
		if (hosts.isEmpty()) {
			return ground;
		}
		double cap = highest - CableCurve.REST;
		return (x, y, z) -> {
			double top = ground.top(x, y, z);
			return Double.isNaN(top) || !inside(hosts, x, y, z) ? top : Math.min(top, cap);
		};
	}

	private static boolean inside(List<DevicePos> hosts, double x, double y, double z) {
		int bx = (int) Math.floor(x);
		int by = (int) Math.floor(y);
		int bz = (int) Math.floor(z);
		for (DevicePos host : hosts) {
			if (host.x() == bx && host.y() == by && host.z() == bz) {
				return true;
			}
		}
		return false;
	}

	/**
	 * The points a cable passes through: its first point, each clip, its last point.
	 *
	 * @param first where the cable starts
	 * @param clips its clips, from the start
	 * @param last where it ends
	 * @return those points, in order
	 */
	public static List<Vec> anchors(Vec first, List<Clip> clips, Vec last) {
		List<Vec> anchors = new ArrayList<>(clips.size() + 2);
		anchors.add(first);
		for (Clip clip : clips) {
			anchors.add(clip.spot());
		}
		anchors.add(last);
		return anchors;
	}
}
