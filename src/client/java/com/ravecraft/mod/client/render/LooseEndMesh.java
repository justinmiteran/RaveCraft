package com.ravecraft.mod.client.render;

import com.ravecraft.mod.core.acoustics.Vec;
import com.ravecraft.mod.core.cable.CableCurve;

/**
 * The hanging end of a loose cable: a straight tail falling from the cable's last clip, ending in a plug whose copper
 * tip points down. The tail is shortened where the ground is nearer than its full length, so the plug never sinks
 * into a block.
 */
final class LooseEndMesh {
	/** How far the tail falls from the last clip when nothing is in the way, in blocks. */
	static final double TAIL = 0.5;
	/** How far the plug reaches below the end of the tail: its body and its tip, one pixel each. */
	private static final double PLUG_LENGTH = 2.0 * CableMesh.PIXEL;
	/** The shortest tail, in blocks. */
	private static final double MIN_TAIL = CableMesh.PIXEL;

	private LooseEndMesh() {
	}

	/**
	 * Where the tail ends and the plug starts: straight under the last clip, so that the plug's tip stays above the
	 * ground.
	 *
	 * @param clip the spot of the cable's last clip, in the world
	 * @param ground the ground under it
	 * @return the end of the tail, in the world
	 */
	static Vec tailEnd(Vec clip, CableCurve.Ground ground) {
		double lowest = clip.y() - TAIL;
		double floor = ground.top(clip.x(), lowest - PLUG_LENGTH, clip.z());
		double y = Double.isNaN(floor) ? lowest : Math.max(lowest, floor + PLUG_LENGTH);
		return new Vec(clip.x(), Math.min(y, clip.y() - MIN_TAIL), clip.z());
	}
}
