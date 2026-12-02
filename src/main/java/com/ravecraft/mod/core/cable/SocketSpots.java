package com.ravecraft.mod.core.cable;

import com.ravecraft.mod.core.acoustics.Vec;
import com.ravecraft.mod.core.speaker.SpeakerKind;
import java.util.OptionalInt;

/** Where the two sockets of each device are, to the pixel. */
public final class SocketSpots {
	private static final double PIXELS = 16;
	private static final double AIM_RADIUS = 2.5 / PIXELS;
	private static final Spots PLAYER = new Spots(4.5, 11.5, 2.5, 15);
	private static final Spots RUBBER_TOP = new Spots(5.5, 10.5, 7.5, 14);
	private static final Spots RUBBER_SUB = new Spots(5.5, 10.5, 7.5, 16);
	private static final Spots MOLDED_TOP = new Spots(5.5, 10.5, 7.5, 14);
	private static final Spots MOLDED_SUB = new Spots(5.5, 10.5, 9.5, 16);

	private SocketSpots() {
	}

	/** The sockets of a speaker; only the PA speakers have some. */
	private static Spots speaker(SpeakerKind kind) {
		return switch (kind) {
			case RUBBER_TOP -> RUBBER_TOP;
			case RUBBER_SUB -> RUBBER_SUB;
			case MOLDED_TOP -> MOLDED_TOP;
			case MOLDED_SUB -> MOLDED_SUB;
			case PORTABLE, PARTY -> throw new IllegalArgumentException("A " + kind + " speaker has no sockets");
		};
	}

	/** The sockets of a device facing north, in pixels: {@code x0} is socket 0, {@code x1} socket 1. */
	private record Spots(double x0, double x1, double y, double z) {
	}

	/**
	 * Where a socket is in the world.
	 *
	 * @param device the device, which must have sockets
	 * @param pos its block
	 * @param socket the socket number
	 * @return the centre of the socket
	 */
	public static Vec of(Device device, DevicePos pos, int socket) {
		Spots spots = device.kind().map(SocketSpots::speaker).orElse(PLAYER);
		double x = socket == 0 ? spots.x0 : spots.x1;
		return turned(device.facing(), pos, x, spots);
	}

	/** The point {@code x} pixels along the back of a device looking towards {@code facing}. */
	private static Vec turned(Facing4 facing, DevicePos pos, double x, Spots spots) {
		double z = spots.z;
		double y = pos.y() + spots.y / PIXELS;
		return switch (facing) {
			case NORTH -> new Vec(pos.x() + x / PIXELS, y, pos.z() + z / PIXELS);
			case EAST -> new Vec(pos.x() + (PIXELS - z) / PIXELS, y, pos.z() + x / PIXELS);
			case SOUTH -> new Vec(pos.x() + (PIXELS - x) / PIXELS, y, pos.z() + (PIXELS - z) / PIXELS);
			case WEST -> new Vec(pos.x() + z / PIXELS, y, pos.z() + (PIXELS - x) / PIXELS);
		};
	}

	/**
	 * The socket a click lands on.
	 *
	 * @param device the clicked device
	 * @param pos its block
	 * @param hit the clicked point
	 * @return the socket under that point, or nothing when the click is beside both
	 */
	public static OptionalInt aimed(Device device, DevicePos pos, Vec hit) {
		double first = distance(of(device, pos, 0), hit);
		double second = distance(of(device, pos, 1), hit);
		if (Math.min(first, second) > AIM_RADIUS) {
			return OptionalInt.empty();
		}
		return OptionalInt.of(first <= second ? 0 : 1);
	}

	/** The straight distance between {@code a} and {@code b}. */
	static double distance(Vec a, Vec b) {
		return Math.sqrt(square(a.x() - b.x()) + square(a.y() - b.y()) + square(a.z() - b.z()));
	}

	private static double square(double value) {
		return value * value;
	}
}
