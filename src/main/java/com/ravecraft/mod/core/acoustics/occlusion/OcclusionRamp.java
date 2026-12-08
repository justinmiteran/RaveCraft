package com.ravecraft.mod.core.acoustics.occlusion;

/**
 * An output's occlusion, smoothed toward what the scheduler last published: its loss and its treble loss. Nothing
 * until it is known, and the first value known is taken at once (a new output does not fade from unmuffled). Not
 * thread-safe.
 */
public final class OcclusionRamp {
	private final LossSmoother loss;
	private final LossSmoother high;
	private double lossDb;
	private double highLossDb;

	/**
	 * Creates a ramp.
	 *
	 * @param rampMs how long a change takes to reach
	 */
	public OcclusionRamp(double rampMs) {
		this.loss = new LossSmoother(rampMs);
		this.high = new LossSmoother(rampMs);
	}

	/**
	 * Moves {@code dtMs} more milliseconds toward the published occlusion.
	 *
	 * @param known whether an occlusion has been published
	 * @param lossDb the published loss, in decibels
	 * @param highLossDb the published treble loss, in decibels
	 * @param dtMs the time elapsed, in milliseconds
	 * @return whether the occlusion is known
	 */
	public boolean step(boolean known, double lossDb, double highLossDb, double dtMs) {
		if (!known) {
			loss.reset();
			high.reset();
			this.lossDb = 0;
			this.highLossDb = 0;
			return false;
		}
		this.lossDb = loss.step(lossDb, dtMs);
		this.highLossDb = high.step(highLossDb, dtMs);
		return true;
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
}
