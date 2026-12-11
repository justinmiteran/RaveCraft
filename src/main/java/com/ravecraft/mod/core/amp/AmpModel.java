package com.ravecraft.mod.core.amp;

/** The amplifier models, with the power each channel gives. The watts are shown, they do not change the sound. */
public enum AmpModel {
	/** The compact rack amplifier: 400 W per channel. */
	COMPACT("compact_amplifier", 400),
	/** The touring amplifier: 1000 W per channel. */
	TOURING("touring_amplifier", 1000);

	private final String id;
	private final int watts;

	AmpModel(String id, int watts) {
		this.id = id;
		this.watts = watts;
	}

	/**
	 * The block's id and the name saved with the graph.
	 *
	 * @return the id
	 */
	public String id() {
		return id;
	}

	/**
	 * The power of one channel.
	 *
	 * @return the watts
	 */
	public int watts() {
		return watts;
	}

	/**
	 * The power of the bridged output, both channels added.
	 *
	 * @return the watts
	 */
	public int bridgedWatts() {
		return 2 * watts;
	}
}
