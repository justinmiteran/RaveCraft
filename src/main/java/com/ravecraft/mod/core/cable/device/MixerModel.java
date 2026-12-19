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

	private final int voies;
	private final int auxes;
	private final int matrices;
	private final int effects;
	private final int height;
	private final SocketPlan plan;

	MixerModel(int voies, int auxes, int matrices, int effects, int height) {
		this.voies = voies;
		this.auxes = auxes;
		this.matrices = matrices;
		this.effects = effects;
		this.height = height;
		this.plan = SocketPlan.mixer(voies, auxes, matrices);
	}

	/**
	 * The sockets of one block of this model.
	 *
	 * @return its socket plan
	 */
	public SocketPlan plan() {
		return plan;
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
	 * Whether a socket exists on a block: the Master outputs only on the Master block, and the last voie everywhere else.
	 *
	 * @param socket the socket
	 * @param master whether the block is the Master of its table
	 * @return true when a cable may plug into it
	 */
	public boolean active(int socket, boolean master) {
		SocketRole role = plan.role(socket);
		return switch (role.port()) {
			case MASTER_OUT -> master;
			case VOIE_IN -> !master || role.number() < voies - 1;
			default -> true;
		};
	}
}
