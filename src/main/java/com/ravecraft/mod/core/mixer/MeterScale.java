package com.ravecraft.mod.core.mixer;

/** How many segments of a mixer's level meter a peak lights: 0 dBFS lights them all, the scale spans 48 dB. */
public final class MeterScale {
	/** What a meter keeps of its peak from one tick to the next. */
	public static final float DECAY = 0.7f;
	/** The level of the lowest segment, in decibels below full scale. */
	private static final double FLOOR_DB = -48;
	private static final double DB_PER_DECADE = 20;

	private MeterScale() {
	}

	/**
	 * The segments a peak lights.
	 *
	 * @param peak the peak amplitude, 1 at full scale
	 * @param segments the meter's segments
	 * @return from 0 to {@code segments}
	 */
	public static int lit(double peak, int segments) {
		if (peak <= 0) {
			return 0;
		}
		double db = DB_PER_DECADE * Math.log10(peak);
		return (int) Math.clamp(Math.ceil((db - FLOOR_DB) / -FLOOR_DB * segments), 0, segments);
	}
}
