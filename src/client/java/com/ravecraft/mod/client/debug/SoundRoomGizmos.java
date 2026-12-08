package com.ravecraft.mod.client.debug;

import static com.ravecraft.mod.client.debug.GizmoLines.dashed;
import static com.ravecraft.mod.client.debug.GizmoLines.line;
import static com.ravecraft.mod.client.debug.GizmoLines.text;
import static com.ravecraft.mod.client.debug.GizmoLines.twoDecimals;
import static com.ravecraft.mod.client.debug.GizmoLines.vec3;

import com.ravecraft.mod.client.audio.render.SoundViewSnapshots;
import com.ravecraft.mod.core.acoustics.Vec;
import com.ravecraft.mod.core.acoustics.debug.view.EyeAnchor;
import com.ravecraft.mod.core.acoustics.debug.view.LossColors;
import com.ravecraft.mod.core.acoustics.debug.view.Ray;
import com.ravecraft.mod.core.acoustics.debug.view.RoomView;
import java.util.List;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.BlockPos;
import net.minecraft.gizmos.GizmoProperties;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.phys.Vec3;

/** The rooms layer of the sound view: the rays of the listener's room and of the rooms of the reverb slots. */
final class SoundRoomGizmos {
	private static final int MAX_RAYS = 48;
	private static final float LINE_WIDTH = 1.5f;
	/** Open rays are many and long: fewer dashes keep a room outdoors to a few hundred lines. */
	private static final int MAX_OPEN_RAY_DASHES = 6;
	private static final float SLOT_ALPHA = 0.4f;
	private static final int WHITE = 0xFFFFFFFF;
	private static final double ROOM_LABEL_HEIGHT = 1.2;

	private SoundRoomGizmos() {
	}

	/**
	 * Draws the listener's room, out of fluids, and the rooms of the reverb slots.
	 *
	 * @param snapshots the rooms last measured
	 * @param camera where the camera is
	 */
	static void draw(SoundViewSnapshots snapshots, Vec camera) {
		RoomView listener = snapshots.listenerRoom();
		if (listener != null && listener.fluid() == null) {
			rays(listener, 1f, true, false, camera);
		}
		for (int slot = 0; slot < 2; slot++) {
			RoomView room = snapshots.slotRoom(slot);
			if (room != null) {
				slotRoom(slot, room, camera);
			}
		}
	}

	/** A speaker's room is another room than the player's: drawn on top of the walls that hide it. */
	private static void slotRoom(int slot, RoomView room, Vec camera) {
		rays(room, SLOT_ALPHA, false, true, camera);
		text(I18n.get("debug.ravecraft.sound_view.slot", slot + 1, twoDecimals(room.rt60())),
				vec3(room.origin()).add(0, ROOM_LABEL_HEIGHT, 0), LossColors.withAlpha(WHITE, SLOT_ALPHA + 0.3f))
				.setAlwaysOnTop();
	}

	/**
	 * At most {@value #MAX_RAYS} rays, evenly picked, plus every ray of the echo when {@code echo} is shown. Drawn from
	 * below the eye when the camera is at the origin, else they would be seen end-on.
	 */
	private static void rays(RoomView room, float alpha, boolean echo, boolean onTop, Vec camera) {
		Vec3 measured = vec3(room.origin());
		Vec3 origin = vec3(EyeAnchor.of(room.origin(), camera));
		List<Ray> rays = room.rays();
		int step = Math.max(1, Math.ceilDiv(rays.size(), MAX_RAYS));
		for (int i = 0; i < rays.size(); i++) {
			Ray ray = rays.get(i);
			boolean echoRay = echo && ray.echo();
			if (i % step != 0 && !echoRay) {
				continue;
			}
			Vec3 end = vec3(ray.end());
			if (ray.open()) {
				dashed(origin, end, LossColors.withAlpha(LossColors.OPEN_RAY, alpha), LINE_WIDTH, onTop,
						MAX_OPEN_RAY_DASHES);
				continue;
			}
			int colour = LossColors.withAlpha(echoRay ? LossColors.ECHO : LossColors.forAbsorption(ray.absorption()),
					alpha);
			line(origin, end, colour, LINE_WIDTH, onTop);
			GizmoProperties point = Gizmos.point(end, colour, 4f);
			if (onTop) {
				point.setAlwaysOnTop();
			}
			if (echoRay) {
				// Just past the hit, so that the frame is the block that was hit, not the air in front of it.
				Vec3 into = end.add(end.subtract(measured).normalize().scale(0.01));
				Gizmos.cuboid(BlockPos.containing(into), 0.0f, GizmoStyle.stroke(LossColors.ECHO));
			}
		}
	}
}
