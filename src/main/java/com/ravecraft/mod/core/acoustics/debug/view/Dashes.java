package com.ravecraft.mod.core.acoustics.debug.view;

import com.ravecraft.mod.core.acoustics.Vec;
import java.util.ArrayList;
import java.util.List;

/** A dashed line: dashes of half a period, longer on a long line so that it has at most a given number of them. */
public final class Dashes {
	private static final double HALF = 0.5;

	private Dashes() {
	}

	/**
	 * One dash.
	 *
	 * @param from where it starts
	 * @param to where it ends
	 */
	public record Dash(Vec from, Vec to) {
	}

	/**
	 * The dashes from {@code a} to {@code b}.
	 *
	 * @param a the line's start
	 * @param b the line's end
	 * @param period the distance from one dash to the next on a short line, in blocks
	 * @param maxDashes the most dashes the line may have
	 * @return the dashes, from {@code a}; none when the line has no length
	 */
	public static List<Dash> along(Vec a, Vec b, double period, int maxDashes) {
		double dx = b.x() - a.x();
		double dy = b.y() - a.y();
		double dz = b.z() - a.z();
		double length = Math.sqrt(dx * dx + dy * dy + dz * dz);
		List<Dash> dashes = new ArrayList<>();
		if (length <= 0) {
			return dashes;
		}
		double step = Math.max(period, length / maxDashes);
		double scale = 1 / length;
		double[] d = {dx * scale, dy * scale, dz * scale};
		for (double s = 0; s < length; s += step) {
			dashes.add(new Dash(a.along(d, s), a.along(d, Math.min(s + step * HALF, length))));
		}
		return dashes;
	}
}
