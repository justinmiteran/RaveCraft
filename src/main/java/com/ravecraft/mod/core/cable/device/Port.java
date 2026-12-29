package com.ravecraft.mod.core.cable.device;

/** What a socket is for, and so which way the signal crosses it. */
public enum Port {
	/** An output of the media player. */
	PLAYER_OUT(Direction.OUT),
	/** An input of an amplifier channel. */
	AMP_IN(Direction.IN),
	/** The output of an amplifier channel. */
	AMP_OUT(Direction.OUT),
	/** One of the two linked sockets of a speaker. */
	SPEAKER_LINK(Direction.THROUGH),
	/** The input of a mixer voie. */
	VOIE_IN(Direction.IN),
	/** An Aux output of a mixer. */
	AUX_OUT(Direction.OUT),
	/** The Master output of a mixer table, on its Master block. */
	MASTER_OUT(Direction.OUT),
	/** A Matrix output of a digital mixer. */
	MATRIX_OUT(Direction.OUT),
	/** An input of a system processor: A on the left of its pair, B on the right. */
	PROCESSOR_IN(Direction.IN),
	/** An output of a system processor. */
	PROCESSOR_OUT(Direction.OUT),
	/** The input of a line splitter. */
	SPLITTER_IN(Direction.IN),
	/** An output of a line splitter: a copy of its input. */
	SPLITTER_OUT(Direction.OUT);

	private final Direction direction;

	Port(Direction direction) {
		this.direction = direction;
	}

	/**
	 * Which way the signal crosses a socket of this port.
	 *
	 * @return its direction
	 */
	public Direction direction() {
		return direction;
	}
}
