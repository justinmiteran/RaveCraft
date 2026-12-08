package com.ravecraft.mod.client.debug;

import com.ravecraft.mod.core.acoustics.Vec;
import com.ravecraft.mod.core.acoustics.debug.view.Dashes;
import java.util.Locale;
import net.minecraft.gizmos.GizmoProperties;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.TextGizmo;
import net.minecraft.world.phys.Vec3;

/** The lines, dashes and labels the sound view is drawn with, as vanilla gizmos. */
final class GizmoLines {
	/** Dashes: 0.4 block drawn every 0.8 block, longer on long lines (see {@link Dashes}). */
	private static final double DASH_PERIOD = 0.8;

	private GizmoLines() {
	}

	/**
	 * A line, on top of the blocks or not.
	 *
	 * @param a its start
	 * @param b its end
	 * @param argb its colour
	 * @param width its width
	 * @param onTop whether it shows through the blocks
	 */
	static void line(Vec3 a, Vec3 b, int argb, float width, boolean onTop) {
		GizmoProperties line = Gizmos.line(a, b, argb, width);
		if (onTop) {
			line.setAlwaysOnTop();
		}
	}

	/**
	 * A dashed line, with at most {@code maxDashes} dashes.
	 *
	 * @param a its start
	 * @param b its end
	 * @param argb its colour
	 * @param width its width
	 * @param onTop whether it shows through the blocks
	 * @param maxDashes the most dashes it may have
	 */
	static void dashed(Vec3 a, Vec3 b, int argb, float width, boolean onTop, int maxDashes) {
		for (Dashes.Dash dash : Dashes.along(vec(a), vec(b), DASH_PERIOD, maxDashes)) {
			line(vec3(dash.from()), vec3(dash.to()), argb, width, onTop);
		}
	}

	/**
	 * A label facing the camera.
	 *
	 * @param text the label
	 * @param pos where it is centred
	 * @param argb its colour
	 * @return the gizmo, to set on top
	 */
	static GizmoProperties text(String text, Vec3 pos, int argb) {
		return Gizmos.billboardText(text, pos, TextGizmo.Style.forColorAndCentered(argb));
	}

	static Vec vec(Vec3 v) {
		return new Vec(v.x, v.y, v.z);
	}

	static Vec3 vec3(Vec v) {
		return new Vec3(v.x(), v.y(), v.z());
	}

	static String oneDecimal(double value) {
		return String.format(Locale.ROOT, "%.1f", value);
	}

	static String twoDecimals(double value) {
		return String.format(Locale.ROOT, "%.2f", value);
	}
}
