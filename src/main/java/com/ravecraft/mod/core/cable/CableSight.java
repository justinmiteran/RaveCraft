package com.ravecraft.mod.core.cable;

import com.ravecraft.mod.core.acoustics.Vec;
import java.util.List;

/** Whether a cable is close enough to an eye to be drawn: any of its points counts, not only its ends. */
public final class CableSight {
	private CableSight() {
	}

	/**
	 * Whether {@code point} is closer than {@code distance} to the eye.
	 *
	 * @param point the point
	 * @param x the eye's x
	 * @param y the eye's y
	 * @param z the eye's z
	 * @param distance how far the eye sees
	 * @return true when the point is closer than that
	 */
	public static boolean near(Vec point, double x, double y, double z, double distance) {
		double dx = point.x() - x;
		double dy = point.y() - y;
		double dz = point.z() - z;
		return dx * dx + dy * dy + dz * dz < distance * distance;
	}

	/**
	 * Whether any of {@code points} is closer than {@code distance} to the eye. Allocates nothing.
	 *
	 * @param points the points of a cable
	 * @param x the eye's x
	 * @param y the eye's y
	 * @param z the eye's z
	 * @param distance how far the eye sees
	 * @return true when one of them is
	 */
	public static boolean anyNear(List<Vec> points, double x, double y, double z, double distance) {
		for (int i = 0; i < points.size(); i++) {
			if (near(points.get(i), x, y, z, distance)) {
				return true;
			}
		}
		return false;
	}
}
