package com.ravecraft.mod.core.cable.shape;

import com.ravecraft.mod.core.Pixels;
import com.ravecraft.mod.core.geometry.Vec;

/** Where a cable leaves its plug: the end of the plug's tip, or just off the block the device's back is against. */
public final class PlugTip {
	/** How far a plug sticks out of its socket. */
	public static final double LENGTH = Pixels.of(2);
	/** How far past the start of the cable must be open: just under half its width, so that it may touch a wall. */
	private static final double ROOM = CableCurve.REST * 0.9;

	private PlugTip() {
	}

	/**
	 * The start of a cable. A plug longer than the room behind its device ends inside the block there; a cable starting
	 * there would be raised onto the top of that block, so it starts in front of it.
	 *
	 * @param socket the centre of the socket, in the world
	 * @param out the way out of the device's back, a unit vector
	 * @param ground the solid blocks around
	 * @return the end of the plug, or the farthest point before the block behind; just inside the device without any room
	 */
	public static Vec of(Vec socket, Vec out, CableCurve.Ground ground) {
		for (double length = LENGTH; length > -CableCurve.REST; length -= CableCurve.REST) {
			Vec probe = along(socket, out, length + ROOM);
			if (Double.isNaN(ground.top(probe.x(), probe.y(), probe.z()))) {
				return along(socket, out, length);
			}
		}
		return along(socket, out, -CableCurve.REST);
	}

	private static Vec along(Vec from, Vec way, double distance) {
		return new Vec(from.x() + way.x() * distance, from.y() + way.y() * distance, from.z() + way.z() * distance);
	}
}
