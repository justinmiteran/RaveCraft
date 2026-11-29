package com.ravecraft.mod.core.cable;

import com.ravecraft.mod.core.acoustics.Vec;
import java.util.ArrayList;
import java.util.List;

/** The shape of a hanging cable: a catenary with a little slack, lying on the ground where it would cross it. */
public final class CableCurve {
	/** How high a cable lying on the ground keeps its centre above it: half its width, one pixel. */
	public static final double REST = 0.5 / 16;
	/** No ground at all: the cable hangs freely. */
	private static final Ground NO_GROUND = (x, y, z) -> Double.NaN;
	private static final double SLACK = 1.08;
	private static final double PIECES_PER_BLOCK = 3;
	private static final int MIN_PIECES = 4;
	private static final int MAX_PIECES = 24;
	/** Under this horizontal distance the cable is drawn as a straight line. */
	private static final double STRAIGHT = 0.01;
	/** How far the cable may hang below its lower end. */
	private static final double MAX_DROP = 1.5;
	private static final int SOLVER_ROUNDS = 60;
	/** How many times the pieces cutting through the ground are split, and how many points a cable may reach. */
	private static final int REFINE_ROUNDS = 5;
	private static final int MAX_POINTS = 96;
	/** Where each piece is checked for the ground, along it. */
	private static final double[] SAMPLES = {0.25, 0.5, 0.75};
	private static final double SOLVER_MAX = 40;

	private CableCurve() {
	}

	/** The solid ground a cable may lie on. */
	@FunctionalInterface
	public interface Ground {
		/**
		 * The top of the solid surface at the point, when the point is inside something solid.
		 *
		 * @param x the point's x
		 * @param y the point's y
		 * @param z the point's z
		 * @return the height of that surface, or NaN when the point is in the open
		 */
		double top(double x, double y, double z);
	}

	/**
	 * The points of a cable hanging freely between two sockets, evenly spaced along it.
	 *
	 * @param a one end
	 * @param b the other end
	 * @return the points from {@code a} to {@code b}, both included
	 */
	public static List<Vec> points(Vec a, Vec b) {
		return points(a, b, NO_GROUND);
	}

	/**
	 * The points of a cable hanging between two sockets, evenly spaced along it: a point that would sink into
	 * {@code ground} lies on it instead. The ends stay at the sockets.
	 *
	 * @param a one end
	 * @param b the other end
	 * @param ground what the cable rests on
	 * @return the points from {@code a} to {@code b}, both included
	 */
	public static List<Vec> points(Vec a, Vec b, Ground ground) {
		double horizontal = Math.hypot(b.x() - a.x(), b.z() - a.z());
		double chord = SocketSpots.distance(a, b);
		int pieces = Math.clamp((int) Math.ceil(PIECES_PER_BLOCK * chord), MIN_PIECES, MAX_PIECES);
		Hang hang = horizontal < STRAIGHT ? null : Hang.between(horizontal, b.y() - a.y(), chord * SLACK);
		double floor = Math.min(a.y(), b.y()) - MAX_DROP;
		List<Vec> points = new ArrayList<>();
		points.add(a);
		for (int i = 1; i < pieces; i++) {
			double part = (double) i / pieces;
			Vec point = hang == null ? mix(a, b, part, part * (b.y() - a.y())) : hang.at(a, b, part);
			points.add(onGround(new Vec(point.x(), Math.max(point.y(), floor), point.z()), ground));
		}
		points.add(b);
		return refined(points, ground);
	}

	/**
	 * {@code points}, with a point raised onto {@code ground} in the middle of each piece that cuts through it, again
	 * on the new pieces, so that a cable climbing onto a block follows its edge instead of crossing its corner.
	 */
	private static List<Vec> refined(List<Vec> points, Ground ground) {
		List<Vec> current = points;
		for (int round = 0; round < REFINE_ROUNDS && current.size() < MAX_POINTS; round++) {
			List<Vec> next = new ArrayList<>(current.size() * 2);
			next.add(current.getFirst());
			for (int i = 1; i < current.size(); i++) {
				next.addAll(raisedAlong(current.get(i - 1), current.get(i), ground));
				next.add(current.get(i));
			}
			if (next.size() == current.size()) {
				return current;
			}
			current = next;
		}
		return current;
	}

	/** The points of the piece from {@code a} to {@code b}, a quarter, half and three quarters along, that sink into
	 * {@code ground}, raised onto it. */
	private static List<Vec> raisedAlong(Vec a, Vec b, Ground ground) {
		List<Vec> raised = new ArrayList<>(SAMPLES.length);
		for (double part : SAMPLES) {
			Vec point = mix(a, b, part, (b.y() - a.y()) * part);
			Vec onIt = onGround(point, ground);
			if (!onIt.equals(point)) {
				raised.add(onIt);
			}
		}
		return raised;
	}

	/** {@code point}, raised onto {@code ground} when its underside would sink into it. */
	private static Vec onGround(Vec point, Ground ground) {
		double top = ground.top(point.x(), point.y() - REST, point.z());
		return Double.isNaN(top) || top + REST <= point.y() ? point : new Vec(point.x(), top + REST, point.z());
	}

	/** The point {@code part} of the way from {@code a} to {@code b} seen from above, {@code rise} above {@code a}. */
	private static Vec mix(Vec a, Vec b, double part, double rise) {
		return new Vec(a.x() + (b.x() - a.x()) * part, a.y() + rise, a.z() + (b.z() - a.z()) * part);
	}

	/**
	 * A catenary {@code y = a cosh((x - low) / a)} starting at x = 0.
	 *
	 * @param scale its parameter a
	 * @param low where its lowest point would be
	 * @param start the slope at its start
	 * @param width its horizontal extent
	 * @param length its length
	 */
	private record Hang(double scale, double low, double start, double width, double length) {
		/** The curve of the given length over {@code width} blocks, ending {@code rise} blocks higher. */
		static Hang between(double width, double rise, double length) {
			double ratio = Math.sqrt(length * length - rise * rise) / width;
			double lower = 0;
			double upper = SOLVER_MAX;
			for (int i = 0; i < SOLVER_ROUNDS; i++) {
				double middle = (lower + upper) / 2;
				if (Math.sinh(middle) < ratio * middle) {
					lower = middle;
				} else {
					upper = middle;
				}
			}
			double scale = width / (lower + upper);
			double low = width / 2 - scale * Math.log((length + rise) / (length - rise)) / 2;
			return new Hang(scale, low, Math.sinh(-low / scale), width, length);
		}

		/** The point {@code part} of the way along the cable from {@code a} to {@code b}. */
		Vec at(Vec a, Vec b, double part) {
			double slope = start + part * length / scale;
			double x = low + scale * Math.signum(slope) * Math.log(Math.abs(slope) + Math.hypot(slope, 1));
			double rise = scale * (Math.hypot(slope, 1) - Math.hypot(start, 1));
			return mix(a, b, x / width, rise);
		}
	}
}
