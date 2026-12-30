package com.ravecraft.mod.core.cable.clip;

import com.ravecraft.mod.core.geometry.Vec;
import java.util.Optional;

/** Where a cable turns around the edge between the two faces its clips sit on, instead of running through the block. */
public final class ClipCorner {
	private ClipCorner() {
	}

	/**
	 * The point just off the edge two clips are on either side of, on the shortest way along their two faces.
	 *
	 * @param from the clip the cable comes from
	 * @param to the clip it goes to
	 * @return that point, or nothing when the faces are not square to one another or face into the same corner
	 */
	public static Optional<Vec> between(Clip from, Clip to) {
		Vec out = from.face().normal();
		Vec next = to.face().normal();
		Vec a = from.spot();
		Vec b = to.spot();
		double before = along(next, a, b);
		double after = along(out, b, a);
		if (dot(out, next) != 0 || before <= 0 || after <= 0) {
			return Optional.empty();
		}
		double part = before / (before + after);
		return Optional.of(new Vec(axis(out.x(), next.x(), a.x(), b.x(), part),
				axis(out.y(), next.y(), a.y(), b.y(), part), axis(out.z(), next.z(), a.z(), b.z(), part)));
	}

	/** One coordinate of the point: off the first face, off the second one, or part of the way along the edge. */
	private static double axis(double out, double next, double a, double b, double part) {
		if (out != 0) {
			return a;
		}
		return next != 0 ? b : a + (b - a) * part;
	}

	/** How far {@code to} is from {@code from} in the direction {@code way}. */
	private static double along(Vec way, Vec from, Vec to) {
		return dot(way, new Vec(to.x() - from.x(), to.y() - from.y(), to.z() - from.z()));
	}

	private static double dot(Vec a, Vec b) {
		return a.x() * b.x() + a.y() * b.y() + a.z() * b.z();
	}
}
