package com.ravecraft.mod.core.sockets;

import java.util.List;

/**
 * Every socket of an amplifier or a media player.
 *
 * @param setting the block's setting
 * @param lines one line per socket, in socket order
 */
public record SocketReport(Setting setting, List<SocketLine> lines) {
	/** The most sockets a block has. */
	public static final int MAX_LINES = 4;

	/**
	 * Copies the lines.
	 *
	 * @param setting the block's setting
	 * @param lines the lines
	 */
	public SocketReport {
		lines = List.copyOf(lines);
	}
}
