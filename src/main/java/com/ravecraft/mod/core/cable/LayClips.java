package com.ravecraft.mod.core.cable;

import com.ravecraft.mod.core.acoustics.Vec;
import java.util.List;
import java.util.OptionalInt;

/** Finds which clip of a cable still in hand a player aims at, to take it back with those fixed after it. */
public final class LayClips {
	private LayClips() {
	}

	/**
	 * The clip of a lay that a click aims at.
	 *
	 * @param clips the clips of the lay, from its socket
	 * @param host the block aimed at
	 * @param face the face aimed at
	 * @param hit the aimed point
	 * @return the index of the nearest clip of that block and face within {@link ClipHit#REACH}, or nothing
	 */
	public static OptionalInt aimed(List<Clip> clips, DevicePos host, ClipFace face, Vec hit) {
		OptionalInt best = OptionalInt.empty();
		double distance = ClipHit.REACH;
		for (int i = 0; i < clips.size(); i++) {
			Clip clip = clips.get(i);
			double d = SocketSpots.distance(clip.spot(), hit);
			if (clip.host().equals(host) && clip.face() == face && d <= distance) {
				distance = d;
				best = OptionalInt.of(i);
			}
		}
		return best;
	}
}
