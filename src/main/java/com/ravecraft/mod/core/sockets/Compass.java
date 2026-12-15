package com.ravecraft.mod.core.sockets;

import java.util.Locale;

/** Where a cable goes, seen from above: eight points, north toward negative z, or straight up or down. */
public enum Compass {
	NORTH, NORTH_EAST, EAST, SOUTH_EAST, SOUTH, SOUTH_WEST, WEST, NORTH_WEST, VERTICAL;

	/** The angle of one point, in degrees. */
	private static final double SECTOR = 45.0;
	/** The number of horizontal points. */
	private static final int POINTS = 8;

	/**
	 * The point closest to a horizontal offset.
	 *
	 * @param dx the offset along x, east positive
	 * @param dz the offset along z, south positive
	 * @return the point, or {@link #VERTICAL} when both are zero
	 */
	public static Compass of(int dx, int dz) {
		if (dx == 0 && dz == 0) {
			return VERTICAL;
		}
		double degrees = Math.toDegrees(Math.atan2(dx, -dz));
		int sector = (int) Math.round(degrees / SECTOR);
		return values()[Math.floorMod(sector, POINTS)];
	}

	/**
	 * The name used in translation keys.
	 *
	 * @return the lowercase name
	 */
	public String id() {
		return name().toLowerCase(Locale.ROOT);
	}
}
