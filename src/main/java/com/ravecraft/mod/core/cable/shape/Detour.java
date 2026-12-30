package com.ravecraft.mod.core.cable.shape;

import com.ravecraft.mod.core.Pixels;
import com.ravecraft.mod.core.cable.clip.Clip;
import com.ravecraft.mod.core.cable.clip.ClipCorner;
import com.ravecraft.mod.core.cable.clip.ClipFace;
import com.ravecraft.mod.core.geometry.Vec;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

/** The way a cable takes between two clips when a block is in the straight way: around an edge, or past the block. */
final class Detour {
	/** How many points of a straight way are checked for a block. */
	private static final int SAMPLES = 32;
	/** How many blocks past the first clip's host the edge of the obstacle is looked for. */
	private static final int REACH = 8;
	/** The part left out at each end of a piece, which may graze the edge it lies on. */
	private static final double INSIDE = 0.1;

	private Detour() {
	}

	/**
	 * The points a cable turns at between two clips with a block in the straight way.
	 *
	 * @param from the clip the cable comes from
	 * @param to the clip it goes to
	 * @param ground the solid blocks
	 * @return those points in order, or nothing when no way around was found
	 */
	static Optional<List<Vec>> between(Clip from, Clip to, CableCurve.Ground ground) {
		Optional<List<Vec>> corner = ClipCorner.between(from, to).map(List::of)
				.filter(turns -> open(from.spot(), turns, to.spot(), ground));
		return corner.isPresent() ? corner : Stream.of(from.face(), to.face()).distinct()
				.flatMap(across -> Arrays.stream(ClipFace.values()).filter(across::squareTo)
						.flatMap(way -> past(from, to, new Side(across.normal(), way.normal()), ground).stream()))
				.min(Comparator.comparingDouble(turns -> length(from.spot(), turns, to.spot())));
	}

	/**
	 * Whether a shaped cable runs through something solid. A piece shorter than a pixel only grazes the edge it lies on.
	 *
	 * @param points the cable's points
	 * @param ground the solid blocks
	 * @return true when the middle part of one of its pieces is inside a block
	 */
	static boolean crosses(List<Vec> points, CableCurve.Ground ground) {
		for (int i = 1; i < points.size(); i++) {
			Vec a = points.get(i - 1);
			Vec b = points.get(i);
			if (a.distance(b) > Pixels.ONE && blocked(mix(a, b, INSIDE), mix(a, b, 1 - INSIDE), ground)) {
				return true;
			}
		}
		return false;
	}

	/**
	 * One side to pass an obstacle on.
	 *
	 * @param across the direction the cable crosses the obstacle's thickness in, either way
	 * @param way the direction it leaves the obstacle in, square to {@code across}
	 */
	private record Side(Vec across, Vec way) {
	}

	/** The two turns past the first edge met on {@code side} with an open way around it. */
	private static Optional<List<Vec>> past(Clip from, Clip to, Side side, CableCurve.Ground ground) {
		for (int blocks = 0; blocks < REACH; blocks++) {
			List<Vec> turns = turns(from, to, side, blocks);
			if (open(from.spot(), turns, to.spot(), ground)) {
				return Optional.of(turns);
			}
		}
		return Optional.empty();
	}

	/** The turns one pixel off the face {@code blocks} blocks past the first clip's host, on the shortest way. */
	private static List<Vec> turns(Clip from, Clip to, Side side, int blocks) {
		Vec way = side.way();
		Vec a = from.spot();
		Vec b = to.spot();
		Vec edge = new Vec(edge(from.host().x(), way.x(), blocks), edge(from.host().y(), way.y(), blocks),
				edge(from.host().z(), way.z(), blocks));
		double out = apart(way, a, edge);
		double through = apart(side.across(), a, b);
		double whole = out + through + apart(way, edge, b);
		return List.of(turn(side, edge, a, mix(a, b, out / whole)), turn(side, edge, b, mix(a, b, (out + through) / whole)));
	}

	private static double edge(int host, double way, int blocks) {
		return host + (way > 0 ? 1 : 0) + way * (blocks + Pixels.ONE);
	}

	/** The point at the edge along the way out, level with {@code end} across the obstacle, and {@code along} the edge. */
	private static Vec turn(Side side, Vec edge, Vec end, Vec along) {
		Vec way = side.way();
		Vec across = side.across();
		return new Vec(pick(way.x(), edge.x(), across.x(), end.x(), along.x()),
				pick(way.y(), edge.y(), across.y(), end.y(), along.y()),
				pick(way.z(), edge.z(), across.z(), end.z(), along.z()));
	}

	private static double pick(double way, double edge, double across, double end, double along) {
		if (way != 0) {
			return edge;
		}
		return across != 0 ? end : along;
	}

	/** How far apart two points are along the axis {@code axis}. */
	private static double apart(Vec axis, Vec a, Vec b) {
		return Math.abs(axis.x() * (b.x() - a.x()) + axis.y() * (b.y() - a.y()) + axis.z() * (b.z() - a.z()));
	}

	private static double length(Vec a, List<Vec> turns, Vec b) {
		double length = 0;
		Vec last = a;
		for (Vec next : route(turns, b)) {
			length += last.distance(next);
			last = next;
		}
		return length;
	}

	/** Whether the way from {@code a} to {@code b} by {@code turns} crosses nothing solid. */
	private static boolean open(Vec a, List<Vec> turns, Vec b, CableCurve.Ground ground) {
		Vec last = a;
		for (Vec next : route(turns, b)) {
			if (blocked(last, next, ground)) {
				return false;
			}
			last = next;
		}
		return true;
	}

	private static List<Vec> route(List<Vec> turns, Vec end) {
		List<Vec> route = new ArrayList<>(turns);
		route.add(end);
		return route;
	}

	/** Whether the straight way from {@code a} to {@code b} runs through something solid. */
	static boolean blocked(Vec a, Vec b, CableCurve.Ground ground) {
		for (int i = 1; i < SAMPLES; i++) {
			Vec point = mix(a, b, (double) i / SAMPLES);
			if (!Double.isNaN(ground.top(point.x(), point.y(), point.z()))) {
				return true;
			}
		}
		return false;
	}

	private static Vec mix(Vec a, Vec b, double part) {
		return new Vec(a.x() + (b.x() - a.x()) * part, a.y() + (b.y() - a.y()) * part, a.z() + (b.z() - a.z()) * part);
	}
}
