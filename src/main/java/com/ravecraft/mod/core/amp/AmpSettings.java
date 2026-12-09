package com.ravecraft.mod.core.amp;

/**
 * What a player sets on an amplifier: on or off, its mode and the gain of each channel, in decibels.
 *
 * @param on whether the amplifier is on
 * @param mode how it routes its inputs
 * @param gainA the gain of channel A, from {@link #GAIN_OFF} to {@link #MAX_GAIN}
 * @param gainB the gain of channel B, from {@link #GAIN_OFF} to {@link #MAX_GAIN}
 */
public record AmpSettings(boolean on, AmpMode mode, int gainA, int gainB) {
	/** The lowest audible gain, in decibels. */
	public static final int MIN_GAIN = -30;
	/** The step below {@link #MIN_GAIN}: the channel is silent. */
	public static final int GAIN_OFF = MIN_GAIN - 1;
	/** The highest gain, in decibels. */
	public static final int MAX_GAIN = 0;
	/** A freshly placed amplifier: on, stereo, both channels at full gain. */
	public static final AmpSettings DEFAULT = new AmpSettings(true, AmpMode.STEREO, MAX_GAIN, MAX_GAIN);

	/** Clamps both gains into their range. */
	public AmpSettings {
		gainA = clamp(gainA);
		gainB = clamp(gainB);
	}

	private static int clamp(int gain) {
		return Math.clamp(gain, GAIN_OFF, MAX_GAIN);
	}

	/**
	 * A gain step as decibels.
	 *
	 * @param gain the step
	 * @return the decibels; negative infinity for {@link #GAIN_OFF}
	 */
	public static double decibels(int gain) {
		return gain <= GAIN_OFF ? Double.NEGATIVE_INFINITY : gain;
	}

	/**
	 * These settings, switched on or off.
	 *
	 * @param value whether the amplifier is on
	 * @return the new settings
	 */
	public AmpSettings withOn(boolean value) {
		return new AmpSettings(value, mode, gainA, gainB);
	}

	/**
	 * These settings in another mode.
	 *
	 * @param value the mode
	 * @return the new settings
	 */
	public AmpSettings withMode(AmpMode value) {
		return new AmpSettings(on, value, gainA, gainB);
	}

	/**
	 * These settings with another gain on channel A.
	 *
	 * @param value the gain
	 * @return the new settings
	 */
	public AmpSettings withGainA(int value) {
		return new AmpSettings(on, mode, value, gainB);
	}

	/**
	 * These settings with another gain on channel B.
	 *
	 * @param value the gain
	 * @return the new settings
	 */
	public AmpSettings withGainB(int value) {
		return new AmpSettings(on, mode, gainA, value);
	}
}
