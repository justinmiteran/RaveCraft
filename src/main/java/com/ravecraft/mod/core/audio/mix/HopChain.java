package com.ravecraft.mod.core.audio.mix;

import com.ravecraft.mod.core.acoustics.CutFilter;
import com.ravecraft.mod.core.acoustics.Peak;
import com.ravecraft.mod.core.acoustics.Shelf;
import com.ravecraft.mod.core.mixer.DbStep;
import com.ravecraft.mod.core.mixer.VoieSettings;

/**
 * The filtering of one signal through one voie of an analog table, before its fader: low cut, 3-band EQ, then the
 * input gain. The low cut always runs, so its state stays warm, and fades in or out across the block where it is
 * switched; the input gain ramps from one block to the next: a moved knob never clicks. The EQ needs no ramp: its
 * filters carry the signal smoothly from the old curve to the new. Keeps its state between calls. Not thread-safe:
 * one per signal.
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
	/** How much of the low cut was heard at the end of the last block: 0 off, 1 on. */
	private double cutMix = Double.NaN;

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
	 * Filters a block in place, up to the input gain: the signal as it stands before the mute and the fader.
	 *
	 * @param samples the mono samples
	 * @param count how many to process
	 * @param voie the settings of the voie
	 */
	public void filter(float[] samples, int count, VoieSettings voie) {
		low.gainDb(voie.lowDb());
		mid.gainDb(voie.midDb());
		high.gainDb(voie.highDb());
		double gainTo = DbStep.amplitude(voie.gainDb());
		double gainFrom = Double.isNaN(gain) ? gainTo : gain;
		double cutTo = voie.lowCut() ? 1 : 0;
		double cutFrom = Double.isNaN(cutMix) ? cutTo : cutMix;
		double last = Math.max(1, count - 1);
		for (int i = 0; i < count; i++) {
			double t = i / last;
			double dry = samples[i];
			double mix = cutFrom + (cutTo - cutFrom) * t;
			double x = cut.next(dry) * mix + dry * (1 - mix);
			x = high.next(mid.next(low.next(x)));
			samples[i] = (float) (x * (gainFrom + (gainTo - gainFrom) * t));
		}
		gain = gainTo;
		cutMix = cutTo;
	}
}
