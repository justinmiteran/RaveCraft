package com.ravecraft.mod.client.render;

import com.ravecraft.mod.blockentity.CableView;
import com.ravecraft.mod.core.acoustics.Vec;
import com.ravecraft.mod.core.cable.CableSight;
import com.ravecraft.mod.core.cable.Clip;
import java.util.List;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Whether the camera is near any part of the cables a device draws. Allocates nothing. */
final class CableVisibility {
	/** How far from the camera a cable is drawn, in blocks. */
	static final int VIEW_DISTANCE = 64;

	private CableVisibility() {
	}

	/**
	 * Whether a plug, a clip or a point of a cable the device draws is in view distance.
	 *
	 * @param views the device's cables
	 * @param known the cables last computed for the device, or null
	 * @param camera where the camera is
	 * @return true when one of them is near the camera
	 */
	static boolean near(List<CableView> views, @Nullable List<HangingCable> known, Vec3 camera) {
		return anchorsNear(views, camera) || curvesNear(known, camera);
	}

	/** Whether a plug or a clip of a cable this device draws is in view distance. */
	private static boolean anchorsNear(List<CableView> views, Vec3 camera) {
		for (int i = 0; i < views.size(); i++) {
			if (views.get(i).draws() && anchorsNear(views.get(i), camera)) {
				return true;
			}
		}
		return false;
	}

	private static boolean anchorsNear(CableView view, Vec3 camera) {
		return near(view.from(), camera) || near(view.to(), camera) || clipsNear(view.clips(), camera);
	}

	private static boolean clipsNear(List<Clip> clips, Vec3 camera) {
		for (int i = 0; i < clips.size(); i++) {
			if (near(clips.get(i).spot(), camera)) {
				return true;
			}
		}
		return false;
	}

	/** Whether a point of the cables last computed for the device is in view distance. */
	private static boolean curvesNear(@Nullable List<HangingCable> known, Vec3 camera) {
		if (known == null) {
			return false;
		}
		for (int i = 0; i < known.size(); i++) {
			if (CableSight.anyNear(known.get(i).points(), camera.x, camera.y, camera.z, VIEW_DISTANCE)) {
				return true;
			}
		}
		return false;
	}

	private static boolean near(Vec point, Vec3 camera) {
		return CableSight.near(point, camera.x, camera.y, camera.z, VIEW_DISTANCE);
	}
}
