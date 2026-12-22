package com.ravecraft.mod.core.cable.shape;

import com.ravecraft.mod.core.acoustics.Vec;
import java.util.List;
import java.util.OptionalInt;

/**
 * Which of a few points a player looks at, through the blocks: the one nearest the line of sight, inside a narrow cone
 * that keeps some slack close by.
 */
public final class AimPick {
	/** How far from the line of sight a point may be, at any distance, in blocks. */
	public static final double MIN_SLACK = 0.6;
	/** How far from the line of sight a point may be per block of distance. */
	public static final double CONE = 0.08;

	private AimPick() {
	}

	/**
	 * The point nearest the line of sight.
	 *
	 * @param eye where the player looks from
	 * @param look where the player looks, of any length but zero
	 * @param targets the points
	 * @param reach the farthest a point may be along the line of sight
	 * @return the index of the point aimed at, or nothing when none is in the cone
	 */
	public static OptionalInt nearest(Vec eye, Vec look, List<Vec> targets, double reach) {
		double norm = Math.sqrt(dot(look, look));
		OptionalInt best = OptionalInt.empty();
		double bestScore = Double.MAX_VALUE;
		for (int i = 0; i < targets.size(); i++) {
			Vec to = new Vec(targets.get(i).x() - eye.x(), targets.get(i).y() - eye.y(), targets.get(i).z() - eye.z());
			double along = dot(to, look) / norm;
			double off = Math.sqrt(Math.max(0, dot(to, to) - along * along));
			boolean inside = along > 0 && along <= reach && off <= Math.max(MIN_SLACK, along * CONE);
			if (inside && off / along < bestScore) {
				bestScore = off / along;
				best = OptionalInt.of(i);
			}
		}
		return best;
	}

	private static double dot(Vec a, Vec b) {
		return a.x() * b.x() + a.y() * b.y() + a.z() * b.z();
	}
}
