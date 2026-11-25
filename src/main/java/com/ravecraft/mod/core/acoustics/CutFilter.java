package com.ravecraft.mod.core.acoustics;

/**
 * A 24 dB per octave Linkwitz-Riley filter: two identical Butterworth biquads (RBJ) in a row, 6 dB down at the corner.
 * Keeps its state between calls. Not thread-safe: one per stream.
 */
public final class CutFilter {
	private static final double Q = Math.sqrt(0.5);

	private final double outer;
	private final double inner;
	private final double a1;
	private final double a2;
	private final double[] first = new double[2];
	private final double[] second = new double[2];

	private CutFilter(double sampleRate, double cornerHz, double side) {
		double w0 = 2 * Math.PI * cornerHz / sampleRate;
		double cos = Math.cos(w0);
		double alpha = Math.sin(w0) / (2 * Q);
		double a0 = 1 + alpha;
		outer = (1 + side * cos) / 2 / a0;
		inner = -side * 2 * outer;
		a1 = -(cos + cos) / a0;
		a2 = (1 - alpha) / a0;
	}

	/**
	 * A filter that removes what is under its corner.
	 *
	 * @param sampleRate the stream's sample rate, in hertz
	 * @param cornerHz the corner frequency, in hertz
	 * @return the filter
	 */
	public static CutFilter low(double sampleRate, double cornerHz) {
		return new CutFilter(sampleRate, cornerHz, 1);
	}

	/**
	 * A filter that removes what is above its corner.
	 *
	 * @param sampleRate the stream's sample rate, in hertz
	 * @param cornerHz the corner frequency, in hertz
	 * @return the filter
	 */
	public static CutFilter high(double sampleRate, double cornerHz) {
		return new CutFilter(sampleRate, cornerHz, -1);
	}

	/**
	 * Filters the next sample.
	 *
	 * @param sample the sample
	 * @return the filtered sample
	 */
	public double next(double sample) {
		return step(step(sample, first), second);
	}

	private double step(double sample, double[] z) {
		double y = outer * sample + z[0];
		z[0] = inner * sample - a1 * y + z[1];
		z[1] = outer * sample - a2 * y;
		return y;
	}
}
