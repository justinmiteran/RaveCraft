package com.ravecraft.mod.core.acoustics;

/** A point in the world, in blocks. */
public record Vec(double x, double y, double z) {
	/** This point moved by {@code length} along the unit direction {@code d}. */
	public Vec along(double[] d, double length) {
		return new Vec(x + d[0] * length, y + d[1] * length, z + d[2] * length);
	}

	/**
	 * The straight distance to another point.
	 *
	 * @param other the other point
	 * @return the distance, in blocks
	 */
	public double distance(Vec other) {
		return Math.sqrt(squaredDistance(other));
	}

	/**
	 * Whether another point is closer than {@code distance}, without a square root.
	 *
	 * @param other the other point
	 * @param distance the distance, in blocks
	 * @return true when the other point is strictly closer
	 */
	public boolean closerThan(Vec other, double distance) {
		return squaredDistance(other) < distance * distance;
	}

	private double squaredDistance(Vec other) {
		double dx = x - other.x;
		double dy = y - other.y;
		double dz = z - other.z;
		return dx * dx + dy * dy + dz * dz;
	}
}
