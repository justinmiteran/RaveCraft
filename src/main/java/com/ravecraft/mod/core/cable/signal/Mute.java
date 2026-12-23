package com.ravecraft.mod.core.cable.signal;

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
	/** On a chain whose signal comes back into a mixer table it already crossed. */
	LOOP("loop"),
	/** Behind more mixer tables in a row than a path crosses, see {@link MixPaths#MAX_HOPS}. */
	TOO_MANY_TABLES("too_many_tables"),
	/** Behind a muted output of a system processor. */
	PROCESSOR_MUTED("processor_muted"),
	/** Behind a media player that is off. */
	PLAYER_OFF("player_off"),
	/** No signal reaches it: no media player, or an unused output. */
	NO_PLAYER("no_player"),
	/** A line array module whose column lost the part that holds its head. */
	COLUMN_CUT("column_cut");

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
