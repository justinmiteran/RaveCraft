package com.ravecraft.mod.core.audio.mix;

/** The peak of a block. */
final class Peaks {
	private Peaks() {
	}

	/**
	 * The loudest amplitude of a block.
	 *
	 * @param samples the block
	 * @return its peak
	 */
	static float of(float[] samples) {
		float peak = 0;
		for (float sample : samples) {
			peak = Math.max(peak, Math.abs(sample));
		}
		return peak;
	}
}
