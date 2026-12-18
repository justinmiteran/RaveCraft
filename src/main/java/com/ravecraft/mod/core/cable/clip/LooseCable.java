package com.ravecraft.mod.core.cable.clip;

import com.ravecraft.mod.core.cable.device.SocketRef;
import java.util.List;

/**
 * A cable plugged at one socket only, hanging from its last clip. Its clips are ordered from the socket.
 *
 * @param socket the socket it is plugged into
 * @param color the colour of the cable, or {@link Segment#NO_COLOR}
 * @param clips the clips, from 1 to {@link Segment#MAX_CLIPS}, the last one being the free end
 */
public record LooseCable(SocketRef socket, int color, List<Clip> clips) {
	/** Checks the clip count, then copies the list. */
	public LooseCable {
		if (clips.isEmpty() || clips.size() > Segment.MAX_CLIPS) {
			throw new IllegalArgumentException("A loose cable holds 1 to " + Segment.MAX_CLIPS + " clips: " + clips.size());
		}
		clips = List.copyOf(clips);
	}

	/**
	 * The free end of the cable.
	 *
	 * @return its last clip
	 */
	public Clip end() {
		return clips.get(clips.size() - 1);
	}

	/**
	 * What the cable is worth in cable items.
	 *
	 * @return its clips plus one
	 */
	public int units() {
		return clips.size() + 1;
	}
}
