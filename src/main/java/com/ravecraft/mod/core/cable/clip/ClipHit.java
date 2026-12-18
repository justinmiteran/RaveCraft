package com.ravecraft.mod.core.cable.clip;

import com.ravecraft.mod.core.Pixels;
import com.ravecraft.mod.core.acoustics.Vec;
import com.ravecraft.mod.core.cable.device.DevicePos;
import com.ravecraft.mod.core.cable.device.SocketRef;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * A clip aimed at, found on one cable, and the search for it.
 *
 * @param owner the {@code a} socket of a segment, or the socket of a loose cable
 * @param index the position of the clip in that cable's own clip order
 * @param loose whether the cable is a loose cable
 */
public record ClipHit(SocketRef owner, int index, boolean loose) {
	/** How far from a clip a click may land and still aim it: 3 pixels, in blocks. */
	public static final double REACH = Pixels.of(3);

	/**
	 * The clip nearest to a point on one face of one block.
	 *
	 * @param segments the cables between two sockets
	 * @param loose the loose cables
	 * @param host the block aimed at
	 * @param face the face aimed at
	 * @param hit the aimed point, in the world
	 * @param reach the farthest a clip may be from the point
	 * @return the nearest clip within reach, or nothing
	 */
	public static Optional<ClipHit> nearest(Collection<Segment> segments, Collection<LooseCable> loose, DevicePos host,
			ClipFace face, Vec hit, double reach) {
		Search search = new Search(host, face, hit, reach);
		segments.forEach(segment -> search.offer(segment.clips(), segment.a(), false));
		loose.forEach(cable -> search.offer(cable.clips(), cable.socket(), true));
		return Optional.ofNullable(search.best);
	}

	/** A search for the nearest clip to an aimed point, among all the clips of a graph. */
	private static final class Search {
		private final DevicePos host;
		private final ClipFace face;
		private final Vec aimed;
		private final double reach;
		private double distance = Double.POSITIVE_INFINITY;
		private ClipHit best;

		private Search(DevicePos host, ClipFace face, Vec aimed, double reach) {
			this.host = host;
			this.face = face;
			this.aimed = aimed;
			this.reach = reach;
		}

		private void offer(List<Clip> clips, SocketRef owner, boolean isLoose) {
			for (int i = 0; i < clips.size(); i++) {
				Clip clip = clips.get(i);
				double d = clip.spot().distance(aimed);
				if (clip.sitsOn(host, face) && d <= reach && d < distance) {
					distance = d;
					best = new ClipHit(owner, i, isLoose);
				}
			}
		}
	}
}
