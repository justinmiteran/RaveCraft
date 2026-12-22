package com.ravecraft.mod.core.cable.network;

import java.util.Optional;
import org.jspecify.annotations.Nullable;

/**
 * What the network tester lights when the player aims at a speaker: the way from the media player to it, along its
 * output; and the short tag naming a speaker's output and step.
 */
public final class NetworkFocus {
	/** What goes between the socket's name and the step when a tag is written. */
	public static final String TAG_SEPARATOR = "·";

	private NetworkFocus() {
	}

	/**
	 * Whether a device or cable stays lit.
	 *
	 * @param focus the place aimed at, or null when nothing is aimed at (or the media player is)
	 * @param place the place of the device or cable
	 * @return true when nothing is aimed at, or when {@code place} is on the way to the focus
	 */
	public static boolean lit(@Nullable ChainPlace focus, ChainPlace place) {
		return focus == null || place.leadsTo(focus);
	}

	/**
	 * The tag of a speaker: the socket it hangs on and its step along that socket's chain.
	 *
	 * @param output the media player's socket, 0 for the first, 1 for the second
	 * @param step the speaker's position along the chain, 1 for the first
	 */
	public record Tag(int output, int step) {
	}

	/**
	 * The tag of a speaker, such as socket 0, step 2 for the second speaker of the first socket.
	 *
	 * @param place its place
	 * @return the tag, empty for a place behind no media player
	 */
	public static Optional<Tag> tag(ChainPlace place) {
		return place.output() == ChainPlace.NO_OUTPUT ? Optional.empty()
				: Optional.of(new Tag(place.output() - 1, place.step()));
	}
}
