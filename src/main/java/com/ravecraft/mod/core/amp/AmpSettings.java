package com.ravecraft.mod.core.amp;

import java.util.ArrayList;
import java.util.List;
import java.util.function.UnaryOperator;

/**
 * What a player sets on an amplifier: on or off, the mode of each channel pair and the gain of each channel, in
 * decibels. It always holds {@link #MAX_PAIRS} modes and {@link #MAX_CHANNELS} gains; a two-channel amplifier only
 * reads pair 0 and channels 0 and 1.
 *
 * @param on whether the amplifier is on
 * @param modes how each pair routes its inputs: A-B, then C-D
 * @param gains the gain of each channel, A to D, from {@link #GAIN_OFF} to {@link #MAX_GAIN}
 */
public record AmpSettings(boolean on, List<AmpMode> modes, List<Integer> gains) {
	/** The most channels an amplifier has. */
	public static final int MAX_CHANNELS = 4;
	/** The most channel pairs an amplifier has. */
	public static final int MAX_PAIRS = MAX_CHANNELS / 2;
	/** The lowest audible gain, in decibels. */
	public static final int MIN_GAIN = -30;
	/** The step below {@link #MIN_GAIN}: the channel is silent. */
	public static final int GAIN_OFF = MIN_GAIN - 1;
	/** The highest gain, in decibels. */
	public static final int MAX_GAIN = 0;
	/** A freshly placed amplifier: on, stereo, every channel at full gain. */
	public static final AmpSettings DEFAULT = new AmpSettings(true, List.of(), List.of());

	/** Pads with stereo and full gain, truncates to the fixed sizes and clamps the gains. */
	public AmpSettings {
		modes = fixed(modes, MAX_PAIRS, AmpMode.STEREO, UnaryOperator.identity());
		gains = fixed(gains, MAX_CHANNELS, MAX_GAIN, gain -> Math.clamp(gain, GAIN_OFF, MAX_GAIN));
	}

	private static <T> List<T> fixed(List<T> values, int size, T pad, UnaryOperator<T> fix) {
		List<T> out = new ArrayList<>(size);
		for (int i = 0; i < size; i++) {
			out.add(fix.apply(i < values.size() ? values.get(i) : pad));
		}
		return List.copyOf(out);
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
	 * The mode of a channel pair.
	 *
	 * @param pair 0 for A-B, 1 for C-D
	 * @return its mode
	 */
	public AmpMode mode(int pair) {
		return modes.get(pair);
	}

	/**
	 * The gain of a channel.
	 *
	 * @param channel 0 for A to 3 for D
	 * @return its gain
	 */
	public int gain(int channel) {
		return gains.get(channel);
	}

	/**
	 * These settings, switched on or off.
	 *
	 * @param value whether the amplifier is on
	 * @return the new settings
	 */
	public AmpSettings withOn(boolean value) {
		return new AmpSettings(value, modes, gains);
	}

	/**
	 * These settings with another mode on a pair.
	 *
	 * @param pair 0 for A-B, 1 for C-D
	 * @param value the mode
	 * @return the new settings
	 */
	public AmpSettings withMode(int pair, AmpMode value) {
		List<AmpMode> changed = new ArrayList<>(modes);
		changed.set(pair, value);
		return new AmpSettings(on, changed, gains);
	}

	/**
	 * These settings with another gain on a channel.
	 *
	 * @param channel 0 for A to 3 for D
	 * @param value the gain
	 * @return the new settings
	 */
	public AmpSettings withGain(int channel, int value) {
		List<Integer> changed = new ArrayList<>(gains);
		changed.set(channel, value);
		return new AmpSettings(on, modes, changed);
	}

	/**
	 * These settings as an amplifier of {@code model} keeps them: the pairs and channels it lacks go back to stereo and
	 * full gain, so a forged packet leaves nothing in them.
	 *
	 * @param model the amplifier's model
	 * @return the settings it keeps
	 */
	public AmpSettings within(AmpModel model) {
		return new AmpSettings(on, modes.subList(0, model.pairs()), gains.subList(0, model.channels()));
	}
}
