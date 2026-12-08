package com.ravecraft.mod.client.debug;

import static com.ravecraft.mod.client.debug.GizmoLines.dashed;
import static com.ravecraft.mod.client.debug.GizmoLines.line;
import static com.ravecraft.mod.client.debug.GizmoLines.oneDecimal;
import static com.ravecraft.mod.client.debug.GizmoLines.text;
import static com.ravecraft.mod.client.debug.GizmoLines.vec3;

import com.ravecraft.mod.core.acoustics.Vec;
import com.ravecraft.mod.core.acoustics.debug.view.BlockEntry;
import com.ravecraft.mod.core.acoustics.debug.view.Crossing;
import com.ravecraft.mod.core.acoustics.debug.view.Detour;
import com.ravecraft.mod.core.acoustics.debug.view.EyeAnchor;
import com.ravecraft.mod.core.acoustics.debug.view.LossColors;
import com.ravecraft.mod.core.acoustics.debug.view.PathView;
import com.ravecraft.mod.core.acoustics.debug.view.Waypoint;
import java.util.Collection;
import java.util.List;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.BlockPos;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The paths layer of the sound view: the paths of the loudest speakers, on top of the blocks, which hide exactly what
 * is to be seen; each piece coloured by the loss so far, with the blocks it loses in and the detours' waypoints.
 */
final class SoundPathGizmos {
	private static final int MAX_PATHS = 8;
	private static final float DIRECT_WIDTH = 2.5f;
	private static final float LINE_WIDTH = 1.5f;
	private static final int MAX_DASHES = 16;
	private static final int WHITE = 0xFFFFFFFF;
	private static final double SOURCE_LABEL_HEIGHT = 1.3;
	/** Half the side of the cube marking a detour's waypoint. */
	private static final double WAYPOINT_HALF = 0.15;

	private SoundPathGizmos() {
	}

	/**
	 * Draws the paths of the first {@value #MAX_PATHS} sources.
	 *
	 * @param paths the paths, loudest first
	 * @param camera where the camera is
	 */
	static void draw(Collection<PathView> paths, Vec camera) {
		int drawn = 0;
		for (PathView path : paths) {
			if (drawn++ >= MAX_PATHS) {
				break;
			}
			path(path, camera);
		}
	}

	/** Draws {@code path}, each piece coloured by the loss so far, and the blocks it loses in. */
	private static void path(PathView path, Vec camera) {
		Vec3 source = vec3(path.source());
		direct(path, source, vec3(EyeAnchor.of(path.listener(), camera)));
		detours(path, camera);
		waypoints(path);

		String label = path.mute() ? I18n.get("debug.ravecraft.sound_view.source_mute", path.label())
				: I18n.get("debug.ravecraft.sound_view.source", path.label(), oneDecimal(path.lossDb()),
						oneDecimal(path.highLossDb()));
		if (path.truncated() > 0) {
			label += " +" + path.truncated();
		}
		text(label, source.add(0, SOURCE_LABEL_HEIGHT, 0), WHITE).setAlwaysOnTop();
	}

	/** The direct path from {@code source} to {@code listener} and the blocks it loses in. */
	private static void direct(PathView path, Vec3 source, Vec3 listener) {
		// The direct path, cut where it enters each block it loses in, each piece the colour of the loss so far.
		Vec3 from = source;
		double cumulative = 0;
		for (Crossing crossing : path.crossings()) {
			Vec3 entry = vec3(BlockEntry.of(GizmoLines.vec(source), GizmoLines.vec(listener), crossing.x(),
					crossing.y(), crossing.z()));
			line(from, entry, LossColors.forLoss(cumulative), DIRECT_WIDTH, true);
			from = entry;
			cumulative = crossing.cumulativeDb();
			BlockPos pos = new BlockPos(crossing.x(), crossing.y(), crossing.z());
			Gizmos.cuboid(pos, 0.02f, GizmoStyle.stroke(LossColors.forLoss(crossing.lossDb()))).setAlwaysOnTop();
			text(crossing.name() + " −" + db(crossing.lossDb()) + " dB", Vec3.atCenterOf(pos), WHITE)
					.setAlwaysOnTop();
		}
		double last = path.directMute() ? Double.POSITIVE_INFINITY : cumulative;
		line(from, listener, LossColors.forLoss(last), DIRECT_WIDTH, true);
	}

	/** Each detour, dashed, the last piece ending at the eye. */
	private static void detours(PathView path, Vec camera) {
		for (Detour detour : path.detours()) {
			int colour = LossColors.forLoss(detour.lossDb());
			List<Vec> points = detour.points();
			for (int i = 0; i + 1 < points.size(); i++) {
				Vec end = points.get(i + 1);
				Vec3 to = vec3(i + 2 == points.size() ? EyeAnchor.of(end, camera) : end);
				dashed(vec3(points.get(i)), to, colour, LINE_WIDTH, true, MAX_DASHES);
			}
		}
	}

	/** The waypoints of the detours, each labelled with the losses through it. */
	private static void waypoints(PathView path) {
		// The points the detours bend at (by a door, round a corner), each once, with the loss of every detour
		// through it: detours often share the waypoint by a door.
		for (Waypoint waypoint : Waypoint.of(path.detours())) {
			Vec3 at = vec3(waypoint.point());
			Gizmos.cuboid(new AABB(at.subtract(WAYPOINT_HALF, WAYPOINT_HALF, WAYPOINT_HALF),
					at.add(WAYPOINT_HALF, WAYPOINT_HALF, WAYPOINT_HALF)), GizmoStyle.stroke(LossColors.OPENING))
					.setAlwaysOnTop();
			StringBuilder label = new StringBuilder();
			for (double loss : waypoint.lossesDb()) {
				label.append(label.isEmpty() ? "−" : " / −").append(oneDecimal(loss));
			}
			text(label.append(" dB").toString(), at.add(0, 0.35, 0), LossColors.OPENING).setAlwaysOnTop();
		}
	}

	/** A loss for a label: one decimal, or ∞ for a mute block. */
	private static String db(double lossDb) {
		return Double.isInfinite(lossDb) ? "∞" : oneDecimal(lossDb);
	}
}
