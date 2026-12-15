package com.ravecraft.mod.core.sockets;

/** What a socket is plugged into. */
public sealed interface Peer permits Peer.Free, Peer.Linked {
	/** Nothing: the socket is free. */
	record Free() implements Peer {
	}

	/**
	 * A cable to a device.
	 *
	 * @param kind the device at the far end
	 * @param count the speakers in a row from this socket, at least 1
	 * @param color the cable's color, ARGB
	 * @param lengthBlocks the cable's length in blocks of cable
	 * @param direction where the far end is
	 */
	record Linked(PeerKind kind, int count, int color, int lengthBlocks, Compass direction) implements Peer {
	}
}
