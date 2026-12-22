package com.ravecraft.mod.core.cable.device;

/** The side of a stereo pair a socket carries, or none for a mono socket. */
public enum Side {
	/** The left of a pair. */
	LEFT,
	/** The right of a pair. */
	RIGHT,
	/** A mono socket: an amplifier channel or an Aux. */
	NONE;

	/**
	 * The index of this side in a pair, as the walks and the mix number channels.
	 *
	 * @return 1 on the right, 0 on the left and for a mono socket
	 */
	public int index() {
		return this == RIGHT ? 1 : 0;
	}
}
