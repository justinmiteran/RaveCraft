package com.ravecraft.mod.core.cable;

import org.jspecify.annotations.Nullable;

/**
 * What the network tester lights when the player aims at a speaker: the way from the media player to it, along its
 * output; and the short tag naming a speaker's output and step.
 */
public final class NetworkFocus {
	/** What goes between the output and the step in a tag. */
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
	 * The short tag of a speaker, such as "1·2" for the second speaker of output 1.
	 *
	 * @param place its place
	 * @return the tag, empty for a place behind no media player
	 */
	public static String tag(ChainPlace place) {
		return place.output() == ChainPlace.NO_OUTPUT ? "" : place.output() + TAG_SEPARATOR + place.step();
	}
}
