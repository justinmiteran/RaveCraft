package com.ravecraft.mod.core.acoustics.occlusion;

/**
 * The medium around the listener's head, smoothed: diving in or out of water changes everything heard at once,
 * without a click. Not thread-safe.
 */
public final class HeadRamp {
	private final LossSmoother loss;
	private final LossSmoother high;
	private final LossSmoother blurRamp;
	private double lossDb;
	private double highLossDb;
	private double blur;

	/**
	 * Creates a ramp.
	 *
	 * @param rampMs how long a change takes to reach
	 */
	public HeadRamp(double rampMs) {
		this.loss = new LossSmoother(rampMs);
		this.high = new LossSmoother(rampMs);
		this.blurRamp = new LossSmoother(rampMs);
	}

	/**
	 * Moves {@code dtMs} more milliseconds toward {@code target}.
	 *
	 * @param target what the head perceives now
	 * @param dtMs the time elapsed, in milliseconds
	 */
	public void step(ListenerPerception target, double dtMs) {
		lossDb = loss.step(target.lossDb(), dtMs);
		highLossDb = high.step(target.highLossDb(), dtMs);
		blur = blurRamp.step(target.blur(), dtMs);
	}

	/**
	 * The smoothed loss.
	 *
	 * @return the loss, in decibels
	 */
	public double lossDb() {
		return lossDb;
	}

	/**
	 * The smoothed treble loss.
	 *
	 * @return the treble loss, in decibels
	 */
	public double highLossDb() {
		return highLossDb;
	}

	/**
	 * The smoothed blur.
	 *
	 * @return the blur, from 0 to 1
	 */
	public double blur() {
		return blur;
	}
}
