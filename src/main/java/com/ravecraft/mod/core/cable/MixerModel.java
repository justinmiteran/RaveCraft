package com.ravecraft.mod.core.cable;

/**
 * A model of mixer block, and how its sockets are numbered: the inputs of its voies (left then right of each), then its Aux
 * outputs, then the Master outputs left and right. The Master block of a table gives its last voie to the Master section.
 */
public enum MixerModel {
	/** The analog block: two stereo voies and one Aux. */
	ANALOG(2, 1);

	/** The sockets of a stereo pair. */
	private static final int PAIR = 2;

	private final int voies;
	private final int auxes;

	MixerModel(int voies, int auxes) {
		this.voies = voies;
		this.auxes = auxes;
	}

	/**
	 * How many stereo voies a block that is not the Master has.
	 *
	 * @return the count
	 */
	public int voies() {
		return voies;
	}

	/**
	 * How many voies a table of {@code blocks} blocks has: every block's, less the one the Master section takes.
	 *
	 * @param blocks the blocks of the table
	 * @return the count
	 */
	public int tableVoies(int blocks) {
		return blocks * voies - 1;
	}

	/**
	 * How many Aux outputs a block has.
	 *
	 * @return the count
	 */
	public int auxes() {
		return auxes;
	}

	/**
	 * How many sockets a block has, the Master ones included.
	 *
	 * @return the count
	 */
	public int sockets() {
		return voies * PAIR + auxes + PAIR;
	}

	/**
	 * The socket of an Aux output.
	 *
	 * @param aux the Aux, from 0
	 * @return its socket
	 */
	public int auxSocket(int aux) {
		return voies * PAIR + aux;
	}

	/**
	 * The socket of the Master's left output; the right one follows it.
	 *
	 * @return the socket
	 */
	public int masterLeft() {
		return voies * PAIR + auxes;
	}

	/**
	 * Whether a socket is a voie input.
	 *
	 * @param socket the socket
	 * @return true for an input
	 */
	public boolean isInput(int socket) {
		return socket < voies * PAIR;
	}

	/**
	 * Whether a socket exists on a block: the Master outputs only on the Master block, and the last voie everywhere else.
	 *
	 * @param socket the socket
	 * @param master whether the block is the Master of its table
	 * @return true when a cable may plug into it
	 */
	public boolean active(int socket, boolean master) {
		if (socket >= masterLeft()) {
			return master;
		}
		return !master || socket < (voies - 1) * PAIR || !isInput(socket);
	}
}
