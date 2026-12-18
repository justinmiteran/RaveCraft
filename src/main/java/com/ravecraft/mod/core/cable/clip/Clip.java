package com.ravecraft.mod.core.cable.clip;

import com.ravecraft.mod.core.Pixels;
import com.ravecraft.mod.core.acoustics.Vec;
import com.ravecraft.mod.core.cable.device.DevicePos;
import java.util.List;
import java.util.OptionalInt;

/**
 * A clip holding a cable against a block.
 *
 * @param host the block the clip is fixed to
 * @param face the face of that block it sits on
 * @param spot where the cable passes, in the world
 */
public record Clip(DevicePos host, ClipFace face, Vec spot) {
	/** The grid a clip snaps to inside its face: one pixel. */
	private static final int GRID = Pixels.PER_BLOCK;
	/** How far the cable passes off the face: 1 px. */
	private static final double OFFSET = Pixels.ONE;

	/**
	 * A clip fixed where a block face was clicked: the point is snapped to the pixel grid within the face, then moved
	 * out of it by one pixel.
	 *
	 * @param host the block clicked
	 * @param face the face clicked
	 * @param hit the clicked point, in the world
	 * @return the clip
	 */
	public static Clip on(DevicePos host, ClipFace face, Vec hit) {
		Vec n = face.normal();
		Vec spot = new Vec(axis(host.x(), n.x(), hit.x()), axis(host.y(), n.y(), hit.y()),
				axis(host.z(), n.z(), hit.z()));
		return new Clip(host, face, spot);
	}

	/**
	 * The block cell the clip sits in: the one just off the face that holds it, which a block may then not fill.
	 *
	 * @return the cell
	 */
	public DevicePos cell() {
		Vec n = face.normal();
		return new DevicePos(host.x() + (int) n.x(), host.y() + (int) n.y(), host.z() + (int) n.z());
	}

	/**
	 * Whether the clip is fixed to that face of that block.
	 *
	 * @param block the block
	 * @param side the face of that block
	 * @return true when both match
	 */
	public boolean sitsOn(DevicePos block, ClipFace side) {
		return host.equals(block) && face == side;
	}

	/**
	 * The clip of a list that a click aims at: of that block and face, within {@link ClipHit#REACH}, the nearest.
	 *
	 * @param clips the clips, from a cable's socket
	 * @param block the block aimed at
	 * @param side the face aimed at
	 * @param hit the aimed point
	 * @return the index of the clip aimed at, or nothing
	 */
	public static OptionalInt aimed(List<Clip> clips, DevicePos block, ClipFace side, Vec hit) {
		OptionalInt best = OptionalInt.empty();
		double distance = ClipHit.REACH;
		for (int i = 0; i < clips.size(); i++) {
			Clip clip = clips.get(i);
			double d = clip.spot.distance(hit);
			if (clip.sitsOn(block, side) && d <= distance) {
				distance = d;
				best = OptionalInt.of(i);
			}
		}
		return best;
	}

	/** One coordinate of the spot: on the face's axis, just off the face; on the others, snapped. */
	private static double axis(int block, double normal, double hit) {
		if (normal == 0) {
			return Math.round(hit * GRID) / (double) GRID;
		}
		return block + (normal > 0 ? 1 : 0) + normal * OFFSET;
	}
}
