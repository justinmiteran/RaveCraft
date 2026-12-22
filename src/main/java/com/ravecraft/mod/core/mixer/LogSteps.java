package com.ravecraft.mod.core.mixer;

import java.util.List;
import java.util.stream.IntStream;

/**
 * The steps of a control that the ear hears in ratios (a frequency, a time): each one is the same factor above the last.
 *
 * @param min the value of the first step
 * @param max the value of the last step
 * @param count the number of the last step, counted from 0
 * @param marks values the control must reach, such as a fresh setting: each takes the place of the step nearest to it
 */
public record LogSteps(int min, int max, int count, List<Integer> marks) {
	/** A low cut's frequency, in hertz. */
	public static final LogSteps CUT = new LogSteps(VoieProcessing.MIN_CUT, VoieProcessing.MAX_CUT, 48,
			List.of(VoieProcessing.FRESH_CUT));
	/** An equalizer band's frequency, in hertz. */
	public static final LogSteps HZ = new LogSteps(EqBand.MIN_HZ, EqBand.MAX_HZ, 120,
			IntStream.range(0, VoieProcessing.BANDS).mapToObj(i -> EqBand.fresh(i).hz()).toList());
	/** An equalizer band's Q, in hundredths. */
	public static final LogSteps Q = new LogSteps(EqBand.MIN_Q, EqBand.MAX_Q, 30,
			List.of(EqBand.fresh(0).qHundredths()));
	/** A compressor's ratio, in tenths. */
	public static final LogSteps RATIO = new LogSteps(Compressor.MIN_RATIO, Compressor.MAX_RATIO, 30,
			List.of(Compressor.DEFAULT.ratioTenths()));
	/** A compressor's or a limiter's release, in milliseconds. */
	public static final LogSteps RELEASE = new LogSteps(Compressor.MIN_RELEASE, Compressor.MAX_RELEASE, 48,
			List.of(Compressor.DEFAULT.releaseMs()));

	/** A delay's time, in milliseconds. */
	public static final LogSteps TIME = new LogSteps(EffectSettings.MIN_TIME, EffectSettings.MAX_TIME, 96,
			List.of(EffectSettings.FRESH_TIME));

	/**
	 * The value of a step.
	 *
	 * @param step the step, from 0 to {@link #count}
	 * @return its value
	 */
	public int value(int step) {
		for (int mark : marks) {
			if (step(mark) == step) {
				return mark;
			}
		}
		return (int) Math.round(min * Math.pow((double) max / min, (double) step / count));
	}

	/**
	 * The step nearest to a value.
	 *
	 * @param value the value
	 * @return its step
	 */
	public int step(int value) {
		double ratio = (double) Math.clamp(value, min, max) / min;
		return (int) Math.round(count * Math.log(ratio) / Math.log((double) max / min));
	}
}
