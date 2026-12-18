package com.ravecraft.mod.core.cable.device;

/** The horizontal direction the front of a device looks at. */
public enum Facing4 {
	/** Towards negative z. */
	NORTH(0, -1),
	/** Towards positive x. */
	EAST(1, 0),
	/** Towards positive z. */
	SOUTH(0, 1),
	/** Towards negative x. */
	WEST(-1, 0);

	private final int frontX;
	private final int frontZ;

	Facing4(int frontX, int frontZ) {
		this.frontX = frontX;
		this.frontZ = frontZ;
	}

	/**
	 * The x step to the right, for someone standing in front of the device and looking at it.
	 *
	 * @return -1, 0 or 1
	 */
	public int rightX() {
		return frontZ;
	}

	/**
	 * The z step to the right, for someone standing in front of the device and looking at it.
	 *
	 * @return -1, 0 or 1
	 */
	public int rightZ() {
		return -frontX;
	}
}
