package com.ravecraft.mod.core.cable.graph;

import java.util.Locale;

/** What came of an attempt to lay a cable. */
public enum ConnectResult {
	/** The cable is laid. */
	CONNECTED,
	/** The two sockets are too far apart. */
	TOO_FAR,
	/** One of the sockets already holds a cable. */
	NO_FREE_SOCKET,
	/** Both ends are on the same device. */
	SAME_DEVICE,
	/** Both ends already have their own media player. */
	TWO_PLAYERS,
	/** The media player would drive too many speakers. */
	TOO_MANY,
	/** The cable would hold more clips than the server allows. */
	TOO_MANY_CLIPS,
	/** Both ends are outputs: no signal would ever enter the cable. */
	TWO_OUTPUTS,
	/** Both ends are inputs: no signal would ever leave the cable. */
	TWO_INPUTS;

	/**
	 * The end of the message key that tells a player why the cable was refused: {@code message.ravecraft.cable.<key>}.
	 *
	 * @return the key; that of {@link #NO_FREE_SOCKET} for {@link #CONNECTED}, which is never refused
	 */
	public String refusalKey() {
		return this == CONNECTED ? NO_FREE_SOCKET.refusalKey() : name().toLowerCase(Locale.ROOT);
	}
}
