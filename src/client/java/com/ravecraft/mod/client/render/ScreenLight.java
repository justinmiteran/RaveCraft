package com.ravecraft.mod.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.ravecraft.mod.RaveCraft;
import com.ravecraft.mod.core.Pixels;
import com.ravecraft.mod.core.mixer.ScreenPixels.Pixel;
import java.util.List;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import org.joml.Vector3f;

/** Draws the lit pixels of a digital mixer's screen, one bright quad each, just above its sloped glass. */
final class ScreenLight {
	private static final Identifier TEXTURE = RaveCraft.id("textures/entity/screen_light.png");
	/** The screen's slope, as {@code tools/textures/digital_mixer.py} builds it: its foot, its length and its rows. */
	private static final double FOOT_Y = 4;
	private static final double FOOT_Z = 8;
	private static final double ROW = 10.3 / 11 * Math.sqrt(0.5);
	/** How far above the glass the pixels are, on both axes, so that they do not flicker with it. */
	private static final double LIFT = 0.03;
	private static final float HALF = 0.5f;
	private static final int HALF_TURN = 180;
	/** Straight up, the screen's light is never shaded. */
	private static final Vector3f UP = new Vector3f(0, 1, 0);

	private ScreenLight() {
	}

	/**
	 * Submits the lit pixels of a block's screen.
	 *
	 * @param poseStack the pose, whose origin is the block
	 * @param collector where to submit
	 * @param pixels the lit pixels
	 * @param facing the side the block faces
	 */
	static void submit(PoseStack poseStack, SubmitNodeCollector collector, List<Pixel> pixels, Direction facing) {
		poseStack.pushPose();
		poseStack.translate(HALF, 0, HALF);
		poseStack.rotate(Axis.YP.rotationDegrees(HALF_TURN - facing.toYRot()));
		poseStack.translate(-HALF, 0, -HALF);
		collector.submitCustomGeometry(poseStack, RenderTypes.entitySolid(TEXTURE), (pose, buffer) -> {
			for (Pixel pixel : pixels) {
				quad(pose, buffer, pixel);
			}
		});
		poseStack.popPose();
	}

	/** One pixel of the screen of a block facing north, counter-clockwise seen from the player. */
	private static void quad(PoseStack.Pose pose, VertexConsumer buffer, Pixel pixel) {
		CableMesh.Paint paint = new CableMesh.Paint(LightCoordsUtil.FULL_BRIGHT, pixel.color(), UP);
		int x = pixel.x();
		int y = pixel.y();
		CableMesh.vertex(pose, buffer, corner(x, y), 0, 0, paint);
		CableMesh.vertex(pose, buffer, corner(x, y + 1), 0, 1, paint);
		CableMesh.vertex(pose, buffer, corner(x + 1, y + 1), 1, 1, paint);
		CableMesh.vertex(pose, buffer, corner(x + 1, y), 1, 0, paint);
	}

	private static Vector3f corner(int x, int row) {
		return new Vector3f((float) Pixels.of(x), (float) Pixels.of(FOOT_Y + row * ROW + LIFT),
				(float) Pixels.of(FOOT_Z + row * ROW - LIFT));
	}
}
