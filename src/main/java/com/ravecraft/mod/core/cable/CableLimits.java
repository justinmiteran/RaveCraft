package com.ravecraft.mod.core.cable;

/**
 * The server's limits on cables.
 *
 * @param maxLength the longest distance between two linked sockets, in blocks
 * @param maxSpeakers how many speakers one media player may drive
 */
public record CableLimits(double maxLength, int maxSpeakers) {
	/** The limits of a server that changed nothing. */
	public static final CableLimits DEFAULT = new CableLimits(12, 64);
}
