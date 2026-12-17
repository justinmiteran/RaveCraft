package com.ravecraft.mod.core.sockets;

import com.ravecraft.mod.core.amp.ChannelLoad;
import java.util.List;

/**
 * One socket of a block, as the popup shows it.
 *
 * @param socket the socket index
 * @param lit whether the player's signal goes through it
 * @param peer what it is plugged into
 * @param channel the part of the sound it carries, {@link Channel#NONE} when unlit
 * @param warnings what does not work, in display order
 * @param load what an amp output is asked to deliver; {@link ChannelLoad#NONE} for any other socket
 */
public record SocketLine(int socket, boolean lit, Peer peer, Channel channel, List<SocketWarning> warnings,
		ChannelLoad load) {
	/** The most warnings a line can hold: one per kind. */
	public static final int MAX_WARNINGS = SocketWarning.values().length;

	/**
	 * Copies the warnings.
	 *
	 * @param socket the socket index
	 * @param lit whether a signal goes through
	 * @param peer what it is plugged into
	 * @param channel the part of the sound it carries
	 * @param warnings what does not work
	 * @param load what an amp output is asked to deliver
	 */
	public SocketLine {
		warnings = List.copyOf(warnings);
	}
}
