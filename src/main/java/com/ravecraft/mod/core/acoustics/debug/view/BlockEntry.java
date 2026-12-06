package com.ravecraft.mod.core.acoustics.debug.view;

import com.ravecraft.mod.core.acoustics.Vec;

/** Where a segment enters a block, by the slab method. */
public final class BlockEntry {
	private static final int AXES = 3;
	/** Below this, the segment does not move along an axis, which then bounds nothing. */
	private static final double FLAT = 1e-12;

	private BlockEntry() {
	}

	/**
	 * Where the segment {@code source} → {@code listener} enters the block at {@code (x, y, z)}.
	 *
	 * @param source the segment's start
	 * @param listener the segment's end
	 * @param x the block's x
	 * @param y the block's y
	 * @param z the block's z
	 * @return the entry point, the source when it is inside the block, never past the listener
	 */
	public static Vec of(Vec source, Vec listener, int x, int y, int z) {
		double[] from = {source.x(), source.y(), source.z()};
		double[] delta = {listener.x() - source.x(), listener.y() - source.y(), listener.z() - source.z()};
		int[] min = {x, y, z};
		double enter = 0;
		for (int axis = 0; axis < AXES; axis++) {
			if (Math.abs(delta[axis]) < FLAT) {
				continue;
			}
			double t0 = (min[axis] - from[axis]) / delta[axis];
			double t1 = (min[axis] + 1 - from[axis]) / delta[axis];
			enter = Math.max(enter, Math.min(t0, t1));
		}
		return source.along(delta, Math.clamp(enter, 0, 1));
	}
}
