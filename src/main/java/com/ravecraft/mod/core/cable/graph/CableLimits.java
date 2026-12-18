package com.ravecraft.mod.core.cable.graph;

import com.ravecraft.mod.core.cable.clip.Segment;

/**
 * The server's limits on cables.
 *
 * @param maxLength the longest distance between two linked sockets, in blocks
 * @param maxSpeakers how many speakers one media player may drive
 * @param maxClips how many clips a player may fix on one cable, at most {@link Segment#MAX_CLIPS}
 */
public record CableLimits(double maxLength, int maxSpeakers, int maxClips) {
	/** The limits of a server that changed nothing. */
	public static final CableLimits DEFAULT = new CableLimits(12, 64, 128);
}
