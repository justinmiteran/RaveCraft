package com.ravecraft.mod.core.cable.clip;

import com.ravecraft.mod.core.geometry.Vec;

/** The face of a block a clip is fixed to. */
public enum ClipFace {
	/** The underside of the block. */
	DOWN(0, -1, 0),
	/** The top of the block. */
	UP(0, 1, 0),
	/** The north face. */
	NORTH(0, 0, -1),
	/** The south face. */
	SOUTH(0, 0, 1),
	/** The west face. */
	WEST(-1, 0, 0),
	/** The east face. */
	EAST(1, 0, 0);

	private final Vec normal;

	ClipFace(int x, int y, int z) {
		this.normal = new Vec(x, y, z);
	}

	/**
	 * The direction pointing out of the block through this face.
	 *
	 * @return a unit vector
	 */
	public Vec normal() {
		return normal;
	}

	/**
	 * Whether this face is at a right angle to another one.
	 *
	 * @param other the other face
	 * @return false for the same face and for the opposite one
	 */
	public boolean squareTo(ClipFace other) {
		Vec n = other.normal;
		return normal.x() * n.x() + normal.y() * n.y() + normal.z() * n.z() == 0;
	}
}
