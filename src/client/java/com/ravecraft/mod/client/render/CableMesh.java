package com.ravecraft.mod.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.ravecraft.mod.RaveCraft;
import com.ravecraft.mod.core.acoustics.Vec;
import com.ravecraft.mod.core.cable.shape.CableTube;
import java.util.List;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.level.BlockAndLightGetter;
import org.joml.Vector3f;

/**
 * Draws a cable: a square tube one pixel wide along its points (shaped by {@link CableTube}), tinted with its colour.
 * Its plugs are drawn by {@link CablePlug}. Both come from one entity texture, one texel per pixel: the grey sheath on
 * its upper half, the copper on its lower half.
 */
public final class CableMesh {
	/** The cable's texture. */
	public static final Identifier TEXTURE = RaveCraft.id("textures/entity/cable.png");
	/** The colour of a cable that was never dyed, as its icon shows it. */
	public static final int UNDYED = 0x484B56;
	static final float PIXEL = CableTube.PIXEL;
	static final float TEXEL = 1F / 16;
	/** How long the sheath's texture is before it starts again, in texels: one per pixel of cable. */
	private static final float SHEATH_TEXELS = 8;
	private static final int SIDES = CableTube.SIDES;
	private static final int OPAQUE = 0xFF;
	static final int WHITE = 0xFFFFFFFF;
	private static final int BYTE = 0xFF;
	private static final int RED_SHIFT = 16;
	private static final int GREEN_SHIFT = 8;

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
		Vector3f[][] rings = CableTube.rings(points, origin);
		float[] along = CableTube.along(rings);
		collector.submitCustomGeometry(poseStack, renderType(), (pose, buffer) -> {
			for (int i = 0; i + 1 < rings.length; i++) {
				piece(pose, buffer, new Span(rings[i], rings[i + 1], along[i], along[i + 1]),
						new int[] {lights[i], lights[i + 1], color});
			}
		});
	}

	static RenderType renderType() {
		return RenderTypes.entitySolid(TEXTURE);
	}

	/**
	 * A piece of tube between two sections.
	 *
	 * @param start the section at its start
	 * @param end the section at its end
	 * @param from how far along the tube it starts, in pixels
	 * @param to how far along the tube it ends, in pixels
	 */
	private record Span(Vector3f[] start, Vector3f[] end, float from, float to) {
	}

	/**
	 * One piece of tube, one texel of its sheath per pixel: cut where the sheath's texture starts again.
	 *
	 * @param shade the light at the piece's start and end, then the cable's colour
	 */
	private static void piece(PoseStack.Pose pose, VertexConsumer buffer, Span span, int[] shade) {
		float from = span.from();
		Vector3f[] start = span.start();
		while (from < span.to()) {
			float base = (float) Math.floor(from / SHEATH_TEXELS) * SHEATH_TEXELS;
			float cut = Math.min(span.to(), base + SHEATH_TEXELS);
			Vector3f[] end = cut >= span.to() ? span.end()
					: CableTube.between(span.start(), span.end(), (cut - span.from()) / (span.to() - span.from()));
			Span part = new Span(start, end, from - base, cut - base);
			for (int side = 0; side < SIDES; side++) {
				sideQuad(pose, buffer, part, side, shade);
			}
			from = cut;
			start = end;
		}
	}

	/**
	 * One side of one piece of tube, counter-clockwise seen from outside: a column of the sheath, one texel wide.
	 *
	 * @param span the piece, from and to in texels down the sheath
	 * @param shade the light at the piece's start and end, then the cable's colour
	 */
	private static void sideQuad(PoseStack.Pose pose, VertexConsumer buffer, Span span, int side, int[] shade) {
		Vector3f[] start = span.start();
		Vector3f[] end = span.end();
		int next = (side + 1) % SIDES;
		Vector3f normal = new Vector3f(start[side]).add(start[next]).add(end[side]).add(end[next]).mul(1F / SIDES)
				.sub(CableTube.centre(start)).normalize();
		float u0 = (side + 1) * TEXEL;
		float u1 = u0 + TEXEL;
		Paint atStart = new Paint(shade[0], shade[2], normal);
		Paint atEnd = new Paint(shade[1], shade[2], normal);
		vertex(pose, buffer, start[side], u0, span.from() * TEXEL, atStart);
		vertex(pose, buffer, end[side], u0, span.to() * TEXEL, atEnd);
		vertex(pose, buffer, end[next], u1, span.to() * TEXEL, atEnd);
		vertex(pose, buffer, start[next], u1, span.from() * TEXEL, atStart);
	}

	/**
	 * How a vertex is lit and tinted.
	 *
	 * @param light its packed light
	 * @param color its tint as 0xRRGGBB
	 * @param normal its face's normal
	 */
	public record Paint(int light, int color, Vector3f normal) {
	}

	static void vertex(PoseStack.Pose pose, VertexConsumer buffer, Vector3f at, float u, float v, Paint paint) {
		int color = paint.color();
		Vector3f normal = paint.normal();
		buffer.addVertex(pose, at.x, at.y, at.z)
				.setColor(color >> RED_SHIFT & BYTE, color >> GREEN_SHIFT & BYTE, color & BYTE, OPAQUE)
				.setUv(u, v)
				.setOverlay(OverlayTexture.NO_OVERLAY)
				.setLight(paint.light())
				.setNormal(pose, normal.x, normal.y, normal.z);
	}

	static Vector3f local(Vec point, Vec origin) {
		return CableTube.local(point, origin);
	}
}
