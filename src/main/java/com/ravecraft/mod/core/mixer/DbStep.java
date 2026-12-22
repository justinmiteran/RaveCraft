package com.ravecraft.mod.core.mixer;

import com.ravecraft.mod.core.controls.SliderScale;

/** A level on a mixer, in whole decibel steps, with one step below the range that means silent. */
public final class DbStep {
	/** The lowest audible level, in decibels. */
	public static final int MIN = -60;
	/** The step below {@link #MIN}: silent. */
	public static final int OFF = MIN - 1;
	/** The highest level, in decibels. */
	public static final int MAX = 10;
	/** The levels of a fader or a knob, one even step per decibel, {@link #OFF} at the start. */
	public static final SliderScale SCALE = SliderScale.steps(OFF, MAX);
	private static final double DB_PER_DECADE = 20.0;
	private static final double TEN = 10.0;

	private DbStep() {
	}

	/**
	 * A level clamped into the range.
	 *
	 * @param db the level
	 * @return the level, from {@link #OFF} to {@link #MAX}
	 */
	public static int clamp(int db) {
		return Math.clamp(db, OFF, MAX);
	}

	/**
	 * A level as a linear amplitude.
	 *
	 * @param db the level
	 * @return the amplitude; 0 for {@link #OFF}
	 */
	public static double amplitude(int db) {
		return db <= OFF ? 0 : Math.pow(TEN, db / DB_PER_DECADE);
	}
}
