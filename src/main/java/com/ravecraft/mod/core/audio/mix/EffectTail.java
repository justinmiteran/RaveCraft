package com.ravecraft.mod.core.audio.mix;

import com.ravecraft.mod.core.mixer.ReverbType;

/**
 * How an effect answers a single hit, for the screen to draw: the echoes of {@link DelayLine}, the tail of
 * {@link MixerReverb}. Heights run from 0 to 1, the hit's own.
 */
public final class EffectTail {
	/** The time the screen shows of a delay, in seconds. */
	public static final double DELAY_SECONDS = 2;
	/** The time the screen shows of a reverb, in seconds. */
	public static final double REVERB_SECONDS = 1;
	private static final double MS = 1_000;
	private static final double PERCENT = 100;

	private EffectTail() {
	}

	/**
	 * How many echoes of a delay fit in the time shown.
	 *
	 * @param timeMs the time between two echoes, in milliseconds
	 * @return the echoes
	 */
	public static int echoes(int timeMs) {
		return (int) (DELAY_SECONDS * MS / timeMs);
	}

	/**
	 * How loud an echo is: the first one comes back whole, each next one keeps a share of the last.
	 *
	 * @param repeats that share, in percent
	 * @param n the echo, from 1
	 * @return its height
	 */
	public static double echo(int repeats, int n) {
		return Math.pow(repeats / PERCENT, n - 1);
	}

	/**
	 * How loud a reverb's tail still is. It leaves out how the trebles fade first.
	 *
	 * @param type the reverb
	 * @param seconds the time since the hit
	 * @return its height, 0 before the tail starts
	 */
	public static double reverb(ReverbType type, double seconds) {
		MixerReverb.Shape shape = MixerReverb.Shape.of(type);
		double ringing = seconds - shape.preDelayMs() / MS;
		return ringing < 0 ? 0 : Math.pow(shape.feedback(), ringing / MixerReverb.loopSeconds());
	}
}
