package com.ravecraft.mod.core.processor;

import com.ravecraft.mod.core.amp.AmpSettings;
import com.ravecraft.mod.core.mixer.Limiter;

/**
 * What is set on one output of a system processor.
 *
 * @param source the inputs it takes
 * @param lowCutHz what is cut below, from {@link #LOW_CUT_MIN} to {@link #LOW_CUT_MAX}, or {@link #CUT_OFF}
 * @param highCutHz what is cut above, from {@link #HIGH_CUT_MIN} to {@link #HIGH_CUT_MAX}, or {@link #CUT_OFF}
 * @param gain the gain in decibels, from {@link #GAIN_OFF} to {@link #MAX_GAIN}
 * @param muted whether the output is muted
 * @param limiter its limiter, whose threshold does not go under {@link #MIN_THRESHOLD}
 */
public record ProcessorOutput(ProcessorSource source, int lowCutHz, int highCutHz, int gain, boolean muted,
		Limiter limiter) {
	/** The lowest low cut, in hertz. */
	public static final int LOW_CUT_MIN = 20;
	/** The highest low cut, in hertz. */
	public static final int LOW_CUT_MAX = 500;
	/** The lowest high cut, in hertz: low enough to feed subs alone. */
	public static final int HIGH_CUT_MIN = 20;
	/** The highest high cut, in hertz. */
	public static final int HIGH_CUT_MAX = 20000;
	/** A cut that does nothing. */
	public static final int CUT_OFF = 0;
	/** The highest gain, in decibels. */
	public static final int MAX_GAIN = 6;
	/** The gain at which the output is silent. */
	public static final int GAIN_OFF = AmpSettings.GAIN_OFF;
	/** The lowest limiter threshold, in decibels. */
	public static final int MIN_THRESHOLD = -30;

	private static final int TOPS_LOW_CUT = 100;
	private static final int SUBS_HIGH_CUT = 100;

	/** Clamps the cuts, the gain and the threshold. */
	public ProcessorOutput {
		lowCutHz = cut(lowCutHz, LOW_CUT_MIN, LOW_CUT_MAX);
		highCutHz = cut(highCutHz, HIGH_CUT_MIN, HIGH_CUT_MAX);
		gain = Math.clamp(gain, GAIN_OFF, MAX_GAIN);
		limiter = limiter.withThreshold(Math.max(limiter.thresholdDb(), MIN_THRESHOLD));
	}

	private static int cut(int hz, int min, int max) {
		return hz <= CUT_OFF ? CUT_OFF : Math.clamp(hz, min, max);
	}

	/**
	 * A fresh output: full band, unity gain, limiter off.
	 *
	 * @param source the inputs it takes
	 * @return the output
	 */
	public static ProcessorOutput fresh(ProcessorSource source) {
		return new ProcessorOutput(source, CUT_OFF, CUT_OFF, 0, false, Limiter.DEFAULT);
	}

	/**
	 * The gain as decibels.
	 *
	 * @return the decibels; negative infinity for {@link #GAIN_OFF}
	 */
	public double gainDb() {
		return AmpSettings.decibels(gain);
	}

	/**
	 * The level that goes out: the gain, capped by the limiter when it is on.
	 *
	 * @return the decibels
	 */
	public double levelDb() {
		return limiter.on() ? Math.min(gainDb(), limiter.thresholdDb()) : gainDb();
	}

	/**
	 * This output filled by a preset.
	 *
	 * @param preset the preset
	 * @return the new output
	 */
	public ProcessorOutput with(ProcessorPreset preset) {
		return switch (preset) {
			case TOPS -> withLowCutHz(TOPS_LOW_CUT).withHighCutHz(CUT_OFF);
			case SUBS -> withSource(ProcessorSource.BOTH).withLowCutHz(CUT_OFF).withHighCutHz(SUBS_HIGH_CUT);
		};
	}

	/**
	 * This output with another source.
	 *
	 * @param value the source
	 * @return the new output
	 */
	public ProcessorOutput withSource(ProcessorSource value) {
		return new ProcessorOutput(value, lowCutHz, highCutHz, gain, muted, limiter);
	}

	/**
	 * This output with another low cut.
	 *
	 * @param value the cut, in hertz
	 * @return the new output
	 */
	public ProcessorOutput withLowCutHz(int value) {
		return new ProcessorOutput(source, value, highCutHz, gain, muted, limiter);
	}

	/**
	 * This output with another high cut.
	 *
	 * @param value the cut, in hertz
	 * @return the new output
	 */
	public ProcessorOutput withHighCutHz(int value) {
		return new ProcessorOutput(source, lowCutHz, value, gain, muted, limiter);
	}

	/**
	 * This output with another gain.
	 *
	 * @param value the gain, in decibels
	 * @return the new output
	 */
	public ProcessorOutput withGain(int value) {
		return new ProcessorOutput(source, lowCutHz, highCutHz, value, muted, limiter);
	}

	/**
	 * This output, muted or not.
	 *
	 * @param value whether it is muted
	 * @return the new output
	 */
	public ProcessorOutput withMuted(boolean value) {
		return new ProcessorOutput(source, lowCutHz, highCutHz, gain, value, limiter);
	}

	/**
	 * This output with another limiter.
	 *
	 * @param value the limiter
	 * @return the new output
	 */
	public ProcessorOutput withLimiter(Limiter value) {
		return new ProcessorOutput(source, lowCutHz, highCutHz, gain, muted, value);
	}
}
