package com.ravecraft.mod.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.ravecraft.mod.core.acoustics.Vec;
import com.ravecraft.mod.core.cable.clip.Clip;
import com.ravecraft.mod.core.cable.clip.ClipPose;
import com.ravecraft.mod.core.cable.shape.ClippedCurve;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.core.BlockPos;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.level.BlockAndLightGetter;

/** Draws the copper clips of a cable; its spans are shaped by {@link ClippedCurve}. */
final class ClippedCable {
	private ClippedCable() {
	}

	/**
	 * The clips of a cable and how each sits.
	 *
	 * @param clips the clips
	 * @param poses how each sits
	 */
	record Held(List<Clip> clips, List<ClipPose> poses) {
	}

	/**
	 * How each clip sits, its ring following the cable from the point before it to the point after it.
	 *
	 * @param first where the cable starts
	 * @param clips its clips, from the start
	 * @param last where it ends
	 * @return one pose per clip
	 */
	static List<ClipPose> poses(Vec first, List<Clip> clips, Vec last) {
		List<Vec> anchors = ClippedCurve.anchors(first, clips, last);
		List<ClipPose> poses = new ArrayList<>(clips.size());
		for (int i = 0; i < clips.size(); i++) {
			poses.add(ClipPose.of(clips.get(i), anchors.get(i), anchors.get(i + 2)));
		}
		return poses;
	}

	/**
	 * The light at each clip.
	 *
	 * @param clips the clips
	 * @param level where they are
	 * @return the packed light at each spot
	 */
	static int[] lights(List<Clip> clips, BlockAndLightGetter level) {
		int[] lights = new int[clips.size()];
		for (int i = 0; i < lights.length; i++) {
			Vec spot = clips.get(i).spot();
			lights[i] = LightCoordsUtil.getLightCoords(level, BlockPos.containing(spot.x(), spot.y(), spot.z()));
		}
		return lights;
	}

	/**
	 * Submits every clip.
	 *
	 * @param poseStack the pose, whose origin is {@code origin}
	 * @param collector where to submit
	 * @param held the clips and how they sit
	 * @param lights the light at each, from {@link #lights}
	 * @param origin the world position of the pose's origin
	 */
	static void submit(PoseStack poseStack, SubmitNodeCollector collector, Held held, int[] lights, Vec origin) {
		for (int i = 0; i < held.clips().size(); i++) {
			ClipMesh.submitClip(poseStack, collector, held.clips().get(i), held.poses().get(i),
					ClipMesh.clipPaint(lights[i]), origin);
		}
	}
}
