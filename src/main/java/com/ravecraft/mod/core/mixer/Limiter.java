package com.ravecraft.mod.core.mixer;

/**
 * An output's limiter: nothing goes out louder than its threshold.
 *
 * @param on whether it works
 * @param thresholdDb the loudest level it lets out, from {@link #MIN_THRESHOLD} to 0
 * @param releaseMs how fast it lets go, in milliseconds
 */
public record Limiter(boolean on, int thresholdDb, int releaseMs) {
	/** The lowest threshold, in decibels. */
	public static final int MIN_THRESHOLD = -60;
	/** The fastest release, in milliseconds. */
	public static final int MIN_RELEASE = 20;
	/** The slowest release, in milliseconds. */
	public static final int MAX_RELEASE = 1000;
	/** A fresh limiter, off. */
	public static final Limiter DEFAULT = new Limiter(false, -3, 150);

	/** Clamps every field. */
	public Limiter {
		thresholdDb = Math.clamp(thresholdDb, MIN_THRESHOLD, 0);
		releaseMs = Math.clamp(releaseMs, MIN_RELEASE, MAX_RELEASE);
	}

	/**
	 * These settings with another value of its switch.
	 *
	 * @param value the new value
	 * @return the new settings
	 */
	public Limiter withOn(boolean value) {
		return new Limiter(value, thresholdDb, releaseMs);
	}

	/**
	 * These settings with another value of the threshold.
	 *
	 * @param value the new value
	 * @return the new settings
	 */
	public Limiter withThreshold(int value) {
		return new Limiter(on, value, releaseMs);
	}

	/**
	 * These settings with another value of the release.
	 *
	 * @param value the new value
	 * @return the new settings
	 */
	public Limiter withRelease(int value) {
		return new Limiter(on, thresholdDb, value);
	}
}
