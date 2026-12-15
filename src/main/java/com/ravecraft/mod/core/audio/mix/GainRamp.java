package com.ravecraft.mod.core.audio.mix;

/**
 * A gain that moves linearly from one block's value to the next across the block, so that a change never clicks. A
 * new ramp starts silent: whatever it carries fades in over its first block. Not thread-safe: one per signal.
 */
public final class GainRamp {
	private double value;

	/**
	 * A ramp that starts at full gain, for a signal that already fades in by itself.
	 *
	 * @return the ramp
	 */
	public static GainRamp full() {
		GainRamp ramp = new GainRamp();
		ramp.value = 1;
		return ramp;
	}

	/**
	 * Multiplies a block in place by the gain, ramping from the last value to {@code target}.
	 *
	 * @param samples the samples
	 * @param count how many
	 * @param target the gain at the end of the block
	 */
	public void apply(float[] samples, int count, double target) {
		double step = step(count, target);
		for (int i = 0; i < count; i++) {
			samples[i] = (float) (samples[i] * (value + step * i));
		}
		value = target;
	}

	/**
	 * Adds {@code from}, times the gain ramping to {@code target}, into {@code into}.
	 *
	 * @param from the signal to add
	 * @param into where it is added
	 * @param count how many samples
	 * @param target the gain at the end of the block
	 */
	public void addTo(float[] from, float[] into, int count, double target) {
		double step = step(count, target);
		for (int i = 0; i < count; i++) {
			into[i] = (float) (into[i] + from[i] * (value + step * i));
		}
		value = target;
	}

	/**
	 * The gain the last block ended at.
	 *
	 * @return the gain
	 */
	public double value() {
		return value;
	}

	private double step(int count, double target) {
		return count > 1 ? (target - value) / (count - 1) : 0;
	}
}
