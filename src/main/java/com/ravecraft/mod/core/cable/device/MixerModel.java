package com.ravecraft.mod.core.cable.device;

/**
 * A model of mixer block, and how its sockets are numbered: the inputs of its voies (left then right of each), then its Aux
 * outputs, then the Master outputs left and right, then its Matrix outputs (left then right of each). The Master block of
 * a table gives its last voie to the Master section.
 */
public enum MixerModel {
	/** The analog block: two stereo voies and one Aux. */
	ANALOG(2, 1, 0, 0, 9),
	/** The digital block: two stereo voies, one Aux, one stereo Matrix and two effects. */
	DIGITAL(2, 1, 1, 2, 12);

	/** The sockets of a stereo pair. */
	private static final int PAIR = 2;

	private final int voies;
	private final int auxes;
	private final int matrices;
	private final int effects;
	private final int height;

	MixerModel(int voies, int auxes, int matrices, int effects, int height) {
		this.voies = voies;
		this.auxes = auxes;
		this.matrices = matrices;
		this.effects = effects;
		this.height = height;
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
	 * How many stereo Matrix outputs a block has.
	 *
	 * @return the count
	 */
	public int matrices() {
		return matrices;
	}

	/**
	 * How many effects a block runs.
	 *
	 * @return the count
	 */
	public int effects() {
		return effects;
	}

	/**
	 * How tall the block is.
	 *
	 * @return its height, in pixels
	 */
	public int height() {
		return height;
	}

	/**
	 * How many sockets a block has, the Master ones included.
	 *
	 * @return the count
	 */
	public int sockets() {
		return matrixLeft() + matrices * PAIR;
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
	 * The socket of the first Matrix's left output; its right one follows it.
	 *
	 * @return the socket
	 */
	public int matrixLeft() {
		return masterLeft() + PAIR;
	}

	/**
	 * Whether a socket is one of the Master outputs.
	 *
	 * @param socket the socket
	 * @return true for Master left or right
	 */
	public boolean isMaster(int socket) {
		return socket >= masterLeft() && socket < matrixLeft();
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
		if (isMaster(socket)) {
			return master;
		}
		return !master || socket < (voies - 1) * PAIR || !isInput(socket);
	}
}
