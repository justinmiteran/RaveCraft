package com.ravecraft.mod.core.audio.mix;

import com.ravecraft.mod.core.acoustics.CutFilter;
import com.ravecraft.mod.core.acoustics.Peak;
import com.ravecraft.mod.core.acoustics.Shelf;
import com.ravecraft.mod.core.mixer.DbStep;
import com.ravecraft.mod.core.mixer.VoieSettings;

/**
 * The processing of one signal through one voie of an analog table: low cut, 3-band EQ, then the input gain times the
 * hop's gain. The gain ramps from one block to the next, so a moved knob never clicks. Keeps its filter state between
 * calls. Not thread-safe: one per signal.
 */
public final class HopChain {
	private static final double LOW_HZ = 80;
	private static final double MID_HZ = 2_500;
	private static final double MID_Q = 0.7;
	private static final double HIGH_HZ = 12_000;

	private final CutFilter cut;
	private final Shelf low;
	private final Peak mid;
	private final Shelf high;
	private double gain = Double.NaN;

	/**
	 * A chain with flat filters.
	 *
	 * @param sampleRate the stream's sample rate, in hertz
	 */
	public HopChain(double sampleRate) {
		cut = CutFilter.low(sampleRate, LOW_HZ);
		low = Shelf.low(sampleRate, LOW_HZ);
		mid = Peak.of(sampleRate, MID_HZ, MID_Q);
		high = Shelf.high(sampleRate, HIGH_HZ);
	}

	/**
	 * Processes a block in place.
	 *
	 * @param samples the mono samples
	 * @param count how many to process
	 * @param voie the settings of the voie
	 * @param hopGain the hop's gain, from {@link HopGain}
	 */
	public void process(float[] samples, int count, VoieSettings voie, double hopGain) {
		low.gainDb(voie.lowDb());
		mid.gainDb(voie.midDb());
		high.gainDb(voie.highDb());
		double target = DbStep.amplitude(voie.gainDb()) * hopGain;
		double from = Double.isNaN(gain) ? target : gain;
		double step = count > 1 ? (target - from) / (count - 1) : 0;
		for (int i = 0; i < count; i++) {
			double x = voie.lowCut() ? cut.next(samples[i]) : samples[i];
			x = high.next(mid.next(low.next(x)));
			samples[i] = (float) (x * (from + step * i));
		}
		gain = target;
	}
}
