package com.ravecraft.mod.core.audio.stream;

import com.ravecraft.mod.core.audio.StreamFormat;
import java.util.Arrays;

/**
 * Streaming mono resampler to {@link StreamFormat#SAMPLE_RATE}. Each output sample is a windowed-sinc low-pass of the
 * input around it, so the treble keeps its level and nothing above either Nyquist frequency folds back. It keeps its
 * position and the last input samples between calls, so audio cut into blocks of any size resamples without clicks or
 * drift; {@link #flush()} gives the samples held back at the end.
 */
public final class Resampler {
	/** Zero crossings of the filter on each side of an output sample. */
	private static final int HALF_CROSSINGS = 32;
	/** The cutoff, relative to the lower Nyquist frequency: the filter is at full rejection just above that. */
	private static final double CUTOFF = 0.93;
	/** The Kaiser window's shape: about 80 dB of rejection. */
	private static final double KAISER_BETA = 7.86;
	/** Sub-sample positions kept. Every usual rate needs fewer; an odd one is rounded to the nearest. */
	private static final int MAX_PHASES = 1024;
	private static final double BESSEL_PRECISION = 1e-12;

	private final int fromRate;
	private final boolean identity;
	/** Input samples read before and after an output sample. */
	private final int half;
	private final int phases;
	/** One filter per sub-sample position, each summing to 1. */
	private final float[][] filters;
	/** The input still needed, from {@code half - 1} samples before the next output sample. */
	private float[] pending;
	private int pendingCount;
	/** Where the next output sample is after its input sample, in 1/{@link StreamFormat#SAMPLE_RATE} of one. */
	private int fraction;

	/**
	 * Creates a resampler.
	 *
	 * @param fromRate the input sample rate, positive
	 */
	public Resampler(int fromRate) {
		if (fromRate <= 0) {
			throw new IllegalArgumentException("Invalid sample rate " + fromRate);
		}
		this.fromRate = fromRate;
		this.identity = fromRate == StreamFormat.SAMPLE_RATE;
		double scale = CUTOFF * Math.min(1, StreamFormat.SAMPLE_RATE / (double) fromRate);
		this.half = identity ? 0 : (int) Math.ceil(HALF_CROSSINGS / scale);
		this.phases = Math.min(MAX_PHASES, StreamFormat.SAMPLE_RATE / gcd(fromRate, StreamFormat.SAMPLE_RATE));
		this.filters = identity ? new float[0][] : filters(scale);
		this.pending = new float[2 * half];
		// Silence before the first sample, which is where the first output sample is.
		this.pendingCount = Math.max(0, half - 1);
	}

	/**
	 * Resamples the next block.
	 *
	 * @param in the input samples
	 * @param length the samples of {@code in} to read
	 * @return the output samples; their count varies from block to block
	 */
	public short[] process(short[] in, int length) {
		if (identity) {
			return Arrays.copyOf(in, length);
		}
		if (pendingCount + length > pending.length) {
			pending = Arrays.copyOf(pending, pendingCount + length);
		}
		for (int i = 0; i < length; i++) {
			pending[pendingCount++] = in[i];
		}
		return drain();
	}

	/**
	 * The end of the input: the last output samples, which were waiting for the input after them.
	 *
	 * @return the last output samples
	 */
	public short[] flush() {
		return process(new short[half], half);
	}

	/** Every output sample whose input is complete; the input no longer needed is dropped. */
	private short[] drain() {
		long room = Math.max(0, pendingCount - 2L * half + 1);
		short[] out = new short[(int) (room * StreamFormat.SAMPLE_RATE / fromRate) + 1];
		int count = 0;
		int start = 0;
		while (start + 2 * half <= pendingCount) {
			out[count++] = sample(start);
			fraction += fromRate;
			start += fraction / StreamFormat.SAMPLE_RATE;
			fraction %= StreamFormat.SAMPLE_RATE;
		}
		// start never passes the pending input: one step is far shorter than the filter.
		System.arraycopy(pending, start, pending, 0, pendingCount - start);
		pendingCount -= start;
		return Arrays.copyOf(out, count);
	}

	private short sample(int start) {
		float[] filter = filters[(int) Math.round(fraction * (double) phases / StreamFormat.SAMPLE_RATE)];
		float sum = 0;
		for (int i = 0; i < filter.length; i++) {
			sum += filter[i] * pending[start + i];
		}
		return (short) Math.clamp(Math.round(sum), Short.MIN_VALUE, Short.MAX_VALUE);
	}

	/** The filter of each sub-sample position, the last one being a whole sample later than the first. */
	private float[][] filters(double scale) {
		float[][] all = new float[phases + 1][2 * half];
		double[] weights = new double[2 * half];
		for (int p = 0; p <= phases; p++) {
			double sum = 0;
			for (int i = 0; i < weights.length; i++) {
				weights[i] = weight((i - (half - 1) - p / (double) phases) * scale);
				sum += weights[i];
			}
			for (int i = 0; i < weights.length; i++) {
				all[p][i] = (float) (weights[i] / sum);
			}
		}
		return all;
	}

	/** The windowed sinc at {@code x} zero crossings from its centre. */
	private static double weight(double x) {
		double edge = x / HALF_CROSSINGS;
		if (Math.abs(edge) >= 1) {
			return 0;
		}
		double sinc = x == 0 ? 1 : Math.sin(Math.PI * x) / (Math.PI * x);
		return sinc * bessel(KAISER_BETA * Math.sqrt(1 - edge * edge));
	}

	/** The modified Bessel function of the first kind and order 0, from its series. */
	private static double bessel(double x) {
		double sum = 1;
		double term = 1;
		for (int k = 1; term > sum * BESSEL_PRECISION; k++) {
			term *= (x / (2 * k)) * (x / (2 * k));
			sum += term;
		}
		return sum;
	}

	private static int gcd(int a, int b) {
		return b == 0 ? a : gcd(b, a % b);
	}
}
