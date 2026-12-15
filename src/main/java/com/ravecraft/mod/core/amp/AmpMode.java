package com.ravecraft.mod.core.amp;

/** How an amplifier routes its two inputs to its two outputs. */
public enum AmpMode {
	/** Input A to output A, input B to output B. */
	STEREO("stereo"),
	/** Input A to both outputs; input B is unused. */
	PARALLEL("parallel"),
	/** Input A to output A at both channels' power; input B and output B are unused. */
	BRIDGED("bridged");

	private final String id;

	AmpMode(String id) {
		this.id = id;
	}

	/**
	 * The name saved with the graph and used in translation keys.
	 *
	 * @return the id
	 */
	public String id() {
		return id;
	}
}
