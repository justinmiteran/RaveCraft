package com.ravecraft.mod.core.acoustics.occlusion;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.jspecify.annotations.Nullable;

/**
 * The detours worth costing between two ends: waypoints reached losing little around each end (an open door, a
 * corridor), joined into paths through one waypoint near either end, then through one near each end. Not
 * thread-safe: it shares the tracer's {@link SegmentTracer}.
 */
final class DetourPaths {
	/** A waypoint must be reached losing less than this. */
	static final double REACH_THRESHOLD_DB = 3;
	/** How far from an end its waypoints are looked for, in blocks. */
	private static final double[] WAYPOINT_RADII = {3, 6};
	/** How many waypoints each end keeps (the closest to the other end). */
	private static final int WAYPOINTS_PER_END = 6;

	private final SegmentTracer segments;

	/** A candidate waypoint near one end, with the trace that reaches it from that end. */
	private record Waypoint(double[] point, PathLoss fromEnd) {
	}

	/**
	 * A detour's points from source to listener, and its segments already traced (null: still to trace).
	 *
	 * @param points the points, ends included
	 * @param known one trace per segment, null where it is still to trace
	 */
	record Path(double[][] points, @Nullable PathLoss[] known) {
	}

	/**
	 * Creates the finder over the tracer's segments.
	 *
	 * @param segments traces straight segments
	 */
	DetourPaths(SegmentTracer segments) {
		this.segments = segments;
	}

	/**
	 * The paths around the direct path, which must be the last trace of {@code segments}: the waypoints must lie in
	 * the ends' media as it found them. Null when {@code budget} ran out.
	 *
	 * @param q the query
	 * @param budget the voxels left this tick
	 * @return the paths, or null when the budget ran out
	 */
	@Nullable List<Path> find(OcclusionQuery q, TraceBudget budget) {
		// A path muted on the way may not have reached the ends' media: then the end's own medium, or the dimension's.
		AcousticMedium start = segments.startMedium();
		AcousticMedium end = segments.endMedium();
		AcousticMedium listenerMedium = start != null ? start : segments.ownMedium(q.listener());
		AcousticMedium sourceMedium = end != null ? end : segments.ownMedium(q.source());
		List<Waypoint> nearListener = waypoints(q.listener(), listenerMedium, q.source(), budget);
		if (nearListener == null) {
			return null;
		}
		List<Waypoint> nearSource = waypoints(q.source(), sourceMedium, q.listener(), budget);
		return nearSource == null ? null : paths(q, nearListener, nearSource);
	}

	/** The paths through one waypoint near either end, then through one near each end. */
	private static List<Path> paths(OcclusionQuery q, List<Waypoint> nearListener, List<Waypoint> nearSource) {
		double[] source = q.source();
		double[] listener = q.listener();
		Set<List<Long>> seen = new HashSet<>();
		List<Path> paths = new ArrayList<>();
		for (Waypoint p : nearListener) {
			addPath(paths, seen, new double[][] {source, p.point(), listener}, new PathLoss[] {null, p.fromEnd()});
		}
		for (Waypoint s : nearSource) {
			addPath(paths, seen, new double[][] {source, s.point(), listener}, new PathLoss[] {s.fromEnd(), null});
		}
		for (Waypoint s : nearSource) {
			for (Waypoint p : nearListener) {
				addPath(paths, seen, new double[][] {source, s.point(), p.point(), listener},
						new PathLoss[] {s.fromEnd(), null, p.fromEnd()});
			}
		}
		return paths;
	}

	/**
	 * Adds the path through {@code points} unless a waypoint shares a voxel with an end or with the other waypoint
	 * (its bends would be meaningless), or the same waypoint voxels were already added.
	 */
	private static void addPath(List<Path> paths, Set<List<Long>> seen, double[][] points,
			@Nullable PathLoss[] known) {
		long source = Lattice.voxelKey(points[0]);
		long listener = Lattice.voxelKey(points[points.length - 1]);
		List<Long> voxels = new ArrayList<>(points.length - 2);
		for (int i = 1; i + 1 < points.length; i++) {
			long voxel = Lattice.voxelKey(points[i]);
			if (voxel == source || voxel == listener || voxels.contains(voxel)) {
				return;
			}
			voxels.add(voxel);
		}
		if (seen.add(voxels)) {
			paths.add(new Path(points, known));
		}
	}

	/**
	 * The waypoints around the end {@code a}, in {@code medium}, traced from the end in ascending distance to
	 * {@code other}: the first {@value #WAYPOINTS_PER_END} reached losing less than 3 dB, each with the trace that
	 * reached it so that it is not traced again. Null when {@code budget} ran out.
	 */
	private @Nullable List<Waypoint> waypoints(double[] a, AcousticMedium medium, double[] other,
			TraceBudget budget) {
		List<double[]> candidates = candidates(a, medium);
		candidates.sort(Comparator.comparingDouble(p -> Lattice.distance(p, other)));
		List<Waypoint> found = new ArrayList<>(WAYPOINTS_PER_END);
		for (double[] p : candidates) {
			if (found.size() >= WAYPOINTS_PER_END) {
				break;
			}
			PathLoss reach = segments.trace(a, p, budget, null);
			if (reach == null) {
				return null;
			}
			if (reach.lossDb() < REACH_THRESHOLD_DB) {
				found.add(new Waypoint(p, reach));
			}
		}
		return found;
	}

	/**
	 * For each of the 26 directions and each radius, the point that far from the centre of the voxel of {@code a}: a
	 * candidate when its voxel holds no material and is in {@code medium}. One per voxel.
	 */
	private List<double[]> candidates(double[] a, AcousticMedium medium) {
		double cx = Math.floor(a[0]) + Lattice.CENTRE;
		double cy = Math.floor(a[1]) + Lattice.CENTRE;
		double cz = Math.floor(a[2]) + Lattice.CENTRE;
		Set<Long> seen = new HashSet<>();
		List<double[]> candidates = new ArrayList<>();
		for (double[] d : Lattice.DIRECTIONS) {
			for (double r : WAYPOINT_RADII) {
				double[] p = {cx + d[0] * r, cy + d[1] * r, cz + d[2] * r};
				if (seen.add(Lattice.voxelKey(p)) && segments.open(p, medium)) {
					candidates.add(p);
				}
			}
		}
		return candidates;
	}
}
