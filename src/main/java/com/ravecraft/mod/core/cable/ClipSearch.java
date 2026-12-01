package com.ravecraft.mod.core.cable;

import com.ravecraft.mod.core.acoustics.Vec;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

/** Finds the clip a player aims at. */
final class ClipSearch {
	private final DevicePos host;
	private final ClipFace face;
	private final Vec aimed;
	private final double reach;
	private double distance = Double.POSITIVE_INFINITY;
	private ClipHit best;

	private ClipSearch(DevicePos host, ClipFace face, Vec aimed, double reach) {
		this.host = host;
		this.face = face;
		this.aimed = aimed;
		this.reach = reach;
	}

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
	static Optional<ClipHit> nearest(Collection<Segment> segments, Collection<LooseCable> loose, DevicePos host,
			ClipFace face, Vec hit, double reach) {
		ClipSearch search = new ClipSearch(host, face, hit, reach);
		segments.forEach(segment -> search.offer(segment.clips(), segment.a(), false));
		loose.forEach(cable -> search.offer(cable.clips(), cable.socket(), true));
		return Optional.ofNullable(search.best);
	}

	private void offer(List<Clip> clips, SocketRef owner, boolean isLoose) {
		for (int i = 0; i < clips.size(); i++) {
			Clip clip = clips.get(i);
			double d = SocketSpots.distance(clip.spot(), aimed);
			if (clip.host().equals(host) && clip.face() == face && d <= reach && d < distance) {
				distance = d;
				best = new ClipHit(owner, i, isLoose);
			}
		}
	}
}
