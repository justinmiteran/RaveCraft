package com.ravecraft.mod.core.cable;

/**
 * A cable between two sockets.
 *
 * @param a one end
 * @param b the other end
 * @param color its colour as 0xRRGGBB, or {@link #NO_COLOR}
 */
public record Segment(SocketRef a, SocketRef b, int color) {
	/** The colour of a cable that was never dyed. */
	public static final int NO_COLOR = -1;

	/**
	 * The end facing {@code end}.
	 *
	 * @param end one of the two ends
	 * @return the other one
	 */
	public SocketRef other(SocketRef end) {
		return a.equals(end) ? b : a;
	}
}
