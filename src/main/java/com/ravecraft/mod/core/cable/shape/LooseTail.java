package com.ravecraft.mod.core.cable.shape;

import com.ravecraft.mod.core.Pixels;
import com.ravecraft.mod.core.acoustics.Vec;
import java.util.ArrayList;
import java.util.List;

/**
 * The free end of a loose cable, past its last clip: a tail half a block long ending in a plug. In the open it hangs
 * straight down with the plug's tip pointing down; where the ground is nearer, it falls onto the ground and trails on
 * along it, away from the cable, with the plug lying flat.
 *
 * @param points the tail's points after the last clip, the last one where the plug starts
 * @param plug where the plug starts: the centre of its face that the tail enters
 * @param out the unit way the plug points, from its body to its copper tip
 */
public record LooseTail(List<Vec> points, Vec plug, Vec out) {
	/** How long the tail is, in blocks. */
	public static final double LENGTH = 0.5;
	/** How far the plug reaches past the tail: its body and its tip, one pixel each. */
	private static final double PLUG_LENGTH = Pixels.of(2);
	/** Half the height of the plug lying on the ground. */
	private static final double PLUG_HALF = Pixels.of(1.5);
	/** The shortest part of the tail that trails on the ground. */
	private static final double MIN_TRAIL = Pixels.of(4);
	/** Below this, a way across is no way: the cable comes straight down. */
	private static final double FLAT = 1.0E-6;
	private static final Vec DOWN = new Vec(0, -1, 0);

	/**
	 * The tail of a loose cable.
	 *
	 * @param previous the cable's point just before its last clip, giving the way it comes in
	 * @param clip the spot of its last clip
	 * @param ground what the tail rests on
	 * @return the tail
	 */
	public static LooseTail of(Vec previous, Vec clip, CableCurve.Ground ground) {
		double floor = ground.top(clip.x(), clip.y() - LENGTH - PLUG_LENGTH, clip.z());
		if (Double.isNaN(floor)) {
			Vec end = new Vec(clip.x(), clip.y() - LENGTH, clip.z());
			return new LooseTail(List.of(end), end, DOWN);
		}
		return trailing(previous, clip, Math.min(floor, clip.y()));
	}

	/** A tail that falls onto the ground at {@code floor}, then trails on along it, away from the cable. */
	private static LooseTail trailing(Vec previous, Vec clip, double floor) {
		double rest = floor + CableCurve.REST;
		double drop = clip.y() - rest;
		List<Vec> points = new ArrayList<>(2);
		if (drop > Pixels.ONE) {
			points.add(new Vec(clip.x(), rest, clip.z()));
		}
		Vec way = away(previous, clip);
		double trail = Math.max(LENGTH - Math.max(drop, 0), MIN_TRAIL);
		Vec end = new Vec(clip.x() + way.x() * trail, rest, clip.z() + way.z() * trail);
		points.add(end);
		return new LooseTail(List.copyOf(points), new Vec(end.x(), floor + PLUG_HALF, end.z()), way);
	}

	/** The level way the cable goes on past its clip, along the nearest axis, so that the plug lies square. */
	private static Vec away(Vec previous, Vec clip) {
		double dx = clip.x() - previous.x();
		double dz = clip.z() - previous.z();
		if (Math.abs(dx) < FLAT && Math.abs(dz) < FLAT) {
			return new Vec(1, 0, 0);
		}
		return Math.abs(dx) >= Math.abs(dz) ? new Vec(Math.signum(dx), 0, 0) : new Vec(0, 0, Math.signum(dz));
	}
}
