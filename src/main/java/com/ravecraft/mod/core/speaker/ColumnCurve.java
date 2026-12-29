package com.ravecraft.mod.core.speaker;

import java.util.ArrayList;
import java.util.List;

import com.ravecraft.mod.core.Pixels;
import com.ravecraft.mod.core.geometry.Vec;

/**
 * The curve of a line array, from the place of each speaker alone. A speaker holds two modules, each drawn straight at
 * y 4..12 and z 1.5..14, then turned about the centre of the cell and moved so that the front edges of neighbours meet.
 *
 * <p>All lengths are in pixels, in the frame of a speaker facing north whose cell spans 0..16; its back is +z.
 */
public final class ColumnCurve {
	private static final List<Integer> AIMS_DEG = List.of(0, 0, 1, 2, 4, 6, 9, 12, 16);

	private static final double CENTRE = 8;
	/**
	 * How far from the centre of its block a click may land, on each axis, in pixels: one block. The server drops a
	 * click any farther.
	 */
	private static final double CLICK_REACH = Pixels.PER_BLOCK;
	private static final double MODULE_BOTTOM = 4;
	private static final double MODULE_TOP = 12;
	private static final double FRONT = 2;
	private static final double CASE_FRONT = 1.5;
	private static final double CASE_BACK = 14;
	private static final double HALF_HEIGHT = (MODULE_TOP - MODULE_BOTTOM) / 2;
	private static final double HALF_DEPTH = (CASE_BACK - CASE_FRONT) / 2;
	private static final double LEFT_SOCKET_X = 5.5;
	private static final double RIGHT_SOCKET_X = 10.5;

	private static final List<Pose> POSES = poses();

	private ColumnCurve() {
	}

	/**
	 * How far a drawn module moves, after turning by {@code -aimDeg} about x at the centre of the cell.
	 *
	 * @param up the move upwards, in pixels
	 * @param back the move towards the back, in pixels
	 * @param aimDeg the angle downwards, in degrees
	 */
	public record Pose(double up, double back, int aimDeg) {
	}

	/**
	 * The straight box of a module, centred on the drawn one, in pixels.
	 *
	 * @param minY the bottom
	 * @param maxY the top
	 * @param minZ the front
	 * @param maxZ the back
	 */
	public record Box(double minY, double maxY, double minZ, double maxZ) {
	}

	/**
	 * The angle a speaker aims at.
	 *
	 * @param place its place, 0 on the ground, 1 to {@link ColumnRules#MAX_BLOCKS} hanging
	 * @return the angle downwards, in degrees
	 */
	public static int aimDeg(int place) {
		return AIMS_DEG.get(place);
	}

	/**
	 * Where a module of a speaker sits.
	 *
	 * @param place the place of the speaker
	 * @param upper whether it is the upper of its two modules
	 * @return its pose
	 */
	public static Pose pose(int place, boolean upper) {
		return POSES.get(2 * place + (upper ? 0 : 1));
	}

	/**
	 * The hitbox of a module.
	 *
	 * @param place the place of the speaker
	 * @param upper whether it is the upper of its two modules
	 * @return its box
	 */
	public static Box box(int place, boolean upper) {
		Point centre = posed(CENTRE, (CASE_FRONT + CASE_BACK) / 2, pose(place, upper));
		return new Box(centre.y() - HALF_HEIGHT, centre.y() + HALF_HEIGHT,
				centre.z() - HALF_DEPTH, centre.z() + HALF_DEPTH);
	}

	/**
	 * The part of a module's hitbox that can be clicked: its box, cut where the server would drop the click.
	 *
	 * @param place the place of the speaker
	 * @param upper whether it is the upper of its two modules
	 * @return its box, within a block of the centre of the cell
	 */
	public static Box outline(int place, boolean upper) {
		Box box = box(place, upper);
		return new Box(clickable(box.minY()), clickable(box.maxY()), clickable(box.minZ()), clickable(box.maxZ()));
	}

	/**
	 * Where a socket is clicked: at the socket, brought back within the outline's limit.
	 *
	 * @param place the place of the speaker
	 * @param socket 0 or 1
	 * @return the point, in pixels
	 */
	public static Vec clickedSocket(int place, int socket) {
		Vec spot = socket(place, socket);
		return new Vec(spot.x(), clickable(spot.y()), clickable(spot.z()));
	}

	private static double clickable(double pixels) {
		return Math.clamp(pixels, CENTRE - CLICK_REACH, CENTRE + CLICK_REACH);
	}

	/**
	 * Where a socket is: on the back of the lower module, at mid-height.
	 *
	 * @param place the place of the speaker
	 * @param socket 0 or 1
	 * @return the point, in pixels
	 */
	public static Vec socket(int place, int socket) {
		Point point = posed(CENTRE, CASE_BACK, pose(place, false));
		return new Vec(socket == 0 ? LEFT_SOCKET_X : RIGHT_SOCKET_X, point.y(), point.z());
	}

	/** Two poses per place, upper then lower. Place 0 is level, like place 1; each other hangs from the one before. */
	private static List<Pose> poses() {
		Point top = new Point(Pixels.PER_BLOCK, FRONT);
		List<Pose> poses = new ArrayList<>();
		hangBlock(poses, top, aimDeg(ColumnRules.GROUND));
		Point hook = top;
		for (int place = 1; place <= ColumnRules.MAX_BLOCKS; place++) {
			Point foot = hangBlock(poses, hook, aimDeg(place));
			hook = new Point(foot.y() + Pixels.PER_BLOCK, foot.z());
		}
		return List.copyOf(poses);
	}

	/** Adds the two poses of a speaker hanging from the hook, and returns the front bottom edge of the lower one. */
	private static Point hangBlock(List<Pose> poses, Point hook, int aimDeg) {
		Point edge = hook;
		for (int module = 0; module < 2; module++) {
			Pose pose = hung(edge, aimDeg);
			poses.add(pose);
			edge = posed(MODULE_BOTTOM, FRONT, pose);
		}
		return edge;
	}

	/** The pose whose front top edge is at the hook. */
	private static Pose hung(Point hook, int aimDeg) {
		Point edge = posed(MODULE_TOP, FRONT, new Pose(0, 0, aimDeg));
		return new Pose(hook.y() - edge.y(), hook.z() - edge.z(), aimDeg);
	}

	private static Point posed(double y, double z, Pose pose) {
		double turn = Math.toRadians(-pose.aimDeg());
		double cos = Math.cos(turn);
		double sin = Math.sin(turn);
		double dy = y - CENTRE;
		double dz = z - CENTRE;
		return new Point(CENTRE + dy * cos - dz * sin + pose.up(), CENTRE + dy * sin + dz * cos + pose.back());
	}

	/** A point of the side view. */
	private record Point(double y, double z) {
	}
}
