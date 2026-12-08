package com.ravecraft.mod.core.acoustics.occlusion;

import com.ravecraft.mod.core.acoustics.Decibels;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

import org.jspecify.annotations.Nullable;

/**
 * Costs the paths {@link DetourPaths} finds and keeps the best: a detour pays its segments, the extra distance and
 * each bend, and only detours losing less than the direct path, each through a distinct opening, are kept. Not
 * thread-safe: it shares the tracer's {@link SegmentTracer}.
 */
final class Detours {
	/** A detour no longer than the direct path plus this many blocks runs along the straight line and is ignored. */
	private static final double COLLINEAR_EPSILON = 1e-6;
	/** Detours whose last legs are closer than this, in degrees, come through the same opening: only the best counts. */
	private static final double DISTINCT_OPENING_DEGREES = 45;
	/** Tolerance on angles computed from lattice directions (exactly 45° apart in theory). */
	private static final double ANGLE_EPSILON = 1e-9;
	/** The bend the bend losses are given for. */
	private static final double RIGHT_ANGLE_DEGREES = 90;

	private final OcclusionSettings settings;
	private final SegmentTracer segments;
	private final DetourPaths paths;

	/**
	 * Creates the detour search over the tracer's segments.
	 *
	 * @param segments traces straight segments
	 * @param settings the bend losses
	 */
	Detours(SegmentTracer segments, OcclusionSettings settings) {
		this.settings = settings;
		this.segments = segments;
		this.paths = new DetourPaths(segments);
	}

	/**
	 * The detours to sum with {@code direct}, which must be the last trace: at most {@code q.maxDetours()}, the least
	 * lossy first, each through a distinct opening. Null when the budget ran out.
	 *
	 * @param q the query
	 * @param direct the direct path's trace
	 * @param budget the voxels left this tick
	 * @return the detours, or null when the budget ran out
	 */
	@Nullable List<Route> best(OcclusionQuery q, PathLoss direct, TraceBudget budget) {
		List<DetourPaths.Path> found = paths.find(q, budget);
		if (found == null) {
			return null;
		}
		List<Route> kept = new ArrayList<>();
		for (DetourPaths.Path path : found) {
			Route route = route(path, direct, q, budget);
			if (route == null) {
				return null;
			}
			// A detour losing at least as much as the direct path mostly crosses the same obstacles (the same wall a
			// little further along): adding its energy would count that transmission twice.
			if (route != Route.SKIPPED && route.lossDb() < direct.lossDb()) {
				kept.add(route);
			}
		}
		return distinct(kept, q.maxDetours());
	}

	/** The least lossy of {@code detours}, at most {@code maxDetours}, each through a distinct opening. */
	private static List<Route> distinct(List<Route> detours, int maxDetours) {
		detours.sort(Comparator.comparingDouble(Route::lossDb));
		List<Route> chosen = new ArrayList<>();
		for (Route detour : detours) {
			if (chosen.size() >= maxDetours) {
				break;
			}
			if (distinctOpening(detour, chosen)) {
				chosen.add(detour);
			}
		}
		return chosen;
	}

	/**
	 * True when the last leg of {@code detour} is at least {@value #DISTINCT_OPENING_DEGREES}° away from the last leg
	 * of every detour in {@code chosen}: detours arriving from nearly the same direction come through the same
	 * opening and would count it twice.
	 */
	private static boolean distinctOpening(Route detour, List<Route> chosen) {
		double[] d = Objects.requireNonNull(detour.lastLeg());
		for (Route other : chosen) {
			double[] o = Objects.requireNonNull(other.lastLeg());
			if (Lattice.angleDegrees(d, o) < DISTINCT_OPENING_DEGREES - ANGLE_EPSILON) {
				return false;
			}
		}
		return true;
	}

	/**
	 * The cost of {@code path}, tracing only its unknown segments. {@link Route#SKIPPED}, nothing traced, when a leg
	 * has no length, when the path is longer than {@code maxPathLength} or no longer than the direct path, or when its
	 * extra length and bends alone already lose as much as {@code direct}; also {@link Route#SKIPPED} when a segment
	 * is mute. Null when {@code budget} ran out.
	 */
	private @Nullable Route route(DetourPaths.Path path, PathLoss direct, OcclusionQuery q, TraceBudget budget) {
		double[][] points = path.points();
		double length = length(points);
		double directLength = direct.length();
		// Waypoints on the straight line give the direct path again: counting it twice would halve its loss.
		if (Double.isNaN(length) || length > q.maxPathLength() || length <= directLength + COLLINEAR_EPSILON) {
			return Route.SKIPPED;
		}
		double[] cost = shapeCost(points, length, directLength, q.rolloff());
		// Segments never lose less than nothing: such a detour could not beat the direct path.
		if (cost[0] >= direct.lossDb()) {
			return Route.SKIPPED;
		}
		return traced(path, cost, budget, q.capture() != null);
	}

	/** The length of the path through {@code points}; NaN when a leg has no length. */
	private static double length(double[][] points) {
		double length = 0;
		for (int i = 0; i + 1 < points.length; i++) {
			double leg = Lattice.distance(points[i], points[i + 1]);
			if (leg < SegmentTracer.MIN_LENGTH) {
				return Double.NaN;
			}
			length += leg;
		}
		return length;
	}

	/** What the extra distance and the bends of a path cost, broadband and treble. */
	private double[] shapeCost(double[][] points, double length, double directLength, double rolloff) {
		double loss = directLength > 0 ? Decibels.fromAmplitude(length / directLength) * rolloff : 0;
		double high = 0;
		for (int i = 1; i + 1 < points.length; i++) {
			double bend = Lattice.bendDegrees(points[i - 1], points[i], points[i + 1]) / RIGHT_ANGLE_DEGREES;
			loss += settings.bendLossDb() * bend;
			high += settings.bendHighLossDb() * bend;
		}
		return new double[] {loss, high};
	}

	/** The route once its segments are added to {@code cost}; skipped when one is mute, null when out of budget. */
	private @Nullable Route traced(DetourPaths.Path path, double[] cost, TraceBudget budget, boolean keepPoints) {
		double[][] points = path.points();
		double loss = cost[0];
		double high = cost[1];
		@Nullable PathLoss[] known = path.known();
		for (int i = 0; i < known.length; i++) {
			PathLoss segment = known[i];
			if (segment == null) {
				segment = segments.trace(points[i], points[i + 1], budget, null);
			}
			if (segment == null) {
				return null;
			}
			if (segment.mute()) {
				return Route.SKIPPED;
			}
			loss += segment.lossDb();
			high += segment.highLossDb();
		}
		double[] lastLeg = Lattice.unit(points[points.length - 2], points[points.length - 1]);
		return new Route(loss, high, lastLeg, keepPoints ? points : null);
	}
}
