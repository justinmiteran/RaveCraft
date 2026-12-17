package com.ravecraft.mod.core.controls;

/**
 * The values a slider runs through, evenly spaced. One step apart for a setting; a track's position, in milliseconds,
 * has steps too fine to see.
 *
 * @param min the lowest value, at the start
 * @param max the highest value, at the end
 * @param notch how far a notch of the wheel or an arrow key moves it
 */
public record SliderScale(int min, int max, int notch) {
	/** How far a notch seeks in a track, in milliseconds. */
	private static final int SEEK_MS = 5000;

	/**
	 * Every whole value from {@code min} to {@code max}, one per notch.
	 *
	 * @param min the lowest value
	 * @param max the highest value
	 * @return the scale
	 */
	public static SliderScale steps(int min, int max) {
		return new SliderScale(min, max, 1);
	}

	/**
	 * The positions in a track.
	 *
	 * @param durationMs the track's length, 0 or less when unknown
	 * @return the scale, which stays at 0 for an unknown length
	 */
	public static SliderScale track(long durationMs) {
		return new SliderScale(0, (int) Math.clamp(durationMs - 1, 0L, Integer.MAX_VALUE), SEEK_MS);
	}

	/**
	 * A value kept in the scale.
	 *
	 * @param value the value
	 * @return the nearest value of the scale
	 */
	public int clamp(long value) {
		return Math.clamp(value, min, max);
	}

	/**
	 * Where a value sits.
	 *
	 * @param value the value
	 * @return 0 at the start, 1 at the end
	 */
	public double fraction(int value) {
		return max == min ? 0 : (double) (clamp(value) - min) / (max - min);
	}

	/**
	 * The value at a place.
	 *
	 * @param fraction 0 at the start, 1 at the end; clamped
	 * @return the nearest value
	 */
	public int at(double fraction) {
		return clamp(min + Math.round(fraction * (max - min)));
	}

	/**
	 * A value moved by some notches, kept in the scale.
	 *
	 * @param value the value
	 * @param notches how many notches, positive towards the end
	 * @return the new value
	 */
	public int move(int value, int notches) {
		return clamp(value + (long) notches * notch);
	}
}
