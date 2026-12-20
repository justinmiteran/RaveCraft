package com.ravecraft.mod.core.audio.mix;

import com.ravecraft.mod.core.audio.dsp.Decibels;
import com.ravecraft.mod.core.mixer.Limiter;

/**
 * The limiter of an output: from how loud it is, sample by sample, the gain that keeps it under the threshold. It turns
 * down at once and lets go slowly. A new threshold, or the switch, glides over a block, so nothing clicks. Keeps its
 * state between calls. Not thread-safe: one per output.
 */
// shortcut: no look-ahead, so a hard attack is flattened at once; add a few ms of it if players hear it crackle
public final class PeakLimiter {
	/** A reduction this small is not heard, in decibels. */
	private static final double UNHEARD_DB = 0.01;
	private static final double MS = 1000;

	private final double sampleRate;
	private double thresholdDb = Double.NaN;
	/** How much of it works: 0 off, 1 on. */
	private double mix;
	private double reducedDb;
	private double reductionDb;

	/**
	 * A limiter at rest.
	 *
	 * @param sampleRate the sample rate, in hertz
	 */
	public PeakLimiter(double sampleRate) {
		this.sampleRate = sampleRate;
	}

	/**
	 * Whether it leaves the output alone, so that a block can skip it.
	 *
	 * @param with the settings
	 * @return true when it is off and its gain is back at 0 dB
	 */
	public boolean idle(Limiter with) {
		return !with.on() && mix == 0 && reducedDb == 0;
	}

	/**
	 * Computes the gains of a block.
	 *
	 * @param peaks how loud the output is at each sample, 0 or more
	 * @param count how many samples
	 * @param with the settings
	 * @param unit the volume that a peak of 1 stands for
	 * @param out where the gains go
	 */
	public void gains(float[] peaks, int count, Limiter with, double unit, float[] out) {
		// shortcut: the volume steps between blocks, unlike the threshold; glide it if moving it is heard as clicks
		double release = Math.exp(-1 / (with.releaseMs() / MS * sampleRate));
		double from = Double.isNaN(thresholdDb) ? with.thresholdDb() : thresholdDb;
		double step = (with.thresholdDb() - from) / count;
		double mixTo = with.on() ? 1 : 0;
		double mixStep = (mixTo - mix) / count;
		reductionDb = 0;
		for (int i = 0; i < count; i++) {
			double wanted = over(peaks[i] * unit, from + step * (i + 1)) * (mix + mixStep * (i + 1));
			double left = reducedDb * release;
			reducedDb = Math.max(wanted, left < UNHEARD_DB ? 0 : left);
			reductionDb = Math.max(reductionDb, reducedDb);
			out[i] = reducedDb == 0 ? 1 : (float) Decibels.toAmplitude(-reducedDb);
		}
		thresholdDb = with.thresholdDb();
		mix = mixTo;
	}

	/** How far a peak passes a threshold, in decibels, 0 when it does not. */
	private static double over(double peak, double thresholdDb) {
		return peak <= 0 ? 0 : Math.max(0, Decibels.fromAmplitude(peak) - thresholdDb);
	}

	/**
	 * The largest reduction in the last block.
	 *
	 * @return the reduction, in decibels, 0 or more
	 */
	public double reductionDb() {
		return reductionDb;
	}
}
