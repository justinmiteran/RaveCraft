package com.ravecraft.mod.core.acoustics;

/**
 * A soft clip for an overloaded speaker: the signal is pushed by a drive, bent by tanh and brought back,
 * so a louder input no longer raises the peak.
 */
public final class SoftClip {
	private SoftClip() {
	}

	/**
	 * Soft-clips the first samples in place. Does nothing when the drive is 1 or less.
	 *
	 * @param samples the samples
	 * @param count how many samples to process
	 * @param drive the push applied before clipping; 1 or less leaves the samples untouched
	 */
	public static void process(float[] samples, int count, double drive) {
		if (drive <= 1) {
			return;
		}
		for (int i = 0; i < count; i++) {
			samples[i] = (float) (Math.tanh(samples[i] * drive) / drive);
		}
	}
}
