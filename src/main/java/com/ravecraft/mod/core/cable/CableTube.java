package com.ravecraft.mod.core.cable;

import com.ravecraft.mod.core.acoustics.Vec;
import java.util.List;
import org.joml.Vector3f;

/**
 * The shape of a drawn cable: a square tube one pixel wide along its points, as the four corners of its section at
 * each point. Where the tube bends, the section is stretched across the bend as a mitre joint, so that the tube keeps
 * its width; each side of the tube faces the same way all along it. Floats, as the vertices they become.
 */
public final class CableTube {
	/** One pixel, in blocks. */
	public static final float PIXEL = 1F / 16;
	/** The sides of the tube, and the corners of its section. */
	public static final int SIDES = 4;
	private static final float HALF_WIDTH = PIXEL / 2;
	private static final float MIDDLE = 0.5F;
	/** Below this horizontal length a tangent counts as vertical, and the tube's sides follow the x axis. */
	private static final float VERTICAL = 1.0E-4F;
	/** Under this squared length, the way across the cable runs too near its tangent to give the section's side. */
	private static final float LEANING = 0.25F;
	/** Under this squared distance two points of a cable count as one. */
	private static final float SAME_POINT = 1.0E-10F;
	/** How much a section may be stretched at a sharp bend, so that a cable folding back does not spike. */
	private static final float MAX_MITRE = 3;
	/** The corners of the square section, turning around the tangent: (side, up) signs. */
	private static final int[][] CORNERS = {{1, 1}, {-1, 1}, {-1, -1}, {1, -1}};

	private CableTube() {
	}

	/**
	 * A world point relative to an origin.
	 *
	 * @param point the point, in the world
	 * @param origin the origin, in the world
	 * @return the point relative to the origin
	 */
	public static Vector3f local(Vec point, Vec origin) {
		return new Vector3f((float) (point.x() - origin.x()), (float) (point.y() - origin.y()),
				(float) (point.z() - origin.z()));
	}

	/**
	 * The four corners of the tube's section at each point, relative to {@code origin}.
	 *
	 * @param points the cable's points, in the world, at least two
	 * @param origin the world position the corners are relative to
	 * @return the section at each point, its corners in order around it
	 */
	public static Vector3f[][] rings(List<Vec> points, Vec origin) {
		Vector3f[][] rings = new Vector3f[points.size()][];
		Vector3f across = across(points);
		Vector3f side = across;
		for (int i = 0; i < rings.length; i++) {
			Vector3f here = local(points.get(i), origin);
			Vector3f entering = direction(local(points.get(Math.max(0, i - 1)), origin), here);
			Vector3f leaving = direction(here, local(points.get(Math.min(rings.length - 1, i + 1)), origin));
			Vector3f tangent = new Vector3f(entering).add(leaving);
			if (tangent.lengthSquared() < VERTICAL) {
				tangent.set(leaving.lengthSquared() > 0 ? leaving : entering);
			}
			tangent.normalize();
			side = side(tangent, across, side);
			rings[i] = mitred(ring(here, tangent, side), here, new Vector3f[] {entering, leaving}, tangent);
		}
		return rings;
	}

	/**
	 * How far along the tube each section is.
	 *
	 * @param rings the sections, from {@link #rings}
	 * @return the distance from the first section to each, in pixels
	 */
	public static float[] along(Vector3f[][] rings) {
		float[] along = new float[rings.length];
		for (int i = 1; i < rings.length; i++) {
			along[i] = along[i - 1] + centre(rings[i]).distance(centre(rings[i - 1])) / PIXEL;
		}
		return along;
	}

	/**
	 * A section between two others.
	 *
	 * @param start the first section
	 * @param end the second section
	 * @param part how far from {@code start} to {@code end}, from 0 to 1
	 * @return the corners, each interpolated between its two
	 */
	public static Vector3f[] between(Vector3f[] start, Vector3f[] end, float part) {
		Vector3f[] ring = new Vector3f[SIDES];
		for (int k = 0; k < SIDES; k++) {
			ring[k] = new Vector3f(start[k]).lerp(end[k], part);
		}
		return ring;
	}

	/**
	 * The centre of a section.
	 *
	 * @param ring the section's corners, in order around it
	 * @return the middle of its first and third corners
	 */
	public static Vector3f centre(Vector3f[] ring) {
		return new Vector3f(ring[0]).add(ring[2]).mul(MIDDLE);
	}

	/** The unit direction from {@code from} to {@code to}, or nothing when they are the same point. */
	private static Vector3f direction(Vector3f from, Vector3f to) {
		Vector3f way = new Vector3f(to).sub(from);
		return way.lengthSquared() < SAME_POINT ? new Vector3f() : way.normalize();
	}

	/**
	 * {@code ring}, stretched across the bend where the tube turns, as a mitre joint: the tube keeps its full width on
	 * both sides of the bend instead of narrowing and slanting at its corner.
	 *
	 * @param ways the unit directions into and out of the bend
	 */
	private static Vector3f[] mitred(Vector3f[] ring, Vector3f centre, Vector3f[] ways, Vector3f tangent) {
		Vector3f bend = square(new Vector3f(ways[1]).sub(ways[0]), tangent);
		float cosine = ways[0].dot(tangent);
		if (bend.lengthSquared() < SAME_POINT || cosine <= 0) {
			return ring;
		}
		bend.normalize();
		float stretch = Math.min(MAX_MITRE, 1 / cosine) - 1;
		for (Vector3f corner : ring) {
			float out = new Vector3f(corner).sub(centre).dot(bend);
			corner.fma(stretch * out, bend);
		}
		return ring;
	}

	/**
	 * The level way across the cable, square to the upright plane it hangs in: the sides of its section follow it, so
	 * that each side of the tube faces the same way all along it.
	 */
	private static Vector3f across(List<Vec> points) {
		Vec a = points.getFirst();
		Vec b = points.getLast();
		Vector3f across = new Vector3f((float) (a.z() - b.z()), 0, (float) (b.x() - a.x()));
		return across.lengthSquared() < VERTICAL ? new Vector3f(1, 0, 0) : across.normalize();
	}

	/**
	 * The side of the section square to {@code tangent}: the way {@code across} the cable, or where the tangent runs
	 * nearly that way, as at a plug, the previous section's side turned as little as possible.
	 */
	private static Vector3f side(Vector3f tangent, Vector3f across, Vector3f previous) {
		Vector3f side = square(across, tangent);
		if (side.lengthSquared() < LEANING) {
			side = square(previous, tangent);
		}
		if (side.lengthSquared() < VERTICAL) {
			side = new Vector3f(tangent).cross(0, 1, 0);
		}
		if (side.lengthSquared() < VERTICAL) {
			side.set(1, 0, 0);
		}
		return side.normalize();
	}

	/** {@code vector} without its part along the unit {@code tangent}. */
	private static Vector3f square(Vector3f vector, Vector3f tangent) {
		return new Vector3f(vector).fma(-vector.dot(tangent), tangent);
	}

	/** The section's corners around {@code centre}, square to {@code tangent}, with {@code unitSide} as its side. */
	private static Vector3f[] ring(Vector3f centre, Vector3f tangent, Vector3f unitSide) {
		Vector3f side = new Vector3f(unitSide).mul(HALF_WIDTH);
		Vector3f up = new Vector3f(side).cross(tangent).normalize(HALF_WIDTH);
		Vector3f[] corners = new Vector3f[SIDES];
		for (int k = 0; k < SIDES; k++) {
			corners[k] = new Vector3f(centre).fma(CORNERS[k][0], side).fma(CORNERS[k][1], up);
		}
		return corners;
	}
}
