package com.ravecraft.mod.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.ravecraft.mod.core.acoustics.Vec;
import com.ravecraft.mod.core.cable.CableCurve;
import com.ravecraft.mod.core.cable.Clip;
import com.ravecraft.mod.core.cable.ClipPose;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.core.BlockPos;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.level.BlockAndLightGetter;

/** Shapes a cable held by clips: one hanging span between each two neighbouring points, and a copper clip at each. */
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
	 * The points of a cable from its first point to its last through its clips, a catenary for each span; the points
	 * shared by two spans appear once.
	 *
	 * @param first where the cable starts: a plug's tip
	 * @param clips its clips, from the start
	 * @param last where it ends: a plug's tip or a hand
	 * @param ground what it rests on
	 * @return the points, from {@code first} to {@code last}
	 */
	static List<Vec> curve(Vec first, List<Clip> clips, Vec last, CableCurve.Ground ground) {
		List<Vec> anchors = anchors(first, clips, last);
		List<Vec> points = new ArrayList<>(CableCurve.points(anchors.get(0), anchors.get(1), ground));
		for (int i = 1; i + 1 < anchors.size(); i++) {
			List<Vec> span = CableCurve.points(anchors.get(i), anchors.get(i + 1), ground);
			points.addAll(span.subList(1, span.size()));
		}
		return points;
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
		List<Vec> anchors = anchors(first, clips, last);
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

	private static List<Vec> anchors(Vec first, List<Clip> clips, Vec last) {
		List<Vec> anchors = new ArrayList<>(clips.size() + 2);
		anchors.add(first);
		for (Clip clip : clips) {
			anchors.add(clip.spot());
		}
		anchors.add(last);
		return anchors;
	}
}
