package com.ravecraft.mod.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.ravecraft.mod.core.acoustics.Vec;
import com.ravecraft.mod.core.cable.clip.Clip;
import com.ravecraft.mod.core.cable.clip.ClipPose;
import net.minecraft.client.renderer.SubmitNodeCollector;
import org.joml.Vector3f;

/** Draws a clip: a copper plate against the face and a ring around the cable, from the cable's texture. */
public final class ClipMesh {
	/** The top-left texel of the clips' grained copper, 4 × 4 texels lit from the top left. */
	private static final int[] COPPER = {12, 12};
	/** The corners of a face, as signs along its two sides. */
	private static final float[][] CORNERS = {{-1, -1}, {1, -1}, {1, 1}, {-1, 1}};

	private ClipMesh() {
	}

	/**
	 * The paint of a clip: copper, lit as the plugs are.
	 *
	 * @param light the light at its spot
	 * @return how it is lit and tinted
	 */
	public static CableMesh.Paint clipPaint(int light) {
		return new CableMesh.Paint(light, CableMesh.WHITE, new Vector3f());
	}

	/**
	 * Submits a copper clip: a plate of 3 × 3 pixels and half a pixel against the face, and on it a ring one pixel long
	 * around the cable, from half a pixel to 1.75 pixels off the face. The ring is three thin walls, the plate being
	 * its fourth side.
	 *
	 * @param poseStack the pose, whose origin is {@code origin}
	 * @param collector where to submit
	 * @param clip the clip
	 * @param pose how it sits on its face
	 * @param paint the light at its spot
	 * @param origin the world position of the pose's origin
	 */
	public static void submitClip(PoseStack poseStack, SubmitNodeCollector collector, Clip clip, ClipPose pose,
			CableMesh.Paint paint, Vec origin) {
		Vector3f[] axes = {vector(pose.normal()), vector(pose.along()), vector(pose.across())};
		Vector3f face = CableMesh.local(clip.spot(), origin).fma(-CableMesh.PIXEL, axes[0]);
		float plate = (float) ClipPose.PLATE_DEPTH;
		float top = (float) ClipPose.RING_TOP;
		float opening = (float) ClipPose.RING_OPENING_HALF;
		float wall = (float) ClipPose.RING_WALL;
		float length = (float) ClipPose.RING_HALF_LENGTH;
		float plateHalf = (float) ClipPose.PLATE_HALF;
		float ringDepth = (plate + top) / 2;
		float ringHalf = (top - plate) / 2;
		float side = opening + wall / 2;
		OrientedBox[] boxes = {
			new OrientedBox(axes, face, new float[] {plate / 2, 0, 0}, new float[] {plate / 2, plateHalf, plateHalf}),
			new OrientedBox(axes, face, new float[] {ringDepth, 0, side}, new float[] {ringHalf, length, wall / 2}),
			new OrientedBox(axes, face, new float[] {ringDepth, 0, -side}, new float[] {ringHalf, length, wall / 2}),
			new OrientedBox(axes, face, new float[] {top - wall / 2, 0, 0},
					new float[] {wall / 2, length, opening + wall}),
		};
		collector.submitCustomGeometry(poseStack, CableMesh.renderType(), (posed, buffer) -> {
			for (OrientedBox box : boxes) {
				orientedFaces(posed, buffer, box, paint);
			}
		});
	}

	private static Vector3f vector(Vec v) {
		return new Vector3f((float) v.x(), (float) v.y(), (float) v.z());
	}

	/**
	 * A box turned to a clip's axes.
	 *
	 * @param axes the unit axes: out of the face, along the cable, across it, in right-handed order
	 * @param base the point of the face the clip sits on, under the cable
	 * @param offset the box's centre from {@code base}, along each axis
	 * @param half its half sizes along each axis
	 */
	private record OrientedBox(Vector3f[] axes, Vector3f base, float[] offset, float[] half) {
	}

	/** The six faces of {@code box}, counter-clockwise seen from outside, one texel of copper per pixel. */
	private static void orientedFaces(PoseStack.Pose pose, VertexConsumer buffer, OrientedBox box, CableMesh.Paint paint) {
		Vector3f centre = new Vector3f(box.base());
		for (int i = 0; i < 3; i++) {
			centre.fma(box.offset()[i], box.axes()[i]);
		}
		for (int i = 0; i < 3; i++) {
			orientedFace(pose, buffer, new Vector3f[] {centre, box.axes()[i]}, box, i, paint);
			orientedFace(pose, buffer, new Vector3f[] {centre, new Vector3f(box.axes()[i]).negate()}, box, i, paint);
		}
	}

	/**
	 * One face of an oriented box.
	 *
	 * @param at the box's centre, then the face's outward normal
	 * @param i the axis the face is square to
	 */
	private static void orientedFace(PoseStack.Pose pose, VertexConsumer buffer, Vector3f[] at, OrientedBox box,
			int i, CableMesh.Paint paint) {
		Vector3f normal = at[1];
		float sign = normal.dot(box.axes()[i]);
		Vector3f across = new Vector3f(box.axes()[(i + 1) % 3]).mul(sign * box.half()[(i + 1) % 3]);
		Vector3f up = new Vector3f(box.axes()[(i + 2) % 3]).mul(box.half()[(i + 2) % 3]);
		Vector3f middle = new Vector3f(at[0]).fma(box.half()[i], normal);
		CableMesh.Paint lit = new CableMesh.Paint(paint.light(), paint.color(), normal);
		float wide = box.half()[(i + 1) % 3] / CableMesh.PIXEL;
		float high = box.half()[(i + 2) % 3] / CableMesh.PIXEL;
		for (float[] corner : CORNERS) {
			float u = (COPPER[0] + (corner[0] + 1) * wide) * CableMesh.TEXEL;
			float v = (COPPER[1] + (corner[1] + 1) * high) * CableMesh.TEXEL;
			CableMesh.vertex(pose, buffer, new Vector3f(middle).fma(corner[0], across).fma(corner[1], up), u, v, lit);
		}
	}
}
