package com.ravecraft.mod.core.cable;

/** Whether a speaker of a system sounds, and if not, why. */
public enum Mute {
	/** It sounds. */
	NONE("none"),
	/** A passive speaker fed straight by a media player, with no amplifier. */
	NO_AMP("no_amp"),
	/** An active speaker plugged behind an amplifier's output. */
	ON_AMP("on_amp"),
	/** Reached by its two sockets. */
	FED_TWICE("fed_twice"),
	/** Behind an amplifier that is off. */
	AMP_OFF("amp_off"),
	/** Behind an amplifier channel that tripped its protection. */
	PROTECTED("protected"),
	/** Behind a mixer's Aux output, while no voie sends anything to that Aux. */
	NO_SEND("no_send"),
	/** On a chain whose signal comes back into a mixer table it already crossed. */
	LOOP("loop"),
	/** No signal reaches it: no media player, a player that is off, or an unused output. */
	NO_PLAYER("no_player");

	private final String id;

	Mute(String id) {
		this.id = id;
	}

	/**
	 * The name used in translation keys.
	 *
	 * @return the id
	 */
	public String id() {
		return id;
	}
}
