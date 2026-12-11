package com.ravecraft.mod.core.acoustics;

/**
 * A soft clip for an overloaded speaker: the signal is pushed hard, bent by tanh and scaled so full scale stays full
 * scale. Quiet parts come up and peaks flatten, so even a channel just over its power sounds strained.
 */
public final class SoftClip {
	/** How much harder the signal is pushed per unit of overload: 10 % over pushes 2.2 times. */
	private static final double PUSH_PER_OVERLOAD = 12;

	private SoftClip() {
	}

	/**
	 * Soft-clips the first samples in place. Does nothing when the drive is 1 or less.
	 *
	 * @param samples the samples
	 * @param count how many samples to process
	 * @param drive the load of the channel against its power; 1 or less leaves the samples untouched
	 */
	public static void process(float[] samples, int count, double drive) {
		if (drive <= 1) {
			return;
		}
		double push = 1 + (drive - 1) * PUSH_PER_OVERLOAD;
		double scale = 1 / Math.tanh(push);
		for (int i = 0; i < count; i++) {
			samples[i] = (float) (Math.tanh(samples[i] * push) * scale);
		}
	}
}
