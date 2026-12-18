package com.ravecraft.mod.core.cable.shape;

/**
 * How many lines a frame of the network view may still draw: every line counts, the twelve edges of an outlined box
 * as well as each step of a cable. Something that does not fit whole is not drawn and costs nothing.
 */
public final class LineBudget {
	/** The lines of an outlined box: its twelve edges. */
	public static final int CUBOID = 12;
	private int left;

	/**
	 * A budget for one frame.
	 *
	 * @param lines how many lines the frame may draw
	 */
	public LineBudget(int lines) {
		left = lines;
	}

	/**
	 * Takes {@code lines} from the budget when they fit.
	 *
	 * @param lines how many lines the next shape draws
	 * @return true when they fit and were taken, false when the shape must not be drawn
	 */
	public boolean take(int lines) {
		if (lines > left) {
			return false;
		}
		left -= lines;
		return true;
	}

	/**
	 * The lines left.
	 *
	 * @return how many lines the frame may still draw
	 */
	public int left() {
		return left;
	}
}
