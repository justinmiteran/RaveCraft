package com.ravecraft.mod.core.cable.shape;

import com.ravecraft.mod.core.geometry.Vec;
import com.ravecraft.mod.core.cable.clip.Clip;
import com.ravecraft.mod.core.cable.clip.ClipCorner;
import com.ravecraft.mod.core.cable.device.DevicePos;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** The shape of a cable held by clips: one hanging span between each two neighbouring points. */
public final class ClippedCurve {
	/** How many points of the straight way between two clips are checked for a block. */
	private static final int SAMPLES = 32;

	private ClippedCurve() {
	}

	/**
	 * The points of a cable from its first point to its last through its clips, a catenary for each span; the points
	 * shared by two spans appear once. Between two clips on either side of an edge, the cable goes around that edge when
	 * the straight way runs through a block. A span ending at a clip is never lifted above its higher end by the block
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
			List<DevicePos> hosts = hosts(clips, i);
			CableCurve.Ground rest = capped(ground, hosts, Math.max(a.y(), b.y()));
			Vec start = a;
			Optional<Vec> corner = corner(clips, i, ground);
			if (corner.isPresent()) {
				hang(points, a, corner.get(), rest);
				start = corner.get();
			}
			hang(points, start, b, rest);
		}
		return points;
	}

	/** Adds the points of a cable hanging from {@code a}, already there, to {@code b}. */
	private static void hang(List<Vec> points, Vec a, Vec b, CableCurve.Ground ground) {
		List<Vec> span = CableCurve.points(a, b, ground);
		points.addAll(span.subList(1, span.size()));
	}

	/** Where span {@code span} turns around an edge: only between two clips, and when a block is in the straight way. */
	private static Optional<Vec> corner(List<Clip> clips, int span, CableCurve.Ground ground) {
		if (span == 0 || span == clips.size()) {
			return Optional.empty();
		}
		Clip from = clips.get(span - 1);
		Clip to = clips.get(span);
		return ClipCorner.between(from, to).filter(corner -> blocked(from.spot(), to.spot(), ground));
	}

	/** Whether the straight way from {@code a} to {@code b} runs through something solid. */
	private static boolean blocked(Vec a, Vec b, CableCurve.Ground ground) {
		for (int i = 1; i < SAMPLES; i++) {
			double part = (double) i / SAMPLES;
			double top = ground.top(a.x() + (b.x() - a.x()) * part, a.y() + (b.y() - a.y()) * part,
					a.z() + (b.z() - a.z()) * part);
			if (!Double.isNaN(top)) {
				return true;
			}
		}
		return false;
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
