package com.ravecraft.mod.core.mixer;

import java.util.List;
import java.util.OptionalInt;

/** Finds which point of an equalizer's curve a click means. */
public final class BandPick {
	/** How far from a point a click still means it, in pixels. */
	private static final double REACH = 6;

	private BandPick() {
	}

	/**
	 * A band's point on the curve, in pixels.
	 *
	 * @param x from the left
	 * @param y from the top
	 */
	public record Point(int x, int y) {
	}

	/**
	 * The point nearest to a click.
	 *
	 * @param points the bands' points
	 * @param x the click, from the left
	 * @param y the click, from the top
	 * @return the point's place in the list, the first of two at the same distance; empty when all are too far
	 */
	public static OptionalInt nearest(List<Point> points, double x, double y) {
		OptionalInt nearest = OptionalInt.empty();
		double least = Double.POSITIVE_INFINITY;
		for (int i = 0; i < points.size(); i++) {
			double far = Math.hypot(points.get(i).x() - x, points.get(i).y() - y);
			if (far <= REACH && far < least) {
				least = far;
				nearest = OptionalInt.of(i);
			}
		}
		return nearest;
	}
}
