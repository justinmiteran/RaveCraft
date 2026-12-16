package com.ravecraft.mod.core.audio.mix;

import java.util.Arrays;

import com.ravecraft.mod.core.acoustics.Biquad;
import com.ravecraft.mod.core.acoustics.Peak;
import com.ravecraft.mod.core.acoustics.Shelf;
import com.ravecraft.mod.core.mixer.DbStep;
import com.ravecraft.mod.core.mixer.EqCurve;
import com.ravecraft.mod.core.mixer.VoieProcessing;
import com.ravecraft.mod.core.mixer.VoieSettings;

/**
 * The filtering of one signal through one voie, before its fader: the input gain and the low cut, then the equalizers,
 * the analog mixer's three bands and the digital one's four, each flat on the other mixer. Between the two halves goes
 * the gate and the compressor's gain. The low cut always runs, so its state stays warm, and fades in or out across the
 * block where it is switched; the input gain ramps from one block to the next: a moved knob never clicks. The three
 * bands need no ramp: they carry the signal smoothly from the old curve to the new. Keeps its state between calls. Not
 * thread-safe: one per signal.
 */
public final class HopChain {
	private static final double LOW_HZ = 80;
	private static final double MID_HZ = 2_500;
	private static final double MID_Q = 0.7;
	private static final double HIGH_HZ = 12_000;

	private final Biquad cut1;
	private final Biquad cut2;
	private final Shelf low;
	private final Peak mid;
	private final Shelf high;
	private final Biquad[] bands = new Biquad[VoieProcessing.BANDS];
	private double gain = Double.NaN;
	/** How much of the low cut was heard at the end of the last block: 0 off, 1 on. */
	private double cutMix = Double.NaN;

	/**
	 * A chain with flat filters.
	 *
	 * @param sampleRate the stream's sample rate, in hertz
	 */
	public HopChain(double sampleRate) {
		cut1 = new Biquad(sampleRate);
		cut2 = new Biquad(sampleRate);
		low = Shelf.low(sampleRate, LOW_HZ);
		mid = Peak.of(sampleRate, MID_HZ, MID_Q);
		high = Shelf.high(sampleRate, HIGH_HZ);
		Arrays.setAll(bands, i -> new Biquad(sampleRate));
	}

	/**
	 * Filters a block in place, without a gate or a compressor: the signal as it stands before the mute and the fader.
	 *
	 * @param samples the mono samples
	 * @param count how many to process
	 * @param voie the settings of the voie
	 */
	public void filter(float[] samples, int count, VoieSettings voie) {
		input(samples, count, voie);
		equalize(samples, count, voie);
	}

	/**
	 * Runs the first half in place: the input gain, then the low cut.
	 *
	 * @param samples the mono samples
	 * @param count how many to process
	 * @param voie the settings of the voie
	 */
	public void input(float[] samples, int count, VoieSettings voie) {
		int cutHz = voie.processing().cutHz();
		cut1.aim(Biquad.Shape.LOW_CUT, cutHz, 0, EqCurve.CUT_Q, count);
		cut2.aim(Biquad.Shape.LOW_CUT, cutHz, 0, EqCurve.CUT_Q, count);
		double gainTo = DbStep.amplitude(voie.gainDb());
		double gainFrom = Double.isNaN(gain) ? gainTo : gain;
		double cutTo = voie.lowCut() ? 1 : 0;
		double cutFrom = Double.isNaN(cutMix) ? cutTo : cutMix;
		double last = Math.max(1, count - 1);
		for (int i = 0; i < count; i++) {
			double t = i / last;
			double x = samples[i] * (gainFrom + (gainTo - gainFrom) * t);
			double mix = cutFrom + (cutTo - cutFrom) * t;
			samples[i] = (float) (cut2.next(cut1.next(x)) * mix + x * (1 - mix));
		}
		gain = gainTo;
		cutMix = cutTo;
	}

	/**
	 * Runs the second half in place: the equalizers.
	 *
	 * @param samples the mono samples
	 * @param count how many to process
	 * @param voie the settings of the voie
	 */
	public void equalize(float[] samples, int count, VoieSettings voie) {
		low.gainDb(voie.lowDb());
		mid.gainDb(voie.midDb());
		high.gainDb(voie.highDb());
		for (int i = 0; i < count; i++) {
			samples[i] = (float) high.next(mid.next(low.next(samples[i])));
		}
		for (int band = 0; band < bands.length; band++) {
			Biquad filter = bands[band];
			EqCurve.aim(filter, band, voie.processing().bands().get(band), count);
			if (!filter.idle()) {
				run(filter, samples, count);
			}
		}
	}

	private static void run(Biquad filter, float[] samples, int count) {
		for (int i = 0; i < count; i++) {
			samples[i] = (float) filter.next(samples[i]);
		}
	}
}
