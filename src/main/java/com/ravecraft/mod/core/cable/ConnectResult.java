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
	TOO_MANY_CLIPS
}
