package com.ravecraft.mod.core.sockets;

import com.ravecraft.mod.core.amp.AmpSettings;
import java.util.List;

/**
 * Every socket of an amplifier or a media player.
 *
 * @param settings the block's setting, one per pair of channels for an amplifier with several pairs
 * @param lines one line per socket, in socket order
 */
public record SocketReport(List<Setting> settings, List<SocketLine> lines) {
	/** The most sockets a block has at once: a festival amplifier's four inputs and four outputs. */
	public static final int MAX_LINES = 2 * AmpSettings.MAX_CHANNELS;
	/** The most settings a block has: one per pair of an amplifier. */
	public static final int MAX_SETTINGS = AmpSettings.MAX_PAIRS;

	/**
	 * Copies the lists.
	 *
	 * @param settings at least one setting
	 * @param lines the lines
	 */
	public SocketReport {
		if (settings.isEmpty()) {
			throw new IllegalArgumentException("a report needs a setting");
		}
		settings = List.copyOf(settings);
		lines = List.copyOf(lines);
	}

	/**
	 * A report with a single setting for the whole block.
	 *
	 * @param setting the block's setting
	 * @param lines the lines
	 */
	public SocketReport(Setting setting, List<SocketLine> lines) {
		this(List.of(setting), lines);
	}

	/**
	 * The setting of the whole block, or of its first pair.
	 *
	 * @return the first setting
	 */
	public Setting setting() {
		return settings.getFirst();
	}

	/**
	 * The setting a socket follows. With one setting per pair, the sockets are an amplifier's: one input per channel,
	 * then one output per channel.
	 *
	 * @param socket the socket
	 * @return the setting of its pair, or the block's
	 */
	public Setting setting(int socket) {
		if (settings.size() == 1) {
			return setting();
		}
		int channel = socket % (2 * settings.size());
		return settings.get(channel / 2);
	}
}
