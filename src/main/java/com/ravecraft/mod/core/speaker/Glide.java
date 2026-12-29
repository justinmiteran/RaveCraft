package com.ravecraft.mod.core.speaker;

/**
 * How far blocks that just moved up or down by one are still drawn from their new cells. They catch up at a steady
 * pace, so that steps in a row look like one movement.
 *
 * @param start how far above their new cells they are drawn at first, in blocks; negative when they go up
 */
public record Glide(double start) {
	/** How long a step takes to be drawn, in ticks. */
	public static final int TICKS = 10;
	/** How long a held click waits between two steps, in ticks: less than two clicks of the game, four ticks apart. */
	public static final int PACE_TICKS = 7;
	/** Where the top of a chain disappears in its motor, in blocks above the bottom of the motor's cell. */
	private static final double MOTOR_TOP = 0.75;

	/**
	 * The step after this one, starting where the blocks are drawn at that moment.
	 *
	 * @param down whether the blocks go down
	 * @param age the age of this step, in ticks
	 * @return the next step
	 */
	public Glide next(boolean down, double age) {
		return new Glide(step(down).start() + shift(age));
	}

	/**
	 * A step of blocks that were at rest.
	 *
	 * @param down whether the blocks go down
	 * @return the step
	 */
	public static Glide step(boolean down) {
		return new Glide(down ? 1 : -1);
	}

	/**
	 * How far above its new cell a block is drawn.
	 *
	 * @param age the age of the step, in ticks
	 * @return the distance in blocks, negative below, 0 once the step is over
	 */
	public double shift(double age) {
		return start * (1 - Math.clamp(age / TICKS, 0.0, 1.0));
	}

	/**
	 * How tall the highest block of chain is drawn, so that it fills the gap under its motor but never comes out above.
	 *
	 * @param bottom where its bottom is drawn, in blocks above the cell under the motor
	 * @return its height in blocks, 0 when all of it is in the motor
	 */
	public static double chainHeight(double bottom) {
		return Math.max(0, Math.clamp(bottom + 1, 1.0, 1 + MOTOR_TOP) - bottom);
	}
}
