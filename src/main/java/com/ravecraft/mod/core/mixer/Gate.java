package com.ravecraft.mod.core.mixer;

/**
 * A voie's noise gate: it turns the voie down while its level stays under the threshold.
 *
 * @param on whether it works
 * @param thresholdDb the level it opens at, from {@link #MIN_THRESHOLD} to 0
 * @param depthDb how far it turns the voie down, from 0 to {@link #MAX_DEPTH}
 */
public record Gate(boolean on, int thresholdDb, int depthDb) {
	/** The lowest threshold, in decibels. */
	public static final int MIN_THRESHOLD = -60;
	/** The deepest cut, in decibels. */
	public static final int MAX_DEPTH = 60;
	/** A fresh gate, off. */
	public static final Gate DEFAULT = new Gate(false, -40, 40);

	/** Clamps every field. */
	public Gate {
		thresholdDb = Math.clamp(thresholdDb, MIN_THRESHOLD, 0);
		depthDb = Math.clamp(depthDb, 0, MAX_DEPTH);
	}

	/**
	 * These settings with another value of its switch.
	 *
	 * @param value the new value
	 * @return the new settings
	 */
	public Gate withOn(boolean value) {
		return new Gate(value, thresholdDb, depthDb);
	}

	/**
	 * These settings with another value of the threshold.
	 *
	 * @param value the new value
	 * @return the new settings
	 */
	public Gate withThreshold(int value) {
		return new Gate(on, value, depthDb);
	}

	/**
	 * These settings with another value of the depth.
	 *
	 * @param value the new value
	 * @return the new settings
	 */
	public Gate withDepth(int value) {
		return new Gate(on, thresholdDb, value);
	}
}
