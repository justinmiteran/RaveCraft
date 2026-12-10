package com.ravecraft.mod.core.controls;

import java.util.OptionalLong;

/** What a notch of the mouse wheel does to a slider: one step, up to raise it. */
public final class Wheel {
	/** How far a notch seeks in a track, in milliseconds. */
	public static final long SEEK_MS = 5000;

	private Wheel() {
	}

	/**
	 * The step a wheel movement makes.
	 *
	 * @param scrollY the vertical scroll, positive upward
	 * @return 1 up, -1 down, 0 without vertical scroll
	 */
	public static int step(double scrollY) {
		return (int) Math.signum(scrollY);
	}

	/**
	 * Where a wheel movement seeks in a track.
	 *
	 * @param positionMs the current position
	 * @param durationMs the track's length, 0 or less when unknown
	 * @param scrollY the vertical scroll, positive upward
	 * @return the new position, inside the track, or nothing without a step or a known length
	 */
	public static OptionalLong seek(long positionMs, long durationMs, double scrollY) {
		int step = step(scrollY);
		if (step == 0 || durationMs <= 0) {
			return OptionalLong.empty();
		}
		return OptionalLong.of(Math.clamp(positionMs + step * SEEK_MS, 0, durationMs - 1));
	}
}
