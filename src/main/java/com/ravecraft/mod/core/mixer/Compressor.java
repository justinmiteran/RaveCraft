package com.ravecraft.mod.core.mixer;

/**
 * A voie's compressor: it turns down what goes over the threshold, then raises the whole.
 *
 * @param on whether it works
 * @param thresholdDb the level it starts at, from {@link #MIN_THRESHOLD} to 0
 * @param ratioTenths how many decibels in give one decibel out over the threshold, in tenths
 * @param attackMs how fast it turns down, in milliseconds
 * @param releaseMs how fast it lets go, in milliseconds
 * @param makeupDb the gain after it, from 0 to {@link #MAX_MAKEUP}
 */
public record Compressor(boolean on, int thresholdDb, int ratioTenths, int attackMs, int releaseMs, int makeupDb) {
	/** The lowest threshold, in decibels. */
	public static final int MIN_THRESHOLD = -60;
	/** The ratio that changes nothing, 1:1, in tenths. */
	public static final int MIN_RATIO = 10;
	/** The highest ratio, 20:1, in tenths. */
	public static final int MAX_RATIO = 200;
	/** The slowest attack, in milliseconds; the fastest is 1. */
	public static final int MAX_ATTACK = 100;
	/** The fastest release, in milliseconds. */
	public static final int MIN_RELEASE = 20;
	/** The slowest release, in milliseconds. */
	public static final int MAX_RELEASE = 1000;
	/** The highest make-up gain, in decibels. */
	public static final int MAX_MAKEUP = 20;
	/** A fresh compressor, off. */
	public static final Compressor DEFAULT = new Compressor(false, -20, 40, 10, 150, 0);

	/** Clamps every field. */
	public Compressor {
		thresholdDb = Math.clamp(thresholdDb, MIN_THRESHOLD, 0);
		ratioTenths = Math.clamp(ratioTenths, MIN_RATIO, MAX_RATIO);
		attackMs = Math.clamp(attackMs, 1, MAX_ATTACK);
		releaseMs = Math.clamp(releaseMs, MIN_RELEASE, MAX_RELEASE);
		makeupDb = Math.clamp(makeupDb, 0, MAX_MAKEUP);
	}

	/**
	 * How far it turns down a level that lasts.
	 *
	 * @param levelDb the level, in decibels
	 * @return the reduction in decibels, 0 or more; 0 while it is off
	 */
	public double reductionDb(double levelDb) {
		return on ? Math.max(0, levelDb - thresholdDb) * (1 - (double) MIN_RATIO / ratioTenths) : 0;
	}

	/**
	 * These settings with another value of its switch.
	 *
	 * @param value the new value
	 * @return the new settings
	 */
	public Compressor withOn(boolean value) {
		return new Compressor(value, thresholdDb, ratioTenths, attackMs, releaseMs, makeupDb);
	}

	/**
	 * These settings with another value of the threshold.
	 *
	 * @param value the new value
	 * @return the new settings
	 */
	public Compressor withThreshold(int value) {
		return new Compressor(on, value, ratioTenths, attackMs, releaseMs, makeupDb);
	}

	/**
	 * These settings with another value of the ratio.
	 *
	 * @param value the new value
	 * @return the new settings
	 */
	public Compressor withRatio(int value) {
		return new Compressor(on, thresholdDb, value, attackMs, releaseMs, makeupDb);
	}

	/**
	 * These settings with another value of the attack.
	 *
	 * @param value the new value
	 * @return the new settings
	 */
	public Compressor withAttack(int value) {
		return new Compressor(on, thresholdDb, ratioTenths, value, releaseMs, makeupDb);
	}

	/**
	 * These settings with another value of the release.
	 *
	 * @param value the new value
	 * @return the new settings
	 */
	public Compressor withRelease(int value) {
		return new Compressor(on, thresholdDb, ratioTenths, attackMs, value, makeupDb);
	}

	/**
	 * These settings with another value of the make-up gain.
	 *
	 * @param value the new value
	 * @return the new settings
	 */
	public Compressor withMakeup(int value) {
		return new Compressor(on, thresholdDb, ratioTenths, attackMs, releaseMs, value);
	}
}
