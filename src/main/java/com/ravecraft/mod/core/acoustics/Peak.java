package com.ravecraft.mod.core.acoustics;

/**
 * A peaking filter (RBJ biquad): raises or cuts a band around its centre. Its gain may change between two samples; at 0
 * dB the signal passes untouched. Keeps its state between calls. Not thread-safe: one per stream.
 */
public final class Peak {
	private final double cos;
	private final double alpha;
	private double gainDb = Double.NaN;
	private double b0;
	private double b1;
	private double b2;
	private double a1;
	private double a2;
	private double z1;
	private double z2;

	private Peak(double sampleRate, double hz, double q) {
		double w0 = 2 * Math.PI * hz / sampleRate;
		cos = Math.cos(w0);
		alpha = Math.sin(w0) / (2 * q);
		gainDb(0);
	}

	/**
	 * A peaking filter at 0 dB.
	 *
	 * @param sampleRate the stream's sample rate, in hertz
	 * @param hz the centre frequency, in hertz
	 * @param q the width of the band; higher is narrower
	 * @return the filter
	 */
	public static Peak of(double sampleRate, double hz, double q) {
		return new Peak(sampleRate, hz, q);
	}

	/**
	 * Sets the gain at the centre.
	 *
	 * @param db the gain, in decibels, negative to cut
	 */
	public void gainDb(double db) {
		if (db == gainDb) {
			return;
		}
		gainDb = db;
		double a = Decibels.toAmplitude(db / 2);
		double a0 = 1 + alpha / a;
		b0 = (1 + alpha * a) / a0;
		b1 = -(cos + cos) / a0;
		b2 = (1 - alpha * a) / a0;
		a1 = b1;
		a2 = (1 - alpha / a) / a0;
	}

	/**
	 * Filters the next sample.
	 *
	 * @param sample the sample
	 * @return the filtered sample
	 */
	public double next(double sample) {
		double y = b0 * sample + z1;
		z1 = b1 * sample - a1 * y + z2;
		z2 = b2 * sample - a2 * y;
		return y;
	}
}
