package com.ravecraft.mod.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.ravecraft.mod.core.acoustics.Vec;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.core.Direction;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/**
 * Draws a cable's plug, as wide as its socket and 2 pixels deep: a body of the cable's colour against the device, then a copper
 * tip with its pin hole, from the cable's texture (see {@link CableMesh}); and says where the cable leaves it.
 */
public final class CablePlug {
	/** The depth of each of the plug's two parts, its body and its tip. */
	private static final float PART_DEPTH = CableMesh.PIXEL;
	/** How far the plug sticks out of its socket: its body and its tip. */
	private static final double PLUG_LENGTH = 2 * PART_DEPTH;
	/** Where the texture keeps each face of the plug, in texels: x, y, width, height. */
	private static final int[] TIP_END = {0, 8, 3, 3};
	private static final int[] TIP_ACROSS = {4, 8, 3, 1};
	private static final int[] TIP_ALONG = {8, 8, 1, 3};
	private static final int[] BODY_ACROSS = {1, 2, 3, 1};
	private static final int[] BODY_ALONG = {6, 1, 1, 3};

	private CablePlug() {
	}

	/**
	 * Submits a plug at a socket, sticking out of the device's back: its body in the cable's colour, then its copper tip.
	 *
	 * @param poseStack the pose, whose origin is {@code origin}
	 * @param collector where to submit
	 * @param socket the centre of the socket, in the world
	 * @param back the way out of the device's back and the socket's width
	 * @param paint the light at the socket and the cable's colour as 0xRRGGBB
	 * @param origin the world position of the pose's origin
	 */
	public static void submit(PoseStack poseStack, SubmitNodeCollector collector, Vec socket, Back back,
			CableMesh.Paint paint, Vec origin) {
		Direction out = back.out();
		int width = back.width();
		Vector3f half = new Vector3f(width * CableMesh.PIXEL / 2).setComponent(out.getAxis().ordinal(), PART_DEPTH / 2);
		Box body = new Box(along(CableMesh.local(socket, origin), out, PART_DEPTH / 2), half, out, paint,
				sized(BODY_ACROSS, width), sized(BODY_ALONG, width), sized(BODY_ACROSS, width));
		Box tip = new Box(along(CableMesh.local(socket, origin), out, PART_DEPTH * 3 / 2), half, out,
				new CableMesh.Paint(paint.light(), CableMesh.WHITE, paint.normal()), sized(TIP_ACROSS, width),
				sized(TIP_ALONG, width), sized(TIP_END, width));
		collector.submitCustomGeometry(poseStack, CableMesh.renderType(), (pose, buffer) -> {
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
	public static CableMesh.Paint paint(int light, int color) {
		return new CableMesh.Paint(light, color, new Vector3f());
	}

	/**
	 * Where a cable leaves its plug: the end of the plug's tip, or the socket itself when the device has no back.
	 *
	 * @param socket the centre of the socket, in the world
	 * @param out the way out of the device's back, or null when unknown
	 * @return the start of the cable, in the world
	 */
	public static Vec tip(Vec socket, @Nullable Direction out) {
		if (out == null) {
			return socket;
		}
		return new Vec(socket.x() + out.getStepX() * PLUG_LENGTH, socket.y() + out.getStepY() * PLUG_LENGTH,
				socket.z() + out.getStepZ() * PLUG_LENGTH);
	}

	/**
	 * A cable's points with its plugged ends drawn from inside their plugs: the curve starts at a plug's tip, so that
	 * it does not run along the device's back, and the cable goes on through the tip to the socket.
	 *
	 * @param from the socket at the curve's start
	 * @param fromOut the way out of its device's back, or null when unknown
	 * @param curve the curve, from tip to tip
	 * @param to the socket at the curve's end, if it is plugged
	 * @param toOut the way out of that device's back, or null when unknown
	 * @return the points to draw, from socket to socket where there are plugs
	 */
	public static List<Vec> throughPlugs(Vec from, @Nullable Direction fromOut, List<Vec> curve, Vec to,
			@Nullable Direction toOut) {
		List<Vec> points = new ArrayList<>(curve.size() + 2);
		if (fromOut != null) {
			points.add(from);
		}
		points.addAll(curve);
		if (toOut != null) {
			points.add(to);
		}
		return points;
	}

	/**
	 * The back of a device where a plug goes in.
	 *
	 * @param out the way out of the device's back
	 * @param width the socket's width and height, in pixels
	 */
	public record Back(Direction out, int width) {
	}

	/** A texture region drawn for a plug {@code width} pixels wide: its 3-texel sides cut down to {@code width}. */
	private static int[] sized(int[] region, int width) {
		return new int[] {region[0], region[1], Math.min(region[2], width), Math.min(region[3], width)};
	}

	private static Vector3f along(Vector3f from, Direction out, float distance) {
		return from.add(out.getStepX() * distance, out.getStepY() * distance, out.getStepZ() * distance);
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
	private record Box(Vector3f centre, Vector3f half, Direction out, CableMesh.Paint paint, int[] across, int[] along,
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
		CableMesh.Paint paint = new CableMesh.Paint(box.paint().light(), box.paint().color(), normal);
		float[][] spots = {{-1, -1}, {1, -1}, {1, 1}, {-1, 1}};
		for (float[] spot : spots) {
			Vector3f corner = new Vector3f(middle).fma(spot[0], u).fma(spot[1], v);
			CableMesh.vertex(pose, buffer, corner, (region[0] + (spot[0] + 1) / 2 * region[2]) * CableMesh.TEXEL,
					(region[1] + (1 - spot[1]) / 2 * region[3]) * CableMesh.TEXEL, paint);
		}
	}
}
