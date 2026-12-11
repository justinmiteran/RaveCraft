package com.ravecraft.mod.core.speaker;

import java.util.Set;

/** Which channel of a stream one speaker output plays. */
public enum OutputChannel {
	/** The first channel. */
	LEFT(0),
	/** The second channel. */
	RIGHT(1),
	/** The mean of all channels. */
	BOTH(-1);

	/** Active subs sum the stereo pair themselves; a passive sub plays what its amp channel sends it. */
	private static final Set<SpeakerKind> ACTIVE_SUBS = Set.of(SpeakerKind.HOME_SUB);
	private static final Set<SpeakerKind> STANDALONE = Set.of(SpeakerKind.PORTABLE, SpeakerKind.PARTY);
	private static final int LAST_SOCKET = 1;

	private final int index;

	OutputChannel(int index) {
		this.index = index;
	}

	/**
	 * The channel index in an interleaved frame.
	 *
	 * @return 0 for left, 1 for right, -1 for the mean of all channels
	 */
	public int index() {
		return index;
	}

	/**
	 * Picks the channel a speaker output plays. Mono streams, active subs and standalone speakers play
	 * everything; other speakers of a stereo stream, passive subs included, play the channel of their socket.
	 *
	 * @param layout the stream layout
	 * @param socket the output socket, 0 or 1
	 * @param kind the speaker kind
	 * @return the channel
	 * @throws IllegalArgumentException if the socket is not 0 or 1
	 */
	public static OutputChannel of(ChannelLayout layout, int socket, SpeakerKind kind) {
		if (socket < 0 || socket > LAST_SOCKET) {
			throw new IllegalArgumentException("socket " + socket);
		}
		if (layout == ChannelLayout.MONO || ACTIVE_SUBS.contains(kind) || STANDALONE.contains(kind)) {
			return BOTH;
		}
		return socket == 0 ? LEFT : RIGHT;
	}
}
