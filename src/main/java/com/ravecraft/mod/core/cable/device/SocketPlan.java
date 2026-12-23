package com.ravecraft.mod.core.cable.device;

import java.util.ArrayList;
import java.util.List;
import java.util.OptionalInt;
import java.util.stream.IntStream;

/**
 * The sockets of a kind of device, by number: what each one does. The numbers are what the world saves and the
 * network sends; the plan is the one place that says what they mean.
 *
 * @param roles the role of each socket, by number
 */
public record SocketPlan(List<SocketRole> roles) {
	/** The media player: its left, then its right output. */
	public static final SocketPlan PLAYER = new SocketPlan(pair(Port.PLAYER_OUT, 0));
	/** A speaker: two linked sockets, left then right. */
	public static final SocketPlan SPEAKER = new SocketPlan(pair(Port.SPEAKER_LINK, 0));
	/** A two-channel amplifier: inputs A and B, then outputs A and B. */
	public static final SocketPlan AMPLIFIER = amplifier(2);
	/** A system processor: inputs A and B as a pair, then outputs 1 to 4. */
	public static final SocketPlan PROCESSOR = new SocketPlan(List.of(new SocketRole(Port.PROCESSOR_IN, 0, Side.LEFT),
			new SocketRole(Port.PROCESSOR_IN, 0, Side.RIGHT), mono(Port.PROCESSOR_OUT, 0), mono(Port.PROCESSOR_OUT, 1),
			mono(Port.PROCESSOR_OUT, 2), mono(Port.PROCESSOR_OUT, 3)));

	/** A line splitter: its input, then outputs 1 to 4. */
	public static final SocketPlan SPLITTER = new SocketPlan(List.of(mono(Port.SPLITTER_IN, 0), mono(Port.SPLITTER_OUT, 0),
			mono(Port.SPLITTER_OUT, 1), mono(Port.SPLITTER_OUT, 2), mono(Port.SPLITTER_OUT, 3)));

	/** Keeps an immutable copy of the roles. */
	public SocketPlan {
		roles = List.copyOf(roles);
	}

	/**
	 * The plan of an amplifier: its inputs, then its outputs, one per channel.
	 *
	 * @param channels its channels
	 * @return the plan
	 */
	public static SocketPlan amplifier(int channels) {
		List<SocketRole> roles = new ArrayList<>();
		for (int channel = 0; channel < channels; channel++) {
			roles.add(mono(Port.AMP_IN, channel));
		}
		for (int channel = 0; channel < channels; channel++) {
			roles.add(mono(Port.AMP_OUT, channel));
		}
		return new SocketPlan(roles);
	}

	/**
	 * The plan of a mixer block: its voie inputs by pairs, its Aux, the Master pair, then its Matrix pairs.
	 *
	 * @param voies its voies
	 * @param auxes its Aux
	 * @param matrices its Matrix outputs
	 * @return the plan
	 */
	public static SocketPlan mixer(int voies, int auxes, int matrices) {
		List<SocketRole> roles = new ArrayList<>();
		for (int voie = 0; voie < voies; voie++) {
			roles.addAll(pair(Port.VOIE_IN, voie));
		}
		for (int aux = 0; aux < auxes; aux++) {
			roles.add(mono(Port.AUX_OUT, aux));
		}
		roles.addAll(pair(Port.MASTER_OUT, 0));
		for (int matrix = 0; matrix < matrices; matrix++) {
			roles.addAll(pair(Port.MATRIX_OUT, matrix));
		}
		return new SocketPlan(roles);
	}

	/**
	 * How many sockets the device has.
	 *
	 * @return the count
	 */
	public int size() {
		return roles.size();
	}

	/**
	 * What socket {@code socket} does.
	 *
	 * @param socket the socket number
	 * @return its role
	 * @throws IllegalArgumentException when the device has no such socket
	 */
	public SocketRole role(int socket) {
		if (socket < 0 || socket >= roles.size()) {
			throw new IllegalArgumentException("No socket " + socket + " in " + this);
		}
		return roles.get(socket);
	}

	/**
	 * The socket that has a role.
	 *
	 * @param port what it is for
	 * @param number its channel, voie, Aux or Matrix number
	 * @param side its side
	 * @return its number
	 * @throws IllegalArgumentException when no socket has that role
	 */
	public int socket(Port port, int number, Side side) {
		int found = roles.indexOf(new SocketRole(port, number, side));
		if (found < 0) {
			throw new IllegalArgumentException("No " + port + " " + number + " " + side + " in " + this);
		}
		return found;
	}

	/**
	 * The sockets of a port, in order.
	 *
	 * @param port what they are for
	 * @return their numbers
	 */
	public List<Integer> sockets(Port port) {
		return IntStream.range(0, roles.size()).filter(socket -> roles.get(socket).port() == port).boxed().toList();
	}

	/**
	 * The other socket of the pair {@code socket} belongs to: the other side of a stereo pair, or the other linked
	 * socket of a speaker.
	 *
	 * @param socket the socket number
	 * @return the other socket, or empty for a mono socket
	 */
	public OptionalInt partner(int socket) {
		SocketRole role = role(socket);
		return switch (role.side()) {
			case LEFT -> OptionalInt.of(socket(role.port(), role.number(), Side.RIGHT));
			case RIGHT -> OptionalInt.of(socket(role.port(), role.number(), Side.LEFT));
			case NONE -> OptionalInt.empty();
		};
	}

	private static List<SocketRole> pair(Port port, int number) {
		return List.of(new SocketRole(port, number, Side.LEFT), new SocketRole(port, number, Side.RIGHT));
	}

	private static SocketRole mono(Port port, int number) {
		return new SocketRole(port, number, Side.NONE);
	}
}
