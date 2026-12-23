package com.ravecraft.mod.core.amp;

/** The amplifier models, with the power each channel gives. The watts are shown, they do not change the sound. */
public enum AmpModel {
	/** The compact rack amplifier: two channels of 400 W. */
	COMPACT("compact_amplifier", 400, 2),
	/** The touring amplifier: two channels of 1000 W. */
	TOURING("touring_amplifier", 1000, 2),
	/** The festival amplifier: four channels of 2500 W, in two pairs. */
	FESTIVAL("festival_amplifier", 2500, 4);

	private final String id;
	private final int watts;
	private final int channels;

	AmpModel(String id, int watts, int channels) {
		this.id = id;
		this.watts = watts;
		this.channels = channels;
	}

	/**
	 * How many output channels it has, each with its input.
	 *
	 * @return the count
	 */
	public int channels() {
		return channels;
	}

	/**
	 * How many channel pairs it has, each with its own mode.
	 *
	 * @return the count
	 */
	public int pairs() {
		return channels / 2;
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
	 * The power of a bridged pair, both its channels added.
	 *
	 * @return the watts
	 */
	public int bridgedWatts() {
		return 2 * watts;
	}
}
