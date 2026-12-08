package com.ravecraft.mod.core.cable;

/** What came of an attempt to lay a cable. */
public enum ConnectResult {
	/** The cable is laid. */
	CONNECTED,
	/** The two sockets are too far apart. */
	TOO_FAR,
	/** One of the sockets already holds a cable. */
	NO_FREE_SOCKET,
	/** Both ends already belong to the same system. */
	ALREADY_LINKED,
	/** Both ends already have their own media player. */
	TWO_PLAYERS,
	/** The media player would drive too many speakers. */
	TOO_MANY,
	/** The cable would hold more clips than the server allows. */
	TOO_MANY_CLIPS;

	/**
	 * The end of the message key that tells a player why the cable was refused: {@code message.ravecraft.cable.<key>}.
	 *
	 * @return the key; that of {@link #NO_FREE_SOCKET} for {@link #CONNECTED}, which is never refused
	 */
	public String refusalKey() {
		return switch (this) {
			case TOO_FAR -> "too_far";
			case ALREADY_LINKED -> "already_linked";
			case TWO_PLAYERS -> "two_players";
			case TOO_MANY -> "too_many";
			case TOO_MANY_CLIPS -> "too_many_clips";
			case CONNECTED, NO_FREE_SOCKET -> "no_free_socket";
		};
	}
}
