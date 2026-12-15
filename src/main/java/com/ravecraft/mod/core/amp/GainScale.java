package com.ravecraft.mod.core.amp;

/** How an amplifier's screen shows a gain: the height of its fader and of its level meter. */
public final class GainScale {
	private static final int STEPS = AmpSettings.MAX_GAIN - AmpSettings.GAIN_OFF;
	private static final double DB_PER_DECADE = 20.0;
	private static final double DECADE = 10.0;

	private GainScale() {
	}

	/**
	 * Where a gain puts the fader.
	 *
	 * @param gain the gain, from {@link AmpSettings#GAIN_OFF} to {@link AmpSettings#MAX_GAIN}
	 * @return 0 at the bottom (off), 1 at the top (0 dB)
	 */
	public static double fraction(int gain) {
		return (gain - AmpSettings.GAIN_OFF) / (double) STEPS;
	}

	/**
	 * The gain at a fader position, on the nearest step.
	 *
	 * @param fraction 0 at the bottom, 1 at the top; clamped
	 * @return the gain
	 */
	public static int gain(double fraction) {
		double clamped = Math.clamp(fraction, 0.0, 1.0);
		return AmpSettings.GAIN_OFF + (int) Math.round(clamped * STEPS);
	}

	/**
	 * How many segments of a channel's level meter light up.
	 *
	 * @param gain the channel's gain
	 * @param signal whether a signal reaches the channel's input
	 * @param wave the music's level at this instant, from 0 to 1
	 * @param segments the meter's segment count
	 * @return 0 without signal or with the channel off, otherwise at least 1
	 */
	public static int litSegments(int gain, boolean signal, double wave, int segments) {
		if (!signal || gain <= AmpSettings.GAIN_OFF) {
			return 0;
		}
		double level = Math.clamp(wave, 0.0, 1.0) * Math.pow(DECADE, gain / DB_PER_DECADE);
		return Math.max(1, (int) Math.round(level * segments));
	}

	/**
	 * Whether a signal reaches an output channel, given which inputs get one; mirrors the routing of the signal flow.
	 *
	 * @param mode the amplifier's mode
	 * @param channel the output channel, 0 for A and 1 for B
	 * @param signalA whether input A gets a signal
	 * @param signalB whether input B gets a signal
	 * @return whether the channel carries a signal
	 */
	public static boolean fed(AmpMode mode, int channel, boolean signalA, boolean signalB) {
		return switch (mode) {
			case STEREO -> channel == 0 ? signalA : signalB;
			case PARALLEL -> signalA;
			case BRIDGED -> channel == 0 && signalA;
		};
	}
}
