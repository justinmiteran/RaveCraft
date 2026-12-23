package com.ravecraft.mod.core.speaker;

import java.util.ArrayList;
import java.util.List;

/** The angles of a line array column, in degrees downwards. */
public final class ColumnAngles {
	/** The angle of each step of a module, in degrees. */
	public static final List<Integer> STEPS_DEG = List.of(0, 1, 2, 3, 5, 7, 10);

	private ColumnAngles() {
	}

	/**
	 * The angle of a step.
	 *
	 * @param step the step, brought between the first and the last
	 * @return its angle, in degrees
	 */
	public static int degrees(int step) {
		return STEPS_DEG.get(Math.clamp(step, 0, STEPS_DEG.size() - 1));
	}

	/**
	 * The angle each module of a column aims at: its own step added to those above it.
	 *
	 * @param steps the step of each module, from top to bottom
	 * @return the angle of each module, in degrees, in the same order
	 */
	public static List<Integer> cumulative(List<Integer> steps) {
		List<Integer> angles = new ArrayList<>(steps.size());
		int sum = 0;
		for (int step : steps) {
			sum += degrees(step);
			angles.add(sum);
		}
		return List.copyOf(angles);
	}

	/**
	 * Which tilted model shows an angle: the nearest one, up to the last.
	 *
	 * @param cumulativeDeg the angle the module aims at, in degrees
	 * @param bucketDeg the angle between two models, in degrees
	 * @param maxBucket the last model
	 * @return the model, 0 being the level one
	 */
	public static int aimBucket(int cumulativeDeg, int bucketDeg, int maxBucket) {
		return Math.clamp(Math.round((float) cumulativeDeg / bucketDeg), 0, maxBucket);
	}
}
