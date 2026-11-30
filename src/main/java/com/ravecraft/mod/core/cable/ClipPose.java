package com.ravecraft.mod.core.cable;

import com.ravecraft.mod.core.acoustics.Vec;

/**
 * How a clip sits on its face: the face's normal, the way the cable runs along the face, and the way across it. The
 * three are unit vectors square to one another. Sizes are in blocks, one pixel being 1/16.
 *
 * @param normal the direction out of the face
 * @param along the way the cable runs, in the face's plane
 * @param across the way square to both, {@code normal × along}
 */
public record ClipPose(Vec normal, Vec along, Vec across) {
	/** One pixel, in blocks. */
	public static final double PIXEL = 1.0 / 16;
	/** Half the side of the plate: 3 px wide. */
	public static final double PLATE_HALF = 1.5 * PIXEL;
	/** How far the plate stands off the face. */
	public static final double PLATE_DEPTH = 0.5 * PIXEL;
	/** Where the ring ends, off the face. */
	public static final double RING_TOP = 1.75 * PIXEL;
	/** Half the ring's opening: the 1 px cable and 0.25 px of clearance on each side. */
	public static final double RING_OPENING_HALF = 0.75 * PIXEL;
	/** The thickness of the ring's walls. */
	public static final double RING_WALL = 0.25 * PIXEL;
	/** Half the ring's length along the cable: 1 px long. */
	public static final double RING_HALF_LENGTH = 0.5 * PIXEL;
	/** Under this length the cable's direction counts as square to the face. */
	private static final double LEAVING = 1e-6;

	/**
	 * The pose of a clip, its ring turned to follow the cable.
	 *
	 * @param clip the clip
	 * @param previous the point before it: a plug's tip or the previous clip's spot
	 * @param next the point after it
	 * @return the pose
	 */
	public static ClipPose of(Clip clip, Vec previous, Vec next) {
		Vec normal = clip.face().normal();
		double dx = next.x() - previous.x();
		double dy = next.y() - previous.y();
		double dz = next.z() - previous.z();
		double dot = dx * normal.x() + dy * normal.y() + dz * normal.z();
		Vec flat = new Vec(dx - dot * normal.x(), dy - dot * normal.y(), dz - dot * normal.z());
		double length = Math.sqrt(flat.x() * flat.x() + flat.y() * flat.y() + flat.z() * flat.z());
		Vec along = length < LEAVING ? fallback(clip.face())
				: new Vec(flat.x() / length, flat.y() / length, flat.z() / length);
		return new ClipPose(normal, along, cross(normal, along));
	}

	/** The face's first in-plane axis: +X on the top and underside, +Y on the walls. */
	private static Vec fallback(ClipFace face) {
		boolean level = face == ClipFace.UP || face == ClipFace.DOWN;
		return level ? new Vec(1, 0, 0) : new Vec(0, 1, 0);
	}

	private static Vec cross(Vec a, Vec b) {
		return new Vec(a.y() * b.z() - a.z() * b.y(), a.z() * b.x() - a.x() * b.z(), a.x() * b.y() - a.y() * b.x());
	}
}
