package com.ravecraft.mod.core.cable.clip;

import com.ravecraft.mod.core.cable.device.SocketRef;
import java.util.List;

/**
 * A cable going to a player's hand, to be laid on from its socket. It owns its piece, so it is worth its clips plus
 * one.
 *
 * @param start the socket it is plugged into
 * @param color the colour of the cable, or {@link Segment#NO_COLOR}
 * @param clips the clips, ordered from the socket
 */
public record Lay(SocketRef start, int color, List<Clip> clips) {
	/** Copies the clips. */
	public Lay {
		clips = List.copyOf(clips);
	}

	/**
	 * What the lay is worth in cable items.
	 *
	 * @return its clips plus one
	 */
	public int units() {
		return clips.size() + 1;
	}
}
