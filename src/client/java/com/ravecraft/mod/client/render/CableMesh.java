package com.ravecraft.mod.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.ravecraft.mod.RaveCraft;
import com.ravecraft.mod.core.acoustics.Vec;
import java.util.List;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.level.BlockAndLightGetter;
import org.joml.Vector3f;

/**
 * Draws a cable: a square tube one pixel wide along its points, tinted with its colour, and a copper plug of
 * 3 × 3 × 2 pixels at a socket. Both come from one entity texture: the grey sheath on its upper half, the copper on its
 * lower half.
 */
public final class CableMesh {
	/** The cable's texture. */
	public static final Identifier TEXTURE = RaveCraft.id("textures/entity/cable.png");
	/** The colour of a cable that was never dyed, as its icon shows it. */
	public static final int UNDYED = 0x484B56;
	private static final float PIXEL = 1F / 16;
	private static final float HALF_WIDTH = PIXEL / 2;
	private static final float PLUG_HALF = 1.5F * PIXEL;
	private static final float PLUG_DEPTH = 2 * PIXEL;
	private static final float SHEATH_V = 0.5F;
	private static final int SIDES = 4;
	private static final int OPAQUE = 0xFF;
	private static final int WHITE = 0xFFFFFFFF;
	private static final int BYTE = 0xFF;
	private static final int RED_SHIFT = 16;
	private static final int GREEN_SHIFT = 8;
	/** Below this horizontal length a tangent counts as vertical, and the tube's sides follow the x axis. */
	private static final float VERTICAL = 1.0E-4F;
	/** The corners of the square section, turning around the tangent: (side, up) signs. */
	private static final int[][] CORNERS = {{1, 1}, {-1, 1}, {-1, -1}, {1, -1}};

	private CableMesh() {
	}

	/**
	 * The light at each point of a cable, sampled once per frame.
	 *
	 * @param points the cable's points, in the world
	 * @param level where it hangs
	 * @return the packed light of each point
	 */
	public static int[] lights(List<Vec> points, BlockAndLightGetter level) {
		int[] lights = new int[points.size()];
		for (int i = 0; i < lights.length; i++) {
			Vec point = points.get(i);
			lights[i] = LightCoordsUtil.getLightCoords(level, BlockPos.containing(point.x(), point.y(), point.z()));
		}
		return lights;
	}

	/**
	 * Submits the tube along {@code points}.
	 *
	 * @param poseStack the pose, whose origin is {@code origin}
	 * @param collector where to submit
	 * @param points the cable's points, in the world, at least two
	 * @param lights the light at each point, from {@link #lights}
	 * @param color the cable's colour as 0xRRGGBB
	 * @param origin the world position of the pose's origin
	 */
	public static void submit(PoseStack poseStack, SubmitNodeCollector collector, List<Vec> points, int[] lights,
			int color, Vec origin) {
		Vector3f[][] rings = rings(points, origin);
		collector.submitCustomGeometry(poseStack, renderType(), (pose, buffer) -> {
			for (int i = 0; i + 1 < rings.length; i++) {
				for (int side = 0; side < SIDES; side++) {
					sideQuad(pose, buffer, rings[i], rings[i + 1], side, new int[] {lights[i], lights[i + 1], color});
				}
			}
		});
	}

	/**
	 * Submits a copper plug at a socket, sticking out of the device's back.
	 *
	 * @param poseStack the pose, whose origin is {@code origin}
	 * @param collector where to submit
	 * @param socket the centre of the socket, in the world
	 * @param out the way out of the device's back
	 * @param light the light at the socket
	 * @param origin the world position of the pose's origin
	 */
	public static void submitPlug(PoseStack poseStack, SubmitNodeCollector collector, Vec socket, Direction out,
			int light, Vec origin) {
		Vector3f centre = local(socket, origin).add(out.getStepX() * PLUG_DEPTH / 2, out.getStepY() * PLUG_DEPTH / 2,
				out.getStepZ() * PLUG_DEPTH / 2);
		Vector3f half = new Vector3f(PLUG_HALF).setComponent(out.getAxis().ordinal(), PLUG_DEPTH / 2);
		collector.submitCustomGeometry(poseStack, renderType(), (pose, buffer) -> {
			for (Direction face : Direction.values()) {
				boxFace(pose, buffer, centre, half, face, light);
			}
		});
	}

	private static RenderType renderType() {
		return RenderTypes.entitySolid(TEXTURE);
	}

	/** The four corners of the tube's section at each point, relative to {@code origin}. */
	private static Vector3f[][] rings(List<Vec> points, Vec origin) {
		Vector3f[][] rings = new Vector3f[points.size()][];
		for (int i = 0; i < rings.length; i++) {
			Vector3f before = local(points.get(Math.max(0, i - 1)), origin);
			Vector3f after = local(points.get(Math.min(rings.length - 1, i + 1)), origin);
			rings[i] = ring(local(points.get(i), origin), after.sub(before));
		}
		return rings;
	}

	/** The section's corners around {@code centre}, square to {@code tangent}. */
	private static Vector3f[] ring(Vector3f centre, Vector3f tangent) {
		tangent.normalize();
		Vector3f side = new Vector3f(tangent).cross(0, 1, 0);
		if (side.lengthSquared() < VERTICAL) {
			side.set(1, 0, 0);
		}
		side.normalize(HALF_WIDTH);
		Vector3f up = new Vector3f(side).cross(tangent).normalize(HALF_WIDTH);
		Vector3f[] corners = new Vector3f[SIDES];
		for (int k = 0; k < SIDES; k++) {
			corners[k] = new Vector3f(centre).fma(CORNERS[k][0], side).fma(CORNERS[k][1], up);
		}
		return corners;
	}

	/**
	 * One side of one piece of tube, counter-clockwise seen from outside.
	 *
	 * @param shade the light at the piece's start and end, then the cable's colour
	 */
	private static void sideQuad(PoseStack.Pose pose, VertexConsumer buffer, Vector3f[] start, Vector3f[] end,
			int side, int[] shade) {
		int next = (side + 1) % SIDES;
		Vector3f normal = new Vector3f(start[side]).add(start[next]).add(end[side]).add(end[next]).mul(1F / SIDES)
				.sub(centre(start)).normalize();
		float u0 = (float) side / SIDES;
		float u1 = (float) (side + 1) / SIDES;
		Paint atStart = new Paint(shade[0], shade[2], normal);
		Paint atEnd = new Paint(shade[1], shade[2], normal);
		vertex(pose, buffer, start[side], u0, 0, atStart);
		vertex(pose, buffer, end[side], u0, SHEATH_V, atEnd);
		vertex(pose, buffer, end[next], u1, SHEATH_V, atEnd);
		vertex(pose, buffer, start[next], u1, 0, atStart);
	}

	private static Vector3f centre(Vector3f[] ring) {
		return new Vector3f(ring[0]).add(ring[2]).mul(0.5F);
	}

	/** One face of a box of half sizes {@code half} around {@code centre}, counter-clockwise seen from outside. */
	private static void boxFace(PoseStack.Pose pose, VertexConsumer buffer, Vector3f centre, Vector3f half,
			Direction face, int light) {
		Vector3f normal = new Vector3f(face.getStepX(), face.getStepY(), face.getStepZ());
		Vector3f u = face.getAxis() == Direction.Axis.Y ? new Vector3f(1, 0, 0) : new Vector3f(0, 1, 0);
		Vector3f v = new Vector3f(normal).cross(u);
		Vector3f middle = new Vector3f(normal).mul(half).add(centre);
		u.mul(half);
		v.mul(half);
		float[][] spots = {{-1, -1, 0, 1}, {1, -1, 1, 1}, {1, 1, 1, SHEATH_V}, {-1, 1, 0, SHEATH_V}};
		Paint paint = new Paint(light, WHITE, normal);
		for (float[] spot : spots) {
			Vector3f corner = new Vector3f(middle).fma(spot[0], u).fma(spot[1], v);
			vertex(pose, buffer, corner, spot[2] * SHEATH_V / 2, spot[3], paint);
		}
	}

	/**
	 * How a vertex is lit and tinted.
	 *
	 * @param light its packed light
	 * @param color its tint as 0xRRGGBB
	 * @param normal its face's normal
	 */
	private record Paint(int light, int color, Vector3f normal) {
	}

	private static void vertex(PoseStack.Pose pose, VertexConsumer buffer, Vector3f at, float u, float v, Paint paint) {
		int color = paint.color();
		Vector3f normal = paint.normal();
		buffer.addVertex(pose, at.x, at.y, at.z)
				.setColor(color >> RED_SHIFT & BYTE, color >> GREEN_SHIFT & BYTE, color & BYTE, OPAQUE)
				.setUv(u, v)
				.setOverlay(OverlayTexture.NO_OVERLAY)
				.setLight(paint.light())
				.setNormal(pose, normal.x, normal.y, normal.z);
	}

	private static Vector3f local(Vec point, Vec origin) {
		return new Vector3f((float) (point.x() - origin.x()), (float) (point.y() - origin.y()),
				(float) (point.z() - origin.z()));
	}
}
