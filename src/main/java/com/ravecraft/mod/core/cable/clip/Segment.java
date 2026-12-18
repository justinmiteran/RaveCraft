package com.ravecraft.mod.core.cable.clip;

import com.ravecraft.mod.core.cable.device.SocketRef;
import com.ravecraft.mod.core.cable.graph.CableLimits;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * A cable between two sockets.
 *
 * @param a one end
 * @param b the other end
 * @param color its colour as 0xRRGGBB, or {@link #NO_COLOR}
 * @param clips the clips holding it, ordered from {@code a} to {@code b}
 */
public record Segment(SocketRef a, SocketRef b, int color, List<Clip> clips) {
	/** The colour of a cable that was never dyed. */
	public static final int NO_COLOR = -1;
	/**
	 * The most clips any cable may have, whatever the server allows: it bounds the network and save codecs.
	 * Servers choose their own limit below it, see {@link CableLimits#maxClips()}.
	 */
	public static final int MAX_CLIPS = 512;

	/**
	 * Checks and copies the clips.
	 *
	 * @throws IllegalArgumentException when there are more than {@link #MAX_CLIPS}
	 */
	public Segment {
		if (clips.size() > MAX_CLIPS) {
			throw new IllegalArgumentException("A cable holds " + MAX_CLIPS + " clips at most: " + clips.size());
		}
		clips = List.copyOf(clips);
	}

	/**
	 * A cable without clips.
	 *
	 * @param a one end
	 * @param b the other end
	 * @param color its colour as 0xRRGGBB, or {@link #NO_COLOR}
	 */
	public Segment(SocketRef a, SocketRef b, int color) {
		this(a, b, color, List.of());
	}

	/**
	 * What the cable is worth in cable items.
	 *
	 * @return its clips plus one
	 */
	public int units() {
		return clips.size() + 1;
	}

	/**
	 * The end facing {@code end}.
	 *
	 * @param end one of the two ends
	 * @return the other one
	 */
	public SocketRef other(SocketRef end) {
		return a.equals(end) ? b : a;
	}

	/**
	 * The clips as seen from one end.
	 *
	 * @param end one of the two ends
	 * @return the clips, the nearest to {@code end} first
	 */
	public List<Clip> clipsFrom(SocketRef end) {
		if (a.equals(end)) {
			return clips;
		}
		List<Clip> reversed = new ArrayList<>(clips);
		Collections.reverse(reversed);
		return reversed;
	}
}
