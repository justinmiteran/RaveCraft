package com.ravecraft.mod.core.cable;

import com.ravecraft.mod.core.Pixels;
import com.ravecraft.mod.core.acoustics.Vec;
import com.ravecraft.mod.core.speaker.SpeakerKind;
import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;
import java.util.OptionalInt;

/** Where the two sockets of each device are, to the pixel. */
public final class SocketSpots {
	private static final double AIM_RADIUS = Pixels.of(2.5);
	private static final int WIDE = 3;
	private static final int NARROW = 2;
	// Socket 0, the left output, is on the left seen from the front: on the east of a player facing north.
	private static final Spots PLAYER = new Spots(11.5, 4.5, 2.5, 15, WIDE);
	private static final Spots RUBBER_TOP = new Spots(5.5, 10.5, 7.5, 14, WIDE);
	private static final Spots RUBBER_SUB = new Spots(5.5, 10.5, 7.5, 16, WIDE);
	private static final Spots MOLDED_TOP = new Spots(5.5, 10.5, 7.5, 14, WIDE);
	private static final Spots MOLDED_SUB = new Spots(5.5, 10.5, 9.5, 16, WIDE);

	private static final Spots BOOKSHELF = new Spots(10, 6, 4, 13, NARROW);
	private static final Spots TOWER = new Spots(10, 6, 6, 12.5, NARROW);
	private static final Spots HOME_SUB = new Spots(10.5, 5.5, 4.5, 14.5, WIDE);

	private static final Map<SpeakerKind, Spots> SPEAKERS = speakers();

	private SocketSpots() {
	}

	/** The sockets of a speaker, for the speakers that have cable sockets. */
	private static Spots speaker(SpeakerKind kind) {
		Spots spots = SPEAKERS.get(kind);
		if (spots == null) {
			throw new IllegalArgumentException("A " + kind + " speaker has no sockets");
		}
		return spots;
	}

	/**
	 * The sockets of a device facing north, in pixels: {@code x0} is socket 0, {@code x1} socket 1, both {@code width}
	 * pixels wide and high.
	 */
	private record Spots(double x0, double x1, double y, double z, int width) {
	}

	/**
	 * How wide the sockets of a device are, so that a plug fills its socket.
	 *
	 * @param device the device, which must have sockets
	 * @return their width and height, in pixels
	 */
	public static int width(Device device) {
		return device.kind().map(SocketSpots::speaker).orElse(PLAYER).width;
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
		double first = of(device, pos, 0).distance(hit);
		double second = of(device, pos, 1).distance(hit);
		if (Math.min(first, second) > AIM_RADIUS) {
			return OptionalInt.empty();
		}
		return OptionalInt.of(first <= second ? 0 : 1);
	}

	/** The sockets of every speaker that has cable sockets. */
	private static Map<SpeakerKind, Spots> speakers() {
		Map<SpeakerKind, Spots> speakers = new EnumMap<>(SpeakerKind.class);
		speakers.put(SpeakerKind.RUBBER_TOP, RUBBER_TOP);
		speakers.put(SpeakerKind.RUBBER_SUB, RUBBER_SUB);
		speakers.put(SpeakerKind.MOLDED_TOP, MOLDED_TOP);
		speakers.put(SpeakerKind.MOLDED_SUB, MOLDED_SUB);
		speakers.put(SpeakerKind.BOOKSHELF, BOOKSHELF);
		speakers.put(SpeakerKind.TOWER, TOWER);
		speakers.put(SpeakerKind.HOME_SUB, HOME_SUB);
		return Collections.unmodifiableMap(speakers);
	}
}
