package com.ravecraft.mod.core.audio.dsp;

/**
 * One section of a parametric equalizer (RBJ biquad) whose shape, frequency, gain and Q may all change while it plays: the
 * frequency, the gain and the Q glide there, by short steps between which the coefficients move in a straight line, and
 * every filter on the way is stable. A new shape fades in over the old one: between two shapes, the straight line may pass
 * by filters that boom. Keeps its state between calls. Not thread-safe: one per stream.
 */
public final class Biquad {
	/** The highest frequency a filter sits at, as a share of the sample rate: past half of it, there is no sound. */
	private static final double MAX_SHARE = 0.45;
	/** Under this, what rings on is inaudible. */
	private static final double SILENT = 1e-7;
	/** Where a1 and a2 are among the coefficients. */
	private static final int A1 = 3;
	private static final int A2 = 4;
	/** How many samples a step of a glide lasts. */
	private static final int STEP = 32;

	/** What a filter does around its frequency. */
	public enum Shape {
		/** Raises or cuts around the frequency. */
		BELL,
		/** Raises or cuts what is under the frequency. */
		LOW_SHELF,
		/** Raises or cuts what is above the frequency. */
		HIGH_SHELF,
		/** Removes what is under the frequency, 12 dB per octave; has no gain. */
		LOW_CUT
	}

	private final double sampleRate;
	private Shape shape;
	private double hz;
	private double gainDb;
	private double q;
	private double fromHz;
	private double fromGainDb;
	private double fromQ;
	/** The coefficients in use, then those at the end of the step: b0, b1, b2, a1, a2. */
	private final double[] now = {1, 0, 0, 0, 0};
	private final double[] next = now.clone();
	private final double[] slope = new double[now.length];
	/** How many samples the glide lasts, and how many it has left, in all and in this step. */
	private int glide;
	private int left;
	private int stepLeft;
	private double z1;
	private double z2;
	/** The shape that fades out: its coefficients and state, over how many samples, and how many are left. */
	private final double[] old = now.clone();
	private double oldZ1;
	private double oldZ2;
	private int fade;
	private int fadeLeft;

	/**
	 * A filter that changes nothing until {@link #aim}.
	 *
	 * @param sampleRate the stream's sample rate, in hertz
	 */
	public Biquad(double sampleRate) {
		this.sampleRate = sampleRate;
	}

	/**
	 * Sets what the filter does. The first call takes effect at once, the next ones glide, or fade to a new shape.
	 *
	 * @param shape its shape
	 * @param hz its frequency, in hertz
	 * @param gainDb its gain, in decibels; a low cut has none
	 * @param q its Q; higher is narrower
	 * @param samples over how many samples it glides there
	 */
	public void aim(Shape shape, double hz, double gainDb, double q, int samples) {
		if (shape == this.shape && hz == this.hz && gainDb == this.gainDb && q == this.q) {
			return;
		}
		boolean first = this.shape == null;
		boolean same = shape == this.shape;
		if (same) {
			from(at(this.hz, fromHz), blend(fromGainDb, this.gainDb), at(this.q, fromQ));
		} else {
			from(hz, gainDb, q);
		}
		this.shape = shape;
		this.hz = hz;
		this.gainDb = gainDb;
		this.q = q;
		glide = same ? Math.max(1, samples) : 0;
		left = glide;
		if (same) {
			step(STEP);
		} else {
			reshape(first ? 0 : samples);
		}
	}

	/** Takes the aimed shape at once, from rest, and lets what was there fade out over {@code samples}. */
	private void reshape(int samples) {
		System.arraycopy(now, 0, old, 0, now.length);
		oldZ1 = z1;
		oldZ2 = z2;
		z1 = 0;
		z2 = 0;
		fade = samples;
		fadeLeft = samples;
		stepLeft = 0;
		compute(hz, gainDb, q);
		System.arraycopy(next, 0, now, 0, now.length);
	}

	private void from(double hz, double gainDb, double q) {
		fromHz = hz;
		fromGainDb = gainDb;
		fromQ = q;
	}

	/** How much of the glide is done, from 0 to 1. */
	private double done() {
		return glide == 0 ? 1 : 1 - (double) left / glide;
	}

	private double at(double to, double from) {
		return from * Math.pow(to / from, done());
	}

	private double blend(double from, double to) {
		return from + (to - from) * done();
	}

	/** Starts the next step of the glide: a straight line to where it is {@code samples} later. */
	private void step(int samples) {
		stepLeft = Math.min(samples, left);
		left -= stepLeft;
		compute(at(hz, fromHz), blend(fromGainDb, gainDb), at(q, fromQ));
		for (int i = 0; i < now.length; i++) {
			slope[i] = (next[i] - now[i]) / stepLeft;
		}
	}

	private void compute(double hz, double gainDb, double q) {
		double w0 = 2 * Math.PI * Math.min(hz / sampleRate, MAX_SHARE);
		double cos = Math.cos(w0);
		double alpha = Math.sin(w0) / (2 * q);
		double a = Decibels.toAmplitude(gainDb / 2);
		switch (shape) {
			case BELL -> set(1 + alpha * a, -(2 * cos), 1 - alpha * a, 1 + alpha / a, -(2 * cos), 1 - alpha / a);
			case LOW_SHELF -> shelf(a, cos, alpha, 1);
			case HIGH_SHELF -> shelf(a, cos, alpha, -1);
			case LOW_CUT -> set((1 + cos) / 2, -(1 + cos), (1 + cos) / 2, 1 + alpha, -(2 * cos), 1 - alpha);
		}
	}

	/** A shelf under the frequency when {@code side} is 1, above it when it is -1. */
	private void shelf(double a, double cos, double alpha, int side) {
		double c = side * cos;
		double tilt = 2 * Math.sqrt(a) * alpha;
		set(a * (a + 1 - (a - 1) * c + tilt), side * 2 * a * (a - 1 - (a + 1) * c), a * (a + 1 - (a - 1) * c - tilt),
				a + 1 + (a - 1) * c + tilt, -side * 2 * (a - 1 + (a + 1) * c), a + 1 + (a - 1) * c - tilt);
	}

	private void set(double b0, double b1, double b2, double a0, double a1, double a2) {
		next[0] = b0 / a0;
		next[1] = b1 / a0;
		next[2] = b2 / a0;
		next[A1] = a1 / a0;
		next[A2] = a2 / a0;
	}

	/**
	 * Whether the filter passes the signal untouched, so that a block can skip it.
	 *
	 * @return true at 0 dB, once it has glided there and rings no more
	 */
	public boolean idle() {
		boolean gliding = left > 0 || stepLeft > 0 || fadeLeft > 0;
		return shape != Shape.LOW_CUT && gainDb == 0 && !gliding && Math.abs(z1) + Math.abs(z2) < SILENT;
	}

	/**
	 * Filters the next sample.
	 *
	 * @param sample the sample
	 * @return the filtered sample
	 */
	public double next(double sample) {
		if (stepLeft > 0) {
			glide();
		}
		double y = now[0] * sample + z1;
		z1 = now[1] * sample - now[A1] * y + z2;
		z2 = now[2] * sample - now[A2] * y;
		return fadeLeft > 0 ? faded(sample, y) : y;
	}

	private double faded(double sample, double y) {
		double was = old[0] * sample + oldZ1;
		oldZ1 = old[1] * sample - old[A1] * was + oldZ2;
		oldZ2 = old[2] * sample - old[A2] * was;
		double share = (double) fadeLeft / fade;
		fadeLeft--;
		return y + (was - y) * share;
	}

	private void glide() {
		stepLeft--;
		for (int i = 0; i < now.length; i++) {
			now[i] = stepLeft == 0 ? next[i] : now[i] + slope[i];
		}
		if (stepLeft == 0 && left > 0) {
			step(STEP);
		}
	}

	/**
	 * What the filter does to a tone, at the end of its glide's current step: where it is aimed, when it does not glide.
	 *
	 * @param hz the tone's frequency, in hertz
	 * @return its gain, in decibels
	 */
	public double responseDb(double hz) {
		double w = 2 * Math.PI * hz / sampleRate;
		return Decibels.fromPower(power(next[0], next[1], next[2], w) / power(1, next[A1], next[A2], w));
	}

	/** The squared size of {@code c0 + c1 z^-1 + c2 z^-2} at the angle {@code w}. */
	private static double power(double c0, double c1, double c2, double w) {
		double re = c0 + c1 * Math.cos(w) + c2 * Math.cos(2 * w);
		double im = c1 * Math.sin(w) + c2 * Math.sin(2 * w);
		return re * re + im * im;
	}
}
