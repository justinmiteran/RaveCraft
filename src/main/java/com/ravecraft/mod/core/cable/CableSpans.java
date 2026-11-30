package com.ravecraft.mod.core.cable;

import com.ravecraft.mod.core.acoustics.Vec;
import java.util.ArrayList;
import java.util.List;

/** The straight spans of a cable held by clips. */
public final class CableSpans {
	private CableSpans() {
	}

	/**
	 * The points a cable passes through.
	 *
	 * @param from the first socket
	 * @param clips the clips, ordered from the first socket
	 * @param to the second socket
	 * @return the socket, each clip, then the other socket
	 */
	public static List<Vec> points(Vec from, List<Clip> clips, Vec to) {
		List<Vec> points = new ArrayList<>(clips.size() + 2);
		points.add(from);
		clips.forEach(clip -> points.add(clip.spot()));
		points.add(to);
		return points;
	}

	/**
	 * The longest straight span between two following points.
	 *
	 * @param points the points of a cable
	 * @return its length in blocks, 0 with fewer than two points
	 */
	public static double longest(List<Vec> points) {
		double longest = 0;
		for (int i = 1; i < points.size(); i++) {
			longest = Math.max(longest, SocketSpots.distance(points.get(i - 1), points.get(i)));
		}
		return longest;
	}

	/**
	 * Whether every span is short enough.
	 *
	 * @param points the points of a cable
	 * @param max the longest span allowed, in blocks
	 * @return true when no span is longer than {@code max}
	 */
	public static boolean fits(List<Vec> points, double max) {
		return longest(points) <= max;
	}
}
