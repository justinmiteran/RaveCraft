package com.ravecraft.mod.core.sockets;

/** The part of the player's sound a socket carries. */
public enum Channel {
	/** No sound goes through the socket. */
	NONE,
	/** The left channel. */
	LEFT,
	/** The right channel. */
	RIGHT,
	/** Both channels mixed: a mono player, or a sub. */
	MONO
}
