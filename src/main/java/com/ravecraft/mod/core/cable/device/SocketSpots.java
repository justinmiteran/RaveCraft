package com.ravecraft.mod.core.cable.device;

import com.ravecraft.mod.core.Pixels;
import com.ravecraft.mod.core.geometry.Vec;
import com.ravecraft.mod.core.speaker.ColumnCurve;
import com.ravecraft.mod.core.speaker.SpeakerKind;
import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;
import java.util.OptionalInt;

/** Where the sockets of each device are, to the pixel. */
public final class SocketSpots {
	private static final double AIM_RADIUS = Pixels.of(2.5);
	// Socket 0, the left output, is on the left seen from the front: on the east of a player facing north.
	private static final Spots PLAYER = new Spots(11.5, 4.5, 2.5, 15);
	private static final Spots RUBBER_TOP = new Spots(5.5, 10.5, 7.5, 14);
	private static final Spots RUBBER_SUB = new Spots(5.5, 10.5, 7.5, 16);
	private static final Spots MOLDED_TOP = new Spots(5.5, 10.5, 7.5, 14);
	private static final Spots MOLDED_SUB = new Spots(5.5, 10.5, 9.5, 16);
	private static final Spots FESTIVAL_SUB = new Spots(5.5, 10.5, 7.5, 15);
	// The two wide rave speakers, on each side of the line between their two blocks: the second one is west of the main.
	private static final Spots RAVE_SUB = new Spots(-2.5, 2.5, 7.5, 16);
	private static final Spots RAVE_MID = new Spots(5.5, 10.5, 7.5, 14);
	private static final Spots RAVE_HIGH = new Spots(-2.5, 2.5, 3.5, 11);

	private static final Spots BOOKSHELF = new Spots(10, 6, 4, 13);
	private static final Spots TOWER = new Spots(10, 6, 6, 12.5);
	private static final Spots HOME_SUB = new Spots(10.5, 5.5, 4.5, 14.5);
	// Both amps: inputs A, B, then outputs A, B. Each B sits west of its A, so that seen from the front A is on the left
	// like the left output of the player, and cables from a player do not cross.
	private static final double[] AMP_X = {5.5, 1.5, 14.5, 10.5};
	// The festival amp, on the same four columns: inputs A to D on the top row, each output on the low row under its
	// input; each B (D) west of its A (C).
	private static final double[] FESTIVAL_AMP_X = {5.5, 1.5, 14.5, 10.5};
	private static final int FESTIVAL_INPUTS = 4;
	private static final double AMP_Y = 3.5;
	private static final double AMP_Z = 15;
	// A processor, on the amps' columns: inputs A and B on the top row, over outputs 3 and 4, then outputs 1 to 4 on the
	// low row from the east, so that seen from the front A and output 1 come first.
	private static final double[] PROCESSOR_X = {5.5, 1.5, 14.5, 10.5, 5.5, 1.5};
	private static final double PROCESSOR_IN_Y = 5.5;
	private static final double PROCESSOR_OUT_Y = 2.5;
	private static final int PROCESSOR_INPUTS = 2;
	// A splitter, as on its back: its input in the middle of the top row, over outputs 1 to 4 on the low row from the east,
	// so that seen from the front output 1 comes first.
	private static final double[] SPLITTER_X = {7.5, 14.5, 10.5, 5.5, 1.5};
	// A mixer block, by socket: voie 1 L and R, voie 2 L and R, Aux, Master L and R, Matrix L and R. As on the player, each L
	// sits east of its R, on the left seen from the front; the Master outputs take the place of voie 2. The voies and the
	// Master are on the top row, the Aux and the Matrix on the low one.
	private static final double[] MIXER_X = {13.5, 10.5, 5.5, 2.5, 11.5, 5.5, 2.5, 5.5, 2.5};
	private static final double MIXER_LOW_Y = 2.5;
	private static final double ANALOG_TOP_Y = 6.5;
	private static final double DIGITAL_TOP_Y = 8.5;
	private static final double MIXER_Z = 15;

	private static final Map<SpeakerKind, Spots> SPEAKERS = speakers();

	private SocketSpots() {
	}

	/** The sockets of a speaker whose sockets do not move, for the speakers that have cable sockets. */
	private static Spots speaker(SpeakerKind kind) {
		Spots spots = SPEAKERS.get(kind);
		if (spots == null) {
			throw new IllegalArgumentException("A " + kind + " speaker has no sockets");
		}
		return spots;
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
		return switch (device) {
			case Device.Amplifier amp -> amp.model().pairs() > 1 ? turned(device.facing(), pos,
					FESTIVAL_AMP_X[socket % FESTIVAL_INPUTS], socket < FESTIVAL_INPUTS ? PROCESSOR_IN_Y : PROCESSOR_OUT_Y, AMP_Z)
					: turned(device.facing(), pos, AMP_X[socket], AMP_Y, AMP_Z);
			case Device.Processor _ -> turned(device.facing(), pos, PROCESSOR_X[socket],
					socket < PROCESSOR_INPUTS ? PROCESSOR_IN_Y : PROCESSOR_OUT_Y, AMP_Z);
			case Device.Splitter _ -> turned(device.facing(), pos, SPLITTER_X[socket],
					socket == 0 ? PROCESSOR_IN_Y : PROCESSOR_OUT_Y, AMP_Z);
			case Device.Mixer mixer -> turned(device.facing(), pos, MIXER_X[socket], mixerY(mixer.model(), socket), MIXER_Z);
			case Device.Speaker speaker -> speakerSocket(speaker, pos, socket);
			case Device.MediaPlayer _ -> twoSockets(PLAYER, device.facing(), pos, socket);
		};
	}

	/** Where socket 0 or 1 of a speaker is; a line array's follow the curve of its column. */
	private static Vec speakerSocket(Device.Speaker speaker, DevicePos pos, int socket) {
		if (speaker.model() != SpeakerKind.LINE_ARRAY) {
			return twoSockets(speaker(speaker.model()), speaker.facing(), pos, socket);
		}
		return turned(speaker.facing(), pos, ColumnCurve.socket(speaker.place(), socket));
	}

	/** Where a click on a socket lands: on the socket, or as near as the outline of a line array speaker lets it. */
	private static Vec clicked(Device device, DevicePos pos, int socket) {
		return device instanceof Device.Speaker speaker && speaker.model() == SpeakerKind.LINE_ARRAY
				? turned(speaker.facing(), pos, ColumnCurve.clickedSocket(speaker.place(), socket)) : of(device, pos, socket);
	}

	/** Where socket 0 or 1 of a speaker or a player is. */
	private static Vec twoSockets(Spots spots, Facing4 facing, DevicePos pos, int socket) {
		double x = socket == 0 ? spots.x0 : spots.x1;
		return turned(facing, pos, x, spots.y, spots.z);
	}

	/** How high a mixer socket sits, in pixels. */
	private static double mixerY(MixerModel model, int socket) {
		Port port = model.plan().role(socket).port();
		if (port != Port.VOIE_IN && port != Port.MASTER_OUT) {
			return MIXER_LOW_Y;
		}
		return switch (model) {
			case ANALOG -> ANALOG_TOP_Y;
			case DIGITAL -> DIGITAL_TOP_Y;
		};
	}

	/**
	 * Where an amplifier socket sits among the four, counted from the left seen from behind, as on its rear.
	 *
	 * @param socket the socket number
	 * @return its rank, 0 for the leftmost
	 */
	public static int ampRearRank(int socket) {
		return rank(AMP_X, socket);
	}

	/**
	 * Where a media player output sits among the two, counted from the left seen from behind.
	 *
	 * @param socket the socket number
	 * @return its rank, 0 for the leftmost
	 */
	public static int playerRearRank(int socket) {
		return rank(new double[] {PLAYER.x0, PLAYER.x1}, socket);
	}

	/** Seen from behind a device facing north, west is on the left: the rank is the number of sockets west of it. */
	private static int rank(double[] xs, int socket) {
		int rank = 0;
		for (double x : xs) {
			if (x < xs[socket]) {
				rank++;
			}
		}
		return rank;
	}

	private static Vec turned(Facing4 facing, DevicePos pos, Vec spot) {
		return turned(facing, pos, spot.x(), spot.y(), spot.z());
	}

	/** The point {@code x} pixels along the back of a device looking towards {@code facing}, {@code y} pixels up. */
	private static Vec turned(Facing4 facing, DevicePos pos, double x, double height, double z) {
		double y = pos.y() + Pixels.of(height);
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
	 * @param master for a mixer block, whether it is the Master of its table; ignored for any other device
	 * @return the socket under that point, or nothing when the click is beside them all
	 */
	public static OptionalInt aimed(Device device, DevicePos pos, Vec hit, boolean master) {
		OptionalInt nearest = OptionalInt.empty();
		for (int socket = 0; socket < device.plan().size(); socket++) {
			boolean closer = nearest.isEmpty() || clicked(device, pos, socket).distance(hit) < clicked(device, pos, nearest.getAsInt()).distance(hit);
			if (closer && exists(device, socket, master)) {
				nearest = OptionalInt.of(socket);
			}
		}
		return nearest.isPresent() && clicked(device, pos, nearest.getAsInt()).distance(hit) <= AIM_RADIUS ? nearest : OptionalInt.empty();
	}

	/** Whether a socket is there to plug into: on a mixer, only the sockets its role gives it. */
	private static boolean exists(Device device, int socket, boolean master) {
		return !(device instanceof Device.Mixer mixer) || mixer.model().active(socket, master);
	}

	/** The sockets of every speaker whose sockets do not move. */
	private static Map<SpeakerKind, Spots> speakers() {
		Map<SpeakerKind, Spots> speakers = new EnumMap<>(SpeakerKind.class);
		speakers.put(SpeakerKind.RUBBER_TOP, RUBBER_TOP);
		speakers.put(SpeakerKind.RUBBER_SUB, RUBBER_SUB);
		speakers.put(SpeakerKind.MOLDED_TOP, MOLDED_TOP);
		speakers.put(SpeakerKind.MOLDED_SUB, MOLDED_SUB);
		speakers.put(SpeakerKind.FESTIVAL_SUB, FESTIVAL_SUB);
		speakers.put(SpeakerKind.RAVE_SUB, RAVE_SUB);
		speakers.put(SpeakerKind.RAVE_MID, RAVE_MID);
		speakers.put(SpeakerKind.RAVE_HIGH, RAVE_HIGH);
		speakers.put(SpeakerKind.BOOKSHELF, BOOKSHELF);
		speakers.put(SpeakerKind.TOWER, TOWER);
		speakers.put(SpeakerKind.HOME_SUB, HOME_SUB);
		return Collections.unmodifiableMap(speakers);
	}
}
