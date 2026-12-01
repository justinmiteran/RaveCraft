package com.ravecraft.mod.core.cable;

import com.ravecraft.mod.core.Pixels;
import com.ravecraft.mod.core.acoustics.Vec;
import com.ravecraft.mod.core.speaker.SpeakerKind;
import java.util.EnumMap;
import java.util.Map;
import java.util.OptionalInt;

/** Where the two sockets of each device are, to the pixel. */
public final class SocketSpots {
	private static final double AIM_RADIUS = Pixels.of(2.5);
	private static final Spots PLAYER = new Spots(4.5, 11.5, 2.5, 15);
	private static final Map<SpeakerKind, Spots> SPEAKERS = new EnumMap<>(Map.of(
			SpeakerKind.RUBBER_TOP, new Spots(5.5, 10.5, 7.5, 14),
			SpeakerKind.RUBBER_SUB, new Spots(5.5, 10.5, 7.5, 16),
			SpeakerKind.MOLDED_TOP, new Spots(5.5, 10.5, 7.5, 14),
			SpeakerKind.MOLDED_SUB, new Spots(5.5, 10.5, 9.5, 16)));

	private SocketSpots() {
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
		Spots spots = device.kind().map(SPEAKERS::get).orElse(PLAYER);
		double x = socket == 0 ? spots.x0 : spots.x1;
		return turned(device.facing(), pos, x, spots);
	}

	/** The point {@code x} pixels along the back of a device looking towards {@code facing}. */
	private static Vec turned(Facing4 facing, DevicePos pos, double x, Spots spots) {
		double z = spots.z;
		double y = pos.y() + Pixels.of(spots.y);
		return switch (facing) {
			case NORTH -> new Vec(pos.x() + Pixels.of(x), y, pos.z() + Pixels.of(z));
			case EAST -> new Vec(pos.x() + Pixels.of(Pixels.PER_BLOCK - z), y, pos.z() + Pixels.of(x));
			case SOUTH -> new Vec(pos.x() + Pixels.of(Pixels.PER_BLOCK - x), y, pos.z() + Pixels.of(Pixels.PER_BLOCK - z));
			case WEST -> new Vec(pos.x() + Pixels.of(z), y, pos.z() + Pixels.of(Pixels.PER_BLOCK - x));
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
