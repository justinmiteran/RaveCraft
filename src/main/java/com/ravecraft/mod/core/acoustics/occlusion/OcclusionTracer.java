package com.ravecraft.mod.core.acoustics.occlusion;

import com.ravecraft.mod.core.acoustics.Vec;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import org.jspecify.annotations.Nullable;

/**
 * Walks a straight segment voxel by voxel (Amanatides–Woo) and adds up what it loses: the materials it crosses
 * (weighted by their fill along the entry axis), the media it travels through (except air, whose absorption
 * {@code Propagation} applies) and the interfaces between media. The start and end voxels bring no material (the
 * speaker's block, the listener's head). A voxel without a medium of its own (a solid without fluid) stays in the
 * medium the walk is in, with no interface: a segment starting in one takes the first medium it meets, and one that
 * meets none is in {@link AcousticGrid#defaultMedium()}. A medium of impedance 0 anywhere on the way mutes the
 * segment. Both totals are capped at {@link OcclusionSettings#maxLossDb()}.
 *
 * <p>{@link #occlusion} adds detours: when the straight line loses 3 dB or more, sound may also bend through
 * waypoints picked around both ends (an open door, a corridor), and the direct path and the best detours are summed
 * in energy. Not thread-safe: one tracer per thread.
 */
public final class OcclusionTracer {
	/** A direct path losing less than this tries no detour. */
	private static final double DETOUR_THRESHOLD_DB = DetourPaths.REACH_THRESHOLD_DB;
	/** How many detours are summed with the direct path. */
	private static final int BEST_DETOURS = 3;

	private final OcclusionSettings settings;
	private final SegmentTracer segments;
	private final Detours detours;

	/**
	 * Creates a tracer over {@code grid}.
	 *
	 * @param grid the blocks around the listener
	 * @param settings the media and materials
	 */
	public OcclusionTracer(AcousticGrid grid, OcclusionSettings settings) {
		this.settings = settings;
		this.segments = new SegmentTracer(grid, settings);
		this.detours = new Detours(segments, settings);
	}

	/**
	 * The loss from {@code from} to {@code to}, or null when {@code budget} ran out before the end voxel; one voxel of
	 * budget is taken per voxel visited.
	 *
	 * @param from the start point
	 * @param to the end point
	 * @param budget the voxels left this tick
	 * @return the loss, or null when the budget ran out
	 */
	public @Nullable PathLoss trace(Vec from, Vec to, TraceBudget budget) {
		return segments.trace(point(from), point(to), budget, null);
	}

	/**
	 * The occlusion between a listener and a source: the direct path, plus up to {@value #BEST_DETOURS} detours
	 * through one or two waypoints when detours are enabled and the direct path loses 3 dB or more. A detour pays its
	 * segments, the extra distance ({@code 20·log10(length / direct)·rolloff}) and each bend ({@code bendLossDb} and
	 * {@code bendHighLossDb} per 90°); detours longer than {@code maxPathLength}, running along the straight line or
	 * losing at least as much as the direct path are ignored. Null when {@code budget} ran out; {@link Occlusion#NONE}
	 * without visiting any voxel when occlusion is disabled.
	 *
	 * @param listener the listener's position
	 * @param source the source's position
	 * @param rolloff the distance law's exponent
	 * @param maxPathLength the longest detour, in blocks
	 * @param budget the voxels left this tick
	 * @return the occlusion, or null when the budget ran out
	 */
	public @Nullable Occlusion occlusion(Vec listener, Vec source, double rolloff, double maxPathLength,
			TraceBudget budget) {
		return occlusion(new OcclusionQuery(point(listener), point(source), rolloff, maxPathLength, BEST_DETOURS, null), budget);
	}

	/**
	 * {@link #occlusion(Vec, Vec, double, double, TraceBudget)}, recording in {@code capture} (when not null) the
	 * voxels of the direct path that lose something and the detours summed with it. The capture is reset first, even
	 * when occlusion is disabled.
	 *
	 * @param listener the listener's position
	 * @param source the source's position
	 * @param rolloff the distance law's exponent
	 * @param maxPathLength the longest detour, in blocks
	 * @param budget the voxels left this tick
	 * @param capture records the paths, or null
	 * @return the occlusion, or null when the budget ran out
	 */
	public @Nullable Occlusion occlusion(Vec listener, Vec source, double rolloff, double maxPathLength,
			TraceBudget budget, @Nullable PathCapture capture) {
		return occlusion(new OcclusionQuery(point(listener), point(source), rolloff, maxPathLength, BEST_DETOURS, capture),
				budget);
	}

	/**
	 * {@link #occlusion(Vec, Vec, double, double, TraceBudget)} summing at most {@code maxDetours} detours, each
	 * through a distinct opening (package-private for tests).
	 */
	@Nullable Occlusion occlusion(Vec listener, Vec source, double rolloff, double maxPathLength, TraceBudget budget,
			int maxDetours) {
		return occlusion(new OcclusionQuery(point(listener), point(source), rolloff, maxPathLength, maxDetours, null), budget);
	}

	private @Nullable Occlusion occlusion(OcclusionQuery q, TraceBudget budget) {
		if (q.capture() != null) {
			q.capture().reset();
		}
		if (!settings.enabled()) {
			return Occlusion.NONE;
		}
		PathLoss direct = segments.trace(q.listener(), q.source(), budget, q.capture());
		return direct == null ? null : withDetours(q, direct, budget);
	}

	/** Sums {@code direct} with the best detours, when it is worth looking for them; null when the budget ran out. */
	private @Nullable Occlusion withDetours(OcclusionQuery q, PathLoss direct, TraceBudget budget) {
		if (q.capture() != null) {
			q.capture().direct(direct);
		}
		List<Route> routes = new ArrayList<>();
		routes.add(Route.direct(direct));
		// An end in a medium that carries nothing (vacuum) mutes every detour as well.
		if (!settings.detours() || direct.lossDb() < DETOUR_THRESHOLD_DB || direct.mute() && segments.endMuted()) {
			return Route.sum(routes, settings.maxLossDb());
		}
		List<Route> chosen = detours.best(q, direct, budget);
		if (chosen == null) {
			return null;
		}
		routes.addAll(chosen);
		if (q.capture() != null) {
			for (Route detour : chosen) {
				q.capture().detour(Objects.requireNonNull(detour.points()), detour.lossDb());
			}
		}
		return Route.sum(routes, settings.maxLossDb());
	}

	private static double[] point(Vec v) {
		return new double[] {v.x(), v.y(), v.z()};
	}
}
