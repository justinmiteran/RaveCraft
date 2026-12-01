package com.ravecraft.mod.core.cable;

import com.ravecraft.mod.core.Pixels;

/**
 * A clip aimed at, found on one cable.
 *
 * @param owner the {@code a} socket of a segment, or the socket of a loose cable
 * @param index the position of the clip in that cable's own clip order
 * @param loose whether the cable is a loose cable
 */
public record ClipHit(SocketRef owner, int index, boolean loose) {
	/** How far from a clip a click may land and still aim it: 3 pixels, in blocks. */
	public static final double REACH = Pixels.of(3);
}
