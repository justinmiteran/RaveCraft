package com.ravecraft.mod.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.ravecraft.mod.RaveCraft;
import com.ravecraft.mod.core.Pixels;
import com.ravecraft.mod.core.acoustics.Vec;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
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
 * Draws a cable: a square tube one pixel wide along its points, tinted with its colour, and a plug of 3 × 3 × 2 pixels
 * at a socket: a body of the cable's colour against the device, then a copper tip with its pin hole. Both come from
 * one entity texture, one texel per pixel: the grey sheath on its upper half, the copper on its lower half.
 */
public final class CableMesh {
	/** The cable's texture. */
	public static final Identifier TEXTURE = RaveCraft.id("textures/entity/cable.png");
	/** The colour of a cable that was never dyed, as its icon shows it. */
	public static final int UNDYED = 0x484B56;
	/** One pixel, in blocks. */
	static final float PIXEL = (float) Pixels.ONE;
	private static final float HALF_WIDTH = PIXEL / 2;
	private static final float PLUG_HALF = 1.5F * PIXEL;
	/** The depth of each of the plug's two parts, its body and its tip. */
	private static final float PART_DEPTH = PIXEL;
	/** How far the plug sticks out of its socket: its body and its tip. */
	private static final double PLUG_LENGTH = 2 * PART_DEPTH;
	/** One texel, in texture coordinates: the texture is 16 texels wide. */
	static final float TEXEL = 1F / 16;
	/** Where the texture keeps each face of the plug, in texels: x, y, width, height. */
	private static final int[] TIP_END = {0, 8, 3, 3};
	private static final int[] TIP_ACROSS = {4, 8, 3, 1};
	private static final int[] TIP_ALONG = {8, 8, 1, 3};
	private static final int[] BODY_ACROSS = {1, 2, 3, 1};
	private static final int[] BODY_ALONG = {6, 1, 1, 3};
	/** How long the sheath's texture is before it starts again, in texels: one per pixel of cable. */
	private static final float SHEATH_TEXELS = 8;
	private static final int SIDES = 4;
	private static final int OPAQUE = 0xFF;
	static final int WHITE = 0xFFFFFFFF;
	private static final int BYTE = 0xFF;
	private static final int RED_SHIFT = 16;
	private static final int GREEN_SHIFT = 8;
	/** Below this horizontal length a tangent counts as vertical, and the tube's sides follow the x axis. */
	private static final float VERTICAL = 1.0E-4F;
	/** Under this squared length, the way across the cable runs too near its tangent to give the section's side. */
	private static final float LEANING = 0.25F;
	/** Under this squared distance two points of a cable count as one. */
	private static final float SAME_POINT = 1.0E-10F;
	/** How much a section may be stretched at a sharp bend, so that a cable folding back does not spike. */
	private static final float MAX_MITRE = 3;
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
		float[] along = along(rings);
		collector.submitCustomGeometry(poseStack, renderType(), (pose, buffer) -> {
			for (int i = 0; i + 1 < rings.length; i++) {
				piece(pose, buffer, new Span(rings[i], rings[i + 1], along[i], along[i + 1]),
						new int[] {lights[i], lights[i + 1], color});
			}
		});
	}

	/**
	 * Submits a plug at a socket, sticking out of the device's back: its body in the cable's colour, then its copper tip.
	 *
	 * @param poseStack the pose, whose origin is {@code origin}
	 * @param collector where to submit
	 * @param socket the centre of the socket, in the world
	 * @param out the way out of the device's back
	 * @param paint the light at the socket and the cable's colour as 0xRRGGBB
	 * @param origin the world position of the pose's origin
	 */
	public static void submitPlug(PoseStack poseStack, SubmitNodeCollector collector, Vec socket, Direction out,
			Paint paint, Vec origin) {
		Vector3f half = new Vector3f(PLUG_HALF).setComponent(out.getAxis().ordinal(), PART_DEPTH / 2);
		Box body = new Box(along(local(socket, origin), out, PART_DEPTH / 2), half, out, paint, BODY_ACROSS, BODY_ALONG,
				BODY_ACROSS);
		Box tip = new Box(along(local(socket, origin), out, PART_DEPTH * 3 / 2), half, out,
				new Paint(paint.light(), WHITE, paint.normal()), TIP_ACROSS, TIP_ALONG, TIP_END);
		collector.submitCustomGeometry(poseStack, renderType(), (pose, buffer) -> {
			for (Direction face : Direction.values()) {
				boxFace(pose, buffer, body, face);
				boxFace(pose, buffer, tip, face);
			}
		});
	}

	/**
	 * The paint of a plug.
	 *
	 * @param light the light at its socket
	 * @param color the cable's colour as 0xRRGGBB
	 * @return how its body is lit and tinted
	 */
	public static Paint plugPaint(int light, int color) {
		return new Paint(light, color, new Vector3f());
	}

	/**
	 * Where a cable leaves its plug: the end of the plug's tip, or the socket itself when the device has no back.
	 *
	 * @param socket the centre of the socket, in the world
	 * @param out the way out of the device's back, if known
	 * @return the start of the cable, in the world
	 */
	public static Vec plugTip(Vec socket, Optional<Direction> out) {
		return out.map(way -> new Vec(socket.x() + way.getStepX() * PLUG_LENGTH, socket.y() + way.getStepY() * PLUG_LENGTH,
				socket.z() + way.getStepZ() * PLUG_LENGTH)).orElse(socket);
	}

	/**
	 * A cable's points with its plugged ends drawn from inside their plugs: the curve starts at a plug's tip, so that
	 * it does not run along the device's back, and the cable goes on through the tip to the socket.
	 *
	 * @param from the socket at the curve's start
	 * @param fromOut the way out of its device's back, if known
	 * @param curve the curve, from tip to tip
	 * @param to the socket at the curve's end, if it is plugged
	 * @param toOut the way out of that device's back, if known
	 * @return the points to draw, from socket to socket where there are plugs
	 */
	public static List<Vec> throughPlugs(Vec from, Optional<Direction> fromOut, List<Vec> curve, Vec to,
			Optional<Direction> toOut) {
		List<Vec> points = new ArrayList<>(curve.size() + 2);
		fromOut.ifPresent(out -> points.add(from));
		points.addAll(curve);
		toOut.ifPresent(out -> points.add(to));
		return points;
	}

	private static Vector3f along(Vector3f from, Direction out, float distance) {
		return from.add(out.getStepX() * distance, out.getStepY() * distance, out.getStepZ() * distance);
	}

	static RenderType renderType() {
		return RenderTypes.entitySolid(TEXTURE);
	}

	/** The four corners of the tube's section at each point, relative to {@code origin}. */
	private static Vector3f[][] rings(List<Vec> points, Vec origin) {
		Vector3f[][] rings = new Vector3f[points.size()][];
		Vector3f across = across(points);
		Vector3f side = across;
		for (int i = 0; i < rings.length; i++) {
			Vector3f here = local(points.get(i), origin);
			Vector3f entering = direction(local(points.get(Math.max(0, i - 1)), origin), here);
			Vector3f leaving = direction(here, local(points.get(Math.min(rings.length - 1, i + 1)), origin));
			Vector3f tangent = new Vector3f(entering).add(leaving);
			if (tangent.lengthSquared() < VERTICAL) {
				tangent.set(leaving.lengthSquared() > 0 ? leaving : entering);
			}
			tangent.normalize();
			side = side(tangent, across, side);
			rings[i] = mitred(ring(here, tangent, side), here, new Vector3f[] {entering, leaving}, tangent);
		}
		return rings;
	}

	/** The unit direction from {@code from} to {@code to}, or nothing when they are the same point. */
	private static Vector3f direction(Vector3f from, Vector3f to) {
		Vector3f way = new Vector3f(to).sub(from);
		return way.lengthSquared() < SAME_POINT ? new Vector3f() : way.normalize();
	}

	/**
	 * {@code ring}, stretched across the bend where the tube turns, as a mitre joint: the tube keeps its full width on
	 * both sides of the bend instead of narrowing and slanting at its corner.
	 *
	 * @param ways the unit directions into and out of the bend
	 */
	private static Vector3f[] mitred(Vector3f[] ring, Vector3f centre, Vector3f[] ways, Vector3f tangent) {
		Vector3f bend = square(new Vector3f(ways[1]).sub(ways[0]), tangent);
		float cosine = ways[0].dot(tangent);
		if (bend.lengthSquared() < SAME_POINT || cosine <= 0) {
			return ring;
		}
		bend.normalize();
		float stretch = Math.min(MAX_MITRE, 1 / cosine) - 1;
		for (Vector3f corner : ring) {
			float out = new Vector3f(corner).sub(centre).dot(bend);
			corner.fma(stretch * out, bend);
		}
		return ring;
	}

	/**
	 * The level way across the cable, square to the upright plane it hangs in: the sides of its section follow it, so
	 * that each side of the tube faces the same way all along it.
	 */
	private static Vector3f across(List<Vec> points) {
		Vec a = points.getFirst();
		Vec b = points.getLast();
		Vector3f across = new Vector3f((float) (a.z() - b.z()), 0, (float) (b.x() - a.x()));
		return across.lengthSquared() < VERTICAL ? new Vector3f(1, 0, 0) : across.normalize();
	}

	/**
	 * The side of the section square to {@code tangent}: the way {@code across} the cable, or where the tangent runs
	 * nearly that way, as at a plug, the previous section's side turned as little as possible.
	 */
	private static Vector3f side(Vector3f tangent, Vector3f across, Vector3f previous) {
		Vector3f side = square(across, tangent);
		if (side.lengthSquared() < LEANING) {
			side = square(previous, tangent);
		}
		if (side.lengthSquared() < VERTICAL) {
			side = new Vector3f(tangent).cross(0, 1, 0);
		}
		if (side.lengthSquared() < VERTICAL) {
			side.set(1, 0, 0);
		}
		return side.normalize();
	}

	/** {@code vector} without its part along the unit {@code tangent}. */
	private static Vector3f square(Vector3f vector, Vector3f tangent) {
		return new Vector3f(vector).fma(-vector.dot(tangent), tangent);
	}

	/** How far along the tube each section is, in pixels. */
	private static float[] along(Vector3f[][] rings) {
		float[] along = new float[rings.length];
		for (int i = 1; i < rings.length; i++) {
			along[i] = along[i - 1] + centre(rings[i]).distance(centre(rings[i - 1])) / PIXEL;
		}
		return along;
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
			Vector3f[] end = cut >= span.to() ? span.end() : between(span, cut);
			Span part = new Span(start, end, from - base, cut - base);
			for (int side = 0; side < SIDES; side++) {
				sideQuad(pose, buffer, part, side, shade);
			}
			from = cut;
			start = end;
		}
	}

	/** The section of {@code span} at {@code at} pixels along the tube. */
	private static Vector3f[] between(Span span, float at) {
		float part = (at - span.from()) / (span.to() - span.from());
		Vector3f[] ring = new Vector3f[SIDES];
		for (int k = 0; k < SIDES; k++) {
			ring[k] = new Vector3f(span.start()[k]).lerp(span.end()[k], part);
		}
		return ring;
	}

	/** The section's corners around {@code centre}, square to {@code tangent}, with {@code unitSide} as its side. */
	private static Vector3f[] ring(Vector3f centre, Vector3f tangent, Vector3f unitSide) {
		Vector3f side = new Vector3f(unitSide).mul(HALF_WIDTH);
		Vector3f up = new Vector3f(side).cross(tangent).normalize(HALF_WIDTH);
		Vector3f[] corners = new Vector3f[SIDES];
		for (int k = 0; k < SIDES; k++) {
			corners[k] = new Vector3f(centre).fma(CORNERS[k][0], side).fma(CORNERS[k][1], up);
		}
		return corners;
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
				.sub(centre(start)).normalize();
		float u0 = (side + 1) * TEXEL;
		float u1 = u0 + TEXEL;
		Paint atStart = new Paint(shade[0], shade[2], normal);
		Paint atEnd = new Paint(shade[1], shade[2], normal);
		vertex(pose, buffer, start[side], u0, span.from() * TEXEL, atStart);
		vertex(pose, buffer, end[side], u0, span.to() * TEXEL, atEnd);
		vertex(pose, buffer, end[next], u1, span.to() * TEXEL, atEnd);
		vertex(pose, buffer, start[next], u1, span.from() * TEXEL, atStart);
	}

	private static Vector3f centre(Vector3f[] ring) {
		return new Vector3f(ring[0]).add(ring[2]).mul(0.5F);
	}

	/**
	 * One part of a plug.
	 *
	 * @param centre its centre, relative to the pose's origin
	 * @param half its half sizes
	 * @param out the way out of the device's back
	 * @param paint its light and tint
	 * @param across where the texture keeps a side whose width runs across the plug
	 * @param along where the texture keeps a side whose width runs along it
	 * @param end where the texture keeps its outer end
	 */
	private record Box(Vector3f centre, Vector3f half, Direction out, Paint paint, int[] across, int[] along,
			int[] end) {
	}

	/** One face of {@code box}, counter-clockwise seen from outside, one texel per pixel. */
	private static void boxFace(PoseStack.Pose pose, VertexConsumer buffer, Box box, Direction face) {
		Vector3f normal = new Vector3f(face.getStepX(), face.getStepY(), face.getStepZ());
		Vector3f u = face.getAxis() == Direction.Axis.Y ? new Vector3f(1, 0, 0) : new Vector3f(0, 1, 0);
		boolean uAlong = face.getAxis() != Direction.Axis.Y && box.out().getAxis() == Direction.Axis.Y
				|| face.getAxis() == Direction.Axis.Y && box.out().getAxis() == Direction.Axis.X;
		Vector3f v = new Vector3f(normal).cross(u);
		Vector3f middle = new Vector3f(normal).mul(box.half()).add(box.centre());
		u.mul(box.half());
		v.mul(box.half());
		int[] region = face.getAxis() == box.out().getAxis() ? box.end() : uAlong ? box.along() : box.across();
		Paint paint = new Paint(box.paint().light(), box.paint().color(), normal);
		float[][] spots = {{-1, -1}, {1, -1}, {1, 1}, {-1, 1}};
		for (float[] spot : spots) {
			Vector3f corner = new Vector3f(middle).fma(spot[0], u).fma(spot[1], v);
			vertex(pose, buffer, corner, (region[0] + (spot[0] + 1) / 2 * region[2]) * TEXEL,
					(region[1] + (1 - spot[1]) / 2 * region[3]) * TEXEL, paint);
		}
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
		return new Vector3f((float) (point.x() - origin.x()), (float) (point.y() - origin.y()),
				(float) (point.z() - origin.z()));
	}
}
